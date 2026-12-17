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

package com.buzzqw.bbdns.presentation.screens.settings.subSettings.logs

import com.buzzqw.bbdns.presentation.screens.settings.subSettings.dns.hosts.HostException
import com.buzzqw.bbdns.presentation.screens.settings.subSettings.dns.hosts.HostState
import com.buzzqw.bbdns.presentation.screens.settings.subSettings.logs.viewModel.BulkDomainRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BulkDomainRulesTest {

    @Test
    fun `normalizes domains and ignores addresses`() {
        assertEquals("ads.example.com", BulkDomainRules.normalize("  Ads.Example.COM. "))
        assertNull(BulkDomainRules.normalize(""))
        assertNull(BulkDomainRules.normalize("1.2.3.4"))
        assertNull(BulkDomainRules.normalize("2001:db8::1"))
        assertNull(BulkDomainRules.normalize("bad domain.com"))
    }

    @Test
    fun `adds one rule per distinct domain`() {
        val exceptions = mutableListOf<HostException>()
        val changed = BulkDomainRules.apply(
            exceptions,
            listOf("ads.example.com", "ADS.example.com.", "tracker.example.com", ""),
            HostState.ALLOW,
            BulkDomainRules.ALLOW_TITLE
        )
        assertEquals(2, changed)
        assertEquals(setOf("ads.example.com", "tracker.example.com"), exceptions.map { it.data }.toSet())
        assertTrue(exceptions.all { it.state == HostState.ALLOW && it.title == BulkDomainRules.ALLOW_TITLE })
    }

    @Test
    fun `replaces an opposite rule and counts it`() {
        val exceptions = mutableListOf(
            HostException(title = "Allowed from logs", data = "ads.example.com", state = HostState.ALLOW)
        )
        val changed = BulkDomainRules.apply(
            exceptions,
            listOf("ads.example.com"),
            HostState.DENY,
            BulkDomainRules.BLOCK_TITLE
        )
        assertEquals(1, changed)
        assertEquals(1, exceptions.size)
        assertEquals(HostState.DENY, exceptions.single().state)
        assertEquals(BulkDomainRules.BLOCK_TITLE, exceptions.single().title)
    }

    @Test
    fun `leaves an existing rule of the same state unchanged`() {
        val exceptions = mutableListOf(
            HostException(title = "Compatibility", data = "bank.example.com", state = HostState.ALLOW)
        )
        val changed = BulkDomainRules.apply(
            exceptions,
            listOf("bank.example.com"),
            HostState.ALLOW,
            BulkDomainRules.ALLOW_TITLE
        )
        assertEquals(0, changed)
        assertEquals("Compatibility", exceptions.single().title)
    }
}
