import { z } from "zod";
import {
  DR_SETUP_HEADER_LINE_REGEX,
  SET_META_HEADER_LINE_REGEX,
  ExerciseSetSetupSchema,
  LoggedSetMetadataSchema,
  makeExerciseSetSetupSchema,
  makeLoggedSetMetadataSchema,
  isAdvancedSetSetup,
  encodeRoutineSetSetupHeader,
  decodeRoutineSetSetupHeader,
  encodeSetMetaHeader,
  decodeSetMeta,
  stripSetMeta,
  encodeSetNotesWithMeta,
  isSubBoutMeta,
  isWarmupOrFeederMeta,
  type ExerciseSetSetupDto,
  type LoggedSetMetadataDto,
} from "./set-setup.js";

export {
  ExerciseSetSetupSchema,
  LoggedSetMetadataSchema,
  isAdvancedSetSetup,
  encodeRoutineSetSetupHeader,
  decodeRoutineSetSetupHeader,
  encodeSetMetaHeader,
  decodeSetMeta,
  stripSetMeta,
  encodeSetNotesWithMeta,
  isSubBoutMeta,
  isWarmupOrFeederMeta,
  type ExerciseSetSetupDto,
  type LoggedSetMetadataDto,
};

export const ExerciseCategoryValues = [
  "BARBELL",
  "GYMNASTICS",
  "MACHINE",
  "ACCESSORY",
  "ISOMETRIC",
  "FOOT_REHAB",
  "OTHER",
] as const;

export const MetricTypeValues = [
  "WEIGHT",
  "CALORIES",
  "DISTANCE",
  "TIME",
  "REPS",
] as const;

export const BlockKindValues = [
  "WEIGHTLIFTING",
  "GYMNASTICS",
  "COMPLEX",
  "SUPERSET",
  "HYPERTROPHY",
  "ACCESSORY",
  "METABOLIC",
  "CARDIO",
  "WARMUP",
  "STRENGTH",
  "METCON",
  "OTHER",
] as const;

export const CycleTypeValues = [
  "STRENGTH_WEIGHTLIFTING",
  "FAT_LOSS_BODYBUILDING",
] as const;

export const GoalMetricValues = [
  "WEIGHT",
  "CALORIES",
  "REPS",
] as const;

export const RoutineTargetMetricValues = [
  "REPS",
  "CALORIES",
  "TIME_SECONDS",
  "METERS",
] as const;

export const RoutineTargetModeValues = [
  "FIXED",
  "PER_SET",
] as const;

export type RoutineTargetMetric = (typeof RoutineTargetMetricValues)[number];
export type RoutineTargetMode = (typeof RoutineTargetModeValues)[number];

export interface RoutineExerciseTargetSlot {
  metric: RoutineTargetMetric;
  mode: RoutineTargetMode;
  fixedValue: number;
  perSetValues: number[];
}

// Always return a fresh Zod schema instance from helper factories so `zod-to-json-schema`
// never deduplicates shared references into `"$ref": "#/properties/..."` (which Gemini rejects).
const exerciseCategorySchema = () =>
  z
    .enum(ExerciseCategoryValues)
    .describe("Movement classification: BARBELL, GYMNASTICS, MACHINE, ACCESSORY, ISOMETRIC, FOOT_REHAB, or OTHER");

const metricTypeSchema = () =>
  z
    .enum(MetricTypeValues)
    .describe("Primary measurement type: WEIGHT, CALORIES, DISTANCE, TIME, or REPS");

const blockKindSchema = () =>
  z
    .enum(BlockKindValues)
    .describe("Block role within a workout or routine");

const goalMetricSchema = () =>
  z
    .enum(GoalMetricValues)
    .describe("Cycle goal metric: WEIGHT, CALORIES, or REPS");

const routineTargetMetricSchema = () =>
  z
    .enum(RoutineTargetMetricValues)
    .describe("Per-exercise target unit: REPS, CALORIES, TIME_SECONDS, or METERS");

const routineTargetModeSchema = () =>
  z
    .enum(RoutineTargetModeValues)
    .describe("FIXED applies fixedValue to every set; PER_SET uses perSetValues (0 = Skip in that set)");

/** True only for a real calendar date in strict `YYYY-MM-DD` form (rejects `2026-02-30`, `2026-1-5`). */
export function isValidIsoDate(value: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) return false;
  const ms = Date.parse(`${value}T00:00:00Z`);
  return !Number.isNaN(ms) && new Date(ms).toISOString().slice(0, 10) === value;
}

// Runtime validation uses `.refine()` instead of `.regex()`: refinements are enforced by Zod on
// every tools/call but emit no JSON Schema keyword, so the advertised tool schema stays a plain
// `{"type":"string"}` that every connector (Gemini, Claude, ChatGPT) accepts.
const isoDateSchema = () =>
  z
    .string()
    .refine(isValidIsoDate, "Expected a valid YYYY-MM-DD ISO date")
    .describe("Date in YYYY-MM-DD format");

export const ExerciseCategorySchema = exerciseCategorySchema();
export const MetricTypeSchema = metricTypeSchema();
export const BlockKindSchema = blockKindSchema();
export const GoalMetricSchema = goalMetricSchema();
export const IsoDateSchema = isoDateSchema();

// ============================================================================
// Tool Input Schemas (Gemini / Claude / ChatGPT Compatible — Zero $ref, Zero exclusiveMinimum)
// ============================================================================

export const ListExercisesInputSchema = {
  category: exerciseCategorySchema()
    .optional()
    .describe("Optional movement category filter (BARBELL, GYMNASTICS, MACHINE, ACCESSORY, ISOMETRIC, FOOT_REHAB, OTHER)"),
  search: z
    .string()
    .max(200)
    .optional()
    .describe("Optional case-insensitive substring filter on exercise name"),
};

export const BandModifierModeValues = ["NONE", "ASSIST", "RESIST"] as const;
export const bandModifierModeSchema = () => z.enum(BandModifierModeValues);

const makeExerciseUpsertItemSchema = () =>
  z.object({
    name: z.string().min(1).max(200).describe("Canonical exercise name, e.g. 'Back Squat' or 'Snatch'"),
    category: exerciseCategorySchema().optional().describe("Movement category (defaults to BARBELL)"),
    metricType: metricTypeSchema().optional().describe("Primary metric type (defaults to WEIGHT)"),
    unit: z.string().max(20).optional().describe("Display unit, e.g. 'kg', 'cal', 'm', 'sec', 'reps'"),
    tracksRepMax: z.boolean().optional().describe("Whether this movement tracks 1RM/3RM/5RM personal records"),
    usesBodyWeight: z.boolean().optional().describe("Whether this movement auto-fills and tracks athlete body weight per set"),
  });

export const UpsertExerciseInputSchema = {
  name: z.string().min(1).max(200).describe("Canonical exercise name, e.g. 'Back Squat' or 'Snatch'"),
  category: exerciseCategorySchema().optional().describe("Movement category (defaults to BARBELL)"),
  metricType: metricTypeSchema().optional().describe("Primary metric type (defaults to WEIGHT)"),
  unit: z.string().max(20).optional().describe("Display unit, e.g. 'kg', 'cal', 'm', 'sec', 'reps'"),
  tracksRepMax: z.boolean().optional().describe("Whether this movement tracks 1RM/3RM/5RM personal records"),
  usesBodyWeight: z.boolean().optional().describe("Whether this movement auto-fills and tracks athlete body weight per set"),
};

export const BatchUpsertExercisesInputSchema = {
  exercises: z
    .array(makeExerciseUpsertItemSchema())
    .min(1)
    .max(100)
    .describe("List of exercises to create or update in one atomic batch"),
};

const makeRoutineBlockExerciseInputSchema = () =>
  z.object({
    name: z
      .string()
      .min(1)
      .max(200)
      .describe(
        "Exercise name (may repeat across positions for sequence blocks like Shuttle Run -> Burpees -> Shuttle Run)"
      ),
    category: exerciseCategorySchema()
      .optional()
      .describe("Optional movement category when auto-creating a new exercise"),
    metric: routineTargetMetricSchema()
      .optional()
      .describe(
        "Target metric: REPS, CALORIES, TIME_SECONDS, or METERS (auto-inferred from exercise metricType when omitted)"
      ),
    mode: routineTargetModeSchema()
      .optional()
      .describe("FIXED (same target every set) or PER_SET (per-set array where 0 = Skip set)"),
    fixedValue: z
      .number()
      .int()
      .min(0)
      .max(100000)
      .optional()
      .describe("Fixed integer target per set when mode is FIXED (must be >= 1)"),
    perSetValues: z
      .array(z.number().int().min(0).max(100000))
      .max(100)
      .optional()
      .describe(
        "Per-set integer targets aligned to block setsCount (0 = Skip in that set; at least one set must be >= 1)"
      ),
  });

const makeRoutineBlockInputSchema = () =>
  z.object({
    name: z.string().min(1).max(300).describe("Block title, e.g. 'Snatch Waves' or 'Conditioning AMRAP'"),
    kind: blockKindSchema().optional().describe("Block type (defaults to WEIGHTLIFTING)"),
    format: z.string().max(200).optional().describe("Format string, e.g. 'E2MOM', 'AMRAP', 'Sets x Reps'"),
    setsCount: z.number().int().min(1).max(100).optional().describe("Number of sets/rounds in this block (>= 1)"),
    targetRepsScheme: z
      .string()
      .max(200)
      .optional()
      .describe("Legacy/summary target scheme, e.g. '5-5-3-3-1' or '15 cal + 12-10-8-0 reps'"),
    exerciseNames: z
      .array(z.string())
      .optional()
      .describe("Legacy list of exercise names (prefer structured `exercises` for mixed metrics or per-set/0-skip targets)"),
    exercises: z
      .array(makeRoutineBlockExerciseInputSchema())
      .max(50)
      .optional()
      .describe(
        "Structured per-exercise targets supporting REPS, CALORIES, TIME_SECONDS, METERS, FIXED or PER_SET mode, 0 (Skip) sets, and repeated sequence exercises"
      ),
    notes: z.string().max(2000).optional().describe("Coaching cues, percentages, or rest instructions"),
    section: z.string().max(100).optional().describe("Optional workout section header"),
    subBlock: z.string().max(100).optional().describe("Optional sub-block label (e.g. 'A1', 'B')"),
  });

export const RoutineBlockInputSchema = makeRoutineBlockInputSchema();

export const UpsertRoutineInputSchema = {
  name: z.string().min(1).max(300).describe("Unique routine template name"),
  description: z.string().max(2000).optional().describe("Overall routine overview or stimulus notes"),
  defaultFormat: z.string().max(200).optional().describe("Default workout format, e.g. 'Strength + Metcon'"),
  mainExerciseName: z.string().max(200).optional().describe("Optional primary exercise name for this routine"),
  blocks: z.array(makeRoutineBlockInputSchema()).describe("Ordered list of blocks in this routine"),
};

export const DeleteRoutineInputSchema = {
  name: z.string().min(1).max(300).describe("Exact name of the routine template to delete"),
};

const makeSessionSetInputSchema = () =>
  z.object({
    reps: z.number().int().min(0).max(10000).describe("Completed or target repetitions"),
    weight: z.number().min(0).max(2000).optional().describe("Load in kg (0 for bodyweight)"),
    metricValue: z.number().min(0).max(100000).optional().describe("Secondary metric value (calories, meters, or seconds)"),
    groupIndex: z.number().int().min(0).max(100).optional().describe("Wave or superset group index (default 0)"),
    isWarmup: z.boolean().optional().describe("True if this set is a warm-up set"),
    isFailed: z.boolean().optional().describe("True if the lift/attempt failed (missed lift — NOT muscular failure RIR 0)"),
    notes: z.string().max(500).optional().describe("Set-specific notes (e.g. 'RPE 8', 'beltless')"),
    bodyWeightKgSnapshot: z.number().min(0).max(500).nullable().optional().describe("Captured body weight snapshot in kg (0 if none logged)"),
    body_weight_kg_snapshot: z.number().min(0).max(500).nullable().optional().describe("Snake_case alias for bodyWeightKgSnapshot"),
    bandMode: bandModifierModeSchema().nullable().optional().describe("Qualitative resistance-band mode: NONE, ASSIST, or RESIST"),
    band_mode: bandModifierModeSchema().nullable().optional().describe("Snake_case alias for bandMode"),
    bandLabel: z.string().max(24).nullable().optional().describe("Qualitative resistance-band label (e.g. 'Light', 'Medium', 'Heavy', max 24 chars)"),
    band_label: z.string().max(24).nullable().optional().describe("Snake_case alias for bandLabel"),
    set_meta: makeLoggedSetMetadataSchema().nullable().optional().describe("Optional structured bodybuilding/Heavy Duty set metadata (role, rir, beyond failure bf, sub-bout sub/idx, tempo, tags)"),
  });

const makeSessionBlockInputSchema = () =>
  z.object({
    name: z.string().min(1).max(300).describe("Block title, e.g. 'Back Squat 5x5' or 'Fran'"),
    kind: blockKindSchema().optional().describe("Block kind (defaults to WEIGHTLIFTING)"),
    format: z.string().max(200).optional().describe("Format, e.g. 'E3MOM', 'For Time', 'AMRAP 15'"),
    scheme: z.string().max(200).optional().describe("Rep scheme, e.g. '5-5-5-5-5' or '21-15-9'"),
    mainExerciseName: z.string().max(200).optional().describe("Primary exercise name tracked in this block"),
    exerciseNames: z.array(z.string()).optional().describe("Additional exercise names in this block"),
    description: z.string().max(2000).optional().describe("Block movement description or WOD details"),
    resultText: z.string().max(200).optional().describe("Formatted WOD score, e.g. '8:45' or '5 rounds + 12 reps'"),
    resultValue: z.number().optional().describe("Numeric result score for sorting/analytics"),
    notes: z.string().max(2000).optional().describe("Block coaching or execution notes"),
    section: z.string().max(100).optional().describe("Optional workout section"),
    subBlock: z.string().max(100).optional().describe("Optional sub-block code (e.g. 'A', 'B1')"),
    isCompleted: z.boolean().optional().describe("Whether this block has been completed (defaults to true)"),
    daily_routine_id: z
      .number()
      .int()
      .min(1)
      .nullable()
      .optional()
      .describe("Optional Daily Routine numeric ID attributing this specific block (pass null to clear)"),
    sets: z.array(makeSessionSetInputSchema()).optional().describe("Ordered list of sets within this block"),
  });

export const SessionSetInputSchema = makeSessionSetInputSchema();
export const SessionBlockInputSchema = makeSessionBlockInputSchema();

export const UpsertSessionInputSchema = {
  date: isoDateSchema().describe("Workout date in YYYY-MM-DD format"),
  title: z.string().min(1).max(300).describe("Session title, e.g. 'Lower Body Strength' or 'Monday Session'"),
  notes: z.string().max(2000).optional().describe("Overall session notes, readiness, or feedback"),
  cycleId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Optional training cycle ID (omit to automatically use the active cycle)"),
  cycleName: z.string().max(200).optional().describe("Optional training cycle name"),
  daily_routine_id: z
    .number()
    .int()
    .min(1)
    .nullable()
    .optional()
    .describe("Optional Daily Routine numeric ID linking this session for routine-scoped analytics & pre-fill (pass null to unlink; omit to preserve existing link)"),
  blocks: z.array(makeSessionBlockInputSchema()).describe("Ordered blocks and sets for the workout session"),
};

export const ListSessionsInputSchema = {
  startDate: isoDateSchema().optional().describe("Optional start date filter (YYYY-MM-DD, inclusive)"),
  endDate: isoDateSchema().optional().describe("Optional end date filter (YYYY-MM-DD, inclusive)"),
  cycleId: z.number().int().min(1).optional().describe("Optional cycle ID filter"),
  activeCycleOnly: z
    .boolean()
    .optional()
    .describe("When true, returns only sessions belonging to the user's active cycle"),
  limit: z.number().int().min(1).max(200).optional().describe("Max sessions to return (default 30)"),
};

export const DeleteSessionInputSchema = {
  date: isoDateSchema().describe("Workout date in YYYY-MM-DD format"),
  title: z.string().min(1).max(300).describe("Exact title of the workout session to delete"),
};

export const ListCycleGoalsInputSchema = {
  cycleId: z.number().int().min(1).optional().describe("Optional cycle ID filter"),
  activeCycleOnly: z
    .boolean()
    .optional()
    .describe("When true, returns only goals belonging to the user's active cycle"),
};

export const UpsertCycleGoalInputSchema = {
  exerciseName: z.string().min(1).max(200).describe("Target exercise name, e.g. 'Snatch', 'Back Squat', 'Air Bike'"),
  goalMetric: goalMetricSchema().optional().describe("Goal metric: WEIGHT (default), CALORIES, or REPS"),
  targetReps: z
    .number()
    .int()
    .min(1)
    .max(100)
    .optional()
    .describe("Rep max target when goalMetric is WEIGHT (e.g. 1 for 1RM, 3 for 3RM, 6 for 6RM)"),
  previousTargetReps: z
    .number()
    .int()
    .min(0)
    .max(100)
    .optional()
    .describe(
      "Optional previous targetReps to atomically replace when converting an exercise goal's RM scheme (e.g. previousTargetReps=2 and targetReps=3 converts 2RM Snatch into 3RM Snatch)"
    ),
  timeWindowMinutes: z
    .number()
    .int()
    .min(1)
    .max(60)
    .optional()
    .describe("Time window in minutes (1, 3, or 5) for CALORIES/REPS goals; omit for Open"),
  startWeight: z.number().min(0).max(2000).optional().describe("Starting baseline value (kg, cal, or reps)"),
  targetWeight: z.number().min(0).max(2000).describe("Target goal value (kg, cal, or reps)"),
  notes: z.string().max(1000).optional().describe("Goal notes or progression strategy"),
  cycleId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Optional target cycle ID (omit to automatically target the active cycle)"),
  cycleName: z.string().max(200).optional().describe("Optional cycle name to associate with this goal"),
};

export const DeleteCycleGoalInputSchema = {
  exerciseName: z.string().min(1).max(200).describe("Exercise name of the cycle goal to remove"),
  targetReps: z.number().int().min(0).max(100).optional().describe("Optional targetReps disambiguator (e.g. 2 for 2RM)"),
  cycleId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Optional cycle ID (omit to delete from the active cycle)"),
};

const makeCycleGoalUpsertItemSchema = () =>
  z.object({
    exerciseName: z.string().min(1).max(200).describe("Target exercise name, e.g. 'Snatch', 'Incline Bench Press'"),
    goalMetric: goalMetricSchema().optional().describe("Goal metric: WEIGHT (default), CALORIES, or REPS"),
    targetReps: z
      .number()
      .int()
      .min(1)
      .max(100)
      .optional()
      .describe("Rep max target when goalMetric is WEIGHT (e.g. 1 for 1RM, 3 for 3RM, 6 for 6RM)"),
    previousTargetReps: z
      .number()
      .int()
      .min(0)
      .max(100)
      .optional()
      .describe(
        "Optional previous targetReps to atomically replace when converting an RM goal (e.g. previousTargetReps=2, targetReps=3 converts 2RM -> 3RM in one step)"
      ),
    timeWindowMinutes: z
      .number()
      .int()
      .min(1)
      .max(60)
      .optional()
      .describe("Time window in minutes for CALORIES/REPS goals; omit for Open"),
    startWeight: z.number().min(0).max(2000).optional().describe("Starting baseline value (kg, cal, or reps)"),
    targetWeight: z.number().min(0).max(2000).describe("Target goal value (kg, cal, or reps)"),
    notes: z.string().max(1000).optional().describe("Optional goal notes or progression strategy"),
  });

const makeCycleGoalDeleteItemSchema = () =>
  z.object({
    exerciseName: z.string().min(1).max(200).describe("Exercise name of the goal to delete"),
    targetReps: z
      .number()
      .int()
      .min(0)
      .max(100)
      .optional()
      .describe("Optional targetReps disambiguator (omit to delete all goals for that exercise in the target cycle)"),
  });

export const ManageCycleGoalsInputSchema = {
  cycleId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Optional target cycle ID (omit to automatically target the user's active cycle)"),
  cycleName: z.string().max(200).optional().describe("Optional target cycle name"),
  upserts: z
    .array(makeCycleGoalUpsertItemSchema())
    .max(100)
    .optional()
    .describe("Goals to create, update, or RM-convert in one atomic call"),
  deletes: z
    .array(makeCycleGoalDeleteItemSchema())
    .max(100)
    .optional()
    .describe("Goals to remove in the same atomic call"),
};

export const RecordRepMaxInputSchema = {
  exerciseName: z.string().min(1).max(200).describe("Exercise name, e.g. 'Clean & Jerk'"),
  reps: z.number().int().min(1).max(100).describe("Repetition count (e.g. 1 for 1RM, 3 for 3RM, 5 for 5RM)"),
  weight: z.number().min(0.1).max(2000).describe("Weight lifted in kg"),
  date: isoDateSchema().optional().describe("Date achieved in YYYY-MM-DD format (defaults to today)"),
  cycleId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Optional training cycle ID (omit to associate with the active cycle)"),
};

const makeRepMaxItemSchema = () =>
  z.object({
    exerciseName: z.string().min(1).max(200).describe("Exercise name, e.g. 'Clean & Jerk'"),
    reps: z.number().int().min(1).max(100).describe("Repetition count (e.g. 1 for 1RM, 3 for 3RM, 5 for 5RM)"),
    weight: z.number().min(0.1).max(2000).describe("Weight lifted in kg"),
    date: isoDateSchema().optional().describe("Date achieved in YYYY-MM-DD format (defaults to today)"),
    cycleId: z
      .number()
      .int()
      .min(1)
      .optional()
      .describe("Optional training cycle ID (omit to associate with the active cycle)"),
  });

export const BatchRecordRepMaxesInputSchema = {
  repMaxes: z
    .array(makeRepMaxItemSchema())
    .min(1)
    .max(100)
    .describe("Personal records (Rep Maxes) to record in one atomic batch"),
};

export const UpsertWeightEntryInputSchema = {
  date: isoDateSchema().optional().describe("Date in YYYY-MM-DD format (defaults to today)"),
  weightKg: z.number().min(0.1).max(500).describe("Body weight in kilograms"),
  notes: z.string().max(500).optional().describe("Optional weigh-in notes"),
};

const makeWeightEntryItemSchema = () =>
  z.object({
    date: isoDateSchema().optional().describe("Date in YYYY-MM-DD format (defaults to today)"),
    weightKg: z.number().min(0.1).max(500).describe("Body weight in kilograms"),
    notes: z.string().max(500).optional().describe("Optional weigh-in notes"),
  });

export const BatchUpsertWeightEntriesInputSchema = {
  entries: z
    .array(makeWeightEntryItemSchema())
    .min(1)
    .max(100)
    .describe("Body weight entries to log or update in one atomic batch"),
};

export const DeleteWeightEntryInputSchema = {
  date: isoDateSchema().describe("Date of the body weight entry to delete (YYYY-MM-DD)"),
};

export const UpsertDailyLogInputSchema = {
  date: isoDateSchema().optional().describe("Date in YYYY-MM-DD format (defaults to today)"),
  fastCompleted: z.boolean().optional().describe("Whether scheduled intermittent fast was completed"),
  isRestDay: z.boolean().optional().describe("Whether this day is a rest/recovery day"),
  caloriesKcal: z.number().int().min(0).max(20000).optional().describe("Total daily energy intake in kcal"),
  proteinGrams: z.number().int().min(0).max(1000).optional().describe("Daily protein intake in grams"),
  carbsGrams: z.number().int().min(0).max(2000).optional().describe("Daily carbohydrate intake in grams"),
  fatGrams: z.number().int().min(0).max(1000).optional().describe("Daily fat intake in grams"),
  notes: z.string().max(1000).optional().describe("Nutrition, recovery, or sleep notes"),
};

const makeDailyLogItemSchema = () =>
  z.object({
    date: isoDateSchema().optional().describe("Date in YYYY-MM-DD format (defaults to today)"),
    fastCompleted: z.boolean().optional().describe("Whether scheduled intermittent fast was completed"),
    isRestDay: z.boolean().optional().describe("Whether this day is a rest/recovery day"),
    caloriesKcal: z.number().int().min(0).max(20000).optional().describe("Total daily energy intake in kcal"),
    proteinGrams: z.number().int().min(0).max(1000).optional().describe("Daily protein intake in grams"),
    carbsGrams: z.number().int().min(0).max(2000).optional().describe("Daily carbohydrate intake in grams"),
    fatGrams: z.number().int().min(0).max(1000).optional().describe("Daily fat intake in grams"),
    notes: z.string().max(1000).optional().describe("Nutrition, recovery, or sleep notes"),
  });

export const BatchUpsertDailyLogsInputSchema = {
  logs: z
    .array(makeDailyLogItemSchema())
    .min(1)
    .max(100)
    .describe("Daily nutrition/fasting/rest logs to create or update in one atomic batch"),
};

export const DeleteDailyLogInputSchema = {
  date: isoDateSchema().describe("Date of the daily log entry to delete (YYYY-MM-DD)"),
};

// ============================================================================
// Complexes (formerly Available Blocks) & Complex-Centric Session Logging Schemas
// ============================================================================

const makeTrackedPrSlotInputSchema = () =>
  z.object({
    movementName: z
      .string()
      .min(1)
      .max(200)
      .describe("Tracked barbell/strength movement name, e.g. 'Back Squat' or 'Power Clean'"),
    rmReps: z
      .number()
      .int()
      .min(1)
      .max(20)
      .describe("Rep max count tracked for PRs on this complex (1-20, e.g. 1, 2, 3, 5, 10)"),
  });

const makeAvailableBlockUpsertItemSchema = () =>
  z.object({
    id: z
      .number()
      .int()
      .min(1)
      .optional()
      .describe("Optional numeric Complex ID when updating an existing complex by ID"),
    complex_id: z
      .number()
      .int()
      .min(1)
      .optional()
      .describe("Preferred alias for `id`: numeric Complex ID"),
    complexId: z
      .number()
      .int()
      .min(1)
      .optional()
      .describe("CamelCase alias for `complex_id`"),
    block_id: z
      .number()
      .int()
      .min(1)
      .optional()
      .describe("Deprecated alias for `complex_id`"),
    title: z
      .string()
      .min(1)
      .max(300)
      .describe("Unique Complex title, e.g. 'Clean + Hang Clean + Front Squat'"),
    instructions: z
      .string()
      .max(4000)
      .optional()
      .describe("Free-form workout prescription, rep scheme, EMOM/AMRAP notes, or cues"),
    exercises: z
      .array(z.string().min(1).max(200))
      .max(50)
      .optional()
      .describe("Ordered exercise names performed in this complex (auto-created if missing)"),
    trackedPrs: z
      .array(makeTrackedPrSlotInputSchema())
      .max(50)
      .optional()
      .describe("Movement PR slots auto-inherited whenever this complex is opened in Log Session"),
  });

export const ListComplexesInputSchema = {
  query: z
    .string()
    .max(200)
    .optional()
    .describe("Optional case-insensitive filter across complex title, instructions, and exercise names"),
  includeLastSession: z
    .boolean()
    .optional()
    .describe("When true (default), includes the most recent historical session weight summary for each complex"),
  limit: z
    .number()
    .int()
    .min(1)
    .max(200)
    .optional()
    .describe("Optional maximum number of Complexes to return"),
};

export const ListAvailableBlocksInputSchema = {
  query: z
    .string()
    .max(200)
    .optional()
    .describe("Optional case-insensitive filter across complex title, instructions, and exercise names"),
  includeLastSession: z
    .boolean()
    .optional()
    .describe("When true (default), includes the most recent historical session weight summary for each complex"),
  limit: z
    .number()
    .int()
    .min(1)
    .max(200)
    .optional()
    .describe("Optional maximum number of Complexes to return"),
};

export const UpsertComplexInputSchema = {
  id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Optional numeric Complex ID when updating an existing complex by ID"),
  complex_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Preferred alias for `id`: numeric Complex ID"),
  complexId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("CamelCase alias for `complex_id`"),
  block_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Deprecated alias for `complex_id`"),
  title: z
    .string()
    .min(1)
    .max(300)
    .describe("Complex title, e.g. 'Clean + Hang Clean + Front Squat'"),
  instructions: z
    .string()
    .max(4000)
    .optional()
    .describe("Free-form prescription, rep scheme, EMOM/AMRAP notes, or cues"),
  exercises: z
    .array(z.string().min(1).max(200))
    .max(50)
    .optional()
    .describe("Ordered exercise names performed in this complex (auto-created if missing)"),
  trackedPrs: z
    .array(makeTrackedPrSlotInputSchema())
    .max(50)
    .optional()
    .describe("Movement PR slots auto-inherited across sessions for this complex"),
};

export const UpsertAvailableBlockInputSchema = {
  id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Optional numeric Complex ID when updating an existing complex by ID"),
  complex_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Preferred alias for `id`: numeric Complex ID"),
  complexId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("CamelCase alias for `complex_id`"),
  block_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Deprecated alias for `complex_id`"),
  title: z
    .string()
    .min(1)
    .max(300)
    .describe("Complex title, e.g. 'Strength Wave A'"),
  instructions: z
    .string()
    .max(4000)
    .optional()
    .describe("Free-form prescription, rep scheme, EMOM/AMRAP notes, or cues"),
  exercises: z
    .array(z.string().min(1).max(200))
    .max(50)
    .optional()
    .describe("Ordered exercise names performed in this complex (auto-created if missing)"),
  trackedPrs: z
    .array(makeTrackedPrSlotInputSchema())
    .max(50)
    .optional()
    .describe("Movement PR slots auto-inherited across sessions for this complex"),
};

export const BatchUpsertComplexesInputSchema = {
  complexes: z
    .array(makeAvailableBlockUpsertItemSchema())
    .min(1)
    .max(100)
    .optional()
    .describe("Complexes to create or update atomically in a single call (takes precedence over deprecated `blocks`)"),
  blocks: z
    .array(makeAvailableBlockUpsertItemSchema())
    .min(1)
    .max(100)
    .optional()
    .describe("Deprecated alias for `complexes`"),
};

export const BatchUpsertAvailableBlocksInputSchema = {
  complexes: z
    .array(makeAvailableBlockUpsertItemSchema())
    .min(1)
    .max(100)
    .optional()
    .describe("Preferred alias for `blocks`: Complexes to create or update atomically in a single call"),
  blocks: z
    .array(makeAvailableBlockUpsertItemSchema())
    .min(1)
    .max(100)
    .optional()
    .describe("Complexes to create or update atomically in a single call"),
};

export const DeleteComplexInputSchema = {
  complex_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Numeric Complex ID to delete (provide `complex_id`/`id` or `title`/`complex_title`)"),
  complexId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("CamelCase alias for `complex_id`"),
  id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Numeric Complex ID to delete (alias for `complex_id`)"),
  block_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Deprecated alias for `complex_id`"),
  complex_title: z
    .string()
    .min(1)
    .max(300)
    .optional()
    .describe("Exact Complex title to delete (takes precedence over `title` if both are supplied)"),
  title: z
    .string()
    .min(1)
    .max(300)
    .optional()
    .describe("Exact Complex title to delete (provide `complex_id`/`id` or `title`/`complex_title`)"),
};

export const DeleteAvailableBlockInputSchema = {
  complex_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Preferred alias for `id`: numeric Complex ID to delete"),
  complexId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("CamelCase alias for `complex_id`"),
  id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Numeric Complex ID to delete (provide `id` or `title`)"),
  block_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Deprecated alias for `id`"),
  complex_title: z
    .string()
    .min(1)
    .max(300)
    .optional()
    .describe("Preferred alias for `title`: exact Complex title to delete"),
  title: z
    .string()
    .min(1)
    .max(300)
    .optional()
    .describe("Exact Complex title to delete (provide `id` or `title`)"),
};

const makeMultiMetricSetInputSchema = () =>
  z.object({
    reps: z
      .number()
      .int()
      .min(1)
      .max(500)
      .optional()
      .describe("Optional repetition count for this set (1-500, defaults to 1)"),
    weight_kg: z
      .number()
      .min(0)
      .max(2000)
      .optional()
      .describe("Set load in kg (0 for bodyweight/unloaded sets)"),
    weight: z
      .number()
      .min(0)
      .max(2000)
      .optional()
      .describe("Alias for weight_kg"),
    metric_value: z
      .number()
      .min(0)
      .max(1000000)
      .optional()
      .describe("Numeric value for non-weight metrics (calories, seconds, or meters)"),
    group_index: z
      .number()
      .int()
      .min(0)
      .max(500)
      .optional()
      .describe("Optional 1-based round number when skipped rounds omit sets (0 = sequential)"),
    is_warmup: z
      .boolean()
      .optional()
      .describe("True if this set is a warm-up or feeder set"),
    is_failed: z
      .boolean()
      .optional()
      .describe("True if this attempt was missed (NOT muscular failure RIR 0)"),
    notes: z
      .string()
      .max(500)
      .optional()
      .describe("Optional per-set note"),
    bodyWeightKgSnapshot: z.number().min(0).max(500).nullable().optional().describe("Captured body weight snapshot in kg (0 if none logged)"),
    body_weight_kg_snapshot: z.number().min(0).max(500).nullable().optional().describe("Snake_case alias for bodyWeightKgSnapshot"),
    bandMode: bandModifierModeSchema().nullable().optional().describe("Qualitative resistance-band mode: NONE, ASSIST, or RESIST"),
    band_mode: bandModifierModeSchema().nullable().optional().describe("Snake_case alias for bandMode"),
    bandLabel: z.string().max(24).nullable().optional().describe("Qualitative resistance-band label (max 24 chars)"),
    band_label: z.string().max(24).nullable().optional().describe("Snake_case alias for bandLabel"),
    set_meta: makeLoggedSetMetadataSchema()
      .nullable()
      .optional()
      .describe("Optional structured bodybuilding/Heavy Duty set metadata (role, rir, bf, sub, idx, tmp, tags)"),
  });

const makeBlockExerciseLogInputSchema = () =>
  z.object({
    exerciseName: z
      .string()
      .min(1)
      .max(200)
      .describe("Exercise name logged in this block (auto-created if missing)"),
    weights: z
      .array(z.number().min(0).max(2000))
      .max(50)
      .optional()
      .describe("Ordered set weights in kg; pass [] for bodyweight/unloaded movements (or supply `sets`)"),
    metric: z
      .enum(RoutineTargetMetricValues)
      .optional()
      .describe("Optional logging metric: REPS, CALORIES, TIME_SECONDS, or METERS"),
    sets: z
      .array(makeMultiMetricSetInputSchema())
      .max(50)
      .optional()
      .describe("Optional ordered multi-metric sets (`reps`, `weight_kg`, `metric_value`, `group_index`)"),
    setCountForEmpty: z
      .number()
      .int()
      .min(1)
      .max(50)
      .optional()
      .describe("Number of empty set slots recorded when `weights` and `sets` are empty (default 1)"),
  });

const makeBlockRecordedPrInputSchema = () =>
  z.object({
    movementName: z
      .string()
      .min(1)
      .max(200)
      .describe("PR movement name, e.g. 'Back Squat' or 'Clean & Jerk'"),
    rmReps: z
      .number()
      .int()
      .min(1)
      .max(100)
      .describe("Rep max count (e.g. 1 for 1RM, 3 for 3RM, 5 for 5RM)"),
    weight: z
      .number()
      .min(0.1)
      .max(2000)
      .describe("PR weight achieved in kg"),
  });

const makeSharedSetWeightsSchema = () =>
  z
    .array(z.number().min(0).max(2000))
    .min(1)
    .max(50)
    .optional()
    .describe(
      "Optional shared set loads in kg (`[S1..SN]`) expanded across active weighted movements in the complex (skipping 0-target rounds via `exercise_targets` or Daily Routine targets)"
    );

const makeDailyRoutineBlockExerciseTargetSchema = () =>
  z.object({
    exercise_name: z
      .string()
      .min(1)
      .max(200)
      .describe("Movement name inside the referenced Complex / Available Block"),
    target_metric: z
      .enum(RoutineTargetMetricValues)
      .describe("Target measurement unit: REPS, CALORIES, TIME_SECONDS, or METERS"),
    target_mode: z
      .enum(RoutineTargetModeValues)
      .optional()
      .describe("FIXED (same target per set) or PER_SET (explicit value per set, 0 = skip)"),
    fixed_value: z
      .number()
      .int()
      .min(0)
      .max(100000)
      .optional()
      .describe("Target value per set when FIXED (must be > 0)"),
    per_set_values: z
      .array(z.number().int().min(0).max(100000))
      .max(100)
      .optional()
      .describe("Ordered per-set values when PER_SET (0 = skip; at least one > 0)"),
  });

export const LogComplexSessionInputSchema = {
  date: isoDateSchema().describe("Workout date in YYYY-MM-DD format"),
  sessionTitle: z
    .string()
    .max(300)
    .optional()
    .describe("Optional session title (defaults to the resolved complex title)"),
  complex_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Preferred numeric Complex ID to link this logged session"),
  complexId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("CamelCase alias for `complex_id`"),
  blockId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Deprecated alias for `complex_id`"),
  block_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Deprecated snake_case alias for `complex_id`"),
  complex_title: z
    .string()
    .max(300)
    .optional()
    .describe("Preferred Complex title to match/link (takes precedence over `blockTitle`/`block_title`)"),
  complexTitle: z
    .string()
    .max(300)
    .optional()
    .describe("CamelCase alias for `complex_title`"),
  blockTitle: z
    .string()
    .max(300)
    .optional()
    .describe("Deprecated alias for `complex_title`"),
  block_title: z
    .string()
    .max(300)
    .optional()
    .describe("Deprecated snake_case alias for `complex_title`"),
  cycleId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Optional cycle ID (omit to automatically use the active cycle)"),
  daily_routine_id: z
    .number()
    .int()
    .min(1)
    .nullable()
    .optional()
    .describe("Optional Daily Routine numeric ID attributing this Complex session (pass null to unlink; omit to preserve existing link)"),
  notes: z
    .string()
    .max(2000)
    .optional()
    .describe("Optional session notes"),
  shared_set_weights_kg: makeSharedSetWeightsSchema(),
  exercise_targets: z
    .array(makeDailyRoutineBlockExerciseTargetSchema())
    .max(30)
    .optional()
    .describe("Optional per-exercise target/skip patterns (`0` = Skip round) guiding `shared_set_weights_kg` expansion"),
  exerciseLogs: z
    .array(makeBlockExerciseLogInputSchema())
    .min(1)
    .max(50)
    .optional()
    .describe("Ordered per-exercise weight-only or multi-metric logs recorded for this complex (optional when `shared_set_weights_kg` is supplied; overrides matching movements when combined)"),
  recordedPrs: z
    .array(makeBlockRecordedPrInputSchema())
    .max(50)
    .optional()
    .describe("Optional PRs achieved in this complex; linked to sessionId/blockId/sourceBlockTitle"),
  updateTrackedPrLinks: z
    .boolean()
    .optional()
    .describe("When true (default), appends new recordedPrs (movementName, rmReps) slots to the matched Complex's trackedPrs"),
};

export const LogBlockSessionInputSchema = {
  date: isoDateSchema().describe("Workout date in YYYY-MM-DD format"),
  sessionTitle: z
    .string()
    .max(300)
    .optional()
    .describe("Optional session title (defaults to the resolved complex title)"),
  complex_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Preferred alias for `blockId`: numeric Complex ID"),
  complexId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("CamelCase alias for `complex_id`"),
  blockId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Optional Complex numeric ID to link this logged session"),
  block_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Snake-case alias for `blockId`"),
  complex_title: z
    .string()
    .max(300)
    .optional()
    .describe("Preferred alias for `blockTitle`: Complex title to match/link"),
  complexTitle: z
    .string()
    .max(300)
    .optional()
    .describe("CamelCase alias for `complex_title`"),
  blockTitle: z
    .string()
    .max(300)
    .optional()
    .describe("Complex title to match/link (or label if logging ad-hoc)"),
  block_title: z
    .string()
    .max(300)
    .optional()
    .describe("Snake-case alias for `blockTitle`"),
  cycleId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Optional cycle ID (omit to automatically use the active cycle)"),
  daily_routine_id: z
    .number()
    .int()
    .min(1)
    .nullable()
    .optional()
    .describe("Optional Daily Routine numeric ID attributing this Complex session (pass null to unlink; omit to preserve existing link)"),
  notes: z
    .string()
    .max(2000)
    .optional()
    .describe("Optional session notes"),
  shared_set_weights_kg: makeSharedSetWeightsSchema(),
  exercise_targets: z
    .array(makeDailyRoutineBlockExerciseTargetSchema())
    .max(30)
    .optional()
    .describe("Optional per-exercise target/skip patterns (`0` = Skip round) guiding `shared_set_weights_kg` expansion"),
  exerciseLogs: z
    .array(makeBlockExerciseLogInputSchema())
    .min(1)
    .max(50)
    .optional()
    .describe("Ordered per-exercise weight-only or multi-metric logs recorded for this complex (optional when `shared_set_weights_kg` is supplied; overrides matching movements when combined)"),
  recordedPrs: z
    .array(makeBlockRecordedPrInputSchema())
    .max(50)
    .optional()
    .describe("Optional PRs achieved in this complex; linked to sessionId/blockId/sourceBlockTitle"),
  updateTrackedPrLinks: z
    .boolean()
    .optional()
    .describe("When true (default), appends new recordedPrs (movementName, rmReps) slots to the matched Complex's trackedPrs"),
};

const makeUpdateBlockSetItemSchema = () =>
  z.object({
    weight: z
      .number()
      .min(0)
      .max(2000)
      .optional()
      .describe("Set weight in kg (0 for bodyweight/unloaded sets)"),
    weight_kg: z
      .number()
      .min(0)
      .max(2000)
      .optional()
      .describe("Alias for weight in kg"),
    reps: z
      .number()
      .int()
      .min(1)
      .max(500)
      .optional()
      .describe("Optional repetition count for this set (defaults to 1)"),
    metric_value: z
      .number()
      .min(0)
      .max(1000000)
      .optional()
      .describe("Numeric value for non-weight metrics (calories, seconds, or meters)"),
    group_index: z
      .number()
      .int()
      .min(0)
      .max(500)
      .optional()
      .describe("Optional 1-based round number when skipped rounds omit sets"),
    bodyWeightKgSnapshot: z.number().min(0).max(500).nullable().optional().describe("Captured body weight snapshot in kg (0 if none logged)"),
    body_weight_kg_snapshot: z.number().min(0).max(500).nullable().optional().describe("Snake_case alias for bodyWeightKgSnapshot"),
    bandMode: bandModifierModeSchema().nullable().optional().describe("Qualitative resistance-band mode: NONE, ASSIST, or RESIST"),
    band_mode: bandModifierModeSchema().nullable().optional().describe("Snake_case alias for bandMode"),
    bandLabel: z.string().max(24).nullable().optional().describe("Qualitative resistance-band label (max 24 chars)"),
    band_label: z.string().max(24).nullable().optional().describe("Snake_case alias for bandLabel"),
  });

const makeUpdateBlockExerciseInputSchema = () =>
  z.object({
    exerciseId: z
      .number()
      .int()
      .min(1)
      .optional()
      .describe("Optional existing exercise numeric ID"),
    exerciseName: z
      .string()
      .min(1)
      .max(200)
      .describe("Movement name in this block (auto-created if missing)"),
    weights: z
      .array(z.number().min(0).max(2000))
      .max(50)
      .optional()
      .describe("Flat ordered set weights in kg when editing weight-only tiles"),
    metric: z
      .enum(RoutineTargetMetricValues)
      .optional()
      .describe("Optional logging metric: REPS, CALORIES, TIME_SECONDS, or METERS"),
    sets: z
      .array(makeUpdateBlockSetItemSchema())
      .max(50)
      .optional()
      .describe("Explicit ordered sets with weight, reps, metric_value, and/or group_index"),
  });

const makeUpdateBlockTrackedPrInputSchema = () =>
  z.object({
    exerciseId: z
      .number()
      .int()
      .min(1)
      .optional()
      .describe("Optional existing exercise numeric ID"),
    exerciseName: z
      .string()
      .min(1)
      .max(200)
      .optional()
      .describe("Movement name for this PR slot"),
    movementName: z
      .string()
      .min(1)
      .max(200)
      .optional()
      .describe("Alias for exerciseName matching log_block_session"),
    rmReps: z
      .number()
      .int()
      .min(1)
      .max(100)
      .describe("Rep max count (e.g. 1 for 1RM, 3 for 3RM, 5 for 5RM)"),
    weight: z
      .number()
      .min(0)
      .max(2000)
      .optional()
      .describe("PR weight in kg (omit to auto-resolve from max logged set weight for the movement)"),
    remove: z
      .boolean()
      .optional()
      .describe("Set true to explicitly remove & tombstone this session PR"),
  });

export const UpdateComplexSessionLogInputSchema = {
  sessionId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Existing logged session ID to edit (provide sessionId, or date + complex_id/complex_title)"),
  date: isoDateSchema()
    .optional()
    .describe("Workout date in YYYY-MM-DD format (updates session date when sessionId is passed, or locates session by date)"),
  complex_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Preferred numeric Complex ID to scope which complex is edited and inherit tracked PRs"),
  complexId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("CamelCase alias for `complex_id`"),
  blockId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Deprecated alias for `complex_id`"),
  block_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Deprecated snake_case alias for `complex_id`"),
  complex_title: z
    .string()
    .min(1)
    .max(300)
    .optional()
    .describe("Preferred updated or matching complex title"),
  complexTitle: z
    .string()
    .min(1)
    .max(300)
    .optional()
    .describe("CamelCase alias for `complex_title`"),
  blockTitle: z
    .string()
    .min(1)
    .max(300)
    .optional()
    .describe("Deprecated alias for `complex_title`"),
  block_title: z
    .string()
    .min(1)
    .max(300)
    .optional()
    .describe("Deprecated snake_case alias for `complex_title`"),
  session_complex_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Optional logged session block record ID (`SessionBlock.id`) to scope editing"),
  session_block_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Deprecated alias for `session_complex_id`"),
  title: z
    .string()
    .max(300)
    .optional()
    .describe("Optional updated session title"),
  notes: z
    .string()
    .max(4000)
    .optional()
    .describe("Optional updated session notes"),
  complex_notes: z
    .string()
    .max(4000)
    .optional()
    .describe("Optional updated complex prescription/notes (preserves `[ab_prs=...]` / `[rb_v2=...]` markers)"),
  complexNotes: z
    .string()
    .max(4000)
    .optional()
    .describe("CamelCase alias for `complex_notes`"),
  blockNotes: z
    .string()
    .max(4000)
    .optional()
    .describe("Deprecated alias for `complex_notes`"),
  sync_parent_complex_default_prs: z
    .boolean()
    .optional()
    .describe("When true (default), auto-inherits newly tracked 1RM-20RM PR slots onto the parent Complex template"),
  sync_parent_block_default_prs: z
    .boolean()
    .optional()
    .describe("Deprecated alias for `sync_parent_complex_default_prs`"),
  cycleId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Optional cycle ID override"),
  shared_set_weights_kg: makeSharedSetWeightsSchema(),
  exercise_targets: z
    .array(makeDailyRoutineBlockExerciseTargetSchema())
    .max(30)
    .optional()
    .describe("Optional per-exercise target/skip patterns (`0` = Skip round) guiding `shared_set_weights_kg` expansion"),
  exercises: z
    .array(makeUpdateBlockExerciseInputSchema())
    .max(30)
    .optional()
    .describe("Updated movement groups and weight/set logs for this complex (overrides matching movements when combined with `shared_set_weights_kg`)"),
  trackedPrs: z
    .array(makeUpdateBlockTrackedPrInputSchema())
    .max(30)
    .optional()
    .describe("Reconciled PR entries for this session/complex; missing or `remove: true` prior PRs are tombstoned when `reconcilePrs` is true"),
  reconcilePrs: z
    .boolean()
    .optional()
    .describe("When true (default when `trackedPrs` or `exercises` changes), tombstones stale session rep_maxes replaced or removed during this edit"),
};

export const UpdateBlockSessionLogInputSchema = {
  sessionId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Existing logged session ID to edit (provide sessionId, or date + blockId/blockTitle)"),
  date: isoDateSchema()
    .optional()
    .describe("Workout date in YYYY-MM-DD format (updates session date when sessionId is passed, or locates session by date)"),
  complex_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Preferred alias for `blockId`: Complex numeric ID"),
  complexId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("CamelCase alias for `complex_id`"),
  blockId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Optional Complex numeric ID to scope which complex is edited and inherit tracked PRs"),
  block_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Snake-case alias for `blockId`"),
  complex_title: z
    .string()
    .min(1)
    .max(300)
    .optional()
    .describe("Preferred alias for `blockTitle`"),
  complexTitle: z
    .string()
    .min(1)
    .max(300)
    .optional()
    .describe("CamelCase alias for `complex_title`"),
  blockTitle: z
    .string()
    .min(1)
    .max(300)
    .optional()
    .describe("Optional updated or matching complex title"),
  block_title: z
    .string()
    .min(1)
    .max(300)
    .optional()
    .describe("Snake-case alias for `blockTitle`"),
  session_complex_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Preferred alias for `session_block_id`"),
  session_block_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Optional logged session block record ID to scope editing"),
  title: z
    .string()
    .max(300)
    .optional()
    .describe("Optional updated session title"),
  notes: z
    .string()
    .max(4000)
    .optional()
    .describe("Optional updated session notes"),
  complex_notes: z
    .string()
    .max(4000)
    .optional()
    .describe("Preferred alias for `blockNotes`"),
  complexNotes: z
    .string()
    .max(4000)
    .optional()
    .describe("CamelCase alias for `complex_notes`"),
  blockNotes: z
    .string()
    .max(4000)
    .optional()
    .describe("Optional updated complex prescription/notes (preserves `[ab_prs=...]` / `[rb_v2=...]` markers)"),
  sync_parent_complex_default_prs: z
    .boolean()
    .optional()
    .describe("Preferred alias for `sync_parent_block_default_prs`"),
  sync_parent_block_default_prs: z
    .boolean()
    .optional()
    .describe("When true (default), auto-inherits newly tracked 1RM-20RM PR slots onto the parent Complex template"),
  cycleId: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Optional cycle ID override"),
  shared_set_weights_kg: makeSharedSetWeightsSchema(),
  exercise_targets: z
    .array(makeDailyRoutineBlockExerciseTargetSchema())
    .max(30)
    .optional()
    .describe("Optional per-exercise target/skip patterns (`0` = Skip round) guiding `shared_set_weights_kg` expansion"),
  exercises: z
    .array(makeUpdateBlockExerciseInputSchema())
    .max(30)
    .optional()
    .describe("Updated movement groups and weight/set logs for this complex (overrides matching movements when combined with `shared_set_weights_kg`)"),
  trackedPrs: z
    .array(makeUpdateBlockTrackedPrInputSchema())
    .max(30)
    .optional()
    .describe("Reconciled PR entries for this session/complex; missing or `remove: true` prior PRs are tombstoned when `reconcilePrs` is true"),
  reconcilePrs: z
    .boolean()
    .optional()
    .describe("When true (default when `trackedPrs` or `exercises` changes), tombstones stale session rep_maxes replaced or removed during this edit"),
};

// ============================================================================
// Daily Routines Schemas (SPEC-MCP-DAILY-ROUTINES-01 / SPEC-025)
// ============================================================================

const makeDailyRoutineTrackedPrSlotSchema = () =>
  z.object({
    movement_name: z
      .string()
      .min(1)
      .max(200)
      .optional()
      .describe("Tracked movement name (snake_case, e.g. 'Romanian Deadlift')"),
    movementName: z
      .string()
      .min(1)
      .max(200)
      .optional()
      .describe("Alias for movement_name (camelCase)"),
    rm_reps: z
      .number()
      .int()
      .min(1)
      .max(20)
      .optional()
      .describe("Rep max count 1-20 (snake_case)"),
    rmReps: z
      .number()
      .int()
      .min(1)
      .max(20)
      .optional()
      .describe("Alias for rm_reps (camelCase)"),
  });

const makeDailyRoutineBlockExerciseLogSchema = () =>
  z.object({
    exercise_name: z
      .string()
      .min(1)
      .max(200)
      .optional()
      .describe("Movement name in this block (snake_case)"),
    exerciseName: z
      .string()
      .min(1)
      .max(200)
      .optional()
      .describe("Alias for exercise_name (camelCase)"),
    weights: z
      .array(z.number().min(0).max(2000))
      .max(50)
      .optional()
      .describe("Ordered working set weights in kg; pass [] for unloaded/bodyweight movements (or supply `sets`)"),
    metric: z
      .enum(RoutineTargetMetricValues)
      .optional()
      .describe("Optional logging metric: REPS, CALORIES, TIME_SECONDS, or METERS"),
    sets: z
      .array(makeMultiMetricSetInputSchema())
      .max(50)
      .optional()
      .describe("Optional ordered multi-metric sets (`reps`, `weight_kg`, `metric_value`, `group_index`)"),
    set_count_for_empty: z
      .number()
      .int()
      .min(1)
      .max(20)
      .optional()
      .describe("Optional empty set tile count when weights/sets are empty"),
    setCountForEmpty: z
      .number()
      .int()
      .min(1)
      .max(20)
      .optional()
      .describe("Alias for set_count_for_empty"),
  });

const makeDailyRoutineAlternativeInputSchema = () =>
  z.object({
    item_type: z
      .enum(["COMPLEX", "EXERCISE", "BLOCK"])
      .describe("Alternative item type: 'COMPLEX' (saved Complex ref), 'EXERCISE' (standalone Exercise), or 'BLOCK' (deprecated alias normalized to 'COMPLEX')"),
    complex_id: z
      .number()
      .int()
      .min(1)
      .optional()
      .describe("For item_type='COMPLEX': preferred numeric Complex ID (takes precedence over `block_id`)"),
    complex_title: z
      .string()
      .min(1)
      .max(300)
      .optional()
      .describe("For item_type='COMPLEX': preferred Complex title (takes precedence over `block_title`, resolved case-insensitively)"),
    block_id: z
      .number()
      .int()
      .min(1)
      .optional()
      .describe("Deprecated alias for `complex_id`"),
    block_title: z
      .string()
      .min(1)
      .max(300)
      .optional()
      .describe("Deprecated alias for `complex_title`"),
    exercise_name: z
      .string()
      .min(1)
      .max(200)
      .optional()
      .describe("For item_type='EXERCISE': standalone exercise name (auto-created if missing)"),
    note: z
      .string()
      .max(1000)
      .optional()
      .describe("For item_type='EXERCISE': optional routine note / cue"),
    default_tracked_prs: z
      .array(makeDailyRoutineTrackedPrSlotSchema())
      .max(20)
      .optional()
      .describe("For item_type='EXERCISE': optional default tracked RM slots"),
    sets_count: z
      .number()
      .int()
      .min(1)
      .max(100)
      .optional()
      .describe("Optional explicit sets/rounds count (1-100); when omitted on a compatible EXERCISE alternative, inherits primary target automatically"),
    target_metric: z
      .enum(RoutineTargetMetricValues)
      .optional()
      .describe("For item_type='EXERCISE': optional target metric (REPS, CALORIES, TIME_SECONDS, METERS)"),
    target_mode: z
      .enum(RoutineTargetModeValues)
      .optional()
      .describe("For item_type='EXERCISE': FIXED or PER_SET (defaults to FIXED, or PER_SET when per_set_values is passed)"),
    fixed_value: z
      .number()
      .int()
      .min(0)
      .max(100000)
      .optional()
      .describe("For item_type='EXERCISE': target value per set when FIXED (must be > 0)"),
    per_set_values: z
      .array(z.number().int().min(0).max(100000))
      .max(100)
      .optional()
      .describe("For item_type='EXERCISE': per-set target values when PER_SET (0 = skip; at least one > 0)"),
    exercise_targets: z
      .array(makeDailyRoutineBlockExerciseTargetSchema())
      .max(30)
      .optional()
      .describe("For item_type='COMPLEX': optional per-routine exercise target overrides (does not mutate underlying Complex)"),
    wave_timer_seconds: z
      .array(z.number().int().min(30).max(600))
      .min(1)
      .max(100)
      .nullable()
      .optional()
      .describe("Optional incremental EMOM ('Wave Timer') per-set durations in seconds (30-600 each; null/omit clears)"),
    set_setup: makeExerciseSetSetupSchema().nullable()
      .optional()
      .describe("For item_type='EXERCISE': optional per-alternative bodybuilding/Heavy Duty set setup override (null/omit inherits primary)"),
  });

const makeDailyRoutineItemInputSchema = () =>
  z.object({
    item_type: z
      .enum(["COMPLEX", "EXERCISE", "BLOCK"])
      .describe("Constituent item type: 'COMPLEX' (preferred, saved Complex ref), 'EXERCISE' (standalone Exercise), or 'BLOCK' (deprecated alias normalized to 'COMPLEX')"),
    complex_id: z
      .number()
      .int()
      .min(1)
      .optional()
      .describe("For item_type='COMPLEX': preferred numeric Complex ID (takes precedence over `block_id`)"),
    complex_title: z
      .string()
      .min(1)
      .max(300)
      .optional()
      .describe("For item_type='COMPLEX': preferred Complex title (takes precedence over `block_title`, resolved case-insensitively)"),
    block_id: z
      .number()
      .int()
      .min(1)
      .optional()
      .describe("Deprecated alias for `complex_id`"),
    block_title: z
      .string()
      .min(1)
      .max(300)
      .optional()
      .describe("Deprecated alias for `complex_title`"),
    exercise_name: z
      .string()
      .min(1)
      .max(200)
      .optional()
      .describe("For item_type='EXERCISE': standalone exercise name (auto-created if missing)"),
    note: z
      .string()
      .max(1000)
      .optional()
      .describe("For item_type='EXERCISE': optional routine note / cue, e.g. 'Tempo 3010 · RIR 2'"),
    default_tracked_prs: z
      .array(makeDailyRoutineTrackedPrSlotSchema())
      .max(20)
      .optional()
      .describe("For item_type='EXERCISE': optional default tracked RM slots"),
    sets_count: z
      .number()
      .int()
      .min(1)
      .max(100)
      .optional()
      .describe("Optional configured sets/rounds count (1-100); omit to leave routine targets unset"),
    target_metric: z
      .enum(RoutineTargetMetricValues)
      .optional()
      .describe("For item_type='EXERCISE': optional target metric (REPS, CALORIES, TIME_SECONDS, METERS)"),
    target_mode: z
      .enum(RoutineTargetModeValues)
      .optional()
      .describe("For item_type='EXERCISE': FIXED or PER_SET (defaults to FIXED, or PER_SET when per_set_values is passed)"),
    fixed_value: z
      .number()
      .int()
      .min(0)
      .max(100000)
      .optional()
      .describe("For item_type='EXERCISE': target value per set when FIXED (must be > 0)"),
    per_set_values: z
      .array(z.number().int().min(0).max(100000))
      .max(100)
      .optional()
      .describe("For item_type='EXERCISE': per-set target values when PER_SET (0 = skip; at least one > 0)"),
    exercise_targets: z
      .array(makeDailyRoutineBlockExerciseTargetSchema())
      .max(30)
      .optional()
      .describe("For item_type='COMPLEX': optional per-routine exercise target overrides (does not mutate underlying Complex)"),
    wave_timer_seconds: z
      .array(z.number().int().min(30).max(600))
      .min(1)
      .max(100)
      .nullable()
      .optional()
      .describe("Optional incremental EMOM ('Wave Timer') per-set durations in seconds (30-600 each; null/omit clears)"),
    set_setup: makeExerciseSetSetupSchema().nullable()
      .optional()
      .describe("For item_type='EXERCISE': optional bodybuilding/Heavy Duty set setup (patterns, roles, load basis, effort, tempo, modifiers, tags; null/omit clears)"),
    alternatives: z
      .array(makeDailyRoutineAlternativeInputSchema())
      .max(20)
      .optional()
      .describe("Optional ordered list of 1-level alternative Complexes ('COMPLEX') or standalone Exercises ('EXERCISE') that can be swapped into this slot"),
  });

export const ListDailyRoutinesInputSchema = {
  query: z
    .string()
    .max(200)
    .optional()
    .describe("Optional case-insensitive filter across routine title, notes, constituent complexes, exercises, and configured alternatives"),
  limit: z
    .number()
    .int()
    .min(1)
    .max(200)
    .optional()
    .describe("Optional maximum number of Daily Routines to return"),
};

export const UpsertDailyRoutineInputSchema = {
  routine_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Optional numeric Daily Routine ID when updating or renaming an existing Daily Routine"),
  title: z
    .string()
    .min(1)
    .max(300)
    .describe("Daily Routine title, e.g. 'Push Power + Hypertrophy' or 'Lower Strength A'"),
  notes: z
    .string()
    .max(4000)
    .optional()
    .describe("Optional routine description or warm-up notes"),
  items: z
    .array(makeDailyRoutineItemInputSchema())
    .min(1)
    .max(50)
    .describe("Ordered list of Saved Complexes ('COMPLEX') and standalone Exercises ('EXERCISE')"),
};

export const DeleteDailyRoutineInputSchema = {
  routine_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Numeric Daily Routine ID to delete (provide `routine_id` or `title`)"),
  title: z
    .string()
    .min(1)
    .max(300)
    .optional()
    .describe("Exact Daily Routine title to delete (provide `routine_id` or `title`)"),
};

const makeDailyRoutinePrInputSchema = () =>
  z.object({
    movement_name: z
      .string()
      .min(1)
      .max(200)
      .describe("Movement name for this PR record"),
    rm_reps: z
      .number()
      .int()
      .min(1)
      .max(20)
      .describe("Rep max count (1-20)"),
    weight_kg: z
      .number()
      .min(0.1)
      .max(2000)
      .describe("PR weight achieved in kg"),
  });

const makeDailyRoutineLoggedItemInputSchema = () =>
  z.object({
    item_type: z
      .enum(["COMPLEX", "EXERCISE", "BLOCK"])
      .describe("Logged item type: 'COMPLEX' (preferred), 'EXERCISE' (standalone), or 'BLOCK' (deprecated alias normalized to 'COMPLEX')"),
    complex_id: z
      .number()
      .int()
      .min(1)
      .optional()
      .describe("For item_type='COMPLEX': preferred Complex ID (takes precedence over `block_id`)"),
    complex_title: z
      .string()
      .min(1)
      .max(300)
      .optional()
      .describe("For item_type='COMPLEX': preferred Complex title (takes precedence over `block_title`)"),
    block_id: z
      .number()
      .int()
      .min(1)
      .optional()
      .describe("Deprecated alias for `complex_id`"),
    block_title: z
      .string()
      .min(1)
      .max(300)
      .optional()
      .describe("Deprecated alias for `complex_title`"),
    exercise_name: z
      .string()
      .min(1)
      .max(200)
      .optional()
      .describe("For item_type='EXERCISE': standalone exercise name"),
    note: z
      .string()
      .max(1000)
      .optional()
      .describe("For item_type='EXERCISE': optional session/routine note preserved in `description`"),
    set_weights_kg: z
      .array(z.number().min(0).max(2000))
      .max(50)
      .optional()
      .describe("For item_type='EXERCISE' (or single-movement complex): ordered weight-only sets in kg"),
    shared_set_weights_kg: makeSharedSetWeightsSchema(),
    metric: z
      .enum(RoutineTargetMetricValues)
      .optional()
      .describe("For item_type='EXERCISE' (or single-movement complex): optional logging metric (REPS, CALORIES, TIME_SECONDS, METERS)"),
    sets: z
      .array(makeMultiMetricSetInputSchema())
      .max(50)
      .optional()
      .describe("For item_type='EXERCISE' (or single-movement complex): ordered multi-metric sets (`reps`, `weight_kg`, `metric_value`, `group_index`)"),
    exercise_logs: z
      .array(makeDailyRoutineBlockExerciseLogSchema())
      .max(30)
      .optional()
      .describe("For item_type='COMPLEX': ordered movement logs inside the complex"),
    achieved_prs: z
      .array(makeDailyRoutinePrInputSchema())
      .max(30)
      .optional()
      .describe("Optional PRs achieved on this item; recorded to `rep_maxes` and auto-inherited"),
    is_ad_hoc: z
      .boolean()
      .optional()
      .describe("When true (and `save_as_alternative_for_position` is omitted), logs this item as a one-off ad-hoc substitution with dailyRoutineId=null so routine analytics stay unpolluted"),
    save_as_alternative_for_position: z
      .number()
      .int()
      .min(0)
      .max(49)
      .optional()
      .describe("Optional 0-based routine slot position: appends this logged Complex/Exercise as a saved alternative on that slot in the matched Daily Routine and attributes the logged block to the routine"),
  });

export const LogDailyRoutineSessionInputSchema = {
  date: isoDateSchema().describe("Workout date in YYYY-MM-DD format"),
  routine_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Optional Daily Routine numeric ID to attribute & look up template items"),
  routine_title: z
    .string()
    .min(1)
    .max(300)
    .optional()
    .describe("Daily Routine title when attributing by title"),
  session_title: z
    .string()
    .min(1)
    .max(300)
    .optional()
    .describe("Optional session title override (defaults to resolved routine title)"),
  notes: z
    .string()
    .max(4000)
    .optional()
    .describe("Optional session notes"),
  cycle_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Optional cycle ID (defaults to active cycle)"),
  update_routine_template: z
    .boolean()
    .optional()
    .describe("When true and `routine_id`/`routine_title` resolves, updates the Daily Routine template structure to match `logged_items`"),
  logged_items: z
    .array(makeDailyRoutineLoggedItemInputSchema())
    .min(1)
    .max(50)
    .describe("Ordered list of logged Complexes (`COMPLEX`) and standalone Exercises (`EXERCISE`)"),
};

export const GetDailyRoutineProgressInputSchema = {
  routine_id: z
    .number()
    .int()
    .min(1)
    .optional()
    .describe("Daily Routine numeric ID (provide `routine_id` or `routine_title`)"),
  routine_title: z
    .string()
    .min(1)
    .max(300)
    .optional()
    .describe("Exact Daily Routine title (provide `routine_id` or `routine_title`)"),
};

export const WeightSubcycleTypeValues = [
  "FAT_LOSS",
  "RECOMPOSITION",
  "MUSCLE_GAIN",
  "WEIGHT_LOSS",
  "WEIGHT_GAIN",
] as const;

export type WeightSubcycleType = (typeof WeightSubcycleTypeValues)[number];
export type CanonicalWeightSubcycleType = "FAT_LOSS" | "RECOMPOSITION" | "MUSCLE_GAIN";

export function normalizeWeightSubcycleType(
  subcycleType?: WeightSubcycleType
): CanonicalWeightSubcycleType {
  switch (subcycleType) {
    case "FAT_LOSS":
    case "WEIGHT_LOSS":
      return "FAT_LOSS";
    case "MUSCLE_GAIN":
    case "WEIGHT_GAIN":
      return "MUSCLE_GAIN";
    case "RECOMPOSITION":
    default:
      return "RECOMPOSITION";
  }
}

const weightSubcycleTypeSchema = () =>
  z
    .enum(WeightSubcycleTypeValues)
    .describe(
      "Active subcycle regime: FAT_LOSS (-1.00% to -0.25%/wk), RECOMPOSITION (-0.25% to +0.25%/wk), or MUSCLE_GAIN (+0.25% to +0.75%/wk). Legacy aliases WEIGHT_LOSS and WEIGHT_GAIN are also accepted."
    );

export interface HorizonWeights {
  "7d": number;
  "14d": number;
  "21d": number;
  "28d": number;
}

export const DEFAULT_HORIZON_WEIGHTS: HorizonWeights = {
  "7d": 3,
  "14d": 4,
  "21d": 2,
  "28d": 1,
};

export const HorizonWeightsInputSchema = z
  .object({
    "7d": z.number().int().min(0).max(10).describe("Weight for 7D rolling average (0–10; 0 disables horizon)"),
    "14d": z.number().int().min(0).max(10).describe("Weight for 14D rolling average (0–10; 0 disables horizon)"),
    "21d": z.number().int().min(0).max(10).describe("Weight for 21D rolling average (0–10; 0 disables horizon)"),
    "28d": z.number().int().min(0).max(10).describe("Weight for 28D rolling average (0–10; 0 disables horizon)"),
  })
  .refine(
    (w) => w["7d"] + w["14d"] + w["21d"] + w["28d"] > 0,
    "At least one horizon weight must be greater than 0."
  );

export function parseHorizonWeightsString(raw: string): HorizonWeights | null {
  const match = /^\s*(\d+)\s*:\s*(\d+)\s*:\s*(\d+)\s*:\s*(\d+)\s*$/.exec(raw);
  if (!match) return null;
  const w7 = Number(match[1]);
  const w14 = Number(match[2]);
  const w21 = Number(match[3]);
  const w28 = Number(match[4]);
  const inRange = (v: number) => Number.isInteger(v) && v >= 0 && v <= 10;
  if (!inRange(w7) || !inRange(w14) || !inRange(w21) || !inRange(w28)) return null;
  if (w7 + w14 + w21 + w28 <= 0) return null;
  return { "7d": w7, "14d": w14, "21d": w21, "28d": w28 };
}

export function normalizeHorizonWeights(weights?: Partial<HorizonWeights>): HorizonWeights {
  if (!weights) return { ...DEFAULT_HORIZON_WEIGHTS };
  const clamp = (v: number | undefined, fallback: number) => {
    if (typeof v !== "number" || !Number.isFinite(v)) return fallback;
    return Math.min(10, Math.max(0, Math.round(v)));
  };
  const candidate: HorizonWeights = {
    "7d": clamp(weights["7d"], DEFAULT_HORIZON_WEIGHTS["7d"]),
    "14d": clamp(weights["14d"], DEFAULT_HORIZON_WEIGHTS["14d"]),
    "21d": clamp(weights["21d"], DEFAULT_HORIZON_WEIGHTS["21d"]),
    "28d": clamp(weights["28d"], DEFAULT_HORIZON_WEIGHTS["28d"]),
  };
  const sum = candidate["7d"] + candidate["14d"] + candidate["21d"] + candidate["28d"];
  return sum > 0 ? candidate : { ...DEFAULT_HORIZON_WEIGHTS };
}

export const GetWeightMomentumAnalyticsInputSchema = {
  subcycleType: weightSubcycleTypeSchema().optional().describe("Subcycle regime (defaults to RECOMPOSITION)"),
  cycleName: z.string().max(200).optional().describe("Optional cycle name (defaults to 'Active Cycle')"),
  cycleStartDate: isoDateSchema().optional().describe("Optional cycle start date in YYYY-MM-DD"),
  cycleFinishDate: isoDateSchema().optional().describe("Optional cycle finish date in YYYY-MM-DD"),
  asOfDate: isoDateSchema().optional().describe("Optional evaluation anchor date in YYYY-MM-DD (weigh-ins after it are ignored; defaults to the latest weigh-in date)"),
  horizonWeights: HorizonWeightsInputSchema.optional().describe("Optional custom weights (0–10 integers, sum > 0) for the 7D/14D/21D/28D Weekly Body Weight composite (defaults to 3:4:2:1)"),
  includeDailyTimeline: z.boolean().optional().describe("Whether to include the interpolated daily REAL/THEORETICAL timeline in the response"),
};

export interface DailyInterpolatedWeightPoint {
  date: string;
  weightKg: number;
  source: "REAL" | "THEORETICAL";
  dayIndexFromFirstReal: number;
}

export const SUBCYCLE_CORRIDORS: Record<
  CanonicalWeightSubcycleType,
  { minPct: number; maxPct: number; label: string }
> = {
  FAT_LOSS: { minPct: -1.0, maxPct: -0.25, label: "Fat Loss" },
  RECOMPOSITION: { minPct: -0.25, maxPct: 0.25, label: "Recomposition" },
  MUSCLE_GAIN: { minPct: 0.25, maxPct: 0.75, label: "Muscle Gain" },
};

function addDaysIso(isoDate: string, days: number): string {
  const ms = Date.parse(`${isoDate}T00:00:00Z`) + days * 86_400_000;
  return new Date(ms).toISOString().slice(0, 10);
}

function diffDaysIso(fromIso: string, toIso: string): number {
  const fromMs = Date.parse(`${fromIso}T00:00:00Z`);
  const toMs = Date.parse(`${toIso}T00:00:00Z`);
  return Math.round((toMs - fromMs) / 86_400_000);
}

function roundTo(val: number, decimals: number): number {
  const factor = Math.pow(10, decimals);
  return Math.round(val * factor) / factor;
}

export function classifyZone(momentumPct: number): string {
  if (momentumPct < -1.0) return "POSSIBLE_MUSCLE_LOSS";
  if (momentumPct < -0.25) return "FAT_LOSS";
  if (momentumPct <= 0.25) return "RECOMPOSITION";
  if (momentumPct <= 0.75) return "MUSCLE_GAIN";
  return "SUBOPTIMAL_MUSCLE_GAIN";
}

export function evaluateMomentumDiagnostic(
  momentumPct: number | null,
  subcycleType: CanonicalWeightSubcycleType,
  calibrationDay: number = 1
): {
  status: string;
  severity: "OPTIMAL_GREEN" | "WARNING_AMBER" | "CRITICAL_RED" | "NEUTRAL";
  badge: string;
  message: string | null;
} {
  if (momentumPct === null) {
    const clampedDay = Math.min(Math.max(calibrationDay, 1), 8);
    return {
      status: "CALIBRATING",
      severity: "NEUTRAL",
      badge: `Calibrating (Day ${clampedDay}/8)`,
      message: "Collecting initial 8-day baseline to calculate weekly momentum.",
    };
  }
  if (momentumPct < -1.0) {
    return {
      status: "POSSIBLE_MUSCLE_LOSS",
      severity: "CRITICAL_RED",
      badge: "Possible muscle loss",
      message: "Losing faster than -1.00%/wk. High risk of lean muscle loss.",
    };
  }
  if (momentumPct > 0.75) {
    return {
      status: "SUBOPTIMAL_MUSCLE_GAIN",
      severity: "CRITICAL_RED",
      badge: "Suboptimal muscle gain",
      message: "Gaining faster than +0.75%/wk. Surplus exceeds optimal muscle synthesis rate.",
    };
  }
  switch (subcycleType) {
    case "FAT_LOSS":
      if (momentumPct <= -0.25) {
        return {
          status: "ON_TARGET",
          severity: "OPTIMAL_GREEN",
          badge: "Optimal",
          message: null,
        };
      }
      if (momentumPct < 0.0) {
        return {
          status: "SLOW_FAT_LOSS_PACE",
          severity: "WARNING_AMBER",
          badge: "Slow fat loss pace",
          message: "Deficit is below -0.25%/wk. Increase deficit slightly to hit target range.",
        };
      }
      return {
        status: "OUT_OF_FAT_LOSS_RANGE",
        severity: "CRITICAL_RED",
        badge: "Out of fat loss range",
        message: "Weight is stable or increasing. You are outside a caloric deficit.",
      };
    case "RECOMPOSITION":
      if (momentumPct < -0.25) {
        return {
          status: "WARNING_FAT_LOSS_PHASE",
          severity: "WARNING_AMBER",
          badge: "Warning: Fat loss phase",
          message: "Pace is below -0.25%/wk. Warning: You are currently in a fat loss phase.",
        };
      }
      if (momentumPct <= 0.25) {
        return {
          status: "ON_TARGET",
          severity: "OPTIMAL_GREEN",
          badge: "Optimal",
          message: null,
        };
      }
      return {
        status: "WARNING_MUSCLE_GAIN_PHASE",
        severity: "WARNING_AMBER",
        badge: "Warning: Muscle gain phase",
        message: "Pace exceeds +0.25%/wk. Warning: You are currently in a muscle gain phase.",
      };
    case "MUSCLE_GAIN":
      if (momentumPct <= 0.0) {
        return {
          status: "OUT_OF_MUSCLE_GAIN_RANGE",
          severity: "CRITICAL_RED",
          badge: "Out of muscle gain range",
          message: "Weight is stable or dropping. Caloric surplus required for muscle gain.",
        };
      }
      if (momentumPct < 0.25) {
        return {
          status: "SLOW_MUSCLE_GAIN_PACE",
          severity: "WARNING_AMBER",
          badge: "Slow muscle gain pace",
          message: "Surplus is below +0.25%/wk. Increase intake slightly to optimize growth.",
        };
      }
      return {
        status: "ON_TARGET",
        severity: "OPTIMAL_GREEN",
        badge: "Optimal",
        message: null,
      };
  }
}

function classifyStatus(
  momentumPct: number | null,
  subcycleType: CanonicalWeightSubcycleType,
  calibrationDay: number = 1
): string {
  return evaluateMomentumDiagnostic(momentumPct, subcycleType, calibrationDay).status;
}

export interface DailyWeightAnalyticsRow {
  date: string;
  real_weight_kg: number | null;
  interpolated_weight_kg: number;
  is_interpolated: boolean;
  entry_type: "REAL" | "THEORETICAL";
  day_index: number;
  avg_7d: number;
  avg_14d: number;
  avg_21d: number;
  avg_28d: number;
  weekly_body_weight_kg: number;
  weekly_rate_kg: number | null;
  momentum_pct: number | null;
  status: string;
  zone: string | null;
  notes: string;
}

interface DailyWeightSnapshot extends DailyInterpolatedWeightPoint {
  notes: string;
  avg7d: number;
  avg14d: number;
  avg21d: number;
  avg28d: number;
  weeklyComposite: number;
}

function buildDailyWeightSnapshots(
  entries: Array<{
    date?: string | number;
    isoDate?: string;
    weightKg: number;
    notes?: string;
    isDeleted?: boolean;
  }>,
  options: { asOfDate?: string; horizonWeights?: Partial<HorizonWeights> } = {}
): {
  snapshots: DailyWeightSnapshot[];
  firstRealDate: string;
  lastRealDate: string;
  effectiveAsOf: string;
  resolvedWeights: HorizonWeights;
} {
  const resolvedWeights = normalizeHorizonWeights(options.horizonWeights);
  const w7 = resolvedWeights["7d"];
  const w14 = resolvedWeights["14d"];
  const w21 = resolvedWeights["21d"];
  const w28 = resolvedWeights["28d"];
  const wSum = w7 + w14 + w21 + w28;

  const validMap = new Map<string, { weightKg: number; notes: string }>();
  for (const e of entries) {
    const resolvedDate = typeof e.isoDate === "string" ? e.isoDate : String(e.date ?? "");
    // Parity with Android interpolateDailyWeightTimeline(referenceDate): weigh-ins after asOfDate are excluded.
    const isAfterAsOf = options.asOfDate !== undefined && resolvedDate > options.asOfDate;
    if (!e.isDeleted && !isAfterAsOf && e.weightKg > 0 && isValidIsoDate(resolvedDate)) {
      validMap.set(resolvedDate, {
        weightKg: e.weightKg,
        notes: typeof e.notes === "string" ? e.notes : "",
      });
    }
  }
  const realPoints = Array.from(validMap.entries())
    .sort((a, b) => a[0].localeCompare(b[0]))
    .map(([date, v]) => ({ date, weightKg: v.weightKg, notes: v.notes }));

  const firstRealDate = realPoints[0]?.date ?? options.asOfDate ?? new Date().toISOString().slice(0, 10);
  const lastRealDate = realPoints[realPoints.length - 1]?.date ?? firstRealDate;
  const effectiveAsOf = options.asOfDate ?? lastRealDate;

  const dailyPoints: Array<DailyInterpolatedWeightPoint & { notes: string }> = [];
  if (realPoints.length > 0) {
    let dayIndex = 1;
    for (let i = 0; i < realPoints.length; i++) {
      const a = realPoints[i];
      dailyPoints.push({
        date: a.date,
        weightKg: a.weightKg,
        source: "REAL",
        dayIndexFromFirstReal: dayIndex++,
        notes: a.notes,
      });
      if (i < realPoints.length - 1) {
        const b = realPoints[i + 1];
        const deltaT = diffDaysIso(a.date, b.date);
        for (let k = 1; k < deltaT; k++) {
          const interpWeight = a.weightKg + (k * (b.weightKg - a.weightKg)) / deltaT;
          dailyPoints.push({
            date: addDaysIso(a.date, k),
            weightKg: interpWeight,
            source: "THEORETICAL",
            dayIndexFromFirstReal: dayIndex++,
            notes: "",
          });
        }
      }
    }
    const lastReal = realPoints[realPoints.length - 1];
    const trailingDays = diffDaysIso(lastReal.date, effectiveAsOf);
    for (let k = 1; k <= trailingDays; k++) {
      dailyPoints.push({
        date: addDaysIso(lastReal.date, k),
        weightKg: lastReal.weightKg,
        source: "THEORETICAL",
        dayIndexFromFirstReal: dayIndex++,
        notes: "",
      });
    }
  }

  const snapshots: DailyWeightSnapshot[] = dailyPoints.map((pt, idx) => {
    const windowAvg = (n: number) => {
      const count = Math.min(idx + 1, n);
      let sum = 0;
      for (let j = idx - count + 1; j <= idx; j++) {
        sum += dailyPoints[j].weightKg;
      }
      return sum / count;
    };
    const avg7d = windowAvg(7);
    const avg14d = windowAvg(14);
    const avg21d = windowAvg(21);
    const avg28d = windowAvg(28);
    const weeklyComposite = (w7 * avg7d + w14 * avg14d + w21 * avg21d + w28 * avg28d) / wSum;
    return {
      ...pt,
      avg7d,
      avg14d,
      avg21d,
      avg28d,
      weeklyComposite,
    };
  });

  return { snapshots, firstRealDate, lastRealDate, effectiveAsOf, resolvedWeights };
}

/**
 * Computes the complete per-day weight analytics time series (linear interpolation, 7D/14D/21D/28D
 * moving averages, configurable Weekly Body Weight composite, and momentum %/status/zone) in chronological
 * ascending order, maintaining exact mathematical parity with `computeWeightMomentumAnalytics`.
 */
export function computeDailyWeightSeries(
  entries: Array<{
    date?: string | number;
    isoDate?: string;
    weightKg: number;
    notes?: string;
    isDeleted?: boolean;
  }>,
  options: { subcycleType?: WeightSubcycleType; asOfDate?: string; horizonWeights?: Partial<HorizonWeights> } = {}
): DailyWeightAnalyticsRow[] {
  const subcycleType: CanonicalWeightSubcycleType = normalizeWeightSubcycleType(options.subcycleType);
  const { snapshots } = buildDailyWeightSnapshots(entries, {
    asOfDate: options.asOfDate,
    horizonWeights: options.horizonWeights,
  });

  return snapshots.map((curr, idx) => {
    const prev7 = idx >= 7 ? snapshots[idx - 7] : undefined;
    const weeklyRateKg = prev7
      ? roundTo(curr.weeklyComposite - prev7.weeklyComposite, 2)
      : null;
    const momentumPct =
      prev7 && prev7.weeklyComposite > 0
        ? roundTo(((curr.weeklyComposite - prev7.weeklyComposite) / prev7.weeklyComposite) * 100, 2)
        : null;
    const calibrationDay = Math.min(idx + 1, 8);
    const diagnostic = evaluateMomentumDiagnostic(momentumPct, subcycleType, calibrationDay);

    return {
      date: curr.date,
      real_weight_kg: curr.source === "REAL" ? roundTo(curr.weightKg, 2) : null,
      interpolated_weight_kg: roundTo(curr.weightKg, 2),
      is_interpolated: curr.source === "THEORETICAL",
      entry_type: curr.source,
      day_index: curr.dayIndexFromFirstReal,
      avg_7d: roundTo(curr.avg7d, 2),
      avg_14d: roundTo(curr.avg14d, 2),
      avg_21d: roundTo(curr.avg21d, 2),
      avg_28d: roundTo(curr.avg28d, 2),
      weekly_body_weight_kg: roundTo(curr.weeklyComposite, 2),
      weekly_rate_kg: weeklyRateKg,
      momentum_pct: momentumPct,
      status: diagnostic.status,
      zone: momentumPct !== null ? classifyZone(momentumPct) : null,
      notes: curr.source === "REAL" ? curr.notes : "",
    };
  });
}

/**
 * Pure deterministic multi-horizon (7D/14D/21D/28D) and configurable (default 3:4:2:1) Weekly Body Weight momentum
 * analytics engine matching Android FatLossAnalytics.computeCycleMomentumState().
 */
export function computeWeightMomentumAnalytics(
  entries: Array<{ date?: string | number; isoDate?: string; weightKg: number; isDeleted?: boolean }>,
  options: {
    subcycleType?: WeightSubcycleType;
    cycleName?: string;
    cycleStartDate?: string;
    cycleFinishDate?: string;
    asOfDate?: string;
    horizonWeights?: Partial<HorizonWeights>;
    includeDailyTimeline?: boolean;
  } = {}
) {
  const subcycleType: CanonicalWeightSubcycleType = normalizeWeightSubcycleType(options.subcycleType);
  const cycleName = options.cycleName ?? "Active Cycle";
  const corridor = SUBCYCLE_CORRIDORS[subcycleType];

  const { snapshots, firstRealDate, effectiveAsOf, resolvedWeights } = buildDailyWeightSnapshots(entries, {
    asOfDate: options.asOfDate,
    horizonWeights: options.horizonWeights,
  });

  const totalTimelineDays = snapshots.length;
  const calibrationDay = Math.min(totalTimelineDays, 8);
  const calibrationComplete = totalTimelineDays >= 8;

  const startDate = options.cycleStartDate ?? firstRealDate;
  // Parity with Android: open-ended cycles default to cycle start + 8 weeks.
  const finishDate = options.cycleFinishDate ?? addDaysIso(options.cycleStartDate ?? effectiveAsOf, 56);
  const daysRemaining = Math.max(0, diffDaysIso(effectiveAsOf, finishDate));
  const weeksRemaining = roundTo(daysRemaining / 7, 2);

  const latest = snapshots[snapshots.length - 1];
  const prev7 = snapshots.length >= 8 ? snapshots[snapshots.length - 8] : undefined;

  const currentCompositeKg = latest ? roundTo(latest.weeklyComposite, 2) : null;
  const prevCompositeKg = prev7 ? roundTo(prev7.weeklyComposite, 2) : null;
  const compositeRateKg =
    latest && prev7 ? roundTo(latest.weeklyComposite - prev7.weeklyComposite, 2) : null;
  const compositeMomentumPct =
    latest && prev7 && prev7.weeklyComposite > 0
      ? roundTo(((latest.weeklyComposite - prev7.weeklyComposite) / prev7.weeklyComposite) * 100, 2)
      : null;

  const minWeeklyKg =
    latest ? roundTo(latest.weeklyComposite * (corridor.minPct / 100), 2) : null;
  const maxWeeklyKg =
    latest ? roundTo(latest.weeklyComposite * (corridor.maxPct / 100), 2) : null;

  const projectedMinKg =
    latest
      ? roundTo(latest.weeklyComposite * Math.pow(1 + corridor.minPct / 100, daysRemaining / 7), 1)
      : null;
  const projectedMaxKg =
    latest
      ? roundTo(latest.weeklyComposite * Math.pow(1 + corridor.maxPct / 100, daysRemaining / 7), 1)
      : null;

  const estimatedFinishMomentumKg =
    latest && compositeMomentumPct !== null
      ? roundTo(
          latest.weeklyComposite *
            Math.pow(Math.max(0, 1 + compositeMomentumPct / 100), daysRemaining / 7),
          1
        )
      : null;
  const estimatedFinishPaceKg =
    latest && compositeRateKg !== null
      ? roundTo(
          Math.max(0, latest.weeklyComposite + compositeRateKg * (daysRemaining / 7)),
          1
        )
      : null;

  function buildHorizon(
    currVal: number | undefined,
    prevVal: number | undefined
  ) {
    if (currVal === undefined) {
      return {
        avg_kg: null,
        rate_kg_wk: null,
        momentum_pct_wk: null,
        status: "CALIBRATING",
      };
    }
    const rate = prevVal !== undefined ? roundTo(currVal - prevVal, 2) : null;
    const pct =
      prevVal !== undefined && prevVal > 0
        ? roundTo(((currVal - prevVal) / prevVal) * 100, 2)
        : null;
    return {
      avg_kg: roundTo(currVal, 2),
      rate_kg_wk: rate,
      momentum_pct_wk: pct,
      status: classifyStatus(pct, subcycleType, calibrationDay),
    };
  }

  const compositeDiagnostic = evaluateMomentumDiagnostic(
    compositeMomentumPct,
    subcycleType,
    calibrationDay
  );

  return {
    cycle_metadata: {
      cycle_name: cycleName,
      subcycle_type: subcycleType,
      subcycle_label: corridor.label,
      start_date: startDate,
      finish_date: finishDate,
      weeks_remaining: weeksRemaining,
      calibration_complete: calibrationComplete,
      calibration_day: calibrationDay,
      total_timeline_days: totalTimelineDays,
    },
    target_corridor: {
      min_weekly_pct: corridor.minPct,
      max_weekly_pct: corridor.maxPct,
      min_weekly_kg: minWeeklyKg,
      max_weekly_kg: maxWeeklyKg,
    },
    global_safety_bounds: {
      possible_muscle_loss_below_pct: -1.0,
      suboptimal_muscle_gain_above_pct: 0.75,
    },
    projected_finish_weight: {
      min_kg: projectedMinKg,
      max_kg: projectedMaxKg,
    },
    weekly_body_weight_composite: {
      formula_weights: { ...resolvedWeights },
      current_kg: currentCompositeKg,
      previous_week_kg: prevCompositeKg,
      weekly_rate_kg: compositeRateKg,
      weekly_momentum_pct: compositeMomentumPct,
      estimated_finish_weight_momentum_kg: estimatedFinishMomentumKg,
      estimated_finish_weight_pace_kg: estimatedFinishPaceKg,
      status: compositeDiagnostic.status,
      diagnostic_code: compositeDiagnostic.status,
      severity: compositeDiagnostic.severity,
      diagnostic_badge: compositeDiagnostic.badge,
      diagnostic_message: compositeDiagnostic.message,
      zone: compositeMomentumPct !== null ? classifyZone(compositeMomentumPct) : null,
    },
    horizons: {
      "7d": buildHorizon(latest?.avg7d, prev7?.avg7d),
      "14d": buildHorizon(latest?.avg14d, prev7?.avg14d),
      "21d": buildHorizon(latest?.avg21d, prev7?.avg21d),
      "28d": buildHorizon(latest?.avg28d, prev7?.avg28d),
    },
    ...(options.includeDailyTimeline
      ? {
          daily_timeline: snapshots.map((pt) => ({
            date: pt.date,
            weight_kg: roundTo(pt.weightKg, 2),
            source: pt.source,
            day_index: pt.dayIndexFromFirstReal,
          })),
        }
      : {}),
  };
}

export const makeListDateRangeInputSchema = () => ({
  startDate: isoDateSchema().optional().describe("Start date filter (YYYY-MM-DD, inclusive)"),
  endDate: isoDateSchema().optional().describe("End date filter (YYYY-MM-DD, inclusive)"),
});

export const ListDateRangeInputSchema = makeListDateRangeInputSchema();

/**
 * Formats adaptive CycleGoal metadata header matching CycleGoal.encodeMetadata() in Android.
 */
export function encodeCycleGoalMetadata(
  rawNotes: string,
  goalMetric: "WEIGHT" | "CALORIES" | "REPS" = "WEIGHT",
  timeWindowMinutes?: number
): string {
  const stripped = rawNotes
    .replace(/^\[metric=(WEIGHT|CALORIES|REPS),window=(OPEN|\d+)\]\s*/i, "")
    .trim();
  if (goalMetric === "WEIGHT") {
    return stripped;
  }
  const windowToken =
    timeWindowMinutes !== undefined && timeWindowMinutes > 0
      ? String(timeWindowMinutes)
      : "OPEN";
  const header = `[metric=${goalMetric},window=${windowToken}]`;
  return stripped.length === 0 ? header : `${header} ${stripped}`;
}

/**
 * Parses CycleGoal metadata header matching CycleGoal.parseMetadata() in Android.
 */
export function parseCycleGoalMetadata(rawNotes?: string): {
  goalMetric: "WEIGHT" | "CALORIES" | "REPS";
  timeWindowMinutes?: number;
  cleanNotes: string;
} {
  const input = rawNotes ?? "";
  const match = /^\[metric=(WEIGHT|CALORIES|REPS),window=(OPEN|\d+)\]\s*(.*)$/is.exec(input);
  if (!match) {
    return { goalMetric: "WEIGHT", cleanNotes: input.trim() };
  }
  const rawMetric = match[1].toUpperCase();
  const goalMetric: "WEIGHT" | "CALORIES" | "REPS" =
    rawMetric === "CALORIES" ? "CALORIES" : rawMetric === "REPS" ? "REPS" : "WEIGHT";
  const windowStr = match[2].toUpperCase();
  const timeWindowMinutes = windowStr === "OPEN" ? undefined : Number(windowStr);
  return {
    goalMetric,
    timeWindowMinutes,
    cleanNotes: (match[3] ?? "").trim(),
  };
}

// ============================================================================
// Routine Builder v2 (`[rb_v2=...]`) Codec — 100% Parity with Android RoutineTargetCodec.kt
// ============================================================================

export const AVAILABLE_BLOCK_FORMAT = "AVAILABLE_BLOCK";
export const DAILY_ROUTINE_FORMAT = "DAILY_ROUTINE";
export const DAILY_ROUTINE_BLOCK_ITEM_FORMAT = "DR_BLOCK";
export const DAILY_ROUTINE_EXERCISE_ITEM_FORMAT = "DR_EXERCISE";
export const STANDALONE_EXERCISE_SESSION_FORMAT = "STANDALONE_EXERCISE";

export interface TrackedPrSlotSpec {
  movementName: string;
  rmReps: number;
}

export interface DecodedDailyRoutineItemHeader {
  itemType: "BLOCK" | "EXERCISE";
  refId: number;
  refName: string;
}

const RB_V2_HEADER_LINE_REGEX = /^\[rb_v2=([^\r\n\]]*)\](?:\r?\n)?/i;
const AB_PRS_HEADER_LINE_REGEX = /^\[ab_prs=([^\r\n\]]*)\](?:\r?\n)?/i;
const AB_PRS_GLOBAL_REGEX = /\[ab_prs=([^\]]*)\]/gi;
const DR_ITEM_HEADER_LINE_REGEX = /^\[dr_item=([^\r\n\]]*)\](?:\r?\n)?/i;
const DR_ITEM_SEARCH_REGEX = /\[dr_item=([^\]]*)\]/i;
const DR_ALTS_HEADER_LINE_REGEX = /^\[dr_alts=([^\r\n\]]*)\](?:\r?\n)?/i;
const DR_ALTS_SEARCH_REGEX = /\[dr_alts=([^\]]*)\]/i;
const DR_TIMER_HEADER_LINE_REGEX = /^\[dr_timer=([^\r\n\]]*)\](?:\r?\n)?/i;
const DR_TIMER_SEARCH_REGEX = /\[dr_timer=([^\]]*)\]/i;
const LOG_METRIC_HEADER_LINE_REGEX = /^\[log_metric=([^\r\n\]]*)\](?:\r?\n)?/i;
const LOG_METRIC_SEARCH_REGEX = /\[log_metric=([^\]]*)\]/i;

export const WAVE_TIMER_MIN_SECONDS = 30;
export const WAVE_TIMER_MAX_SECONDS = 600;

export function normalizeWaveTimerSeconds(
  raw?: number[] | null
): number[] | null {
  if (!Array.isArray(raw) || raw.length === 0) return null;
  const values: number[] = [];
  for (const entry of raw) {
    if (typeof entry !== "number" || !Number.isFinite(entry)) return null;
    const rounded = Math.trunc(entry);
    if (rounded < WAVE_TIMER_MIN_SECONDS || rounded > WAVE_TIMER_MAX_SECONDS) {
      return null;
    }
    values.push(rounded);
  }
  return values;
}

export function encodeDailyRoutineTimerHeader(
  waveSeconds?: number[] | null
): string {
  const normalized = normalizeWaveTimerSeconds(waveSeconds);
  if (!normalized) return "";
  return `[dr_timer=wave:${normalized.join(".")}]`;
}

export function decodeDailyRoutineTimerHeader(
  notes?: string | null
): number[] | null {
  if (!notes) return null;
  const match = DR_TIMER_SEARCH_REGEX.exec(notes);
  if (!match) return null;
  const payload = (match[1] ?? "").trim();
  if (!/^wave:/i.test(payload)) return null;
  const rawList = payload.slice(payload.indexOf(":") + 1).trim();
  if (!rawList) return null;
  const parsed: number[] = [];
  for (const token of rawList.split(".")) {
    const trimmed = token.trim();
    if (!/^\d+$/.test(trimmed)) return null;
    const n = Number.parseInt(trimmed, 10);
    if (n < WAVE_TIMER_MIN_SECONDS || n > WAVE_TIMER_MAX_SECONDS) return null;
    parsed.push(n);
  }
  return parsed.length > 0 ? parsed : null;
}

export function isDailyRoutineFormat(defaultFormat?: string | null): boolean {
  return (defaultFormat ?? "").trim().toUpperCase() === DAILY_ROUTINE_FORMAT;
}

export function routineNaturalKey(name: string, defaultFormat?: string | null): string {
  const prefix = isDailyRoutineFormat(defaultFormat) ? "dr" : "ab";
  return `${prefix}:${name.trim().toLowerCase()}`;
}

export function encodeDailyRoutineBlockHeader(blockId: number, blockTitle: string): string {
  const encoded = encodeURIComponent(blockTitle.trim()).replace(/%20/g, "+");
  return `[dr_item=BLOCK:id=${Math.max(0, Math.trunc(blockId))}:title=${encoded}]`;
}

export function encodeDailyRoutineExerciseHeader(exerciseId: number, exerciseName: string): string {
  const encoded = encodeURIComponent(exerciseName.trim()).replace(/%20/g, "+");
  return `[dr_item=EXERCISE:id=${Math.max(0, Math.trunc(exerciseId))}:name=${encoded}]`;
}

export function decodeDailyRoutineItemHeader(
  notes?: string | null
): DecodedDailyRoutineItemHeader | null {
  if (!notes) return null;
  const match = DR_ITEM_SEARCH_REGEX.exec(notes);
  if (!match) return null;
  const payload = (match[1] ?? "").trim();
  if (!payload) return null;
  const parts = payload.split(":");
  const typeToken = (parts[0] ?? "").trim().toUpperCase();
  if (typeToken !== "BLOCK" && typeToken !== "EXERCISE") return null;
  let refId = 0;
  let refName = "";
  for (const part of parts.slice(1)) {
    const eqIdx = part.indexOf("=");
    if (eqIdx <= 0) continue;
    const key = part.slice(0, eqIdx).trim().toLowerCase();
    const val = part.slice(eqIdx + 1).trim();
    if (key === "id") {
      const parsed = Number.parseInt(val, 10);
      refId = Number.isFinite(parsed) && parsed > 0 ? parsed : 0;
    } else if (key === "title" || key === "name") {
      try {
        refName = decodeURIComponent(val.replace(/\+/g, " ")).trim();
      } catch {
        refName = val.replace(/\+/g, " ").trim();
      }
    }
  }
  return { itemType: typeToken, refId, refName };
}
// Must match Android `RoutineTargetCodec.SINGLE_EFFORT_FORMATS` exactly.
const SINGLE_EFFORT_ROUTINE_FORMATS = new Set(["amrap", "for time", "chipper", "death by", "time cap"]);

export function defaultFixedForRoutineMetric(metric: RoutineTargetMetric): number {
  switch (metric) {
    case "CALORIES":
      return 15;
    case "TIME_SECONDS":
      return 45;
    case "METERS":
      return 250;
    case "REPS":
    default:
      return 8;
  }
}

export function inferRoutineTargetMetricFromLibraryMetric(metricType?: string): RoutineTargetMetric {
  switch ((metricType ?? "").toUpperCase()) {
    case "CALORIES":
      return "CALORIES";
    case "TIME":
      return "TIME_SECONDS";
    case "DISTANCE":
      return "METERS";
    case "WEIGHT":
    case "REPS":
    default:
      return "REPS";
  }
}

export function inferLibraryMetricTypeFromRoutineTarget(
  metric?: RoutineTargetMetric,
  category?: string
): string {
  switch (metric) {
    case "CALORIES":
      return "CALORIES";
    case "TIME_SECONDS":
      return "TIME";
    case "METERS":
      return "DISTANCE";
    case "REPS":
    default:
      return (category ?? "").toUpperCase() === "GYMNASTICS" ? "REPS" : "WEIGHT";
  }
}

export function defaultSetsForRoutineFormat(format?: string): number {
  const normalized = (format ?? "").trim().toLowerCase();
  if (SINGLE_EFFORT_ROUTINE_FORMATS.has(normalized)) return 1;
  if (normalized === "tabata") return 8;
  return 4;
}

export function resizeRoutinePerSetValues(
  currentValues: number[],
  fallbackFixed: number,
  newSetsCount: number
): number[] {
  const targetCount = Math.max(1, Math.trunc(newSetsCount));
  if (currentValues.length === 0) {
    const fill = Math.max(0, Math.trunc(fallbackFixed));
    return Array.from({ length: targetCount }, () => fill);
  }
  const clean = currentValues.map((v) => Math.max(0, Math.trunc(v)));
  if (clean.length === targetCount) return clean;
  if (targetCount < clean.length) return clean.slice(0, targetCount);
  const lastVal = clean[clean.length - 1];
  return [...clean, ...Array.from({ length: targetCount - clean.length }, () => lastVal)];
}

export function normalizeRoutineTargetMetricToken(
  raw?: string | null
): RoutineTargetMetric | null {
  const token = (raw ?? "").trim().toUpperCase();
  if (token === "REPS" || token === "REP") return "REPS";
  if (token === "CALORIES" || token === "CAL") return "CALORIES";
  if (
    token === "TIME_SECONDS" ||
    token === "TIME" ||
    token === "SECONDS" ||
    token === "SEC" ||
    token === "S"
  ) {
    return "TIME_SECONDS";
  }
  if (
    token === "METERS" ||
    token === "METER" ||
    token === "DISTANCE" ||
    token === "M"
  ) {
    return "METERS";
  }
  return null;
}

export function routineMetricCompactUnit(
  metric: RoutineTargetMetric
): "reps" | "cal" | "s" | "m" {
  switch (metric) {
    case "CALORIES":
      return "cal";
    case "TIME_SECONDS":
      return "s";
    case "METERS":
      return "m";
    case "REPS":
    default:
      return "reps";
  }
}

export function encodeLogMetricHeader(metric: RoutineTargetMetric): string {
  return `[log_metric=${metric}]`;
}

export function decodeLogMetricHeader(
  notes?: string | null
): RoutineTargetMetric | null {
  if (!notes) return null;
  const match = LOG_METRIC_SEARCH_REGEX.exec(notes);
  if (!match) return null;
  return normalizeRoutineTargetMetricToken(match[1]);
}

export function encodeNotesWithLogMetric(
  rawNotes: string | undefined | null,
  metric?: RoutineTargetMetric | null
): string {
  const clean = extractCleanRoutineNotes(rawNotes ?? "");
  if (!metric) return clean;
  const header = encodeLogMetricHeader(metric);
  return clean.length === 0 ? header : `${header}\n${clean}`;
}

export function resolveSessionBlockMetric(
  blockNotes: string | undefined | null,
  sets: Array<{
    reps?: number | null;
    weight?: number | null;
    metricValue?: number | null;
  }>,
  exerciseMetricType?: string | null
): RoutineTargetMetric {
  const explicit = decodeLogMetricHeader(blockNotes);
  if (explicit) return explicit;
  const hasPositiveMetricValue = sets.some((s) => Number(s.metricValue) > 0);
  const hasPositiveWeight = sets.some((s) => Number(s.weight) > 0);
  if (hasPositiveMetricValue && !hasPositiveWeight) {
    switch ((exerciseMetricType ?? "").trim().toUpperCase()) {
      case "CALORIES":
        return "CALORIES";
      case "TIME":
        return "TIME_SECONDS";
      case "DISTANCE":
        return "METERS";
      default:
        return "CALORIES";
    }
  }
  if (hasPositiveWeight) return "REPS";
  if (exerciseMetricType) {
    return inferRoutineTargetMetricFromLibraryMetric(exerciseMetricType);
  }
  return "REPS";
}

function findLeadingRbV2HeaderMatch(notes?: string): RegExpExecArray | null {
  if (!notes) return null;
  let remaining = notes.trimStart();
  while (remaining.length > 0) {
    const rbMatch = RB_V2_HEADER_LINE_REGEX.exec(remaining);
    if (rbMatch) return rbMatch;
    if (DR_ITEM_HEADER_LINE_REGEX.test(remaining)) {
      remaining = remaining.replace(DR_ITEM_HEADER_LINE_REGEX, "").trimStart();
      continue;
    }
    if (DR_ALTS_HEADER_LINE_REGEX.test(remaining)) {
      remaining = remaining.replace(DR_ALTS_HEADER_LINE_REGEX, "").trimStart();
      continue;
    }
    if (DR_TIMER_HEADER_LINE_REGEX.test(remaining)) {
      remaining = remaining.replace(DR_TIMER_HEADER_LINE_REGEX, "").trimStart();
      continue;
    }
    if (DR_SETUP_HEADER_LINE_REGEX.test(remaining)) {
      remaining = remaining.replace(DR_SETUP_HEADER_LINE_REGEX, "").trimStart();
      continue;
    }
    if (SET_META_HEADER_LINE_REGEX.test(remaining)) {
      remaining = remaining.replace(SET_META_HEADER_LINE_REGEX, "").trimStart();
      continue;
    }
    if (AB_PRS_HEADER_LINE_REGEX.test(remaining)) {
      remaining = remaining.replace(AB_PRS_HEADER_LINE_REGEX, "").trimStart();
      continue;
    }
    if (LOG_METRIC_HEADER_LINE_REGEX.test(remaining)) {
      remaining = remaining.replace(LOG_METRIC_HEADER_LINE_REGEX, "").trimStart();
      continue;
    }
    break;
  }
  return null;
}

export function hasStructuredRoutineHeader(notes?: string): boolean {
  return findLeadingRbV2HeaderMatch(notes) !== null;
}

export function extractCleanRoutineNotes(notes?: string): string {
  if (!notes) return "";
  let remaining = notes.trimStart();
  while (true) {
    if (DR_ITEM_HEADER_LINE_REGEX.test(remaining)) {
      remaining = remaining.replace(DR_ITEM_HEADER_LINE_REGEX, "").trimStart();
      continue;
    }
    if (DR_ALTS_HEADER_LINE_REGEX.test(remaining)) {
      remaining = remaining.replace(DR_ALTS_HEADER_LINE_REGEX, "").trimStart();
      continue;
    }
    if (DR_TIMER_HEADER_LINE_REGEX.test(remaining)) {
      remaining = remaining.replace(DR_TIMER_HEADER_LINE_REGEX, "").trimStart();
      continue;
    }
    if (DR_SETUP_HEADER_LINE_REGEX.test(remaining)) {
      remaining = remaining.replace(DR_SETUP_HEADER_LINE_REGEX, "").trimStart();
      continue;
    }
    if (SET_META_HEADER_LINE_REGEX.test(remaining)) {
      remaining = remaining.replace(SET_META_HEADER_LINE_REGEX, "").trimStart();
      continue;
    }
    if (RB_V2_HEADER_LINE_REGEX.test(remaining)) {
      remaining = remaining.replace(RB_V2_HEADER_LINE_REGEX, "").trimStart();
      continue;
    }
    if (AB_PRS_HEADER_LINE_REGEX.test(remaining)) {
      remaining = remaining.replace(AB_PRS_HEADER_LINE_REGEX, "").trimStart();
      continue;
    }
    if (LOG_METRIC_HEADER_LINE_REGEX.test(remaining)) {
      remaining = remaining.replace(LOG_METRIC_HEADER_LINE_REGEX, "").trimStart();
      continue;
    }
    break;
  }
  const lines = remaining.split(/\r?\n/);
  const firstLine = (lines[0] ?? "").trim();
  if (/^Score:\s*(TIME|REPS|CALORIES|DISTANCE|WEIGHT)$/i.test(firstLine)) {
    return lines.slice(1).join("\n").trim();
  }
  return remaining.trim();
}

export function normalizeTrackedPrSlotsSpec(slots: TrackedPrSlotSpec[]): TrackedPrSlotSpec[] {
  const seen = new Map<string, TrackedPrSlotSpec>();
  for (const slot of slots) {
    const cleanName = (slot.movementName ?? "").trim();
    const rmReps = Math.trunc(Number(slot.rmReps) || 0);
    if (!cleanName || rmReps <= 0) continue;
    const clampedRm = Math.min(20, Math.max(1, rmReps));
    const key = `${cleanName.toLowerCase()}:${clampedRm}`;
    if (!seen.has(key)) {
      seen.set(key, { movementName: cleanName, rmReps: clampedRm });
    }
  }
  return Array.from(seen.values());
}

export function decodeAvailableBlockTrackedPrs(rawText?: string): TrackedPrSlotSpec[] {
  if (!rawText) return [];
  const slots: TrackedPrSlotSpec[] = [];
  AB_PRS_GLOBAL_REGEX.lastIndex = 0;
  let match: RegExpExecArray | null;
  while ((match = AB_PRS_GLOBAL_REGEX.exec(rawText)) !== null) {
    const payload = (match[1] ?? "").trim();
    if (!payload) continue;
    for (const rawEntry of payload.split(";")) {
      const trimmed = rawEntry.trim();
      if (!trimmed) continue;
      const sepIdx = trimmed.lastIndexOf(":");
      if (sepIdx <= 0 || sepIdx >= trimmed.length - 1) continue;
      const encodedName = trimmed.slice(0, sepIdx);
      const rmReps = Number.parseInt(trimmed.slice(sepIdx + 1).trim(), 10);
      if (!Number.isFinite(rmReps) || rmReps < 1 || rmReps > 20) continue;
      let decodedName = encodedName;
      try {
        decodedName = decodeURIComponent(encodedName.replace(/\+/g, " "));
      } catch {
        decodedName = encodedName.replace(/\+/g, " ");
      }
      decodedName = decodedName.trim();
      if (!decodedName) continue;
      slots.push({ movementName: decodedName, rmReps });
    }
  }
  return normalizeTrackedPrSlotsSpec(slots);
}

export function encodeAvailableBlockTrackedPrs(
  cleanInstructions: string,
  trackedPrs: TrackedPrSlotSpec[]
): string {
  const clean = extractCleanRoutineNotes(cleanInstructions);
  const normalized = normalizeTrackedPrSlotsSpec(trackedPrs);
  if (normalized.length === 0) return clean;
  const header = `[ab_prs=${normalized
    .map((s) => `${encodeURIComponent(s.movementName).replace(/%20/g, "+")}:${s.rmReps}`)
    .join(";")}]`;
  return clean.length === 0 ? header : `${header}\n${clean}`;
}

/**
 * Removes every `[ab_prs=...]` header from `notes` while preserving all other content
 * (including a leading `[rb_v2=...]` header). Parity with Android `AvailableBlockCodec.stripTrackedPrHeaders`.
 */
export function stripAvailableBlockTrackedPrHeaders(notes?: string): string {
  if (!notes) return "";
  const lines: string[] = [];
  for (const line of notes.split(/\r?\n/)) {
    if (!/\[ab_prs=[^\]]*\]/i.test(line)) {
      lines.push(line);
      continue;
    }
    const remainder = line.replace(/\[ab_prs=[^\]]*\]/gi, "");
    if (remainder.trim().length > 0) lines.push(remainder);
  }
  return lines.join("\n").trim();
}

/**
 * Replaces only the `[ab_prs=...]` header inside `existingNotes`, keeping a leading `[rb_v2=...]`
 * header on the first line so legacy routine targets stay decodable.
 * Parity with Android `AvailableBlockCodec.replaceTrackedPrHeader`.
 */
export function replaceAvailableBlockTrackedPrHeader(
  existingNotes: string | undefined,
  trackedPrs: TrackedPrSlotSpec[]
): string {
  const withoutHeader = stripAvailableBlockTrackedPrHeaders(existingNotes);
  const headerOnly = encodeAvailableBlockTrackedPrs("", trackedPrs);
  if (!headerOnly) return withoutHeader;
  if (!withoutHeader) return headerOnly;
  if (hasStructuredRoutineHeader(withoutHeader)) {
    const firstBreak = withoutHeader.indexOf("\n");
    if (firstBreak < 0) return `${withoutHeader}\n${headerOnly}`;
    return `${withoutHeader.slice(0, firstBreak)}\n${headerOnly}\n${withoutHeader.slice(firstBreak + 1)}`;
  }
  return `${headerOnly}\n${withoutHeader}`;
}

export function encodeTargetSlotToken(
  slot: RoutineExerciseTargetSlot,
  setsCount: number
): string {
  const normalizedSets = Math.max(1, Math.trunc(setsCount));
  const cleanFixed = Math.max(0, Math.trunc(slot.fixedValue));
  const values =
    slot.mode === "FIXED"
      ? Array.from({ length: normalizedSets }, () => cleanFixed)
      : resizeRoutinePerSetValues(slot.perSetValues, cleanFixed, normalizedSets);
  return `${slot.metric}:${slot.mode}:${cleanFixed}:${values.join(".")}`;
}

export function decodeTargetSlotToken(
  rawSlot: string,
  setsCount: number
): RoutineExerciseTargetSlot | null {
  const normalizedSets = Math.max(1, Math.trunc(setsCount));
  const parts = rawSlot.trim().split(":");
  if (parts.length < 4) return null;
  const rawMetric = parts[0].trim().toUpperCase();
  const metric: RoutineTargetMetric | null =
    rawMetric === "REPS" ||
    rawMetric === "CALORIES" ||
    rawMetric === "TIME_SECONDS" ||
    rawMetric === "METERS"
      ? rawMetric
      : null;
  const rawMode = parts[1].trim().toUpperCase();
  const mode: RoutineTargetMode | null =
    rawMode === "FIXED" || rawMode === "PER_SET" ? rawMode : null;
  if (!metric || !mode) return null;
  const parsedFixed = Number.parseInt(parts[2].trim(), 10);
  const fixedValue = Number.isFinite(parsedFixed)
    ? Math.max(0, parsedFixed)
    : defaultFixedForRoutineMetric(metric);
  const rawValues = parts[3]
    .split(".")
    .map((s) => Number.parseInt(s.trim(), 10))
    .filter((n) => Number.isFinite(n))
    .map((n) => Math.max(0, n));
  const perSetValues =
    mode === "FIXED"
      ? Array.from({ length: normalizedSets }, () => fixedValue)
      : resizeRoutinePerSetValues(rawValues, fixedValue, normalizedSets);
  return { metric, mode, fixedValue, perSetValues };
}

export interface EncodedDailyRoutineAlternativeBlockExerciseTarget {
  exerciseId?: number | null;
  exerciseName: string;
  slot: RoutineExerciseTargetSlot;
}

export type EncodedDailyRoutineAlternative =
  | {
      itemType: "BLOCK";
      blockId?: number | null;
      blockTitle: string;
      setsCount?: number | null;
      exerciseTargets?: EncodedDailyRoutineAlternativeBlockExerciseTarget[];
      waveTimerSeconds?: number[] | null;
    }
  | {
      itemType: "EXERCISE";
      exerciseId?: number | null;
      exerciseName: string;
      note?: string | null;
      defaultTrackedPrs?: Array<{
        movementId?: number | null;
        movementName: string;
        rmReps: number;
      }>;
      setsCount?: number | null;
      targetSpec?: RoutineExerciseTargetSlot | null;
      waveTimerSeconds?: number[] | null;
      setSetup?: ExerciseSetSetupDto | null;
    };

export interface DecodedDailyRoutineAlternativeExerciseTarget {
  exerciseId: number;
  exerciseName: string;
  spec: RoutineExerciseTargetSlot;
}

export interface DecodedDailyRoutineAlternative {
  itemType: "BLOCK" | "EXERCISE";
  refId: number;
  refName: string;
  note: string;
  defaultTrackedPrs: Array<{
    movementId: number;
    movementName: string;
    rmReps: number;
  }>;
  targetSetsCount: number | null;
  targetSpec: RoutineExerciseTargetSlot | null;
  exerciseTargets: DecodedDailyRoutineAlternativeExerciseTarget[];
  waveTimerSeconds: number[] | null;
  setSetup: ExerciseSetSetupDto | null;
}

export function encodeDailyRoutineAlternativesHeader(
  alternatives: EncodedDailyRoutineAlternative[]
): string {
  if (!alternatives || alternatives.length === 0) return "";
  const payload: Array<Record<string, unknown>> = alternatives.map((alt) => {
    if (alt.itemType === "BLOCK") {
      const cleanTitle = (alt.blockTitle ?? "").trim() || "Complex";
      const resolvedId = Math.max(0, Math.trunc(Number(alt.blockId ?? 0) || 0));
      const entry: Record<string, unknown> = {
        t: "B",
        id: resolvedId,
        n: cleanTitle,
      };
      const targets = alt.exerciseTargets ?? [];
      if (targets.length > 0 && (alt.setsCount ?? 0) > 0) {
        const setsCount = Math.max(1, Math.trunc(alt.setsCount ?? 4));
        entry.sc = setsCount;
        entry.et = targets.map((t) => ({
          id: Math.max(0, Math.trunc(Number(t.exerciseId ?? 0) || 0)),
          n: (t.exerciseName ?? "").trim(),
          s: encodeTargetSlotToken(t.slot, setsCount),
        }));
      }
      const normTm = normalizeWaveTimerSeconds(alt.waveTimerSeconds);
      if (normTm) {
        entry.tm = normTm;
      }
      return entry;
    }

    const cleanName = (alt.exerciseName ?? "").trim() || "Exercise";
    const resolvedId = Math.max(0, Math.trunc(Number(alt.exerciseId ?? 0) || 0));
    const entry: Record<string, unknown> = {
      t: "E",
      id: resolvedId,
      n: cleanName,
    };
    const cleanNote = extractCleanRoutineNotes(alt.note ?? "");
    if (cleanNote.length > 0) {
      entry.nt = cleanNote;
    }
    const seenPrs = new Map<string, { id: number; n: string; r: number }>();
    for (const pr of alt.defaultTrackedPrs ?? []) {
      const mvName = (pr.movementName ?? "").trim();
      const rmReps = Math.trunc(Number(pr.rmReps) || 0);
      if (!mvName || rmReps <= 0) continue;
      const clampedRm = Math.min(20, Math.max(1, rmReps));
      const key = `${mvName.toLowerCase()}:${clampedRm}`;
      if (!seenPrs.has(key)) {
        seenPrs.set(key, {
          id: Math.max(0, Math.trunc(Number(pr.movementId ?? 0) || 0)),
          n: mvName,
          r: clampedRm,
        });
      }
    }
    const normalizedPrs = Array.from(seenPrs.values());
    if (normalizedPrs.length > 0) {
      entry.prs = normalizedPrs;
    }
    if (alt.targetSpec) {
      const setsCount = Math.max(1, Math.trunc(alt.setsCount ?? 4));
      entry.sc = setsCount;
      entry.ts = encodeTargetSlotToken(alt.targetSpec, setsCount);
    }
    const normTm = normalizeWaveTimerSeconds(alt.waveTimerSeconds);
    if (normTm) {
      entry.tm = normTm;
    }
    if (alt.setSetup && isAdvancedSetSetup(alt.setSetup)) {
      entry.ss = alt.setSetup;
    }
    return entry;
  });
  const b64 = Buffer.from(JSON.stringify(payload), "utf8").toString("base64url");
  return `[dr_alts=${b64}]`;
}

export function decodeDailyRoutineAlternativesHeader(
  notes?: string | null
): DecodedDailyRoutineAlternative[] {
  if (!notes) return [];
  const match = DR_ALTS_SEARCH_REGEX.exec(notes);
  if (!match) return [];
  const rawToken = (match[1] ?? "")
    .replace(/\s+/g, "")
    .replace(/\+/g, "-")
    .replace(/\//g, "_")
    .replace(/=+$/g, "");
  if (!rawToken || !/^[A-Za-z0-9_-]+$/.test(rawToken)) return [];
  try {
    const json = Buffer.from(rawToken, "base64url").toString("utf8");
    const parsed = JSON.parse(json);
    if (!Array.isArray(parsed)) return [];
    const results: DecodedDailyRoutineAlternative[] = [];
    for (const rawEntry of parsed) {
      if (!rawEntry || typeof rawEntry !== "object" || Array.isArray(rawEntry)) continue;
      const m = rawEntry as Record<string, unknown>;
      const typeStr = typeof m.t === "string" ? m.t.trim().toUpperCase() : "";
      const itemType: "BLOCK" | "EXERCISE" | null =
        typeStr === "B" || typeStr === "BLOCK" || typeStr === "COMPLEX"
          ? "BLOCK"
          : typeStr === "E" || typeStr === "EXERCISE"
            ? "EXERCISE"
            : null;
      if (!itemType) continue;
      const refId =
        typeof m.id === "number" && Number.isFinite(m.id)
          ? Math.max(0, Math.trunc(m.id))
          : 0;
      const refName = typeof m.n === "string" ? m.n.trim() : "";
      const rawSets =
        typeof m.sc === "number" && Number.isFinite(m.sc) && Math.trunc(m.sc) >= 1
          ? Math.trunc(m.sc)
          : null;
      const waveTimerSeconds = Array.isArray(m.tm)
        ? normalizeWaveTimerSeconds(m.tm as number[])
        : null;
      if (itemType === "BLOCK") {
        const rawEt = Array.isArray(m.et) ? m.et : [];
        const exerciseTargets: DecodedDailyRoutineAlternativeExerciseTarget[] = [];
        for (const tRaw of rawEt) {
          if (!tRaw || typeof tRaw !== "object" || Array.isArray(tRaw)) continue;
          const tm = tRaw as Record<string, unknown>;
          const token = typeof tm.s === "string" ? tm.s : "";
          const spec = decodeTargetSlotToken(token, rawSets ?? 4);
          if (!spec) continue;
          const exId =
            typeof tm.id === "number" && Number.isFinite(tm.id)
              ? Math.max(0, Math.trunc(tm.id))
              : 0;
          const exName = typeof tm.n === "string" ? tm.n.trim() : "";
          exerciseTargets.push({ exerciseId: exId, exerciseName: exName, spec });
        }
        results.push({
          itemType: "BLOCK",
          refId,
          refName,
          note: "",
          defaultTrackedPrs: [],
          targetSetsCount: rawSets !== null && exerciseTargets.length > 0 ? rawSets : null,
          targetSpec: null,
          exerciseTargets,
          waveTimerSeconds,
          setSetup: null,
        });
      } else {
        const note = extractCleanRoutineNotes(typeof m.nt === "string" ? m.nt : "");
        const rawPrs = Array.isArray(m.prs) ? m.prs : [];
        const seenPrs = new Map<
          string,
          { movementId: number; movementName: string; rmReps: number }
        >();
        for (const prRaw of rawPrs) {
          if (!prRaw || typeof prRaw !== "object" || Array.isArray(prRaw)) continue;
          const pm = prRaw as Record<string, unknown>;
          const mName = typeof pm.n === "string" ? pm.n.trim() : "";
          const mId =
            typeof pm.id === "number" && Number.isFinite(pm.id)
              ? Math.max(0, Math.trunc(pm.id))
              : 0;
          if (!mName && mId <= 0) continue;
          const rm = Math.min(
            20,
            Math.max(1, typeof pm.r === "number" && Number.isFinite(pm.r) ? Math.trunc(pm.r) : 1)
          );
          const key = `${mName.toLowerCase()}:${rm}`;
          if (!seenPrs.has(key)) {
            seenPrs.set(key, { movementId: mId, movementName: mName, rmReps: rm });
          }
        }
        const tsToken = typeof m.ts === "string" ? m.ts : "";
        const targetSpec = tsToken.trim()
          ? decodeTargetSlotToken(tsToken, rawSets ?? 4)
          : null;
        const parsedSetup =
          m.ss && typeof m.ss === "object"
            ? (() => {
                const res = ExerciseSetSetupSchema.safeParse(m.ss);
                return res.success ? res.data : null;
              })()
            : null;
        results.push({
          itemType: "EXERCISE",
          refId,
          refName,
          note,
          defaultTrackedPrs: Array.from(seenPrs.values()),
          targetSetsCount: targetSpec ? (rawSets ?? 4) : null,
          targetSpec,
          exerciseTargets: [],
          waveTimerSeconds,
          setSetup: parsedSetup,
        });
      }
    }
    return results;
  } catch {
    return [];
  }
}

export function encodeRoutineBlockTargets(
  cleanNotes: string,
  slots: RoutineExerciseTargetSlot[],
  setsCount: number
): string {
  const sanitizedNotes = extractCleanRoutineNotes(cleanNotes);
  if (slots.length === 0) return sanitizedNotes;
  const normalizedSets = Math.max(1, Math.trunc(setsCount));
  const encodedSlots = slots
    .map((slot) => encodeTargetSlotToken(slot, normalizedSets))
    .join(";");
  const header = `[rb_v2=${encodedSlots}]`;
  return sanitizedNotes.length === 0 ? header : `${header}\n${sanitizedNotes}`;
}

export function decodeRoutineHeaderSlots(
  notes: string | undefined,
  setsCount: number
): RoutineExerciseTargetSlot[] | null {
  if (!notes) return null;
  const match = findLeadingRbV2HeaderMatch(notes);
  if (!match) return null;
  const payload = (match[1] ?? "").trim();
  if (!payload) return [];
  const normalizedSets = Math.max(1, Math.trunc(setsCount));

  const parsed: RoutineExerciseTargetSlot[] = [];
  for (const rawSlot of payload.split(";")) {
    const slot = decodeTargetSlotToken(rawSlot, normalizedSets);
    if (slot) parsed.push(slot);
  }
  return parsed.length > 0 ? parsed : null;
}

function formatRoutineMetricValueAndUnit(metric: RoutineTargetMetric, value: number): string {
  switch (metric) {
    case "REPS":
      return `${value} ${value === 1 ? "rep" : "reps"}`;
    case "CALORIES":
      return `${value} cal`;
    case "TIME_SECONDS":
      // Mirrors Android `RoutineTargetCodec.formatValueNumberAndUnit` ("2m", "45s").
      return value >= 60 && value % 60 === 0 ? `${value / 60}m` : `${value}s`;
    case "METERS":
      // Mirrors Android `RoutineTargetCodec.formatValueNumberAndUnit` ("1km", "250m").
      return value >= 1000 && value % 1000 === 0 ? `${value / 1000}km` : `${value}m`;
  }
}

/**
 * Legacy (non-`[rb_v2=...]`) `targetRepsScheme` decoding — mirrors Android
 * `RoutineTargetCodec.decodeLegacyBlockExercises` so `list_routines` reports the same targets the
 * mobile Routine Builder shows for pre-redesign routines.
 */
export function decodeLegacyRoutineSlots(
  targetRepsScheme: string | undefined,
  setsCount: number,
  metrics: RoutineTargetMetric[]
): RoutineExerciseTargetSlot[] {
  const scheme = (targetRepsScheme ?? "").trim();
  const sets = Math.max(1, Math.trunc(setsCount));
  const toInt = (s: string): number | null => (/^\s*\d+\s*$/.test(s) ? Number.parseInt(s, 10) : null);
  const fixedSlot = (metric: RoutineTargetMetric, fixed: number, count: number): RoutineExerciseTargetSlot => ({
    metric,
    mode: "FIXED",
    fixedValue: fixed,
    perSetValues: Array.from({ length: count }, () => fixed),
  });

  if (metrics.length > 1 && (scheme.includes("+") || scheme.includes("/"))) {
    const seqParts = scheme
      .split(/[+/]/)
      .map(toInt)
      .filter((n): n is number => n !== null && n > 0);
    return metrics.map((metric, idx) =>
      fixedSlot(metric, seqParts[idx] ?? seqParts[seqParts.length - 1] ?? defaultFixedForRoutineMetric(metric), sets)
    );
  }

  if ((scheme.includes("-") || scheme.includes(",")) && !/^(TRISET|SUPERSET|BISET)/i.test(scheme)) {
    const dashValues = scheme
      .split(/[-,]/)
      .map(toInt)
      .filter((n): n is number => n !== null);
    if (dashValues.length > 1 && dashValues.some((v) => v > 0)) {
      const effectiveCount = sets <= 1 || dashValues.length > sets ? dashValues.length : sets;
      return metrics.map((metric) => {
        const firstPositive = dashValues.find((v) => v > 0) ?? defaultFixedForRoutineMetric(metric);
        const normalized = resizeRoutinePerSetValues(dashValues, firstPositive, effectiveCount);
        return {
          metric,
          mode: new Set(normalized).size === 1 ? "FIXED" : "PER_SET",
          fixedValue: firstPositive,
          perSetValues: normalized,
        };
      });
    }
  }

  const lower = scheme.toLowerCase();
  if (lower.includes("x")) {
    const xParts = lower.split("x");
    if (xParts.length === 2) {
      const reps = toInt(xParts[1]);
      if (reps !== null && reps > 0) {
        const schemeSets = toInt(xParts[0]);
        const count = schemeSets !== null && schemeSets >= 1 && schemeSets <= 100 ? schemeSets : sets;
        return metrics.map((metric) => fixedSlot(metric, reps, count));
      }
    }
  }

  const singleInt = toInt(scheme);
  return metrics.map((metric) =>
    fixedSlot(metric, singleInt !== null && singleInt > 0 ? singleInt : defaultFixedForRoutineMetric(metric), sets)
  );
}

export function formatRoutineExerciseBadge(
  slot: RoutineExerciseTargetSlot,
  setsCount: number
): string {
  if (slot.mode === "FIXED") {
    return `${formatRoutineMetricValueAndUnit(slot.metric, slot.fixedValue)} / set`;
  }
  const vals = resizeRoutinePerSetValues(slot.perSetValues, slot.fixedValue, setsCount);
  const joined = vals.join(" • ");
  switch (slot.metric) {
    case "REPS":
      return `${joined} reps`;
    case "CALORIES":
      return `${joined} cal`;
    case "TIME_SECONDS":
      return `${joined}s`;
    case "METERS":
      return `${joined}m`;
  }
}

export function formatRoutineBlockTargetSummary(
  slots: RoutineExerciseTargetSlot[],
  setsCount: number
): string {
  if (slots.length === 0) return "";
  if (slots.length === 1) {
    const single = slots[0];
    if (single.mode === "FIXED") {
      return single.metric === "REPS"
        ? String(single.fixedValue)
        : formatRoutineMetricValueAndUnit(single.metric, single.fixedValue);
    }
    const vals = resizeRoutinePerSetValues(single.perSetValues, single.fixedValue, setsCount).join("-");
    switch (single.metric) {
      case "REPS":
        return vals;
      case "CALORIES":
        return `${vals} cal`;
      case "TIME_SECONDS":
        return `${vals}s`;
      case "METERS":
        return `${vals}m`;
    }
  }
  const raw = slots
    .map((slot) => {
      if (slot.mode === "FIXED") {
        return formatRoutineMetricValueAndUnit(slot.metric, slot.fixedValue);
      }
      const vals = resizeRoutinePerSetValues(slot.perSetValues, slot.fixedValue, setsCount).join("-");
      switch (slot.metric) {
        case "REPS":
          return `${vals} reps`;
        case "CALORIES":
          return `${vals} cal`;
        case "TIME_SECONDS":
          return `${vals}s`;
        case "METERS":
          return `${vals}m`;
      }
    })
    .join(" + ");
  return raw.length <= 190 ? raw : `${raw.slice(0, 187)}...`;
}

// ==========================================================================
// Isometric Logs (Completion-only timestamp logging)
// ==========================================================================

export const IsometricLogSourceValues = ["STANDALONE", "ROUTINE"] as const;

export const ListIsometricLogsInputSchema = {
  exerciseName: z
    .string()
    .optional()
    .describe("Optional case-insensitive filter by isometric exercise name."),
  exerciseId: z
    .number()
    .int()
    .optional()
    .describe("Optional filter by exercise numeric ID."),
  startMillis: z
    .number()
    .optional()
    .describe("Optional inclusive start timestamp in UTC epoch milliseconds."),
  endMillis: z
    .number()
    .optional()
    .describe("Optional inclusive end timestamp in UTC epoch milliseconds."),
  limit: z
    .number()
    .int()
    .min(1)
    .max(500)
    .optional()
    .describe("Maximum number of logs to return (default 50)."),
};

export const LogIsometricInputSchema = {
  id: z
    .string()
    .optional()
    .describe("Optional client-supplied UUID for idempotent upsert."),
  exerciseName: z
    .string()
    .min(1)
    .describe("Completion-only exercise name (created as ISOMETRIC/TIME, or FOOT_REHAB/TIME when exerciseCategory is FOOT_REHAB, if not yet present)."),
  exerciseCategory: z
    .enum(["ISOMETRIC", "FOOT_REHAB"])
    .optional()
    .describe("Category used only when auto-creating a missing exercise (default ISOMETRIC). Existing exercises keep their category."),
  completedAtMillis: z
    .number()
    .optional()
    .describe("Completion timestamp in UTC epoch milliseconds (defaults to now)."),
  sourceType: z
    .enum(IsometricLogSourceValues)
    .optional()
    .describe("Origin of the completion event: STANDALONE (default) or ROUTINE."),
  routineId: z
    .number()
    .int()
    .optional()
    .describe("Optional routine ID when sourceType is ROUTINE."),
};

export const DeleteIsometricLogInputSchema = {
  id: z
    .string()
    .min(1)
    .describe("ID (UUID) of the isometric log entry to soft-delete."),
};

