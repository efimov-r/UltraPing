/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.widget

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import io.github.efimov_r.ultraping.R
import io.github.efimov_r.ultraping.usecases.RefreshUseCase
import io.github.efimov_r.ultraping.util.ULog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

// Обновление по нажатию на виджет. Служба переднего плана с типом shortService — только на время замера, потом
// останавливается сама. Запускает её лаунчер по PendingIntent кнопки виджета (WidgetViews.bindFrame), поэтому запуск из фона
// разрешён. Уведомление система показывает через ~10 с — замер обычно успевает раньше
class RefreshService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, createNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE)

        if (job?.isActive == true) { // второе нажатие во время замера
            ULog.i("Нажатие во время замера — пропущено")
            return START_NOT_STICKY
        }
        job = scope.launch {
            ULog.i("Обновление с виджета")
            runCatching { RefreshUseCase(this@RefreshService)() }.onFailure { ex -> ULog.e("Обновление с виджета не удалось", ex) }
            stopSelf()
        }
        return START_NOT_STICKY
    }

    // Лимит shortService (~3 мин) вышел: остановиться сразу, иначе система завершит приложение с ошибкой
    @Deprecated("Android 15+ вызывает onTimeout(startId, fgsType)")
    override fun onTimeout(startId: Int) {
        ULog.w("shortService: время вышло")
        stopSelf()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        ULog.w("shortService: время вышло")
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun createNotification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.notification_channel_refresh), NotificationManager.IMPORTANCE_MIN)
        )

        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_refresh)
            .setContentTitle(getString(R.string.notification_refreshing))
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "refresh"
        private const val NOTIFICATION_ID = 1
    }
}