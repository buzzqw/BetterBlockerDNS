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

package com.buzzqw.bbdns.data.service

import com.buzzqw.bbdns.core.diagnostics.BatteryDiagnostics
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.buzzqw.bbdns.core.logging.Logger
import com.buzzqw.bbdns.service.vpn.network.util.NetworkConstants
import com.buzzqw.bbdns.service.vpn.service.VpnConnectionServer
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton


@AndroidEntryPoint
class NetworkChangeReceiver : BroadcastReceiver() {

    @Inject
    lateinit var networkManager: NetworkManager

    @Inject
    lateinit var connectionStateManager: ConnectionStateManager

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ConnectivityManager.CONNECTIVITY_ACTION) {
            val connectionType = networkManager.getCurrentConnectionType()
            connectionStateManager.updateConnectionType(connectionType)
        }
    }
}

@Singleton
class ConnectionStateManager @Inject constructor(
    @ApplicationContext var context: Context,
    var networkManager: NetworkManager
) {
    private var currentConnectionType: NetworkManager.ConnectionType = networkManager.getCurrentConnectionType()

    /** Type and uptime of the last handled change, to drop duplicate reports. */
    private var lastChangeType: NetworkManager.ConnectionType? = null
    private var lastChangeAt = 0L

    /** Coalesces the several reports of one network handover into one reset. */
    private val clearSessionsHandler = Handler(Looper.getMainLooper())
    private val clearSessionsRunnable = Runnable { clearSessions() }

    fun getCurrentConnectionType(): NetworkManager.ConnectionType {
        return currentConnectionType
    }

    fun updateConnectionType(connectionType: NetworkManager.ConnectionType) {
        val now = SystemClock.elapsedRealtime()
        // Android reports a single switch more than once (for example the
        // physical network and the VPN default network). The sessions are
        // already cleared, so a repeated report of the same type within two
        // seconds is the same change and is ignored.
        if (connectionType == lastChangeType && now - lastChangeAt < DEDUPE_MS) return
        lastChangeType = connectionType
        lastChangeAt = now

        currentConnectionType = connectionType
        BatteryDiagnostics.event("network_change", "type=${connectionType.name.lowercase()}")
        // A handover can report none/mobile or mobile/wifi several times in a
        // few seconds. Wait for it to settle, then reset the sessions once:
        // each reset drops every open connection of every app.
        clearSessionsHandler.removeCallbacks(clearSessionsRunnable)
        clearSessionsHandler.postDelayed(clearSessionsRunnable, CLEAR_DEBOUNCE_MS)
    }

    private fun clearSessions() {
        try {
            val clearSessionsServiceIntent = Intent(context, VpnConnectionServer::class.java).apply {
                action = NetworkConstants.ACTION_CLEAR_SESSIONS
            }

            // Use regular startService for session clearing since it's a quick operation
            // that doesn't require foreground service capabilities
            context.startService(clearSessionsServiceIntent)
        } catch (e: Exception) {
            Logger.error("Failed to start VPN service for session clearing: ${e.message}", e)
        }
    }

    private companion object {
        /** Duplicate report of the same type within this window is ignored. */
        const val DEDUPE_MS = 2_000L
        /** Time a network handover is allowed to settle before clearing once. */
        const val CLEAR_DEBOUNCE_MS = 1_500L
    }
}

@Singleton
class NetworkManager @Inject constructor(
    private val context: Context
) {

    fun getCurrentConnectionType(): ConnectionType {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return ConnectionType.NONE
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return ConnectionType.NONE

        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> ConnectionType.WIFI
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> ConnectionType.MOBILE
            else -> ConnectionType.NONE
        }
    }

    enum class ConnectionType {
        WIFI, MOBILE, NONE
    }
}