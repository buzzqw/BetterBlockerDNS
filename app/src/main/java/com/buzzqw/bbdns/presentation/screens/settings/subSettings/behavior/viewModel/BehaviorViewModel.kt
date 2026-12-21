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

package com.buzzqw.bbdns.presentation.screens.settings.subSettings.behavior.viewModel

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buzzqw.bbdns.core.ai.AiModelDownloadManager
import com.buzzqw.bbdns.core.ai.AiModelInfo
import com.buzzqw.bbdns.core.logging.Logger
import com.buzzqw.bbdns.domain.usecase.application.ApplicationUseCases
import com.buzzqw.bbdns.service.utils.manager.FirewallManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BehaviorViewModel @Inject constructor(
    val firewallManager: FirewallManager,
    private val applicationUseCases: ApplicationUseCases,
    private val aiModelDownloadManager: AiModelDownloadManager,
    @ApplicationContext private val context: Context
) : ViewModel() {
    /** Model state shown by the AI Shield settings section. */
    val aiModelInfo = mutableStateOf<AiModelInfo>(aiModelDownloadManager.getModelInfo())
    val aiBusy = mutableStateOf(false)

    fun refreshAiModelInfo() {
        aiModelInfo.value = aiModelDownloadManager.getModelInfo()
    }

    fun downloadAiModel(onResult: (Result<String>) -> Unit) {
        if (aiBusy.value) return
        aiBusy.value = true
        viewModelScope.launch {
            val result = aiModelDownloadManager.downloadOrUpdate()
            aiBusy.value = false
            aiModelInfo.value = aiModelDownloadManager.getModelInfo()
            onResult(result)
        }
    }

    fun updateLogs(enabled: Boolean) {
        viewModelScope.launch {
            firewallManager.updateLogs(enabled)
        }
    }


    fun updateApp(wifi: Boolean, cellular: Boolean, updateSystemApps: Boolean) {
        viewModelScope.launch {
            applicationUseCases.getApplications.execute().fold(
                ifSuccess = { applications ->
                    applications.forEach { application ->
                        if (updateSystemApps) {
                            applicationUseCases.updateApplication.execute(application.copy(internetAccess = wifi, cellularAccess = cellular))
                        } else {
                            if (!application.systemApp) {
                                applicationUseCases.updateApplication.execute(application.copy(internetAccess = wifi, cellularAccess = cellular))
                            }
                        }
                    }
                }
            )
        }
    }
    
    fun showFirewallDisableMessage() {
        Toast.makeText(
            context, 
            context.getString(com.buzzqw.bbdns.R.string.home_firewall_disable), 
            Toast.LENGTH_LONG
        ).show()
    }
}