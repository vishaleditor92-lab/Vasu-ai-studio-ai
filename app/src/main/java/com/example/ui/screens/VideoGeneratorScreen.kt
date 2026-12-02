package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoFile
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.R
import com.example.core.findActivity
import com.example.data.model.GeneratedVideoResult
import com.example.data.model.VideoAspectRatio
import com.example.data.model.VideoGenFormState
import com.example.data.model.VideoGenMode
import com.example.data.model.VideoGenUiState
import com.example.data.model.VideoStudioPresets
import com.example.ui.components.AiGeneratingLoaderCard
import com.example.ui.components.ErrorRetryCard
import com.example.ui.components.StudioBadge
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentPink
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SubtleCyan
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoGeneratorScreen(
    formState: VideoGenFormState,
    uiState: VideoGenUiState,
    recentCachedFiles: List<File>,
    onSelectMode: (VideoGenMode) -> Unit,
    onSelectAspectRatio: (VideoAspectRatio) -> Unit,
    onUpdateForm: ((VideoGenFormState) -> VideoGenFormState) -> Unit,
    onGenerate: (Bitmap?) -> Unit,
    onCancelGeneration: () -> Unit,
    onSaveToGallery: () -> Unit,
    onOpenCachedVideo: (File) -> Unit,
    onToast: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var decodedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isDecodingImage by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker for Animate Image workflow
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
                decodePhotoUriSafely(context, Uri.parse(uriString))
            }
            isDecodingImage = false
        }
    }

    val shareVideoFile: (File) -> Unit = { file ->
        runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Share AI Video").apply {
                if (context.findActivity() == null) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
        }.onFailure {
            onToast("Could not share video: ${it.localizedMessage ?: "No compatible app found."}")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("video_generator_screen")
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
                            .background(Brush.linearGradient(listOf(AccentPink, NeonPurple, SubtleCyan))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesomeMotion,
                            contentDescription = stringResource(R.string.video_studio_title),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.video_studio_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.video_studio_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = SubtleCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("video_studio_back_button")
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
            // 1. Mode Switcher (Generate Video from Text | Animate Images into Video)
            item {
                VideoModeSelectorRow(
                    selectedMode = formState.mode,
                    onSelectMode = onSelectMode
                )
            }

            // 2. Active Workflow Form Card
            item {
                AnimatedContent(
                    targetState = formState.mode,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "video_gen_mode_transition"
                ) { activeMode ->
                    when (activeMode) {
                        VideoGenMode.TEXT_TO_VIDEO -> {
                            TextToVideoFormCard(
                                formState = formState,
                                isGenerating = uiState is VideoGenUiState.Generating,
                                onUpdateForm = onUpdateForm,
                                onSelectAspectRatio = onSelectAspectRatio,
                                onGenerate = { onGenerate(null) }
                            )
                        }

                        VideoGenMode.IMAGE_TO_VIDEO -> {
                            AnimateImageFormCard(
                                formState = formState,
                                isDecodingImage = isDecodingImage,
                                isGenerating = uiState is VideoGenUiState.Generating,
                                onPickImage = {
                                    runCatching {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }.onFailure {
                                        onToast("Could not open Android Photo Picker.")
                                    }
                                },
                                onClearImage = {
                                    onUpdateForm { it.copy(selectedImageUri = null) }
                                },
                                onUpdateForm = onUpdateForm,
                                onSelectAspectRatio = onSelectAspectRatio,
                                onGenerate = { onGenerate(decodedBitmap) }
                            )
                        }
                    }
                }
            }

            // 3. Live Generation Progress / Result Video Player / Error Card
            when (uiState) {
                is VideoGenUiState.Idle -> Unit

                is VideoGenUiState.Generating -> {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            AiGeneratingLoaderCard(
                                statusText = uiState.stageTitle,
                                detailText = buildString {
                                    append(uiState.stageDetail)
                                    if (uiState.elapsedSeconds > 0) {
                                        append(" • ${uiState.elapsedSeconds}s")
                                    }
                                }
                            )
                            OutlinedButton(
                                onClick = onCancelGeneration,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("cancel_video_generation_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Cancel,
                                    contentDescription = "Cancel video generation",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Cancel Rendering")
                            }
                        }
                    }
                }

                is VideoGenUiState.Error -> {
                    item {
                        ErrorRetryCard(
                            title = uiState.title,
                            message = uiState.message,
                            technicalDetail = uiState.technicalDetail,
                            canTryFastModel = false,
                            onRetry = {
                                onGenerate(
                                    if (formState.mode == VideoGenMode.IMAGE_TO_VIDEO) decodedBitmap else null
                                )
                            }
                        )
                    }
                }

                is VideoGenUiState.Success -> {
                    item {
                        GeneratedVideoPlayerCard(
                            result = uiState.result,
                            isSavingToGallery = uiState.isSavingToGallery,
                            savedToGallery = uiState.savedToGallery,
                            onSaveToGallery = onSaveToGallery,
                            onShareVideo = { shareVideoFile(File(uiState.result.localFilePath)) },
                            onRegenerate = {
                                onGenerate(
                                    if (formState.mode == VideoGenMode.IMAGE_TO_VIDEO) decodedBitmap else null
                                )
                            }
                        )
                    }
                }
            }

            // 4. Recent Session Videos Strip
            if (recentCachedFiles.isNotEmpty()) {
                item {
                    RecentCachedVideosSection(
                        files = recentCachedFiles,
                        activeFilePath = (uiState as? VideoGenUiState.Success)?.result?.localFilePath,
                        onSelectFile = onOpenCachedVideo
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun VideoModeSelectorRow(
    selectedMode: VideoGenMode,
    onSelectMode: (VideoGenMode) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        VideoGenMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            val accent = if (mode == VideoGenMode.TEXT_TO_VIDEO) NeonPurple else SubtleCyan
            val icon = if (mode == VideoGenMode.TEXT_TO_VIDEO) {
                Icons.Rounded.AutoAwesome
            } else {
                Icons.Rounded.Movie
            }

            Card(
                onClick = { onSelectMode(mode) },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) {
                        accent.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ),
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("video_mode_${mode.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = if (selected) 0.28f else 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = mode.label,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (mode == VideoGenMode.TEXT_TO_VIDEO) "Prompt -> MP4" else "Photo -> MP4",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AspectRatioPickerSection(
    selectedRatio: VideoAspectRatio,
    onSelect: (VideoAspectRatio) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Aspect Ratio",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            VideoAspectRatio.entries.forEach { ratio ->
                val selected = ratio == selectedRatio
                val accent = if (ratio == VideoAspectRatio.PORTRAIT_9_16) NeonPurple else ElectricBlue

                Surface(
                    onClick = { onSelect(ratio) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) {
                        accent.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    },
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("video_aspect_${ratio.apiValue.replace(":", "_")}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Visual aspect frame glyph
                        Box(
                            modifier = Modifier
                                .size(30.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val boxModifier = if (ratio == VideoAspectRatio.LANDSCAPE_16_9) {
                                Modifier.size(width = 28.dp, height = 17.dp)
                            } else {
                                Modifier.size(width = 17.dp, height = 28.dp)
                            }
                            Box(
                                modifier = boxModifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .border(
                                        width = 2.dp,
                                        color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        shape = RoundedCornerShape(4.dp)
                                    )
                                    .background(accent.copy(alpha = if (selected) 0.25f else 0.05f))
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ratio.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Text(
                                text = ratio.helper,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TextToVideoFormCard(
    formState: VideoGenFormState,
    isGenerating: Boolean,
    onUpdateForm: ((VideoGenFormState) -> VideoGenFormState) -> Unit,
    onSelectAspectRatio: (VideoAspectRatio) -> Unit,
    onGenerate: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("text_to_video_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudioBadge(text = "TEXT TO VIDEO", accentColor = NeonPurple)
                StudioBadge(text = "GEMINI OMNI 1.2 FLASH", accentColor = SubtleCyan)
            }

            OutlinedTextField(
                value = formState.textPrompt,
                onValueChange = { value -> onUpdateForm { it.copy(textPrompt = value) } },
                label = { Text("Describe your video scene *") },
                placeholder = {
                    Text("e.g., Cinematic golden hour drone shot flying over neon-lit futuristic Mumbai skyline with rain reflections")
                },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonPurple,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("text_to_video_prompt_input")
            )

            // Quick prompt ideas strip
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Quick Cinematic Ideas",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VideoStudioPresets.textPromptIdeas.forEachIndexed { idx, idea ->
                        Surface(
                            onClick = { onUpdateForm { it.copy(textPrompt = idea) } },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier.testTag("video_prompt_preset_$idx")
                        ) {
                            Text(
                                text = idea.take(36) + "…",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            AspectRatioPickerSection(
                selectedRatio = formState.aspectRatio,
                onSelect = onSelectAspectRatio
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
                    .testTag("generate_text_video_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Generate Video",
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isGenerating) "Rendering Video..." else "Generate ${formState.aspectRatio.apiValue} Video",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun AnimateImageFormCard(
    formState: VideoGenFormState,
    isDecodingImage: Boolean,
    isGenerating: Boolean,
    onPickImage: () -> Unit,
    onClearImage: () -> Unit,
    onUpdateForm: ((VideoGenFormState) -> VideoGenFormState) -> Unit,
    onSelectAspectRatio: (VideoAspectRatio) -> Unit,
    onGenerate: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, SubtleCyan.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("animate_image_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudioBadge(text = "ANIMATE IMAGE", accentColor = SubtleCyan)
                StudioBadge(text = "GEMINI OMNI 1.2 FLASH", accentColor = ElectricBlue)
            }

            if (!formState.selectedImageUri.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    AsyncImage(
                        model = Uri.parse(formState.selectedImageUri),
                        contentDescription = "Selected photo to animate",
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
                            .testTag("clear_animate_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove photo",
                            tint = Color.White
                        )
                    }
                    OutlinedButton(
                        onClick = onPickImage,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .testTag("change_animate_photo_button")
                    ) {
                        Text("Change Photo", color = Color.White)
                    }
                }
            } else {
                Surface(
                    onClick = onPickImage,
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.2.dp, SubtleCyan.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(156.dp)
                        .testTag("pick_animate_photo_button")
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "Upload photo to animate",
                            tint = SubtleCyan,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Tap to Upload Photo",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Zero-permission Android Photo Picker",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            OutlinedTextField(
                value = formState.imageMotionPrompt,
                onValueChange = { value -> onUpdateForm { it.copy(imageMotionPrompt = value) } },
                label = { Text("Motion & Animation Prompt (Optional)") },
                placeholder = {
                    Text("e.g., Slowly zoom in while wind gently moves hair and golden sunlight flickers across the frame")
                },
                minLines = 2,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SubtleCyan,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("animate_image_prompt_input")
            )

            // Quick motion preset chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VideoStudioPresets.motionPresets.forEachIndexed { idx, preset ->
                    Surface(
                        onClick = { onUpdateForm { it.copy(imageMotionPrompt = preset) } },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("motion_preset_$idx")
                    ) {
                        Text(
                            text = preset.take(32) + "…",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            AspectRatioPickerSection(
                selectedRatio = formState.aspectRatio,
                onSelect = onSelectAspectRatio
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
                    .testTag("animate_image_generate_button")
            ) {
                if (isDecodingImage) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = "Animate Image to Video",
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isGenerating) "Animating Photo..." else "Animate Photo (${formState.aspectRatio.apiValue})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun GeneratedVideoPlayerCard(
    result: GeneratedVideoResult,
    isSavingToGallery: Boolean,
    savedToGallery: Boolean,
    onSaveToGallery: () -> Unit,
    onShareVideo: () -> Unit,
    onRegenerate: () -> Unit
) {
    var isPlaying by remember(result.localFilePath) { mutableStateOf(true) }
    var isMuted by remember(result.localFilePath) { mutableStateOf(false) }
    var mediaPlayerRef by remember(result.localFilePath) { mutableStateOf<MediaPlayer?>(null) }
    var videoViewRef by remember(result.localFilePath) { mutableStateOf<VideoView?>(null) }

    DisposableEffect(result.localFilePath) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
            mediaPlayerRef = null
            videoViewRef = null
        }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.4.dp,
            brush = Brush.linearGradient(listOf(AccentEmerald, SubtleCyan, NeonPurple))
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("generated_video_player_card")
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioBadge(text = "VIDEO READY", accentColor = AccentEmerald)
                    StudioBadge(text = result.aspectRatio.apiValue, accentColor = SubtleCyan)
                }
                val sizeMb = String.format("%.1f MB", result.fileSizeBytes / (1024.0 * 1024.0))
                Text(
                    text = sizeMb,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Adaptive Video Surface honoring 16:9 or 9:16
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                val frameModifier = if (result.aspectRatio == VideoAspectRatio.PORTRAIT_9_16) {
                    Modifier
                        .heightIn(max = 460.dp)
                        .aspectRatio(9f / 16f)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                }

                Box(modifier = frameModifier) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                videoViewRef = this
                                setVideoPath(result.localFilePath)
                                setOnPreparedListener { mp ->
                                    mediaPlayerRef = mp
                                    mp.isLooping = true
                                    val vol = if (isMuted) 0f else 1f
                                    mp.setVolume(vol, vol)
                                    start()
                                    isPlaying = true
                                }
                            }
                        },
                        update = { view ->
                            videoViewRef = view
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Playback controls bar overlay
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.55f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = {
                                    val view = videoViewRef ?: return@IconButton
                                    if (view.isPlaying) {
                                        view.pause()
                                        isPlaying = false
                                    } else {
                                        view.start()
                                        isPlaying = true
                                    }
                                },
                                modifier = Modifier.testTag("video_play_pause_button")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause video" else "Play video",
                                    tint = Color.White
                                )
                            }
                            IconButton(
                                onClick = {
                                    val view = videoViewRef ?: return@IconButton
                                    view.seekTo(0)
                                    view.start()
                                    isPlaying = true
                                },
                                modifier = Modifier.testTag("video_replay_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay,
                                    contentDescription = "Replay video",
                                    tint = Color.White
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                isMuted = !isMuted
                                val vol = if (isMuted) 0f else 1f
                                runCatching { mediaPlayerRef?.setVolume(vol, vol) }
                            },
                            modifier = Modifier.testTag("video_mute_button")
                        ) {
                            Icon(
                                imageVector = if (isMuted) {
                                    Icons.AutoMirrored.Rounded.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Rounded.VolumeUp
                                },
                                contentDescription = if (isMuted) "Unmute video" else "Mute video",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            Text(
                text = result.prompt,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onSaveToGallery,
                    enabled = !isSavingToGallery && !savedToGallery,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (savedToGallery) AccentEmerald else NeonPurple,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_video_gallery_button")
                ) {
                    if (isSavingToGallery) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = if (savedToGallery) Icons.Rounded.CheckCircle else Icons.Rounded.Download,
                            contentDescription = "Save to Gallery",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (savedToGallery) "Saved" else "Save Gallery")
                }

                OutlinedButton(
                    onClick = onShareVideo,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("share_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share Video",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share MP4")
                }
            }

            OutlinedButton(
                onClick = onRegenerate,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("regenerate_video_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Generate another video",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Generate Another Variation")
            }
        }
    }
}

@Composable
private fun RecentCachedVideosSection(
    files: List<File>,
    activeFilePath: String?,
    onSelectFile: (File) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Recent Rendered Clips",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            files.forEachIndexed { idx, file ->
                val isSelected = file.absolutePath == activeFilePath
                val isAnimated = file.name.startsWith("vasu_anim_")
                Surface(
                    onClick = { onSelectFile(file) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) {
                        NeonPurple.copy(alpha = 0.2f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) NeonPurple else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.testTag("recent_video_chip_$idx")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(
                                    (if (isAnimated) SubtleCyan else NeonPurple).copy(alpha = 0.18f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VideoFile,
                                contentDescription = "Open clip",
                                tint = if (isAnimated) SubtleCyan else NeonPurple,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Column {
                            Text(
                                text = if (isAnimated) "Animated Photo" else "Text Video",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = String.format("%.1f MB", file.length() / (1024.0 * 1024.0)),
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

private fun decodePhotoUriSafely(context: Context, uri: Uri): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val maxEdge = 1280
                val width = info.size.width
                val height = info.size.height
                if (width > maxEdge || height > maxEdge) {
                    val scale = maxEdge.toFloat() / maxOf(width, height).toFloat()
                    decoder.setTargetSize(
                        (width * scale).toInt().coerceAtLeast(1),
                        (height * scale).toInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sampleSize = 1
            val maxEdge = 1280
            while (bounds.outWidth / sampleSize > maxEdge || bounds.outHeight / sampleSize > maxEdge) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}
