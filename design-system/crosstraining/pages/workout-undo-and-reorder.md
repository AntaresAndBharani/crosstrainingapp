# Page Override: Workout Undo Recovery & Item Reordering (`workout-undo-and-reorder`)

> **IMPORTANT:** Rules in this file **override** [`MASTER.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/MASTER.md) for CrossTraining's workout card reorder headers, `WorkoutOrderAndRecoveryBar`, `ReorderWorkoutItemsSheet`, and `RecentlyRemovedItemsSheet` surfaces.
> For all global color palettes, typography, and architecture standards, refer to `MASTER.md`.

---

## 1. Surface Inventory

- [`OrderAndRecoveryComponents.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/components/OrderAndRecoveryComponents.kt): Shared cross-screen primitives (`SnackbarHostState.showUndoSnackbar` with `currentSnackbarData?.dismiss()` and `SnackbarDuration.Long`, `OrderAndRecoveryChipBar`, generic `ReorderItemsSheet`, generic `RecentlyRemovedSheet`, `DestructiveConfirmationDialog`, and `SelectedMovementOrderSection`).
- [`SimplifiedBlockLogComponents.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/screens/SimplifiedBlockLogComponents.kt): `SessionItemHeaderRow`, set-tile Undo (`RemovedExerciseSetSnapshot` with `skippedFlags` alignment), and `CustomBlockTabBody` movement ordering (`SelectedMovementOrderSection`).
- [`CompactComplexLogComponents.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/screens/CompactComplexLogComponents.kt): `CompactComplexLogCard` passing reorder controls into `SessionItemHeaderRow`.
- [`SessionWorkoutOrderAndUndo.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/screens/SessionWorkoutOrderAndUndo.kt): Workout-specific recovery stack, live timer queue sync, and delegating wrappers to shared primitives.
- [`SessionEditor.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/screens/SessionEditor.kt): Top-Bar `⋮` overflow actions (`Reorder workout`, `Recently removed (N)`), `Copy Session` simplified hydration, legacy block inline `↑`/`↓` (`48.dp`), `DailyCheckInBottomSheet` Undo, and `Long` Undo Snackbar host.
- [`LibraryScreen.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/screens/LibraryScreen.kt): `DailyRoutineComposerSheet` (`OrderAndRecoveryChipBar`, two-row `SpaceBetween` card headers, `ReorderItemsSheet`, `RecentlyRemovedSheet`, target-clear Undo), `QuickCreateBlockSheet` (`SelectedMovementOrderSection`), `CompactExerciseCard` (`48.dp` `⋮` menu + cascade confirmation vs. Undo), ID-preserving Routine/Complex Undo, and Reset Demo Data confirmation.
- [`TimerScreen.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/screens/TimerScreen.kt), [`InSessionTimerSheet.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/components/InSessionTimerSheet.kt) & [`ContinuousTimerComponents.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/components/ContinuousTimerComponents.kt): Pre-start & live timer queue inline `↑`/`↓` (`48.dp`), `ReorderItemsSheet`, and `Long` Undo (with `TimerPhase.TRANSITION` recovery).
- [`HistoryScreen.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/screens/HistoryScreen.kt), [`CyclesScreen.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/screens/CyclesScreen.kt), [`ProgressScreen.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/screens/ProgressScreen.kt) & [`ProfileScreen.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/screens/ProfileScreen.kt): Lossless `Long` Undo on session/check-in/weight deletion; `DestructiveConfirmationDialog` for Cycle deletion & Demo Reset; `CycleEditorDialog` `48.dp` targets & inline goal draft Undo.

---

## 2. Two-Row Reorderable Card Header (`SessionItemHeaderRow`)

- **Single-Item Mode (`showReorderControls == false`)**: Retain the compact 1-row header with title (`Modifier.weight(1f)`) on the left and `Timer` + `Delete` `48.dp` targets separated by `8.dp` on the right.
- **Multi-Item Reorder Mode (`showReorderControls == true`)**: Use a two-row layout so titles never clip or squeeze beside 4 action buttons on `360dp` phones at `fontScale = 1.3f`:
  - **Row 1**: Full card width (`~300dp` on `360dp` devices) for item number + title (`MaterialTheme.typography.titleSmall`, `FontWeight.Bold`, `fontFeatureSettings = "tnum"`, `maxLines = 2`, `TextOverflow.Ellipsis`).
  - **Row 2 (`Arrangement.SpaceBetween`)**:
    - **Left group (`8.dp` gap)**: `ArrowUpward` (`Move <Title> up`, `48.dp`, `enabled = canMoveUp`) and `ArrowDownward` (`Move <Title> down`, `48.dp`, `enabled = canMoveDown`).
    - **Right group (`8.dp` gap)**: `Timer` (`Start timer for <Title>`, `48.dp`) and `Delete` (`Remove ... <Title>`, `48.dp`, `MaterialTheme.colorScheme.error`).
- **Physical Safety Separation**: `SpaceBetween` maintains generous horizontal separation (~`92dp` on `360dp` screens) between reorder arrows and the destructive Delete button.

---

## 3. Compact Workout Order Utility Strip (`WorkoutOrderAndRecoveryBar`)

- Rendered directly above workout cards whenever `canReorder || removedCount > 0`.
- Uses `FlowRow` (`horizontalArrangement = Arrangement.spacedBy(8.dp)`, `verticalArrangement = Arrangement.spacedBy(8.dp)`) with:
  - **`Reorder` `AssistChip`** (`Icons.Filled.SwapVert`, `minHeight = 48.dp`) when `canReorder`.
  - **`Removed (N)` `AssistChip`** (`Icons.Filled.Restore`, `minHeight = 48.dp`, `fontFeatureSettings = "tnum"`) when `removedCount > 0`.

---

## 4. Modal Sheets (`ReorderWorkoutItemsSheet` & `RecentlyRemovedItemsSheet`)

- Both use `ModalBottomSheet(skipPartiallyExpanded = true)` with `Modifier.imePadding()` and `Modifier.widthIn(max = 640.dp)` inside a scrollable container.
- **Vector Icons Only**: `Icons.Filled.SwapVert`, `Icons.Filled.Restore`, `Icons.Filled.DragHandle`, `Icons.Filled.ArrowUpward`, `Icons.Filled.ArrowDownward`, `Icons.Filled.Close`.
- **Drag Handle Isolation**: Attach `pointerInput(item.uiKey) { detectDragGestures(...) }` strictly to the `48.dp x 48.dp` `DragHandle` box so vertical scrolling outside the handle never conflicts with dragging.
- **Dragged Row Emphasis**: Use `Modifier.zIndex(1f).graphicsLayer { translationY = dragOffsetY }` with `1.5.dp` `MaterialTheme.colorScheme.primary` border and `MaterialTheme.colorScheme.surfaceContainerHigh` container color (safe across all 4 `AppThemeMode` palettes without hardcoded hex values).
- **Accessibility**: Provide explicit `contentDescription` on every icon button, `tnum` on numeric ordinals (`#1`, `Removed (N)`), and clear `Restore` / `Apply Order` / `Cancel` labels (`>= 48.dp` hit targets, `>= 8.dp` spacing).
