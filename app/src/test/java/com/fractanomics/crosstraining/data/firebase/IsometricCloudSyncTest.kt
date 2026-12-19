package com.fractanomics.crosstraining.data.firebase

import com.fractanomics.crosstraining.data.FakeSampleAppDatabase
import com.fractanomics.crosstraining.data.FakeTransactionRunner
import com.fractanomics.crosstraining.data.Repository
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.IsometricLog
import com.fractanomics.crosstraining.data.model.IsometricLogSource
import com.fractanomics.crosstraining.data.model.MetricType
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

@OptIn(ExperimentalCoroutinesApi::class)
class IsometricCloudSyncTest {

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
            AuthUser(uid = "test-uid-iso", email = "iso@example.com", isAnonymous = false)
        )
        UserCloudSyncManager.authUidProviderForTesting = { "test-uid-iso" }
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
    fun uploadUserData_serializesIsometricLogsWithExerciseName() = runTest {
        val ex = repo.getOrCreateExercise("Spanish Squat Isometric Hold", ExerciseCategory.ISOMETRIC, MetricType.TIME)
        val ts = 1766130000000L
        repo.saveIsometricLog(
            IsometricLog(
                id = "iso-uuid-1",
                exerciseId = ex.id,
                completedAtMillis = ts,
                sourceType = IsometricLogSource.STANDALONE,
                updatedAtMillis = ts
            )
        )

        val result = UserCloudSyncManager.uploadUserData(repo)
        assertTrue("Upload should succeed: ${result.exceptionOrNull()}", result.isSuccess)

        val payload = writtenCollections["isometric_logs"]
        assertNotNull("isometric_logs must be uploaded", payload)
        @Suppress("UNCHECKED_CAST")
        val list = payload!!["list"] as List<Map<String, Any?>>
        assertEquals(1, list.size)
        assertEquals("iso-uuid-1", list[0]["id"])
        assertEquals("Spanish Squat Isometric Hold", list[0]["exerciseName"])
        assertEquals(ts, list[0]["completedAtMillis"])
        assertEquals("STANDALONE", list[0]["sourceType"])
    }

    @Test
    fun downloadUserData_resolvesExerciseIdByNameAndAppliesLwwTombstoneMerge() = runTest {
        val existingEx = repo.getOrCreateExercise("Wall Sit (Double or Single Leg)", ExerciseCategory.ISOMETRIC, MetricType.TIME)
        val baseTs = 1766130000000L
        repo.saveIsometricLog(
            IsometricLog(
                id = "keep-local",
                exerciseId = existingEx.id,
                completedAtMillis = baseTs,
                updatedAtMillis = baseTs + 5_000L
            )
        )
        repo.saveIsometricLog(
            IsometricLog(
                id = "tombstone-remote",
                exerciseId = existingEx.id,
                completedAtMillis = baseTs,
                updatedAtMillis = baseTs
            )
        )

        remoteDocs["isometric_logs"] = listOf(
            // Older than local -> must NOT overwrite
            mapOf(
                "id" to "keep-local",
                "exerciseId" to 999L,
                "exerciseName" to "Wall Sit (Double or Single Leg)",
                "completedAtMillis" to baseTs,
                "sourceType" to "STANDALONE",
                "updatedAtMillis" to baseTs + 1_000L,
                "deletedAtMillis" to (baseTs + 1_000L)
            ),
            // Newer tombstone -> must soft-delete locally
            mapOf(
                "id" to "tombstone-remote",
                "exerciseId" to 999L,
                "exerciseName" to "Wall Sit (Double or Single Leg)",
                "completedAtMillis" to baseTs,
                "sourceType" to "STANDALONE",
                "updatedAtMillis" to baseTs + 10_000L,
                "deletedAtMillis" to (baseTs + 10_000L)
            ),
            // Brand new remote exercise name -> auto-created as ISOMETRIC/TIME
            mapOf(
                "id" to "new-remote",
                "exerciseId" to 888L,
                "exerciseName" to "Banded External Rotation Isometric Hold",
                "completedAtMillis" to baseTs + 20_000L,
                "sourceType" to "ROUTINE",
                "routineId" to 3L,
                "updatedAtMillis" to baseTs + 20_000L,
                "deletedAtMillis" to null
            )
        )

        val result = UserCloudSyncManager.downloadUserData(repo)
        assertTrue("Download should succeed: ${result.exceptionOrNull()}", result.isSuccess)

        val active = repo.getActiveIsometricLogsOnce()
        assertEquals(setOf("keep-local", "new-remote"), active.map { it.id }.toSet())

        val newEntry = active.first { it.id == "new-remote" }
        val resolvedEx = repo.getAllExercisesOnce().first { it.id == newEntry.exerciseId }
        assertEquals("Banded External Rotation Isometric Hold", resolvedEx.name)
        assertEquals(ExerciseCategory.ISOMETRIC, resolvedEx.category)
        assertEquals(IsometricLogSource.ROUTINE, newEntry.sourceType)
        assertEquals(3L, newEntry.routineId)
    }
}
