package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ToolGroup
import com.example.data.model.ToolType
import com.example.ui.components.QuickToolCard
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.StudioSelectableChip
import com.example.ui.components.toolAccentColor
import com.example.ui.components.toolIcon
import androidx.compose.material3.Surface
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SubtleCyan

@Composable
fun ToolsHubScreen(
    isWideScreen: Boolean,
    disabledTools: Set<String> = emptySet(),
    onOpenTool: (ToolType) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf(ToolGroup.ALL) }

    val filteredTools = remember(searchQuery, selectedGroup) {
        ToolType.entries.filter { tool ->
            val matchesGroup = selectedGroup == ToolGroup.ALL || tool.group == selectedGroup
            val matchesSearch = searchQuery.isBlank() ||
                tool.title.contains(searchQuery, ignoreCase = true) ||
                tool.subtitle.contains(searchQuery, ignoreCase = true) ||
                tool.group.label.contains(searchQuery, ignoreCase = true)
            matchesGroup && matchesSearch
        }
    }

    val columns = if (isWideScreen) 3 else 2

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tools_hub_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "AI Creator Tools",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "13 specialized Gemini AI workflows built for Shorts, Reels, Video Gen, 3D & YouTube.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (disabledTools.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AccentAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${disabledTools.size} tool(s) temporarily paused by studio admin for maintenance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Search input
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search 3D video, stories, prompts, Free Fire, cars...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search tools"
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tools_search_input")
            )
        }

        // Group filter chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToolGroup.entries.forEach { group ->
                    StudioSelectableChip(
                        text = group.label,
                        selected = selectedGroup == group,
                        onClick = { selectedGroup = group },
                        modifier = Modifier.testTag("tool_filter_${group.name.lowercase()}")
                    )
                }
            }
        }

        // Featured Banners when visible
        if (selectedGroup == ToolGroup.ALL && searchQuery.isBlank()) {
            item {
                val videoGenTool = ToolType.AI_VIDEO_GENERATOR
                val videoAccent = toolAccentColor(videoGenTool)
                Card(
                    onClick = { onOpenTool(videoGenTool) },
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.2.dp,
                        Brush.horizontalGradient(listOf(videoAccent, NeonPurple, SubtleCyan))
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("featured_video_generator_banner")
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
                                .size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(listOf(videoAccent, NeonPurple))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = toolIcon(videoGenTool),
                                contentDescription = videoGenTool.title,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "AI Video Generator",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                StudioBadge(text = "TEXT & IMAGE", accentColor = videoAccent)
                            }
                            Text(
                                text = "Generate real MP4 videos from text or animate photos in 16:9 & 9:16 with Gemini Omni 1.2 Flash.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Open AI Video Generator",
                            tint = videoAccent
                        )
                    }
                }
            }
            item {
                val packTool = ToolType.FULL_VIDEO_PACK
                Card(
                    onClick = { onOpenTool(packTool) },
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.2.dp,
                        Brush.horizontalGradient(listOf(NeonPurple, ElectricBlue, SubtleCyan))
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("featured_full_pack_banner")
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
                                .size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(listOf(NeonPurple, ElectricBlue))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = toolIcon(packTool),
                                contentDescription = packTool.title,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Create Full Video Pack",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                StudioBadge(text = "13-IN-1", accentColor = SubtleCyan)
                            }
                            Text(
                                text = "Hook, Story, Scenes, Voiceover, Image & Video Prompts, Titles, SEO, Thumbnail & SFX in one tap.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Open Full Video Pack",
                            tint = toolAccentColor(packTool)
                        )
                    }
                }
            }
            // Featured AI 3D Video Studio Spotlight Banner
            item {
                val studio3DTool = ToolType.AI_3D_VIDEO_STUDIO
                val accent3D = toolAccentColor(studio3DTool)
                Card(
                    onClick = { onOpenTool(studio3DTool) },
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.2.dp,
                        Brush.horizontalGradient(listOf(SubtleCyan, ElectricBlue, NeonPurple))
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("featured_3d_studio_banner")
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
                                .size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(listOf(SubtleCyan, ElectricBlue))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = toolIcon(studio3DTool),
                                contentDescription = studio3DTool.title,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "AI 3D Video Studio",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                StudioBadge(text = "3D STUDIO", accentColor = accent3D)
                            }
                            Text(
                                text = "7 3D animation styles, reusable Character Creator, Scene Plans, Text-to-3D & Image-to-3D prompts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Open AI 3D Video Studio",
                            tint = accent3D
                        )
                    }
                }
            }
        }

        val gridTools = if (selectedGroup == ToolGroup.ALL && searchQuery.isBlank()) {
            filteredTools.filter {
                it != ToolType.AI_VIDEO_GENERATOR &&
                    it != ToolType.FULL_VIDEO_PACK &&
                    it != ToolType.AI_3D_VIDEO_STUDIO
            }
        } else {
            filteredTools
        }

        if (gridTools.isEmpty()) {
            item {
                StudioEmptyState(
                    icon = Icons.Rounded.Search,
                    title = "No matching AI tools",
                    subtitle = "Try clearing your search or switching tool category filters.",
                    actionLabel = "Reset Filters",
                    onAction = {
                        searchQuery = ""
                        selectedGroup = ToolGroup.ALL
                    }
                )
            }
        } else {
            val rows = gridTools.chunked(columns)
            items(rows) { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowItems.forEach { tool ->
                        QuickToolCard(
                            toolType = tool,
                            onClick = { onOpenTool(tool) },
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
