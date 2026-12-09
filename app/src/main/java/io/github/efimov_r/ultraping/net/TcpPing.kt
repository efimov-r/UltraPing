/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.net

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom

// Попытка по TCP: время установки соединения и время до первого байта от сервера. На порту 443 после соединения уходит
// начало TLS-рукопожатия (ClientHello), сервер отвечает через один обмен пакетами. На другом порту не отправляется
// ничего: первый байт придёт, только если сервер говорит первым (SSH, SMTP, FTP). Чужой протокол SSH-серверу — ошибка
// в логе, и fail2ban мог бы забанить телефон. VPN на телефоне (RethinkDNS и подобные) подтверждает соединение сам,
// поэтому честное под VPN только время до первого байта: его даёт лишь настоящий сервер
object TcpPing {

    // connectMs — от начала до соединения; firstByteMs — от начала до первого байта ответа, null — ответа нет
    data class Attempt(val connectMs: Long, val firstByteMs: Long?)

    private const val TLS_PORT = 443
    private const val CONNECT_TIMEOUT_MS = 1000
    private const val FIRST_BYTE_TIMEOUT_MS = 2000

    // null — не соединилось за отведённое время или срок замера уже вышел
    fun attempt(address: InetAddress, port: Int, serverName: String?, deadline: Deadline): Attempt? = Socket().use { s ->
        val connectTimeout = deadline.timeout(CONNECT_TIMEOUT_MS)
        if (connectTimeout == 0) return null

        val start = System.nanoTime()
        try {
            s.connect(InetSocketAddress(address, port), connectTimeout)
        } catch (ex: IOException) {
            return null
        }
        val connectMs = elapsedMs(start)

        val readTimeout = deadline.timeout(FIRST_BYTE_TIMEOUT_MS)
        if (readTimeout == 0) return Attempt(connectMs, null)

        val firstByteMs = try {
            s.tcpNoDelay = true
            s.soTimeout = readTimeout
            if (port == TLS_PORT) {
                s.getOutputStream().apply {
                    write(clientHello(serverName))
                    flush()
                }
            }
            if (s.getInputStream().read() >= 0) elapsedMs(start) else null // -1 — соединение закрыли без ответа
        } catch (ex: IOException) {
            null
        }
        Attempt(connectMs, firstByteMs)
    }

    private fun elapsedMs(start: Long): Long = (System.nanoTime() - start) / 1_000_000

    // ClientHello TLS 1.2 с распространёнными наборами шифров: на него отвечают все обычные HTTPS-серверы.
    // serverName — имя для SNI; для IP-адреса null
    private fun clientHello(serverName: String?): ByteArray {
        val extensions = ByteArrayOutputStream().apply {
            if (serverName != null) {
                val name = serverName.toByteArray(Charsets.US_ASCII)
                extension(0x0000, bytes { u16(name.size + 3); u8(0); u16(name.size); write(name) }) // server_name
            }
            extension(0x000a, bytes { u16(6); u16(0x001d); u16(0x0017); u16(0x0018) }) // supported_groups
            extension(0x000b, bytes { u8(1); u8(0) }) // ec_point_formats
            extension(0x000d, bytes { u16(SIGNATURE_ALGORITHMS.size * 2); SIGNATURE_ALGORITHMS.forEach { u16(it) } })
        }.toByteArray()

        val hello = bytes {
            u16(0x0303) // TLS 1.2
            write(ByteArray(32).also(SecureRandom()::nextBytes))
            u8(0) // без session id
            u16(CIPHER_SUITES.size * 2)
            CIPHER_SUITES.forEach { u16(it) }
            u8(1); u8(0) // без сжатия
            u16(extensions.size)
            write(extensions)
        }

        return bytes {
            u8(0x16); u16(0x0301); u16(hello.size + 4) // запись TLS: handshake
            u8(0x01); u8(hello.size shr 16); u16(hello.size and 0xFFFF) // ClientHello
            write(hello)
        }
    }

    private val CIPHER_SUITES = intArrayOf(0xc02b, 0xc02f, 0xc02c, 0xc030, 0xcca9, 0xcca8, 0x009c, 0x009d, 0x002f, 0x0035)
    private val SIGNATURE_ALGORITHMS = intArrayOf(0x0403, 0x0804, 0x0401, 0x0503, 0x0805, 0x0501, 0x0806, 0x0601, 0x0201)

    private fun bytes(block: ByteArrayOutputStream.() -> Unit): ByteArray = ByteArrayOutputStream().apply(block).toByteArray()

    private fun ByteArrayOutputStream.u8(value: Int) = write(value and 0xFF)

    private fun ByteArrayOutputStream.u16(value: Int) {
        write((value shr 8) and 0xFF)
        write(value and 0xFF)
    }

    private fun ByteArrayOutputStream.extension(type: Int, data: ByteArray) {
        u16(type)
        u16(data.size)
        write(data)
    }
}
