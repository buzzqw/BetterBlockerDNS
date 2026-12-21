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

package com.buzzqw.bbdns.presentation.screens.packet.viewModel

import android.content.Context
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buzzqw.bbdns.core.logging.Logger
import com.buzzqw.bbdns.data.cache.DomainCacheService
import com.buzzqw.bbdns.domain.model.Ip
import com.buzzqw.bbdns.domain.model.Log
import com.buzzqw.bbdns.domain.usecase.log.LogUseCases
import com.buzzqw.bbdns.domain.usecase.networkFilter.NetworkFilterUseCases
import com.buzzqw.bbdns.presentation.config
import com.buzzqw.bbdns.presentation.screens.settings.subSettings.dns.hosts.HostState
import com.buzzqw.bbdns.presentation.screens.settings.subSettings.logs.viewModel.BulkDomainRules
import com.buzzqw.bbdns.service.utils.manager.FirewallManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class PacketViewModel @Inject constructor(
    private val logsUseCases: LogUseCases,
    private val networkFilterUseCases: NetworkFilterUseCases,
    private val firewallManager: FirewallManager,
    private val domainCacheService: DomainCacheService,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val logId = savedStateHandle.get<String>("logID")?.toInt()

    private val _log: MutableState<Log?> = mutableStateOf(null)
    val log: State<Log?> = _log

    private val _blockedIps: MutableState<List<Ip>> = mutableStateOf(emptyList())
    val blockedIps: State<List<Ip>> = _blockedIps

    init {
        loadLog()
        loadBlockedIps()
    }


    fun addIp(ip: Ip) {
        viewModelScope.launch {
            networkFilterUseCases.addIp.execute(ip)
            firewallManager.updateFirewallRules(null)
        }
    }

    /** Adds a one-domain user rule (ALLOW or DENY) from the AI suggestion. */
    fun applyDomainRule(domain: String, state: HostState, onDone: (Boolean) -> Unit) {
        val value = BulkDomainRules.normalize(domain) ?: run { onDone(false); return }
        viewModelScope.launch {
            val changed = withContext(Dispatchers.IO) {
                val exceptions = config.hosts.exceptions
                val title = if (state == HostState.ALLOW) BulkDomainRules.ALLOW_TITLE else BulkDomainRules.BLOCK_TITLE
                val count = BulkDomainRules.apply(exceptions, listOf(value), state, title)
                if (count > 0) {
                    config.save()
                    domainCacheService.invalidateCache()
                    Logger.info("Packet: ${if (state == HostState.ALLOW) "allowed" else "blocked"} domain $value")
                }
                count
            }
            if (changed > 0) withContext(Dispatchers.Main) { domainCacheService.forceRefresh() }
            onDone(changed > 0)
        }
    }

    fun deleteIp(ip: String) {
        viewModelScope.launch {
            networkFilterUseCases.deleteIp.execute(ip)
            firewallManager.updateFirewallRules(null)
        }
    }

    private fun loadBlockedIps() {
        viewModelScope.launch {
            networkFilterUseCases.getIps.execute().fold(
                ifSuccess = {
                    it.collect { ips ->
                        _blockedIps.value = ips
                    }
                }
            )
        }
    }

    private fun loadLog() {
        viewModelScope.launch {
            logId?.let {
                logsUseCases.getLog.execute(logId).fold(
                    ifSuccess = { log ->
                        _log.value = log
                    }
                )
            }
        }
    }
}