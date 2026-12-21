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

package com.buzzqw.bbdns.presentation.screens.packet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import android.widget.Toast
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.buzzqw.bbdns.R
import com.buzzqw.bbdns.core.ai.AiDomainClassifier
import com.buzzqw.bbdns.core.ai.AiShieldRuntime
import com.buzzqw.bbdns.core.ai.AiSignal
import com.buzzqw.bbdns.core.utils.extensions.getAppNameFromPackage
import com.buzzqw.bbdns.core.utils.extensions.toFormattedDateTime
import com.buzzqw.bbdns.core.utils.extensions.uidToApplication
import com.buzzqw.bbdns.domain.model.Ip
import com.buzzqw.bbdns.domain.model.Log
import com.buzzqw.bbdns.presentation.components.material.MaterialBar
import com.buzzqw.bbdns.presentation.components.material.MaterialScaffold
import com.buzzqw.bbdns.presentation.screens.packet.viewModel.PacketViewModel
import com.buzzqw.bbdns.presentation.screens.settings.components.IconType
import com.buzzqw.bbdns.presentation.screens.settings.components.SettingType
import com.buzzqw.bbdns.presentation.screens.settings.components.SettingsBox
import com.buzzqw.bbdns.presentation.screens.settings.components.settingsContainer
import com.buzzqw.bbdns.presentation.screens.settings.subSettings.dns.hosts.HostState
import com.buzzqw.bbdns.presentation.screens.settings.subSettings.logs.components.BlockReasonSheet
import com.buzzqw.bbdns.service.firewall.model.FirewallResult
import com.buzzqw.bbdns.service.firewall.utils.Port
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun PacketScreen(
    packetViewModel: PacketViewModel = hiltViewModel(),
    onBack: () -> Unit
) {
    val log = packetViewModel.log.value

    MaterialScaffold(
        topBar = {
            MaterialBar(
                title = stringResource(id = R.string.packet_log_title),
                onBackNavClicked = { onBack() }
            )
        },
        content = {
            log?.let {
                PacketDetails(log = log, packetViewModel = packetViewModel)
            }
        }
    )
}

@Composable
private fun PacketDetails(log: Log, packetViewModel: PacketViewModel) {
    val context = LocalContext.current
    val application = context.uidToApplication(log.packageID)
    val blockedDomain = log.destinationAddress
        ?.takeIf { log.packetStatus == FirewallResult.DNS_BLOCKED && it.isNotBlank() }
    var showReason by rememberSaveable { mutableStateOf(false) }

    if (showReason && blockedDomain != null) {
        BlockReasonSheet(domain = blockedDomain, onDismiss = { showReason = false })
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        settingsContainer {
            SettingsBox(
                icon = IconType.VectorIcon(Icons.Rounded.Check),
                title = stringResource(id = R.string.packet_protection_status),
                description = stringResource(
                    id = when (log.packetStatus) {
                        FirewallResult.ACCEPT -> R.string.packet_status_allowed
                        FirewallResult.DROP -> R.string.packet_status_dropped
                        FirewallResult.DNS_BLOCKED -> R.string.packet_status_dns_blocked
                    }
                ),
                actionType = SettingType.TEXT
            )
            if (blockedDomain != null) {
                SettingsBox(
                    icon = IconType.VectorIcon(Icons.Rounded.QuestionMark),
                    title = stringResource(id = R.string.packet_why_blocked),
                    actionType = SettingType.LINK,
                    onLinkClicked = { showReason = true }
                )
            }
            SettingsBox(
                icon = IconType.VectorIcon(Icons.Rounded.Block),
                title = stringResource(id = R.string.packet_block),
                description = stringResource(id = R.string.packet_block_desc, log.destinationIP),
                actionType = SettingType.SWITCH,
                variable = packetViewModel.blockedIps.value.contains(Ip(ip = log.destinationIP)),
                onSwitchEnabled = {
                    if (it) {
                        packetViewModel.addIp(Ip(ip = log.destinationIP))
                    } else {
                        packetViewModel.deleteIp(log.destinationIP)
                    }
                }
            )
        }
        settingsContainer {
            SettingsBox(
                icon = IconType.VectorIcon(Icons.Rounded.NetworkCheck),
                title = stringResource(id = R.string.packet_protocol),
                description = log.protocol,
                actionType = SettingType.TEXT
            )
            if (application != null) {
                SettingsBox(
                    icon = IconType.VectorIcon(Icons.Rounded.Apps),
                    title = stringResource(id = R.string.packet_sender),
                    description = context.getAppNameFromPackage(application.packageID),
                    actionType = SettingType.TEXT
                )
            }
        }
        settingsContainer {
            SettingsBox(
                icon = IconType.VectorIcon(Icons.Rounded.LocationOn),
                title = stringResource(id = R.string.packet_source),
                description = "${log.sourceIP}:${log.sourcePort}",
                actionType = SettingType.TEXT
            )
            SettingsBox(
                icon = IconType.VectorIcon(Icons.Rounded.LocationOn),
                title = stringResource(id = R.string.packet_destination),
                description = "${log.destinationIP}:${log.destinationPort}",
                actionType = SettingType.TEXT
            )
        }
        settingsContainer {
            log.destinationAddress?.let {
                SettingsBox(
                    icon = IconType.VectorIcon(Icons.Rounded.Storage),
                    title = stringResource(id = R.string.packet_dest_address),
                    description = log.destinationAddress,
                    actionType = SettingType.TEXT
                )
            }
            val port = log.destinationPort.toIntOrNull()?.let { Port.getServiceName(it) }
            port?.let {
                SettingsBox(
                    icon = IconType.VectorIcon(Icons.Rounded.Lan),
                    title = stringResource(id = R.string.packet_dest_type),
                    description = port.uppercase(Locale.ROOT),
                    actionType = SettingType.TEXT
                )
            }
        }
        settingsContainer {
            SettingsBox(
                icon = IconType.VectorIcon(Icons.Rounded.Timer),
                title = stringResource(id = R.string.packet_time),
                description = log.time.toFormattedDateTime(),
                actionType = SettingType.TEXT
            )
        }

        aiAnalysisSection(log = log, packetViewModel = packetViewModel, context = context)
    }
}

/** On-device AI score, signals and a one-tap allow/block suggestion. */
private fun LazyListScope.aiAnalysisSection(
    log: Log,
    packetViewModel: PacketViewModel,
    context: android.content.Context,
) {
    val domain = log.destinationAddress?.takeIf { it.isNotBlank() } ?: return
    if (AiDomainClassifier.isIpAddress(domain)) return
    settingsContainer(titleRes = R.string.ai_analysis_title) {
        AiAnalysisContent(log = log, domain = domain, packetViewModel = packetViewModel, context = context)
    }
}

@Composable
private fun AiAnalysisContent(
    log: Log,
    domain: String,
    packetViewModel: PacketViewModel,
    context: android.content.Context,
) {
    val verdict = remember(domain) { AiShieldRuntime.analyze(context, domain) } ?: return
    val percent = (verdict.score * 100f).roundToInt().coerceIn(0, 100)
    val threshold = AiShieldRuntime.threshold
    val verdictLabel = when {
        verdict.score >= threshold -> stringResource(R.string.ai_verdict_ad)
        verdict.score >= threshold - 0.25f -> stringResource(R.string.ai_verdict_suspicious)
        else -> stringResource(R.string.ai_verdict_safe)
    }
    val signalTexts = ArrayList<String>(verdict.signals.size)
    for (signal in verdict.signals) {
        signalTexts += when (signal) {
            AiSignal.AD_KEYWORD -> stringResource(R.string.ai_signal_ad_keyword)
            AiSignal.SUBDOMAIN_AD -> stringResource(R.string.ai_signal_subdomain_ad)
            AiSignal.SUSPICIOUS_TLD -> stringResource(R.string.ai_signal_suspicious_tld)
            AiSignal.HIGH_ENTROPY -> stringResource(R.string.ai_signal_high_entropy)
            AiSignal.SAFE_SERVICE_PREFIX -> stringResource(R.string.ai_signal_safe_prefix)
        }
    }
    val signals = signalTexts.joinToString(", ")
    val description = buildString {
        append(stringResource(R.string.ai_score_line, percent, verdictLabel))
        if (signals.isNotBlank()) {
            append('\n')
            append(stringResource(R.string.ai_signals_line, signals))
        }
    }
    SettingsBox(
        icon = IconType.VectorIcon(Icons.Rounded.AutoAwesome),
        title = stringResource(id = R.string.ai_analysis_title),
        description = description,
        actionType = SettingType.TEXT
    )
        if (verdict.score >= 0.50f && log.packetStatus == FirewallResult.ACCEPT) {
        SettingsBox(
            icon = IconType.VectorIcon(Icons.Rounded.Block),
            title = stringResource(id = R.string.ai_suggest_block),
            description = stringResource(id = R.string.ai_suggest_block_desc),
            actionType = SettingType.LINK,
            onLinkClicked = {
                packetViewModel.applyDomainRule(domain, HostState.DENY) { changed ->
                    Toast.makeText(
                        context,
                        context.getString(if (changed) R.string.ai_domain_blocked else R.string.ai_no_change),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    } else if (verdict.score < 0.35f && log.packetStatus == FirewallResult.DNS_BLOCKED) {
        SettingsBox(
            icon = IconType.VectorIcon(Icons.Rounded.CheckCircle),
            title = stringResource(id = R.string.ai_suggest_allow),
            description = stringResource(id = R.string.ai_suggest_allow_desc),
            actionType = SettingType.LINK,
            onLinkClicked = {
                packetViewModel.applyDomainRule(domain, HostState.ALLOW) { changed ->
                    Toast.makeText(
                        context,
                        context.getString(if (changed) R.string.ai_domain_allowed else R.string.ai_no_change),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }
}
