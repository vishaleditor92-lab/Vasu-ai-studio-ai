package com.example.data.repository

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import com.example.data.model.GeneratedVideoResult
import com.example.data.model.VideoAspectRatio
import com.example.data.model.VideoGenMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

const val MODEL_GEMINI_OMNI_FLASH = "gemini-omni-1.2-flash"
private const val INTERACTIONS_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/interactions"
private const val TAG = "VideoInteractionsRepo"

class VideoGenerationException(
    val userTitle: String,
    val userMessage: String,
    val technicalDetail: String? = null,
    cause: Throwable? = null
) : Exception(userMessage, cause)

class VideoInteractionsRepository(
    private val appContext: Context,
    private val apiKeyProvider: () -> String = { BuildConfig.GEMINI_API_KEY }
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(90, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    suspend fun generateVideoFromText(
        prompt: String,
        aspectRatio: VideoAspectRatio,
        onProgress: (stageTitle: String, stageDetail: String, elapsedSeconds: Int, interactionId: String?) -> Unit
    ): Result<GeneratedVideoResult> = runVideoInteraction(
        mode = VideoGenMode.TEXT_TO_VIDEO,
        prompt = prompt.trim(),
        referenceBitmap = null,
        aspectRatio = aspectRatio,
        onProgress = onProgress
    )

    suspend fun animateImageToVideo(
        bitmap: Bitmap,
        motionPrompt: String,
        aspectRatio: VideoAspectRatio,
        onProgress: (stageTitle: String, stageDetail: String, elapsedSeconds: Int, interactionId: String?) -> Unit
    ): Result<GeneratedVideoResult> = runVideoInteraction(
        mode = VideoGenMode.IMAGE_TO_VIDEO,
        prompt = motionPrompt.trim().ifBlank {
            "Animate this image smoothly with realistic cinematic camera movement and natural subject motion."
        },
        referenceBitmap = bitmap,
        aspectRatio = aspectRatio,
        onProgress = onProgress
    )

    private suspend fun runVideoInteraction(
        mode: VideoGenMode,
        prompt: String,
        referenceBitmap: Bitmap?,
        aspectRatio: VideoAspectRatio,
        onProgress: (stageTitle: String, stageDetail: String, elapsedSeconds: Int, interactionId: String?) -> Unit
    ): Result<GeneratedVideoResult> = withContext(Dispatchers.IO) {
        try {
            val apiKey = apiKeyProvider().trim()
            if (apiKey.isBlank() || apiKey.equals("GEMINI_API_KEY_DEFAULT_VALUE", ignoreCase = true)) {
                return@withContext Result.failure(
                    VideoGenerationException(
                        userTitle = "Gemini API Key Required",
                        userMessage = "Video generation uses the Gemini Interactions API ($MODEL_GEMINI_OMNI_FLASH). " +
                            "Add your GEMINI_API_KEY in the Secrets panel in AI Studio and rebuild the app to enable video rendering."
                    )
                )
            }

            val startMillis = System.currentTimeMillis()
            val inputArray = JSONArray()

            if (referenceBitmap != null) {
                onProgress(
                    "Preparing reference photo...",
                    "Optimizing image frame for Gemini Omni 1.2 Flash animation.",
                    0,
                    null
                )
                val encodedImage = encodeBitmapToBase64Jpeg(referenceBitmap)
                inputArray.put(
                    JSONObject().apply {
                        put("type", "image")
                        put("mime_type", "image/jpeg")
                        put("data", encodedImage)
                    }
                )
            }

            inputArray.put(
                JSONObject().apply {
                    put("type", "text")
                    put("text", prompt)
                }
            )

            val payload = buildInteractionRequestJson(
                inputArray = inputArray,
                aspectRatio = aspectRatio
            )

            onProgress(
                if (mode == VideoGenMode.IMAGE_TO_VIDEO) {
                    "Submitting image animation job..."
                } else {
                    "Submitting video generation job..."
                },
                "Connecting to Gemini Interactions API ($MODEL_GEMINI_OMNI_FLASH • ${aspectRatio.apiValue}).",
                elapsedSecondsSince(startMillis),
                null
            )

            val initialJson = executeCreateInteraction(apiKey = apiKey, payload = payload)
            var currentJson = initialJson
            val interactionId = initialJson.optString("id").ifBlank {
                initialJson.optString("name").substringAfterLast('/')
            }

            var status = currentJson.optString("status").lowercase()
            var pollAttempt = 0

            while (isActive && !isTerminalStatus(status)) {
                if (interactionId.isBlank()) {
                    throw VideoGenerationException(
                        userTitle = "Unexpected API Response",
                        userMessage = "Gemini Interactions API did not return an interaction ID to track video rendering.",
                        technicalDetail = currentJson.toString().take(240)
                    )
                }

                val elapsed = elapsedSecondsSince(startMillis)
                if (elapsed >= MAX_POLL_TIMEOUT_SECONDS) {
                    throw VideoGenerationException(
                        userTitle = "Video Rendering Timed Out",
                        userMessage = "Video generation took longer than 5 minutes. Please try a simpler prompt or retry.",
                        technicalDetail = "Interaction $interactionId remained in status '$status' after ${elapsed}s"
                    )
                }

                val statusLabel = when (status) {
                    "queued", "pending" -> "Queued in Gemini Video Studio..."
                    "in_progress", "running", "processing", "" -> "Rendering ${aspectRatio.apiValue} AI video..."
                    else -> "Processing video ($status)..."
                }
                onProgress(
                    statusLabel,
                    "Gemini Omni 1.2 Flash is synthesizing frames and motion (${elapsed}s elapsed).",
                    elapsed,
                    interactionId
                )

                val delayMs = if (pollAttempt < 3) 3_500L else 5_000L
                delay(delayMs)
                pollAttempt++

                currentJson = executePollInteraction(apiKey = apiKey, interactionId = interactionId)
                status = currentJson.optString("status").lowercase()
            }

            if (status == "failed" || status == "error" || status == "cancelled" || status == "canceled") {
                val apiError = extractErrorMessage(currentJson)
                    ?: "The video generation job ended with status '$status'."
                throw VideoGenerationException(
                    userTitle = "Video Generation Failed",
                    userMessage = apiError,
                    technicalDetail = "Interaction ID: $interactionId • status=$status"
                )
            }

            onProgress(
                "Downloading generated MP4...",
                "Saving rendered ${aspectRatio.apiValue} video for instant playback.",
                elapsedSecondsSince(startMillis),
                interactionId.ifBlank { null }
            )

            val videoFile = extractAndSaveVideoOutput(
                interactionJson = currentJson,
                apiKey = apiKey,
                mode = mode
            )

            Result.success(
                GeneratedVideoResult(
                    localFilePath = videoFile.absolutePath,
                    interactionId = interactionId.ifBlank { "local_${System.currentTimeMillis()}" },
                    mode = mode,
                    prompt = prompt,
                    aspectRatio = aspectRatio,
                    modelUsed = MODEL_GEMINI_OMNI_FLASH,
                    fileSizeBytes = videoFile.length()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: VideoGenerationException) {
            Log.e(TAG, "Video generation failed: ${e.userMessage}", e)
            Result.failure(e)
        } catch (e: UnknownHostException) {
            Log.e(TAG, "Network unavailable during video generation", e)
            Result.failure(
                VideoGenerationException(
                    userTitle = "No Internet Connection",
                    userMessage = "Check your internet connection and try generating your video again.",
                    technicalDetail = e.localizedMessage,
                    cause = e
                )
            )
        } catch (e: SocketTimeoutException) {
            Log.e(TAG, "Network timeout during video generation", e)
            Result.failure(
                VideoGenerationException(
                    userTitle = "Connection Timed Out",
                    userMessage = "The request timed out while communicating with Gemini Interactions API. Please retry.",
                    technicalDetail = e.localizedMessage,
                    cause = e
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error during video generation", e)
            Result.failure(
                VideoGenerationException(
                    userTitle = "Video Generation Interrupted",
                    userMessage = e.localizedMessage ?: "An unexpected error occurred while generating the video.",
                    technicalDetail = e.javaClass.simpleName,
                    cause = e
                )
            )
        }
    }

    internal fun buildInteractionRequestJson(
        inputArray: JSONArray,
        aspectRatio: VideoAspectRatio
    ): JSONObject = JSONObject().apply {
        put("model", MODEL_GEMINI_OMNI_FLASH)
        put("input", inputArray)
        put(
            "response_format",
            JSONObject().apply {
                put("type", "video")
                put("aspect_ratio", aspectRatio.apiValue)
                put("delivery", "uri")
            }
        )
        put("background", true)
    }

    private fun executeCreateInteraction(apiKey: String, payload: JSONObject): JSONObject {
        val request = Request.Builder()
            .url(INTERACTIONS_BASE_URL)
            .header("Content-Type", "application/json")
            .header("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw mapHttpError(response.code, rawBody)
            }
            return parseJsonOrThrow(rawBody, "create interaction")
        }
    }

    private fun executePollInteraction(apiKey: String, interactionId: String): JSONObject {
        val request = Request.Builder()
            .url("$INTERACTIONS_BASE_URL/$interactionId")
            .header("x-goog-api-key", apiKey)
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw mapHttpError(response.code, rawBody)
            }
            return parseJsonOrThrow(rawBody, "poll interaction")
        }
    }

    private fun extractAndSaveVideoOutput(
        interactionJson: JSONObject,
        apiKey: String,
        mode: VideoGenMode
    ): File {
        val outputs = interactionJson.optJSONArray("outputs")
        var inlineBase64: String? = null
        var downloadUri: String? = null
        var fallbackTextMessage: String? = null

        if (outputs != null) {
            for (i in 0 until outputs.length()) {
                val item = outputs.optJSONObject(i) ?: continue
                val type = item.optString("type").lowercase()
                val mime = item.optString("mime_type").lowercase()
                val nestedVideo = item.optJSONObject("video")

                if (type == "video" || mime.startsWith("video/") || nestedVideo != null) {
                    val source = nestedVideo ?: item
                    val data = source.optString("data").ifBlank { item.optString("data") }
                    val uri = source.optString("uri")
                        .ifBlank { source.optString("url") }
                        .ifBlank { source.optString("file_uri") }
                        .ifBlank { item.optString("uri") }
                        .ifBlank { item.optString("url") }

                    if (data.isNotBlank()) {
                        inlineBase64 = data
                        break
                    }
                    if (uri.isNotBlank()) {
                        downloadUri = uri
                        break
                    }
                } else if (type == "text") {
                    val text = item.optString("text")
                    if (text.isNotBlank()) {
                        fallbackTextMessage = text
                    }
                }
            }
        }

        val outputDir = File(appContext.cacheDir, VIDEO_CACHE_DIR).apply { mkdirs() }
        val prefix = if (mode == VideoGenMode.IMAGE_TO_VIDEO) "vasu_anim_" else "vasu_video_"
        val targetFile = File(outputDir, "${prefix}${System.currentTimeMillis()}.mp4")

        when {
            !inlineBase64.isNullOrBlank() -> {
                val videoBytes = Base64.decode(inlineBase64, Base64.DEFAULT)
                if (videoBytes.isEmpty()) {
                    throw VideoGenerationException(
                        userTitle = "Empty Video Output",
                        userMessage = "Gemini completed the request but returned empty video data."
                    )
                }
                FileOutputStream(targetFile).use { fos ->
                    fos.write(videoBytes)
                }
                return targetFile
            }

            !downloadUri.isNullOrBlank() -> {
                downloadVideoUriToFile(uri = downloadUri, apiKey = apiKey, targetFile = targetFile)
                return targetFile
            }

            else -> {
                throw VideoGenerationException(
                    userTitle = "No Video Returned",
                    userMessage = fallbackTextMessage?.take(220)
                        ?: "Gemini finished the interaction but did not return a playable video stream. Try refining your prompt.",
                    technicalDetail = interactionJson.toString().take(280)
                )
            }
        }
    }

    private fun downloadVideoUriToFile(uri: String, apiKey: String, targetFile: File) {
        val resolvedUrl = if (
            uri.contains("generativelanguage.googleapis.com") &&
            !uri.contains("alt=media")
        ) {
            if (uri.contains("?")) "$uri&alt=media" else "$uri?alt=media"
        } else {
            uri
        }

        val requestBuilder = Request.Builder().url(resolvedUrl).get()
        if (resolvedUrl.contains("generativelanguage.googleapis.com")) {
            requestBuilder.header("x-goog-api-key", apiKey)
        }

        httpClient.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                val errBody = response.body?.string().orEmpty()
                throw mapHttpError(response.code, errBody)
            }
            val body = response.body ?: throw IOException("Empty download response body")
            try {
                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        input.copyTo(output)
                    }
                }
                if (!targetFile.exists() || targetFile.length() == 0L) {
                    targetFile.delete()
                    throw VideoGenerationException(
                        userTitle = "Download Incomplete",
                        userMessage = "Downloaded video file was empty. Please try again."
                    )
                }
            } catch (e: Exception) {
                targetFile.delete()
                throw e
            }
        }
    }

    suspend fun saveVideoToGallery(videoFile: File): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!videoFile.exists() || videoFile.length() == 0L) {
                throw IOException("Generated video file is no longer available in cache.")
            }
            val displayName = "VasuAI_${System.currentTimeMillis()}.mp4"
            val resolver = appContext.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/VasuAIStudio")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }

            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }

            val uri = resolver.insert(collection, contentValues)
                ?: throw IOException("Could not create MediaStore entry for video.")

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    videoFile.inputStream().use { input ->
                        input.copyTo(out)
                    }
                } ?: throw IOException("Could not open output stream for gallery video.")

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val readyValues = ContentValues().apply {
                        put(MediaStore.Video.Media.IS_PENDING, 0)
                    }
                    resolver.update(uri, readyValues, null, null)
                }
                displayName
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
        }
    }

    fun listRecentCachedVideos(): List<File> {
        val dir = File(appContext.cacheDir, VIDEO_CACHE_DIR)
        if (!dir.exists()) return emptyList()
        return dir.listFiles()
            ?.filter { it.isFile && it.extension.equals("mp4", ignoreCase = true) && it.length() > 0L }
            ?.sortedByDescending { it.lastModified() }
            ?.take(8)
            .orEmpty()
    }

    private fun encodeBitmapToBase64Jpeg(bitmap: Bitmap): String {
        val maxEdge = 1280
        val width = bitmap.width
        val height = bitmap.height
        val scaled = if (width > maxEdge || height > maxEdge) {
            val scale = maxEdge.toFloat() / maxOf(width, height).toFloat()
            val targetW = (width * scale).toInt().coerceAtLeast(1)
            val targetH = (height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        } else {
            bitmap
        }

        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
        if (scaled !== bitmap) {
            scaled.recycle()
        }
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun parseJsonOrThrow(raw: String, action: String): JSONObject {
        if (raw.isBlank()) {
            throw VideoGenerationException(
                userTitle = "Empty API Response",
                userMessage = "Gemini Interactions API returned an empty response during $action."
            )
        }
        return try {
            JSONObject(raw)
        } catch (e: Exception) {
            throw VideoGenerationException(
                userTitle = "Invalid API Response",
                userMessage = "Received an unexpected response format from Gemini Interactions API.",
                technicalDetail = raw.take(220),
                cause = e
            )
        }
    }

    private fun mapHttpError(code: Int, rawBody: String): VideoGenerationException {
        val parsedMsg = runCatching {
            val json = JSONObject(rawBody)
            extractErrorMessage(json)
        }.getOrNull()

        val (title, message) = when (code) {
            400 -> "Invalid Video Request" to (
                parsedMsg ?: "The prompt or image input was rejected by Gemini Interactions API. Try adjusting your prompt."
            )
            401, 403 -> "API Key Authorization Failed" to (
                parsedMsg ?: "Your GEMINI_API_KEY was rejected or lacks access to $MODEL_GEMINI_OMNI_FLASH. Verify your key in the AI Studio Secrets panel."
            )
            404 -> "Model or Interaction Not Found" to (
                parsedMsg ?: "The Gemini Interactions API endpoint or model $MODEL_GEMINI_OMNI_FLASH was not found for your project."
            )
            429 -> "Rate Limit Reached" to (
                parsedMsg ?: "Video generation quota or rate limit was reached. Please wait a moment and retry."
            )
            in 500..599 -> "Gemini Service Busy" to (
                parsedMsg ?: "Gemini video servers are temporarily overloaded (HTTP $code). Please retry shortly."
            )
            else -> "Video Request Error ($code)" to (
                parsedMsg ?: "Gemini Interactions API returned HTTP $code."
            )
        }
        return VideoGenerationException(
            userTitle = title,
            userMessage = message,
            technicalDetail = "HTTP $code • ${rawBody.take(180)}"
        )
    }

    private fun extractErrorMessage(json: JSONObject): String? {
        val errorObj = json.optJSONObject("error")
        if (errorObj != null) {
            val msg = errorObj.optString("message")
            if (msg.isNotBlank()) return msg
        }
        val directMsg = json.optString("error_message").ifBlank { json.optString("message") }
        return directMsg.takeIf { it.isNotBlank() }
    }

    private fun isTerminalStatus(status: String): Boolean = status in setOf(
        "completed",
        "succeeded",
        "failed",
        "error",
        "cancelled",
        "canceled"
    )

    private fun elapsedSecondsSince(startMillis: Long): Int =
        ((System.currentTimeMillis() - startMillis) / 1000L).toInt().coerceAtLeast(0)

    private companion object {
        const val VIDEO_CACHE_DIR = "generated_videos"
        const val MAX_POLL_TIMEOUT_SECONDS = 300
    }
}
