package com.example.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppConfig
import com.example.data.model.GeneratedVideoResult
import com.example.data.model.ToolType
import com.example.data.model.UserProfile
import com.example.data.model.VideoAspectRatio
import com.example.data.model.VideoGenFormState
import com.example.data.model.VideoGenMode
import com.example.data.model.VideoGenUiState
import com.example.data.repository.AdminRepository
import com.example.data.repository.MODEL_GEMINI_OMNI_FLASH
import com.example.data.repository.VideoGenerationException
import com.example.data.repository.VideoInteractionsRepository
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class VideoGenerationViewModel(
    private val videoRepository: VideoInteractionsRepository,
    private val adminRepository: AdminRepository
) : ViewModel() {

    private val _formState = MutableStateFlow(VideoGenFormState())
    val formState: StateFlow<VideoGenFormState> = _formState.asStateFlow()

    private val _uiState = MutableStateFlow<VideoGenUiState>(VideoGenUiState.Idle)
    val uiState: StateFlow<VideoGenUiState> = _uiState.asStateFlow()

    private val _recentCachedFiles = MutableStateFlow<List<File>>(emptyList())
    val recentCachedFiles: StateFlow<List<File>> = _recentCachedFiles.asStateFlow()

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    private var generationJob: Job? = null

    init {
        refreshCachedVideos()
    }

    fun openStudio(
        mode: VideoGenMode? = null,
        prefillPrompt: String = ""
    ) {
        _formState.update { current ->
            val targetMode = mode ?: current.mode
            current.copy(
                mode = targetMode,
                textPrompt = if (prefillPrompt.isNotBlank() && targetMode == VideoGenMode.TEXT_TO_VIDEO) {
                    prefillPrompt
                } else {
                    current.textPrompt
                },
                imageMotionPrompt = if (prefillPrompt.isNotBlank() && targetMode == VideoGenMode.IMAGE_TO_VIDEO) {
                    prefillPrompt
                } else {
                    current.imageMotionPrompt
                }
            )
        }
        refreshCachedVideos()
    }

    fun updateForm(transform: (VideoGenFormState) -> VideoGenFormState) {
        _formState.update(transform)
    }

    fun setMode(mode: VideoGenMode) {
        _formState.update { it.copy(mode = mode) }
    }

    fun setAspectRatio(aspectRatio: VideoAspectRatio) {
        _formState.update { it.copy(aspectRatio = aspectRatio) }
    }

    fun generateVideo(
        referenceBitmap: Bitmap?,
        userProfile: UserProfile,
        appConfig: AppConfig,
        isAuthorizedAdmin: Boolean
    ) {
        if (generationJob?.isActive == true || _uiState.value is VideoGenUiState.Generating) {
            return
        }

        val blockReason = checkEligibility(userProfile, appConfig, isAuthorizedAdmin)
        if (blockReason != null) {
            emitToast(blockReason)
            _uiState.value = VideoGenUiState.Error(
                title = "Video Studio Unavailable",
                message = blockReason
            )
            return
        }

        val currentForm = _formState.value
        if (currentForm.mode == VideoGenMode.TEXT_TO_VIDEO && currentForm.textPrompt.isBlank()) {
            emitToast("Describe the video scene you want to generate first.")
            return
        }
        if (currentForm.mode == VideoGenMode.IMAGE_TO_VIDEO && referenceBitmap == null) {
            emitToast("Select a photo first to animate into video.")
            return
        }

        _uiState.value = VideoGenUiState.Generating(
            stageTitle = if (currentForm.mode == VideoGenMode.IMAGE_TO_VIDEO) {
                "Starting photo animation..."
            } else {
                "Starting AI video generation..."
            },
            stageDetail = "Preparing ${currentForm.aspectRatio.label} job for $MODEL_GEMINI_OMNI_FLASH.",
            elapsedSeconds = 0
        )

        generationJob = viewModelScope.launch {
            val result = if (currentForm.mode == VideoGenMode.IMAGE_TO_VIDEO && referenceBitmap != null) {
                videoRepository.animateImageToVideo(
                    bitmap = referenceBitmap,
                    motionPrompt = currentForm.imageMotionPrompt,
                    aspectRatio = currentForm.aspectRatio,
                    onProgress = { stageTitle, stageDetail, elapsedSeconds, interactionId ->
                        _uiState.value = VideoGenUiState.Generating(
                            stageTitle = stageTitle,
                            stageDetail = stageDetail,
                            elapsedSeconds = elapsedSeconds,
                            interactionId = interactionId
                        )
                    }
                )
            } else {
                videoRepository.generateVideoFromText(
                    prompt = currentForm.textPrompt,
                    aspectRatio = currentForm.aspectRatio,
                    onProgress = { stageTitle, stageDetail, elapsedSeconds, interactionId ->
                        _uiState.value = VideoGenUiState.Generating(
                            stageTitle = stageTitle,
                            stageDetail = stageDetail,
                            elapsedSeconds = elapsedSeconds,
                            interactionId = interactionId
                        )
                    }
                )
            }

            result.fold(
                onSuccess = { generatedVideo ->
                    _uiState.value = VideoGenUiState.Success(result = generatedVideo)
                    refreshCachedVideos()
                    emitToast("AI video rendered successfully!")
                    viewModelScope.launch {
                        adminRepository.recordGenerationTelemetry(
                            toolId = ToolType.AI_VIDEO_GENERATOR.id,
                            is3D = false,
                            failed = false
                        )
                        adminRepository.recordUserGenerationAndSpendCredit(
                            currentCredits = userProfile.aiCredits,
                            currentTotalGenerations = userProfile.totalGenerations
                        )
                    }
                },
                onFailure = { error ->
                    val videoError = error as? VideoGenerationException
                    _uiState.value = VideoGenUiState.Error(
                        title = videoError?.userTitle ?: "Video Generation Failed",
                        message = videoError?.userMessage
                            ?: error.localizedMessage
                            ?: "Could not generate video. Please try again.",
                        technicalDetail = videoError?.technicalDetail
                    )
                    viewModelScope.launch {
                        adminRepository.recordGenerationTelemetry(
                            toolId = ToolType.AI_VIDEO_GENERATOR.id,
                            is3D = false,
                            failed = true
                        )
                    }
                }
            )
        }
    }

    fun cancelGeneration() {
        generationJob?.cancel()
        generationJob = null
        if (_uiState.value is VideoGenUiState.Generating) {
            _uiState.value = VideoGenUiState.Idle
            emitToast("Video generation cancelled")
        }
    }

    fun openCachedVideo(file: File) {
        if (!file.exists() || file.length() == 0L) {
            refreshCachedVideos()
            emitToast("Cached video file is no longer available.")
            return
        }
        val inferredMode = if (file.name.startsWith("vasu_anim_")) {
            VideoGenMode.IMAGE_TO_VIDEO
        } else {
            VideoGenMode.TEXT_TO_VIDEO
        }
        _uiState.value = VideoGenUiState.Success(
            result = GeneratedVideoResult(
                localFilePath = file.absolutePath,
                interactionId = file.nameWithoutExtension,
                mode = inferredMode,
                prompt = "Saved studio clip (${file.name})",
                aspectRatio = _formState.value.aspectRatio,
                modelUsed = MODEL_GEMINI_OMNI_FLASH,
                fileSizeBytes = file.length(),
                createdAtMillis = file.lastModified()
            )
        )
    }

    fun saveCurrentVideoToGallery() {
        val successState = _uiState.value as? VideoGenUiState.Success ?: return
        if (successState.isSavingToGallery) return

        val file = File(successState.result.localFilePath)
        _uiState.value = successState.copy(isSavingToGallery = true)

        viewModelScope.launch {
            val saveResult = videoRepository.saveVideoToGallery(file)
            saveResult.fold(
                onSuccess = { savedName ->
                    val latest = _uiState.value as? VideoGenUiState.Success ?: successState
                    _uiState.value = latest.copy(
                        isSavingToGallery = false,
                        savedToGallery = true
                    )
                    emitToast("Saved to Movies/VasuAIStudio ($savedName)")
                },
                onFailure = { error ->
                    val latest = _uiState.value as? VideoGenUiState.Success ?: successState
                    _uiState.value = latest.copy(isSavingToGallery = false)
                    emitToast(error.localizedMessage ?: "Could not save video to gallery.")
                }
            )
        }
    }

    fun emitToast(message: String) {
        _toastMessages.tryEmit(message)
    }

    private fun refreshCachedVideos() {
        _recentCachedFiles.value = videoRepository.listRecentCachedVideos()
    }

    private fun checkEligibility(
        profile: UserProfile,
        config: AppConfig,
        isAuthorizedAdmin: Boolean
    ): String? {
        if (profile.accountStatus == "restricted" && !isAuthorizedAdmin) {
            return profile.restrictedReason?.takeIf { it.isNotBlank() }
                ?: "Your account is currently restricted by the studio administrator."
        }
        if (config.maintenanceMode && !isAuthorizedAdmin) {
            return config.maintenanceMessage.ifBlank { "Studio is currently in maintenance mode." }
        }
        if (!config.isToolEnabled(ToolType.AI_VIDEO_GENERATOR.id) && !isAuthorizedAdmin) {
            return "AI Video Generator is temporarily disabled by the studio administrator."
        }
        if (profile.aiCredits <= 0 && !isAuthorizedAdmin) {
            return "You have 0 AI credits remaining. Contact your studio admin to add more credits."
        }
        return null
    }
}
