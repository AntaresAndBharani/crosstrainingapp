package com.fractanomics.crosstraining.data

import android.content.SharedPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests verifying in-memory session-scoped DataModeManager behaviour (Issue #482 / Parent #481).
 *
 * Acceptance Criteria (Scenario 1):
 * - Given an athlete or guest launches the application
 * - When the application initializes and navigation mounts
 * - Then DataModeManager initializes with demoMode == false in-memory
 * - And no demoMode preference is read from or written to SharedPreferences
 * - And the active database is crosstraining.db (realRepository)
 */
class DataModeManagerTest {

    @Test
    fun coldStart_initializesWithDemoModeFalseInMemory() {
        val manager = DataModeManager(context = null)
        assertFalse("DataModeManager must default to demoMode == false on launch", manager.demoMode.value)
    }

    @Test
    fun coldStart_ignoresPersistedDemoModePreferenceAndNeverReadsIt() {
        // Given an existing user who previously had demoMode=true stored in SharedPreferences
        val fakePrefs = FakeTrackingSharedPreferences(mapOf("demoMode" to true))

        // When DataModeManager initializes
        val manager = DataModeManager(context = null, sharedPreferences = fakePrefs)

        // Then demoMode is false in-memory
        assertFalse("demoMode must be false in-memory regardless of stored preferences", manager.demoMode.value)
        // And "demoMode" was never read from SharedPreferences
        assertFalse("KEY_DEMO_MODE must not be read from SharedPreferences", fakePrefs.readKeys.contains("demoMode"))
    }

    @Test
    fun setDemoMode_togglesInMemoryStateOnly_andDoesNotWriteToSharedPreferences() = runTest {
        val fakePrefs = FakeTrackingSharedPreferences()
        val manager = DataModeManager(context = null, sharedPreferences = fakePrefs)

        // Initially false
        assertFalse(manager.demoMode.value)

        // When toggling to demo mode
        manager.setDemoMode(true)
        assertTrue("demoMode should be true in-memory", manager.demoMode.value)
        assertFalse("KEY_DEMO_MODE must not be written to SharedPreferences", fakePrefs.writtenKeys.contains("demoMode"))
        assertFalse("Preferences must not contain demoMode key", fakePrefs.contains("demoMode"))

        // When toggling back to real data
        manager.setDemoMode(false)
        assertFalse("demoMode should be false in-memory", manager.demoMode.value)
        assertFalse("KEY_DEMO_MODE must not be written to SharedPreferences", fakePrefs.writtenKeys.contains("demoMode"))
    }

    @Test
    fun realRepository_returnsTestRepositoryWhenProvided() {
        val fakeDb = FakeSampleAppDatabase()
        val fakeRepo = Repository(fakeDb, FakeTransactionRunner(fakeDb))
        val manager = DataModeManager(context = null)

        manager.setRepositoryForTesting(fakeRepo)

        assertEquals("realRepository must return testRepository when set", fakeRepo, manager.realRepository)
        assertEquals("current repository must return realRepository in default state", fakeRepo, manager.current)
    }

    @Test
    fun current_switchesBetweenRealAndDemo_whileRealRepositoryRemainsIsolated() = runTest {
        val fakeDbReal = FakeSampleAppDatabase()
        val fakeDbDemo = FakeSampleAppDatabase()
        val realRepo = Repository(fakeDbReal, FakeTransactionRunner(fakeDbReal))
        val demoRepo = Repository(fakeDbDemo, FakeTransactionRunner(fakeDbDemo))

        val manager = DataModeManager(context = null)
        manager.setRepositoryForTesting(repo = realRepo, demoRepo = demoRepo)

        // Real data active initially
        assertEquals(realRepo, manager.current)
        assertEquals(realRepo, manager.realRepository)
        assertEquals(realRepo, manager.repositoryFlow.first())

        // Toggle to demo mode
        manager.setDemoMode(true)
        assertEquals(demoRepo, manager.current)
        assertEquals(realRepo, manager.realRepository) // realRepository stays isolated!

        // Toggle back to real data
        manager.setDemoMode(false)
        assertEquals(realRepo, manager.current)
        assertEquals(realRepo, manager.realRepository)
    }

    @Test
    fun saveAuthSession_rejectsMalformedUidContainingAtSign() {
        val fakePrefs = FakeTrackingSharedPreferences()
        val manager = DataModeManager(context = null, sharedPreferences = fakePrefs)

        manager.saveAuthSession("athlete@example.com", "athlete@example.com")

        assertFalse("Malformed UID containing @ must not be written", fakePrefs.contains("savedUserUid"))
        assertFalse("Email must not be written when UID is invalid", fakePrefs.contains("savedUserEmail"))
    }

    @Test
    fun saveAuthSession_rejectsBlankUid() {
        val fakePrefs = FakeTrackingSharedPreferences()
        val manager = DataModeManager(context = null, sharedPreferences = fakePrefs)

        manager.saveAuthSession("athlete@example.com", "   ")

        assertFalse("Blank UID must not be written", fakePrefs.contains("savedUserUid"))
        assertFalse("Email must not be written when UID is blank", fakePrefs.contains("savedUserEmail"))
    }

    @Test
    fun saveAuthSession_persistsValidUidAndEmail() {
        val fakePrefs = FakeTrackingSharedPreferences()
        val manager = DataModeManager(context = null, sharedPreferences = fakePrefs)

        manager.saveAuthSession("athlete@example.com", "valid_firebase_uid_123")

        assertEquals("athlete@example.com", fakePrefs.getString("savedUserEmail", null))
        assertEquals("valid_firebase_uid_123", fakePrefs.getString("savedUserUid", null))
        assertTrue(fakePrefs.getBoolean("rememberMe", false))
    }

    @Test
    fun workoutWarmupDefaults_coldStartDefaultsTo15mCapAndPersistsUpdatesAndReset() {
        val fakePrefs = FakeTrackingSharedPreferences()
        val manager = DataModeManager(context = null, sharedPreferences = fakePrefs)

        assertEquals(
            com.fractanomics.crosstraining.ui.timer.WorkoutWarmupDefaults.FACTORY_DEFAULT,
            manager.workoutWarmupDefaults.value
        )

        val custom = com.fractanomics.crosstraining.ui.timer.WorkoutWarmupDefaults(
            enabledByDefault = false,
            mode = com.fractanomics.crosstraining.ui.timer.TimerMode.EMOM,
            intervalSeconds = 60,
            totalRounds = 10
        )
        manager.setWorkoutWarmupDefaults(custom)
        assertEquals(custom, manager.workoutWarmupDefaults.value)
        assertTrue(fakePrefs.contains("workoutWarmupDefaults"))

        // Reload new DataModeManager against same SharedPreferences
        val reloaded = DataModeManager(context = null, sharedPreferences = fakePrefs)
        assertEquals(custom, reloaded.workoutWarmupDefaults.value)

        // Reset restores factory 15m Time Cap defaults
        reloaded.resetWorkoutWarmupDefaults()
        assertEquals(
            com.fractanomics.crosstraining.ui.timer.WorkoutWarmupDefaults.FACTORY_DEFAULT,
            reloaded.workoutWarmupDefaults.value
        )
        assertFalse(fakePrefs.contains("workoutWarmupDefaults"))
    }

    @Test
    fun workoutWarmupDefaults_corruptJsonSafelyFallsBackToFactoryDefault() {
        val fakePrefs = FakeTrackingSharedPreferences(mapOf("workoutWarmupDefaults" to "not-valid-json"))
        val manager = DataModeManager(context = null, sharedPreferences = fakePrefs)

        assertEquals(
            com.fractanomics.crosstraining.ui.timer.WorkoutWarmupDefaults.FACTORY_DEFAULT,
            manager.workoutWarmupDefaults.value
        )
    }

    @Test
    fun workoutWarmupDefaults_legacyTransitionAfterSecondsFieldIsIgnoredOnDecode() {
        val legacyJson = """
            {"schemaVersion":1,"enabledByDefault":true,"mode":"TIME_CAP","targetMinutes":15,"intervalSeconds":60,"workSeconds":20,"restSeconds":10,"totalRounds":1,"transitionAfterSeconds":60}
        """.trimIndent()
        val fakePrefs = FakeTrackingSharedPreferences(mapOf("workoutWarmupDefaults" to legacyJson))
        val manager = DataModeManager(context = null, sharedPreferences = fakePrefs)

        assertEquals(
            com.fractanomics.crosstraining.ui.timer.WorkoutWarmupDefaults.FACTORY_DEFAULT,
            manager.workoutWarmupDefaults.value
        )
    }

    @Test
    fun defaultTransitionSeconds_coldStartDefaultsTo120sPersistsClampsAndResets() {
        val fakePrefs = FakeTrackingSharedPreferences()
        val manager = DataModeManager(context = null, sharedPreferences = fakePrefs)

        assertEquals(120, manager.defaultTransitionSeconds.value)

        // Persists valid updates including 0s direct
        manager.setDefaultTransitionSeconds(90)
        assertEquals(90, manager.defaultTransitionSeconds.value)
        assertEquals(90, fakePrefs.getInt("defaultTransitionSeconds", -1))

        val reloaded = DataModeManager(context = null, sharedPreferences = fakePrefs)
        assertEquals(90, reloaded.defaultTransitionSeconds.value)

        reloaded.setDefaultTransitionSeconds(0)
        assertEquals(0, reloaded.defaultTransitionSeconds.value)
        assertEquals(0, DataModeManager(context = null, sharedPreferences = fakePrefs).defaultTransitionSeconds.value)

        // Clamps out-of-range values
        reloaded.setDefaultTransitionSeconds(-15)
        assertEquals(0, reloaded.defaultTransitionSeconds.value)
        reloaded.setDefaultTransitionSeconds(9999)
        assertEquals(3600, reloaded.defaultTransitionSeconds.value)

        // Persisted out-of-range value also clamps on cold start
        val dirtyPrefs = FakeTrackingSharedPreferences(mapOf("defaultTransitionSeconds" to 7200))
        assertEquals(3600, DataModeManager(context = null, sharedPreferences = dirtyPrefs).defaultTransitionSeconds.value)

        // Reset restores factory 120s and removes key
        reloaded.resetDefaultTransitionSeconds()
        assertEquals(120, reloaded.defaultTransitionSeconds.value)
        assertFalse(fakePrefs.contains("defaultTransitionSeconds"))
    }

    @Test
    fun weeklyBodyWeightWeights_coldStartDefaultsPersistsSanitizesAndResets() {
        val fakePrefs = FakeTrackingSharedPreferences()
        val manager = DataModeManager(context = null, sharedPreferences = fakePrefs)

        assertEquals(
            com.fractanomics.crosstraining.data.model.WeeklyBodyWeightWeights.DEFAULT,
            manager.weeklyBodyWeightWeights.value
        )

        val custom = com.fractanomics.crosstraining.data.model.WeeklyBodyWeightWeights(2, 4, 3, 1)
        manager.setWeeklyBodyWeightWeights(custom)
        assertEquals(custom, manager.weeklyBodyWeightWeights.value)
        assertEquals("2:4:3:1", fakePrefs.getString("weeklyBodyWeightWeights", null))

        val reloaded = DataModeManager(context = null, sharedPreferences = fakePrefs)
        assertEquals(custom, reloaded.weeklyBodyWeightWeights.value)

        // Zero-sum weights fall back to factory 3:4:2:1
        val dirtyPrefs = FakeTrackingSharedPreferences(mapOf("weeklyBodyWeightWeights" to "0:0:0:0"))
        assertEquals(
            com.fractanomics.crosstraining.data.model.WeeklyBodyWeightWeights.DEFAULT,
            DataModeManager(context = null, sharedPreferences = dirtyPrefs).weeklyBodyWeightWeights.value
        )
        val corruptPrefs = FakeTrackingSharedPreferences(mapOf("weeklyBodyWeightWeights" to "bad-value"))
        assertEquals(
            com.fractanomics.crosstraining.data.model.WeeklyBodyWeightWeights.DEFAULT,
            DataModeManager(context = null, sharedPreferences = corruptPrefs).weeklyBodyWeightWeights.value
        )

        // Reset restores factory 3:4:2:1 and removes key
        reloaded.resetWeeklyBodyWeightWeights()
        assertEquals(
            com.fractanomics.crosstraining.data.model.WeeklyBodyWeightWeights.DEFAULT,
            reloaded.weeklyBodyWeightWeights.value
        )
        assertFalse(fakePrefs.contains("weeklyBodyWeightWeights"))
    }

    @Test
    fun waveDefaultV2MigrationFlags_isolateRealDemoCloudAndPersist() {
        val fakePrefs = FakeTrackingSharedPreferences()
        val manager = DataModeManager(context = null, sharedPreferences = fakePrefs)

        assertFalse(manager.hasMigratedWaveDefaultV2(demoMode = false))
        assertFalse(manager.hasMigratedWaveDefaultV2(demoMode = true))
        assertFalse(manager.hasMigratedWaveDefaultV2Cloud())

        manager.markWaveDefaultV2Migrated(demoMode = false)
        assertTrue(manager.hasMigratedWaveDefaultV2(demoMode = false))
        assertFalse(manager.hasMigratedWaveDefaultV2(demoMode = true))
        assertFalse(manager.hasMigratedWaveDefaultV2Cloud())
        assertTrue(fakePrefs.getBoolean("wave_default_v2_migrated_real", false))

        manager.markWaveDefaultV2Migrated(demoMode = true)
        manager.markWaveDefaultV2CloudMigrated()

        val reloaded = DataModeManager(context = null, sharedPreferences = fakePrefs)
        assertTrue(reloaded.hasMigratedWaveDefaultV2(demoMode = false))
        assertTrue(reloaded.hasMigratedWaveDefaultV2(demoMode = true))
        assertTrue(reloaded.hasMigratedWaveDefaultV2Cloud())

        // In-memory fallback when prefs == null
        val memOnly = DataModeManager(context = null, sharedPreferences = null)
        assertFalse(memOnly.hasMigratedWaveDefaultV2(demoMode = false))
        memOnly.markWaveDefaultV2Migrated(demoMode = false)
        assertTrue(memOnly.hasMigratedWaveDefaultV2(demoMode = false))
        assertFalse(memOnly.hasMigratedWaveDefaultV2(demoMode = true))
        assertFalse(memOnly.hasMigratedWaveDefaultV2Cloud())
        memOnly.markWaveDefaultV2CloudMigrated()
        assertTrue(memOnly.hasMigratedWaveDefaultV2Cloud())
    }

    /**
     * In-memory SharedPreferences fake to track read/write operations on preference keys.
     */
    class FakeTrackingSharedPreferences(initialValues: Map<String, Any> = emptyMap()) : SharedPreferences {
        val store = HashMap<String, Any?>(initialValues)
        val readKeys = mutableSetOf<String>()
        val writtenKeys = mutableSetOf<String>()

        override fun getAll(): MutableMap<String, *> = HashMap(store)

        override fun getString(key: String?, defValue: String?): String? {
            if (key != null) readKeys.add(key)
            return (store[key] as? String) ?: defValue
        }

        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? {
            if (key != null) readKeys.add(key)
            @Suppress("UNCHECKED_CAST")
            return (store[key] as? MutableSet<String>) ?: defValues
        }

        override fun getInt(key: String?, defValue: Int): Int {
            if (key != null) readKeys.add(key)
            return (store[key] as? Int) ?: defValue
        }

        override fun getLong(key: String?, defValue: Long): Long {
            if (key != null) readKeys.add(key)
            return (store[key] as? Long) ?: defValue
        }

        override fun getFloat(key: String?, defValue: Float): Float {
            if (key != null) readKeys.add(key)
            return (store[key] as? Float) ?: defValue
        }

        override fun getBoolean(key: String?, defValue: Boolean): Boolean {
            if (key != null) readKeys.add(key)
            return (store[key] as? Boolean) ?: defValue
        }

        override fun contains(key: String?): Boolean {
            return store.containsKey(key)
        }

        override fun edit(): SharedPreferences.Editor = FakeEditor()

        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        inner class FakeEditor : SharedPreferences.Editor {
            override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                if (key != null) {
                    writtenKeys.add(key)
                    store[key] = value
                }
                return this
            }

            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor {
                if (key != null) {
                    writtenKeys.add(key)
                    store[key] = values
                }
                return this
            }

            override fun putInt(key: String?, value: Int): SharedPreferences.Editor {
                if (key != null) {
                    writtenKeys.add(key)
                    store[key] = value
                }
                return this
            }

            override fun putLong(key: String?, value: Long): SharedPreferences.Editor {
                if (key != null) {
                    writtenKeys.add(key)
                    store[key] = value
                }
                return this
            }

            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor {
                if (key != null) {
                    writtenKeys.add(key)
                    store[key] = value
                }
                return this
            }

            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor {
                if (key != null) {
                    writtenKeys.add(key)
                    store[key] = value
                }
                return this
            }

            override fun remove(key: String?): SharedPreferences.Editor {
                if (key != null) {
                    store.remove(key)
                }
                return this
            }

            override fun clear(): SharedPreferences.Editor {
                store.clear()
                return this
            }

            override fun commit(): Boolean = true

            override fun apply() {}
        }
    }
}
