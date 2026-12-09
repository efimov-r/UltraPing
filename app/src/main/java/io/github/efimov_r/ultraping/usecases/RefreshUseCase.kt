/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.usecases

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import io.github.efimov_r.ultraping.data.ChannelStatus
import io.github.efimov_r.ultraping.data.NetworkType
import io.github.efimov_r.ultraping.data.Snapshot
import io.github.efimov_r.ultraping.data.UltraStore
import io.github.efimov_r.ultraping.net.Deadline
import io.github.efimov_r.ultraping.net.IpInfoClient
import io.github.efimov_r.ultraping.net.PingUtil
import io.github.efimov_r.ultraping.util.ULog
import io.github.efimov_r.ultraping.widget.WidgetUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

// Одно обновление: IP и пинг всех включённых серверов параллельно, результат — в UltraStore, виджеты — заново.
// Общий для кнопки в приложении и для виджетов (RefreshService); два обновления сразу не идут.
// Всё обновление — около 5 с: до срока BUDGET_MS индикатор и замер, после — запись и перерисовка (~0,5 с).
// Служба виджета успевает остановиться раньше, чем система покажет её уведомление (~10 с)
class RefreshUseCase(context: Context) {

    private val context = context.applicationContext

    suspend operator fun invoke(): Snapshot = mutex.withLock {
        val deadline = Deadline(BUDGET_MS)
        UltraStore.setRefreshing(context, true)
        WidgetUtil.updateAllCatching(context)
        try {
            measure(deadline)
        } finally {
            withContext(NonCancellable) {
                UltraStore.setRefreshing(context, false)
                WidgetUtil.updateAllCatching(context)
            }
        }
    }

    private suspend fun measure(deadline: Deadline): Snapshot = coroutineScope {
        val servers = UltraStore.servers(context).first().filter { it.isEnabled }
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val network = manager.activeNetwork // сеть самого приложения: VPN другого профиля или VPN, из которого оно исключено, — не она
        val capabilities = network?.let(manager::getNetworkCapabilities)
        val isVpn = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        val networkType = networkType(manager, capabilities, isVpn)
        val addresses = manager.getLinkProperties(network)?.linkAddresses.orEmpty().map { it.address }
        val hasV4 = addresses.any { it is Inet4Address && !it.isLoopbackAddress }
        val hasV6 = addresses.any { it is Inet6Address && isGlobal(it) }
        ULog.i("Обновление: серверов ${servers.size}, сеть: $networkType, VPN: $isVpn, адрес v4: $hasV4, v6: $hasV6, осталось ${deadline.leftMs()} мс")

        val ipv4 = async(Dispatchers.IO) { IpInfoClient.fetchV4(deadline) }
        val ipv6 = async(Dispatchers.IO) { IpInfoClient.fetchV6(deadline) }
        val results = servers.map { s -> async { PingUtil.ping(s, isVpn, useV6 = hasV6, deadline) } }.awaitAll()

        val v4 = ipv4.await()
        val v6 = ipv6.await()
        val snapshot = Snapshot(
            timeMillis = System.currentTimeMillis(),
            ipv4 = v4,
            ipv6 = v6,
            ipv4Status = status(v4 != null, hasV4),
            ipv6Status = status(v6 != null, hasV6),
            results = results,
            isVpn = isVpn,
            network = networkType,
        )
        UltraStore.saveSnapshot(context, snapshot)
        ULog.i("Обновление готово, осталось ${deadline.leftMs()} мс")
        snapshot
    }

    // Через какую сеть идёт трафик. Под VPN — сеть, поверх которой он работает: Android добавляет её тип к типам VPN;
    // не добавил — ищем среди подключённых сетей с интернетом не-VPN, Wi-Fi важнее мобильной
    private fun networkType(manager: ConnectivityManager, capabilities: NetworkCapabilities?, isVpn: Boolean): NetworkType {
        if (capabilities == null) return NetworkType.NONE
        transportOf(capabilities)?.let { return it }
        if (!isVpn) return NetworkType.OTHER

        @Suppress("DEPRECATION") // замена — NetworkCallback, а он держит подписку; нам нужен снимок на момент замера
        val underlying = manager.allNetworks.mapNotNull(manager::getNetworkCapabilities).filter { c ->
            !c.hasTransport(NetworkCapabilities.TRANSPORT_VPN) && c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
        return underlying.mapNotNull(::transportOf).minByOrNull { it.ordinal } ?: NetworkType.OTHER
    }

    private fun transportOf(capabilities: NetworkCapabilities): NetworkType? = when {
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkType.WIFI
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkType.CELLULAR
        else -> null
    }

    // Внешний адрес получен — канал работает, даже если своего адреса у сети не видно (IPv4 через NAT64 в сетях
    // только на IPv6). Иначе: адрес у сети есть — канал сломан, нет — канала нет
    private fun status(isFetched: Boolean, hasAddress: Boolean): ChannelStatus = when {
        isFetched -> ChannelStatus.OK
        hasAddress -> ChannelStatus.NO_RESPONSE
        else -> ChannelStatus.NO_ADDRESS
    }

    // Глобальный IPv6: не локальный для канала связи и не из частного диапазона fc00::/7
    private fun isGlobal(address: InetAddress): Boolean =
        !address.isLinkLocalAddress && !address.isLoopbackAddress && (address.address[0].toInt() and 0xFE) != 0xFC

    companion object {
        private const val BUDGET_MS = 4500L
        private val mutex = Mutex()
    }
}
