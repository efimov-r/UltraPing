/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

// Общий срок замера: каждая сетевая операция ждёт не дольше, чем от него осталось. Замер укладывается в срок —
// служба виджета успевает остановиться раньше, чем система покажет её уведомление (~10 с)
class Deadline(budgetMs: Long) {

    private val end = System.nanoTime() + budgetMs * 1_000_000

    fun leftMs(): Int = ((end - System.nanoTime()) / 1_000_000).coerceIn(0, Int.MAX_VALUE.toLong()).toInt()

    // Таймаут операции: не больше maxMs и не больше остатка; 0 — срок вышел, операцию не начинать
    // (у сокетов 0 значит «ждать бесконечно»)
    fun timeout(maxMs: Int): Int = minOf(maxMs, leftMs()).let { if (it < MIN_MS) 0 else it }

    // Блокирующий вызов без своего таймаута (DNS, HTTP): ждём результат не дольше maxMs и остатка срока. Не дождались —
    // null, а вызов доработает в фоне и его результат пропадёт. Исключение вызова — тоже null
    fun <T> within(maxMs: Int = Int.MAX_VALUE, block: () -> T?): T? {
        val wait = timeout(maxMs)
        if (wait == 0) return null
        return runCatching { CompletableFuture.supplyAsync(block, Dispatchers.IO.asExecutor()).get(wait.toLong(), TimeUnit.MILLISECONDS) }
            .getOrNull()
    }

    private companion object {
        const val MIN_MS = 50 // меньше — ответа всё равно не дождаться
    }
}
