# Implementation Plan: Persistent Remaining-Sets Live Timer Adjustment

**Branch**: `feat/035-remaining-sets-timer-adjustment` | **Date**: 2026-11-30 | **Spec**: [`spec.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/specs/035-remaining-sets-timer-adjustment/spec.md)

**Input**: Feature specification from `/specs/035-remaining-sets-timer-adjustment/spec.md`

## Summary

Upgrade live workout timer round-duration adjustments in [`TimerEngine.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/timer/TimerEngine.kt), [`WorkoutTimer.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/timer/WorkoutTimer.kt), [`ContinuousTimerUiResolver.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/timer/ContinuousTimerUiResolver.kt), and [`ContinuousTimerComponents.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/components/ContinuousTimerComponents.kt) so any mid-block adjustment (`+` / `-` or numeric entry) carries forward cumulatively across **all remaining sets (`R{c+1}..totalRounds`) of the active block**, recalculates `totalSecondsRemaining` across every remaining set, preserves the adjusted block pace on mid-block round edits and rewinds, resets cleanly at stage boundaries or restarts, and surfaces a two-tier `>= 48.dp` / `>= 8.dp`-spaced `LiveStepperRow` with range labels (`Remaining Sets (R4–R9)`), signed baseline deltas (`+30s from 03:00`), 1-tap `Reset`, and consistent `MM:SS` formatting (`>= 120s`).

## Technical Context

**Language/Version**: Kotlin (JVM 17), Gradle Kotlin DSL (`.\gradlew.bat`)
**Primary Dependencies**: Jetpack Compose + Material 3, Material Icons Extended (`Icons.Filled.Edit`), Lifecycle `collectAsStateWithLifecycle`, Coroutines `StateFlow`
**Storage**: Pure runtime state in `TimerEngine` / `TimerSnapshot` (`0` Room SQLite migrations, `0` Firestore changes, `0` `SharedPreferences` changes)
**Testing**: JUnit4 + Kotlinx Coroutines Test (`.\gradlew.bat testDebugUnitTest --no-daemon`), Android Lint (`lintDebug`), PowerShell regression suite (`Invoke-ScriptTests.ps1`)
**Target Platform**: Android (`minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`)
**Project Type**: Android mobile application
**Performance Goals**: Instant deterministic remaining-time recalculation on `StateFlow<TimerSnapshot>` updates (`0` lag), `@Immutable` UI projection (`LiveAdjustmentUiState`), zero unnecessary recompositions
**Constraints**: Pure Kotlin engine & UI resolver logic testable on JVM; `>= 48.dp` touch targets with `>= 8.dp` spacing; `tnum` numerals; 4-theme parity (`DARK`, `LIGHT`, `DARK_HIGH_CONTRAST`, `LIGHT_HIGH_CONTRAST`); `360dp` + `1.3x` Dynamic Type compliance; zero emulator/Maestro runs
**Scale/Scope**: 4 modified production Kotlin files + 2 extended JVM unit test suites

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

- **I. MVVM & UDF:** Pass — `TimerEngine` exposes immutable `StateFlow<TimerSnapshot>`, `ContinuousTimerUiResolver` computes `@Immutable LiveAdjustmentUiState`, and `ActiveContinuousTimerCard` dispatches pure user intent callbacks.
- **II. Pure Deterministic Analytics & Consistency:** Pass — `TimerEngine.calculateTotalSecondsRemaining`, `ContinuousTimerUiResolver.resolveLiveAdjustmentUiState`, `formatDurationChip`, and `formatRemainingOverrideDelta` are pure deterministic Kotlin functions.
- **III. Test-First & 100% CI Parity:** Pass — Full JVM unit test coverage added/updated in `ContinuousTimerTest` and `TimerEngineTest`, plus `testDebugUnitTest`, `Invoke-ScriptTests.ps1`, and `lintDebug` gates.
- **IV. Responsive Mobile UX & Accessibility:** Pass — Complies with `MASTER.md`, `pages/routine-timer-queue.md`, and `pages/remaining-sets-timer-adjustment.md` (`>= 48.dp` targets, `>= 8.dp` spacing fixing prior `4.dp` gap, `tnum`, `360dp` @ `1.3x` two-tier reflow, 4-theme tokens paired with text deltas, boundary `enabled` states, and adjustment-only `LiveRegionMode.Polite` confirmations).
- **V. Offline-First & Zero Schema Churn:** Pass — Pure runtime `TimerSnapshot` state; zero Room migrations, zero Firestore rule changes, and zero machine-specific `gradle.properties` changes.
- **VI & VII. CI Governance & MCP:** Pass — `mcp-server/` untouched; PR review pipeline, `CHANGELOG.md`, and exact-SHA CI gating followed.

*Post-Phase 1 Re-Check:* Confirmed all 7 principles pass cleanly with zero violations.

## Project Structure

### Documentation (this feature)

```text
specs/035-remaining-sets-timer-adjustment/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── remaining-sets-timer-adjustment-contract.md
├── checklists/
│   ├── requirements.md
│   └── remaining-sets-timer-ux-and-engine.md
└── tasks.md
```

### Source Code (repository root)

```text
app/src/main/java/com/fractanomics/crosstraining/ui/
├── components/
│   └── ContinuousTimerComponents.kt
└── timer/
    ├── ContinuousTimerUiResolver.kt
    ├── TimerEngine.kt
    └── WorkoutTimer.kt

app/src/test/java/com/fractanomics/crosstraining/ui/timer/
├── ContinuousTimerTest.kt
└── TimerEngineTest.kt
```

**Structure Decision**: Scoped directly inside the existing Android app timer engine, resolver, and component packages (`ui/timer`, `ui/components`) and mirrored under `app/src/test/java/.../ui/timer/`.

## Complexity Tracking

No Constitution violations — zero exceptions required.
