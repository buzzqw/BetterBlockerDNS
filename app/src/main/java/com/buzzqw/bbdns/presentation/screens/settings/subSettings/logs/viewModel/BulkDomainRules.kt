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

package com.buzzqw.bbdns.presentation.screens.settings.subSettings.logs.viewModel

import com.buzzqw.bbdns.presentation.screens.settings.subSettings.dns.hosts.HostException
import com.buzzqw.bbdns.presentation.screens.settings.subSettings.dns.hosts.HostState

/** Result of a bulk allow/block action started from the logs screen. */
sealed interface BulkDomainResult {
    data class Allowed(val count: Int) : BulkDomainResult
    data class Blocked(val count: Int) : BulkDomainResult
}

/**
 * Applies allow/block rules for the domains picked in the logs screen.
 *
 * Kept as plain Kotlin so normalising, de-duplication and replacing an
 * opposite rule are covered by unit tests without the UI.
 */
object BulkDomainRules {
    const val ALLOW_TITLE = "Allowed from logs"
    const val BLOCK_TITLE = "Blocked from logs"

    private val IPV4 = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")

    /** A domain name ready to store, or null for an IP address or empty text. */
    fun normalize(raw: String): String? {
        val value = raw.trim().trimEnd('.').lowercase()
        if (value.isEmpty() || value.any { it.isWhitespace() }) return null
        if (value.contains(':')) return null
        if (IPV4.matches(value)) return null
        return value
    }

    /**
     * Adds [state] rules for [domains], replacing any previous user rule for
     * the same host. Returns how many hosts actually changed.
     */
    fun apply(
        exceptions: MutableList<HostException>,
        domains: Collection<String>,
        state: HostState,
        title: String,
    ): Int {
        require(state == HostState.ALLOW || state == HostState.DENY)
        var changed = 0
        for (value in domains.mapNotNull(::normalize).distinct()) {
            val existing = exceptions.filter { it.sameHost(value) }
            if (existing.size == 1 && existing.first().state == state) continue
            exceptions.removeAll { it.sameHost(value) }
            exceptions.add(HostException(title = title, data = value, state = state))
            changed++
        }
        return changed
    }

    private fun HostException.sameHost(value: String): Boolean =
        data.trim().trimEnd('.').equals(value, ignoreCase = true)
}
