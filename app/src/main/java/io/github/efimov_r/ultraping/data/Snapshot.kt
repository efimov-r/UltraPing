/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.data

// Результат одного обновления: его видят и приложение, и виджеты
data class Snapshot(
    val timeMillis: Long,
    val ipv4: IpInfo?, // null — не удалось узнать
    val ipv6: IpInfo?, // null — IPv6 нет или не удалось узнать
    val ipv4Status: ChannelStatus,
    val ipv6Status: ChannelStatus,
    val results: List<PingResult>,
    val isVpn: Boolean, // трафик приложения шёл через VPN: пинг — время соединения с туннелем, верно только время до первого байта
    val network: NetworkType, // через какую сеть шёл трафик; под VPN — сеть, поверх которой он работает
)

enum class NetworkType {
    WIFI,
    CELLULAR,
    OTHER, // Ethernet и прочее
    NONE, // сети нет: Wi-Fi выключен, мобильной сети нет
}

// Замер по текущему списку серверов из настроек: порядок и названия — оттуда (их меняют и после замера), результатов
// удалённых серверов нет
fun Snapshot.forServers(servers: List<Server>): Snapshot {
    val byId = servers.withIndex().associate { (i, s) -> s.id to (i to s) }
    return copy(
        results = results
            .mapNotNull { r -> byId[r.serverId]?.let { (i, s) -> i to r.copy(name = s.name) } }
            .sortedBy { (i, _) -> i }
            .map { (_, r) -> r },
    )
}

// Страны по IPv4 и IPv6 разные — оба известны и не совпадают
val Snapshot.hasCountryMismatch: Boolean
    get() {
        val v4 = ipv4?.countryCode ?: return false
        val v6 = ipv6?.countryCode ?: return false
        return v4 != v6
    }

data class IpInfo(
    val ip: String,
    val countryCode: String?,
)

// Канал IPv4 или IPv6 у телефона
enum class ChannelStatus {
    OK, // внешний адрес получен
    NO_ADDRESS, // у сети нет адреса этого протокола
    NO_RESPONSE, // адрес есть, ответа нет: канал сломан
}

enum class PingMethod { ICMP, TCP }

data class PingResult(
    val serverId: String,
    val name: String,
    val host: String,
    val v4: ChannelPing?, // null — у сервера нет IPv4-адреса
    val v6: ChannelPing?, // null — у сервера нет IPv6-адреса
) {
    val isResolved: Boolean get() = v4 != null || v6 != null // нет ни одного адреса — имя не разрешилось
}

// Замер сервера по одному каналу
data class ChannelPing(
    val address: String,
    val method: PingMethod,
    val avgMs: Long?, // null — ни одного ответа
    val firstByteMs: Long?, // среднее время до первого байта TLS; null — сервер не ответил
    val lost: Int,
    val sent: Int,
)
