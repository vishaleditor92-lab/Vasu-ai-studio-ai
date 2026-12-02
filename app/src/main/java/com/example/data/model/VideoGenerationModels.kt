package com.example.data.model

enum class VideoGenMode(
    val label: String,
    val subtitle: String
) {
    TEXT_TO_VIDEO(
        label = "Text to Video",
        subtitle = "Generate cinematic AI videos directly from text prompts"
    ),
    IMAGE_TO_VIDEO(
        label = "Animate Image",
        subtitle = "Upload a photo and animate it into fluid video motion"
    )
}

enum class VideoAspectRatio(
    val apiValue: String,
    val label: String,
    val helper: String,
    val ratioFloat: Float
) {
    LANDSCAPE_16_9(
        apiValue = "16:9",
        label = "16:9 Landscape",
        helper = "YouTube & Widescreen",
        ratioFloat = 16f / 9f
    ),
    PORTRAIT_9_16(
        apiValue = "9:16",
        label = "9:16 Portrait",
        helper = "Shorts & Reels",
        ratioFloat = 9f / 16f
    )
}

data class VideoGenFormState(
    val mode: VideoGenMode = VideoGenMode.TEXT_TO_VIDEO,
    val textPrompt: String = "",
    val imageMotionPrompt: String = "",
    val selectedImageUri: String? = null,
    val aspectRatio: VideoAspectRatio = VideoAspectRatio.PORTRAIT_9_16
)

data class GeneratedVideoResult(
    val localFilePath: String,
    val interactionId: String,
    val mode: VideoGenMode,
    val prompt: String,
    val aspectRatio: VideoAspectRatio,
    val modelUsed: String,
    val fileSizeBytes: Long,
    val createdAtMillis: Long = System.currentTimeMillis()
)

sealed interface VideoGenUiState {
    data object Idle : VideoGenUiState

    data class Generating(
        val stageTitle: String,
        val stageDetail: String,
        val elapsedSeconds: Int = 0,
        val interactionId: String? = null
    ) : VideoGenUiState

    data class Success(
        val result: GeneratedVideoResult,
        val isSavingToGallery: Boolean = false,
        val savedToGallery: Boolean = false
    ) : VideoGenUiState

    data class Error(
        val title: String,
        val message: String,
        val technicalDetail: String? = null
    ) : VideoGenUiState
}

object VideoStudioPresets {
    val textPromptIdeas = listOf(
        "Cinematic drone shot flying through neon-lit rain-soaked Mumbai streets at night, glowing reflections, 4K film look",
        "Golden hour slow-motion shot of a black modified Thar SUV driving across misty mountain clouds",
        "Cute glowing cybernetic lantern spirit floating through an ancient magical Indian temple courtyard at twilight",
        "Macro slow-motion shot of steaming masala chai pouring into a clay kulhad with warm cinematic sunrise rays"
    )

    val motionPresets = listOf(
        "Slow cinematic dolly-in with natural atmospheric lighting and subtle motion",
        "Smooth 360-degree parallax camera orbit with gentle wind and glowing dust motes",
        "Dramatic slow-motion reveal with realistic hair, fabric, and cloud movement",
        "Dynamic handheld camera push-in with shimmering light reflections"
    )
}
