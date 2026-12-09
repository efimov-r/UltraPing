/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import io.github.efimov_r.ultraping.R
import io.github.efimov_r.ultraping.ui.compose.ultraPressHighlight

// Общие значения дизайна — как в mftlrs. Литералами в коде не писать
val ULTRA_SIDE_PADDING = 24.dp // отступ содержимого от левого и правого края
val ULTRA_ROW_MIN_HEIGHT = 56.dp // строка в одну строку текста
val ULTRA_ROW_VERTICAL_PADDING = 12.dp // строка в две строки текста
val ULTRA_TOP_BAR_HEIGHT = 64.dp
val ULTRA_BUTTON_GAP = 8.dp
val ULTRA_ICON_TEXT_GAP = 16.dp
val ULTRA_ICON_BUTTON_INSET = 12.dp // кнопка-значок 48 dp, значок 24 dp: у края кнопку ставить на ULTRA_SIDE_PADDING − это
val ULTRA_SCREEN_BOTTOM_PADDING = 16.dp // под главной кнопкой экрана
val ULTRA_CARD_PADDING = 16.dp // внутри карточки
val ULTRA_SECTION_GAP = 16.dp // между блоками экрана

const val ULTRA_DISABLED_ALPHA = 0.38f

// Скругления — шкала M3; места берут MaterialTheme.shapes.*
private val SHAPES = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

// Волны (ripple) нет: clickable берёт подсветку из LocalIndication, кнопки M3 — только через обёртки UltraButtons.kt.
// Цвет текста и значков по умолчанию — onSurface: экраны рисуют фон через background(), не Surface, и без этого
// LocalContentColor остаётся чёрным — в тёмной теме текст сливается с фоном
@Composable
fun UltraPingTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(colorScheme = if (darkTheme) darkScheme() else lightScheme(), shapes = SHAPES) {
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onSurface,
            LocalIndication provides ultraPressHighlight(),
            LocalRippleConfiguration provides null,
            content = content,
        )
    }
}

@Composable
private fun lightScheme(): ColorScheme = lightColorScheme(
    primary = colorResource(R.color.ultraping_light_primary),
    onPrimary = colorResource(R.color.ultraping_light_on_primary),
    primaryContainer = colorResource(R.color.ultraping_light_primary_container),
    onPrimaryContainer = colorResource(R.color.ultraping_light_on_primary_container),
    inversePrimary = colorResource(R.color.ultraping_light_primary_inverse),
    secondary = colorResource(R.color.ultraping_light_secondary),
    onSecondary = colorResource(R.color.ultraping_light_on_secondary),
    secondaryContainer = colorResource(R.color.ultraping_light_secondary_container),
    onSecondaryContainer = colorResource(R.color.ultraping_light_on_secondary_container),
    tertiary = colorResource(R.color.ultraping_light_tertiary),
    onTertiary = colorResource(R.color.ultraping_light_on_tertiary),
    tertiaryContainer = colorResource(R.color.ultraping_light_tertiary_container),
    onTertiaryContainer = colorResource(R.color.ultraping_light_on_tertiary_container),
    background = colorResource(R.color.ultraping_light_background),
    onBackground = colorResource(R.color.ultraping_light_on_background),
    surface = colorResource(R.color.ultraping_light_surface),
    onSurface = colorResource(R.color.ultraping_light_on_surface),
    surfaceVariant = colorResource(R.color.ultraping_light_surface_variant),
    onSurfaceVariant = colorResource(R.color.ultraping_light_on_surface_variant),
    surfaceTint = colorResource(R.color.ultraping_light_primary),
    inverseSurface = colorResource(R.color.ultraping_light_surface_inverse),
    inverseOnSurface = colorResource(R.color.ultraping_light_on_surface_inverse),
    error = colorResource(R.color.ultraping_light_error),
    onError = colorResource(R.color.ultraping_light_on_error),
    errorContainer = colorResource(R.color.ultraping_light_error_container),
    onErrorContainer = colorResource(R.color.ultraping_light_on_error_container),
    outline = colorResource(R.color.ultraping_light_outline),
    outlineVariant = colorResource(R.color.ultraping_light_outline_variant),
    surfaceBright = colorResource(R.color.ultraping_light_surface_bright),
    surfaceDim = colorResource(R.color.ultraping_light_surface_dim),
    surfaceContainerLowest = colorResource(R.color.ultraping_light_surface_container_lowest),
    surfaceContainerLow = colorResource(R.color.ultraping_light_surface_container_low),
    surfaceContainer = colorResource(R.color.ultraping_light_surface_container),
    surfaceContainerHigh = colorResource(R.color.ultraping_light_surface_container_high),
    surfaceContainerHighest = colorResource(R.color.ultraping_light_surface_container_highest),
)

@Composable
private fun darkScheme(): ColorScheme = darkColorScheme(
    primary = colorResource(R.color.ultraping_dark_primary),
    onPrimary = colorResource(R.color.ultraping_dark_on_primary),
    primaryContainer = colorResource(R.color.ultraping_dark_primary_container),
    onPrimaryContainer = colorResource(R.color.ultraping_dark_on_primary_container),
    inversePrimary = colorResource(R.color.ultraping_dark_primary_inverse),
    secondary = colorResource(R.color.ultraping_dark_secondary),
    onSecondary = colorResource(R.color.ultraping_dark_on_secondary),
    secondaryContainer = colorResource(R.color.ultraping_dark_secondary_container),
    onSecondaryContainer = colorResource(R.color.ultraping_dark_on_secondary_container),
    tertiary = colorResource(R.color.ultraping_dark_tertiary),
    onTertiary = colorResource(R.color.ultraping_dark_on_tertiary),
    tertiaryContainer = colorResource(R.color.ultraping_dark_tertiary_container),
    onTertiaryContainer = colorResource(R.color.ultraping_dark_on_tertiary_container),
    background = colorResource(R.color.ultraping_dark_background),
    onBackground = colorResource(R.color.ultraping_dark_on_background),
    surface = colorResource(R.color.ultraping_dark_surface),
    onSurface = colorResource(R.color.ultraping_dark_on_surface),
    surfaceVariant = colorResource(R.color.ultraping_dark_surface_variant),
    onSurfaceVariant = colorResource(R.color.ultraping_dark_on_surface_variant),
    surfaceTint = colorResource(R.color.ultraping_dark_primary),
    inverseSurface = colorResource(R.color.ultraping_dark_surface_inverse),
    inverseOnSurface = colorResource(R.color.ultraping_dark_on_surface_inverse),
    error = colorResource(R.color.ultraping_dark_error),
    onError = colorResource(R.color.ultraping_dark_on_error),
    errorContainer = colorResource(R.color.ultraping_dark_error_container),
    onErrorContainer = colorResource(R.color.ultraping_dark_on_error_container),
    outline = colorResource(R.color.ultraping_dark_outline),
    outlineVariant = colorResource(R.color.ultraping_dark_outline_variant),
    surfaceBright = colorResource(R.color.ultraping_dark_surface_bright),
    surfaceDim = colorResource(R.color.ultraping_dark_surface_dim),
    surfaceContainerLowest = colorResource(R.color.ultraping_dark_surface_container_lowest),
    surfaceContainerLow = colorResource(R.color.ultraping_dark_surface_container_low),
    surfaceContainer = colorResource(R.color.ultraping_dark_surface_container),
    surfaceContainerHigh = colorResource(R.color.ultraping_dark_surface_container_high),
    surfaceContainerHighest = colorResource(R.color.ultraping_dark_surface_container_highest),
)