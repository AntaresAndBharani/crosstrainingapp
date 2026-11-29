# Implementation Plan: Configurable Default Pre-Workout Warm-up Stage

**Branch**: `034-workout-warmup-timer` (`feat/034-workout-warmup-timer`) | **Date**: 2026-11-29 | **Spec**: [`spec.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/specs/034-workout-warmup-timer/spec.md)

**Input**: Feature specification from `/specs/034-workout-warmup-timer/spec.md`

## Summary

Add a configurable default pre-workout **Warm-up** stage (`TimerMode.TIME_CAP`, `15 min`, `1` round, `60s` transition into Block 1) to `InSessionTimerSheet` strictly for active `Log Session` workouts (`!isEditMode && sessionBlocks.isNotEmpty()`). Extend pure domain queue construction (`WorkoutTimerQueueBuilder.buildFromWarmup` and `resolveDefaultAnchor`), local `SharedPreferences` defaults (`WorkoutWarmupDefaults` in `DataModeManager` + `AppViewModel`), workout ownership detection across queued blocks (`LiveSessionDockResolver` + `AppNavigation`), Burnished Ochre Warm-up presentation/accessibility (`ContinuousTimerUiResolver`, `ContinuousTimerComponents`, `InSessionTimerBar`, `LiveSessionDock`), and anchor/defaults UI controls (`InSessionTimerSheet`, `SessionEditor`).

## Technical Context

**Language/Version**: Kotlin (JVM 17), Gradle Kotlin DSL (`.\gradlew.bat`)
**Primary Dependencies**: Jetpack Compose + Material 3, Material Icons Extended (`Icons.Filled.LocalFireDepartment`), Lifecycle `collectAsStateWithLifecycle`, Coroutines `StateFlow`
**Storage**: Local `SharedPreferences("crosstraining-prefs")` via `DataModeManager` (`0` Room SQLite migrations, `0` Firestore changes)
**Testing**: JUnit4 + Kotlinx Coroutines Test (`.\gradlew.bat testDebugUnitTest --no-daemon`), Android Lint (`lintDebug`), PowerShell regression suite (`Invoke-ScriptTests.ps1`)
**Target Platform**: Android (`minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`)
**Project Type**: Android mobile application
**Performance Goals**: Zero recomposition bloat (`@Immutable` models, keyed `LazyRow`, `remember`), instant anchor switching (`< 16ms`)
**Constraints**: Pure-Kotlin JSON codec (no `org.json.JSONObject` for JVM test parity), `>= 48.dp` touch targets with `>= 8.dp` gaps, `tnum` numerals, 4-theme parity (`DARK`, `LIGHT`, `DARK_HIGH_CONTRAST`, `LIGHT_HIGH_CONTRAST`), `360dp` + `1.3x` Dynamic Type compliance, zero emulator/Maestro runs
**Scale/Scope**: 11 modified Kotlin source files + 4 extended JVM test suites

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

- **I. MVVM & UDF:** Pass — `WorkoutWarmupDefaults` flows `AppViewModel` (`StateFlow`) → `SessionEditor` (`collectAsStateWithLifecycle`) → `InSessionTimerSheet` (`onSaveWarmupDefaults` / `onResetWarmupDefaults` callbacks); queue building stays pure in `WorkoutTimerQueueBuilder`.
- **II. Pure Deterministic Analytics & Consistency:** Pass — `WorkoutTimerQueueBuilder.buildFromWarmup`, `WorkoutWarmupDefaults.sanitized()`, and `ContinuousTimerUiResolver` helpers are deterministic pure Kotlin functions.
- **III. Test-First & 100% CI Parity:** Pass — Full JVM unit tests added across `WorkoutTimerQueueBuilderTest`, `DataModeManagerTest`, `LiveSessionDockResolverTest`, and `ContinuousTimerTest`; `testDebugUnitTest`, `Invoke-ScriptTests.ps1`, and `lintDebug` verified pre-PR.
- **IV. Responsive Mobile UX & Accessibility:** Pass — Complies with `MASTER.md`, `pages/routine-timer-queue.md`, and `pages/workout-warmup-timer.md` (`48.dp` targets, `8.dp` gaps, `tnum`, zero structural emojis, Burnished Ochre + explicit text labels, `360dp` @ `1.3x` layout safety, boundary-only TalkBack).
- **V. Offline-First & Zero Schema Churn:** Pass — Uses existing `DataModeManager` `SharedPreferences` with zero Room schema changes and zero machine-specific `gradle.properties` edits.
- **VI & VII. CI Governance & MCP:** Pass — `mcp-server/` untouched; PR lifecycle and `CHANGELOG.md` updated cleanly.

*Post-Phase 1 Re-Check:* Confirmed all 7 principles pass cleanly with zero violations.

## Project Structure

### Documentation (this feature)

```text
specs/034-workout-warmup-timer/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── workout-warmup-timer-contract.md
├── checklists/
│   ├── requirements.md
│   └── warmup-timer-ux-and-engine.md
└── tasks.md
```

### Source Code (repository root)

```text
app/src/main/java/com/fractanomics/crosstraining/
├── data/DataModeManager.kt
└── ui/
    ├── AppViewModel.kt
    ├── components/
    │   ├── ContinuousTimerComponents.kt
    │   ├── InSessionTimerBar.kt
    │   ├── InSessionTimerSheet.kt
    │   └── LiveSessionDock.kt
    ├── draft/LiveSessionDockResolver.kt
    ├── navigation/AppNavigation.kt
    ├── screens/SessionEditor.kt
    └── timer/
        ├── ContinuousTimerUiResolver.kt
        ├── WorkoutTimer.kt
        └── WorkoutTimerQueueBuilder.kt

app/src/test/java/com/fractanomics/crosstraining/
├── data/DataModeManagerTest.kt
└── ui/
    ├── draft/LiveSessionDockResolverTest.kt
    └── timer/
        ├── ContinuousTimerTest.kt
        └── WorkoutTimerQueueBuilderTest.kt
```

**Structure Decision**: Integrated directly into the existing single-module Android app packages (`data`, `ui/timer`, `ui/draft`, `ui/components`, `ui/navigation`, `ui/screens`) and mirrored under `app/src/test/java/`.

## Complexity Tracking

No Constitution violations — zero exceptions required.
