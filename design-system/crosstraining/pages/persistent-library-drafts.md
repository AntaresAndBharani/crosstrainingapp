# Page Override: Persistent Library Drafts (`persistent-library-drafts`)

> **IMPORTANT:** Rules in this file **override** [`MASTER.md`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/design-system/crosstraining/MASTER.md) for CrossTraining's Library draft resume banners, navigation indicators, and Routine/Complex/Exercise editor sheets.
> For all global color palettes, typography, and architecture standards, refer to `MASTER.md`.

---

## 1. Surface Inventory

- [`LibraryDraftBanner.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/components/LibraryDraftBanner.kt): In-tab `LibraryDraftBanner`, confirmation `DiscardLibraryDraftDialog`, and three-way `LibraryDraftConflictDialog`.
- [`LibraryScreen.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/screens/LibraryScreen.kt): Tab bronze dots, card `"Draft"` pills, minimize-to-draft snackbar with `"Resume"`, unified `LibrarySheetHeader` (`⋮ -> Discard draft`, `✕` Close/Minimize), and unified `ModalBottomSheet` editors (`DailyRoutineComposerSheet`, `QuickCreateBlockSheet`, `ExerciseEditorSheet`).
- [`AppNavigation.kt`](file:///c:/Users/rogal/workspaces/ws-gym/crosstrainingapp/app/src/main/java/com/fractanomics/crosstraining/ui/navigation/AppNavigation.kt): Bottom-nav `Library` `BadgedBox` dot, Drawer `LIBRARY` `"Draft"` pill, and `ON_STOP` synchronous library draft flush.

---

## 2. Visual, Layout & Interaction Rules

- **Single-Dock Invariant Preserved:** Never stack a second docked bar above `PrimaryNavigationBar`. `LiveSessionDock` remains exclusively for Active Workout + Timer; Library draft visibility lives inside `LibraryScreen` (banners, tab dots, card pills) plus bottom-nav/drawer badges.
- **Banner Surface & Border:** `MaterialTheme.colorScheme.surfaceContainerHigh` with `RoundedCornerShape(12.dp)` and a `1.dp` border (`MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)`), matching `LiveSessionDock`.
- **Vector Icons Only:** Use `Icons.AutoMirrored.Filled.ListAlt` (Routine), `Icons.Filled.ViewAgenda` (Complex), `Icons.Filled.FitnessCenter` (Exercise), `Icons.AutoMirrored.Filled.KeyboardArrowRight` (Resume), `Icons.Filled.DeleteOutline` (Discard), `Icons.Filled.MoreVert`, and `Icons.Filled.Close`. Zero structural emojis.
- **Touch Targets, Typography & Reflow (`360dp` / `fontScale >= 1.3f`):**
  - All interactive controls (`Resume`, `Discard`, `⋮`, `✕`, Save/Create primary CTA, dialog buttons) enforce `>= 48.dp` touch bounds with `>= 8.dp` spacing.
  - Item/exercise counters in banner subtitles use `fontFeatureSettings = "tnum"`.
  - At `fontScale < 1.3f`, `LibraryDraftBanner` places the merged Resume row beside a `48.dp` Discard `IconButton`. At `fontScale >= 1.3f`, it stacks into Row 1 (icon + badge + title + subtitle) and Row 2 (`Resume ▸` + `Discard` buttons) so zero labels clip on `360dp` phones.
- **Unified Sheet Contract (`Routine`, `Complex`, `Exercise`):**
  - All three editors open in `ModalBottomSheet(skipPartiallyExpanded = true)` with a pinned `LibrarySheetHeader`, scrollable middle fields with `imePadding()` + `navigationBarsPadding()`, and a pinned full-width `Save`/`Create` primary button (`>= 48.dp`).
  - Swiping down, tapping the scrim, pressing Back (on main view), or tapping `✕` minimizes the sheet without data loss: clean forms close silently; dirty forms persist immediately (in memory + local storage) and present a `"<Kind> draft saved"` Snackbar with a 1-tap `"Resume"` action.
  - Intentional abandonment lives behind `⋮ -> Discard draft` (visible only when dirty) or the banner Discard button, both guarded by `DiscardLibraryDraftDialog`.
