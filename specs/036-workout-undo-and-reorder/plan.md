# Implementation Plan: Workout Undo Recovery, Item Reordering & Live Timer Queue Sync

**Branch**: `feat/036-workout-undo-and-reorder` | **Date**: 2026-12-02 | **Spec**: [`spec.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/specs/036-workout-undo-and-reorder/spec.md)

**Input**: Feature specification from `/specs/036-workout-undo-and-reorder/spec.md`

## Summary

Add lossless workout item removal recovery and versatile workout item reordering across `Log Session` and `History → Edit / Copy Session`:
1. **Undo Snackbar + Persistent Recovery Stack**: Removing any complex, standalone exercise, or legacy block immediately shows a `SnackbarDuration.Long` **Undo** Snackbar and pushes a snapshot onto a session-scoped LIFO `recentlyRemovedItems` list (max 10) persisted in `ActiveWorkoutDraftSnapshot` (`ActiveWorkoutDraftCodec`, zero Room schema changes) and surfaced via a compact **`Removed (N)`** chip + Top-Bar `⋮ -> Recently removed (N)` (`RecentlyRemovedItemsSheet`).
2. **Inline `↑`/`↓` + Drag-and-Drop Reorder Sheet**: Add a responsive 2-row `SessionItemHeaderRow` with `48.dp` `↑` / `↓` buttons when 2+ items exist, a compact `WorkoutOrderAndRecoveryBar` strip (`Reorder` chip), and Top-Bar `⋮ -> Reorder workout` opening `ReorderWorkoutItemsSheet` featuring `48.dp` drag handles (`Icons.Filled.DragHandle`) + `↑` / `↓` arrows, updating visual numbering, saved `SessionBlock.position`, Daily Routine template diff detection, and `Edit Session` dirty tracking.
3. **Live Workout Timer Queue Auto-Sync**: Extend `WorkoutTimerQueueBuilder` with pure deterministic sync functions so active workout-linked timer queues automatically reorder, remove (capturing removed stages), and restore upcoming stages in `TimerEngine.setQueuedStages` without ever interrupting the currently executing stage or mutating unrelated timers.

## Technical Context

**Language/Version**: Kotlin (JVM 17), Gradle Kotlin DSL (`.\gradlew.bat`)  
**Primary Dependencies**: Jetpack Compose + Material 3, Material Icons Extended (`SwapVert`, `Restore`, `DragHandle`, `ArrowUpward`, `ArrowDownward`), Lifecycle `collectAsStateWithLifecycle`, Coroutines `StateFlow`  
**Storage**: `ActiveWorkoutDraftSnapshot` JSON via `ActiveWorkoutDraftCodec` in `DataModeManager` (`0` Room SQLite migrations, `0` Firestore changes)  
**Testing**: JUnit4 + Kotlinx Coroutines Test (`.\gradlew.bat testDebugUnitTest --no-daemon`), PowerShell script regression suite (`.\scripts\tests\Invoke-ScriptTests.ps1`), Android Lint (`.\gradlew.bat lintDebug --no-daemon`)  
**Target Platform**: Android (`minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`)  
**Project Type**: Android mobile application  
**Performance Goals**: Instant list state swaps (`< 16ms` per drag step), zero full-screen recomposition loops during drag, pure JVM deterministic helpers  
**Constraints**: `>= 48.dp` touch targets with `>= 8.dp` spacing; `360dp` @ `fontScale = 1.3f` layout safety; 4-theme parity (`DARK`, `LIGHT`, `DARK_HIGH_CONTRAST`, `LIGHT_HIGH_CONTRAST`); `tnum` numerals; `imePadding()`; zero emulator/Maestro runs  
**Scale/Scope**: 6 modified production files + 1 new pure-state/sheet Kotlin module (`SessionWorkoutOrderAndUndo.kt`) + 1 new design-system page doc + 3 JVM unit test suites (1 new, 2 extended)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

- **I. MVVM & UDF**: Pass — `SessionWorkoutOrderAndUndo.kt` and `WorkoutTimerQueueBuilder.kt` isolate pure state transitions from Composables; `LogSessionScreen` persists `ActiveWorkoutDraftSnapshot` through `AppViewModel` -> `DataModeManager`; timer mutations flow through `TimerEngine.setQueuedStages`.
- **II. Pure Deterministic Analytics & Display-Unit Consistency**: Pass — All undo/restore, reorder, drag-threshold math, and timer queue sync operations are deterministic pure Kotlin functions independent of Android framework APIs.
- **III. Test-First & 100% CI Parity**: Pass — Full JVM unit test coverage added in `SessionWorkoutOrderAndUndoTest.kt`, `ActiveWorkoutDraftCodecTest.kt`, and `WorkoutTimerQueueBuilderTest.kt`, verified via `testDebugUnitTest`, `Invoke-ScriptTests.ps1`, and `lintDebug`.
- **IV. Responsive Mobile UX & Accessibility**: Pass — Governed by `MASTER.md` and `design-system/crosstraining/pages/workout-undo-and-reorder.md` (two-row `SessionItemHeaderRow` preventing `360dp @ 1.3f` clipping, `48.dp` touch targets, `>= 8.dp` spacing, dedicated drag handles avoiding scroll conflicts, `tnum`, 4-theme tokens, explicit TalkBack labels).
- **V. Offline-First & Zero Schema Churn**: Pass — `ActiveWorkoutDraftSnapshot` keeps `schemaVersion = 1` with backward-compatible JSON serialization; zero Room migrations, zero Firestore edits, zero machine-specific `gradle.properties`.
- **VI & VII. CI Governance & MCP**: Pass — `mcp-server/` untouched; `CHANGELOG.md` updated under `[Unreleased]`; PR & remote CI checks verified cleanly.

*Post-Phase 1 Re-Check*: All 7 principles satisfied with zero exceptions.

## Project Structure

### Documentation (this feature)

```text
specs/036-workout-undo-and-reorder/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── workout-undo-and-reorder-contract.md
├── checklists/
│   ├── requirements.md
│   └── workout-undo-reorder-ux-and-sync.md
└── tasks.md

design-system/crosstraining/pages/
└── workout-undo-and-reorder.md
```

### Source Code (repository root)

```text
app/src/main/java/com/fractanomics/crosstraining/ui/
├── draft/
│   ├── ActiveWorkoutDraft.kt
│   └── ActiveWorkoutDraftCodec.kt
├── screens/
│   ├── CompactComplexLogComponents.kt
│   ├── SessionEditor.kt
│   ├── SessionWorkoutOrderAndUndo.kt
│   └── SimplifiedBlockLogComponents.kt
└── timer/
    └── WorkoutTimerQueueBuilder.kt

app/src/main/res/values/
└── strings.xml

app/src/test/java/com/fractanomics/crosstraining/ui/
├── draft/
│   └── ActiveWorkoutDraftCodecTest.kt
├── screens/
│   └── SessionWorkoutOrderAndUndoTest.kt
└── timer/
    └── WorkoutTimerQueueBuilderTest.kt
```

**Structure Decision**: Keep all pure recovery, ordering, and drag-threshold logic together with the compact recovery/reorder bottom sheets in `ui/screens/SessionWorkoutOrderAndUndo.kt`, draft snapshots in `ui/draft/`, and timer queue sync in `ui/timer/WorkoutTimerQueueBuilder.kt`, mirrored cleanly under `app/src/test/java/.../ui/`.

## Complexity Tracking

No Constitution violations — zero exceptions required.
