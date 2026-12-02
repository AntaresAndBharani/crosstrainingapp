# Data Model: Workout Undo Recovery, Item Reordering & Live Timer Queue Sync

**Feature**: `036-workout-undo-and-reorder` | **Date**: 2026-12-02

## 1. Persistent Draft Entities (`ui/draft/ActiveWorkoutDraft.kt`)

### `ActiveRemovedWorkoutItemSnapshot` *(NEW, `@Immutable`)*
Serializable recovery record persisted inside `ActiveWorkoutDraftSnapshot.recentlyRemovedItems`:

| Field | Type | Default | Description |
|---|---|---|---|
| `removalId` | `String` | *(required)* | Unique UUID for idempotent restore lookup |
| `originalIndex` | `Int` | *(required)* | Zero-based position in source list at removal time |
| `kind` | `String` | *(required)* | `"SIMPLIFIED_COMPLEX"`, `"SIMPLIFIED_EXERCISE"`, or `"LEGACY_BLOCK"` |
| `displayTitle` | `String` | *(required)* | User-facing card label at removal time |
| `loggedSetsCount` | `Int` | `0` | Number of sets with non-blank data for recovery metadata |
| `removedAtEpochMillis` | `Long` | `0L` | Removal timestamp |
| `loadedBlock` | `ActiveLoadedBlockSnapshot?` | `null` | Full snapshot for simplified complex or standalone exercise |
| `legacyBlock` | `ActiveLegacyBlockSnapshot?` | `null` | Full snapshot for residual/ad-hoc legacy block |

### `ActiveWorkoutDraftSnapshot` *(EXTENDED, `@Immutable`, `CURRENT_SCHEMA_VERSION = 1`)*
- Appends `val recentlyRemovedItems: List<ActiveRemovedWorkoutItemSnapshot> = emptyList()` as the final constructor field.
- `ActiveWorkoutDraftCodec` encodes and decodes `recentlyRemovedItems` losslessly and defaults missing `recentlyRemovedItems` in older JSON drafts to `emptyList()`.

## 2. Session Editor Undo & Reorder State (`ui/screens/SessionWorkoutOrderAndUndo.kt`)

### `RemovedWorkoutItemKind` *(NEW, `internal enum class`)*
- `SIMPLIFIED_COMPLEX`
- `SIMPLIFIED_EXERCISE`
- `LEGACY_BLOCK`

### `RemovedWorkoutItemEntry` *(NEW, `internal data class`)*
Runtime session-scoped recovery record combining in-memory state (for lossless instant restore including edit-mode `persistedSessionPrKeys` / `editingSessionId`) and serializable snapshot data:

| Field | Type | Description |
|---|---|---|
| `removalId` | `String` | Unique identifier matching `ActiveRemovedWorkoutItemSnapshot.removalId` |
| `originalIndex` | `Int` | Source list index when removed |
| `kind` | `RemovedWorkoutItemKind` | Item category |
| `displayTitle` | `String` | Card title shown in Snackbar and `RecentlyRemovedItemsSheet` |
| `loggedSetsCount` | `Int` | Count of logged sets (`>= 0`) |
| `removedAtEpochMillis` | `Long` | Epoch timestamp |
| `loadedBlockState` | `LoadedAvailableBlockState?` | Live in-memory simplified block state (null after cold restart) |
| `loadedBlockSnapshot` | `ActiveLoadedBlockSnapshot?` | Serializable snapshot fallback |
| `legacyBlockState` | `BlockState?` | Live in-memory legacy block state (null after cold restart) |
| `legacyBlockSnapshot` | `ActiveLegacyBlockSnapshot?` | Serializable legacy snapshot fallback |
| `removedTimerStage` | `QueuedTimerStage?` | Captured upcoming timer stage removed during active workout timer sync |

### `WorkoutItemRestoreOutcome` *(NEW, `internal sealed class`)*
- `RestoredSimplified(val restoredIndex: Int, val blockState: LoadedAvailableBlockState, val removedTimerStage: QueuedTimerStage?)`
- `RestoredLegacy(val restoredIndex: Int, val blockState: BlockState, val snapshotForRefResolution: ActiveLegacyBlockSnapshot?, val removedTimerStage: QueuedTimerStage?)`
- `DuplicateSavedComplex(val displayTitle: String)`
- `NotFound`

### `DragSwapDecision` *(NEW, `internal data class`)*
- `val fromIndex: Int`
- `val toIndex: Int`
- `val adjustedOffsetPx: Float`

## 3. Room / Firestore Persistence Impact
- **Zero database migrations**: Room database (`AppDatabase.kt`, v10) and Firestore document schemas remain unchanged.
- Saved `SessionBlock.position` values reflect the final `loadedAvailableBlocks` + `blocks` sequence upon Save/Update automatically via `SessionEditorBody`'s existing submission pipeline.
