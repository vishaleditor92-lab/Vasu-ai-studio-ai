package com.example.core

import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val firestoreException = causes.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    val rootError = firestoreException
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
    val projectId = runCatching { FirebaseApp.getInstance().options.projectId }.getOrNull()

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorCode = firestoreException?.code?.name ?: rootError.javaClass.simpleName
    val permissionHint = if (firestoreException?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
        "PERMISSION_DENIED on $path: verify (1) user is signed in to Firebase project $projectId, " +
            "(2) firestore.rules are deployed to database ai-studio-android-aishorts-1dd38172-a927-47bb-b84f-224ff6bc6f69, " +
            "and (3) if App Check enforcement is enabled for Firestore, register this device's App Check debug token in Firebase Console."
    } else {
        null
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("errorCode", errorCode)
        put("firebaseProjectId", projectId)
        put("operationType", operationType.value)
        put("path", path)
        if (permissionHint != null) {
            put("diagnosticHint", permissionHint)
        }
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}
