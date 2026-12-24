/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.net

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkInfo
import android.net.wifi.WifiManager
import android.provider.Settings
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import io.github.efimov_r.ultraping.data.NetworkType
import io.github.efimov_r.ultraping.util.ULog

object NetworkUtil {

    // Через какую сеть идёт трафик. Под VPN — сеть, поверх которой он работает: Android добавляет её тип к типам VPN;
    // не добавил — ищем среди подключённых сетей с интернетом не-VPN, Wi-Fi важнее мобильной
    fun networkType(manager: ConnectivityManager, capabilities: NetworkCapabilities?): NetworkType {
        if (capabilities == null) return NetworkType.NONE
        transportOf(capabilities)?.let { return it }
        if (!isVpn(capabilities)) return NetworkType.OTHER

        return internetNetworks(manager).mapNotNull(::transportOf).minByOrNull { it.ordinal } ?: NetworkType.OTHER
    }

    fun isVpn(capabilities: NetworkCapabilities?): Boolean = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true

    // Сеть есть, но Android закрыл её этому приложению: экономия трафика, энергосбережение, сон приложений
    @Suppress("DEPRECATION") // состояние BLOCKED без подписки отдаёт только activeNetworkInfo
    fun isBlocked(manager: ConnectivityManager): Boolean {
        if (manager.activeNetworkInfo?.detailedState == NetworkInfo.DetailedState.BLOCKED) return true
        return manager.activeNetwork == null &&
            internetNetworks(manager).any { it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) }
    }

    // Пользователь сам остался без сети: выключены и Wi-Fi, и мобильная сеть
    fun isOffByUser(context: Context): Boolean {
        val isWifiOn = context.getSystemService(WifiManager::class.java)?.isWifiEnabled == true
        return !isWifiOn && !isMobileOn(context)
    }

    // Режим полёта, нет SIM, выключены мобильные данные или передача данных в роуминге — мобильной сети и не должно быть
    @SuppressLint("MissingPermission") // достаточно ACCESS_NETWORK_STATE, оно выдаётся при установке
    private fun isMobileOn(context: Context): Boolean {
        if (Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0) return false
        val subscriptionId = SubscriptionManager.getDefaultDataSubscriptionId()
        if (subscriptionId == SubscriptionManager.INVALID_SUBSCRIPTION_ID) return false

        return runCatching {
            val telephony = context.getSystemService(TelephonyManager::class.java).createForSubscriptionId(subscriptionId)
            telephony.simState != TelephonyManager.SIM_STATE_ABSENT &&
                telephony.isDataEnabled &&
                (!telephony.isNetworkRoaming || telephony.isDataRoamingEnabled)
        }.getOrElse { ex ->
            ULog.w("Состояние мобильной сети не прочитано", ex)
            true // лучше лишнее уведомление, чем промолчать о сбое
        }
    }

    @Suppress("DEPRECATION") // замена — NetworkCallback, а он держит подписку; нам нужен снимок на момент замера
    private fun internetNetworks(manager: ConnectivityManager): List<NetworkCapabilities> =
        manager.allNetworks.mapNotNull(manager::getNetworkCapabilities).filter { c ->
            !isVpn(c) && c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }

    private fun transportOf(capabilities: NetworkCapabilities): NetworkType? = when {
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkType.WIFI
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkType.CELLULAR
        else -> null
    }
}
