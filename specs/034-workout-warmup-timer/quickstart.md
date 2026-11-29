# Quickstart & Validation Guide: Pre-Workout Warm-up Timer Queue

## Prerequisites
- JDK 17 configured for Gradle (`.\gradlew.bat`).
- PowerShell 5.1 / `pwsh` for `Invoke-ScriptTests.ps1`.
- No emulator or Maestro setup required (`GEMINI.md` Rule #4).

## Deterministic Verification Commands
1. **Android JVM Unit Tests:**
   ```powershell
   .\gradlew.bat testDebugUnitTest --no-daemon
   ```
   Covers `WorkoutTimerQueueBuilderTest`, `DataModeManagerTest`, `LiveSessionDockResolverTest`, `ContinuousTimerTest`, and full regression suite.
2. **PowerShell Script Regression Tests:**
   ```powershell
   .\scripts\tests\Invoke-ScriptTests.ps1
   ```
3. **Android Lint Check:**
   ```powershell
   .\gradlew.bat lintDebug --no-daemon
   ```

## Expected Behavioral Checks (Unit & UI Contract)
- Top-Bar launch in active `Log Session` (`!isEditMode`, blocks present) resolves `TimerQueueAnchor.Warmup` (`Time Cap 15 min`, `60s` transition to Block 1) when `enabledByDefault == true`, or `Block(0)` when `false`.
- Historical edit mode (`isEditMode == true`) resolves `showWarmupOption = false` and omits the Warm-up anchor pill.
- Block card timer taps anchor at `Block(k)` while keeping `Warm-up` leading in `Start Queue From:`.
- `Warm-up Defaults` persists `enabledByDefault`, mode, durations, rounds, and `transitionAfterSeconds` cleanly across reloads while keeping prep/audio/vibration shared.
- `LiveSessionDockResolver` maintains workout linkage and safe draft-discard cleanup throughout active Warm-up execution.
