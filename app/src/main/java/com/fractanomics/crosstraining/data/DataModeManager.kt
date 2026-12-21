package com.fractanomics.crosstraining.data

import android.content.Context
import com.fractanomics.crosstraining.data.model.UserRole
import com.fractanomics.crosstraining.data.model.WeeklyBodyWeightWeights
import com.fractanomics.crosstraining.ui.theme.AppThemeMode
import com.fractanomics.crosstraining.ui.timer.WorkoutTimerQueueBuilder
import com.fractanomics.crosstraining.ui.timer.WorkoutWarmupDefaults
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map

import com.fractanomics.crosstraining.data.firebase.AuthUser

/**
 * Switches the app between the user's real database and a separate,
 * pre-populated demo database (see [DemoData]). The two never mix: demo mode
 * points the UI at another database file, so anything logged while exploring
 * demo data cannot touch the user's history. The chosen mode is persisted so
 * Data mode is in-memory and session-scoped, defaulting to real data on every app launch
 * so demo exploration never persists across launches.
 *
 * Also manages app-level preference persistence, such as [AppThemeMode], [UserRole],
 * and authenticated user session persistence ("Remember Me").
 */
open class DataModeManager(
    context: Context? = null,
    sharedPreferences: android.content.SharedPreferences? = null
) {

    private val appContext = context?.applicationContext ?: context
    private val prefs = sharedPreferences ?: appContext?.getSharedPreferences("crosstraining-prefs", Context.MODE_PRIVATE)

    private val underlyingRealRepository by lazy {
        val ctx = appContext ?: error("Context required for real repository")
        Repository(AppDatabase.get(ctx))
    }
    private val demoRepository by lazy {
        val ctx = appContext ?: error("Context required for demo repository")
        Repository(AppDatabase.demo(ctx))
    }

    private val _demoMode = MutableStateFlow(false)
    val demoMode: StateFlow<Boolean> = _demoMode

    private val _themeMode = MutableStateFlow(
        runCatching {
            val saved = prefs?.getString(KEY_THEME_MODE, AppThemeMode.DARK.name)
            AppThemeMode.valueOf(saved ?: AppThemeMode.DARK.name)
        }.getOrDefault(AppThemeMode.DARK)
    )
    val themeMode: StateFlow<AppThemeMode> = _themeMode

    private val _weightUnit = MutableStateFlow(
        prefs?.getString(KEY_WEIGHT_UNIT, "kg") ?: "kg"
    )
    val weightUnit: StateFlow<String> = _weightUnit

    private val _userRole = MutableStateFlow(
        runCatching {
            val saved = prefs?.getString(KEY_USER_ROLE, null)
            if (saved != null) {
                UserRole.valueOf(saved)
            } else {
                val savedEmail = prefs?.getString(KEY_SAVED_USER_EMAIL, null)
                resolveRoleForUser(savedEmail)
            }
        }.getOrDefault(UserRole.ATHLETE)
    )
    val userRole: StateFlow<UserRole> = _userRole

    private val _workoutWarmupDefaults = MutableStateFlow(
        WorkoutWarmupDefaults.decodeJsonOrDefault(prefs?.getString(KEY_WORKOUT_WARMUP_DEFAULTS, null))
    )
    val workoutWarmupDefaults: StateFlow<WorkoutWarmupDefaults> = _workoutWarmupDefaults

    private val _defaultTransitionSeconds = MutableStateFlow(
        WorkoutTimerQueueBuilder.sanitizeTransitionSeconds(
            prefs?.getInt(
                KEY_DEFAULT_TRANSITION_SECONDS,
                WorkoutTimerQueueBuilder.DEFAULT_TRANSITION_SECONDS
            ) ?: WorkoutTimerQueueBuilder.DEFAULT_TRANSITION_SECONDS
        )
    )
    val defaultTransitionSeconds: StateFlow<Int> = _defaultTransitionSeconds

    private val _weeklyBodyWeightWeights = MutableStateFlow(
        WeeklyBodyWeightWeights.parseOrDefault(prefs?.getString(KEY_WEEKLY_BW_WEIGHTS, null))
    )
    val weeklyBodyWeightWeights: StateFlow<WeeklyBodyWeightWeights> = _weeklyBodyWeightWeights

    /** Set and persist the app theme mode. */
    fun setThemeMode(mode: AppThemeMode) {
        prefs?.edit()?.putString(KEY_THEME_MODE, mode.name)?.apply()
        _themeMode.value = mode
    }

    /** Set and persist the preferred body weight unit ("kg" or "lbs"). */
    fun setWeightUnit(unit: String) {
        val normalized = if (unit.equals("lbs", ignoreCase = true)) "lbs" else "kg"
        prefs?.edit()?.putString(KEY_WEIGHT_UNIT, normalized)?.apply()
        _weightUnit.value = normalized
    }

    /** Set and persist the app user role (Athlete vs Coach). */
    fun setUserRole(role: UserRole) {
        prefs?.edit()?.putString(KEY_USER_ROLE, role.name)?.apply()
        _userRole.value = role
    }

    /** Persist custom pre-workout Warm-up defaults for future `Log Session` timers. */
    fun setWorkoutWarmupDefaults(defaults: WorkoutWarmupDefaults) {
        val clean = defaults.sanitized()
        prefs?.edit()?.putString(KEY_WORKOUT_WARMUP_DEFAULTS, clean.encodeJson())?.apply()
        _workoutWarmupDefaults.value = clean
    }

    /** Reset pre-workout Warm-up defaults back to factory `15m Time Cap`. */
    fun resetWorkoutWarmupDefaults() {
        prefs?.edit()?.remove(KEY_WORKOUT_WARMUP_DEFAULTS)?.apply()
        _workoutWarmupDefaults.value = WorkoutWarmupDefaults.FACTORY_DEFAULT
    }

    /** Persist default block-to-block transition seconds (`0..3600`) for workout timer queues. */
    fun setDefaultTransitionSeconds(seconds: Int) {
        val clean = WorkoutTimerQueueBuilder.sanitizeTransitionSeconds(seconds)
        prefs?.edit()?.putInt(KEY_DEFAULT_TRANSITION_SECONDS, clean)?.apply()
        _defaultTransitionSeconds.value = clean
    }

    /** Reset default block-to-block transition seconds back to factory `2m` (`120s`). */
    fun resetDefaultTransitionSeconds() {
        prefs?.edit()?.remove(KEY_DEFAULT_TRANSITION_SECONDS)?.apply()
        _defaultTransitionSeconds.value = WorkoutTimerQueueBuilder.DEFAULT_TRANSITION_SECONDS
    }

    /** Persist global default Weekly Body Weight horizon weights (`w7:w14:w21:w28`). */
    fun setWeeklyBodyWeightWeights(weights: WeeklyBodyWeightWeights) {
        val clean = weights.sanitized()
        prefs?.edit()?.putString(KEY_WEEKLY_BW_WEIGHTS, clean.ratioString)?.apply()
        _weeklyBodyWeightWeights.value = clean
    }

    /** Reset global default Weekly Body Weight horizon weights back to factory `3:4:2:1`. */
    fun resetWeeklyBodyWeightWeights() {
        prefs?.edit()?.remove(KEY_WEEKLY_BW_WEIGHTS)?.apply()
        _weeklyBodyWeightWeights.value = WeeklyBodyWeightWeights.DEFAULT
    }

    /** Save authenticated user session to survive app updates and reboots. */
    fun saveAuthSession(email: String?, uid: String?, isAnon: Boolean = false, remember: Boolean = true) {
        if (!remember || email.isNullOrBlank()) {
            clearAuthSession()
            return
        }
        if (uid.isNullOrBlank() || uid.contains("@")) {
            runCatching {
                android.util.Log.w("DataModeManager", "Rejected invalid UID (blank or email string): '$uid'")
            }
            return
        }
        val determinedRole = resolveRoleForUser(email)
        setUserRole(determinedRole)
        prefs?.edit()
            ?.putString(KEY_SAVED_USER_EMAIL, email)
            ?.putString(KEY_SAVED_USER_UID, uid)
            ?.putBoolean(KEY_SAVED_USER_IS_ANON, isAnon)
            ?.putBoolean(KEY_REMEMBER_ME, true)
            ?.apply()
    }

    /** Clear saved authenticated session on explicit sign out. */
    fun clearAuthSession() {
        prefs?.edit()
            ?.remove(KEY_SAVED_USER_EMAIL)
            ?.remove(KEY_SAVED_USER_UID)
            ?.remove(KEY_SAVED_USER_IS_ANON)
            ?.remove(KEY_REMEMBER_ME)
            ?.apply()
    }

    /** Rehydrate saved authenticated user session if available. */
    fun getPersistedAuthUser(): AuthUser? {
        val remember = prefs?.getBoolean(KEY_REMEMBER_ME, true) ?: true
        if (!remember) return null
        val email = prefs?.getString(KEY_SAVED_USER_EMAIL, null)
        val uid = prefs?.getString(KEY_SAVED_USER_UID, null)
        val isAnon = prefs?.getBoolean(KEY_SAVED_USER_IS_ANON, false) ?: false
        if (!email.isNullOrBlank() && !uid.isNullOrBlank()) {
            return AuthUser(uid = uid, email = email, isAnonymous = isAnon)
        }
        return null
    }

    /** Resolves the default user role given an email or username. */
    fun resolveRoleForUser(email: String?): UserRole {
        val normalized = email?.trim()?.lowercase() ?: return UserRole.ATHLETE
        return when {
            normalized == "pv.joseangel@gmail.com" || normalized == "coach@crosstraining.app" || normalized == "coach" -> UserRole.COACH
            normalized.startsWith("jangelpv") || normalized == "athlete@crosstraining.app" || normalized == "athlete" -> UserRole.ATHLETE
            else -> _userRole.value
        }
    }

    private var testRepository: Repository? = null
    private var testDemoRepository: Repository? = null

    /** Sets a repository override for unit and integration testing. */
    fun setRepositoryForTesting(repo: Repository?, demoRepo: Repository? = null) {
        testRepository = repo
        testDemoRepository = demoRepo
    }

    /** Real database repository backing athlete data; falls back to [testRepository] in tests. */
    val realRepository: Repository
        get() = testRepository ?: underlyingRealRepository

    /** Repository for [demoMode], honoring test overrides. */
    open fun repositoryForMode(demoMode: Boolean): Repository =
        if (demoMode) (testDemoRepository ?: testRepository ?: demoRepository) else realRepository

    /** Repository currently backing the UI. */
    val current: Repository
        get() = repositoryForMode(_demoMode.value)

    /** Emits the active repository, switching live when the mode changes. */
    val repositoryFlow: Flow<Repository> =
        _demoMode.map { demo -> repositoryForMode(demo) }

    /** Enable/disable demo mode in-memory; seeds the demo database on first use. */
    suspend fun setDemoMode(enabled: Boolean) {
        if (enabled) seedIfNeeded()
        _demoMode.value = enabled
    }

    /**
     * Re-seed if the app starts in demo mode with a dataset generated by an
     * older [DemoData.SEED_VERSION]. Demo edits are disposable by definition,
     * so upgrading the sample data wins over preserving them.
     */
    suspend fun refreshDemoIfStale() {
        if (_demoMode.value) seedIfNeeded()
    }

    /** Restore the demo database to its pristine generated dataset. */
    suspend fun resetDemoData() {
        if (appContext == null) return
        demoRepository.importSnapshot(DemoData.snapshot())
        prefs?.edit()?.putInt(KEY_SEED_VERSION, DemoData.SEED_VERSION)?.apply()
    }

    private suspend fun seedIfNeeded() {
        if (appContext == null) return
        val stale = (prefs?.getInt(KEY_SEED_VERSION, 0) ?: 0) < DemoData.SEED_VERSION
        if (stale || demoRepository.exportSnapshot().sessions.isEmpty()) resetDemoData()
    }

    private val inMemoryDraftFallback = mutableMapOf<String, String>()

    private fun draftKey(demoMode: Boolean): String =
        if (demoMode) KEY_ACTIVE_WORKOUT_DRAFT_DEMO else KEY_ACTIVE_WORKOUT_DRAFT_REAL

    /** Read serialized active workout draft JSON isolated per [demoMode]. */
    open fun readActiveWorkoutDraftJson(demoMode: Boolean): String? {
        val key = draftKey(demoMode)
        return prefs?.getString(key, null) ?: inMemoryDraftFallback[key]
    }

    /** Persist serialized active workout draft JSON isolated per [demoMode]. */
    open fun writeActiveWorkoutDraftJson(demoMode: Boolean, payload: String) {
        val key = draftKey(demoMode)
        if (prefs != null) {
            prefs.edit().putString(key, payload).apply()
        } else {
            inMemoryDraftFallback[key] = payload
        }
    }

    /** Clear serialized active workout draft JSON for [demoMode]. */
    open fun clearActiveWorkoutDraftJson(demoMode: Boolean) {
        val key = draftKey(demoMode)
        if (prefs != null) {
            prefs.edit().remove(key).apply()
        } else {
            inMemoryDraftFallback.remove(key)
        }
    }

    private fun libraryDraftsKey(demoMode: Boolean): String =
        if (demoMode) KEY_LIBRARY_DRAFTS_DEMO else KEY_LIBRARY_DRAFTS_REAL

    /** Read serialized library drafts JSON isolated per [demoMode]. */
    open fun readLibraryDraftsJson(demoMode: Boolean): String? {
        val key = libraryDraftsKey(demoMode)
        return prefs?.getString(key, null) ?: inMemoryDraftFallback[key]
    }

    /** Persist serialized library drafts JSON isolated per [demoMode]. */
    open fun writeLibraryDraftsJson(demoMode: Boolean, payload: String) {
        val key = libraryDraftsKey(demoMode)
        if (prefs != null) {
            prefs.edit().putString(key, payload).apply()
        } else {
            inMemoryDraftFallback[key] = payload
        }
    }

    /** Clear serialized library drafts JSON for [demoMode]. */
    open fun clearLibraryDraftsJson(demoMode: Boolean) {
        val key = libraryDraftsKey(demoMode)
        if (prefs != null) {
            prefs.edit().remove(key).apply()
        } else {
            inMemoryDraftFallback.remove(key)
        }
    }

    private val inMemoryBooleanFallback = mutableMapOf<String, Boolean>()

    private fun waveDefaultV2MigratedKey(demoMode: Boolean): String =
        if (demoMode) KEY_WAVE_DEFAULT_V2_MIGRATED_DEMO else KEY_WAVE_DEFAULT_V2_MIGRATED_REAL

    /** Whether the one-time legacy 4×210s → 3-per-step wave default migration ran for [demoMode]. */
    open fun hasMigratedWaveDefaultV2(demoMode: Boolean): Boolean {
        val key = waveDefaultV2MigratedKey(demoMode)
        return prefs?.getBoolean(key, false) ?: inMemoryBooleanFallback[key] ?: false
    }

    /** Marks the one-time legacy wave default migration complete for [demoMode]. */
    open fun markWaveDefaultV2Migrated(demoMode: Boolean) {
        val key = waveDefaultV2MigratedKey(demoMode)
        if (prefs != null) {
            prefs.edit().putBoolean(key, true).apply()
        } else {
            inMemoryBooleanFallback[key] = true
        }
    }

    /** Whether the one-time cloud-download wave default migration ran for the signed-in account. */
    open fun hasMigratedWaveDefaultV2Cloud(): Boolean {
        val key = KEY_WAVE_DEFAULT_V2_MIGRATED_CLOUD
        return prefs?.getBoolean(key, false) ?: inMemoryBooleanFallback[key] ?: false
    }

    /** Marks the one-time cloud-download wave default migration complete. */
    open fun markWaveDefaultV2CloudMigrated() {
        val key = KEY_WAVE_DEFAULT_V2_MIGRATED_CLOUD
        if (prefs != null) {
            prefs.edit().putBoolean(key, true).apply()
        } else {
            inMemoryBooleanFallback[key] = true
        }
    }

    private companion object {
        const val KEY_SEED_VERSION = "demoSeedVersion"
        const val KEY_THEME_MODE = "themeMode"
        const val KEY_WEIGHT_UNIT = "weightUnit"
        const val KEY_USER_ROLE = "userRole"
        const val KEY_SAVED_USER_EMAIL = "savedUserEmail"
        const val KEY_SAVED_USER_UID = "savedUserUid"
        const val KEY_SAVED_USER_IS_ANON = "savedUserIsAnon"
        const val KEY_REMEMBER_ME = "rememberMe"
        const val KEY_ACTIVE_WORKOUT_DRAFT_REAL = "active_workout_draft_real"
        const val KEY_ACTIVE_WORKOUT_DRAFT_DEMO = "active_workout_draft_demo"
        const val KEY_LIBRARY_DRAFTS_REAL = "library_drafts_real"
        const val KEY_LIBRARY_DRAFTS_DEMO = "library_drafts_demo"
        const val KEY_WORKOUT_WARMUP_DEFAULTS = "workoutWarmupDefaults"
        const val KEY_DEFAULT_TRANSITION_SECONDS = "defaultTransitionSeconds"
        const val KEY_WEEKLY_BW_WEIGHTS = "weeklyBodyWeightWeights"
        const val KEY_WAVE_DEFAULT_V2_MIGRATED_REAL = "wave_default_v2_migrated_real"
        const val KEY_WAVE_DEFAULT_V2_MIGRATED_DEMO = "wave_default_v2_migrated_demo"
        const val KEY_WAVE_DEFAULT_V2_MIGRATED_CLOUD = "wave_default_v2_migrated_cloud"
    }
}
