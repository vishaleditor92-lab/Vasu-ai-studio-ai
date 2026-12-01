package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminAuditLog
import com.example.data.model.AdminDateFilter
import com.example.data.model.Announcement
import com.example.data.model.AppConfig
import com.example.data.model.DailyAnalytics
import com.example.data.model.DataUiState
import com.example.data.model.ToolType
import com.example.data.model.Video3DJob
import com.example.ui.components.StudioBadge
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SubtleCyan
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun AdminVideo3DSection(
    jobsState: DataUiState<List<Video3DJob>>,
    appConfig: AppConfig,
    onCancelJob: (Video3DJob) -> Unit,
    onSaveConfig: (AppConfig, String, String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_video_3d_section")
    ) {
        // Provider honesty banner
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = "3D Renderer Status", tint = AccentAmber)
                        Text(
                            text = if (appConfig.video3DProviderConnected) {
                                "External 3D Video API: Configured"
                            } else {
                                "3D Execution Mode: Prompt & Scene Plan Only"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = if (appConfig.video3DProviderConnected) {
                            "3D video jobs are flagged for external rendering integration."
                        } else {
                            "No external MP4 3D video rendering provider is connected yet. Jobs below accurately reflect Gemini 3D prompt, scene plan, Image-to-3D, and character generation runs."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Allowed Ratios:", style = MaterialTheme.typography.labelMedium)
                        listOf("9:16", "16:9", "1:1").forEach { ratio ->
                            val selected = ratio in appConfig.video3DAllowedRatios
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val updated = if (selected) {
                                        (appConfig.video3DAllowedRatios - ratio).ifEmpty { listOf(ratio) }
                                    } else {
                                        (appConfig.video3DAllowedRatios + ratio).distinct()
                                    }
                                    onSaveConfig(
                                        appConfig.copy(video3DAllowedRatios = updated),
                                        "Updated 3D allowed ratios: ${updated.joinToString()}",
                                        "3D ratios updated"
                                    )
                                },
                                label = { Text(ratio) }
                            )
                        }
                    }
                }
            }
        }

        when (jobsState) {
            is DataUiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonPurple)
                }
            }
            is DataUiState.Error -> item {
                Text(jobsState.message, color = MaterialTheme.colorScheme.error)
            }
            is DataUiState.Success -> {
                if (jobsState.data.isEmpty()) {
                    item {
                        Text(
                            text = "No AI 3D Video Studio requests logged yet. Generate a 3D scene plan, Image-to-3D prompt, or 3D character to see live job telemetry here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(jobsState.data, key = { it.id }) { job ->
                        val statusColor = when (job.status) {
                            "completed" -> AccentEmerald
                            "queued" -> SubtleCyan
                            "failed" -> MaterialTheme.colorScheme.error
                            else -> AccentAmber
                        }
                        val timeText = job.createdAt?.toDate()?.let {
                            SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(it)
                        } ?: "Just now"

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${job.styleMode} (${job.workflowType})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    StudioBadge(text = job.status.uppercase(), accentColor = statusColor)
                                }
                                Text(
                                    text = "${job.aspectRatio} • ${job.duration} • ${job.modelUsed} • $timeText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "User: ${job.userId.take(10)}... • Mode: ${job.executionMode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SubtleCyan
                                )
                                if (!job.errorMessage.isNullOrBlank()) {
                                    Text(
                                        text = "Detail: ${job.errorMessage}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                if (job.status == "queued") {
                                    OutlinedButton(
                                        onClick = { onCancelJob(job) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.height(48.dp).testTag("cancel_3d_job_${job.id}")
                                    ) {
                                        Icon(Icons.Rounded.Cancel, contentDescription = "Cancel queued job", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Cancel Queued Job")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminAnalyticsSection(
    analyticsState: DataUiState<List<DailyAnalytics>>,
    filteredAnalytics: List<DailyAnalytics>,
    selectedFilter: AdminDateFilter,
    onSelectFilter: (AdminDateFilter) -> Unit,
    onExportReport: () -> Unit
) {
    val totalGens = filteredAnalytics.sumOf { it.totalGenerations }
    val failedGens = filteredAnalytics.sumOf { it.failedGenerations }
    val total3D = filteredAnalytics.sumOf { it.video3DRequests }
    val failed3D = filteredAnalytics.sumOf { it.video3DFailures }
    val successRate = if (totalGens > 0L) ((totalGens - failedGens) * 100.0 / totalGens) else 100.0

    val toolTotals = remember(filteredAnalytics) {
        val map = mutableMapOf<String, Long>()
        filteredAnalytics.forEach { day ->
            day.toolCounts.forEach { (k, v) -> map[k] = (map[k] ?: 0L) + v }
        }
        map.entries.sortedByDescending { it.value }
    }
    val maxToolCount = toolTotals.firstOrNull()?.value?.coerceAtLeast(1L) ?: 1L

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_analytics_section")
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(AdminDateFilter.entries, key = { it.name }) { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { onSelectFilter(filter) },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag("analytics_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }
        }

        item {
            Button(
                onClick = onExportReport,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeonPurple, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("export_analytics_report_button")
            ) {
                Icon(Icons.Rounded.Share, contentDescription = "Export aggregate report", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Export Aggregate Report (${selectedFilter.label})")
            }
        }

        when (analyticsState) {
            is DataUiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonPurple)
                }
            }
            is DataUiState.Error -> item {
                Text(analyticsState.message, color = MaterialTheme.colorScheme.error)
            }
            is DataUiState.Success -> {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, SubtleCyan.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Range Totals (${selectedFilter.label})", style = MaterialTheme.typography.titleMedium)
                            Text("Total AI Generations: $totalGens", style = MaterialTheme.typography.bodyMedium, color = SubtleCyan)
                            Text("Failed Requests: $failedGens", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                            Text(
                                text = "Success Rate: ${String.format(Locale.US, "%.1f", successRate)}%",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AccentEmerald
                            )
                            Text(
                                text = "3D Studio Runs: $total3D (Failures: $failed3D)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = "Tool Usage Breakdown",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                if (toolTotals.isEmpty()) {
                    item {
                        Text(
                            text = "No AI generations recorded for ${selectedFilter.label}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(toolTotals, key = { it.key }) { (toolId, count) ->
                        val label = ToolType.entries.firstOrNull { it.id == toolId }?.title ?: toolId
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(label, style = MaterialTheme.typography.bodyMedium)
                                Text(count.toString(), style = MaterialTheme.typography.titleSmall, color = SubtleCyan)
                            }
                            LinearProgressIndicator(
                                progress = { (count.toFloat() / maxToolCount.toFloat()).coerceIn(0f, 1f) },
                                color = NeonPurple,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().height(8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminAnnouncementsSection(
    announcementsState: DataUiState<List<Announcement>>,
    onSaveAnnouncement: (String?, String, String, String, Boolean) -> Unit,
    onToggleActive: (Announcement, Boolean) -> Unit,
    onDelete: (Announcement) -> Unit
) {
    var editingAnnouncement by remember { mutableStateOf<Announcement?>(null) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Announcement?>(null) }

    var draftTitle by remember { mutableStateOf("") }
    var draftMessage by remember { mutableStateOf("") }
    var draftSeverity by remember { mutableStateOf("info") }
    var draftActive by remember { mutableStateOf(true) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_announcements_section")
    ) {
        item {
            Button(
                onClick = {
                    editingAnnouncement = null
                    draftTitle = ""
                    draftMessage = ""
                    draftSeverity = "info"
                    draftActive = true
                    showEditorDialog = true
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeonPurple, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_announcement_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create announcement")
                Spacer(Modifier.width(8.dp))
                Text("Create New Announcement")
            }
        }

        when (announcementsState) {
            is DataUiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonPurple)
                }
            }
            is DataUiState.Error -> item {
                Text(announcementsState.message, color = MaterialTheme.colorScheme.error)
            }
            is DataUiState.Success -> {
                if (announcementsState.data.isEmpty()) {
                    item {
                        Text(
                            text = "No announcements yet. Published announcements appear live on every creator's Home screen.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(announcementsState.data, key = { it.id }) { item ->
                        val badgeColor = when (item.severity) {
                            "warning" -> AccentAmber
                            "promo" -> NeonPurple
                            else -> SubtleCyan
                        }
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        StudioBadge(text = item.severity.uppercase(), accentColor = badgeColor)
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Switch(
                                        checked = item.active,
                                        onCheckedChange = { onToggleActive(item, it) }
                                    )
                                }
                                Text(
                                    text = item.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(
                                        onClick = {
                                            editingAnnouncement = item
                                            draftTitle = item.title
                                            draftMessage = item.message
                                            draftSeverity = item.severity
                                            draftActive = item.active
                                            showEditorDialog = true
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit announcement", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit")
                                    }
                                    TextButton(
                                        onClick = { deleteTarget = item },
                                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete announcement", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Delete")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditorDialog) {
        AlertDialog(
            onDismissRequest = { showEditorDialog = false },
            title = { Text(if (editingAnnouncement == null) "Publish Announcement" else "Edit Announcement") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it.take(100) },
                        label = { Text("Title") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = draftMessage,
                        onValueChange = { draftMessage = it.take(400) },
                        label = { Text("Message") },
                        minLines = 3,
                        maxLines = 5
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("info", "promo", "warning").forEach { sev ->
                            FilterChip(
                                selected = draftSeverity == sev,
                                onClick = { draftSeverity = sev },
                                label = { Text(sev.replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Visible to creators now")
                        Switch(checked = draftActive, onCheckedChange = { draftActive = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveAnnouncement(
                            editingAnnouncement?.id,
                            draftTitle,
                            draftMessage,
                            draftSeverity,
                            draftActive
                        )
                        showEditorDialog = false
                    },
                    enabled = draftTitle.isNotBlank() && draftMessage.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditorDialog = false }) { Text("Cancel") }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Announcement?") },
            text = { Text("Remove \"${target.title}\" permanently?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(target)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun AdminAuditLogsSection(
    auditLogsState: DataUiState<List<AdminAuditLog>>
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_audit_logs_section")
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = NeonPurple.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Immutable Audit Trail: Admin actions are append-only in Firestore and cannot be edited or deleted from the app.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        when (auditLogsState) {
            is DataUiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonPurple)
                }
            }
            is DataUiState.Error -> item {
                Text(auditLogsState.message, color = MaterialTheme.colorScheme.error)
            }
            is DataUiState.Success -> {
                if (auditLogsState.data.isEmpty()) {
                    item {
                        Text(
                            text = "No admin actions recorded yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(auditLogsState.data, key = { it.id }) { log ->
                        val timeText = log.createdAt?.toDate()?.let {
                            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(it)
                        } ?: "Just now"
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StudioBadge(text = log.action, accentColor = SubtleCyan)
                                    Text(
                                        text = timeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = log.details.ifBlank { log.target },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Target: ${log.target} • Admin: ${log.adminUid.take(10)}...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminAppSettingsSection(
    appConfig: AppConfig,
    onSaveConfig: (AppConfig, String, String) -> Unit
) {
    var maintenanceMode by remember { mutableStateOf(appConfig.maintenanceMode) }
    var maintenanceMessage by remember { mutableStateOf(appConfig.maintenanceMessage) }
    var statusLabel by remember { mutableStateOf(appConfig.appStatusLabel) }
    var dailyLimit by remember { mutableStateOf(appConfig.dailyGenerationLimit.toString()) }
    var maxScenes by remember { mutableStateOf(appConfig.maxScenesPerRequest.toString()) }
    var allowFallback by remember { mutableStateOf(appConfig.allowFastModelFallback) }
    var defaultModel by remember { mutableStateOf(appConfig.defaultModel) }

    LaunchedEffect(appConfig) {
        maintenanceMode = appConfig.maintenanceMode
        maintenanceMessage = appConfig.maintenanceMessage
        statusLabel = appConfig.appStatusLabel
        dailyLimit = appConfig.dailyGenerationLimit.toString()
        maxScenes = appConfig.maxScenesPerRequest.toString()
        allowFallback = appConfig.allowFastModelFallback
        defaultModel = appConfig.defaultModel
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_settings_section")
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    1.dp,
                    if (maintenanceMode) AccentAmber else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Warning, contentDescription = "Maintenance mode", tint = AccentAmber)
                            Column {
                                Text("Maintenance Mode", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Pauses studio access for non-admin creators",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = maintenanceMode,
                            onCheckedChange = { maintenanceMode = it },
                            modifier = Modifier.testTag("admin_maintenance_switch")
                        )
                    }

                    OutlinedTextField(
                        value = maintenanceMessage,
                        onValueChange = { maintenanceMessage = it.take(300) },
                        label = { Text("Maintenance Banner Message") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("App Operational Status", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Operational", "Degraded", "Maintenance").forEach { label ->
                            FilterChip(
                                selected = statusLabel == label,
                                onClick = { statusLabel = label },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("AI Generation Limits & Default Engine", style = MaterialTheme.typography.titleMedium)

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = dailyLimit,
                            onValueChange = { dailyLimit = it.filter { ch -> ch.isDigit() }.take(4) },
                            label = { Text("Daily Limit (1-1000)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxScenes,
                            onValueChange = { maxScenes = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("Max Scenes (1-12)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("Default Gemini Model", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("gemini-3.8-flash" to "3.8 Flash", "gemini-3.5-flash-lite" to "3.5 Flash-Lite").forEach { (id, label) ->
                            FilterChip(
                                selected = defaultModel == id,
                                onClick = { defaultModel = id },
                                label = { Text(label) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Automatic Fast-Model Fallback", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Auto-switch to Flash-Lite if primary Gemini model is busy",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = allowFallback, onCheckedChange = { allowFallback = it })
                    }

                    Button(
                        onClick = {
                            val nextConfig = appConfig.copy(
                                maintenanceMode = maintenanceMode,
                                maintenanceMessage = maintenanceMessage.ifBlank {
                                    "AI Shorts Maker is undergoing scheduled maintenance. Please check back shortly."
                                },
                                appStatusLabel = if (maintenanceMode) "Maintenance" else statusLabel,
                                dailyGenerationLimit = (dailyLimit.toIntOrNull() ?: 50).coerceIn(1, 1000),
                                maxScenesPerRequest = (maxScenes.toIntOrNull() ?: 8).coerceIn(1, 12),
                                defaultModel = defaultModel,
                                allowFastModelFallback = allowFallback
                            )
                            onSaveConfig(
                                nextConfig,
                                "Saved settings: maintenance=$maintenanceMode, status=${nextConfig.appStatusLabel}, dailyLimit=${nextConfig.dailyGenerationLimit}, defaultModel=$defaultModel",
                                "App settings saved & synced"
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonPurple, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_admin_settings_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = "Save settings")
                        Spacer(Modifier.width(8.dp))
                        Text("Save & Sync App Settings", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
