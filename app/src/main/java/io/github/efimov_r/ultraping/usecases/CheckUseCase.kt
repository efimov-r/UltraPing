/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.usecases

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import io.github.efimov_r.ultraping.checks.CheckNotifier
import io.github.efimov_r.ultraping.data.CheckOutcome
import io.github.efimov_r.ultraping.data.CheckSettings
import io.github.efimov_r.ultraping.data.CheckState
import io.github.efimov_r.ultraping.data.NetworkType
import io.github.efimov_r.ultraping.data.Server
import io.github.efimov_r.ultraping.data.Snapshot
import io.github.efimov_r.ultraping.data.UltraStore
import io.github.efimov_r.ultraping.net.Deadline
import io.github.efimov_r.ultraping.net.NetworkUtil
import io.github.efimov_r.ultraping.net.PingUtil
import io.github.efimov_r.ultraping.util.ULog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

// Одна проверка по расписанию: опорные серверы — есть ли интернет, есть — отвечают ли проверяемые. О новом сбое
// уведомляем, только если он повторился через RECHECK_MS, и один раз. Проверка — полный замер: он же обновляет
// приложение и виджет
class CheckUseCase(context: Context) {

    private val context = context.applicationContext

    suspend operator fun invoke() {
        val settings = UltraStore.checkSettings(context).first()
        if (!settings.isAnyOn) return

        val servers = UltraStore.servers(context).first()
        val state = UltraStore.checkState(context).first()
        val base = servers.filter { it.id in settings.baseIds }
        val watched = servers.filter { settings.isServersOn && it.id in settings.watchedIds }

        val first = probe(base, watched, state.vpnHosts)
        val isNewProblem = (first.outcome == CheckOutcome.NO_INTERNET && settings.isInternetOn && state.internetDownSince == null) ||
            first.downIds.any { it !in state.serversDown }
        val result = if (isNewProblem) {
            ULog.i("Проверка: сбой (${first.outcome}, серверов: ${first.downIds.size}), повтор через ${RECHECK_MS / 1000} с")
            delay(RECHECK_MS)
            confirm(first, probe(base, watched, state.vpnHosts + first.vpnHosts), state)
        } else {
            first
        }
        ULog.i("Проверка: ${result.outcome}, не отвечают: ${result.downIds.size}, не проверить: ${result.unverifiedIds.size}")

        val now = System.currentTimeMillis()
        val internetDownSince = handleInternet(settings, state, result, now)
        val serversDown = handleServers(settings, state, watched, result, now)
        val hosts = servers.map { it.host }.toSet()
        UltraStore.updateCheckState(context) {
            CheckState(
                internetDownSince = internetDownSince,
                serversDown = serversDown,
                vpnHosts = (state.vpnHosts + first.vpnHosts + result.vpnHosts).intersect(hosts),
                lastTimeMillis = now,
                lastOutcome = result.outcome,
                unverifiedIds = result.unverifiedIds,
            )
        }
    }

    private suspend fun probe(base: List<Server>, watched: List<Server>, knownVpnHosts: Set<String>): Probe {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val snapshot = refresh(manager)
        val capabilities = manager.getNetworkCapabilities(manager.activeNetwork)
        val isVpn = NetworkUtil.isVpn(capabilities)
        val probe = Probe(CheckOutcome.ONLINE, NetworkUtil.networkType(manager, capabilities), isVpn)
        if (base.isEmpty()) return probe.copy(outcome = CheckOutcome.NO_BASE)

        // Страница входа сети (оплата, Wi-Fi в гостинице) может отвечать вместо серверов: интернета за ней нет
        val isPortal = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL) == true
        val baseAlive = if (isPortal) emptyList() else alive(base, isVpn, snapshot)
        if (baseAlive.isEmpty()) {
            val outcome = when {
                NetworkUtil.isBlocked(manager) -> CheckOutcome.BLOCKED
                NetworkUtil.isOffByUser(context) -> CheckOutcome.NETWORK_OFF
                isVpn && base.none { it.host in knownVpnHosts } -> CheckOutcome.UNVERIFIED
                else -> CheckOutcome.NO_INTERNET
            }
            return probe.copy(outcome = outcome)
        }

        val watchedAlive = alive(watched, isVpn, snapshot)
        val silent = watched - watchedAlive.toSet()
        if (silent.isNotEmpty() && NetworkUtil.isBlocked(manager)) return probe.copy(outcome = CheckOutcome.BLOCKED) // сеть закрыли посреди проверки

        val (down, unverified) = silent.partition { !isVpn || it.host in knownVpnHosts }
        return probe.copy(
            upIds = watchedAlive.map { it.id }.toSet(),
            downIds = down.map { it.id }.toSet(),
            unverifiedIds = unverified.map { it.id }.toSet(),
            vpnHosts = if (isVpn) (baseAlive + watchedAlive).map { it.host }.toSet() else emptySet(),
        )
    }

    // Полный замер. Android закрыл приложению сеть — не меряем: на виджете остались бы ложные «Нет сети» и «нет ответа»
    private suspend fun refresh(manager: ConnectivityManager): Snapshot? {
        if (NetworkUtil.isBlocked(manager)) return null
        return try {
            RefreshUseCase(context)()
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Exception) {
            ULog.e("Замер при проверке не удался", ex)
            null
        }
    }

    // Ответил в замере — работает. Молчал или в замер не входит (выключен для главного экрана) — отдельный запрос с
    // большим сроком: замер на медленной сети мог не успеть
    private suspend fun alive(servers: List<Server>, isVpn: Boolean, snapshot: Snapshot?): List<Server> = coroutineScope {
        val replied = snapshot?.results.orEmpty()
            .filter { r -> listOfNotNull(r.v4, r.v6).any { c -> c.firstByteMs != null || (!isVpn && !snapshot!!.isVpn && c.avgMs != null) } }
            .map { it.serverId }
            .toSet()
        val deadline = Deadline(BUDGET_MS)
        servers.map { s -> async { s.takeIf { it.id in replied || PingUtil.isAlive(it, isVpn, deadline) } } }.awaitAll().filterNotNull()
    }

    // Новым сбоем считается только то, что не ответило оба раза
    private fun confirm(first: Probe, second: Probe, state: CheckState): Probe {
        val isInternetConfirmed = first.outcome == CheckOutcome.NO_INTERNET || state.internetDownSince != null
        if (second.outcome == CheckOutcome.NO_INTERNET && !isInternetConfirmed) return second.copy(outcome = CheckOutcome.UNVERIFIED)

        val confirmed = second.downIds.filter { it in first.downIds || it in state.serversDown }.toSet()
        return second.copy(downIds = confirmed, unverifiedIds = second.unverifiedIds + (second.downIds - confirmed))
    }

    // Возвращает, с какого времени нет интернета; null — есть или сеть выключена пользователем
    private fun handleInternet(settings: CheckSettings, state: CheckState, result: Probe, now: Long): Long? {
        val since = state.internetDownSince
        return when (result.outcome) {
            CheckOutcome.NO_INTERNET -> {
                if (settings.isInternetOn && since == null) {
                    CheckNotifier.showInternetDown(context, result.network, result.isVpn)
                    now
                } else {
                    since
                }
            }

            CheckOutcome.ONLINE, CheckOutcome.NETWORK_OFF -> {
                if (since != null) {
                    CheckNotifier.cancelInternetDown(context)
                    if (result.outcome == CheckOutcome.ONLINE && settings.isRecoveryOn) CheckNotifier.showInternetUp(context, since)
                }
                null
            }

            else -> since
        }
    }

    // Возвращает неотвечающие серверы. Без интернета о них ничего не узнать — остаются прежние
    private fun handleServers(
        settings: CheckSettings,
        state: CheckState,
        watched: List<Server>,
        result: Probe,
        now: Long,
    ): Map<String, Long> {
        val names = watched.associate { it.id to it.name }
        val previous = state.serversDown.filterKeys { it in names } // удалённые и снятые с проверки — не сбой
        val added = result.downIds - previous.keys
        val down = previous.filterKeys { it !in result.upIds } + added.associateWith { now }

        if (down.keys != state.serversDown.keys) {
            if (down.isEmpty()) {
                CheckNotifier.cancelServersDown(context)
            } else {
                CheckNotifier.showServersDown(context, down.keys.mapNotNull(names::get), isSilent = added.isEmpty())
            }
        }

        val recovered = previous.filterKeys { it !in down }
        if (settings.isRecoveryOn && recovered.isNotEmpty()) {
            CheckNotifier.showServersUp(context, recovered.keys.mapNotNull(names::get), recovered.values.min())
        }
        return down
    }

    private data class Probe(
        val outcome: CheckOutcome,
        val network: NetworkType,
        val isVpn: Boolean,
        val upIds: Set<String> = emptySet(),
        val downIds: Set<String> = emptySet(),
        val unverifiedIds: Set<String> = emptySet(),
        val vpnHosts: Set<String> = emptySet(), // ответили под VPN
    )

    private companion object {
        const val BUDGET_MS = 8000L
        const val RECHECK_MS = 60_000L
    }
}
