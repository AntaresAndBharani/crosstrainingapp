# CrossTraining App - Project Instructions & Context

## Project Overview
- **Application:** CrossTraining Mobile App (`com.fractanomics.crosstraining`)
- **Stack:** Android (SDK 35), Kotlin (JVM 17), Jetpack Compose, Material 3, Room, Firebase.
- **Build Tool:** Gradle Kotlin DSL (Use `.\gradlew.bat` on Windows).

## Quick Commands
- **GitHub Token Setup:** `& C:\Users\rogal\workspaces\Set-GhToken-Antares.ps1` (Run before git push / gh commands)
- **Run Unit Tests:** `.\gradlew.bat testDebugUnitTest --no-daemon`
- **Build Debug APK:** `.\gradlew.bat assembleDebug --no-daemon`
- **Full Pre-PR Verification Suite:** `.\gradlew.bat testDebugUnitTest --no-daemon; .\scripts\tests\Invoke-ScriptTests.ps1`
- **Lint Check:** `.\gradlew.bat lintDebug --no-daemon`

## Core Development Guidelines
1. **Architecture:** MVVM with Unidirectional Data Flow (UDF). Composable -> ViewModel -> Repository -> Room/Firebase.
2. **State Management:** Expose immutable `StateFlow<UiState>` from ViewModels; collect with `collectAsStateWithLifecycle()` in Composables.
3. **Testing & CI Parity:** Never break unit test suite or CI builds. Prior to pushing or opening a PR, run the **Full Pre-PR Verification Suite** and ensure 100% green CI on first push.
4. **No Emulator / Maestro / E2E Visual Tests:** NEVER start an Android emulator, execute Maestro E2E tests (`run-e2e-tests.ps1`), or run visual screenshot tests unless the user explicitly asks for it in their prompt. Rely strictly on JVM unit tests (`testDebugUnitTest`), script tests (`Invoke-ScriptTests.ps1`), `lintDebug`, and `mcp-server` tests.
5. **Environment Isolation:** Never commit machine-specific paths (such as Windows `org.gradle.java.home`) into repository `gradle.properties`. User-specific JVM paths belong in `~/.gradle/gradle.properties`.
6. **Local APK Sync:** When building APKs, automatically copy the output APK to `local_test\latest.apk`.
7. **GitHub Permissions:** Always run `C:\Users\rogal\workspaces\Set-GhToken-Antares.ps1` for Git push and `gh` operations under the `AntaresAndBharani` organization.
8. **CI/CD Lifecycle & Definition of Done:**
   - **PR Workflow:** Opening/updating a PR triggers the CI & Test Verification workflow (`build.yml`), executing cross-platform script regression tests and Android unit tests, uploading unit test reports, and publishing sticky test summaries on the PR.
   - **Merge to Main:** Merging into `main` automatically tags the release and publishes the official GitHub Release with the release-signed APK (`release.yml`).
   - **Agent Completion Gate:** Development is only complete when local unit/script/lint tests pass, the PR is opened, AND all remote GitHub Actions CI checks pass (Green).
