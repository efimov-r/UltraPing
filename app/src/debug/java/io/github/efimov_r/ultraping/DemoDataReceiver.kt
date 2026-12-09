/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.efimov_r.ultraping.data.ChannelPing
import io.github.efimov_r.ultraping.data.ChannelStatus
import io.github.efimov_r.ultraping.data.IpInfo
import io.github.efimov_r.ultraping.data.NetworkType
import io.github.efimov_r.ultraping.data.PingMethod
import io.github.efimov_r.ultraping.data.PingResult
import io.github.efimov_r.ultraping.data.Snapshot
import io.github.efimov_r.ultraping.data.UltraStore
import io.github.efimov_r.ultraping.data.WidgetTheme
import io.github.efimov_r.ultraping.widget.WidgetUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

// Только в отладочной сборке: вымышленный замер для скриншотов, без настоящих адресов. IP — из диапазонов для
// документации (203.0.113.0/24, 2001:db8::/32). Запуск:
// adb shell am broadcast -a io.github.efimov_r.ultraping.DEMO -n io.github.efimov_r.ultraping.debug/io.github.efimov_r.ultraping.DemoDataReceiver [--es theme sky]
class DemoDataReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val theme = intent.getStringExtra(EXTRA_THEME)?.let(WidgetTheme::fromId)
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                theme?.let { UltraStore.setWidgetTheme(app, it) }
                UltraStore.saveSnapshot(app, demoSnapshot())
                WidgetUtil.updateAllCatching(app)
            } finally {
                pending.finish()
            }
        }
    }

    private fun demoSnapshot() = Snapshot(
        timeMillis = System.currentTimeMillis(),
        ipv4 = IpInfo("203.0.113.7", "DE"),
        ipv6 = IpInfo("2001:db8:85a3::7334", "DE"),
        ipv4Status = ChannelStatus.OK,
        ipv6Status = ChannelStatus.OK,
        results = listOf(
            PingResult("yandex", "Yandex", "ya.ru", channel("198.51.100.10", 64, 131), channel("2001:db8::10", 70, 142)),
            PingResult("yandex_dns", "Yandex DNS", "77.88.8.8", channel("77.88.8.8", 58, 120), null),
            PingResult("google", "Google", "google.com", channel("198.51.100.20", 18, 41), channel("2001:db8::20", 21, 45)),
            PingResult("google_dns", "Google DNS", "8.8.8.8", channel("8.8.8.8", 12, 30), null),
            PingResult("cloudflare", "Cloudflare", "1.1.1.1", channel("1.1.1.1", 9, 22), null),
            PingResult("github", "GitHub", "github.com", channel("198.51.100.30", 96, 205, lost = 1), null),
        ),
        isVpn = false,
        network = NetworkType.WIFI,
    )

    private fun channel(address: String, avgMs: Long, firstByteMs: Long, lost: Int = 0) =
        ChannelPing(address, PingMethod.ICMP, avgMs, firstByteMs, lost, 3)

    private companion object {
        const val EXTRA_THEME = "theme"
    }
}
