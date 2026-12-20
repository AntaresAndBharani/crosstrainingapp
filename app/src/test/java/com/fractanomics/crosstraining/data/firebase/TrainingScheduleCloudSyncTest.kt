package com.fractanomics.crosstraining.data.firebase

import com.fractanomics.crosstraining.data.FakeSampleAppDatabase
import com.fractanomics.crosstraining.data.FakeTransactionRunner
import com.fractanomics.crosstraining.data.Repository
import com.fractanomics.crosstraining.data.model.Cycle
import com.fractanomics.crosstraining.data.model.CycleScheduleEntry
import com.fractanomics.crosstraining.data.model.Routine
import com.fractanomics.crosstraining.util.DAILY_ROUTINE_FORMAT
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class TrainingScheduleCloudSyncTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: FakeSampleAppDatabase
    private lateinit var repo: Repository

    private val remoteCollectionsState = mutableMapOf<String, Boolean>()
    private val writtenCollections = mutableMapOf<String, Map<String, Any?>>()
    private val remoteDocs = mutableMapOf<String, List<Map<String, Any?>>>()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        db = FakeSampleAppDatabase()
        repo = Repository(db, FakeTransactionRunner(db))

        remoteCollectionsState.clear()
        writtenCollections.clear()
        remoteDocs.clear()

        UserCloudSyncManager.resetTestHandlers()
        UserCloudSyncManager.setAuthenticatedUser(
            AuthUser(uid = "test-uid-sched", email = "sched@example.com", isAnonymous = false)
        )
        UserCloudSyncManager.authUidProviderForTesting = { "test-uid-sched" }
        UserCloudSyncManager.remoteCollectionInspectorForTesting = { col ->
            remoteCollectionsState[col] == true
        }
        UserCloudSyncManager.documentWriterForTesting = { col, data ->
            writtenCollections[col] = data
        }
        UserCloudSyncManager.documentReaderForTesting = { _, col ->
            @Suppress("UNCHECKED_CAST")
            remoteDocs[col] as? List<Map<String, Any>>
        }
    }

    @After
    fun tearDown() {
        UserCloudSyncManager.resetTestHandlers()
        UserCloudSyncManager.setAuthenticatedUser(null)
        Dispatchers.resetMain()
    }

    @Test
    fun uploadUserData_serializesTrainingSchedulesWithCycleAndRoutineNamesAndPurgesOldTombstones() = runTest {
        val cycleId = repo.saveCycle(Cycle(name = "Strength Block", startDate = LocalDate.of(2026, 12, 1), isActive = true))
        val routineId = db.routineDao().insert(
            Routine(name = "Upper Push", defaultFormat = DAILY_ROUTINE_FORMAT)
        )
        val now = System.currentTimeMillis()
        val oldDeleted = now - 100L * 24 * 60 * 60 * 1000L

        repo.upsertCycleScheduleEntries(
            listOf(
                CycleScheduleEntry(
                    id = "sched-active",
                    cycleId = cycleId,
                    dayOfWeek = 1,
                    position = 0,
                    routineId = routineId,
                    updatedAtMillis = now
                ),
                CycleScheduleEntry(
                    id = "sched-expired-tombstone",
                    cycleId = cycleId,
                    dayOfWeek = 2,
                    position = 0,
                    routineId = routineId,
                    updatedAtMillis = oldDeleted,
                    deletedAtMillis = oldDeleted
                )
            )
        )

        val result = UserCloudSyncManager.uploadUserData(repo)
        assertTrue("Upload should succeed: ${result.exceptionOrNull()}", result.isSuccess)

        val payload = writtenCollections["training_schedules"]
        assertNotNull("training_schedules must be uploaded", payload)
        @Suppress("UNCHECKED_CAST")
        val list = payload!!["list"] as List<Map<String, Any?>>
        assertEquals(1, list.size)
        assertEquals("sched-active", list[0]["id"])
        assertEquals("Strength Block", list[0]["cycleName"])
        assertEquals("Upper Push", list[0]["routineName"])
        assertEquals(1, list[0]["dayOfWeek"])
        assertEquals(0, list[0]["position"])
    }

    @Test
    fun uploadUserData_respectsEmptyOverwriteGuard() = runTest {
        remoteCollectionsState["training_schedules"] = true

        val result = UserCloudSyncManager.uploadUserData(repo)
        assertTrue("Upload should succeed without overwriting remote: ${result.exceptionOrNull()}", result.isSuccess)
        assertTrue("Local empty training_schedules must not overwrite non-empty remote", writtenCollections["training_schedules"] == null)
    }

    @Test
    fun downloadUserData_resolvesCycleAndRoutineByNameAndAppliesLwwTombstoneMerge() = runTest {
        val cycleId = repo.saveCycle(Cycle(name = "Strength Block", startDate = LocalDate.of(2026, 12, 1), isActive = true))
        val routineId = db.routineDao().insert(
            Routine(name = "Upper Push", defaultFormat = DAILY_ROUTINE_FORMAT)
        )
        val baseTs = 1766130000000L
        repo.upsertCycleScheduleEntries(
            listOf(
                CycleScheduleEntry(
                    id = "keep-local",
                    cycleId = cycleId,
                    dayOfWeek = 1,
                    position = 0,
                    routineId = routineId,
                    updatedAtMillis = baseTs + 5_000L
                ),
                CycleScheduleEntry(
                    id = "delete-remote",
                    cycleId = cycleId,
                    dayOfWeek = 3,
                    position = 0,
                    routineId = routineId,
                    updatedAtMillis = baseTs
                )
            )
        )

        remoteDocs["training_schedules"] = listOf(
            // Older tombstone -> must NOT overwrite newer local entry
            mapOf(
                "id" to "keep-local",
                "cycleId" to 999L,
                "cycleName" to "Strength Block",
                "dayOfWeek" to 1,
                "position" to 0,
                "routineId" to 888L,
                "routineName" to "Upper Push",
                "updatedAtMillis" to baseTs + 1_000L,
                "deletedAtMillis" to (baseTs + 1_000L)
            ),
            // Newer tombstone -> must soft-delete locally
            mapOf(
                "id" to "delete-remote",
                "cycleId" to 999L,
                "cycleName" to "Strength Block",
                "dayOfWeek" to 3,
                "position" to 0,
                "routineId" to 888L,
                "routineName" to "Upper Push",
                "updatedAtMillis" to baseTs + 10_000L,
                "deletedAtMillis" to (baseTs + 10_000L)
            ),
            // New remote entry resolved by natural names
            mapOf(
                "id" to "new-remote",
                "cycleId" to 999L,
                "cycleName" to "Strength Block",
                "dayOfWeek" to 5,
                "position" to 0,
                "routineId" to 888L,
                "routineName" to "Upper Push",
                "updatedAtMillis" to baseTs + 20_000L,
                "deletedAtMillis" to null
            )
        )

        val result = UserCloudSyncManager.downloadUserData(repo)
        assertTrue("Download should succeed: ${result.exceptionOrNull()}", result.isSuccess)

        val active = repo.getAllActiveCycleScheduleEntriesOnce()
        assertEquals(setOf("keep-local", "new-remote"), active.map { it.id }.toSet())
        val added = active.first { it.id == "new-remote" }
        assertEquals(cycleId, added.cycleId)
        assertEquals(routineId, added.routineId)
        assertEquals(5, added.dayOfWeek)
    }

    @Test
    fun downloadUserData_skipsUnmatchedCyclesAndKeepsKnownRowsOnTheirLocalCycle() = runTest {
        val olderCycleId = repo.saveCycle(Cycle(name = "Strength Block", startDate = LocalDate.of(2025, 1, 6), isActive = false))
        val activeCycleId = repo.saveCycle(Cycle(name = "Strength Block", startDate = LocalDate.of(2026, 12, 1), isActive = true))
        val routineId = db.routineDao().insert(
            Routine(name = "Upper Push", defaultFormat = DAILY_ROUTINE_FORMAT)
        )
        val baseTs = 1766130000000L
        repo.upsertCycleScheduleEntries(
            listOf(
                CycleScheduleEntry(
                    id = "known-older-cycle",
                    cycleId = olderCycleId,
                    dayOfWeek = 2,
                    position = 0,
                    routineId = routineId,
                    updatedAtMillis = baseTs
                )
            )
        )

        remoteDocs["training_schedules"] = listOf(
            // Equal-timestamp round trip of a row belonging to the older same-named cycle:
            // must stay bound to its local cycle rather than rebinding by name.
            mapOf(
                "id" to "known-older-cycle",
                "cycleId" to olderCycleId,
                "cycleName" to "Strength Block",
                "dayOfWeek" to 2,
                "position" to 0,
                "routineId" to routineId,
                "routineName" to "Upper Push",
                "updatedAtMillis" to baseTs,
                "deletedAtMillis" to null
            ),
            // Row for a cycle that only exists on another device: must be skipped, never attached
            // to this device's active cycle (raw remote cycleId deliberately collides with a local id).
            mapOf(
                "id" to "foreign-cycle-row",
                "cycleId" to activeCycleId,
                "cycleName" to "Hypertrophy Phase",
                "dayOfWeek" to 3,
                "position" to 0,
                "routineId" to routineId,
                "routineName" to "Upper Push",
                "updatedAtMillis" to baseTs + 1_000L,
                "deletedAtMillis" to null
            )
        )

        val result = UserCloudSyncManager.downloadUserData(repo)
        assertTrue("Download should succeed: ${result.exceptionOrNull()}", result.isSuccess)

        val all = repo.getAllCycleScheduleEntriesIncludingTombstones()
        assertEquals(setOf("known-older-cycle"), all.map { it.id }.toSet())
        assertEquals(olderCycleId, all.single().cycleId)
    }

    @Test
    fun deleteRoutineCapturingBackup_andRestore_preservesScheduleEntries() = runTest {
        val cycleId = repo.saveCycle(Cycle(name = "Strength Block", startDate = LocalDate.of(2026, 12, 1), isActive = true))
        val routine = Routine(name = "Upper Push", defaultFormat = DAILY_ROUTINE_FORMAT)
        val routineId = db.routineDao().insert(routine)
        val savedRoutine = routine.copy(id = routineId)

        repo.replaceCycleSchedule(
            cycleId = cycleId,
            scheduleByDay = mapOf(1 to listOf(routineId), 4 to listOf(routineId)),
            nowMillis = 1000L
        )
        assertEquals(2, repo.getAllActiveCycleScheduleEntriesOnce().size)

        val backup = repo.deleteRoutineCapturingBackup(savedRoutine)
        assertEquals(2, backup.linkedScheduleEntries.size)
        assertTrue(repo.getAllActiveCycleScheduleEntriesOnce().isEmpty())
        val tombstoneTsById = repo.getAllCycleScheduleEntriesIncludingTombstones()
            .associate { it.id to maxOf(it.updatedAtMillis, it.deletedAtMillis ?: 0L) }

        val restoredId = repo.restoreRoutineBackup(backup)
        val restoredEntries = repo.getAllActiveCycleScheduleEntriesOnce()
        assertEquals(2, restoredEntries.size)
        assertTrue(restoredEntries.all { it.routineId == restoredId && it.deletedAtMillis == null })
        assertTrue(restoredEntries.all { it.updatedAtMillis > (tombstoneTsById[it.id] ?: 0L) })
        assertEquals(setOf(1, 4), restoredEntries.map { it.dayOfWeek }.toSet())
    }
}
