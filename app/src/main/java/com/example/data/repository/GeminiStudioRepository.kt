package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.Generated3DCharacter
import com.example.data.model.GeneratedOutput
import com.example.data.model.ProjectSection
import com.example.data.model.ToolFormState
import com.example.data.model.ToolType
import com.example.data.model.Video3DFormState
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.random.Random

private const val TAG = "GeminiStudioRepo"
private const val INFERENCE_TIMEOUT_MS = 60_000L
private const val MAX_ATTEMPTS_PER_MODEL = 3
private const val BASE_RETRY_DELAY_MS = 1_500L

const val MODEL_GEMINI_FLASH = "gemini-3.8-flash"
const val MODEL_GEMINI_FLASH_LITE = "gemini-3.5-flash-lite"

class AiGenerationException(
    val userTitle: String,
    val userMessage: String,
    val technicalDetail: String? = null,
    val isRetryable: Boolean = true,
    val canTryFastModel: Boolean = false,
    cause: Throwable? = null
) : Exception(userMessage, cause)

class GeminiStudioRepository {

    private val studioResponseSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy, concise project title under 100 characters"),
            "summary" to Schema.string(description = "One or two sentence preview summary under 220 characters"),
            "sections" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "heading" to Schema.string(description = "Clear card section heading"),
                        "body" to Schema.string(description = "Complete, ready-to-use creative content for this section")
                    )
                ),
                description = "Ordered list of structured content cards"
            )
        )
    )

    private val characterResponseSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Original memorable 3D character name"),
            "appearance" to Schema.string(description = "Detailed 3D physical appearance and facial features"),
            "clothing" to Schema.string(description = "Complete outfit, materials, colors, and accessories"),
            "personality" to Schema.string(description = "Personality traits, mannerisms, and emotional style"),
            "voiceDescription" to Schema.string(description = "Voice timbre, cadence, energy, and delivery cues"),
            "consistencyPrompt" to Schema.string(description = "Reusable English character consistency anchor prompt"),
            "imagePrompt" to Schema.string(description = "Detailed English 3D character sheet / portrait image prompt")
        )
    )

    // Thread-safe lazy cache per (schemaKey, modelName, creativityLevel) so Firebase.ai is never evaluated eagerly at construction time.
    private val modelCache = ConcurrentHashMap<String, GenerativeModel>()

    private fun resolvePrimaryModel(requestedModel: String): String {
        return when (requestedModel) {
            MODEL_GEMINI_FLASH, MODEL_GEMINI_FLASH_LITE -> requestedModel
            else -> MODEL_GEMINI_FLASH
        }
    }

    private fun buildModelFallbackOrder(primaryModel: String): List<String> {
        return if (primaryModel == MODEL_GEMINI_FLASH) {
            listOf(MODEL_GEMINI_FLASH, MODEL_GEMINI_FLASH_LITE)
        } else {
            listOf(MODEL_GEMINI_FLASH_LITE, MODEL_GEMINI_FLASH)
        }
    }

    private fun friendlyModelLabel(modelName: String): String = when (modelName) {
        MODEL_GEMINI_FLASH_LITE -> "Gemini 3.5 Flash-Lite"
        else -> "Gemini 3.8 Flash"
    }

    private fun getModel(
        modelName: String,
        creativityLevel: String,
        schemaKey: String = "studio",
        schema: Schema = studioResponseSchema
    ): GenerativeModel {
        val safeModel = resolvePrimaryModel(modelName)
        val temp = when (creativityLevel) {
            "creative" -> 1.0f
            "focused" -> 0.45f
            else -> 0.8f
        }
        val key = "$schemaKey-$safeModel-$creativityLevel"
        return modelCache.computeIfAbsent(key) {
            Firebase.ai.generativeModel(
                modelName = safeModel,
                generationConfig = generationConfig {
                    temperature = temp
                    responseMimeType = "application/json"
                    responseSchema = schema
                }
            )
        }
    }

    suspend fun generateForTool(
        form: ToolFormState,
        modelName: String,
        creativityLevel: String,
        existingIdeaTitles: List<String> = emptyList(),
        onStatusUpdate: (status: String, detail: String) -> Unit = { _, _ -> }
    ): Result<GeneratedOutput> {
        val prompt = buildPrompt(form, existingIdeaTitles)
        return executeReliableJsonRequest(
            requestLabel = form.toolType.id,
            modelName = modelName,
            creativityLevel = creativityLevel,
            schemaKey = "studio",
            schema = studioResponseSchema,
            requestContent = content { text(prompt) },
            onStatusUpdate = onStatusUpdate
        ) { rawJson, modelUsed, usedFallback ->
            parseStructuredOutput(
                rawJson = rawJson,
                form = form,
                modelUsed = modelUsed,
                usedFallbackModel = usedFallback
            )
        }
    }

    suspend fun generate3DTextVideoWorkflow(
        form: Video3DFormState,
        modelName: String,
        creativityLevel: String,
        onStatusUpdate: (status: String, detail: String) -> Unit = { _, _ -> }
    ): Result<GeneratedOutput> {
        val prompt = Video3DPromptBuilder.buildTextTo3DPrompt(form)
        return executeReliableJsonRequest(
            requestLabel = "ai_3d_text_${form.outputMode.name.lowercase()}",
            modelName = modelName,
            creativityLevel = creativityLevel,
            schemaKey = "studio",
            schema = studioResponseSchema,
            requestContent = content { text(prompt) },
            onStatusUpdate = onStatusUpdate
        ) { rawJson, modelUsed, usedFallback ->
            parse3DStructuredOutput(
                rawJson = rawJson,
                form = form,
                platformTag = "3D ${form.aspectRatio} • ${form.outputMode.label}",
                topicFallback = form.topic.ifBlank { form.styleMode },
                modelUsed = modelUsed,
                usedFallbackModel = usedFallback
            )
        }
    }

    suspend fun generate3DImageToVideoWorkflow(
        form: Video3DFormState,
        referenceBitmap: Bitmap,
        modelName: String,
        creativityLevel: String,
        onStatusUpdate: (status: String, detail: String) -> Unit = { _, _ -> }
    ): Result<GeneratedOutput> {
        val scaledBitmap = scaleBitmapForAi(referenceBitmap)
        val prompt = Video3DPromptBuilder.buildImageTo3DVideoPrompt(form)
        val multimodalContent = content {
            image(scaledBitmap)
            text(prompt)
        }
        return executeReliableJsonRequest(
            requestLabel = "ai_3d_image_to_video",
            modelName = modelName,
            creativityLevel = creativityLevel,
            schemaKey = "studio",
            schema = studioResponseSchema,
            requestContent = multimodalContent,
            onStatusUpdate = onStatusUpdate
        ) { rawJson, modelUsed, usedFallback ->
            parse3DStructuredOutput(
                rawJson = rawJson,
                form = form,
                platformTag = "Image-to-3D ${form.aspectRatio}",
                topicFallback = form.imageMotionInstructions.ifBlank { form.topic.ifBlank { "Image to 3D Video" } },
                modelUsed = modelUsed,
                usedFallbackModel = usedFallback
            )
        }
    }

    suspend fun generate3DCharacter(
        conceptInput: String,
        roleInput: String,
        styleMode: String,
        language: String,
        modelName: String,
        creativityLevel: String,
        onStatusUpdate: (status: String, detail: String) -> Unit = { _, _ -> }
    ): Result<Generated3DCharacter> {
        val prompt = Video3DPromptBuilder.buildCharacterSheetPrompt(
            conceptInput = conceptInput,
            roleInput = roleInput,
            styleMode = styleMode,
            language = language
        )
        return executeReliableJsonRequest(
            requestLabel = "ai_3d_character",
            modelName = modelName,
            creativityLevel = creativityLevel,
            schemaKey = "character_3d",
            schema = characterResponseSchema,
            requestContent = content { text(prompt) },
            onStatusUpdate = onStatusUpdate
        ) { rawJson, modelUsed, usedFallback ->
            val json = JSONObject(rawJson)
            val name = json.optString("name", "").trim().ifBlank { "Original 3D Hero" }
            val appearance = json.optString("appearance", "").trim()
            val clothing = json.optString("clothing", "").trim()
            val personality = json.optString("personality", "").trim()
            val voiceDescription = json.optString("voiceDescription", "").trim()
            val consistencyPrompt = json.optString("consistencyPrompt", "").trim()
            val imagePrompt = json.optString("imagePrompt", "").trim()

            if (appearance.isBlank() && consistencyPrompt.isBlank()) {
                throw IllegalStateException("AI returned an incomplete character sheet. Please regenerate.")
            }

            Generated3DCharacter(
                name = name.take(100),
                appearance = appearance.ifBlank { "Expressive stylized 3D character" }.take(1200),
                clothing = clothing.ifBlank { "Signature 3D animated outfit" }.take(1000),
                personality = personality.ifBlank { "Charismatic and expressive" }.take(1000),
                voiceDescription = voiceDescription.ifBlank { "Clear cinematic voice" }.take(800),
                consistencyPrompt = consistencyPrompt.ifBlank { appearance }.take(2000),
                imagePrompt = imagePrompt.ifBlank { consistencyPrompt }.take(2000),
                styleMode = styleMode.take(80),
                modelUsed = modelUsed,
                usedFallbackModel = usedFallback
            )
        }
    }

    private fun scaleBitmapForAi(source: Bitmap, maxEdgePx: Int = 1024): Bitmap {
        val width = source.width
        val height = source.height
        val longest = maxOf(width, height)
        if (longest <= maxEdgePx || width <= 0 || height <= 0) return source
        val scale = maxEdgePx.toFloat() / longest.toFloat()
        val targetW = (width * scale).toInt().coerceAtLeast(1)
        val targetH = (height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private suspend fun <T> executeReliableJsonRequest(
        requestLabel: String,
        modelName: String,
        creativityLevel: String,
        schemaKey: String,
        schema: Schema,
        requestContent: Content,
        onStatusUpdate: (status: String, detail: String) -> Unit,
        parser: (rawJson: String, modelUsed: String, usedFallback: Boolean) -> T
    ): Result<T> {
        val primaryModel = resolvePrimaryModel(modelName)
        val candidates = buildModelFallbackOrder(primaryModel)

        var lastError: Throwable? = null

        for ((candidateIndex, candidateModel) in candidates.withIndex()) {
            val isFallback = candidateIndex > 0
            val modelLabel = friendlyModelLabel(candidateModel)

            if (isFallback) {
                onStatusUpdate(
                    "Primary model is busy — switching to $modelLabel...",
                    "Using compatible high-capacity Gemini model automatically."
                )
            }

            val model = getModel(candidateModel, creativityLevel, schemaKey, schema)
            var shouldTryNextModel = false

            for (attempt in 1..MAX_ATTEMPTS_PER_MODEL) {
                try {
                    if (attempt > 1) {
                        onStatusUpdate(
                            "Retrying with $modelLabel (Attempt $attempt/$MAX_ATTEMPTS_PER_MODEL)...",
                            "Recovering from temporary server load while preserving your prompt."
                        )
                    }

                    val response = withTimeout(INFERENCE_TIMEOUT_MS) {
                        model.generateContent(requestContent)
                    }

                    val rawJson = response.text?.trim()
                    if (rawJson.isNullOrBlank()) {
                        throw IllegalStateException("Gemini returned an empty response.")
                    }

                    val parsed = parser(rawJson, candidateModel, isFallback)
                    return Result.success(parsed)
                } catch (e: TimeoutCancellationException) {
                    lastError = e
                    Log.w(TAG, "Timeout on $candidateModel attempt $attempt/$MAX_ATTEMPTS_PER_MODEL for $requestLabel", e)
                    if (attempt < MAX_ATTEMPTS_PER_MODEL) {
                        val backoffMs = computeBackoffDelayMs(attempt)
                        onStatusUpdate(
                            "Server response timed out — retrying in ${backoffMs / 1000}s...",
                            "Attempt ${attempt + 1} of $MAX_ATTEMPTS_PER_MODEL on $modelLabel."
                        )
                        delay(backoffMs)
                    } else {
                        shouldTryNextModel = true
                    }
                } catch (e: CancellationException) {
                    // Always rethrow cooperative coroutine cancellation
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    val classification = classifyError(e)
                    Log.e(
                        TAG,
                        "Generation error on $candidateModel attempt $attempt/$MAX_ATTEMPTS_PER_MODEL " +
                            "(kind=${classification.kind}, retryable=${classification.isRetryable}): ${e.message}",
                        e
                    )

                    if (classification.kind == ErrorKind.MODEL_UNAVAILABLE) {
                        shouldTryNextModel = true
                        break
                    }

                    if (!classification.isRetryable) {
                        return Result.failure(toUserException(e, primaryModel))
                    }

                    if (attempt < MAX_ATTEMPTS_PER_MODEL) {
                        val backoffMs = computeBackoffDelayMs(attempt)
                        val waitSeconds = ((backoffMs + 500L) / 1000L).coerceAtLeast(1L)
                        val retryReason = when (classification.kind) {
                            ErrorKind.HIGH_DEMAND -> "High server demand on $modelLabel"
                            ErrorKind.RATE_LIMITED -> "Temporary rate limit reached"
                            ErrorKind.NETWORK -> "Temporary connection hiccup"
                            else -> "Temporary server error"
                        }
                        onStatusUpdate(
                            "$retryReason — retrying in ${waitSeconds}s...",
                            "Automatic retry ${attempt + 1} of $MAX_ATTEMPTS_PER_MODEL. Your inputs & settings are safe."
                        )
                        delay(backoffMs)
                    } else {
                        shouldTryNextModel = classification.shouldFallbackModel
                    }
                }
            }

            if (!shouldTryNextModel) {
                break
            }
        }

        val finalThrowable = lastError ?: IllegalStateException("AI generation failed unexpectedly.")
        return Result.failure(toUserException(finalThrowable, primaryModel))
    }

    private fun parse3DStructuredOutput(
        rawJson: String,
        form: Video3DFormState,
        platformTag: String,
        topicFallback: String,
        modelUsed: String,
        usedFallbackModel: Boolean
    ): GeneratedOutput {
        val json = JSONObject(rawJson)
        val title = json.optString("title", "AI 3D Video Studio Plan").ifBlank { "AI 3D Video Studio Plan" }
        val summary = json.optString("summary", "3D animation prompts & scene plan generated with Gemini AI").ifBlank {
            "3D animation prompts & scene plan generated with Gemini AI"
        }
        val sectionsArr = json.optJSONArray("sections")
        val sections = buildList {
            if (sectionsArr != null) {
                for (i in 0 until sectionsArr.length()) {
                    val obj = sectionsArr.optJSONObject(i) ?: continue
                    val heading = obj.optString("heading", "Scene ${i + 1}").trim()
                    val body = obj.optString("body", "").trim()
                    if (body.isNotBlank()) {
                        add(ProjectSection(heading = heading, body = body))
                    }
                }
            }
        }
        if (sections.isEmpty()) {
            throw IllegalStateException("AI response did not include any 3D scene or prompt cards. Please regenerate.")
        }

        return GeneratedOutput(
            title = title.take(160),
            summary = summary.take(500),
            sections = sections,
            toolType = ToolType.AI_3D_VIDEO_STUDIO,
            category = form.styleMode.take(60),
            language = form.language,
            platform = platformTag.take(40),
            topic = topicFallback.take(300),
            modelUsed = modelUsed,
            usedFallbackModel = usedFallbackModel
        )
    }

    private fun computeBackoffDelayMs(attemptNumber: Int): Long {
        // Attempt 1 -> ~1.5-2.0s, Attempt 2 -> ~3.0-3.8s
        val exponential = BASE_RETRY_DELAY_MS * (1L shl (attemptNumber - 1))
        val jitter = Random.nextLong(200L, 700L)
        return exponential + jitter
    }

    private enum class ErrorKind {
        HIGH_DEMAND,
        RATE_LIMITED,
        MODEL_UNAVAILABLE,
        APP_CHECK_OR_AUTH,
        NETWORK,
        TIMEOUT,
        TRANSIENT_SERVER,
        UNKNOWN
    }

    private data class ErrorClassification(
        val kind: ErrorKind,
        val isRetryable: Boolean,
        val shouldFallbackModel: Boolean
    )

    private fun classifyError(error: Throwable): ErrorClassification {
        if (error is TimeoutCancellationException || error is SocketTimeoutException) {
            return ErrorClassification(ErrorKind.TIMEOUT, isRetryable = true, shouldFallbackModel = true)
        }
        if (error is UnknownHostException || error is IOException) {
            return ErrorClassification(ErrorKind.NETWORK, isRetryable = true, shouldFallbackModel = false)
        }

        val msg = collectErrorChainMessages(error).lowercase()
        return when {
            msg.contains("high demand") ||
                msg.contains("overloaded") ||
                msg.contains("503") ||
                msg.contains("service unavailable") ||
                msg.contains("temporarily unavailable") -> {
                ErrorClassification(ErrorKind.HIGH_DEMAND, isRetryable = true, shouldFallbackModel = true)
            }

            msg.contains("429") ||
                msg.contains("quota") ||
                msg.contains("resource exhausted") ||
                msg.contains("rate limit") -> {
                ErrorClassification(ErrorKind.RATE_LIMITED, isRetryable = true, shouldFallbackModel = true)
            }

            msg.contains("404") ||
                msg.contains("model not found") ||
                msg.contains("is not found") ||
                msg.contains("not supported for generatecontent") ||
                msg.contains("deprecated") -> {
                ErrorClassification(ErrorKind.MODEL_UNAVAILABLE, isRetryable = false, shouldFallbackModel = true)
            }

            msg.contains("403") ||
                msg.contains("app check") ||
                msg.contains("attestation") ||
                msg.contains("api key") ||
                msg.contains("permission_denied") ||
                msg.contains("permission denied") -> {
                ErrorClassification(ErrorKind.APP_CHECK_OR_AUTH, isRetryable = false, shouldFallbackModel = false)
            }

            msg.contains("unable to resolve host") ||
                msg.contains("failed to connect") ||
                msg.contains("network") ||
                msg.contains("no address associated") ||
                msg.contains("connection reset") -> {
                ErrorClassification(ErrorKind.NETWORK, isRetryable = true, shouldFallbackModel = false)
            }

            msg.contains("500") ||
                msg.contains("502") ||
                msg.contains("504") ||
                msg.contains("internal error") ||
                msg.contains("empty response") -> {
                ErrorClassification(ErrorKind.TRANSIENT_SERVER, isRetryable = true, shouldFallbackModel = true)
            }

            else -> {
                ErrorClassification(ErrorKind.UNKNOWN, isRetryable = false, shouldFallbackModel = false)
            }
        }
    }

    private fun collectErrorChainMessages(error: Throwable): String {
        return generateSequence(error) { it.cause }
            .mapNotNull { it.localizedMessage ?: it.message }
            .distinct()
            .joinToString(" | ")
    }

    private fun toUserException(error: Throwable, primaryModel: String): AiGenerationException {
        if (error is AiGenerationException) return error
        val classification = classifyError(error)
        val rawDetail = error.localizedMessage?.take(220)
        val offerFastModel = primaryModel != MODEL_GEMINI_FLASH_LITE &&
            classification.kind in setOf(ErrorKind.HIGH_DEMAND, ErrorKind.TIMEOUT, ErrorKind.RATE_LIMITED)

        return when (classification.kind) {
            ErrorKind.HIGH_DEMAND -> AiGenerationException(
                userTitle = "AI Servers Experiencing High Demand",
                userMessage = "Gemini servers are temporarily overloaded even after automatic retries and model fallback. Your topic and settings are preserved — please wait a few seconds and tap Retry.",
                technicalDetail = rawDetail,
                isRetryable = true,
                canTryFastModel = offerFastModel,
                cause = error
            )

            ErrorKind.RATE_LIMITED -> AiGenerationException(
                userTitle = "AI Quota or Rate Limit Reached",
                userMessage = "Your Firebase project temporarily reached its Gemini rate or free-tier quota limit. Wait a moment and tap Retry, or verify your Firebase AI Logic quota in the Firebase Console.",
                technicalDetail = rawDetail,
                isRetryable = true,
                canTryFastModel = offerFastModel,
                cause = error
            )

            ErrorKind.APP_CHECK_OR_AUTH -> AiGenerationException(
                userTitle = "Firebase AI Verification Failed",
                userMessage = "Firebase AI Logic or App Check rejected this request (HTTP 403 / Permission Denied). " +
                    "If you installed a Debug APK on a physical device, register the device's App Check debug token from Logcat under Firebase Console > App Check > Apps > Manage debug tokens, then restart the app.",
                technicalDetail = rawDetail,
                isRetryable = true,
                canTryFastModel = false,
                cause = error
            )

            ErrorKind.NETWORK -> AiGenerationException(
                userTitle = "Connection Interrupted",
                userMessage = "Could not reach Gemini AI servers. Check your internet connection and tap Retry — your topic and settings are still here.",
                technicalDetail = rawDetail,
                isRetryable = true,
                canTryFastModel = false,
                cause = error
            )

            ErrorKind.TIMEOUT -> AiGenerationException(
                userTitle = "Generation Timed Out",
                userMessage = "This request took longer than 60 seconds because the server is slow or the video pack is large. Tap Retry or try Gemini 3.5 Flash-Lite for faster results.",
                technicalDetail = rawDetail,
                isRetryable = true,
                canTryFastModel = offerFastModel,
                cause = error
            )

            ErrorKind.MODEL_UNAVAILABLE -> AiGenerationException(
                userTitle = "AI Model Temporarily Unavailable",
                userMessage = "The selected Gemini model is currently unavailable on your Firebase AI Logic backend. Tap Retry or switch models in Profile > AI Configuration.",
                technicalDetail = rawDetail,
                isRetryable = true,
                canTryFastModel = offerFastModel,
                cause = error
            )

            else -> AiGenerationException(
                userTitle = "Generation Interrupted",
                userMessage = "Something went wrong while generating your content. Your topic and settings are preserved — please tap Retry.",
                technicalDetail = rawDetail,
                isRetryable = true,
                canTryFastModel = offerFastModel,
                cause = error
            )
        }
    }

    private fun parseStructuredOutput(
        rawJson: String,
        form: ToolFormState,
        modelUsed: String,
        usedFallbackModel: Boolean
    ): GeneratedOutput {
        val json = JSONObject(rawJson)
        val title = json.optString("title", form.toolType.title).ifBlank { form.toolType.title }
        val summary = json.optString("summary", "Generated with AI Shorts Maker").ifBlank {
            "Generated with AI Shorts Maker"
        }
        val sectionsArr = json.optJSONArray("sections")
        val sections = buildList {
            if (sectionsArr != null) {
                for (i in 0 until sectionsArr.length()) {
                    val obj = sectionsArr.optJSONObject(i) ?: continue
                    val heading = obj.optString("heading", "Section ${i + 1}").trim()
                    val body = obj.optString("body", "").trim()
                    if (body.isNotBlank()) {
                        add(ProjectSection(heading = heading, body = body))
                    }
                }
            }
        }

        if (sections.isEmpty()) {
            throw IllegalStateException("AI response did not include any content sections. Please regenerate.")
        }

        val resolvedCategory = when (form.toolType) {
            ToolType.STORY, ToolType.FULL_VIDEO_PACK -> form.category
            ToolType.VOICE_SCRIPT -> form.tone
            ToolType.VIDEO_PROMPT -> form.style
            ToolType.IMAGE_PROMPT -> form.style
            ToolType.YOUTUBE_SEO -> form.youtubeFormat
            ToolType.THUMBNAIL -> form.style
            ToolType.INSTAGRAM_REELS -> form.reelGoal
            ToolType.GAMING_STUDIO -> form.gameName
            ToolType.CAR_STUDIO -> form.vehicleType
            ToolType.VIRAL_IDEAS -> form.niche
            ToolType.AI_3D_VIDEO_STUDIO -> form.style
            ToolType.AI_VIDEO_GENERATOR -> form.format
        }

        val resolvedPlatform = when (form.toolType) {
            ToolType.FULL_VIDEO_PACK, ToolType.VIRAL_IDEAS -> form.platform
            ToolType.YOUTUBE_SEO -> form.youtubeFormat
            ToolType.VIDEO_PROMPT -> form.format
            ToolType.IMAGE_PROMPT -> "Image ${form.aspectRatio}"
            ToolType.THUMBNAIL -> "Thumbnail ${form.format}"
            else -> form.toolType.defaultPlatform
        }

        return GeneratedOutput(
            title = title.take(160),
            summary = summary.take(500),
            sections = sections,
            toolType = form.toolType,
            category = resolvedCategory.take(60),
            language = form.language,
            platform = resolvedPlatform.take(40),
            topic = form.topic.take(300),
            modelUsed = modelUsed,
            usedFallbackModel = usedFallbackModel
        )
    }

    private fun languageInstruction(language: String): String = when (language) {
        "Hindi" -> "Write all creator-facing text (stories, scripts, hooks, titles, captions) in natural, idiomatic Devanagari Hindi suitable for Indian YouTube Shorts & Instagram Reels creators. Keep technical AI image/video prompts in crisp English so AI video/image generators render them accurately."
        "Hinglish" -> "Write all creator-facing text (stories, scripts, hooks, titles, captions) in punchy, natural Hinglish (Hindi written in Roman English script, e.g., 'Bhai dekho kya hua...') that Indian Shorts & Reels creators speak effortlessly. Keep technical AI image/video generation prompts in crisp descriptive English."
        else -> "Write all content in crisp, high-retention modern English optimized for YouTube Shorts and Instagram Reels."
    }

    private fun buildPrompt(form: ToolFormState, existingIdeaTitles: List<String>): String {
        val langRule = languageInstruction(form.language)
        val userTopic = form.topic.trim().ifBlank { "Creator trending viral concept" }

        val commonHeader = """
            You are an elite viral video director, scriptwriter, and prompt engineer at AI Shorts Maker Studio.
            $langRule
            Create 100% original, fresh, non-generic, scroll-stopping creator content.
            Never add markdown code fences inside body text; keep formatting clean with clear line breaks and numbered lines where helpful.
        """.trimIndent()

        return when (form.toolType) {
            ToolType.STORY -> """
                $commonHeader
                TASK: AI Story Generator
                Category: ${form.category}
                Duration Target: ${form.duration}
                Topic / Idea: $userTopic

                Return exactly 4 sections in the `sections` array:
                1. heading: "Opening Hook (0–3s)" — High-curiosity first line that stops scrolling immediately.
                2. heading: "Original Story (${form.duration})" — Complete, gripping, original story paced accurately for ${form.duration} with vivid imagery and emotional/comedic payoff.
                3. heading: "Climax & Ending Twist" — Memorable payoff + loopable ending line.
                4. heading: "Visual & Pacing Notes" — Short director notes on music shift and key visual beats.
            """.trimIndent()

            ToolType.VOICE_SCRIPT -> """
                $commonHeader
                TASK: AI Voiceover Script Generator
                Tone: ${form.tone}
                Duration Target: ${form.duration}
                Topic or Source Story: $userTopic

                Create a script that sounds 100% natural when spoken aloud by a human creator (not robotic essay text). Include subtle spoken cues like [pause], [beat], [emphasize], [whisper].
                Return exactly 4 sections:
                1. heading: "Scroll-Stopper Hook (First 3 Seconds)"
                2. heading: "Natural Spoken Voiceover Script (${form.duration})"
                3. heading: "Call-to-Action Outro"
                4. heading: "Voice Delivery & Tone Direction (${form.tone})"
            """.trimIndent()

            ToolType.VIDEO_PROMPT -> {
                val countNum = form.sceneCount.filter { it.isDigit() }.toIntOrNull()?.coerceIn(3, 8) ?: 5
                val consistencyNote = if (form.keepCharacterConsistency) {
                    "CHARACTER CONSISTENCY ENABLED. Define a strict recurring Character Bible (exact age, face, hair, clothing colors, accessories) and repeat key visual anchor traits inside EVERY scene prompt. User character hint: ${form.characterDescription.ifBlank { "Create a memorable protagonist matching the topic" }}."
                } else {
                    "Focus on diverse cinematic subjects per scene."
                }
                """
                $commonHeader
                TASK: AI Video Prompt Generator (Compatible with Google Flow, Veo, Runway, Kling, Sora)
                Concept: $userTopic
                Format: ${form.format}
                Cinematic Style: ${form.style}
                Total Scenes: $countNum
                $consistencyNote

                Every scene prompt MUST be written in rich descriptive English and specify: Subject & Action, Camera Movement (e.g., slow dolly-in, low-angle tracking shot, drone push), Lighting & Color Palette, Environment/Background details, Atmospheric Motion, and "${form.format}, ${form.style}, ultra-detailed 4K cinematic".
                Return ${if (form.keepCharacterConsistency) countNum + 1 else countNum} sections:
                ${if (form.keepCharacterConsistency) "- First section heading: \"Character Consistency Bible\" with exact repeatable character visual traits.\n" else ""}- Followed by $countNum separate sections titled "Scene 1 — [Short Beat Name]" through "Scene $countNum — [Short Beat Name]", each containing a standalone copy-ready Google Flow video prompt.
                """.trimIndent()
            }

            ToolType.IMAGE_PROMPT -> """
                $commonHeader
                TASK: AI Image Prompt Generator
                Subject / Idea: $userTopic
                Aspect Ratio: ${form.aspectRatio}
                Art Style: ${form.style}
                Lighting & Mood: ${form.tone}

                Write all image prompts in detailed English with Subject, Environment, Composition, Lighting, Style, Camera/Lens details (e.g., 35mm f/1.4, volumetric rim light, aspect ratio --ar ${form.aspectRatio}).
                Return exactly 4 sections:
                1. heading: "Master Image Prompt (${form.aspectRatio} • ${form.style})"
                2. heading: "Alternative Angle Variation"
                3. heading: "Close-Up Dramatic Variation"
                4. heading: "Negative Prompt & Render Tips"
            """.trimIndent()

            ToolType.YOUTUBE_SEO -> """
                $commonHeader
                TASK: YouTube Title & Description SEO Generator
                Topic: $userTopic
                Video Format: ${form.youtubeFormat}

                Return exactly 4 sections:
                1. heading: "10 Catchy Viral YouTube Titles" — Numbered 1 to 10, high-CTR curiosity & emotional titles optimized for ${form.youtubeFormat}.
                2. heading: "SEO-Optimized Video Description" — Complete copy-ready YouTube description with hook lines, summary, timestamps/CTA, and natural keywords.
                3. heading: "Trending Hashtags" — 12–15 relevant hashtags (include #Shorts if Shorts).
                4. heading: "High-Ranking SEO Keywords & Tags" — Comma-separated search keywords targeted at Indian & global YouTube search.
            """.trimIndent()

            ToolType.THUMBNAIL -> """
                $commonHeader
                TASK: YouTube Thumbnail Prompt Maker
                Video Topic: $userTopic
                Format: ${form.format}
                Thumbnail Style: ${form.style}

                Return exactly 4 sections:
                1. heading: "Master AI Thumbnail Prompt (${form.format})" — Detailed English prompt with high contrast, expressive focal subject, cinematic depth, vibrant rim lighting, clean negative space left for bold text, eye-catching storytelling.
                2. heading: "Bold Thumbnail Text Suggestions (5 Options)" — Separate 2-to-4-word punchy text overlay ideas in ${form.language} that trigger curiosity.
                3. heading: "Alternative Viral Composition Prompt" — A second distinct visual concept prompt in English.
                4. heading: "Color Contrast & CTR Design Tips" — Exact color pairing, focal hierarchy, and mobile readability checklist.
            """.trimIndent()

            ToolType.INSTAGRAM_REELS -> """
                $commonHeader
                TASK: Instagram Reels Content Generator
                Topic / Niche: $userTopic
                Reel Goal: ${form.reelGoal}

                Return exactly 6 sections:
                1. heading: "3 Scroll-Stopping Reel Hooks" — Three punchy 2-second opening hooks.
                2. heading: "Trending Reel Concept & Shot Plan" — Fast-cut visual breakdown with pacing tips.
                3. heading: "Spoken Voiceover Script (30–45s)" — Natural spoken script in ${form.language}.
                4. heading: "Engaging Reel Caption" — Short relatable caption with comment-trigger CTA.
                5. heading: "Trending Instagram Hashtags" — 15 targeted reach + niche hashtags.
                6. heading: "Audio & Retention Loop Tip" — How to loop the ending back into the hook seamlessly.
            """.trimIndent()

            ToolType.GAMING_STUDIO -> """
                $commonHeader
                TASK: Gaming Content Studio
                Game: ${form.gameName}
                Topic / Gameplay Moment: $userTopic

                Return exactly 7 sections:
                1. heading: "5 Viral ${form.gameName} Video Ideas" — Numbered ideas with quick angle descriptions.
                2. heading: "High-Energy Gaming Voice Script" — Natural hype commentary script in ${form.language} for a 45–60s video.
                3. heading: "8 Click-Worthy Gaming Titles" — Numbered high-CTR titles.
                4. heading: "Gaming Video Description" — Ready-to-paste description with CTA.
                5. heading: "Gaming Hashtags & Tags" — Targeted ${form.gameName} & gaming hashtags.
                6. heading: "5 Live Stream Titles" — Catchy titles for YouTube/Loco/Rooter live streams.
                7. heading: "Gaming Thumbnail AI Prompt (16:9)" — Ultra-vibrant high-contrast English AI image prompt featuring ${form.gameName} action aesthetics.
            """.trimIndent()

            ToolType.CAR_STUDIO -> """
                $commonHeader
                TASK: Car & Motorcycle Content Studio
                Vehicle Category: ${form.vehicleType}
                Car / Bike Topic: $userTopic

                Return exactly 7 sections:
                1. heading: "Car Reel Spoken / Text-Overlay Script" — Punchy attitude/storytelling script in ${form.language}.
                2. heading: "Cinematic Car Video Prompts (3 Shots)" — Three Google Flow-ready English cinematic prompts (rolling night shot, low-angle headlight reveal, slow-motion exhaust/wheel spin) with volumetric lighting and reflections.
                3. heading: "Car Editing & Speed-Ramp Ideas" — Exact beat-sync cuts, speed ramps, color grading LUT mood, and transition flow.
                4. heading: "Car Reel Captions (3 Options)" — Bold, viral Instagram/Shorts captions.
                5. heading: "Car & Auto Hashtags" — 18 targeted supercar / Indian car community hashtags.
                6. heading: "6 YouTube Car Video Titles" — Numbered titles for Shorts & long reviews.
                7. heading: "Car Thumbnail AI Prompt" — Dramatic English AI thumbnail prompt with glowing headlights, wet asphalt reflections, and cinematic contrast.
            """.trimIndent()

            ToolType.VIRAL_IDEAS -> {
                val avoidBlock = if (existingIdeaTitles.isNotEmpty()) {
                    "DO NOT repeat any of these previously generated ideas: ${existingIdeaTitles.joinToString("; ")}."
                } else ""
                """
                $commonHeader
                TASK: Viral Idea Generator — Generate 20 Fresh Creative Video Ideas
                Niche: ${form.niche}
                Platform: ${form.platform}
                Extra Angle / Focus: $userTopic
                $avoidBlock

                Generate EXACTLY 20 distinct, high-potential video ideas tailored for ${form.platform} in ${form.language}.
                Return them grouped cleanly into 4 sections of 5 ideas each (so every card is easy to scan & copy, totaling 20 ideas):
                1. heading: "Ideas 1–5 • High-Curiosity Hooks"
                2. heading: "Ideas 6–10 • Emotional & Story Angles"
                3. heading: "Ideas 11–15 • Trending & Relatable Concepts"
                4. heading: "Ideas 16–20 • Viral Challenge & Twist Formats"
                For EVERY single idea (1 through 20), format as:
                [Number]. [Catchy Idea Title]
                Why it works: [1–2 sentence clear explanation + hook angle]
                """.trimIndent()
            }

            ToolType.FULL_VIDEO_PACK -> """
                $commonHeader
                TASK: ONE-CLICK FULL VIDEO PACK ("Create Full Video Pack")
                Topic: $userTopic
                Category: ${form.category}
                Duration: ${form.duration}
                Platform: ${form.platform}
                Video Format: ${form.format}

                Generate a complete end-to-end production pack. Keep every section punchy, ready-to-use, and concise (2–5 crisp lines or bullets per section — no filler) so all 13 sections generate fast and cleanly. You MUST return ALL 13 sections in this exact order inside the `sections` array:
                1. heading: "1. Video Hook" — Magnetic first 3 seconds that stop scrolling.
                2. heading: "2. Original Story" — Complete original story tailored for ${form.duration} in ${form.language}.
                3. heading: "3. Scene-by-Scene Breakdown" — Numbered scenes (Scene 1 to Scene 5) with timestamps, on-screen action, and text overlays.
                4. heading: "4. Voiceover Script" — Complete natural spoken script with [pause] and [emphasis] cues ready to record.
                5. heading: "5. Image Prompts (Every Scene)" — Detailed English AI image prompts for Scene 1 through Scene 5 formatted for ${form.format}.
                6. heading: "6. Video Prompts (Every Scene — Google Flow)" — Detailed English cinematic AI video prompts for Scene 1 through Scene 5 including camera movement, lighting, motion, and ${form.format}.
                7. heading: "7. YouTube Title Suggestions" — 6 high-CTR title options in ${form.language}.
                8. heading: "8. Video Description" — Complete SEO-ready description with CTA.
                9. heading: "9. Hashtags" — 15 targeted viral & niche hashtags.
                10. heading: "10. Thumbnail Prompt" — High-contrast English AI thumbnail prompt + 3 bold overlay text suggestions.
                11. heading: "11. Editing Suggestions" — Cuts per second, subtitle style, zoom/shake cues, and retention pacing tips.
                12. heading: "12. Background Music Mood" — Specific BGM vibe, BPM, instrumentation, and beat-drop moments.
                13. heading: "13. Sound Effect (SFX) Suggestions" — Exact SFX timeline (whoosh, riser, bass boom, camera click, heartbeat, etc.).
            """.trimIndent()

            ToolType.AI_3D_VIDEO_STUDIO, ToolType.AI_VIDEO_GENERATOR -> Video3DPromptBuilder.buildTextTo3DPrompt(
                Video3DFormState(
                    topic = userTopic,
                    styleMode = form.style,
                    language = form.language,
                    duration = form.duration,
                    aspectRatio = form.aspectRatio,
                    sceneCount = form.sceneCount
                )
            )
        }
    }
}
