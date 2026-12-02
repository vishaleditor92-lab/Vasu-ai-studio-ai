package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AdminAccessState
import com.example.data.model.Announcement
import com.example.data.model.AppConfig
import com.example.data.model.CharacterGenerationUiState
import com.example.data.model.DataUiState
import com.example.data.model.GeneratedOutput
import com.example.data.model.GenerationUiState
import com.example.data.model.Saved3DCharacter
import com.example.data.model.SavedProject
import com.example.data.model.Studio3DOptions
import com.example.data.model.Studio3DTab
import com.example.data.model.ToolFormState
import com.example.data.model.ToolType
import com.example.data.model.UserProfile
import com.example.data.model.Video3DFormState
import com.example.data.model.Video3DOutputMode
import com.example.data.repository.AdminRepository
import com.example.data.repository.AiGenerationException
import com.example.data.repository.GeminiStudioRepository
import com.example.data.repository.MODEL_GEMINI_FLASH_LITE
import com.example.data.repository.ProjectRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class StudioViewModel(
    private val projectRepository: ProjectRepository,
    private val geminiRepository: GeminiStudioRepository,
    private val adminRepository: AdminRepository,
    private val currentUserId: String
) : ViewModel() {

    private fun currentAuthUser() = runCatching { Firebase.auth.currentUser }.getOrNull()

    val userProfile: StateFlow<UserProfile> = projectRepository.observeUserProfile(currentUserId)
        .map { profile ->
            val authUser = currentAuthUser()
            profile ?: UserProfile(
                id = currentUserId,
                userId = currentUserId,
                displayName = authUser?.displayName?.takeIf { it.isNotBlank() } ?: "Creator",
                email = authUser?.email,
                photoUrl = authUser?.photoUrl?.toString()
            )
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing user profile", firestoreError ?: error)
            val authUser = currentAuthUser()
            emit(
                UserProfile(
                    id = currentUserId,
                    userId = currentUserId,
                    displayName = authUser?.displayName ?: "Creator",
                    email = authUser?.email,
                    photoUrl = authUser?.photoUrl?.toString()
                )
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = currentAuthUser().let { authUser ->
                UserProfile(
                    id = currentUserId,
                    userId = currentUserId,
                    displayName = authUser?.displayName?.takeIf { it.isNotBlank() } ?: "Creator",
                    email = authUser?.email,
                    photoUrl = authUser?.photoUrl?.toString()
                )
            }
        )

    val projectsState: StateFlow<DataUiState<List<SavedProject>>> =
        projectRepository.observeProjects(currentUserId)
            .map<List<SavedProject>, DataUiState<List<SavedProject>>> { DataUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing saved projects", rootError)
                emit(DataUiState.Error(rootError.localizedMessage ?: "Failed to load saved projects."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = DataUiState.Loading
            )

    val saved3DCharactersState: StateFlow<DataUiState<List<Saved3DCharacter>>> =
        projectRepository.observe3DCharacters(currentUserId)
            .map<List<Saved3DCharacter>, DataUiState<List<Saved3DCharacter>>> { DataUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing saved 3D characters", rootError)
                emit(DataUiState.Error(rootError.localizedMessage ?: "Failed to load saved 3D characters."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = DataUiState.Loading
            )

    private val _formState = MutableStateFlow(ToolFormState())
    val formState: StateFlow<ToolFormState> = _formState.asStateFlow()

    private val _generationState = MutableStateFlow<GenerationUiState>(GenerationUiState.Idle)
    val generationState: StateFlow<GenerationUiState> = _generationState.asStateFlow()

    private val _video3DFormState = MutableStateFlow(Video3DFormState())
    val video3DFormState: StateFlow<Video3DFormState> = _video3DFormState.asStateFlow()

    private val _video3DGenerationState = MutableStateFlow<GenerationUiState>(GenerationUiState.Idle)
    val video3DGenerationState: StateFlow<GenerationUiState> = _video3DGenerationState.asStateFlow()

    private val _characterGenState = MutableStateFlow<CharacterGenerationUiState>(CharacterGenerationUiState.Idle)
    val characterGenState: StateFlow<CharacterGenerationUiState> = _characterGenState.asStateFlow()

    val appConfig: StateFlow<AppConfig> = adminRepository.observeAppConfig()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = AppConfig()
        )

    val activeAnnouncements: StateFlow<List<Announcement>> =
        adminRepository.observeAnnouncements(activeOnly = true)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = emptyList()
            )

    private val _adminAccessState = MutableStateFlow<AdminAccessState>(AdminAccessState.Checking)
    val adminAccessState: StateFlow<AdminAccessState> = _adminAccessState.asStateFlow()

    val isAuthorizedAdmin: StateFlow<Boolean> = _adminAccessState
        .map { it is AdminAccessState.Authorized }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = false
        )

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    private var generationJob: Job? = null
    private var appendJob: Job? = null
    private var video3DJob: Job? = null
    private var character3DJob: Job? = null
    private var adminVerifyJob: Job? = null

    init {
        currentAuthUser()?.let { user ->
            viewModelScope.launch {
                projectRepository.ensureUserProfile(user)
                adminRepository.pingUserActive()
            }
            refreshAdminAccess(force = true)
        }
    }

    fun refreshAdminAccess(force: Boolean = false) {
        if (adminVerifyJob?.isActive == true) return
        if (!force && _adminAccessState.value is AdminAccessState.Authorized) return
        adminVerifyJob = viewModelScope.launch {
            if (_adminAccessState.value !is AdminAccessState.Authorized) {
                _adminAccessState.value = AdminAccessState.Checking
            }
            _adminAccessState.value = adminRepository.verifyAdminAccess()
        }
    }

    private fun checkGenerationEligibility(toolId: String): String? {
        val profile = userProfile.value
        val config = appConfig.value
        if (profile.accountStatus == "restricted") {
            return profile.restrictedReason?.takeIf { it.isNotBlank() }
                ?: "Your account is currently restricted by the studio administrator."
        }
        if (config.maintenanceMode && _adminAccessState.value !is AdminAccessState.Authorized) {
            return config.maintenanceMessage.ifBlank { "Studio is currently in maintenance mode." }
        }
        if (!config.isToolEnabled(toolId)) {
            return "This AI tool is temporarily disabled by the studio administrator."
        }
        if (profile.aiCredits <= 0) {
            return "You have 0 AI credits remaining. Contact your studio admin to add more credits."
        }
        return null
    }

    fun emitToast(message: String) {
        _toastMessages.tryEmit(message)
    }

    fun openTool(
        toolType: ToolType,
        prefillTopic: String = "",
        prefillCategory: String? = null
    ) {
        generationJob?.cancel()
        appendJob?.cancel()
        val defaultLang = userProfile.value.defaultLanguage
        _formState.value = ToolFormState(
            toolType = toolType,
            topic = prefillTopic,
            category = prefillCategory ?: when (toolType) {
                ToolType.STORY -> "Emotional"
                ToolType.FULL_VIDEO_PACK -> "Motivational"
                else -> "Motivational"
            },
            language = defaultLang,
            platform = toolType.defaultPlatform,
            gameName = if (toolType == ToolType.GAMING_STUDIO && prefillCategory != null) prefillCategory else "Free Fire",
            vehicleType = if (toolType == ToolType.CAR_STUDIO && prefillCategory != null) prefillCategory else "Modified Cars",
            reelGoal = if (toolType == ToolType.INSTAGRAM_REELS && prefillCategory != null) prefillCategory else "Viral Reach"
        )
        _generationState.value = GenerationUiState.Idle
    }

    fun updateForm(transform: (ToolFormState) -> ToolFormState) {
        _formState.update(transform)
    }

    fun generateContent(overrideModel: String? = null) {
        // Strict duplicate-request guard: ignore repeated taps while a request is already in flight.
        if (generationJob?.isActive == true || _generationState.value is GenerationUiState.Loading) {
            return
        }

        val currentForm = _formState.value
        val blockReason = checkGenerationEligibility(currentForm.toolType.id)
        if (blockReason != null) {
            emitToast(blockReason)
            _generationState.value = GenerationUiState.Error(
                title = "Generation Unavailable",
                message = blockReason,
                canTryFastModel = false
            )
            return
        }
        if (currentForm.toolType != ToolType.VIRAL_IDEAS && currentForm.topic.isBlank()) {
            emitToast("Enter a topic or idea first to generate content.")
            return
        }

        val profile = userProfile.value
        val config = appConfig.value
        val activeModel = config.resolveAllowedModel(overrideModel ?: profile.aiModel)
        val initialStatus = when (currentForm.toolType) {
            ToolType.FULL_VIDEO_PACK -> "Building your 13-part Full Video Pack with Gemini..."
            ToolType.VIDEO_PROMPT -> "Directing cinematic Google Flow scene prompts..."
            ToolType.VIRAL_IDEAS -> "Brainstorming 20 fresh viral concepts..."
            ToolType.YOUTUBE_SEO -> "Crafting 10 high-CTR titles & SEO keywords..."
            else -> "Generating original ${currentForm.language} creator content..."
        }
        val initialDetail = if (activeModel == com.example.data.repository.MODEL_GEMINI_FLASH_LITE) {
            "Using Gemini 3.5 Flash-Lite for fast, reliable generation."
        } else {
            "Gemini AI is crafting structured, copy-ready cards for your video."
        }

        // Transition immediately to Loading synchronously before coroutine starts so double-taps are blocked.
        _generationState.value = GenerationUiState.Loading(
            statusText = initialStatus,
            detailText = initialDetail
        )

        generationJob = viewModelScope.launch {
            val result = geminiRepository.generateForTool(
                form = currentForm,
                modelName = activeModel,
                creativityLevel = profile.creativityLevel,
                onStatusUpdate = { status, detail ->
                    _generationState.value = GenerationUiState.Loading(
                        statusText = status,
                        detailText = detail
                    )
                }
            )
            result.fold(
                onSuccess = { output ->
                    _generationState.value = GenerationUiState.Success(output = output)
                    viewModelScope.launch {
                        adminRepository.recordGenerationTelemetry(
                            toolId = currentForm.toolType.id,
                            is3D = false,
                            failed = false
                        )
                        adminRepository.recordUserGenerationAndSpendCredit(
                            currentCredits = profile.aiCredits,
                            currentTotalGenerations = profile.totalGenerations
                        )
                    }
                    if (output.usedFallbackModel) {
                        val fallbackLabel = if (output.modelUsed == com.example.data.repository.MODEL_GEMINI_FLASH_LITE) {
                            "Gemini 3.5 Flash-Lite"
                        } else {
                            "Gemini 3.8 Flash"
                        }
                        emitToast("Primary model was busy — generated with $fallbackLabel")
                    }
                },
                onFailure = { error ->
                    viewModelScope.launch {
                        adminRepository.recordGenerationTelemetry(
                            toolId = currentForm.toolType.id,
                            is3D = false,
                            failed = true
                        )
                    }
                    // User's entered topic and settings in _formState remain untouched.
                    val aiError = error as? com.example.data.repository.AiGenerationException
                    _generationState.value = GenerationUiState.Error(
                        title = aiError?.userTitle ?: "Generation Interrupted",
                        message = aiError?.userMessage
                            ?: error.localizedMessage
                            ?: "Failed to generate content. Check your connection and retry.",
                        technicalDetail = aiError?.technicalDetail,
                        canTryFastModel = config.allowFastModelFallback &&
                            (aiError?.canTryFastModel ?: (activeModel != com.example.data.repository.MODEL_GEMINI_FLASH_LITE))
                    )
                }
            )
        }
    }

    fun retryWithFastModel() {
        generateContent(overrideModel = com.example.data.repository.MODEL_GEMINI_FLASH_LITE)
    }

    fun generateMoreViralIdeas() {
        if (appendJob?.isActive == true || generationJob?.isActive == true) return
        val currentState = _generationState.value as? GenerationUiState.Success ?: return
        if (currentState.isAppendingMore) return
        val currentForm = _formState.value
        if (currentForm.toolType != ToolType.VIRAL_IDEAS) return

        _generationState.value = currentState.copy(isAppendingMore = true)
        appendJob = viewModelScope.launch {
            val existingTitles = currentState.output.sections
                .flatMap { it.body.lines() }
                .filter { it.trim().matches(Regex("^\\d+\\..*")) }
                .take(40)

            val profile = userProfile.value
            val result = geminiRepository.generateForTool(
                form = currentForm,
                modelName = profile.aiModel,
                creativityLevel = profile.creativityLevel,
                existingIdeaTitles = existingTitles
            )
            result.fold(
                onSuccess = { moreOutput ->
                    val latest = (_generationState.value as? GenerationUiState.Success) ?: currentState
                    val batchNumber = (latest.output.sections.size / 4) + 1
                    val relabeled = moreOutput.sections.map { sec ->
                        sec.copy(heading = "Batch $batchNumber • ${sec.heading}")
                    }
                    val merged = latest.output.copy(
                        sections = (latest.output.sections + relabeled).take(28)
                    )
                    _generationState.value = latest.copy(
                        output = merged,
                        savedProjectId = null,
                        isAppendingMore = false
                    )
                    emitToast("20 more viral ideas added!")
                },
                onFailure = { error ->
                    val latest = (_generationState.value as? GenerationUiState.Success) ?: currentState
                    _generationState.value = latest.copy(isAppendingMore = false)
                    val aiError = error as? com.example.data.repository.AiGenerationException
                    emitToast(aiError?.userMessage ?: error.localizedMessage ?: "Could not load more ideas. Try again.")
                }
            )
        }
    }

    fun saveCurrentGeneration() {
        val currentState = _generationState.value as? GenerationUiState.Success ?: return
        if (currentState.isSaving) return

        viewModelScope.launch {
            _generationState.value = currentState.copy(isSaving = true)
            val result = projectRepository.saveProject(currentState.output)
            result.fold(
                onSuccess = { projectId ->
                    _generationState.value = currentState.copy(
                        savedProjectId = projectId,
                        isSaving = false
                    )
                    emitToast("Saved to Projects")
                },
                onFailure = { error ->
                    _generationState.value = currentState.copy(isSaving = false)
                    emitToast(error.localizedMessage ?: "Failed to save project.")
                }
            )
        }
    }

    fun deleteProject(projectId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            val result = projectRepository.deleteProject(projectId)
            result.fold(
                onSuccess = {
                    emitToast("Project deleted")
                    onDeleted()
                },
                onFailure = { error ->
                    emitToast(error.localizedMessage ?: "Failed to delete project.")
                }
            )
        }
    }

    fun renameProject(projectId: String, newTitle: String) {
        viewModelScope.launch {
            val result = projectRepository.renameProject(projectId, newTitle)
            result.fold(
                onSuccess = { emitToast("Project renamed") },
                onFailure = { error -> emitToast(error.localizedMessage ?: "Rename failed.") }
            )
        }
    }

    fun updateStudioSettings(
        displayName: String = userProfile.value.displayName,
        defaultLanguage: String = userProfile.value.defaultLanguage,
        themeMode: String = userProfile.value.themeMode,
        aiModel: String = userProfile.value.aiModel,
        creativityLevel: String = userProfile.value.creativityLevel
    ) {
        viewModelScope.launch {
            val result = projectRepository.updateSettings(
                displayName = displayName,
                defaultLanguage = defaultLanguage,
                themeMode = themeMode,
                aiModel = aiModel,
                creativityLevel = creativityLevel
            )
            result.fold(
                onSuccess = { emitToast("Studio settings updated") },
                onFailure = { error -> emitToast(error.localizedMessage ?: "Could not update settings.") }
            )
        }
    }

    fun findProjectById(projectId: String): SavedProject? {
        val state = projectsState.value
        return if (state is DataUiState.Success) {
            state.data.firstOrNull { it.id == projectId }
        } else {
            null
        }
    }

    // --- AI 3D VIDEO STUDIO ACTIONS ---

    fun open3DStudio(prefillTopic: String = "", prefillStyle: String? = null) {
        val defaultLang = userProfile.value.defaultLanguage
        _video3DFormState.update { current ->
            current.copy(
                activeTab = if (prefillTopic.isNotBlank()) Studio3DTab.TEXT_TO_3D else current.activeTab,
                topic = if (prefillTopic.isNotBlank()) prefillTopic else current.topic,
                styleMode = if (!prefillStyle.isNullOrBlank() && prefillStyle in Studio3DOptions.videoModes) {
                    prefillStyle
                } else {
                    current.styleMode
                },
                language = defaultLang
            )
        }
    }

    fun update3DForm(transform: (Video3DFormState) -> Video3DFormState) {
        _video3DFormState.update(transform)
    }

    fun selectSavedCharacterForScene(character: Saved3DCharacter, switchToTextTab: Boolean = false) {
        _video3DFormState.update { current ->
            current.copy(
                activeTab = if (switchToTextTab) Studio3DTab.TEXT_TO_3D else current.activeTab,
                selectedCharacterId = character.id,
                selectedCharacterName = character.name,
                characterDescription = "${character.name}: ${character.consistencyPrompt}",
                styleMode = if (character.styleMode in Studio3DOptions.videoModes) character.styleMode else current.styleMode
            )
        }
        emitToast("Loaded '${character.name}' into 3D scene inputs")
    }

    fun clearSelectedCharacter() {
        _video3DFormState.update {
            it.copy(
                selectedCharacterId = null,
                selectedCharacterName = null
            )
        }
    }

    fun generate3DTextToVideo(overrideModel: String? = null) {
        if (video3DJob?.isActive == true || _video3DGenerationState.value is GenerationUiState.Loading) {
            return
        }
        val blockReason = checkGenerationEligibility(ToolType.AI_3D_VIDEO_STUDIO.id)
        if (blockReason != null) {
            emitToast(blockReason)
            _video3DGenerationState.value = GenerationUiState.Error(
                title = "3D Studio Unavailable",
                message = blockReason,
                canTryFastModel = false
            )
            return
        }
        val currentForm = _video3DFormState.value
        if (currentForm.topic.isBlank() && currentForm.sceneDescription.isBlank()) {
            emitToast("Enter a 3D video topic or scene description first.")
            return
        }

        val profile = userProfile.value
        val config = appConfig.value
        val activeModel = config.resolveAllowedModel(overrideModel ?: profile.aiModel)
        val initialStatus = when (currentForm.outputMode) {
            Video3DOutputMode.SCENE_PLAN -> "Directing your ${currentForm.sceneCount} 3D animation plan..."
            Video3DOutputMode.VIDEO_PROMPT -> "Engineering master ${currentForm.styleMode} video prompts..."
            Video3DOutputMode.FULL_3D_PACK -> "Building full 3D scene plan & video prompt suite..."
        }
        val initialDetail = if (activeModel == MODEL_GEMINI_FLASH_LITE) {
            "Using Gemini 3.5 Flash-Lite for rapid 3D prompt generation."
        } else {
            "Crafting camera choreography, lighting, consistency anchors & English 3D prompts."
        }

        _video3DGenerationState.value = GenerationUiState.Loading(
            statusText = initialStatus,
            detailText = initialDetail
        )

        video3DJob = viewModelScope.launch {
            val trackedJobId = adminRepository.createVideo3DJob(
                workflowType = "text_to_3d",
                styleMode = currentForm.styleMode,
                aspectRatio = currentForm.aspectRatio,
                duration = currentForm.duration,
                modelUsed = activeModel,
                providerConnected = config.video3DProviderConnected
            )
            val result = geminiRepository.generate3DTextVideoWorkflow(
                form = currentForm,
                modelName = activeModel,
                creativityLevel = profile.creativityLevel,
                onStatusUpdate = { status, detail ->
                    _video3DGenerationState.value = GenerationUiState.Loading(status, detail)
                }
            )
            result.fold(
                onSuccess = { output ->
                    _video3DGenerationState.value = GenerationUiState.Success(output = output)
                    viewModelScope.launch {
                        adminRepository.finishVideo3DJob(trackedJobId, true, output.modelUsed)
                        adminRepository.recordGenerationTelemetry(ToolType.AI_3D_VIDEO_STUDIO.id, is3D = true, failed = false)
                        adminRepository.recordUserGenerationAndSpendCredit(profile.aiCredits, profile.totalGenerations)
                    }
                    if (output.usedFallbackModel) {
                        val fallbackLabel = if (output.modelUsed == MODEL_GEMINI_FLASH_LITE) {
                            "Gemini 3.5 Flash-Lite"
                        } else {
                            "Gemini 3.8 Flash"
                        }
                        emitToast("Primary model was busy — generated with $fallbackLabel")
                    }
                },
                onFailure = { error ->
                    val aiError = error as? AiGenerationException
                    val message = aiError?.userMessage
                        ?: error.localizedMessage
                        ?: "Could not generate 3D prompts. Your inputs are safe — please retry."
                    viewModelScope.launch {
                        adminRepository.finishVideo3DJob(trackedJobId, false, activeModel, message)
                        adminRepository.recordGenerationTelemetry(ToolType.AI_3D_VIDEO_STUDIO.id, is3D = true, failed = true)
                    }
                    _video3DGenerationState.value = GenerationUiState.Error(
                        title = aiError?.userTitle ?: "3D Generation Interrupted",
                        message = message,
                        technicalDetail = aiError?.technicalDetail,
                        canTryFastModel = config.allowFastModelFallback &&
                            (aiError?.canTryFastModel ?: (activeModel != MODEL_GEMINI_FLASH_LITE))
                    )
                }
            )
        }
    }

    fun generate3DImageToVideo(bitmap: Bitmap?, overrideModel: String? = null) {
        if (video3DJob?.isActive == true || _video3DGenerationState.value is GenerationUiState.Loading) {
            return
        }
        val blockReason = checkGenerationEligibility(ToolType.AI_3D_VIDEO_STUDIO.id)
        if (blockReason != null) {
            emitToast(blockReason)
            _video3DGenerationState.value = GenerationUiState.Error(
                title = "3D Studio Unavailable",
                message = blockReason,
                canTryFastModel = false
            )
            return
        }
        if (bitmap == null) {
            emitToast("Select a reference image first using the photo picker.")
            return
        }
        val currentForm = _video3DFormState.value
        val profile = userProfile.value
        val config = appConfig.value
        val activeModel = config.resolveAllowedModel(overrideModel ?: profile.aiModel)

        _video3DGenerationState.value = GenerationUiState.Loading(
            statusText = "Analyzing reference image & choreographing 3D motion...",
            detailText = "Gemini Vision is locking subject details, depth planes, camera path & lighting."
        )

        video3DJob = viewModelScope.launch {
            val trackedJobId = adminRepository.createVideo3DJob(
                workflowType = "image_to_3d",
                styleMode = currentForm.styleMode,
                aspectRatio = currentForm.aspectRatio,
                duration = currentForm.duration,
                modelUsed = activeModel,
                providerConnected = config.video3DProviderConnected
            )
            val result = geminiRepository.generate3DImageToVideoWorkflow(
                form = currentForm,
                referenceBitmap = bitmap,
                modelName = activeModel,
                creativityLevel = profile.creativityLevel,
                onStatusUpdate = { status, detail ->
                    _video3DGenerationState.value = GenerationUiState.Loading(status, detail)
                }
            )
            result.fold(
                onSuccess = { output ->
                    _video3DGenerationState.value = GenerationUiState.Success(output = output)
                    viewModelScope.launch {
                        adminRepository.finishVideo3DJob(trackedJobId, true, output.modelUsed)
                        adminRepository.recordGenerationTelemetry(ToolType.AI_3D_VIDEO_STUDIO.id, is3D = true, failed = false)
                        adminRepository.recordUserGenerationAndSpendCredit(profile.aiCredits, profile.totalGenerations)
                    }
                    if (output.usedFallbackModel) {
                        val fallbackLabel = if (output.modelUsed == MODEL_GEMINI_FLASH_LITE) {
                            "Gemini 3.5 Flash-Lite"
                        } else {
                            "Gemini 3.8 Flash"
                        }
                        emitToast("Primary model was busy — generated with $fallbackLabel")
                    }
                },
                onFailure = { error ->
                    val aiError = error as? AiGenerationException
                    val message = aiError?.userMessage
                        ?: error.localizedMessage
                        ?: "Could not analyze image and generate 3D prompt. Your image & settings are preserved."
                    viewModelScope.launch {
                        adminRepository.finishVideo3DJob(trackedJobId, false, activeModel, message)
                        adminRepository.recordGenerationTelemetry(ToolType.AI_3D_VIDEO_STUDIO.id, is3D = true, failed = true)
                    }
                    _video3DGenerationState.value = GenerationUiState.Error(
                        title = aiError?.userTitle ?: "Image-to-3D Interrupted",
                        message = message,
                        technicalDetail = aiError?.technicalDetail,
                        canTryFastModel = config.allowFastModelFallback &&
                            (aiError?.canTryFastModel ?: (activeModel != MODEL_GEMINI_FLASH_LITE))
                    )
                }
            )
        }
    }

    fun generate3DCharacter(overrideModel: String? = null) {
        if (character3DJob?.isActive == true || _characterGenState.value is CharacterGenerationUiState.Loading) {
            return
        }
        val blockReason = checkGenerationEligibility(ToolType.AI_3D_VIDEO_STUDIO.id)
        if (blockReason != null) {
            emitToast(blockReason)
            _characterGenState.value = CharacterGenerationUiState.Error(
                title = "3D Studio Unavailable",
                message = blockReason,
                canTryFastModel = false
            )
            return
        }
        val currentForm = _video3DFormState.value
        if (currentForm.characterConceptInput.isBlank()) {
            emitToast("Describe a character concept first (e.g., fearless rooftop courier robot).")
            return
        }

        val profile = userProfile.value
        val config = appConfig.value
        val activeModel = config.resolveAllowedModel(overrideModel ?: profile.aiModel)

        _characterGenState.value = CharacterGenerationUiState.Loading(
            statusText = "Sculpting your ${currentForm.styleMode} character sheet...",
            detailText = "Generating appearance, outfit, voice, consistency lock & portrait prompt."
        )

        character3DJob = viewModelScope.launch {
            val trackedJobId = adminRepository.createVideo3DJob(
                workflowType = "character_sheet",
                styleMode = currentForm.styleMode,
                aspectRatio = currentForm.aspectRatio,
                duration = currentForm.duration,
                modelUsed = activeModel,
                providerConnected = config.video3DProviderConnected
            )
            val result = geminiRepository.generate3DCharacter(
                conceptInput = currentForm.characterConceptInput,
                roleInput = currentForm.characterRoleInput,
                styleMode = currentForm.styleMode,
                language = currentForm.language,
                modelName = activeModel,
                creativityLevel = profile.creativityLevel,
                onStatusUpdate = { status, detail ->
                    _characterGenState.value = CharacterGenerationUiState.Loading(status, detail)
                }
            )
            result.fold(
                onSuccess = { character ->
                    _characterGenState.value = CharacterGenerationUiState.Success(character = character)
                    viewModelScope.launch {
                        adminRepository.finishVideo3DJob(trackedJobId, true, character.modelUsed)
                        adminRepository.recordGenerationTelemetry(ToolType.AI_3D_VIDEO_STUDIO.id, is3D = true, failed = false)
                        adminRepository.recordUserGenerationAndSpendCredit(profile.aiCredits, profile.totalGenerations)
                    }
                    if (character.usedFallbackModel) {
                        emitToast("Primary model was busy — designed with Gemini 3.5 Flash-Lite")
                    }
                },
                onFailure = { error ->
                    val aiError = error as? AiGenerationException
                    val message = aiError?.userMessage
                        ?: error.localizedMessage
                        ?: "Failed to generate 3D character. Your concept is still here — tap Retry."
                    viewModelScope.launch {
                        adminRepository.finishVideo3DJob(trackedJobId, false, activeModel, message)
                        adminRepository.recordGenerationTelemetry(ToolType.AI_3D_VIDEO_STUDIO.id, is3D = true, failed = true)
                    }
                    _characterGenState.value = CharacterGenerationUiState.Error(
                        title = aiError?.userTitle ?: "Character Generation Interrupted",
                        message = message,
                        technicalDetail = aiError?.technicalDetail,
                        canTryFastModel = config.allowFastModelFallback &&
                            (aiError?.canTryFastModel ?: (activeModel != MODEL_GEMINI_FLASH_LITE))
                    )
                }
            )
        }
    }

    fun saveGenerated3DCharacter() {
        val currentState = _characterGenState.value as? CharacterGenerationUiState.Success ?: return
        if (currentState.isSaving || currentState.savedCharacterId != null) return

        viewModelScope.launch {
            _characterGenState.value = currentState.copy(isSaving = true)
            val result = projectRepository.save3DCharacter(currentState.character)
            result.fold(
                onSuccess = { charId ->
                    _characterGenState.value = currentState.copy(
                        savedCharacterId = charId,
                        isSaving = false
                    )
                    emitToast("Character '${currentState.character.name}' saved for reuse")
                },
                onFailure = { error ->
                    _characterGenState.value = currentState.copy(isSaving = false)
                    emitToast(error.localizedMessage ?: "Could not save 3D character.")
                }
            )
        }
    }

    fun deleteSaved3DCharacter(characterId: String) {
        viewModelScope.launch {
            val result = projectRepository.delete3DCharacter(characterId)
            result.fold(
                onSuccess = {
                    if (_video3DFormState.value.selectedCharacterId == characterId) {
                        clearSelectedCharacter()
                    }
                    emitToast("Saved character deleted")
                },
                onFailure = { error ->
                    emitToast(error.localizedMessage ?: "Failed to delete character.")
                }
            )
        }
    }

    fun saveCurrent3DProject() {
        val currentState = _video3DGenerationState.value as? GenerationUiState.Success ?: return
        if (currentState.isSaving || currentState.savedProjectId != null) return

        viewModelScope.launch {
            _video3DGenerationState.value = currentState.copy(isSaving = true)
            val result = projectRepository.saveProject(currentState.output)
            result.fold(
                onSuccess = { projectId ->
                    _video3DGenerationState.value = currentState.copy(
                        savedProjectId = projectId,
                        isSaving = false
                    )
                    emitToast("3D Video Studio project saved")
                },
                onFailure = { error ->
                    _video3DGenerationState.value = currentState.copy(isSaving = false)
                    emitToast(error.localizedMessage ?: "Failed to save 3D project.")
                }
            )
        }
    }

    fun formatExportable3DScenePlan(output: GeneratedOutput): String = buildString {
        appendLine("AI 3D VIDEO STUDIO — PRODUCTION SCENE PLAN")
        appendLine("Title: ${output.title}")
        appendLine("Style: ${output.category} | Format: ${output.platform} | Language: ${output.language}")
        appendLine("Summary: ${output.summary}")
        appendLine("Status: Prompt & Scene Plan (Connect a compatible external video API to render MP4)")
        appendLine("=".repeat(48))
        appendLine()
        output.sections.forEachIndexed { idx, section ->
            appendLine("${idx + 1}. ${section.heading}")
            appendLine("-".repeat(36))
            appendLine(section.body)
            appendLine()
        }
    }.trim()

    private companion object {
        const val TAG = "StudioViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
