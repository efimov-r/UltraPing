/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

// Приёмник виджета со списком: система просит нарисовать (виджет добавлен, лаунчер перезапущен, приложение
// обновлено) — рисуем все виджеты. Смену размера лаунчер отрабатывает сам: варианты макета на каждый размер у него
class ListWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync() // состояние читается из DataStore — дольше, чем живёт onReceive
        scope.launch {
            try {
                WidgetUtil.updateAllCatching(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
