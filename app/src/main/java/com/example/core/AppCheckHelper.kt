package com.example.core

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

fun isFirebaseInitialized(context: Context): Boolean {
    return try {
        FirebaseApp.getApps(context.applicationContext).isNotEmpty()
    } catch (_: Exception) {
        false
    }
}

/**
 * Ensures FirebaseApp is initialized and installs Firebase App Check using the launch intent.
 * Returns true if the default FirebaseApp is initialized and ready, or false if Firebase
 * configuration resources (google-services.json) are missing from this build.
 */
fun configureAppCheck(context: Context, intent: Intent?): Boolean {
    val appContext = context.applicationContext
    val firebaseApp = try {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        } else {
            FirebaseApp.getInstance()
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize FirebaseApp", e)
        null
    }

    if (firebaseApp == null) {
        Log.e(
            TAG,
            "Default FirebaseApp could not be initialized. Ensure app/google-services.json is bundled into the APK."
        )
        return false
    }

    val projectId = firebaseApp.options.projectId ?: "unknown"
    val appId = firebaseApp.options.applicationId
    val apkSha1 = getApkSigningFingerprint(appContext)?.sha1 ?: "unknown"
    Log.i(
        TAG,
        "FirebaseApp ready: projectId=$projectId, appId=$appId, package=${appContext.packageName}, " +
            "debugBuild=${BuildConfig.DEBUG}, apkSha1=$apkSha1"
    )

    try {
        val appCheck = FirebaseAppCheck.getInstance(firebaseApp)
        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)

            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = firebaseApp.persistenceKey
                val prefs = appContext.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // Synchronous commit() ensures the secret is written before DebugAppCheckProviderFactory reads it.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured from launch Intent.")
            } else {
                Log.w(
                    TAG,
                    "No $DEBUG_TOKEN_EXTRA Intent extra found (normal when launching a debug APK on a physical device). " +
                        "Firebase App Check Debug provider will use/generate a local debug secret — register the UUID printed " +
                        "by DebugAppCheckProvider in Logcat under Firebase Console > App Check > Apps > Manage debug tokens " +
                        "for project $projectId if App Check enforcement is enabled."
                )
            }

            appCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            Log.i(TAG, "DebugAppCheckProviderFactory installed for project=$projectId.")
        } else {
            val resId = appContext.resources.getIdentifier(
                RECAPTCHA_SITE_KEY_RES,
                "string",
                appContext.packageName
            )
            if (resId != 0) {
                val siteKey = appContext.getString(resId)
                if (siteKey.isNotBlank()) {
                    appCheck.installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    Log.i(TAG, "RecaptchaAppCheckProviderFactory installed for project=$projectId.")
                } else {
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                }
            } else {
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
            }
        }

        // Non-blocking diagnostic check so App Check attestation failures surface clearly in Logcat
        // (never logs the token value itself).
        appCheck.getAppCheckToken(false)
            .addOnSuccessListener { result ->
                val ttlSeconds = ((result.expireTimeMillis - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                Log.i(TAG, "App Check token exchange succeeded for project=$projectId (ttl=${ttlSeconds}s).")
            }
            .addOnFailureListener { e ->
                Log.e(
                    TAG,
                    "App Check token exchange FAILED for project=$projectId (debugBuild=${BuildConfig.DEBUG}): ${e.message}. " +
                        "If running a GitHub Actions Debug APK on a physical phone, add the device's DebugAppCheckProvider UUID " +
                        "in Firebase Console > App Check > Apps > Manage debug tokens.",
                    e
                )
            }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }

    return true
}
