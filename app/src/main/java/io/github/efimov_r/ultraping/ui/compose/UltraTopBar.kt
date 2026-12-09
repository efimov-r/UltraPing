/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.ui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import io.github.efimov_r.ultraping.R
import io.github.efimov_r.ultraping.ui.theme.ULTRA_ICON_BUTTON_INSET
import io.github.efimov_r.ultraping.ui.theme.ULTRA_ICON_TEXT_GAP
import io.github.efimov_r.ultraping.ui.theme.ULTRA_SIDE_PADDING
import io.github.efimov_r.ultraping.ui.theme.ULTRA_TOP_BAR_HEIGHT

// Верхняя панель экрана: фон surfaceContainer до строки состояния, «←» (если onBack), заголовок, кнопки-значки справа
@Composable
fun UltraTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .height(ULTRA_TOP_BAR_HEIGHT)
            .padding(
                start = if (onBack == null) ULTRA_SIDE_PADDING else ULTRA_SIDE_PADDING - ULTRA_ICON_BUTTON_INSET,
                end = ULTRA_SIDE_PADDING - ULTRA_ICON_BUTTON_INSET,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            UltraIconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back))
            }
            Spacer(Modifier.width(ULTRA_ICON_TEXT_GAP - ULTRA_ICON_BUTTON_INSET))
        }

        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        actions()
    }
}