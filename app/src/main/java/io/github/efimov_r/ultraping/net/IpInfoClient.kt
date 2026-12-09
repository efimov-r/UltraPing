/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.net

import io.github.efimov_r.ultraping.data.IpInfo
import io.github.efimov_r.ultraping.util.ULog
import java.net.HttpURLConnection
import java.net.URI

// Внешний IP и страна: Cloudflare trace отдаёт строки key=value, среди них ip= и loc= (код страны). Без ключа и лимитов.
// Адрес сервиса — IP-литерал, поэтому протокол выбирается адресом: 1.1.1.1 — IPv4, 2606:4700:4700::1111 — IPv6
object IpInfoClient {

    private const val TRACE_V4 = "https://1.1.1.1/cdn-cgi/trace"
    private const val TRACE_V6 = "https://[2606:4700:4700::1111]/cdn-cgi/trace"
    private const val TIMEOUT_MS = 3000

    // По работающему IPv6 ответ приходит за доли секунды; дольше ждать — только тянуть замер, когда IPv6 сломан
    private const val V6_WAIT_MS = 1000

    fun fetchV4(deadline: Deadline): IpInfo? = fetch(TRACE_V4, deadline, TIMEOUT_MS)

    fun fetchV6(deadline: Deadline): IpInfo? = fetch(TRACE_V6, deadline, V6_WAIT_MS)

    // Результат ждём не дольше maxWaitMs и срока замера; не успели или ошибка — null
    private fun fetch(url: String, deadline: Deadline, maxWaitMs: Int): IpInfo? = deadline.within(maxWaitMs) {
        runCatching {
            val connection = URI(url).toURL().openConnection() as HttpURLConnection
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            try {
                val values = connection.inputStream.bufferedReader().readLines()
                    .mapNotNull { l -> l.split('=', limit = 2).takeIf { it.size == 2 } }
                    .associate { it[0] to it[1] }
                values["ip"]?.let { ip -> IpInfo(ip, values["loc"]) }
            } finally {
                connection.disconnect()
            }
        }.getOrElse { ex ->
            ULog.w("$url: IP не получен", ex)
            null
        }
    }
}
