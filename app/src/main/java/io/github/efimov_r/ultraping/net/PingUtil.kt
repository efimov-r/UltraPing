/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.net

import io.github.efimov_r.ultraping.data.ChannelPing
import io.github.efimov_r.ultraping.data.PingMethod
import io.github.efimov_r.ultraping.data.PingResult
import io.github.efimov_r.ultraping.data.Server
import io.github.efimov_r.ultraping.data.ServerAddress
import io.github.efimov_r.ultraping.util.ULog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import kotlin.math.roundToLong

object PingUtil {

    private const val COUNT = 3
    private const val ICMP_TIMEOUT_MS = 1000

    // Сервер по обоим каналам сразу: первый IPv4-адрес и первый IPv6-адрес из DNS. useV6 = false — у сети нет
    // IPv6-адреса, по IPv6 не меряем: ответа всё равно не будет. IPv4 — всегда: в сетях только на IPv6 он идёт
    // через NAT64, своего адреса у сети нет. Порт TCP — из адреса сервера («host:22»), нет — 443. Всё — в пределах
    // срока deadline
    suspend fun ping(server: Server, isVpn: Boolean, useV6: Boolean, deadline: Deadline): PingResult = withContext(Dispatchers.IO) {
        val target = ServerAddress.parse(server.host) ?: ServerAddress(server.host, null)
        val addresses = deadline.within { InetAddress.getAllByName(target.host).toList() }.orEmpty()
        if (addresses.isEmpty()) ULog.w("${server.host}: имя не разрешилось за отведённое время")

        val v4 = addresses.firstOrNull { it is Inet4Address }?.let { a -> async { measure(server, target, a, isVpn, deadline) } }
        val v6 = addresses.firstOrNull { it is Inet6Address && useV6 }?.let { a -> async { measure(server, target, a, isVpn, deadline) } }
        PingResult(server.id, server.name, server.host, v4?.await(), v6?.await())
    }

    // Для проверок по расписанию: отвечает ли сервер хоть по одному каналу. Сначала ICMP до первого ответа; молчит или
    // включён VPN — одно соединение TCP: частые соединения без входа SSH-сервер мог бы принять за атаку. Под VPN
    // соединение подтверждает он сам, поэтому там считается только первый байт
    suspend fun isAlive(server: Server, isVpn: Boolean, deadline: Deadline): Boolean = withContext(Dispatchers.IO) {
        val target = ServerAddress.parse(server.host) ?: ServerAddress(server.host, null)
        val serverName = target.host.takeUnless(::isIpLiteral)
        val addresses = deadline.within { InetAddress.getAllByName(target.host).toList() }.orEmpty()
        val channels = listOfNotNull(addresses.firstOrNull { it is Inet4Address }, addresses.firstOrNull { it is Inet6Address })

        val isAlive = channels.map { a ->
            async {
                if (!isVpn && hasIcmpReply(a, deadline)) return@async true
                val attempt = TcpPing.attempt(a, target.tcpPort, serverName, deadline)
                if (isVpn) attempt?.firstByteMs != null else attempt != null
            }
        }.awaitAll().any { it }
        ULog.i("Проверка ${server.host}: ${if (isAlive) "отвечает" else "нет ответа"}, VPN: $isVpn")
        isAlive
    }

    private fun hasIcmpReply(address: InetAddress, deadline: Deadline): Boolean = runCatching {
        (1..COUNT).any { i ->
            val timeout = deadline.timeout(ICMP_TIMEOUT_MS)
            timeout != 0 && IcmpPing.echo(address, i, timeout) != null
        }
    }.getOrDefault(false)

    // Пинг — COUNT запросов ICMP; ни одного ответа, ICMP запрещён или включён VPN (туннель его не пропускает) — время
    // соединения TCP. Время до первого байта — всегда, по тем же попыткам TCP. ICMP и TCP идут одновременно
    private suspend fun measure(
        server: Server,
        target: ServerAddress,
        address: InetAddress,
        isVpn: Boolean,
        deadline: Deadline,
    ): ChannelPing = coroutineScope {
        val serverName = target.host.takeUnless(::isIpLiteral)
        val icmpAsync = async { if (isVpn) null else icmp(server, address, deadline) }
        val tcpAsync = async { List(COUNT) { TcpPing.attempt(address, target.tcpPort, serverName, deadline) } }
        val icmp = icmpAsync.await()
        val tcp = tcpAsync.await()

        val firstByte = tcp.mapNotNull { it?.firstByteMs }
        ULog.i(
            "${server.host} (${address.hostAddress}): ICMP ${icmp?.count { it != null } ?: "—"}, TCP ${tcp.count { it != null }}, " +
                "первый байт ${firstByte.size} из $COUNT"
        )

        val (method, times) = if (icmp != null && icmp.any { it != null }) {
            PingMethod.ICMP to icmp
        } else {
            PingMethod.TCP to tcp.map { it?.connectMs }
        }
        val ok = times.filterNotNull()
        ChannelPing(
            address = address.hostAddress.orEmpty(),
            method = method,
            avgMs = ok.averageOrNull(),
            firstByteMs = firstByte.averageOrNull(),
            lost = COUNT - ok.size,
            sent = COUNT,
        )
    }

    // null — ICMP запрещён; срок вышел — оставшиеся запросы не отправляются и считаются потерянными
    private fun icmp(server: Server, address: InetAddress, deadline: Deadline): List<Long?>? = runCatching {
        List(COUNT) { i ->
            val timeout = deadline.timeout(ICMP_TIMEOUT_MS)
            if (timeout == 0) null else IcmpPing.echo(address, i + 1, timeout)
        }
    }.getOrElse { ex ->
        ULog.w("${server.host}: ICMP недоступен", ex)
        null
    }

    private fun List<Long>.averageOrNull(): Long? = if (isEmpty()) null else average().roundToLong()

    // IPv4 или IPv6 буквами: для них SNI не отправляют
    private fun isIpLiteral(host: String): Boolean = ':' in host || host.all { it.isDigit() || it == '.' }
}
