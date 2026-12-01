package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import com.example.ui.navigation.StudioApp
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.AiShortsMakerTheme
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.StudioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        // STEP 2: Enable Edge-to-Edge with dark status & navigation bar styling
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            AppRoot()
        }
    }
}

@Composable
private fun AppRoot() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AiShortsMakerTheme(themeMode = "dark") {
            AuthScreen(onAuthSuccess = { /* authStateFlow updates reactively */ })
        }
    } else {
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
                        val db = FirebaseFirestore.getInstance(databaseId)
                        StudioViewModel(
                            projectRepository = ProjectRepository(db),
                            geminiRepository = GeminiStudioRepository(),
                            adminRepository = AdminRepository(db),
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
                        val db = FirebaseFirestore.getInstance(databaseId)
                        AdminViewModel(adminRepository = AdminRepository(db))
                    }
                }
            )
            val userProfile by studioViewModel.userProfile.collectAsStateWithLifecycle()

            AiShortsMakerTheme(themeMode = userProfile.themeMode) {
                StudioApp(
                    viewModel = studioViewModel,
                    adminViewModel = adminViewModel,
                    onSignedOut = { /* authStateFlow transitions back to AuthScreen */ }
                )
            }
        }
    }
}
