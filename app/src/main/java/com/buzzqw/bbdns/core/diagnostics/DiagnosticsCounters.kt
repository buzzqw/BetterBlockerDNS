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

package com.buzzqw.bbdns.core.diagnostics

import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Cheap process-wide counters that make the battery log able to tell where
 * CPU time went: how many connection logs were written, how many were dropped
 * by the rate cap, how many new flows had to be resolved and how many reverse
 * DNS lookups ran. All of them are plain atomics so the packet path only pays
 * an increment; [BatteryDiagnostics] reads deltas once a minute.
 */
object DiagnosticsCounters {
    /** Rows queued for the logs screen and flushed in batches. */
    val logRowsWritten = AtomicLong(0)
    val logRowsDropped = AtomicLong(0)
    val logQueueDepth = AtomicInteger(0)

    /** New flows that needed the hidden UID lookup (FlowUidCache misses). */
    val flowResolves = AtomicLong(0)

    /** Reverse DNS lookups actually sent to the network. */
    val reverseDnsLookups = AtomicLong(0)

    /** AI Shield calls made on the DNS path, blocks returned and total time. */
    val aiCalls = AtomicLong(0)
    val aiBlocks = AtomicLong(0)
    val aiNanos = AtomicLong(0)
}
