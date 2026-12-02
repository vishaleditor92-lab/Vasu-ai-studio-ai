package com.example

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import com.example.core.AuthSignInCoordinator
import com.example.core.classifyGoogleSignInError
import com.google.firebase.auth.FirebaseAuthException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthSignInCoordinatorTest {

    @Before
    fun resetCoordinator() {
        AuthSignInCoordinator.resetForSignOut()
    }

    @Test
    fun `single-flight lock prevents overlapping account choosers`() {
        assertTrue(AuthSignInCoordinator.tryBeginSignIn())
        assertTrue(AuthSignInCoordinator.isSignInInFlight.value)
        assertFalse("Second concurrent sign-in must be blocked", AuthSignInCoordinator.tryBeginSignIn())

        AuthSignInCoordinator.endSignIn()
        assertFalse(AuthSignInCoordinator.isSignInInFlight.value)
        assertTrue(AuthSignInCoordinator.tryBeginSignIn())
        AuthSignInCoordinator.endSignIn()
    }

    @Test
    fun `auto sign-in executes at most once per unauthenticated session until sign out`() {
        assertTrue(AuthSignInCoordinator.tryConsumeAutoSignInAttempt())
        assertFalse("Recomposition must not re-trigger auto sign-in", AuthSignInCoordinator.tryConsumeAutoSignInAttempt())

        AuthSignInCoordinator.resetForSignOut()
        assertTrue("Sign-out resets auto sign-in eligibility", AuthSignInCoordinator.tryConsumeAutoSignInAttempt())
    }

    @Test
    fun `benign user cancel stays silent while Play Services permission or SHA-1 cancel surfaces error`() {
        val benign = classifyGoogleSignInError(
            error = GetCredentialCancellationException("activity is cancelled by the user."),
            apkSha1 = "8C:2C:B1:EB",
            projectId = "gen-lang-client-0674104104"
        )
        assertTrue(benign.isSilentCancel)

        val playServicesRejected = classifyGoogleSignInError(
            error = GetCredentialCancellationException("[16] Account reauth failed."),
            apkSha1 = "8C:2C:B1:EB",
            projectId = "gen-lang-client-0674104104"
        )
        assertFalse(playServicesRejected.isSilentCancel)
        assertTrue(playServicesRejected.userMessage.contains("8C:2C:B1:EB"))
        assertTrue(playServicesRejected.userMessage.contains("gen-lang-client-0674104104"))
    }

    @Test
    fun `FirebaseAuthException and permission errors return actionable diagnostics`() {
        val invalidCred = classifyGoogleSignInError(
            error = FirebaseAuthException("ERROR_INVALID_CREDENTIAL", "Invalid credential"),
            apkSha1 = "AA:BB:CC",
            projectId = "gen-lang-client-0674104104"
        )
        assertFalse(invalidCred.isSilentCancel)
        assertTrue(invalidCred.userMessage.contains("ERROR_INVALID_CREDENTIAL"))
        assertTrue(invalidCred.userMessage.contains("AA:BB:CC"))

        val permissionDenied = classifyGoogleSignInError(
            error = RuntimeException("Permission denied. Please check your account permissions and project settings."),
            apkSha1 = "AA:BB:CC",
            projectId = "gen-lang-client-0674104104"
        )
        assertFalse(permissionDenied.isSilentCancel)
        assertTrue(permissionDenied.userMessage.contains("OAuth consent screen"))
        assertTrue(permissionDenied.userMessage.contains("App Check"))

        val providerConfig = classifyGoogleSignInError(
            error = GetCredentialProviderConfigurationException("Provider config error"),
            apkSha1 = "AA:BB:CC",
            projectId = "gen-lang-client-0674104104"
        )
        assertFalse(providerConfig.isSilentCancel)
        assertTrue(providerConfig.userMessage.contains("SHA-1"))
    }
}
