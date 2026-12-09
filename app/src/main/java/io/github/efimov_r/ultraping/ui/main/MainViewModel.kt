/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.ui.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.efimov_r.ultraping.data.Snapshot
import io.github.efimov_r.ultraping.data.UltraStore
import io.github.efimov_r.ultraping.data.forServers
import io.github.efimov_r.ultraping.usecases.RefreshUseCase
import io.github.efimov_r.ultraping.util.ULog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val _isRefreshing = MutableStateFlow(false)

    // Последний результат — из UltraStore: его обновляют и кнопка, и виджеты. Порядок — как в настройках
    val state: StateFlow<MainUiState> = combine(
        UltraStore.snapshot(application),
        UltraStore.servers(application),
        _isRefreshing,
    ) { snapshot, servers, isRefreshing ->
        MainUiState(snapshot = snapshot?.forServers(servers), isRefreshing = isRefreshing, isLoaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState())

    fun refresh() {
        if (_isRefreshing.value) return
        _isRefreshing.value = true

        viewModelScope.launch {
            runCatching { RefreshUseCase(getApplication())() }.onFailure { ex -> ULog.e("Обновление не удалось", ex) }
            _isRefreshing.value = false
        }
    }
}

data class MainUiState(
    val snapshot: Snapshot? = null,
    val isRefreshing: Boolean = false,
    val isLoaded: Boolean = false, // UltraStore прочитан: до этого не показывать «пусто»
)
