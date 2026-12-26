import assert from "node:assert/strict";
import { describe, it } from "node:test";
import { InMemoryBackingStore, WorkoutDomainService } from "../src/store.js";
import { buildSheetsExport } from "../src/sheets-export.js";
import { BatchUpsertExercisesInputSchema, UpsertSessionInputSchema } from "../src/schemas.js";
import { z } from "zod";

describe("Bodyweight & Resistance-Band MCP Parity", () => {
  it("preserves usesBodyWeight, bodyWeightKgSnapshot (incl. 0), bandMode, bandLabel and excludes ASSIST from analytics", async () => {
    const backing = new InMemoryBackingStore();
    const domain = new WorkoutDomainService(backing);
    const ctx = { uid: "test-bw-user", email: "bw@example.com", env: "snapshot" as const };

    // Validate Zod schemas accept new fields
    const exParsed = z.object(BatchUpsertExercisesInputSchema).parse({
      exercises: [
        { name: "Pull-ups", category: "GYMNASTICS", metricType: "WEIGHT", unit: "kg", tracksRepMax: true, usesBodyWeight: true },
        { name: "Back Squat", category: "BARBELL", metricType: "WEIGHT", unit: "kg", tracksRepMax: true, usesBodyWeight: false },
      ],
    });
    assert.equal(exParsed.exercises[0].usesBodyWeight, true);
    assert.equal(exParsed.exercises[1].usesBodyWeight, false);

    const exResults = await domain.batchUpsertExercises(ctx, exParsed.exercises);
    assert.equal(exResults[0].usesBodyWeight, true);
    assert.equal(exResults[1].usesBodyWeight, false);

    await backing.writeCollection(ctx, "cycles", [
      {
        id: 1,
        name: "BW Test Cycle",
        startDate: "2026-12-01",
        goal: "Weighted Pull-ups",
        isActive: true,
      },
    ]);
    await domain.upsertCycleGoal(ctx, {
      exerciseName: "Pull-ups",
      goalMetric: "WEIGHT",
      targetReps: 5,
      startWeight: 78.5,
      targetWeight: 95,
    });

    const sessionParsed = z.object(UpsertSessionInputSchema).parse({
      date: "2026-12-10",
      title: "Gymnastics Session",
      blocks: [
        {
          name: "Pull-ups",
          kind: "GYMNASTICS",
          mainExerciseName: "Pull-ups",
          sets: [
            { reps: 8, weight: 0, bodyWeightKgSnapshot: 0, bandMode: "NONE", bandLabel: "Ignored" },
            { reps: 10, weight: 0, bodyWeightKgSnapshot: 78.5, bandMode: "ASSIST", bandLabel: "Medium" },
            { reps: 5, weight: 12.5, body_weight_kg_snapshot: 78.5, band_mode: "RESIST", band_label: "Light" },
          ],
        },
      ],
    });
    const upserted = await domain.upsertSession(ctx, sessionParsed);
    const sets = upserted.blocks[0].sets;
    assert.equal(sets[0].bodyWeightKgSnapshot, 0);
    assert.equal(sets[0].bandMode, undefined);
    assert.equal(sets[0].bandLabel, undefined);
    assert.equal(sets[1].bodyWeightKgSnapshot, 78.5);
    assert.equal(sets[1].bandMode, "ASSIST");
    assert.equal(sets[1].bandLabel, "Medium");
    assert.equal(sets[2].bodyWeightKgSnapshot, 78.5);
    assert.equal(sets[2].bandMode, "RESIST");
    assert.equal(sets[2].bandLabel, "Light");

    const goalsRes = await domain.listCycleGoals(ctx, {});
    const pullupGoal = goalsRes.cycleGoals.find((g) => g.exerciseName === "Pull-ups");
    assert.ok(pullupGoal, "Pull-ups goal should exist");
    assert.equal(pullupGoal.currentBestWeightKg, 91); // 78.5 + 12.5 (ASSIST excluded)

    const payload = await buildSheetsExport(backing, ctx);
    const pullupRows = payload.sessions_sets.filter((r) => r.exercise_name === "Pull-ups");
    assert.equal(pullupRows.length, 3);
    assert.equal(pullupRows[0].body_weight_kg_snapshot, 0);
    assert.equal(pullupRows[0].effective_weight_kg, 0);
    assert.equal(pullupRows[1].band_mode, "ASSIST");
    assert.equal(pullupRows[1].band_label, "Medium");
    assert.equal(pullupRows[1].effective_weight_kg, 78.5);
    assert.equal(pullupRows[2].band_mode, "RESIST");
    assert.equal(pullupRows[2].band_label, "Light");
    assert.equal(pullupRows[2].effective_weight_kg, 91);

    // unit="reps" BW exercise with snapshot still computes non-null % BW
    await domain.batchUpsertExercises(ctx, [
      { name: "Weighted Dip Reps", category: "GYMNASTICS", metricType: "REPS", unit: "reps", tracksRepMax: false, usesBodyWeight: true },
    ]);
    await domain.upsertWeightEntry(ctx, { date: "2026-12-10", weightKg: 80 });
    await domain.upsertSession(ctx, z.object(UpsertSessionInputSchema).parse({
      date: "2026-12-10",
      title: "Reps BW Session",
      blocks: [
        {
          name: "Weighted Dip Reps",
          kind: "GYMNASTICS",
          mainExerciseName: "Weighted Dip Reps",
          sets: [{ reps: 8, weight: 20, bodyWeightKgSnapshot: 80 }],
        },
      ],
    }));
    const listed = await domain.listSessions(ctx, {});
    const repsSession = listed.find((s) => s.session.title === "Reps BW Session");
    assert.ok(repsSession);
    assert.equal(repsSession.blocks[0].topWeightKg, 100);
    assert.equal(repsSession.blocks[0].topPercentBw, 125);
  });
});
