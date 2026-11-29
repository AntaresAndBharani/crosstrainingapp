# Page Override: Pre-Workout Warm-up Timer Stage (`workout-warmup-timer`)

> **IMPORTANT:** Rules in this file extend [`pages/routine-timer-queue.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/pages/routine-timer-queue.md) and **override** [`MASTER.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/MASTER.md) for the pre-workout Warm-up timer surfaces inside `InSessionTimerSheet`, `InSessionTimerBar`, and `Log Session`.
> For global Material 3 palettes, typography, and multi-stage queue rules, refer to [`MASTER.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/MASTER.md) and [`pages/routine-timer-queue.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/pages/routine-timer-queue.md).

---

## 1. Surface Inventory & Scope

This override applies **strictly to active `Log Session` workouts** (`!isEditMode && sessionBlocks.isNotEmpty()`). Standalone `TimerScreen` (drawer/empty session) and historical session edit mode (`isEditMode == true`) do not inject or pre-select Warm-up.

Primary surfaces covered by this override:
- [`InSessionTimerSheet.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/components/InSessionTimerSheet.kt) — Leading `Warm-up` anchor pill in `Start Queue From:`, inline 6-mode Warm-up configurator, `Transition to Block 1` quick chips, and compact `Warm-up Defaults` footer card.
- [`ContinuousTimerComponents.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/components/ContinuousTimerComponents.kt) — Warm-up quick presets (`5 / 10 / 15 / 20 min Cap`) when `TIME_CAP` is active on Warm-up, plus Burnished Ochre `"WARM-UP"` active phase styling in `ActiveContinuousTimerCard`.
- [`InSessionTimerBar.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/components/InSessionTimerBar.kt) — Non-focus-stealing docked bar rendering `"Warm-up"` phase badge and `Cap MM:SS • 1/N` subtitle.
- [`SimplifiedBlockLogComponents.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/screens/SimplifiedBlockLogComponents.kt) & [`SessionEditor.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/screens/SessionEditor.kt) — Ensuring no workout block card claims `"Timer Active"` while Warm-up executes, and highlighting Block 1 with `"Up Next"` during the post-warmup `TRANSITION`.

---

## 2. Anchor Strip Extension (`Start Queue From:`)

Per verified `ui-ux-pro-max` guidance (`--domain ux`: compact badge/chip label overflow, `--domain web`: touch targets `>= 48dp` with `>= 8dp` spacing):

1. **Label & Ordering:**
   - Rename the strip heading from `"Start Queue From Block:"` to `"Start Queue From:"` so it covers both the session-wide `Warm-up` stage and numbered workout blocks cleanly.
   - Always render **`Warm-up`** as the **leading pill** in the `LazyRow` (`horizontalArrangement = Arrangement.spacedBy(8.dp)`) strictly during active `Log Session` workouts (`!isEditMode && sessionBlocks.isNotEmpty()`), immediately preceding `1. <Block 1>`, `2. <Block 2>`, …, `N. <Block N>`.
   - Keep workout block numbering strictly **1-based** (`1. Front Squat`, `2. Romanian Deadlift`, …) — Warm-up is a pre-workout prefix, never `"1. Warm-up"` shifting exercise numbers.
2. **Leading Pill Anatomy & Touch Ergonomics:**
   - Render `FilterChip` with `heightIn(min = 48.dp)` and Material vector icon `Icons.Filled.LocalFireDepartment` (`18.dp`, `contentDescription = null` because paired with visible text `"Warm-up"`).
   - Keep pill text single-line (`maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis`) so chips never wrap into awkward multi-line pills.
   - Expose clear selection semantics (`selected = true/false`) and `contentDescription` on long truncated block titles.
3. **One-Tap Skip:**
   - Tapping `1. <Block 1>` (or any block `#k`) immediately re-anchors the queue to Block `#k`, skipping Warm-up with zero modal confirmations.

---

## 3. Burnished Ochre Warm-up Semantic Identity (`Color.kt`)

All Warm-up semantic styling MUST reuse CrossTraining's existing Burnished Ochre tokens in [`Color.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/theme/Color.kt) resolved via `isAppDarkTheme()` across all 4 `AppThemeMode`s (`DARK`, `LIGHT`, `DARK_HIGH_CONTRAST`, `LIGHT_HIGH_CONTRAST`) — never hardcode hex values inside composables.

| Surface / Element | Dark & Dark HC Tokens | Light & Light HC Tokens | Non-Color Redundancy Pairing |
|---|---|---|---|
| **Pre-Start Header Badge (`PRE-WORKOUT`)** | `OchreContainerDark` (`#332712`) / `OchreOnContainerDark` (`#F6DFB0`) + `OchreWarningDark` (`#E2B866`) border | `OchreContainerLight` (`#F7ECD6`) / `OchreOnContainerLight` (`#422B04`) + `OchreWarningLight` (`#8A5D0A`) border | Explicit `"PRE-WORKOUT"` text label |
| **Selected `Warm-up` Anchor Pill** | `OchreContainerDark` / `OchreOnContainerDark` + `OchreWarningDark` selected border | `OchreContainerLight` / `OchreOnContainerLight` + `OchreWarningLight` selected border | `Icons.Filled.LocalFireDepartment` + `"Warm-up"` text + selected check/border |
| **Active Execution Phase Badge (`WARM-UP`)** | `OchreContainerDark` / `OchreOnContainerDark` | `OchreContainerLight` / `OchreOnContainerLight` | Uppercase `"WARM-UP"` badge replacing `"WORK"` + `"Warm-up • Stage 1 of N"` |
| **Hero Progress Gauge Stroke & `Next Stage` CTA** | `OchreWarningDark` (`#E2B866`) | `OchreWarningLight` (`#8A5D0A`) | Tabular count-up clock + `"Cap 15:00 • Rem MM:SS"` sub-line |
| **Docked `InSessionTimerBar` Badge** | `OchreContainerDark` / `OchreOnContainerDark` | `OchreContainerLight` / `OchreOnContainerLight` | `"Warm-up"` badge + `"Cap 15:00 • 1/N"` subtitle |

- **Strict Contrast Rule:** Pair every Burnished Ochre surface with explicit `"WARM-UP"` / `"PRE-WORKOUT"` text and Material vector icons (`>= 4.5:1` text contrast, `>= 3:1` icon/border contrast across Standard and High-Contrast themes).

---

## 4. Warm-up Configurator, Transition Chips & Defaults Footer

### 4.1 Pre-Start Setup Layout (`InSessionTimerSheet` when Warm-up is anchored)
1. **Header Row:**
   - Title `"Warm-up"` paired with a compact Burnished Ochre `"PRE-WORKOUT"` `Surface` pill and a `48.dp x 48.dp` `IconButton` (`Icons.Filled.Close`, `contentDescription = "Close Sheet"`).
2. **6-Mode Setup Form (`TimerModeSetupForm`):**
   - Retains all 6 `TimerMode` chips (`EMOM / ExMOM`, `AMRAP`, `Death By`, `Time Cap / For Time`, `Tabata / Intervals`, `Rest Timer`), defaulting to **`Time Cap / For Time`** (`15 min`, `1 round`).
   - **Warm-up Quick Presets (`TIME_CAP`):** When `Warm-up` is anchored and `mode == TimerMode.TIME_CAP`, display Warm-up-tailored presets **`5 min Cap`**, **`10 min Cap`**, **`15 min Cap`**, **`20 min Cap`** (instead of generic `10 / 15 / 25 min Cap`).
   - Numeric inputs (`Duration (min)`, `Total Rounds`, etc.) always keep visible Material labels above/within the field — never placeholder-only inputs.
3. **`Transition to Block 1:` Quick Selector:**
   - Placed directly below numeric fields (and above `3-2-1 Prep Countdown:`), using `ContinuousTimerUiResolver.QUICK_TRANSITION_SECONDS` (`0s (Direct)`, `30s`, `60s`, `90s`, `2m`, default **`60s`**).
   - Bidirectionally synced with Block 1's `QueuedTimerStage.transitionSeconds` in `Upcoming Queue` (`Edit` modal changes on Block 1's transition immediately reflect here, and tapping a chip here updates Block 1's transition badge immediately).
4. **Compact `Warm-up Defaults` Card (Progressive Disclosure):**
   - Rendered as a quiet tonal `OutlinedCard` (`surfaceContainer`, `outlineVariant` stroke) below Audio/Vibration toggles to avoid cluttering primary setup controls:
     - Top row: **`Pre-select Warm-up by default`** label + supporting 1-line summary (e.g., `"Default: Time Cap 15:00 • 01:00 transition"`) paired with a Material 3 `Switch` (`minimumInteractiveComponentSize()` >= `48.dp`, `ON` by default). Applies strictly to future `Log Session` workouts (`!isEditMode`): when `ON`, Top-Bar Timer opens on `Warm-up`; when `OFF`, Top-Bar Timer opens on `1. <Block 1>` while keeping the `Warm-up` chip available in `Start Queue From:`.
     - Bottom contextual action row (shown smoothly via `AnimatedVisibility` only when applicable):
       - **`Save as Default`** `FilledTonalButton` (`heightIn(min = 48.dp)`) — visible whenever the draft Warm-up mode/duration/rounds/transition differs from saved `WorkoutWarmupDefaults`. Persists Warm-up mode, duration/interval/work/rest, rounds, `Transition to Block 1`, and `Pre-select Warm-up by default` (leaving `3-2-1 Prep`, `Audio Beeps`, and `Vibration` shared with general timer settings). Shows concise confirmation feedback (`"Defaults saved"`) upon save.
       - **`Reset (15m Cap)`** `TextButton` (`heightIn(min = 48.dp)`) — visible whenever saved `WorkoutWarmupDefaults` differs from factory defaults (`TIME_CAP 15m × 1, 60s transition, enabledByDefault = true`).
5. **Extrapolated Queue Timeline & Primary CTA:**
   - `Upcoming Queue (N blocks)` displays **every workout block `1..N`** as `E3MOM 03:00 × {sets}` preceded by Ochre `01:00 Transition` chips (with Block 1 preceded by `transitionAfterSeconds`), with `Total Est. H:MM:SS` in `tnum`.
   - Sticky `52.dp` pill CTA: **`START QUEUE (N Stages • H:MM:SS)`** (e.g., `START QUEUE (5 Stages • 1:07:00)` for Warm-up + 4 blocks).

---

## 5. Active Execution & In-Session Context Sync

1. **Active Card (`ActiveContinuousTimerCard`):**
   - When `snapshot.activeConfig.isWarmupStage && snapshot.phase == TimerPhase.WORK`:
     - Phase badge renders `"WARM-UP"` using Burnished Ochre container/on-container tokens.
     - Header renders `"Warm-up • Stage 1 of N"` (`tnum`).
     - Hero `216.dp` circular gauge renders Burnished Ochre stroke; `TIME_CAP` counts UP (`00:00` → `15:00`) with `tnum` sub-line `"Cap 15:00 • Rem MM:SS"`.
     - Right transport pill reads **`Next Stage`** (`>= 48.dp` height, single-line `maxLines = 1`), allowing instant early finish into the `01:00` transition toward Block 1.
2. **Docked `InSessionTimerBar`:**
   - Preserves `Modifier.focusProperties { canFocus = false }` and shared `MutableInteractionSource` on all buttons (`Play/Pause`, `Skip/Next Stage`, `Expand`) so soft keyboard focus in `Log Session` is never stolen.
   - Displays `"Warm-up"` phase badge + `"Warm-up"` title + `"Cap 15:00 • 1/N"` (`tnum`) during Warm-up `WORK`.
3. **`Log Session` Card Highlight Parity:**
   - While Warm-up executes (`sourceBlockKey == "__workout_warmup__"`), **zero** workout cards in `Log Session` display `"Timer Active"`.
   - Once Warm-up finishes and enters `TRANSITION`, Block 1 (`1. Front Squat`) displays the Burnished Ochre `"Up Next"` card highlight.

---

## 6. Accessibility, Dynamic Type & Pre-Delivery Checklist

- [ ] **Touch Targets & Spacing:** All anchor chips (`Warm-up`, blocks), mode chips, transition chips, `Switch`, `Save as Default`, `Reset (15m Cap)`, Edit/Remove buttons, and transport pills are `>= 48.dp` with `>= 8.dp` spacing.
- [ ] **Tabular Numerals & Vector Icons:** Every duration, clock, countdown, and stage counter uses `fontFeatureSettings = "tnum"`. Icons use Material vectors only (zero structural emojis).
- [ ] **Non-Color Redundancy:** Warm-up states always pair Burnished Ochre with `"WARM-UP"` / `"PRE-WORKOUT"` labels and `Icons.Filled.LocalFireDepartment`.
- [ ] **360dp & Dynamic Type (`1.3x` – `2.0x`):** Tested at `360dp` width and `fontScale = 1.3f` with clean 2-line header/control reflow and zero clipped text or overlapped buttons across all 4 `AppThemeMode` palettes.
- [ ] **TalkBack & Live Region:** Merged row semantics on timeline cards and boundary-only `LiveRegionMode.Polite` announcements (`"Warm-up, stage 1 of 5. Work, Round 1 of 1, Time Cap / For Time."`) — zero per-second tick announcements.
