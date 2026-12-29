package com.fractanomics.crosstraining.ui.screens

import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.BlockSet
import com.fractanomics.crosstraining.data.model.BlockWithSets
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.data.model.Session
import com.fractanomics.crosstraining.data.model.SessionBlock
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import com.fractanomics.crosstraining.data.model.LoggedSetMetadata
import com.fractanomics.crosstraining.data.model.SetRole
import com.fractanomics.crosstraining.data.model.EffortTarget
import com.fractanomics.crosstraining.data.model.ExerciseSetSetup
import com.fractanomics.crosstraining.data.model.PrescribedSet
import com.fractanomics.crosstraining.data.model.SetPattern
import com.fractanomics.crosstraining.util.SetSetupCodec
import com.fractanomics.crosstraining.ui.navigation.buildSessionEditorRoute
import com.fractanomics.crosstraining.util.AvailableBlockCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HistorySessionEditingTest {

    private val squat = Exercise(
        id = 1L,
        name = "Back Squat",
        category = ExerciseCategory.BARBELL,
        metricType = MetricType.WEIGHT,
        unit = "kg",
        tracksRepMax = true
    )
    private val exercises = listOf(squat)

    private fun session(sets: List<BlockSet>): SessionWithBlocks = SessionWithBlocks(
        session = Session(id = 30L, cycleId = 1L, date = LocalDate.of(2026, 12, 1), title = "Legs"),
        blocks = listOf(
            BlockWithSets(
                block = SessionBlock(
                    id = 301L,
                    sessionId = 30L,
                    position = 0,
                    name = "Back Squat",
                    kind = BlockKind.STRENGTH,
                    mainExerciseId = 1L
                ),
                sets = sets
            )
        )
    )

    private fun hydratedState(sets: List<BlockSet>, isEditMode: Boolean = true): LoadedAvailableBlockState {
        val hydration = AvailableBlockCodec.hydrateSessionBlocksForEditor(
            session = session(sets),
            availableBlocks = emptyList(),
            exercises = exercises,
            sessionRepMaxes = emptyList()
        )
        assertEquals(0, hydration.residualLegacyBlocks.size)
        return buildHydratedBlockState(
            hydration.simplifiedBlocks.single(),
            exercises,
            editingSessionId = if (isEditMode) 30L else null,
            isEditMode = isEditMode
        )
    }

    private fun warmupAndWorkingSets() = listOf(
        BlockSet(blockId = 301L, position = 0, reps = 5, weight = 60.0, isWarmup = true, notes = "easy"),
        BlockSet(blockId = 301L, position = 1, reps = 5, weight = 100.0),
        BlockSet(blockId = 301L, position = 2, reps = 3, weight = 120.0, isFailed = true)
    )

    @Test
    fun `buildSessionEditorRoute omits focus arg when absent and appends it when positive`() {
        assertEquals("sessionEditor/42/false", buildSessionEditorRoute(42L, false))
        assertEquals("sessionEditor/42/true", buildSessionEditorRoute(42L, true, null))
        assertEquals("sessionEditor/42/false", buildSessionEditorRoute(42L, false, 0L))
        assertEquals("sessionEditor/42/false?focusBlockId=99", buildSessionEditorRoute(42L, false, 99L))
    }

    @Test
    fun `resolveInitialFocusScrollKey maps persisted block ids to simplified or legacy scroll keys`() {
        val simplified = listOf("card-a" to listOf(10L, 11L), "card-b" to listOf(12L))
        assertEquals("card-a", resolveInitialFocusScrollKey(11L, simplified, listOf(20L, 21L)))
        assertEquals("card-b", resolveInitialFocusScrollKey(12L, simplified, emptyList()))
        assertEquals("legacy_1", resolveInitialFocusScrollKey(21L, simplified, listOf(20L, 21L)))
        assertNull(resolveInitialFocusScrollKey(99L, simplified, listOf(20L)))
        assertNull(resolveInitialFocusScrollKey(-1L, simplified, listOf(20L)))
    }

    @Test
    fun `warm-up and failed sets hydrate into simplified cards and round-trip to drafts`() {
        val state = hydratedState(warmupAndWorkingSets())
        val ex = state.exerciseSections.single()
        assertEquals(listOf(true, false, false), ex.warmupFlags.toList())
        assertEquals(listOf(false, false, true), ex.failedFlags.toList())
        assertEquals("easy", ex.setNotes[0])

        val sets = state.toBlockDrafts(exercises, emptyList(), "kg").single().sets
        assertEquals(listOf(true, false, false), sets.map { it.isWarmup })
        assertEquals(listOf(false, false, true), sets.map { it.isFailed })
        assertEquals("easy", sets[0].notes)
    }

    @Test
    fun `warm-up toggle and failed toggle are mutually exclusive and excluded from max weight`() {
        val state = hydratedState(
            listOf(
                BlockSet(blockId = 301L, position = 0, reps = 5, weight = 100.0),
                BlockSet(blockId = 301L, position = 1, reps = 5, weight = 140.0)
            )
        )
        val ex = state.exerciseSections.single()
        assertEquals(140.0, state.maxSetWeightFor(1L), 0.001)

        state.toggleSetWarmup(ex, 1)
        assertTrue(ex.warmupFlags[1])
        assertEquals(100.0, state.maxSetWeightFor(1L), 0.001)
        assertEquals(100.0, state.blockMaxSetWeight(), 0.001)

        state.toggleSetFailed(ex, 1)
        assertTrue(ex.failedFlags[1])
        assertFalse(ex.warmupFlags[1])
        assertEquals(100.0, state.maxSetWeightFor(1L), 0.001)

        state.toggleSetFailed(ex, 1)
        assertEquals(140.0, state.maxSetWeightFor(1L), 0.001)
        assertTrue(state.mutationCount > 0)
    }

    @Test
    fun `remove and restore keep warm-up failed and notes aligned with weights`() {
        val state = hydratedState(warmupAndWorkingSets())
        val ex = state.exerciseSections.single()

        val snapshot = state.removeSet(ex, 0)!!
        assertEquals(2, ex.weights.size)
        assertEquals(listOf(false, false), ex.warmupFlags.toList())
        assertEquals(listOf(false, true), ex.failedFlags.toList())
        assertEquals(2, ex.setNotes.size)

        state.restoreRemovedSet(ex, snapshot)
        assertEquals(3, ex.weights.size)
        assertEquals(listOf(true, false, false), ex.warmupFlags.toList())
        assertEquals(listOf(false, false, true), ex.failedFlags.toList())
        assertEquals("easy", ex.setNotes[0])
    }

    @Test
    fun `adding a set pads auxiliary lists so later flag toggles are index safe`() {
        val state = hydratedState(warmupAndWorkingSets())
        val ex = state.exerciseSections.single()
        state.addSet(ex)
        assertEquals(4, ex.weights.size)
        assertEquals(4, ex.warmupFlags.size)
        assertEquals(4, ex.failedFlags.size)
        assertEquals(4, ex.setNotes.size)
        state.toggleSetWarmup(ex, 3)
        assertTrue(ex.warmupFlags[3])
    }

    private fun meta(m: LoggedSetMetadata, note: String = "") =
        SetSetupCodec.encodeSetNotesWithMeta(note, m)

    private fun structuredSets() = listOf(
        BlockSet(blockId = 301L, position = 0, groupIndex = 1, reps = 8, weight = 40.0, isWarmup = true,
            notes = meta(LoggedSetMetadata(role = SetRole.WARM_UP))),
        BlockSet(blockId = 301L, position = 1, groupIndex = 2, reps = 5, weight = 100.0,
            notes = meta(LoggedSetMetadata(role = SetRole.TOP, rir = 1.0, tempo = "3-1-1-0"), "felt heavy")),
        BlockSet(blockId = 301L, position = 2, groupIndex = 2, reps = 6, weight = 80.0,
            notes = meta(LoggedSetMetadata(role = SetRole.TOP, subKind = "DROP", subIndex = 1), "drop note")),
        BlockSet(blockId = 301L, position = 3, groupIndex = 3, reps = 10, weight = 70.0,
            notes = meta(LoggedSetMetadata(role = SetRole.BACK_OFF, beyondFailure = true))),
        BlockSet(blockId = 301L, position = 4, groupIndex = 3, reps = 3, weight = 70.0,
            notes = meta(LoggedSetMetadata(role = SetRole.BACK_OFF, subKind = "RP", subIndex = 1)))
    )

    @Test
    fun `structured set_meta rows hydrate into primary sets with nested sub-bouts`() {
        val state = hydratedState(structuredSets())
        val ex = state.exerciseSections.single()
        val setup = ex.setSetup!!
        assertTrue(setup.isAdvanced())
        assertEquals(listOf(SetRole.WARM_UP, SetRole.TOP, SetRole.BACK_OFF), setup.sets.map { it.role })
        assertEquals(3, ex.weights.size)
        assertEquals(listOf("40", "100", "70"), ex.weights.toList())
        assertEquals(1.0, setup.sets[1].effort?.rir ?: -1.0, 0.001)
        assertTrue(setup.sets[2].effort?.beyondFailure == true)
        assertEquals("DROP", ex.subBoutsBySetIndex[1]!!.single().subKind)
        assertEquals("RP", ex.subBoutsBySetIndex[2]!!.single().subKind)
        assertEquals("drop note", ex.subBoutsBySetIndex[1]!!.single().cleanNote)
    }

    @Test
    fun `structured edit round-trips roles effort tempo sub-bouts and notes after edits`() {
        val state = hydratedState(structuredSets())
        val ex = state.exerciseSections.single()
        ex.weights[1] = "105"
        ex.subBoutsBySetIndex[1]!!.single().weight = "82.5"
        ex.subBoutsBySetIndex[2]!!.single().reps = "4"

        val sets = state.toBlockDrafts(exercises, emptyList(), "kg").single().sets
        assertEquals(5, sets.size)
        assertEquals(listOf(40.0, 105.0, 82.5, 70.0, 70.0), sets.map { it.weight })
        assertEquals(listOf(1, 2, 2, 3, 3), sets.map { it.groupIndex })
        val topMeta = SetSetupCodec.decodeSetMeta(sets[1].notes)!!
        assertEquals(SetRole.TOP, topMeta.role)
        assertEquals(1.0, topMeta.rir ?: -1.0, 0.001)
        assertEquals("3-1-1-0", topMeta.tempo)
        assertEquals("felt heavy", SetSetupCodec.stripSetMeta(sets[1].notes))
        val dropMeta = SetSetupCodec.decodeSetMeta(sets[2].notes)!!
        assertEquals("DROP", dropMeta.subKind)
        assertEquals(SetRole.TOP, dropMeta.role)
        assertEquals("drop note", SetSetupCodec.stripSetMeta(sets[2].notes))
        assertTrue(SetSetupCodec.decodeSetMeta(sets[3].notes)!!.beyondFailure)
        val rpMeta = SetSetupCodec.decodeSetMeta(sets[4].notes)!!
        assertEquals("RP", rpMeta.subKind)
        assertEquals(4, sets[4].reps)
        assertTrue(sets[0].isWarmup)
    }

    @Test
    fun `structured add and remove-restore keep sub-bouts attached to the right parent`() {
        val state = hydratedState(structuredSets())
        val ex = state.exerciseSections.single()

        val snap = state.removeSet(ex, 0)!!
        assertEquals(2, ex.weights.size)
        assertEquals("DROP", ex.subBoutsBySetIndex[0]!!.single().subKind)
        assertEquals("RP", ex.subBoutsBySetIndex[1]!!.single().subKind)
        state.restoreRemovedSet(ex, snap)
        assertEquals("DROP", ex.subBoutsBySetIndex[1]!!.single().subKind)
        assertEquals("RP", ex.subBoutsBySetIndex[2]!!.single().subKind)

        state.addSet(ex)
        assertEquals(4, ex.weights.size)
        assertEquals(4, ex.setNotes.size)
        assertEquals(4, ex.completedSetFlags.size)
    }

    @Test
    fun `one-rep weighted singles hydrate reps input in edit mode`() {
        val state = hydratedState(
            listOf(BlockSet(blockId = 301L, position = 0, reps = 1, weight = 150.0))
        )
        assertEquals(listOf("1"), state.exerciseSections.single().repsInputs.toList())
    }

    @Test
    fun `copy today of structured set_meta rows starts with no sets or sub-bouts marked done`() {
        val copy = hydratedState(structuredSets(), isEditMode = false).exerciseSections.single()
        assertEquals(listOf(false, false, false), copy.completedSetFlags.toList())
        assertTrue(copy.subBoutsBySetIndex.values.flatten().none { it.isDone })

        val edit = hydratedState(structuredSets()).exerciseSections.single()
        assertEquals(listOf(true, true, true), edit.completedSetFlags.toList())
        assertTrue(edit.subBoutsBySetIndex.values.flatten().all { it.isDone })
    }

    @Test
    fun `prescribed set remove and restore helpers are inverse and keep index alignment`() {
        val setup = ExerciseSetSetup(
            pattern = SetPattern.CUSTOM,
            sets = listOf(
                PrescribedSet(id = "a", role = SetRole.WARM_UP),
                PrescribedSet(id = "b", role = SetRole.TOP),
                PrescribedSet(id = "c", role = SetRole.BACK_OFF)
            )
        )
        val removed = removePrescribedSetAt(setup, 1)
        assertEquals(listOf("a", "c"), removed.sets.map { it.id })
        assertEquals(setup, restorePrescribedSetAt(removed, 1, setup.sets[1]))
        assertEquals(setup, removePrescribedSetAt(setup, 7))
        assertEquals(listOf("a", "c", "b"), restorePrescribedSetAt(removed, 99, setup.sets[1]).sets.map { it.id })
    }

    @Test
    fun `edit mode stamps prescribed set_meta on structured rows that lack persisted metadata`() {
        val state = hydratedState(
            listOf(
                BlockSet(blockId = 301L, position = 0, reps = 8, weight = 40.0),
                BlockSet(blockId = 301L, position = 1, reps = 5, weight = 100.0, notes = "grindy")
            )
        )
        val ex = state.exerciseSections.single()
        ex.setSetup = ExerciseSetSetup(
            pattern = SetPattern.CUSTOM,
            sets = listOf(
                PrescribedSet(id = "w", role = SetRole.WARM_UP),
                PrescribedSet(id = "t", role = SetRole.TOP, effort = EffortTarget(rir = 0.0))
            )
        )

        val sets = state.toBlockDrafts(exercises, emptyList(), "kg").single().sets
        assertEquals(SetRole.WARM_UP, SetSetupCodec.decodeSetMeta(sets[0].notes)?.role)
        assertTrue(sets[0].isWarmup)
        val topMeta = SetSetupCodec.decodeSetMeta(sets[1].notes)!!
        assertEquals(SetRole.TOP, topMeta.role)
        assertEquals(0.0, topMeta.rir ?: -1.0, 0.001)
        assertEquals("grindy", SetSetupCodec.stripSetMeta(sets[1].notes))
        assertFalse(sets[1].isWarmup)
    }
}
