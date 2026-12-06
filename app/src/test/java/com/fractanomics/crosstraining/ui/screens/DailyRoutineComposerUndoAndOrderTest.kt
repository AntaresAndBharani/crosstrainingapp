package com.fractanomics.crosstraining.ui.screens

import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.util.AvailableBlock
import com.fractanomics.crosstraining.util.AvailableBlockExercise
import com.fractanomics.crosstraining.util.DailyRoutineItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyRoutineComposerUndoAndOrderTest {

    private val clean = Exercise(
        id = 1L,
        name = "Clean",
        category = ExerciseCategory.BARBELL,
        metricType = MetricType.WEIGHT,
        unit = "kg",
        tracksRepMax = true
    )
    private val row = Exercise(
        id = 2L,
        name = "Row",
        category = ExerciseCategory.MACHINE,
        metricType = MetricType.DISTANCE,
        unit = "m",
        tracksRepMax = false
    )

    private fun complex(id: Long = 10L, title: String = "Clean Complex") = AvailableBlock(
        id = id,
        title = title,
        instructions = "Every 2:00 x 4",
        exercises = listOf(AvailableBlockExercise(clean.id, clean.name, true)),
        trackedPrs = emptyList()
    )

    @Test
    fun `removeAtWithSnapshot enforces LIFO order, cap 10, and restoreRemovedItem preserves position and targets`() {
        val state = DailyRoutineComposerState(initialTitle = "Mon Session")
        state.addBlock(complex(10L, "Complex A"))
        state.addExercise(clean, note = "Top single")
        state.addExercise(row, note = "500m splits")
        state.enableExerciseTargets(state.items[1].uid, defaultSetsCount = 5)

        val exUid = state.items[1].uid
        val removedSnap = state.removeAtWithSnapshot(1)
        assertNotNull(removedSnap)
        assertEquals(2, state.items.size)
        assertEquals(1, state.recentlyRemoved.size)
        assertEquals(exUid, state.recentlyRemoved[0].entry.uid)

        // Restore brings it back to index 1 with targets & note intact
        assertTrue(state.restoreRemovedItem(exUid))
        assertEquals(3, state.items.size)
        assertTrue(state.recentlyRemoved.isEmpty())
        val restoredPayload = state.items[1].item as DailyRoutineItem.StandaloneExercise
        assertEquals("Top single", restoredPayload.note)
        assertEquals(5, restoredPayload.targetSetsCount)
        assertTrue(state.expandedTargetUids[exUid] == true)

        // Cap 10 LIFO eviction check
        state.items.clear()
        repeat(12) { idx ->
            state.addExercise(clean.copy(id = 100L + idx, name = "Ex $idx"))
        }
        repeat(12) {
            state.removeAtWithSnapshot(0)
        }
        assertEquals(DailyRoutineComposerState.MAX_RECENTLY_REMOVED, state.recentlyRemoved.size)
        val names = state.recentlyRemoved.map { (it.entry.item as DailyRoutineItem.StandaloneExercise).exerciseName }
        assertEquals("Ex 11", names.first())
        assertEquals("Ex 2", names.last())
    }

    @Test
    fun `applyOrderByUids and moveDelta reorder cleanly without dropping items`() {
        val state = DailyRoutineComposerState()
        state.addBlock(complex(1L, "First"))
        state.addExercise(clean, note = "Second")
        state.addExercise(row, note = "Third")

        val uid0 = state.items[0].uid
        val uid1 = state.items[1].uid
        val uid2 = state.items[2].uid

        assertEquals(2 to 1, state.moveDelta(2, -1))
        assertEquals(listOf(uid0, uid2, uid1), state.items.map { it.uid })

        state.applyOrderByUids(listOf(uid1, uid0))
        assertEquals(listOf(uid1, uid0, uid2), state.items.map { it.uid })
    }

    @Test
    fun `clear targets with snapshot supports undo restore for both complex and exercise items`() {
        val state = DailyRoutineComposerState()
        state.addBlock(complex(5L, "Barbell Complex"))
        state.addExercise(clean)

        val blockUid = state.items[0].uid
        val exUid = state.items[1].uid

        state.enableBlockTargets(blockUid, exercisesById = mapOf(clean.id to clean), defaultSetsCount = 4)
        state.enableExerciseTargets(exUid, defaultSetsCount = 3)

        val blockSnapshot = state.clearBlockTargetsWithSnapshot(blockUid)
        val exSnapshot = state.clearExerciseTargetsWithSnapshot(exUid)
        assertNotNull(blockSnapshot)
        assertNotNull(exSnapshot)
        assertNull(state.clearBlockTargetsWithSnapshot(blockUid))
        assertNull(state.clearExerciseTargetsWithSnapshot(exUid))

        assertFalse((state.items[0].item as DailyRoutineItem.BlockRef).hasConfiguredTargets)
        assertFalse((state.items[1].item as DailyRoutineItem.StandaloneExercise).hasConfiguredTarget)

        assertTrue(state.restoreItemPayload(blockSnapshot!!))
        assertTrue(state.restoreItemPayload(exSnapshot!!))
        assertEquals(4, (state.items[0].item as DailyRoutineItem.BlockRef).targetSetsCount)
        assertEquals(3, (state.items[1].item as DailyRoutineItem.StandaloneExercise).targetSetsCount)
    }
}
