package com.fractanomics.crosstraining.ui.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.fractanomics.crosstraining.data.model.UserRole
import com.fractanomics.crosstraining.data.firebase.AuthUser
import com.fractanomics.crosstraining.ui.AppViewModel
import com.fractanomics.crosstraining.ui.components.LiveSessionDock
import com.fractanomics.crosstraining.ui.draft.LiveSessionDockResolver
import com.fractanomics.crosstraining.ui.screens.CyclesScreen
import com.fractanomics.crosstraining.ui.screens.HistoryScreen
import com.fractanomics.crosstraining.ui.screens.LibraryScreen
import com.fractanomics.crosstraining.ui.screens.LogSessionScreen
import com.fractanomics.crosstraining.ui.screens.LoginWelcomeScreen
import com.fractanomics.crosstraining.ui.screens.ProfileScreen
import com.fractanomics.crosstraining.ui.screens.ProgressMode
import com.fractanomics.crosstraining.ui.screens.ProgressScreen
import com.fractanomics.crosstraining.ui.screens.SessionEditorScreen
import com.fractanomics.crosstraining.ui.screens.TimerScreen
import com.fractanomics.crosstraining.ui.timer.NotificationPermissionHelper
import com.fractanomics.crosstraining.ui.timer.TimerEngineProvider
import com.fractanomics.crosstraining.ui.timer.TimerPhase
import com.fractanomics.crosstraining.ui.timer.TimerService
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Top-level navigation bar destinations. */
enum class BottomDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    LOG("log", "Log", Icons.Filled.FitnessCenter),
    HISTORY("history", "History", Icons.Filled.History),
    PROGRESS("progress", "Progress", Icons.Filled.BarChart),
    CYCLES("cycles", "Cycles", Icons.Filled.CalendarMonth),
    LIBRARY("library", "Library", Icons.AutoMirrored.Filled.MenuBook)
}

/** Drawer destinations grouped by purpose. */
enum class DrawerItem(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val section: DrawerSection
) {
    // Workouts Section (Athlete primary)
    LOG("log", "Log Workout", "Active training session", Icons.Filled.FitnessCenter, DrawerSection.WORKOUTS),
    HISTORY("history", "Session History", "Past logged workouts", Icons.Filled.History, DrawerSection.WORKOUTS),
    PROGRESS("progress", "Progress & Analytics", "Charts, volume & PRs", Icons.Filled.BarChart, DrawerSection.WORKOUTS),
    WEIGHT("progress", "Body Weight", "Weight log & trend analytics", Icons.Filled.MonitorWeight, DrawerSection.WORKOUTS),

    // Tools & Planning Section (Coach primary)
    CYCLES("cycles", "Training Cycles", "Periodization & blocks", Icons.Filled.CalendarMonth, DrawerSection.PROGRAMMING),
    LIBRARY("library", "Movement Library", "Exercises & daily routines", Icons.AutoMirrored.Filled.MenuBook, DrawerSection.PROGRAMMING),
    TIMER("timer", "Workout Timers", "Stopwatch, EMOM, Tabata", Icons.Filled.Timer, DrawerSection.TOOLS),

    // Account & Settings
    PROFILE("profile", "Profile & Settings", "Account, theme & cloud backup", Icons.Filled.AccountCircle, DrawerSection.ACCOUNT)
}

enum class DrawerSection(val header: String) {
    WORKOUTS("Workouts"),
    PROGRAMMING("Programming & Planning"),
    TOOLS("Tools & Timers"),
    ACCOUNT("Settings & Account")
}

private data class TimerDockMeta(
    val isActive: Boolean = false,
    val sourceBlockKey: String? = null,
    val queuedBlockKeys: Set<String> = emptySet(),
    val isLogSessionOrigin: Boolean = false
)

@Composable
fun AppNavigation(
    viewModel: AppViewModel,
    pendingRoute: String? = null,
    onRouteHandled: () -> Unit = {}
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val demoMode by viewModel.demoMode.collectAsStateWithLifecycle()
    val authUser by viewModel.authUser.collectAsStateWithLifecycle()
    val userRole by viewModel.userRole.collectAsStateWithLifecycle()
    val currentProgressMode by viewModel.progressMode.collectAsStateWithLifecycle()
    val activeWorkoutSummary by viewModel.activeWorkoutSummary.collectAsStateWithLifecycle()
    val libraryDraftsSummary by viewModel.libraryDraftsSummary.collectAsStateWithLifecycle()
    val isHistoryEditorDirty by viewModel.isHistoryEditorDirty.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val timerEngine = remember(context) { TimerEngineProvider.get(context) }
    val timerDockMeta by remember(timerEngine) {
        timerEngine.snapshot
            .map { snap ->
                TimerDockMeta(
                    isActive = snap.phase != TimerPhase.IDLE,
                    sourceBlockKey = snap.activeConfig.sourceBlockKey,
                    queuedBlockKeys = snap.queuedStages
                        .mapNotNull { it.config.sourceBlockKey?.takeIf(String::isNotBlank) }
                        .toSet(),
                    isLogSessionOrigin = LiveSessionDockResolver.isLogSessionTimer(snap)
                )
            }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = TimerDockMeta())

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            TimerService.startService(context)
        }
    }

    val requestNotificationAndStartService: () -> Unit = {
        NotificationPermissionHelper.handleTimerStartWithPermission(
            context = context,
            onPermissionRequired = {
                permissionLauncher.launch(NotificationPermissionHelper.POST_NOTIFICATIONS)
            },
            onStartService = {
                TimerService.startService(context)
            }
        )
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.flushActiveWorkoutDraftNow()
                viewModel.flushLibraryDraftsNow()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var guestModeAccepted by remember { mutableStateOf(false) }
    val isAuthenticated = !authUser?.email.isNullOrBlank() || guestModeAccepted || pendingRoute != null

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    LaunchedEffect(pendingRoute) {
        if (pendingRoute != null) {
            if (!guestModeAccepted && authUser?.email.isNullOrBlank()) {
                guestModeAccepted = true
            }
            navController.navigate(pendingRoute) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            onRouteHandled()
        }
    }

    if (!isAuthenticated) {
        LoginWelcomeScreen(
            viewModel = viewModel,
            snackbar = snackbarHostState,
            onContinueAsGuest = {
                guestModeAccepted = true
            }
        )
    } else {
        val backStackEntry = navController.currentBackStackEntryAsState().value
        val currentRoute = backStackEntry?.destination?.route
        val dockUiState = LiveSessionDockResolver.resolve(
            currentRoute = currentRoute,
            summary = activeWorkoutSummary,
            isTimerActive = timerDockMeta.isActive,
            timerSourceBlockKey = timerDockMeta.sourceBlockKey,
            timerQueuedBlockKeys = timerDockMeta.queuedBlockKeys,
            isTimerLogSessionOrigin = timerDockMeta.isLogSessionOrigin
        )
        val showLibraryNavBadge = libraryDraftsSummary.hasAnyDraft && currentRoute != BottomDestination.LIBRARY.route
        val showDrawerLibraryDraftBadge = libraryDraftsSummary.hasAnyDraft

        var pendingDockSwitchAction by remember { mutableStateOf<(() -> Unit)?>(null) }

        val navigateTopLevel: (String) -> Unit = { route ->
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }

        val navigateWithDirtyEditGuard: (() -> Unit) -> Unit = { action ->
            if (currentRoute?.startsWith("sessionEditor/") == true && isHistoryEditorDirty) {
                pendingDockSwitchAction = action
            } else {
                action()
            }
        }

        val pendingAction = pendingDockSwitchAction
        if (pendingAction != null) {
            AlertDialog(
                onDismissRequest = { pendingDockSwitchAction = null },
                title = { Text("Discard unsaved changes?") },
                text = { Text("You have unsaved edits to this workout log. Discard them and switch?") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pendingDockSwitchAction = null
                            viewModel.setHistoryEditorDirty(false)
                            pendingAction()
                        }
                    ) {
                        Text("Discard", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDockSwitchAction = null }) {
                        Text("Keep editing")
                    }
                }
            )
        }

        val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }
        val openTimer: () -> Unit = { navigateTopLevel(DrawerItem.TIMER.route) }

        val athleteBottomDests = listOf(BottomDestination.LOG, BottomDestination.HISTORY, BottomDestination.PROGRESS)
        val coachBottomDests = listOf(BottomDestination.CYCLES, BottomDestination.LIBRARY, BottomDestination.PROGRESS)
        val currentBottomDests = if (userRole.isCoach) coachBottomDests else athleteBottomDests

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    modifier = Modifier.width(320.dp)
                ) {
                    AppDrawerContent(
                        authUser = authUser,
                        currentRoute = currentRoute,
                        currentProgressMode = currentProgressMode,
                        demoMode = demoMode,
                        userRole = userRole,
                        showDrawerActiveBadge = dockUiState.showDrawerActiveBadge,
                        showDrawerLibraryDraftBadge = showDrawerLibraryDraftBadge,
                        onToggleRole = {
                            navigateWithDirtyEditGuard {
                                val newRole = if (userRole.isCoach) UserRole.ATHLETE else UserRole.COACH
                                viewModel.setUserRole(newRole)
                                // Navigate to default starting tab for new role
                                val targetRoute = if (newRole.isCoach) BottomDestination.CYCLES.route else BottomDestination.LOG.route
                                navController.navigate(targetRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        onToggleDemoMode = { enabled -> viewModel.setDemoMode(enabled) },
                        onSelectDrawerItem = { item ->
                            scope.launch { drawerState.close() }
                            navigateWithDirtyEditGuard {
                                if (item == DrawerItem.WEIGHT) {
                                    viewModel.setProgressMode(ProgressMode.BODY_WEIGHT)
                                } else if (item == DrawerItem.PROGRESS) {
                                    viewModel.setProgressMode(ProgressMode.BY_EXERCISE)
                                }
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        onCloseDrawer = { scope.launch { drawerState.close() } }
                    )
                }
            }
        ) {
            Scaffold(
                bottomBar = {
                    Column {
                        LiveSessionDock(
                            uiState = dockUiState,
                            timerEngine = timerEngine,
                            onResumeWorkout = {
                                navigateWithDirtyEditGuard {
                                    navigateTopLevel(BottomDestination.LOG.route)
                                }
                            },
                            onOpenTimerTarget = { isLinkedToWorkout ->
                                navigateWithDirtyEditGuard {
                                    if (isLinkedToWorkout) {
                                        viewModel.requestOpenInSessionTimerSheet()
                                        navigateTopLevel(BottomDestination.LOG.route)
                                    } else {
                                        navigateTopLevel(DrawerItem.TIMER.route)
                                    }
                                }
                            },
                            onStartTimerService = requestNotificationAndStartService
                        )
                        if (demoMode) DemoBanner()
                        PrimaryNavigationBar(
                            destinations = currentBottomDests,
                            currentRoute = currentRoute,
                            showLogBadge = dockUiState.showLogNavBadge,
                            showLibraryBadge = showLibraryNavBadge,
                            onNavigate = { dest ->
                                navigateWithDirtyEditGuard { navigateTopLevel(dest.route) }
                            }
                        )
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = if (userRole.isCoach) BottomDestination.CYCLES.route else BottomDestination.LOG.route
                ) {
                    composable(BottomDestination.LOG.route) {
                        LogSessionScreen(
                            viewModel = viewModel,
                            outerPadding = innerPadding,
                            onOpenDrawer = openDrawer,
                            onOpenTimer = openTimer,
                            onNavigateToCycles = { openCreate ->
                                if (openCreate) {
                                    viewModel.requestOpenCreateCycleDialog()
                                }
                                navigateTopLevel(BottomDestination.CYCLES.route)
                            }
                        )
                    }
                    composable(BottomDestination.HISTORY.route) {
                        HistoryScreen(
                            viewModel = viewModel,
                            outerPadding = innerPadding,
                            onOpenEditor = { sessionId, copy, focusBlockId ->
                                navController.navigate(buildSessionEditorRoute(sessionId, copy, focusBlockId))
                            },
                            onOpenDrawer = openDrawer,
                            onOpenTimer = openTimer
                        )
                    }
                    composable(
                        route = SESSION_EDITOR_ROUTE_PATTERN,
                        arguments = listOf(
                            navArgument("sessionId") { type = NavType.LongType },
                            navArgument("copy") { type = NavType.BoolType },
                            navArgument("focusBlockId") {
                                type = NavType.LongType
                                defaultValue = NO_FOCUS_BLOCK_ID
                            }
                        )
                    ) { entry ->
                        SessionEditorScreen(
                            viewModel = viewModel,
                            outerPadding = innerPadding,
                            sessionId = entry.arguments?.getLong("sessionId") ?: 0L,
                            copy = entry.arguments?.getBoolean("copy") ?: false,
                            initialFocusBlockId = entry.arguments?.getLong("focusBlockId")
                                ?.takeIf { it > 0L },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(BottomDestination.PROGRESS.route) {
                        ProgressScreen(
                            viewModel = viewModel,
                            outerPadding = innerPadding,
                            onOpenDrawer = openDrawer,
                            onOpenTimer = openTimer,
                            onNavigateToRoutinesLibrary = {
                                viewModel.requestOpenLibraryTab(0)
                                navController.navigate(BottomDestination.LIBRARY.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                    composable(BottomDestination.CYCLES.route) {
                        CyclesScreen(
                            viewModel = viewModel,
                            outerPadding = innerPadding,
                            onOpenDrawer = openDrawer,
                            onOpenTimer = openTimer
                        )
                    }
                    composable(BottomDestination.LIBRARY.route) {
                        LibraryScreen(
                            viewModel = viewModel,
                            outerPadding = innerPadding,
                            onOpenDrawer = openDrawer,
                            onOpenTimer = openTimer,
                            onLogBlock = { blockId ->
                                viewModel.requestLogAvailableBlock(blockId)
                                navController.navigate(BottomDestination.LOG.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onLogRoutine = { routineId ->
                                viewModel.requestLogDailyRoutine(routineId)
                                navController.navigate(BottomDestination.LOG.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                    composable(DrawerItem.TIMER.route) {
                        val defaultTransitionSeconds by viewModel.defaultTransitionSeconds.collectAsStateWithLifecycle()
                        val pendingIsoLaunch by viewModel.pendingIsometricTimerLaunch.collectAsStateWithLifecycle()
                        val activeIsoCtx by viewModel.activeIsometricTimerContext.collectAsStateWithLifecycle()
                        TimerScreen(
                            outerPadding = innerPadding,
                            onOpenDrawer = openDrawer,
                            defaultTransitionSeconds = defaultTransitionSeconds,
                            pendingIsometricLaunch = pendingIsoLaunch,
                            activeIsometricContext = activeIsoCtx,
                            onConsumeIsometricLaunch = { viewModel.consumePendingIsometricTimerLaunch() },
                            onSetActiveIsometricContext = { viewModel.setActiveIsometricTimerContext(it) },
                            onLogIsometricDone = { ctx ->
                                viewModel.logIsometric(
                                    exerciseId = ctx.exerciseId,
                                    sourceType = ctx.sourceType,
                                    routineId = ctx.routineId
                                )
                                viewModel.clearActiveIsometricTimerContext()
                            }
                        )
                    }
                    composable(DrawerItem.PROFILE.route) {
                        ProfileScreen(
                            viewModel = viewModel,
                            snackbar = snackbarHostState,
                            outerPadding = innerPadding,
                            onOpenDrawer = openDrawer,
                            onOpenTimer = openTimer,
                            onNavigateToWeight = {
                                viewModel.setProgressMode(ProgressMode.BODY_WEIGHT)
                                navController.navigate(BottomDestination.PROGRESS.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

/** Persistent strip shown above the nav bar while demo data is active. */
@Composable
private fun DemoBanner() {
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer) {
        Text(
            "Demo data — your real data is untouched",
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            textAlign = TextAlign.Center
        )
    }
}

/** Modern fixed Material 3 Bottom Navigation Bar. */
@Composable
private fun PrimaryNavigationBar(
    destinations: List<BottomDestination>,
    currentRoute: String?,
    showLogBadge: Boolean = false,
    showLibraryBadge: Boolean = false,
    onNavigate: (BottomDestination) -> Unit
) {
    NavigationBar(
        tonalElevation = 6.dp
    ) {
        destinations.forEach { dest ->
            val selected = currentRoute == dest.route
            val badgeDescription = when {
                dest == BottomDestination.LOG && showLogBadge -> "Log, workout in progress"
                dest == BottomDestination.LIBRARY && showLibraryBadge -> "Library, unsaved draft"
                else -> null
            }
            val isBadged = badgeDescription != null
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigate(dest) },
                modifier = if (badgeDescription != null) {
                    Modifier.semantics { contentDescription = badgeDescription }
                } else {
                    Modifier
                },
                icon = {
                    if (isBadged) {
                        BadgedBox(
                            badge = {
                                Badge(containerColor = MaterialTheme.colorScheme.primary)
                            }
                        ) {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = null
                            )
                        }
                    } else {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = dest.label
                        )
                    }
                },
                label = {
                    Text(
                        dest.label,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            )
        }
    }
}

/** Slide-out Navigation Drawer content with categorized sections and Role Switcher. */
@Composable
private fun AppDrawerContent(
    authUser: AuthUser?,
    currentRoute: String?,
    currentProgressMode: ProgressMode,
    demoMode: Boolean,
    userRole: UserRole,
    showDrawerActiveBadge: Boolean = false,
    showDrawerLibraryDraftBadge: Boolean = false,
    onToggleRole: () -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onSelectDrawerItem: (DrawerItem) -> Unit,
    onCloseDrawer: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Drawer Header with User/App Branding
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.FitnessCenter,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column {
                    Text(
                        "CrossTraining",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val email = authUser?.email
                    Text(
                        if (!email.isNullOrBlank()) email else "Guest Athlete",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onCloseDrawer) {
                Icon(Icons.Filled.Close, contentDescription = "Close Menu")
            }
        }

        // Active Role Banner & Quick Switcher
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (userRole.isCoach) {
                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(userRole.emoji, style = MaterialTheme.typography.titleMedium)
                    Column {
                        Text(
                            userRole.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (userRole.isCoach) "Programmer View" else "Athlete View",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedButton(
                    onClick = onToggleRole,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(32.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        if (userRole.isCoach) "To Athlete" else "To Coach",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Data Mode Quick Switcher Row
        DataModeDrawerRow(
            demoMode = demoMode,
            onToggle = onToggleDemoMode
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        // Dynamic Drawer Sections based on Active Role
        val visibleSections = if (userRole.isCoach) {
            listOf(DrawerSection.PROGRAMMING, DrawerSection.WORKOUTS, DrawerSection.TOOLS, DrawerSection.ACCOUNT)
        } else {
            listOf(DrawerSection.WORKOUTS, DrawerSection.PROGRAMMING, DrawerSection.TOOLS, DrawerSection.ACCOUNT)
        }

        visibleSections.forEach { section ->
            Text(
                text = section.header.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )

            val sectionItems = DrawerItem.entries.filter { it.section == section }
            sectionItems.forEach { item ->
                val selected = when (item) {
                    DrawerItem.WEIGHT -> currentRoute == BottomDestination.PROGRESS.route && currentProgressMode == ProgressMode.BODY_WEIGHT
                    DrawerItem.PROGRESS -> currentRoute == BottomDestination.PROGRESS.route && currentProgressMode != ProgressMode.BODY_WEIGHT
                    else -> currentRoute == item.route
                }
                val badgeLabel = when {
                    item == DrawerItem.LOG && showDrawerActiveBadge -> "Active"
                    item == DrawerItem.LIBRARY && showDrawerLibraryDraftBadge -> "Draft"
                    else -> null
                }
                NavigationDrawerItem(
                    icon = { Icon(item.icon, contentDescription = item.title) },
                    label = {
                        Column {
                            Text(item.title, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                            Text(
                                item.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    badge = if (badgeLabel != null) {
                        {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = badgeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    } else {
                        null
                    },
                    selected = selected,
                    onClick = { onSelectDrawerItem(item) },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        }

        Spacer(modifier = Modifier.weight(1f))

        // Footer info
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "v3.1.0",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
            if (demoMode) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Text(
                        "DEMO ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

/** Quick toggle row in Navigation Drawer for switching between Real Data and Demo Data. */
@Composable
fun DataModeDrawerRow(
    demoMode: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (demoMode) {
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
        },
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.Storage,
                    contentDescription = null,
                    tint = if (demoMode) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = if (demoMode) "Demo Data" else "Real Data (Default)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (demoMode) "crosstraining-demo.db" else "crosstraining.db",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Switch(
                checked = demoMode,
                onCheckedChange = onToggle
            )
        }
    }
}

/** Route template for the Edit/Copy session editor (optional `focusBlockId` query arg). */
internal const val SESSION_EDITOR_ROUTE_PATTERN =
    "sessionEditor/{sessionId}/{copy}?focusBlockId={focusBlockId}"

/** Sentinel meaning "no block to focus" for the `focusBlockId` nav argument. */
internal const val NO_FOCUS_BLOCK_ID = -1L

/**
 * Builds the concrete session editor route. When [focusBlockId] is a positive id the editor
 * scrolls to that persisted block after hydration.
 */
internal fun buildSessionEditorRoute(sessionId: Long, copy: Boolean, focusBlockId: Long? = null): String {
    val base = "sessionEditor/$sessionId/$copy"
    return if (focusBlockId != null && focusBlockId > 0L) "$base?focusBlockId=$focusBlockId" else base
}
