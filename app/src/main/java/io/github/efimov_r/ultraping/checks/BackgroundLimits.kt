/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.checks

import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.net.toUri
import io.github.efimov_r.ultraping.util.ULog

// Что в настройках Android мешает проверкам и уведомлениям
data class BackgroundLimits(
    val isNotificationsOff: Boolean = false,
    val isBatteryLimited: Boolean = false, // батарея приложения не в режиме «Без ограничений»
    val isPowerSaveOn: Boolean = false, // общий режим энергосбережения
    val isDataSaverOn: Boolean = false, // «Экономия трафика» закрывает приложению фоновую сеть
    val isSamsung: Boolean = false, // свой список спящих приложений, прочитать его нельзя
) {
    val isEnergyOk: Boolean get() = !isBatteryLimited && !isPowerSaveOn && !isDataSaverOn

    companion object {

        fun read(context: Context): BackgroundLimits {
            val power = context.getSystemService(PowerManager::class.java)
            val isBackgroundRestricted = context.getSystemService(ActivityManager::class.java).isBackgroundRestricted
            val restrictStatus = context.getSystemService(ConnectivityManager::class.java).restrictBackgroundStatus
            return BackgroundLimits(
                isNotificationsOff = !context.getSystemService(NotificationManager::class.java).areNotificationsEnabled(),
                isBatteryLimited = isBackgroundRestricted || !power.isIgnoringBatteryOptimizations(context.packageName),
                isPowerSaveOn = power.isPowerSaveMode,
                isDataSaverOn = restrictStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED,
                isSamsung = Build.MANUFACTURER.equals("samsung", ignoreCase = true),
            )
        }

        fun openNotificationSettings(context: Context) = open(
            context,
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
        )

        fun openAppSettings(context: Context) = open(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri(context)))

        fun openPowerSaveSettings(context: Context) = open(context, Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))

        fun openDataSaverSettings(context: Context) =
            open(context, Intent(Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS, packageUri(context)))

        private fun packageUri(context: Context) = "package:${context.packageName}".toUri()

        // Такого экрана нет в прошивке — общие настройки
        private fun open(context: Context, intent: Intent) {
            runCatching { context.startActivity(intent) }.onFailure { ex ->
                ULog.w("Экран настроек не открылся: ${intent.action}", ex)
                runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
            }
        }
    }
}
