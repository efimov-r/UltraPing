/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.util

import android.util.Log

object ULog {

    private const val TAG = "UltraPing"

    fun i(message: String) {
        Log.i(TAG, message)
    }

    fun w(message: String, ex: Throwable? = null) {
        Log.w(TAG, message, ex)
    }

    fun e(message: String, ex: Throwable? = null) {
        Log.e(TAG, message, ex)
    }
}