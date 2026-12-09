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
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ultraping")

// Настройки и последний результат — в DataStore, списки и объекты — строкой JSON
object UltraStore {

    private val SERVERS = stringPreferencesKey("servers")
    private val SNAPSHOT = stringPreferencesKey("snapshot")
    private val REFRESH_STARTED = longPreferencesKey("refreshStarted")
    private val WIDGET_THEME = stringPreferencesKey("widgetTheme")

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