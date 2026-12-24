/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import io.github.efimov_r.ultraping.checks.CheckWorker
import io.github.efimov_r.ultraping.data.UltraStore
import io.github.efimov_r.ultraping.ui.UltraPingRoot
import io.github.efimov_r.ultraping.ui.theme.UltraPingTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            UltraPingTheme {
                UltraPingRoot()
            }
        }

        lifecycleScope.launch {
            val settings = UltraStore.checkSettings(applicationContext).first()
            if (settings.isAnyOn) CheckWorker.ensureScheduled(applicationContext, settings)
        }
    }
}
