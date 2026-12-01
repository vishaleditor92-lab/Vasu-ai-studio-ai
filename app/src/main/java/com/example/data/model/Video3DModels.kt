package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class Studio3DTab(val label: String) {
    TEXT_TO_3D("Text to 3D"),
    IMAGE_TO_3D("Image to 3D"),
    CHARACTER_CREATOR("Characters"),
    API_CONFIG("Video API")
}

enum class Video3DOutputMode(val label: String, val description: String) {
    FULL_3D_PACK(
        label = "Scenes + Prompts",
        description = "Complete scene-by-scene 3D plan plus master English video prompts"
    ),
    SCENE_PLAN(
        label = "3D Scene Plan",
        description = "Shot-by-shot animation plan with timing, camera, lighting, SFX & dialogue"
    ),
    VIDEO_PROMPT(
        label = "Master 3D Prompt",
        description = "Ultra-detailed single prompt suite for Veo, Google Flow, Runway & Kling"
    )
}

object Studio3DOptions {
    val videoModes = listOf(
        "3D Cartoon Animation",
        "3D Cinematic Realistic",
        "3D Pixar-Inspired Animation",
        "3D Anime",
        "3D Game Cinematic",
        "3D Product Animation",
        "3D Environment Animation"
    )

    val cameraMovements = listOf(
        "Cinematic Dolly In",
        "Slow Orbital Pan",
        "Dynamic FPV Tracking",
        "Drone Aerial Reveal",
        "Low-Angle Crane Rise",
        "Handheld Action Follow",
        "Static Locked Master"
    )

    val lightingPresets = listOf(
        "Golden Hour Volumetric",
        "Neon Cyberpunk Rim",
        "Soft Studio Global Illumination",
        "Dramatic Chiaroscuro",
        "Moonlit Misty Fog",
        "Vibrant Stylized Daylight"
    )

    val moodPresets = listOf(
        "Epic & Heroic",
        "Heartwarming & Wholesome",
        "Mysterious & Tense",
        "High-Energy Action",
        "Dreamy & Magical",
        "Sleek Commercial"
    )

    val durations = listOf(
        "5 seconds",
        "10 seconds",
        "15 seconds",
        "30 seconds",
        "60 seconds"
    )

    val aspectRatios = listOf("9:16", "16:9", "1:1")

    val qualityPresets = listOf(
        "Standard 1080p (30fps)",
        "Cinematic 4K (24fps)",
        "Smooth Action (60fps)"
    )

    val languages = listOf("Hinglish", "Hindi", "English")

    val sceneCounts = listOf("3 Scenes", "5 Scenes", "8 Scenes")
}

@Keep
@IgnoreExtraProperties
data class Saved3DCharacter(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val appearance: String = "",
    val clothing: String = "",
    val personality: String = "",
    val voiceDescription: String = "",
    val consistencyPrompt: String = "",
    val imagePrompt: String = "",
    val styleMode: String = "3D Cartoon Animation",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class Generated3DCharacter(
    val name: String,
    val appearance: String,
    val clothing: String,
    val personality: String,
    val voiceDescription: String,
    val consistencyPrompt: String,
    val imagePrompt: String,
    val styleMode: String,
    val modelUsed: String = "gemini-3.8-flash",
    val usedFallbackModel: Boolean = false
)

data class Video3DFormState(
    val activeTab: Studio3DTab = Studio3DTab.TEXT_TO_3D,
    val outputMode: Video3DOutputMode = Video3DOutputMode.FULL_3D_PACK,
    val styleMode: String = "3D Cartoon Animation",
    val topic: String = "",
    val sceneDescription: String = "",
    val characterDescription: String = "",
    val selectedCharacterId: String? = null,
    val selectedCharacterName: String? = null,
    val backgroundDescription: String = "",
    val action: String = "",
    val cameraMovement: String = "Cinematic Dolly In",
    val lighting: String = "Golden Hour Volumetric",
    val mood: String = "Epic & Heroic",
    val duration: String = "30 seconds",
    val aspectRatio: String = "9:16",
    val quality: String = "Cinematic 4K (24fps)",
    val language: String = "Hinglish",
    val sceneCount: String = "5 Scenes",
    val selectedImageUri: String? = null,
    val imageMotionInstructions: String = "",
    val characterConceptInput: String = "",
    val characterRoleInput: String = ""
)

sealed interface CharacterGenerationUiState {
    data object Idle : CharacterGenerationUiState
    data class Loading(
        val statusText: String,
        val detailText: String = "Designing 3D character traits, consistency lock & portrait prompt..."
    ) : CharacterGenerationUiState
    data class Success(
        val character: Generated3DCharacter,
        val savedCharacterId: String? = null,
        val isSaving: Boolean = false
    ) : CharacterGenerationUiState
    data class Error(
        val title: String = "Character Generation Interrupted",
        val message: String,
        val technicalDetail: String? = null,
        val canTryFastModel: Boolean = false
    ) : CharacterGenerationUiState
}
