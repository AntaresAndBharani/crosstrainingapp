import assert from "node:assert/strict";
import { describe, it } from "node:test";
import { InMemoryBackingStore, WorkoutDomainService } from "../src/store.js";

describe("Isometric Logs (MCP domain)", () => {
  it("supports logging, listing/filtering, and soft-deleting isometric completions", async () => {
    const store = new InMemoryBackingStore();
    const domain = new WorkoutDomainService(store);
    const ctx = { uid: "u-iso", email: "iso@example.com", env: "snapshot" as const };

    const t1 = 1766130000000;
    const t2 = 1766160000000;

    const first = await domain.logIsometric(ctx, {
      id: "iso-a",
      exerciseName: "Spanish Squat Isometric Hold",
      completedAtMillis: t1,
      sourceType: "STANDALONE",
    });
    assert.equal(first.id, "iso-a");
    assert.equal(first.sourceType, "STANDALONE");
    assert.equal(first.deletedAtMillis, null);

    // Auto-created exercise must be ISOMETRIC / TIME / tracksRepMax=false
    const exercises = await store.readCollection<{
      id: number;
      name: string;
      category: string;
      metricType: string;
      tracksRepMax: boolean;
    }>(ctx, "exercises");
    const createdEx = exercises.find((e) => e.name === "Spanish Squat Isometric Hold");
    assert.ok(createdEx, "Expected isometric exercise to be auto-created");
    assert.equal(createdEx.category, "ISOMETRIC");
    assert.equal(createdEx.metricType, "TIME");
    assert.equal(createdEx.tracksRepMax, false);

    // Second completion same day (ROUTINE)
    const second = await domain.logIsometric(ctx, {
      id: "iso-b",
      exerciseName: "Spanish Squat Isometric Hold",
      completedAtMillis: t2,
      sourceType: "ROUTINE",
      routineId: 9,
    });
    assert.equal(second.exerciseId, createdEx.id);
    assert.equal(second.routineId, 9);

    const listed = await domain.listIsometricLogs(ctx, { exerciseName: "spanish" });
    assert.equal(listed.length, 2);
    assert.equal(listed[0].id, "iso-b"); // newest first
    assert.equal(listed[1].id, "iso-a");

    const deleted = await domain.deleteIsometricLog(ctx, "iso-a");
    assert.equal(deleted, true);

    const afterDelete = await domain.listIsometricLogs(ctx);
    assert.equal(afterDelete.length, 1);
    assert.equal(afterDelete[0].id, "iso-b");

    const deleteMissing = await domain.deleteIsometricLog(ctx, "iso-a");
    assert.equal(deleteMissing, false);
  });
});
