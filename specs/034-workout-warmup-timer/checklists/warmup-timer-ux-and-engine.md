# Warm-up Timer UX & Engine Quality Checklist: Pre-Workout Warm-up Queue

**Purpose**: Validate completeness, clarity, consistency, and accessibility coverage of the Warm-up Timer Queue requirements across `spec.md`, `plan.md`, `contracts/`, and `workout-warmup-timer.md`
**Created**: 2026-11-29
**Feature**: [`spec.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/specs/034-workout-warmup-timer/spec.md)

**Note**: Reviewer-owned requirements-quality review artifact audited in Phase 6 (`--full`). `[x]` confirms the requirement quality criterion is explicitly satisfied in `spec.md` / `plan.md`.

## Requirement Completeness & Scope Boundaries

- [x] CHK001 Are factory default values for Warm-up (`enabledByDefault = true`, `Time Cap 15 min`, `1 round`, `60s` transition to Block 1) unambiguously quantified? [Clarity, Spec §FR-003]
- [x] CHK002 Is the `Log Session`-only scope (`!isEditMode && sessionBlocks.isNotEmpty()`) defined with explicit exclusion of standalone `TimerScreen` and historical edit mode? [Completeness, Spec §FR-002]
- [x] CHK003 Are Top-Bar Timer vs. per-block Card Timer anchor behaviors consistently distinguished when `enabledByDefault` is `true` vs. `false`? [Consistency, Spec §FR-004, §FR-005]
- [x] CHK004 Are all remaining workout blocks (`1..N`) specified to remain extrapolated as `E3MOM 180s × {sets}` with 1-based numbering preserved? [Completeness, Spec §FR-001, §FR-006]
- [x] CHK005 Is one-tap skip behavior from Warm-up to any workout block specified without modal confirmation friction? [Clarity, Spec §FR-008]

## Preferences, Persistence & Fallback Quality

- [x] CHK006 Does the spec define which fields persist via `Save as Default` (`enabledByDefault`, mode, duration/interval/work/rest, rounds, `transitionAfterSeconds`) versus which remain shared (`prepCountdownSeconds`, audio, vibration)? [Clarity, Spec §FR-009]
- [x] CHK007 Are ad-hoc session edits explicitly prevented from mutating saved Warm-up defaults unless `Save as Default` is invoked? [Consistency, Spec §FR-010]
- [x] CHK008 Are field clamp bounds (`targetMinutes 1..1440`, `intervalSeconds 5..3600`, `workSeconds 5..3600`, `restSeconds 0..3600`, `totalRounds 1..999`, `transitionAfterSeconds 0..3600`) and corrupt-JSON fallback to `FACTORY_DEFAULT` defined? [Completeness, DataModel §1]
- [x] CHK009 Is `Reset (15m Cap)` behavior specified to restore factory defaults and rebuild the current Warm-up draft consistently? [Completeness, Spec §FR-009]
- [x] CHK010 Is pure-Kotlin JSON serialization specified (`ActiveWorkoutDraftCodec.parseJsonRoot`, no `org.json.JSONObject`) to guarantee deterministic JVM unit tests? [Consistency, Research §1]

## Active Execution, Context Sync & Dock Safety

- [x] CHK011 Are active Warm-up header (`Warm-up • Stage 1 of N`), phase badge (`WARM-UP`), docked bar subtitle (`Cap MM:SS • 1/N`), and `Next Stage` early-advance specified consistently? [Clarity, Spec §FR-011]
- [x] CHK012 Does the spec explicitly prohibit false `"Timer Active"` highlights on workout block cards during Warm-up while highlighting Block 1 as `"Up Next"` during post-warmup transition? [Completeness, Spec §FR-012]
- [x] CHK013 Are `LiveSessionDockResolver` linkage and `shouldStopTimerOnDraftReset` behaviors defined for active Warm-up stages whose `queuedStages` reference active draft blocks? [Coverage, Spec §FR-013]
- [x] CHK014 Are conflict prompts (tapping a block card mid-Warm-up) vs. direct inspection (tapping Top-Bar mid-Warm-up) unambiguously defined? [Consistency, Spec §FR-014]

## Edge Cases, Accessibility & Governance

- [x] CHK015 Is collision prevention specified when a routine already contains a user block titled `"Warm-up"` (`WARMUP_BLOCK_KEY = "__workout_warmup__"`)? [Edge Case, Spec §Edge Cases]
- [x] CHK016 Is single-stage fallback behavior specified when all workout blocks are removed from the queue while Warm-up is anchored (`START TIMER`, zero trailing transition)? [Edge Case, Spec §Edge Cases]
- [x] CHK017 Is `0s (Direct)` post-warmup transition behavior defined to promote Block 1 immediately without entering `TimerPhase.TRANSITION`? [Edge Case, Spec §Edge Cases]
- [x] CHK018 Are non-color redundancy (`WARM-UP` / `PRE-WORKOUT` labels + `Icons.Filled.LocalFireDepartment` vector icon, zero structural emojis) and 4-theme Burnished Ochre contrast tokens specified? [Coverage, Spec §FR-011, §FR-015]
- [x] CHK019 Are minimum `48.dp` touch targets, `>= 8.dp` spacing, `tnum` typography, `360dp` + `1.3x` Dynamic Type layout stability, and boundary-only `LiveRegionMode.Polite` announcements specified? [Measurability, Spec §FR-015]
- [x] CHK020 Are zero Room SQLite / Firestore schema changes and full JVM unit test + lint + script regression verification gates documented? [Consistency, Plan §Constitution Check]

## Notes

- Audited against `spec.md`, `plan.md`, `data-model.md`, `contracts/workout-warmup-timer-contract.md`, and `design-system/crosstraining/pages/workout-warmup-timer.md`. All 20 items verified `[x]`.
