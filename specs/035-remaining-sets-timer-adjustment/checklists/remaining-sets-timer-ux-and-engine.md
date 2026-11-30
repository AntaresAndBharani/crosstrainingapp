# Remaining-Sets Live Timer UX & Engine Quality Checklist: Persistent Remaining-Sets Adjustment

**Purpose**: Validate completeness, clarity, consistency, and UX/accessibility coverage across `spec.md`, `plan.md`, `contracts/`, and `pages/remaining-sets-timer-adjustment.md`
**Created**: 2026-11-30
**Feature**: [`spec.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/specs/035-remaining-sets-timer-adjustment/spec.md)

**Note**: Reviewer-owned requirements-quality artifact audited in Phase 6 (`--full`). `[x]` confirms the requirement quality criterion is explicitly satisfied in `spec.md` / `plan.md` / `contracts/`.

## Carry-Forward Engine & Math Completeness

- [x] CHK001 Are carry-forward semantics across all remaining sets (`currentRound + 1 .. totalRounds`) explicitly specified for `PREP`, `WORK`, and `REST` without mutating the currently executing set (`R{c}`)? [Clarity, Spec §FR-001, §FR-003]
- [x] CHK002 Are sequential cumulative adjustments unambiguously defined (`180s` -> `+30s` at R3 = `210s` for `R4..R9`; `-15s` at R6 = `195s` for `R7..R9`)? [Clarity, Spec §US2, §FR-004]
- [x] CHK003 Is `calculateTotalSecondsRemaining` unambiguously specified to apply effective remaining work and rest overrides across `safeRounds - currentRound` sets plus untouched `queuedStages`? [Completeness, Spec §FR-006, Contract §2]
- [x] CHK004 Are domain clamps (`5..86400s` work, `0..3600s` rest/transition) and baseline-equality normalization (`clamped == base -> null`) defined? [Completeness, DataModel §1, Contract §1]
- [x] CHK005 Is `TABATA` dual-axis parity (`Work` & `Rest` independent carry-forward, `0s` Rest skipping `REST` for all remaining sets, independent Work vs. Rest reset) fully specified? [Coverage, Spec §FR-002, §FR-005, §FR-009]

## Boundaries, Round Edits & Continuity

- [x] CHK006 Is block-boundary isolation specified so overrides clear at `TRANSITION` / stage promotion, stage finish, and `restartCurrentStage()` while leaving subsequent queued blocks intact? [Completeness, Spec §FR-007]
- [x] CHK007 Are `setTotalRounds` (`+1` / `-1` including shrinking down to `currentRound` or adding from final round) and mid-block `previousRound()` specified to preserve active carry-forward pace? [Consistency, Spec §FR-008]
- [x] CHK008 Is `previousRound()` from `FINISHED` distinguished cleanly from mid-block rewind by restoring the original baseline (`null` overrides)? [Edge Case, Spec §FR-008]
- [x] CHK009 Is `PREP`-phase adjustment specified cleanly (`totalRounds > 1` edits `R2..totalRounds`; `totalRounds == 1` hides stepper)? [Edge Case, Spec §Edge Cases]

## UI/UX Ergonomics, Formatting & Accessibility (`ui-ux-pro-max`)

- [x] CHK010 Does `LiveStepperRow` explicitly replace single-row `4.dp`-spaced crowding with a two-tier layout featuring `>= 48.dp` targets and `>= 8.dp` horizontal spacing? [Completeness, Spec §FR-012, Design §2]
- [x] CHK011 Are scope labels (`Remaining Sets (R4–R9)` / `Remaining Set (R9)` / `Remaining Work (...)` / `Remaining Rest (...)`), signed baseline deltas (`+30s from 03:00`), and 1-tap `Reset` consistently specified? [Clarity, Spec §FR-010, Design §2]
- [x] CHK012 Is `ContinuousTimerUiResolver.formatDurationChip` updated cleanly so all durations `>= 120s` render consistently in `MM:SS` (`03:15`, `03:30`) without jumping to raw seconds? [Clarity, Spec §FR-010, Design §4]
- [x] CHK013 Does `DurationTapToTypeDialog` disclose target set range + active-set immutability and render a live `MM:SS` preview for inputs `>= 60s`? [Completeness, Spec §FR-011, Design §4]
- [x] CHK014 Are 4-theme Material tokens (`primaryContainer` / `primary` border paired with non-color delta & Reset text), `tnum` numerals, native disabled bounds (`enabled = false`), `360dp` @ `1.3x` safety, and adjustment-only `LiveRegionMode.Polite` announcements specified? [Coverage, Spec §FR-012, Design §3, §5]
- [x] CHK015 Are both `InSessionTimerSheet` (`Log Session`) and standalone `TimerScreen` plus docked `InSessionTimerBar` / `TimerNotificationFormatter` confirmed consistent? [Consistency, Spec §Edge Cases]
- [x] CHK016 Are zero schema migrations (`0` Room/Firestore changes) and full JVM unit test + lint + script regression verification gates confirmed? [Governance, Plan §Constitution Check]

## Notes

- Audited against `spec.md`, `plan.md`, `data-model.md`, `contracts/remaining-sets-timer-adjustment-contract.md`, and `design-system/crosstraining/pages/remaining-sets-timer-adjustment.md`. All 16 items verified `[x]`.
