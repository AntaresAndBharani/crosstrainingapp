package com.fractanomics.crosstraining.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class SessionTimingTest {

    private val t0 = 1_796_576_700_000L // arbitrary anchor

    private fun tick(
        kind: SessionTimingSegmentKind,
        label: String,
        wallClockMillis: Long,
        sourceBlockKey: String? = null,
        fromLabel: String? = null,
        toLabel: String? = null,
        deltaSeconds: Int = 1
    ) = SessionTimingTick(
        kind = kind,
        label = label,
        sourceBlockKey = sourceBlockKey,
        fromLabel = fromLabel,
        toLabel = toLabel,
        deltaSeconds = deltaSeconds,
        wallClockMillis = wallClockMillis
    )

    @Test
    fun `recordActiveTick merges back-to-back matching segments and appends transitions`() {
        var draft = ActiveSessionTimingDraft()
        // 3s warm-up
        draft = SessionTimingRules.recordActiveTick(draft, tick(SessionTimingSegmentKind.WARMUP, "Warm-up", t0 + 1_000, "__workout_warmup__"))
        draft = SessionTimingRules.recordActiveTick(draft, tick(SessionTimingSegmentKind.WARMUP, "Warm-up", t0 + 2_000, "__workout_warmup__"))
        draft = SessionTimingRules.recordActiveTick(draft, tick(SessionTimingSegmentKind.WARMUP, "Warm-up", t0 + 3_000, "__workout_warmup__"))
        // 2s transition
        draft = SessionTimingRules.recordActiveTick(draft, tick(SessionTimingSegmentKind.TRANSITION, "Warm-up \u2192 Snatch", t0 + 4_000, null, "Warm-up", "Snatch"))
        draft = SessionTimingRules.recordActiveTick(draft, tick(SessionTimingSegmentKind.TRANSITION, "Warm-up \u2192 Snatch", t0 + 5_000, null, "Warm-up", "Snatch"))
        // 2s Snatch, then Squat, then Snatch again (non-adjacent re-run appends)
        draft = SessionTimingRules.recordActiveTick(draft, tick(SessionTimingSegmentKind.STAGE, "Snatch", t0 + 6_000, "b1"))
        draft = SessionTimingRules.recordActiveTick(draft, tick(SessionTimingSegmentKind.STAGE, "Snatch", t0 + 7_000, "b1"))
        draft = SessionTimingRules.recordActiveTick(draft, tick(SessionTimingSegmentKind.STAGE, "Back Squat", t0 + 8_000, "b2"))
        draft = SessionTimingRules.recordActiveTick(draft, tick(SessionTimingSegmentKind.STAGE, "Snatch", t0 + 9_000, "b1"))

        assertEquals(t0, draft.startedAtEpochMillis)
        assertEquals(t0 + 9_000, draft.lastTimerActivityEpochMillis)
        assertEquals(5, draft.segments.size)
        assertEquals(3, draft.segments[0].elapsedSeconds)
        assertEquals(SessionTimingSegmentKind.WARMUP, draft.segments[0].kind)
        assertEquals(2, draft.segments[1].elapsedSeconds)
        assertEquals(SessionTimingSegmentKind.TRANSITION, draft.segments[1].kind)
        assertEquals(2, draft.segments[2].elapsedSeconds)
        assertEquals(1, draft.segments[3].elapsedSeconds)
        assertEquals(1, draft.segments[4].elapsedSeconds)
        assertEquals(9, draft.trackedSeconds)
    }

    @Test
    fun `shouldPromptForgottenSave respects 15m boundary, running timer and manual override`() {
        val draft = ActiveSessionTimingDraft(
            startedAtEpochMillis = t0,
            lastTimerActivityEpochMillis = t0 + 600_000L
        )
        val last = draft.lastTimerActivityEpochMillis!!
        val fifteenMin = 15L * 60L * 1000L

        // Explicit zone: the cross-midnight branch must not depend on the host time zone.
        val utc = ZoneOffset.UTC
        assertFalse(SessionTimingRules.shouldPromptForgottenSave(draft, last + fifteenMin, isTimerRunning = false, zone = utc))
        assertTrue(SessionTimingRules.shouldPromptForgottenSave(draft, last + fifteenMin + 1L, isTimerRunning = false, zone = utc))
        assertFalse(SessionTimingRules.shouldPromptForgottenSave(draft, last + fifteenMin + 60_000L, isTimerRunning = true, zone = utc))
        assertFalse(
            SessionTimingRules.shouldPromptForgottenSave(
                draft.copy(hasManualTimeOverride = true),
                last + fifteenMin + 60_000L,
                isTimerRunning = false,
                zone = utc
            )
        )

        // Cross-day save within 15m still prompts when paused/finished and not manually overridden
        val nightStart = LocalDate.of(2026, 12, 6).atTime(23, 55).toInstant(ZoneOffset.UTC).toEpochMilli()
        val morningNow = LocalDate.of(2026, 12, 7).atTime(0, 5).toInstant(ZoneOffset.UTC).toEpochMilli()
        val nightDraft = ActiveSessionTimingDraft(
            startedAtEpochMillis = nightStart,
            lastTimerActivityEpochMillis = morningNow - 60_000L
        )
        assertTrue(
            SessionTimingRules.shouldPromptForgottenSave(
                nightDraft,
                morningNow,
                isTimerRunning = false,
                zone = ZoneOffset.UTC
            )
        )
        assertFalse(
            SessionTimingRules.shouldPromptForgottenSave(
                nightDraft,
                morningNow,
                isTimerRunning = true,
                zone = ZoneOffset.UTC
            )
        )
    }

    @Test
    fun `recordActiveTick after manual override clears end-duration lock and preserves start`() {
        val manualOnlyDuration = ActiveSessionTimingDraft(
            durationSeconds = 600,
            hasManualTimeOverride = true
        )
        val afterFirstTick = SessionTimingRules.recordActiveTick(
            manualOnlyDuration,
            tick(SessionTimingSegmentKind.STAGE, "Clean", t0 + 1_000L, "blk-1")
        )
        assertFalse(afterFirstTick.hasManualTimeOverride)
        assertEquals(t0, afterFirstTick.startedAtEpochMillis)
        assertNull(afterFirstTick.endedAtEpochMillis)
        assertNull(afterFirstTick.durationSeconds)

        val customStart = t0 - 300_000L
        val manualWithStart = ActiveSessionTimingDraft(
            startedAtEpochMillis = customStart,
            endedAtEpochMillis = t0,
            durationSeconds = 300,
            lastTimerActivityEpochMillis = t0,
            hasManualTimeOverride = true,
            segments = listOf(SessionTimingSegment(SessionTimingSegmentKind.STAGE, "Snatch", 60, "blk-0"))
        )
        val resumed = SessionTimingRules.recordActiveTick(
            manualWithStart,
            tick(SessionTimingSegmentKind.STAGE, "Snatch", t0 + 120_000L, "blk-0")
        )
        assertFalse(resumed.hasManualTimeOverride)
        assertEquals(customStart, resumed.startedAtEpochMillis)
        assertNull(resumed.endedAtEpochMillis)
        assertNull(resumed.durationSeconds)
        val saved = SessionTimingRules.finalizeForSave(resumed, nowMillis = t0 + 120_000L)
        assertEquals(customStart, saved.startedAtEpochMillis)
        assertEquals(t0 + 120_000L, saved.endedAtEpochMillis)
        assertEquals(420, saved.durationSeconds)
    }

    @Test
    fun `finalizeForSave drops 0s segments, uses override end, and enforces duration at least tracked`() {
        val draft = ActiveSessionTimingDraft(
            startedAtEpochMillis = t0,
            lastTimerActivityEpochMillis = t0 + 30_000L,
            segments = listOf(
                SessionTimingSegment(SessionTimingSegmentKind.STAGE, "Snatch", 25, "b1"),
                SessionTimingSegment(SessionTimingSegmentKind.STAGE, "Empty", 0, "b2")
            )
        )
        val finalized = SessionTimingRules.finalizeForSave(draft, nowMillis = t0 + 2_000_000L, chosenEndMillisOverride = t0 + 10_000L)
        assertEquals(1, finalized.segments.size)
        assertEquals("Snatch", finalized.segments.single().label)
        assertEquals(t0 + 10_000L, finalized.endedAtEpochMillis)
        assertEquals(25, finalized.durationSeconds)
        assertEquals(0, finalized.untrackedGapSeconds)

        val manual = draft.copy(
            hasManualTimeOverride = true,
            startedAtEpochMillis = null,
            endedAtEpochMillis = null,
            durationSeconds = 2700
        )
        val manualFinal = SessionTimingRules.finalizeForSave(manual, nowMillis = t0 + 5_000_000L)
        assertNull(manualFinal.startedAtEpochMillis)
        assertNull(manualFinal.endedAtEpochMillis)
        assertEquals(2700, manualFinal.durationSeconds)
    }

    @Test
    fun `resolveManualTiming validates clock spans and duration-only inputs`() {
        val date = LocalDate.of(2026, 12, 6)
        val okClock = SessionTimingRules.resolveManualTiming("18:05", "18:57", "", date, ZoneOffset.UTC)
        assertTrue(okClock is ManualTimingResult.Valid)
        assertEquals(52 * 60, (okClock as ManualTimingResult.Valid).durationSeconds)

        val okDur = SessionTimingRules.resolveManualTiming("", "", "45", date, ZoneOffset.UTC)
        assertTrue(okDur is ManualTimingResult.Valid)
        assertNull((okDur as ManualTimingResult.Valid).startedAtEpochMillis)
        assertEquals(45 * 60, okDur.durationSeconds)

        val endBeforeStart = SessionTimingRules.resolveManualTiming("18:05", "17:45", "", date, ZoneOffset.UTC)
        assertEquals(SessionTimingValidationError.EndBeforeStart, (endBeforeStart as ManualTimingResult.Invalid).error)

        val zeroDur = SessionTimingRules.resolveManualTiming("", "", "0", date, ZoneOffset.UTC)
        assertEquals(SessionTimingValidationError.ZeroOrNegativeDuration, (zeroDur as ManualTimingResult.Invalid).error)

        val tooLong = SessionTimingRules.resolveManualTiming("", "", "1441", date, ZoneOffset.UTC)
        assertEquals(SessionTimingValidationError.ExceedsMaxDuration, (tooLong as ManualTimingResult.Invalid).error)

        val badTime = SessionTimingRules.resolveManualTiming("25:00", "18:00", "", date, ZoneOffset.UTC)
        assertEquals(SessionTimingValidationError.InvalidStartFormat, (badTime as ManualTimingResult.Invalid).error)
    }

    @Test
    fun `SessionTimingCodec round-trips segments and recovers safely on corrupt json`() {
        val segments = listOf(
            SessionTimingSegment(SessionTimingSegmentKind.WARMUP, "Warm-up", 900, "__workout_warmup__"),
            SessionTimingSegment(SessionTimingSegmentKind.TRANSITION, "Warm-up \u2192 \"Snatch\"", 60, null, "Warm-up", "\"Snatch\""),
            SessionTimingSegment(SessionTimingSegmentKind.STAGE, "Snatch, Complex", 1080, "blk-1")
        )
        val encoded = SessionTimingCodec.encodeSegments(segments)
        val decoded = SessionTimingCodec.decodeSegments(encoded)
        assertEquals(segments, decoded)
        assertFalse(SessionTimingCodec.isCorrupt(encoded))
        assertFalse(SessionTimingCodec.isCorrupt(null))
        assertFalse(SessionTimingCodec.isCorrupt("   "))

        assertTrue(SessionTimingCodec.decodeSegments("{bad_json").isEmpty())
        assertTrue(SessionTimingCodec.isCorrupt("{bad_json"))
        assertNotNull(SessionTimingFormatter.formatSummary(SessionTimingData(t0, t0 + 3120_000L, 3120, segments), ZoneOffset.UTC))
    }
}
