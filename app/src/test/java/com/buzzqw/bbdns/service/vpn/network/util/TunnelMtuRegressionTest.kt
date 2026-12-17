/*
 * Copyright (C) 2026 buzzqw
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.buzzqw.bbdns.service.vpn.network.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards the two settings that broke IPv6 connections in other local-VPN
 * blockers: the MTU advertised by the VPN builder must match the native
 * buffer, and IPv6 must not enter a tunnel whose filter only handles IPv4.
 *
 * The native and Kotlin sides cannot share a constant across JNI, so the test
 * reads the native source instead of trusting the comment that asks to keep
 * them in sync.
 */
class TunnelMtuRegressionTest {

    @Test
    fun `native MTU matches the VPN builder MTU`() {
        val source = readSource("src/main/cpp/session/ip.c")
        val nativeMtu = Regex(
            """uint16_t\s+get_mtu\(\)\s*\{.*?return\s+(\d+)\s*;""",
            RegexOption.DOT_MATCHES_ALL
        ).find(source)?.groupValues?.get(1)?.toIntOrNull()
        assertEquals(NetworkConstants.MAX_PACKET_LEN, nativeMtu)
    }

    @Test
    fun `IPv6 TCP MSS subtracts the IPv6 header and the TCP header`() {
        val source = readSource("src/main/cpp/session/ip.c")
        assertTrue(
            source.contains(
                "return (uint16_t) (get_mtu() - sizeof(struct iphdr) - sizeof(struct tcphdr));"
            )
        )
        assertTrue(
            source.contains(
                "return (uint16_t) (get_mtu() - sizeof(struct ip6_hdr) - sizeof(struct tcphdr));"
            )
        )
        val mtu = NetworkConstants.MAX_PACKET_LEN
        val ipv6Mss = mtu - 40 - 20
        val ipv4Mss = mtu - 20 - 20
        assertEquals(8132, ipv6Mss)
        assertTrue(ipv6Mss in 1..65535)
        assertTrue(ipv6Mss < ipv4Mss)
    }

    @Test
    fun `VPN builder does not route IPv6 through the IPv4-only tunnel`() {
        val source = readSource(
            "src/main/java/com/buzzqw/bbdns/service/vpn/service/VpnConnectionClient.kt"
        )
        assertTrue(source.contains("addRoute(NetworkConstants.ALL_TRAFFIC, 0)"))
        val activeCode = source.lineSequence()
            .map { it.trim() }
            .filterNot { it.startsWith("//") }
            .toList()
        assertFalse(
            activeCode.any {
                it.contains("addRoute(\"::\"") || it.contains("addAddress(settings!!.ipv6")
            }
        )
    }

    private fun readSource(relative: String): String {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        repeat(6) {
            val current = dir ?: return@repeat
            val direct = File(current, relative)
            if (direct.isFile) return direct.readText()
            val underApp = File(current, "app/$relative")
            if (underApp.isFile) return underApp.readText()
            dir = current.parentFile
        }
        error("Cannot locate $relative from ${System.getProperty("user.dir")}")
    }
}
