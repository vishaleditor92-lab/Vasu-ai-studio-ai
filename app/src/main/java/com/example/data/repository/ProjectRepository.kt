package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.Generated3DCharacter
import com.example.data.model.GeneratedOutput
import com.example.data.model.Saved3DCharacter
import com.example.data.model.SavedProject
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ProjectRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        runCatching {
                            snapshot.toObject(
                                UserProfile::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }.onFailure {
                            Log.w("ProjectRepository", "Skipping malformed user profile doc ${snapshot.id}", it)
                        }.getOrNull()
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeProjects(userId: String): Flow<List<SavedProject>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/projects"
        emitAll(
            db.collection("users").document(userId).collection("projects")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        runCatching {
                            doc.toObject(
                                SavedProject::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }.onFailure {
                            Log.w("ProjectRepository", "Skipping malformed project doc ${doc.id}", it)
                        }.getOrNull()
                    }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "Signed-in user mismatch" }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeName = (user.displayName?.trim().takeIf { !it.isNullOrBlank() } ?: "Creator")
                    .take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to user.email?.take(120),
                    "photoUrl" to user.photoUrl?.toString()?.take(500),
                    "defaultLanguage" to "Hinglish",
                    "themeMode" to "dark",
                    "aiModel" to "gemini-3.8-flash",
                    "creativityLevel" to "balanced",
                    "accountStatus" to "active",
                    "totalGenerations" to 0,
                    "aiCredits" to 50,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSettings(
        displayName: String,
        defaultLanguage: String,
        themeMode: String,
        aiModel: String,
        creativityLevel: String
    ): Result<Unit> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uidPreview"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().ifBlank { "Creator" }.take(80)
            val safeLang = if (defaultLanguage in listOf("Hinglish", "Hindi", "English")) defaultLanguage else "Hinglish"
            val safeTheme = if (themeMode in listOf("dark", "amoled", "system")) themeMode else "dark"
            val safeModel = if (aiModel in listOf("gemini-3.8-flash", "gemini-3.5-flash-lite")) aiModel else "gemini-3.8-flash"
            val safeCreativity = if (creativityLevel in listOf("balanced", "creative", "focused")) creativityLevel else "balanced"

            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "defaultLanguage" to safeLang,
                        "themeMode" to safeTheme,
                        "aiModel" to safeModel,
                        "creativityLevel" to safeCreativity,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to auth.currentUser?.email?.take(120),
                    "photoUrl" to auth.currentUser?.photoUrl?.toString()?.take(500),
                    "defaultLanguage" to safeLang,
                    "themeMode" to safeTheme,
                    "aiModel" to safeModel,
                    "creativityLevel" to safeCreativity,
                    "accountStatus" to "active",
                    "totalGenerations" to 0,
                    "aiCredits" to 50,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveProject(output: GeneratedOutput): Result<String> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        var docPath = "users/$uidPreview/projects"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("projects").document()
            docPath = docRef.path

            val safeSections = output.sections
                .take(30)
                .map { section ->
                    mapOf(
                        "heading" to section.heading.trim().ifBlank { "Content" }.take(120),
                        "body" to section.body.trim().take(12000)
                    )
                }
                .ifEmpty {
                    listOf(mapOf("heading" to "Output", "body" to output.summary.ifBlank { output.title }))
                }

            val safeLang = if (output.language in listOf("Hinglish", "Hindi", "English")) output.language else "Hinglish"
            val payload = mapOf(
                "userId" to uid,
                "title" to output.title.trim().ifBlank { output.toolType.title }.take(160),
                "toolType" to output.toolType.id,
                "category" to output.category.trim().ifBlank { output.toolType.shortTitle }.take(60),
                "language" to safeLang,
                "platform" to output.platform.trim().ifBlank { output.toolType.defaultPlatform }.take(40),
                "topic" to output.topic.trim().take(300),
                "summary" to output.summary.trim().take(500),
                "sections" to safeSections,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun renameProject(projectId: String, newTitle: String): Result<Unit> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uidPreview/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "Project ID must not be blank" }
            val safeTitle = newTitle.trim().take(160)
            require(safeTitle.isNotBlank()) { "Project title cannot be empty" }
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .update(
                    mapOf(
                        "title" to safeTitle,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uidPreview/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "Project ID must not be blank" }
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observe3DCharacters(userId: String): Flow<List<Saved3DCharacter>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/characters"
        emitAll(
            db.collection("users").document(userId).collection("characters")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        runCatching {
                            doc.toObject(
                                Saved3DCharacter::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        }.onFailure {
                            Log.w("ProjectRepository", "Skipping malformed 3D character doc ${doc.id}", it)
                        }.getOrNull()
                    }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun save3DCharacter(character: Generated3DCharacter): Result<String> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        var docPath = "users/$uidPreview/characters"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("characters").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "name" to character.name.trim().ifBlank { "3D Character" }.take(100),
                "appearance" to character.appearance.trim().ifBlank { "Stylized 3D protagonist" }.take(1200),
                "clothing" to character.clothing.trim().ifBlank { "Detailed 3D outfit" }.take(1000),
                "personality" to character.personality.trim().ifBlank { "Expressive and memorable" }.take(1000),
                "voiceDescription" to character.voiceDescription.trim().ifBlank { "Clear expressive voice" }.take(800),
                "consistencyPrompt" to character.consistencyPrompt.trim().ifBlank { character.appearance }.take(2000),
                "imagePrompt" to character.imagePrompt.trim().ifBlank { character.consistencyPrompt }.take(2000),
                "styleMode" to character.styleMode.trim().ifBlank { "3D Cartoon Animation" }.take(80),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun delete3DCharacter(characterId: String): Result<Unit> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uidPreview/characters/$characterId"
        return try {
            val uid = requireUserId()
            require(characterId.isNotBlank()) { "Character ID must not be blank" }
            db.collection("users").document(uid)
                .collection("characters").document(characterId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
