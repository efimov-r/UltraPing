/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.checks

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.efimov_r.ultraping.data.CheckSettings
import io.github.efimov_r.ultraping.usecases.CheckUseCase
import io.github.efimov_r.ultraping.util.ULog
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

// Проверка по расписанию WorkManager. Условия «есть сеть» у задачи нет: без сети проверка как раз и нужна
class CheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        try {
            CheckUseCase(applicationContext)()
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Exception) {
            ULog.e("Проверка не удалась", ex)
        }
        return Result.success() // следующая — по расписанию
    }

    companion object {
        private const val WORK_NAME = "checks"

        // Настройки изменились: расписание заново, первая проверка — сразу. Обе проверки выключены — фона нет
        fun reschedule(context: Context, settings: CheckSettings) = enqueue(context, settings, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE)

        // При запуске приложения: настройки могли восстановиться из резервной копии, а расписание в неё не входит
        fun ensureScheduled(context: Context, settings: CheckSettings) = enqueue(context, settings, ExistingPeriodicWorkPolicy.KEEP)

        private fun enqueue(context: Context, settings: CheckSettings, policy: ExistingPeriodicWorkPolicy) {
            val manager = WorkManager.getInstance(context)
            if (!settings.isAnyOn) {
                manager.cancelUniqueWork(WORK_NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<CheckWorker>(settings.intervalMin.toLong(), TimeUnit.MINUTES).build()
            manager.enqueueUniquePeriodicWork(WORK_NAME, policy, request)
        }
    }
}
