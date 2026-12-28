# Architecture & Infrastructure — `crosstrainingapp`

> Canonical system, runtime, cloud, and delivery infrastructure map for `AntaresAndBharani/crosstrainingapp`. Maintained under Global Rule 4 (`AntaresAndBharani/gh-development-dashboard`).

## Overview

`crosstrainingapp` (`com.fractanomics.crosstraining`) is an offline-first CrossFit-style strength, conditioning, and body-weight tracking ecosystem comprising:
1. **Android Application (`app/`):** Kotlin `2.0.21`, Jetpack Compose (Material 3), Navigation Compose, Room SQLite (`v17`, KSP), `minSdk 26` / `compileSdk`/`targetSdk 35`, with `BuildConfig.APP_ENV` isolation (`"production"` on `release`, `"snapshot"` on `debug`/`snapshot`).
2. **Remote MCP Server (`mcp-server/`):** Node 22 / TypeScript Express server on Google Cloud Run (`crosstraining-mcp`, `europe-west1`) exposing **48 MCP tools** (`42` primary + `6` legacy aliases) over Streamable HTTP (`/mcp`), legacy SSE (`/sse`, `/messages`), and local `--stdio`, protected by OAuth 2.1 + stateless RFC 7591 Dynamic Client Registration (DCR) and PKCE `S256`.
3. **Google Sheets Bridge & Billing Guardrails (`mcp-server/scripts/`, `mcp-server/billing-killswitch/`):** Read-only `GET /export/sheets` snapshot paired with Google Apps Script (`google-sheets-sync.gs`) and an automated Cloud Billing Budget → Pub/Sub → Cloud Run kill-switch in GCP project `virgymia-c2cc7`.

---

## View 1 — Runtime & Cloud Infrastructure

```mermaid
flowchart LR
    subgraph AndroidApp["Android App (com.fractanomics.crosstraining / MVVM + UDF)"]
        Screens["Compose Screens (Log, History, Progress, Cycles, Library + Isometrics + Foot Strength, Profile, Timer)"]
        VM["AppViewModel + TimerEngine"]
        Repo["Repository + DataModeManager"]
        TextParse["On-Device Parsing (WorkoutDocumentParser, WorkoutEntityResolver, ExerciseEntityGrounder)"]
        VoiceSub["Voice Subsystem (VoiceWorkoutIngestionSheet, VoiceInputController, AiCoreManager - UI unmounted)"]
        SyncMgr["UserCloudSyncManager & FirebaseSyncManager"]
        BackupMod["BackupCsv (#crosstraining-backup-v6)"]
    end

    subgraph OnDevice["On-Device Storage & Android Platform"]
        Room["Room SQLite (crosstraining.db & crosstraining-demo.db, v17, 13 tables)"]
        Prefs["SharedPreferences (crosstraining-prefs: auth, settings, JSON drafts)"]
        CredMgr["AndroidX Credential Manager (GetGoogleIdOption)"]
        PlatformSvc["Android Platform (TimerService, PowerManager WakeLock, ToneGenerator, Vibrator, SAF, Clipboard, SpeechRecognizer)"]
    end

    subgraph GCP["Firebase & Google Cloud (virgymia-c2cc7)"]
        FBAuth["Firebase Auth (Google, Email/Password, Anonymous)"]
        Firestore["Cloud Firestore (environments/production|snapshot/users/uid + shared_workouts)"]
        FBAnalytics["Firebase Analytics (auto-init SDK only)"]
        CloudRunMCP["Cloud Run: crosstraining-mcp (OAuth 2.1 + DCR, 48 tools, GET /export/sheets)"]
        SecretMgr["GCP Secret Manager (mcp-jwt-secret, sheets-export-token)"]
        KillSwitch["Billing Budget -> Pub/Sub -> Cloud Run billing-killswitch"]
        BillingAPI["GCP Cloud Billing API"]
    end

    subgraph Consumers["External AI & Analytics Clients"]
        AIClients["Remote MCP Clients (Gemini, Claude Web/CLI, ChatGPT) & Antigravity (--stdio)"]
        GSheets["Google Sheets (Apps Script google-sheets-sync.gs)"]
    end

    Screens -->|"StateFlow intents"| VM
    VM --> Repo
    VM --> SyncMgr
    VM --> TextParse
    VM --> BackupMod
    Repo -->|"atomic DAO access"| Room
    VM -->|"theme, unit, role, timer defaults, drafts"| Prefs
    Screens -->|"Google Sign-In sheet"| CredMgr
    CredMgr -->|"ID token -> signInWithCredential"| SyncMgr
    SyncMgr -->|"auth & syncMutex"| FBAuth
    SyncMgr -->|"LWW & tombstone sync"| Firestore
    Screens -->|"foreground timer, audio, haptics, SAF, clipboard"| PlatformSvc
    BackupMod -->|"ContentResolver CSV"| PlatformSvc
    VoiceSub -.->|"implemented / unmounted in UI; UnavailableGeminiNanoClient fallback"| PlatformSvc
    AIClients -->|"OAuth 2.1 + Bearer JWT (/mcp or stdio)"| CloudRunMCP
    CloudRunMCP -->|"Web SDK (GET /authorize) & verifyIdToken (POST /authorize)"| FBAuth
    CloudRunMCP -->|"transactional read/write with timestamps"| Firestore
    CloudRunMCP -->|"reads signing secrets"| SecretMgr
    GSheets -->|"Bearer SHEETS_EXPORT_TOKEN (GET /export/sheets)"| CloudRunMCP
    KillSwitch -->|"unlinks project billing at 100% cap"| BillingAPI
    AndroidApp -.->|"SDK auto-init lifecycle events only"| FBAnalytics
```

### System & Infrastructure Inventory

| System | Hosting / Provider | Auth / Secret Names | Guardrails / Notes | Purpose |
| :--- | :--- | :--- | :--- | :--- |
| **Room SQLite (`crosstraining.db`, `crosstraining-demo.db`)** | On-device Android SQLite (Room `2.6.1`, KSP) | None (local app sandbox) | Schema `v17`, `exportSchema = true` (`5.json`–`17.json`); explicit migrations `1->17` registered on both `build()` and `demo()` (`MIGRATION_12_13` idempotently seeds 34 isometric exercises; `MIGRATION_13_14` adds `cycle_schedule_entries` with UUID PK & soft-delete tombstones; `MIGRATION_14_15` adds `exercises.usesBodyWeight` + `block_sets.{bodyWeightKgSnapshot,bandMode,bandLabel}`, seeds `Dips`/`Chin-ups`/`Muscle-ups`, and flags built-in calisthenics without mutating historical `block_sets`; `MIGRATION_15_16` has no table changes and idempotently seeds the initial 20 `FOOT_REHAB` exercises plus 2 starter Daily Routines; `MIGRATION_16_17` has no table changes and idempotently expands the Foot Strength catalog to 36 `FOOT_REHAB` exercises — 12 Rehab, 12 Strength, 12 Mobility — plus a 3rd Mobility starter Daily Routine via `FootRehabStarterRoutines.seedForMigration`, scoped to the v17 delta (`FootRehabCatalog.v17AddedSlugs` / `v17AddedStarterNames`) so original exercises/starters a user hard-deleted on v16 are not resurrected); `crosstraining.db` included in Android Auto Backup (`allowBackup="true"`) | Offline-first source of truth for 13 tables (`cycles`, `exercises`, `routines`, `routine_blocks`, `sessions`, `session_blocks`, `block_sets`, `rep_maxes`, `cycle_goals`, `weight_entries`, `daily_logs`, `isometric_logs`, `cycle_schedule_entries`) |
| **`SharedPreferences("crosstraining-prefs")`** | On-device Android XML preferences | None (local app sandbox) | No Jetpack DataStore used; Real vs. Demo workout/library JSON drafts stored under isolated keys (`active_workout_draft_real` / `_demo`, `library_drafts_real` / `_demo`); demo toggle resets to Real on launch | Persists theme, weight unit, user role, warm-up & timer transition defaults, global Weekly Body Weight horizon weights (`weeklyBodyWeightWeights`, default `3:4:2:1`), one-time wave default migration flags (`wave_default_v2_migrated_{real,demo,cloud}`), "Remember Me" auth flags, and crash-safe workout/library drafts |
| **AndroidX Credential Manager** | On-device Google Play Services / OS (`androidx.credentials:1.3.0`, `googleid:1.1.1`) | `R.string.default_web_client_id` (public OAuth client ID) | Uses `GetGoogleIdOption` + `GoogleIdTokenCredential`; `play-services-auth` is in Gradle deps while legacy `GoogleSignInClient` is unused | Interactive Google account selection producing ID tokens for Firebase Auth |
| **Firebase Authentication** | Firebase (`virgymia-c2cc7`) | Android `google-services.json`; Cloud Run `FIREBASE_WEB_API_KEY` (public Web SDK key on `/authorize`) | Supports Google ID token link/sign-in, Email/Password, Password Reset, and Anonymous fallback (`5s` timeout); Cloud Run uses `firebase-admin/auth` public-key verification (no `roles/firebaseauth.admin`) | Identifies athletes/coaches (`uid`), isolates user cloud documents, and authenticates `/authorize` logins |
| **Cloud Firestore** | Google Cloud / Firebase (`virgymia-c2cc7`) | Firebase Auth ID token (Android) / GCP compute SA `roles/datastore.user` (Cloud Run) | Strict `environments/{production|snapshot}` isolation (`BuildConfig.APP_ENV` / MCP `env`); `syncMutex` + `20s` timeout + empty-overwrite guard (a `routines` list holding only unmodified bundled Foot Strength starters counts as empty) + 90-day tombstone purge (`weight_entries`, `daily_logs`, `isometric_logs`, `training_schedules`); `cycles` itself is local-only (schedule rows attach denormalized `cycleName`/`routineName`); Cloud Run serializes writes via mutex + `db.runTransaction` (10,000-item doc cap) | Cross-device cloud backup & bidirectional MCP sync (`users/{uid}/data/{exercises,routines,sessions,cycle_goals,rep_maxes,weight_entries,daily_logs,isometric_logs,training_schedules}`) plus community `shared_workouts/{code}` |
| **Firebase Analytics** | Firebase (`virgymia-c2cc7`) | `google-services.json` | `firebase-analytics-ktx` dependency auto-initializes SDK lifecycle events only; **zero** Kotlin files call `FirebaseAnalytics.logEvent` | Passive default app lifecycle/session metrics |
| **Android Platform Services (`TimerService`, Alerts, SAF, Clipboard, `SpeechRecognizer`)** | Android OS (`minSdk 26`, `targetSdk 35`) | Permissions: `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`, `POST_NOTIFICATIONS` (API 33+), `VIBRATE`, `RECORD_AUDIO` | Foreground `mediaPlayback` service + `MediaSessionCompat`; bounded non-reference-counted `PARTIAL_WAKE_LOCK` (`TimerWakeLockController`, 30m renewable lease held strictly while `snapshot.isRunning == true`, released on pause/stop/reset/finish/`onDestroy`); `TimerEngine` `SystemClock.elapsedRealtime()` monotonic anchoring + single-loop generation guard; `ToneGenerator` + `Vibrator`/`VibratorManager` default OFF with live toggles; SAF CSV export (`#crosstraining-backup-v6`, 11/13 tables — excludes `cycle_goals` & `daily_logs`, includes `isometric_logs` & optional `#cycleScheduleEntries`); no `WorkManager` or `TextToSpeech` | Background workout countdown + media notification controls, optional audio/haptic cues, CSV backup/restore, clipboard workout paste, and speech recognition |
| **On-Device Text & Voice Parsing Subsystem** | On-device pure Kotlin (`data/ai/`, `data/voice/`, `util/`) | None | **Zero** Gemini Nano / AICore / ML Kit dependencies in Gradle; `AiCoreManager` defaults to `UnavailableGeminiNanoClient` (`isAvailable() = false`) and `VoiceWorkoutIngestionSheet`/`VoiceInputController` are unmounted from UI screens | Active clipboard parsing via `WorkoutDocumentParser` + `WorkoutEntityResolver` + `ExerciseEntityGrounder` (`WorkoutJourneyAssistantSheet`) and in-session freeform/structured parsing via `WorkoutParser` (`QuickAddWorkoutDialog`); voice UI awaits screen wiring |
| **Cloud Run Remote MCP Server (`crosstraining-mcp`)** | GCP Cloud Run (`europe-west1`, `virgymia-c2cc7`, Node 22 Alpine) | Secret Manager: `mcp-jwt-secret` (`MCP_JWT_SECRET`), `sheets-export-token` (`SHEETS_EXPORT_TOKEN`); Env: `FIREBASE_PROJECT_ID`, `FIREBASE_WEB_API_KEY`, `MCP_ISSUER_URL`, `MCP_DEFAULT_UID`, `MCP_DEFAULT_ENV`, `MCP_DEV_BEARER_TOKEN`, `MCP_RATE_LIMIT_PER_MIN`, `SHEETS_EXPORT_*` | Hard cost caps: `min-instances=0`, `max-instances=1`, `cpu=1`, `256Mi`, `timeout=30s`, `concurrency=20`; rate limits: `max(3x user limit, 300)/min/IP` (`ipLimiter`, `540` at the default user limit), `180/min/user` (`userLimiter`, `MCP_RATE_LIMIT_PER_MIN`); OAuth 2.1 + stateless HMAC DCR (`ct_client_*`) + mandatory PKCE `S256` | Exposes 48 MCP tools over Streamable HTTP (`/mcp`), SSE (`/sse`, `/messages`), and local `--stdio` for Gemini, Claude, ChatGPT, and Antigravity |
| **Google Sheets Analytics Bridge** | Cloud Run `GET /export/sheets` + Google Sheets Apps Script (`google-sheets-sync.gs`) | Dedicated Bearer secret `SHEETS_EXPORT_TOKEN` (`sheets-export-token`); Apps Script Script Properties `EXPORT_URL`, `EXPORT_TOKEN`, `EXPORT_ENV`, optional `SUBCYCLE_TYPE`, `CYCLE_START_DATE`, `CYCLE_FINISH_DATE`, `HORIZON_WEIGHTS` | Dedicated `60 req/min/IP` rate limit (`sheetsExportLimiter`); token rejected on `/mcp`; `Cache-Control: no-store`; optional `weights=w7:w14:w21:w28` validated `0..10` with positive sum (`400 invalid_request` on invalid input); Apps Script prefixes `'` on formula characters (`^[=+\-@]`) and updates 6 tabs in place via `clearContents()` | Reads a read-only snapshot of the 7 analytics Firestore user collections (`exercises`, `routines`, `sessions`, `cycle_goals`, `rep_maxes`, `weight_entries`, `daily_logs`) and writes 6 data tabs (`Weights`, `Sessions_Sets`, `PRs`, `Cycles`, `Cycle_Goals`, `Daily_Logs`) plus a `Dashboard` tab (the JSON payload's `active_cycle` echoes the resolved `formula_weights`), on demand or via a daily 6–7am trigger |
| **GCP Billing Kill-Switch & Artifact Cleanup** | GCP Cloud Billing Budget → Pub/Sub → private Cloud Run `billing-killswitch` (`virgymia-c2cc7`) | Compute/Invoker OIDC SA `billing-killswitch@virgymia-c2cc7.iam.gserviceaccount.com` (`roles/billing.projectManager`, `roles/run.invoker`) | Budget `"CrossTraining MCP 5-Cap KillSwitch"` (`5` in the billing account currency, `EUR` fallback; thresholds `20/50/80/100%`) → topic `billing-killswitch-alerts` → OIDC push `billing-killswitch-alerts-push` → `billing-killswitch` (`128Mi`, `15s`, `--no-allow-unauthenticated`); Artifact Registry `keep-2-most-recent` policy (`<= 500MB` Free Tier) | Calls `cloudbilling.googleapis.com/v1/projects/{projectId}/billingInfo` to unlink billing at `>= 100%` budget and caps container registry storage |

### Functionality → System Call Matrix

| Functionality / User Flow | Entry Point | Target System | When Called / Trigger | Purpose |
| :--- | :--- | :--- | :--- | :--- |
| **App Launch, Seeding & Draft Hydration** | `CrossTrainingApp.kt`, `MainActivity.kt`, `AppDatabase.kt`, `AppViewModel.init` | Room SQLite (`crosstraining.db`), `SharedPreferences("crosstraining-prefs")` | Cold start / DB `onCreate` & `onOpen` | Seeds starter library (`SeedData`, including 34 isometric and 36 Foot Strength exercises, plus 3 starter Foot Strength Daily Routines), ensures default active cycle, deduplicates rows, runs one-time legacy wave-default migration when unflagged, and restores saved auth/theme/role/drafts |
| **Google Sign-In & Firebase Link** | `LoginWelcomeScreen.kt`, `ProfileScreen.kt` → `AppViewModel.logInWithGoogle()` → `UserCloudSyncManager.signInWithGoogleCredential()` | AndroidX Credential Manager (`GetGoogleIdOption`), Firebase Auth (`GoogleAuthProvider`), Cloud Firestore | User taps "Continue with Google" or "Sign In Again" | Acquires Google ID token, signs in/links Firebase account, upserts `users/{uid}`, and downloads cloud snapshot |
| **Email Auth & Password Reset** | `LoginWelcomeScreen.kt`, `ProfileScreen.kt`, `ResetPasswordDialog.kt` → `AppViewModel` → `UserCloudSyncManager` | Firebase Auth, Cloud Firestore, `SharedPreferences` | User signs up, logs in, requests password reset, or signs out | Authenticates/creates account, sends reset email, persists "Remember Me" state, uploads (sign-up) or downloads (login) data |
| **Workouts, Complexes, Daily Routines, Cycles & Weights** | `LogSessionScreen.kt`, `SessionEditor.kt`, `HistoryScreen.kt`, `CyclesScreen.kt`, `LibraryScreen.kt`, `ExerciseDetailSheet.kt`, `ProgressScreen.kt` → `AppViewModel` → `Repository` | Room SQLite (`crosstraining.db` or `crosstraining-demo.db`), Cloud Firestore (`UserCloudSyncManager.uploadUserData`), bundled `ExerciseIllustrationCatalog` (`res/drawable-nodpi/` WebP) | User saves/edits/deletes sessions, routines, cycles/goals, weight entries, views exercise detail/PRs, or deletes exercises (Undo-capable deletes upload once committed via `commitDeferredCloudUpload`) | Atomic offline-first Room write followed by background Firestore upload in Real mode; 35 standard/CrossFit offline WebP diagrams with alias/variant resolution + 6 category fallbacks across thumbnails, hero cards, and zoom viewer |
| **Cycle Training Schedule & Today's Plan** | `TodayScheduleCard.kt` (`LogSessionScreen.kt` / `SessionEditor.kt`), `CycleScheduleEditorSection.kt` (`CyclesScreen.kt` / `CycleEditorDialog`), `TrainingScheduleResolver.kt` → `AppViewModel.saveCycleWithGoalsAndSchedule` → `Repository.replaceCycleSchedule` | Room SQLite (`cycle_schedule_entries`), Cloud Firestore (`data/training_schedules`) | User edits a cycle's 7-day routine template, opens Log Session, taps **Start**, or deletes a cycle/routine | Surfaces active cycle context (`Day N of M · Week W`, goal), ordered routines with exercises/targets, Done/Pending completion matching, Rest/Fast/Unscheduled states, and syncs schedule slots with LWW tombstones & natural-name resolution |
| **Isometric Library, Completion Logging & Timer Handoff** | `IsometricsLibraryTab.kt`, `IsometricDetailSheet.kt`, `RoutineIsometricCard.kt` (`LibraryScreen.kt` tab 4, `SessionEditor.kt`, `HistoryScreen.kt`, `TimerScreen.kt`) → `AppViewModel.{logIsometric, softDeleteIsometricLog, restoreIsometricLog, requestIsometricTimerLaunch}` | Room SQLite (`isometric_logs`), bundled `IsometricCatalog` + `ExerciseIllustrationCatalog` (`res/drawable-nodpi/` WebP), `TimerEngine` (`TimerMode.TABATA`), Cloud Firestore (`isometric_logs`) | User quick-logs from library, checks off inside a routine, deletes/undoes timestamps, inspects zoomed illustration, or taps Timer | Records completion-only timestamps (`STANDALONE` / `ROUTINE`) with LWW tombstone sync, deduplicates routine logs in `HistoryScreen`, displays 34 bespoke offline isometric WebP diagrams + fallback, and pre-fills untracked TABATA intervals without clobbering active timers |
| **Foot Strength Library, Completion Logging & Timer Handoff** | `FootRehabLibraryTab.kt`, `FootRehabDetailSheet.kt`, `RoutineFootRehabCard.kt` (`LibraryScreen.kt` tab 5, `SessionEditor.kt`, `HistoryScreen.kt`, `TimerScreen.kt`) → `AppViewModel.{logIsometric, softDeleteIsometricLog, restoreIsometricLog, requestIsometricTimerLaunch}` (shared completion-log path, `ExerciseCategory.isCompletionOnly`) | Room SQLite (`exercises` with `FOOT_REHAB`, `isometric_logs`), bundled `FootRehabCatalog` (36 exercises: 12 Rehab, 12 Strength, 12 Mobility; 3 starter routines via `FootRehabStarterRoutines`) + `ExerciseIllustrationCatalog` (`res/drawable-nodpi/ex_foot_*.webp`), `TimerEngine` (`TimerMode.TABATA`), Cloud Firestore (`isometric_logs` with `exerciseCategory`), CSV `BackupCsv`, MCP `log_isometric` (`exerciseCategory`) | User filters by Rehab / Strength / Mobility (primary chips + grouped sections) or Focus/Equipment sheet, quick-logs from the Foot Strength tab, checks off inside a starter/custom Daily Routine, deletes/undoes timestamps, inspects zoomed illustration, or taps Timer | Reuses completion-only `isometric_logs` (no new table) with LWW tombstone sync; `FootRehabDetailSheet` shows the 0–3/10 pain-ceiling banner only on Rehab drills; `HistoryScreen` splits daily cards into Isometrics and Foot Strength; 37 offline Foot Strength WebP diagrams (36 exercises + fallback; 112 illustrations total); category wire value `FOOT_REHAB` survives cloud sync, CSV and MCP round trips |
| **Bodyweight & Resistance-Band Load Tracking** | `ExerciseEditorSheet` (`LibraryScreen.kt`), `BodyweightLoadComponents.kt` (`BodyweightBlockBanner`, `BodyweightOverrideDialog`, `BandModifierChip`, `BandModifierBottomSheet`), `BodyweightLoadAnalytics.kt`, `SimplifiedBlockLogComponents.kt`, `StructuredSetLogSection.kt`, `CompactComplexLogComponents.kt`, `SessionEditor.kt`, `ProgressScreen.kt` (`BodyweightExerciseProgressPanel`), `HistoryScreen.kt`, `AppViewModel.resolveBodyWeightKgForDate` | Room SQLite `v15` (`exercises.usesBodyWeight`, `block_sets.{bodyWeightKgSnapshot,bandMode,bandLabel}`), `SharedPreferences` drafts (`schemaVersion = 1` backward-compatible), Cloud Firestore (`UserCloudSyncManager`), `BackupCsv` trailing columns, `mcp-server/src/{schemas,store,sheets-export}.ts` | User toggles `Uses body weight`, logs sets/overrides BW/tags qualitative bands (`ASSIST`/`RESIST`), views Total/Added Load progress & dynamic PRs, exports CSV/Sheets, or syncs via Firestore/MCP | Auto-fills latest non-deleted weigh-in `<= session.date` (silent `0 kg` fallback), stores canonical kg snapshots + non-negative added load + qualitative band tags, persists Total Effective Load PRs while deriving Added Load PRs dynamically, excludes `ASSIST` sets from PRs/`CycleGoal`s, and keeps full cross-system parity without mutating historical rows |
| **Local-First Writes Deferred Until Next Sync** | `AppViewModel.{saveDailyLog, deleteDailyLog, logIsometric, softDeleteIsometricLog, saveExercise, quickAddExercise, recordRepMax, deleteRepMax, activateCycle, confirmWorkoutJourney, importBackup, importSharedWorkout, reseedDefaults}` | Room SQLite (`crosstraining.db`) | User logs daily check-in/isometric, edits exercise, records PR, activates cycle, imports CSV/workout, or reseeds defaults | Persists locally in Room; synced to Firestore on next manual `Sync Now` or next uploading mutation |
| **Manual Cloud Sync & Routine Recovery** | `ProfileScreen.kt` → `AppViewModel.{triggerCloudSync, recoverCloudRoutines}` → `UserCloudSyncManager` | Firebase Auth, Cloud Firestore (`environments/{env}/users/{uid}/data/*`), Room SQLite | User taps "Sync Now" or "Recover Cloud Routines" | Downloads MCP-stamped updates (`updatedAtMillis`) and tombstones (`deletedAtMillis`) first, reconciles into Room, then uploads compacted state |
| **Community Workout Sharing** | `LibraryScreen.kt` → `AppViewModel.{shareRoutine, fetchCommunityWorkouts}` / `FirebaseSyncManager.getSharedWorkout` | Firebase Auth (anonymous fallback), Cloud Firestore (`environments/{env}/shared_workouts/{code}`) | User shares a routine, enters 6-char share code, or browses Community sheet | Publishes and imports routines across users within the same `APP_ENV` |
| **Crash-Safe Drafts & App Preferences** | `LogSessionScreen.kt`, `LibraryScreen.kt`, `ProfileScreen.kt`, `ProgressScreen.kt`, `AppNavigation.kt` (`ON_STOP`) → `AppViewModel` → `DataModeManager` | `SharedPreferences("crosstraining-prefs")` | `500ms` debounced edits, sheet minimize, `ON_STOP`, `30s` timer checkpoints, preference toggles, global Weekly Body Weight horizon weight saves, one-time migration completion | Saves active workout & library JSON drafts (isolated Real vs. Demo), UI settings, global Weekly Body Weight horizon weights (`weeklyBodyWeightWeights`), and one-time wave default migration flags (`wave_default_v2_migrated_{real,demo,cloud}`) |
| **Demo Mode Sandbox & Reset** | `AppNavigation.kt` (Drawer), `ProfileScreen.kt` → `AppViewModel.{setDemoMode, resetDemoData}` → `DataModeManager` | Room SQLite (`crosstraining-demo.db`), `SharedPreferences` | User toggles Demo Mode or confirms Reset Demo Data | Switches `repositoryFlow` to isolated demo DB seeded with `DemoData` |
| **CSV Backup & Restore** | `LibraryScreen.kt` (overflow menu) → `AppViewModel.{exportBackup, importBackup}` → `BackupCsv` | Android SAF (`CreateDocument`/`OpenDocument`), `ContentResolver`, Room SQLite | User exports or imports `#crosstraining-backup-v6` CSV (backward-compatible with `v5`) | Exports/restores 11 Room tables (`cycles`..`weight_entries`, `isometric_logs`, `cycle_schedule_entries`; excludes `cycle_goals` & `daily_logs`), including trailing `usesBodyWeight`, `bodyWeightKgSnapshot`, `bandMode`, and `bandLabel` columns |
| **Workout Text Assistant & Quick Add** | `WorkoutJourneyAssistantSheet.kt` (`SessionEditor.kt`, `LibraryScreen.kt`) → `AppViewModel.{processWorkoutText, confirmWorkoutJourney}`; `QuickAddWorkoutDialog.kt` (`SessionEditor.kt`) → `WorkoutParser` | Android Clipboard (`LocalClipboardManager` in Assistant Sheet), pure-Kotlin `WorkoutDocumentParser`/`WorkoutEntityResolver`/`ExerciseEntityGrounder` & `WorkoutParser`, Room SQLite | User pastes workout notes in Assistant Sheet (persists Routine + Session to Room) or uses Quick Add in `SessionEditor` (appends in-memory block before session save) | Grounds exercises and parses structured/freeform workout blocks on device |
| **Voice Workout Ingestion *(Unmounted)*** | `VoiceWorkoutIngestionSheet.kt`, `AppViewModel.startVoiceListening`, `VoiceInputController.kt`, `AiCoreManager.kt` | Android `SpeechRecognizer` (`RECORD_AUDIO`), `Repository` fallback regex/heuristic parser + `FitnessSpeechLexicon` + `ExerciseEntityGrounder` (`AiCoreManager` defaults to `UnavailableGeminiNanoClient`), Room SQLite | Ready in ViewModel/Repository; not currently mounted on any Screen composable | Dictated workout/set parsing with exercise grounding when wired to UI |
| **Continuous Workout Timer & Alerts** | `TimerScreen.kt`, `SessionEditor.kt` (`buildSessionTimerBlockEntries` / `resolveLiveTimerScheduleForBlock`), `LiveSessionDock.kt`, `InSessionTimerSheet.kt`, `RoutineItemWaveTimerEditor.kt` (`LibraryScreen.kt`) → `WorkoutTimerQueueBuilder` (`resolveEffectiveSchedule` / `resolveSetSetupSchedule`) → `TimerEngine` + `TimerService` + `TimerWakeLockController` + `AndroidTimerAlertController` | Android Foreground Service (`mediaPlayback`), `PowerManager` (`PARTIAL_WAKE_LOCK`), `SystemClock.elapsedRealtime()`, `NotificationManager`/`MediaSessionCompat`, `ToneGenerator`, `Vibrator`/`VibratorManager` | User runs/controls standalone or Log Session timer queues (resolving live `[dr_timer=wave:...]` first, then advanced `[dr_setup=...]` per-set rests with Auto→180s, then flat E3MOM; synced across reorder/restore/swap) | Keeps countdown alive across screen sleep with bounded WakeLock, drift-free monotonic catch-up, media controls, optional beeps/vibration, per-round Wave EMOM (`30–600s`) and Set Setup (`5–1800s`) schedules with role tags, pattern summaries, shift-delta adjustments, real-sum finish ETA, and accurate active ticks to workout draft |
| **Standalone Exercise Set Setup (Bodybuilding & HIT)** | `SetSetupDialog.kt`, `RoutineItemTargetsEditor.kt`, `RoutineItemWaveTimerEditor.kt` (`LibraryScreen.kt`), `StructuredSetLogSection.kt` (`SimplifiedBlockLogComponents.kt`), `EphemeralMicroTimer.kt`, `SetSetupCodec.kt`, `SetAnalyticsPolicy` | Room SQLite (`v15` Path A — zero extra migration via `[dr_setup=...]` in `RoutineBlock.notes`, `ss` in `[dr_alts=...]`, `[set_meta=...]` in `BlockSet.notes` + shared 1-based `groupIndex`), `SharedPreferences` drafts, `SystemClock.elapsedRealtime()` | Coach configures patterns/roles/effort/tempo/modifiers/rest on standalone `EXERCISE` items (excluding `COMPLEX` & `ISOMETRIC`); athlete logs adaptive full-width cards with planned rest badges & intra-set micro-timer | Preserves legacy straight-set parity, keeps muscular failure (`RIR 0`) separate from missed lifts (`isFailed`), protects `average`/PRs from sub-bout dilution while keeping tonnage accurate, feeds per-set rests into `TimerEngine` when Wave override is off, and suppresses card-local `SET_REST` auto-start while the main workout timer is active (keeping intra-set pauses) |
| **Remote AI MCP Operations** | `POST /mcp`, `GET/POST /authorize`, `POST /register`, `POST /token` (`mcp-server/src/{index,oauth,mcp,store,set-setup,sheets-export}.ts`) | Firebase Auth (`verifyIdToken`), Cloud Firestore (`runTransaction`), Secret Manager (`mcp-jwt-secret`) | Gemini, Claude, ChatGPT, or Antigravity (`--stdio`) invokes any of 48 MCP tools | Authenticates via OAuth 2.1 + DCR + PKCE `S256` and reads/writes Firestore collections with sync timestamps, including daily routine Wave Timer (`wave_timer_seconds` / `[dr_timer=wave:...]`, `[dr_alts]` `tm`), Standalone Exercise Set Setup (`set_setup` / `[dr_setup=...]`, `[dr_alts]` `ss`, `set_meta` / `[set_meta=...]`), and Bodyweight/Band fields (`usesBodyWeight`, `bodyWeightKgSnapshot`, `bandMode`, `bandLabel`) parity plus clean Sheets export (`effective_weight_kg`) |
| **Google Sheets Daily Sync** | `GET /export/sheets` (`mcp-server/src/sheets-export.ts`), `google-sheets-sync.gs` (`syncCrossTrainingData`) | Cloud Run (`crosstraining-mcp`), Cloud Firestore, Google Sheets (`UrlFetchApp`, `ScriptApp`) | Manual menu click or daily 6–7am Apps Script trigger | Reads the 7 analytics Firestore user collections (honoring optional `weights` / `HORIZON_WEIGHTS`) and writes formatted data tabs (`Weights`, `Sessions_Sets` incl. `body_weight_kg_snapshot`/`effective_weight_kg`/`band_mode`/`band_label`, `PRs`, `Cycles`, `Cycle_Goals`, `Daily_Logs`) plus `Dashboard` |
| **GCP Billing Hard Cap Enforcement** | `POST /` (`mcp-server/billing-killswitch/index.js`) | GCP Cloud Billing Budget → Pub/Sub (`billing-killswitch-alerts`) → Metadata Server → Cloud Billing API | Pub/Sub push delivery when monthly spend reaches `>= 100%` of budget | Unlinks GCP project billing account immediately to prevent unexpected spend |

---

## View 2 — Delivery & Dev/AI Automation Infrastructure

```mermaid
flowchart LR
    subgraph GitHubEvents["GitHub Triggers & Local Operator Actions"]
        PR["Pull Request to main"]
        MainPush["Push / Merge to main"]
        Mention["@claude Comment / Issue / Review"]
        ManualGCP["Manual Deploy (setup-gcp-and-deploy.ps1)"]
        ManualLocal["Explicit Local Dev / Emulator CLI"]
    end

    subgraph GHActions["GitHub Actions (ubuntu-latest / windows-latest)"]
        BuildWF["build.yml (PR CI & Test Verification: Script Tests, MCP Node Tests, Gradle Unit Tests)"]
        PRRevWF["pr-review.yml (PR Review: Opus 5.5 + Opus Advisor, Auto-Fix, CI Poll, Squash-Merge)"]
        ClaudeWF["claude.yml (Claude Code: @claude assistant)"]
        ReleaseWF["release.yml (Release on Merge to Main: Preflight, Signed APK, apksigner, GitHub Release)"]
    end

    subgraph LocalScripts["Repository PowerShell Automation (scripts/ & mcp-server/scripts/)"]
        ScriptTests["scripts/tests/Invoke-ScriptTests.ps1 (14 *.Tests.ps1 contracts)"]
        UnitSummary["scripts/summarize-unit-tests.ps1 (JUnit XML -> Sticky PR Comment)"]
        EmuCLI["scripts/crosstrainingapp.ps1 (Emulator & CI/Local APK launcher)"]
        E2EScript["scripts/run-e2e-tests.ps1 + post-e2e-evidence.ps1 (Maestro E2E - explicit user request only)"]
        GCPDeploy["mcp-server/scripts/setup-gcp-and-deploy.ps1 (Cloud Run, Billing Kill-Switch, Auth Domains)"]
    end

    subgraph ExternalBackends["External CI/CD, AI & Cloud Backends"]
        AnthropicAPI["Anthropic API (claude-code-action@v1)"]
        GCPInfra["GCP (Cloud Build, Artifact Registry, Cloud Run, Secret Manager, Pub/Sub, Billing, Identity Toolkit)"]
        GHReleases["GitHub Releases, Actions Artifacts & AntaresAndBharani/virgymia-qa"]
    end

    PR --> BuildWF
    PR --> PRRevWF
    MainPush --> ReleaseWF
    Mention --> ClaudeWF
    BuildWF -->|"ubuntu + windows matrix"| ScriptTests
    BuildWF -->|"JUnit XML -> sticky PR comment"| UnitSummary
    BuildWF -->|"uploads unit-test-report-pr-SHA"| GHReleases
    PRRevWF -->|"reviews diff, checks docs/architecture.md, auto-fixes [skip pr-review]"| AnthropicAPI
    PRRevWF -->|"polls PR CI & Test Verification, squash-merges & closes parent story"| GHReleases
    ClaudeWF --> AnthropicAPI
    ReleaseWF -->|"testDebugUnitTest, assembleRelease, apksigner verify, semver tag"| GHReleases
    ManualGCP --> GCPDeploy
    GCPDeploy --> GCPInfra
    ManualLocal --> EmuCLI
    ManualLocal -.->|"explicit user opt-in only"| E2EScript
    EmuCLI -->|"downloads ci-main artifact or local assembleDebug"| GHReleases
    E2EScript -->|"uploads Maestro report & screenshots"| GHReleases
```

### Automation & Pipeline Matrix

| Workflow / Script | Trigger / Schedule | External Systems Called | Purpose |
| :--- | :--- | :--- | :--- |
| `.github/workflows/build.yml` (`PR CI & Test Verification`) | `pull_request` (`main`), `workflow_dispatch` | GitHub Actions (`ubuntu-latest` + `windows-latest`), npm registry (`mcp-server`), Maven/Gradle, GitHub PR comments (`GITHUB_TOKEN`) | Runs `Invoke-ScriptTests.ps1` cross-platform, `mcp-server` `npm ci`/`build`/`test`, `./gradlew testDebugUnitTest`, posts `<!-- unit-test-evidence -->`, and uploads test report artifact (`7d`) |
| `.github/workflows/pr-review.yml` + `.github/workflows/prompts/pr-review.md` (`PR Review`) | `pull_request` (`main`, non-draft), `workflow_dispatch` (`pr_number`) | Anthropic API (`anthropics/claude-code-action@v1`, Opus 5.5 High + Opus Advisor), `pwsh` script tests (if scripts/workflows changed), GitHub REST/Sub-Issues API (`ORCHESTRATION_PAT`, `GITHUB_TOKEN`, `CLAUDE_CODE_OAUTH_TOKEN`) | Enforces 3-round cap and `[skip pr-review]` fast-path, auto-fixes issues in-place, checks `docs/architecture.md` freshness, polls `PR CI & Test Verification` on `CURRENT_SHA`, squash-merges, and closes parent stories |
| `.github/workflows/claude.yml` (`Claude Code`) | `issue_comment`, `pull_request_review_comment`, `issues`, `pull_request_review` containing `@claude` | Anthropic API (`anthropics/claude-code-action@v1`, `CLAUDE_CODE_OAUTH_TOKEN`), GitHub API | Interactive `@claude` assistant on issues and pull requests |
| `.github/workflows/release.yml` (`Release on Merge to Main`) | `push` (`main`), `workflow_dispatch` | GitHub Actions (`ubuntu-latest`), GitHub Releases (`softprops/action-gh-release@v2`), secrets `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD` | Preflights signing secrets, computes semver tag from `versionName`, runs `testDebugUnitTest` + `assembleRelease`, verifies production signing cert via `apksigner` (rejecting debug certs), and publishes `crosstraining-<tag>.apk` |
| `scripts/tests/Invoke-ScriptTests.ps1` | CI (`build.yml` matrix) & local pre-PR verification | PowerShell (`14` `*.Tests.ps1` files) | Verifies PowerShell scripts, workflow contracts, Google Sheets sync script behavior, and documentation contracts |
| `scripts/summarize-unit-tests.ps1` | Called by `build.yml` & local test reporting | JUnit `TEST-*.xml`, GitHub PR comments API | Sanitizes runner paths, writes `unit-test-summary.md` & `GITHUB_STEP_SUMMARY`, and upserts sticky PR comments |
| `scripts/crosstrainingapp.ps1` | Manual local CLI (`emulator` / `help`) | Android SDK (`adb`, `emulator`), GitHub Actions (`ci-main` APK artifacts), Gradle | Discovers/boots emulator cleanly and installs latest CI main or local debug APK (handling signature conflicts) |
| `scripts/run-e2e-tests.ps1` + `scripts/post-e2e-evidence.ps1` | Manual / explicit user opt-in ONLY (never run autonomously by agents) | Android emulator/device, Maestro CLI, `AntaresAndBharani/virgymia-qa` GitHub Releases | Builds Snapshot APK, syncs `local_test/latest.apk`, executes Maestro E2E flows, and publishes HTML/screenshot evidence |
| `mcp-server/scripts/setup-gcp-and-deploy.ps1` | Manual GCP provisioning & deploy (`-SheetsExportUid` optional) | GCP CLI (`gcloud`), Cloud Build, Artifact Registry, Secret Manager, Cloud Run, Pub/Sub, Cloud Billing API, Identity Toolkit Admin v2 API | Provisions secrets (`mcp-jwt-secret`, `sheets-export-token`), builds/deploys `crosstraining-mcp` & `billing-killswitch`, sets Artifact Registry retention (`keep-2`), configures billing budget alerts, and registers Firebase authorized domains |
