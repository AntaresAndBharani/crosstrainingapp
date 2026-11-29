package com.fractanomics.crosstraining.ui.draft

import android.content.SharedPreferences
import com.fractanomics.crosstraining.data.DataModeManager
import com.fractanomics.crosstraining.data.FakeSampleAppDatabase
import com.fractanomics.crosstraining.data.FakeTransactionRunner
import com.fractanomics.crosstraining.data.Repository
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.ui.AppViewModel
import com.fractanomics.crosstraining.util.AvailableBlock
import com.fractanomics.crosstraining.util.AvailableBlockExercise
import com.fractanomics.crosstraining.util.DailyRoutine
import com.fractanomics.crosstraining.util.DailyRoutineItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryDraftPersistenceTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var sharedPrefs: TestLibrarySharedPreferences
    private lateinit var realRepository: Repository
    private lateinit var demoRepository: Repository
    private lateinit var dataModeManager: DataModeManager
    private lateinit var viewModel: AppViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        sharedPrefs = TestLibrarySharedPreferences()
        val realDb = FakeSampleAppDatabase().apply { populateSampleData() }
        val demoDb = FakeSampleAppDatabase().apply { populateSampleData() }
        realRepository = Repository(realDb, FakeTransactionRunner(realDb))
        demoRepository = Repository(demoDb, FakeTransactionRunner(demoDb))
        dataModeManager = DataModeManager(context = null, sharedPreferences = sharedPrefs)
        dataModeManager.setRepositoryForTesting(repo = realRepository, demoRepo = demoRepository)
        viewModel = AppViewModel(dataModeManager)
        testDispatcher.scheduler.advanceUntilIdle()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `untouched new and edit snapshots stay idle and revert to baseline clears dirty flag`() {
        val cleanNewRoutine = RoutineDraftSnapshot()
        assertFalse(cleanNewRoutine.hasUnsavedChanges())
        assertNull(cleanNewRoutine.toBannerItem())

        val existingRoutine = DailyRoutine(
            id = 15L,
            title = "Tuesday Barbell",
            notes = "Keep tempo steady",
            items = listOf(DailyRoutineItem.StandaloneExercise(1L, "Back Squat", "5x5"))
        )
        val seededEditRoutine = RoutineDraftSnapshot.fromDailyRoutine(existingRoutine)
        assertFalse(seededEditRoutine.hasUnsavedChanges())
        assertNull(seededEditRoutine.toBannerItem())

        val editedRoutine = seededEditRoutine.copy(title = "Tuesday Heavy Squat")
        assertTrue(editedRoutine.hasUnsavedChanges())
        assertEquals("Unsaved edit", editedRoutine.toBannerItem()?.badgeLabel)
        assertFalse(editedRoutine.copy(title = "Tuesday Barbell").hasUnsavedChanges())

        val cleanNewComplex = ComplexDraftSnapshot()
        assertFalse(cleanNewComplex.hasUnsavedChanges())
        assertTrue(cleanNewComplex.copy(selectedExerciseIds = listOf(1L)).hasUnsavedChanges())

        val existingBlock = AvailableBlock(
            id = 22L,
            title = "Clean Flow",
            instructions = "E2MOM x 5",
            exercises = listOf(AvailableBlockExercise(3L, "Clean", true)),
            trackedPrs = emptyList()
        )
        val seededEditComplex = ComplexDraftSnapshot.fromAvailableBlock(existingBlock)
        assertFalse(seededEditComplex.hasUnsavedChanges())
        assertTrue(seededEditComplex.copy(instructions = "E2MOM x 6").hasUnsavedChanges())
        assertFalse(seededEditComplex.copy(instructions = "E2MOM x 6").copy(instructions = "E2MOM x 5").hasUnsavedChanges())

        val cleanNewExercise = ExerciseDraftSnapshot()
        assertFalse(cleanNewExercise.hasUnsavedChanges())
        assertTrue(cleanNewExercise.copy(category = ExerciseCategory.GYMNASTICS.name).hasUnsavedChanges())

        val existingExercise = Exercise(7L, "Pull-ups", ExerciseCategory.GYMNASTICS, MetricType.REPS, "reps", false)
        val seededEditExercise = ExerciseDraftSnapshot.fromExercise(existingExercise)
        assertFalse(seededEditExercise.hasUnsavedChanges())
        assertTrue(seededEditExercise.copy(metricType = MetricType.WEIGHT.name).hasUnsavedChanges())
    }

    @Test
    fun `debounced update synchronous flush independent clear and cold restart preserve all 3 drafts`() =
        runTest(testDispatcher) {
            val routineDraft = RoutineDraftSnapshot(
                title = "Friday Conditioning",
                items = listOf(
                    ActiveRoutineItemSnapshot(kind = "BLOCK", blockId = 1L, blockTitle = "Clean Complex"),
                    ActiveRoutineItemSnapshot(kind = "EXERCISE", exerciseId = 2L, exerciseName = "Pull-ups")
                ),
                scrollOffsetPx = 120
            )
            val complexDraft = ComplexDraftSnapshot(
                title = "Snatch Balance",
                instructions = "3+1 every 2 min",
                selectedExerciseIds = listOf(4L, 5L),
                scrollOffsetPx = 80
            )
            val exerciseDraft = ExerciseDraftSnapshot(
                name = "Echo Bike",
                category = ExerciseCategory.MACHINE.name,
                metricType = MetricType.CALORIES.name
            )

            viewModel.updateRoutineDraft(routineDraft)
            assertTrue(viewModel.libraryDraftsSummary.value.hasRoutineDraft)
            assertNull(dataModeManager.readLibraryDraftsJson(demoMode = false))

            advanceTimeBy(550L)
            assertNotNull(dataModeManager.readLibraryDraftsJson(demoMode = false))

            viewModel.flushComplexDraftNow(complexDraft)
            viewModel.flushExerciseDraftNow(exerciseDraft)
            assertEquals(3, viewModel.libraryDraftsSummary.value.activeDraftCount())
            assertTrue(viewModel.libraryDraftsSummary.value.hasDraftForTab(0))
            assertTrue(viewModel.libraryDraftsSummary.value.hasDraftForTab(1))
            assertTrue(viewModel.libraryDraftsSummary.value.hasDraftForTab(2))

            // Simulate process death & cold relaunch against same SharedPreferences
            val restartedManager = DataModeManager(context = null, sharedPreferences = sharedPrefs)
            restartedManager.setRepositoryForTesting(repo = realRepository, demoRepo = demoRepository)
            val restartedVm = AppViewModel(restartedManager)
            advanceUntilIdle()

            assertEquals(3, restartedVm.libraryDraftsSummary.value.activeDraftCount())
            assertEquals(
                routineDraft,
                restartedVm.libraryDrafts.value.routineDraft?.copy(updatedAtEpochMillis = 0L)
            )
            assertEquals(
                complexDraft,
                restartedVm.libraryDrafts.value.complexDraft?.copy(updatedAtEpochMillis = 0L)
            )
            assertEquals(
                exerciseDraft,
                restartedVm.libraryDrafts.value.exerciseDraft?.copy(updatedAtEpochMillis = 0L)
            )

            // Clearing one draft keeps the other two intact
            restartedVm.clearComplexDraft()
            assertEquals(2, restartedVm.libraryDraftsSummary.value.activeDraftCount())
            assertTrue(restartedVm.libraryDraftsSummary.value.hasRoutineDraft)
            assertFalse(restartedVm.libraryDraftsSummary.value.hasComplexDraft)
            assertTrue(restartedVm.libraryDraftsSummary.value.hasExerciseDraft)

            restartedVm.clearRoutineDraft()
            restartedVm.clearExerciseDraft()
            assertFalse(restartedVm.libraryDraftsSummary.value.hasAnyDraft)
            assertNull(restartedManager.readLibraryDraftsJson(demoMode = false))
        }

    @Test
    fun `demo mode isolates real library drafts ignores stale emissions and resets cleanly`() =
        runTest(testDispatcher) {
            val realComplex = ComplexDraftSnapshot(
                title = "Real Complex",
                selectedExerciseIds = listOf(1L)
            )
            viewModel.flushComplexDraftNow(realComplex)
            assertEquals("Real Complex", viewModel.libraryDraftsSummary.value.complexBanner?.title)

            // Switch to Demo Data
            viewModel.setDemoMode(true)
            advanceUntilIdle()
            assertTrue(viewModel.demoMode.value)
            assertFalse(viewModel.libraryDraftsSummary.value.hasAnyDraft)

            // Stale emission tagged with expectedDemoMode = false must be dropped
            viewModel.flushRoutineDraftNow(RoutineDraftSnapshot(title = "Stale Real Leak"), expectedDemoMode = false)
            assertFalse(viewModel.libraryDraftsSummary.value.hasRoutineDraft)

            val demoExercise = ExerciseDraftSnapshot(name = "Demo Kettlebell Swing")
            viewModel.flushExerciseDraftNow(demoExercise, expectedDemoMode = true)
            assertEquals("Demo Kettlebell Swing", viewModel.libraryDraftsSummary.value.exerciseBanner?.title)

            // Reset demo data clears demo drafts without touching real drafts
            viewModel.resetDemoData()
            advanceUntilIdle()
            assertFalse(viewModel.libraryDraftsSummary.value.hasAnyDraft)

            // Switch back to Real Data -> Real draft is intact
            viewModel.setDemoMode(false)
            advanceUntilIdle()
            assertFalse(viewModel.demoMode.value)
            assertEquals("Real Complex", viewModel.libraryDraftsSummary.value.complexBanner?.title)
            assertFalse(viewModel.libraryDraftsSummary.value.hasExerciseDraft)
        }

    @Test
    fun `resolveLibraryDraftOpenAction banner formatting and summary match conflict matrix`() {
        assertEquals(
            LibraryDraftConflictAction.OPEN_FRESH,
            resolveLibraryDraftOpenAction(existingDraftTargetId = null, existingDraftActive = false, requestedTargetId = null)
        )
        assertEquals(
            LibraryDraftConflictAction.OPEN_FRESH,
            resolveLibraryDraftOpenAction(existingDraftTargetId = null, existingDraftActive = false, requestedTargetId = 42L)
        )
        assertEquals(
            LibraryDraftConflictAction.RESUME_EXISTING,
            resolveLibraryDraftOpenAction(existingDraftTargetId = null, existingDraftActive = true, requestedTargetId = null)
        )
        assertEquals(
            LibraryDraftConflictAction.RESUME_EXISTING,
            resolveLibraryDraftOpenAction(existingDraftTargetId = 42L, existingDraftActive = true, requestedTargetId = 42L)
        )
        assertEquals(
            LibraryDraftConflictAction.PROMPT_CONFLICT,
            resolveLibraryDraftOpenAction(existingDraftTargetId = null, existingDraftActive = true, requestedTargetId = 42L)
        )
        assertEquals(
            LibraryDraftConflictAction.PROMPT_CONFLICT,
            resolveLibraryDraftOpenAction(existingDraftTargetId = 42L, existingDraftActive = true, requestedTargetId = null)
        )
        assertEquals(
            LibraryDraftConflictAction.PROMPT_CONFLICT,
            resolveLibraryDraftOpenAction(existingDraftTargetId = 42L, existingDraftActive = true, requestedTargetId = 99L)
        )

        val routineBanner = RoutineDraftSnapshot(
            items = listOf(
                ActiveRoutineItemSnapshot(kind = "BLOCK", blockId = 1L, blockTitle = "Clean"),
                ActiveRoutineItemSnapshot(kind = "EXERCISE", exerciseId = 2L, exerciseName = "Squat"),
                ActiveRoutineItemSnapshot(kind = "EXERCISE", exerciseId = 3L, exerciseName = "Pull-ups")
            )
        ).toBannerItem()
        assertNotNull(routineBanner)
        assertEquals("Untitled routine", routineBanner?.title)
        assertEquals("Draft", routineBanner?.badgeLabel)
        assertEquals("1 complex · 2 exercises · Unsaved", routineBanner?.subtitle)
        assertTrue(routineBanner?.accessibilityLabel?.contains("Unsaved routine draft") == true)

        val complexBanner = ComplexDraftSnapshot(
            editingComplexId = 5L,
            originalTitle = "Old Title",
            originalInstructions = "A",
            title = "",
            instructions = "B",
            selectedExerciseIds = listOf(1L)
        ).toBannerItem()
        assertNotNull(complexBanner)
        assertEquals("Old Title", complexBanner?.title)
        assertEquals("Unsaved edit", complexBanner?.badgeLabel)
        assertEquals("1 exercise · Unsaved", complexBanner?.subtitle)

        val summary = LibraryDraftsSnapshot(
            routineDraft = RoutineDraftSnapshot(title = "R1"),
            complexDraft = ComplexDraftSnapshot(editingComplexId = 5L, originalTitle = "C1", title = "C1 mod")
        ).toSummary()
        assertEquals(2, summary.activeDraftCount())
        assertNull(summary.editingRoutineId)
        assertEquals(5L, summary.editingComplexId)
        assertNull(summary.bannerForTab(2))
        assertNull(summary.bannerForTab(99))
    }
}

private class TestLibrarySharedPreferences : SharedPreferences {
    private val data = linkedMapOf<String, Any?>()

    override fun getAll(): MutableMap<String, *> = data.toMutableMap()
    override fun getString(key: String?, defValue: String?): String? = data[key] as? String ?: defValue
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
    override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue
    override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue
    override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue
    override fun getBoolean(key: String?, defValue: Boolean): Boolean = (data[key] as? Boolean) ?: defValue
    override fun contains(key: String?): Boolean = data.containsKey(key)
    override fun edit(): SharedPreferences.Editor = EditorImpl()
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

    private inner class EditorImpl : SharedPreferences.Editor {
        private val pending = linkedMapOf<String, Any?>()
        private val removals = linkedSetOf<String>()
        private var clearAll = false

        override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = value
        }
        override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = this
        override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = value
        }
        override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = value
        }
        override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = value
        }
        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
            if (key != null) pending[key] = value
        }
        override fun remove(key: String?): SharedPreferences.Editor = apply {
            if (key != null) removals.add(key)
        }
        override fun clear(): SharedPreferences.Editor = apply { clearAll = true }
        override fun commit(): Boolean {
            apply()
            return true
        }
        override fun apply() {
            if (clearAll) data.clear()
            removals.forEach { data.remove(it) }
            pending.forEach { (k, v) -> if (v == null) data.remove(k) else data[k] = v }
        }
    }
}
