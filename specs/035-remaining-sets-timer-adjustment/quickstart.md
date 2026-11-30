# Quickstart & Validation Guide: Persistent Remaining-Sets Live Timer Adjustment

## Prerequisites
- JDK 17 configured for Gradle (`.\gradlew.bat`).
- PowerShell 5.1 / `pwsh` for `Invoke-ScriptTests.ps1`.
- No Android emulator or Maestro setup required (`GEMINI.md` Rule #4).

## Deterministic Verification Commands
1. **Android JVM Unit Tests:**
   ```powershell
   .\gradlew.bat testDebugUnitTest --no-daemon
   ```
   Verifies `ContinuousTimerTest` (Groups 4, 5, 7, 13 + full suite) and `TimerEngineTest`.
2. **PowerShell Script Regression Tests:**
   ```powershell
   .\scripts\tests\Invoke-ScriptTests.ps1
   ```
3. **Android Lint Check:**
   ```powershell
   .\gradlew.bat lintDebug --no-daemon
   ```

## Core Behavioral Walkthrough Checks
- **E3MOM `180s × 9` Cumulative Carry-Forward:**
  1. Start `EMOM(intervalSeconds = 180, totalRounds = 9)` and advance to Round 3.
  2. Call `adjustRemainingRoundsDuration(30)` → Round 3 keeps `180s`, `totalSecondsRemaining` increases by `+180s` (`6 × 30s`), and Rounds `4..6` each start at `210s` (`03:30`).
  3. During Round 6, call `adjustRemainingRoundsDuration(-15)` → Round 6 keeps `210s`, `totalSecondsRemaining` decreases by `-45s` (`3 × 15s`), and Rounds `7..9` each start at `195s` (`03:15`).
- **Tabata & Block-Boundary Isolation:**
  - `TABATA` Work & Rest carry forward independently across `R2..R8`, `0s` Rest skips `REST` for all remaining rounds, `resetRemainingRoundsRestDuration()` leaves Work untouched, and `TRANSITION` / `promoteToConfig` clears overrides cleanly before Block 2 begins.
- **UI & Formatting:**
  - `ContinuousTimerUiResolver.formatDurationChip(195) == "03:15"`, `formatDurationChip(210) == "03:30"`, `resolveLiveAdjustmentUiState` emits `remainingRangeLabel = "R4–R9"`, `workDeltaFromBaseSeconds = 30`, and `LiveStepperRow` satisfies `>= 48.dp` targets with `>= 8.dp` horizontal spacing.
