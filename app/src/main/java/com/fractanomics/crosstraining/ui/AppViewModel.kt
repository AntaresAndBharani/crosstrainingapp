package com.fractanomics.crosstraining.ui

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.fractanomics.crosstraining.data.BackupCsv
import com.fractanomics.crosstraining.data.BlockInsert
import com.fractanomics.crosstraining.data.DataModeManager
import com.fractanomics.crosstraining.data.DeletedRoutineBackup
import com.fractanomics.crosstraining.data.DeletedSessionBackup
import com.fractanomics.crosstraining.data.Repository
import com.fractanomics.crosstraining.data.StagedRoutineAlternativeAddition
import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.BlockSet
import com.fractanomics.crosstraining.data.model.Cycle
import com.fractanomics.crosstraining.data.model.CycleGoal
import com.fractanomics.crosstraining.data.model.DailyLog
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.data.model.RepMax
import com.fractanomics.crosstraining.data.model.Routine
import com.fractanomics.crosstraining.data.model.RoutineBlock
import com.fractanomics.crosstraining.data.model.RoutineWithBlocks
import com.fractanomics.crosstraining.data.model.Session
import com.fractanomics.crosstraining.data.model.SessionBlock
import com.fractanomics.crosstraining.data.model.ActiveSessionTimingDraft
import com.fractanomics.crosstraining.data.model.SessionTimingRules
import com.fractanomics.crosstraining.data.model.SessionTimingSegmentKind
import com.fractanomics.crosstraining.data.model.SessionTimingTick
import com.fractanomics.crosstraining.ui.draft.LiveSessionDockResolver
import com.fractanomics.crosstraining.ui.timer.TimerActiveTick
import com.fractanomics.crosstraining.ui.timer.TimerEngine
import com.fractanomics.crosstraining.ui.timer.TimerEngineProvider
import com.fractanomics.crosstraining.ui.timer.TimerOrigin
import com.fractanomics.crosstraining.ui.timer.TimerTickKind
import kotlinx.coroutines.flow.distinctUntilChanged
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.fractanomics.crosstraining.data.firebase.AuthUser
import com.fractanomics.crosstraining.data.firebase.FirebaseSyncManager
import com.fractanomics.crosstraining.data.firebase.SharedWorkoutPayload
import com.fractanomics.crosstraining.data.firebase.SyncStatus
import com.fractanomics.crosstraining.data.firebase.UserCloudSyncManager
import com.fractanomics.crosstraining.ui.components.PasswordResetErrorMapper
import com.fractanomics.crosstraining.data.VoiceIngestionState
import com.fractanomics.crosstraining.data.VoiceParseResult
import com.fractanomics.crosstraining.data.ai.AiCoreManager
import com.fractanomics.crosstraining.data.ai.ParsedBlock
import com.fractanomics.crosstraining.data.voice.VoiceInputController
import com.fractanomics.crosstraining.data.voice.VoiceInputState
import com.fractanomics.crosstraining.ui.voice.VoiceWorkoutUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import com.fractanomics.crosstraining.data.ai.WorkoutEntityResolutionResult
import com.fractanomics.crosstraining.ui.draft.ActiveWorkoutDraftCodec
import com.fractanomics.crosstraining.ui.draft.ActiveWorkoutDraftSnapshot
import com.fractanomics.crosstraining.ui.draft.ActiveWorkoutSummary
import com.fractanomics.crosstraining.ui.draft.ComplexDraftSnapshot
import com.fractanomics.crosstraining.ui.draft.ExerciseDraftSnapshot
import com.fractanomics.crosstraining.ui.draft.LibraryDraftCodec
import com.fractanomics.crosstraining.ui.draft.LibraryDraftsSnapshot
import com.fractanomics.crosstraining.ui.draft.LibraryDraftsSummary
import com.fractanomics.crosstraining.ui.draft.RoutineDraftSnapshot
import com.fractanomics.crosstraining.util.AvailableBlock
import com.fractanomics.crosstraining.util.AvailableBlockCodec
import com.fractanomics.crosstraining.util.AvailableBlockExercise
import com.fractanomics.crosstraining.util.DailyRoutine
import com.fractanomics.crosstraining.util.DailyRoutineCodec
import com.fractanomics.crosstraining.util.DailyRoutineItem
import com.fractanomics.crosstraining.util.ParsedWorkoutDocument
import com.fractanomics.crosstraining.util.TrackedPrSlot
import com.fractanomics.crosstraining.util.WorkoutDocumentParser
import java.time.LocalDate

/**
 * One ViewModel backing the whole app. The data set is small and entirely
 * local, so a single shared store keeps wiring simple while still exposing
 * lifecycle-aware [StateFlow]s for Compose. Every flow re-binds through
 * [DataModeManager] so switching between real and demo data updates the whole
 * UI live.
 */
data class CloudSyncResult(
    val uploadSuccess: Boolean,
    val downloadSuccess: Boolean,
    val uploadError: String? = null,
    val downloadError: String? = null
) {
    val isSuccess: Boolean get() = uploadSuccess && downloadSuccess
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(
    private val data: DataModeManager,
    private val timerEngine: TimerEngine = TimerEngineProvider.get()
) : ViewModel() {

    private val repo: Repository
        get() = data.current

    private val _legacySessionRequiresReauth = MutableStateFlow(false)
    val legacySessionRequiresReauth: StateFlow<Boolean> = _legacySessionRequiresReauth.asStateFlow()

    private val _progressMode = MutableStateFlow(com.fractanomics.crosstraining.ui.screens.ProgressMode.BY_EXERCISE)
    val progressMode: StateFlow<com.fractanomics.crosstraining.ui.screens.ProgressMode> = _progressMode.asStateFlow()

    fun setProgressMode(mode: com.fractanomics.crosstraining.ui.screens.ProgressMode) {
        _progressMode.value = mode
    }

    /**
     * One-time local migration for Real or Demo mode rewriting legacy 4×210s default wave schedules
     * in persisted daily-routine blocks and hydrated library drafts. Marks the flag only after
     * repository work succeeds so a transient error retries on the next launch. Remote cloud
     * reconciliation happens after a download (login or manual `triggerCloudSync`), never via an
     * unprompted cold-start upload that could overwrite pending MCP edits.
     */
    private suspend fun runWaveDefaultV2MigrationIfNeeded(isDemo: Boolean) {
        if (data.hasMigratedWaveDefaultV2(isDemo)) return
        runCatching {
            data.repositoryForMode(isDemo).migrateLegacyWaveTimerDefaultV1()
        }.getOrElse { return }
        val currentDrafts = getLibraryDraftsCacheForMode(isDemo)
        val (migratedDrafts, draftsChanged) = currentDrafts.migrateLegacyWaveDefaultV1()
        if (draftsChanged) {
            // A debounced persist job started during the cold-start suspension window captured the
            // pre-migration snapshot; cancel it so it cannot overwrite the migrated JSON 500ms later.
            // The migrated cache already contains the latest edit, so nothing is lost.
            if (data.demoMode.value == isDemo) {
                libraryDraftsPersistJob?.cancel()
            }
            setLibraryDraftsCacheForMode(isDemo, migratedDrafts)
            data.writeLibraryDraftsJson(isDemo, LibraryDraftCodec.encode(migratedDrafts))
            if (data.demoMode.value == isDemo) {
                setCurrentLibraryDraftsState(migratedDrafts)
            }
        }
        data.markWaveDefaultV2Migrated(isDemo)
    }

    /**
     * Re-runs the one-time wave default migration right after a successful login cloud download
     * (which may overwrite local routines with legacy remote copies), uploading fixes back once.
     */
    private suspend fun runWaveDefaultV2CloudMigrationAfterDownload() {
        if (data.hasMigratedWaveDefaultV2Cloud()) return
        val migratedBlocks = runCatching { data.realRepository.migrateLegacyWaveTimerDefaultV1() }.getOrElse { return }
        if (migratedBlocks > 0) {
            val uploadRes = UserCloudSyncManager.uploadUserData(data.realRepository)
            if (uploadRes.isSuccess) {
                data.markWaveDefaultV2CloudMigrated()
            }
        } else {
            data.markWaveDefaultV2CloudMigrated()
        }
    }

    fun dismissLegacyReauthPrompt() {
        _legacySessionRequiresReauth.value = false
    }

    val authUser: StateFlow<AuthUser?> = UserCloudSyncManager.userState
    val syncState: StateFlow<SyncStatus> = UserCloudSyncManager.syncState

    private val _lastSyncError = MutableStateFlow<String?>(null)
    val lastSyncError: StateFlow<String?> = _lastSyncError.asStateFlow()

    fun resetSyncStatus() {
        UserCloudSyncManager.resetSyncStatus()
        _lastSyncError.value = null
    }

    fun signUpWithEmail(email: String, pass: String, remember: Boolean = true, onResult: (Boolean, String?) -> Unit) = viewModelScope.launch {
        val res = UserCloudSyncManager.signUpWithEmail(email, pass)
        res.onSuccess {
            _legacySessionRequiresReauth.value = false
            val u = authUser.value
            if (u != null) {
                data.saveAuthSession(u.email, u.uid, u.isAnonymous, remember = remember)
            }
            UserCloudSyncManager.uploadUserData(data.realRepository)
            onResult(true, null)
        }.onFailure { err ->
            onResult(false, err.localizedMessage)
        }
    }

    fun logInWithEmail(email: String, pass: String, remember: Boolean = true, onResult: (Boolean, String?) -> Unit) = viewModelScope.launch {
        val res = UserCloudSyncManager.logInWithEmail(email, pass)
        res.onSuccess {
            _legacySessionRequiresReauth.value = false
            val u = authUser.value
            if (u != null) {
                data.saveAuthSession(u.email, u.uid, u.isAnonymous, remember = remember)
            }
            val downloadRes = UserCloudSyncManager.downloadUserData(data.realRepository)
            if (downloadRes.isSuccess) {
                runWaveDefaultV2CloudMigrationAfterDownload()
            }
            onResult(true, null)
        }.onFailure { err ->
            onResult(false, err.localizedMessage)
        }
    }

    fun logInWithGoogle(idToken: String, remember: Boolean = true, onResult: (Boolean, String?) -> Unit) = viewModelScope.launch {
        val res = UserCloudSyncManager.signInWithGoogleCredential(idToken)
        res.onSuccess {
            _legacySessionRequiresReauth.value = false
            val u = authUser.value
            if (u != null) {
                data.saveAuthSession(u.email, u.uid, u.isAnonymous, remember = remember)
            }
            val downloadRes = UserCloudSyncManager.downloadUserData(data.realRepository)
            if (downloadRes.isSuccess) {
                runWaveDefaultV2CloudMigrationAfterDownload()
            }
            onResult(true, null)
        }.onFailure { err ->
            onResult(false, err.localizedMessage)
        }
    }

    fun logInWithGoogleAccount(email: String, displayName: String?, remember: Boolean = true, onResult: (Boolean, String?) -> Unit) = viewModelScope.launch {
        val res = UserCloudSyncManager.logInWithGoogleAccount(email, displayName)
        res.onSuccess {
            _legacySessionRequiresReauth.value = false
            val u = authUser.value
            if (u != null) {
                data.saveAuthSession(u.email, u.uid, u.isAnonymous, remember = remember)
            }
            val downloadRes = UserCloudSyncManager.downloadUserData(data.realRepository)
            if (downloadRes.isSuccess) {
                runWaveDefaultV2CloudMigrationAfterDownload()
            }
            onResult(true, null)
        }.onFailure { err ->
            onResult(false, err.localizedMessage)
        }
    }

    fun sendPasswordReset(email: String, onResult: (Boolean, String?) -> Unit) = viewModelScope.launch {
        val sanitizedEmail = email.trim().lowercase()
        val res = UserCloudSyncManager.sendPasswordReset(sanitizedEmail)
        res.fold(
            onSuccess = { onResult(true, null) },
            onFailure = { error ->
                val uiMessage = PasswordResetErrorMapper.map(error)
                onResult(false, uiMessage)
            }
        )
    }

    fun signOut() {
        UserCloudSyncManager.signOut()
        data.clearAuthSession()
        _legacySessionRequiresReauth.value = false
        _lastSyncError.value = null
    }

    fun triggerCloudSync(onResult: (CloudSyncResult) -> Unit): Job {
        UserCloudSyncManager.resetSyncStatus()
        _lastSyncError.value = null
        return viewModelScope.launch {
            // Download first so pending MCP edits (stamped with updatedAtMillis) are pulled in before
            // the full-list upload overwrites the remote documents. Unstamped remote records are this
            // device's previous upload and are not re-imported, so local deletions stay deleted.
            val downloadRes = UserCloudSyncManager.downloadUserData(
                data.realRepository,
                importUnmarkedRemoteRecords = false
            )
            val cloudWaveMigrationOk = if (downloadRes.isSuccess && !data.hasMigratedWaveDefaultV2Cloud()) {
                runCatching { data.realRepository.migrateLegacyWaveTimerDefaultV1() }.isSuccess
            } else {
                true
            }
            val uploadRes = UserCloudSyncManager.uploadUserData(data.realRepository)

            val uploadOk = uploadRes.isSuccess
            val downloadOk = downloadRes.isSuccess
            val uploadErr = uploadRes.exceptionOrNull()?.localizedMessage
            val downloadErr = downloadRes.exceptionOrNull()?.localizedMessage

            if (!uploadOk || !downloadOk) {
                UserCloudSyncManager.setSyncStatus(SyncStatus.ERROR)
                val err = when {
                    !uploadOk && !downloadOk ->
                        "Upload failed: ${uploadErr ?: "Unknown"}; Download failed: ${downloadErr ?: "Unknown"}"
                    !uploadOk -> "Upload failed: ${uploadErr ?: "Unknown"}"
                    !downloadOk -> "Download failed: ${downloadErr ?: "Unknown"}"
                    else -> null
                }
                _lastSyncError.value = err
            } else {
                if (cloudWaveMigrationOk && !data.hasMigratedWaveDefaultV2Cloud()) {
                    data.markWaveDefaultV2CloudMigrated()
                }
                UserCloudSyncManager.setSyncStatus(SyncStatus.SUCCESS)
                _legacySessionRequiresReauth.value = false
                _lastSyncError.value = null
            }

            val result = CloudSyncResult(
                uploadSuccess = uploadOk,
                downloadSuccess = downloadOk,
                uploadError = uploadErr,
                downloadError = downloadErr
            )
            onResult(result)
        }
    }

    @JvmName("triggerCloudSyncLegacy")
    fun triggerCloudSync(onResult: (Boolean, String?) -> Unit) = triggerCloudSync { res ->
        val success = res.isSuccess
        val err = when {
            !res.uploadSuccess && !res.downloadSuccess ->
                "Upload failed: ${res.uploadError ?: "Unknown"}; Download failed: ${res.downloadError ?: "Unknown"}"
            !res.uploadSuccess -> "Upload failed: ${res.uploadError ?: "Unknown"}"
            !res.downloadSuccess -> "Download failed: ${res.downloadError ?: "Unknown"}"
            else -> null
        }
        onResult(success, err)
    }

    fun reseedDefaults(onComplete: () -> Unit) = viewModelScope.launch {
        repo.reseedDefaults(force = true)
        onComplete()
    }

    fun recoverCloudRoutines(onResult: (Int) -> Unit) = viewModelScope.launch {
        val res = UserCloudSyncManager.recoverAllCloudRoutines(data.realRepository)
        onResult(res.getOrDefault(0))
    }

    val cycles: StateFlow<List<Cycle>> =
        data.repositoryFlow.flatMapLatest { it.cycles }.stateInDefault(emptyList())
    val activeCycle: StateFlow<Cycle?> =
        data.repositoryFlow.flatMapLatest { it.activeCycle }.stateInDefault(null)
    val cycleGoals: StateFlow<List<CycleGoal>> =
        data.repositoryFlow.flatMapLatest { it.cycleGoals }.stateInDefault(emptyList())
    val exercises: StateFlow<List<Exercise>> =
        data.repositoryFlow.flatMapLatest { it.exercises }.stateInDefault(emptyList())

    val routines: StateFlow<List<Routine>> =
        data.repositoryFlow.flatMapLatest { it.routines }.stateInDefault(emptyList())
    val routinesWithBlocks: StateFlow<List<RoutineWithBlocks>> =
        data.repositoryFlow.flatMapLatest { it.routinesWithBlocks }.stateInDefault(emptyList())
    val availableBlocks: StateFlow<List<AvailableBlock>> =
        combine(routinesWithBlocks, exercises) { rwList, exList ->
            rwList
                .filterNot { DailyRoutineCodec.isDailyRoutine(it) }
                .map { AvailableBlockCodec.fromRoutineWithBlocks(it, exList) }
        }.stateInDefault(emptyList())
    val dailyRoutines: StateFlow<List<DailyRoutine>> =
        combine(routinesWithBlocks, availableBlocks, exercises) { rwList, blocksList, exList ->
            rwList
                .filter { DailyRoutineCodec.isDailyRoutine(it) }
                .map { DailyRoutineCodec.fromRoutineWithBlocks(it, blocksList, exList) }
        }.stateInDefault(emptyList())

    private val _pendingBlockIdsToLog = MutableStateFlow<List<Long>>(emptyList())
    val pendingBlockIdsToLog: StateFlow<List<Long>> = _pendingBlockIdsToLog.asStateFlow()

    fun requestLogAvailableBlock(blockId: Long) {
        if (blockId > 0L) {
            _pendingBlockIdsToLog.value = listOf(blockId)
        }
    }

    fun consumePendingBlocksToLog(): List<Long> {
        val ids = _pendingBlockIdsToLog.value
        _pendingBlockIdsToLog.value = emptyList()
        return ids
    }

    private val _pendingRoutineIdToLog = MutableStateFlow<Long?>(null)
    val pendingRoutineIdToLog: StateFlow<Long?> = _pendingRoutineIdToLog.asStateFlow()

    fun requestLogDailyRoutine(routineId: Long) {
        if (routineId > 0L) {
            _pendingRoutineIdToLog.value = routineId
        }
    }

    fun consumePendingRoutineToLog(): Long? {
        val id = _pendingRoutineIdToLog.value
        _pendingRoutineIdToLog.value = null
        return id
    }

    private val _pendingLibraryTab = MutableStateFlow<Int?>(null)
    val pendingLibraryTab: StateFlow<Int?> = _pendingLibraryTab.asStateFlow()

    fun requestOpenLibraryTab(tab: Int) {
        _pendingLibraryTab.value = tab
    }

    fun consumePendingLibraryTab(): Int? {
        val t = _pendingLibraryTab.value
        _pendingLibraryTab.value = null
        return t
    }

    private val _pendingOpenCreateCycleDialog = MutableStateFlow(false)
    val pendingOpenCreateCycleDialog: StateFlow<Boolean> = _pendingOpenCreateCycleDialog.asStateFlow()

    fun requestOpenCreateCycleDialog() {
        _pendingOpenCreateCycleDialog.value = true
    }

    fun consumePendingCreateCycleDialog(): Boolean {
        val pending = _pendingOpenCreateCycleDialog.value
        _pendingOpenCreateCycleDialog.value = false
        return pending
    }

    val sessions: StateFlow<List<SessionWithBlocks>> =
        data.repositoryFlow.flatMapLatest { it.allSessions }.stateInDefault(emptyList())
    val repMaxes: StateFlow<List<RepMax>> =
        data.repositoryFlow.flatMapLatest { it.allRepMaxes }.stateInDefault(emptyList())
    /**
     * Kept on [stateInDefault] like sibling flows so headless unit tests using `DataModeManager(null)`
     * do not crash eagerly on init. Logging screens (`SessionEditorBody` / `SessionEditorScreen`)
     * collect this flow with `collectAsStateWithLifecycle()`, which starts the upstream subscription but
     * does not guarantee Room has emitted yet: on a cold start the first composition still observes the
     * `emptyList()` seed, so callers of [resolveBodyWeightKgForDate] may transiently resolve `0.0`.
     */
    val weightEntries: StateFlow<List<com.fractanomics.crosstraining.data.model.WeightEntry>> =
        data.repositoryFlow.flatMapLatest { it.weightEntries }.stateInDefault(emptyList())
    val dailyLogs: StateFlow<List<DailyLog>> =
        data.repositoryFlow.flatMapLatest { it.dailyLogs }.stateInDefault(emptyList())
    val isometricLogs: StateFlow<List<com.fractanomics.crosstraining.data.model.IsometricLog>> =
        data.repositoryFlow.flatMapLatest { it.isometricLogs }.stateInDefault(emptyList())
    val cycleScheduleEntries: StateFlow<List<com.fractanomics.crosstraining.data.model.CycleScheduleEntry>> =
        data.repositoryFlow.flatMapLatest { it.observeAllActiveCycleScheduleEntries() }.stateInDefault(emptyList())
    val weightUnit: StateFlow<String> = data.weightUnit

    // --- Isometric Timer Handoff ----------------------------------------------
    private val _pendingIsometricTimerLaunch = MutableStateFlow<IsometricTimerLaunchRequest?>(null)
    val pendingIsometricTimerLaunch: StateFlow<IsometricTimerLaunchRequest?> =
        _pendingIsometricTimerLaunch.asStateFlow()

    private val _activeIsometricTimerContext = MutableStateFlow<ActiveIsometricTimerContext?>(null)
    val activeIsometricTimerContext: StateFlow<ActiveIsometricTimerContext?> =
        _activeIsometricTimerContext.asStateFlow()

    fun requestIsometricTimerLaunch(request: IsometricTimerLaunchRequest) {
        _pendingIsometricTimerLaunch.value = request
    }

    fun consumePendingIsometricTimerLaunch(): IsometricTimerLaunchRequest? {
        val req = _pendingIsometricTimerLaunch.value
        _pendingIsometricTimerLaunch.value = null
        return req
    }

    fun setActiveIsometricTimerContext(context: ActiveIsometricTimerContext?) {
        _activeIsometricTimerContext.value = context
    }

    fun clearActiveIsometricTimerContext() {
        _activeIsometricTimerContext.value = null
    }

    fun setWeightUnit(unit: String) {
        data.setWeightUnit(unit)
    }

    /**
     * Resolves the latest non-deleted body weight in kg with `date <= sessionDate` (unbounded lookback).
     * Returns `0.0` silently when no prior weigh-in exists.
     */
    fun resolveBodyWeightKgForDate(date: LocalDate): Double =
        com.fractanomics.crosstraining.data.analytics.BodyweightLoadAnalytics
            .resolveBodyWeightKgForDate(date, weightEntries.value)
            .toDouble()

    fun saveWeightEntry(
        weightKg: Double,
        date: LocalDate = LocalDate.now(),
        notes: String = ""
    ) = viewModelScope.launch {
        repo.saveWeightEntry(weightKg = weightKg, date = date, notes = notes)
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    fun deleteWeightEntry(date: LocalDate) = viewModelScope.launch {
        repo.deleteWeightEntry(date = date)
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    fun undoDeleteWeightEntry(
        date: LocalDate,
        weightKg: Double,
        notes: String = ""
    ) = viewModelScope.launch {
        repo.saveWeightEntry(weightKg = weightKg, date = date, notes = notes)
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    // --- Daily Logs (Fasting & Nutrition) --------------------------------------
    fun saveDailyLog(dailyLog: DailyLog) = viewModelScope.launch {
        repo.saveDailyLog(dailyLog)
    }

    fun deleteDailyLog(date: LocalDate) = viewModelScope.launch {
        repo.deleteDailyLog(date)
    }

    // --- Isometric Logs (Completion-only) --------------------------------------
    fun logIsometric(
        exerciseId: Long,
        sourceType: String = com.fractanomics.crosstraining.data.model.IsometricLogSource.STANDALONE,
        routineId: Long? = null,
        completedAtMillis: Long = System.currentTimeMillis(),
        onError: ((Throwable) -> Unit)? = null
    ): String {
        val log = com.fractanomics.crosstraining.data.model.IsometricLog(
            exerciseId = exerciseId,
            completedAtMillis = completedAtMillis,
            sourceType = sourceType,
            routineId = routineId,
            // LWW write timestamp is always wall-clock "now", even when completedAtMillis is
            // backdated (History edit logs at noon of the session date).
            updatedAtMillis = System.currentTimeMillis()
        )
        viewModelScope.launch {
            runCatching {
                repo.saveIsometricLog(log)
            }.onFailure { err ->
                onError?.invoke(err)
            }
        }
        return log.id
    }

    fun softDeleteIsometricLog(id: String, onError: ((Throwable) -> Unit)? = null) =
        viewModelScope.launch {
            runCatching {
                repo.softDeleteIsometricLog(id)
            }.onFailure { err ->
                onError?.invoke(err)
            }
        }

    fun restoreIsometricLog(id: String, onError: ((Throwable) -> Unit)? = null) =
        viewModelScope.launch {
            runCatching {
                repo.restoreIsometricLog(id)
            }.onFailure { err ->
                onError?.invoke(err)
            }
        }

    private fun <T> kotlinx.coroutines.flow.Flow<T>.stateInDefault(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    init {
        // Upgrade the demo dataset if the generator changed since it was seeded.
        viewModelScope.launch { data.refreshDemoIfStale() }
    }

    // --- Demo mode & Active Workout Draft ------------------------------------
    val demoMode: StateFlow<Boolean> = data.demoMode

    private var realWorkoutDraftCache: ActiveWorkoutDraftSnapshot? =
        ActiveWorkoutDraftCodec.decode(data.readActiveWorkoutDraftJson(false))?.takeIf { it.hasPersistableState() }
    private var demoWorkoutDraftCache: ActiveWorkoutDraftSnapshot? =
        ActiveWorkoutDraftCodec.decode(data.readActiveWorkoutDraftJson(true))?.takeIf { it.hasPersistableState() }

    private val _activeWorkoutDraft = MutableStateFlow(
        if (data.demoMode.value) demoWorkoutDraftCache else realWorkoutDraftCache
    )
    val activeWorkoutDraft: StateFlow<ActiveWorkoutDraftSnapshot?> = _activeWorkoutDraft.asStateFlow()

    private val _activeWorkoutSummary = MutableStateFlow(
        _activeWorkoutDraft.value?.toSummary() ?: ActiveWorkoutSummary()
    )
    val activeWorkoutSummary: StateFlow<ActiveWorkoutSummary> = _activeWorkoutSummary.asStateFlow()

    private val _activeWorkoutDraftRevision = MutableStateFlow(0)
    val activeWorkoutDraftRevision: StateFlow<Int> = _activeWorkoutDraftRevision.asStateFlow()

    private val _pendingOpenInSessionTimerSheet = MutableStateFlow(false)
    val pendingOpenInSessionTimerSheet: StateFlow<Boolean> = _pendingOpenInSessionTimerSheet.asStateFlow()

    private val _isHistoryEditorDirty = MutableStateFlow(false)
    val isHistoryEditorDirty: StateFlow<Boolean> = _isHistoryEditorDirty.asStateFlow()

    private var activeDraftPersistJob: Job? = null

    private var realLibraryDraftsCache: LibraryDraftsSnapshot =
        LibraryDraftCodec.decode(data.readLibraryDraftsJson(false)) ?: LibraryDraftsSnapshot()
    private var demoLibraryDraftsCache: LibraryDraftsSnapshot =
        LibraryDraftCodec.decode(data.readLibraryDraftsJson(true)) ?: LibraryDraftsSnapshot()

    private val _libraryDrafts = MutableStateFlow(
        if (data.demoMode.value) demoLibraryDraftsCache else realLibraryDraftsCache
    )
    val libraryDrafts: StateFlow<LibraryDraftsSnapshot> = _libraryDrafts.asStateFlow()

    private val _libraryDraftsSummary = MutableStateFlow(_libraryDrafts.value.toSummary())
    val libraryDraftsSummary: StateFlow<LibraryDraftsSummary> = _libraryDraftsSummary.asStateFlow()

    private var libraryDraftsPersistJob: Job? = null

    // Placed after authUser and library draft caches/StateFlows are initialized so eager
    // dispatchers (e.g. UnconfinedTestDispatcher) never observe uninitialized fields.
    init {
        viewModelScope.launch {
            runCatching { repo.provisionDefaultCycleIfNeeded() }
            runCatching { repo.cleanupDuplicateData() }
            val persisted = runCatching { data.getPersistedAuthUser() }.getOrNull()
            if (persisted != null) {
                if (persisted.uid.contains("@")) {
                    data.clearAuthSession()
                    UserCloudSyncManager.setAuthenticatedUser(null)
                    _legacySessionRequiresReauth.value = true
                } else {
                    UserCloudSyncManager.setAuthenticatedUser(persisted)
                    val role = data.resolveRoleForUser(persisted.email)
                    data.setUserRole(role)
                }
            }
            runWaveDefaultV2MigrationIfNeeded(data.demoMode.value)
        }
    }

    private fun setCurrentLibraryDraftsState(snapshot: LibraryDraftsSnapshot) {
        val clean = snapshot.normalized()
        _libraryDrafts.value = clean
        _libraryDraftsSummary.value = clean.toSummary()
    }

    private fun setLibraryDraftsCacheForMode(isDemo: Boolean, snapshot: LibraryDraftsSnapshot) {
        val clean = snapshot.normalized()
        if (isDemo) demoLibraryDraftsCache = clean else realLibraryDraftsCache = clean
    }

    private fun getLibraryDraftsCacheForMode(isDemo: Boolean): LibraryDraftsSnapshot =
        if (isDemo) demoLibraryDraftsCache else realLibraryDraftsCache

    private fun LibraryDraftsSnapshot.withoutTimestamps(): LibraryDraftsSnapshot = copy(
        routineDraft = routineDraft?.copy(updatedAtEpochMillis = 0L),
        complexDraft = complexDraft?.copy(updatedAtEpochMillis = 0L),
        exerciseDraft = exerciseDraft?.copy(updatedAtEpochMillis = 0L)
    )

    private fun applyLibraryDraftsUpdate(
        expectedDemoMode: Boolean?,
        immediateFlush: Boolean,
        transform: (LibraryDraftsSnapshot, Long) -> LibraryDraftsSnapshot
    ) {
        val isDemo = data.demoMode.value
        if (expectedDemoMode != null && expectedDemoMode != isDemo) return
        val previous = getLibraryDraftsCacheForMode(isDemo).normalized()
        val now = System.currentTimeMillis()
        val next = transform(previous, now).normalized()
        if (!immediateFlush &&
            next.withoutTimestamps() == previous.withoutTimestamps() &&
            (next.isEmpty() || libraryDraftsPersistJob?.isActive == true || data.readLibraryDraftsJson(isDemo) != null)
        ) {
            return
        }
        setLibraryDraftsCacheForMode(isDemo, next)
        setCurrentLibraryDraftsState(next)
        libraryDraftsPersistJob?.cancel()
        if (next.isEmpty()) {
            data.clearLibraryDraftsJson(isDemo)
        } else if (immediateFlush) {
            data.writeLibraryDraftsJson(isDemo, LibraryDraftCodec.encode(next))
        } else {
            libraryDraftsPersistJob = viewModelScope.launch {
                kotlinx.coroutines.delay(500L)
                data.writeLibraryDraftsJson(isDemo, LibraryDraftCodec.encode(next))
            }
        }
    }

    fun updateRoutineDraft(snapshot: RoutineDraftSnapshot, expectedDemoMode: Boolean? = null) {
        applyLibraryDraftsUpdate(expectedDemoMode, immediateFlush = false) { current, now ->
            val clean = snapshot.takeIf { it.hasUnsavedChanges() }?.copy(updatedAtEpochMillis = now)
            current.copy(routineDraft = clean)
        }
    }

    fun flushRoutineDraftNow(snapshot: RoutineDraftSnapshot, expectedDemoMode: Boolean? = null) {
        applyLibraryDraftsUpdate(expectedDemoMode, immediateFlush = true) { current, now ->
            val clean = snapshot.takeIf { it.hasUnsavedChanges() }?.copy(updatedAtEpochMillis = now)
            current.copy(routineDraft = clean)
        }
    }

    fun clearRoutineDraft() {
        applyLibraryDraftsUpdate(expectedDemoMode = null, immediateFlush = true) { current, _ ->
            current.copy(routineDraft = null)
        }
    }

    fun updateComplexDraft(snapshot: ComplexDraftSnapshot, expectedDemoMode: Boolean? = null) {
        applyLibraryDraftsUpdate(expectedDemoMode, immediateFlush = false) { current, now ->
            val clean = snapshot.takeIf { it.hasUnsavedChanges() }?.copy(updatedAtEpochMillis = now)
            current.copy(complexDraft = clean)
        }
    }

    fun flushComplexDraftNow(snapshot: ComplexDraftSnapshot, expectedDemoMode: Boolean? = null) {
        applyLibraryDraftsUpdate(expectedDemoMode, immediateFlush = true) { current, now ->
            val clean = snapshot.takeIf { it.hasUnsavedChanges() }?.copy(updatedAtEpochMillis = now)
            current.copy(complexDraft = clean)
        }
    }

    fun clearComplexDraft() {
        applyLibraryDraftsUpdate(expectedDemoMode = null, immediateFlush = true) { current, _ ->
            current.copy(complexDraft = null)
        }
    }

    fun updateExerciseDraft(snapshot: ExerciseDraftSnapshot, expectedDemoMode: Boolean? = null) {
        applyLibraryDraftsUpdate(expectedDemoMode, immediateFlush = false) { current, now ->
            val clean = snapshot.takeIf { it.hasUnsavedChanges() }?.copy(updatedAtEpochMillis = now)
            current.copy(exerciseDraft = clean)
        }
    }

    fun flushExerciseDraftNow(snapshot: ExerciseDraftSnapshot, expectedDemoMode: Boolean? = null) {
        applyLibraryDraftsUpdate(expectedDemoMode, immediateFlush = true) { current, now ->
            val clean = snapshot.takeIf { it.hasUnsavedChanges() }?.copy(updatedAtEpochMillis = now)
            current.copy(exerciseDraft = clean)
        }
    }

    fun clearExerciseDraft() {
        applyLibraryDraftsUpdate(expectedDemoMode = null, immediateFlush = true) { current, _ ->
            current.copy(exerciseDraft = null)
        }
    }

    fun flushLibraryDraftsNow() {
        val isDemo = data.demoMode.value
        libraryDraftsPersistJob?.cancel()
        val current = getLibraryDraftsCacheForMode(isDemo).normalized()
        setLibraryDraftsCacheForMode(isDemo, current)
        setCurrentLibraryDraftsState(current)
        if (current.isEmpty()) {
            data.clearLibraryDraftsJson(isDemo)
        } else {
            data.writeLibraryDraftsJson(isDemo, LibraryDraftCodec.encode(current))
        }
    }

    private fun setCurrentWorkoutDraftState(snapshot: ActiveWorkoutDraftSnapshot?) {
        _activeWorkoutDraft.value = snapshot
        _activeWorkoutSummary.value = snapshot?.toSummary() ?: ActiveWorkoutSummary()
    }

    private fun setDraftCacheForMode(isDemo: Boolean, snapshot: ActiveWorkoutDraftSnapshot?) {
        if (isDemo) demoWorkoutDraftCache = snapshot else realWorkoutDraftCache = snapshot
    }

    private fun getDraftCacheForMode(isDemo: Boolean): ActiveWorkoutDraftSnapshot? =
        if (isDemo) demoWorkoutDraftCache else realWorkoutDraftCache

    fun requestOpenInSessionTimerSheet() {
        _pendingOpenInSessionTimerSheet.value = true
    }

    fun consumePendingOpenInSessionTimerSheet(): Boolean {
        val pending = _pendingOpenInSessionTimerSheet.value
        _pendingOpenInSessionTimerSheet.value = false
        return pending
    }

    fun setHistoryEditorDirty(dirty: Boolean) {
        _isHistoryEditorDirty.value = dirty
    }

    // --- Session timing (Log Session timers only) ---------------------------------
    private var realTimingCache: ActiveSessionTimingDraft =
        realWorkoutDraftCache?.timingDraft ?: ActiveSessionTimingDraft()
    private var demoTimingCache: ActiveSessionTimingDraft =
        demoWorkoutDraftCache?.timingDraft ?: ActiveSessionTimingDraft()
    private val _activeSessionTiming = MutableStateFlow(
        if (data.demoMode.value) demoTimingCache else realTimingCache
    )

    /** Live timing of the active Log Session draft (updates every timer second; collect in a leaf). */
    val activeSessionTiming: StateFlow<ActiveSessionTimingDraft> = _activeSessionTiming.asStateFlow()
    private var lastTimingPersistMillis = 0L
    private var activeLogTimerOwnerDemoMode: Boolean? = null

    private fun timingFor(isDemo: Boolean): ActiveSessionTimingDraft =
        if (isDemo) demoTimingCache else realTimingCache

    private fun setTimingFor(isDemo: Boolean, timing: ActiveSessionTimingDraft) {
        if (isDemo) demoTimingCache = timing else realTimingCache = timing
        if (isDemo == data.demoMode.value) _activeSessionTiming.value = timing
    }

    /** Writes the current timing into the persisted draft slot (boundary-only; never per tick). */
    private fun persistTimingIntoDraft(isDemo: Boolean) {
        val now = System.currentTimeMillis()
        val timing = timingFor(isDemo).takeIf { it.hasAnyTiming }
        val base = getDraftCacheForMode(isDemo) ?: ActiveWorkoutDraftSnapshot()
        val normalized = base.copy(timingDraft = timing, updatedAtEpochMillis = now)
            .takeIf { it.hasPersistableState() }
        activeDraftPersistJob?.cancel()
        setDraftCacheForMode(isDemo, normalized)
        if (isDemo == data.demoMode.value) setCurrentWorkoutDraftState(normalized)
        if (normalized != null) {
            data.writeActiveWorkoutDraftJson(isDemo, ActiveWorkoutDraftCodec.encode(normalized))
        } else {
            data.clearActiveWorkoutDraftJson(isDemo)
        }
        lastTimingPersistMillis = now
    }

    private fun onActiveTick(tick: TimerActiveTick) {
        if (tick.origin != TimerOrigin.LOG_SESSION) return
        if (!LiveSessionDockResolver.isLogSessionTimer(timerEngine.snapshot.value)) return
        val isDemo = activeLogTimerOwnerDemoMode ?: data.demoMode.value
        val before = timingFor(isDemo)
        val after = SessionTimingRules.recordActiveTick(
            before,
            SessionTimingTick(
                kind = when (tick.kind) {
                    TimerTickKind.WARMUP -> SessionTimingSegmentKind.WARMUP
                    TimerTickKind.STAGE -> SessionTimingSegmentKind.STAGE
                    TimerTickKind.TRANSITION -> SessionTimingSegmentKind.TRANSITION
                },
                label = tick.label,
                sourceBlockKey = tick.sourceBlockKey,
                fromLabel = tick.fromLabel,
                toLabel = tick.toLabel,
                deltaSeconds = tick.deltaSeconds,
                wallClockMillis = tick.wallClockMillis
            )
        )
        if (after == before) return
        setTimingFor(isDemo, after)
        val structural = before.startedAtEpochMillis == null || before.segments.size != after.segments.size
        if (structural || tick.wallClockMillis - lastTimingPersistMillis >= TIMING_CHECKPOINT_MILLIS) {
            persistTimingIntoDraft(isDemo)
        }
    }

    /** Replaces the active timing (manual edit) and persists it immediately. */
    fun updateActiveSessionTiming(timing: ActiveSessionTimingDraft) {
        val isDemo = data.demoMode.value
        setTimingFor(isDemo, timing)
        persistTimingIntoDraft(isDemo)
    }

    fun clearActiveSessionTiming() = updateActiveSessionTiming(ActiveSessionTimingDraft())

    init {
        viewModelScope.launch {
            timerEngine.snapshot
                .map { LiveSessionDockResolver.isLogSessionTimer(it) }
                .distinctUntilChanged()
                .collect { isActiveLog ->
                    activeLogTimerOwnerDemoMode = if (isActiveLog) {
                        activeLogTimerOwnerDemoMode ?: data.demoMode.value
                    } else {
                        null
                    }
                }
        }
        viewModelScope.launch {
            timerEngine.activeTicks.collect { onActiveTick(it) }
        }
        viewModelScope.launch {
            // Flush the latest timing whenever the timer pauses, finishes or resets.
            timerEngine.snapshot
                .map { it.isRunning }
                .distinctUntilChanged()
                .collect { running ->
                    if (running) return@collect
                    val isDemo = data.demoMode.value
                    val timing = timingFor(isDemo)
                    if (timing.hasAnyTiming && getDraftCacheForMode(isDemo)?.timingDraft != timing) {
                        persistTimingIntoDraft(isDemo)
                    }
                }
        }
    }

    /**
     * Debounced draft update from the Log editor.
     *
     * [expectedDemoMode] is the data mode the emitting editor was composed for. When it no
     * longer matches the live mode (e.g. a stale emission racing a Real/Demo toggle), the
     * update is dropped so one mode's draft can never be written into the other mode's slot.
     */
    fun updateActiveWorkoutDraft(snapshot: ActiveWorkoutDraftSnapshot, expectedDemoMode: Boolean? = null) {
        val isDemo = data.demoMode.value
        if (expectedDemoMode != null && expectedDemoMode != isDemo) return
        val timing = timingFor(isDemo).takeIf { it.hasAnyTiming }
        val normalized = snapshot.copy(timingDraft = timing).takeIf { it.hasPersistableState() }
        val previous = getDraftCacheForMode(isDemo)
        if (normalized != null &&
            previous != null &&
            normalized.copy(updatedAtEpochMillis = 0L) == previous.copy(updatedAtEpochMillis = 0L) &&
            (activeDraftPersistJob?.isActive == true || data.readActiveWorkoutDraftJson(isDemo) != null)
        ) {
            return
        }
        val stamped = normalized?.copy(updatedAtEpochMillis = System.currentTimeMillis())
        setDraftCacheForMode(isDemo, stamped)
        setCurrentWorkoutDraftState(stamped)
        activeDraftPersistJob?.cancel()
        if (stamped != null) {
            activeDraftPersistJob = viewModelScope.launch {
                kotlinx.coroutines.delay(500L)
                data.writeActiveWorkoutDraftJson(isDemo, ActiveWorkoutDraftCodec.encode(stamped))
            }
        } else {
            data.clearActiveWorkoutDraftJson(isDemo)
        }
    }

    /**
     * Synchronous draft flush (ON_STOP / editor dispose). See [updateActiveWorkoutDraft] for
     * [expectedDemoMode]: the editor's dispose-time flush fires *after* [setDemoMode] has
     * already switched modes, so it must be ignored rather than leak into the new mode.
     */
    fun flushActiveWorkoutDraftNow(
        snapshotOverride: ActiveWorkoutDraftSnapshot? = null,
        expectedDemoMode: Boolean? = null
    ) {
        val isDemo = data.demoMode.value
        if (expectedDemoMode != null && expectedDemoMode != isDemo) return
        activeDraftPersistJob?.cancel()
        val timing = timingFor(isDemo).takeIf { it.hasAnyTiming }
        val candidate = (snapshotOverride ?: getDraftCacheForMode(isDemo))?.copy(timingDraft = timing)
            ?: timing?.let { ActiveWorkoutDraftSnapshot(timingDraft = it) }
        val normalized = candidate?.takeIf { it.hasPersistableState() }
            ?.copy(updatedAtEpochMillis = System.currentTimeMillis())
        setDraftCacheForMode(isDemo, normalized)
        setCurrentWorkoutDraftState(normalized)
        if (normalized != null) {
            data.writeActiveWorkoutDraftJson(isDemo, ActiveWorkoutDraftCodec.encode(normalized))
        } else {
            data.clearActiveWorkoutDraftJson(isDemo)
        }
    }

    fun clearActiveWorkoutDraft() {
        val isDemo = data.demoMode.value
        activeDraftPersistJob?.cancel()
        setTimingFor(isDemo, ActiveSessionTimingDraft())
        setDraftCacheForMode(isDemo, null)
        data.clearActiveWorkoutDraftJson(isDemo)
        setCurrentWorkoutDraftState(null)
        _activeWorkoutDraftRevision.value += 1
    }

    fun updateActiveDraftDateToToday(today: LocalDate = LocalDate.now()) {
        val isDemo = data.demoMode.value
        val current = getDraftCacheForMode(isDemo) ?: return
        val updated = current.copy(
            dateEpochDay = today.toEpochDay(),
            updatedAtEpochMillis = System.currentTimeMillis()
        )
        activeDraftPersistJob?.cancel()
        setDraftCacheForMode(isDemo, updated)
        data.writeActiveWorkoutDraftJson(isDemo, ActiveWorkoutDraftCodec.encode(updated))
        setCurrentWorkoutDraftState(updated)
        _activeWorkoutDraftRevision.value += 1
    }

    fun setDemoMode(enabled: Boolean) = viewModelScope.launch {
        if (enabled == data.demoMode.value) return@launch
        if (LiveSessionDockResolver.isLogSessionTimer(timerEngine.snapshot.value)) {
            timerEngine.stopAndClearAll()
        }
        activeLogTimerOwnerDemoMode = null
        flushActiveWorkoutDraftNow()
        flushLibraryDraftsNow()
        data.setDemoMode(enabled)
        runWaveDefaultV2MigrationIfNeeded(enabled)
        _activeSessionTiming.value = timingFor(enabled)
        setCurrentWorkoutDraftState(getDraftCacheForMode(enabled))
        setCurrentLibraryDraftsState(getLibraryDraftsCacheForMode(enabled))
        _activeWorkoutDraftRevision.value += 1
    }

    fun resetDemoData() = viewModelScope.launch {
        data.resetDemoData()
        demoLibraryDraftsCache = LibraryDraftsSnapshot()
        data.clearLibraryDraftsJson(true)
        if (data.demoMode.value) {
            libraryDraftsPersistJob?.cancel()
            setCurrentLibraryDraftsState(LibraryDraftsSnapshot())
        }
    }

    // --- Theme mode -------------------------------------------------------------
    val themeMode: StateFlow<com.fractanomics.crosstraining.ui.theme.AppThemeMode> = data.themeMode

    fun setThemeMode(mode: com.fractanomics.crosstraining.ui.theme.AppThemeMode) {
        data.setThemeMode(mode)
    }

    // --- User Role (Athlete vs Coach) --------------------------------------------
    val userRole: StateFlow<com.fractanomics.crosstraining.data.model.UserRole> = data.userRole

    fun setUserRole(role: com.fractanomics.crosstraining.data.model.UserRole) {
        data.setUserRole(role)
    }

    // --- Pre-Workout Warm-up Timer Defaults -------------------------------------
    val workoutWarmupDefaults: StateFlow<com.fractanomics.crosstraining.ui.timer.WorkoutWarmupDefaults> =
        data.workoutWarmupDefaults

    fun setWorkoutWarmupDefaults(defaults: com.fractanomics.crosstraining.ui.timer.WorkoutWarmupDefaults) {
        data.setWorkoutWarmupDefaults(defaults)
    }

    fun resetWorkoutWarmupDefaults() {
        data.resetWorkoutWarmupDefaults()
    }

    // --- Block Transition Timer Defaults ----------------------------------------
    val defaultTransitionSeconds: StateFlow<Int> = data.defaultTransitionSeconds

    fun setDefaultTransitionSeconds(seconds: Int) {
        data.setDefaultTransitionSeconds(seconds)
    }

    fun resetDefaultTransitionSeconds() {
        data.resetDefaultTransitionSeconds()
    }

    fun updateCycleSubcycleType(
        cycle: Cycle,
        subcycleType: com.fractanomics.crosstraining.data.model.WeightSubcycleType
    ) = viewModelScope.launch {
        repo.saveCycle(cycle.withSubcycleType(subcycleType))
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    // --- Weekly Body Weight Horizon Weights -------------------------------------
    val weeklyBodyWeightWeights: StateFlow<com.fractanomics.crosstraining.data.model.WeeklyBodyWeightWeights> =
        data.weeklyBodyWeightWeights

    fun setWeeklyBodyWeightWeights(weights: com.fractanomics.crosstraining.data.model.WeeklyBodyWeightWeights) {
        data.setWeeklyBodyWeightWeights(weights)
    }

    fun resetWeeklyBodyWeightWeights() {
        data.resetWeeklyBodyWeightWeights()
    }

    fun updateCycleHorizonWeights(
        cycle: Cycle,
        weightsOverride: com.fractanomics.crosstraining.data.model.WeeklyBodyWeightWeights?
    ) = viewModelScope.launch {
        repo.saveCycle(cycle.withHorizonWeights(weightsOverride))
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    // --- Cycles ---------------------------------------------------------------
    fun saveCycle(cycle: Cycle, makeActive: Boolean = false) = viewModelScope.launch {
        val id = repo.saveCycle(cycle)
        if (makeActive) repo.activateCycle(id)
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    fun saveCycleWithGoals(cycle: Cycle, goals: List<CycleGoal>, makeActive: Boolean = false) = viewModelScope.launch {
        val id = repo.saveCycleWithGoals(cycle, goals)
        if (makeActive) repo.activateCycle(id)
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    fun saveCycleWithGoalsAndSchedule(
        cycle: Cycle,
        goals: List<CycleGoal>,
        scheduleByDay: Map<Int, List<Long>>,
        makeActive: Boolean = false
    ) = viewModelScope.launch {
        val id = repo.saveCycleWithGoals(cycle, goals)
        if (makeActive) repo.activateCycle(id)
        repo.replaceCycleSchedule(id, scheduleByDay)
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    fun deleteCycleGoal(goal: CycleGoal) = viewModelScope.launch {
        repo.deleteCycleGoal(goal)
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    fun activateCycle(id: Long) = viewModelScope.launch { repo.activateCycle(id) }

    fun deleteCycle(cycle: Cycle) = viewModelScope.launch {
        repo.deleteCycle(cycle)
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    // --- Exercises ------------------------------------------------------------
    fun saveExercise(exercise: Exercise) = viewModelScope.launch { repo.saveExercise(exercise) }

    fun deleteExercise(exercise: Exercise) = viewModelScope.launch {
        repo.deleteExercise(exercise)
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    fun restoreExercise(exercise: Exercise) = viewModelScope.launch {
        repo.restoreExercisePreservingId(exercise)
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    // --- Routines -------------------------------------------------------------
    fun saveRoutine(routine: Routine) = viewModelScope.launch {
        repo.saveRoutine(routine)
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    fun saveRoutineWithBlocks(routine: Routine, blocks: List<RoutineBlock>) =
        viewModelScope.launch {
            repo.saveRoutineWithBlocks(routine, blocks)
            UserCloudSyncManager.uploadUserData(data.realRepository)
        }

    fun deleteRoutine(routine: Routine) = viewModelScope.launch {
        repo.deleteRoutine(routine)
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    // --- Available Blocks (`SPEC-021`) ----------------------------------------
    fun saveAvailableBlock(
        title: String,
        instructions: String,
        exerciseIds: List<Long>,
        newExerciseNames: List<String> = emptyList(),
        existingId: Long = 0L,
        trackedPrs: List<TrackedPrSlot> = emptyList()
    ) = viewModelScope.launch {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return@launch
        val allExisting = repo.getAllExercisesOnce().associateBy { it.id }
        val resolvedExercises = mutableListOf<AvailableBlockExercise>()
        val seenIds = linkedSetOf<Long>()
        exerciseIds.forEach { exId ->
            allExisting[exId]?.let { ex ->
                if (seenIds.add(ex.id)) {
                    resolvedExercises += AvailableBlockExercise(ex.id, ex.name, ex.tracksRepMax)
                }
            }
        }
        newExerciseNames
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { name ->
                val ex = repo.getOrCreateExercise(name, ExerciseCategory.BARBELL, MetricType.WEIGHT)
                if (seenIds.add(ex.id)) {
                    resolvedExercises += AvailableBlockExercise(ex.id, ex.name, ex.tracksRepMax)
                }
            }
        val block = AvailableBlock(
            id = existingId,
            title = cleanTitle,
            instructions = AvailableBlockCodec.extractCleanInstructions(instructions),
            exercises = resolvedExercises,
            trackedPrs = AvailableBlockCodec.normalizeTrackedPrSlots(trackedPrs)
        )
        repo.saveAvailableBlock(block)
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    fun duplicateAvailableBlock(block: AvailableBlock) = viewModelScope.launch {
        val baseTitle = block.title.trim().ifEmpty { "Complex" }
        val existingTitles = availableBlocks.value.map { it.title.trim().lowercase() }.toSet()
        var candidate = "$baseTitle (Copy)"
        var idx = 2
        while (candidate.lowercase() in existingTitles) {
            candidate = "$baseTitle (Copy $idx)"
            idx++
        }
        repo.saveAvailableBlock(
            block.copy(
                id = 0L,
                title = candidate,
                rawRoutine = null
            )
        )
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    fun deleteAvailableBlock(block: AvailableBlock) = viewModelScope.launch {
        val target = block.rawRoutine?.routine ?: routines.value.firstOrNull {
            it.id == block.id || it.name.equals(block.title, ignoreCase = true)
        } ?: return@launch
        repo.deleteRoutine(target)
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    suspend fun deleteAvailableBlockWithUndo(block: AvailableBlock): DeletedRoutineBackup? {
        val target = block.rawRoutine?.routine ?: routines.value.firstOrNull {
            !DailyRoutineCodec.isDailyRoutine(it) &&
                (it.id == block.id || it.name.equals(block.title, ignoreCase = true))
        } ?: return null
        return repo.deleteRoutineCapturingBackup(target)
    }

    fun restoreAvailableBlock(block: AvailableBlock) = viewModelScope.launch {
        val raw = block.rawRoutine
        if (raw != null) {
            repo.restoreRoutineBackup(
                DeletedRoutineBackup(
                    routine = raw.routine,
                    blocks = raw.blocks
                )
            )
        } else {
            if (block.id > 0L) {
                val rebuilt = AvailableBlockCodec.toRoutineWithBlocks(block)
                repo.restoreRoutineBackup(
                    DeletedRoutineBackup(
                        routine = rebuilt.routine.copy(id = block.id),
                        blocks = rebuilt.blocks
                    )
                )
            } else {
                repo.saveAvailableBlock(block.copy(id = 0L, rawRoutine = null))
            }
        }
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    fun restoreRoutineBackup(backup: DeletedRoutineBackup) = viewModelScope.launch {
        repo.restoreRoutineBackup(backup)
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    fun commitDeferredCloudUpload() = viewModelScope.launch {
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    fun updateAvailableBlockTrackedPrs(
        blockId: Long,
        trackedPrs: List<TrackedPrSlot>
    ) = viewModelScope.launch {
        if (blockId <= 0L) return@launch
        repo.updateAvailableBlockTrackedPrs(blockId, trackedPrs)
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    fun prepareCustomSessionBlock(
        rawTitle: String,
        instructions: String,
        selectedExerciseIds: List<Long>,
        saveToLibrary: Boolean,
        onReady: (AvailableBlock?) -> Unit
    ) = viewModelScope.launch {
        val block = repo.prepareCustomAvailableBlock(
            rawTitle = rawTitle,
            instructions = instructions,
            selectedExerciseIds = selectedExerciseIds,
            saveToLibrary = saveToLibrary
        )
        onReady(block)
        if (block != null && saveToLibrary && block.id > 0L) {
            UserCloudSyncManager.uploadUserData(data.realRepository)
        }
    }

    // --- Daily Routines (`SPEC-025`) ------------------------------------------
    fun saveDailyRoutine(
        title: String,
        notes: String,
        items: List<DailyRoutineItem>,
        existingId: Long = 0L
    ) = viewModelScope.launch {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty() || items.isEmpty()) return@launch
        val routine = DailyRoutine(
            id = existingId,
            title = cleanTitle,
            notes = notes.trim(),
            items = items
        )
        repo.saveDailyRoutine(routine)
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    fun duplicateDailyRoutine(routine: DailyRoutine) = viewModelScope.launch {
        val baseTitle = routine.title.trim().ifEmpty { "Daily Routine" }
        val existingTitles = dailyRoutines.value.map { it.title.trim().lowercase() }.toSet()
        var candidate = "$baseTitle (Copy)"
        var idx = 2
        while (candidate.lowercase() in existingTitles) {
            candidate = "$baseTitle (Copy $idx)"
            idx++
        }
        repo.saveDailyRoutine(
            routine.copy(
                id = 0L,
                title = candidate,
                rawRoutine = null
            )
        )
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    fun deleteDailyRoutine(routine: DailyRoutine) = viewModelScope.launch {
        val target = routine.rawRoutine?.routine ?: routines.value.firstOrNull {
            DailyRoutineCodec.isDailyRoutine(it) &&
                (it.id == routine.id || it.name.equals(routine.title, ignoreCase = true))
        } ?: return@launch
        repo.deleteRoutine(target)
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    suspend fun deleteDailyRoutineWithUndo(routine: DailyRoutine): DeletedRoutineBackup? {
        val target = routine.rawRoutine?.routine ?: routines.value.firstOrNull {
            DailyRoutineCodec.isDailyRoutine(it) &&
                (it.id == routine.id || it.name.equals(routine.title, ignoreCase = true))
        } ?: return null
        return repo.deleteRoutineCapturingBackup(target)
    }

    fun restoreDailyRoutine(routine: DailyRoutine) = viewModelScope.launch {
        val raw = routine.rawRoutine
        if (raw != null) {
            repo.restoreRoutineBackup(
                DeletedRoutineBackup(
                    routine = raw.routine,
                    blocks = raw.blocks
                )
            )
        } else {
            val rebuilt = DailyRoutineCodec.toRoutineWithBlocks(routine)
            if (routine.id > 0L) {
                repo.restoreRoutineBackup(
                    DeletedRoutineBackup(
                        routine = rebuilt.routine.copy(id = routine.id),
                        blocks = rebuilt.blocks
                    )
                )
            } else {
                repo.saveDailyRoutine(routine.copy(id = 0L, rawRoutine = null))
            }
        }
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    fun cleanMissingBlocksFromDailyRoutine(routine: DailyRoutine) = viewModelScope.launch {
        if (routine.id <= 0L) return@launch
        repo.saveDailyRoutine(routine.copy(missingBlockCount = 0))
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    fun getOrCreateExerciseForRoutine(
        name: String,
        category: ExerciseCategory = ExerciseCategory.BARBELL,
        metricType: MetricType = MetricType.REPS,
        onCreated: (Exercise) -> Unit
    ) = viewModelScope.launch {
        val clean = name.trim()
        if (clean.isNotEmpty()) {
            val ex = repo.getOrCreateExercise(clean, category, metricType)
            onCreated(ex)
        }
    }

    // --- Rep maxes ------------------------------------------------------------
    fun recordRepMax(exerciseId: Long, reps: Int, weight: Double, date: LocalDate, cycleId: Long?) =
        viewModelScope.launch { repo.recordRepMax(exerciseId, reps, weight, date, cycleId) }

    fun deleteRepMax(repMax: RepMax) = viewModelScope.launch { repo.deleteRepMax(repMax) }

    suspend fun getBestRepMaxWeight(exerciseId: Long, reps: Int): Double? =
        repo.getBestRepMaxWeight(exerciseId, reps)

    suspend fun getBestMetricValueForExercise(
        exerciseId: Long,
        goalMetric: MetricType,
        reps: Int = 1
    ): Double? = repo.getBestMetricValueForExercise(exerciseId, goalMetric, reps)

    suspend fun getLatestWeightOnOrBefore(date: LocalDate, minDate: LocalDate): com.fractanomics.crosstraining.data.model.WeightEntry? =
        repo.getLatestWeightOnOrBefore(date, minDate)

    suspend fun resolveHistoricalBaselineWeight(
        startDate: LocalDate,
        referenceDate: LocalDate = LocalDate.now()
    ): Pair<Double?, Boolean> {
        if (startDate.isAfter(referenceDate)) {
            return Pair(null, false)
        }
        val minDate = startDate.minusDays(7)
        val entry = repo.getLatestWeightOnOrBefore(startDate, minDate)
        return if (entry != null) {
            Pair(entry.weightKg, true)
        } else {
            Pair(null, false)
        }
    }

    suspend fun refreshActiveCycleBaseline(): com.fractanomics.crosstraining.data.model.Cycle? =
        repo.refreshActiveCycleBaseline()

    // --- Sessions -------------------------------------------------------------
    fun deleteSession(session: Session) = viewModelScope.launch {
        repo.deleteSession(session)
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    suspend fun deleteSessionWithUndo(sessionId: Long): DeletedSessionBackup? =
        repo.deleteSessionCapturingBackup(sessionId)

    fun restoreDeletedSession(backup: DeletedSessionBackup) = viewModelScope.launch {
        repo.restoreDeletedSession(backup)
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    /**
     * Save a new multi-block session. Each block's main exercise is resolved
     * from an existing id or a free-text name (created if missing).
     */
    fun saveSession(draft: SessionDraft) = viewModelScope.launch {
        val inserts = buildBlockInserts(draft)
        repo.saveSession(draft.toSession(), inserts)
        applyInheritedTrackedPrs(draft.inheritedBlockTrackedPrs)
        val syncedTemplate = draft.syncRoutineTemplateId != null && !draft.syncRoutineTemplateItems.isNullOrEmpty()
        if (syncedTemplate) {
            repo.updateDailyRoutineItems(draft.syncRoutineTemplateId!!, draft.syncRoutineTemplateItems!!)
        }
        applyStagedRoutineAlternatives(
            staged = draft.stagedRoutineAlternatives,
            alreadyUpdatedRoutineId = if (syncedTemplate) draft.syncRoutineTemplateId else null
        )
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    /** Update an existing session in place, replacing its blocks/sets. */
    fun updateSession(sessionId: Long, draft: SessionDraft) = viewModelScope.launch {
        val inserts = buildBlockInserts(draft)
        repo.updateSession(
            draft.toSession(sessionId),
            inserts,
            reconcileRepMaxes = draft.reconcileRepMaxes,
            managedRepMaxIds = draft.managedRepMaxIds
        )
        applyInheritedTrackedPrs(draft.inheritedBlockTrackedPrs)
        val syncedTemplate = draft.syncRoutineTemplateId != null && !draft.syncRoutineTemplateItems.isNullOrEmpty()
        if (syncedTemplate) {
            repo.updateDailyRoutineItems(draft.syncRoutineTemplateId!!, draft.syncRoutineTemplateItems!!)
        }
        applyStagedRoutineAlternatives(
            staged = draft.stagedRoutineAlternatives,
            alreadyUpdatedRoutineId = if (syncedTemplate) draft.syncRoutineTemplateId else null
        )
        UserCloudSyncManager.uploadUserData(data.realRepository)
    }

    private suspend fun applyStagedRoutineAlternatives(
        staged: Map<Long, List<StagedRoutineAlternativeAddition>>,
        alreadyUpdatedRoutineId: Long?
    ) {
        staged.forEach { (routineId, additions) ->
            if (routineId > 0L && routineId != alreadyUpdatedRoutineId && additions.isNotEmpty()) {
                repo.appendAlternativesToDailyRoutine(routineId, additions)
            }
        }
    }

    private suspend fun applyInheritedTrackedPrs(inherited: Map<Long, List<TrackedPrSlot>>) {
        inherited.forEach { (blockId, slots) ->
            if (blockId > 0L && slots.isNotEmpty()) {
                repo.mergeAvailableBlockTrackedPrs(blockId, slots)
            }
        }
    }

    private fun SessionDraft.toSession(id: Long = 0): Session =
        Session(
            id = id,
            cycleId = cycleId,
            date = date,
            title = title,
            notes = notes,
            startedAtEpochMillis = startedAtEpochMillis,
            endedAtEpochMillis = endedAtEpochMillis,
            durationSeconds = durationSeconds,
            timingBreakdownJson = timingBreakdownJson,
            dailyRoutineId = dailyRoutineId
        )

    /** Resolve each block's exercise (creating new ones) and map drafts to entities. */
    private suspend fun buildBlockInserts(draft: SessionDraft): List<BlockInsert> {
        val hasAnyExplicitBlockRoutine = draft.blocks.any { it.dailyRoutineId != null }
        return draft.blocks.map { bd ->
            val exerciseId: Long? = when {
                !bd.newExerciseName.isNullOrBlank() -> repo.getOrCreateExercise(bd.newExerciseName).id
                bd.existingExerciseId != null -> bd.existingExerciseId
                else -> null
            }
            val legacyRepMax: RepMax? =
                if (exerciseId != null && bd.newRepMaxReps != null && bd.newRepMaxWeight != null) {
                    RepMax(
                        exerciseId = exerciseId,
                        reps = bd.newRepMaxReps,
                        weight = bd.newRepMaxWeight,
                        date = draft.date,
                        cycleId = draft.cycleId
                    )
                } else null
            val multiRepMaxes: List<RepMax> = bd.newRepMaxes
                .filter { it.exerciseId > 0L && it.reps > 0 && it.weight > 0.0 }
                .map { rmd ->
                    RepMax(
                        exerciseId = rmd.exerciseId,
                        reps = rmd.reps,
                        weight = rmd.weight,
                        date = draft.date,
                        cycleId = draft.cycleId
                    )
                }
            BlockInsert(
                block = SessionBlock(
                    sessionId = 0,
                    position = 0,
                    name = bd.name,
                    kind = bd.kind,
                    format = bd.format,
                    scheme = bd.scheme,
                    mainExerciseId = exerciseId,
                    routineId = bd.routineId,
                    description = bd.description,
                    resultText = bd.resultText,
                    resultValue = bd.resultValue,
                    notes = bd.notes,
                    section = bd.section,
                    exerciseIdsCsv = bd.exerciseIdsCsv,
                    subBlock = bd.subBlock,
                    isCompleted = bd.isCompleted,
                    dailyRoutineId = bd.dailyRoutineId
                        ?: if (hasAnyExplicitBlockRoutine || bd.isolateFromRoutineTemplateSync) null else draft.dailyRoutineId
                ),
                sets = bd.sets.map { sd ->
                    BlockSet(
                        blockId = 0,
                        position = 0,
                        groupIndex = sd.groupIndex,
                        reps = sd.reps,
                        weight = sd.weight,
                        metricValue = sd.metricValue,
                        isWarmup = sd.isWarmup,
                        isFailed = sd.isFailed,
                        notes = sd.notes,
                        bodyWeightKgSnapshot = sd.bodyWeightKgSnapshot,
                        bandMode = sd.bandMode,
                        bandLabel = sd.bandLabel
                    )
                },
                newRepMax = legacyRepMax,
                newRepMaxes = multiRepMaxes
            )
        }
    }

    // --- Backup / restore -----------------------------------------------------
    /** Export the whole database as a CSV backup to [uri]. */
    fun exportBackup(resolver: ContentResolver, uri: Uri, onResult: (Boolean) -> Unit) =
        viewModelScope.launch {
            val ok = runCatching {
                val csv = BackupCsv.encode(repo.exportSnapshot())
                withContext(Dispatchers.IO) {
                    resolver.openOutputStream(uri, "rwt")?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open output stream")
                }
            }.isSuccess
            onResult(ok)
        }

    /** Replace all data with the CSV backup at [uri]. */
    fun importBackup(resolver: ContentResolver, uri: Uri, onResult: (Boolean) -> Unit) =
        viewModelScope.launch {
            val ok = runCatching {
                val text = withContext(Dispatchers.IO) {
                    resolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                        ?: error("Could not open input stream")
                }
                repo.importSnapshot(BackupCsv.decode(text))
            }.isSuccess
            onResult(ok)
        }

    val communityWorkouts = MutableStateFlow<List<SharedWorkoutPayload>>(emptyList())

    fun fetchCommunityWorkouts() = viewModelScope.launch {
        communityWorkouts.value = FirebaseSyncManager.fetchCommunityWorkouts()
    }

    fun shareRoutine(rwb: RoutineWithBlocks, onComplete: (String) -> Unit) = viewModelScope.launch {
        val exList = exercises.value
        val exMap = exList.associateBy({ it.id }, { it.name })
        val code = FirebaseSyncManager.publishRoutine(rwb.routine, rwb.blocks, exMap)
        onComplete(code)
    }

    fun importSharedWorkout(payload: SharedWorkoutPayload, onComplete: (Boolean) -> Unit) = viewModelScope.launch {
        try {
            val targetRoutine = Routine(
                name = payload.routineName,
                description = payload.description,
                defaultFormat = payload.defaultFormat
            )

            val blocks = payload.blocks.mapIndexed { idx, sb ->
                val cleanSets = sb.setsCount.coerceAtLeast(1)
                val headerSlots = com.fractanomics.crosstraining.util.RoutineTargetCodec.decodeHeaderSlots(
                    sb.notes,
                    cleanSets
                )
                repo.provisionExercisesFromRoutineNotes(sb.notes, cleanSets)
                val exIds = sb.exerciseNamesCsv.split(",")
                    .mapNotNull { nameStr -> nameStr.trim().takeIf { it.isNotBlank() } }
                    .mapIndexed { slotIdx, exName ->
                        val slotMetric = headerSlots?.getOrNull(slotIdx)?.metric
                        if (slotMetric != null) {
                            repo.getOrCreateExercise(
                                name = exName,
                                category = ExerciseCategory.BARBELL,
                                metricType = slotMetric.toLibraryMetricType()
                            ).id
                        } else {
                            repo.getOrCreateExercise(exName).id
                        }
                    }

                RoutineBlock(
                    routineId = 0,
                    position = idx,
                    name = sb.name,
                    kind = runCatching { BlockKind.valueOf(sb.kind) }.getOrDefault(BlockKind.WEIGHTLIFTING),
                    format = sb.format,
                    setsCount = sb.setsCount,
                    targetRepsScheme = sb.targetRepsScheme,
                    exerciseIdsCsv = exIds.joinToString(","),
                    notes = sb.notes
                )
            }

            repo.saveRoutineWithBlocks(targetRoutine, blocks)
            onComplete(true)
        } catch (e: Exception) {
            onComplete(false)
        }
    }

    /** Create an exercise from a free-text name (used by quick-add flows). */
    fun quickAddExercise(
        name: String,
        category: ExerciseCategory,
        metricType: MetricType
    ) = viewModelScope.launch {
        repo.getOrCreateExercise(name, category, metricType)
    }

    // --- Voice Ingestion Subsystem --------------------------------------------

    private val _voiceIngestionState = MutableStateFlow<VoiceIngestionState>(VoiceIngestionState.Idle)
    val voiceIngestionState: StateFlow<VoiceIngestionState> = _voiceIngestionState.asStateFlow()

    /**
     * Exposes UI state mapping [voiceIngestionState] into [VoiceWorkoutUiState] for [VoiceWorkoutIngestionSheet].
     */
    val voiceWorkoutUiState: StateFlow<VoiceWorkoutUiState> =
        _voiceIngestionState.map { state ->
            when (state) {
                is VoiceIngestionState.Idle -> VoiceWorkoutUiState(voiceState = VoiceInputState.Idle)
                is VoiceIngestionState.Listening -> VoiceWorkoutUiState(
                    voiceState = VoiceInputState.Listening(state.partialTranscript),
                    transcript = state.partialTranscript,
                    rmsDb = state.rmsDb,
                    isListening = true
                )
                is VoiceIngestionState.Parsing -> VoiceWorkoutUiState(
                    voiceState = VoiceInputState.Processing(state.transcript),
                    transcript = state.transcript,
                    isProcessing = true
                )
                is VoiceIngestionState.Disambiguating -> VoiceWorkoutUiState(
                    transcript = state.transcript,
                    parsedBlocks = state.parsedBlocks,
                    disambiguationCandidates = state.ambiguousBlocks,
                    isProcessing = false
                )
                is VoiceIngestionState.Saving -> VoiceWorkoutUiState(
                    transcript = state.transcript,
                    isProcessing = true
                )
                is VoiceIngestionState.Complete -> VoiceWorkoutUiState(
                    isProcessing = false
                )
                is VoiceIngestionState.Error -> VoiceWorkoutUiState(
                    errorMessage = state.message,
                    transcript = state.lastVoiceText
                )
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, VoiceWorkoutUiState())

    private var voiceInputController: VoiceInputController? = null
    private var voiceListenerJob: kotlinx.coroutines.Job? = null

    fun setVoiceInputController(controller: VoiceInputController?) {
        voiceInputController = controller
    }

    /**
     * Starts listening via [VoiceInputController] and pipes states into [voiceIngestionState].
     */
    fun startVoiceListening(
        controller: VoiceInputController? = null,
        sessionDate: LocalDate = LocalDate.now(),
        customAiManager: AiCoreManager? = null
    ) {
        val active = controller ?: voiceInputController
        if (active == null) {
            _voiceIngestionState.value = VoiceIngestionState.Error(
                message = "Voice input controller is not initialized",
                canRetry = false
            )
            return
        }
        voiceInputController = active

        val started = active.startListening()
        if (!started) {
            val err = active.error.value
            _voiceIngestionState.value = VoiceIngestionState.Error(
                message = err?.userMessage ?: "Microphone permission or speech recognition unavailable",
                canRetry = true
            )
            return
        }

        _voiceIngestionState.value = VoiceIngestionState.Listening()

        voiceListenerJob?.cancel()
        voiceListenerJob = viewModelScope.launch {
            active.state.collect { st ->
                when (st) {
                    is VoiceInputState.Listening -> {
                        _voiceIngestionState.value = VoiceIngestionState.Listening(
                            partialTranscript = st.partialTranscript,
                            rmsDb = active.rmsDb.value
                        )
                    }
                    is VoiceInputState.Processing -> {
                        if (st.partialTranscript.isNotBlank() && _voiceIngestionState.value is VoiceIngestionState.Listening) {
                            processVoiceTranscript(st.partialTranscript, sessionDate, customAiManager)
                        }
                    }
                    is VoiceInputState.Success -> {
                        processVoiceTranscript(st.transcript, sessionDate, customAiManager)
                        voiceListenerJob?.cancel()
                    }
                    is VoiceInputState.Error -> {
                        _voiceIngestionState.value = VoiceIngestionState.Error(
                            message = st.message,
                            canRetry = true,
                            lastVoiceText = active.transcript.value
                        )
                        voiceListenerJob?.cancel()
                    }
                    VoiceInputState.Idle -> {}
                    VoiceInputState.Initializing -> {
                        _voiceIngestionState.value = VoiceIngestionState.Listening()
                    }
                }
            }
        }
    }

    fun stopVoiceListening() {
        voiceInputController?.stopListening()
        voiceListenerJob?.cancel()
    }

    fun cancelVoiceListening() {
        voiceInputController?.cancel()
        voiceListenerJob?.cancel()
        _voiceIngestionState.value = VoiceIngestionState.Idle
    }

    /**
     * Processes transcribed voice text: extracts structured blocks, resolves exercise ambiguity,
     * and transitions to [VoiceIngestionState.Disambiguating] or auto-commits.
     */
    fun processVoiceTranscript(
        transcript: String,
        sessionDate: LocalDate = LocalDate.now(),
        customAiManager: AiCoreManager? = null
    ): Job = viewModelScope.launch {
        val trimmed = transcript.trim()
        if (trimmed.isBlank()) {
            _voiceIngestionState.value = VoiceIngestionState.Error(
                message = "No speech was recognized. Please speak clearly into the microphone.",
                canRetry = true,
                lastVoiceText = ""
            )
            return@launch
        }

        _voiceIngestionState.value = VoiceIngestionState.Parsing(trimmed)

        try {
            val parseResult = repo.parseVoiceInput(trimmed, customAiManager)

            if (parseResult.blocks.isEmpty()) {
                _voiceIngestionState.value = VoiceIngestionState.Error(
                    message = "Could not parse any workout blocks from speech.",
                    canRetry = true,
                    lastVoiceText = trimmed
                )
                return@launch
            }

            if (parseResult.ambiguousExercises.isNotEmpty()) {
                _voiceIngestionState.value = VoiceIngestionState.Disambiguating(
                    transcript = trimmed,
                    parsedBlocks = parseResult.blocks,
                    ambiguousBlocks = parseResult.ambiguousExercises
                )
            } else {
                commitVoiceSession(
                    transcript = trimmed,
                    sessionDate = sessionDate,
                    disambiguatedExercises = emptyMap(),
                    parsedBlocks = parseResult.blocks,
                    customAiManager = customAiManager
                ).join()
            }
        } catch (e: Exception) {
            _voiceIngestionState.value = VoiceIngestionState.Error(
                message = e.localizedMessage ?: "Failed to parse workout from speech",
                canRetry = true,
                lastVoiceText = trimmed
            )
        }
    }

    /**
     * Resolves an ambiguous movement name for a given block index.
     * When all ambiguous blocks are resolved, automatically commits the session to Room.
     */
    fun resolveExerciseDisambiguation(
        blockIndex: Int,
        exercise: Exercise,
        sessionDate: LocalDate = LocalDate.now(),
        customAiManager: AiCoreManager? = null
    ): Job? {
        val current = _voiceIngestionState.value
        if (current !is VoiceIngestionState.Disambiguating) return null

        val updatedResolved = current.resolvedExercises.toMutableMap()
        updatedResolved[blockIndex] = exercise

        val remainingAmbiguous = current.ambiguousBlocks.filterKeys { it !in updatedResolved }

        return if (remainingAmbiguous.isEmpty()) {
            commitVoiceSession(
                transcript = current.transcript,
                sessionDate = sessionDate,
                disambiguatedExercises = updatedResolved,
                parsedBlocks = current.parsedBlocks,
                customAiManager = customAiManager
            )
        } else {
            _voiceIngestionState.value = current.copy(
                resolvedExercises = updatedResolved
            )
            null
        }
    }

    /**
     * Commits a voice-parsed workout session atomically to Room SQLite.
     */
    fun commitVoiceSession(
        transcript: String,
        sessionDate: LocalDate = LocalDate.now(),
        disambiguatedExercises: Map<Int, Exercise> = emptyMap(),
        parsedBlocks: List<ParsedBlock>? = null,
        customAiManager: AiCoreManager? = null,
        onSuccess: ((Session) -> Unit)? = null
    ): Job = viewModelScope.launch {
        _voiceIngestionState.value = VoiceIngestionState.Saving(transcript)

        try {
            val session = repo.createSessionFromVoiceInput(
                voiceText = transcript,
                sessionDate = sessionDate,
                disambiguatedExercises = disambiguatedExercises,
                parsedBlocks = parsedBlocks,
                customAiManager = customAiManager
            )
            _voiceIngestionState.value = VoiceIngestionState.Complete(
                session = session,
                message = "Workout session persisted successfully"
            )
            onSuccess?.invoke(session)
        } catch (e: Exception) {
            _voiceIngestionState.value = VoiceIngestionState.Error(
                message = e.localizedMessage ?: "Failed to save workout session",
                canRetry = true,
                lastVoiceText = transcript
            )
        }
    }

    /**
     * Appends a live completed [BlockSet] to the active session from voice dictation.
     */
    fun appendBlockSetFromVoice(
        sessionId: Long,
        voiceText: String,
        customAiManager: AiCoreManager? = null,
        onSuccess: ((BlockSet) -> Unit)? = null
    ): Job = viewModelScope.launch {
        _voiceIngestionState.value = VoiceIngestionState.Saving(voiceText)

        try {
            val set = repo.appendBlockSetFromVoice(
                sessionId = sessionId,
                voiceText = voiceText,
                customAiManager = customAiManager
            )
            _voiceIngestionState.value = VoiceIngestionState.Complete(
                appendedSet = set,
                message = "Set logged successfully"
            )
            onSuccess?.invoke(set)
        } catch (e: Exception) {
            _voiceIngestionState.value = VoiceIngestionState.Error(
                message = e.localizedMessage ?: "Failed to log set from voice",
                canRetry = true,
                lastVoiceText = voiceText
            )
        }
    }

    fun retryLastVoiceIngestion(sessionDate: LocalDate = LocalDate.now(), customAiManager: AiCoreManager? = null): Job? {
        val current = _voiceIngestionState.value
        return if (current is VoiceIngestionState.Error && current.lastVoiceText.isNotBlank()) {
            processVoiceTranscript(current.lastVoiceText, sessionDate, customAiManager)
        } else {
            _voiceIngestionState.value = VoiceIngestionState.Idle
            null
        }
    }

    fun resetVoiceIngestionState() {
        _voiceIngestionState.value = VoiceIngestionState.Idle
    }

    // --- Workout Journey Setup Assistant Subsystem ----------------------------

    private val _workoutJourneyDraft = MutableStateFlow<WorkoutJourneyDraft?>(null)
    val workoutJourneyDraft: StateFlow<WorkoutJourneyDraft?> = _workoutJourneyDraft.asStateFlow()

    /**
     * Parses raw workout text notes and initializes the 4-step workout journey draft state.
     * Returns true if document parsing succeeded and at least one block was extracted.
     */
    suspend fun processWorkoutText(
        rawText: String,
        targetSessionDate: LocalDate = LocalDate.now(),
        targetCycleId: Long? = null
    ): Boolean = withContext(Dispatchers.Default) {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) return@withContext false

        val parsedDoc = WorkoutDocumentParser.parseDocument(trimmed)
        if (parsedDoc.blocks.isEmpty()) return@withContext false

        val existingExercises = repo.getAllExercisesOnce()
        val resolution = repo.entityResolver.resolveDocument(parsedDoc, existingExercises)

        val currentCycleId = targetCycleId ?: activeCycle.value?.id ?: cycles.value.firstOrNull()?.id

        val initialDraft = WorkoutJourneyDraft(
            document = parsedDoc,
            resolutionResult = resolution,
            currentStep = 1,
            routineTitle = parsedDoc.routineTitle.ifBlank { "Workout Routine" },
            saveAsRoutine = parsedDoc.isRepeatable,
            sessionTitle = parsedDoc.routineTitle.ifBlank {
                if (parsedDoc.sections.isNotEmpty()) parsedDoc.sections.joinToString(" & ") else "Workout Session"
            },
            logAsSession = true,
            cycleId = currentCycleId,
            sessionDate = targetSessionDate,
            missingExercises = resolution.missingExercises
        )

        _workoutJourneyDraft.value = initialDraft
        true
    }

    /** Set the current active step (1 to 4) of the journey assistant. */
    fun setJourneyStep(step: Int) {
        _workoutJourneyDraft.value = _workoutJourneyDraft.value?.copy(currentStep = step.coerceIn(1, 4))
    }

    /** Update routine template and session options during Step 2. */
    fun updateJourneyTemplateOptions(
        routineTitle: String? = null,
        saveAsRoutine: Boolean? = null,
        sessionTitle: String? = null,
        logAsSession: Boolean? = null,
        cycleId: Long? = null,
        sessionDate: LocalDate? = null
    ) {
        val current = _workoutJourneyDraft.value ?: return
        _workoutJourneyDraft.value = current.copy(
            routineTitle = routineTitle?.trim() ?: current.routineTitle,
            saveAsRoutine = saveAsRoutine ?: current.saveAsRoutine,
            sessionTitle = sessionTitle?.trim() ?: current.sessionTitle,
            logAsSession = logAsSession ?: current.logAsSession,
            cycleId = if (cycleId != null) cycleId else current.cycleId,
            sessionDate = sessionDate ?: current.sessionDate
        )
    }

    /** Update category or metricType for a proposed missing exercise in Step 3. */
    fun updateMissingExerciseConfig(
        exerciseName: String,
        category: ExerciseCategory,
        metricType: MetricType
    ) {
        val current = _workoutJourneyDraft.value ?: return
        val updatedList = current.missingExercises.map { ex ->
            if (ex.name.equals(exerciseName, ignoreCase = true)) {
                ex.copy(category = category, metricType = metricType)
            } else ex
        }
        _workoutJourneyDraft.value = current.copy(missingExercises = updatedList)
    }

    private var isPersistingJourney: Boolean = false

    /**
     * Removes a proposed missing exercise from Step 3:
     * - Prunes from [WorkoutJourneyDraft.missingExercises].
     * - Prunes from [ResolvedBlockEntity.componentExercises] and updates [ParsedDocumentBlock.movements]
     *   for any complex blocks in [WorkoutEntityResolutionResult.blockResolutions], keeping the composite intact.
     * - If an individual (non-complex) block relied solely on this missing exercise as its mainExercise,
     *   that block is pruned from [WorkoutEntityResolutionResult.blockResolutions] and [ParsedWorkoutDocument.blocks].
     */
    fun removeMissingExercise(exerciseName: String) {
        val current = _workoutJourneyDraft.value ?: return
        val targetName = exerciseName.trim()

        // 1. Remove from missingExercises list
        val updatedMissing = current.missingExercises.filterNot { it.name.trim().equals(targetName, ignoreCase = true) }

        // 2. Prune componentExercises from complexes in blockResolutions, or prune non-complex blocks using it
        val updatedBlockResolutions = mutableListOf<com.fractanomics.crosstraining.data.ai.ResolvedBlockEntity>()
        for (res in current.resolutionResult.blockResolutions) {
            val isComplex = res.block.kind == BlockKind.COMPLEX || res.componentExercises.isNotEmpty() || res.block.name.contains("+")
            if (isComplex) {
                val updatedComponents = res.componentExercises.filterNot { it.name.trim().equals(targetName, ignoreCase = true) }
                val updatedMovements = res.block.movements.filterNot { it.trim().equals(targetName, ignoreCase = true) }
                val updatedBlock = res.block.copy(movements = updatedMovements)
                updatedBlockResolutions.add(res.copy(block = updatedBlock, componentExercises = updatedComponents))
            } else {
                if (res.mainExercise.name.trim().equals(targetName, ignoreCase = true)) {
                    // Deleted exercise was the sole main exercise of this non-complex block -> prune block
                    continue
                }
                updatedBlockResolutions.add(res)
            }
        }

        val updatedDocBlocks = updatedBlockResolutions.map { it.block }
        val updatedResolution = current.resolutionResult.copy(
            missingExercises = updatedMissing,
            blockResolutions = updatedBlockResolutions
        )
        val updatedDoc = current.document.copy(blocks = updatedDocBlocks)

        _workoutJourneyDraft.value = current.copy(
            document = updatedDoc,
            resolutionResult = updatedResolution,
            missingExercises = updatedMissing
        )
    }

    /**
     * Removes a block from Step 4 Preview by index:
     * - Removes the targeted block from [WorkoutEntityResolutionResult.blockResolutions] and [ParsedWorkoutDocument.blocks].
     * - Dynamically filters [WorkoutJourneyDraft.missingExercises] to prune any proposed exercise
     *   no longer referenced by any remaining block.
     */
    fun removeJourneyBlock(index: Int) {
        val current = _workoutJourneyDraft.value ?: return
        if (index !in current.resolutionResult.blockResolutions.indices) return

        val updatedBlockResolutions = current.resolutionResult.blockResolutions.toMutableList()
        updatedBlockResolutions.removeAt(index)

        // Collect all movement names referenced by remaining blocks
        val remainingReferencedNames = mutableSetOf<String>()
        for (res in updatedBlockResolutions) {
            remainingReferencedNames.add(res.mainExercise.name.trim().lowercase())
            res.block.movements.forEach { remainingReferencedNames.add(it.trim().lowercase()) }
            res.componentExercises.forEach { remainingReferencedNames.add(it.name.trim().lowercase()) }
        }

        // Prune orphan missing exercises
        val updatedMissing = current.missingExercises.filter {
            remainingReferencedNames.contains(it.name.trim().lowercase())
        }

        val updatedDocBlocks = updatedBlockResolutions.map { it.block }
        val updatedDoc = current.document.copy(blocks = updatedDocBlocks)
        val updatedResolution = current.resolutionResult.copy(
            missingExercises = updatedMissing,
            blockResolutions = updatedBlockResolutions
        )

        _workoutJourneyDraft.value = current.copy(
            document = updatedDoc,
            resolutionResult = updatedResolution,
            missingExercises = updatedMissing
        )
    }

    /** Atomically persists the journey into Room (Exercises, Routine template, Session & Blocks). */
    fun confirmWorkoutJourney(
        onComplete: (Routine?, Session?) -> Unit = { _, _ -> }
    ): Job {
        if (isPersistingJourney) {
            return Job().apply { complete() }
        }
        isPersistingJourney = true

        return viewModelScope.launch {
            try {
                val draft = _workoutJourneyDraft.value ?: run {
                    onComplete(null, null)
                    return@launch
                }

            if (draft.resolutionResult.blockResolutions.isEmpty()) {
                onComplete(null, null)
                return@launch
            }

            val effectiveResolution = draft.resolutionResult.copy(
                missingExercises = draft.missingExercises
            )

            val (routine, session) = repo.persistWorkoutJourney(
                document = draft.document,
                resolutionResult = effectiveResolution,
                sessionDate = draft.sessionDate,
                saveAsRoutine = draft.saveAsRoutine,
                logAsSession = draft.logAsSession,
                cycleId = draft.cycleId,
                customRoutineTitle = draft.routineTitle,
                customSessionTitle = draft.sessionTitle
            )

            _workoutJourneyDraft.value = null
            onComplete(routine, session)
        } catch (e: Exception) {
            android.util.Log.e("AppViewModel", "Failed to persist workout journey", e)
            onComplete(null, null)
        } finally {
            isPersistingJourney = false
        }
    }
}

    /** Clears the in-flight workout journey draft. */
    fun clearWorkoutJourneyDraft() {
        _workoutJourneyDraft.value = null
    }

    companion object {
        private const val TIMING_CHECKPOINT_MILLIS = 30_000L

        fun factory(
            data: DataModeManager,
            timerEngine: TimerEngine = TimerEngineProvider.get()
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    AppViewModel(data, timerEngine) as T
            }
    }
}

/** One-shot request to launch the Interval Timer pre-filled with an isometric hold preset. */
data class IsometricTimerLaunchRequest(
    val exerciseId: Long,
    val exerciseName: String,
    val workSeconds: Int,
    val restSeconds: Int,
    val totalRounds: Int = com.fractanomics.crosstraining.data.IsometricCatalog.DEFAULT_TIMER_ROUNDS,
    val sourceType: String = com.fractanomics.crosstraining.data.model.IsometricLogSource.STANDALONE,
    val routineId: Long? = null
)

/** Active isometric context remembered while the timer runs so FINISHED offers 1-tap Log Done. */
data class ActiveIsometricTimerContext(
    val exerciseId: Long,
    val exerciseName: String,
    val sourceType: String = com.fractanomics.crosstraining.data.model.IsometricLogSource.STANDALONE,
    val routineId: Long? = null
)

