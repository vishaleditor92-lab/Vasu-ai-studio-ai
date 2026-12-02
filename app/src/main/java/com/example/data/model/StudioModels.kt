package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ToolGroup(val label: String) {
    ALL("All"),
    ALL_IN_ONE("Full Pack"),
    WRITING("Writing"),
    VISUALS("Prompts"),
    SOCIAL_SEO("Social & SEO"),
    NICHE("Studios")
}

enum class ToolType(
    val id: String,
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    val group: ToolGroup,
    val defaultPlatform: String,
    val topicHint: String
) {
    FULL_VIDEO_PACK(
        id = "full_video_pack",
        title = "Create Full Video Pack",
        shortTitle = "Full Video Pack",
        subtitle = "13-in-1 hook, story, scenes, voiceover, prompts, SEO & SFX",
        group = ToolGroup.ALL_IN_ONE,
        defaultPlatform = "YouTube Shorts",
        topicHint = "e.g., Gareeb ladke ka crorepati banne ka raaz ya Black Thar night drift"
    ),
    STORY(
        id = "story",
        title = "AI Story Generator",
        shortTitle = "AI Story",
        subtitle = "Emotional, comedy, kids cartoon, car & gaming stories",
        group = ToolGroup.WRITING,
        defaultPlatform = "YouTube Shorts",
        topicHint = "e.g., Ek imaandar street dog jo ek bacche ki jaan bachata hai"
    ),
    VOICE_SCRIPT(
        id = "voice_script",
        title = "AI Voice Script",
        shortTitle = "Voice Script",
        subtitle = "Natural spoken narration with hook, pauses & pacing",
        group = ToolGroup.WRITING,
        defaultPlatform = "YouTube Shorts",
        topicHint = "Paste your story or enter a topic to turn into a natural voiceover"
    ),
    VIDEO_PROMPT(
        id = "video_prompt",
        title = "AI Video Prompt Generator",
        shortTitle = "Video Prompts",
        subtitle = "Google Flow-ready cinematic scene-by-scene prompts",
        group = ToolGroup.VISUALS,
        defaultPlatform = "Google Flow / AI Video",
        topicHint = "e.g., Futuristic Mumbai street racer escaping drones in monsoon rain"
    ),
    IMAGE_PROMPT(
        id = "image_prompt",
        title = "AI Image Prompt Generator",
        shortTitle = "Image Prompts",
        subtitle = "Studio-grade visual prompts with lighting & camera specs",
        group = ToolGroup.VISUALS,
        defaultPlatform = "AI Image",
        topicHint = "e.g., Cybernetic warrior lion standing on neon rooftop at night"
    ),
    YOUTUBE_SEO(
        id = "youtube_seo",
        title = "YouTube Title & SEO",
        shortTitle = "YouTube SEO",
        subtitle = "10 viral titles, descriptions, hashtags & keywords",
        group = ToolGroup.SOCIAL_SEO,
        defaultPlatform = "YouTube Shorts",
        topicHint = "e.g., Top 5 AI tools for Indian students to earn online in 2026"
    ),
    THUMBNAIL(
        id = "thumbnail",
        title = "Thumbnail Prompt Maker",
        shortTitle = "Thumbnails",
        subtitle = "High-contrast thumbnail prompts + bold overlay text",
        group = ToolGroup.VISUALS,
        defaultPlatform = "YouTube",
        topicHint = "e.g., I survived 24 hours in India's most mysterious fort"
    ),
    INSTAGRAM_REELS(
        id = "instagram_reels",
        title = "Instagram Reels Generator",
        shortTitle = "Insta Reels",
        subtitle = "Trending hooks, reel concepts, voice scripts & captions",
        group = ToolGroup.SOCIAL_SEO,
        defaultPlatform = "Instagram Reels",
        topicHint = "e.g., 3 late-night habits that quietly transformed my focus"
    ),
    GAMING_STUDIO(
        id = "gaming_studio",
        title = "Gaming Content Studio",
        shortTitle = "Gaming Studio",
        subtitle = "Free Fire & BGMI scripts, titles, live stream & thumbnails",
        group = ToolGroup.NICHE,
        defaultPlatform = "YouTube Gaming",
        topicHint = "e.g., 1v4 Clutch with only Desert Eagle in Grandmaster lobby"
    ),
    CAR_STUDIO(
        id = "car_studio",
        title = "Car Content Studio",
        shortTitle = "Car Studio",
        subtitle = "Supercars, modified Indian cars & bike reels + speed ramps",
        group = ToolGroup.NICHE,
        defaultPlatform = "Instagram Reels",
        topicHint = "e.g., Matte Black Modified Scorpio-N vs Fortuner night highway edit"
    ),
    VIRAL_IDEAS(
        id = "viral_ideas",
        title = "Viral Idea Generator",
        shortTitle = "20 Viral Ideas",
        subtitle = "20 scroll-stopping video concepts tailored to your niche",
        group = ToolGroup.SOCIAL_SEO,
        defaultPlatform = "YouTube Shorts",
        topicHint = "Optional angle or sub-topic (e.g., college life, AI facts, night vibes)"
    ),
    AI_3D_VIDEO_STUDIO(
        id = "ai_3d_video_studio",
        title = "AI 3D Video Studio",
        shortTitle = "3D Video Studio",
        subtitle = "3D animation styles, character creator, scene plans & Image-to-3D",
        group = ToolGroup.NICHE,
        defaultPlatform = "3D AI Video",
        topicHint = "e.g., Tiny robot discovering a glowing underwater crystal city"
    ),
    AI_VIDEO_GENERATOR(
        id = "ai_video_generator",
        title = "AI Video Generator",
        shortTitle = "AI Video Gen",
        subtitle = "Generate video from text & animate images in 16:9 or 9:16",
        group = ToolGroup.NICHE,
        defaultPlatform = "AI Video",
        topicHint = "e.g., Cinematic golden hour drone shot flying over neon-lit futuristic Mumbai skyline"
    );

    companion object {
        fun fromId(raw: String?): ToolType =
            entries.firstOrNull { it.id == raw } ?: STORY
    }
}

object StudioOptions {
    val languages = listOf("Hinglish", "Hindi", "English")
    val durations = listOf("30 seconds", "60 seconds", "90 seconds", "2 minutes", "5 minutes", "10 minutes")
    val storyCategories = listOf(
        "Emotional", "Comedy", "Motivational", "Horror-free Mystery",
        "Kids Cartoon", "Animal Story", "Car Story", "Gaming Story",
        "Friendship", "Custom"
    )
    val voiceTones = listOf("Energetic", "Emotional", "Funny", "Calm", "Suspenseful", "Motivational")
    val videoFormats = listOf("9:16 Vertical", "16:9 Horizontal")
    val imageAspectRatios = listOf("9:16", "16:9", "1:1")
    val imageStyles = listOf("Cinematic", "Realistic", "3D Animation", "Cartoon", "Artistic")
    val videoStyles = listOf("Cinematic", "Hyper-Realistic", "3D Pixar Style", "Anime", "Dark Moody", "Neon Cyberpunk")
    val sceneCounts = listOf("3 Scenes", "5 Scenes", "8 Scenes")
    val youtubeFormats = listOf("YouTube Shorts", "Long Video")
    val thumbnailStyles = listOf("High-Contrast Viral", "Cinematic Dramatic", "Gaming Neon", "Clean Minimalist", "Shock & Curiosity")
    val reelGoals = listOf("Viral Reach", "Relatable Comedy", "Storytelling", "Educational", "Aesthetic Montage")
    val gamingTitles = listOf("Free Fire", "BGMI / PUBG", "GTA V", "Minecraft", "Valorant", "COD Mobile", "Custom")
    val vehicleTypes = listOf("Supercars", "Modified Cars", "Indian Cars", "SUVs", "Motorcycles")
    val viralNiches = listOf(
        "Motivation", "Gaming", "Cars & Bikes", "Tech & AI",
        "Comedy & Relatable", "Mystery & Facts", "Kids Cartoon",
        "Finance & Hustle", "Fitness", "Custom"
    )
    val platforms = listOf("YouTube Shorts", "Instagram Reels", "YouTube Long")
    val packCategories = listOf(
        "Motivational", "Emotional", "Comedy", "Car Edit",
        "Gaming", "Kids Cartoon", "Mystery Facts", "Tech & AI", "Custom"
    )
    val themeModes = listOf(
        "dark" to "Neon Dark",
        "amoled" to "AMOLED Pitch Black",
        "system" to "Studio Deep Blue"
    )
    val aiModels = listOf(
        "gemini-3.8-flash" to "Gemini 3.8 Flash (Recommended)",
        "gemini-3.5-flash-lite" to "Gemini 3.5 Flash-Lite (Ultra Fast)"
    )
    val creativityLevels = listOf(
        "balanced" to "Balanced",
        "creative" to "High Creativity",
        "focused" to "Focused & Crisp"
    )
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Creator",
    val email: String? = null,
    val photoUrl: String? = null,
    val defaultLanguage: String = "Hinglish",
    val themeMode: String = "dark",
    val aiModel: String = "gemini-3.8-flash",
    val creativityLevel: String = "balanced",
    val accountStatus: String = "active",
    val restrictedReason: String? = null,
    val totalGenerations: Int = 0,
    val aiCredits: Int = 50,
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProjectSection(
    val heading: String = "",
    val body: String = ""
)

@Keep
@IgnoreExtraProperties
data class SavedProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val toolType: String = ToolType.STORY.id,
    val category: String = "",
    val language: String = "Hinglish",
    val platform: String = "YouTube Shorts",
    val topic: String = "",
    val summary: String = "",
    val sections: List<Map<String, String>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toSections(): List<ProjectSection> = sections.map { map ->
        ProjectSection(
            heading = map["heading"].orEmpty(),
            body = map["body"].orEmpty()
        )
    }
}

data class ToolFormState(
    val toolType: ToolType = ToolType.FULL_VIDEO_PACK,
    val topic: String = "",
    val category: String = "Motivational",
    val language: String = "Hinglish",
    val duration: String = "60 seconds",
    val tone: String = "Energetic",
    val format: String = "9:16 Vertical",
    val aspectRatio: String = "9:16",
    val style: String = "Cinematic",
    val sceneCount: String = "5 Scenes",
    val keepCharacterConsistency: Boolean = true,
    val characterDescription: String = "",
    val platform: String = "YouTube Shorts",
    val gameName: String = "Free Fire",
    val vehicleType: String = "Modified Cars",
    val niche: String = "Motivation",
    val reelGoal: String = "Viral Reach",
    val youtubeFormat: String = "YouTube Shorts"
)

data class GeneratedOutput(
    val title: String,
    val summary: String,
    val sections: List<ProjectSection>,
    val toolType: ToolType,
    val category: String,
    val language: String,
    val platform: String,
    val topic: String,
    val modelUsed: String = "gemini-3.8-flash",
    val usedFallbackModel: Boolean = false
)

sealed interface GenerationUiState {
    data object Idle : GenerationUiState
    data class Loading(
        val statusText: String,
        val detailText: String = "Gemini AI is crafting structured, copy-ready cards for your video."
    ) : GenerationUiState
    data class Success(
        val output: GeneratedOutput,
        val savedProjectId: String? = null,
        val isSaving: Boolean = false,
        val isAppendingMore: Boolean = false
    ) : GenerationUiState
    data class Error(
        val title: String = "Generation Interrupted",
        val message: String,
        val technicalDetail: String? = null,
        val canTryFastModel: Boolean = false
    ) : GenerationUiState
}

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

data class TrendingIdea(
    val title: String,
    val subtitle: String,
    val tag: String,
    val toolType: ToolType,
    val prefillTopic: String,
    val prefillCategory: String = "Motivational"
)

val CuratedTrendingIdeas = listOf(
    TrendingIdea(
        title = "Black Thar Monsoon Night Edit",
        subtitle = "Cinematic 9:16 shots + bass drop speed-ramp cues",
        tag = "Car Reels",
        toolType = ToolType.CAR_STUDIO,
        prefillTopic = "Matte Black Modified Mahindra Thar driving through neon rain in Mumbai",
        prefillCategory = "Modified Cars"
    ),
    TrendingIdea(
        title = "Free Fire 1v4 Grandmaster Clutch",
        subtitle = "High-energy Hindi commentary + neon thumbnail prompt",
        tag = "Gaming",
        toolType = ToolType.GAMING_STUDIO,
        prefillTopic = "Last zone 1v4 clutch with Desert Eagle headshots in Free Fire ranked",
        prefillCategory = "Free Fire"
    ),
    TrendingIdea(
        title = "Garib Chaiwale Ka 10 Crore Startup",
        subtitle = "60-sec emotional Hinglish full video pack with scenes",
        tag = "Full Pack",
        toolType = ToolType.FULL_VIDEO_PACK,
        prefillTopic = "Ek chote chaiwale ne kaise 3 saal mein apna national brand khada kiya",
        prefillCategory = "Motivational"
    ),
    TrendingIdea(
        title = "Chhota Sher Aur Jaadui Jungle",
        subtitle = "3D Pixar kids cartoon story + consistent character prompts",
        tag = "Kids 3D",
        toolType = ToolType.VIDEO_PROMPT,
        prefillTopic = "A brave little cartoon lion cub finding a glowing crystal river in a magical forest",
        prefillCategory = "Kids Cartoon"
    ),
    TrendingIdea(
        title = "3 Silent Habits of Toppers",
        subtitle = "Scroll-stopping Instagram Reel hook, script & caption",
        tag = "Reels",
        toolType = ToolType.INSTAGRAM_REELS,
        prefillTopic = "3 silent night habits that boost focus and beat phone addiction",
        prefillCategory = "Viral Reach"
    ),
    TrendingIdea(
        title = "Tiny Cloud-Keeper 3D Short",
        subtitle = "3D stylized character sheet + 5-scene animation & camera prompts",
        tag = "3D Studio",
        toolType = ToolType.AI_3D_VIDEO_STUDIO,
        prefillTopic = "A tiny clumsy apprentice cloud-keeper trying to catch a runaway golden thundercloud above a floating village",
        prefillCategory = "3D Pixar-Inspired Animation"
    )
)
