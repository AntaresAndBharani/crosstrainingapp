package com.fractanomics.crosstraining.data

import androidx.sqlite.db.SupportSQLiteDatabase
import com.fractanomics.crosstraining.data.dao.ExerciseDao
import com.fractanomics.crosstraining.data.dao.RoutineDao
import com.fractanomics.crosstraining.data.model.BlockKind
import com.fractanomics.crosstraining.data.model.Exercise
import com.fractanomics.crosstraining.data.model.ExerciseCategory
import com.fractanomics.crosstraining.data.model.Routine
import com.fractanomics.crosstraining.data.model.RoutineBlock
import com.fractanomics.crosstraining.data.model.RoutineWithBlocks
import com.fractanomics.crosstraining.util.DAILY_ROUTINE_EXERCISE_ITEM_FORMAT
import com.fractanomics.crosstraining.util.DAILY_ROUTINE_FORMAT
import com.fractanomics.crosstraining.util.DailyRoutineCodec

/**
 * Seeds the bundled Foot Strength starter Daily Routines using the exact
 * [DailyRoutineCodec] persisted encoding so they decode like user-built routines.
 */
object FootRehabStarterRoutines {

    /** Builds the persisted block for a plain (no target / no set setup) exercise slot. */
    fun buildBlock(routineId: Long, position: Int, exerciseName: String, exerciseId: Long): RoutineBlock =
        RoutineBlock(
            routineId = routineId,
            position = position,
            name = exerciseName,
            kind = BlockKind.STRENGTH,
            format = DAILY_ROUTINE_EXERCISE_ITEM_FORMAT,
            setsCount = 1,
            targetRepsScheme = "",
            exerciseIdsCsv = exerciseId.toString(),
            notes = DailyRoutineCodec.encodeExerciseItemHeader(exerciseId, exerciseName),
            section = "",
            subBlock = ""
        )

    /**
     * True when [rwb] is an *unmodified* bundled starter Daily Routine. It must have the exact
     * starter name, description and Daily Routine format, and each block must be exactly what
     * [buildBlock] produces, in an in-order subsequence of the spec's exercises (a subsequence
     * because seeding skips catalog names that collide with a non-Foot-Rehab exercise).
     *
     * Cloud upload treats a routine list made only of unmodified starters as locally empty, so a
     * fresh install can never overwrite the user's remote routines backup with just the two
     * starters. Any user edit (rename, description, block add/remove/reorder/target) makes the
     * routine count as user data again, so the edit still syncs.
     */
    fun isBundledStarter(rwb: RoutineWithBlocks): Boolean {
        val routine = rwb.routine
        if (!routine.defaultFormat.equals(DAILY_ROUTINE_FORMAT, ignoreCase = true)) return false
        val spec = FootRehabCatalog.starterRoutines.firstOrNull { it.name == routine.name } ?: return false
        if (routine.description != spec.description) return false
        val blocks = rwb.blocks.sortedBy { it.position }
        if (blocks.isEmpty()) return false
        val specNames = spec.exerciseSlugs.mapNotNull { FootRehabCatalog.findBySlug(it)?.name }
        var cursor = 0
        blocks.forEachIndexed { idx, b ->
            val exId = b.exerciseIdsCsv.toLongOrNull() ?: return false
            val expected = buildBlock(routine.id, idx, b.name, exId)
            if (b.copy(id = 0) != expected.copy(id = 0)) return false
            while (cursor < specNames.size && specNames[cursor] != b.name) cursor++
            if (cursor == specNames.size) return false
            cursor++
        }
        return true
    }

    /** DAO-based seeding for fresh installs and forced reseeds. Idempotent by routine name. */
    suspend fun seed(exerciseDao: ExerciseDao, routineDao: RoutineDao) {
        val byName: Map<String, Exercise> = exerciseDao.getAllOnce().associateBy { it.name }
        val existing = routineDao.getAllOnce().map { it.name }.toSet()
        for (spec in FootRehabCatalog.starterRoutines) {
            if (spec.name in existing) continue
            val exercises = spec.exerciseSlugs.mapNotNull { slug ->
                val meta = FootRehabCatalog.findBySlug(slug) ?: return@mapNotNull null
                byName[meta.name]?.takeIf { it.category == ExerciseCategory.FOOT_REHAB }
            }
            if (exercises.isEmpty()) continue
            val routineId = routineDao.insert(
                Routine(
                    name = spec.name,
                    mainExerciseId = exercises.first().id,
                    description = spec.description,
                    defaultFormat = DAILY_ROUTINE_FORMAT
                )
            )
            routineDao.insertBlocks(
                exercises.mapIndexed { idx, ex -> buildBlock(routineId, idx, ex.name, ex.id) }
            )
        }
    }

    /**
     * Raw-SQL seeding for Room migrations (exercises + starter routines). Idempotent by exercise
     * name (`INSERT OR IGNORE` on the unique name index) and by starter routine name.
     *
     * v15→v16 seeds the full catalog (defaults). v16→v17 passes only the v17 additions
     * ([FootRehabCatalog.v17AddedSlugs] / [FootRehabCatalog.v17AddedStarterNames]). Exercise and
     * routine deletes are hard deletes, so re-seeding the full catalog would bring back
     * original exercises or starters the user removed on v16.
     */
    fun seedForMigration(
        db: SupportSQLiteDatabase,
        entries: List<FootRehabMetadata> = FootRehabCatalog.entries,
        starters: List<StarterFootRehabRoutineSpec> = FootRehabCatalog.starterRoutines
    ) {
        val insertExercise = """
            INSERT OR IGNORE INTO `exercises` (`name`, `category`, `metricType`, `unit`, `tracksRepMax`, `notes`, `usesBodyWeight`)
            VALUES (?, ?, ?, ?, ?, ?, ?)
        """.trimIndent()
        for (meta in entries) {
            db.execSQL(
                insertExercise,
                arrayOf(
                    meta.name,
                    ExerciseCategory.FOOT_REHAB.name,
                    meta.metricType.name,
                    meta.metricType.defaultUnit,
                    0,
                    meta.cueText,
                    0
                )
            )
        }
        for (spec in starters) {
            val alreadyThere = db.query(
                "SELECT COUNT(*) FROM `routines` WHERE `name` = ? AND `defaultFormat` = ?",
                arrayOf(spec.name, DAILY_ROUTINE_FORMAT)
            ).use { c -> c.moveToFirst() && c.getInt(0) > 0 }
            if (alreadyThere) continue
            val resolved = spec.exerciseSlugs.mapNotNull { slug ->
                val meta = FootRehabCatalog.findBySlug(slug) ?: return@mapNotNull null
                val id = db.query(
                    "SELECT `id` FROM `exercises` WHERE `name` = ? AND `category` = ? LIMIT 1",
                    arrayOf(meta.name, ExerciseCategory.FOOT_REHAB.name)
                ).use { c -> if (c.moveToFirst()) c.getLong(0) else null }
                id?.let { meta.name to it }
            }
            if (resolved.isEmpty()) continue
            db.execSQL(
                "INSERT INTO `routines` (`name`, `mainExerciseId`, `description`, `defaultFormat`) VALUES (?, ?, ?, ?)",
                arrayOf<Any?>(spec.name, resolved.first().second, spec.description, DAILY_ROUTINE_FORMAT)
            )
            val routineId = db.query("SELECT last_insert_rowid()").use { c ->
                c.moveToFirst()
                c.getLong(0)
            }
            resolved.forEachIndexed { idx, (name, exId) ->
                val b = buildBlock(routineId, idx, name, exId)
                db.execSQL(
                    """
                    INSERT INTO `routine_blocks`
                    (`routineId`, `position`, `name`, `kind`, `format`, `setsCount`, `targetRepsScheme`, `exerciseIdsCsv`, `notes`, `section`, `subBlock`)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """.trimIndent(),
                    arrayOf<Any?>(
                        b.routineId, b.position, b.name, b.kind.name, b.format, b.setsCount,
                        b.targetRepsScheme, b.exerciseIdsCsv, b.notes, b.section, b.subBlock
                    )
                )
            }
        }
    }
}
