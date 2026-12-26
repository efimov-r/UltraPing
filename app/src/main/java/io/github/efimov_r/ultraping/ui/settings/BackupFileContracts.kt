/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.ui.settings

import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContracts

private const val MFTLRS_PACKAGE = "io.github.efimov_r.mftlrs" // объявлен и в <queries> манифеста: иначе Android его скрывает

// Место для копии выбирается в mftlrs, если он установлен, иначе — в системных «Файлах». Без указания package Android
// всегда открывает «Файлы»: у них приоритет выше
class CreateBackupFile : ActivityResultContracts.CreateDocument("application/json") {
    override fun createIntent(context: Context, input: String): Intent = super.createIntent(context, input).preferMftlrs(context)
}

class OpenBackupFile : ActivityResultContracts.OpenDocument() {
    override fun createIntent(context: Context, input: Array<String>): Intent = super.createIntent(context, input).preferMftlrs(context)
}

private fun Intent.preferMftlrs(context: Context): Intent {
    val intent = Intent(this).setPackage(MFTLRS_PACKAGE)
    return if (intent.resolveActivity(context.packageManager) != null) intent else this
}
