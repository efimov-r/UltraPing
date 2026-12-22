/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.widget

import android.content.Context
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import io.github.efimov_r.ultraping.R
import io.github.efimov_r.ultraping.data.NetworkType
import io.github.efimov_r.ultraping.data.Snapshot
import io.github.efimov_r.ultraping.util.CountryUtil
import io.github.efimov_r.ultraping.util.PingFormat
import kotlin.math.max

// Виджет со списком серверов (макет widget_list): сверху ключ VPN, IP, страна, время замера и состояние каналов
// IPv4 и IPv6, справа кнопка «обновить», ниже подписи колонок и у каждого сервера пинг и время до первого байта
// в порядке из настроек. Без прокрутки: серверов столько, сколько помещается по высоте.
// Лаунчеру — по варианту на каждое число строк 1…MAX_ROWS и каждую ширину, он сам берёт наибольший подходящий,
// в том числе при изменении размера. Макет у всех вариантов один, всё прижато к верху — при смене размера ничего
// не сдвигается, меняется только число строк и колонка IPv6:
// - от WIDE_WIDTH (обычно 3 ячейки и больше) — колонки IPv4 и IPv6; уже — только IPv4
object ListWidget {

    private const val MIN_WIDTH = 200f // minResizeWidth из widget_list_info
    private const val MIN_HEIGHT = 40f // minResizeHeight из widget_list_info: одна строка — при любой высоте
    private const val WIDE_WIDTH = 260f // отступы, две колонки по 84 dp и хотя бы 56 dp названию; 3 ячейки на S24 Ultra — 294
    private const val MAX_ROWS = 8 // вариантов в карте размеров не больше 16: по 8 на ширину

    // Высоты частей макета в dp — как в widget_list; текст растёт с масштабом шрифта
    private const val PADDING_TOP = 10f
    private const val PADDING_BOTTOM = 6f
    private const val BUTTON = 48f // кнопка «обновить» — шапка не ниже неё
    private const val COLUMNS_GAP = 4f // отступ над подписями колонок
    private const val ROW_PADDING = 16f // сверху и снизу у строки по 8
    private const val LINE = 1.4f // высота строки текста с отступами шрифта, в долях его размера: на Samsung ~1,35
    private const val TITLE_SP = 17f
    private const val DETAILS_SP = 14f
    private const val ROW_SP = 16f
    private const val COLUMNS_SP = 12f

    fun views(context: Context, state: WidgetState): RemoteViews {
        val sizes = mutableMapOf<SizeF, RemoteViews>()
        for (rows in 1..MAX_ROWS) {
            val height = if (rows == 1) MIN_HEIGHT else height(context, rows)
            sizes[SizeF(MIN_WIDTH, height)] = views(context, state, rows, showV6 = false)
            sizes[SizeF(WIDE_WIDTH, height)] = views(context, state, rows, showV6 = true)
        }
        return RemoteViews(sizes)
    }

    // Высота виджета, в которую rows строк помещаются целиком
    private fun height(context: Context, rows: Int): Float {
        val scale = context.resources.configuration.fontScale
        val header = max(BUTTON, (TITLE_SP + DETAILS_SP) * LINE * scale)
        val columns = COLUMNS_GAP + COLUMNS_SP * LINE * scale
        val row = ROW_PADDING + ROW_SP * LINE * scale
        return PADDING_TOP + header + columns + rows * row + PADDING_BOTTOM
    }

    private fun views(context: Context, state: WidgetState, rows: Int, showV6: Boolean): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_list).apply {
            bindHeader(this, context, state)

            val snapshot = state.snapshot
            val results = snapshot?.results.orEmpty()
            setViewVisibility(R.id.empty, if (snapshot != null && results.isEmpty()) View.VISIBLE else View.GONE)
            setTextColor(R.id.empty, context.getColor(state.theme.textSecondary))
            WidgetViews.bindColumns(this, context, state.theme, isVisible = results.isNotEmpty(), showV6 = showV6)

            removeAllViews(R.id.rows)
            if (snapshot == null) return@apply
            results.take(rows).forEach { r ->
                val item = RemoteViews(context.packageName, R.layout.widget_list_item)
                WidgetViews.bindServer(item, context, state.theme, r, snapshot.isVpn, showV6)
                addView(R.id.rows, item)
            }
        }

    // Значок сети, ключ VPN, флаг (страны по IPv4 и IPv6 разные — два флага) и IP; ниже страна, время замера и каналы;
    // справа кнопка. Сети при замере не было — «Нет сети» и время
    private fun bindHeader(views: RemoteViews, context: Context, state: WidgetState) {
        val theme = state.theme
        val snapshot = state.snapshot

        WidgetViews.bindFrame(views, context, theme, state.isRefreshing)
        WidgetViews.bindNetwork(views, context, theme, snapshot)

        views.setTextViewText(
            R.id.title,
            when {
                snapshot == null -> context.getString(R.string.app_name)
                snapshot.network == NetworkType.NONE -> context.getString(R.string.network_none)
                else -> WidgetViews.ipLine(context, snapshot)
            },
        )
        views.setTextColor(R.id.title, context.getColor(theme.text))
        views.setTextViewText(
            R.id.details,
            when {
                state.isRefreshing -> context.getString(R.string.refreshing)
                snapshot == null -> context.getString(R.string.widget_tap_to_refresh)
                else -> headerDetails(context, snapshot)
            },
        )
        views.setTextColor(R.id.details, context.getColor(theme.textSecondary))
    }

    // «Грузия · 14:32 · v4 ✓ v6 ✗»; сети не было — только время
    private fun headerDetails(context: Context, snapshot: Snapshot): String {
        if (snapshot.network == NetworkType.NONE) return PingFormat.time(snapshot.timeMillis)
        val code = (snapshot.ipv4 ?: snapshot.ipv6)?.countryCode
        val channels = context.getString(
            R.string.widget_channels,
            PingFormat.channelMark(snapshot.ipv4Status),
            PingFormat.channelMark(snapshot.ipv6Status),
        )
        return listOfNotNull(code?.let(CountryUtil::name), PingFormat.time(snapshot.timeMillis), channels).joinToString(" · ")
    }
}
