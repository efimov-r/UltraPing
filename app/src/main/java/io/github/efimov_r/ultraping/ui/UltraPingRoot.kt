/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.efimov_r.ultraping.ui.checks.ChecksRoute
import io.github.efimov_r.ultraping.ui.checks.ChecksViewModel
import io.github.efimov_r.ultraping.ui.main.MainScreen
import io.github.efimov_r.ultraping.ui.main.MainViewModel
import io.github.efimov_r.ultraping.ui.settings.BackupRoute
import io.github.efimov_r.ultraping.ui.settings.BackupViewModel
import io.github.efimov_r.ultraping.ui.settings.SettingsScreen
import io.github.efimov_r.ultraping.ui.settings.SettingsViewModel

// Весь интерфейс активности: главный экран или настройки поверх него. Замер — только по кнопке
@Composable
fun UltraPingRoot() {
    var isSettingsOpen by rememberSaveable { mutableStateOf(false) }
    var isChecksOpen by rememberSaveable { mutableStateOf(false) } // поверх настроек
    val mainViewModel: MainViewModel = viewModel()

    BackHandler(enabled = isSettingsOpen) { if (isChecksOpen) isChecksOpen = false else isSettingsOpen = false }

    if (isSettingsOpen && isChecksOpen) {
        ChecksRoute(viewModel = viewModel<ChecksViewModel>(), onBack = { isChecksOpen = false })
    } else if (isSettingsOpen) {
        val settingsViewModel: SettingsViewModel = viewModel()
        val backupViewModel: BackupViewModel = viewModel()
        val settingsState by settingsViewModel.state.collectAsStateWithLifecycle()

        SettingsScreen(
            state = settingsState,
            onBack = { isSettingsOpen = false },
            onToggle = settingsViewModel::setEnabled,
            onDelete = settingsViewModel::delete,
            onMove = settingsViewModel::move,
            onSave = settingsViewModel::save,
            onWidgetTheme = settingsViewModel::setWidgetTheme,
            onOpenChecks = { isChecksOpen = true },
            onOpenBackup = backupViewModel::open,
        )
        BackupRoute(viewModel = backupViewModel)
    } else {
        val mainState by mainViewModel.state.collectAsStateWithLifecycle()

        MainScreen(
            state = mainState,
            onRefresh = mainViewModel::refresh,
            onOpenSettings = { isSettingsOpen = true },
        )
    }
}
