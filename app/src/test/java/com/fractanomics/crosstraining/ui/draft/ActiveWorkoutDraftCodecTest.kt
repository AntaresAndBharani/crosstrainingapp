package com.fractanomics.crosstraining.ui.draft

import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.ActiveSessionTimingDraft
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.data.model.SessionTimingSegment
import com.fractanomics.crosstraining.data.model.SessionTimingSegmentKind
import com.fractanomics.crosstraining.util.ExerciseTargetMetric
import com.fractanomics.crosstraining.util.TargetMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ActiveWorkoutDraftCodecTest {

    @Test
    fun `encode and decode round-trips complete workout draft losslessly`() {
        val date = LocalDate.of(2026, 11, 27)
        val original = ActiveWorkoutDraftSnapshot(
            selectedCycleId = 7L,
            dateEpochDay = date.toEpochDay(),
            title = "Upper \"Heavy\" & Metcon\nBlock A",
            notes = "Felt strong — elbows warm\tPR attempt!",
            showSessionMeta = true,
            loadedRoutineId = 12L,
            loadedRoutineTitle = "Friday Push/Pull",
            initialRoutineSignature = "sig-v1",
            syncRoutineTemplateChecked = true,
            scrollOffsetPx = 412,
            updatedAtEpochMillis = 1_764_300_000_000L,
            loadedBlocks = listOf(
                ActiveLoadedBlockSnapshot(
                    uiKey = "block-uuid-1",
                    itemKind = "BLOCK",
                    blockId = 3L,
                    blockTitle = "Snatch Complex",
                    blockInstructions = "Every 2:30 x 4",
                    blockExercises = listOf(
                        ActiveBlockExerciseSnapshot(101L, "Power Snatch", true),
                        ActiveBlockExerciseSnapshot(102L, "Overhead Squat", true)
                    ),
                    rawFormat = "E2.5MOM",
                    rawScheme = "1+2",
                    rawSection = "Olympic",
                    rawKind = BlockKind.COMPLEX.name,
                    rawIsCompleted = true,
                    lastSessionDateFormatted = "Nov 20",
                    hasPreFilledHistory = true,
                    trackedPrSlots = listOf(ActiveTrackedPrSlotSnapshot(101L, "Power Snatch", 1)),
                    prWeightOverrides = mapOf("id:101:1" to "82.5"),
                    customWeightOverrideFlags = mapOf("id:101:1" to true),
                    explicitlyAppliedPrKeys = mapOf("id:101:1" to true),
                    sourceRoutineItem = ActiveRoutineItemSnapshot(
                        kind = "BLOCK",
                        blockId = 3L,
                        blockTitle = "Snatch Complex",
                        targetSetsCount = 4,
                        exerciseTargets = mapOf(
                            101L to ActiveRoutineTargetSpecSnapshot(
                                metric = ExerciseTargetMetric.REPS.name,
                                mode = TargetMode.FIXED.name,
                                fixedValue = 1,
                                perSetValues = emptyList()
                            )
                        ),
                        exerciseTargetsByName = mapOf(
                            "overhead squat" to ActiveRoutineTargetSpecSnapshot(
                                metric = ExerciseTargetMetric.REPS.name,
                                mode = TargetMode.PER_SET.name,
                                fixedValue = 2,
                                perSetValues = listOf(2, 2, 0, 2)
                            )
                        )
                    ),
                    exerciseSections = listOf(
                        ActiveExerciseSectionSnapshot(
                            exerciseId = 101L,
                            exerciseName = "Power Snatch",
                            lastSessionDateLabel = "Pre-filled from last session (Nov 20)",
                            activeMetric = ExerciseTargetMetric.REPS.name,
                            weights = listOf("75", "80", "82.5"),
                            perSetReps = listOf(1, 1, 1),
                            repsInputs = listOf("1", "1", "1"),
                            metricInputs = listOf("", "", ""),
                            groupIndices = listOf(1, 2, 3),
                            skippedFlags = listOf(false, false, false),
                            defaultReps = 1,
                            libraryMetricType = MetricType.WEIGHT.name
                        ),
                        ActiveExerciseSectionSnapshot(
                            exerciseId = 102L,
                            exerciseName = "Overhead Squat",
                            activeMetric = ExerciseTargetMetric.REPS.name,
                            weights = listOf("75", "80", ""),
                            perSetReps = listOf(2, 2, 2),
                            repsInputs = listOf("2", "2", ""),
                            metricInputs = listOf("", "", ""),
                            groupIndices = listOf(1, 2, 3),
                            skippedFlags = listOf(false, false, true),
                            defaultReps = 2,
                            libraryMetricType = MetricType.WEIGHT.name
                        )
                    )
                ),
                ActiveLoadedBlockSnapshot(
                    uiKey = "ex-uuid-2",
                    itemKind = "EXERCISE",
                    blockId = 0L,
                    blockTitle = "SkiErg",
                    blockInstructions = "Pace 1:50/500m",
                    exerciseSections = listOf(
                        ActiveExerciseSectionSnapshot(
                            exerciseId = 205L,
                            exerciseName = "SkiErg",
                            activeMetric = ExerciseTargetMetric.CALORIES.name,
                            weights = listOf("", ""),
                            perSetReps = listOf(1, 1),
                            repsInputs = listOf("", ""),
                            metricInputs = listOf("20", "22"),
                            groupIndices = listOf(null, null),
                            skippedFlags = listOf(false, false),
                            libraryMetricType = MetricType.CALORIES.name
                        )
                    )
                )
            ),
            legacyBlocks = listOf(
                ActiveLegacyBlockSnapshot(
                    name = "Accessory",
                    kind = BlockKind.ACCESSORY.name,
                    format = "3x12",
                    exerciseId = 301L,
                    recordRm = true,
                    rmReps = "5",
                    rmWeight = "60",
                    isExpanded = true,
                    subBlock = "Superset A",
                    sets = listOf(
                        ActiveLegacySetSnapshot(reps = "12", value = "55", group = "1", isWarmup = true, isFailed = false),
                        ActiveLegacySetSnapshot(reps = "10", value = "60", group = "2", isWarmup = false, isFailed = true)
                    )
                )
            )
        )

        val encoded = ActiveWorkoutDraftCodec.encode(original)
        val decoded = ActiveWorkoutDraftCodec.decode(encoded)

        assertNotNull(decoded)
        assertEquals(original, decoded)
        assertEquals("block-uuid-1", decoded!!.loadedBlocks[0].uiKey)
        assertEquals(412, decoded.scrollOffsetPx)
        assertTrue(decoded.syncRoutineTemplateChecked)
    }

    @Test
    fun `decode returns null on blank corrupt or incompatible schemaVersion payloads`() {
        assertNull(ActiveWorkoutDraftCodec.decode(null))
        assertNull(ActiveWorkoutDraftCodec.decode(""))
        assertNull(ActiveWorkoutDraftCodec.decode("   "))
        assertNull(ActiveWorkoutDraftCodec.decode("{truncated"))
        assertNull(ActiveWorkoutDraftCodec.decode("not-json"))
        assertNull(ActiveWorkoutDraftCodec.decode("""{"schemaVersion":999,"dateEpochDay":20000}"""))
        assertNull(ActiveWorkoutDraftCodec.decode("""{"dateEpochDay":20000}"""))
    }

    @Test
    fun `isMeaningfullyActive and toSummary compute activity, counts, keys and stale flag accurately`() {
        val today = LocalDate.of(2026, 11, 28)
        val blankDraft = ActiveWorkoutDraftSnapshot(
            dateEpochDay = today.toEpochDay(),
            legacyBlocks = listOf(ActiveLegacyBlockSnapshot())
        )
        assertFalse(blankDraft.isMeaningfullyActive())
        assertFalse(blankDraft.toSummary(today).isActive)

        val yesterdayDraft = ActiveWorkoutDraftSnapshot(
            dateEpochDay = today.minusDays(1).toEpochDay(),
            loadedRoutineTitle = "Lower Strength",
            loadedBlocks = listOf(
                ActiveLoadedBlockSnapshot(
                    uiKey = "k1",
                    itemKind = "BLOCK",
                    blockTitle = "Back Squat",
                    exerciseSections = listOf(
                        ActiveExerciseSectionSnapshot(
                            exerciseId = 1L,
                            exerciseName = "Back Squat",
                            weights = listOf("100", "110", ""),
                            repsInputs = listOf("5", "5", ""),
                            metricInputs = listOf("", "", ""),
                            skippedFlags = listOf(false, false, false)
                        )
                    )
                )
            ),
            legacyBlocks = listOf(
                ActiveLegacyBlockSnapshot(
                    name = "Pull-Ups",
                    subBlock = "Finisher",
                    sets = listOf(ActiveLegacySetSnapshot(reps = "10", value = ""))
                )
            )
        )

        assertTrue(yesterdayDraft.isMeaningfullyActive())
        val summary = yesterdayDraft.toSummary(today)
        assertTrue(summary.isActive)
        assertTrue(summary.isStale)
        assertEquals("Lower Strength", summary.displayTitle)
        assertEquals(2, summary.blockCount)
        assertEquals(2, summary.loggedBlockCount)
        assertEquals(3, summary.loggedSetCount)
        assertEquals(setOf("k1", "legacy_sub_0_Finisher"), summary.blockKeys)

        val todaySummary = yesterdayDraft.copy(dateEpochDay = today.toEpochDay()).toSummary(today)
        assertFalse(todaySummary.isStale)
    }

    @Test
    fun `encode and decode round-trips recentlyRemovedItems and remains backward compatible when omitted`() {
        val date = LocalDate.of(2026, 12, 2)
        val removedComplex = ActiveRemovedWorkoutItemSnapshot(
            removalId = "rem-1",
            originalIndex = 1,
            kind = "SIMPLIFIED_COMPLEX",
            displayTitle = "Snatch Complex",
            loggedSetsCount = 2,
            removedAtEpochMillis = 1_764_300_123_000L,
            loadedBlock = ActiveLoadedBlockSnapshot(
                uiKey = "removed-ui-1",
                itemKind = "BLOCK",
                blockId = 7L,
                blockTitle = "Snatch Complex",
                exerciseSections = listOf(
                    ActiveExerciseSectionSnapshot(
                        exerciseId = 101L,
                        exerciseName = "Snatch",
                        weights = listOf("70", "75"),
                        repsInputs = listOf("1", "1"),
                        metricInputs = listOf("", ""),
                        skippedFlags = listOf(false, false)
                    )
                )
            )
        )
        val removedLegacy = ActiveRemovedWorkoutItemSnapshot(
            removalId = "rem-2",
            originalIndex = 0,
            kind = "LEGACY_BLOCK",
            displayTitle = "Finisher",
            loggedSetsCount = 1,
            removedAtEpochMillis = 1_764_300_125_000L,
            legacyBlock = ActiveLegacyBlockSnapshot(
                name = "Finisher",
                kind = BlockKind.METCON.name,
                resultText = "6:20",
                sets = listOf(ActiveLegacySetSnapshot(reps = "15", value = "40"))
            )
        )
        val original = ActiveWorkoutDraftSnapshot(
            dateEpochDay = date.toEpochDay(),
            title = "Monday Session",
            loadedBlocks = listOf(
                ActiveLoadedBlockSnapshot(
                    uiKey = "keep-1",
                    itemKind = "EXERCISE",
                    blockTitle = "Back Squat"
                )
            ),
            recentlyRemovedItems = listOf(removedComplex, removedLegacy)
        )

        val encoded = ActiveWorkoutDraftCodec.encode(original)
        val decoded = ActiveWorkoutDraftCodec.decode(encoded)

        assertNotNull(decoded)
        assertEquals(original, decoded)
        assertEquals(2, decoded!!.recentlyRemovedItems.size)
        assertEquals("rem-1", decoded.recentlyRemovedItems[0].removalId)
        assertEquals("75", decoded.recentlyRemovedItems[0].loadedBlock!!.exerciseSections[0].weights[1])
        assertEquals("6:20", decoded.recentlyRemovedItems[1].legacyBlock!!.resultText)

        // Legacy v1 JSON lacking recentlyRemovedItems decodes cleanly with emptyList()
        val legacyJsonWithoutRemoved =
            """{"schemaVersion":1,"dateEpochDay":${date.toEpochDay()},"title":"Legacy","loadedBlocks":[],"legacyBlocks":[]}"""
        val legacyDecoded = ActiveWorkoutDraftCodec.decode(legacyJsonWithoutRemoved)
        assertNotNull(legacyDecoded)
        assertTrue(legacyDecoded!!.recentlyRemovedItems.isEmpty())
    }

    @Test
    fun `hasPersistableState keeps sole removed item recovery alive while LiveSessionDock stays hidden`() {
        val today = LocalDate.of(2026, 12, 5)
        val removedOnlyItem = ActiveRemovedWorkoutItemSnapshot(
            removalId = "rem-sole",
            originalIndex = 0,
            kind = "SIMPLIFIED_EXERCISE",
            displayTitle = "Back Squat",
            loggedSetsCount = 3,
            removedAtEpochMillis = 1_764_300_200_000L,
            loadedBlock = ActiveLoadedBlockSnapshot(
                uiKey = "ex-sole",
                itemKind = "EXERCISE",
                blockId = 0L,
                blockTitle = "Back Squat"
            )
        )

        val emptyDraft = ActiveWorkoutDraftSnapshot(dateEpochDay = today.toEpochDay())
        assertFalse(emptyDraft.isMeaningfullyActive())
        assertFalse(emptyDraft.hasPersistableState())
        assertFalse(emptyDraft.toSummary(today).isActive)

        val recoveryOnlyDraft = ActiveWorkoutDraftSnapshot(
            dateEpochDay = today.toEpochDay(),
            loadedBlocks = emptyList(),
            recentlyRemovedItems = listOf(removedOnlyItem)
        )
        assertFalse(recoveryOnlyDraft.isMeaningfullyActive())
        assertFalse(recoveryOnlyDraft.toSummary(today).isActive)
        assertTrue(recoveryOnlyDraft.hasPersistableState())

        val encoded = ActiveWorkoutDraftCodec.encode(recoveryOnlyDraft)
        val decoded = ActiveWorkoutDraftCodec.decode(encoded)
        assertNotNull(decoded)
        assertTrue(decoded!!.hasPersistableState())
        assertFalse(decoded.toSummary(today).isActive)
        assertEquals("Back Squat", decoded.recentlyRemovedItems.single().displayTitle)
    }

    @Test
    fun `timingDraft round-trips inside ActiveWorkoutDraftSnapshot and activates draft`() {
        val today = LocalDate.of(2026, 12, 6)
        val timing = ActiveSessionTimingDraft(
            startedAtEpochMillis = 1_796_576_700_000L,
            endedAtEpochMillis = null,
            durationSeconds = null,
            lastTimerActivityEpochMillis = 1_796_577_600_000L,
            hasManualTimeOverride = false,
            segments = listOf(
                SessionTimingSegment(SessionTimingSegmentKind.WARMUP, "Warm-up", 900, "__workout_warmup__")
            )
        )
        val draft = ActiveWorkoutDraftSnapshot(dateEpochDay = today.toEpochDay(), timingDraft = timing)
        assertTrue(draft.isMeaningfullyActive())
        val decoded = ActiveWorkoutDraftCodec.decode(ActiveWorkoutDraftCodec.encode(draft))
        assertNotNull(decoded)
        assertEquals(timing, decoded!!.timingDraft)
    }

    @Test
    fun `sourceDailyRoutineId and sourceDailyRoutineTitle round-trip per loaded block cleanly`() {
        val today = LocalDate.of(2026, 12, 7)
        val draft = ActiveWorkoutDraftSnapshot(
            dateEpochDay = today.toEpochDay(),
            loadedRoutineId = null,
            loadedBlocks = listOf(
                ActiveLoadedBlockSnapshot(
                    uiKey = "blk-a",
                    itemKind = "BLOCK",
                    blockId = 11L,
                    blockTitle = "Snatch Wave",
                    sourceDailyRoutineId = 42L,
                    sourceDailyRoutineTitle = "Olympic A"
                ),
                ActiveLoadedBlockSnapshot(
                    uiKey = "ex-b",
                    itemKind = "EXERCISE",
                    blockId = 0L,
                    blockTitle = "Back Squat",
                    sourceDailyRoutineId = 43L,
                    sourceDailyRoutineTitle = "Strength B"
                )
            )
        )
        val decoded = ActiveWorkoutDraftCodec.decode(ActiveWorkoutDraftCodec.encode(draft))
        assertNotNull(decoded)
        assertEquals(2, decoded!!.loadedBlocks.size)
        assertEquals(42L, decoded.loadedBlocks[0].sourceDailyRoutineId)
        assertEquals("Olympic A", decoded.loadedBlocks[0].sourceDailyRoutineTitle)
        assertEquals(43L, decoded.loadedBlocks[1].sourceDailyRoutineId)
        assertEquals("Strength B", decoded.loadedBlocks[1].sourceDailyRoutineTitle)
    }

    @Test
    fun `legacy block dailyRoutineId round-trips cleanly in ActiveWorkoutDraftCodec`() {
        val today = LocalDate.of(2026, 12, 7)
        val draft = ActiveWorkoutDraftSnapshot(
            dateEpochDay = today.toEpochDay(),
            loadedRoutineId = null,
            legacyBlocks = listOf(
                ActiveLegacyBlockSnapshot(
                    name = "Quick Bench",
                    kind = "STRENGTH",
                    dailyRoutineId = 88L
                ),
                ActiveLegacyBlockSnapshot(
                    name = "Ad-hoc Curls",
                    kind = "ACCESSORY",
                    dailyRoutineId = null
                )
            )
        )
        val decoded = ActiveWorkoutDraftCodec.decode(ActiveWorkoutDraftCodec.encode(draft))
        assertNotNull(decoded)
        assertEquals(2, decoded!!.legacyBlocks.size)
        assertEquals(88L, decoded.legacyBlocks[0].dailyRoutineId)
        assertNull(decoded.legacyBlocks[1].dailyRoutineId)
    }

    @Test
    fun `active swap tracking and cachedSwapOptions round-trip cleanly and legacy v1 drafts without swap fields decode safely`() {
        val today = LocalDate.of(2026, 12, 8)
        val draft = ActiveWorkoutDraftSnapshot(
            dateEpochDay = today.toEpochDay(),
            loadedRoutineId = 50L,
            loadedRoutineTitle = "Lower Strength",
            loadedBlocks = listOf(
                ActiveLoadedBlockSnapshot(
                    uiKey = "slot-1",
                    itemKind = "EXERCISE",
                    blockId = 0L,
                    blockTitle = "Leg Press",
                    sourceDailyRoutineId = null,
                    sourceDailyRoutineTitle = "",
                    activeSwapOptionKey = "adhoc:E:name:leg press",
                    originDailyRoutineId = 50L,
                    originDailyRoutineTitle = "Lower Strength",
                    originSlotOccurrenceIndex = 1,
                    originSlotTotalOccurrences = 2,
                    saveAsAlternativeChecked = true,
                    swappedFromTitle = "Back Squat",
                    cachedSwapOptions = mapOf(
                        "primary" to ActiveSwappedOptionCacheSnapshot(
                            itemKind = "EXERCISE",
                            blockId = 0L,
                            blockTitle = "Back Squat",
                            blockInstructions = "Pause bottom",
                            persistedSessionPrKeys = mapOf("id:1:3" to true),
                            exerciseSections = listOf(
                                ActiveExerciseSectionSnapshot(
                                    exerciseId = 1L,
                                    exerciseName = "Back Squat",
                                    weights = listOf("120", "125"),
                                    repsInputs = listOf("5", "5"),
                                    metricInputs = listOf("", ""),
                                    skippedFlags = listOf(false, false)
                                )
                            )
                        )
                    ),
                    sourceRoutineItem = ActiveRoutineItemSnapshot(
                        kind = "EXERCISE",
                        exerciseId = 1L,
                        exerciseName = "Back Squat",
                        alternatives = listOf(
                            ActiveRoutineAlternativeSnapshot(
                                kind = "EXERCISE",
                                exerciseId = 2L,
                                exerciseName = "Front Squat"
                            )
                        )
                    )
                )
            )
        )
        val encoded = ActiveWorkoutDraftCodec.encode(draft)
        val decoded = ActiveWorkoutDraftCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals(draft, decoded)
        val blk = decoded!!.loadedBlocks.single()
        assertEquals("adhoc:E:name:leg press", blk.activeSwapOptionKey)
        assertEquals(50L, blk.originDailyRoutineId)
        assertEquals(1, blk.originSlotOccurrenceIndex)
        assertEquals(2, blk.originSlotTotalOccurrences)
        assertTrue(blk.saveAsAlternativeChecked)
        assertEquals("Back Squat", blk.swappedFromTitle)
        assertEquals(listOf("120", "125"), blk.cachedSwapOptions["primary"]!!.exerciseSections.single().weights)
        assertEquals(mapOf("id:1:3" to true), blk.cachedSwapOptions["primary"]!!.persistedSessionPrKeys)

        // Legacy v1 JSON lacking swap & cachedSwapOptions keys decodes with safe defaults
        val legacyV1 = """{"schemaVersion":1,"dateEpochDay":${today.toEpochDay()},"title":"Leg Day","loadedBlocks":[{"uiKey":"u1","itemKind":"EXERCISE","blockId":0,"blockTitle":"Back Squat","blockExercises":[],"trackedPrSlots":[],"prWeightOverrides":{},"customWeightOverrideFlags":{},"explicitlyAppliedPrKeys":{},"exerciseSections":[]}],"legacyBlocks":[]}"""
        val legacyDecoded = ActiveWorkoutDraftCodec.decode(legacyV1)!!
        val legacyBlk = legacyDecoded.loadedBlocks.single()
        assertNull(legacyBlk.activeSwapOptionKey)
        assertNull(legacyBlk.originDailyRoutineId)
        assertFalse(legacyBlk.saveAsAlternativeChecked)
        assertTrue(legacyBlk.cachedSwapOptions.isEmpty())
    }
}
