/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.util

import android.content.res.Resources
import android.text.format.DateUtils
import io.github.efimov_r.ultraping.R
import io.github.efimov_r.ultraping.data.ChannelPing
import io.github.efimov_r.ultraping.data.ChannelStatus
import io.github.efimov_r.ultraping.data.NetworkType
import androidx.annotation.StringRes
import io.github.efimov_r.ultraping.data.Snapshot
import java.text.DateFormat

// Тексты результатов — общие у приложения и виджетов
object PingFormat {

    private const val GOOD_MS = 80L
    private const val FAIR_MS = 200L

    // До первого байта — два обмена пакетами (соединение и ответ на ClientHello), пороги вдвое выше
    private const val GOOD_FIRST_BYTE_MS = 2 * GOOD_MS
    private const val FAIR_FIRST_BYTE_MS = 2 * FAIR_MS

    const val NO_VALUE = "—"

    enum class Quality { GOOD, FAIR, BAD }

    fun quality(ms: Long?, isFirstByte: Boolean = false): Quality = when {
        ms == null -> Quality.BAD
        ms <= (if (isFirstByte) GOOD_FIRST_BYTE_MS else GOOD_MS) -> Quality.GOOD
        ms <= (if (isFirstByte) FAIR_FIRST_BYTE_MS else FAIR_MS) -> Quality.FAIR
        else -> Quality.BAD
    }

    // Значение, которому верить: под VPN пинг — время до туннеля на самом телефоне, верно только время до первого байта
    fun mainMs(c: ChannelPing?, isVpn: Boolean): Long? = if (isVpn) c?.firstByteMs else c?.avgMs

    fun mainQuality(c: ChannelPing?, isVpn: Boolean): Quality = quality(mainMs(c, isVpn), isFirstByte = isVpn)

    // Канал сервера: «2/48 мс» — пинг и время до первого байта; ни одного ответа — «нет ответа»
    fun channelValue(res: Resources, c: ChannelPing): String =
        if (c.avgMs == null && c.firstByteMs == null) {
            res.getString(R.string.ping_timeout)
        } else {
            res.getString(R.string.ping_pair, c.avgMs?.toString() ?: NO_VALUE, c.firstByteMs?.toString() ?: NO_VALUE)
        }

    // «потеряно 1 из 3»; потерь нет или ответов нет совсем — null
    fun lostNote(res: Resources, c: ChannelPing?): String? =
        if (c != null && c.lost > 0 && c.avgMs != null) res.getString(R.string.ping_lost, c.lost, c.sent) else null

    // ✓ — работает, ✗ — адрес есть, ответа нет, — — канала нет
    fun channelMark(status: ChannelStatus): String = when (status) {
        ChannelStatus.OK -> "✓"
        ChannelStatus.NO_RESPONSE -> "✗"
        ChannelStatus.NO_ADDRESS -> NO_VALUE
    }

    @StringRes
    fun networkName(network: NetworkType): Int = when (network) {
        NetworkType.WIFI -> R.string.network_wifi
        NetworkType.CELLULAR -> R.string.network_cellular
        NetworkType.OTHER -> R.string.network_other
        NetworkType.NONE -> R.string.network_none
    }

    // Сегодня — время, раньше — дата
    fun time(timeMillis: Long): String =
        DateUtils.formatSameDayTime(timeMillis, System.currentTimeMillis(), DateFormat.SHORT, DateFormat.SHORT).toString()

    // «🇬🇪 203.0.113.7» — IPv4 (нет — IPv6) с флагом; страны по IPv4 и IPv6 разные — два флага: «🇬🇪🇩🇪 203.0.113.7».
    // Адреса нет — null
    fun ipWithFlags(snapshot: Snapshot): String? {
        val ip = snapshot.ipv4 ?: snapshot.ipv6 ?: return null
        val flags = listOfNotNull(snapshot.ipv4?.countryCode, snapshot.ipv6?.countryCode).distinct()
            .joinToString("") { CountryUtil.flag(it) }
        return if (flags.isEmpty()) ip.ip else "$flags ${ip.ip}"
    }
}
