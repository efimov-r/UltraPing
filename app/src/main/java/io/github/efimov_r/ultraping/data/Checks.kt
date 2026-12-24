/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.data

// Настройки проверок по расписанию. Серверы — id из общего списка, выключенные для главного экрана тоже
data class CheckSettings(
    val isInternetOn: Boolean = false, // уведомлять, если пропал интернет
    val isServersOn: Boolean = false, // уведомлять, если интернет есть, а проверяемый сервер не отвечает
    val intervalMin: Int = CHECK_INTERVALS_MIN.first(),
    val isRecoveryOn: Boolean = false, // уведомлять и о восстановлении
    val baseIds: Set<String> = setOf("yandex_dns", "google_dns", "cloudflare"), // опорные: ответил хотя бы один — интернет есть
    val watchedIds: Set<String> = emptySet(), // проверяемые
) {
    val isAnyOn: Boolean get() = isInternetOn || isServersOn
}

val CHECK_INTERVALS_MIN = listOf(15, 30, 60, 180) // 15 минут — минимум WorkManager

// Что известно между проверками: о каких сбоях уже сообщили и чем кончилась последняя проверка
data class CheckState(
    val internetDownSince: Long? = null,
    val serversDown: Map<String, Long> = emptyMap(), // id сервера → когда замечен сбой
    val vpnHosts: Set<String> = emptySet(), // адреса, которые хоть раз ответили под VPN: только их молчание под VPN — сбой
    val lastTimeMillis: Long? = null,
    val lastOutcome: CheckOutcome = CheckOutcome.UNVERIFIED,
    val unverifiedIds: Set<String> = emptySet(), // проверяемые серверы, о которых последняя проверка ничего не узнала
)

enum class CheckOutcome {
    ONLINE,
    NO_INTERNET,
    NETWORK_OFF, // сеть выключил сам пользователь
    BLOCKED, // Android закрыл сеть этому приложению
    UNVERIFIED, // сбой не подтвердился или под VPN его не отличить от молчащего порта
    NO_BASE, // опорные серверы не выбраны
}
