package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CharacterGenerationUiState
import com.example.data.model.DataUiState
import com.example.data.model.Generated3DCharacter
import com.example.data.model.Saved3DCharacter
import com.example.data.model.Studio3DOptions
import com.example.data.model.Studio3DTab
import com.example.data.model.Video3DFormState
import com.example.ui.components.AiGeneratingLoaderCard
import com.example.ui.components.ErrorRetryCard
import com.example.ui.components.OptionChipSelector
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioEmptyState
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SubtleCyan

@Composable
internal fun Video3DCharacterCreatorContent(
    formState: Video3DFormState,
    characterGenState: CharacterGenerationUiState,
    savedCharactersState: DataUiState<List<Saved3DCharacter>>,
    onUpdateForm: ((Video3DFormState) -> Video3DFormState) -> Unit,
    onGenerateCharacter: () -> Unit,
    onRetryCharacterFastModel: () -> Unit,
    onSaveCharacter: () -> Unit,
    onUseGeneratedCharacterInScene: (Generated3DCharacter) -> Unit,
    onUseSavedCharacterInScene: (Saved3DCharacter) -> Unit,
    onDeleteSavedCharacter: (String) -> Unit,
    onCopyText: (String, String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Character Generator Input Card
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("character_creator_input_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioBadge(text = "3D CHARACTER SHEET", accentColor = NeonPurple)
                    StudioBadge(text = "CONSISTENCY LOCK", accentColor = SubtleCyan)
                }

                Text(
                    text = "Generate reusable 3D character blueprints with appearance, clothing, personality, voice, consistency anchor, and portrait prompts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = formState.characterConceptInput,
                    onValueChange = { v -> onUpdateForm { it.copy(characterConceptInput = v) } },
                    label = { Text("Character Concept / Idea") },
                    placeholder = { Text("e.g., Curious young sky-mechanic with brass goggles and glowing blue backpack") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                        focusedBorderColor = NeonPurple,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("character_concept_input")
                )

                OutlinedTextField(
                    value = formState.characterRoleInput,
                    onValueChange = { v -> onUpdateForm { it.copy(characterRoleInput = v) } },
                    label = { Text("Story Role / World (Optional)") },
                    placeholder = { Text("e.g., Hero in a futuristic floating Indian bazaar") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("character_role_input")
                )

                OptionChipSelector(
                    label = "3D Animation Style",
                    options = Studio3DOptions.videoModes,
                    selected = formState.styleMode,
                    onSelect = { v -> onUpdateForm { it.copy(styleMode = v) } },
                    scrollableRow = true
                )

                OptionChipSelector(
                    label = "Sheet Language (Prompts stay English)",
                    options = Studio3DOptions.languages,
                    selected = formState.language,
                    onSelect = { v -> onUpdateForm { it.copy(language = v) } }
                )

                val isLoading = characterGenState is CharacterGenerationUiState.Loading
                Button(
                    onClick = onGenerateCharacter,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonPurple,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("generate_3d_character_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Generate 3D Character",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isLoading) "Generating Character..." else "Generate 3D Character Sheet",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Character Generation Result State
        when (characterGenState) {
            is CharacterGenerationUiState.Idle -> Unit
            is CharacterGenerationUiState.Loading -> {
                AiGeneratingLoaderCard(
                    statusText = characterGenState.statusText,
                    detailText = characterGenState.detailText
                )
            }
            is CharacterGenerationUiState.Error -> {
                ErrorRetryCard(
                    title = characterGenState.title,
                    message = characterGenState.message,
                    technicalDetail = characterGenState.technicalDetail,
                    canTryFastModel = characterGenState.canTryFastModel,
                    onRetry = onGenerateCharacter,
                    onRetryWithFastModel = onRetryCharacterFastModel
                )
            }
            is CharacterGenerationUiState.Success -> {
                val c = characterGenState.character
                val isSaved = characterGenState.savedCharacterId != null
                val fullSheetText = buildString {
                    appendLine("3D CHARACTER SHEET: ${c.name} (${c.styleMode})")
                    appendLine("Appearance: ${c.appearance}")
                    appendLine("Clothing: ${c.clothing}")
                    appendLine("Personality: ${c.personality}")
                    appendLine("Voice: ${c.voiceDescription}")
                    appendLine("Consistency Prompt: ${c.consistencyPrompt}")
                    appendLine("Character Image Prompt: ${c.imagePrompt}")
                }.trim()

                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.2.dp,
                        Brush.horizontalGradient(listOf(NeonPurple, ElectricBlue, SubtleCyan))
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generated_character_sheet_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StudioBadge(text = c.styleMode, accentColor = SubtleCyan)
                            StudioBadge(
                                text = if (c.modelUsed.contains("lite")) "3.5 Flash-Lite" else "3.8 Flash",
                                accentColor = NeonPurple
                            )
                        }

                        Text(
                            text = c.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        CharacterAttributeRow("Appearance", c.appearance, onCopyText)
                        CharacterAttributeRow("Clothing", c.clothing, onCopyText)
                        CharacterAttributeRow("Personality", c.personality, onCopyText)
                        CharacterAttributeRow("Voice Description", c.voiceDescription, onCopyText)
                        CharacterAttributeRow(
                            label = "Character Consistency Description",
                            value = c.consistencyPrompt,
                            onCopyText = onCopyText,
                            highlightColor = SubtleCyan
                        )
                        CharacterAttributeRow(
                            label = "Character Image Prompt (English)",
                            value = c.imagePrompt,
                            onCopyText = onCopyText,
                            highlightColor = ElectricBlue
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onSaveCharacter,
                                enabled = !characterGenState.isSaving && !isSaved,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSaved) AccentEmerald else NeonPurple
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("save_3d_character_button")
                            ) {
                                if (characterGenState.isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isSaved) Icons.Rounded.BookmarkAdded else Icons.Rounded.Bookmark,
                                        contentDescription = "Save Character",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isSaved) "Saved" else "Save")
                            }

                            Button(
                                onClick = { onUseGeneratedCharacterInScene(c) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricBlue,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("use_generated_character_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Send,
                                    contentDescription = "Use in 3D Scene",
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Use in Scene")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onCopyText(fullSheetText, "Full 3D character sheet copied") },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, SubtleCyan.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("copy_character_sheet_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy Full Sheet",
                                    tint = SubtleCyan,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy Full Sheet", color = SubtleCyan)
                            }

                            IconButton(
                                onClick = onGenerateCharacter,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .testTag("regenerate_character_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Regenerate Character",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Saved Reusable Characters Library
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Saved 3D Characters",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                val count = (savedCharactersState as? DataUiState.Success)?.data?.size ?: 0
                StudioBadge(text = "$count SAVED", accentColor = ElectricBlue)
            }

            when (savedCharactersState) {
                is DataUiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(strokeWidth = 2.5.dp)
                    }
                }
                is DataUiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = savedCharactersState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                is DataUiState.Success -> {
                    if (savedCharactersState.data.isEmpty()) {
                        StudioEmptyState(
                            icon = Icons.Rounded.FaceRetouchingNatural,
                            title = "No saved 3D characters yet",
                            subtitle = "Generate a character sheet above and tap Save to reuse the same protagonist across all your 3D scenes."
                        )
                    } else {
                        savedCharactersState.data.forEach { saved ->
                            SavedCharacterCard(
                                character = saved,
                                isSelectedForScene = formState.selectedCharacterId == saved.id,
                                onUseInScene = { onUseSavedCharacterInScene(saved) },
                                onCopyConsistency = {
                                    onCopyText(saved.consistencyPrompt, "Consistency prompt copied")
                                },
                                onDelete = { onDeleteSavedCharacter(saved.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CharacterAttributeRow(
    label: String,
    value: String,
    onCopyText: (String, String) -> Unit,
    highlightColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, highlightColor.copy(alpha = 0.28f)),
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
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = highlightColor
                )
                IconButton(
                    onClick = { onCopyText(value, "$label copied") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy $label",
                        tint = SubtleCyan,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SavedCharacterCard(
    character: Saved3DCharacter,
    isSelectedForScene: Boolean,
    onUseInScene: () -> Unit,
    onCopyConsistency: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isSelectedForScene) 1.4.dp else 1.dp,
            color = if (isSelectedForScene) SubtleCyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_character_card_${character.id}")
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
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = character.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isSelectedForScene) {
                            StudioBadge(text = "ACTIVE", accentColor = AccentEmerald)
                        }
                    }
                    Text(
                        text = character.styleMode,
                        style = MaterialTheme.typography.labelSmall,
                        color = SubtleCyan
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_character_${character.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete ${character.name}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Text(
                text = character.consistencyPrompt,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onUseInScene,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricBlue,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("reuse_character_${character.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PersonAdd,
                        contentDescription = "Use in Scene",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Use in Scene")
                }

                OutlinedButton(
                    onClick = onCopyConsistency,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SubtleCyan.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy Lock",
                        tint = SubtleCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy Lock", color = SubtleCyan)
                }
            }
        }
    }
}

@Composable
internal fun Video3DApiConfigContent(
    activeGeminiModel: String,
    onSwitchTab: (Studio3DTab) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Integration Status Summary
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, SubtleCyan.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("video_api_status_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioBadge(text = "INTEGRATION STATUS", accentColor = SubtleCyan)
                    StudioBadge(text = "PROMPT MODE ACTIVE", accentColor = AccentAmber)
                }

                Text(
                    text = "AI 3D Video Engine & API Configuration",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "AI 3D Video Studio inspects your active backend integrations honestly. No video rendering is simulated or faked unless a real video-generation API is connected.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Service 1: Connected Firebase AI Logic
                ApiStatusItemRow(
                    title = "Firebase AI Logic (Gemini)",
                    statusBadge = "CONNECTED",
                    statusColor = AccentEmerald,
                    icon = Icons.Rounded.CheckCircle,
                    detail = "Active model: $activeGeminiModel (with automatic Gemini 3.5 Flash-Lite fallback) secured via Firebase App Check. Powers 3D Scene Plans, Master 3D Video Prompts, Character Sheets, and Multimodal Image-to-3D Vision Analysis."
                )

                // Service 2: External Video Renderer
                ApiStatusItemRow(
                    title = "External 3D Video Rendering API",
                    statusBadge = "NOT CONNECTED",
                    statusColor = AccentAmber,
                    icon = Icons.Rounded.CloudOff,
                    detail = "The Android Firebase AI Logic SDK does not include a direct MP4 video rendering endpoint (such as Veo / Runway / Kling). Until a dedicated video rendering backend API is connected, this studio generates production-ready prompts and scene plans you can copy or export directly."
                )
            }
        }

        // Security & Future API Setup Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Security",
                        tint = NeonPurple,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Connecting a Video Generation API Safely",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = "• No hardcoded API keys: Third-party video rendering credentials are never embedded in the APK.\n" +
                        "• Compatible external tools right now: Paste or export your generated English 3D prompts directly into Google Flow / Veo, Runway Gen-4, Kling AI, or Luma Dream Machine.\n" +
                        "• Direct in-app MP4 rendering requires a server-side proxy endpoint (e.g., Cloud Functions for Firebase calling Vertex AI Veo) or an external rendering API configured securely via AI Studio Secrets.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "Prompt Compatibility",
                            tint = SubtleCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Supported Prompt Specs: Aspect ratios 9:16, 16:9, 1:1 • Prompt pacing 5s–60s • Up to 8 consistent scenes per project • Zero-permission Photo Picker for Image-to-3D.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onSwitchTab(Studio3DTab.TEXT_TO_3D) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("api_go_text_to_3d")
                    ) {
                        Text("Text to 3D")
                    }
                    OutlinedButton(
                        onClick = { onSwitchTab(Studio3DTab.IMAGE_TO_3D) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SubtleCyan.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("api_go_image_to_3d")
                    ) {
                        Text("Image to 3D", color = SubtleCyan)
                    }
                }
            }
        }
    }
}

@Composable
private fun ApiStatusItemRow(
    title: String,
    statusBadge: String,
    statusColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    detail: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(statusColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = statusBadge,
                            tint = statusColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                StudioBadge(text = statusBadge, accentColor = statusColor)
            }
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
