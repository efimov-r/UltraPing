/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.data

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.github.efimov_r.ultraping.R

// Тема виджетов: выбирается в настройках, от темы устройства не зависит. Цвета — colors_widget.xml, фоны —
// drawable/widget_bg_*. id хранится в настройках: не менять
enum class WidgetTheme(
    val id: String,
    @param:StringRes val title: Int,
    @param:DrawableRes val widgetBackground: Int, // фон виджета со скруглением
    @param:ColorRes val background: Int, // для образца темы в настройках
    @param:ColorRes val text: Int,
    @param:ColorRes val textSecondary: Int,
    @param:ColorRes val accent: Int, // значок кнопки «обновить» и ключ VPN
    @param:ColorRes val button: Int, // круг под значком
    @param:ColorRes val pingGood: Int,
    @param:ColorRes val pingFair: Int,
    @param:ColorRes val pingBad: Int,
    @param:ColorRes val backgroundEnd: Int? = null, // есть — фон градиентом сверху вниз от background
) {
    LIGHT(
        id = "light",
        title = R.string.widget_theme_light,
        widgetBackground = R.drawable.widget_bg_light,
        background = R.color.widget_light_background,
        text = R.color.widget_light_text,
        textSecondary = R.color.widget_light_text_secondary,
        accent = R.color.widget_light_accent,
        button = R.color.widget_light_button,
        pingGood = R.color.widget_light_accent,
        pingFair = R.color.widget_light_ping_fair,
        pingBad = R.color.widget_light_ping_bad,
    ),
    SKY(
        id = "sky",
        title = R.string.widget_theme_sky,
        widgetBackground = R.drawable.widget_bg_sky,
        background = R.color.widget_sky_background,
        text = R.color.widget_sky_text,
        textSecondary = R.color.widget_sky_text_secondary,
        accent = R.color.widget_sky_accent,
        button = R.color.widget_sky_button,
        pingGood = R.color.widget_sky_ping_good,
        pingFair = R.color.widget_sky_ping_fair,
        pingBad = R.color.widget_sky_ping_bad,
        backgroundEnd = R.color.widget_sky_background_end,
    ),
    SLATE(
        id = "slate",
        title = R.string.widget_theme_slate,
        widgetBackground = R.drawable.widget_bg_slate,
        background = R.color.widget_slate_background,
        text = R.color.widget_slate_text,
        textSecondary = R.color.widget_slate_text_secondary,
        accent = R.color.widget_slate_accent,
        button = R.color.widget_slate_button,
        pingGood = R.color.widget_slate_accent,
        pingFair = R.color.widget_slate_ping_fair,
        pingBad = R.color.widget_slate_ping_bad,
    ),
    EMERALD(
        id = "emerald",
        title = R.string.widget_theme_emerald,
        widgetBackground = R.drawable.widget_bg_emerald,
        background = R.color.widget_emerald_background,
        text = R.color.widget_emerald_text,
        textSecondary = R.color.widget_emerald_text_secondary,
        accent = R.color.widget_emerald_accent,
        button = R.color.widget_emerald_button,
        pingGood = R.color.widget_emerald_accent,
        pingFair = R.color.widget_emerald_ping_fair,
        pingBad = R.color.widget_emerald_ping_bad,
    ),
    DARK(
        id = "dark",
        title = R.string.widget_theme_dark,
        widgetBackground = R.drawable.widget_bg_dark,
        background = R.color.widget_dark_background,
        text = R.color.widget_dark_text,
        textSecondary = R.color.widget_dark_text_secondary,
        accent = R.color.widget_dark_accent,
        button = R.color.widget_dark_button,
        pingGood = R.color.widget_dark_accent,
        pingFair = R.color.widget_dark_ping_fair,
        pingBad = R.color.widget_dark_ping_bad,
    );

    companion object {
        val DEFAULT = DARK

        fun fromId(id: String?): WidgetTheme = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}
