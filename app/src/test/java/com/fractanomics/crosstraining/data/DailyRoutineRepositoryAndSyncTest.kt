package com.fractanomics.crosstraining.data

import com.fractanomics.crosstraining.data.firebase.AuthUser
import com.fractanomics.crosstraining.data.firebase.UserCloudSyncManager
import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.BlockSet
import com.fractanomics.crosstraining.data.model.Cycle
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.data.model.RoutineBlock
import com.fractanomics.crosstraining.data.model.RoutineWithBlocks
import com.fractanomics.crosstraining.data.model.Session
import com.fractanomics.crosstraining.data.model.SessionBlock
import com.fractanomics.crosstraining.util.AvailableBlock
import com.fractanomics.crosstraining.util.AvailableBlockCodec
import com.fractanomics.crosstraining.util.AvailableBlockExercise
import com.fractanomics.crosstraining.util.DAILY_ROUTINE_FORMAT
import com.fractanomics.crosstraining.util.DailyRoutine
import com.fractanomics.crosstraining.util.DailyRoutineAlternative
import com.fractanomics.crosstraining.util.DailyRoutineCodec
import com.fractanomics.crosstraining.util.DailyRoutineItem
import com.fractanomics.crosstraining.util.ExerciseTargetMetric
import com.fractanomics.crosstraining.util.RoutineExerciseTargetSpec
import com.fractanomics.crosstraining.util.STANDALONE_EXERCISE_SESSION_FORMAT
import com.fractanomics.crosstraining.util.TargetMode
import com.fractanomics.crosstraining.util.TrackedPrSlot
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class DailyRoutineRepositoryAndSyncTest {

    private lateinit var fakeDb: FakeSampleAppDatabase
    private lateinit var repository: Repository

    @Before
    fun setup() {
        fakeDb = FakeSampleAppDatabase()
        repository = Repository(
            db = fakeDb,
            transactionRunner = FakeTransactionRunner(fakeDb)
        )
        UserCloudSyncManager.resetTestHandlers()
        UserCloudSyncManager.setAuthenticatedUser(
            AuthUser(uid = "dr-sync-user", email = "athlete@crosstraining.app", isAnonymous = false)
        )
        UserCloudSyncManager.authUidProviderForTesting = { "dr-sync-user" }
    }

    @After
    fun tearDown() {
        UserCloudSyncManager.resetTestHandlers()
        UserCloudSyncManager.setAuthenticatedUser(null)
    }

    @Test
    fun `AvailableBlock and DailyRoutine sharing the same title do not overwrite each other`() = runTest {
        val clean = repository.getOrCreateExercise("Clean")
        val squat = repository.getOrCreateExercise("Back Squat")

        val blockId = repository.saveAvailableBlock(
            AvailableBlock(
                id = 0L,
                title = "Monday Clean",
                instructions = "3x3 Clean",
                exercises = listOf(AvailableBlockExercise(clean.id, clean.name, true)),
                trackedPrs = emptyList()
            )
        )
        val routineId = repository.saveDailyRoutine(
            DailyRoutine(
                id = 0L,
                title = "Monday Clean",
                notes = "Main clean + squat",
                items = listOf(
                    DailyRoutineItem.BlockRef(blockId, "Monday Clean"),
                    DailyRoutineItem.StandaloneExercise(squat.id, squat.name, "4x8", emptyList(), squat)
                )
            )
        )

        val allRoutines = repository.getAllRoutinesWithBlocksOnce()
        assertEquals(2, allRoutines.size)
        val abRow = allRoutines.first { it.routine.id == blockId }
        val drRow = allRoutines.first { it.routine.id == routineId }
        assertTrue(!DailyRoutineCodec.isDailyRoutine(abRow))
        assertTrue(DailyRoutineCodec.isDailyRoutine(drRow))

        // Cleanup duplicate data preserves both namespaces
        repository.cleanupDuplicateData()
        assertEquals(2, repository.getAllRoutinesWithBlocksOnce().size)

        // Template update replaces only items while keeping title/notes
        repository.updateDailyRoutineItems(
            routineId = routineId,
            items = listOf(
                DailyRoutineItem.BlockRef(blockId, "Monday Clean")
            )
        )
        val updatedDr = repository.getAllRoutinesWithBlocksOnce().first { it.routine.id == routineId }
        assertEquals("Main clean + squat", updatedDr.routine.description)
        assertEquals(1, updatedDr.blocks.size)
    }

    @Test
    fun `downloadUserData pre-creates DR_EXERCISE movements and isolates DailyRoutine tombstones`() = runTest {
        val clean = repository.getOrCreateExercise("Clean")
        val blockId = repository.saveAvailableBlock(
            AvailableBlock(
                id = 0L,
                title = "Monday Session",
                instructions = "Complex",
                exercises = listOf(AvailableBlockExercise(clean.id, clean.name, true)),
                trackedPrs = emptyList()
            )
        )
        assertTrue(blockId > 0L)

        UserCloudSyncManager.documentReaderForTesting = { uid, col ->
            if (uid != "dr-sync-user") emptyList()
            else when (col) {
                "routines" -> listOf(
                    mapOf(
                        "routine" to mapOf(
                            "id" to 88L,
                            "name" to "Monday Session",
                            "description" to "Full day routine",
                            "defaultFormat" to DAILY_ROUTINE_FORMAT,
                            "updatedAtMillis" to 2000L
                        ),
                        "blocks" to listOf(
                            mapOf(
                                "name" to "Monday Session",
                                "kind" to "COMPLEX",
                                "format" to "DR_BLOCK",
                                "position" to 0,
                                "notes" to DailyRoutineCodec.encodeBlockItemHeader(999L, "Monday Session"),
                                "subBlock" to "Monday Session"
                            ),
                            mapOf(
                                "name" to "Bulgarian Split Squat",
                                "kind" to "STRENGTH",
                                "format" to "DR_EXERCISE",
                                "position" to 1,
                                "notes" to "${DailyRoutineCodec.encodeExerciseItemHeader(500L, "Bulgarian Split Squat")}\n[ab_prs=Bulgarian+Split+Squat:5]\n3x10 each leg"
                            )
                        )
                    )
                )
                else -> emptyList()
            }
        }

        val res = UserCloudSyncManager.downloadUserData(repository, importUnmarkedRemoteRecords = false)
        assertTrue(res.isSuccess)

        val splitSquat = repository.getAllExercisesOnce().firstOrNull { it.name == "Bulgarian Split Squat" }
        assertNotNull(splitSquat)

        val allRwbs = repository.getAllRoutinesWithBlocksOnce()
        val blocks = allRwbs.filterNot { DailyRoutineCodec.isDailyRoutine(it) }
            .map { AvailableBlockCodec.fromRoutineWithBlocks(it, repository.getAllExercisesOnce()) }
        val routines = allRwbs.filter { DailyRoutineCodec.isDailyRoutine(it) }
            .map { DailyRoutineCodec.fromRoutineWithBlocks(it, blocks, repository.getAllExercisesOnce()) }

        assertEquals(1, blocks.size)
        assertEquals(1, routines.size)
        assertEquals(2, routines[0].items.size)
        val firstBlock = routines[0].items[0] as DailyRoutineItem.BlockRef
        assertEquals(blockId, firstBlock.blockId)
        val secondEx = routines[0].items[1] as DailyRoutineItem.StandaloneExercise
        assertEquals(splitSquat!!.id, secondEx.exerciseId)
        assertEquals("3x10 each leg", secondEx.note)
        assertEquals(listOf(TrackedPrSlot(splitSquat.id, splitSquat.name, 5)), secondEx.defaultTrackedPrs)
    }

    @Test
    fun `upload and download propagate dailyRoutineId safely across same-named routines, legacy omits, and explicit unlinks`() = runTest {
        val cycleId = repository.saveCycle(Cycle(name = "Peak", startDate = LocalDate.of(2026, 12, 1), isActive = true))
        val squat = repository.getOrCreateExercise("Back Squat")
        // Same title "Lower Power" in BOTH ab: and dr: namespaces
        val abId = repository.saveAvailableBlock(
            AvailableBlock(0L, "Lower Power", "Complex", listOf(AvailableBlockExercise(squat.id, squat.name, true)), emptyList())
        )
        val drId = repository.saveDailyRoutine(
            DailyRoutine(0L, "Lower Power", "", listOf(DailyRoutineItem.BlockRef(abId, "Lower Power")))
        )
        val sessionId = repository.saveSession(
            session = Session(cycleId = cycleId, date = LocalDate.of(2026, 12, 5), title = "Custom Session Title", dailyRoutineId = drId),
            blocks = listOf(
                BlockInsert(
                    block = SessionBlock(
                        sessionId = 0L,
                        position = 0,
                        name = squat.name,
                        kind = BlockKind.COMPLEX,
                        mainExerciseId = squat.id,
                        routineId = abId,
                        subBlock = "Lower Power",
                        dailyRoutineId = drId
                    ),
                    sets = listOf(BlockSet(blockId = 0L, position = 0, reps = 5, weight = 120.0))
                )
            )
        )

        // 1. Verify upload emits dailyRoutineId + dailyRoutineName on both session and blocks
        val uploadedCollections = mutableMapOf<String, Map<String, Any?>>()
        UserCloudSyncManager.documentWriterForTesting = { col, data ->
            uploadedCollections[col] = data
        }
        assertTrue(UserCloudSyncManager.uploadUserData(repository).isSuccess)
        val uploadedSessionsDoc = uploadedCollections["sessions"]?.get("list") as List<*>
        val uploadedSession = uploadedSessionsDoc.first() as Map<*, *>
        val uploadedSessionMeta = uploadedSession["session"] as Map<*, *>
        assertEquals(drId, (uploadedSessionMeta["dailyRoutineId"] as Number).toLong())
        assertEquals("Lower Power", uploadedSessionMeta["dailyRoutineName"])
        val uploadedBlockMeta = ((uploadedSession["blocks"] as List<*>).first() as Map<*, *>)["block"] as Map<*, *>
        assertEquals(drId, (uploadedBlockMeta["dailyRoutineId"] as Number).toLong())
        assertEquals("Lower Power", uploadedBlockMeta["dailyRoutineName"])
        assertEquals(abId, (uploadedBlockMeta["routineId"] as Number).toLong())

        // 2. Download newer remote payload omitting dailyRoutineId (pre-v12 device) -> preserves local dailyRoutineId!
        UserCloudSyncManager.documentReaderForTesting = { uid, col ->
            if (uid != "dr-sync-user") emptyList()
            else when (col) {
                "sessions" -> listOf(
                    mapOf(
                        "session" to mapOf(
                            "cycleName" to "Peak",
                            "date" to LocalDate.of(2026, 12, 5).toString(),
                            "title" to "Custom Session Title",
                            "notes" to "Edited on pre-v12 phone",
                            "updatedAtMillis" to (System.currentTimeMillis() + 10_000L)
                        ),
                        "blocks" to listOf(
                            mapOf(
                                "name" to squat.name,
                                "kind" to "COMPLEX",
                                "format" to "",
                                "position" to 0,
                                "mainExerciseName" to squat.name,
                                "routineName" to "Lower Power",
                                "subBlock" to "Lower Power",
                                "sets" to listOf(mapOf("position" to 0, "reps" to 5, "weight" to 125.0))
                            )
                        )
                    )
                )
                else -> emptyList()
            }
        }
        assertTrue(UserCloudSyncManager.downloadUserData(repository, importUnmarkedRemoteRecords = true).isSuccess)
        val afterLegacyMerge = repository.sessionById(sessionId)!!
        assertEquals("Edited on pre-v12 phone", afterLegacyMerge.session.notes)
        assertEquals(drId, afterLegacyMerge.session.dailyRoutineId)
        assertEquals(drId, afterLegacyMerge.blocks.single().block.dailyRoutineId)
        assertEquals(abId, afterLegacyMerge.blocks.single().block.routineId)

        // 3. Download remote payload WITH explicit dailyRoutineId = null -> unlinks cleanly!
        UserCloudSyncManager.documentReaderForTesting = { uid, col ->
            if (uid != "dr-sync-user") emptyList()
            else when (col) {
                "sessions" -> listOf(
                    mapOf(
                        "session" to (mapOf<String, Any?>(
                            "cycleName" to "Peak",
                            "date" to LocalDate.of(2026, 12, 5).toString(),
                            "title" to "Custom Session Title",
                            "notes" to "Unlinked remotely",
                            "dailyRoutineId" to null,
                            "updatedAtMillis" to (System.currentTimeMillis() + 20_000L)
                        ) as Map<String, Any>),
                        "blocks" to listOf(
                            mapOf(
                                "name" to squat.name,
                                "kind" to "COMPLEX",
                                "format" to "",
                                "position" to 0,
                                "mainExerciseName" to squat.name,
                                "routineName" to "Lower Power",
                                "subBlock" to "Lower Power",
                                "dailyRoutineId" to null,
                                "sets" to listOf(mapOf("position" to 0, "reps" to 5, "weight" to 125.0))
                            )
                        )
                    )
                )
                else -> emptyList()
            }
        }
        assertTrue(UserCloudSyncManager.downloadUserData(repository, importUnmarkedRemoteRecords = true).isSuccess)
        val afterUnlink = repository.sessionById(sessionId)!!
        assertNull(afterUnlink.session.dailyRoutineId)
        assertNull(afterUnlink.blocks.single().block.dailyRoutineId)
    }

    @Test
    fun `computeExerciseDeleteImpact appendAlternativesToDailyRoutine provisionExercises and BackupCsv preserve alternatives`() = runTest {
        val backSquat = repository.getOrCreateExercise("Back Squat")
        val frontSquat = repository.getOrCreateExercise("Front Squat")
        val legPress = repository.getOrCreateExercise("Leg Press")
        val altComplexBlockId = repository.saveAvailableBlock(
            AvailableBlock(
                id = 0L,
                title = "Pause Squat Wave",
                instructions = "3x3",
                exercises = listOf(AvailableBlockExercise(frontSquat.id, frontSquat.name, true)),
                trackedPrs = emptyList()
            )
        )

        val routineId = repository.saveDailyRoutine(
            DailyRoutine(
                id = 0L,
                title = "Lower Day",
                notes = "",
                items = listOf(
                    DailyRoutineItem.StandaloneExercise(
                        exerciseId = backSquat.id,
                        exerciseName = backSquat.name,
                        resolvedExercise = backSquat,
                        alternatives = listOf(
                            DailyRoutineAlternative.StandaloneExercise(
                                exerciseId = frontSquat.id,
                                exerciseName = frontSquat.name,
                                note = "Tempo 31X0",
                                defaultTrackedPrs = listOf(TrackedPrSlot(frontSquat.id, frontSquat.name, 3)),
                                resolvedExercise = frontSquat,
                                targetSetsCount = 4,
                                targetSpec = RoutineExerciseTargetSpec(ExerciseTargetMetric.REPS, TargetMode.FIXED, 5, listOf(5, 5, 5, 5))
                            )
                        )
                    )
                )
            )
        )

        // 1. Delete impact catches Front Squat even when only referenced inside [dr_alts=...]
        val allRwbs = repository.getAllRoutinesWithBlocksOnce()
        val frontImpact = computeExerciseDeleteImpact(
            exerciseId = frontSquat.id,
            repMaxes = emptyList(),
            cycleGoals = emptyList(),
            routinesWithBlocks = allRwbs,
            sessions = emptyList(),
            exerciseName = frontSquat.name
        )
        assertEquals(2, frontImpact.routineUsageCount) // 1 complex + 1 daily routine alt
        val legPressUnused = computeExerciseDeleteImpact(
            exerciseId = legPress.id,
            repMaxes = emptyList(),
            cycleGoals = emptyList(),
            routinesWithBlocks = allRwbs,
            sessions = emptyList(),
            exerciseName = legPress.name
        )
        assertEquals(0, legPressUnused.routineUsageCount)

        // 2. appendAlternativesToDailyRoutine appends safely and deduplicates repeated calls
        val primaryItem = DailyRoutineItem.StandaloneExercise(backSquat.id, backSquat.name, resolvedExercise = backSquat)
        val expectedKey = DailyRoutineCodec.primaryIdentityKey(primaryItem)
        repository.appendAlternativesToDailyRoutine(
            routineId = routineId,
            additions = listOf(
                StagedRoutineAlternativeAddition(
                    slotIndex = 0,
                    expectedPrimaryKey = expectedKey,
                    alternative = DailyRoutineAlternative.StandaloneExercise(legPress.id, legPress.name, resolvedExercise = legPress)
                ),
                StagedRoutineAlternativeAddition(
                    slotIndex = 0,
                    expectedPrimaryKey = expectedKey,
                    alternative = DailyRoutineAlternative.BlockRef(altComplexBlockId, "Pause Squat Wave")
                ),
                StagedRoutineAlternativeAddition(
                    slotIndex = 0,
                    expectedPrimaryKey = expectedKey,
                    alternative = DailyRoutineAlternative.StandaloneExercise(frontSquat.id, frontSquat.name) // already exists -> deduped
                )
            )
        )

        val blocks = repository.getAllRoutinesWithBlocksOnce()
            .filterNot { DailyRoutineCodec.isDailyRoutine(it) }
            .map { AvailableBlockCodec.fromRoutineWithBlocks(it, repository.getAllExercisesOnce()) }
        val updatedRwb = repository.getAllRoutinesWithBlocksOnce().first { it.routine.id == routineId }
        val decodedUpdated = DailyRoutineCodec.fromRoutineWithBlocks(updatedRwb, blocks, repository.getAllExercisesOnce())
        assertEquals(3, decodedUpdated.items.single().alternatives.size)

        // 3. CSV backup v5 export -> decode -> rehydrate preserves [dr_alts=...] byte-for-byte
        val csv = BackupCsv.encode(
            BackupData(
                exercises = repository.getAllExercisesOnce(),
                routines = repository.getAllRoutinesWithBlocksOnce().map { it.routine },
                routineBlocks = repository.getAllRoutinesWithBlocksOnce().flatMap { it.blocks }
            )
        )
        val restored = BackupCsv.decode(csv)
        val restoredDrBlock = restored.routineBlocks.first { it.routineId == routineId }
        assertEquals(updatedRwb.blocks.single().notes, restoredDrBlock.notes)

        // 4. provisionExercisesFromRoutineNotes auto-creates missing exercises referenced in [dr_alts=...]
        val altWithNewEx = DailyRoutineCodec.encodeAlternativesHeader(
            listOf(
                DailyRoutineAlternative.StandaloneExercise(
                    exerciseId = 888L,
                    exerciseName = "Belt Squat",
                    defaultTrackedPrs = listOf(TrackedPrSlot(889L, "Belt Squat Hold", 1))
                )
            )
        )
        val remap = repository.provisionExercisesFromRoutineNotes("[dr_item=EXERCISE:id=${backSquat.id}:name=Back+Squat]\n$altWithNewEx")
        val beltSquat = repository.getAllExercisesOnce().firstOrNull { it.name == "Belt Squat" }
        assertNotNull(beltSquat)
        assertEquals(beltSquat!!.id, remap[888L])
        assertNotNull(repository.getAllExercisesOnce().firstOrNull { it.name == "Belt Squat Hold" })
    }
}
