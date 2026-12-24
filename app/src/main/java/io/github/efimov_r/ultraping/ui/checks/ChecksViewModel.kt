/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.ui.checks

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.efimov_r.ultraping.checks.CheckNotifier
import io.github.efimov_r.ultraping.checks.CheckWorker
import io.github.efimov_r.ultraping.data.CheckSettings
import io.github.efimov_r.ultraping.data.CheckState
import io.github.efimov_r.ultraping.data.Server
import io.github.efimov_r.ultraping.data.UltraStore
import io.github.efimov_r.ultraping.util.ULog
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChecksViewModel(application: Application) : AndroidViewModel(application) {

    val state: StateFlow<ChecksUiState> = combine(
        UltraStore.servers(application),
        UltraStore.checkSettings(application),
        UltraStore.checkState(application),
    ) { servers, settings, checkState -> ChecksUiState(servers, settings, checkState, isLoaded = true) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChecksUiState())

    // Выключили — уведомление о сбое убирается, сбой забывается
    fun setInternetOn(isOn: Boolean) = update(isRescheduled = true, transform = { it.copy(isInternetOn = isOn) }) { app ->
        if (isOn) return@update
        UltraStore.updateCheckState(app) { it.copy(internetDownSince = null) }
        CheckNotifier.cancelInternetDown(app)
    }

    fun setServersOn(isOn: Boolean) = update(isRescheduled = true, transform = { it.copy(isServersOn = isOn) }) { app ->
        if (isOn) return@update
        UltraStore.updateCheckState(app) { it.copy(serversDown = emptyMap(), unverifiedIds = emptySet()) }
        CheckNotifier.cancelServersDown(app)
    }

    fun setInterval(minutes: Int) = update(isRescheduled = true, transform = { it.copy(intervalMin = minutes) })

    fun setRecoveryOn(isOn: Boolean) = update(transform = { it.copy(isRecoveryOn = isOn) })

    fun setBase(id: String, isOn: Boolean) = update(transform = { it.copy(baseIds = it.baseIds.with(id, isOn)) })

    fun setWatched(id: String, isOn: Boolean) = update(transform = { it.copy(watchedIds = it.watchedIds.with(id, isOn)) })

    private fun Set<String>.with(id: String, isOn: Boolean): Set<String> = if (isOn) this + id else this - id

    private fun update(
        isRescheduled: Boolean = false,
        transform: (CheckSettings) -> CheckSettings,
        after: suspend (Application) -> Unit = {},
    ) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            runCatching {
                UltraStore.updateCheckSettings(app, transform)
                if (isRescheduled) CheckWorker.reschedule(app, UltraStore.checkSettings(app).first())
                after(app)
            }.onFailure { ex -> ULog.e("Настройки проверок не сохранены", ex) }
        }
    }
}

data class ChecksUiState(
    val servers: List<Server> = emptyList(),
    val settings: CheckSettings = CheckSettings(),
    val checkState: CheckState = CheckState(),
    val isLoaded: Boolean = false,
)
