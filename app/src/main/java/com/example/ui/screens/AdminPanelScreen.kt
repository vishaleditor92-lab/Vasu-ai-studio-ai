package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AdminAccessState
import com.example.data.model.AdminDashboardMetrics
import com.example.data.model.AdminSection
import com.example.data.model.AppConfig
import com.example.data.model.DataUiState
import com.example.data.model.ToolType
import com.example.data.model.UserProfile
import com.example.ui.components.StudioBadge
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentPink
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SubtleCyan
import com.example.viewmodel.AdminViewModel

@Composable
fun AdminPanelScreen(
    viewModel: AdminViewModel,
    isWideScreen: Boolean,
    onBack: () -> Unit,
    onShareReport: (String) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accessState by viewModel.accessState.collectAsStateWithLifecycle()
    val selectedSection by viewModel.selectedSection.collectAsStateWithLifecycle()
    val selectedDateFilter by viewModel.selectedDateFilter.collectAsStateWithLifecycle()
    val userSearchQuery by viewModel.userSearchQuery.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfig.collectAsStateWithLifecycle()
    val usersState by viewModel.usersState.collectAsStateWithLifecycle()
    val filteredUsers by viewModel.filteredUsers.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val analyticsState by viewModel.analyticsState.collectAsStateWithLifecycle()
    val filteredAnalytics by viewModel.filteredAnalytics.collectAsStateWithLifecycle()
    val video3DJobsState by viewModel.video3DJobsState.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.verifyAndStartStreams()
    }

    LaunchedEffect(viewModel) {
        viewModel.toastMessages.collect { onToast(it) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("admin_panel_screen")
    ) {
        // Top Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("admin_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Profile",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.linearGradient(listOf(NeonPurple, ElectricBlue))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AdminPanelSettings,
                        contentDescription = "Admin Control Panel",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Admin Control Panel",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when (val s = accessState) {
                            is AdminAccessState.Authorized -> "Verified Admin • ${s.email}"
                            is AdminAccessState.Checking -> "Verifying server-side role..."
                            is AdminAccessState.Denied -> "Authorization Required"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = SubtleCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isMutating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = SubtleCyan
                    )
                } else if (accessState is AdminAccessState.Authorized) {
                    StudioBadge(
                        text = if (appConfig.maintenanceMode) "MAINTENANCE" else appConfig.appStatusLabel.uppercase(),
                        accentColor = if (appConfig.maintenanceMode) AccentAmber else AccentEmerald
                    )
                }
            }
        }

        // Server-Enforced Access Gate
        when (val state = accessState) {
            is AdminAccessState.Checking -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = NeonPurple)
                        Text(
                            text = "Verifying admin permissions on Firebase...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            is AdminAccessState.Denied -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Access denied",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "Restricted Admin Area",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = state.reason,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onBack,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("admin_denied_back_button")
                            ) {
                                Text("Return to Studio")
                            }
                        }
                    }
                }
            }
            is AdminAccessState.Authorized -> {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (isWideScreen) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            AdminSection.entries.forEach { section ->
                                NavigationRailItem(
                                    selected = selectedSection == section,
                                    onClick = { viewModel.selectSection(section) },
                                    icon = {
                                        Icon(
                                            imageVector = adminSectionIcon(section),
                                            contentDescription = section.label
                                        )
                                    },
                                    label = { Text(section.label, maxLines = 1) },
                                    modifier = Modifier.testTag("admin_rail_${section.id}")
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (!isWideScreen) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(AdminSection.entries, key = { it.id }) { section ->
                                    val selected = selectedSection == section
                                    FilterChip(
                                        selected = selected,
                                        onClick = { viewModel.selectSection(section) },
                                        label = { Text(section.label) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = adminSectionIcon(section),
                                                contentDescription = section.label,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = NeonPurple.copy(alpha = 0.25f),
                                            selectedLabelColor = Color.White,
                                            selectedLeadingIconColor = SubtleCyan
                                        ),
                                        modifier = Modifier.testTag("admin_tab_${section.id}")
                                    )
                                }
                            }
                        }

                        when (selectedSection) {
                            AdminSection.DASHBOARD -> AdminDashboardSection(
                                metrics = metrics,
                                appConfig = appConfig,
                                onNavigateSection = viewModel::selectSection
                            )
                            AdminSection.USERS -> AdminUsersSection(
                                usersState = usersState,
                                filteredUsers = filteredUsers,
                                searchQuery = userSearchQuery,
                                currentAdminUid = state.uid,
                                onSearchChange = viewModel::updateUserSearchQuery,
                                onToggleRestrict = viewModel::updateUserStatus,
                                onUpdateCredits = viewModel::updateUserCredits
                            )
                            AdminSection.AI_TOOLS -> AdminToolsControlSection(
                                appConfig = appConfig,
                                onToggleTool = viewModel::toggleToolEnabled,
                                onSaveConfig = viewModel::saveConfig
                            )
                            AdminSection.VIDEO_3D -> AdminVideo3DSection(
                                jobsState = video3DJobsState,
                                appConfig = appConfig,
                                onCancelJob = viewModel::cancelQueued3DJob,
                                onSaveConfig = viewModel::saveConfig
                            )
                            AdminSection.ANALYTICS -> AdminAnalyticsSection(
                                analyticsState = analyticsState,
                                filteredAnalytics = filteredAnalytics,
                                selectedFilter = selectedDateFilter,
                                onSelectFilter = viewModel::selectDateFilter,
                                onExportReport = { onShareReport(viewModel.buildExportableReport()) }
                            )
                            AdminSection.ANNOUNCEMENTS -> AdminAnnouncementsSection(
                                announcementsState = announcementsState,
                                onSaveAnnouncement = viewModel::saveAnnouncement,
                                onToggleActive = viewModel::toggleAnnouncement,
                                onDelete = viewModel::deleteAnnouncement
                            )
                            AdminSection.AUDIT_LOGS -> AdminAuditLogsSection(
                                auditLogsState = auditLogsState
                            )
                            AdminSection.SETTINGS -> AdminAppSettingsSection(
                                appConfig = appConfig,
                                onSaveConfig = viewModel::saveConfig
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun adminSectionIcon(section: AdminSection): ImageVector = when (section) {
    AdminSection.DASHBOARD -> Icons.Rounded.Dashboard
    AdminSection.USERS -> Icons.Rounded.Group
    AdminSection.AI_TOOLS -> Icons.Rounded.Tune
    AdminSection.VIDEO_3D -> Icons.Rounded.ViewInAr
    AdminSection.ANALYTICS -> Icons.Rounded.Analytics
    AdminSection.ANNOUNCEMENTS -> Icons.Rounded.Campaign
    AdminSection.AUDIT_LOGS -> Icons.Rounded.History
    AdminSection.SETTINGS -> Icons.Rounded.Settings
}

@Composable
private fun AdminDashboardSection(
    metrics: AdminDashboardMetrics,
    appConfig: AppConfig,
    onNavigateSection: (AdminSection) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_dashboard_section")
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(NeonPurple, SubtleCyan)))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Studio Operations Overview",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StudioBadge(
                            text = if (appConfig.maintenanceMode) "Maintenance" else appConfig.appStatusLabel,
                            accentColor = if (appConfig.maintenanceMode) AccentAmber else AccentEmerald
                        )
                    }
                    Text(
                        text = "Live Firebase metrics • Default model: ${appConfig.defaultModel} • ${12 - metrics.disabledToolsCount}/12 AI tools active.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminMetricCard(
                    title = "Registered Users",
                    value = metrics.totalUsers.toString(),
                    subtitle = "${metrics.activeUsers7d} active (7d) • ${metrics.restrictedUsers} restricted",
                    accent = SubtleCyan,
                    onClick = { onNavigateSection(AdminSection.USERS) },
                    modifier = Modifier.weight(1f)
                )
                AdminMetricCard(
                    title = "AI Generations",
                    value = metrics.totalGenerations.toString(),
                    subtitle = "${metrics.failedGenerations} failed requests",
                    accent = NeonPurple,
                    onClick = { onNavigateSection(AdminSection.ANALYTICS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminMetricCard(
                    title = "3D Video Jobs",
                    value = metrics.video3DTotalJobs.toString(),
                    subtitle = "${metrics.video3DCompletedJobs} done • ${metrics.video3DFailedJobs} failed",
                    accent = ElectricBlue,
                    onClick = { onNavigateSection(AdminSection.VIDEO_3D) },
                    modifier = Modifier.weight(1f)
                )
                AdminMetricCard(
                    title = "User AI Credits",
                    value = metrics.totalCreditsRemaining.toString(),
                    subtitle = "Total pool across creators",
                    accent = AccentEmerald,
                    onClick = { onNavigateSection(AdminSection.USERS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminMetricCard(
                    title = "Disabled Tools",
                    value = metrics.disabledToolsCount.toString(),
                    subtitle = "Out of ${ToolType.entries.size} tools",
                    accent = AccentPink,
                    onClick = { onNavigateSection(AdminSection.AI_TOOLS) },
                    modifier = Modifier.weight(1f)
                )
                AdminMetricCard(
                    title = "Active Notices",
                    value = metrics.activeAnnouncementsCount.toString(),
                    subtitle = "Live on Home screen",
                    accent = AccentAmber,
                    onClick = { onNavigateSection(AdminSection.ANNOUNCEMENTS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun AdminMetricCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdminUsersSection(
    usersState: DataUiState<List<UserProfile>>,
    filteredUsers: List<UserProfile>,
    searchQuery: String,
    currentAdminUid: String,
    onSearchChange: (String) -> Unit,
    onToggleRestrict: (UserProfile, Boolean, String?) -> Unit,
    onUpdateCredits: (UserProfile, Int, String) -> Unit
) {
    var restrictTarget by remember { mutableStateOf<UserProfile?>(null) }
    var restrictReason by remember { mutableStateOf("") }
    var creditTarget by remember { mutableStateOf<UserProfile?>(null) }
    var creditsInput by remember { mutableStateOf("") }
    var creditsNote by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_users_section")
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                label = { Text("Search users by name, email, status or UID") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search users") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("admin_user_search_input")
            )
        }
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ElectricBlue.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Privacy Guard: Private user scripts, saved projects, characters, tokens and passwords are never accessible in the Admin Panel.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        when (usersState) {
            is DataUiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonPurple)
                }
            }
            is DataUiState.Error -> item {
                Text(usersState.message, color = MaterialTheme.colorScheme.error)
            }
            is DataUiState.Success -> {
                if (filteredUsers.isEmpty()) {
                    item {
                        Text(
                            text = "No matching users found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(filteredUsers, key = { it.userId.ifBlank { it.id } }) { user ->
                        val isRestricted = user.accountStatus == "restricted"
                        val uid = user.userId.ifBlank { user.id }
                        val isSelf = uid == currentAdminUid

                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(
                                1.dp,
                                if (isRestricted) MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = user.displayName + if (isSelf) " (You)" else "",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = user.email ?: "UID: ${uid.take(12)}...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    StudioBadge(
                                        text = if (isRestricted) "RESTRICTED" else "ACTIVE",
                                        accentColor = if (isRestricted) MaterialTheme.colorScheme.error else AccentEmerald
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StudioBadge(text = "${user.aiCredits} Credits", accentColor = AccentAmber)
                                    StudioBadge(text = "${user.totalGenerations} Runs", accentColor = SubtleCyan)
                                    StudioBadge(text = user.defaultLanguage, accentColor = NeonPurple)
                                }

                                if (isRestricted && !user.restrictedReason.isNullOrBlank()) {
                                    Text(
                                        text = "Reason: ${user.restrictedReason}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            creditTarget = user
                                            creditsInput = user.aiCredits.toString()
                                            creditsNote = ""
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("edit_credits_$uid")
                                    ) {
                                        Icon(Icons.Rounded.MonetizationOn, contentDescription = "Edit credits", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("AI Credits")
                                    }

                                    if (!isSelf) {
                                        Button(
                                            onClick = {
                                                if (isRestricted) {
                                                    onToggleRestrict(user, false, null)
                                                } else {
                                                    restrictTarget = user
                                                    restrictReason = ""
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isRestricted) AccentEmerald else MaterialTheme.colorScheme.error,
                                                contentColor = Color.White
                                            ),
                                            modifier = Modifier.weight(1f).height(48.dp).testTag("toggle_status_$uid")
                                        ) {
                                            Icon(
                                                imageVector = if (isRestricted) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                                                contentDescription = if (isRestricted) "Restore user" else "Restrict user",
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (isRestricted) "Restore" else "Restrict")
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

    restrictTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { restrictTarget = null },
            title = { Text("Restrict ${target.displayName}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Restricted users cannot generate new AI content until restored by an admin.")
                    OutlinedTextField(
                        value = restrictReason,
                        onValueChange = { restrictReason = it.take(200) },
                        label = { Text("Reason (shown to user)") },
                        singleLine = false,
                        maxLines = 3
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onToggleRestrict(target, true, restrictReason)
                        restrictTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Confirm Restrict") }
            },
            dismissButton = {
                TextButton(onClick = { restrictTarget = null }) { Text("Cancel") }
            }
        )
    }

    creditTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { creditTarget = null },
            title = { Text("Manage AI Credits — ${target.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Current balance: ${target.aiCredits} credits")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(25, 100, 500).forEach { bonus ->
                            OutlinedButton(
                                onClick = {
                                    val base = creditsInput.toIntOrNull() ?: target.aiCredits
                                    creditsInput = (base + bonus).coerceAtMost(100000).toString()
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) { Text("+$bonus") }
                        }
                    }
                    OutlinedTextField(
                        value = creditsInput,
                        onValueChange = { value -> creditsInput = value.filter { it.isDigit() }.take(6) },
                        label = { Text("New Credit Balance (0 - 100000)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = creditsNote,
                        onValueChange = { creditsNote = it.take(120) },
                        label = { Text("Audit note (optional)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = creditsInput.toIntOrNull() ?: target.aiCredits
                        onUpdateCredits(target, parsed, creditsNote)
                        creditTarget = null
                    }
                ) { Text("Save Credits") }
            },
            dismissButton = {
                TextButton(onClick = { creditTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminToolsControlSection(
    appConfig: AppConfig,
    onToggleTool: (ToolType, Boolean) -> Unit,
    onSaveConfig: (AppConfig, String, String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_tools_section")
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Supported Gemini Models & Fallback",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    listOf(
                        "gemini-3.8-flash" to "Gemini 3.8 Flash (Primary)",
                        "gemini-3.5-flash-lite" to "Gemini 3.5 Flash-Lite (Fast Fallback)"
                    ).forEach { (modelId, label) ->
                        val enabled = modelId in appConfig.supportedModels
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Switch(
                                checked = enabled,
                                onCheckedChange = { checked ->
                                    val updated = if (checked) {
                                        (appConfig.supportedModels + modelId).distinct()
                                    } else {
                                        (appConfig.supportedModels - modelId).ifEmpty { listOf(modelId) }
                                    }
                                    onSaveConfig(
                                        appConfig.copy(supportedModels = updated),
                                        "Updated supported models: ${updated.joinToString()}",
                                        "Supported models updated"
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        items(ToolType.entries, key = { it.id }) { tool ->
            val isEnabled = appConfig.isToolEnabled(tool.id)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    1.dp,
                    if (isEnabled) SubtleCyan.copy(alpha = 0.3f) else MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tool.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isEnabled) "Active for creators" else "Paused by administrator",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isEnabled) AccentEmerald else MaterialTheme.colorScheme.error
                        )
                    }
                    Switch(
                        checked = isEnabled,
                        onCheckedChange = { onToggleTool(tool, it) },
                        modifier = Modifier.testTag("admin_tool_switch_${tool.id}")
                    )
                }
            }
        }
    }
}
