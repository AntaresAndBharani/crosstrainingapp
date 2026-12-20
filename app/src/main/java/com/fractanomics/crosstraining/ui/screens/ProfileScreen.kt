package com.fractanomics.crosstraining.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Palette
import com.fractanomics.crosstraining.data.model.UserRole
import com.fractanomics.crosstraining.data.model.WeeklyBodyWeightWeights
import com.fractanomics.crosstraining.ui.components.WeeklyBodyWeightWeightsEditorContent
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Switch
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.fractanomics.crosstraining.data.firebase.CloudSyncErrorMapper
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fractanomics.crosstraining.data.firebase.SyncStatus
import com.fractanomics.crosstraining.data.analytics.WeightAnalytics
import com.fractanomics.crosstraining.data.model.WeightEntry
import com.fractanomics.crosstraining.ui.AppViewModel
import com.fractanomics.crosstraining.ui.components.AppNumericTextField
import com.fractanomics.crosstraining.ui.components.DestructiveConfirmationDialog
import com.fractanomics.crosstraining.ui.theme.AppThemeMode
import com.fractanomics.crosstraining.ui.theme.DarkColors
import com.fractanomics.crosstraining.ui.theme.DarkHighContrastColors
import com.fractanomics.crosstraining.ui.theme.LightColors
import com.fractanomics.crosstraining.ui.theme.LightHighContrastColors
import com.fractanomics.crosstraining.ui.timer.ContinuousTimerUiResolver
import com.fractanomics.crosstraining.ui.timer.WorkoutTimerQueueBuilder
import androidx.compose.material.icons.filled.Close
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: AppViewModel,
    snackbar: SnackbarHostState,
    outerPadding: PaddingValues = PaddingValues(),
    onOpenDrawer: () -> Unit = {},
    onOpenTimer: () -> Unit = {},
    onNavigateToWeight: () -> Unit = {}
) {
    val authUser by viewModel.authUser.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val lastSyncError by viewModel.lastSyncError.collectAsStateWithLifecycle()
    val legacySessionRequiresReauth by viewModel.legacySessionRequiresReauth.collectAsStateWithLifecycle()
    val currentThemeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val currentUserRole by viewModel.userRole.collectAsStateWithLifecycle()
    val demoMode by viewModel.demoMode.collectAsStateWithLifecycle()
    val weightEntries by viewModel.weightEntries.collectAsStateWithLifecycle()
    val weightUnit by viewModel.weightUnit.collectAsStateWithLifecycle()
    val defaultTransitionSeconds by viewModel.defaultTransitionSeconds.collectAsStateWithLifecycle()
    val defaultHorizonWeights by viewModel.weeklyBodyWeightWeights.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val credentialManager = remember { CredentialManager.create(context) }

    var showAuthModal by remember { mutableStateOf(false) }
    var authModalPrompt by remember { mutableStateOf<String?>(null) }
    var showResetDemoConfirm by remember { mutableStateOf(false) }
    var isCooldownActive by remember { mutableStateOf(false) }
    var cooldownJob by remember { mutableStateOf<Job?>(null) }

    fun launchSignInAgain() {
        scope.launch {
            try {
                val serverClientId = runCatching {
                    val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
                    if (resId != 0) context.getString(resId) else null
                }.getOrNull() ?: "384900244521.apps.googleusercontent.com"

                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(serverClientId)
                    .setAutoSelectEnabled(false)
                    .build()

                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()

                val result = credentialManager.getCredential(request = request, context = context)
                val credential = result.credential
                if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                    viewModel.logInWithGoogle(googleIdTokenCredential.idToken, remember = true) { ok, err ->
                        if (ok) {
                            val displayName = googleIdTokenCredential.displayName ?: googleIdTokenCredential.id
                            scope.launch { snackbar.showSnackbar("Welcome back, $displayName!") }
                            // Serialized by UserCloudSyncManager.syncMutex after logInWithGoogle download completes
                            viewModel.triggerCloudSync { }
                        } else {
                            scope.launch { snackbar.showSnackbar(err ?: "Sign in failed") }
                        }
                    }
                } else {
                    authModalPrompt = "Please sign in again to connect your cloud account"
                    showAuthModal = true
                }
            } catch (e: GetCredentialCancellationException) {
                // User cancelled sheet explicitly
            } catch (e: Exception) {
                authModalPrompt = "Please sign in again to connect your cloud account"
                showAuthModal = true
            }
        }
    }

    Scaffold(
        modifier = Modifier.padding(bottom = outerPadding.calculateBottomPadding()),
        topBar = {
            TopAppBar(
                title = { Text("Profile & Settings") },
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(Icons.Filled.Menu, contentDescription = "Open Menu")
                    }
                },
                actions = {
                    IconButton(onClick = onOpenTimer) {
                        Icon(Icons.Filled.Timer, contentDescription = "Quick Timer")
                    }
                }
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Legacy Session Security Re-Auth Banner
            if (legacySessionRequiresReauth) {
                LegacySessionReauthBanner(
                    onSignInAgain = { launchSignInAgain() },
                    onDismiss = { viewModel.dismissLegacyReauthPrompt() }
                )
            }

            // User Profile Card
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.AccountCircle,
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val email = authUser?.email
                        if (!email.isNullOrBlank()) {
                            Text(email, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Permanent Account · Cloud Sync Active", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        } else {
                            Text("Guest Athlete", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Anonymous session — Sign in to sync history", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (authUser?.email.isNullOrBlank()) {
                        Button(onClick = { showAuthModal = true }) {
                            Text("Log In / Sign Up")
                        }
                    } else {
                        OutlinedButton(onClick = { viewModel.signOut() }) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }

            // Body Weight Card (Profile Shortcut)
            ProfileWeightCard(
                entries = weightEntries,
                unit = weightUnit,
                onNavigateToWeight = onNavigateToWeight
            )

            // Data Mode Card
            DataModeCard(
                demoMode = demoMode,
                onToggle = { enabled -> viewModel.setDemoMode(enabled) },
                onResetDemo = { showResetDemoConfirm = true }
            )

            // App Experience & Role Mode Card
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Filled.FitnessCenter,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "App Experience & Role",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (currentUserRole.isCoach) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = currentUserRole.title.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (currentUserRole.isCoach) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        "Switch between Athlete Mode (daily workout logging & personal PRs) and Coach Mode (cycle programming, routine template builder, and analytics).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        UserRole.entries.forEach { role ->
                            val isSelected = currentUserRole == role
                            OutlinedCard(
                                onClick = { viewModel.setUserRole(role) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                colors = CardDefaults.outlinedCardColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(role.emoji, style = MaterialTheme.typography.headlineSmall)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            role.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            role.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        if (isSelected) Icons.Filled.RadioButtonChecked else Icons.Filled.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Appearance & Theme Mode Card
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Filled.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Appearance & Theme",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = currentThemeMode.title.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        "Choose your preferred interface theme. Mode changes take effect across all workouts, charts, and timers instantly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf(
                            AppThemeMode.DARK,
                            AppThemeMode.LIGHT,
                            AppThemeMode.DARK_HIGH_CONTRAST,
                            AppThemeMode.LIGHT_HIGH_CONTRAST
                        ).forEach { mode ->
                            val isSelected = currentThemeMode == mode
                            ThemeOptionCard(
                                mode = mode,
                                isSelected = isSelected,
                                onClick = { viewModel.setThemeMode(mode) }
                            )
                        }
                    }
                }
            }

            // Timer Defaults Card
            TimerDefaultsCard(
                defaultTransitionSeconds = defaultTransitionSeconds,
                onSaveDefaultTransitionSeconds = { viewModel.setDefaultTransitionSeconds(it) },
                onResetDefaultTransitionSeconds = { viewModel.resetDefaultTransitionSeconds() }
            )

            // Weekly Body Weight Weights Defaults Card
            WeeklyBodyWeightDefaultsCard(
                defaultWeights = defaultHorizonWeights,
                onSaveDefaultWeights = { viewModel.setWeeklyBodyWeightWeights(it) },
                onResetDefaultWeights = { viewModel.resetWeeklyBodyWeightWeights() }
            )

            // Cloud Backup & Sync Card
            CloudBackupSyncCard(
                syncState = syncState,
                lastSyncError = lastSyncError,
                isCooldownActive = isCooldownActive,
                onSyncNow = {
                    if (isCooldownActive) return@CloudBackupSyncCard
                    if (authUser?.email.isNullOrBlank() || authUser?.isAnonymous == true) {
                        authModalPrompt = CloudSyncErrorMapper.GUEST_AUTH_PROMPT
                        showAuthModal = true
                        scope.launch {
                            snackbar.showSnackbar(CloudSyncErrorMapper.GUEST_AUTH_PROMPT)
                        }
                    } else {
                        viewModel.triggerCloudSync { result ->
                            scope.launch {
                                val message = when {
                                    result.uploadSuccess && result.downloadSuccess ->
                                        CloudSyncErrorMapper.SUCCESS_MESSAGE
                                    CloudSyncErrorMapper.isNetworkOrTimeout(result.uploadError) || CloudSyncErrorMapper.isNetworkOrTimeout(result.downloadError) ->
                                        CloudSyncErrorMapper.NETWORK_UNAVAILABLE_MESSAGE
                                    !result.uploadSuccess && !result.downloadSuccess -> {
                                        val upMsg = CloudSyncErrorMapper.mapMessage(result.uploadError)
                                        val downMsg = CloudSyncErrorMapper.mapMessage(result.downloadError)
                                        if (upMsg == downMsg) upMsg else "Sync failed: $upMsg"
                                    }
                                    !result.uploadSuccess ->
                                        CloudSyncErrorMapper.mapMessage(result.uploadError)
                                    else ->
                                        CloudSyncErrorMapper.mapMessage(result.downloadError)
                                }
                                snackbar.showSnackbar(message)
                            }
                            if (!result.uploadSuccess || !result.downloadSuccess) {
                                cooldownJob?.cancel()
                                cooldownJob = scope.launch {
                                    isCooldownActive = true
                                    delay(5000L)
                                    isCooldownActive = false
                                }
                            }
                        }
                    }
                },
                onSignInAgain = { launchSignInAgain() },
                onRecoverCloudRoutines = {
                    viewModel.recoverCloudRoutines { count ->
                        scope.launch {
                            snackbar.showSnackbar(if (count > 0) "Recovered $count routines from cloud!" else "No previous routines found in cloud.")
                        }
                    }
                },
                onReseedDefaults = {
                    viewModel.reseedDefaults {
                        scope.launch {
                            snackbar.showSnackbar("Default routines & exercises restored!")
                        }
                    }
                }
            )
        }
    }

    if (showAuthModal) {
        AuthDialog(
            viewModel = viewModel,
            promptMessage = authModalPrompt,
            onDismiss = {
                showAuthModal = false
                authModalPrompt = null
            },
            onSuccess = { msg ->
                showAuthModal = false
                authModalPrompt = null
                scope.launch { snackbar.showSnackbar(msg) }
            }
        )
    }

    if (showResetDemoConfirm) {
        DestructiveConfirmationDialog(
            title = "Reset demo data?",
            body = "Replaces all sessions, cycles, routines, and weight entries inside the demo sandbox with seeded defaults.",
            confirmLabel = "Reset Demo Data",
            onConfirm = {
                showResetDemoConfirm = false
                viewModel.resetDemoData()
                scope.launch { snackbar.showSnackbar("Demo data reset") }
            },
            onDismiss = { showResetDemoConfirm = false }
        )
    }
}

@Composable
private fun ThemeOptionCard(
    mode: AppThemeMode,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val (icon, badgeTag, bgPreview, primaryPreview, borderPreview) = when (mode) {
        AppThemeMode.DARK -> ThemePreviewConfig(
            icon = Icons.Filled.DarkMode,
            badgeTag = "DEFAULT",
            bgColor = DarkColors.background,
            primaryColor = DarkColors.primary,
            borderColor = DarkColors.outline
        )
        AppThemeMode.LIGHT -> ThemePreviewConfig(
            icon = Icons.Filled.LightMode,
            badgeTag = null,
            bgColor = LightColors.background,
            primaryColor = LightColors.primary,
            borderColor = LightColors.outline
        )
        AppThemeMode.LIGHT_HIGH_CONTRAST -> ThemePreviewConfig(
            icon = Icons.Filled.Contrast,
            badgeTag = "WCAG AAA",
            bgColor = LightHighContrastColors.background,
            primaryColor = LightHighContrastColors.primary,
            borderColor = LightHighContrastColors.outline
        )
        AppThemeMode.DARK_HIGH_CONTRAST -> ThemePreviewConfig(
            icon = Icons.Filled.Contrast,
            badgeTag = "OLED AAA",
            bgColor = DarkHighContrastColors.background,
            primaryColor = DarkHighContrastColors.primary,
            borderColor = DarkHighContrastColors.outline
        )
    }

    val cardBorder = if (isSelected) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }

    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        border = cardBorder,
        colors = CardDefaults.outlinedCardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Theme Visual Swatch Preview
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(bgPreview)
                    .border(1.5.dp, borderPreview, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(primaryPreview)
                )
            }

            // Title & Description
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = mode.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                    )
                    if (badgeTag != null) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = badgeTag,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = mode.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Radio Selection Indicator
            Icon(
                imageVector = if (isSelected) Icons.Filled.RadioButtonChecked else Icons.Filled.RadioButtonUnchecked,
                contentDescription = if (isSelected) "Selected" else "Unselected",
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

private data class ThemePreviewConfig(
    val icon: ImageVector,
    val badgeTag: String?,
    val bgColor: Color,
    val primaryColor: Color,
    val borderColor: Color
)

@Composable
private fun AuthDialog(
    viewModel: AppViewModel,
    onDismiss: () -> Unit,
    onSuccess: (String) -> Unit,
    promptMessage: String? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Log In, 1 = Sign Up
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    val credentialManager = remember { CredentialManager.create(context) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (selectedTab == 0) "Log In to Account" else "Create New Account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (!promptMessage.isNullOrBlank()) {
                    Text(
                        promptMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }

                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0; errorMessage = null },
                        text = { Text("Log In", fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1; errorMessage = null },
                        text = { Text("Sign Up", fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal) }
                    )
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; errorMessage = null },
                    label = { Text("Email Address") },
                    leadingIcon = { Icon(Icons.Filled.Mail, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; errorMessage = null },
                    label = { Text("Password") },
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (passwordVisible) "Hide password" else "Show password"
                            )
                        }
                    },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMessage != null) {
                    Text(errorMessage!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f))
                    Text(
                        "OR",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f))
                }

                OutlinedButton(
                    enabled = !isLoading,
                    onClick = {
                        errorMessage = null
                        isLoading = true
                        scope.launch {
                            try {
                                val serverClientId = runCatching {
                                    val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
                                    if (resId != 0) context.getString(resId) else null
                                }.getOrNull() ?: "384900244521.apps.googleusercontent.com"

                                val googleIdOption = GetGoogleIdOption.Builder()
                                    .setFilterByAuthorizedAccounts(false)
                                    .setServerClientId(serverClientId)
                                    .setAutoSelectEnabled(false)
                                    .build()

                                val request = GetCredentialRequest.Builder()
                                    .addCredentialOption(googleIdOption)
                                    .build()

                                val result = credentialManager.getCredential(request = request, context = context)
                                val credential = result.credential
                                if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                                    val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                                    viewModel.logInWithGoogle(googleIdTokenCredential.idToken, remember = true) { ok, err ->
                                        isLoading = false
                                        if (ok) {
                                            val displayName = googleIdTokenCredential.displayName ?: googleIdTokenCredential.id
                                            onSuccess("Welcome, $displayName!")
                                        } else {
                                            errorMessage = err ?: "Google sign-in failed"
                                        }
                                    }
                                } else {
                                    isLoading = false
                                    errorMessage = "Unsupported credential received"
                                }
                            } catch (e: GetCredentialCancellationException) {
                                isLoading = false
                            } catch (e: Exception) {
                                isLoading = false
                                errorMessage = e.localizedMessage ?: "Google sign-in failed"
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(id = com.fractanomics.crosstraining.R.drawable.ic_google_logo),
                            contentDescription = "Google",
                            tint = Color.Unspecified,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Continue with Google",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = email.isNotBlank() && password.isNotBlank() && !isLoading,
                shape = RoundedCornerShape(10.dp),
                onClick = {
                    isLoading = true
                    if (selectedTab == 0) {
                        viewModel.logInWithEmail(email.trim(), password, remember = true) { ok, err ->
                            isLoading = false
                            if (ok) onSuccess("Logged in as $email") else errorMessage = err ?: "Log in failed"
                        }
                    } else {
                        viewModel.signUpWithEmail(email.trim(), password, remember = true) { ok, err ->
                            isLoading = false
                            if (ok) onSuccess("Account created for $email!") else errorMessage = err ?: "Sign up failed"
                        }
                    }
                }
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text(if (selectedTab == 0) "Log In" else "Sign Up", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Stateless card for toggling between Real Data (Default) and Demo Data.
 * Adheres to .agents/rules/03_compose_ui_standards.md §1 (pure stateless composable).
 */
@Composable
fun DataModeCard(
    demoMode: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onResetDemo: (() -> Unit)? = null
) {
    ElevatedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Filled.Storage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "Data Mode",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (demoMode) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = if (demoMode) "DEMO DATA" else "REAL DATA",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (demoMode) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                "Switch between your personal database (crosstraining.db) and an isolated sample dataset (crosstraining-demo.db) for testing and exploration.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (demoMode) {
                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.25f)
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (demoMode) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (demoMode) "Demo Data" else "Real Data (Default)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (demoMode) "crosstraining-demo.db active — changes are temporary" else "crosstraining.db active — your personal training logs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = demoMode,
                        onCheckedChange = onToggle
                    )
                }
            }

            if (demoMode && onResetDemo != null) {
                OutlinedButton(
                    onClick = onResetDemo,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Reset Demo Data")
                }
            }
        }
    }
}

/**
 * Inline security banner displayed when a legacy session requires re-authentication.
 * Fulfills AC: "Security update: Please sign in again to connect your cloud account"
 */
@Composable
fun LegacySessionReauthBanner(
    onSignInAgain: () -> Unit,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        "Security update: Please sign in again to connect your cloud account",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                if (onDismiss != null) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Dismiss security banner",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Button(
                onClick = onSignInAgain,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Icon(
                    Icons.Filled.AccountCircle,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Sign In Again", fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Stateless Cloud Backup & Sync Card displaying cloud sync state, actionable inline error recovery,
 * debounced retry with 5-second cooldown, and cloud routine recovery actions.
 */
@Composable
fun CloudBackupSyncCard(
    syncState: SyncStatus,
    lastSyncError: String?,
    isCooldownActive: Boolean,
    onSyncNow: () -> Unit,
    onSignInAgain: () -> Unit,
    onRecoverCloudRoutines: () -> Unit,
    onReseedDefaults: () -> Unit,
    modifier: Modifier = Modifier
) {
    ElevatedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Filled.CloudSync,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "Cloud Backup & Sync",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(
                    modifier = Modifier
                        .background(
                            when (syncState) {
                                SyncStatus.SUCCESS -> MaterialTheme.colorScheme.primaryContainer
                                SyncStatus.SYNCING -> MaterialTheme.colorScheme.secondaryContainer
                                SyncStatus.ERROR -> MaterialTheme.colorScheme.errorContainer
                                SyncStatus.IDLE -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        when (syncState) {
                            SyncStatus.SYNCING -> CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                            SyncStatus.SUCCESS -> Icon(Icons.Filled.CloudDone, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            SyncStatus.ERROR -> Icon(Icons.Filled.Error, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onErrorContainer)
                            SyncStatus.IDLE -> Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(14.dp))
                        }
                        Text(
                            syncState.name,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Text(
                "Your exercises, daily routines, training cycles, logged workouts, and rep maxes are synced with Cloud Firestore.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Actionable Inline Error Container
            if (syncState == SyncStatus.ERROR) {
                val errorMessage = if (CloudSyncErrorMapper.isAuthOrSessionError(lastSyncError) || lastSyncError.isNullOrBlank()) {
                    CloudSyncErrorMapper.SESSION_EXPIRED_MESSAGE
                } else {
                    lastSyncError
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.Error,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .size(18.dp)
                                    .padding(top = 2.dp)
                            )
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }

                        Button(
                            onClick = onSignInAgain,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) {
                            Icon(
                                Icons.Filled.AccountCircle,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Sign In Again", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Button(
                onClick = onSyncNow,
                modifier = Modifier.fillMaxWidth(),
                enabled = syncState != SyncStatus.SYNCING && !isCooldownActive
            ) {
                Icon(Icons.Filled.CloudSync, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sync Now")
            }

            OutlinedButton(
                onClick = onRecoverCloudRoutines,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.CloudDownload, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Search Cloud for Lost Routines")
            }

            OutlinedButton(
                onClick = onReseedDefaults,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Restore Default Routines")
            }
        }
    }
}

/**
 * Dual-state shortcut card on the Profile screen providing rapid glanceability of
 * athlete body weight progress and direct entry into the Body Weight dashboard (Issue #532).
 *
 * States supported:
 * - Empty state: When zero weigh-ins are logged, displays an inviting empty state with
 *   "No weigh-ins logged yet" and primary CTA "Log First Weigh-in".
 * - Populated state: Displays latest logged weight, 30-day delta trend badge, unit, and
 *   primary CTA "Open Weight Tracker".
 *
 * Presentation invariant: Visible across both Athlete and Coach modes.
 */
@Composable
fun ProfileWeightCard(
    entries: List<WeightEntry>,
    unit: String,
    onNavigateToWeight: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSorted = remember(entries) {
        entries
            .filter { it.deletedAtMillis == null }
            .sortedBy { it.date }
    }

    val latestEntry = activeSorted.lastOrNull()
    val isImperial = unit.equals("lbs", ignoreCase = true)

    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Row with Icon & Title
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Filled.MonitorWeight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Body Weight",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "TRACKER",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (latestEntry == null) {
                // Empty State: zero weigh-ins logged yet
                Text(
                    text = "No weigh-ins logged yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = onNavigateToWeight,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Filled.MonitorWeight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Log First Weigh-in")
                }
            } else {
                // Populated State: Latest logged weight and 30-day delta trend
                val currentDisplayWeight = if (isImperial) {
                    WeightAnalytics.kgToLbs(latestEntry.weightKg)
                } else {
                    latestEntry.weightKg
                }

                // 30-day delta trend: compare against entry closest to 30 days ago
                val targetDate = latestEntry.date.minusDays(30)
                val historicalCandidates = activeSorted.filter { !it.date.isAfter(targetDate) }
                val comparisonEntry = historicalCandidates.lastOrNull()
                    ?: if (activeSorted.size > 1) activeSorted.first() else null

                val deltaWeight = if (comparisonEntry != null && comparisonEntry != latestEntry && comparisonEntry.weightKg > 0.0) {
                    val deltaKg = latestEntry.weightKg - comparisonEntry.weightKg
                    if (isImperial) WeightAnalytics.kgToLbs(deltaKg) else deltaKg
                } else null

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = String.format(Locale.getDefault(), "%.1f", currentDisplayWeight),
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = unit.lowercase(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }

                    if (deltaWeight != null) {
                        val isGain = deltaWeight > 0.0
                        val isNeutral = Math.abs(deltaWeight) < 0.05
                        val badgeColor = when {
                            isNeutral -> MaterialTheme.colorScheme.surfaceVariant
                            isGain -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.primaryContainer
                        }
                        val textColor = when {
                            isNeutral -> MaterialTheme.colorScheme.onSurfaceVariant
                            isGain -> MaterialTheme.colorScheme.onErrorContainer
                            else -> MaterialTheme.colorScheme.onPrimaryContainer
                        }
                        val sign = if (isGain) "+" else ""

                        Surface(
                            color = badgeColor,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.padding(bottom = 4.dp)
                        ) {
                            Text(
                                text = "$sign${String.format(Locale.getDefault(), "%.1f", deltaWeight)} $unit (30d)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = textColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Button(
                    onClick = onNavigateToWeight,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Filled.MonitorWeight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Open Weight Tracker")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimerDefaultsCard(
    defaultTransitionSeconds: Int,
    onSaveDefaultTransitionSeconds: (Int) -> Unit,
    onResetDefaultTransitionSeconds: () -> Unit
) {
    val cleanDefault = WorkoutTimerQueueBuilder.sanitizeTransitionSeconds(defaultTransitionSeconds)
    val focusManager = LocalFocusManager.current
    var rawText by remember(cleanDefault) { mutableStateOf(cleanDefault.toString()) }
    var showSavedFeedback by remember { mutableStateOf(false) }
    LaunchedEffect(showSavedFeedback) {
        if (showSavedFeedback) {
            delay(2_200L)
            showSavedFeedback = false
        }
    }

    val minSeconds = WorkoutTimerQueueBuilder.MIN_TRANSITION_SECONDS
    val maxSeconds = WorkoutTimerQueueBuilder.MAX_TRANSITION_SECONDS
    val parsed = rawText.trim().toIntOrNull()
    val validSeconds = parsed?.takeIf { it in minSeconds..maxSeconds }
    val isValid = validSeconds != null
    val isCustomized = cleanDefault != WorkoutTimerQueueBuilder.DEFAULT_TRANSITION_SECONDS
    val badgeText = if (cleanDefault <= 0) "0s DIRECT" else ContinuousTimerUiResolver.formatClock(cleanDefault)

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Filled.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Timer Defaults",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "Default transition time between workout blocks and for newly added timer stages. Warm-up → Block 1 always starts directly (0s).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "Default Transition Duration",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ContinuousTimerUiResolver.QUICK_TRANSITION_SECONDS.forEach { secs ->
                    FilterChip(
                        selected = cleanDefault == secs,
                        onClick = {
                            focusManager.clearFocus()
                            rawText = secs.toString()
                            onSaveDefaultTransitionSeconds(secs)
                            showSavedFeedback = true
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        label = { Text(ContinuousTimerUiResolver.formatTransitionQuickOption(secs)) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                AppNumericTextField(
                    value = rawText,
                    onValueChange = {
                        rawText = it
                        showSavedFeedback = false
                    },
                    label = { Text("Custom default (seconds, 0–3600)") },
                    minValue = null,
                    maxValue = null,
                    allowDecimals = false,
                    allowNegative = false,
                    isError = !isValid,
                    onImeAction = {
                        if (validSeconds != null && validSeconds != cleanDefault) {
                            onSaveDefaultTransitionSeconds(validSeconds)
                            showSavedFeedback = true
                        }
                    },
                    modifier = Modifier.weight(1f)
                )

                FilledTonalButton(
                    onClick = {
                        focusManager.clearFocus()
                        val targetSeconds = rawText.trim().toIntOrNull()?.takeIf { it in minSeconds..maxSeconds }
                        if (targetSeconds != null) {
                            onSaveDefaultTransitionSeconds(targetSeconds)
                            showSavedFeedback = true
                        }
                    },
                    enabled = validSeconds != null && validSeconds != cleanDefault,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .heightIn(min = 52.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "Save",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (validSeconds == null) {
                Text(
                    text = "Enter a value between ${minSeconds}s and ${maxSeconds}s.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            } else if (validSeconds == 0) {
                Text(
                    text = "Preview: 0s (Direct transition)",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            } else if (validSeconds >= 60) {
                Text(
                    text = "Preview: ${validSeconds}s (${ContinuousTimerUiResolver.formatClock(validSeconds)})",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Factory default: 2m (02:00)",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedVisibility(visible = showSavedFeedback) {
                        Text(
                            text = "Saved",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }

                    if (isCustomized) {
                        TextButton(
                            onClick = {
                                focusManager.clearFocus()
                                rawText = WorkoutTimerQueueBuilder.DEFAULT_TRANSITION_SECONDS.toString()
                                onResetDefaultTransitionSeconds()
                                showSavedFeedback = true
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = "Reset (2m)",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeeklyBodyWeightDefaultsCard(
    defaultWeights: WeeklyBodyWeightWeights,
    onSaveDefaultWeights: (WeeklyBodyWeightWeights) -> Unit,
    onResetDefaultWeights: () -> Unit
) {
    val cleanDefault = defaultWeights.sanitized()
    var draftWeights by remember(cleanDefault) { mutableStateOf(cleanDefault) }
    var showSavedFeedback by remember { mutableStateOf(false) }
    LaunchedEffect(showSavedFeedback) {
        if (showSavedFeedback) {
            delay(2_200L)
            showSavedFeedback = false
        }
    }
    val isCustomized = cleanDefault != WeeklyBodyWeightWeights.DEFAULT

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.MonitorWeight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Weekly Body Weight Weights",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = cleanDefault.ratioString,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Text(
                text = "Global default weights for the 7D / 14D / 21D / 28D moving averages. Cycles without a custom override inherit these weights.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            WeeklyBodyWeightWeightsEditorContent(
                weights = draftWeights,
                onWeightsChange = {
                    draftWeights = it
                    showSavedFeedback = false
                }
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Factory default: Balanced (${WeeklyBodyWeightWeights.DEFAULT.ratioString})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AnimatedVisibility(visible = showSavedFeedback) {
                        Text(
                            text = "Saved",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isCustomized) {
                        TextButton(
                            onClick = {
                                draftWeights = WeeklyBodyWeightWeights.DEFAULT
                                onResetDefaultWeights()
                                showSavedFeedback = true
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = "Reset (${WeeklyBodyWeightWeights.DEFAULT.ratioString})",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            onSaveDefaultWeights(draftWeights.sanitized())
                            showSavedFeedback = true
                        },
                        enabled = draftWeights.isValid && draftWeights != cleanDefault,
                        modifier = Modifier.heightIn(min = 52.dp)
                    ) {
                        Text(
                            text = "Save",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}


