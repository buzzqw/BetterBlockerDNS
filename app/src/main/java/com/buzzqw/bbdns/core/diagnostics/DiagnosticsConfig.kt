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

import com.buzzqw.bbdns.domain.model.Settings

/**
 * One-line summary of the settings that change battery use. It is written when
 * protection starts and whenever the settings are saved, so an exported log can
 * be split by configuration (logs on/off, DoH on/off, and so on) instead of
 * attributing every hour to whatever was enabled when the app was started.
 */
object DiagnosticsConfig {
    fun describe(settings: Settings): String =
        "doh=${if (settings.dohEnabled) 1 else 0}" +
            " speed_notif=${if (settings.networkSpeedMonitor) 1 else 0}" +
            " logs=${if (settings.logs) 1 else 0}" +
            " detailed_logs=${if (settings.detailedLogs) 1 else 0}" +
            " screen_off_block=${if (settings.blockWifiWhenScreenOff || settings.blockCellularWhenScreenOff) 1 else 0}" +
            " permanent_notif=${if (settings.permanentNotification) 1 else 0}" +
            " ai_shield=${if (settings.aiShieldEnabled) 1 else 0}" +
            " ai_threshold=${settings.aiShieldThreshold}"
}
