/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.window.Dialog
import io.github.efimov_r.ultraping.R
import io.github.efimov_r.ultraping.data.Server
import io.github.efimov_r.ultraping.ui.compose.UltraButton
import io.github.efimov_r.ultraping.ui.compose.UltraOutlinedButton
import io.github.efimov_r.ultraping.ui.theme.ULTRA_BUTTON_GAP
import io.github.efimov_r.ultraping.ui.theme.ULTRA_SECTION_GAP
import io.github.efimov_r.ultraping.ui.theme.ULTRA_SIDE_PADDING
import io.github.efimov_r.ultraping.ui.theme.UltraPingTheme

// Окно «Удалить сервер?»: название и адрес, «Отмена» и «Удалить». Удаление — сразу после подтверждения
@Composable
fun DeleteServerDialog(
    server: Server,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        DeleteServerContent(
            server = server,
            onConfirm = {
                onConfirm()
                onDismiss()
            },
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun DeleteServerContent(
    server: Server,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(modifier = Modifier.padding(ULTRA_SIDE_PADDING)) {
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

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ULTRA_BUTTON_GAP, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(ULTRA_BUTTON_GAP),
            ) {
                UltraOutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                UltraButton(onClick = onConfirm) { Text(stringResource(R.string.delete)) }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun DeleteServerPreview() {
    UltraPingTheme {
        DeleteServerContent(
            server = Server("custom_1", "Router", "192.168.1.1"),
            onConfirm = {},
            onDismiss = {},
        )
    }
}
