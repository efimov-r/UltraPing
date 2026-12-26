/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.data

import androidx.annotation.StringRes
import io.github.efimov_r.ultraping.R
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

// Резервная копия настроек — файл JSON, который пользователь сохраняет и загружает сам. Формат файла не зависит от
// формата UltraStore: меняется несовместимо — увеличить VERSION и читать прежние версии
data class Backup(
    val createdAt: Instant,
    val widgetTheme: WidgetTheme,
    val servers: List<Server>,
    val checks: CheckSettings,
) {

    fun toJson(): String {
        val ids = servers.map { it.id }.toSet()
        val serversJson = JSONArray()
        servers.forEach { s ->
            serversJson.put(
                JSONObject()
                    .put("id", s.id)
                    .put("name", s.name)
                    .put("host", s.host)
                    .put("isEnabled", s.isEnabled)
            )
        }
        val checksJson = JSONObject()
            .put("isInternetOn", checks.isInternetOn)
            .put("isServersOn", checks.isServersOn)
            .put("intervalMin", checks.intervalMin)
            .put("isRecoveryOn", checks.isRecoveryOn)
            .put("baseIds", JSONArray(checks.baseIds.intersect(ids))) // id удалённых серверов в копии не нужны
            .put("watchedIds", JSONArray(checks.watchedIds.intersect(ids)))
        return JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("createdAt", createdAt.truncatedTo(ChronoUnit.SECONDS).toString())
            .put("widgetTheme", widgetTheme.id)
            .put("servers", serversJson)
            .put("checks", checksJson)
            .toString(2)
    }

    companion object {
        private const val FORMAT = "ultraping-backup"
        private const val VERSION = 1

        fun fileName(): String = "$FORMAT-${LocalDate.now()}.json"

        // Файл могли поправить руками: проверяется всё. Не подходит — BackupException
        fun parse(json: String): Backup = try {
            parse(JSONObject(json.removePrefix("\uFEFF"))) // BOM добавляют некоторые редакторы
        } catch (ex: JSONException) {
            throw BackupException(R.string.backup_error_format, cause = ex)
        } catch (ex: DateTimeException) {
            throw BackupException(R.string.backup_error_format, cause = ex)
        }

        private fun parse(o: JSONObject): Backup {
            if (o.optString("format") != FORMAT) throw BackupException(R.string.backup_error_format)
            val version = o.getInt("version")
            if (version > VERSION) throw BackupException(R.string.backup_error_version)
            if (version < 1) throw BackupException(R.string.backup_error_format)

            val themeId = o.getString("widgetTheme")
            val servers = parseServers(o.getJSONArray("servers"))
            return Backup(
                createdAt = Instant.parse(o.getString("createdAt")),
                widgetTheme = WidgetTheme.entries.firstOrNull { it.id == themeId } ?: throw BackupException(R.string.backup_error_format),
                servers = servers,
                checks = parseChecks(o.getJSONObject("checks"), servers.map { it.id }.toSet()),
            )
        }

        private fun parseServers(array: JSONArray): List<Server> {
            val ids = mutableSetOf<String>()
            val hosts = mutableSetOf<String>()
            return List(array.length()) { i ->
                val o = array.getJSONObject(i)
                val id = o.getString("id")
                val input = o.getString("host").trim()
                val name = o.getString("name").trim().ifEmpty { input }
                val host = input.takeIf { s -> s.none { it.isWhitespace() || it == '/' } }
                    ?.let(ServerAddress::parse)
                    ?.takeIf { it.host.isNotEmpty() }
                    ?.toString()
                if (id.isBlank() || host == null || !ids.add(id) || !hosts.add(host.lowercase())) {
                    throw BackupException(R.string.backup_error_server, name.ifEmpty { "${i + 1}" })
                }
                Server(id = id, name = name, host = host, isEnabled = o.getBoolean("isEnabled"))
            }
        }

        private fun parseChecks(o: JSONObject, serverIds: Set<String>): CheckSettings {
            val interval = o.getInt("intervalMin")
            if (interval !in CHECK_INTERVALS_MIN) throw BackupException(R.string.backup_error_format)
            return CheckSettings(
                isInternetOn = o.getBoolean("isInternetOn"),
                isServersOn = o.getBoolean("isServersOn"),
                intervalMin = interval,
                isRecoveryOn = o.getBoolean("isRecoveryOn"),
                baseIds = parseIds(o.getJSONArray("baseIds")).intersect(serverIds),
                watchedIds = parseIds(o.getJSONArray("watchedIds")).intersect(serverIds),
            )
        }

        private fun parseIds(array: JSONArray): Set<String> = List(array.length()) { i -> array.getString(i) }.toSet()
    }
}

// Файл не подошёл: текст для пользователя и подстановка в него
class BackupException(
    @param:StringRes val textId: Int,
    val arg: String? = null,
    cause: Throwable? = null,
) : Exception("Копия не подходит", cause)
