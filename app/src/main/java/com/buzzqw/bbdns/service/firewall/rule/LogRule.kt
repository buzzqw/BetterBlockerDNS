/*
 * Copyright (C) 2025-2026 Vexzure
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

package com.buzzqw.bbdns.service.firewall.rule

import android.os.SystemClock
import android.util.LruCache
import com.buzzqw.bbdns.core.diagnostics.DiagnosticsCounters
import com.buzzqw.bbdns.core.logging.Logger
import com.buzzqw.bbdns.domain.model.Log
import com.buzzqw.bbdns.domain.usecase.log.LogUseCases
import com.buzzqw.bbdns.domain.usecase.preferences.PreferencesUseCases
import com.buzzqw.bbdns.service.firewall.model.FireWallModel
import com.buzzqw.bbdns.service.firewall.model.FirewallResult
import com.buzzqw.bbdns.service.vpn.network.transport.dns.DNSModel
import com.buzzqw.bbdns.service.vpn.network.util.NetworkConstants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject

/**
 * Writes the connections shown in the logs screen.
 *
 * The packet path only builds a small [Log] object and puts it in a queue: the
 * database writes happen in batches on a single coroutine. One insert per DNS
 * query and per new flow meant a disk transaction (and an fsync) for every
 * packet burst, which the battery log showed as the largest CPU cost of the
 * app; batching turns hundreds of transactions into a few.
 *
 * DNS queries are always recorded, because the domain is what the screen is
 * about. Other connections are recorded once per destination for a few
 * minutes and capped per minute: a protocol that opens one UDP socket per
 * packet used to write hundreds of rows a minute, and the domain of those
 * flows is not available anyway.
 */
class LogRule @Inject constructor(
    private val preferencesUseCases: PreferencesUseCases,
    private val externalScope: CoroutineScope,
    private val logUseCases: LogUseCases,
) : FirewallRule {

    private val mutex = Mutex()

    @Volatile
    private var isLogEnabled = false

    /** Rows waiting for the writer; the packet path never blocks on it. */
    private val queue = Channel<Log>(capacity = QUEUE_CAPACITY)
    private val writerStarted = AtomicBoolean(false)

    /** Non-DNS destination already recorded recently, to its expiry time. */
    private val recentFlows = object : LruCache<String, Long>(FLOW_CACHE_ENTRIES) {}

    private val rateLock = Any()
    private var rateWindowStart = 0L
    private var rateWindowCount = 0

    init {
        updateLogStatus()
    }

    fun updateLogStatus(enabled: Boolean? = null) {
        if (enabled != null) {
            isLogEnabled = enabled
        } else {
            externalScope.launch(Dispatchers.IO) {
                preferencesUseCases.loadSettings.execute().fold(
                    ifSuccess = { settings ->
                        mutex.withLock {
                            isLogEnabled = settings.logs
                        }
                    },
                    ifFailure = { error ->
                        Logger.error("Failed to load settings: ${error.message}")
                    }
                )
            }
        }
    }

    override fun check(
        packet: FireWallModel,
        dnsModel: DNSModel?,
        logUseCases: LogUseCases,
        result: FirewallResult
    ): FirewallResult {
        if (!isLogEnabled) return FirewallResult.ACCEPT

        val isDns = dnsModel != null
        if (!isDns) {
            // Only the first packet of a flow is a candidate; the rest belong
            // to a connection already recorded.
            if (!packet.shouldLog) return FirewallResult.ACCEPT
            if (!allowNonDnsRow(packet, result)) return FirewallResult.ACCEPT
        }

        val log = Log(
            packageID = packet.uid,
            destinationIP = packet.destinationIP,
            destinationPort = packet.destinationPort.toString(),
            packetStatus = result,
            sourceIP = packet.sourceIP,
            sourcePort = packet.sourcePort.toString(),
            protocol = when (packet.protocol) {
                NetworkConstants.TCP_PROTOCOL -> "TCP"
                NetworkConstants.UDP_PROTOCOL -> "UDP"
                NetworkConstants.ICMP_PROTOCOL -> "ICMP"
                else -> "UKW"
            },
            // The domain carried by the DNS query is the useful name. Reverse
            // DNS for other flows cost a network lookup per connection and was
            // removed: the IP is enough to identify the destination.
            destinationAddress = dnsModel?.domainName ?: packet.destinationIP
        )

        ensureWriter()
        if (queue.trySend(log).isSuccess) {
            DiagnosticsCounters.logQueueDepth.incrementAndGet()
        } else {
            DiagnosticsCounters.logRowsDropped.incrementAndGet()
        }
        return FirewallResult.ACCEPT
    }

    /**
     * True when a non-DNS connection may be written: the same destination was
     * not recorded in the last [FLOW_TTL_MS] and the per-minute cap is not
     * reached. Dropped rows are counted for the diagnostic log.
     */
    private fun allowNonDnsRow(packet: FireWallModel, result: FirewallResult): Boolean {
        val now = SystemClock.elapsedRealtime()
        val key = packet.uid.toString() + '|' + packet.protocol + '|' +
            packet.destinationIP + '|' + packet.destinationPort + '|' + result
        synchronized(recentFlows) {
            val expires = recentFlows.get(key)
            if (expires != null && now < expires) {
                DiagnosticsCounters.logRowsDropped.incrementAndGet()
                return false
            }
            recentFlows.put(key, now + FLOW_TTL_MS)
        }
        synchronized(rateLock) {
            if (now - rateWindowStart >= RATE_WINDOW_MS) {
                rateWindowStart = now
                rateWindowCount = 0
            }
            if (rateWindowCount >= MAX_FLOW_ROWS_PER_WINDOW) {
                DiagnosticsCounters.logRowsDropped.incrementAndGet()
                return false
            }
            rateWindowCount++
        }
        return true
    }

    private fun ensureWriter() {
        if (!writerStarted.compareAndSet(false, true)) return
        externalScope.launch(Dispatchers.IO) {
            while (isActive) {
                val first = queue.receive()
                val batch = ArrayList<Log>(BATCH_MAX)
                batch.add(first)
                // Drain what is already queued immediately (a burst), and only
                // wait a moment when the queue was idle, to collect the next
                // few rows into the same transaction.
                while (batch.size < BATCH_MAX) {
                    val next = queue.tryReceive().getOrNull() ?: break
                    batch.add(next)
                }
                if (batch.size == 1) {
                    delay(FLUSH_INTERVAL_MS)
                    while (batch.size < BATCH_MAX) {
                        val next = queue.tryReceive().getOrNull() ?: break
                        batch.add(next)
                    }
                }
                DiagnosticsCounters.logQueueDepth.addAndGet(-batch.size)
                try {
                    logUseCases.addLog.execute(batch)
                    DiagnosticsCounters.logRowsWritten.addAndGet(batch.size.toLong())
                } catch (e: Exception) {
                    DiagnosticsCounters.logRowsDropped.addAndGet(batch.size.toLong())
                    Logger.error("Failed to add logs: ${e.message}")
                }
            }
        }
    }

    private companion object {
        /** About one second of traffic; bigger bursts are also written at once. */
        const val FLUSH_INTERVAL_MS = 1_000L
        const val BATCH_MAX = 100
        const val QUEUE_CAPACITY = 512
        /** A destination is recorded once every ten minutes. */
        const val FLOW_TTL_MS = 10 * 60_000L
        const val FLOW_CACHE_ENTRIES = 1_024
        const val RATE_WINDOW_MS = 60_000L
        /** Safety cap: a port scan must not fill the database. */
        const val MAX_FLOW_ROWS_PER_WINDOW = 240
    }
}
