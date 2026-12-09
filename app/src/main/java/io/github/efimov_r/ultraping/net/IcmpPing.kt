/*
 * Copyright (c) 2026 UltraPing contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultraping.net

import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import java.net.Inet6Address
import java.net.InetAddress

// ICMP echo без root: datagram-сокет ICMP (ping socket ядра Linux). Ядро само ставит идентификатор и контрольную
// сумму и отдаёт сокету только его ответы, без IP-заголовка
object IcmpPing {

    private const val PACKET_SIZE = 64
    private const val ECHO_REQUEST_V4 = 8
    private const val ECHO_REPLY_V4 = 0
    private const val ECHO_REQUEST_V6 = 128
    private const val ECHO_REPLY_V6 = 129

    // Время ответа в мс или null по таймауту. Сокет не создать (ICMP запрещён) — ErrnoException
    fun echo(address: InetAddress, seq: Int, timeoutMs: Int): Long? {
        val isV6 = address is Inet6Address
        val socket = Os.socket(
            if (isV6) OsConstants.AF_INET6 else OsConstants.AF_INET,
            OsConstants.SOCK_DGRAM,
            if (isV6) OsConstants.IPPROTO_ICMPV6 else OsConstants.IPPROTO_ICMP,
        )

        try {
            val request = ByteArray(PACKET_SIZE)
            request[0] = (if (isV6) ECHO_REQUEST_V6 else ECHO_REQUEST_V4).toByte()
            request[6] = (seq shr 8).toByte()
            request[7] = seq.toByte()

            val start = System.nanoTime()
            Os.sendto(socket, request, 0, request.size, 0, address, 0)

            val reply = ByteArray(PACKET_SIZE * 2)
            val replyType = (if (isV6) ECHO_REPLY_V6 else ECHO_REPLY_V4).toByte()
            val deadline = start + timeoutMs * 1_000_000L
            while (true) {
                val leftMs = ((deadline - System.nanoTime()) / 1_000_000).toInt()
                if (leftMs <= 0) return null

                val poll = StructPollfd().apply {
                    fd = socket
                    events = OsConstants.POLLIN.toShort()
                }
                if (Os.poll(arrayOf(poll), leftMs) == 0) return null

                val size = Os.recvfrom(socket, reply, 0, reply.size, 0, null)
                if (size >= 8 && reply[0] == replyType && reply[6] == request[6] && reply[7] == request[7]) {
                    return (System.nanoTime() - start) / 1_000_000
                }
            }
        } finally {
            Os.close(socket)
        }
    }
}