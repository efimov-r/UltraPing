/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.ui.settings

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.efimov_r.ultraping.R
import io.github.efimov_r.ultraping.data.Server
import io.github.efimov_r.ultraping.data.ServerAddress
import io.github.efimov_r.ultraping.data.UltraStore
import io.github.efimov_r.ultraping.data.WidgetTheme
import io.github.efimov_r.ultraping.util.ULog
import io.github.efimov_r.ultraping.widget.WidgetUtil
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    val state: StateFlow<SettingsUiState> = combine(
        UltraStore.servers(application),
        UltraStore.widgetTheme(application),
    ) { servers, theme -> SettingsUiState(servers = servers, widgetTheme = theme, isLoaded = true) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setEnabled(id: String, isEnabled: Boolean) {
        update { servers -> servers.map { s -> if (s.id == id) s.copy(isEnabled = isEnabled) else s } }
    }

    fun delete(id: String) {
        update { servers -> servers.filterNot { it.id == id } }
    }

    // Новый порядок после перетаскивания. Серверы, которых нет в ids (добавлены за время перетаскивания), — в конец
    fun move(ids: List<String>) {
        update(redrawWidgets = true) { servers ->
            val byId = servers.associateBy { it.id }
            ids.mapNotNull { byId[it] } + servers.filterNot { it.id in ids }
        }
    }

    // Ошибка для поля адреса или null — сервер добавлен
    @StringRes
    fun add(name: String, hostInput: String): Int? {
        val input = normalizeHost(hostInput)
        if (input.isEmpty()) return R.string.error_host_empty
        if (input.any { it.isWhitespace() }) return R.string.error_host_invalid
        val address = ServerAddress.parse(input) ?: return R.string.error_port_invalid
        if (address.host.isEmpty()) return R.string.error_host_empty
        val host = address.toString()
        if (state.value.servers.any { it.host.equals(host, ignoreCase = true) }) return R.string.error_host_duplicate

        val server = Server(id = "custom_${UUID.randomUUID()}", name = name.trim().ifEmpty { host }, host = host)
        update { servers -> servers + server }
        ULog.i("Добавлен сервер $host")
        return null
    }

    // Сохранить и сразу перерисовать виджеты новой темой
    fun setWidgetTheme(theme: WidgetTheme) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            runCatching { UltraStore.setWidgetTheme(app, theme) }
                .onSuccess { WidgetUtil.updateAllCatching(app) }
                .onFailure { ex -> ULog.e("Тема виджетов не сохранена", ex) }
        }
    }

    // redrawWidgets: виджеты показывают серверы в порядке списка — после перестановки перерисовать
    private fun update(redrawWidgets: Boolean = false, transform: (List<Server>) -> List<Server>) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            runCatching { UltraStore.updateServers(app, transform) }
                .onSuccess { if (redrawWidgets) WidgetUtil.updateAllCatching(app) }
                .onFailure { ex -> ULog.e("Список серверов не сохранён", ex) }
        }
    }

    // Из вставленной ссылки — только хост и порт: https://example.com:8443/path → example.com:8443
    private fun normalizeHost(input: String): String = input.trim()
        .substringAfter("://")
        .substringBefore('/')
}

data class SettingsUiState(
    val servers: List<Server> = emptyList(),
    val widgetTheme: WidgetTheme = WidgetTheme.DEFAULT,
    val isLoaded: Boolean = false,
)
