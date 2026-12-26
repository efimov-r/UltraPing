/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.ui.settings

import android.Manifest
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.efimov_r.ultraping.R
import io.github.efimov_r.ultraping.checks.BackgroundLimits
import io.github.efimov_r.ultraping.data.Backup
import io.github.efimov_r.ultraping.data.CheckSettings
import io.github.efimov_r.ultraping.data.PRESET_SERVERS
import io.github.efimov_r.ultraping.data.WidgetTheme
import io.github.efimov_r.ultraping.ui.compose.UltraButton
import io.github.efimov_r.ultraping.ui.compose.UltraFilledTonalButton
import io.github.efimov_r.ultraping.ui.compose.UltraOutlinedButton
import io.github.efimov_r.ultraping.ui.theme.ULTRA_BUTTON_GAP
import io.github.efimov_r.ultraping.ui.theme.ULTRA_SECTION_GAP
import io.github.efimov_r.ultraping.ui.theme.UltraPingTheme
import io.github.efimov_r.ultraping.util.ULog
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val MIME_ANY = "*/*" // не все файловые менеджеры и облака знают тип .json

// Окно резервной копии: выбор действия, подтверждение загрузки и итог — в одном окне
@Composable
fun BackupRoute(viewModel: BackupViewModel) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saveLauncher = rememberLauncherForActivityResult(CreateBackupFile()) { uri ->
        uri?.let(viewModel::save)
    }
    val loadLauncher = rememberLauncherForActivityResult(OpenBackupFile()) { uri ->
        uri?.let(viewModel::load)
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun launchPicker(launch: () -> Unit) {
        try {
            launch()
        } catch (ex: ActivityNotFoundException) {
            ULog.e("Окно выбора файла не открылось", ex)
        }
    }

    val current = state ?: return
    Dialog(onDismissRequest = viewModel::close) {
        when (current) {
            is BackupUiState.Menu -> MenuContent(
                isBusy = current.isBusy,
                onSave = { launchPicker { saveLauncher.launch(Backup.fileName()) } },
                onLoad = { launchPicker { loadLauncher.launch(arrayOf(MIME_ANY)) } },
                onDismiss = viewModel::close,
            )

            is BackupUiState.Confirm -> ConfirmContent(
                backup = current.backup,
                onConfirm = {
                    viewModel.restore(current.backup)
                    if (current.backup.checks.isAnyOn && BackgroundLimits.read(context).isNotificationsOff) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                onDismiss = viewModel::close,
            )

            is BackupUiState.Message -> MessageContent(
                text = current.arg?.let { stringResource(current.textId, it) } ?: stringResource(current.textId),
                onDismiss = viewModel::close,
            )
        }
    }
}

@Composable
private fun MenuContent(
    isBusy: Boolean,
    onSave: () -> Unit,
    onLoad: () -> Unit,
    onDismiss: () -> Unit,
) {
    DialogSurface {
        DialogText(title = stringResource(R.string.backup_title), text = stringResource(R.string.backup_hint))

        UltraFilledTonalButton(onClick = onSave, modifier = Modifier.fillMaxWidth(), enabled = !isBusy) {
            Icon(painterResource(R.drawable.ic_save), contentDescription = null)
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.backup_save))
        }
        Spacer(Modifier.height(ULTRA_BUTTON_GAP))
        UltraFilledTonalButton(onClick = onLoad, modifier = Modifier.fillMaxWidth(), enabled = !isBusy) {
            Icon(painterResource(R.drawable.ic_folder_open), contentDescription = null)
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.backup_load))
        }

        Spacer(Modifier.height(ULTRA_SECTION_GAP))

        DialogButtons {
            UltraOutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    }
}

@Composable
private fun ConfirmContent(
    backup: Backup,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).format(backup.createdAt.atZone(ZoneId.systemDefault()))

    DialogSurface {
        DialogText(
            title = stringResource(R.string.backup_confirm_title),
            text = stringResource(R.string.backup_confirm_message, backup.servers.size, date),
        )
        DialogButtons {
            UltraOutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            UltraButton(onClick = onConfirm) { Text(stringResource(R.string.backup_confirm)) }
        }
    }
}

@Composable
private fun MessageContent(text: String, onDismiss: () -> Unit) {
    DialogSurface {
        DialogText(title = stringResource(R.string.backup_title), text = text)
        DialogButtons {
            UltraButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) }
        }
    }
}

@Composable
private fun DialogText(title: String, text: String) {
    Text(text = title, style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(ULTRA_SECTION_GAP))
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(ULTRA_SECTION_GAP))
}

@PreviewLightDark
@Composable
private fun MenuPreview() {
    UltraPingTheme {
        MenuContent(isBusy = false, onSave = {}, onLoad = {}, onDismiss = {})
    }
}

@PreviewLightDark
@Composable
private fun ConfirmPreview() {
    UltraPingTheme {
        ConfirmContent(
            backup = Backup(Instant.now(), WidgetTheme.DEFAULT, PRESET_SERVERS, CheckSettings()),
            onConfirm = {},
            onDismiss = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun MessagePreview() {
    UltraPingTheme {
        MessageContent(text = stringResource(R.string.backup_error_server, "Router"), onDismiss = {})
    }
}
