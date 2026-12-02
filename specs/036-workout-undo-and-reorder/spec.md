# Feature Specification: Workout Undo Recovery, Item Reordering & Live Timer Queue Sync

**Feature Branch**: `feat/036-workout-undo-and-reorder`  
**Created**: 2026-12-02  
**Status**: Complete  
**Input**: User description: "When we are logging a workout, we can remove some exercises or block, if we remove a block or exercise by mistake, I want to have the chance to un-do that and recover the exercise removed by mistake. I could also add new exercises, these exercises go to the end of the workout, I want to be able to sort the new exercise/complex by moving in the order of the workout."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Immediate 1-Tap Undo of Accidental Workout Item Removal (Priority: P1)

While logging a live workout (`Log Session`) or editing/copying a logged session (`Edit Session` / `Copy Session`), an athlete may tap the delete icon on a complex, standalone exercise, or legacy block by mistake after already entering weights, reps, metrics, skipped rounds, or tracked PR overrides. Immediately after removal, the athlete sees a prominent Snackbar with an **Undo** action (`SnackbarDuration.Long`) that restores the removed item cleanly to its exact original position in the workout with all logged data intact.

**Why this priority**: Accidental deletion of mid-workout logged data causes immediate friction and data loss in the gym. Restoring with one tap prevents lost workout records without slowing normal removal with repetitive confirmation dialogs.

**Independent Test**: Remove any complex, standalone exercise, or legacy block that contains entered set weights/reps/metrics/skips/PR overrides, tap **Undo** on the Snackbar, and verify the card returns to its exact original index with zero data loss.

**Acceptance Scenarios**:

1. **Given** a workout session containing multiple complexes and/or exercises with entered set weights, reps, metrics, skipped flags, and tracked PR overrides, **When** the athlete taps the remove button on the item at index `k`, **Then** the card is immediately removed from the visible workout list and a `SnackbarDuration.Long` Snackbar displays `Removed "<Item Title>"` with an **Undo** action.
2. **Given** the Undo Snackbar is displayed for a removed item, **When** the athlete taps **Undo**, **Then** the item is restored to its original `k` position (clamped safely if the list shrunk) with identical `uiKey`, sets, weights, reps, metric values, skipped rounds, tracked PR slots, and custom PR overrides, and scrolls comfortably into view.
3. **Given** an athlete is editing a saved session (`Edit Session`) and removes a block/exercise and immediately taps **Undo**, **When** no other edits exist, **Then** the session dirty state returns cleanly to unmodified (no false unsaved-changes prompt on Back).
4. **Given** a workout contains a residual legacy block (`CompactBlockEditor`) alongside other blocks, **When** the athlete removes that legacy block and taps **Undo**, **Then** the legacy block and all of its sets, RM settings, and flags are restored to their original legacy index.

---

### User Story 2 - Session-Scoped "Recently Removed" Recovery Stack Across Snackbar Timeout & App Restarts (Priority: P1)

If the Undo Snackbar auto-dismisses, is replaced by removing a second item, or the athlete switches tabs / restarts the app during an active workout draft, the athlete can still recover any accidentally removed complex, exercise, or legacy block from a session-scoped **Recently Removed** recovery list (LIFO, up to 10 items) accessible via a compact **`Removed (N)`** chip above the workout cards and via the Top-Bar `⋮` overflow menu (**`Recently removed (N)`**).

**Why this priority**: In a gym setting, athletes often notice a missing exercise minutes later or remove two items consecutively (where a Snackbar-only pattern loses the first item). Persisting the recovery stack inside the active workout draft ensures zero accidental loss across tabs and process restarts.

**Independent Test**: Remove two different items consecutively in `Log Session`, let or force the Snackbar to dismiss, switch tabs or simulate draft serialization round-trip, open **Recently Removed**, and restore both items in any order with all logged sets/PRs preserved.

**Acceptance Scenarios**:

1. **Given** one or more items have been removed during the active session, **When** the athlete views the workout editor, **Then** a **`Removed (N)`** chip appears in the workout order/recovery strip and **`Recently removed (N)`** appears in the Top-Bar `⋮` overflow menu.
2. **Given** the athlete removed Item A and then Item B, **When** they open **Recently Removed**, **Then** Item B appears first (LIFO order) followed by Item A, each displaying its item type (`COMPLEX`, `EXERCISE`, or `BLOCK`), title, original position `#N`, logged set count, and a **Restore** button.
3. **Given** an athlete in `Log Session` removes an item and navigates to another tab or restarts the app before saving or discarding, **When** they return to `Log Session`, **Then** the `recentlyRemovedItems` stack is preserved inside the active workout draft and remains recoverable until the session is saved, discarded, or replaced by a loaded routine.
4. **Given** an athlete restores an item from **Recently Removed** and later taps **Clear all**, **When** the stack becomes empty, **Then** the **Recently Removed** sheet closes cleanly and the `Removed (N)` chip and overflow menu entry disappear.

---

### User Story 3 - Reordering Workout Complexes & Exercises Inline and via Compact Reorder Sheet (Priority: P1)

When logging or editing a workout—especially after tapping **Add Complex** or **Add Exercise**, which appends the new item to the end of the workout—the athlete can immediately move any complex or exercise up or down in the workout order using:
1. **Inline `↑` / `↓` controls** directly on every Complex and Exercise card (`SessionItemHeaderRow`) for fast single-step neighbor swaps, and
2. A **compact `Reorder Workout` sheet** (opened from the **`Reorder`** chip above the cards or Top-Bar `⋮ -> Reorder workout`) displaying compact single-card rows with **dedicated `48.dp` drag handles (`DragHandle`)** plus **`↑` / `↓` buttons** so an item at the bottom can be dragged or moved smoothly to the top without scrolling past tall set tables.

**Why this priority**: Appended exercises and complexes land at the end of the workout; moving an added item from position #6 to #2 must work effortlessly both for 1-step tweaks and multi-slot jumps without layout overflow on `360dp` phones.

**Independent Test**: Load or build a 3-item workout, append a new Exercise at the end (#4), move it to #2 using inline `↑` controls and/or drag-and-drop inside `ReorderWorkoutItemsSheet`, save the session, and verify persisted `SessionBlock.position`, visual numbering `1..4`, Daily Routine template sync detection, and `Edit Session` dirty tracking all reflect the new order.

**Acceptance Scenarios**:

1. **Given** a workout with 2 or more simplified complexes/exercises, **When** rendered in `Log Session` or `Edit Session`, **Then** every card displays inline **`↑`** and **`↓`** buttons (disabled cleanly at boundaries index `0` and `lastIndex`) in a responsive two-row card header that never truncates or overflows on `360dp` phones up to `fontScale = 1.3f`.
2. **Given** a workout with 2 or more simplified items, **When** the athlete taps inline **`↑`** or **`↓`**, **Then** the card swaps with its neighbor, updates all visual item numbers (`1..N`), emits tactile haptic feedback (`CLOCK_TICK`), auto-scrolls the moved card cleanly into view, and updates the persisted active draft order.
3. **Given** a workout with 2 or more simplified items, **When** the athlete opens **Reorder Workout**, **Then** each item renders as a compact row with a `48.dp` drag handle, `↑` / `↓` buttons, position/type eyebrow (`#1 COMPLEX` / `#2 EXERCISE`), title, and set count; dragging the handle reorders rows smoothly with `CLOCK_TICK` haptics on swaps, and tapping **Apply Order** commits the order atomically (while **Cancel** discards changes).
4. **Given** a Daily Routine was loaded into `Log Session` and the athlete reorders two items (without adding/removing items), **When** the order differs from the routine template, **Then** the **`Also update "<Routine>" routine template`** checkbox appears; if reordered back to the original order, it disappears.
5. **Given** the athlete reorders items and saves the workout, **When** viewing History or reopening `Edit Session`, **Then** saved `SessionBlock` positions match the reordered workout order.

---

### User Story 4 - Automatic Live Workout Timer Queue Synchronization (Priority: P2)

When a Workout Timer Queue is actively running (`phase != IDLE && phase != FINISHED`) and linked to the current workout, any removal, undo/recovery, or reordering of workout blocks/exercises automatically synchronizes **upcoming (not-yet-started)** queued stages without ever interrupting or resetting the currently executing stage (`activeConfig`).

**Why this priority**: Athletes frequently add, reorder, or fix an accidental removal while a multi-block timer queue is already ticking. Keeping the upcoming queue aligned prevents timers from running out of order or for deleted blocks while protecting the active set from disruption.

**Independent Test**: Start a Workout Timer Queue linked to workout blocks `[B1, B2, B3]` (or `Warm-up` -> `[B1, B2]`), reorder `B3` ahead of `B2`, remove `B2`, and undo `B2`; verify the active stage continues uninterrupted while `queuedStages` stays in exact sync (`B3`, then `[B2, B3]` after undo, preserving custom stage durations/transitions and pinned manual stages).

**Acceptance Scenarios**:

1. **Given** a workout-linked timer queue is actively running on Stage `B1` with upcoming stages `[B2, B3]` (including any custom user-edited stage mode/duration or manual `sourceBlockKey == null` stage), **When** the athlete reorders `[B1, B3, B2]`, **Then** `B1` continues ticking uninterrupted and workout-linked upcoming stages permute to `[B3, B2]` while keeping their custom configs, transitions, and manual stage slot positions intact.
2. **Given** an active workout-linked timer queue with upcoming stage `B2`, **When** the athlete removes `B2` from the workout, **Then** `B2` is removed from `queuedStages` (and if `B2` was the sole remaining stage during `TRANSITION`, the timer finishes cleanly), while the exact removed `QueuedTimerStage` is captured on the removal record; if `B2` was the currently active stage, the active stage continues running uninterrupted.
3. **Given** `B2` was removed while `Warm-up` or `B1` was running and `B2` was captured, **When** the athlete taps **Undo** or **Restore**, **Then** `B2`'s captured `QueuedTimerStage` is re-inserted into `queuedStages` at the slot matching `B2`'s current position in the workout (even if `B2` had been the sole queued stage after an active `Warm-up`).
4. **Given** a standalone timer (`sourceBlockKey == null` with no workout-linked queued stages) or a timer belonging to a different workout is active, **When** the athlete removes, restores, or reorders workout items, **Then** the unrelated active timer is completely untouched.

---

### Edge Cases

- **Duplicate Saved Complex Prevention on Restore**: If a saved complex (`block.id > 0L`) was removed, re-added from **Add Complex → Saved Blocks**, and then the user taps **Restore** in **Recently Removed** for the older entry, the system prevents creating a duplicate card with the same `block.id > 0L`, removes the stale recovery entry, and displays `"<Title>" is already in this workout`. Standalone exercises (`block.id == 0L`) can appear multiple times and restore without blocking.
- **Double-Restore Idempotency**: Restoring a `removalId` that has already been restored is a safe no-op (`NotFound`).
- **Removing the Last Remaining Item**: Removing the final simplified complex/exercise leaves an empty simplified workout list while preserving the Undo Snackbar and `Recently removed (1)` recovery entry (unlike legacy blocks when `loadedAvailableBlocks` is empty and only 1 legacy block remains, which keeps `canRemoveResidualLegacyBlock` false).
- **Recovery Stack Overflow (> 10 Removals)**: The session-scoped recovery stack retains the 10 most recent removals (LIFO), evicting the oldest entry beyond 10.
- **Clamped Restore Index**: If 3 items `[A, B, C]` exist, `C` (original index 2) is removed, and `B` is also removed leaving `[A]`, restoring `C` inserts safely at clamped index `1` (`originalIndex.coerceIn(0, list.size)`).
- **Mid-Drag List Mutation & Scroll Conflict**: Drag gestures in `ReorderWorkoutItemsSheet` are attached exclusively to the `48.dp` drag handle so vertical sheet scrolling works naturally outside the handle, and live index lookup by `uiKey` prevents stale loop-index swaps.
- **Replacing Workout with a Daily Routine**: Loading a Daily Routine with **Replace current** clears stale `recentlyRemovedItems` from the prior workout, whereas **Append blocks** preserves them.
- **Edit Session Dirty State Accuracy**: Removing + undoing or moving an item up + back down in `Edit Session` returns `isDirty` to `false` (no false Discard prompt) when no other fields changed.
- **Cold Restart with Unresolved Legacy Refs**: When a removed legacy block (`ActiveLegacyBlockSnapshot`) is restored in `Log Session` after cold restart before Room emits exercises/routines, `unresolvedLegacyRefs` re-tracks and resolves it once library emissions arrive.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Removing any simplified complex (`SimplifiedBlockLogCard` / `CompactComplexLogCard`), simplified standalone exercise (`SimplifiedExerciseLogCard`), or removable legacy block (`CompactBlockEditor`) MUST remove the card immediately and display a `SnackbarDuration.Long` Undo Snackbar (`Removed "<Title>"` + `Undo`).
- **FR-002**: Tapping `Undo` on the Snackbar MUST restore the removed item to its `originalIndex` (clamped to `[0, list.size]`), preserving all entered weights, reps, metric values, skipped round flags, tracked PR slots, custom PR weight overrides, routine item metadata, and legacy block properties.
- **FR-003**: Every removed item MUST be pushed to the front (LIFO) of a session-scoped `recentlyRemovedItems` list capped at 10 items.
- **FR-004**: When `recentlyRemovedItems` is non-empty, the editor MUST display both a `Removed (N)` action chip in a compact utility strip above the workout cards and a `Recently removed (N)` item inside the Top-Bar `⋮` overflow menu.
- **FR-005**: Tapping `Removed (N)` or `Recently removed (N)` MUST open `RecentlyRemovedItemsSheet`, displaying each recoverable entry with kind badge, title, original position `#N`, logged sets count, a `Restore` button, and a `Clear all` action.
- **FR-006**: Active `Log Session` drafts MUST persist `recentlyRemovedItems` inside `ActiveWorkoutDraftSnapshot` (`ActiveWorkoutDraftCodec`) without requiring any Room SQLite schema migration or altering `isMeaningfullyActive()`.
- **FR-007**: Saving a workout (`clearAfterSave`), discarding the active workout draft, or replacing the workout via Daily Routine `Replace current` MUST clear `recentlyRemovedItems`.
- **FR-008**: Restoring a saved complex (`block.id > 0L`) whose `block.id` is already present in `loadedAvailableBlocks` MUST be rejected with a `"<Title>" is already in this workout` Snackbar and clear the stale recovery entry; standalone exercises (`block.id == 0L`) MUST restore even if another block uses the same exercise.
- **FR-009**: When `loadedAvailableBlocks.size > 1`, every simplified complex and exercise card MUST display inline `↑` and `↓` move buttons in `SessionItemHeaderRow` (with `canMoveUp = idx > 0` and `canMoveDown = idx < lastIndex`), moving the item 1 position per tap, emitting `CLOCK_TICK` haptic feedback, and auto-scrolling the moved card into view.
- **FR-010**: When `loadedAvailableBlocks.size >= 2`, the editor MUST expose a `Reorder` chip in the workout utility strip AND a `Reorder workout` item in the Top-Bar `⋮` overflow menu, opening `ReorderWorkoutItemsSheet`.
- **FR-011**: `ReorderWorkoutItemsSheet` MUST render compact rows for every item in `loadedAvailableBlocks` featuring a dedicated `48.dp` drag handle (`Icons.Filled.DragHandle`) supporting smooth vertical drag-and-drop swapping (with hysteresis threshold `0.5 * rowHeight`, offset compensation, and `CLOCK_TICK` haptics) PLUS `↑` and `↓` buttons, committing changes atomically on `Apply Order` and discarding on `Cancel`.
- **FR-012**: Reordering workout items MUST update card ordinal labels (`1..N`), `ActiveWorkoutDraftSnapshot` order, persisted `SessionBlock.position` order on Save/Update, Daily Routine structural-diff detection (`hasStructuralDiffFromRoutine`), and `Edit Session` dirty state.
- **FR-013**: Both `Log Session` and `Edit Session` / `Copy Session` MUST support undo/recovery and reordering uniformly (with `RecentlyRemovedItemsSheet` / `ReorderWorkoutItemsSheet` accessible from Top-Bar `⋮` even when `isActiveLogTab == false`).
- **FR-014**: When an active workout-linked timer queue (`phase != IDLE && phase != FINISHED`) is running, reordering workout items MUST permute workout-linked upcoming stages in `queuedStages` to match the new workout order while preserving each stage's customized config/transitions, pinning non-workout/manual stages at their slot indices, and never interrupting the active stage.
- **FR-015**: When an active workout-linked timer queue is running, removing an item whose `uiKey` appears in `queuedStages` MUST capture the matching `QueuedTimerStage` in the removal record and remove it from `queuedStages` via `TimerEngine.setQueuedStages` without interrupting `activeConfig`.
- **FR-016**: When an active workout-linked timer queue is running (including an active pre-workout `Warm-up` stage whose sole queued block was removed and captured), undoing or restoring a removed item MUST re-insert the captured stage (or an extrapolated stage if it belongs after the currently active block) at the position matching the current workout order without duplicating already-active or already-queued stages.
- **FR-017**: Unrelated standalone timers (`sourceBlockKey == null` with no workout-linked stages) and timers belonging to a different workout MUST never be altered by remove, restore, or reorder actions.
- **FR-018**: All new UI controls MUST enforce `>= 48.dp` touch targets, `>= 8.dp` spacing between adjacent controls, `tnum` numerals on counters/indices, Material 3 semantic tokens compatible with all 4 `AppThemeMode` palettes (`DARK`, `LIGHT`, `DARK_HIGH_CONTRAST`, `LIGHT_HIGH_CONTRAST`), vector icons only, TalkBack accessibility descriptions, `imePadding()`, and overflow-free `360dp` layout up to `fontScale = 1.3f`.

### Key Entities

- **`RemovedWorkoutItemEntry`**: Runtime recovery record representing one removed complex, standalone exercise, or legacy block, carrying `removalId`, `originalIndex`, `kind`, `displayTitle`, `loggedSetsCount`, `removedAtEpochMillis`, in-memory/snapshot payloads, and optional `removedTimerStage`.
- **`ActiveRemovedWorkoutItemSnapshot`**: Immutable serializable snapshot persisted inside `ActiveWorkoutDraftSnapshot.recentlyRemovedItems` so recovery survives tab switches and app restarts without Room migrations.
- **`WorkoutItemRestoreOutcome`**: Sealed outcome describing whether restoration inserted a simplified block, inserted a legacy block, was blocked as a duplicate saved complex, or was not found.
- **`DragSwapDecision`**: Pure drag-gesture threshold calculation (`fromIndex`, `toIndex`, `adjustedOffsetPx`) decoupling reorder physics from Compose UI.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of logged set weights, reps, multi-metric values, skipped round flags, tracked PR slots, custom PR overrides, and legacy block sets are preserved across remove + Undo Snackbar and remove + Recently Removed restore (including across `ActiveWorkoutDraftCodec` JSON round-trips).
- **SC-002**: Adding an exercise/complex at the end of an `N`-item workout allows moving it to any target index `1..N` via inline `↑`/`↓` taps OR within a single drag/sheet interaction in `ReorderWorkoutItemsSheet`, persisting the exact target `SessionBlock.position` sequence on save.
- **SC-003**: Active workout-linked timer queues reflect every remove, undo/restore, and reorder operation in `TimerSnapshot.queuedStages` within the same state update while executing zero interruptions to `TimerSnapshot.activeConfig` / active round countdown.
- **SC-004**: Zero layout clipping, button overlap, or horizontal overflow occurs on `360dp`-wide viewports up to `fontScale = 1.3f` across all 4 `AppThemeMode` palettes.
- **SC-005**: 100% of pure state transitions, codec round-trips, drag threshold math, and live timer queue sync paths pass automated JVM unit tests alongside clean `testDebugUnitTest`, `Invoke-ScriptTests.ps1`, and `lintDebug` checks.

## Assumptions

- `ActiveWorkoutDraftSnapshot.schemaVersion` remains `1` (`CURRENT_SCHEMA_VERSION = 1`) because `recentlyRemovedItems` defaults safely to `emptyList()` when reading pre-SPEC-036 drafts.
- Reordering applies at the top-level workout sequence (`loadedAvailableBlocks`) covering both Complexes and Standalone Exercises; intra-complex movement sequence remains defined by the Complex template itself.
- Legacy ad-hoc blocks (`blocks` list in `SessionEditor.kt`) continue supporting `CompactBlockEditor` removal with full Undo & Recently Removed recovery.
