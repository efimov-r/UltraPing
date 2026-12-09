/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.ui.compose

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType

// Поле формы с рамкой, однострочное. Все текстовые поля — только через него, OutlinedTextField M3 напрямую не ставить.
// supportingText: null — строки нет, "" — пустая строка держит место под ошибку
@Composable
fun UltraTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    supportingText: String? = null,
    isError: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    isAutoCorrectEnabled: Boolean = true, // адрес, порт — false: клавиатура не правит
    imeAction: ImeAction = ImeAction.Default,
    onImeAction: (() -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = { Text(label) },
        placeholder = placeholder?.let { p -> { Text(p) } },
        supportingText = supportingText?.let { s -> { Text(s) } },
        isError = isError,
        keyboardOptions = KeyboardOptions(
            autoCorrectEnabled = isAutoCorrectEnabled,
            keyboardType = keyboardType,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(onAny = { onImeAction?.invoke() }),
        singleLine = true,
    )
}