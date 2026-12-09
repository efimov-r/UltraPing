/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.data

data class Server(
    val id: String,
    val name: String,
    val host: String, // имя или IP-адрес, через двоеточие — порт: разбирает ServerAddress
    val isEnabled: Boolean = true,
    val isPreset: Boolean = false,
)

// Список при первом запуске; свои серверы добавляются в настройках
val PRESET_SERVERS = listOf(
    Server("yandex", "Yandex", "ya.ru", isPreset = true),
    Server("yandex_dns", "Yandex DNS", "77.88.8.8", isPreset = true),
    Server("google", "Google", "google.com", isPreset = true),
    Server("google_dns", "Google DNS", "8.8.8.8", isPreset = true),
    Server("cloudflare", "Cloudflare", "1.1.1.1", isPreset = true),
    Server("github", "GitHub", "github.com", isPreset = true),
)