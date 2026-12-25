package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.data.performSignOut
import com.example.core.model.AdminRole
import com.example.core.model.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.screens.AnalyticsModule
import com.example.ui.screens.AppSettingsModule
import com.example.ui.screens.AppUpdatesModule
import com.example.ui.screens.AuditLogModule
import com.example.ui.screens.AutomationModule
import com.example.ui.screens.ContentScreen
import com.example.ui.screens.ControlScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DatabaseBackupModule
import com.example.ui.screens.DeveloperToolsModule
import com.example.ui.screens.ImportExportModule
import com.example.ui.screens.InsightsMoreScreen
import com.example.ui.screens.MaintenanceModule
import com.example.ui.screens.NotificationsModule
import com.example.ui.screens.PreservedDownloadsModule
import com.example.ui.screens.RemoteConfigModule
import com.example.ui.screens.SecurityRbacModule
import com.example.ui.screens.UsersScreen
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.MovieBoxAdminTheme
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusError
import com.example.ui.viewmodel.AdminViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            MovieBoxAdminTheme {
                MovieBoxAdminRoot()
            }
        }
    }
}

private data class NavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val MAIN_TABS = listOf(
    NavTab("Dashboard", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
    NavTab("Content", Icons.Rounded.Movie, Icons.Outlined.Movie, "nav_content"),
    NavTab("Control", Icons.Rounded.Tune, Icons.Outlined.Tune, "nav_control"),
    NavTab("Users", Icons.Rounded.Group, Icons.Outlined.Group, "nav_users"),
    NavTab("More", Icons.Rounded.GridView, Icons.Outlined.GridView, "nav_more")
)

@Composable
private fun MovieBoxAdminRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedAdminShell(
                userId = user.uid,
                userEmail = user.email.orEmpty(),
                displayName = user.displayName.orEmpty()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedAdminShell(
    userId: String,
    userEmail: String,
    displayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: AdminViewModel = viewModel(
        key = userId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as MovieBoxAdminApp
                AdminViewModel(
                    repository = app.container.adminRepository,
                    updateManager = app.container.updateManager,
                    databaseId = app.container.databaseId,
                    currentUserId = userId,
                    currentUserEmail = userEmail,
                    currentUserDisplayName = displayName
                )
            }
        }
    )

    val roleState by viewModel.roleState.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    when (val r = roleState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier.fillMaxSize().background(ObsidianBlack),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = CinemaRed)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Verifying operator permissions...", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            return
        }
        is UiState.Success -> {
            if (r.data == AdminRole.UNAUTHORIZED) {
                Box(
                    modifier = Modifier.fillMaxSize().background(ObsidianBlack).padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.Block, contentDescription = null, tint = StatusError)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Access Restricted", style = MaterialTheme.typography.headlineMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Signed in as $userEmail, which does not have an active admin role in Firestore. Ask your Super Admin to grant access for UID:\n$userId",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = { performSignOut(credentialManager, scope) },
                            colors = ButtonDefaults.buttonColors(containerColor = CinemaRed)
                        ) { Text("Sign Out") }
                    }
                }
                return
            }
        }
        is UiState.Error -> Unit
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var activeModule by rememberSaveable { mutableStateOf<String?>(null) }

    if (activeModule != null) {
        BackHandler { activeModule = null }
    } else if (selectedTab != 0) {
        BackHandler { selectedTab = 0 }
    }

    val moduleTitle = when (activeModule) {
        "analytics" -> "Analytics"
        "updates" -> "App Updates & Self-Update"
        "downloads" -> "Preserved Downloads"
        "notifications" -> "Notifications"
        "settings" -> "App Settings"
        "remote_config" -> "Remote Configuration"
        "security" -> "Security & RBAC"
        "maintenance" -> "Maintenance & Emergency"
        "database" -> "Database & Backup"
        "automation" -> "Automation"
        "import_export" -> "Import & Export"
        "developer" -> "Developer Tools"
        "audit" -> "Audit Log"
        else -> ""
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(ObsidianBlack)) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBlack,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (activeModule != null) {
                    TopAppBar(
                        title = { Text(moduleTitle, style = MaterialTheme.typography.titleLarge) },
                        navigationIcon = {
                            IconButton(onClick = { activeModule = null }) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = CharcoalSurface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            },
            bottomBar = {
                if (!useRail && activeModule == null) {
                    NavigationBar(
                        containerColor = CharcoalSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        MAIN_TABS.forEachIndexed { idx, tab ->
                            val selected = selectedTab == idx
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CinemaRed,
                                    selectedTextColor = CinemaRed,
                                    indicatorColor = CinemaRed.copy(alpha = 0.16f)
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail && activeModule == null) {
                    NavigationRail(containerColor = CharcoalSurface) {
                        Spacer(modifier = Modifier.height(12.dp))
                        MAIN_TABS.forEachIndexed { idx, tab ->
                            val selected = selectedTab == idx
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = idx },
                                icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CinemaRed,
                                    selectedTextColor = CinemaRed,
                                    indicatorColor = CinemaRed.copy(alpha = 0.16f)
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (activeModule) {
                        "analytics" -> AnalyticsModule(viewModel)
                        "updates" -> AppUpdatesModule(viewModel)
                        "downloads" -> PreservedDownloadsModule(viewModel)
                        "notifications" -> NotificationsModule(viewModel)
                        "settings" -> AppSettingsModule(viewModel)
                        "remote_config" -> RemoteConfigModule(viewModel)
                        "security" -> SecurityRbacModule(viewModel)
                        "maintenance" -> MaintenanceModule(viewModel)
                        "database" -> DatabaseBackupModule(viewModel)
                        "automation" -> AutomationModule(viewModel)
                        "import_export" -> ImportExportModule(viewModel)
                        "developer" -> DeveloperToolsModule(viewModel)
                        "audit" -> AuditLogModule(viewModel)
                        null -> when (selectedTab) {
                            0 -> DashboardScreen(
                                viewModel = viewModel,
                                onNavigateTab = { selectedTab = it },
                                onOpenModule = { activeModule = it }
                            )
                            1 -> ContentScreen(viewModel)
                            2 -> ControlScreen(viewModel)
                            3 -> UsersScreen(viewModel)
                            else -> InsightsMoreScreen(
                                viewModel = viewModel,
                                onOpenModule = { activeModule = it },
                                onSignOut = { performSignOut(credentialManager, scope) }
                            )
                        }
                    }
                }
            }
        }
    }
}
