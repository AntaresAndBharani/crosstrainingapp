package com.fractanomics.crosstraining.ui.timer

import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.ui.draft.ActiveWorkoutDraftCodec
import com.fractanomics.crosstraining.ui.draft.LibraryDraftCodec
import com.fractanomics.crosstraining.ui.draft.LibraryDraftsSnapshot
import com.fractanomics.crosstraining.ui.draft.RoutineDraftSnapshot
import com.fractanomics.crosstraining.ui.draft.toActiveSnapshot
import com.fractanomics.crosstraining.ui.draft.toDailyRoutineItem
import com.fractanomics.crosstraining.ui.screens.LoadedAvailableBlockState
import com.fractanomics.crosstraining.ui.screens.SessionItemKind
import com.fractanomics.crosstraining.ui.screens.buildSessionTimerBlockEntries
import com.fractanomics.crosstraining.ui.screens.isDailyRoutineTimerSpecValid
import com.fractanomics.crosstraining.util.AvailableBlock
import com.fractanomics.crosstraining.util.AvailableBlockExercise
import com.fractanomics.crosstraining.util.DailyRoutine
import com.fractanomics.crosstraining.util.DailyRoutineAlternative
import com.fractanomics.crosstraining.util.DailyRoutineCodec
import com.fractanomics.crosstraining.util.DailyRoutineItem
import com.fractanomics.crosstraining.util.DailyRoutineTimerSpec
import com.fractanomics.crosstraining.util.RoutineTargetCodec
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveTimerFeatureTest {

    private val defaultWave = listOf(150, 180, 180, 180, 210, 210, 210, 240, 240, 240)
    private val legacyWaveV1 = listOf(150, 180, 180, 180, 210, 210, 210, 210, 240, 240)

    private val exClean = Exercise(1L, "Clean", ExerciseCategory.BARBELL, MetricType.WEIGHT)
    private val exJerk = Exercise(2L, "Jerk", ExerciseCategory.BARBELL, MetricType.WEIGHT)
    private val exSquat = Exercise(3L, "Back Squat", ExerciseCategory.BARBELL, MetricType.WEIGHT)
    private val exFrontSquat = Exercise(4L, "Front Squat", ExerciseCategory.BARBELL, MetricType.WEIGHT)

    private val complexA = AvailableBlock(
        id = 10L,
        title = "Clean + Jerk",
        instructions = "Smooth pull",
        exercises = listOf(
            AvailableBlockExercise(1L, "Clean", true),
            AvailableBlockExercise(2L, "Jerk", true)
        ),
        trackedPrs = emptyList()
    )
    private val complexB = AvailableBlock(
        id = 20L,
        title = "Alt Complex",
        instructions = "",
        exercises = listOf(AvailableBlockExercise(4L, "Front Squat", true)),
        trackedPrs = emptyList()
    )

    @Test
    fun `DailyRoutineTimerSpec resize truncates and repeats last`() {
        assertEquals(listOf(150, 180, 180), DailyRoutineTimerSpec.resize(defaultWave, 3))
        assertEquals(
            defaultWave + listOf(240, 240),
            DailyRoutineTimerSpec.resize(defaultWave, 12)
        )
        assertEquals(240, DailyRoutineTimerSpec(defaultWave).intervalForRound(15))
        assertEquals(150, DailyRoutineTimerSpec(defaultWave).intervalForRound(1))
        assertTrue(DailyRoutineTimerSpec(defaultWave).isValid())
        assertFalse(DailyRoutineTimerSpec(listOf(15, 180)).isValid())
        assertFalse(DailyRoutineTimerSpec(listOf(180, 601)).isValid())
        assertFalse(isDailyRoutineTimerSpecValid(DailyRoutineTimerSpec(listOf(10))))
        assertTrue(isDailyRoutineTimerSpecValid(null))
    }

    @Test
    fun `dr_timer codec round-trips primary and alternative waves and strips from clean notes`() {
        val altWave = DailyRoutineTimerSpec(listOf(120, 150, 180))
        val primaryWave = DailyRoutineTimerSpec(defaultWave)
        val routine = DailyRoutine(
            id = 1L,
            title = "Olympic Day",
            notes = "Warm up well",
            items = listOf(
                DailyRoutineItem.BlockRef(
                    blockId = complexA.id,
                    blockTitle = complexA.title,
                    resolvedBlock = complexA,
                    timerSpec = primaryWave,
                    alternatives = listOf(
                        DailyRoutineAlternative.BlockRef(
                            blockId = complexB.id,
                            blockTitle = complexB.title,
                            resolvedBlock = complexB,
                            timerSpec = altWave
                        )
                    )
                ),
                DailyRoutineItem.StandaloneExercise(
                    exerciseId = exSquat.id,
                    exerciseName = exSquat.name,
                    note = "Keep chest up",
                    resolvedExercise = exSquat,
                    timerSpec = DailyRoutineTimerSpec(listOf(150, 180, 210))
                )
            )
        )

        val rwb = DailyRoutineCodec.toRoutineWithBlocks(routine)
        assertTrue(rwb.blocks[0].notes.contains("[dr_timer=wave:150.180.180.180.210.210.210.240.240.240]"))
        assertEquals("", RoutineTargetCodec.extractCleanNotes(rwb.blocks[0].notes))
        assertEquals("Keep chest up", RoutineTargetCodec.extractCleanNotes(rwb.blocks[1].notes))

        val decoded = DailyRoutineCodec.fromRoutineWithBlocks(
            rwb = rwb,
            availableBlocks = listOf(complexA, complexB),
            exercises = listOf(exClean, exJerk, exSquat, exFrontSquat)
        )
        assertEquals(primaryWave, decoded.items[0].timerSpec)
        assertEquals(altWave, decoded.items[0].alternatives.first().timerSpec)
        assertEquals(DailyRoutineTimerSpec(listOf(150, 180, 210)), decoded.items[1].timerSpec)
        assertEquals("Keep chest up", (decoded.items[1] as DailyRoutineItem.StandaloneExercise).note)

        val promoted = DailyRoutineCodec.promoteAlternativeToPrimary(decoded.items[0], 0)
        assertEquals(altWave, promoted.timerSpec)
        assertEquals(primaryWave, promoted.alternatives.first().timerSpec)
    }

    @Test
    fun `decodeTimerHeader safely rejects malformed or out-of-range tokens`() {
        assertNull(DailyRoutineCodec.decodeTimerHeader("[dr_timer=flat:180]"))
        assertNull(DailyRoutineCodec.decodeTimerHeader("[dr_timer=wave:]"))
        assertNull(DailyRoutineCodec.decodeTimerHeader("[dr_timer=wave:150.abc]"))
        assertNull(DailyRoutineCodec.decodeTimerHeader("[dr_timer=wave:10.180]"))
        assertNull(DailyRoutineCodec.decodeTimerHeader("[dr_timer=wave:180.999]"))
        assertNull(DailyRoutineCodec.decodeTimerHeader(null))
        assertEquals(
            DailyRoutineTimerSpec(listOf(30, 600)),
            DailyRoutineCodec.decodeTimerHeader("[dr_timer=wave:30.600]")
        )
    }

    @Test
    fun `dr_alts tm rejects whole wave on non-numeric or out-of-range entries matching mcp-server`() {
        fun altsNotes(tmJson: String): String {
            val json = """[{"t":"B","id":20,"n":"Alt Complex","tm":$tmJson}]"""
            val b64 = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString(json.toByteArray(Charsets.UTF_8))
            return "[dr_alts=$b64]"
        }
        assertEquals(
            DailyRoutineTimerSpec(listOf(120, 150)),
            DailyRoutineCodec.decodeRawAlternativesHeader(altsNotes("[120,150]")).single().timerSpec
        )
        // A non-numeric token must not silently shorten the wave to [120, 150].
        assertNull(DailyRoutineCodec.decodeRawAlternativesHeader(altsNotes("""[120,"x",150]""")).single().timerSpec)
        assertNull(DailyRoutineCodec.decodeRawAlternativesHeader(altsNotes("[120,601]")).single().timerSpec)
        assertNull(DailyRoutineCodec.decodeRawAlternativesHeader(altsNotes("[]")).single().timerSpec)
    }

    @Test
    fun `LibraryDraftCodec and ActiveWorkoutDraftCodec round-trip waveTimerSeconds`() {
        val item = DailyRoutineItem.BlockRef(
            blockId = complexA.id,
            blockTitle = complexA.title,
            resolvedBlock = complexA,
            timerSpec = DailyRoutineTimerSpec(defaultWave),
            alternatives = listOf(
                DailyRoutineAlternative.StandaloneExercise(
                    exerciseId = exFrontSquat.id,
                    exerciseName = exFrontSquat.name,
                    resolvedExercise = exFrontSquat,
                    timerSpec = DailyRoutineTimerSpec(listOf(120, 150))
                )
            )
        )
        val snap = item.toActiveSnapshot()
        val libDraft = LibraryDraftsSnapshot(
            routineDraft = RoutineDraftSnapshot(
                editingRoutineId = 7L,
                title = "Wave Draft",
                items = listOf(snap),
                originalItems = listOf(snap)
            )
        )
        val encoded = LibraryDraftCodec.encode(libDraft)
        val decoded = LibraryDraftCodec.decode(encoded)
        assertNotNull(decoded)
        val restored = decoded!!.routineDraft!!.items.single().toDailyRoutineItem(
            availableBlocks = listOf(complexA),
            exercises = listOf(exFrontSquat)
        )
        assertEquals(defaultWave, restored.timerSpec?.waveIntervalSeconds)
        assertEquals(listOf(120, 150), restored.alternatives.single().timerSpec?.waveIntervalSeconds)

        val sb = StringBuilder()
        ActiveWorkoutDraftCodec.writeRoutineItem(sb, snap)
        val parsed = ActiveWorkoutDraftCodec.parseJsonRoot(sb.toString()) as Map<*, *>
        assertEquals(defaultWave, ActiveWorkoutDraftCodec.readRoutineItem(parsed).waveTimerSeconds)
    }

    @Test
    fun `buildSessionTimerBlockEntries resolves live routine edits, fallback, and swap rule`() {
        val initialPrimary = DailyRoutineItem.BlockRef(
            blockId = complexA.id,
            blockTitle = complexA.title,
            resolvedBlock = complexA,
            timerSpec = DailyRoutineTimerSpec(listOf(150, 180, 210))
        )
        val state = LoadedAvailableBlockState(
            block = complexA,
            exerciseStates = emptyList(),
            initialTrackedPrs = emptyList(),
            itemKind = SessionItemKind.BLOCK,
            sourceRoutineItem = initialPrimary,
            initialSourceDailyRoutineId = 99L,
            initialOriginDailyRoutineId = 99L
        )
        val editedRoutine = DailyRoutine(
            id = 99L,
            title = "Edited Mid-Workout",
            notes = "",
            items = listOf(
                initialPrimary.copy(
                    timerSpec = DailyRoutineTimerSpec(listOf(165, 195, 225)),
                    alternatives = listOf(
                        DailyRoutineAlternative.BlockRef(
                            blockId = complexB.id,
                            blockTitle = complexB.title,
                            resolvedBlock = complexB,
                            timerSpec = DailyRoutineTimerSpec(listOf(120, 120))
                        )
                    )
                )
            )
        )

        val liveEntries = buildSessionTimerBlockEntries(listOf(state), emptyList(), listOf(editedRoutine))
        assertEquals(listOf(165, 195, 225), liveEntries.single().waveIntervalSeconds)

        val fallbackEntries = buildSessionTimerBlockEntries(listOf(state), emptyList(), emptyList())
        assertEquals(listOf(150, 180, 210), fallbackEntries.single().waveIntervalSeconds)

        val swapKey = "alt:${DailyRoutineCodec.alternativeIdentityKey(editedRoutine.items.single().alternatives.single())}"
        val swappedState = LoadedAvailableBlockState(
            block = complexB,
            exerciseStates = emptyList(),
            initialTrackedPrs = emptyList(),
            itemKind = SessionItemKind.BLOCK,
            sourceRoutineItem = initialPrimary,
            initialSourceDailyRoutineId = 99L,
            initialOriginDailyRoutineId = 99L,
            initialActiveSwapOptionKey = swapKey
        )
        val altWaveEntries = buildSessionTimerBlockEntries(listOf(swappedState), emptyList(), listOf(editedRoutine))
        assertEquals(listOf(120, 120), altWaveEntries.single().waveIntervalSeconds)

        // Ad-hoc swap key inherits primary wave rather than falsely matching an alternative
        val adhocSwappedState = LoadedAvailableBlockState(
            block = complexB,
            exerciseStates = emptyList(),
            initialTrackedPrs = emptyList(),
            itemKind = SessionItemKind.BLOCK,
            sourceRoutineItem = initialPrimary,
            initialSourceDailyRoutineId = 99L,
            initialOriginDailyRoutineId = 99L,
            initialActiveSwapOptionKey = "adhoc:${DailyRoutineCodec.alternativeIdentityKey(editedRoutine.items.single().alternatives.single())}"
        )
        val adhocEntries = buildSessionTimerBlockEntries(listOf(adhocSwappedState), emptyList(), listOf(editedRoutine))
        assertEquals(listOf(165, 195, 225), adhocEntries.single().waveIntervalSeconds)

        val routineAltNoWave = editedRoutine.copy(
            items = listOf(
                (editedRoutine.items.single() as DailyRoutineItem.BlockRef).copy(
                    alternatives = listOf(
                        DailyRoutineAlternative.BlockRef(
                            blockId = complexB.id,
                            blockTitle = complexB.title,
                            resolvedBlock = complexB,
                            timerSpec = null
                        )
                    )
                )
            )
        )
        val inheritPrimaryEntries = buildSessionTimerBlockEntries(listOf(swappedState), emptyList(), listOf(routineAltNoWave))
        assertEquals(listOf(165, 195, 225), inheritPrimaryEntries.single().waveIntervalSeconds)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `TimerEngine advances, rewinds, shifts future wave rounds, and computes real ETA`() = runTest {
        val wave = listOf(150, 180, 210)
        val queue = WorkoutTimerQueueBuilder.buildFromAnchor(
            entries = listOf(
                SessionTimerBlockEntry("b1", 0, "Complex Wave", defaultSetCount = 4, waveIntervalSeconds = wave)
            ),
            anchorIndex = 0
        )!!
        // Extra round 4 repeats last (210s): 150 + 180 + 210 + 210 = 750s
        assertEquals(750, queue.startingConfig.stageTotalSeconds())
        assertEquals(750, WorkoutTimerQueueBuilder.calculateQueueTotalSeconds(queue.startingConfig, queue.queuedStages))

        val nowMs = 1_000_000L
        val preStartEta = WorkoutFinishEtaResolver.resolvePreStartEta(
            startingConfig = queue.startingConfig.copy(prepCountdownSeconds = 0),
            queuedStages = queue.queuedStages,
            lastRoutineDurationSeconds = null,
            sessionStartedAtEpochMillis = null,
            nowMillis = nowMs
        )
        assertEquals(nowMs + 750_000L, preStartEta?.timerFinishEpochMillis)

        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val engine = TimerEngine(context = null, coroutineDispatcher = dispatcher)
        try {
            engine.configure(queue.startingConfig.copy(prepCountdownSeconds = 0))
            engine.start()
            val r1 = engine.snapshot.value
            assertEquals(1, r1.currentRound)
            assertEquals(150, r1.roundTotalSeconds)
            assertEquals(750, r1.totalSecondsRemaining)
            assertEquals("Round 02:30 • Next: 03:00", ContinuousTimerUiResolver.formatSecondaryClockHint(r1))
            assertEquals("Complex Wave • Wave EMOM 02:30→03:30 × 4", ContinuousTimerUiResolver.formatCompactModeSummary(queue.startingConfig))

            // Shift remaining rounds (R2..R4) by +15s -> 195, 225, 225 (current R1 stays 150!)
            engine.adjustRemainingRoundsDuration(15)
            val r1Shifted = engine.snapshot.value
            assertEquals(150, r1Shifted.roundTotalSeconds)
            assertEquals(15, r1Shifted.remainingRoundsDurationOverrideSeconds)
            assertEquals(150 + 195 + 225 + 225, r1Shifted.totalSecondsRemaining)
            assertEquals("Round 02:30 • Next: 03:15", ContinuousTimerUiResolver.formatSecondaryClockHint(r1Shifted))
            assertEquals("+15s shift", ContinuousTimerUiResolver.formatRemainingOverrideDelta(15, 180, isWaveShift = true))

            // Verify saturation clamping: pushing past 30s floor stops at minUsefulDelta (-180s) with no debt
            engine.adjustRemainingRoundsDuration(-500)
            assertEquals(-180, engine.snapshot.value.remainingRoundsDurationOverrideSeconds)
            engine.adjustRemainingRoundsDuration(-15)
            assertEquals(-180, engine.snapshot.value.remainingRoundsDurationOverrideSeconds)

            // Restore +15s shift cleanly via reset + +15
            engine.resetRemainingRoundsDuration()
            engine.adjustRemainingRoundsDuration(15)

            // Advance to R2 -> 195s, then R3 -> 225s, then rewind to R2 -> 195s
            engine.skipRound()
            assertEquals(2, engine.snapshot.value.currentRound)
            assertEquals(195, engine.snapshot.value.roundTotalSeconds)
            engine.skipRound()
            assertEquals(3, engine.snapshot.value.currentRound)
            assertEquals(225, engine.snapshot.value.roundTotalSeconds)
            engine.previousRound()
            assertEquals(2, engine.snapshot.value.currentRound)
            assertEquals(195, engine.snapshot.value.roundTotalSeconds)

            // Reset shift returns future rounds (R3=210, R4=210) to baseline wave; active R2 countdown (195) stays untouched
            engine.resetRemainingRoundsDuration()
            assertNull(engine.snapshot.value.remainingRoundsDurationOverrideSeconds)
            assertEquals(195 + 210 + 210, engine.snapshot.value.totalSecondsRemaining)

            // Flat EMOM block remains unchanged at 180s/round
            val flatQueue = WorkoutTimerQueueBuilder.buildFromAnchor(
                entries = listOf(SessionTimerBlockEntry("b2", 0, "Flat Block", defaultSetCount = 3)),
                anchorIndex = 0
            )!!
            assertFalse(flatQueue.startingConfig.isWaveEmom)
            assertEquals(540, flatQueue.startingConfig.stageTotalSeconds())
        } finally {
            engine.release()
        }
    }

    @Test
    fun `DEFAULT_WAVE uses 3 sets per step and 9 sets total 30m00s`() {
        assertEquals(
            listOf(150, 180, 180, 180, 210, 210, 210, 240, 240, 240),
            DailyRoutineTimerSpec.DEFAULT_WAVE
        )
        val nineSets = DailyRoutineTimerSpec.defaultFor(9).waveIntervalSeconds
        assertEquals(listOf(150, 180, 180, 180, 210, 210, 210, 240, 240), nineSets)
        assertEquals(240, nineSets[7]) // Set 8 is 4:00
        assertEquals(1800, nineSets.sum()) // 30:00 total
    }

    @Test
    fun `migrateLegacyDefaultV1OrNull migrates 8, 9, 10, 12-set legacy defaults and leaves others untouched`() {
        assertEquals(
            listOf(150, 180, 180, 180, 210, 210, 210, 240),
            DailyRoutineTimerSpec.migrateLegacyDefaultV1OrNull(DailyRoutineTimerSpec.resize(legacyWaveV1, 8))
        )
        assertEquals(
            listOf(150, 180, 180, 180, 210, 210, 210, 240, 240),
            DailyRoutineTimerSpec.migrateLegacyDefaultV1OrNull(DailyRoutineTimerSpec.resize(legacyWaveV1, 9))
        )
        assertEquals(
            defaultWave,
            DailyRoutineTimerSpec.migrateLegacyDefaultV1OrNull(legacyWaveV1)
        )
        assertEquals(
            defaultWave + listOf(240, 240),
            DailyRoutineTimerSpec.migrateLegacyDefaultV1OrNull(DailyRoutineTimerSpec.resize(legacyWaveV1, 12))
        )

        // Shorter prefixes (<= 7) are identical between V1 and V2
        assertNull(DailyRoutineTimerSpec.migrateLegacyDefaultV1OrNull(DailyRoutineTimerSpec.resize(legacyWaveV1, 7)))
        // Already-correct V2 waves stay untouched (idempotent)
        assertNull(DailyRoutineTimerSpec.migrateLegacyDefaultV1OrNull(defaultWave))
        assertNull(DailyRoutineTimerSpec.migrateLegacyDefaultV1OrNull(DailyRoutineTimerSpec.resize(defaultWave, 9)))
        // Custom waves stay untouched
        assertNull(DailyRoutineTimerSpec.migrateLegacyDefaultV1OrNull(listOf(150, 180, 180, 180, 210, 210, 210, 210, 255)))
        assertNull(DailyRoutineTimerSpec.migrateLegacyDefaultV1OrNull(listOf(120, 150, 180, 180, 210, 210, 210, 210, 240)))
    }

    @Test
    fun `migrateLegacyWaveDefaultInNotes rewrites primary header and dr_alts tm preserving other data`() {
        val altLegacy9 = DailyRoutineTimerSpec.resize(legacyWaveV1, 9)
        val altCustom = listOf(120, 150, 180, 180, 210, 210, 210, 210, 255)
        val altsJson = """[{"t":"B","id":20,"n":"Alt Legacy","x":"keep","tm":[${altLegacy9.joinToString(",")}]},{"t":"E","id":4,"n":"Alt Custom","tm":[${altCustom.joinToString(",")}]}]"""
        val altsB64 = java.util.Base64.getUrlEncoder().withoutPadding()
            .encodeToString(altsJson.toByteArray(Charsets.UTF_8))
        val rawNotes = """
            [rb_v2=REPS:FIXED:9]
            [dr_item=BLOCK:id=10:name=Snatch]
            [dr_alts=$altsB64]
            [dr_timer=wave:${altLegacy9.joinToString(".")}]
            Keep hips low
        """.trimIndent()

        val migrated = DailyRoutineCodec.migrateLegacyWaveDefaultInNotes(rawNotes)
        assertNotNull(migrated)
        assertEquals(
            DailyRoutineTimerSpec(listOf(150, 180, 180, 180, 210, 210, 210, 240, 240)),
            DailyRoutineCodec.decodeTimerHeader(migrated)
        )
        val decodedAlts = DailyRoutineCodec.decodeRawAlternativesHeader(migrated)
        assertEquals(2, decodedAlts.size)
        assertEquals(
            DailyRoutineTimerSpec(listOf(150, 180, 180, 180, 210, 210, 210, 240, 240)),
            decodedAlts[0].timerSpec
        )
        assertEquals(DailyRoutineTimerSpec(altCustom), decodedAlts[1].timerSpec)
        // Unknown key inside dr_alts payload is preserved verbatim
        val migratedAltsMatch = Regex("""\[dr_alts=([^\]]*)]""").find(migrated!!)!!
        val migratedAltsJson = String(java.util.Base64.getUrlDecoder().decode(migratedAltsMatch.groupValues[1]), Charsets.UTF_8)
        assertTrue(migratedAltsJson.contains(""""x":"keep""""))
        assertEquals("Keep hips low", RoutineTargetCodec.extractCleanNotes(migrated))
        assertTrue(migrated.contains("[rb_v2=REPS:FIXED:9]"))
        assertTrue(migrated.contains("[dr_item=BLOCK:id=10:name=Snatch]"))

        // Second pass returns null (idempotent)
        assertNull(DailyRoutineCodec.migrateLegacyWaveDefaultInNotes(migrated))
        // Non-integer float and out-of-range Long tokens do not falsely match legacy ints
        val floatAltsJson = """[{"t":"B","id":20,"n":"Float","tm":[150,180,180,180,210,210,210,210.5,240]}]"""
        val floatB64 = java.util.Base64.getUrlEncoder().withoutPadding()
            .encodeToString(floatAltsJson.toByteArray(Charsets.UTF_8))
        assertNull(DailyRoutineCodec.migrateLegacyWaveDefaultInNotes("[dr_alts=$floatB64]"))
        val overflowAltsJson = """[{"t":"B","id":20,"n":"Overflow","tm":[4294967446,180,180,180,210,210,210,210,240]}]"""
        val overflowB64 = java.util.Base64.getUrlEncoder().withoutPadding()
            .encodeToString(overflowAltsJson.toByteArray(Charsets.UTF_8))
        assertNull(DailyRoutineCodec.migrateLegacyWaveDefaultInNotes("[dr_alts=$overflowB64]"))
        // Blank / unrelated notes return null
        assertNull(DailyRoutineCodec.migrateLegacyWaveDefaultInNotes(""))
        assertNull(DailyRoutineCodec.migrateLegacyWaveDefaultInNotes(null))
        assertNull(DailyRoutineCodec.migrateLegacyWaveDefaultInNotes("Plain coaching note"))
    }

    @Test
    fun `LibraryDraftsSnapshot migrateLegacyWaveDefaultV1 updates items, originalItems, and alternatives`() {
        val legacy9 = DailyRoutineTimerSpec.resize(legacyWaveV1, 9)
        val expected9 = DailyRoutineTimerSpec.resize(defaultWave, 9)
        val customWave = listOf(150, 180, 180, 180, 210, 210, 210, 210, 255)
        val itemWithLegacyAlt = DailyRoutineItem.BlockRef(
            blockId = complexA.id,
            blockTitle = complexA.title,
            resolvedBlock = complexA,
            timerSpec = DailyRoutineTimerSpec(legacy9),
            alternatives = listOf(
                DailyRoutineAlternative.BlockRef(
                    blockId = complexB.id,
                    blockTitle = complexB.title,
                    resolvedBlock = complexB,
                    timerSpec = DailyRoutineTimerSpec(legacyWaveV1)
                )
            )
        ).toActiveSnapshot()
        val itemCustom = DailyRoutineItem.StandaloneExercise(
            exerciseId = exSquat.id,
            exerciseName = exSquat.name,
            resolvedExercise = exSquat,
            timerSpec = DailyRoutineTimerSpec(customWave)
        ).toActiveSnapshot()

        val draft = LibraryDraftsSnapshot(
            routineDraft = RoutineDraftSnapshot(
                editingRoutineId = 5L,
                title = "Snatch Wave",
                originalItems = listOf(itemWithLegacyAlt),
                items = listOf(itemWithLegacyAlt, itemCustom)
            )
        )
        val (migrated, changed) = draft.migrateLegacyWaveDefaultV1()
        assertTrue(changed)
        assertEquals(expected9, migrated.routineDraft!!.originalItems[0].waveTimerSeconds)
        assertEquals(defaultWave, migrated.routineDraft!!.originalItems[0].alternatives[0].waveTimerSeconds)
        assertEquals(expected9, migrated.routineDraft!!.items[0].waveTimerSeconds)
        assertEquals(defaultWave, migrated.routineDraft!!.items[0].alternatives[0].waveTimerSeconds)
        assertEquals(customWave, migrated.routineDraft!!.items[1].waveTimerSeconds)

        // Second pass reports no changes
        val (secondPass, secondChanged) = migrated.migrateLegacyWaveDefaultV1()
        assertFalse(secondChanged)
        assertEquals(migrated, secondPass)

        // Preserves dirty state when user edited S8 on items relative to legacy originalItems
        val userEdited = itemWithLegacyAlt.copy(
            waveTimerSeconds = listOf(150, 180, 180, 180, 210, 210, 210, 195, 240)
        )
        val dirtyDraft = LibraryDraftsSnapshot(
            routineDraft = RoutineDraftSnapshot(
                editingRoutineId = 6L,
                title = "Dirty Wave",
                originalItems = listOf(itemWithLegacyAlt),
                items = listOf(userEdited)
            )
        )
        val (dirtyMigrated, dirtyChanged) = dirtyDraft.migrateLegacyWaveDefaultV1()
        assertTrue(dirtyChanged)
        assertEquals(expected9, dirtyMigrated.routineDraft!!.originalItems[0].waveTimerSeconds)
        assertEquals(userEdited.waveTimerSeconds, dirtyMigrated.routineDraft!!.items[0].waveTimerSeconds)
        assertTrue(dirtyMigrated.routineDraft!!.hasUnsavedChanges())
    }
}
