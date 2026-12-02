package com.example

import android.graphics.Color
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.authStateFlow
import com.example.core.configureAppCheck
import com.example.data.repository.AdminRepository
import com.example.data.repository.GeminiStudioRepository
import com.example.data.repository.ProjectRepository
import com.example.data.repository.VideoInteractionsRepository
import com.example.ui.navigation.StudioApp
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.AiShortsMakerTheme
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.StudioViewModel
import com.example.viewmodel.VideoGenerationViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val TAG = "MainActivity"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE UI, ViewModels, or Firebase calls
        val firebaseReady = configureAppCheck(this, intent)

        // STEP 2: Enable Edge-to-Edge safely with dark status & navigation bar styling
        runCatching {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
            )
        }.onFailure { e ->
            Log.w(TAG, "enableEdgeToEdge fallback on device", e)
        }

        setContent {
            AppRoot(firebaseReady = firebaseReady)
        }
    }
}

@Composable
private fun AppRoot(firebaseReady: Boolean) {
    val auth = remember(firebaseReady) {
        if (firebaseReady) {
            runCatching { Firebase.auth }
                .onFailure { Log.e(TAG, "FirebaseAuth unavailable", it) }
                .getOrNull()
        } else {
            null
        }
    }

    if (auth == null) {
        AiShortsMakerTheme(themeMode = "dark") {
            FirebaseConfigErrorScreen(
                title = "Firebase Configuration Missing",
                message = "Vasu AI Studio could not initialize Firebase services in this APK build. " +
                    "Ensure app/google-services.json is included (or set the GOOGLE_SERVICES_JSON secret when building via GitHub Actions) and rebuild the APK."
            )
        }
        return
    }

    val authStateUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var signedInOverride by remember(auth) { mutableStateOf(auth.currentUser) }
    LaunchedEffect(authStateUser) {
        signedInOverride = authStateUser
    }
    val user = authStateUser ?: signedInOverride

    if (user == null) {
        AiShortsMakerTheme(themeMode = "dark") {
            AuthScreen(
                onAuthSuccess = {
                    val activeUser = auth.currentUser
                    Log.i(TAG, "AuthScreen onAuthSuccess callback: uid=${activeUser?.uid ?: "pending"}")
                    if (activeUser != null) {
                        signedInOverride = activeUser
                    }
                }
            )
        }
    } else {
        val context = LocalContext.current
        val dbResult = remember(user.uid) {
            runCatching {
                val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
                require(databaseId.isNotBlank()) { "firestore_database_id is blank" }
                FirebaseFirestore.getInstance(databaseId)
            }
        }
        val db = dbResult.getOrNull()

        if (db == null) {
            AiShortsMakerTheme(themeMode = "dark") {
                FirebaseConfigErrorScreen(
                    title = "Cloud Database Unavailable",
                    message = "Could not connect to the Vasu AI Studio Firestore database. " +
                        "Details: ${dbResult.exceptionOrNull()?.localizedMessage ?: "Configuration error"}"
                )
            }
            return
        }

        val uid = user.uid
        key(uid) {
            val studioViewModel: StudioViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val firestore = FirebaseFirestore.getInstance(databaseId)
                        StudioViewModel(
                            projectRepository = ProjectRepository(firestore),
                            geminiRepository = GeminiStudioRepository(),
                            adminRepository = AdminRepository(firestore),
                            currentUserId = uid
                        )
                    }
                }
            )
            val adminViewModel: AdminViewModel = viewModel(
                key = "admin_$uid",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val firestore = FirebaseFirestore.getInstance(databaseId)
                        AdminViewModel(adminRepository = AdminRepository(firestore))
                    }
                }
            )
            val videoGenerationViewModel: VideoGenerationViewModel = viewModel(
                key = "video_gen_$uid",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val firestore = FirebaseFirestore.getInstance(databaseId)
                        VideoGenerationViewModel(
                            videoRepository = VideoInteractionsRepository(app.applicationContext),
                            adminRepository = AdminRepository(firestore)
                        )
                    }
                }
            )
            val userProfile by studioViewModel.userProfile.collectAsStateWithLifecycle()

            AiShortsMakerTheme(themeMode = userProfile.themeMode) {
                StudioApp(
                    viewModel = studioViewModel,
                    adminViewModel = adminViewModel,
                    videoViewModel = videoGenerationViewModel,
                    onSignedOut = {
                        signedInOverride = null
                    }
                )
            }
        }
    }
}

@Composable
private fun FirebaseConfigErrorScreen(
    title: String,
    message: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp)
            .testTag("firebase_config_error_screen"),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_vasu_ai_studio_icon_1796182857561),
                    contentDescription = "Vasu AI Studio Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
                Text(
                    text = "Vasu AI Studio",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
