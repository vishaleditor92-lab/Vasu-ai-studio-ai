package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.data.model.AdminAccessState
import com.example.data.model.StudioOptions
import com.example.data.model.UserProfile
import com.example.ui.components.OptionChipSelector
import com.example.ui.components.StudioBadge
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SubtleCyan

@Composable
fun ProfileSettingsScreen(
    userProfile: UserProfile,
    savedProjectCount: Int,
    adminAccessState: AdminAccessState = AdminAccessState.Denied("", isPermissionDenied = true),
    onRefreshAdminAccess: () -> Unit = {},
    onOpenAdminPanel: () -> Unit = {},
    onUpdateLanguage: (String) -> Unit,
    onUpdateTheme: (String) -> Unit,
    onUpdateAiModel: (String) -> Unit,
    onUpdateCreativity: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showAppInfoDialog by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (adminAccessState !is AdminAccessState.Authorized) {
            onRefreshAdminAccess()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("profile_settings_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Profile & Studio Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Personalize your AI creator engine, default language & theme.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Creator Profile Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    1.dp,
                    Brush.horizontalGradient(listOf(NeonPurple.copy(alpha = 0.6f), SubtleCyan.copy(alpha = 0.5f)))
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        if (!userProfile.photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = userProfile.photoUrl,
                                contentDescription = "Creator avatar",
                                placeholder = painterResource(R.drawable.img_creator_avatar_1796028524850),
                                error = painterResource(R.drawable.img_creator_avatar_1796028524850),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.img_creator_avatar_1796028524850),
                                contentDescription = "Creator avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = userProfile.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!userProfile.email.isNullOrBlank()) {
                            Text(
                                text = userProfile.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StudioBadge(text = "$savedProjectCount Projects", accentColor = SubtleCyan)
                            StudioBadge(text = "${userProfile.aiCredits} Credits", accentColor = AccentAmber)
                        }
                    }
                }
            }
        }

        // Secure Admin Panel Entry (strictly gated by server-verified AdminAccessState)
        when (adminAccessState) {
            is AdminAccessState.Authorized -> {
                item {
                    Card(
                        onClick = onOpenAdminPanel,
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.4.dp,
                            Brush.horizontalGradient(listOf(NeonPurple, ElectricBlue, SubtleCyan))
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_admin_panel_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(Brush.linearGradient(listOf(NeonPurple, ElectricBlue))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AdminPanelSettings,
                                    contentDescription = "Open Admin Control Panel",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Admin Control Panel",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    StudioBadge(text = "VERIFIED", accentColor = AccentEmerald)
                                }
                                Text(
                                    text = "Users, AI credits, tool controls, 3D jobs, analytics, notices & audit logs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Open Admin Panel",
                                tint = SubtleCyan
                            )
                        }
                    }
                }
            }
            is AdminAccessState.Checking -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_role_checking_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = SubtleCyan
                            )
                            Text(
                                text = "Verifying studio account permissions...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            is AdminAccessState.Denied -> {
                if (!adminAccessState.isPermissionDenied) {
                    item {
                        Surface(
                            onClick = onRefreshAdminAccess,
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("retry_admin_role_check_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Retry permission check",
                                    tint = AccentAmber,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Permission check timed out — Tap to retry",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Language Settings
        item {
            SettingsSectionCard(
                icon = Icons.Rounded.Language,
                title = "Language Settings",
                subtitle = "Default language pre-selected in all 11 AI creator tools"
            ) {
                OptionChipSelector(
                    label = "Default Creator Language",
                    options = StudioOptions.languages,
                    selected = userProfile.defaultLanguage,
                    onSelect = onUpdateLanguage
                )
            }
        }

        // Theme Settings
        item {
            SettingsSectionCard(
                icon = Icons.Rounded.Palette,
                title = "Theme Settings",
                subtitle = "Switch between Neon Dark, AMOLED Pitch Black, and Deep Studio Blue"
            ) {
                val labels = StudioOptions.themeModes.map { it.second }
                val currentLabel = StudioOptions.themeModes
                    .firstOrNull { it.first == userProfile.themeMode }?.second
                    ?: StudioOptions.themeModes.first().second

                OptionChipSelector(
                    label = "Studio Appearance",
                    options = labels,
                    selected = currentLabel,
                    onSelect = { selectedLabel ->
                        val key = StudioOptions.themeModes.firstOrNull { it.second == selectedLabel }?.first ?: "dark"
                        onUpdateTheme(key)
                    }
                )
            }
        }

        // AI Configuration
        item {
            SettingsSectionCard(
                icon = Icons.Rounded.AutoAwesome,
                title = "AI Configuration",
                subtitle = "Powered securely by Gemini via Firebase AI Logic & App Check"
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AccentEmerald.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, AccentEmerald.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = "AI Backend Status",
                            tint = AccentEmerald,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Firebase AI Logic Active",
                                style = MaterialTheme.typography.titleSmall,
                                color = AccentEmerald
                            )
                            Text(
                                text = "Zero client-side API keys. Every Gemini request is attested via Firebase App Check.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                val modelLabels = StudioOptions.aiModels.map { it.second }
                val currentModelLabel = StudioOptions.aiModels
                    .firstOrNull { it.first == userProfile.aiModel }?.second
                    ?: StudioOptions.aiModels.first().second

                OptionChipSelector(
                    label = "Gemini AI Engine",
                    options = modelLabels,
                    selected = currentModelLabel,
                    onSelect = { selectedLabel ->
                        val key = StudioOptions.aiModels.firstOrNull { it.second == selectedLabel }?.first
                            ?: "gemini-3.8-flash"
                        onUpdateAiModel(key)
                    }
                )

                Spacer(modifier = Modifier.height(6.dp))

                val creativityLabels = StudioOptions.creativityLevels.map { it.second }
                val currentCreativityLabel = StudioOptions.creativityLevels
                    .firstOrNull { it.first == userProfile.creativityLevel }?.second
                    ?: StudioOptions.creativityLevels.first().second

                OptionChipSelector(
                    label = "Generation Creativity",
                    options = creativityLabels,
                    selected = currentCreativityLabel,
                    onSelect = { selectedLabel ->
                        val key = StudioOptions.creativityLevels.firstOrNull { it.second == selectedLabel }?.first
                            ?: "balanced"
                        onUpdateCreativity(key)
                    }
                )
            }
        }

        // App Information & Privacy
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    SettingsActionRow(
                        icon = Icons.Rounded.Info,
                        title = "App Information",
                        subtitle = "AI Shorts Maker – AI Creator Studio • v${BuildConfig.VERSION_NAME}",
                        onClick = { showAppInfoDialog = true },
                        testTag = "app_info_row"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    SettingsActionRow(
                        icon = Icons.Rounded.PrivacyTip,
                        title = "Privacy & Data Security",
                        subtitle = "How your saved scripts, prompts & Google account are protected",
                        onClick = { showPrivacyDialog = true },
                        testTag = "privacy_info_row"
                    )
                }
            }
        }

        // Sign Out Button
        item {
            OutlinedButton(
                onClick = { showSignOutConfirm = true },
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = "Sign Out",
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out of Google Account")
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showAppInfoDialog) {
        val roleLabel = if (adminAccessState is AdminAccessState.Authorized) {
            "Verified Studio Admin"
        } else {
            "Creator Account"
        }
        AlertDialog(
            onDismissRequest = { showAppInfoDialog = false },
            title = { Text("AI Shorts Maker – AI Creator Studio") },
            text = {
                Text(
                    "Tagline: Create Smarter. Create Faster.\n\n" +
                        "Version: ${BuildConfig.VERSION_NAME}\n" +
                        "Signed-in Account: ${userProfile.email ?: userProfile.displayName}\n" +
                        "Account Role: $roleLabel\n" +
                        "AI Backend: Google Gemini via Firebase AI Logic (App Check Protected)\n" +
                        "Cloud Storage: Firebase Firestore with per-user security isolation"
                )
            },
            confirmButton = {
                TextButton(onClick = { showAppInfoDialog = false }) { Text("Done") }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy & Security") },
            text = {
                Text(
                    "1. Account Ownership: All saved projects and studio preferences are stored strictly under your private user path in Cloud Firestore and cannot be read or modified by other users.\n\n" +
                        "2. Zero Client API Keys: Gemini AI requests are routed securely through Firebase AI Logic with Firebase App Check attestation—no API keys are embedded in the app.\n\n" +
                        "3. Control: You can delete any saved project at any time or sign out to clear your local credential session."
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("Understood") }
            }
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("Sign Out?") },
            text = { Text("Your saved projects remain safely stored in your cloud studio and will sync back whenever you sign in again.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ElectricBlue.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = SubtleCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = SubtleCyan,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(18.dp)
        )
    }
}
