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

package com.buzzqw.bbdns.data.service

import android.content.Context
import android.os.PowerManager
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.buzzqw.bbdns.core.logging.Logger
import java.util.concurrent.TimeUnit

/**
 * Scheduling of [ProtectionWatchdogWorker].
 *
 * The watchdog only exists to restart a protection that the system killed, so
 * it is queued while protection is on and cancelled when the user turns it
 * off: a periodic job that wakes the process every 15 minutes to find nothing
 * to do is pure battery cost.
 */
object ProtectionWatchdog {
    private const val WORK_NAME = "protection_watchdog"
    /**
     * 30 minutes instead of WorkManager's 15-minute minimum. The imported
     * battery logs showed hundreds of runs where protection was already up and
     * one real restart in five days: halving the wake-ups barely changes the
     * recovery time, while the system batching its jobs in Doze stretches the
     * interval on its own when the phone is asleep.
     */
    private const val INTERVAL_MINUTES = 30L
    /**
     * When Android does not exempt the app from battery optimization it kills
     * the VPN service on its own, and the watchdog is the only way back: use
     * WorkManager's minimum interval so an interruption stays short.
     */
    private const val RESTRICTED_INTERVAL_MINUTES = 15L

    /** True when Android's battery optimization may stop the app. */
    fun isBatteryRestricted(context: Context): Boolean = try {
        context.getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(context.packageName) == false
    } catch (e: Exception) {
        false
    }

    /** Enqueue the periodic check; harmless when it is already queued. */
    fun schedule(context: Context) {
        try {
            val interval = if (isBatteryRestricted(context)) {
                RESTRICTED_INTERVAL_MINUTES
            } else {
                INTERVAL_MINUTES
            }
            val request = PeriodicWorkRequestBuilder<ProtectionWatchdogWorker>(
                interval, TimeUnit.MINUTES
            ).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                // UPDATE applies a changed interval to work queued by a
                // previous version; KEEP would leave it at 15 minutes forever.
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        } catch (e: Exception) {
            Logger.error("Cannot schedule protection watchdog: ${e.message}")
        }
    }

    /** Stop the periodic check: protection is off and must stay off. */
    fun cancel(context: Context) {
        try {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        } catch (e: Exception) {
            Logger.error("Cannot cancel protection watchdog: ${e.message}")
        }
    }
}
