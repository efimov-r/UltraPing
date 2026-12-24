/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.checks

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import io.github.efimov_r.ultraping.MainActivity
import io.github.efimov_r.ultraping.R
import io.github.efimov_r.ultraping.data.NetworkType
import io.github.efimov_r.ultraping.util.PingFormat

// Уведомления о сбоях и восстановлении. Каналов два: звук и важность каждого настраиваются в Android
object CheckNotifier {

    private const val CHANNEL_PROBLEMS = "problems"
    private const val CHANNEL_RECOVERY = "recovery"

    private const val ID_INTERNET_DOWN = 2 // 1 — RefreshService
    private const val ID_SERVERS_DOWN = 3
    private const val ID_INTERNET_UP = 4
    private const val ID_SERVERS_UP = 5

    fun showInternetDown(context: Context, network: NetworkType, isVpn: Boolean) {
        val text = when {
            isVpn -> R.string.notification_internet_down_vpn
            network == NetworkType.WIFI -> R.string.notification_internet_down_wifi
            network == NetworkType.CELLULAR -> R.string.notification_internet_down_cellular
            network == NetworkType.NONE -> R.string.notification_internet_down_none
            else -> R.string.notification_internet_down_other
        }
        manager(context).cancel(ID_INTERNET_UP)
        show(context, ID_INTERNET_DOWN, CHANNEL_PROBLEMS, context.getString(R.string.notification_internet_down), context.getString(text))
    }

    fun cancelInternetDown(context: Context) = manager(context).cancel(ID_INTERNET_DOWN)

    fun showInternetUp(context: Context, since: Long) {
        val text = context.getString(R.string.notification_problem_since, PingFormat.time(since))
        show(context, ID_INTERNET_UP, CHANNEL_RECOVERY, context.getString(R.string.notification_internet_up), text)
    }

    // isSilent: список только сократился — обновить без звука
    fun showServersDown(context: Context, names: List<String>, isSilent: Boolean) {
        manager(context).cancel(ID_SERVERS_UP)
        show(context, ID_SERVERS_DOWN, CHANNEL_PROBLEMS, context.getString(R.string.notification_servers_down), names.joinToString(), isSilent)
    }

    fun cancelServersDown(context: Context) = manager(context).cancel(ID_SERVERS_DOWN)

    fun showServersUp(context: Context, names: List<String>, since: Long) {
        val text = names.joinToString() + "\n" + context.getString(R.string.notification_problem_since, PingFormat.time(since))
        show(context, ID_SERVERS_UP, CHANNEL_RECOVERY, context.getString(R.string.notification_servers_up), text)
    }

    private fun show(context: Context, id: Int, channelId: String, title: String, text: String, isSilent: Boolean = false) {
        val manager = manager(context)
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(
                    CHANNEL_PROBLEMS,
                    context.getString(R.string.notification_channel_problems),
                    NotificationManager.IMPORTANCE_HIGH,
                ),
                NotificationChannel(
                    CHANNEL_RECOVERY,
                    context.getString(R.string.notification_channel_recovery),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ),
            )
        )

        val intent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val notification = Notification.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_wifi)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE))
            .setOnlyAlertOnce(isSilent)
            .setAutoCancel(true)
            .build()
        manager.notify(id, notification) // уведомления запрещены — Android промолчит, экран «Уведомления» об этом скажет
    }

    private fun manager(context: Context): NotificationManager = context.getSystemService(NotificationManager::class.java)
}
