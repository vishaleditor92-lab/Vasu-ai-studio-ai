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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Announcement
import com.example.data.model.CuratedTrendingIdeas
import com.example.data.model.DataUiState
import com.example.data.model.SavedProject
import com.example.data.model.ToolType
import com.example.data.model.TrendingIdea
import com.example.data.model.UserProfile
import com.example.data.model.VideoGenMode
import com.example.ui.components.QuickToolCard
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.StudioSectionHeader
import com.example.ui.components.toolAccentColor
import com.example.ui.components.toolIcon
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SubtleCyan
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun HomeScreen(
    userProfile: UserProfile,
    projectsState: DataUiState<List<SavedProject>>,
    announcements: List<Announcement> = emptyList(),
    isAuthorizedAdmin: Boolean = false,
    onOpenAdminPanel: () -> Unit = {},
    isWideScreen: Boolean,
    onOpenTool: (ToolType, String, String?) -> Unit,
    onOpenVideoGenerator: (VideoGenMode) -> Unit = { onOpenTool(ToolType.AI_VIDEO_GENERATOR, "", null) },
    onNavigateToTools: () -> Unit,
    onNavigateToProjects: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onOpenProject: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val quickTools = listOf(
        ToolType.AI_VIDEO_GENERATOR,
        ToolType.AI_3D_VIDEO_STUDIO,
        ToolType.STORY,
        ToolType.VOICE_SCRIPT,
        ToolType.VIDEO_PROMPT,
        ToolType.IMAGE_PROMPT,
        ToolType.YOUTUBE_SEO,
        ToolType.GAMING_STUDIO
    )
    val columns = if (isWideScreen) 3 else 2
    val projectCount = (projectsState as? DataUiState.Success)?.data?.size ?: 0

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // 1. App Logo, Name & Greeting Section
        item {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_vasu_ai_studio_icon_1796182857561),
                            contentDescription = "Vasu AI Studio Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(13.dp))
                        )
                        Column {
                            Text(
                                text = "Vasu AI Studio",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Create Smarter. Create Faster.",
                                style = MaterialTheme.typography.labelMedium,
                                color = SubtleCyan
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isAuthorizedAdmin) {
                            Surface(
                                onClick = onOpenAdminPanel,
                                shape = RoundedCornerShape(14.dp),
                                color = NeonPurple.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("home_admin_shortcut_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AdminPanelSettings,
                                        contentDescription = "Open Admin Control Panel",
                                        tint = SubtleCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Admin",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        // Profile Avatar Shortcut
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable(onClick = onNavigateToProfile)
                                .testTag("home_profile_avatar"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!userProfile.photoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = userProfile.photoUrl,
                                    contentDescription = "Creator profile",
                                    placeholder = painterResource(R.drawable.img_creator_avatar_1796028524850),
                                    error = painterResource(R.drawable.img_creator_avatar_1796028524850),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.img_creator_avatar_1796028524850),
                                    contentDescription = "Creator profile",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }

                // Greeting Banner
                val firstName = userProfile.displayName.split(" ").firstOrNull().orEmpty().ifBlank { "Creator" }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Welcome back, $firstName",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Ready to produce your next viral Short or Reel?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StudioBadge(
                        text = userProfile.defaultLanguage,
                        accentColor = NeonPurple
                    )
                }
            }
        }

        // Live Studio Announcements from Admin Panel
        if (announcements.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    announcements.take(3).forEach { notice ->
                        val accent = when (notice.severity) {
                            "warning" -> AccentAmber
                            "promo" -> NeonPurple
                            else -> SubtleCyan
                        }
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_announcement_${notice.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Campaign,
                                    contentDescription = "Studio announcement",
                                    tint = accent,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = notice.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        StudioBadge(text = notice.severity.uppercase(), accentColor = accent)
                                    }
                                    Text(
                                        text = notice.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Featured AI Content Generator Hero Card (One-Click Full Video Pack)
        item {
            HeroContentGeneratorCard(
                onLaunchFullPack = { onOpenTool(ToolType.FULL_VIDEO_PACK, "", "Motivational") },
                onLaunchViralIdeas = { onOpenTool(ToolType.VIRAL_IDEAS, "", null) }
            )
        }

        // 2b. AI Video Generation Spotlight Card (Text to Video + Animate Image)
        item {
            AiVideoGeneratorSpotlightCard(
                onTextToVideo = { onOpenVideoGenerator(VideoGenMode.TEXT_TO_VIDEO) },
                onAnimateImage = { onOpenVideoGenerator(VideoGenMode.IMAGE_TO_VIDEO) }
            )
        }

        // 3. Quick Tools Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StudioSectionHeader(
                    title = "Quick AI Tools",
                    actionLabel = "All 13 Tools",
                    onActionClick = onNavigateToTools
                )
                val rows = quickTools.chunked(columns)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowItems.forEach { tool ->
                                QuickToolCard(
                                    toolType = tool,
                                    onClick = { onOpenTool(tool, "", null) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(columns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // 4. Trending Content Ideas Section
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StudioSectionHeader(
                    title = "Trending Content Ideas",
                    actionLabel = "20 More Ideas",
                    onActionClick = { onOpenTool(ToolType.VIRAL_IDEAS, "", null) }
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(CuratedTrendingIdeas, key = { it.title }) { idea ->
                        TrendingIdeaCard(
                            idea = idea,
                            onClick = {
                                onOpenTool(idea.toolType, idea.prefillTopic, idea.prefillCategory)
                            }
                        )
                    }
                }
            }
        }

        // 5. Recent Creations Section
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StudioSectionHeader(
                    title = "Recent Creations",
                    actionLabel = if (projectCount > 0) "View All ($projectCount)" else null,
                    onActionClick = if (projectCount > 0) onNavigateToProjects else null
                )
                when (projectsState) {
                    is DataUiState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 2.5.dp
                            )
                        }
                    }
                    is DataUiState.Error -> {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = projectsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                    is DataUiState.Success -> {
                        val recent = projectsState.data.take(3)
                        if (recent.isEmpty()) {
                            StudioEmptyState(
                                icon = Icons.Rounded.FolderOpen,
                                title = "No saved projects yet",
                                subtitle = "Generate a Full Video Pack, story, or script and tap Save to build your studio library.",
                                actionLabel = "Create First Video Pack",
                                onAction = { onOpenTool(ToolType.FULL_VIDEO_PACK, "", "Motivational") }
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                recent.forEach { project ->
                                    RecentProjectMiniCard(
                                        project = project,
                                        onClick = { onOpenProject(project.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Creator Profile & Studio Status Card
        item {
            UserProfileSummaryCard(
                userProfile = userProfile,
                projectCount = projectCount,
                onOpenProfile = onNavigateToProfile
            )
        }
    }
}

@Composable
private fun HeroContentGeneratorCard(
    onLaunchFullPack: () -> Unit,
    onLaunchViralIdeas: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.2.dp,
            brush = Brush.linearGradient(listOf(NeonPurple, ElectricBlue, SubtleCyan))
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hero_full_pack_card")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_studio_hero_1796028523704),
                contentDescription = "AI Content Generator hero banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xEE090912),
                                Color(0xCC0C0C18),
                                Color(0x660C0C18)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioBadge(text = "ONE-CLICK STUDIO", accentColor = SubtleCyan)
                    StudioBadge(text = "GEMINI AI", accentColor = NeonPurple)
                }
                Text(
                    text = "Create Full Video Pack",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Text(
                    text = "Turn one topic into a viral hook, original story, scene breakdown, voice script, image & Google Flow video prompts, SEO titles, thumbnail & SFX cues.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onLaunchFullPack,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonPurple,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("launch_full_pack_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RocketLaunch,
                            contentDescription = "Launch Full Video Pack",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Generate Pack",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        onClick = onLaunchViralIdeas,
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("hero_viral_ideas_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TrendingUp,
                                contentDescription = "Viral Ideas",
                                tint = SubtleCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "20 Ideas",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiVideoGeneratorSpotlightCard(
    onTextToVideo: () -> Unit,
    onAnimateImage: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.2.dp,
            brush = Brush.horizontalGradient(listOf(Color(0xFFFF4081), NeonPurple, SubtleCyan))
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_video_generator_spotlight_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFFFF4081), NeonPurple))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesomeMotion,
                        contentDescription = "AI Video Generator",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Video Generator",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Gemini Omni 1.2 Flash • 16:9 & 9:16 MP4",
                        style = MaterialTheme.typography.labelSmall,
                        color = SubtleCyan
                    )
                }
                StudioBadge(text = "NEW", accentColor = Color(0xFFFF4081))
            }

            Text(
                text = "Generate real AI videos from text prompts or upload a photo to animate it with cinematic motion.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onTextToVideo,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonPurple,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("home_text_to_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Generate video from text",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Text to Video",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                Button(
                    onClick = onAnimateImage,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricBlue,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("home_animate_image_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = "Animate image into video",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Animate Image",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun TrendingIdeaCard(
    idea: TrendingIdea,
    onClick: () -> Unit
) {
    val accent = toolAccentColor(idea.toolType)
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        modifier = Modifier
            .width(248.dp)
            .testTag("trending_idea_${idea.toolType.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudioBadge(text = idea.tag, accentColor = accent)
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Try idea",
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = idea.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = idea.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecentProjectMiniCard(
    project: SavedProject,
    onClick: () -> Unit
) {
    val tool = ToolType.fromId(project.toolType)
    val accent = toolAccentColor(tool)
    val dateText = project.createdAt?.toDate()?.let {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(it)
    } ?: "Just now"

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recent_project_${project.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = toolIcon(tool),
                    contentDescription = tool.title,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${tool.shortTitle} • ${project.language} • $dateText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Open project",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun UserProfileSummaryCard(
    userProfile: UserProfile,
    projectCount: Int,
    onOpenProfile: () -> Unit
) {
    Card(
        onClick = onOpenProfile,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_profile_summary_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Studio Status",
                        tint = AccentEmerald
                    )
                    Column {
                        Text(
                            text = userProfile.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Gemini AI Connected • Cloud Sync Active",
                            style = MaterialTheme.typography.bodySmall,
                            color = AccentEmerald
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Open Profile Settings",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StudioStatPill(
                    label = "Saved Packs",
                    value = projectCount.toString(),
                    modifier = Modifier.weight(1f)
                )
                StudioStatPill(
                    label = "Language",
                    value = userProfile.defaultLanguage,
                    modifier = Modifier.weight(1f)
                )
                StudioStatPill(
                    label = "AI Engine",
                    value = if (userProfile.aiModel.contains("lite")) "Flash-Lite" else "3.8 Flash",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StudioStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
