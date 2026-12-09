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
)

// Список при первом запуске. Дальше он целиком в руках пользователя: стандартные серверы меняются и удаляются,
// как и свои
val PRESET_SERVERS = listOf(
    Server("yandex", "Yandex", "ya.ru"),
    Server("yandex_dns", "Yandex DNS", "77.88.8.8"),
    Server("google", "Google", "google.com"),
    Server("google_dns", "Google DNS", "8.8.8.8"),
    Server("cloudflare", "Cloudflare", "1.1.1.1"),
    Server("github", "GitHub", "github.com"),
)
