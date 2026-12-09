/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.ui.settings

import androidx.annotation.StringRes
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.window.Dialog
import io.github.efimov_r.ultraping.R
import io.github.efimov_r.ultraping.ui.compose.UltraButton
import io.github.efimov_r.ultraping.ui.compose.UltraOutlinedButton
import io.github.efimov_r.ultraping.ui.compose.UltraTextField
import io.github.efimov_r.ultraping.ui.theme.ULTRA_BUTTON_GAP
import io.github.efimov_r.ultraping.ui.theme.ULTRA_SECTION_GAP
import io.github.efimov_r.ultraping.ui.theme.ULTRA_SIDE_PADDING
import io.github.efimov_r.ultraping.ui.theme.UltraPingTheme

// Окно «Новый сервер»: адрес (в фокусе) и название. onAdd возвращает ошибку адреса или null — тогда окно закрывается
@Composable
fun AddServerDialog(
    onAdd: (name: String, host: String) -> Int?,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        var host by rememberSaveable { mutableStateOf("") }
        var name by rememberSaveable { mutableStateOf("") }
        var error by rememberSaveable { mutableStateOf<Int?>(null) }

        fun confirm() {
            error = onAdd(name, host)
            if (error == null) onDismiss()
        }

        AddServerContent(
            host = host,
            name = name,
            error = error,
            onHostChange = { v ->
                host = v
                error = null
            },
            onNameChange = { v -> name = v },
            onConfirm = ::confirm,
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun AddServerContent(
    host: String,
    name: String,
    @StringRes error: Int?,
    onHostChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val hostFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) { runCatching { hostFocus.requestFocus() } }

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(modifier = Modifier.padding(ULTRA_SIDE_PADDING)) {
            Text(text = stringResource(R.string.add_server_title), style = MaterialTheme.typography.headlineSmall)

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
                onImeAction = onConfirm,
            )

            Spacer(Modifier.height(ULTRA_SECTION_GAP))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ULTRA_BUTTON_GAP, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(ULTRA_BUTTON_GAP),
            ) {
                UltraOutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                UltraButton(onClick = onConfirm) { Text(stringResource(R.string.add)) }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun AddServerPreview() {
    UltraPingTheme {
        AddServerContent(
            host = "example.com",
            name = "",
            error = null,
            onHostChange = {},
            onNameChange = {},
            onConfirm = {},
            onDismiss = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun AddServerErrorPreview() {
    UltraPingTheme {
        AddServerContent(
            host = "ya.ru",
            name = "",
            error = R.string.error_host_duplicate,
            onHostChange = {},
            onNameChange = {},
            onConfirm = {},
            onDismiss = {},
        )
    }
}