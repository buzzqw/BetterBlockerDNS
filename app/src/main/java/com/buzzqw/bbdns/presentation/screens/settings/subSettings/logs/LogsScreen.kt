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

package com.buzzqw.bbdns.presentation.screens.settings.subSettings.logs

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.hilt.navigation.compose.hiltViewModel
import com.buzzqw.bbdns.R
import com.buzzqw.bbdns.core.utils.extensions.*
import com.buzzqw.bbdns.domain.model.Log
import com.buzzqw.bbdns.presentation.components.material.MaterialPlaceholder
import com.buzzqw.bbdns.presentation.components.material.MaterialScaffold
import com.buzzqw.bbdns.presentation.screens.home.components.SearchBar
import com.buzzqw.bbdns.presentation.screens.settings.subSettings.logs.viewModel.BulkDomainResult
import com.buzzqw.bbdns.presentation.screens.settings.subSettings.logs.viewModel.BulkDomainRules
import com.buzzqw.bbdns.presentation.screens.settings.subSettings.logs.viewModel.LogsViewModel
import com.buzzqw.bbdns.presentation.screens.settings.viewModel.SettingsViewModel
import com.buzzqw.bbdns.service.firewall.utils.Port
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.navigation.NavController
import com.buzzqw.bbdns.presentation.navigation.routes.LogRoutes
import com.buzzqw.bbdns.presentation.screens.settings.subSettings.logs.components.BlockReasonSheet
import com.buzzqw.bbdns.presentation.screens.settings.subSettings.logs.components.NetworkStatsSection
import com.buzzqw.bbdns.service.firewall.model.FirewallResult
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LogsScreen(
    onBackNavClicked: () -> Unit,
    navController: NavController,
    logsViewModel: LogsViewModel = hiltViewModel(),
    settingsViewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val networkStats = logsViewModel.networkStats.collectAsState()
    val detailedLogs = settingsViewModel.settings.value.detailedLogs
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val coroutineScope = rememberCoroutineScope()

    val filteredLogs = logsViewModel.filteredLogs.collectAsState()
    val bulkResult by logsViewModel.bulkResult.collectAsState()

    LaunchedEffect(bulkResult) {
        val result = bulkResult ?: return@LaunchedEffect
        val message = when (result) {
            is BulkDomainResult.Allowed -> if (result.count == 0) {
                context.getString(R.string.logs_bulk_no_change)
            } else {
                context.resources.getQuantityString(
                    R.plurals.logs_bulk_allowed, result.count, result.count
                )
            }
            is BulkDomainResult.Blocked -> if (result.count == 0) {
                context.getString(R.string.logs_bulk_no_change)
            } else {
                context.resources.getQuantityString(
                    R.plurals.logs_bulk_blocked, result.count, result.count
                )
            }
        }
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        logsViewModel.clearBulkResult()
    }

    val exportedMessage = stringResource(R.string.logs_export_done)
    val exportFailedMessage = stringResource(R.string.logs_export_failed)
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(LogCsv.MIME)
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch(Dispatchers.IO) {
            val ok = runCatching {
                val csv = logsViewModel.exportCsv()
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(csv.toByteArray())
                } != null
            }.getOrDefault(false)
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    if (ok) exportedMessage else exportFailedMessage,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    val onExportClick = {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        exportLauncher.launch("bbdns-log-$stamp.csv")
    }

    // DNS-blocked entry whose "Why is this blocked?" sheet is open.
    var reasonDomain by rememberSaveable { mutableStateOf<String?>(null) }
    var reasonLogId by rememberSaveable { mutableStateOf<Int?>(null) }
    val onBlockedClick: (Log) -> Unit = { log ->
        reasonDomain = log.destinationAddress
        reasonLogId = log.id
    }

    MaterialScaffold(
        topBar = {
            LogsTopBar(
                pagerState = pagerState,
                coroutineScope = coroutineScope,
                query = logsViewModel.query.value,
                onQueryChange = logsViewModel::onQueryChanged,
                onClearClick = logsViewModel::clearQuery,
                onDeleteClick = logsViewModel::deleteLogs,
                onExportClick = onExportClick,
                onBackClicked = onBackNavClicked
            )
        }
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            when (page) {
                0 -> TrafficSection(
                    logs = filteredLogs.value,
                    context = context,
                    navController = navController,
                    detailed = detailedLogs,
                    onBlockedClick = onBlockedClick,
                    onBulkAllow = { logsViewModel.allowDomains(it) },
                    onBulkBlock = { logsViewModel.blockDomains(it) }
                )
                1 -> StatsSection(networkStats = networkStats.value)
            }
        }
    }

    reasonDomain?.let { domain ->
        val logId = reasonLogId
        BlockReasonSheet(
            domain = domain,
            onDismiss = {
                reasonDomain = null
                reasonLogId = null
            },
            onOpenDetails = logId?.let { id ->
                { navController.safeNavigate(LogRoutes.Packet.createRoute(id)) }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LogsTopBar(
    pagerState: PagerState,
    coroutineScope: CoroutineScope,
    query: String,
    onQueryChange: (String) -> Unit,
    onClearClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onExportClick: () -> Unit,
    onBackClicked: () -> Unit
) {
    Column {
        SearchBar(
            text = stringResource(R.string.logs_search_packets),
            query = query,
            onQueryChange = onQueryChange,
            onClearClick = onClearClick,
            button = {
                Row {
                    IconButton(onClick = onExportClick) {
                        Icon(Icons.Rounded.Save, contentDescription = stringResource(R.string.logs_export))
                    }
                    IconButton(onClick = onDeleteClick) {
                        Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.logs_delete_all))
                    }
                }
            },
            onBackClicked = onBackClicked
        )

        // Mode selection buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(35.dp, 0.dp, 35.dp, 30.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            SectionButton(
                pagerState = pagerState,
                coroutineScope = coroutineScope,
                pageIndex = 0,
                icon = Icons.Rounded.Description,
                label = stringResource(R.string.logs_traffic),
                shape = RoundedCornerShape(topStart = 32.dp, bottomStart = 32.dp)
            )
            SectionButton(
                pagerState = pagerState,
                coroutineScope = coroutineScope,
                pageIndex = 1,
                icon = Icons.Rounded.Analytics,
                label = stringResource(R.string.logs_stats),
                shape = RoundedCornerShape(topEnd = 32.dp, bottomEnd = 32.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RowScope.SectionButton(
    pagerState: PagerState,
    coroutineScope: CoroutineScope,
    pageIndex: Int,
    icon: ImageVector,
    label: String,
    shape: RoundedCornerShape
) {
    val isSelected = pagerState.currentPage == pageIndex

    Box(
        modifier = Modifier
            .height(48.dp)
            .weight(1f)
            .clip(shape)
            .background(
                color = if (isSelected)
                    MaterialTheme.colorScheme.surfaceContainer
                else
                    MaterialTheme.colorScheme.surfaceContainerLow
            )
            .clickable {
                coroutineScope.launch {
                    pagerState.animateScrollToPage(pageIndex)
                }
            }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = if (isSelected)
                    MaterialTheme.colorScheme.onSurface
                else
                    MaterialTheme.colorScheme.outline
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                maxLines = 1,
                color = if (isSelected)
                    MaterialTheme.colorScheme.onSurface
                else
                    MaterialTheme.colorScheme.outline
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrafficSection(
    logs: List<List<Log>>,
    context: Context,
    navController: NavController,
    detailed: Boolean = false,
    onBlockedClick: ((Log) -> Unit)? = null,
    onBulkAllow: (List<String>) -> Unit = {},
    onBulkBlock: (List<String>) -> Unit = {}
) {
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val shown = remember(logs, filter) {
        when (filter) {
            1 -> logs.map { group -> group.filter { it.isDnsLog() } }.filter { it.isNotEmpty() }
            2 -> logs.map { group -> group.filterNot { it.isDnsLog() } }.filter { it.isNotEmpty() }
            3 -> logs.map { group -> group.filter { it.packetStatus != FirewallResult.ACCEPT } }
                .filter { it.isNotEmpty() }
            else -> logs
        }
    }

    // Selection is only active while the user is picking domains: the default
    // log view keeps its simple look.
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<Int>()) }
    val selectableIds = remember(shown) {
        shown.flatten().filter { it.selectableDomain() != null }.map { it.id }.toSet()
    }
    val selectedDomains = remember(shown, selectedIds) {
        shown.flatten()
            .filter { it.id in selectedIds }
            .mapNotNull { it.selectableDomain() }
            .distinct()
    }
    val allSelected = selectableIds.isNotEmpty() && selectableIds.all { it in selectedIds }
    val exitSelection = {
        selectionMode = false
        selectedIds = emptySet()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        if (selectionMode) {
            BulkSelectionBar(
                selectedCount = selectedDomains.size,
                allSelected = allSelected,
                hasSelection = selectedDomains.isNotEmpty(),
                onToggleAll = { selectedIds = if (allSelected) emptySet() else selectableIds },
                onAllow = {
                    if (selectedDomains.isNotEmpty()) onBulkAllow(selectedDomains)
                    exitSelection()
                },
                onBlock = {
                    if (selectedDomains.isNotEmpty()) onBulkBlock(selectedDomains)
                    exitSelection()
                },
                onCancel = exitSelection
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    R.string.logs_filter_all,
                    R.string.logs_filter_dns,
                    R.string.logs_filter_packets,
                    R.string.logs_filter_blocked,
                ).forEachIndexed { index, label ->
                    FilterChip(
                        selected = filter == index,
                        onClick = { filter = index },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
        }

        if (shown.isEmpty()) {
            MaterialPlaceholder(
                placeholderIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        modifier = Modifier.scale(2f),
                        tint = MaterialTheme.colorScheme.outline
                    )
                },
                placeholderText = stringResource(R.string.logs_no_logs)
            )
        } else {
            LazyColumn(
                modifier = Modifier.clip(RoundedCornerShape(8.dp))
            ) {
                items(
                    items = shown,
                    key = { logGroup -> logGroup.firstOrNull()?.id ?: 0 }
                ) { logGroup ->
                    LogGroupCard(
                        logGroup = logGroup,
                        context = context,
                        navController = navController,
                        detailed = detailed,
                        onBlockedClick = onBlockedClick,
                        selectionMode = selectionMode,
                        selectedIds = selectedIds,
                        onToggleSelection = { log ->
                            selectedIds = if (log.id in selectedIds) {
                                selectedIds - log.id
                            } else {
                                selectedIds + log.id
                            }
                        },
                        onLongPressLog = { log ->
                            if (log.selectableDomain() != null) {
                                selectionMode = true
                                if (log.id !in selectedIds) selectedIds = selectedIds + log.id
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun BulkSelectionBar(
    selectedCount: Int,
    allSelected: Boolean,
    hasSelection: Boolean,
    onToggleAll: () -> Unit,
    onAllow: () -> Unit,
    onBlock: () -> Unit,
    onCancel: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.logs_bulk_selected, selectedCount),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onToggleAll,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(stringResource(if (allSelected) R.string.logs_bulk_select_none else R.string.logs_bulk_select_all))
            }
            TextButton(
                onClick = onAllow,
                enabled = hasSelection,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(stringResource(R.string.common_allow))
            }
            TextButton(
                onClick = onBlock,
                enabled = hasSelection,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(stringResource(R.string.logs_bulk_block))
            }
            IconButton(onClick = onCancel) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.logs_bulk_cancel))
            }
        }
    }
}

@Composable
fun PacketsSection(
    logs: List<List<Log>>,
    context: Context,
    navController: NavController,
    detailed: Boolean = false,
    onBlockedClick: ((Log) -> Unit)? = null
) {
    // Packets excludes DNS entries so the two tabs never show the same rows.
    val packetsWithDomains = remember(logs) {
        logs.map { group -> group.filterNot { it.isDnsLog() } }
            .filter { it.isNotEmpty() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        if (packetsWithDomains.isEmpty()) {
            MaterialPlaceholder(
                placeholderIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        modifier = Modifier.scale(2f),
                        tint = MaterialTheme.colorScheme.outline
                    )
                },
                placeholderText = stringResource(R.string.logs_no_logs)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
            ) {
                items(
                    items = packetsWithDomains,
                    key = { logGroup -> logGroup.firstOrNull()?.id ?: 0 }
                ) { logGroup ->
                    LogGroupCard(
                        logGroup = logGroup,
                        context = context,
                        navController = navController,
                        detailed = detailed,
                        onBlockedClick = onBlockedClick
                    )
                }
            }
        }
    }
}

/** A DNS-blocked entry with a domain can open the "Why is this blocked?" sheet. */
private fun Log.canExplainBlock(): Boolean =
    packetStatus == FirewallResult.DNS_BLOCKED && !destinationAddress.isNullOrBlank()

/** A log entry belongs to the DNS tab when it is a DNS query/answer or a DNS block. */
private fun Log.isDnsLog(): Boolean =
    destinationPort == "53" ||
        sourcePort == "53" ||
        packetStatus == FirewallResult.DNS_BLOCKED

/** The domain a log row can turn into an allow/block rule, if it has one. */
private fun Log.selectableDomain(): String? =
    destinationAddress?.let(BulkDomainRules::normalize)

@Composable
fun DnsRequestsSection(
    logs: List<List<Log>>,
    context: Context,
    navController: NavController,
    detailed: Boolean = false,
    onBlockedClick: ((Log) -> Unit)? = null
) {
    val dnsLogs = remember(logs) {
        logs.map { logGroup ->
            logGroup.filter { it.isDnsLog() }
        }.filter { it.isNotEmpty() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        if (dnsLogs.isEmpty()) {
            MaterialPlaceholder(
                placeholderIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Dns,
                        contentDescription = null,
                        modifier = Modifier.scale(2f),
                        tint = MaterialTheme.colorScheme.outline
                    )
                },
                placeholderText = stringResource(R.string.logs_no_dns_requests)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
            ) {
                items(
                    items = dnsLogs,
                    key = { logGroup -> logGroup.firstOrNull()?.id ?: 0 }
                ) { logGroup ->
                    LogGroupCard(
                        logGroup = logGroup,
                        context = context,
                        navController = navController,
                        detailed = detailed,
                        onBlockedClick = onBlockedClick
                    )
                }
            }
        }
    }
}

@Composable
fun StatsSection(networkStats: com.buzzqw.bbdns.domain.model.NetworkStatsState) {
    com.buzzqw.bbdns.presentation.screens.stats.StatsContent(stats = networkStats)
}

@Composable
fun LogsContent(
    logs: List<List<Log>>,
    context: Context,
    navController: NavController,
    detailed: Boolean = false,
    onBlockedClick: ((Log) -> Unit)? = null
) {
    if (logs.isEmpty()) {
        MaterialPlaceholder(
            placeholderIcon = {
                Icon(
                    imageVector = Icons.Rounded.FileCopy,
                    contentDescription = null,
                    modifier = Modifier.scale(2f),
                    tint = MaterialTheme.colorScheme.outline
                )
            },
            placeholderText = stringResource(R.string.logs_no_logs)
        )
    } else {
        LazyColumn(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
        ) {
            items(logs) { logGroup ->
                if (logGroup.firstOrNull()?.packageID != 0) {
                    LogGroupCard(
                        logGroup = logGroup,
                        context = context,
                        navController = navController,
                        detailed = detailed,
                        onBlockedClick = onBlockedClick
                    )
                }
            }
        }
    }
}

@Composable
fun LogGroupCard(
    logGroup: List<Log>,
    context: Context,
    includeHeader: Boolean = true,
    navController: NavController,
    detailed: Boolean = false,
    onBlockedClick: ((Log) -> Unit)? = null,
    selectionMode: Boolean = false,
    selectedIds: Set<Int> = emptySet(),
    onToggleSelection: ((Log) -> Unit)? = null,
    onLongPressLog: ((Log) -> Unit)? = null
) {
    val application = context.uidToApplication(logGroup.first().packageID)
    val iconBitmap = application?.getApplicationIcon(
        context.packageManager,
        MaterialTheme.colorScheme.onSurface.toArgb(),
        context = context
    )?.toBitmap()?.asImageBitmap()
    val appName = application?.getApplicationName(context.packageManager)
        ?: stringResource(R.string.logs_unknown_app)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .background(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            )
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            if (includeHeader) {
                ApplicationHeader(
                    appName = appName,
                    appIcon = iconBitmap,
                    timestamp = logGroup.first().time.toFormattedDateTime()
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
            LogDetails(
                logGroup,
                navController,
                detailed,
                onBlockedClick,
                selectionMode = selectionMode,
                selectedIds = selectedIds,
                onToggleSelection = onToggleSelection,
                onLongPressLog = onLongPressLog
            )
        }
    }
}

@Composable
fun ApplicationHeader(appName: String, appIcon: androidx.compose.ui.graphics.ImageBitmap?, timestamp: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        appIcon?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = appName,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp)
        )
        Text(
            text = timestamp,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LogDetails(
    logs: List<Log>,
    navController: NavController,
    detailed: Boolean = false,
    onBlockedClick: ((Log) -> Unit)? = null,
    selectionMode: Boolean = false,
    selectedIds: Set<Int> = emptySet(),
    onToggleSelection: ((Log) -> Unit)? = null,
    onLongPressLog: ((Log) -> Unit)? = null
) {
    Column(
        modifier = Modifier.clip(RoundedCornerShape(10.dp))
    ) {
        logs.forEach { log ->
            val color = when (log.packetStatus) {
                FirewallResult.ACCEPT -> Color.Unspecified
                FirewallResult.DROP -> MaterialTheme.colorScheme.error
                FirewallResult.DNS_BLOCKED -> MaterialTheme.colorScheme.error
            }

            val explainBlock = onBlockedClick != null && log.canExplainBlock()
            val selectable = onLongPressLog != null && log.selectableDomain() != null
            val selected = selectionMode && log.id in selectedIds
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = if (selected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    )
                    .combinedClickable(
                        onClickLabel = stringResource(
                            if (explainBlock && !selectionMode) {
                                R.string.block_reason_title
                            } else {
                                R.string.logs_open_details
                            }
                        ),
                        onLongClickLabel = if (selectable) {
                            stringResource(R.string.logs_bulk_select_domain)
                        } else {
                            null
                        },
                        onLongClick = if (selectable) {
                            { onLongPressLog.invoke(log) }
                        } else {
                            null
                        }
                    ) {
                        if (selectionMode) {
                            if (selectable) onToggleSelection?.invoke(log)
                        } else if (explainBlock) {
                            onBlockedClick.invoke(log)
                        } else {
                            navController.safeNavigate(LogRoutes.Packet.createRoute(log.id))
                        }
                    }
            ) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 10.dp, vertical = 1.dp)
                        .weight(1f)
                        .heightIn(min = 30.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (selectionMode && selectable) {
                        Icon(
                            imageVector = if (selected) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.RadioButtonUnchecked
                            },
                            contentDescription = null,
                            tint = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        color = color,
                        text = (log.destinationPort.toIntOrNull()?.let { Port.getServiceName(it) } ?: log.destinationPort).uppercase(Locale.ROOT),
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        color = color,
                        text = if (log.destinationAddress != null) {
                            if (detailed) log.destinationAddress else extractBaseDomain(log.destinationAddress)
                        } else log.destinationIP,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .weight(2f)
                            .padding(horizontal = 8.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Icon(
                        tint = if (color != MaterialTheme.colorScheme.error) LocalContentColor.current else color,
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
            if (detailed) {
                Text(
                    text = stringResource(
                        R.string.logs_detailed_endpoint,
                        log.protocol,
                        log.sourceIP,
                        log.sourcePort,
                        log.destinationIP,
                        log.destinationPort
                    ),
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 1.dp)
                )
            }
            Spacer(modifier = Modifier.height(1.dp))
        }
    }
}

fun extractBaseDomain(fullDomain: String): String {
    return try {
        val url = URL("http://$fullDomain")
        val host = url.host
        val parts = host.split(".")
        if (parts.size >= 2) {
            "${parts[parts.size - 2]}.${parts[parts.size - 1]}"
        } else {
            host
        }
    } catch (e: Exception) {
        fullDomain
    }
}