# Page Override: Persistent Remaining-Sets Live Timer Adjustment (`remaining-sets-timer-adjustment`)

> **IMPORTANT:** Rules in this file extend [`pages/routine-timer-queue.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/pages/routine-timer-queue.md) and **override** [`MASTER.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/MASTER.md) for the live round/interval adjustment controls inside `ActiveContinuousTimerCard`.
> For global Material 3 palettes, typography, and multi-stage queue rules, refer to [`MASTER.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/MASTER.md) and [`pages/routine-timer-queue.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/pages/routine-timer-queue.md).

---

## 1. Surface Inventory & Scope

This override applies to the active live-adjustment UI rendered during `TimerPhase.PREP`, `TimerPhase.WORK`, `TimerPhase.REST`, and `TimerPhase.TRANSITION` across both `Log Session` ([`InSessionTimerSheet.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/components/InSessionTimerSheet.kt)) and standalone [`TimerScreen.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/screens/TimerScreen.kt):

- [`ContinuousTimerComponents.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/components/ContinuousTimerComponents.kt)
  - `ActiveContinuousTimerCard` live round & remaining-sets adjustment section (`Rounds` stepper + `LiveStepperRow` instances) and `DurationTapToTypeDialog`.
- [`ContinuousTimerUiResolver.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/timer/ContinuousTimerUiResolver.kt)
  - `@Immutable LiveAdjustmentUiState`, `resolveLiveAdjustmentUiState`, `formatDurationChip`, `formatRemainingOverrideDelta`, and boundary-only TalkBack announcements.

---

## 2. Two-Tier `LiveStepperRow` Layout & Touch Ergonomics (`360dp` + `1.3x` Fix)

Per verified `ui-ux-pro-max` guidance (`--domain web`: Touch Target Size `>= 48dp` & Touch Spacing `>= 8dp`; `--domain ux`: Compact Label Overflow & Confirmation Messages):

1. **Resolve Existing Single-Row Cramming & `4.dp` Spacing Defect:**
   - The previous single-row `LiveStepperRow` packed label + `-15s` + value chip + `+15s` onto one horizontal line with `Arrangement.spacedBy(4.dp)`, leaving insufficient label width on `360dp` viewports at `fontScale >= 1.3f` and violating the `>= 8.dp` adjacent touch-target spacing standard.
   - Refactor `LiveStepperRow` into a **two-tier stacked `Column`** (`verticalArrangement = Arrangement.spacedBy(6.dp)`):
     - **Tier 1 — Header Row (`Row`, `fillMaxWidth()`, `Arrangement.SpaceBetween`, `Alignment.CenterVertically`):**
       - **Left `Column` (`weight(1f)`):**
         - Primary scope label (`MaterialTheme.typography.labelLarge`, `FontWeight.SemiBold`, `maxLines = 2`, `overflow = TextOverflow.Ellipsis`):
           - Single remaining round (`nextRound == totalRounds`): `"Remaining Set (R{n})"` (or `"Remaining Work (R{n})"` / `"Remaining Rest (R{n})"` for `TABATA`).
           - Multiple remaining rounds (`nextRound < totalRounds`): `"Remaining Sets (R{next}–R{total})"` (or `"Remaining Work (R{next}–R{total})"` / `"Remaining Rest (R{next}–R{total})"` for `TABATA`).
           - Transition countdown (`TimerPhase.TRANSITION`): `"Transition Clock"`.
         - Contextual signed delta sub-label (rendered via `AnimatedVisibility` only when customized from the initial block baseline):
           - Uses `MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")`, color `MaterialTheme.colorScheme.primary`, e.g., `"+30s from 03:00"`, `"+15s from 03:00"`, `"-15s from 03:00"`.
       - **Right Action (Optional 1-Tap Reset):**
         - `AnimatedVisibility(visible = onResetToBaseline != null && isCustomized)`: renders a compact `TextButton` labeled `"Reset"` (`heightIn(min = 48.dp)`, `fontWeight = FontWeight.SemiBold`) aligned right so athletes can revert remaining sets to the block's configured baseline in one tap. For `TABATA`, Work and Rest rows each expose their own independent `Reset` action.
     - **Tier 2 — Full-Width Stepper Controls Row (`Row`, `fillMaxWidth()`, `Arrangement.spacedBy(8.dp)`, `Alignment.CenterVertically`):**
       - **Decrement Pill (`FilledTonalButton`, `Modifier.weight(1f).defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)`):**
         - Label `-${stepSeconds}s` (`tnum`, `MaterialTheme.typography.labelLarge`, `FontWeight.SemiBold`, `maxLines = 1`, `softWrap = false`).
         - Uses native `enabled = canDecrement` state when already at the domain floor (`5s` for work, `0s` for `TABATA` rest and `TRANSITION`) instead of appearing tappable with no effect.
       - **Center Duration Chip (`Surface`, `Modifier.weight(1.2f).defaultMinSize(minWidth = 88.dp, minHeight = 48.dp)`, `RoundedCornerShape(10.dp)`):**
         - Displays `ContinuousTimerUiResolver.formatDurationChip(currentSeconds)` (`tnum`, `MaterialTheme.typography.titleMedium`, `FontWeight.Bold`, `maxLines = 1`, `softWrap = false`) paired with `Icons.Filled.Edit` (`14.dp`, `contentDescription = null` inside the clickable chip).
         - Opens `DurationTapToTypeDialog` for direct second entry.
       - **Increment Pill (`FilledTonalButton`, `Modifier.weight(1f).defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)`):**
         - Label `+${stepSeconds}s` (`tnum`, `MaterialTheme.typography.labelLarge`, `FontWeight.SemiBold`, `maxLines = 1`, `softWrap = false`).
         - Uses native `enabled = canIncrement` state when at the domain ceiling (`86400s` for work, `3600s` for `TABATA` rest and `TRANSITION`).

---

## 3. 4-Theme Semantic Tokens & Non-Color Redundancy

All states MUST resolve exclusively via `MaterialTheme.colorScheme.*` across all 4 `AppThemeMode`s (`DARK`, `LIGHT`, `DARK_HIGH_CONTRAST`, `LIGHT_HIGH_CONTRAST`) — never hardcode hex values in composables:

| Element / State | Container / Border Token | Text / Icon Token | Required Non-Color Pairing |
|---|---|---|---|
| **Unmodified Remaining-Set Duration Chip** | `surfaceVariant` / no extra accent border | `onSurface` / `onSurfaceVariant` | Scope range (`Remaining Sets (R4–R9)`), no delta sub-label |
| **Customized Remaining-Set Duration Chip** | `primaryContainer` / `BorderStroke(1.dp, primary)` | `onPrimaryContainer` / `primary` | Scope range (`R4–R9`) + signed baseline delta (`+30s from 03:00`) + `Reset` button |
| **Disabled Stepper Pill (at `5s` / `0s` / max clamp)** | Native Material 3 `FilledTonalButton` disabled container | Native disabled content color (`>= 38%` token opacity) | Native `enabled = false` semantics (`disabled` announced by TalkBack) |

- **Strict Rule:** Never communicate override persistence by color tint alone. The explicit range (`R4–R9`), signed delta (`+30s from 03:00` / `-15s from 03:00`), and contextual `Reset` control must always accompany the `primaryContainer` tint.

---

## 4. Duration Formatting & Tap-to-Type Dialog Clarity

1. **Consistent `MM:SS` Formatting (`>= 120s`):**
   - Update `ContinuousTimerUiResolver.formatDurationChip(seconds)` so:
     - `0` -> `"0s"`
     - `1..119` -> `"${seconds}s"` (e.g., `"15s"`, `"30s"`, `"60s"`, `"90s"`, `"105s"`)
     - `>= 120` -> `formatClock(seconds)` (`"02:00"`, `"03:00"`, `"03:15"`, `"03:30"`, `"03:45"`, `"04:00"`).
   - **Rationale:** Stepping `E3MOM` (`03:00`) by `+15s` or `+30s` must show `"03:15"` / `"03:30"` rather than jumping unpredictably between `"03:00"` (`MM:SS`) and `"195s"` / `"210s"` (raw seconds) and back to `"04:00"`.
2. **Scope-Clear `DurationTapToTypeDialog`:**
   - Dialog title states the exact target range: `"Remaining Sets (R4–R9)"` (or `"Remaining Set (R9)"`, `"Remaining Work (R4–R9)"`, `"Remaining Rest (R4–R9)"`).
   - Helper text explicitly reassures the athlete that the active set is unaffected:
     - E.g. `"Applies to remaining sets R4–R9 (current set R3 continues unchanged). Minimum 5s."`
   - Numeric input always renders a visible Material `"Seconds"` label (`AppNumericTextField`, `minValue = 5` for work or `0` for `TABATA` rest) plus a live formatted `tnum` preview below the field when `typedSeconds >= 60` (e.g., `"Preview: 210s (03:30)"`).

---

## 5. Accessibility, Jetpack Compose Performance & Pre-Delivery Checklist (`--stack jetpack-compose`)

1. **State & Recomposition:**
   - Keep `LiveAdjustmentUiState` `@Immutable` and `TimerSnapshot` immutable (`val remainingRoundsDurationOverrideSeconds: Int?`, `val remainingRoundsRestOverrideSeconds: Int?`).
   - Derive `LiveAdjustmentUiState` cleanly via `ContinuousTimerUiResolver.resolveLiveAdjustmentUiState(snapshot)` with no mutable state or heavy work inside `@Composable` bodies.
2. **TalkBack Semantics & Boundary Announcements:**
   - Provide explicit `contentDescription` on interactive controls:
     - Decrement: `"Decrease remaining sets by 15 seconds"` (or `"Decrease remaining rest by 5 seconds"`)
     - Duration chip: `"Edit remaining sets R4 to R9 duration, currently 03:30, +30s from 03:00"`
     - Increment: `"Increase remaining sets by 15 seconds"`
     - Reset: `"Reset remaining sets to 03:00"`
   - Emit an atomic `LiveRegionMode.Polite` status confirmation inside `ActiveContinuousTimerCard` strictly when an explicit user live adjustment occurs (e.g., `"Remaining sets R4 to R9 updated to 03:30"`), never on 1Hz countdown ticks and never moving focus.
3. **Pre-Delivery UI Checklist:**
   - [ ] All stepper buttons, clickable duration chip, and `Reset` button meet `>= 48.dp` height/width with `>= 8.dp` horizontal spacing between adjacent controls.
   - [ ] All numbers (`R4–R9`, `-15s`, `03:30`, `+15s`, `+30s from 03:00`, `Total Remaining`) use `fontFeatureSettings = "tnum"`.
   - [ ] Zero horizontal clipping, label wrapping inside `-15s`/`+15s` pills, or button overlap on `360dp` viewports up to `fontScale = 1.3f` (graceful multi-line header reflow up to `2.0f`).
   - [ ] Contrast (`>= 4.5:1` text, `>= 3:1` borders/icons) verified independently across `DARK`, `LIGHT`, `DARK_HIGH_CONTRAST`, and `LIGHT_HIGH_CONTRAST`.
   - [ ] Disabled stepper boundaries (`5s` / `0s` / max clamp) use native `enabled = false` semantics.
