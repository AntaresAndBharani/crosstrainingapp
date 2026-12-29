package com.fractanomics.crosstraining.util

import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.BlockSet
import com.fractanomics.crosstraining.data.model.BlockWithSets
import com.fractanomics.crosstraining.data.model.DropKind
import com.fractanomics.crosstraining.data.model.DropStep
import com.fractanomics.crosstraining.data.model.EffortTarget
import com.fractanomics.crosstraining.data.model.ExecutionTag
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseSetSetup
import com.fractanomics.crosstraining.data.model.LoadPrescription
import com.fractanomics.crosstraining.data.model.LoggedSetMetadata
import com.fractanomics.crosstraining.data.model.PausedBoutKind
import com.fractanomics.crosstraining.data.model.PrescribedSet
import com.fractanomics.crosstraining.data.model.RepTarget
import com.fractanomics.crosstraining.data.model.RomZone
import com.fractanomics.crosstraining.data.model.Session
import com.fractanomics.crosstraining.data.model.SessionBlock
import com.fractanomics.crosstraining.data.model.SessionWithBlocks
import com.fractanomics.crosstraining.data.model.SetPattern
import com.fractanomics.crosstraining.data.model.SetRole
import com.fractanomics.crosstraining.data.model.StructuralModifier
import com.fractanomics.crosstraining.data.model.TempoTarget
import com.fractanomics.crosstraining.ui.BlockPerformance
import com.fractanomics.crosstraining.ui.components.MicroTimerMode
import com.fractanomics.crosstraining.ui.components.MicroTimerReducer
import com.fractanomics.crosstraining.ui.draft.ActiveLegacyBlockSnapshot
import com.fractanomics.crosstraining.ui.draft.ActiveLegacySetSnapshot
import com.fractanomics.crosstraining.ui.draft.ActiveWorkoutDraftCodec
import com.fractanomics.crosstraining.ui.draft.ActiveWorkoutDraftSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SetSetupCodecAndPolicyTest {

    @Test
    fun `straight set setup omits dr_setup header for legacy parity`() {
        val straight = SetPatternScaffold.create(SetPattern.STRAIGHT, baseReps = 8, baseSets = 3)
        assertFalse(straight.isAdvanced())
        assertEquals("", SetSetupCodec.encodeRoutineSetupHeader(straight))
        val (line1, line2) = SetSetupSummaryFormatter.formatCollapsedLines(straight)
        assertEquals("3 sets · 8 • 8 • 8 reps", line1)
        assertNull(line2)
    }

    @Test
    fun `fromLegacyTarget seeds straight sets from legacy per-set and fixed rep targets`() {
        val perSetSpec = RoutineExerciseTargetSpec(
            metric = ExerciseTargetMetric.REPS,
            mode = TargetMode.PER_SET,
            fixedValue = 10,
            perSetValues = listOf(10, 12, 8)
        )
        val perSet = SetSetupCodec.fromLegacyTarget(setsCount = 3, targetSpec = perSetSpec)
        assertEquals(SetPattern.STRAIGHT, perSet.pattern)
        assertFalse(perSet.isAdvanced())
        assertEquals(listOf(10, 12, 8), perSet.sets.map { (it.reps as RepTarget.Fixed).reps })
        assertTrue(perSet.sets.all { it.role == SetRole.WORKING && it.load == LoadPrescription.Autoregulated })
        // Opening + applying an unchanged straight setup must round-trip the legacy target exactly.
        assertEquals(3 to perSetSpec, SetSetupCodec.toLegacyTargetFallback(perSet))

        val fixedSpec = RoutineExerciseTargetSpec(
            metric = ExerciseTargetMetric.REPS,
            mode = TargetMode.FIXED,
            fixedValue = 5,
            perSetValues = emptyList()
        )
        val fixed = SetSetupCodec.fromLegacyTarget(setsCount = 4, targetSpec = fixedSpec)
        assertEquals(listOf(5, 5, 5, 5), fixed.sets.map { (it.reps as RepTarget.Fixed).reps })

        // Per-set list shorter than setsCount is resized (Set N copies Set N-1).
        val grown = SetSetupCodec.fromLegacyTarget(setsCount = 4, targetSpec = perSetSpec)
        assertEquals(listOf(10, 12, 8, 8), grown.sets.map { (it.reps as RepTarget.Fixed).reps })

        val noSpec = SetSetupCodec.fromLegacyTarget(setsCount = null, targetSpec = null)
        assertEquals(listOf(8, 8, 8), noSpec.sets.map { (it.reps as RepTarget.Fixed).reps })
    }

    @Test
    fun `advanced Top and Backoff round-trips through dr_setup and strips cleanly from notes`() {
        val setup = ExerciseSetSetup(
            pattern = SetPattern.TOP_AND_BACKOFF,
            sets = listOf(
                PrescribedSet(
                    id = "s1",
                    role = SetRole.WARM_UP,
                    reps = RepTarget.Fixed(12),
                    load = LoadPrescription.RelativeToTop(0.50),
                    restSec = 60
                ),
                PrescribedSet(
                    id = "s2",
                    role = SetRole.TOP,
                    reps = RepTarget.Range(6, 8),
                    load = LoadPrescription.Autoregulated,
                    effort = EffortTarget(rir = 0.0, beyondFailure = true),
                    tempo = TempoTarget(3, 1, "1", 0),
                    restSec = 180,
                    structuralModifier = StructuralModifier.PausedBouts(PausedBoutKind.REST_PAUSE, boutCount = 2, intraRestSec = 15),
                    executionTags = listOf(
                        ExecutionTag.ForcedReps(2),
                        ExecutionTag.Partials(4, RomZone.LENGTHENED)
                    )
                ),
                PrescribedSet(
                    id = "s3",
                    role = SetRole.BACK_OFF,
                    reps = RepTarget.Range(8, 10),
                    load = LoadPrescription.RelativeToTop(0.85, displayAsOffset = true),
                    effort = EffortTarget(rir = 1.0),
                    restSec = 150
                )
            )
        )
        val header = SetSetupCodec.encodeRoutineSetupHeader(setup)
        assertTrue(header.startsWith("[dr_setup=") && header.endsWith("]"))
        val combinedNotes = "$header\nSeat height #4, slow eccentric"
        assertEquals("Seat height #4, slow eccentric", RoutineTargetCodec.extractCleanNotes(combinedNotes))

        val decoded = SetSetupCodec.decodeRoutineSetupHeader(combinedNotes)
        assertNotNull(decoded)
        assertEquals(SetPattern.TOP_AND_BACKOFF, decoded!!.pattern)
        assertEquals(3, decoded.sets.size)
        assertEquals(SetRole.WARM_UP, decoded.sets[0].role)
        assertEquals(SetRole.TOP, decoded.sets[1].role)
        assertEquals(0.0, decoded.sets[1].effort?.rir ?: -1.0, 0.001)
        assertTrue(decoded.sets[1].effort?.beyondFailure == true)
        assertEquals("3-1-1-0", decoded.sets[1].tempo?.format())
        assertTrue(decoded.sets[1].structuralModifier is StructuralModifier.PausedBouts)
        assertEquals(2, decoded.sets[1].executionTags.size)
        assertEquals(0.85, (decoded.sets[2].load as LoadPrescription.RelativeToTop).factor, 0.001)
        assertTrue((decoded.sets[2].load as LoadPrescription.RelativeToTop).displayAsOffset)
    }

    @Test
    fun `daily routine encodes primary dr_setup and per-alternative ss override losslessly`() {
        val primaryEx = Exercise(id = 10L, name = "Neutral Grip Press Machine")
        val altInherited = Exercise(id = 11L, name = "Chest Press Machine")
        val altCustom = Exercise(id = 12L, name = "Dumbbell Press")
        val primarySetup = SetPatternScaffold.create(SetPattern.TOP_AND_BACKOFF)
        val customAltSetup = SetPatternScaffold.create(SetPattern.HEAVY_DUTY_HIT)

        val routine = DailyRoutine(
            id = 1L,
            title = "Upper Push",
            notes = "Hypertrophy focus",
            items = listOf(
                DailyRoutineItem.StandaloneExercise(
                    exerciseId = primaryEx.id,
                    exerciseName = primaryEx.name,
                    note = "Pin #6",
                    resolvedExercise = primaryEx,
                    setSetup = primarySetup,
                    alternatives = listOf(
                        DailyRoutineAlternative.StandaloneExercise(
                            exerciseId = altInherited.id,
                            exerciseName = altInherited.name,
                            resolvedExercise = altInherited,
                            setSetup = null // Inherited
                        ),
                        DailyRoutineAlternative.StandaloneExercise(
                            exerciseId = altCustom.id,
                            exerciseName = altCustom.name,
                            resolvedExercise = altCustom,
                            setSetup = customAltSetup // Custom
                        )
                    )
                )
            )
        )

        val rwb = DailyRoutineCodec.toRoutineWithBlocks(routine)
        val restored = DailyRoutineCodec.fromRoutineWithBlocks(
            rwb = rwb,
            availableBlocks = emptyList(),
            exercises = listOf(primaryEx, altInherited, altCustom)
        )
        val restoredItem = restored.items.single() as DailyRoutineItem.StandaloneExercise
        assertEquals("Pin #6", restoredItem.note)
        assertEquals(SetPattern.TOP_AND_BACKOFF, restoredItem.setSetup?.pattern)

        val alts = restoredItem.alternatives.filterIsInstance<DailyRoutineAlternative.StandaloneExercise>()
        assertEquals(2, alts.size)
        val effInherited = DailyRoutineCodec.resolveEffectiveExerciseAlternativeSetSetup(restoredItem, alts[0])
        assertTrue(effInherited.isInherited)
        assertEquals(SetPattern.TOP_AND_BACKOFF, effInherited.setSetup?.pattern)

        val effCustom = DailyRoutineCodec.resolveEffectiveExerciseAlternativeSetSetup(restoredItem, alts[1])
        assertFalse(effCustom.isInherited)
        assertEquals(SetPattern.HEAVY_DUTY_HIT, effCustom.setSetup?.pattern)
    }

    @Test
    fun `validator separates blocking errors from non-blocking warnings`() {
        val invalid = ExerciseSetSetup(
            pattern = SetPattern.TOP_AND_BACKOFF,
            sets = listOf(
                PrescribedSet("s1", SetRole.TOP, RepTarget.Range(10, 6)),
                PrescribedSet("s2", SetRole.BACK_OFF, RepTarget.Fixed(8), effort = EffortTarget(rir = 1.0, beyondFailure = true))
            )
        )
        val res = SetSetupValidator.validate(invalid)
        assertFalse(res.isValid)
        assertEquals(2, res.blockingErrors.size)

        val hitWithWave = SetPatternScaffold.create(SetPattern.HEAVY_DUTY_HIT)
        val warnRes = SetSetupValidator.validate(hitWithWave, waveIntervalSeconds = listOf(60, 60, 60))
        assertTrue(warnRes.isValid)
        assertTrue(warnRes.hasWaveOverrun)
    }

    @Test
    fun `load anchor resolver uses 3-tier fallback and rounding`() {
        val sets = SetPatternScaffold.create(SetPattern.TOP_AND_BACKOFF).sets
        // Tier 1: Logged Top Set at index 1 = 80 kg -> Back-off index 2 (-15%) = 67.5 kg
        val boSug = LoadAnchorResolver.resolveSuggestion(
            setIndex = 2,
            set = sets[2],
            allSets = sets,
            loggedWeights = listOf(null, 80.0, null, null),
            lastSessionTopWeight = 70.0
        )
        assertEquals(67.5, boSug!!.suggestedWeight!!, 0.001)
        assertEquals("Top Set", boSug.sourceLabel)

        // Tier 3: Pre-Top warm-up index 0 (50% Top) falls back to last session top weight = 70 kg -> 35 kg
        val wuSug = LoadAnchorResolver.resolveSuggestion(
            setIndex = 0,
            set = sets[0],
            allSets = sets,
            loggedWeights = listOf(null, null, null, null),
            lastSessionTopWeight = 70.0
        )
        assertEquals(35.0, wuSug!!.suggestedWeight!!, 0.001)
        assertEquals("Last session", wuSug.sourceLabel)
    }

    @Test
    fun `set analytics policy preserves tonnage while keeping average and PRs unpolluted`() {
        val wu = BlockSet(1, 1, 0, 1, reps = 12, weight = 40.0, isWarmup = true, notes = SetSetupCodec.encodeSetMetaHeader(LoggedSetMetadata(role = SetRole.WARM_UP)))
        val fd = BlockSet(2, 1, 1, 2, reps = 4, weight = 60.0, isWarmup = true, notes = SetSetupCodec.encodeSetMetaHeader(LoggedSetMetadata(role = SetRole.FEEDER)))
        val topFail = BlockSet(3, 1, 2, 3, reps = 8, weight = 100.0, isWarmup = false, isFailed = false, notes = SetSetupCodec.encodeSetMetaHeader(LoggedSetMetadata(role = SetRole.TOP, rir = 0.0)))
        val rp1 = BlockSet(4, 1, 3, 3, reps = 3, weight = 100.0, isWarmup = false, isFailed = false, notes = SetSetupCodec.encodeSetMetaHeader(LoggedSetMetadata(role = SetRole.TOP, subKind = "RP", subIndex = 1)))
        val drop1 = BlockSet(5, 1, 4, 3, reps = 6, weight = 60.0, isWarmup = false, isFailed = false, notes = SetSetupCodec.encodeSetMetaHeader(LoggedSetMetadata(role = SetRole.TOP, subKind = "DROP", subIndex = 1)))
        val bo = BlockSet(6, 1, 5, 4, reps = 10, weight = 80.0, isWarmup = false, isFailed = false, notes = SetSetupCodec.encodeSetMetaHeader(LoggedSetMetadata(role = SetRole.BACK_OFF, rir = 1.0)))
        val forced = BlockSet(7, 1, 6, 5, reps = 6, weight = 105.0, isWarmup = false, isFailed = false, notes = SetSetupCodec.encodeSetMetaHeader(LoggedSetMetadata(role = SetRole.TOP, rir = 0.0, tags = listOf("FORCED:+2"))))

        assertFalse(SetAnalyticsPolicy.isStraightPrEligible(wu))
        assertFalse(SetAnalyticsPolicy.isStraightPrEligible(fd))
        assertTrue(SetAnalyticsPolicy.isStraightPrEligible(topFail)) // RIR 0 remains PR eligible!
        assertFalse(SetAnalyticsPolicy.isStraightPrEligible(rp1))    // Extension sub-bout excluded
        assertFalse(SetAnalyticsPolicy.isStraightPrEligible(drop1))  // Drop step excluded
        assertTrue(SetAnalyticsPolicy.isStraightPrEligible(bo))
        assertFalse(SetAnalyticsPolicy.isStraightPrEligible(forced)) // Assisted forced reps excluded

        val perf = BlockPerformance(
            date = LocalDate.of(2026, 12, 22),
            sessionId = 1L,
            sessionTitle = "Push",
            block = SessionBlock(id = 1L, sessionId = 1L, position = 0, name = "Press", kind = BlockKind.STRENGTH, format = STANDALONE_EXERCISE_SESSION_FORMAT),
            sets = listOf(wu, fd, topFail, rp1, drop1, bo)
        )
        // Only primary working sets (100, 80) -> average = 90.0 (NOT diluted by 60 kg drop!)
        assertEquals(2, perf.workingSets.size)
        assertEquals(90.0, perf.average!!, 0.001)
        assertEquals(100.0, perf.top!!, 0.001)
        // Tonnage includes sub-bouts: (100*8) + (100*3) + (60*6) + (80*10) = 800 + 300 + 360 + 800 = 2260
        assertEquals(2260.0, perf.volume!!, 0.001)
    }

    @Test
    fun `ephemeral micro timer reducer handles start, tick, pause, resume, adjust, and skip`() {
        var st = MicroTimerReducer.start(MicroTimerMode.INTRA_PAUSE, "RP 1", 15, nowElapsedMillis = 1000L)
        assertTrue(st.isActive)
        assertEquals(15, st.remainingSecondsCeil)

        st = MicroTimerReducer.tick(st, nowElapsedMillis = 6000L)
        assertEquals(10, st.remainingSecondsCeil)

        st = MicroTimerReducer.togglePause(st, nowElapsedMillis = 6000L)
        assertTrue(st.isPaused)
        st = MicroTimerReducer.tick(st, nowElapsedMillis = 20000L)
        assertEquals(10, st.remainingSecondsCeil) // frozen while paused

        st = MicroTimerReducer.togglePause(st, nowElapsedMillis = 20000L)
        assertFalse(st.isPaused)
        st = MicroTimerReducer.adjustSeconds(st, deltaSeconds = 5, nowElapsedMillis = 20000L)
        assertEquals(15, st.remainingSecondsCeil)

        st = MicroTimerReducer.tick(st, nowElapsedMillis = 40000L)
        assertFalse(st.isActive)

        val skipped = MicroTimerReducer.skip()
        assertFalse(skipped.isActive)
    }

    @Test
    fun `set_meta preserves unknown role token and strips cleanly`() {
        val meta = LoggedSetMetadata(role = SetRole.BACK_OFF, rir = 1.0, subKind = "CLUSTER", subIndex = 2, tags = listOf("PARTIALS:+4:LENGTHENED"))
        val encoded = SetSetupCodec.encodeSetNotesWithMeta("Controlled tempo", meta)
        assertEquals("Controlled tempo", SetSetupCodec.stripSetMeta(encoded))
        val decoded = SetSetupCodec.decodeSetMeta(encoded)
        assertNotNull(decoded)
        assertEquals(SetRole.BACK_OFF, decoded!!.role)
        assertEquals(1.0, decoded.rir ?: -1.0, 0.001)
        assertEquals("CLUSTER", decoded.subKind)
        assertEquals(2, decoded.subIndex)
        assertEquals(listOf("PARTIALS:+4:LENGTHENED"), decoded.tags)
    }

    @Test
    fun `editing a session hydrates single-exercise set_meta blocks into structured cards with notes preserved`() {
        val press = Exercise(id = 10L, name = "Neutral Grip Press Machine")
        val topMeta = SetSetupCodec.encodeSetMetaHeader(LoggedSetMetadata(role = SetRole.TOP, rir = 0.0))
        val rpMeta = SetSetupCodec.encodeSetMetaHeader(
            LoggedSetMetadata(role = SetRole.TOP, subKind = "RP", subIndex = 1)
        )
        val session = SessionWithBlocks(
            session = Session(id = 50L, cycleId = 1L, date = LocalDate.of(2026, 12, 20), title = "HIT"),
            blocks = listOf(
                BlockWithSets(
                    block = SessionBlock(
                        id = 501L, sessionId = 50L, position = 0, name = press.name,
                        kind = BlockKind.STRENGTH, mainExerciseId = press.id,
                        format = STANDALONE_EXERCISE_SESSION_FORMAT
                    ),
                    sets = listOf(
                        BlockSet(blockId = 501L, position = 0, groupIndex = 1, reps = 8, weight = 60.0, notes = topMeta),
                        BlockSet(blockId = 501L, position = 1, groupIndex = 1, reps = 3, weight = 60.0, notes = rpMeta)
                    )
                ),
                BlockWithSets(
                    block = SessionBlock(
                        id = 502L, sessionId = 50L, position = 1, name = press.name,
                        kind = BlockKind.STRENGTH, mainExerciseId = press.id,
                        format = STANDALONE_EXERCISE_SESSION_FORMAT
                    ),
                    sets = listOf(
                        BlockSet(blockId = 502L, position = 0, reps = 8, weight = 50.0),
                        BlockSet(blockId = 502L, position = 1, reps = 8, weight = 50.0)
                    )
                )
            )
        )

        val hydrated = AvailableBlockCodec.hydrateSessionBlocksForEditor(
            session = session,
            availableBlocks = emptyList(),
            exercises = listOf(press),
            sessionRepMaxes = emptyList()
        )

        assertEquals(emptyList<Long>(), hydrated.residualLegacyBlocks.map { it.block.id })
        assertEquals(listOf(listOf(501L), listOf(502L)), hydrated.simplifiedBlocks.map { it.sourceBlockIds })
        val structuredSeed = hydrated.simplifiedBlocks[0].exercises.single()
        assertEquals(listOf(topMeta, rpMeta), structuredSeed.setNotes)
    }

    @Test
    fun `legacy block draft snapshot round-trips per-set notes carrying set_meta`() {
        val rpNotes = SetSetupCodec.encodeSetNotesWithMeta(
            "beltless",
            LoggedSetMetadata(role = SetRole.TOP, subKind = "RP", subIndex = 2)
        )
        val original = ActiveWorkoutDraftSnapshot(
            dateEpochDay = LocalDate.of(2026, 12, 20).toEpochDay(),
            legacyBlocks = listOf(
                ActiveLegacyBlockSnapshot(
                    name = "Neutral Grip Press Machine",
                    kind = BlockKind.STRENGTH.name,
                    sets = listOf(
                        ActiveLegacySetSnapshot(reps = "8", value = "60", group = "1"),
                        ActiveLegacySetSnapshot(reps = "3", value = "60", group = "1", notes = rpNotes)
                    )
                )
            )
        )

        val decoded = ActiveWorkoutDraftCodec.decode(ActiveWorkoutDraftCodec.encode(original))

        assertNotNull(decoded)
        assertEquals(original.legacyBlocks, decoded!!.legacyBlocks)
        val restoredNotes = decoded.legacyBlocks.single().sets[1].notes
        assertEquals("beltless", SetSetupCodec.stripSetMeta(restoredNotes))
        assertEquals("RP", SetSetupCodec.decodeSetMeta(restoredNotes)?.subKind)
        assertEquals("", decoded.legacyBlocks.single().sets[0].notes)
    }
}
