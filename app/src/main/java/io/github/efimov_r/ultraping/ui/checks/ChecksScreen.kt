/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.ui.checks

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.efimov_r.ultraping.R
import io.github.efimov_r.ultraping.checks.BackgroundLimits
import io.github.efimov_r.ultraping.data.CHECK_INTERVALS_MIN
import io.github.efimov_r.ultraping.data.CheckOutcome
import io.github.efimov_r.ultraping.data.CheckSettings
import io.github.efimov_r.ultraping.data.CheckState
import io.github.efimov_r.ultraping.data.PRESET_SERVERS
import io.github.efimov_r.ultraping.data.Server
import io.github.efimov_r.ultraping.ui.compose.UltraCard
import io.github.efimov_r.ultraping.ui.compose.UltraFilledTonalButton
import io.github.efimov_r.ultraping.ui.compose.UltraSwitchRow
import io.github.efimov_r.ultraping.ui.compose.UltraTopBar
import io.github.efimov_r.ultraping.ui.theme.ULTRA_CARD_PADDING
import io.github.efimov_r.ultraping.ui.theme.ULTRA_ICON_TEXT_GAP
import io.github.efimov_r.ultraping.ui.theme.ULTRA_ROW_MIN_HEIGHT
import io.github.efimov_r.ultraping.ui.theme.ULTRA_ROW_VERTICAL_PADDING
import io.github.efimov_r.ultraping.ui.theme.ULTRA_SECTION_GAP
import io.github.efimov_r.ultraping.ui.theme.ULTRA_SIDE_PADDING
import io.github.efimov_r.ultraping.ui.theme.UltraPingTheme
import io.github.efimov_r.ultraping.util.PingFormat

// Экран с ViewModel: ограничения Android перечитываются при каждом возврате на экран, разрешение на уведомления
// запрашивается при включении проверки
@Composable
fun ChecksRoute(viewModel: ChecksViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    var limits by remember { mutableStateOf(BackgroundLimits.read(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        limits = BackgroundLimits.read(context)
    }

    LifecycleResumeEffect(Unit) {
        limits = BackgroundLimits.read(context)
        onPauseOrDispose { }
    }

    fun requestPermission(isOn: Boolean) {
        if (isOn && limits.isNotificationsOff) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    ChecksScreen(
        state = state,
        limits = limits,
        onBack = onBack,
        onInternet = { v ->
            viewModel.setInternetOn(v)
            requestPermission(v)
        },
        onServers = { v ->
            viewModel.setServersOn(v)
            requestPermission(v)
        },
        onInterval = viewModel::setInterval,
        onRecovery = viewModel::setRecoveryOn,
        onBase = viewModel::setBase,
        onWatched = viewModel::setWatched,
        onOpenNotificationSettings = { BackgroundLimits.openNotificationSettings(context) },
        onOpenAppSettings = { BackgroundLimits.openAppSettings(context) },
        onOpenPowerSaveSettings = { BackgroundLimits.openPowerSaveSettings(context) },
        onOpenDataSaverSettings = { BackgroundLimits.openDataSaverSettings(context) },
    )
}

@Composable
private fun ChecksScreen(
    state: ChecksUiState,
    limits: BackgroundLimits,
    onBack: () -> Unit,
    onInternet: (Boolean) -> Unit,
    onServers: (Boolean) -> Unit,
    onInterval: (Int) -> Unit,
    onRecovery: (Boolean) -> Unit,
    onBase: (id: String, isOn: Boolean) -> Unit,
    onWatched: (id: String, isOn: Boolean) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenPowerSaveSettings: () -> Unit,
    onOpenDataSaverSettings: () -> Unit,
) {
    val settings = state.settings

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        UltraTopBar(title = stringResource(R.string.checks_title), onBack = onBack)
        if (!state.isLoaded) return@Column

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues(),
        ) {
            item {
                UltraSwitchRow(
                    text = stringResource(R.string.checks_internet),
                    checked = settings.isInternetOn,
                    onCheckedChange = onInternet,
                    supportingText = stringResource(R.string.checks_internet_hint),
                )
                UltraSwitchRow(
                    text = stringResource(R.string.checks_servers),
                    checked = settings.isServersOn,
                    onCheckedChange = onServers,
                    supportingText = stringResource(R.string.checks_servers_hint),
                )
                UltraSwitchRow(
                    text = stringResource(R.string.checks_recovery),
                    checked = settings.isRecoveryOn,
                    onCheckedChange = onRecovery,
                )
                if (settings.isAnyOn) LastCheck(state)
            }

            // Что мешает в настройках Android
            item {
                SectionTitle(stringResource(R.string.checks_energy))
                if (limits.isNotificationsOff) {
                    LimitCard(R.string.limit_notifications, R.string.limit_notifications_hint, onOpenNotificationSettings)
                }
                if (limits.isBatteryLimited) LimitCard(R.string.limit_battery, R.string.limit_battery_hint, onOpenAppSettings)
                if (limits.isPowerSaveOn) LimitCard(R.string.limit_power_save, R.string.limit_power_save_hint, onOpenPowerSaveSettings)
                if (limits.isDataSaverOn) LimitCard(R.string.limit_data_saver, R.string.limit_data_saver_hint, onOpenDataSaverSettings)
                if (limits.isEnergyOk) Note(stringResource(R.string.limits_ok))
                if (limits.isSamsung) Note(stringResource(R.string.limit_samsung_hint))
            }

            // Интервал
            item {
                SectionTitle(stringResource(R.string.checks_interval))
                CHECK_INTERVALS_MIN.forEach { m ->
                    IntervalRow(minutes = m, isSelected = m == settings.intervalMin, onClick = { onInterval(m) })
                }
                Note(stringResource(R.string.checks_interval_hint))
            }

            // Опорные серверы
            item {
                HorizontalDivider(Modifier.padding(top = ULTRA_SECTION_GAP), color = MaterialTheme.colorScheme.outlineVariant)
                SectionTitle(stringResource(R.string.checks_base))
                Note(stringResource(R.string.checks_base_hint))
                if (settings.isAnyOn && state.servers.none { it.id in settings.baseIds }) {
                    Note(stringResource(R.string.checks_base_empty), MaterialTheme.colorScheme.error)
                }
            }
            items(state.servers, key = { "base_${it.id}" }) { s ->
                ServerCheckRow(s, isChecked = s.id in settings.baseIds, onChange = { v -> onBase(s.id, v) })
            }

            // Проверяемые серверы
            item {
                HorizontalDivider(Modifier.padding(top = ULTRA_SECTION_GAP), color = MaterialTheme.colorScheme.outlineVariant)
                SectionTitle(stringResource(R.string.checks_watched))
                Note(stringResource(R.string.checks_watched_hint))
                if (settings.isServersOn && state.servers.none { it.id in settings.watchedIds }) {
                    Note(stringResource(R.string.checks_watched_empty), MaterialTheme.colorScheme.error)
                }
            }
            items(state.servers, key = { "watched_${it.id}" }) { s ->
                ServerCheckRow(s, isChecked = s.id in settings.watchedIds, onChange = { v -> onWatched(s.id, v) })
            }
        }
    }
}

// Когда была последняя проверка и чем кончилась
@Composable
private fun LastCheck(state: ChecksUiState) {
    val check = state.checkState
    val time = check.lastTimeMillis
    if (time == null) {
        Note(stringResource(R.string.checks_last_none))
        return
    }

    fun names(ids: Set<String>) = state.servers.filter { it.id in ids && it.id in state.settings.watchedIds }.joinToString { it.name }

    val outcome = when (check.lastOutcome) {
        CheckOutcome.ONLINE -> R.string.outcome_online
        CheckOutcome.NO_INTERNET -> R.string.outcome_no_internet
        CheckOutcome.NETWORK_OFF -> R.string.outcome_network_off
        CheckOutcome.BLOCKED -> R.string.outcome_blocked
        CheckOutcome.UNVERIFIED -> R.string.outcome_unverified
        CheckOutcome.NO_BASE -> R.string.outcome_no_base
    }
    val isProblem = check.lastOutcome == CheckOutcome.NO_INTERNET ||
        check.lastOutcome == CheckOutcome.BLOCKED ||
        check.lastOutcome == CheckOutcome.NO_BASE
    Note(
        text = stringResource(R.string.checks_last, PingFormat.time(time), stringResource(outcome)),
        color = if (isProblem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )

    val down = names(check.serversDown.keys)
    if (down.isNotEmpty()) Note(stringResource(R.string.checks_last_down, down), MaterialTheme.colorScheme.error)
    val unverified = names(check.unverifiedIds)
    if (unverified.isNotEmpty()) Note(stringResource(R.string.checks_last_unverified, unverified))
}

// Ограничение Android: что не так, что выбрать в настройках и кнопка перехода туда
@Composable
private fun LimitCard(title: Int, hint: Int, onOpen: () -> Unit) {
    UltraCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ULTRA_SIDE_PADDING, vertical = ULTRA_ROW_VERTICAL_PADDING / 2),
    ) {
        Column(modifier = Modifier.padding(ULTRA_CARD_PADDING)) {
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
            )
            Text(
                text = stringResource(hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(ULTRA_ROW_VERTICAL_PADDING))
            UltraFilledTonalButton(onClick = onOpen) { Text(stringResource(R.string.limit_open)) }
        }
    }
}

@Composable
private fun IntervalRow(minutes: Int, isSelected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ULTRA_ROW_MIN_HEIGHT)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = ULTRA_SIDE_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = isSelected, onClick = null)
        Spacer(Modifier.width(ULTRA_ICON_TEXT_GAP))
        Text(
            text = if (minutes < 60) stringResource(R.string.interval_minutes, minutes) else stringResource(R.string.interval_hours, minutes / 60),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun ServerCheckRow(server: Server, isChecked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ULTRA_ROW_MIN_HEIGHT)
            .toggleable(value = isChecked, role = Role.Checkbox, onValueChange = onChange)
            .padding(horizontal = ULTRA_SIDE_PADDING, vertical = ULTRA_ROW_VERTICAL_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = isChecked, onCheckedChange = null)
        Spacer(Modifier.width(ULTRA_ICON_TEXT_GAP))
        Column {
            Text(text = server.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = server.host,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(
            start = ULTRA_SIDE_PADDING,
            end = ULTRA_SIDE_PADDING,
            top = ULTRA_SECTION_GAP,
            bottom = ULTRA_ROW_VERTICAL_PADDING / 2,
        ),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun Note(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = ULTRA_SIDE_PADDING, vertical = ULTRA_ROW_VERTICAL_PADDING / 2),
        style = MaterialTheme.typography.bodyMedium,
        color = color,
    )
}

@PreviewLightDark
@Composable
private fun ChecksScreenPreview() {
    UltraPingTheme {
        ChecksScreen(
            state = ChecksUiState(
                servers = PRESET_SERVERS,
                settings = CheckSettings(isInternetOn = true, isServersOn = true, watchedIds = setOf("github")),
                checkState = CheckState(
                    serversDown = mapOf("github" to 0L),
                    lastTimeMillis = System.currentTimeMillis(),
                    lastOutcome = CheckOutcome.ONLINE,
                ),
                isLoaded = true,
            ),
            limits = BackgroundLimits(isBatteryLimited = true, isSamsung = true),
            onBack = {},
            onInternet = {},
            onServers = {},
            onInterval = {},
            onRecovery = {},
            onBase = { _, _ -> },
            onWatched = { _, _ -> },
            onOpenNotificationSettings = {},
            onOpenAppSettings = {},
            onOpenPowerSaveSettings = {},
            onOpenDataSaverSettings = {},
        )
    }
}
