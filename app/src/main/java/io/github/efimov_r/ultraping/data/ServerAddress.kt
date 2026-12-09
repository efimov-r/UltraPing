/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.data

// Адрес сервера из строки настроек: имя или IP и, если задан, порт TCP — «example.com:22», «203.0.113.7:22»,
// «[2001:db8::1]:22». IPv6 без скобок («2001:db8::1») — без порта: двоеточия в нём свои. Порта нет — DEFAULT_PORT
data class ServerAddress(val host: String, val port: Int?) {

    val tcpPort: Int get() = port ?: DEFAULT_PORT

    // Строка для настроек: порт есть — через двоеточие, IPv6 с портом — в скобках
    override fun toString(): String = when {
        port == null -> host
        ':' in host -> "[$host]:$port"
        else -> "$host:$port"
    }

    companion object {
        const val DEFAULT_PORT = 443 // на нём HTTPS у всех обычных серверов: TLS отвечает первым байтом

        private val PORTS = 1..65535

        // null — порт указан, но не число от 1 до 65535
        fun parse(input: String): ServerAddress? {
            if (input.startsWith("[")) {
                val close = input.indexOf(']')
                if (close < 0) return ServerAddress(input.removePrefix("["), null)
                val host = input.substring(1, close)
                val rest = input.substring(close + 1)
                if (rest.isEmpty()) return ServerAddress(host, null)
                return if (rest.startsWith(":")) port(rest.drop(1))?.let { ServerAddress(host, it) } else null
            }
            if (input.count { it == ':' } != 1) return ServerAddress(input, null)
            return port(input.substringAfter(':'))?.let { ServerAddress(input.substringBefore(':'), it) }
        }

        private fun port(text: String): Int? = text.toIntOrNull()?.takeIf { it in PORTS }
    }
}
