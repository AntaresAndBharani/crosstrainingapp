import assert from "node:assert/strict";
import { describe, it } from "node:test";
import {
  InMemoryBackingStore,
  WorkoutDomainService,
} from "../src/store.js";
import {
  decodeDailyRoutineTimerHeader,
  encodeDailyRoutineTimerHeader,
  extractCleanRoutineNotes,
} from "../src/schemas.js";

describe("Wave Timer (incremental EMOM)", () => {
  it("encodes/decodes [dr_timer=wave:...] and strips it from clean notes", () => {
    const wave = [150, 180, 180, 180, 210, 210, 210, 210, 240, 240];
    const header = encodeDailyRoutineTimerHeader(wave);
    assert.equal(header, "[dr_timer=wave:150.180.180.180.210.210.210.210.240.240]");
    const rawNotes = `[rb_v2=REPS:FIXED:3]\n[dr_item=EXERCISE:id=1:name=Back+Squat]\n${header}\nKeep chest up`;
    assert.deepEqual(decodeDailyRoutineTimerHeader(rawNotes), wave);
    assert.equal(extractCleanRoutineNotes(rawNotes), "Keep chest up");

    // Reject malformed / out-of-range
    assert.equal(decodeDailyRoutineTimerHeader("[dr_timer=wave:10.180]"), null);
    assert.equal(decodeDailyRoutineTimerHeader("[dr_timer=wave:180.999]"), null);
    assert.equal(decodeDailyRoutineTimerHeader("[dr_timer=flat:180]"), null);
  });

  it("round-trips wave_timer_seconds on primary and alternative items, clears on null, and keeps notes clean", async () => {
    const store = new InMemoryBackingStore();
    const domain = new WorkoutDomainService(store);
    const ctx = { uid: "u-wave", email: "wave@example.com", env: "production" as const };

    const complexA = await domain.upsertAvailableBlock(ctx, {
      title: "Clean + Jerk",
      exercises: ["Clean", "Jerk"],
    });
    const complexB = await domain.upsertAvailableBlock(ctx, {
      title: "Snatch Complex",
      exercises: ["Snatch"],
    });

    const primaryWave = [150, 180, 180, 180, 210, 210, 210, 210, 240, 240];
    const altWave = [120, 150, 180];
    const exWave = [150, 180, 210];

    const created = await domain.upsertDailyRoutine(ctx, {
      title: "Wave Lifting Day",
      notes: "Focus on speed",
      items: [
        {
          item_type: "COMPLEX",
          complex_id: complexA.id,
          wave_timer_seconds: primaryWave,
          alternatives: [
            {
              item_type: "COMPLEX",
              complex_id: complexB.id,
              wave_timer_seconds: altWave,
            },
          ],
        },
        {
          item_type: "EXERCISE",
          exercise_name: "Back Squat",
          note: "Controlled eccentric",
          wave_timer_seconds: exWave,
        },
      ],
    });

    assert.deepEqual(created.items[0].waveTimerSeconds, primaryWave);
    assert.deepEqual(created.items[0].alternatives[0].waveTimerSeconds, altWave);
    assert.deepEqual(created.items[1].waveTimerSeconds, exWave);
    assert.equal(created.items[1].note, "Controlled eccentric");

    const listed = await domain.listDailyRoutines(ctx, { query: "Wave Lifting" });
    assert.equal(listed.length, 1);
    assert.deepEqual(listed[0].items[0].waveTimerSeconds, primaryWave);
    assert.deepEqual(listed[0].items[0].alternatives[0].waveTimerSeconds, altWave);
    assert.deepEqual(listed[0].items[1].waveTimerSeconds, exWave);
    assert.equal(listed[0].items[1].note, "Controlled eccentric");

    const cleared = await domain.upsertDailyRoutine(ctx, {
      routine_id: created.id,
      title: "Wave Lifting Day",
      notes: "Focus on speed",
      items: [
        {
          item_type: "COMPLEX",
          complex_id: complexA.id,
          wave_timer_seconds: null,
        },
        {
          item_type: "EXERCISE",
          exercise_name: "Back Squat",
          note: "Controlled eccentric",
          wave_timer_seconds: exWave,
        },
      ],
    });
    assert.equal(cleared.items[0].waveTimerSeconds, null);
    assert.deepEqual(cleared.items[1].waveTimerSeconds, exWave);
  });

  it("preserves [dr_timer=wave:...] when logDailyRoutineSession appends an alternative", async () => {
    const store = new InMemoryBackingStore();
    const domain = new WorkoutDomainService(store);
    const ctx = { uid: "u-wave-alt", email: "wave-alt@example.com", env: "production" as const };

    const complexA = await domain.upsertAvailableBlock(ctx, {
      title: "Pull Complex",
      exercises: ["Clean Pull"],
    });
    const complexB = await domain.upsertAvailableBlock(ctx, {
      title: "Alt Pull Complex",
      exercises: ["Snatch Pull"],
    });
    const wave = [150, 180, 210];
    const altWave = [120, 150];
    const routine = await domain.upsertDailyRoutine(ctx, {
      title: "Preserve Timer Day",
      items: [
        {
          item_type: "COMPLEX",
          complex_id: complexA.id,
          wave_timer_seconds: wave,
          alternatives: [
            {
              item_type: "COMPLEX",
              complex_id: complexB.id,
              wave_timer_seconds: altWave,
            },
          ],
        },
      ],
    });

    await domain.logDailyRoutineSession(ctx, {
      routine_id: routine.id,
      date: "2026-12-21",
      logged_items: [
        {
          item_type: "EXERCISE",
          exercise_name: "RDL",
          save_as_alternative_for_position: 0,
          sets: [{ reps: 5, weight: 100 }],
        },
      ],
    });

    const after = await domain.listDailyRoutines(ctx, { query: "Preserve Timer" });
    assert.deepEqual(after[0].items[0].waveTimerSeconds, wave);
    assert.deepEqual(after[0].items[0].alternatives[0].waveTimerSeconds, altWave);
    assert.equal(after[0].items[0].alternatives.length, 2);
    assert.equal(after[0].items[0].alternatives[1].exerciseName, "RDL");
  });

  it("preserves primary COMPLEX and EXERCISE waveTimerSeconds when update_routine_template is true", async () => {
    const store = new InMemoryBackingStore();
    const domain = new WorkoutDomainService(store);
    const ctx = { uid: "u-wave-tpl", email: "wave-tpl@example.com", env: "production" as const };

    const complexA = await domain.upsertAvailableBlock(ctx, {
      title: "Clean Wave",
      exercises: ["Clean"],
    });
    const complexWave = [150, 180, 210];
    const exWave = [120, 150, 180];

    const routine = await domain.upsertDailyRoutine(ctx, {
      title: "Template Update Wave Day",
      items: [
        {
          item_type: "COMPLEX",
          complex_id: complexA.id,
          wave_timer_seconds: complexWave,
        },
        {
          item_type: "EXERCISE",
          exercise_name: "Back Squat",
          note: "Fast concentric",
          wave_timer_seconds: exWave,
        },
      ],
    });

    await domain.logDailyRoutineSession(ctx, {
      routine_id: routine.id,
      date: "2026-12-21",
      update_routine_template: true,
      logged_items: [
        {
          item_type: "COMPLEX",
          complex_id: complexA.id,
          sets: [{ reps: 3, weight: 80 }],
        },
        {
          item_type: "EXERCISE",
          exercise_name: "Back Squat",
          sets: [{ reps: 5, weight: 120 }],
        },
      ],
    });

    const after = await domain.listDailyRoutines(ctx, { query: "Template Update Wave" });
    assert.deepEqual(after[0].items[0].waveTimerSeconds, complexWave);
    assert.deepEqual(after[0].items[1].waveTimerSeconds, exWave);
  });
});
