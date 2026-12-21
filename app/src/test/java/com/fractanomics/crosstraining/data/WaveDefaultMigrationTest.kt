package com.fractanomics.crosstraining.data

import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.Routine
import com.fractanomics.crosstraining.data.model.RoutineBlock
import com.fractanomics.crosstraining.ui.AppViewModel
import com.fractanomics.crosstraining.ui.draft.ActiveRoutineItemSnapshot
import com.fractanomics.crosstraining.ui.draft.LibraryDraftCodec
import com.fractanomics.crosstraining.ui.draft.LibraryDraftsSnapshot
import com.fractanomics.crosstraining.ui.draft.RoutineDraftSnapshot
import com.fractanomics.crosstraining.ui.timer.TimerEngine
import com.fractanomics.crosstraining.util.DAILY_ROUTINE_BLOCK_ITEM_FORMAT
import com.fractanomics.crosstraining.util.DAILY_ROUTINE_FORMAT
import com.fractanomics.crosstraining.util.DailyRoutineCodec
import com.fractanomics.crosstraining.util.DailyRoutineTimerSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WaveDefaultMigrationTest {

    private val testDispatcher = StandardTestDispatcher()
    private val legacy9 = DailyRoutineTimerSpec.resize(DailyRoutineTimerSpec.LEGACY_DEFAULT_WAVE_V1, 9)
    private val expected9 = DailyRoutineTimerSpec.resize(DailyRoutineTimerSpec.DEFAULT_WAVE, 9)
    private val custom9 = listOf(150, 180, 180, 180, 210, 210, 210, 210, 255)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private suspend fun insertRoutineWithBlock(
        db: FakeSampleAppDatabase,
        name: String,
        defaultFormat: String,
        notes: String
    ): Long {
        val routineId = db.routineDao().insert(
            Routine(
                name = name,
                mainExerciseId = null,
                description = "",
                defaultFormat = defaultFormat
            )
        )
        db.routineDao().insertBlock(
            RoutineBlock(
                routineId = routineId,
                position = 0,
                name = "Snatch",
                kind = BlockKind.COMPLEX,
                format = DAILY_ROUTINE_BLOCK_ITEM_FORMAT,
                setsCount = 9,
                targetRepsScheme = "",
                exerciseIdsCsv = "1",
                notes = notes
            )
        )
        return routineId
    }

    @Test
    fun repositoryMigration_updatesOnlyLegacyDailyRoutineBlocks_andIsIdempotent() = runTest(testDispatcher) {
        val db = FakeSampleAppDatabase()
        val repo = Repository(db, FakeTransactionRunner(db))

        val legacyNotes = "[dr_item=BLOCK:id=1:name=Snatch]\n[dr_timer=wave:${legacy9.joinToString(".")}]"
        val customNotes = "[dr_item=BLOCK:id=2:name=Clean]\n[dr_timer=wave:${custom9.joinToString(".")}]"

        val legacyDrId = insertRoutineWithBlock(db, "Snatch Day", DAILY_ROUTINE_FORMAT, legacyNotes)
        val customDrId = insertRoutineWithBlock(db, "Custom Day", DAILY_ROUTINE_FORMAT, customNotes)
        val nonDrId = insertRoutineWithBlock(db, "Available Block", "COMPLEX", legacyNotes)

        assertEquals(1, repo.migrateLegacyWaveTimerDefaultV1())

        val all = db.routineDao().getAllWithBlocksOnce().associateBy { it.routine.id }
        assertEquals(1, all.getValue(legacyDrId).blocks.size)
        assertEquals(
            DailyRoutineTimerSpec(expected9),
            DailyRoutineCodec.decodeTimerHeader(all.getValue(legacyDrId).blocks.single().notes)
        )
        assertEquals(
            DailyRoutineTimerSpec(custom9),
            DailyRoutineCodec.decodeTimerHeader(all.getValue(customDrId).blocks.single().notes)
        )
        // Non-DAILY_ROUTINE rows must never be touched
        assertEquals(
            DailyRoutineTimerSpec(legacy9),
            DailyRoutineCodec.decodeTimerHeader(all.getValue(nonDrId).blocks.single().notes)
        )

        // Second pass updates zero blocks
        assertEquals(0, repo.migrateLegacyWaveTimerDefaultV1())
    }

    @Test
    fun appViewModel_runsMigrationOncePerMode_updatesDraftState_andPreservesPostFlagIntentionalEdit() = runTest(testDispatcher) {
        val realDb = FakeSampleAppDatabase()
        val demoDb = FakeSampleAppDatabase()
        val realRepo = Repository(realDb, FakeTransactionRunner(realDb))
        val demoRepo = Repository(demoDb, FakeTransactionRunner(demoDb))
        val prefs = DataModeManagerTest.FakeTrackingSharedPreferences()

        val legacyNotes = "[dr_item=BLOCK:id=1:name=Snatch]\n[dr_timer=wave:${legacy9.joinToString(".")}]"
        val realRoutineId = insertRoutineWithBlock(realDb, "Real Snatch", DAILY_ROUTINE_FORMAT, legacyNotes)
        val demoRoutineId = insertRoutineWithBlock(demoDb, "Demo Snatch", DAILY_ROUTINE_FORMAT, legacyNotes)

        val draftSnapshot = LibraryDraftsSnapshot(
            routineDraft = RoutineDraftSnapshot(
                editingRoutineId = realRoutineId,
                title = "Real Snatch",
                originalItems = listOf(
                    ActiveRoutineItemSnapshot(kind = "BLOCK", blockId = 1L, blockTitle = "Snatch", waveTimerSeconds = legacy9)
                ),
                items = listOf(
                    ActiveRoutineItemSnapshot(kind = "BLOCK", blockId = 1L, blockTitle = "Snatch", waveTimerSeconds = legacy9)
                )
            )
        )
        val dataManager = DataModeManager(context = null, sharedPreferences = prefs).apply {
            setRepositoryForTesting(repo = realRepo, demoRepo = demoRepo)
            writeLibraryDraftsJson(false, LibraryDraftCodec.encode(draftSnapshot))
        }

        val engine = TimerEngine(context = null, coroutineDispatcher = UnconfinedTestDispatcher(testScheduler))
        try {
            val vm = AppViewModel(dataManager, timerEngine = engine)
            advanceUntilIdle()

            // Real migrated + flag set; Demo and Cloud flags remain false until Demo switch / post-download sync
            assertTrue(dataManager.hasMigratedWaveDefaultV2(demoMode = false))
            assertFalse(dataManager.hasMigratedWaveDefaultV2(demoMode = true))
            assertFalse(dataManager.hasMigratedWaveDefaultV2Cloud())

            val realBlockAfter = realDb.routineDao().getAllWithBlocksOnce().first { it.routine.id == realRoutineId }.blocks.single()
            assertEquals(DailyRoutineTimerSpec(expected9), DailyRoutineCodec.decodeTimerHeader(realBlockAfter.notes))
            assertEquals(expected9, vm.libraryDrafts.value.routineDraft?.items?.single()?.waveTimerSeconds)
            assertEquals(expected9, vm.libraryDrafts.value.routineDraft?.originalItems?.single()?.waveTimerSeconds)

            val demoBlockBeforeSwitch = demoDb.routineDao().getAllWithBlocksOnce().first { it.routine.id == demoRoutineId }.blocks.single()
            assertEquals(DailyRoutineTimerSpec(legacy9), DailyRoutineCodec.decodeTimerHeader(demoBlockBeforeSwitch.notes))

            // Switching to Demo triggers one-time Demo migration
            vm.setDemoMode(true)
            advanceUntilIdle()
            assertTrue(dataManager.hasMigratedWaveDefaultV2(demoMode = true))
            val demoBlockAfterSwitch = demoDb.routineDao().getAllWithBlocksOnce().first { it.routine.id == demoRoutineId }.blocks.single()
            assertEquals(DailyRoutineTimerSpec(expected9), DailyRoutineCodec.decodeTimerHeader(demoBlockAfterSwitch.notes))

            // Simulate user intentionally editing S8 back to 3:30 (210s) after migration flag is set
            realDb.routineDao().insertBlock(realBlockAfter.copy(notes = legacyNotes))

            // New ViewModel launch against same prefs & DB must preserve intentional S8=3:30 edit
            val relaunchedData = DataModeManager(context = null, sharedPreferences = prefs).apply {
                setRepositoryForTesting(repo = realRepo, demoRepo = demoRepo)
            }
            AppViewModel(relaunchedData, timerEngine = engine)
            advanceUntilIdle()

            val preservedBlock = realDb.routineDao().getAllWithBlocksOnce().first { it.routine.id == realRoutineId }.blocks.single()
            assertEquals(DailyRoutineTimerSpec(legacy9), DailyRoutineCodec.decodeTimerHeader(preservedBlock.notes))
        } finally {
            engine.release()
        }
    }
}
