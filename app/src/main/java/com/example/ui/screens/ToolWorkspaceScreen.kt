package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.GenerationUiState
import com.example.data.model.StudioOptions
import com.example.data.model.ToolFormState
import com.example.data.model.ToolType
import com.example.ui.components.AiGeneratingLoaderCard
import com.example.ui.components.ErrorRetryCard
import com.example.ui.components.OptionChipSelector
import com.example.ui.components.ResultSectionCard
import com.example.ui.components.StudioBadge
import com.example.ui.components.toolAccentColor
import com.example.ui.components.toolIcon
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SubtleCyan

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolWorkspaceScreen(
    formState: ToolFormState,
    generationState: GenerationUiState,
    onUpdateForm: ((ToolFormState) -> ToolFormState) -> Unit,
    onGenerate: () -> Unit,
    onRetryWithFastModel: () -> Unit,
    onGenerateMoreIdeas: () -> Unit,
    onSaveProject: () -> Unit,
    onCopyText: (String, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tool = formState.toolType
    val accent = toolAccentColor(tool)

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("tool_workspace_${tool.id}")
    ) {
        TopAppBar(
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = toolIcon(tool),
                            contentDescription = tool.title,
                            tint = accent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column {
                        Text(
                            text = tool.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = tool.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("workspace_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back"
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Input Configuration Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Topic / Story Input
                        val topicLabel = when (tool) {
                            ToolType.VOICE_SCRIPT -> "Topic or Story to Narrate"
                            ToolType.VIDEO_PROMPT -> "Video Scene Concept / Storyline"
                            ToolType.IMAGE_PROMPT -> "Image Subject & Scene Idea"
                            ToolType.VIRAL_IDEAS -> "Specific Angle (Optional)"
                            ToolType.CAR_STUDIO -> "Car / Bike Model or Theme"
                            ToolType.GAMING_STUDIO -> "Gameplay Moment or Topic"
                            else -> "Video Topic / Custom Idea"
                        }

                        OutlinedTextField(
                            value = formState.topic,
                            onValueChange = { value -> onUpdateForm { it.copy(topic = value) } },
                            label = { Text(topicLabel) },
                            placeholder = { Text(tool.topicHint) },
                            minLines = if (tool == ToolType.VOICE_SCRIPT || tool == ToolType.VIDEO_PROMPT) 3 else 2,
                            maxLines = 6,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                focusedBorderColor = accent,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tool_topic_input")
                        )

                        // Tool-specific controls
                        ToolSpecificControls(
                            formState = formState,
                            onUpdateForm = onUpdateForm
                        )

                        // Primary Generate CTA
                        val isGenerating = generationState is GenerationUiState.Loading
                        Button(
                            onClick = onGenerate,
                            enabled = !isGenerating,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = if (accent == SubtleCyan) Color(0xFF07070D) else Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("generate_content_button")
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.5.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Generating with Gemini...", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "Generate",
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = when (tool) {
                                        ToolType.FULL_VIDEO_PACK -> "Create Full Video Pack"
                                        ToolType.VIRAL_IDEAS -> "Generate 20 Viral Ideas"
                                        else -> "Generate with Gemini AI"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Output Area
            when (generationState) {
                is GenerationUiState.Idle -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "Tip",
                                    tint = SubtleCyan
                                )
                                Text(
                                    text = "Configure your options above and tap Generate. Every result appears in clean copy-ready cards you can save to your cloud Projects library.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is GenerationUiState.Loading -> {
                    item {
                        AiGeneratingLoaderCard(
                            statusText = generationState.statusText,
                            detailText = generationState.detailText
                        )
                    }
                }

                is GenerationUiState.Error -> {
                    item {
                        ErrorRetryCard(
                            title = generationState.title,
                            message = generationState.message,
                            technicalDetail = generationState.technicalDetail,
                            canTryFastModel = generationState.canTryFastModel,
                            onRetry = onGenerate,
                            onRetryWithFastModel = onRetryWithFastModel
                        )
                    }
                }

                is GenerationUiState.Success -> {
                    val output = generationState.output
                    val fullFormattedText = buildString {
                        appendLine(output.title)
                        appendLine()
                        output.sections.forEach { sec ->
                            appendLine("=== ${sec.heading} ===")
                            appendLine(sec.body)
                            appendLine()
                        }
                    }.trim()

                    // Action Summary Bar (Title + Copy All + Save + Regenerate)
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(
                                1.2.dp,
                                Brush.horizontalGradient(listOf(NeonPurple, ElectricBlue, SubtleCyan))
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("generation_summary_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StudioBadge(
                                        text = "${output.sections.size} CARDS READY",
                                        accentColor = AccentEmerald
                                    )
                                    StudioBadge(text = output.language, accentColor = accent)
                                    StudioBadge(
                                        text = if (output.modelUsed.contains("lite")) "3.5 Flash-Lite" else "3.8 Flash",
                                        accentColor = SubtleCyan
                                    )
                                }
                                Text(
                                    text = output.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = output.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                // Action Buttons Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val isSaved = generationState.savedProjectId != null
                                    Button(
                                        onClick = onSaveProject,
                                        enabled = !generationState.isSaving && !isSaved,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isSaved) AccentEmerald else MaterialTheme.colorScheme.primary
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("save_project_button")
                                    ) {
                                        if (generationState.isSaving) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                color = Color.White,
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (isSaved) Icons.Rounded.BookmarkAdded else Icons.Rounded.Bookmark,
                                                contentDescription = "Save Project",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (isSaved) "Saved" else "Save")
                                    }

                                    OutlinedButton(
                                        onClick = { onCopyText(fullFormattedText, "All sections copied") },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, SubtleCyan.copy(alpha = 0.6f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("copy_all_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Copy All",
                                            tint = SubtleCyan,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Copy All", color = SubtleCyan)
                                    }

                                    IconButton(
                                        onClick = onGenerate,
                                        enabled = !generationState.isAppendingMore,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .testTag("regenerate_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Regenerate",
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Individual Result Cards
                    itemsIndexed(output.sections) { idx, section ->
                        ResultSectionCard(
                            section = section,
                            index = idx,
                            accentColor = accent,
                            onCopy = { body -> onCopyText(body, "${section.heading} copied") }
                        )
                    }

                    // Generate More Ideas Button for Viral Ideas Tool
                    if (tool == ToolType.VIRAL_IDEAS) {
                        item {
                            OutlinedButton(
                                onClick = onGenerateMoreIdeas,
                                enabled = !generationState.isAppendingMore,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.2.dp, accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("generate_more_ideas_button")
                            ) {
                                if (generationState.isAppendingMore) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = accent,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("Generating 20 more ideas...", color = accent)
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Generate More Ideas",
                                        tint = accent
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Generate 20 More Viral Ideas", color = accent, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
private fun ToolSpecificControls(
    formState: ToolFormState,
    onUpdateForm: ((ToolFormState) -> ToolFormState) -> Unit
) {
    when (formState.toolType) {
        ToolType.STORY -> {
            OptionChipSelector(
                label = "Story Category",
                options = StudioOptions.storyCategories,
                selected = formState.category,
                onSelect = { v -> onUpdateForm { it.copy(category = v) } },
                scrollableRow = true
            )
            OptionChipSelector(
                label = "Language",
                options = StudioOptions.languages,
                selected = formState.language,
                onSelect = { v -> onUpdateForm { it.copy(language = v) } }
            )
            OptionChipSelector(
                label = "Duration",
                options = StudioOptions.durations,
                selected = formState.duration,
                onSelect = { v -> onUpdateForm { it.copy(duration = v) } },
                scrollableRow = true
            )
        }

        ToolType.VOICE_SCRIPT -> {
            OptionChipSelector(
                label = "Language",
                options = StudioOptions.languages,
                selected = formState.language,
                onSelect = { v -> onUpdateForm { it.copy(language = v) } }
            )
            OptionChipSelector(
                label = "Voice Tone",
                options = StudioOptions.voiceTones,
                selected = formState.tone,
                onSelect = { v -> onUpdateForm { it.copy(tone = v) } },
                scrollableRow = true
            )
            OptionChipSelector(
                label = "Duration",
                options = StudioOptions.durations,
                selected = formState.duration,
                onSelect = { v -> onUpdateForm { it.copy(duration = v) } },
                scrollableRow = true
            )
        }

        ToolType.VIDEO_PROMPT -> {
            OptionChipSelector(
                label = "Video Format",
                options = StudioOptions.videoFormats,
                selected = formState.format,
                onSelect = { v -> onUpdateForm { it.copy(format = v) } }
            )
            OptionChipSelector(
                label = "Scene Count",
                options = StudioOptions.sceneCounts,
                selected = formState.sceneCount,
                onSelect = { v -> onUpdateForm { it.copy(sceneCount = v) } }
            )
            OptionChipSelector(
                label = "Cinematic Style",
                options = StudioOptions.videoStyles,
                selected = formState.style,
                onSelect = { v -> onUpdateForm { it.copy(style = v) } },
                scrollableRow = true
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Character Consistency",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Keep the exact same protagonist across every scene prompt",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = formState.keepCharacterConsistency,
                    onCheckedChange = { checked ->
                        onUpdateForm { it.copy(keepCharacterConsistency = checked) }
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = NeonPurple),
                    modifier = Modifier.testTag("character_consistency_switch")
                )
            }
            if (formState.keepCharacterConsistency) {
                OutlinedTextField(
                    value = formState.characterDescription,
                    onValueChange = { v -> onUpdateForm { it.copy(characterDescription = v) } },
                    label = { Text("Character Details (Optional)") },
                    placeholder = { Text("e.g., 22-year-old Indian boy wearing black hoodie & neon sneakers") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("character_description_input")
                )
            }
        }

        ToolType.IMAGE_PROMPT -> {
            OptionChipSelector(
                label = "Aspect Ratio",
                options = StudioOptions.imageAspectRatios,
                selected = formState.aspectRatio,
                onSelect = { v -> onUpdateForm { it.copy(aspectRatio = v) } }
            )
            OptionChipSelector(
                label = "Visual Style",
                options = StudioOptions.imageStyles,
                selected = formState.style,
                onSelect = { v -> onUpdateForm { it.copy(style = v) } },
                scrollableRow = true
            )
            OptionChipSelector(
                label = "Lighting & Mood",
                options = listOf("Neon Night", "Golden Hour", "Studio Dramatic", "Soft Natural", "High Contrast"),
                selected = formState.tone,
                onSelect = { v -> onUpdateForm { it.copy(tone = v) } },
                scrollableRow = true
            )
        }

        ToolType.YOUTUBE_SEO -> {
            OptionChipSelector(
                label = "Video Format",
                options = StudioOptions.youtubeFormats,
                selected = formState.youtubeFormat,
                onSelect = { v -> onUpdateForm { it.copy(youtubeFormat = v) } }
            )
            OptionChipSelector(
                label = "Language",
                options = StudioOptions.languages,
                selected = formState.language,
                onSelect = { v -> onUpdateForm { it.copy(language = v) } }
            )
        }

        ToolType.THUMBNAIL -> {
            OptionChipSelector(
                label = "Thumbnail Format",
                options = listOf("16:9 Horizontal", "9:16 Vertical"),
                selected = formState.format,
                onSelect = { v -> onUpdateForm { it.copy(format = v) } }
            )
            OptionChipSelector(
                label = "Visual Style",
                options = StudioOptions.thumbnailStyles,
                selected = formState.style,
                onSelect = { v -> onUpdateForm { it.copy(style = v) } },
                scrollableRow = true
            )
            OptionChipSelector(
                label = "Text Overlay Language",
                options = StudioOptions.languages,
                selected = formState.language,
                onSelect = { v -> onUpdateForm { it.copy(language = v) } }
            )
        }

        ToolType.INSTAGRAM_REELS -> {
            OptionChipSelector(
                label = "Reel Goal",
                options = StudioOptions.reelGoals,
                selected = formState.reelGoal,
                onSelect = { v -> onUpdateForm { it.copy(reelGoal = v) } },
                scrollableRow = true
            )
            OptionChipSelector(
                label = "Language",
                options = StudioOptions.languages,
                selected = formState.language,
                onSelect = { v -> onUpdateForm { it.copy(language = v) } }
            )
        }

        ToolType.GAMING_STUDIO -> {
            OptionChipSelector(
                label = "Game",
                options = StudioOptions.gamingTitles,
                selected = formState.gameName,
                onSelect = { v -> onUpdateForm { it.copy(gameName = v) } },
                scrollableRow = true
            )
            OptionChipSelector(
                label = "Language",
                options = StudioOptions.languages,
                selected = formState.language,
                onSelect = { v -> onUpdateForm { it.copy(language = v) } }
            )
        }

        ToolType.CAR_STUDIO -> {
            OptionChipSelector(
                label = "Vehicle Category",
                options = StudioOptions.vehicleTypes,
                selected = formState.vehicleType,
                onSelect = { v -> onUpdateForm { it.copy(vehicleType = v) } },
                scrollableRow = true
            )
            OptionChipSelector(
                label = "Language",
                options = StudioOptions.languages,
                selected = formState.language,
                onSelect = { v -> onUpdateForm { it.copy(language = v) } }
            )
        }

        ToolType.VIRAL_IDEAS -> {
            OptionChipSelector(
                label = "Creator Niche",
                options = StudioOptions.viralNiches,
                selected = formState.niche,
                onSelect = { v -> onUpdateForm { it.copy(niche = v) } },
                scrollableRow = true
            )
            OptionChipSelector(
                label = "Platform",
                options = StudioOptions.platforms,
                selected = formState.platform,
                onSelect = { v -> onUpdateForm { it.copy(platform = v) } }
            )
            OptionChipSelector(
                label = "Language",
                options = StudioOptions.languages,
                selected = formState.language,
                onSelect = { v -> onUpdateForm { it.copy(language = v) } }
            )
        }

        ToolType.FULL_VIDEO_PACK -> {
            OptionChipSelector(
                label = "Category",
                options = StudioOptions.packCategories,
                selected = formState.category,
                onSelect = { v -> onUpdateForm { it.copy(category = v) } },
                scrollableRow = true
            )
            OptionChipSelector(
                label = "Duration",
                options = StudioOptions.durations,
                selected = formState.duration,
                onSelect = { v -> onUpdateForm { it.copy(duration = v) } },
                scrollableRow = true
            )
            OptionChipSelector(
                label = "Language",
                options = StudioOptions.languages,
                selected = formState.language,
                onSelect = { v -> onUpdateForm { it.copy(language = v) } }
            )
            OptionChipSelector(
                label = "Platform",
                options = StudioOptions.platforms,
                selected = formState.platform,
                onSelect = { v -> onUpdateForm { it.copy(platform = v) } }
            )
            OptionChipSelector(
                label = "Video Format",
                options = StudioOptions.videoFormats,
                selected = formState.format,
                onSelect = { v -> onUpdateForm { it.copy(format = v) } }
            )
        }

        ToolType.AI_3D_VIDEO_STUDIO, ToolType.AI_VIDEO_GENERATOR -> Unit
    }
}
