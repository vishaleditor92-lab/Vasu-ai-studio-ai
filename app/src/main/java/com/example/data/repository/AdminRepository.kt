package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.AdminAccessState
import com.example.data.model.AdminAuditLog
import com.example.data.model.AdminDateFilter
import com.example.data.model.Announcement
import com.example.data.model.AppConfig
import com.example.data.model.DailyAnalytics
import com.example.data.model.ToolType
import com.example.data.model.UserProfile
import com.example.data.model.Video3DJob
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUid(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Authentication required.")

    /**
     * Verifies admin authorization strictly against Firestore Security Rules on the server.
     * Refreshes the Firebase Auth ID token, probes /admin_audit_logs from Source.SERVER,
     * and retries transient startup/App Check delays so authorized admins never fail silently.
     */
    suspend fun verifyAdminAccess(): AdminAccessState {
        val user = auth.currentUser
            ?: return AdminAccessState.Denied(
                reason = "Sign in with an authorized Google admin account first.",
                isPermissionDenied = true
            )

        // Ensure Firebase Auth JWT (email + email_verified claims) is ready before probing Firestore
        try {
            user.getIdToken(false).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Initial ID token fetch warning during admin verification", e)
        }

        val backoffDelaysMs = listOf(450L, 1200L)
        var lastError: Exception? = null
        var sawPermissionDenied = false

        for (attempt in 0..backoffDelaysMs.size) {
            try {
                db.collection("admin_audit_logs").limit(1).get(Source.SERVER).await()
                ensureBootstrapAdminRecord(user.uid, user.email.orEmpty())
                return AdminAccessState.Authorized(
                    email = user.email.orEmpty(),
                    uid = user.uid
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseFirestoreException) {
                lastError = e
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    sawPermissionDenied = true
                    // On attempt 0, force-refresh ID token once in case claims or App Check debug token just settled
                    if (attempt == 0) {
                        try {
                            user.getIdToken(true).await()
                        } catch (_: Exception) {
                            // Ignore and retry probe once
                        }
                        delay(backoffDelaysMs[0])
                        continue
                    }
                    return AdminAccessState.Denied(
                        reason = "Access denied. This account (${user.email ?: user.uid.take(8)}) does not have server-verified admin privileges.",
                        isPermissionDenied = true
                    )
                }
                Log.w(TAG, "Transient Firestore error verifying admin access (attempt ${attempt + 1}): ${e.code}", e)
                if (attempt < backoffDelaysMs.size) {
                    delay(backoffDelaysMs[attempt])
                }
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "Unexpected error verifying admin access (attempt ${attempt + 1})", e)
                if (attempt < backoffDelaysMs.size) {
                    delay(backoffDelaysMs[attempt])
                }
            }
        }

        return AdminAccessState.Denied(
            reason = if (sawPermissionDenied) {
                "Access denied. This account does not have server-verified admin privileges."
            } else {
                "Unable to verify admin privileges right now (${lastError?.localizedMessage ?: "network error"}). Tap to retry."
            },
            isPermissionDenied = sawPermissionDenied
        )
    }

    /**
     * Ensures the server-verified admin has a corresponding /admins/{uid} registry record.
     * Strictly enforced server-side by firestore.rules (regular users cannot write to /admins).
     */
    private suspend fun ensureBootstrapAdminRecord(uid: String, email: String) {
        if (uid.isBlank() || email.isBlank()) return
        try {
            val docRef = db.collection("admins").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "email" to email.trim().take(120),
                    "role" to "super_admin",
                    "grantedBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Bootstrap admin record sync skipped: ${e.message}")
        }
    }

    fun observeAppConfig(): Flow<AppConfig> = flow {
        val path = "app_config/global"
        emitAll(
            db.collection("app_config").document("global")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        runCatching {
                            snapshot.toObject(
                                AppConfig::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }.onFailure {
                            Log.w(TAG, "Malformed app_config/global document; using defaults", it)
                        }.getOrNull() ?: AppConfig()
                    } else {
                        AppConfig()
                    }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing app_config/global", firestoreError ?: error)
                    emit(AppConfig())
                }
        )
    }

    suspend fun updateAppConfig(config: AppConfig, auditSummary: String): Result<Unit> {
        val path = "app_config/global"
        return try {
            val uid = requireUid()
            val safeModels = config.supportedModels
                .filter { it in VALID_MODELS }
                .distinct()
                .ifEmpty { listOf("gemini-3.8-flash") }
            val safeDefaultModel = if (config.defaultModel in safeModels) config.defaultModel else safeModels.first()
            val safeRatios = config.video3DAllowedRatios
                .filter { it in listOf("9:16", "16:9", "1:1") }
                .distinct()
                .ifEmpty { listOf("9:16") }
            val safeStatus = when {
                config.maintenanceMode -> "Maintenance"
                config.appStatusLabel in listOf("Operational", "Degraded", "Maintenance") -> config.appStatusLabel
                else -> "Operational"
            }
            val safeDisabled = config.disabledTools
                .filter { id -> ToolType.entries.any { it.id == id } }
                .distinct()
                .take(20)

            val payload = mapOf(
                "maintenanceMode" to config.maintenanceMode,
                "maintenanceMessage" to config.maintenanceMessage.trim().take(300),
                "appStatusLabel" to safeStatus,
                "dailyGenerationLimit" to config.dailyGenerationLimit.coerceIn(1, 1000),
                "maxScenesPerRequest" to config.maxScenesPerRequest.coerceIn(1, 12),
                "defaultModel" to safeDefaultModel,
                "allowFastModelFallback" to config.allowFastModelFallback,
                "supportedModels" to safeModels,
                "disabledTools" to safeDisabled,
                "video3DMaxDurationSec" to config.video3DMaxDurationSec.coerceIn(5, 120),
                "video3DAllowedRatios" to safeRatios,
                "video3DProviderConnected" to config.video3DProviderConnected,
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("app_config").document("global").set(payload).await()
            writeAuditLog(
                action = "UPDATE_APP_CONFIG",
                target = "app_config/global",
                details = auditSummary.take(400)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeAnnouncements(activeOnly: Boolean = false): Flow<List<Announcement>> = flow {
        emitAll(
            db.collection("announcements")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        runCatching {
                            doc.toObject(
                                Announcement::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }.onFailure {
                            Log.w(TAG, "Skipping malformed announcement doc ${doc.id}", it)
                        }.getOrNull()
                    }
                        .let { list -> if (activeOnly) list.filter { it.active } else list }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing announcements", firestoreError ?: error)
                    if (activeOnly) emit(emptyList()) else throw error
                }
        )
    }

    suspend fun saveAnnouncement(
        announcementId: String?,
        title: String,
        message: String,
        severity: String,
        active: Boolean
    ): Result<Unit> {
        val safeTitle = title.trim().take(100)
        val safeMessage = message.trim().take(400)
        val safeSeverity = if (severity in listOf("info", "promo", "warning")) severity else "info"
        if (safeTitle.isBlank() || safeMessage.isBlank()) {
            return Result.failure(IllegalArgumentException("Title and message are required."))
        }
        return try {
            val uid = requireUid()
            if (announcementId.isNullOrBlank()) {
                val docRef = db.collection("announcements").document()
                val payload = mapOf(
                    "title" to safeTitle,
                    "message" to safeMessage,
                    "severity" to safeSeverity,
                    "active" to active,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                writeAuditLog(
                    action = "CREATE_ANNOUNCEMENT",
                    target = "announcements/${docRef.id}",
                    details = "Created [$safeSeverity] notice: $safeTitle"
                )
            } else {
                db.collection("announcements").document(announcementId).update(
                    mapOf(
                        "title" to safeTitle,
                        "message" to safeMessage,
                        "severity" to safeSeverity,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                writeAuditLog(
                    action = "UPDATE_ANNOUNCEMENT",
                    target = "announcements/$announcementId",
                    details = "Updated [$safeSeverity, active=$active]: $safeTitle"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "announcements/${announcementId ?: "new"}")
            Result.failure(e)
        }
    }

    suspend fun toggleAnnouncementActive(announcementId: String, active: Boolean, title: String): Result<Unit> {
        return try {
            requireUid()
            db.collection("announcements").document(announcementId).update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                action = if (active) "ACTIVATE_ANNOUNCEMENT" else "DEACTIVATE_ANNOUNCEMENT",
                target = "announcements/$announcementId",
                details = "${if (active) "Activated" else "Paused"} notice: ${title.take(120)}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "announcements/$announcementId")
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(announcementId: String, title: String): Result<Unit> {
        return try {
            requireUid()
            db.collection("announcements").document(announcementId).delete().await()
            writeAuditLog(
                action = "DELETE_ANNOUNCEMENT",
                target = "announcements/$announcementId",
                details = "Deleted notice: ${title.take(120)}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "announcements/$announcementId")
            Result.failure(e)
        }
    }

    fun observeAllUsers(): Flow<List<UserProfile>> = flow {
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        runCatching {
                            doc.toObject(
                                UserProfile::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }.onFailure {
                            Log.w(TAG, "Skipping malformed user doc ${doc.id}", it)
                        }.getOrNull()
                    }.sortedByDescending { it.lastActiveAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (firestoreError != null) {
                        handleFirestoreError(firestoreError, OperationType.LIST, "users")
                    }
                    throw error
                }
        )
    }

    suspend fun updateUserAccountStatus(
        targetUid: String,
        targetName: String,
        newStatus: String,
        reason: String?
    ): Result<Unit> {
        val safeStatus = if (newStatus == "restricted") "restricted" else "active"
        val safeReason = if (safeStatus == "restricted") {
            reason?.trim()?.ifBlank { "Restricted by studio administrator" }?.take(200)
        } else {
            null
        }
        return try {
            val adminUid = requireUid()
            if (targetUid == adminUid && safeStatus == "restricted") {
                return Result.failure(IllegalArgumentException("You cannot restrict your own active admin account."))
            }
            db.collection("users").document(targetUid).update(
                mapOf(
                    "accountStatus" to safeStatus,
                    "restrictedReason" to safeReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                action = if (safeStatus == "restricted") "RESTRICT_USER" else "RESTORE_USER",
                target = "users/$targetUid",
                details = "Set $targetName status=$safeStatus" + (safeReason?.let { " ($it)" } ?: "")
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun updateUserAiCredits(
        targetUid: String,
        targetName: String,
        newCredits: Int,
        note: String = ""
    ): Result<Unit> {
        val safeCredits = newCredits.coerceIn(0, 100000)
        return try {
            requireUid()
            db.collection("users").document(targetUid).update(
                mapOf(
                    "aiCredits" to safeCredits,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val detailSuffix = note.trim().take(120).let { if (it.isNotEmpty()) " • $it" else "" }
            writeAuditLog(
                action = "UPDATE_USER_CREDITS",
                target = "users/$targetUid",
                details = "Updated $targetName AI credits to $safeCredits$detailSuffix"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$targetUid")
            Result.failure(e)
        }
    }

    fun observeDailyAnalytics(): Flow<List<DailyAnalytics>> = flow {
        emitAll(
            db.collection("analytics_daily")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.map { doc ->
                        val rawTools = doc.get("toolCounts") as? Map<*, *>
                        val parsedTools = rawTools?.entries
                            ?.mapNotNull { (k, v) ->
                                val key = k as? String ?: return@mapNotNull null
                                val count = (v as? Number)?.toLong() ?: return@mapNotNull null
                                key to count
                            }
                            ?.toMap()
                            ?: emptyMap()
                        DailyAnalytics(
                            id = doc.id,
                            dateKey = doc.getString("dateKey") ?: doc.id,
                            totalGenerations = doc.getLong("totalGenerations") ?: 0L,
                            failedGenerations = doc.getLong("failedGenerations") ?: 0L,
                            video3DRequests = doc.getLong("video3DRequests") ?: 0L,
                            video3DFailures = doc.getLong("video3DFailures") ?: 0L,
                            toolCounts = parsedTools,
                            updatedAt = doc.getTimestamp("updatedAt")
                        )
                    }.sortedByDescending { it.dateKey }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (firestoreError != null) {
                        handleFirestoreError(firestoreError, OperationType.LIST, "analytics_daily")
                    }
                    throw error
                }
        )
    }

    /**
     * Records bounded +1 generation telemetry without requiring client read permissions on analytics_daily.
     */
    suspend fun recordGenerationTelemetry(
        toolId: String,
        is3D: Boolean,
        failed: Boolean
    ) {
        if (auth.currentUser == null) return
        val dateKey = todayUtcDateKey()
        val safeToolId = if (ToolType.entries.any { it.id == toolId }) toolId else ToolType.STORY.id
        try {
            val payload = hashMapOf<String, Any>(
                "dateKey" to dateKey,
                "totalGenerations" to FieldValue.increment(1L),
                "failedGenerations" to FieldValue.increment(if (failed) 1L else 0L),
                "video3DRequests" to FieldValue.increment(if (is3D) 1L else 0L),
                "video3DFailures" to FieldValue.increment(if (is3D && failed) 1L else 0L),
                "toolCounts" to mapOf(safeToolId to FieldValue.increment(1L)),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("analytics_daily").document(dateKey)
                .set(payload, SetOptions.merge())
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Non-fatal telemetry write failed for $dateKey", e)
        }
    }

    /**
     * Owner spends 1 AI credit and increments own totalGenerations by 1 after a successful generation.
     */
    suspend fun recordUserGenerationAndSpendCredit(
        currentCredits: Int,
        currentTotalGenerations: Int
    ) {
        val uid = auth.currentUser?.uid ?: return
        try {
            val nextCredits = (currentCredits - 1).coerceAtLeast(0)
            val nextTotal = (currentTotalGenerations + 1).coerceAtMost(1_000_000)
            db.collection("users").document(uid).update(
                mapOf(
                    "totalGenerations" to nextTotal,
                    "aiCredits" to nextCredits,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Non-fatal user credit/generation update skipped", e)
        }
    }

    suspend fun pingUserActive() {
        val uid = auth.currentUser?.uid ?: return
        try {
            db.collection("users").document(uid).update(
                mapOf(
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "User active ping skipped: ${e.message}")
        }
    }

    fun observeVideo3DJobs(): Flow<List<Video3DJob>> = flow {
        emitAll(
            db.collection("video_3d_jobs")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        runCatching {
                            doc.toObject(
                                Video3DJob::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }.onFailure {
                            Log.w(TAG, "Skipping malformed 3D job doc ${doc.id}", it)
                        }.getOrNull()
                    }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (firestoreError != null) {
                        handleFirestoreError(firestoreError, OperationType.LIST, "video_3d_jobs")
                    }
                    throw error
                }
        )
    }

    suspend fun createVideo3DJob(
        workflowType: String,
        styleMode: String,
        aspectRatio: String,
        duration: String,
        modelUsed: String,
        providerConnected: Boolean
    ): String? {
        val uid = auth.currentUser?.uid ?: return null
        val safeWorkflow = if (workflowType in listOf("text_to_3d", "image_to_3d", "character_sheet")) {
            workflowType
        } else {
            "text_to_3d"
        }
        val safeRatio = if (aspectRatio in listOf("9:16", "16:9", "1:1")) aspectRatio else "9:16"
        return try {
            val docRef = db.collection("video_3d_jobs").document()
            val payload = mapOf(
                "userId" to uid,
                "workflowType" to safeWorkflow,
                "styleMode" to styleMode.trim().ifBlank { "3D Cartoon Animation" }.take(80),
                "aspectRatio" to safeRatio,
                "duration" to duration.trim().ifBlank { "30 seconds" }.take(30),
                "modelUsed" to modelUsed.trim().ifBlank { "gemini-3.8-flash" }.take(60),
                "status" to "queued",
                "executionMode" to if (providerConnected) "external_api" else "prompt_only",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            docRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Non-fatal 3D job creation skipped", e)
            null
        }
    }

    suspend fun finishVideo3DJob(
        jobId: String?,
        succeeded: Boolean,
        modelUsed: String,
        errorMessage: String? = null
    ) {
        if (jobId.isNullOrBlank() || auth.currentUser == null) return
        try {
            val updates = hashMapOf<String, Any?>(
                "status" to if (succeeded) "completed" else "failed",
                "modelUsed" to modelUsed.trim().ifBlank { "gemini-3.8-flash" }.take(60),
                "errorMessage" to if (succeeded) null else errorMessage?.trim()?.take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("video_3d_jobs").document(jobId).update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Non-fatal 3D job completion update skipped for $jobId", e)
        }
    }

    suspend fun cancelQueuedVideo3DJob(jobId: String, reason: String = "Cancelled by admin"): Result<Unit> {
        return try {
            requireUid()
            db.collection("video_3d_jobs").document(jobId).update(
                mapOf(
                    "status" to "cancelled",
                    "errorMessage" to reason.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                action = "CANCEL_3D_JOB",
                target = "video_3d_jobs/$jobId",
                details = reason.trim().take(300)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "video_3d_jobs/$jobId")
            Result.failure(e)
        }
    }

    fun observeAuditLogs(): Flow<List<AdminAuditLog>> = flow {
        emitAll(
            db.collection("admin_audit_logs")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        runCatching {
                            doc.toObject(
                                AdminAuditLog::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }.onFailure {
                            Log.w(TAG, "Skipping malformed audit log doc ${doc.id}", it)
                        }.getOrNull()
                    }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (firestoreError != null) {
                        handleFirestoreError(firestoreError, OperationType.LIST, "admin_audit_logs")
                    }
                    throw error
                }
        )
    }

    suspend fun writeAuditLog(action: String, target: String, details: String) {
        val uid = auth.currentUser?.uid ?: return
        try {
            val payload = mapOf(
                "adminUid" to uid,
                "action" to action.trim().ifBlank { "ADMIN_ACTION" }.take(80),
                "target" to target.trim().ifBlank { "system" }.take(160),
                "details" to details.trim().take(400),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("admin_audit_logs").document().set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Audit log write warning for $action", e)
        }
    }

    fun formatAggregateReport(
        filteredAnalytics: List<DailyAnalytics>,
        dateFilter: AdminDateFilter,
        users: List<UserProfile>,
        jobs: List<Video3DJob>,
        config: AppConfig
    ): String {
        val totalGens = filteredAnalytics.sumOf { it.totalGenerations }
        val failedGens = filteredAnalytics.sumOf { it.failedGenerations }
        val successRate = if (totalGens > 0) ((totalGens - failedGens) * 100.0 / totalGens) else 100.0
        val total3D = filteredAnalytics.sumOf { it.video3DRequests }
        val failed3D = filteredAnalytics.sumOf { it.video3DFailures }

        val toolTotals = mutableMapOf<String, Long>()
        filteredAnalytics.forEach { day ->
            day.toolCounts.forEach { (toolId, count) ->
                toolTotals[toolId] = (toolTotals[toolId] ?: 0L) + count
            }
        }

        return buildString {
            appendLine("AI SHORTS MAKER — ADMIN AGGREGATE REPORT")
            appendLine("Generated (UTC): ${todayUtcDateKey()} | Range: ${dateFilter.label}")
            appendLine("App Status: ${if (config.maintenanceMode) "Maintenance" else config.appStatusLabel}")
            appendLine("=".repeat(44))
            appendLine("USERS SUMMARY (Aggregate Only — No Private Content)")
            appendLine("- Registered Users: ${users.size}")
            appendLine("- Restricted Accounts: ${users.count { it.accountStatus == "restricted" }}")
            appendLine("- Total Remaining AI Credits: ${users.sumOf { it.aiCredits.toLong() }}")
            appendLine()
            appendLine("AI USAGE (${dateFilter.label})")
            appendLine("- Total AI Generations: $totalGens")
            appendLine("- Failed Requests: $failedGens")
            appendLine("- Estimated Success Rate: ${String.format(Locale.US, "%.1f", successRate)}%")
            appendLine("- 3D Video Studio Requests: $total3D (Failures: $failed3D)")
            appendLine()
            appendLine("TOOL USAGE BREAKDOWN")
            if (toolTotals.isEmpty()) {
                appendLine("- No tool usage recorded in selected range.")
            } else {
                toolTotals.entries.sortedByDescending { it.value }.forEach { (toolId, count) ->
                    val label = ToolType.entries.firstOrNull { it.id == toolId }?.shortTitle ?: toolId
                    appendLine("- $label: $count")
                }
            }
            appendLine()
            appendLine("3D VIDEO JOBS LOG")
            appendLine("- Total Logged Jobs: ${jobs.size}")
            appendLine("- Completed: ${jobs.count { it.status == "completed" }} | Queued: ${jobs.count { it.status == "queued" }} | Failed: ${jobs.count { it.status == "failed" }} | Cancelled: ${jobs.count { it.status == "cancelled" }}")
            appendLine("- External MP4 Render API: ${if (config.video3DProviderConnected) "Configured" else "Not connected (Prompt & Scene Plan Mode)"}")
        }.trim()
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    fun todayUtcDateKey(): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        formatter.timeZone = TimeZone.getTimeZone("UTC")
        return formatter.format(Date())
    }

    companion object {
        private const val TAG = "AdminRepository"
        val VALID_MODELS = listOf("gemini-3.8-flash", "gemini-3.5-flash-lite")
    }
}
