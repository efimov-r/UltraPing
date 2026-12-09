/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.ui.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import io.github.efimov_r.ultraping.ui.theme.ULTRA_ICON_TEXT_GAP
import io.github.efimov_r.ultraping.ui.theme.ULTRA_ROW_MIN_HEIGHT
import io.github.efimov_r.ultraping.ui.theme.ULTRA_ROW_VERTICAL_PADDING
import io.github.efimov_r.ultraping.ui.theme.ULTRA_SIDE_PADDING

// Переключатель с подписью, как MftlrsSwitchRow: нажимается вся строка, текст слева, Switch справа.
// supportingText — вторая строка; trailing — кнопки между текстом и переключателем (удалить)
@Composable
fun UltraSwitchRow(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ULTRA_ROW_MIN_HEIGHT)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(
                horizontal = ULTRA_SIDE_PADDING,
                vertical = if (supportingText != null) ULTRA_ROW_VERTICAL_PADDING else ULTRA_ROW_VERTICAL_PADDING / 2,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = text, style = MaterialTheme.typography.bodyLarge)
            supportingText?.let { s ->
                Text(
                    text = s,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        trailing()

        Spacer(Modifier.width(ULTRA_ICON_TEXT_GAP))
        Switch(checked = checked, onCheckedChange = null)
    }
}