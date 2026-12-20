package com.fractanomics.crosstraining.data

import androidx.room.InvalidationTracker
import com.fractanomics.crosstraining.data.dao.BlockDao
import com.fractanomics.crosstraining.data.dao.CycleDao
import com.fractanomics.crosstraining.data.dao.CycleGoalDao
import com.fractanomics.crosstraining.data.dao.DailyLogDao
import com.fractanomics.crosstraining.data.dao.ExerciseDao
import com.fractanomics.crosstraining.data.dao.RepMaxDao
import com.fractanomics.crosstraining.data.dao.RoutineDao
import com.fractanomics.crosstraining.data.dao.SessionDao
import com.fractanomics.crosstraining.data.dao.WeightDao
import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.BlockSet
import com.fractanomics.crosstraining.data.model.BlockWithSets
import com.fractanomics.crosstraining.data.model.Cycle
import com.fractanomics.crosstraining.data.model.CycleGoal
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.data.model.RepMax
import com.fractanomics.crosstraining.data.model.Routine
import com.fractanomics.crosstraining.data.model.RoutineBlock
import com.fractanomics.crosstraining.data.model.RoutineWithBlocks
import com.fractanomics.crosstraining.data.model.Session
import com.fractanomics.crosstraining.data.model.SessionBlock
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import com.fractanomics.crosstraining.util.AvailableBlock
import com.fractanomics.crosstraining.util.AvailableBlockExercise
import com.fractanomics.crosstraining.util.DailyRoutine
import com.fractanomics.crosstraining.util.DailyRoutineCodec
import com.fractanomics.crosstraining.util.DailyRoutineItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CrossScreenCascadeAndRestoreRepositoryTest {

    private fun passThroughRunner(): TransactionRunner = object : TransactionRunner {
        override suspend fun <R> runInTransaction(block: suspend () -> R): R = block()
    }

    @Test
    fun `computeExerciseDeleteImpact counts RepMaxes, CycleGoals, and both complex CSV and DailyRoutine exercise refs`() = runTest {
        val db = FakeSampleAppDatabase()
        val repo = Repository(db, FakeTransactionRunner(db))

        val snatch = repo.getOrCreateExercise("Snatch")
        val row = repo.getOrCreateExercise("Row", ExerciseCategory.MACHINE, MetricType.DISTANCE)
        val unused = repo.getOrCreateExercise("Turkish Get Up")

        val cycleId = repo.saveCycle(Cycle(name = "Peak", startDate = LocalDate.of(2026, 11, 1), isActive = true))
        repo.saveCycleGoal(
            CycleGoal(cycleId = cycleId, exerciseId = snatch.id, goalMetric = MetricType.WEIGHT, targetReps = 1, startWeight = 80.0, targetWeight = 95.0)
        )
        repo.recordRepMax(snatch.id, reps = 1, weight = 88.0, date = LocalDate.of(2026, 11, 10), cycleId = cycleId)

        val complexId = repo.saveAvailableBlock(
            AvailableBlock(
                id = 0L,
                title = "Snatch Complex",
                instructions = "1+1",
                exercises = listOf(AvailableBlockExercise(snatch.id, snatch.name, true)),
                trackedPrs = emptyList()
            )
        )
        repo.saveDailyRoutine(
            DailyRoutine(
                id = 0L,
                title = "Engine Day",
                notes = "",
                items = listOf(
                    DailyRoutineItem.BlockRef(blockId = complexId, blockTitle = "Snatch Complex"),
                    DailyRoutineItem.StandaloneExercise(exerciseId = row.id, exerciseName = row.name, note = "500m")
                )
            )
        )

        val repMaxes = db.repMaxDao().getAllOnce()
        val goals = db.cycleGoalDao().snapshot()
        val routines = repo.getAllRoutinesWithBlocksOnce()

        val snatchImpact = computeExerciseDeleteImpact(snatch.id, repMaxes, goals, routines)
        assertTrue(snatchImpact.hasImpact)
        assertEquals(1, snatchImpact.repMaxCount)
        assertEquals(1, snatchImpact.cycleGoalCount)
        assertEquals(1, snatchImpact.routineUsageCount)

        val rowImpact = computeExerciseDeleteImpact(row.id, repMaxes, goals, routines)
        assertTrue(rowImpact.hasImpact)
        assertEquals(0, rowImpact.repMaxCount)
        assertEquals(1, rowImpact.routineUsageCount)

        val unusedImpact = computeExerciseDeleteImpact(unused.id, repMaxes, goals, routines)
        assertFalse(unusedImpact.hasImpact)
    }

    @Test
    fun `computeExerciseDeleteImpact treats session history and routine mainExerciseId SET_NULL links as impact`() {
        val historyOnlyExerciseId = 41L
        val csvOnlyExerciseId = 42L
        val routineMainExerciseId = 43L
        val unusedExerciseId = 44L
        val sessions = listOf(
            SessionWithBlocks(
                Session(id = 1L, cycleId = 10L, date = LocalDate.of(2026, 11, 1)),
                listOf(
                    BlockWithSets(
                        SessionBlock(id = 11L, sessionId = 1L, position = 0, mainExerciseId = historyOnlyExerciseId),
                        emptyList()
                    )
                )
            ),
            SessionWithBlocks(
                Session(id = 2L, cycleId = 10L, date = LocalDate.of(2026, 11, 2)),
                listOf(
                    BlockWithSets(
                        SessionBlock(id = 21L, sessionId = 2L, position = 0, mainExerciseId = historyOnlyExerciseId),
                        emptyList()
                    ),
                    BlockWithSets(
                        SessionBlock(id = 22L, sessionId = 2L, position = 1, exerciseIdsCsv = "$csvOnlyExerciseId"),
                        emptyList()
                    )
                )
            )
        )
        val routines = listOf(
            RoutineWithBlocks(Routine(id = 5L, name = "Legacy Template", mainExerciseId = routineMainExerciseId), emptyList())
        )

        val historyImpact = computeExerciseDeleteImpact(
            exerciseId = historyOnlyExerciseId,
            repMaxes = emptyList(),
            cycleGoals = emptyList(),
            routinesWithBlocks = routines,
            sessions = sessions
        )
        assertTrue(historyImpact.hasImpact)
        assertEquals(2, historyImpact.sessionUsageCount)
        assertEquals(0, historyImpact.routineUsageCount)

        val csvImpact = computeExerciseDeleteImpact(
            exerciseId = csvOnlyExerciseId,
            repMaxes = emptyList(),
            cycleGoals = emptyList(),
            routinesWithBlocks = routines,
            sessions = sessions
        )
        assertTrue(csvImpact.hasImpact)
        assertEquals(1, csvImpact.sessionUsageCount)

        val routineMainImpact = computeExerciseDeleteImpact(
            exerciseId = routineMainExerciseId,
            repMaxes = emptyList(),
            cycleGoals = emptyList(),
            routinesWithBlocks = routines,
            sessions = sessions
        )
        assertTrue(routineMainImpact.hasImpact)
        assertEquals(1, routineMainImpact.routineUsageCount)
        assertEquals(0, routineMainImpact.sessionUsageCount)

        val unusedImpact = computeExerciseDeleteImpact(
            exerciseId = unusedExerciseId,
            repMaxes = emptyList(),
            cycleGoals = emptyList(),
            routinesWithBlocks = routines,
            sessions = sessions
        )
        assertFalse(unusedImpact.hasImpact)
    }

    @Test
    fun `computeCycleDeleteImpact counts only sessions and goals belonging to target cycle`() {
        val sessions = listOf(
            SessionWithBlocks(Session(id = 1L, cycleId = 10L, date = LocalDate.of(2026, 11, 1)), emptyList()),
            SessionWithBlocks(Session(id = 2L, cycleId = 10L, date = LocalDate.of(2026, 11, 2)), emptyList()),
            SessionWithBlocks(Session(id = 3L, cycleId = 20L, date = LocalDate.of(2026, 11, 3)), emptyList())
        )
        val goals = listOf(
            CycleGoal(id = 1L, cycleId = 10L, exerciseId = 1L, goalMetric = MetricType.WEIGHT, targetReps = 1, startWeight = 90.0, targetWeight = 100.0),
            CycleGoal(id = 2L, cycleId = 20L, exerciseId = 2L, goalMetric = MetricType.WEIGHT, targetReps = 1, startWeight = 120.0, targetWeight = 140.0)
        )

        val impact = computeCycleDeleteImpact(10L, sessions, goals)
        assertEquals(2, impact.sessionCount)
        assertEquals(1, impact.goalCount)
    }

    @Test
    fun `restoreExercisePreservingId restores unreferenced exercise with original PK and avoids name dupes`() = runTest {
        val db = FakeSampleAppDatabase()
        val repo = Repository(db, FakeTransactionRunner(db))

        val original = repo.getOrCreateExercise("Box Step Up")
        repo.deleteExercise(original)
        assertNull(db.exerciseDao().byId(original.id))

        val restoredId = repo.restoreExercisePreservingId(original)
        assertEquals(original.id, restoredId)
        assertEquals("Box Step Up", db.exerciseDao().byId(original.id)?.name)

        // Calling restore again is idempotent
        assertEquals(original.id, repo.restoreExercisePreservingId(original))
    }

    @Test
    fun `deleteSessionCapturingBackup and restoreDeletedSession preserve IDs, sets, and RepMax links on Room-faithful DB`() = runTest {
        val db = RoomFidelityFakeDatabase()
        val repo = Repository(db, passThroughRunner())

        val cycleId = repo.saveCycle(Cycle(name = "Strength", startDate = LocalDate.of(2026, 11, 1), isActive = true))
        val clean = repo.getOrCreateExercise("Power Clean")
        val date = LocalDate.of(2026, 11, 20)

        val sessionId = repo.saveSession(
            session = Session(cycleId = cycleId, date = date, title = "Heavy Clean"),
            blocks = listOf(
                BlockInsert(
                    block = SessionBlock(sessionId = 0L, position = 0, name = clean.name, kind = BlockKind.STRENGTH, mainExerciseId = clean.id),
                    sets = listOf(BlockSet(blockId = 0L, position = 0, reps = 1, weight = 105.0)),
                    newRepMaxes = listOf(RepMax(exerciseId = clean.id, reps = 1, weight = 105.0, date = date))
                )
            )
        )
        val originalBlockId = repo.sessionById(sessionId)!!.blocks.single().block.id

        val backup = repo.deleteSessionCapturingBackup(sessionId)
        assertNotNull(backup)
        assertNull(repo.sessionById(sessionId))
        // SQLite FK ON DELETE SET NULL detached RepMax attribution
        val detachedRm = db.repMaxDao().getAllOnce().single()
        assertNull(detachedRm.sessionId)
        assertNull(detachedRm.blockId)

        val restoredSessionId = repo.restoreDeletedSession(backup!!)
        assertEquals(sessionId, restoredSessionId)
        val restoredSwb = repo.sessionById(sessionId)
        assertNotNull(restoredSwb)
        assertEquals(1, restoredSwb!!.blocks.size)
        assertEquals(originalBlockId, restoredSwb.blocks[0].block.id)
        assertEquals(105.0, restoredSwb.blocks[0].sets.single().weight)

        val reattachedRm = db.repMaxDao().getAllOnce().single()
        assertEquals(sessionId, reattachedRm.sessionId)
        assertEquals(originalBlockId, reattachedRm.blockId)
    }

    @Test
    fun `deleteRoutineCapturingBackup and restoreRoutineBackup preserve routineId and re-link orphaned SessionBlocks`() = runTest {
        val db = RoomFidelityFakeDatabase()
        val repo = Repository(db, passThroughRunner())

        val cycleId = repo.saveCycle(Cycle(name = "Technique Cycle", startDate = LocalDate.of(2026, 11, 1), isActive = true))
        val snatch = repo.getOrCreateExercise("Snatch")
        val routineId = repo.saveAvailableBlock(
            AvailableBlock(
                id = 0L,
                title = "Snatch Primer",
                instructions = "EMOM x 5",
                exercises = listOf(AvailableBlockExercise(snatch.id, snatch.name, true)),
                trackedPrs = emptyList()
            )
        )
        val routine = repo.getAllRoutinesWithBlocksOnce().single { it.routine.id == routineId }.routine
        val sessionId = repo.saveSession(
            session = Session(cycleId = cycleId, date = LocalDate.of(2026, 11, 22), title = "Technique"),
            blocks = listOf(
                BlockInsert(
                    block = SessionBlock(
                        sessionId = 0L,
                        position = 0,
                        name = "Snatch Primer",
                        kind = BlockKind.COMPLEX,
                        mainExerciseId = snatch.id,
                        routineId = routineId,
                        subBlock = "Snatch Primer"
                    ),
                    sets = listOf(BlockSet(blockId = 0L, position = 0, reps = 2, weight = 70.0))
                )
            )
        )

        val backup = repo.deleteRoutineCapturingBackup(routine)
        assertNull(db.routineDao().byId(routineId))
        assertNull(db.blockDao().getBlocksForSessionOnce(sessionId).single().routineId)

        val restoredRoutineId = repo.restoreRoutineBackup(backup)
        assertEquals(routineId, restoredRoutineId)
        assertNotNull(db.routineDao().byId(routineId))
        assertEquals(routineId, db.blockDao().getBlocksForSessionOnce(sessionId).single().routineId)
    }

    @Test
    fun `deleteRoutineCapturingBackup and restoreRoutineBackup preserve Session and SessionBlock dailyRoutineId`() = runTest {
        val db = RoomFidelityFakeDatabase()
        val repo = Repository(db, passThroughRunner())

        val cycleId = repo.saveCycle(Cycle(name = "Strength", startDate = LocalDate.of(2026, 12, 1), isActive = true))
        val backSquat = repo.getOrCreateExercise("Back Squat")
        val routineId = repo.saveDailyRoutine(
            DailyRoutine(
                id = 0L,
                title = "Lower Power",
                notes = "",
                items = listOf(DailyRoutineItem.StandaloneExercise(backSquat.id, backSquat.name))
            )
        )
        val routine = repo.getAllRoutinesWithBlocksOnce().single { it.routine.id == routineId }.routine

        val sessionId = repo.saveSession(
            session = Session(cycleId = cycleId, date = LocalDate.of(2026, 12, 2), title = "Custom Day", dailyRoutineId = routineId),
            blocks = listOf(
                BlockInsert(
                    block = SessionBlock(
                        sessionId = 0L,
                        position = 0,
                        name = backSquat.name,
                        kind = BlockKind.STRENGTH,
                        format = "STANDALONE_EXERCISE",
                        mainExerciseId = backSquat.id,
                        dailyRoutineId = routineId
                    ),
                    sets = listOf(BlockSet(blockId = 0L, position = 0, reps = 5, weight = 120.0))
                )
            )
        )

        val backup = repo.deleteRoutineCapturingBackup(routine)
        assertNull(db.sessionDao().getByIdOnce(sessionId)!!.session.dailyRoutineId)
        assertNull(db.blockDao().getBlocksForSessionOnce(sessionId).single().dailyRoutineId)

        // Restoring the routine re-links both Session.dailyRoutineId and SessionBlock.dailyRoutineId
        repo.restoreRoutineBackup(backup)
        assertEquals(routineId, db.sessionDao().getByIdOnce(sessionId)!!.session.dailyRoutineId)
        assertEquals(routineId, db.blockDao().getBlocksForSessionOnce(sessionId).single().dailyRoutineId)
    }

    @Test
    fun `restoreDeletedSession safely nulls dailyRoutineId if linked Daily Routine was deleted`() = runTest {
        val db = RoomFidelityFakeDatabase()
        val repo = Repository(db, passThroughRunner())

        val cycleId = repo.saveCycle(Cycle(name = "Base", startDate = LocalDate.of(2026, 12, 1), isActive = true))
        val squat = repo.getOrCreateExercise("Back Squat")
        val routineId = repo.saveDailyRoutine(
            DailyRoutine(0L, "Push/Pull", "", listOf(DailyRoutineItem.StandaloneExercise(squat.id, squat.name)))
        )
        val sessionId = repo.saveSession(
            session = Session(cycleId = cycleId, date = LocalDate.of(2026, 12, 4), title = "Push/Pull", dailyRoutineId = routineId),
            blocks = listOf(
                BlockInsert(
                    block = SessionBlock(sessionId = 0L, position = 0, name = squat.name, kind = BlockKind.STRENGTH, format = "STANDALONE_EXERCISE", mainExerciseId = squat.id, dailyRoutineId = routineId),
                    sets = listOf(BlockSet(blockId = 0L, position = 0, reps = 5, weight = 100.0))
                )
            )
        )

        val sessionBackup = repo.deleteSessionCapturingBackup(sessionId)!!
        val routine = repo.getAllRoutinesWithBlocksOnce().single { it.routine.id == routineId }.routine
        repo.deleteRoutine(routine)

        // Restoring session after its routine was deleted must null dailyRoutineId instead of throwing FK violation
        val restoredSessionId = repo.restoreDeletedSession(sessionBackup)
        val restored = repo.sessionById(restoredSessionId)!!
        assertNull(restored.session.dailyRoutineId)
        assertNull(restored.blocks.single().block.dailyRoutineId)
    }

    @Test
    fun `saveSession and updateSession safely null deleted routineId and dailyRoutineId FKs`() = runTest {
        val db = RoomFidelityFakeDatabase()
        val repo = Repository(db, passThroughRunner())

        val cycleId = repo.saveCycle(Cycle(name = "Base", startDate = LocalDate.of(2026, 12, 1), isActive = true))
        val squat = repo.getOrCreateExercise("Back Squat")
        val complexId = repo.saveAvailableBlock(
            AvailableBlock(0L, "Squat Wave", "", listOf(AvailableBlockExercise(squat.id, squat.name, true)), emptyList())
        )
        val routineId = repo.saveDailyRoutine(
            DailyRoutine(0L, "Lower Day", "", listOf(DailyRoutineItem.BlockRef(complexId, "Squat Wave")))
        )

        // Delete both complex and daily routine BEFORE saveSession executes (simulates deleted library routine while Log/Edit draft held stale IDs)
        val routinesById = repo.getAllRoutinesWithBlocksOnce().associate { it.routine.id to it.routine }
        repo.deleteRoutine(routinesById[routineId]!!)
        repo.deleteRoutine(routinesById[complexId]!!)

        val savedSessionId = repo.saveSession(
            session = Session(cycleId = cycleId, date = LocalDate.of(2026, 12, 6), title = "Lower Day", dailyRoutineId = routineId),
            blocks = listOf(
                BlockInsert(
                    block = SessionBlock(
                        sessionId = 0L,
                        position = 0,
                        name = squat.name,
                        kind = BlockKind.COMPLEX,
                        mainExerciseId = squat.id,
                        routineId = complexId,
                        subBlock = "Squat Wave",
                        dailyRoutineId = routineId
                    ),
                    sets = listOf(BlockSet(blockId = 0L, position = 0, reps = 5, weight = 100.0))
                )
            )
        )
        val saved = repo.sessionById(savedSessionId)!!
        assertNull(saved.session.dailyRoutineId)
        assertNull(saved.blocks.single().block.routineId)
        assertNull(saved.blocks.single().block.dailyRoutineId)

        // Also verify updateSession strips newly stale IDs without throwing FK violation
        val anotherRoutineId = repo.saveDailyRoutine(
            DailyRoutine(0L, "Upper Day", "", listOf(DailyRoutineItem.StandaloneExercise(squat.id, squat.name)))
        )
        val anotherRoutine = repo.getAllRoutinesWithBlocksOnce().single { it.routine.id == anotherRoutineId }.routine
        repo.deleteRoutine(anotherRoutine)

        repo.updateSession(
            session = saved.session.copy(dailyRoutineId = anotherRoutineId),
            blocks = listOf(
                BlockInsert(
                    block = saved.blocks.single().block.copy(routineId = complexId, dailyRoutineId = anotherRoutineId),
                    sets = saved.blocks.single().sets
                )
            )
        )
        val updated = repo.sessionById(savedSessionId)!!
        assertNull(updated.session.dailyRoutineId)
        assertNull(updated.blocks.single().block.routineId)
        assertNull(updated.blocks.single().block.dailyRoutineId)
    }

    @Test
    fun `restoreDeletedSession cleanly handles auto-increment DAO fallback without PK collisions`() = runTest {
        val db = FakeSampleAppDatabase()
        val repo = Repository(db, FakeTransactionRunner(db))

        val cycleId = repo.saveCycle(Cycle(name = "Base", startDate = LocalDate.of(2026, 11, 1), isActive = true))
        val backSquat = repo.getOrCreateExercise("Back Squat")
        val date = LocalDate.of(2026, 11, 25)

        val sessionId = repo.saveSession(
            session = Session(cycleId = cycleId, date = date, title = "Squat Day"),
            blocks = listOf(
                BlockInsert(
                    block = SessionBlock(sessionId = 0L, position = 0, name = backSquat.name, kind = BlockKind.STRENGTH, mainExerciseId = backSquat.id),
                    sets = listOf(BlockSet(blockId = 0L, position = 0, reps = 5, weight = 140.0)),
                    newRepMaxes = listOf(RepMax(exerciseId = backSquat.id, reps = 5, weight = 140.0, date = date))
                )
            )
        )

        val backup = repo.deleteSessionCapturingBackup(sessionId)!!
        val restoredId = repo.restoreDeletedSession(backup)
        val restored = repo.sessionById(restoredId)
        assertNotNull(restored)
        assertEquals("Squat Day", restored!!.session.title)
        assertEquals(140.0, restored.blocks.single().sets.single().weight)
        assertEquals(restoredId, db.repMaxDao().getAllOnce().single().sessionId)
    }

    /**
     * In-memory [AppDatabase] delegating non-cascade DAOs to [FakeSampleAppDatabase] while simulating
     * real Room `@Insert(onConflict = REPLACE)` explicit-ID preservation and `ON DELETE SET NULL` FKs.
     */
    private class RoomFidelityFakeDatabase : AppDatabase() {
        private val base = FakeSampleAppDatabase()

        private val routinesStorage = mutableListOf<Routine>()
        private val routineBlocksStorage = mutableListOf<RoutineBlock>()
        private val sessionsStorage = mutableListOf<Session>()
        private val blocksStorage = mutableListOf<SessionBlock>()
        private val setsStorage = mutableListOf<BlockSet>()
        private val repMaxesStorage = mutableListOf<RepMax>()

        private val routineDaoImpl = object : RoutineDao {
            override suspend fun insert(routine: Routine): Long {
                val id = if (routine.id > 0L) routine.id else (routinesStorage.maxOfOrNull { it.id } ?: 0L) + 1L
                routinesStorage.removeAll { it.id == id }
                routinesStorage.add(routine.copy(id = id))
                return id
            }
            override suspend fun insertAll(routines: List<Routine>) { routines.forEach { insert(it) } }
            override suspend fun insertBlock(block: RoutineBlock): Long {
                val id = if (block.id > 0L) block.id else (routineBlocksStorage.maxOfOrNull { it.id } ?: 0L) + 1L
                routineBlocksStorage.removeAll { it.id == id }
                routineBlocksStorage.add(block.copy(id = id))
                return id
            }
            override suspend fun insertBlocks(blocks: List<RoutineBlock>) { blocks.forEach { insertBlock(it) } }
            override suspend fun deleteBlocksForRoutine(routineId: Long) {
                routineBlocksStorage.removeAll { it.routineId == routineId }
            }
            override suspend fun getAllOnce(): List<Routine> = ArrayList(routinesStorage)
            override suspend fun getAllWithBlocksOnce(): List<RoutineWithBlocks> =
                routinesStorage.map { r -> RoutineWithBlocks(r, routineBlocksStorage.filter { it.routineId == r.id }) }
            override suspend fun deleteAll() { routinesStorage.clear(); routineBlocksStorage.clear() }
            override suspend fun update(routine: Routine) { insert(routine) }
            override suspend fun delete(routine: Routine) {
                routinesStorage.removeAll { it.id == routine.id }
                routineBlocksStorage.removeAll { it.routineId == routine.id }
                for (i in sessionsStorage.indices) {
                    if (sessionsStorage[i].dailyRoutineId == routine.id) {
                        sessionsStorage[i] = sessionsStorage[i].copy(dailyRoutineId = null)
                    }
                }
                for (i in blocksStorage.indices) {
                    val blk = blocksStorage[i]
                    if (blk.routineId == routine.id || blk.dailyRoutineId == routine.id) {
                        blocksStorage[i] = blk.copy(
                            routineId = if (blk.routineId == routine.id) null else blk.routineId,
                            dailyRoutineId = if (blk.dailyRoutineId == routine.id) null else blk.dailyRoutineId
                        )
                    }
                }
            }
            override fun observeAll(): Flow<List<Routine>> = flowOf(routinesStorage)
            override fun observeWithBlocks(): Flow<List<RoutineWithBlocks>> = flowOf(emptyList())
            override suspend fun byId(id: Long): Routine? = routinesStorage.find { it.id == id }
            override suspend fun byName(name: String): Routine? =
                routinesStorage.find { it.name.trim().equals(name.trim(), ignoreCase = true) }
        }

        private val sessionDaoImpl = object : SessionDao {
            override suspend fun insertSession(session: Session): Long {
                require(session.dailyRoutineId == null || routinesStorage.any { it.id == session.dailyRoutineId }) {
                    "FOREIGN KEY constraint failed on sessions.dailyRoutineId=${session.dailyRoutineId}"
                }
                val id = if (session.id > 0L) session.id else (sessionsStorage.maxOfOrNull { it.id } ?: 0L) + 1L
                sessionsStorage.removeAll { it.id == id }
                sessionsStorage.add(session.copy(id = id))
                return id
            }
            override suspend fun insertSessions(sessions: List<Session>) { sessions.forEach { insertSession(it) } }
            override suspend fun updateSession(session: Session) { insertSession(session) }
            override suspend fun deleteSession(session: Session) {
                val blockIds = blocksStorage.filter { it.sessionId == session.id }.map { it.id }.toSet()
                blocksStorage.removeAll { it.sessionId == session.id }
                setsStorage.removeAll { it.blockId in blockIds }
                sessionsStorage.removeAll { it.id == session.id }
                for (i in repMaxesStorage.indices) {
                    val rm = repMaxesStorage[i]
                    if (rm.sessionId == session.id || (rm.blockId != null && rm.blockId in blockIds)) {
                        repMaxesStorage[i] = rm.copy(
                            sessionId = if (rm.sessionId == session.id) null else rm.sessionId,
                            blockId = if (rm.blockId in blockIds) null else rm.blockId
                        )
                    }
                }
            }
            override fun observeByCycle(cycleId: Long): Flow<List<SessionWithBlocks>> = flowOf(emptyList())
            override fun observeAll(): Flow<List<SessionWithBlocks>> = flowOf(emptyList())
            override suspend fun getByIdOnce(id: Long): SessionWithBlocks? {
                val s = sessionsStorage.find { it.id == id } ?: return null
                val bs = blocksStorage.filter { it.sessionId == id }.sortedBy { it.position }.map { b ->
                    BlockWithSets(b, setsStorage.filter { it.blockId == b.id }.sortedBy { it.position })
                }
                return SessionWithBlocks(s, bs)
            }
            override suspend fun getAllSessionsOnce(): List<Session> = ArrayList(sessionsStorage)
            override suspend fun deleteAllSessions() { sessionsStorage.clear() }
        }

        private val blockDaoImpl = object : BlockDao {
            override suspend fun insertBlock(block: SessionBlock): Long {
                require(block.routineId == null || routinesStorage.any { it.id == block.routineId }) {
                    "FOREIGN KEY constraint failed on session_blocks.routineId=${block.routineId}"
                }
                require(block.dailyRoutineId == null || routinesStorage.any { it.id == block.dailyRoutineId }) {
                    "FOREIGN KEY constraint failed on session_blocks.dailyRoutineId=${block.dailyRoutineId}"
                }
                val id = if (block.id > 0L) block.id else (blocksStorage.maxOfOrNull { it.id } ?: 0L) + 1L
                blocksStorage.removeAll { it.id == id }
                blocksStorage.add(block.copy(id = id))
                return id
            }
            override suspend fun updateBlock(block: SessionBlock) { insertBlock(block) }
            override suspend fun insertBlocks(blocks: List<SessionBlock>) { blocks.forEach { insertBlock(it) } }
            override suspend fun insertSets(sets: List<BlockSet>) { sets.forEach { insertSet(it) } }
            override suspend fun insertSet(set: BlockSet): Long {
                val id = if (set.id > 0L) set.id else (setsStorage.maxOfOrNull { it.id } ?: 0L) + 1L
                setsStorage.removeAll { it.id == id }
                setsStorage.add(set.copy(id = id))
                return id
            }
            override suspend fun getBlocksForSessionOnce(sessionId: Long): List<SessionBlock> =
                blocksStorage.filter { it.sessionId == sessionId }.sortedBy { it.position }
            override suspend fun getSetsForBlockOnce(blockId: Long): List<BlockSet> =
                setsStorage.filter { it.blockId == blockId }.sortedBy { it.position }
            override suspend fun getAllBlocksOnce(): List<SessionBlock> = ArrayList(blocksStorage)
            override suspend fun getAllSetsOnce(): List<BlockSet> = ArrayList(setsStorage)
            override suspend fun deleteAllBlocks() { blocksStorage.clear() }
            override suspend fun deleteBlocksForSession(sessionId: Long) {
                val ids = blocksStorage.filter { it.sessionId == sessionId }.map { it.id }.toSet()
                blocksStorage.removeAll { it.sessionId == sessionId }
                setsStorage.removeAll { it.blockId in ids }
            }
            override suspend fun deleteAllSets() { setsStorage.clear() }
        }

        private val repMaxDaoImpl = object : RepMaxDao {
            override suspend fun insert(repMax: RepMax): Long {
                val id = if (repMax.id > 0L) repMax.id else (repMaxesStorage.maxOfOrNull { it.id } ?: 0L) + 1L
                repMaxesStorage.removeAll { it.id == id }
                repMaxesStorage.add(repMax.copy(id = id))
                return id
            }
            override suspend fun update(repMax: RepMax) { insert(repMax) }
            override suspend fun insertAll(repMaxes: List<RepMax>) { repMaxes.forEach { insert(it) } }
            override suspend fun getAllOnce(): List<RepMax> = ArrayList(repMaxesStorage)
            override suspend fun deleteAll() { repMaxesStorage.clear() }
            override suspend fun delete(repMax: RepMax) { repMaxesStorage.removeAll { it.id == repMax.id } }
            override fun observeForExercise(exerciseId: Long): Flow<List<RepMax>> = flowOf(emptyList())
            override fun observeAll(): Flow<List<RepMax>> = flowOf(repMaxesStorage)
            override suspend fun bestWeight(exerciseId: Long, reps: Int): Double? =
                repMaxesStorage.filter { it.exerciseId == exerciseId && it.reps == reps }.maxOfOrNull { it.weight }
        }

        override fun cycleDao(): CycleDao = base.cycleDao()
        override fun exerciseDao(): ExerciseDao = base.exerciseDao()
        override fun cycleGoalDao(): CycleGoalDao = base.cycleGoalDao()
        override fun weightDao(): WeightDao = base.weightDao()
        override fun dailyLogDao(): DailyLogDao = base.dailyLogDao()
        override fun isometricLogDao(): com.fractanomics.crosstraining.data.dao.IsometricLogDao = base.isometricLogDao()
        override fun cycleScheduleDao(): com.fractanomics.crosstraining.data.dao.CycleScheduleDao = base.cycleScheduleDao()
        override fun routineDao(): RoutineDao = routineDaoImpl
        override fun sessionDao(): SessionDao = sessionDaoImpl
        override fun blockDao(): BlockDao = blockDaoImpl
        override fun repMaxDao(): RepMaxDao = repMaxDaoImpl

        override fun clearAllTables() {
            base.clearAllTables()
            routinesStorage.clear(); routineBlocksStorage.clear()
            sessionsStorage.clear(); blocksStorage.clear(); setsStorage.clear(); repMaxesStorage.clear()
        }

        override fun createInvalidationTracker(): InvalidationTracker =
            object : InvalidationTracker(this@RoomFidelityFakeDatabase, "sessions") {}

        override fun createOpenHelper(config: androidx.room.DatabaseConfiguration): androidx.sqlite.db.SupportSQLiteOpenHelper =
            throw UnsupportedOperationException("RoomFidelityFakeDatabase")
    }
}
