/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.view.View
import android.widget.RemoteViews
import io.github.efimov_r.ultraping.R
import io.github.efimov_r.ultraping.data.ChannelPing
import io.github.efimov_r.ultraping.data.NetworkType
import io.github.efimov_r.ultraping.data.PingResult
import io.github.efimov_r.ultraping.data.Snapshot
import io.github.efimov_r.ultraping.data.WidgetTheme
import io.github.efimov_r.ultraping.util.PingFormat

// Части виджета: фон и кнопка «обновить», ключ VPN, подписи колонок, строки серверов. Цвета — из темы виджетов
// (настройки), не из темы устройства. Макеты постоянные, меняются только тексты, цвета и видимость
internal object WidgetViews {

    // Фон темы и кнопка: круг цвета темы, значок или индикатор во время замера. Кнопка — единственное, что
    // нажимается; запускает службу переднего плана, её запускает лаунчер
    fun bindFrame(views: RemoteViews, context: Context, theme: WidgetTheme, isRefreshing: Boolean) {
        val accent = context.getColor(theme.accent)
        views.setInt(android.R.id.background, "setBackgroundResource", theme.widgetBackground)
        views.setColorStateList(R.id.refresh, "setBackgroundTintList", ColorStateList.valueOf(context.getColor(theme.button)))
        views.setInt(R.id.refresh_icon, "setColorFilter", accent)
        views.setColorStateList(R.id.refresh_progress, "setIndeterminateTintList", ColorStateList.valueOf(accent))
        views.setViewVisibility(R.id.refresh_icon, if (isRefreshing) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.refresh_progress, if (isRefreshing) View.VISIBLE else View.GONE)
        views.setOnClickPendingIntent(R.id.refresh, refreshIntent(context))
    }

    // Значок сети замера — Wi-Fi или мобильная — и ключ, если шёл через VPN. Замера не было, сети не было или она
    // другая (Ethernet) — без значка сети
    fun bindNetwork(views: RemoteViews, context: Context, theme: WidgetTheme, snapshot: Snapshot?) {
        val accent = context.getColor(theme.accent)
        val network = snapshot?.network
        val icon = when (network) {
            NetworkType.WIFI -> R.drawable.ic_wifi
            NetworkType.CELLULAR -> R.drawable.ic_cellular
            else -> null
        }
        views.setViewVisibility(R.id.network, if (icon != null) View.VISIBLE else View.GONE)
        if (network != null && icon != null) {
            views.setImageViewResource(R.id.network, icon)
            views.setContentDescription(R.id.network, context.getString(PingFormat.networkName(network)))
        }
        views.setInt(R.id.network, "setColorFilter", accent)

        views.setViewVisibility(R.id.vpn, if (snapshot?.isVpn == true) View.VISIBLE else View.GONE)
        views.setInt(R.id.vpn, "setColorFilter", accent)
    }

    // Подписи колонок IPv4 и IPv6; showV6 = false — только IPv4
    fun bindColumns(views: RemoteViews, context: Context, theme: WidgetTheme, isVisible: Boolean, showV6: Boolean) {
        views.setViewVisibility(R.id.columns, if (isVisible) View.VISIBLE else View.INVISIBLE)
        views.setViewVisibility(R.id.column_v6, if (showV6) View.VISIBLE else View.GONE)
        views.setTextColor(R.id.column_v4, context.getColor(theme.textSecondary))
        views.setTextColor(R.id.column_v6, context.getColor(theme.textSecondary))
    }

    // Строка сервера: название и колонки IPv4 и IPv6; showV6 = false — только IPv4
    fun bindServer(views: RemoteViews, context: Context, theme: WidgetTheme, result: PingResult, isVpn: Boolean, showV6: Boolean) {
        views.setTextViewText(R.id.server_name, result.name)
        views.setTextColor(R.id.server_name, context.getColor(theme.text))
        bindChannel(views, R.id.server_v4, context, theme, result.v4, isVpn)
        bindChannel(views, R.id.server_v6, context, theme, result.v6, isVpn)
        views.setViewVisibility(R.id.server_v6, if (showV6) View.VISIBLE else View.GONE)
    }

    // «пинг/до первого байта»; цвет — по значению, которому верить (под VPN — по второму). У сервера нет адреса канала
    // или имя не разрешилось — прочерк цветом второстепенного текста: «имя не найдено» в колонку не влезет, оно видно
    // в приложении
    private fun bindChannel(views: RemoteViews, viewId: Int, context: Context, theme: WidgetTheme, channel: ChannelPing?, isVpn: Boolean) {
        if (channel == null) {
            views.setTextViewText(viewId, PingFormat.NO_VALUE)
            views.setTextColor(viewId, context.getColor(theme.textSecondary))
            return
        }
        views.setTextViewText(viewId, PingFormat.channelValue(context.resources, channel))
        views.setTextColor(viewId, pingColor(context, theme, PingFormat.mainQuality(channel, isVpn)))
    }

    private fun pingColor(context: Context, theme: WidgetTheme, quality: PingFormat.Quality): Int = context.getColor(
        when (quality) {
            PingFormat.Quality.GOOD -> theme.pingGood
            PingFormat.Quality.FAIR -> theme.pingFair
            PingFormat.Quality.BAD -> theme.pingBad
        }
    )

    // Флаг (страны по IPv4 и IPv6 разные — два флага) и IPv4, нет его — IPv6
    fun ipLine(context: Context, snapshot: Snapshot): String =
        PingFormat.ipWithFlags(snapshot) ?: context.getString(R.string.widget_ip_unknown)

    private fun refreshIntent(context: Context): PendingIntent = PendingIntent.getForegroundService(
        context,
        0,
        Intent(context, RefreshService::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
