package com.fractanomics.crosstraining.data.model

import com.fractanomics.crosstraining.ui.draft.ActiveWorkoutDraftCodec
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

/** Kind of one recorded timer segment inside a logged session. */
enum class SessionTimingSegmentKind { WARMUP, STAGE, TRANSITION }

/** One ordered, merged run of active timer seconds (stage, warm-up or transition). */
data class SessionTimingSegment(
    val kind: SessionTimingSegmentKind,
    val label: String,
    val elapsedSeconds: Int,
    val sourceBlockKey: String? = null,
    val fromLabel: String? = null,
    val toLabel: String? = null
)

/** Final timing payload persisted on a saved [Session]. */
data class SessionTimingData(
    val startedAtEpochMillis: Long? = null,
    val endedAtEpochMillis: Long? = null,
    val durationSeconds: Int? = null,
    val segments: List<SessionTimingSegment> = emptyList()
) {
    val activeWorkSeconds: Int
        get() = segments.filter { it.kind != SessionTimingSegmentKind.TRANSITION }.sumOf { it.elapsedSeconds }
    val transitionSeconds: Int
        get() = segments.filter { it.kind == SessionTimingSegmentKind.TRANSITION }.sumOf { it.elapsedSeconds }
    val trackedTimerSeconds: Int get() = activeWorkSeconds + transitionSeconds
    val untrackedGapSeconds: Int
        get() = ((durationSeconds ?: 0) - trackedTimerSeconds).coerceAtLeast(0)
    val hasAnyTiming: Boolean
        get() = startedAtEpochMillis != null || endedAtEpochMillis != null ||
            (durationSeconds ?: 0) > 0 || segments.isNotEmpty()

    fun toBreakdownJson(): String? =
        if (segments.isEmpty()) null else SessionTimingCodec.encodeSegments(segments)

    companion object {
        fun fromSession(session: Session): SessionTimingData = SessionTimingData(
            startedAtEpochMillis = session.startedAtEpochMillis,
            endedAtEpochMillis = session.endedAtEpochMillis,
            durationSeconds = session.durationSeconds,
            segments = SessionTimingCodec.decodeSegments(session.timingBreakdownJson)
        )
    }
}

/** In-flight timing state of the active Log Session draft. */
data class ActiveSessionTimingDraft(
    val startedAtEpochMillis: Long? = null,
    val endedAtEpochMillis: Long? = null,
    val durationSeconds: Int? = null,
    val lastTimerActivityEpochMillis: Long? = null,
    val hasManualTimeOverride: Boolean = false,
    val segments: List<SessionTimingSegment> = emptyList()
) {
    val hasAnyTiming: Boolean
        get() = startedAtEpochMillis != null || endedAtEpochMillis != null ||
            (durationSeconds ?: 0) > 0 || segments.isNotEmpty()

    val trackedSeconds: Int get() = segments.sumOf { it.elapsedSeconds }
}

/** One second-resolution slice of active timer time reported by the timer engine. */
data class SessionTimingTick(
    val kind: SessionTimingSegmentKind,
    val label: String,
    val sourceBlockKey: String?,
    val fromLabel: String?,
    val toLabel: String?,
    val deltaSeconds: Int,
    val wallClockMillis: Long
)

sealed class SessionTimingValidationError(val message: String) {
    data object InvalidStartFormat : SessionTimingValidationError("Enter a valid 24h start time (HH:MM), e.g. 18:05.")
    data object InvalidEndFormat : SessionTimingValidationError("Enter a valid 24h end time (HH:MM), e.g. 18:57.")
    data object MissingEnd : SessionTimingValidationError("Provide an end time or clear the start time to log duration only.")
    data object MissingStart : SessionTimingValidationError("Provide a start time or clear the end time to log duration only.")
    data object EndBeforeStart : SessionTimingValidationError("End time must be after start time.")
    data object InvalidDuration : SessionTimingValidationError("Enter whole minutes (e.g. 45).")
    data object ZeroOrNegativeDuration : SessionTimingValidationError("Duration must be at least 1 minute.")
    data object ExceedsMaxDuration : SessionTimingValidationError("Duration cannot exceed 24 hours.")
}

sealed class ManualTimingResult {
    data class Valid(
        val startedAtEpochMillis: Long?,
        val endedAtEpochMillis: Long?,
        val durationSeconds: Int
    ) : ManualTimingResult()

    data class Invalid(val error: SessionTimingValidationError) : ManualTimingResult()
}

object SessionTimingRules {
    const val FORGOTTEN_SAVE_GAP_MILLIS: Long = 15L * 60L * 1000L
    const val MAX_DURATION_SECONDS: Int = 24 * 60 * 60

    /**
     * Applies one active tick. Returns [draft] unchanged for non-positive deltas.
     * The first tick anchors `startedAtEpochMillis` (preserving any prior manual start timestamp)
     * and releases any prior manual end/duration lock so the resumed timer tracks live.
     */
    fun recordActiveTick(draft: ActiveSessionTimingDraft, tick: SessionTimingTick): ActiveSessionTimingDraft {
        if (tick.deltaSeconds <= 0) return draft
        val started = draft.startedAtEpochMillis ?: (tick.wallClockMillis - tick.deltaSeconds * 1000L)
        val segments = draft.segments
        val last = segments.lastOrNull()
        val merged = if (last != null && sameSegment(last, tick)) {
            segments.dropLast(1) + last.copy(elapsedSeconds = last.elapsedSeconds + tick.deltaSeconds)
        } else {
            segments + SessionTimingSegment(
                kind = tick.kind,
                label = tick.label,
                elapsedSeconds = tick.deltaSeconds,
                sourceBlockKey = tick.sourceBlockKey,
                fromLabel = tick.fromLabel,
                toLabel = tick.toLabel
            )
        }
        return draft.copy(
            startedAtEpochMillis = started,
            endedAtEpochMillis = if (draft.hasManualTimeOverride) null else draft.endedAtEpochMillis,
            durationSeconds = if (draft.hasManualTimeOverride) null else draft.durationSeconds,
            lastTimerActivityEpochMillis = tick.wallClockMillis,
            hasManualTimeOverride = false,
            segments = merged
        )
    }

    private fun sameSegment(seg: SessionTimingSegment, tick: SessionTimingTick): Boolean {
        if (seg.kind != tick.kind) return false
        return when (tick.kind) {
            SessionTimingSegmentKind.TRANSITION ->
                seg.fromLabel == tick.fromLabel && seg.toLabel == tick.toLabel
            SessionTimingSegmentKind.WARMUP -> true
            SessionTimingSegmentKind.STAGE ->
                if (seg.sourceBlockKey != null || tick.sourceBlockKey != null) {
                    seg.sourceBlockKey == tick.sourceBlockKey
                } else {
                    seg.label.trim().equals(tick.label.trim(), ignoreCase = true)
                }
        }
    }

    fun shouldPromptForgottenSave(
        draft: ActiveSessionTimingDraft,
        nowMillis: Long,
        isTimerRunning: Boolean,
        zone: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        if (draft.hasManualTimeOverride || isTimerRunning) return false
        val started = draft.startedAtEpochMillis ?: return false
        val lastActivity = draft.lastTimerActivityEpochMillis ?: return false
        if (nowMillis - lastActivity > FORGOTTEN_SAVE_GAP_MILLIS) return true
        val startedDate = Instant.ofEpochMilli(started).atZone(zone).toLocalDate()
        val nowDate = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        return startedDate.isBefore(nowDate)
    }

    /**
     * Builds the persisted [SessionTimingData] at save time.
     * Manual overrides win; otherwise end = [chosenEndMillisOverride] ?: [nowMillis].
     */
    fun finalizeForSave(
        draft: ActiveSessionTimingDraft,
        nowMillis: Long,
        chosenEndMillisOverride: Long? = null
    ): SessionTimingData {
        val segments = draft.segments.filter { it.elapsedSeconds > 0 }
        if (draft.hasManualTimeOverride) {
            return SessionTimingData(
                startedAtEpochMillis = draft.startedAtEpochMillis,
                endedAtEpochMillis = draft.endedAtEpochMillis,
                durationSeconds = draft.durationSeconds?.coerceAtLeast(0),
                segments = segments
            )
        }
        val started = draft.startedAtEpochMillis
        if (started == null) {
            return SessionTimingData(
                durationSeconds = draft.durationSeconds?.coerceAtLeast(0),
                segments = segments
            )
        }
        val end = (chosenEndMillisOverride ?: nowMillis).coerceAtLeast(started)
        val wallSeconds = ((end - started) / 1000L).toInt().coerceAtLeast(0)
        return SessionTimingData(
            startedAtEpochMillis = started,
            endedAtEpochMillis = end,
            durationSeconds = maxOf(wallSeconds, segments.sumOf { it.elapsedSeconds }),
            segments = segments
        )
    }

    fun validateManualTimingEdit(
        startMillis: Long?,
        endMillis: Long?,
        durationSeconds: Int?
    ): SessionTimingValidationError? {
        if (startMillis != null && endMillis == null) return SessionTimingValidationError.MissingEnd
        if (startMillis == null && endMillis != null) return SessionTimingValidationError.MissingStart
        if (startMillis != null && endMillis != null) {
            if (endMillis <= startMillis) return SessionTimingValidationError.EndBeforeStart
            if ((endMillis - startMillis) / 1000L > MAX_DURATION_SECONDS) {
                return SessionTimingValidationError.ExceedsMaxDuration
            }
            return null
        }
        val d = durationSeconds ?: return SessionTimingValidationError.InvalidDuration
        if (d < 60) return SessionTimingValidationError.ZeroOrNegativeDuration
        if (d > MAX_DURATION_SECONDS) return SessionTimingValidationError.ExceedsMaxDuration
        return null
    }

    /** Parses `HH:MM` into minutes since midnight, or null when malformed. */
    fun parseClockMinutes(text: String): Int? {
        val m = Regex("""^([01]?\d|2[0-3]):([0-5]\d)$""").matchEntire(text.trim()) ?: return null
        return m.groupValues[1].toInt() * 60 + m.groupValues[2].toInt()
    }

    /** Resolves dialog text fields (clock span or duration-only minutes) into a validated result. */
    fun resolveManualTiming(
        startText: String,
        endText: String,
        durationMinutesText: String,
        baseDate: LocalDate,
        zone: ZoneId = ZoneId.systemDefault()
    ): ManualTimingResult {
        val hasStart = startText.isNotBlank()
        val hasEnd = endText.isNotBlank()
        if (hasStart || hasEnd) {
            val sMin = if (hasStart) parseClockMinutes(startText)
                ?: return ManualTimingResult.Invalid(SessionTimingValidationError.InvalidStartFormat) else null
            val eMin = if (hasEnd) parseClockMinutes(endText)
                ?: return ManualTimingResult.Invalid(SessionTimingValidationError.InvalidEndFormat) else null
            if (sMin != null && eMin == null) return ManualTimingResult.Invalid(SessionTimingValidationError.MissingEnd)
            if (sMin == null && eMin != null) return ManualTimingResult.Invalid(SessionTimingValidationError.MissingStart)
            val startMs = baseDate.atTime(LocalTime.of(sMin!! / 60, sMin % 60)).atZone(zone).toInstant().toEpochMilli()
            val endMs = baseDate.atTime(LocalTime.of(eMin!! / 60, eMin % 60)).atZone(zone).toInstant().toEpochMilli()
            validateManualTimingEdit(startMs, endMs, null)?.let { return ManualTimingResult.Invalid(it) }
            return ManualTimingResult.Valid(startMs, endMs, ((endMs - startMs) / 1000L).toInt())
        }
        val minutes = durationMinutesText.trim().toIntOrNull()
            ?: return ManualTimingResult.Invalid(SessionTimingValidationError.InvalidDuration)
        val seconds = minutes.toLong() * 60L
        if (seconds > MAX_DURATION_SECONDS) return ManualTimingResult.Invalid(SessionTimingValidationError.ExceedsMaxDuration)
        validateManualTimingEdit(null, null, seconds.toInt())?.let { return ManualTimingResult.Invalid(it) }
        return ManualTimingResult.Valid(null, null, seconds.toInt())
    }
}

object SessionTimingFormatter {
    fun formatTotalDuration(seconds: Int?): String {
        val s = seconds ?: return ""
        if (s <= 0) return "0m"
        if (s < 60) return "< 1m"
        val h = s / 3600
        val m = (s % 3600) / 60
        return if (h > 0) String.format(Locale.US, "%dh %02dm", h, m) else "${m}m"
    }

    fun formatClockTime(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val t = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalTime()
        return String.format(Locale.US, "%02d:%02d", t.hour, t.minute)
    }

    fun formatClockRange(start: Long?, end: Long?, zone: ZoneId = ZoneId.systemDefault()): String? {
        if (start == null || end == null) return null
        return "${formatClockTime(start, zone)}\u2013${formatClockTime(end, zone)}"
    }

    /** `52m · 18:05–18:57`, or `45m` for duration-only sessions. */
    fun formatSummary(timing: SessionTimingData, zone: ZoneId = ZoneId.systemDefault()): String? {
        val dur = timing.durationSeconds?.takeIf { it > 0 } ?: return null
        val range = formatClockRange(timing.startedAtEpochMillis, timing.endedAtEpochMillis, zone)
        val total = formatTotalDuration(dur)
        return if (range != null) "$total \u00B7 $range" else total
    }

    fun formatSegmentClock(seconds: Int): String {
        val s = seconds.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val r = s % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, r)
        else String.format(Locale.US, "%02d:%02d", m, r)
    }
}

/** Pure-Kotlin JSON codec for segment lists (never throws; corrupt input => empty list). */
object SessionTimingCodec {
    private const val VERSION = 1

    fun encodeSegments(segments: List<SessionTimingSegment>): String {
        val sb = StringBuilder(128)
        sb.append('{')
        ActiveWorkoutDraftCodec.writeKVInt(sb, "v", VERSION, first = true)
        ActiveWorkoutDraftCodec.writeKVRaw(sb, "segments") {
            ActiveWorkoutDraftCodec.writeArray(sb, segments) { writeSegment(sb, it) }
        }
        sb.append('}')
        return sb.toString()
    }

    fun decodeSegments(json: String?): List<SessionTimingSegment> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val root = ActiveWorkoutDraftCodec.parseJsonRoot(json) as? Map<*, *> ?: return emptyList()
            val list = root["segments"] as? List<*> ?: return emptyList()
            list.mapNotNull { (it as? Map<*, *>)?.let(::readSegment) }
        }.getOrDefault(emptyList())
    }

    /** True when [json] is non-blank but yields no readable segments. */
    fun isCorrupt(json: String?): Boolean = !json.isNullOrBlank() && decodeSegments(json).isEmpty()

    internal fun writeSegment(sb: StringBuilder, seg: SessionTimingSegment) {
        sb.append('{')
        ActiveWorkoutDraftCodec.writeKV(sb, "k", seg.kind.name, first = true)
        ActiveWorkoutDraftCodec.writeKV(sb, "l", seg.label)
        ActiveWorkoutDraftCodec.writeKVInt(sb, "s", seg.elapsedSeconds)
        seg.sourceBlockKey?.let { ActiveWorkoutDraftCodec.writeKV(sb, "b", it) }
        seg.fromLabel?.let { ActiveWorkoutDraftCodec.writeKV(sb, "f", it) }
        seg.toLabel?.let { ActiveWorkoutDraftCodec.writeKV(sb, "t", it) }
        sb.append('}')
    }

    internal fun readSegment(m: Map<*, *>): SessionTimingSegment? {
        val kind = runCatching { SessionTimingSegmentKind.valueOf(m["k"] as? String ?: return null) }
            .getOrNull() ?: return null
        val seconds = (m["s"] as? Number)?.toInt() ?: return null
        if (seconds < 0) return null
        return SessionTimingSegment(
            kind = kind,
            label = m["l"] as? String ?: "",
            elapsedSeconds = seconds,
            sourceBlockKey = m["b"] as? String,
            fromLabel = m["f"] as? String,
            toLabel = m["t"] as? String
        )
    }

    // --- Active draft (persisted inside ActiveWorkoutDraftSnapshot) ---------------

    internal fun writeDraft(sb: StringBuilder, d: ActiveSessionTimingDraft) {
        sb.append('{')
        ActiveWorkoutDraftCodec.writeKVRaw(sb, "startedAt", first = true) {
            ActiveWorkoutDraftCodec.writeNullableLong(sb, d.startedAtEpochMillis)
        }
        ActiveWorkoutDraftCodec.writeKVRaw(sb, "endedAt") {
            ActiveWorkoutDraftCodec.writeNullableLong(sb, d.endedAtEpochMillis)
        }
        ActiveWorkoutDraftCodec.writeKVRaw(sb, "durationSeconds") {
            ActiveWorkoutDraftCodec.writeNullableLong(sb, d.durationSeconds?.toLong())
        }
        ActiveWorkoutDraftCodec.writeKVRaw(sb, "lastActivity") {
            ActiveWorkoutDraftCodec.writeNullableLong(sb, d.lastTimerActivityEpochMillis)
        }
        ActiveWorkoutDraftCodec.writeKVRaw(sb, "manual") { sb.append(d.hasManualTimeOverride) }
        ActiveWorkoutDraftCodec.writeKVRaw(sb, "segments") {
            ActiveWorkoutDraftCodec.writeArray(sb, d.segments) { writeSegment(sb, it) }
        }
        sb.append('}')
    }

    internal fun readDraft(m: Map<*, *>): ActiveSessionTimingDraft = ActiveSessionTimingDraft(
        startedAtEpochMillis = (m["startedAt"] as? Number)?.toLong(),
        endedAtEpochMillis = (m["endedAt"] as? Number)?.toLong(),
        durationSeconds = (m["durationSeconds"] as? Number)?.toInt(),
        lastTimerActivityEpochMillis = (m["lastActivity"] as? Number)?.toLong(),
        hasManualTimeOverride = m["manual"] as? Boolean ?: false,
        segments = (m["segments"] as? List<*>)?.mapNotNull { (it as? Map<*, *>)?.let(::readSegment) }.orEmpty()
    )
}
