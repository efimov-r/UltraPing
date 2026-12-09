/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.util

import java.util.Locale

// Страна по двухбуквенному коду (ISO 3166-1, как отдаёт Cloudflare в loc=) — без сети
object CountryUtil {

    private val CODE_REGEX = Regex("[A-Z]{2}")
    private val NOT_COUNTRIES = setOf("XX", "T1") // XX — неизвестно, T1 — Tor
    private const val REGIONAL_INDICATOR_A = 0x1F1E6

    fun isCountry(code: String?): Boolean = code != null && code.matches(CODE_REGEX) && code !in NOT_COUNTRIES

    // Название на языке системы; не страна — сам код
    fun name(code: String): String {
        if (!isCountry(code)) return code
        val name = Locale.Builder().setRegion(code).build().displayCountry
        return name.ifEmpty { code }
    }

    // Флаг — пара символов regional indicator; не страна — пусто
    fun flag(code: String): String {
        if (!isCountry(code)) return ""
        return code.map { c -> String(Character.toChars(REGIONAL_INDICATOR_A + (c - 'A'))) }.joinToString("")
    }
}