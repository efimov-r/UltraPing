/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import io.github.efimov_r.ultraping.data.Snapshot
import io.github.efimov_r.ultraping.data.UltraStore
import io.github.efimov_r.ultraping.data.WidgetTheme
import io.github.efimov_r.ultraping.data.forServers
import io.github.efimov_r.ultraping.util.ULog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

// Что видит виджет: последний результат, идёт ли обновление, тема из настроек
data class WidgetState(
    val snapshot: Snapshot?,
    val isRefreshing: Boolean,
    val theme: WidgetTheme,
)

object WidgetUtil {

    private const val REFRESH_STALE_MILLIS = 3 * 60 * 1000L // дольше обновление не идёт: процесс убили посреди замера

    // Порядок результатов — как в настройках
    fun state(context: Context): Flow<WidgetState> = combine(
        UltraStore.snapshot(context),
        UltraStore.servers(context),
        UltraStore.refreshStarted(context),
        UltraStore.widgetTheme(context),
    ) { snapshot, servers, started, theme ->
        WidgetState(
            snapshot = snapshot?.forServers(servers),
            isRefreshing = started != null && System.currentTimeMillis() - started < REFRESH_STALE_MILLIS,
            theme = theme,
        )
    }

    // Перерисовать все виджеты приложения сразу: AppWidgetManager отдаёт лаунчеру готовые RemoteViews.
    // Виджетов нет — ничего не делает
    suspend fun updateAllCatching(context: Context) {
        runCatching {
            val state = state(context).first()
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ListWidgetReceiver::class.java))
            manager.updateAppWidget(ids, ListWidget.views(context, state))
        }.onFailure { ex -> ULog.e("Виджеты не обновлены", ex) }
    }
}
