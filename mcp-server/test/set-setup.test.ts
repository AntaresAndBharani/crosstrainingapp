import test from "node:test";
import assert from "node:assert/strict";
import {
  encodeRoutineSetSetupHeader,
  decodeRoutineSetSetupHeader,
  encodeSetMetaHeader,
  decodeSetMeta,
  stripSetMeta,
  isSubBoutMeta,
  isWarmupOrFeederMeta,
} from "../src/set-setup.js";
import {
  extractCleanRoutineNotes,
  encodeDailyRoutineAlternativesHeader,
  decodeDailyRoutineAlternativesHeader,
} from "../src/schemas.js";

test("straight set setup omits dr_setup header", () => {
  const header = encodeRoutineSetSetupHeader({
    v: 1,
    p: "STRAIGHT",
    s: [{ id: "s1", r: "WORKING", rp: { k: "F", n: 8 } }],
  });
  assert.equal(header, "");
});

test("advanced dr_setup round-trips and is stripped cleanly from notes", () => {
  const setup = {
    v: 1,
    p: "TOP_AND_BACKOFF",
    d: { lb: "RELATIVE_TO_TOP" as const, es: "RIR" as const, t: "3-1-1-0" },
    s: [
      { id: "s1", r: "WARM_UP", rp: { k: "F" as const, n: 12 }, ld: { k: "TOP", f: 0.5 }, rs: 60 },
      {
        id: "s2",
        r: "TOP",
        rp: { k: "R" as const, mn: 6, mx: 8 },
        ef: { rir: 0, bf: true },
        sm: { k: "REST_PAUSE", bc: 2, ir: 15 },
        et: [{ k: "FORCED_REPS", n: 2 }],
        rs: 180,
      },
      {
        id: "s3",
        r: "BACK_OFF",
        rp: { k: "R" as const, mn: 8, mx: 10 },
        ld: { k: "TOP", f: 0.85, off: true },
        ef: { rir: 1 },
        rs: 150,
      },
    ],
  };

  const header = encodeRoutineSetSetupHeader(setup);
  assert.match(header, /^\[dr_setup=[A-Za-z0-9_-]+\]$/);

  const notes = `${header}\nSeat height #4`;
  assert.equal(extractCleanRoutineNotes(notes), "Seat height #4");

  const decoded = decodeRoutineSetSetupHeader(notes);
  assert.ok(decoded);
  assert.equal(decoded.p, "TOP_AND_BACKOFF");
  assert.equal(decoded.s.length, 3);
  assert.equal(decoded.s[1].sm?.k, "REST_PAUSE");
  assert.equal(decoded.s[2].ld?.off, true);
});

test("dr_alts encodes and decodes per-alternative ss set setup override", () => {
  const customSetup = {
    v: 1,
    p: "HEAVY_DUTY_HIT",
    s: [
      { id: "s1", r: "TOP", rp: { k: "R" as const, mn: 6, mx: 10 }, ef: { rir: 0, bf: true } },
    ],
  };
  const header = encodeDailyRoutineAlternativesHeader([
    { itemType: "EXERCISE", exerciseId: 11, exerciseName: "Machine Press", setSetup: null },
    { itemType: "EXERCISE", exerciseId: 12, exerciseName: "DB Press", setSetup: customSetup },
  ]);
  const decoded = decodeDailyRoutineAlternativesHeader(header);
  assert.equal(decoded.length, 2);
  assert.equal(decoded[0].setSetup, null);
  assert.equal(decoded[1].setSetup?.p, "HEAVY_DUTY_HIT");
});

test("set_meta encodes, decodes, strips, and classifies WU/FD/sub-bout", () => {
  const wuHeader = encodeSetMetaHeader({ role: "WU" });
  assert.equal(isWarmupOrFeederMeta(decodeSetMeta(wuHeader)), true);

  const fdHeader = encodeSetMetaHeader({ role: "FD" });
  assert.equal(isWarmupOrFeederMeta(decodeSetMeta(fdHeader)), true);

  const rpHeader = encodeSetMetaHeader({ role: "TOP", sub: "RP", idx: 1, rir: 0 });
  const combined = `${rpHeader}\nClean cue`;
  assert.equal(stripSetMeta(combined), "Clean cue");
  assert.equal(extractCleanRoutineNotes(combined), "Clean cue");
  const parsed = decodeSetMeta(combined);
  assert.equal(isSubBoutMeta(parsed), true);
  assert.equal(parsed?.sub, "RP");
  assert.equal(parsed?.idx, 1);
  assert.equal(parsed?.rir, 0);
});

test("logDailyRoutineSession preserves primary and alt setSetup on update_routine_template and honors set_meta", async () => {
  const { InMemoryBackingStore, WorkoutDomainService } = await import("../src/store.js");
  const store = new InMemoryBackingStore();
  const domain = new WorkoutDomainService(store);
  const ctx = { uid: "u-ss", email: "ss@example.com", env: "production" as const };

  await domain.upsertWeightEntry(ctx, { date: "2026-12-20", weightKg: 80 });

  const primarySetup = {
    v: 1,
    p: "TOP_AND_BACKOFF",
    s: [
      { id: "s1", r: "TOP", rp: { k: "R" as const, mn: 6, mx: 8 }, ef: { rir: 0 }, rs: 180 },
    ],
  };
  const altSetup = {
    v: 1,
    p: "HEAVY_DUTY_HIT",
    s: [
      { id: "s1", r: "TOP", rp: { k: "F" as const, n: 8 }, ef: { rir: 0, bf: true }, rs: 240 },
    ],
  };

  const created = await domain.upsertDailyRoutine(ctx, {
    title: "Push HIT",
    items: [
      {
        item_type: "EXERCISE",
        exercise_name: "Neutral Grip Press",
        set_setup: primarySetup,
        alternatives: [
          {
            item_type: "EXERCISE",
            exercise_name: "DB Press",
            set_setup: altSetup,
          },
        ],
      },
    ],
  });

  await domain.logDailyRoutineSession(ctx, {
    date: "2026-12-22",
    routine_id: created.id,
    update_routine_template: true,
    logged_items: [
      {
        item_type: "EXERCISE",
        exercise_name: "Neutral Grip Press",
        sets: [
          { reps: 10, weight_kg: 40, set_meta: { role: "WU" } },
          { reps: 8, weight_kg: 100, set_meta: { role: "TOP", rir: 0 } },
          { reps: 5, weight_kg: 60, set_meta: { role: "TOP", sub: "DROP", idx: 1 } },
          { reps: 10, weight_kg: 80, set_meta: { role: "BO", rir: 1 } },
        ],
      },
    ],
  });

  const routinesAfter = await domain.listDailyRoutines(ctx, {});
  const itemAfter = routinesAfter[0].items[0];
  assert.equal(itemAfter.setSetup?.p, "TOP_AND_BACKOFF");
  assert.equal(itemAfter.alternatives[0].setSetup?.p, "HEAVY_DUTY_HIT");

  const sessions = await domain.listSessions(ctx, { limit: 5 });
  const blk = sessions[0].blocks[0];
  assert.equal(blk.sets[0].isWarmup, true);
  assert.equal(blk.sets[1].isFailed, false);
  // avgPercentBw uses primary working sets only: (100 + 80) / 2 = 90 kg -> 112.5% of 80 kg BW
  assert.equal(blk.avgPercentBw, 112.5);
  // volumePercentBw includes drop set: (100*8 + 60*5 + 80*10) = 1900 kg -> 2375.0% of 80 kg BW
  assert.equal(blk.volumePercentBw, 2375);
});

