/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.efimov_r.ultraping.util.ULog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ultraping")

// Настройки и последний результат — в DataStore, списки и объекты — строкой JSON
object UltraStore {

    private val SERVERS = stringPreferencesKey("servers")
    private val SNAPSHOT = stringPreferencesKey("snapshot")
    private val REFRESH_STARTED = longPreferencesKey("refreshStarted")
    private val WIDGET_THEME = stringPreferencesKey("widgetTheme")
    private val CHECK_SETTINGS = stringPreferencesKey("checkSettings")
    private val CHECK_STATE = stringPreferencesKey("checkState")

    private const val SNAPSHOT_VERSION = 2 // 2 — замер по каналам IPv4 и IPv6

    fun widgetTheme(context: Context): Flow<WidgetTheme> = context.dataStore.data.map { p -> WidgetTheme.fromId(p[WIDGET_THEME]) }

    suspend fun setWidgetTheme(context: Context, theme: WidgetTheme) {
        context.dataStore.edit { p -> p[WIDGET_THEME] = theme.id }
    }

    // Когда началось идущее обновление; null — не идёт. Виджеты по нему показывают «Измеряю…»
    fun refreshStarted(context: Context): Flow<Long?> = context.dataStore.data.map { p -> p[REFRESH_STARTED] }

    suspend fun setRefreshing(context: Context, isRefreshing: Boolean) {
        context.dataStore.edit { p ->
            if (isRefreshing) p[REFRESH_STARTED] = System.currentTimeMillis() else p.remove(REFRESH_STARTED)
        }
    }

    fun servers(context: Context): Flow<List<Server>> = context.dataStore.data.map { p ->
        p[SERVERS]?.let(::parseServers) ?: PRESET_SERVERS
    }

    // Изменить список атомарно: прочитать и записать в одной транзакции DataStore
    suspend fun updateServers(context: Context, transform: (List<Server>) -> List<Server>) {
        context.dataStore.edit { p ->
            val servers = p[SERVERS]?.let(::parseServers) ?: PRESET_SERVERS
            p[SERVERS] = serversToJson(transform(servers))
        }
    }

    fun snapshot(context: Context): Flow<Snapshot?> = context.dataStore.data.map { p ->
        p[SNAPSHOT]?.let(::parseSnapshot)
    }

    suspend fun saveSnapshot(context: Context, snapshot: Snapshot) {
        context.dataStore.edit { p -> p[SNAPSHOT] = snapshotToJson(snapshot) }
    }

    // Убрать из последнего замера результат сервера: у него сменился адрес, старые цифры к новому не относятся
    suspend fun dropResult(context: Context, serverId: String) {
        context.dataStore.edit { p ->
            val snapshot = p[SNAPSHOT]?.let(::parseSnapshot) ?: return@edit
            p[SNAPSHOT] = snapshotToJson(snapshot.copy(results = snapshot.results.filterNot { it.serverId == serverId }))
        }
    }

    fun checkSettings(context: Context): Flow<CheckSettings> = context.dataStore.data.map { p -> parseCheckSettings(p[CHECK_SETTINGS]) }

    suspend fun updateCheckSettings(context: Context, transform: (CheckSettings) -> CheckSettings) {
        context.dataStore.edit { p -> p[CHECK_SETTINGS] = checkSettingsToJson(transform(parseCheckSettings(p[CHECK_SETTINGS]))) }
    }

    fun checkState(context: Context): Flow<CheckState> = context.dataStore.data.map { p -> parseCheckState(p[CHECK_STATE]) }

    suspend fun updateCheckState(context: Context, transform: (CheckState) -> CheckState) {
        context.dataStore.edit { p -> p[CHECK_STATE] = checkStateToJson(transform(parseCheckState(p[CHECK_STATE]))) }
    }

    suspend fun backup(context: Context): Backup {
        val p = context.dataStore.data.first()
        return Backup(
            createdAt = Instant.now(),
            widgetTheme = WidgetTheme.fromId(p[WIDGET_THEME]),
            servers = p[SERVERS]?.let(::parseServers) ?: PRESET_SERVERS,
            checks = parseCheckSettings(p[CHECK_SETTINGS]),
        )
    }

    // Заменить все настройки копией, одной транзакцией. Из замера остаются только результаты серверов с прежним адресом,
    // прежние сбои забываются
    suspend fun restore(context: Context, backup: Backup) {
        context.dataStore.edit { p ->
            p[SERVERS] = serversToJson(backup.servers)
            p[WIDGET_THEME] = backup.widgetTheme.id
            p[CHECK_SETTINGS] = checkSettingsToJson(backup.checks)
            p[CHECK_STATE] = checkStateToJson(CheckState(vpnHosts = parseCheckState(p[CHECK_STATE]).vpnHosts))

            val snapshot = p[SNAPSHOT]?.let(::parseSnapshot) ?: return@edit
            val hosts = backup.servers.associate { it.id to it.host }
            p[SNAPSHOT] = snapshotToJson(snapshot.copy(results = snapshot.results.filter { hosts[it.serverId] == it.host }))
        }
    }

    private fun checkSettingsToJson(s: CheckSettings): String = JSONObject()
        .put("isInternetOn", s.isInternetOn)
        .put("isServersOn", s.isServersOn)
        .put("intervalMin", s.intervalMin)
        .put("isRecoveryOn", s.isRecoveryOn)
        .put("baseIds", JSONArray(s.baseIds))
        .put("watchedIds", JSONArray(s.watchedIds))
        .toString()

    private fun parseCheckSettings(json: String?): CheckSettings = runCatching {
        if (json == null) return CheckSettings()
        val o = JSONObject(json)
        CheckSettings(
            isInternetOn = o.getBoolean("isInternetOn"),
            isServersOn = o.getBoolean("isServersOn"),
            intervalMin = o.getInt("intervalMin"),
            isRecoveryOn = o.getBoolean("isRecoveryOn"),
            baseIds = o.stringSet("baseIds"),
            watchedIds = o.stringSet("watchedIds"),
        )
    }.getOrElse { ex ->
        ULog.e("Настройки проверок не прочитаны", ex)
        CheckSettings()
    }

    private fun checkStateToJson(s: CheckState): String = JSONObject()
        .put("internetDownSince", s.internetDownSince ?: JSONObject.NULL)
        .put("serversDown", JSONObject(s.serversDown))
        .put("vpnHosts", JSONArray(s.vpnHosts))
        .put("lastTimeMillis", s.lastTimeMillis ?: JSONObject.NULL)
        .put("lastOutcome", s.lastOutcome.name)
        .put("unverifiedIds", JSONArray(s.unverifiedIds))
        .toString()

    private fun parseCheckState(json: String?): CheckState = runCatching {
        if (json == null) return CheckState()
        val o = JSONObject(json)
        val down = o.getJSONObject("serversDown")
        CheckState(
            internetDownSince = o.longOrNull("internetDownSince"),
            serversDown = down.keys().asSequence().associateWith { down.getLong(it) },
            vpnHosts = o.stringSet("vpnHosts"),
            lastTimeMillis = o.longOrNull("lastTimeMillis"),
            lastOutcome = CheckOutcome.valueOf(o.getString("lastOutcome")),
            unverifiedIds = o.stringSet("unverifiedIds"),
        )
    }.getOrElse { ex ->
        ULog.e("Состояние проверок не прочитано", ex)
        CheckState()
    }

    private fun JSONObject.stringSet(key: String): Set<String> {
        val array = getJSONArray(key)
        return List(array.length()) { i -> array.getString(i) }.toSet()
    }

    private fun serversToJson(servers: List<Server>): String {
        val array = JSONArray()
        servers.forEach { s ->
            array.put(
                JSONObject()
                    .put("id", s.id)
                    .put("name", s.name)
                    .put("host", s.host)
                    .put("isEnabled", s.isEnabled)
            )
        }
        return array.toString()
    }

    // Поле isPreset из старых версий не читается: стандартные серверы теперь такие же, как свои
    private fun parseServers(json: String): List<Server>? = runCatching {
        val array = JSONArray(json)
        List(array.length()) { i ->
            val o = array.getJSONObject(i)
            Server(
                id = o.getString("id"),
                name = o.getString("name"),
                host = o.getString("host"),
                isEnabled = o.getBoolean("isEnabled"),
            )
        }
    }.getOrElse { ex ->
        ULog.e("Список серверов не прочитан", ex)
        null
    }

    private fun snapshotToJson(snapshot: Snapshot): String {
        val results = JSONArray()
        snapshot.results.forEach { r ->
            results.put(
                JSONObject()
                    .put("serverId", r.serverId)
                    .put("name", r.name)
                    .put("host", r.host)
                    .put("v4", r.v4?.let(::channelToJson) ?: JSONObject.NULL)
                    .put("v6", r.v6?.let(::channelToJson) ?: JSONObject.NULL)
            )
        }
        return JSONObject()
            .put("version", SNAPSHOT_VERSION)
            .put("timeMillis", snapshot.timeMillis)
            .put("ipv4", snapshot.ipv4?.let(::ipToJson) ?: JSONObject.NULL)
            .put("ipv6", snapshot.ipv6?.let(::ipToJson) ?: JSONObject.NULL)
            .put("ipv4Status", snapshot.ipv4Status.name)
            .put("ipv6Status", snapshot.ipv6Status.name)
            .put("results", results)
            .put("isVpn", snapshot.isVpn)
            .put("network", snapshot.network.name)
            .toString()
    }

    private fun channelToJson(c: ChannelPing): JSONObject = JSONObject()
        .put("address", c.address)
        .put("method", c.method.name)
        .put("avgMs", c.avgMs ?: JSONObject.NULL)
        .put("firstByteMs", c.firstByteMs ?: JSONObject.NULL)
        .put("lost", c.lost)
        .put("sent", c.sent)

    private fun ipToJson(ip: IpInfo): JSONObject = JSONObject()
        .put("ip", ip.ip)
        .put("countryCode", ip.countryCode ?: JSONObject.NULL)

    // Замер другого формата (старой версии приложения) — null: при открытии приложения будет новый
    private fun parseSnapshot(json: String): Snapshot? = runCatching {
        val o = JSONObject(json)
        if (o.optInt("version") != SNAPSHOT_VERSION) return null

        val results = o.getJSONArray("results")
        Snapshot(
            timeMillis = o.getLong("timeMillis"),
            ipv4 = o.optJSONObject("ipv4")?.let(::parseIp),
            ipv6 = o.optJSONObject("ipv6")?.let(::parseIp),
            ipv4Status = ChannelStatus.valueOf(o.getString("ipv4Status")),
            ipv6Status = ChannelStatus.valueOf(o.getString("ipv6Status")),
            results = List(results.length()) { i ->
                val r = results.getJSONObject(i)
                PingResult(
                    serverId = r.getString("serverId"),
                    name = r.getString("name"),
                    host = r.getString("host"),
                    v4 = r.optJSONObject("v4")?.let(::parseChannel),
                    v6 = r.optJSONObject("v6")?.let(::parseChannel),
                )
            },
            isVpn = o.getBoolean("isVpn"),
            network = NetworkType.valueOf(o.optString("network", NetworkType.OTHER.name)), // в замерах до появления поля его нет
        )
    }.getOrElse { ex ->
        ULog.e("Последний результат не прочитан", ex)
        null
    }

    private fun parseChannel(o: JSONObject): ChannelPing = ChannelPing(
        address = o.getString("address"),
        method = PingMethod.valueOf(o.getString("method")),
        avgMs = o.longOrNull("avgMs"),
        firstByteMs = o.longOrNull("firstByteMs"),
        lost = o.getInt("lost"),
        sent = o.getInt("sent"),
    )

    private fun parseIp(o: JSONObject): IpInfo = IpInfo(o.getString("ip"), o.stringOrNull("countryCode"))

    private fun JSONObject.stringOrNull(key: String): String? = if (isNull(key)) null else getString(key)

    // isNull — и для null, и для отсутствующего поля
    private fun JSONObject.longOrNull(key: String): Long? = if (isNull(key)) null else getLong(key)
}