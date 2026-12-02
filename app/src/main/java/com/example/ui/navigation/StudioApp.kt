package com.example.ui.navigation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.createCredentialManagerSafely
import com.example.core.findActivity
import com.example.core.signOutUser
import com.example.data.model.DataUiState
import com.example.data.model.ToolType
import com.example.data.model.VideoGenMode
import com.example.data.repository.MODEL_GEMINI_FLASH_LITE
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.ProjectDetailScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.ToolWorkspaceScreen
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.screens.Video3DStudioScreen
import com.example.ui.screens.VideoGeneratorScreen
import com.example.ui.theme.AccentAmber
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.StudioViewModel
import com.example.viewmodel.VideoGenerationViewModel

const val ROUTE_HOME = "home"
const val ROUTE_TOOLS = "tools"
const val ROUTE_PROJECTS = "projects"
const val ROUTE_PROFILE = "profile"
const val ROUTE_WORKSPACE = "workspace"
const val ROUTE_3D_STUDIO = "ai_3d_video_studio"
const val ROUTE_VIDEO_GENERATOR = "ai_video_generator"
const val ROUTE_PROJECT_DETAIL = "project_detail/{projectId}"
const val ROUTE_ADMIN = "admin_panel"

private data class StudioNavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TopLevelDestinations = listOf(
    StudioNavDestination(ROUTE_HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    StudioNavDestination(ROUTE_TOOLS, "AI Tools", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    StudioNavDestination(ROUTE_PROJECTS, "Projects", Icons.Rounded.Folder, Icons.Outlined.Folder),
    StudioNavDestination(ROUTE_PROFILE, "Profile", Icons.Rounded.Person, Icons.Outlined.Person)
)

@Composable
fun StudioApp(
    viewModel: StudioViewModel,
    adminViewModel: AdminViewModel,
    videoViewModel: VideoGenerationViewModel,
    onSignedOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { createCredentialManagerSafely(context) }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val generationState by viewModel.generationState.collectAsStateWithLifecycle()
    val video3DFormState by viewModel.video3DFormState.collectAsStateWithLifecycle()
    val video3DGenerationState by viewModel.video3DGenerationState.collectAsStateWithLifecycle()
    val characterGenState by viewModel.characterGenState.collectAsStateWithLifecycle()
    val saved3DCharactersState by viewModel.saved3DCharactersState.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfig.collectAsStateWithLifecycle()
    val activeAnnouncements by viewModel.activeAnnouncements.collectAsStateWithLifecycle()
    val adminAccessState by viewModel.adminAccessState.collectAsStateWithLifecycle()
    val isAuthorizedAdmin by viewModel.isAuthorizedAdmin.collectAsStateWithLifecycle()

    val triggerSignOut: () -> Unit = {
        signOutUser(
            credentialManager = credentialManager,
            scope = scope,
            onSignOutComplete = onSignedOut
        )
    }

    if (userProfile.accountStatus == "restricted" && !isAuthorizedAdmin) {
        StudioAccessNoticeScreen(
            icon = Icons.Rounded.Block,
            iconTint = MaterialTheme.colorScheme.error,
            title = "Account Access Restricted",
            message = userProfile.restrictedReason?.takeIf { it.isNotBlank() }
                ?: "Your studio account is currently restricted by the administrator. Please contact support to restore access.",
            onSignOut = triggerSignOut
        )
        return
    }

    if (appConfig.maintenanceMode && !isAuthorizedAdmin) {
        StudioAccessNoticeScreen(
            icon = Icons.Rounded.Build,
            iconTint = AccentAmber,
            title = "Scheduled Studio Maintenance",
            message = appConfig.maintenanceMessage.ifBlank {
                "AI Shorts Maker is undergoing scheduled maintenance. Please check back shortly."
            },
            onSignOut = triggerSignOut
        )
        return
    }

    LaunchedEffect(viewModel) {
        viewModel.toastMessages.collect { message ->
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
        }
    }

    LaunchedEffect(videoViewModel) {
        videoViewModel.toastMessages.collect { message ->
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
        }
    }

    val copyToClipboard: (String, String) -> Unit = { text, toastMessage ->
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("Vasu AI Studio", text))
        }.onSuccess {
            viewModel.emitToast(toastMessage)
        }.onFailure {
            viewModel.emitToast("Could not copy text to clipboard.")
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showTopLevelNav = currentRoute in setOf(ROUTE_HOME, ROUTE_TOOLS, ROUTE_PROJECTS, ROUTE_PROFILE)

    val navigateTopLevel: (String) -> Unit = { route ->
        runCatching {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val openVideoGenerator: (VideoGenMode, String) -> Unit = { mode, prompt ->
        videoViewModel.openStudio(mode = mode, prefillPrompt = prompt)
        navController.navigate(ROUTE_VIDEO_GENERATOR)
    }

    val openToolWorkspace: (ToolType, String, String?) -> Unit = { toolType, topic, category ->
        when (toolType) {
            ToolType.AI_3D_VIDEO_STUDIO -> {
                viewModel.open3DStudio(prefillTopic = topic, prefillStyle = category)
                navController.navigate(ROUTE_3D_STUDIO)
            }
            ToolType.AI_VIDEO_GENERATOR -> {
                openVideoGenerator(VideoGenMode.TEXT_TO_VIDEO, topic)
            }
            else -> {
                viewModel.openTool(toolType, topic, category)
                navController.navigate(ROUTE_WORKSPACE)
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isWideScreen = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(14.dp),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            bottomBar = {
                if (showTopLevelNav && !isWideScreen) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && isWideScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_HOME,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 980.dp)
                    ) {
                        composable(ROUTE_HOME) {
                            HomeScreen(
                                userProfile = userProfile,
                                projectsState = projectsState,
                                announcements = activeAnnouncements,
                                isAuthorizedAdmin = isAuthorizedAdmin,
                                onOpenAdminPanel = { navController.navigate(ROUTE_ADMIN) },
                                isWideScreen = isWideScreen,
                                onOpenTool = openToolWorkspace,
                                onOpenVideoGenerator = { mode -> openVideoGenerator(mode, "") },
                                onNavigateToTools = { navigateTopLevel(ROUTE_TOOLS) },
                                onNavigateToProjects = { navigateTopLevel(ROUTE_PROJECTS) },
                                onNavigateToProfile = { navigateTopLevel(ROUTE_PROFILE) },
                                onOpenProject = { projectId ->
                                    if (projectId.isNotBlank()) {
                                        navController.navigate("project_detail/${Uri.encode(projectId)}")
                                    }
                                }
                            )
                        }

                        composable(ROUTE_TOOLS) {
                            ToolsHubScreen(
                                isWideScreen = isWideScreen,
                                disabledTools = appConfig.disabledTools.toSet(),
                                onOpenTool = { tool -> openToolWorkspace(tool, "", null) }
                            )
                        }

                        composable(ROUTE_PROJECTS) {
                            ProjectsScreen(
                                projectsState = projectsState,
                                onOpenProject = { projectId ->
                                    if (projectId.isNotBlank()) {
                                        navController.navigate("project_detail/${Uri.encode(projectId)}")
                                    }
                                },
                                onDeleteProject = { projectId ->
                                    viewModel.deleteProject(projectId)
                                },
                                onCreateNew = { navigateTopLevel(ROUTE_TOOLS) }
                            )
                        }

                        composable(ROUTE_PROFILE) {
                            val savedCount = (projectsState as? DataUiState.Success)?.data?.size ?: 0
                            ProfileSettingsScreen(
                                userProfile = userProfile,
                                savedProjectCount = savedCount,
                                adminAccessState = adminAccessState,
                                onRefreshAdminAccess = { viewModel.refreshAdminAccess(force = true) },
                                onOpenAdminPanel = { navController.navigate(ROUTE_ADMIN) },
                                onUpdateLanguage = { lang ->
                                    viewModel.updateStudioSettings(defaultLanguage = lang)
                                },
                                onUpdateTheme = { theme ->
                                    viewModel.updateStudioSettings(themeMode = theme)
                                },
                                onUpdateAiModel = { model ->
                                    viewModel.updateStudioSettings(aiModel = model)
                                },
                                onUpdateCreativity = { level ->
                                    viewModel.updateStudioSettings(creativityLevel = level)
                                },
                                onSignOut = triggerSignOut
                            )
                        }

                        composable(ROUTE_ADMIN) {
                            AdminPanelScreen(
                                viewModel = adminViewModel,
                                isWideScreen = isWideScreen,
                                onBack = { navController.popBackStack() },
                                onShareReport = { reportText ->
                                    runCatching {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "Vasu AI Studio Admin Report")
                                            putExtra(Intent.EXTRA_TEXT, reportText)
                                        }
                                        val chooser = Intent.createChooser(shareIntent, "Export Admin Report").apply {
                                            if (context.findActivity() == null) {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                        }
                                        context.startActivity(chooser)
                                    }.onFailure {
                                        viewModel.emitToast("No app available to export report.")
                                    }
                                },
                                onToast = viewModel::emitToast
                            )
                        }

                        composable(ROUTE_WORKSPACE) {
                            ToolWorkspaceScreen(
                                formState = formState,
                                generationState = generationState,
                                onUpdateForm = viewModel::updateForm,
                                onGenerate = { viewModel.generateContent() },
                                onRetryWithFastModel = viewModel::retryWithFastModel,
                                onGenerateMoreIdeas = viewModel::generateMoreViralIdeas,
                                onSaveProject = viewModel::saveCurrentGeneration,
                                onCopyText = copyToClipboard,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(ROUTE_3D_STUDIO) {
                            Video3DStudioScreen(
                                formState = video3DFormState,
                                generationState = video3DGenerationState,
                                characterGenState = characterGenState,
                                savedCharactersState = saved3DCharactersState,
                                activeGeminiModel = userProfile.aiModel,
                                onUpdateForm = viewModel::update3DForm,
                                onGenerateTextTo3D = { viewModel.generate3DTextToVideo() },
                                onRetryTextTo3DFastModel = {
                                    viewModel.generate3DTextToVideo(overrideModel = MODEL_GEMINI_FLASH_LITE)
                                },
                                onGenerateImageTo3D = { bitmap ->
                                    viewModel.generate3DImageToVideo(bitmap)
                                },
                                onRetryImageTo3DFastModel = { bitmap ->
                                    viewModel.generate3DImageToVideo(bitmap, overrideModel = MODEL_GEMINI_FLASH_LITE)
                                },
                                onGenerateCharacter = { viewModel.generate3DCharacter() },
                                onRetryCharacterFastModel = {
                                    viewModel.generate3DCharacter(overrideModel = MODEL_GEMINI_FLASH_LITE)
                                },
                                onSaveCharacter = viewModel::saveGenerated3DCharacter,
                                onSelectSavedCharacter = viewModel::selectSavedCharacterForScene,
                                onClearSelectedCharacter = viewModel::clearSelectedCharacter,
                                onDeleteSavedCharacter = viewModel::deleteSaved3DCharacter,
                                onSaveProject = viewModel::saveCurrent3DProject,
                                onFormatExportPlan = viewModel::formatExportable3DScenePlan,
                                onCopyText = copyToClipboard,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(ROUTE_VIDEO_GENERATOR) {
                            val videoForm by videoViewModel.formState.collectAsStateWithLifecycle()
                            val videoUiState by videoViewModel.uiState.collectAsStateWithLifecycle()
                            val recentClips by videoViewModel.recentCachedFiles.collectAsStateWithLifecycle()
                            VideoGeneratorScreen(
                                formState = videoForm,
                                uiState = videoUiState,
                                recentCachedFiles = recentClips,
                                onSelectMode = videoViewModel::setMode,
                                onSelectAspectRatio = videoViewModel::setAspectRatio,
                                onUpdateForm = videoViewModel::updateForm,
                                onGenerate = { bitmap ->
                                    videoViewModel.generateVideo(
                                        referenceBitmap = bitmap,
                                        userProfile = userProfile,
                                        appConfig = appConfig,
                                        isAuthorizedAdmin = isAuthorizedAdmin
                                    )
                                },
                                onCancelGeneration = videoViewModel::cancelGeneration,
                                onSaveToGallery = videoViewModel::saveCurrentVideoToGallery,
                                onOpenCachedVideo = videoViewModel::openCachedVideo,
                                onToast = videoViewModel::emitToast,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = ROUTE_PROJECT_DETAIL,
                            arguments = listOf(navArgument("projectId") { type = NavType.StringType })
                        ) { entry ->
                            val projectId = entry.arguments?.getString("projectId").orEmpty()
                            val projects = (projectsState as? DataUiState.Success)?.data.orEmpty()
                            val project = projects.firstOrNull { it.id == projectId }
                            ProjectDetailScreen(
                                project = project,
                                onBack = { navController.popBackStack() },
                                onRename = { id, newTitle -> viewModel.renameProject(id, newTitle) },
                                onDelete = { id ->
                                    viewModel.deleteProject(id) {
                                        navController.popBackStack()
                                    }
                                },
                                onCopyText = copyToClipboard
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioAccessNoticeScreen(
    icon: ImageVector,
    iconTint: androidx.compose.ui.graphics.Color,
    title: String,
    message: String,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, iconTint.copy(alpha = 0.5f)),
            modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("notice_sign_out_button")
                ) {
                    Text("Sign Out")
                }
            }
        }
    }
}
