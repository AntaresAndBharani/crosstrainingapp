package com.fractanomics.crosstraining.data

import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.BlockSet
import com.fractanomics.crosstraining.data.model.Cycle
import com.fractanomics.crosstraining.data.model.CycleScheduleEntry
import com.fractanomics.crosstraining.data.model.CycleType
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.IsometricLog
import com.fractanomics.crosstraining.data.model.IsometricLogSource
import com.fractanomics.crosstraining.data.model.MetricType
import com.fractanomics.crosstraining.data.model.RepMax
import com.fractanomics.crosstraining.data.model.Routine
import com.fractanomics.crosstraining.data.model.RoutineBlock
import com.fractanomics.crosstraining.data.model.Session
import com.fractanomics.crosstraining.data.model.SessionBlock
import com.fractanomics.crosstraining.data.model.WeightEntry
import java.time.LocalDate

/** A full in-memory snapshot of the database used for export/import. */
data class BackupData(
    val cycles: List<Cycle> = emptyList(),
    val exercises: List<Exercise> = emptyList(),
    val routines: List<Routine> = emptyList(),
    val routineBlocks: List<RoutineBlock> = emptyList(),
    val sessions: List<Session> = emptyList(),
    val blocks: List<SessionBlock> = emptyList(),
    val sets: List<BlockSet> = emptyList(),
    val repMaxes: List<RepMax> = emptyList(),
    val weightEntries: List<WeightEntry> = emptyList(),
    val isometricLogs: List<IsometricLog> = emptyList(),
    val cycleScheduleEntries: List<CycleScheduleEntry> = emptyList()
)

/**
 * Serialises a [BackupData] to a single CSV file (and back). The file holds one
 * section per table, each marked by a `#table` line followed by a header row and
 * its data rows. Every value is RFC-4180 quoted, so the parser round-trips text
 * containing commas, quotes or newlines (e.g. session notes). IDs and foreign
 * keys are preserved so relationships survive a restore.
 */
object BackupCsv {

    private fun enc(s: String): String {
        val needsQuote = s.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        val escaped = s.replace("\"", "\"\"")
        return if (needsQuote) "\"$escaped\"" else escaped
    }

    private fun row(values: List<String>): String = values.joinToString(",", postfix = "\n") { enc(it) }

    private fun s(value: Long?): String = value?.toString() ?: ""
    private fun s(value: Int?): String = value?.toString() ?: ""
    private fun s(value: Double?): String = value?.toString() ?: ""
    private fun s(date: LocalDate?): String = date?.toEpochDay()?.toString() ?: ""
    private fun b(value: Boolean): String = if (value) "1" else "0"

    fun encode(data: BackupData): String {
        val sb = StringBuilder()
        sb.append("#crosstraining-backup-v6\n")

        sb.append("#cycles\n")
        sb.append(row(listOf("id", "name", "startDate", "endDate", "goal", "isActive", "type", "startingWeightKg", "targetWeightKg", "isBaselineAutoDerived")))
        data.cycles.forEach {
            sb.append(row(listOf(
                it.id.toString(), it.name, s(it.startDate), s(it.endDate), it.goal, b(it.isActive),
                it.type.name, s(it.startingWeightKg), s(it.targetWeightKg), b(it.isBaselineAutoDerived)
            )))
        }

        sb.append("#exercises\n")
        sb.append(row(listOf("id", "name", "category", "metricType", "unit", "tracksRepMax", "notes", "usesBodyWeight")))
        data.exercises.forEach {
            sb.append(row(listOf(
                it.id.toString(), it.name, it.category.name, it.metricType.name, it.unit,
                b(it.tracksRepMax), it.notes, b(it.usesBodyWeight)
            )))
        }

        sb.append("#routines\n")
        sb.append(row(listOf("id", "name", "mainExerciseId", "description", "defaultFormat")))
        data.routines.forEach {
            sb.append(row(listOf(
                it.id.toString(), it.name, s(it.mainExerciseId), it.description, it.defaultFormat
            )))
        }

        sb.append("#routineBlocks\n")
        sb.append(row(listOf("id", "routineId", "position", "name", "kind", "format", "setsCount", "targetRepsScheme", "exerciseIdsCsv", "notes", "section", "subBlock")))
        data.routineBlocks.forEach {
            sb.append(row(listOf(
                it.id.toString(), it.routineId.toString(), it.position.toString(), it.name,
                it.kind.name, it.format, it.setsCount.toString(), it.targetRepsScheme,
                it.exerciseIdsCsv, it.notes, it.section, it.subBlock
            )))
        }

        sb.append("#sessions\n")
        sb.append(row(listOf("id", "cycleId", "date", "title", "notes", "startedAtEpochMillis", "endedAtEpochMillis", "durationSeconds", "timingBreakdownJson", "dailyRoutineId")))
        data.sessions.forEach {
            sb.append(row(listOf(
                it.id.toString(), it.cycleId.toString(), s(it.date), it.title, it.notes,
                s(it.startedAtEpochMillis), s(it.endedAtEpochMillis), s(it.durationSeconds),
                it.timingBreakdownJson.orEmpty(), s(it.dailyRoutineId)
            )))
        }

        sb.append("#blocks\n")
        sb.append(row(listOf(
            "id", "sessionId", "position", "name", "kind", "format", "scheme",
            "mainExerciseId", "routineId", "description", "resultText", "resultValue", "notes",
            "section", "exerciseIdsCsv", "subBlock", "dailyRoutineId"
        )))
        data.blocks.forEach {
            sb.append(row(listOf(
                it.id.toString(), it.sessionId.toString(), it.position.toString(), it.name,
                it.kind.name, it.format, it.scheme, s(it.mainExerciseId), s(it.routineId),
                it.description, it.resultText, s(it.resultValue), it.notes,
                it.section, it.exerciseIdsCsv, it.subBlock, s(it.dailyRoutineId)
            )))
        }

        sb.append("#sets\n")
        sb.append(row(listOf(
            "id", "blockId", "position", "groupIndex", "reps", "weight", "metricValue",
            "isWarmup", "isFailed", "notes", "bodyWeightKgSnapshot", "bandMode", "bandLabel"
        )))
        data.sets.forEach {
            sb.append(row(listOf(
                it.id.toString(), it.blockId.toString(), it.position.toString(), s(it.groupIndex),
                it.reps.toString(), s(it.weight), s(it.metricValue), b(it.isWarmup), b(it.isFailed),
                it.notes, s(it.bodyWeightKgSnapshot), it.bandMode?.name.orEmpty(), it.bandLabel.orEmpty()
            )))
        }

        sb.append("#repMaxes\n")
        sb.append(row(listOf("id", "exerciseId", "reps", "weight", "date", "cycleId", "sessionId", "blockId")))
        data.repMaxes.forEach {
            sb.append(row(listOf(
                it.id.toString(), it.exerciseId.toString(), it.reps.toString(), it.weight.toString(),
                s(it.date), s(it.cycleId), s(it.sessionId), s(it.blockId)
            )))
        }

        sb.append("#weightEntries\n")
        sb.append(row(listOf("date", "weightKg", "notes", "updatedAtMillis", "deletedAtMillis")))
        data.weightEntries.forEach {
            sb.append(row(listOf(
                s(it.date), s(it.weightKg), it.notes, s(it.updatedAtMillis), s(it.deletedAtMillis)
            )))
        }

        sb.append("#isometricLogs\n")
        sb.append(row(listOf("id", "exerciseId", "completedAtMillis", "sourceType", "routineId", "updatedAtMillis", "deletedAtMillis")))
        data.isometricLogs.forEach {
            sb.append(row(listOf(
                it.id, it.exerciseId.toString(), it.completedAtMillis.toString(), it.sourceType,
                s(it.routineId), it.updatedAtMillis.toString(), s(it.deletedAtMillis)
            )))
        }

        // Optional v6 section (older decoders ignore unknown sections; older v6 files decode to empty).
        sb.append("#cycleScheduleEntries\n")
        sb.append(row(listOf("id", "cycleId", "dayOfWeek", "position", "routineId", "updatedAtMillis", "deletedAtMillis")))
        data.cycleScheduleEntries.forEach {
            sb.append(row(listOf(
                it.id, it.cycleId.toString(), it.dayOfWeek.toString(), it.position.toString(),
                it.routineId.toString(), it.updatedAtMillis.toString(), s(it.deletedAtMillis)
            )))
        }

        return sb.toString()
    }

    fun decode(text: String): BackupData {
        val records = parseCsv(text)
        val cycles = mutableListOf<Cycle>()
        val exercises = mutableListOf<Exercise>()
        val routines = mutableListOf<Routine>()
        val routineBlocks = mutableListOf<RoutineBlock>()
        val sessions = mutableListOf<Session>()
        val blocks = mutableListOf<SessionBlock>()
        val sets = mutableListOf<BlockSet>()
        val repMaxes = mutableListOf<RepMax>()
        val weightEntries = mutableListOf<WeightEntry>()
        val isometricLogs = mutableListOf<IsometricLog>()
        val cycleScheduleEntries = mutableListOf<CycleScheduleEntry>()

        var section = ""
        var skipHeader = false
        for (rec in records) {
            if (rec.isEmpty() || (rec.size == 1 && rec[0].isBlank())) continue
            val first = rec[0]
            if (first.startsWith("#")) {
                val name = first.removePrefix("#")
                if (name.startsWith("crosstraining-backup")) {
                    section = ""
                    skipHeader = false
                } else {
                    section = name
                    skipHeader = true // the next record is this table's header row
                }
                continue
            }
            if (skipHeader) { skipHeader = false; continue }
            when (section) {
                "cycles" -> {
                    val rawType = rec.str(6).trim()
                    val cycleType = when (rawType.uppercase()) {
                        "FAT_LOSS", "FAT_LOSS_BODYBUILDING" -> CycleType.FAT_LOSS_BODYBUILDING
                        "STRENGTH", "STRENGTH_WEIGHTLIFTING" -> CycleType.STRENGTH_WEIGHTLIFTING
                        else -> CycleType.STRENGTH_WEIGHTLIFTING
                    }
                    cycles += Cycle(
                        id = rec.lng(0),
                        name = rec.str(1),
                        startDate = rec.date(2) ?: LocalDate.now(),
                        endDate = rec.date(3),
                        goal = rec.str(4),
                        isActive = rec.str(5) == "1",
                        type = cycleType,
                        startingWeightKg = rec.dblOrNull(7),
                        targetWeightKg = rec.dblOrNull(8),
                        isBaselineAutoDerived = rec.str(9) == "1"
                    )
                }
                "exercises" -> exercises += Exercise(
                    id = rec.lng(0),
                    name = rec.str(1),
                    category = runCatching { ExerciseCategory.valueOf(rec.str(2)) }.getOrDefault(ExerciseCategory.OTHER),
                    metricType = runCatching { MetricType.valueOf(rec.str(3)) }.getOrDefault(MetricType.WEIGHT),
                    unit = rec.str(4),
                    tracksRepMax = rec.str(5) == "1",
                    notes = rec.str(6),
                    usesBodyWeight = rec.str(7) == "1"
                )
                "routines" -> routines += Routine(
                    id = rec.lng(0),
                    name = rec.str(1),
                    mainExerciseId = rec.lngOrNull(2),
                    description = rec.str(3),
                    defaultFormat = rec.str(4)
                )
                "routineBlocks" -> routineBlocks += RoutineBlock(
                    id = rec.lng(0),
                    routineId = rec.lng(1),
                    position = rec.int(2),
                    name = rec.str(3),
                    kind = runCatching { BlockKind.valueOf(rec.str(4)) }.getOrDefault(BlockKind.OTHER),
                    format = rec.str(5),
                    setsCount = rec.int(6),
                    targetRepsScheme = rec.str(7),
                    exerciseIdsCsv = rec.str(8),
                    notes = rec.str(9),
                    section = rec.str(10),
                    subBlock = rec.str(11)
                )
                "sessions" -> sessions += Session(
                    id = rec.lng(0),
                    cycleId = rec.lng(1),
                    date = rec.date(2) ?: LocalDate.now(),
                    title = rec.str(3),
                    notes = rec.str(4),
                    startedAtEpochMillis = rec.lngOrNull(5),
                    endedAtEpochMillis = rec.lngOrNull(6),
                    durationSeconds = rec.intOrNull(7),
                    timingBreakdownJson = rec.str(8).ifEmpty { null },
                    dailyRoutineId = rec.lngOrNull(9)
                )
                "blocks" -> blocks += SessionBlock(
                    id = rec.lng(0),
                    sessionId = rec.lng(1),
                    position = rec.int(2),
                    name = rec.str(3),
                    kind = runCatching { BlockKind.valueOf(rec.str(4)) }.getOrDefault(BlockKind.OTHER),
                    format = rec.str(5),
                    scheme = rec.str(6),
                    mainExerciseId = rec.lngOrNull(7),
                    routineId = rec.lngOrNull(8),
                    description = rec.str(9),
                    resultText = rec.str(10),
                    resultValue = rec.dblOrNull(11),
                    notes = rec.str(12),
                    section = rec.str(13),
                    exerciseIdsCsv = rec.str(14),
                    subBlock = rec.str(15),
                    dailyRoutineId = rec.lngOrNull(16)
                )
                "sets" -> sets += BlockSet(
                    id = rec.lng(0),
                    blockId = rec.lng(1),
                    position = rec.int(2),
                    groupIndex = rec.intOrNull(3),
                    reps = rec.int(4),
                    weight = rec.dblOrNull(5),
                    metricValue = rec.dblOrNull(6),
                    isWarmup = rec.str(7) == "1",
                    isFailed = rec.str(8) == "1",
                    notes = rec.str(9),
                    bodyWeightKgSnapshot = rec.dblOrNull(10)?.takeIf { it.isFinite() && it >= 0.0 },
                    bandMode = com.fractanomics.crosstraining.data.model.BandModifierMode.fromToken(rec.str(11)),
                    bandLabel = rec.str(12).ifBlank { null }?.let {
                        com.fractanomics.crosstraining.data.analytics.BodyweightLoadAnalytics.sanitizeBandLabel(it)
                    }
                )
                "repMaxes" -> repMaxes += RepMax(
                    id = rec.lng(0),
                    exerciseId = rec.lng(1),
                    reps = rec.int(2),
                    weight = rec.dbl(3),
                    date = rec.date(4) ?: LocalDate.now(),
                    cycleId = rec.lngOrNull(5),
                    sessionId = rec.lngOrNull(6),
                    blockId = rec.lngOrNull(7)
                )
                "weightEntries" -> {
                    val entryDate = rec.date(0)
                    if (entryDate != null) {
                        weightEntries += WeightEntry(
                            date = entryDate,
                            weightKg = rec.dbl(1),
                            notes = rec.str(2),
                            updatedAtMillis = rec.lng(3),
                            deletedAtMillis = rec.lngOrNull(4)
                        )
                    }
                }
                "isometricLogs" -> {
                    val logId = rec.str(0)
                    val exId = rec.lng(1)
                    val completedAt = rec.lng(2)
                    if (logId.isNotEmpty() && exId > 0L && completedAt > 0L) {
                        val rawSource = rec.str(3).uppercase()
                        val source = if (rawSource == IsometricLogSource.ROUTINE) {
                            IsometricLogSource.ROUTINE
                        } else {
                            IsometricLogSource.STANDALONE
                        }
                        isometricLogs += IsometricLog(
                            id = logId,
                            exerciseId = exId,
                            completedAtMillis = completedAt,
                            sourceType = source,
                            routineId = rec.lngOrNull(4),
                            updatedAtMillis = rec.lngOrNull(5) ?: completedAt,
                            deletedAtMillis = rec.lngOrNull(6)
                        )
                    }
                }
                "cycleScheduleEntries" -> {
                    val entryId = rec.str(0)
                    val cycleId = rec.lng(1)
                    val dayOfWeek = rec.int(2)
                    val routineId = rec.lng(4)
                    if (entryId.isNotEmpty() && cycleId > 0L && dayOfWeek in 1..7 && routineId > 0L) {
                        cycleScheduleEntries += CycleScheduleEntry(
                            id = entryId,
                            cycleId = cycleId,
                            dayOfWeek = dayOfWeek,
                            position = rec.int(3).coerceAtLeast(0),
                            routineId = routineId,
                            updatedAtMillis = rec.lngOrNull(5) ?: 0L,
                            deletedAtMillis = rec.lngOrNull(6)
                        )
                    }
                }
            }
        }
        return BackupData(cycles, exercises, routines, routineBlocks, sessions, blocks, sets, repMaxes, weightEntries, isometricLogs, cycleScheduleEntries)
    }

    // --- field accessors (tolerant of short rows) -----------------------------
    private fun List<String>.str(i: Int): String = getOrNull(i)?.trim() ?: ""
    private fun List<String>.lng(i: Int): Long = str(i).toLongOrNull() ?: 0L
    private fun List<String>.lngOrNull(i: Int): Long? = str(i).toLongOrNull()
    private fun List<String>.int(i: Int): Int = str(i).toIntOrNull() ?: 0
    private fun List<String>.intOrNull(i: Int): Int? = str(i).toIntOrNull()
    private fun List<String>.dbl(i: Int): Double = str(i).toDoubleOrNull() ?: 0.0
    private fun List<String>.dblOrNull(i: Int): Double? = str(i).toDoubleOrNull()
    private fun List<String>.date(i: Int): LocalDate? =
        str(i).toLongOrNull()?.let { LocalDate.ofEpochDay(it) }

    /** Minimal RFC-4180 CSV tokenizer returning records of fields. */
    private fun parseCsv(text: String): List<List<String>> {
        val records = ArrayList<List<String>>()
        var fields = ArrayList<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        val n = text.length
        var sawAny = false

        fun endField() { fields.add(field.toString()); field.setLength(0) }
        fun endRecord() { endField(); records.add(fields); fields = ArrayList(); sawAny = false }

        while (i < n) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < n && text[i + 1] == '"') { field.append('"'); i += 2 }
                    else { inQuotes = false; i++ }
                } else { field.append(c); i++ }
            } else when (c) {
                '"' -> { inQuotes = true; sawAny = true; i++ }
                ',' -> { endField(); sawAny = true; i++ }
                '\r' -> i++
                '\n' -> { endRecord(); i++ }
                else -> { field.append(c); sawAny = true; i++ }
            }
        }
        if (sawAny || field.isNotEmpty() || fields.isNotEmpty()) endRecord()
        return records
    }
}
