package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.model.VideoAspectRatio
import com.example.data.repository.MODEL_GEMINI_OMNI_FLASH
import com.example.data.repository.VideoGenerationException
import com.example.data.repository.VideoInteractionsRepository
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VideoInteractionsRepositoryTest {

    @Test
    fun buildInteractionRequestJson_setsOmniModelAndAspectRatio() {
        val repo = VideoInteractionsRepository(
            appContext = ApplicationProvider.getApplicationContext(),
            apiKeyProvider = { "test-key" }
        )
        val input = JSONArray().apply {
            put(JSONObject().apply {
                put("type", "text")
                put("text", "Neon cyber city at dusk")
            })
        }

        val landscapePayload = repo.buildInteractionRequestJson(input, VideoAspectRatio.LANDSCAPE_16_9)
        assertEquals(MODEL_GEMINI_OMNI_FLASH, landscapePayload.getString("model"))
        assertTrue(landscapePayload.getBoolean("background"))
        val landscapeFormat = landscapePayload.getJSONObject("response_format")
        assertEquals("video", landscapeFormat.getString("type"))
        assertEquals("16:9", landscapeFormat.getString("aspect_ratio"))
        assertEquals("uri", landscapeFormat.getString("delivery"))

        val portraitPayload = repo.buildInteractionRequestJson(input, VideoAspectRatio.PORTRAIT_9_16)
        assertEquals("9:16", portraitPayload.getJSONObject("response_format").getString("aspect_ratio"))
    }

    @Test
    fun generateVideoFromText_withBlankApiKey_returnsActionableFailure() = runTest {
        val repo = VideoInteractionsRepository(
            appContext = ApplicationProvider.getApplicationContext(),
            apiKeyProvider = { "" }
        )

        val result = repo.generateVideoFromText(
            prompt = "A golden sunset over the ocean",
            aspectRatio = VideoAspectRatio.LANDSCAPE_16_9,
            onProgress = { _, _, _, _ -> }
        )

        assertTrue(result.isFailure)
        val error = result.exceptionOrNull() as VideoGenerationException
        assertTrue(error.userMessage.contains("GEMINI_API_KEY"))
        assertTrue(error.userMessage.contains("Secrets"))
    }
}
