package com.example.core

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

internal const val AUTH_TAG = "VasuAuth"

/**
 * Coordinates Google Sign-In across AuthScreen recompositions and Activity lifecycle events
 * so Credential Manager cannot launch overlapping or looping account choosers.
 */
object AuthSignInCoordinator {
    private val inFlight = AtomicBoolean(false)
    private val autoSignInAttempted = AtomicBoolean(false)
    private val _isSignInInFlight = MutableStateFlow(false)
    val isSignInInFlight: StateFlow<Boolean> = _isSignInInFlight.asStateFlow()

    fun tryBeginSignIn(): Boolean {
        val acquired = inFlight.compareAndSet(false, true)
        if (acquired) {
            _isSignInInFlight.value = true
        }
        return acquired
    }

    fun endSignIn() {
        inFlight.set(false)
        _isSignInInFlight.value = false
    }

    fun tryConsumeAutoSignInAttempt(): Boolean {
        return autoSignInAttempted.compareAndSet(false, true)
    }

    fun markAutoSignInConsumed() {
        autoSignInAttempted.set(true)
    }

    fun resetForSignOut() {
        autoSignInAttempted.set(false)
        endSignIn()
    }
}

data class ApkSigningFingerprint(
    val sha1: String,
    val sha256: String
)

internal data class AuthErrorResolution(
    val userMessage: String,
    val isSilentCancel: Boolean = false
)

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext?.findActivity()
    else -> null
}

fun createCredentialManagerSafely(context: Context): CredentialManager? {
    return try {
        CredentialManager.create(context)
    } catch (e: Exception) {
        Log.e(AUTH_TAG, "Failed to initialize CredentialManager on this device", e)
        null
    }
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        val user = auth.currentUser
        Log.i(
            AUTH_TAG,
            "FirebaseAuth state changed: signedIn=${user != null}, uid=${user?.uid ?: "none"}, emailVerified=${user?.isEmailVerified}"
        )
        trySend(user)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

private fun resolveWebClientId(context: Context): String? {
    return runCatching {
        context.getString(R.string.default_web_client_id).trim()
    }.getOrNull()?.takeIf { it.isNotEmpty() }
}

private fun resolveFirebaseProjectId(): String? {
    return runCatching { FirebaseApp.getInstance().options.projectId }.getOrNull()
}

/**
 * Computes the public SHA-1 and SHA-256 certificate fingerprints of the currently installed APK.
 * Used purely for diagnostics when Google Play Services / Firebase rejects an unregistered keystore.
 */
fun getApkSigningFingerprint(context: Context): ApkSigningFingerprint? {
    return runCatching {
        val pm = context.packageManager
        val pkgName = context.packageName
        val signatureBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo
            val certs = if (signingInfo == null) {
                null
            } else if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
            certs?.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()?.toByteArray()
        }

        if (signatureBytes == null) return@runCatching null
        val sha1 = digestHex(signatureBytes, "SHA-1")
        val sha256 = digestHex(signatureBytes, "SHA-256")
        ApkSigningFingerprint(sha1 = sha1, sha256 = sha256)
    }.onFailure { e ->
        Log.w(AUTH_TAG, "Unable to read APK signing certificate fingerprint: ${e.message}")
    }.getOrNull()
}

private fun digestHex(bytes: ByteArray, algorithm: String): String {
    val digest = MessageDigest.getInstance(algorithm).digest(bytes)
    return digest.joinToString(":") { b -> "%02X".format(b.toInt() and 0xFF) }
}

internal fun classifyGoogleSignInError(
    error: Throwable,
    apkSha1: String?,
    projectId: String?
): AuthErrorResolution {
    val fullChain = generateSequence(error) { it.cause }
        .mapNotNull { it.localizedMessage ?: it.message }
        .distinct()
        .joinToString(" | ")
    val lower = fullChain.lowercase()
    val projectLabel = projectId ?: "gen-lang-client-0674104104"
    val shaHint = apkSha1?.let { " Installed APK SHA-1: $it." } ?: ""

    if (error is FirebaseAuthException) {
        val code = error.errorCode
        return when (code) {
            "ERROR_OPERATION_NOT_ALLOWED" -> AuthErrorResolution(
                "Google Sign-In is disabled in Firebase Authentication for project $projectLabel. " +
                    "Enable the Google provider in Firebase Console > Authentication > Sign-in method."
            )

            "ERROR_USER_DISABLED" -> AuthErrorResolution(
                "This Google account has been disabled in Firebase Authentication. Contact the app administrator."
            )

            "ERROR_INVALID_CREDENTIAL" -> AuthErrorResolution(
                "Firebase rejected the Google ID token (ERROR_INVALID_CREDENTIAL). " +
                    "Verify that the Web Client ID and SHA-1/SHA-256 fingerprints match Firebase project $projectLabel.$shaHint"
            )

            "ERROR_APP_NOT_AUTHORIZED", "ERROR_INVALID_API_KEY" -> AuthErrorResolution(
                "This APK is not authorized for Firebase project $projectLabel ($code). " +
                    "Verify app/google-services.json and register the APK signing SHA-1/SHA-256 in Firebase Console.$shaHint"
            )

            "ERROR_NETWORK_REQUEST_FAILED" -> AuthErrorResolution(
                "Network error while contacting Firebase Authentication. Check your internet connection and try again."
            )

            else -> AuthErrorResolution(
                "Firebase Authentication failed ($code): ${error.localizedMessage ?: "Please check your account permissions and project settings."}$shaHint"
            )
        }
    }

    if (error is GetCredentialCancellationException) {
        // Play Services occasionally wraps OAuth/SHA-1/reauth/cooldown failures in GetCredentialCancellationException.
        val isConfigOrPermissionFailure = lower.contains("28444") ||
            lower.contains("developer") ||
            lower.contains("permission") ||
            lower.contains("reauth") ||
            lower.contains("blocked") ||
            lower.contains("cannot find a matching") ||
            lower.contains("16:") ||
            lower.contains("[16]") ||
            lower.contains("10:") ||
            lower.contains("[10]")

        return if (isConfigOrPermissionFailure) {
            AuthErrorResolution(
                "Google Sign-In was rejected by Google Play Services (${fullChain.take(180)}). " +
                    "Ensure this APK's SHA-1/SHA-256 is registered in Firebase project $projectLabel and your account is allowed on the Google Cloud OAuth consent screen.$shaHint",
                isSilentCancel = false
            )
        } else {
            AuthErrorResolution(
                userMessage = "Google Sign-In was cancelled.",
                isSilentCancel = true
            )
        }
    }

    if (error is GetCredentialProviderConfigurationException) {
        return AuthErrorResolution(
            "Google Sign-In provider configuration error. Update Google Play Services and verify that this APK's SHA-1/SHA-256 and Web Client ID are configured in Firebase project $projectLabel.$shaHint"
        )
    }

    if (error is GetCredentialUnsupportedException) {
        return AuthErrorResolution(
            "Google Sign-In requires Google Play Services to be installed and updated on this device."
        )
    }

    if (error is NoCredentialException) {
        return AuthErrorResolution(
            "No eligible Google account was returned by Android Credential Manager. " +
                "Verify a Google account is signed in under Android Settings > Accounts, and if this is a GitHub Actions APK confirm its SHA-1 is registered in Firebase.$shaHint"
        )
    }

    if (error is GetCredentialInterruptedException) {
        return AuthErrorResolution(
            "Google Sign-In was interrupted before completing. Please tap Sign in with Google again."
        )
    }

    if (error is GoogleIdTokenParsingException) {
        return AuthErrorResolution(
            "Could not parse the Google ID token returned by Credential Manager. Please try again."
        )
    }

    val isOAuthOrShaMismatch = lower.contains("28444") ||
        lower.contains("developer_error") ||
        lower.contains("10:") ||
        lower.contains("[10]") ||
        lower.contains("permission denied") ||
        lower.contains("permission_denied") ||
        lower.contains("app check") ||
        lower.contains("403")

    if (isOAuthOrShaMismatch) {
        return AuthErrorResolution(
            "Google Sign-In permission/configuration error: ${fullChain.take(180)}. " +
                "Verify: (1) APK SHA-1/SHA-256 is registered in Firebase project $projectLabel, " +
                "(2) Google Cloud OAuth consent screen allows your account (add as Test User or Publish), " +
                "and (3) Firebase App Check debug token is registered for debug APKs.$shaHint"
        )
    }

    return AuthErrorResolution(
        fullChain.ifBlank { "Google Sign-In failed. Please try again." }
    )
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager?,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
    onAuthError: (String) -> Unit = {}
) {
    val auth = runCatching { Firebase.auth }.getOrNull()
    if (auth == null) {
        Log.w(AUTH_TAG, "Skipping auto sign-in because FirebaseAuth is not initialized.")
        onUnauthenticated()
        return
    }
    if (auth.currentUser != null) {
        Log.i(AUTH_TAG, "Existing FirebaseAuth session found for uid=${auth.currentUser?.uid}")
        onAuthSuccess()
        return
    }
    // Only attempt silent auto sign-in ONCE per unauthenticated session to prevent chooser loops
    // across Activity recreation, orientation changes, or Compose recompositions.
    if (!AuthSignInCoordinator.tryConsumeAutoSignInAttempt()) {
        Log.d(AUTH_TAG, "Skipping duplicate auto sign-in attempt in this unauthenticated session.")
        onUnauthenticated()
        return
    }
    if (credentialManager == null) {
        onUnauthenticated()
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        Log.w(AUTH_TAG, "Skipping auto sign-in because no Activity context is attached.")
        onUnauthenticated()
        return
    }
    val clientId = resolveWebClientId(context)
    if (clientId == null) {
        Log.e(AUTH_TAG, "Google Sign-In resource default_web_client_id is missing or blank.")
        onAuthError("Google Sign-In configuration missing (default_web_client_id). Ensure app/google-services.json is bundled.")
        onUnauthenticated()
        return
    }
    if (!AuthSignInCoordinator.tryBeginSignIn()) {
        Log.d(AUTH_TAG, "Sign-in already in flight; skipping auto sign-in.")
        return
    }

    val fingerprint = getApkSigningFingerprint(context)
    val projectId = resolveFirebaseProjectId()
    Log.i(
        AUTH_TAG,
        "Attempting one-shot silent auto sign-in: package=${context.packageName}, project=$projectId, sha1=${fingerprint?.sha1 ?: "unknown"}"
    )

    scope.launch {
        try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Log.i(AUTH_TAG, "Silent auto sign-in received Google ID token; exchanging with FirebaseAuth...")
                val authResult = auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(idToken, null)
                ).await()
                val signedInUser = authResult.user ?: auth.currentUser
                if (signedInUser != null) {
                    warmUpFirebaseIdToken(signedInUser)
                    onAuthSuccess()
                } else {
                    Log.e(AUTH_TAG, "FirebaseAuth.signInWithCredential returned null user during auto sign-in.")
                    onAuthError("Google sign-in completed, but Firebase did not return an active user session. Please try again.")
                    onUnauthenticated()
                }
            } else {
                Log.w(AUTH_TAG, "Silent auto sign-in returned unexpected credential type: ${cred.type}")
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            // Normal when no previously authorized Google account is cached on the device.
            Log.d(AUTH_TAG, "No previously authorized Google account cached for silent sign-in.")
            onUnauthenticated()
        } catch (e: GetCredentialCancellationException) {
            val resolution = classifyGoogleSignInError(e, fingerprint?.sha1, projectId)
            if (resolution.isSilentCancel) {
                Log.d(AUTH_TAG, "Silent auto sign-in dismissed by user.")
            } else {
                Log.e(AUTH_TAG, "Silent auto sign-in blocked/rejected: ${e.message}", e)
                onAuthError(resolution.userMessage)
            }
            onUnauthenticated()
        } catch (e: Exception) {
            // Never swallow real FirebaseAuth / OAuth / SHA-1 errors silently!
            val resolution = classifyGoogleSignInError(e, fingerprint?.sha1, projectId)
            Log.e(AUTH_TAG, "Auto sign-in failed (${e.javaClass.simpleName}): ${e.message}", e)
            onAuthError(resolution.userMessage)
            onUnauthenticated()
        } finally {
            AuthSignInCoordinator.endSignIn()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager?,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val auth = runCatching { Firebase.auth }.getOrNull()
    if (auth == null) {
        onAuthError("Firebase is not initialized in this build. Please reinstall the official Vasu AI Studio APK.")
        return
    }
    if (credentialManager == null) {
        onAuthError("Google Sign-In services are unavailable on this device. Please ensure Google Play Services is enabled and updated.")
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        Log.e(AUTH_TAG, "Cannot launch Google Sign-In without an Activity context.")
        onAuthError("Unable to open Google Sign-In dialog from the current screen. Please restart the app and try again.")
        return
    }
    val clientId = resolveWebClientId(context)
    if (clientId == null) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found. Ensure app/google-services.json is included in the build.")
        return
    }
    if (!AuthSignInCoordinator.tryBeginSignIn()) {
        Log.d(AUTH_TAG, "Ignoring duplicate Google Sign-In tap while a sign-in flow is already active.")
        return
    }
    // User took explicit action; never fire auto sign-in again during this unauthenticated session.
    AuthSignInCoordinator.markAutoSignInConsumed()

    val fingerprint = getApkSigningFingerprint(context)
    val projectId = resolveFirebaseProjectId()
    Log.i(
        AUTH_TAG,
        "Launching interactive Google Sign-In: package=${context.packageName}, project=$projectId, " +
            "webClientIdSuffix=${clientId.takeLast(30)}, sha1=${fingerprint?.sha1 ?: "unknown"}"
    )

    scope.launch {
        try {
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()

            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                Log.i(AUTH_TAG, "Google account selected; authenticating ID token with FirebaseAuth...")
                val authResult = auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(googleCred.idToken, null)
                ).await()
                val signedInUser = authResult.user ?: auth.currentUser
                if (signedInUser != null) {
                    Log.i(
                        AUTH_TAG,
                        "FirebaseAuth Google Sign-In succeeded: uid=${signedInUser.uid}, " +
                            "emailVerified=${signedInUser.isEmailVerified}, project=$projectId"
                    )
                    warmUpFirebaseIdToken(signedInUser)
                    onAuthSuccess()
                } else {
                    Log.e(AUTH_TAG, "FirebaseAuth signInWithCredential succeeded but currentUser is null.")
                    onAuthError("Firebase Authentication did not return an active user session. Please try signing in again.")
                }
            } else {
                Log.e(AUTH_TAG, "Unexpected credential type received: ${cred.type}")
                onAuthError("Unexpected credential type received (${cred.type}). Please try signing in again.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val resolution = classifyGoogleSignInError(e, fingerprint?.sha1, projectId)
            if (resolution.isSilentCancel) {
                Log.w(AUTH_TAG, "Google Sign-In flow cancelled by user: ${e.message}")
                onAuthCancelled()
            } else {
                Log.e(
                    AUTH_TAG,
                    "Google Sign-In failed (${e.javaClass.simpleName}, project=$projectId, sha1=${fingerprint?.sha1}): ${e.message}",
                    e
                )
                onAuthError(resolution.userMessage)
            }
        } finally {
            AuthSignInCoordinator.endSignIn()
        }
    }
}

private suspend fun warmUpFirebaseIdToken(user: FirebaseUser) {
    runCatching {
        user.getIdToken(false).await()
    }.onSuccess {
        Log.i(AUTH_TAG, "Firebase Auth ID token ready for uid=${user.uid}")
    }.onFailure { e ->
        Log.w(AUTH_TAG, "Could not pre-fetch Firebase Auth ID token for uid=${user.uid}: ${e.message}", e)
    }
}

fun signOutUser(
    credentialManager: CredentialManager?,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager?.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
                    .onFailure { Log.w(AUTH_TAG, "Sign-out warning: ${it.message}") }
                AuthSignInCoordinator.resetForSignOut()
                Log.i(AUTH_TAG, "Signed out cleanly and reset sign-in coordinator.")
                onSignOutComplete()
            }
        }
    }
}

@Composable
fun GoogleSignInButton(
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { createCredentialManagerSafely(context) }
    val isSignInInFlight by AuthSignInCoordinator.isSignInInFlight.collectAsStateWithLifecycle()

    Button(
        onClick = {
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthSuccess,
                onAuthError = onAuthError,
                scope = scope,
                onAuthCancelled = { /* Coordinator resets in-flight state cleanly */ }
            )
        },
        enabled = !isSignInInFlight,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .testTag("google_sign_in_button")
    ) {
        if (isSignInInFlight) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.5.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Signing in...",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Login,
                contentDescription = "Sign in with Google",
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Sign in with Google",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
