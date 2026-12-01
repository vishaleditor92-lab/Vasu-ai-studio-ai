package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AdminSection(val id: String, val label: String) {
    DASHBOARD("dashboard", "Dashboard"),
    USERS("users", "Users"),
    AI_TOOLS("ai_tools", "AI Tools"),
    VIDEO_3D("video_3d", "3D Video"),
    ANALYTICS("analytics", "Analytics"),
    ANNOUNCEMENTS("announcements", "Notices"),
    AUDIT_LOGS("audit_logs", "Audit Logs"),
    SETTINGS("settings", "Settings")
}

enum class AdminDateFilter(val label: String, val days: Int?) {
    TODAY("Today", 1),
    LAST_7_DAYS("7 Days", 7),
    LAST_30_DAYS("30 Days", 30),
    ALL_TIME("All Time", null)
}

sealed interface AdminAccessState {
    data object Checking : AdminAccessState
    data class Authorized(val email: String, val uid: String) : AdminAccessState
    data class Denied(
        val reason: String,
        val isPermissionDenied: Boolean = true
    ) : AdminAccessState
}

@Keep
@IgnoreExtraProperties
data class AdminRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val role: String = "admin",
    val grantedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppConfig(
    @DocumentId val id: String = "global",
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "AI Shorts Maker is undergoing scheduled maintenance. Please check back shortly.",
    val appStatusLabel: String = "Operational",
    val dailyGenerationLimit: Int = 50,
    val maxScenesPerRequest: Int = 8,
    val defaultModel: String = "gemini-3.8-flash",
    val allowFastModelFallback: Boolean = true,
    val supportedModels: List<String> = listOf("gemini-3.8-flash", "gemini-3.5-flash-lite"),
    val disabledTools: List<String> = emptyList(),
    val video3DMaxDurationSec: Int = 60,
    val video3DAllowedRatios: List<String> = listOf("9:16", "16:9", "1:1"),
    val video3DProviderConnected: Boolean = false,
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isToolEnabled(toolId: String): Boolean = toolId !in disabledTools

    fun resolveAllowedModel(preferredModel: String): String {
        if (preferredModel in supportedModels) return preferredModel
        if (defaultModel in supportedModels) return defaultModel
        return supportedModels.firstOrNull() ?: "gemini-3.8-flash"
    }
}

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val severity: String = "info", // info | promo | warning
    val active: Boolean = true,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyAnalytics(
    @DocumentId val id: String = "",
    val dateKey: String = "",
    val totalGenerations: Long = 0L,
    val failedGenerations: Long = 0L,
    val video3DRequests: Long = 0L,
    val video3DFailures: Long = 0L,
    val toolCounts: Map<String, Long> = emptyMap(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Video3DJob(
    @DocumentId val id: String = "",
    val userId: String = "",
    val workflowType: String = "text_to_3d", // text_to_3d | image_to_3d | character_sheet
    val styleMode: String = "3D Cartoon Animation",
    val aspectRatio: String = "9:16",
    val duration: String = "30 seconds",
    val modelUsed: String = "gemini-3.8-flash",
    val status: String = "queued", // queued | completed | failed | cancelled
    val executionMode: String = "prompt_only", // prompt_only | external_api
    val errorMessage: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminAuditLog(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val action: String = "",
    val target: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class AdminDashboardMetrics(
    val totalUsers: Int = 0,
    val activeUsers7d: Int = 0,
    val restrictedUsers: Int = 0,
    val totalCreditsRemaining: Long = 0L,
    val totalGenerations: Long = 0L,
    val failedGenerations: Long = 0L,
    val video3DTotalJobs: Int = 0,
    val video3DQueuedJobs: Int = 0,
    val video3DCompletedJobs: Int = 0,
    val video3DFailedJobs: Int = 0,
    val video3DCancelledJobs: Int = 0,
    val activeAnnouncementsCount: Int = 0,
    val disabledToolsCount: Int = 0
)
