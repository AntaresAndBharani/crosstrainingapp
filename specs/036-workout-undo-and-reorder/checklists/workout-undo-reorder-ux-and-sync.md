# Requirements Quality Checklist: Workout Undo Recovery, Item Reordering & Live Timer Queue Sync

**Purpose**: Verify specification and design-plan completeness, clarity, edge-case coverage, and UX/architecture alignment prior to task breakdown and implementation.  
**Created**: 2026-12-02  
**Feature**: [spec.md](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/specs/036-workout-undo-and-reorder/spec.md) | [plan.md](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/specs/036-workout-undo-and-reorder/plan.md)

## Undo & Recovery Completeness

- [x] CHK001 Are all three workout item types (Simplified Complex, Standalone Exercise, and Legacy Block) covered by 1-tap Undo Snackbar recovery (`FR-001`, `FR-002`)?
- [x] CHK002 Is exact-index restoration (clamped to `[0, list.size]`) plus lossless preservation of weights, reps, multi-metric values, skipped flags, tracked PR slots, and custom PR overrides explicitly specified (`FR-002`, `SC-001`)?
- [x] CHK003 Is the session-scoped `recentlyRemovedItems` LIFO stack, max capacity (`10`), `Removed (N)` chip, and Top-Bar `⋮ -> Recently removed (N)` entry clearly bounded (`FR-003`, `FR-004`, `FR-005`)?
- [x] CHK004 Are persistence and clearing rules for `ActiveWorkoutDraftSnapshot.recentlyRemovedItems` across tab switches, restarts, Save Session, Discard Workout, and Daily Routine `Replace current` unambiguous (`FR-006`, `FR-007`)?
- [x] CHK005 Are duplicate saved-complex restore prevention (`block.id > 0L`), unrestricted standalone exercise restore, and idempotent repeat-restore behavior specified (`FR-008`, Edge Cases)?

## Reordering & Workout Order Synchronization

- [x] CHK006 Are both inline `↑` / `↓` controls on workout cards (`loadedAvailableBlocks.size > 1`) and the compact `ReorderWorkoutItemsSheet` (drag handles + `↑` / `↓` + `Apply Order` / `Cancel`) explicitly required (`FR-009`, `FR-010`, `FR-011`)?
- [x] CHK007 Does reordering propagate cleanly to visual card numbers (`1..N`), `ActiveWorkoutDraftSnapshot`, saved `SessionBlock.position`, Daily Routine template diff detection, and `Edit Session` dirty state (`FR-012`, `FR-013`)?
- [x] CHK008 Are drag-gesture scroll isolation (handle-only `pointerInput`) and live `uiKey` index lookup (preventing stale captured loop indices) specified in `research.md` and `contracts/`?

## Live Workout Timer Queue Auto-Sync

- [x] CHK009 Is protection of the currently running timer stage (`activeConfig` never interrupted or restarted on remove/reorder) explicitly mandated (`FR-014`, `FR-015`, `SC-003`)?
- [x] CHK010 Does `WorkoutTimerQueueBuilder` contract specify stable permutation of workout-linked upcoming stages while preserving custom stage overrides and pinning manual (`sourceBlockKey == null`) stages (`FR-014`)?
- [x] CHK011 Are stage capture on removal, mid-`TRANSITION` empty-queue completion, and Warm-up-active recovery on Undo/Restore explicitly defined (`FR-015`, `FR-016`)?
- [x] CHK012 Is non-interference with unrelated standalone timers or timers from other workouts explicitly verified (`FR-017`)?

## UX, Accessibility & Governance Alignment

- [x] CHK013 Does `workout-undo-and-reorder.md` reconcile `360dp @ fontScale = 1.3f` spacing using a 2-row `SessionItemHeaderRow` (`8.dp` gaps, `>= 48.dp` targets) so titles and controls never clip (`FR-018`)?
- [x] CHK014 Do all new components restrict color usage to Material 3 semantic tokens across all 4 `AppThemeMode` palettes (`DARK`, `LIGHT`, `DARK_HIGH_CONTRAST`, `LIGHT_HIGH_CONTRAST`)?
- [x] CHK015 Is zero Room SQLite schema churn preserved (`schemaVersion = 1` backward-compatible JSON append in `ActiveWorkoutDraftCodec`)?
- [x] CHK016 Are TalkBack accessibility labels, `tnum` tabular numerals, and `imePadding()` explicitly addressed (`FR-018`)?
- [x] CHK017 Are deterministic JVM unit tests mapped for every state transition, codec field, drag threshold calculation, and timer queue sync branch (`SC-005`)?
- [x] CHK018 Are pre-PR verification commands (`testDebugUnitTest`, `Invoke-ScriptTests.ps1`, `lintDebug`) aligned with `GEMINI.md` Rule 4 (no emulator/Maestro)?

## Notes

- Audited against `spec.md`, `plan.md`, `data-model.md`, `contracts/workout-undo-and-reorder-contract.md`, and `design-system/crosstraining/pages/workout-undo-and-reorder.md`. All 18 quality criteria are satisfied (`[x]`).
