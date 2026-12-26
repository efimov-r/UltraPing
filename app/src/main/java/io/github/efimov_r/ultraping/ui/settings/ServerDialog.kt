/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.window.Dialog
import io.github.efimov_r.ultraping.R
import io.github.efimov_r.ultraping.data.Server
import io.github.efimov_r.ultraping.ui.compose.UltraButton
import io.github.efimov_r.ultraping.ui.compose.UltraIconButton
import io.github.efimov_r.ultraping.ui.compose.UltraOutlinedButton
import io.github.efimov_r.ultraping.ui.compose.UltraTextField
import io.github.efimov_r.ultraping.ui.theme.ULTRA_BUTTON_GAP
import io.github.efimov_r.ultraping.ui.theme.ULTRA_SECTION_GAP
import io.github.efimov_r.ultraping.ui.theme.ULTRA_SIDE_PADDING
import io.github.efimov_r.ultraping.ui.theme.UltraPingTheme

// Окно сервера: server = null — «Новый сервер», иначе «Сервер» с заполненными адресом и названием и корзиной у
// заголовка. Корзина переключает то же окно на подтверждение удаления — окно на окне не открывается.
// onSave возвращает ошибку адреса или null — тогда окно закрывается
@Composable
fun ServerDialog(
    server: Server?,
    onSave: (name: String, host: String) -> Int?,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        var host by rememberSaveable { mutableStateOf(server?.host.orEmpty()) }
        var name by rememberSaveable { mutableStateOf(server?.name?.takeIf { it != server.host }.orEmpty()) }
        var error by rememberSaveable { mutableStateOf<Int?>(null) }
        var isConfirmingDelete by rememberSaveable { mutableStateOf(false) }

        if (server != null && isConfirmingDelete) {
            DeleteConfirmContent(
                server = server,
                onConfirm = {
                    onDelete()
                    onDismiss()
                },
                onCancel = { isConfirmingDelete = false },
            )
            return@Dialog
        }

        ServerContent(
            isNew = server == null,
            host = host,
            name = name,
            error = error,
            onHostChange = { v ->
                host = v
                error = null
            },
            onNameChange = { v -> name = v },
            onSave = {
                error = onSave(name, host)
                if (error == null) onDismiss()
            },
            onDelete = { isConfirmingDelete = true },
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun ServerContent(
    isNew: Boolean,
    host: String,
    name: String,
    @StringRes error: Int?,
    onHostChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val hostFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) { if (isNew) runCatching { hostFocus.requestFocus() } }

    DialogSurface {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(if (isNew) R.string.add_server_title else R.string.server_title),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineSmall,
            )
            if (!isNew) {
                UltraIconButton(onClick = onDelete) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = stringResource(R.string.delete),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        Spacer(Modifier.height(ULTRA_SECTION_GAP))

        UltraTextField(
            value = host,
            onValueChange = onHostChange,
            label = stringResource(R.string.server_host),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(hostFocus),
            placeholder = stringResource(R.string.server_host_hint),
            supportingText = error?.let { stringResource(it) } ?: "",
            isError = error != null,
            keyboardType = KeyboardType.Uri,
            isAutoCorrectEnabled = false,
            imeAction = ImeAction.Next,
        )
        UltraTextField(
            value = name,
            onValueChange = onNameChange,
            label = stringResource(R.string.server_name),
            modifier = Modifier.fillMaxWidth(),
            placeholder = stringResource(R.string.server_name_hint),
            imeAction = ImeAction.Done,
            onImeAction = onSave,
        )

        Spacer(Modifier.height(ULTRA_SECTION_GAP))

        DialogButtons {
            UltraOutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            UltraButton(onClick = onSave) { Text(stringResource(if (isNew) R.string.add else R.string.save)) }
        }
    }
}

// «Удалить сервер?»: название и адрес; «Отмена» — назад к серверу
@Composable
private fun DeleteConfirmContent(
    server: Server,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    DialogSurface {
        Text(text = stringResource(R.string.delete_server_title), style = MaterialTheme.typography.headlineSmall)

        Spacer(Modifier.height(ULTRA_SECTION_GAP))

        Text(
            text = if (server.name == server.host) {
                stringResource(R.string.delete_server_message_host, server.host)
            } else {
                stringResource(R.string.delete_server_message, server.name, server.host)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(ULTRA_SECTION_GAP))

        DialogButtons {
            UltraOutlinedButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
            UltraButton(onClick = onConfirm) { Text(stringResource(R.string.delete)) }
        }
    }
}

@Composable
internal fun DialogSurface(content: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(modifier = Modifier.padding(ULTRA_SIDE_PADDING)) { content() }
    }
}

@Composable
internal fun DialogButtons(content: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ULTRA_BUTTON_GAP, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(ULTRA_BUTTON_GAP),
    ) { content() }
}

@PreviewLightDark
@Composable
private fun NewServerPreview() {
    UltraPingTheme {
        ServerContent(
            isNew = true,
            host = "example.com",
            name = "",
            error = null,
            onHostChange = {},
            onNameChange = {},
            onSave = {},
            onDelete = {},
            onDismiss = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun EditServerPreview() {
    UltraPingTheme {
        ServerContent(
            isNew = false,
            host = "ya.ru",
            name = "Yandex",
            error = R.string.error_host_duplicate,
            onHostChange = {},
            onNameChange = {},
            onSave = {},
            onDelete = {},
            onDismiss = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun DeleteConfirmPreview() {
    UltraPingTheme {
        DeleteConfirmContent(
            server = Server("custom_1", "Router", "192.168.1.1"),
            onConfirm = {},
            onCancel = {},
        )
    }
}
