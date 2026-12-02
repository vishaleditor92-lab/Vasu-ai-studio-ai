package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ViewInAr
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.CharacterGenerationUiState
import com.example.data.model.DataUiState
import com.example.data.model.Generated3DCharacter
import com.example.data.model.GeneratedOutput
import com.example.data.model.GenerationUiState
import com.example.data.model.Saved3DCharacter
import com.example.data.model.Studio3DOptions
import com.example.data.model.Studio3DTab
import com.example.data.model.Video3DFormState
import com.example.data.model.Video3DOutputMode
import com.example.ui.components.AiGeneratingLoaderCard
import com.example.ui.components.ErrorRetryCard
import com.example.ui.components.OptionChipSelector
import com.example.ui.components.ResultSectionCard
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioSelectableChip
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SubtleCyan
import com.example.core.findActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Video3DStudioScreen(
    formState: Video3DFormState,
    generationState: GenerationUiState,
    characterGenState: CharacterGenerationUiState,
    savedCharactersState: DataUiState<List<Saved3DCharacter>>,
    activeGeminiModel: String,
    onUpdateForm: ((Video3DFormState) -> Video3DFormState) -> Unit,
    onGenerateTextTo3D: () -> Unit,
    onRetryTextTo3DFastModel: () -> Unit,
    onGenerateImageTo3D: (Bitmap?) -> Unit,
    onRetryImageTo3DFastModel: (Bitmap?) -> Unit,
    onGenerateCharacter: () -> Unit,
    onRetryCharacterFastModel: () -> Unit,
    onSaveCharacter: () -> Unit,
    onSelectSavedCharacter: (Saved3DCharacter, Boolean) -> Unit,
    onClearSelectedCharacter: () -> Unit,
    onDeleteSavedCharacter: (String) -> Unit,
    onSaveProject: () -> Unit,
    onFormatExportPlan: (GeneratedOutput) -> String,
    onCopyText: (String, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accent = SubtleCyan

    // Zero-permission Android Photo Picker for Image-to-3D workflow
    var decodedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isDecodingImage by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            onUpdateForm { it.copy(selectedImageUri = uri.toString()) }
        }
    }

    LaunchedEffect(formState.selectedImageUri) {
        val uriString = formState.selectedImageUri
        if (uriString.isNullOrBlank()) {
            decodedBitmap = null
            isDecodingImage = false
        } else {
            isDecodingImage = true
            decodedBitmap = withContext(Dispatchers.IO) {
                decodeUriToBitmap(context, Uri.parse(uriString))
            }
            isDecodingImage = false
        }
    }

    val exportScenePlan: (GeneratedOutput) -> Unit = { output ->
        runCatching {
            val formattedPlan = onFormatExportPlan(output)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "AI 3D Video Studio — ${output.title}")
                putExtra(Intent.EXTRA_TEXT, formattedPlan)
            }
            val chooser = Intent.createChooser(sendIntent, "Export 3D Scene Plan").apply {
                if (context.findActivity() == null) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
        }.onFailure {
            onCopyText(onFormatExportPlan(output), "Share unavailable — copied 3D scene plan instead")
        }
    }

    val savedCharacters = (savedCharactersState as? DataUiState.Success)?.data.orEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("ai_3d_video_studio_screen")
    ) {
        TopAppBar(
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.linearGradient(listOf(SubtleCyan, ElectricBlue))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ViewInAr,
                            contentDescription = "AI 3D Video Studio",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "AI 3D Video Studio",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Prompt Mode • Gemini AI Connected",
                            style = MaterialTheme.typography.labelSmall,
                            color = SubtleCyan,
                            maxLines = 1
                        )
                    }
                }
            },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("studio_3d_back_button")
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

        // Mode Tabs (Text to 3D | Image to 3D | Characters | Video API)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Studio3DTab.entries.forEach { tab ->
                StudioSelectableChip(
                    text = tab.label,
                    selected = formState.activeTab == tab,
                    onClick = { onUpdateForm { it.copy(activeTab = tab) } },
                    modifier = Modifier.testTag("studio_3d_tab_${tab.name.lowercase()}")
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                AnimatedContent(
                    targetState = formState.activeTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "studio_3d_tab_transition"
                ) { tab ->
                    when (tab) {
                        Studio3DTab.TEXT_TO_3D -> {
                            TextTo3DWorkflowCard(
                                formState = formState,
                                savedCharacters = savedCharacters,
                                isGenerating = generationState is GenerationUiState.Loading,
                                onUpdateForm = onUpdateForm,
                                onSelectSavedCharacter = { char -> onSelectSavedCharacter(char, false) },
                                onClearSelectedCharacter = onClearSelectedCharacter,
                                onOpenCharactersTab = {
                                    onUpdateForm { it.copy(activeTab = Studio3DTab.CHARACTER_CREATOR) }
                                },
                                onGenerate = onGenerateTextTo3D
                            )
                        }

                        Studio3DTab.IMAGE_TO_3D -> {
                            ImageTo3DWorkflowCard(
                                formState = formState,
                                isDecodingImage = isDecodingImage,
                                isGenerating = generationState is GenerationUiState.Loading,
                                onPickImage = {
                                    runCatching {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                },
                                onClearImage = {
                                    onUpdateForm { it.copy(selectedImageUri = null) }
                                },
                                onUpdateForm = onUpdateForm,
                                onGenerate = { onGenerateImageTo3D(decodedBitmap) }
                            )
                        }

                        Studio3DTab.CHARACTER_CREATOR -> {
                            Video3DCharacterCreatorContent(
                                formState = formState,
                                characterGenState = characterGenState,
                                savedCharactersState = savedCharactersState,
                                onUpdateForm = onUpdateForm,
                                onGenerateCharacter = onGenerateCharacter,
                                onRetryCharacterFastModel = onRetryCharacterFastModel,
                                onSaveCharacter = onSaveCharacter,
                                onUseGeneratedCharacterInScene = { generated: Generated3DCharacter ->
                                    onUpdateForm {
                                        it.copy(
                                            activeTab = Studio3DTab.TEXT_TO_3D,
                                            selectedCharacterId = null,
                                            selectedCharacterName = generated.name,
                                            characterDescription = "${generated.name}: ${generated.consistencyPrompt}",
                                            styleMode = generated.styleMode
                                        )
                                    }
                                },
                                onUseSavedCharacterInScene = { saved ->
                                    onSelectSavedCharacter(saved, true)
                                },
                                onDeleteSavedCharacter = onDeleteSavedCharacter,
                                onCopyText = onCopyText
                            )
                        }

                        Studio3DTab.API_CONFIG -> {
                            Video3DApiConfigContent(
                                activeGeminiModel = activeGeminiModel,
                                onSwitchTab = { target ->
                                    onUpdateForm { it.copy(activeTab = target) }
                                }
                            )
                        }
                    }
                }
            }

            // Show Video Prompt / Scene Plan Results below Text-to-3D and Image-to-3D tabs
            if (formState.activeTab == Studio3DTab.TEXT_TO_3D || formState.activeTab == Studio3DTab.IMAGE_TO_3D) {
                when (generationState) {
                    is GenerationUiState.Idle -> Unit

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
                                onRetry = {
                                    if (formState.activeTab == Studio3DTab.IMAGE_TO_3D) {
                                        onGenerateImageTo3D(decodedBitmap)
                                    } else {
                                        onGenerateTextTo3D()
                                    }
                                },
                                onRetryWithFastModel = {
                                    if (formState.activeTab == Studio3DTab.IMAGE_TO_3D) {
                                        onRetryImageTo3DFastModel(decodedBitmap)
                                    } else {
                                        onRetryTextTo3DFastModel()
                                    }
                                }
                            )
                        }
                    }

                    is GenerationUiState.Success -> {
                        val output = generationState.output
                        val fullCopyText = onFormatExportPlan(output)

                        item {
                            Video3DResultsSummaryCard(
                                output = output,
                                isSaving = generationState.isSaving,
                                isSaved = generationState.savedProjectId != null,
                                onSaveProject = onSaveProject,
                                onCopyAll = { onCopyText(fullCopyText, "All 3D prompts copied") },
                                onExportPlan = { exportScenePlan(output) },
                                onRegenerate = {
                                    if (formState.activeTab == Studio3DTab.IMAGE_TO_3D) {
                                        onGenerateImageTo3D(decodedBitmap)
                                    } else {
                                        onGenerateTextTo3D()
                                    }
                                },
                                onOpenApiConfig = {
                                    onUpdateForm { it.copy(activeTab = Studio3DTab.API_CONFIG) }
                                }
                            )
                        }

                        itemsIndexed(output.sections) { idx, section ->
                            ResultSectionCard(
                                section = section,
                                index = idx,
                                accentColor = accent,
                                onCopy = { body -> onCopyText(body, "${section.heading} copied") }
                            )
                        }

                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TextTo3DWorkflowCard(
    formState: Video3DFormState,
    savedCharacters: List<Saved3DCharacter>,
    isGenerating: Boolean,
    onUpdateForm: ((Video3DFormState) -> Video3DFormState) -> Unit,
    onSelectSavedCharacter: (Saved3DCharacter) -> Unit,
    onClearSelectedCharacter: () -> Unit,
    onOpenCharactersTab: () -> Unit,
    onGenerate: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, SubtleCyan.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("text_to_3d_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. 3D Video Mode Selection
            OptionChipSelector(
                label = "3D Video Mode",
                options = Studio3DOptions.videoModes,
                selected = formState.styleMode,
                onSelect = { v -> onUpdateForm { it.copy(styleMode = v) } },
                scrollableRow = true
            )

            // Output Workflow Mode (Scene Plan / Master Prompt / Both)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Output Workflow",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Video3DOutputMode.entries.forEach { mode ->
                        StudioSelectableChip(
                            text = mode.label,
                            selected = formState.outputMode == mode,
                            onClick = { onUpdateForm { it.copy(outputMode = mode) } },
                            modifier = Modifier.testTag("output_mode_${mode.name.lowercase()}")
                        )
                    }
                }
                Text(
                    text = formState.outputMode.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 2. Video Inputs
            Studio3DInputField(
                value = formState.topic,
                onValueChange = { v -> onUpdateForm { it.copy(topic = v) } },
                label = "Video Topic *",
                placeholder = "e.g., Tiny robot discovering a glowing crystal forest at night",
                minLines = 2,
                tag = "video_3d_topic_input"
            )

            Studio3DInputField(
                value = formState.sceneDescription,
                onValueChange = { v -> onUpdateForm { it.copy(sceneDescription = v) } },
                label = "Scene Description",
                placeholder = "e.g., Misty rain-drenched rooftop overlooking neon futuristic skyline",
                minLines = 2,
                tag = "video_3d_scene_input"
            )

            // Saved Character Quick Reuse Strip
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Character Description",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        onClick = onOpenCharactersTab,
                        shape = RoundedCornerShape(8.dp),
                        color = NeonPurple.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = if (savedCharacters.isEmpty()) "+ Create Character" else "Characters (${savedCharacters.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonPurple,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if (savedCharacters.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        savedCharacters.forEach { character ->
                            StudioSelectableChip(
                                text = character.name,
                                selected = formState.selectedCharacterId == character.id,
                                onClick = {
                                    if (formState.selectedCharacterId == character.id) {
                                        onClearSelectedCharacter()
                                    } else {
                                        onSelectSavedCharacter(character)
                                    }
                                }
                            )
                        }
                    }
                }

                Studio3DInputField(
                    value = formState.characterDescription,
                    onValueChange = { v ->
                        onUpdateForm {
                            it.copy(
                                characterDescription = v,
                                selectedCharacterId = null,
                                selectedCharacterName = null
                            )
                        }
                    },
                    label = "Character Details / Consistency Lock",
                    placeholder = "Describe protagonist or pick a saved character above",
                    minLines = 2,
                    tag = "video_3d_character_input"
                )
            }

            Studio3DInputField(
                value = formState.backgroundDescription,
                onValueChange = { v -> onUpdateForm { it.copy(backgroundDescription = v) } },
                label = "Background Description",
                placeholder = "e.g., Floating lantern islands, waterfalls, volumetric mist",
                singleLine = true,
                tag = "video_3d_background_input"
            )

            Studio3DInputField(
                value = formState.action,
                onValueChange = { v -> onUpdateForm { it.copy(action = v) } },
                label = "Action & Movement",
                placeholder = "e.g., Character leaps across neon billboards while sparks fly",
                singleLine = true,
                tag = "video_3d_action_input"
            )

            // Direction & Look-Dev Presets
            OptionChipSelector(
                label = "Camera Movement",
                options = Studio3DOptions.cameraMovements,
                selected = formState.cameraMovement,
                onSelect = { v -> onUpdateForm { it.copy(cameraMovement = v) } },
                scrollableRow = true
            )

            OptionChipSelector(
                label = "Lighting",
                options = Studio3DOptions.lightingPresets,
                selected = formState.lighting,
                onSelect = { v -> onUpdateForm { it.copy(lighting = v) } },
                scrollableRow = true
            )

            OptionChipSelector(
                label = "Mood",
                options = Studio3DOptions.moodPresets,
                selected = formState.mood,
                onSelect = { v -> onUpdateForm { it.copy(mood = v) } },
                scrollableRow = true
            )

            // 8. Studio Settings
            OptionChipSelector(
                label = "Target Duration (Prompt Pacing)",
                options = Studio3DOptions.durations,
                selected = formState.duration,
                onSelect = { v -> onUpdateForm { it.copy(duration = v) } },
                scrollableRow = true
            )

            OptionChipSelector(
                label = "Aspect Ratio",
                options = Studio3DOptions.aspectRatios,
                selected = formState.aspectRatio,
                onSelect = { v -> onUpdateForm { it.copy(aspectRatio = v) } }
            )

            OptionChipSelector(
                label = "Render Quality Target",
                options = Studio3DOptions.qualityPresets,
                selected = formState.quality,
                onSelect = { v -> onUpdateForm { it.copy(quality = v) } },
                scrollableRow = true
            )

            if (formState.outputMode != Video3DOutputMode.VIDEO_PROMPT) {
                OptionChipSelector(
                    label = "Scene Count",
                    options = Studio3DOptions.sceneCounts,
                    selected = formState.sceneCount,
                    onSelect = { v -> onUpdateForm { it.copy(sceneCount = v) } }
                )
            }

            OptionChipSelector(
                label = "Language (3D Prompts stay English)",
                options = Studio3DOptions.languages,
                selected = formState.language,
                onSelect = { v -> onUpdateForm { it.copy(language = v) } }
            )

            Button(
                onClick = onGenerate,
                enabled = !isGenerating,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonPurple,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("generate_text_to_3d_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Generate 3D Video Prompts",
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isGenerating) "Generating 3D Plan..." else "Generate ${formState.outputMode.label}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ImageTo3DWorkflowCard(
    formState: Video3DFormState,
    isDecodingImage: Boolean,
    isGenerating: Boolean,
    onPickImage: () -> Unit,
    onClearImage: () -> Unit,
    onUpdateForm: ((Video3DFormState) -> Video3DFormState) -> Unit,
    onGenerate: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("image_to_3d_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudioBadge(text = "GEMINI VISION", accentColor = ElectricBlue)
                StudioBadge(text = "IMAGE TO 3D PROMPT", accentColor = SubtleCyan)
            }

            Text(
                text = "Select a reference image with Android Photo Picker and describe how it should animate. Gemini Vision analyzes your image to build an accurate Image-to-3D-Video prompt.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Reference Image Picker / Preview Box
            if (!formState.selectedImageUri.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    AsyncImage(
                        model = Uri.parse(formState.selectedImageUri),
                        contentDescription = "Selected 3D reference image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    IconButton(
                        onClick = onClearImage,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .testTag("clear_3d_image_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove image",
                            tint = Color.White
                        )
                    }
                    OutlinedButton(
                        onClick = onPickImage,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        Text("Change Image", color = Color.White)
                    }
                }
            } else {
                Surface(
                    onClick = onPickImage,
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .testTag("pick_3d_image_button")
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "Select reference image",
                            tint = SubtleCyan,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Tap to Select Reference Image",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Uses Android Photo Picker • No storage permission needed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Studio3DInputField(
                value = formState.imageMotionInstructions,
                onValueChange = { v -> onUpdateForm { it.copy(imageMotionInstructions = v) } },
                label = "Motion Instructions",
                placeholder = "e.g., Slowly push camera forward while wind ripples the cloak and glowing sparks rise in 3D parallax",
                minLines = 3,
                tag = "image_motion_instructions_input"
            )

            OptionChipSelector(
                label = "3D Style Enhancement",
                options = Studio3DOptions.videoModes,
                selected = formState.styleMode,
                onSelect = { v -> onUpdateForm { it.copy(styleMode = v) } },
                scrollableRow = true
            )

            OptionChipSelector(
                label = "Camera Movement",
                options = Studio3DOptions.cameraMovements,
                selected = formState.cameraMovement,
                onSelect = { v -> onUpdateForm { it.copy(cameraMovement = v) } },
                scrollableRow = true
            )

            OptionChipSelector(
                label = "Lighting & Mood",
                options = Studio3DOptions.lightingPresets,
                selected = formState.lighting,
                onSelect = { v -> onUpdateForm { it.copy(lighting = v) } },
                scrollableRow = true
            )

            OptionChipSelector(
                label = "Target Duration",
                options = Studio3DOptions.durations,
                selected = formState.duration,
                onSelect = { v -> onUpdateForm { it.copy(duration = v) } },
                scrollableRow = true
            )

            OptionChipSelector(
                label = "Aspect Ratio",
                options = Studio3DOptions.aspectRatios,
                selected = formState.aspectRatio,
                onSelect = { v -> onUpdateForm { it.copy(aspectRatio = v) } }
            )

            OptionChipSelector(
                label = "Quality Target",
                options = Studio3DOptions.qualityPresets,
                selected = formState.quality,
                onSelect = { v -> onUpdateForm { it.copy(quality = v) } },
                scrollableRow = true
            )

            Button(
                onClick = onGenerate,
                enabled = !isGenerating && !isDecodingImage,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricBlue,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("generate_image_to_3d_button")
            ) {
                if (isDecodingImage) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Generate Image-to-3D Prompt",
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isGenerating) "Analyzing Image..." else "Generate Image-to-3D Prompt",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun Video3DResultsSummaryCard(
    output: GeneratedOutput,
    isSaving: Boolean,
    isSaved: Boolean,
    onSaveProject: () -> Unit,
    onCopyAll: () -> Unit,
    onExportPlan: () -> Unit,
    onRegenerate: () -> Unit,
    onOpenApiConfig: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.2.dp,
            Brush.horizontalGradient(listOf(SubtleCyan, ElectricBlue, NeonPurple))
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("video_3d_results_summary_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudioBadge(text = "${output.sections.size} CARDS READY", accentColor = AccentEmerald)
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

            // Honest Prompt-Only Status Notice
            Surface(
                onClick = onOpenApiConfig,
                shape = RoundedCornerShape(12.dp),
                color = AccentAmber.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "Prompt mode notice",
                        tint = AccentAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Prompt & Scene Plan generated (no MP4 rendered). Tap to view Video API setup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Primary Actions Row: Save + Copy All
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSaveProject,
                    enabled = !isSaving && !isSaved,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSaved) AccentEmerald else NeonPurple
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_3d_project_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = if (isSaved) Icons.Rounded.BookmarkAdded else Icons.Rounded.Bookmark,
                            contentDescription = "Save 3D Project",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isSaved) "Saved" else "Save")
                }

                OutlinedButton(
                    onClick = onCopyAll,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SubtleCyan.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("copy_all_3d_prompts_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy All Prompts",
                        tint = SubtleCyan,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy All", color = SubtleCyan)
                }
            }

            // Secondary Actions Row: Export Scene Plan + Regenerate
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onExportPlan,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_3d_plan_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Export Scene Plan",
                        tint = ElectricBlue,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export Scene Plan", color = ElectricBlue)
                }

                IconButton(
                    onClick = onRegenerate,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .testTag("regenerate_3d_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Regenerate 3D Plan",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun Studio3DInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    singleLine: Boolean = false,
    minLines: Int = 1,
    tag: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = singleLine,
        minLines = minLines,
        maxLines = if (singleLine) 1 else 4,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
            focusedBorderColor = SubtleCyan,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    )
}

private fun decodeUriToBitmap(context: Context, uri: Uri): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val maxEdge = maxOf(info.size.width, info.size.height)
                if (maxEdge > 1280) {
                    val scale = 1280f / maxEdge.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            val boundsOptions = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }
            val rawMaxEdge = maxOf(boundsOptions.outWidth, boundsOptions.outHeight)
            var sampleSize = 1
            if (rawMaxEdge > 1280) {
                while (rawMaxEdge / (sampleSize * 2) >= 1280) {
                    sampleSize *= 2
                }
            }
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
        null
    }
}
