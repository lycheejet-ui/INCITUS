# CLAUDE CODE REVIEW PACKAGE — INCITUS v3.1

## Table of Contents

- [00. REVIEW INSTRUCTIONS](#00-review-instructions)
- [01. PROJECT OVERVIEW](#01-project-overview)
- [02. TECHNOLOGY STACK](#02-technology-stack)
- [03. COMPLETE REPOSITORY STRUCTURE](#03-complete-repository-structure)
- [04. SYSTEM ARCHITECTURE](#04-system-architecture)
- [05. MODULE-LEVEL ARCHITECTURE](#05-module-level-architecture)
- [06. DATA ARCHITECTURE](#06-data-architecture)
- [07. BUSINESS WORKFLOWS AND EXECUTION PATHS](#07-business-workflows-and-execution-paths)
- [08. SECURITY ARCHITECTURE](#08-security-architecture)
- [09. BACKGROUND PROCESSING AND CONCURRENCY](#09-background-processing-and-concurrency)
- [10. ERROR HANDLING AND RELIABILITY](#10-error-handling-and-reliability)
- [11. BUILD CONFIGURATION AND DEPENDENCIES](#11-build-configuration-and-dependencies)
- [12. BUILD AND TEST EVIDENCE](#12-build-and-test-evidence)
- [13. KNOWN ISSUES AND TECHNICAL RISKS](#13-known-issues-and-technical-risks)
- [14. COMPLETE PRODUCTION SOURCE CODE](#14-complete-production-source-code)
- [15. COMPLETE TEST SOURCE CODE](#15-complete-test-source-code)
- [16. SOURCE CODE INDEX AND CROSS-REFERENCES](#16-source-code-index-and-cross-references)
- [17. OMISSIONS, REDACTIONS AND LIMITATIONS](#17-omissions-redactions-and-limitations)

---

## 00. REVIEW INSTRUCTIONS

This document is a **single-file, self-contained Technical Peer Review Package** for independent inspection by Claude. Because Claude cannot access the local filesystem, Git history, or GitHub remote, **all 53 first-party production/configuration source files and all 6 first-party test files are embedded verbatim** in Sections 14 and 15.

| Snapshot Metadata | Value |
|---|---|
| Project Name | **INCITUS** (`com.incitus`) |
| Application Version | **`3.1`** (`versionCode = 310` in `INCITUS-Android/app/build.gradle.kts`) |
| Snapshot Timestamp | `2026-12-01 07:08:25 +0800` |
| Git Branch | `refactor/modernization` |
| Git Commit SHA | `5950ac102ec35db9a9ab3157864b8ae5d831682d` (`5950ac1`) |
| Working Tree Before Generation | Clean (`git status --short` empty; only `CLAUDE_CODE_REVIEW.md` created as requested) |
| Programming Languages | Kotlin `2.0.20` (production & tests), XML (Android manifests/resources), JSON (Room v1 schema), YAML (GitHub Actions CI), Bash (`build.sh`) |
| Total Tracked Files Inspected | `200` tracked files in Git index |
| First-Party Kotlin Production Files Included (`FULL`) | `28 / 28` (**100.0%** file count, `6148 / 6148` LOC = **100.0%**) |
| First-Party Config / Schema / CI / Resource XML Included (`FULL`) | `25 / 25` (**100.0%** file count, `832 / 832` LOC = **100.0%**) |
| First-Party Test Files Included (`FULL`) | `6 / 6` (**100.0%** file count, `1359 / 1359` LOC = **100.0%**) |
| Total Source Code Lines Embedded | `8339` LOC (`6148` production Kotlin + `832` config/XML/CI/schema + `1359` test Kotlin) |
| Excluded Binary Assets / Wrapper Scripts / Markdown Docs | `134` binary assets + `2` Gradle wrapper scripts + `5` Markdown docs (inventoried in Sections 16 & 17) |
| Document Size | `435156` bytes / `424393` characters |

### Peer Review Guidelines for Claude
1. **Treat embedded source code in Sections 14–15 as the primary source of truth.** Architecture prose and diagrams in Sections 04–10 are analytical explanations derived from reading the snapshot and must be verified independently against the code.
2. **Every finding or claim you make should cite exact file paths, symbols, and code evidence** from Sections 14–15.
3. **Do not assume guarantees that are absent in code** (e.g., an `@Entity` table existing does not mean every field is queried; `android:allowBackup="true"` does not imply encrypted backup; `POST_NOTIFICATIONS` permission checks do not guarantee OEM background survival).
4. **Check Sections 12 and 17 explicitly** before assuming hardware execution or test coverage metrics (`connectedDebugAndroidTest` was NOT executed on a live attached device during this document-generation pass because `adb devices` was empty, and code coverage % is `NOT MEASURED`).

---

## 01. PROJECT OVERVIEW

**INCITUS** is an offline-first, ad-free, account-free native Android High-Intensity Interval Training (HIIT) timer and exercise-guidance application focused on a 13-minute-05-second (`785` second) routine across **4 Blocks and 17 weight-plate / bodyweight exercises** (13 `10 kg` plate exercises + 4 bodyweight exercises).

### Implemented Capabilities (v3.1, Verified in Source Code)
- **Monotonic-Clock HIIT Timing Kernel** (`WorkoutEngine`): Pre-builds an `IntArray` O(1) lookup table from `WorkoutTiming.buildSchedule()` (5s `PRE_START`, 30s `EXERCISE`, 15s intra-block `REST`, 30s inter-block `REST`, back-to-back last two exercises with 0 rest). Uses `SystemClock.elapsedRealtime()` + `synchronized(lock)` + `Channel.CONFLATED` `wakeSignal` for instant pause, resume, skip, and cancel.
- **Dual-Track Parallel Audio Cue Engine** (`AudioEngine` / `ExoAudioTrack`): Independent Media3 `ExoPlayer` Track A (exercise names `name_*.ogg`, rest/countdown cues, start/resume/end) and Track B (exercise tips `tip_*.ogg` at +2s delay, midpoint cue `workout_halfway.ogg`, completion cheer `cheer_1..5.ogg`).
- **17 Pre-bundled Exercise Illustrations & Voice Prompts**: 17 WebP cards in `res/drawable-nodpi/` mapped via compile-time `@DrawableRes` `when` expression in `Components.kt`, plus 49 `.ogg` cues in `assets/audio/`.
- **Foreground Service & Activity Lifecycle Integration** (`WorkoutService`, `MainActivity`, `AppViewModel`): Persistent low-priority notification while `PRE_START`/`EXERCISE`/`REST` are active, `keepScreenOn = true`, Back-button exit confirmation, session-plan locking (`_sessionPlan`) so plan edits do not corrupt a running workout, and Activity-destroy `stopService` cleanup.
- **Custom Workout Plans CRUD & Reordering** (`PlanListScreen`, `PlanEditorScreen`, `PlanRepositoryImpl`): Room-backed plan creation, renaming, adding exercises from the 17-item catalog, swipe-to-dismiss removal, drag reordering (`sh.calvin.reorderable`), live active-plan reactivity (`combine`), and `rememberSaveable` configuration-change draft preservation.
- **Workout History & Streak Calendar** (`HistoryScreen`, `HistoryDetailScreen`, `WorkoutRepositoryImpl`): Room `workout_history` persistence only on natural `FINISHED` completion (`stopWorkout()` discards incomplete workouts), month calendar grid, `computeStreak()`, and per-day detail drilldown.
- **Procedural Share Card Generation & Export** (`ShareCardScreen`, `ShareCardStyle`, `ShareCardRenderer`): Deterministic `styleSeed` visual variants (7 gradients x 4 patterns x 4 emblems x 6 accents x 2 flips = 1,344 combinations), Compose `GraphicsLayer` capture, `MediaStore` (`API 29+`) / legacy `Pictures` gallery save, and `FileProvider` `ACTION_SEND` chooser.
- **Material 3 Theming, Settings & Accessibility** (`IncitusPalette`, `Theme`, `SettingsScreen`, `OnboardingScreen`): 5 low-saturation palettes with light/dark/system modes and optional Android 12+ Dynamic Color, 3-level side-switch haptics (`Haptics.sideSwitch`), 5-page onboarding `HorizontalPager`, and TalkBack `contentDescription` annotations.

### Planned / Unimplemented Items (Not Present in Current Implementation)
- **Physical-Device Verification** (GitHub Issue #1, P1): Audio focus, speaker/Bluetooth behavior, physical vibrator feel, OEM background FGS behavior, and gallery/share flows on real Android hardware remain `NOT VERIFIED`.
- **Formal Production Release Signing & GitHub Releases Pipeline** (Issue #2, P1): CI builds unsigned Release APK; release keystore secrets and tag release workflow are not yet implemented.
- **History Deletion UI, Session Notes Input, and Custom Per-Exercise Durations** (Issue #5, P3): `WorkoutHistoryDao.deleteById` and `WorkoutHistoryEntity.noteText` exist in the Room layer (`Daos.kt`, `Entities.kt`), and `Exercise.durationSec` defaults to `30`, **but no UI exposes history deletion, note editing, or duration editing**.
- **Room `v1 -> v2` Database Migration**: `AppDatabase` is at `version = 1` with `exportSchema = true`; no migration objects exist yet.

### Target Platform & Maturity
- **Platform**: Native Android (`minSdk = 26`, `targetSdk = 35`, `compileSdk = 35`).
- **Architecture Style**: Single-module Jetpack Compose + MVVM + Unidirectional Data Flow (`StateFlow`) + Repository + manual DI (`AppContainer`).
- **Maturity**: Feature-complete offline v3.1 application with 58 JVM unit tests, 11 Android instrumented tests (Room + Compose UI), Android Lint (`0` errors), and dual-job GitHub Actions CI (`build-and-verify` + `instrumented-tests`).

---

## 02. TECHNOLOGY STACK

| Category | Technology | Version | Purpose | Evidence |
|---|---|---|---|---|
| Language | Kotlin | `2.0.20` | Production & test codebase (`jvmTarget = 17`) | `INCITUS-Android/build.gradle.kts:L3-L4`, `app/build.gradle.kts:L66` |
| JDK / Runtime | Temurin JDK (build) / Java 17 bytecode | `17` (`17.0.20.1+1` local optional / `17` CI) | Compilation toolchain (`sourceCompatibility = VERSION_17`) | `INCITUS-Android/app/build.gradle.kts:L60-L63`, `.github/workflows/android-ci.yml:L28` |
| Build System | Gradle + Android Gradle Plugin | Gradle `8.9` / AGP `8.7.3` | Build orchestration, R8 minification, Lint, GMD config | `gradle-wrapper.properties:L3`, `INCITUS-Android/build.gradle.kts:L2` |
| Annotation Processor | KSP (`com.google.devtools.ksp`) | `2.0.20-1.0.25` | Room DAO/DB codegen & schema export (`room.schemaLocation`) | `INCITUS-Android/build.gradle.kts:L5`, `app/build.gradle.kts:L7,L97-L99` |
| UI Framework | Jetpack Compose BOM + Material 3 | BOM `2024.09.03` | Declarative UI, Foundation, Animation, Material 3, GraphicsLayer | `INCITUS-Android/app/build.gradle.kts:L95-L101` |
| AndroidX Core & Activity | `core-ktx`, `activity-compose` | `1.13.1` / `1.9.2` | `enableEdgeToEdge()`, `BackHandler`, `FileProvider`, permissions | `INCITUS-Android/app/build.gradle.kts:L103-L104` |
| Lifecycle & State | `lifecycle-runtime-*`, `lifecycle-viewmodel-compose` | `2.8.6` | `AppViewModel`, `viewModelScope`, `collectAsStateWithLifecycle()` | `INCITUS-Android/app/build.gradle.kts:L105-L107` |
| Dependency Injection | Manual DI (`AppContainer`) | Custom (no framework) | Singleton DB, DataStore, and Repository wiring in `IncitusApp` | `IncitusApp.kt:L21-L37` |
| Database | AndroidX Room (`room-runtime`, `room-ktx`, `room-compiler`) | `2.6.1` | Local SQLite persistence (`workout_history`, `workout_plan`, `exercise_def`) | `INCITUS-Android/app/build.gradle.kts:L109-L111`, `AppDatabase.kt:L8-L34` |
| Preferences Storage | DataStore Preferences | `1.1.1` | Key-value persistence (`incitus_settings`) with `IOException` catch | `INCITUS-Android/app/build.gradle.kts:L113`, `Settings.kt:L41-L90` |
| Media Playback | AndroidX Media3 ExoPlayer | `1.4.1` | Dual-track offline OGG speech cue playback (`asset:///audio/*.ogg`) | `INCITUS-Android/app/build.gradle.kts:L114`, `AudioEngine.kt:L22-L61` |
| Concurrency | `kotlinx-coroutines-android` / `-test` | `1.8.1` | `Flow`, `StateFlow`, `Channel.CONFLATED`, `withContext(Dispatchers.IO)` | `INCITUS-Android/app/build.gradle.kts:L115,L122,L137` |
| Drag & Drop UI | `sh.calvin.reorderable:reorderable` | `2.4.0` | LazyColumn drag reordering in `PlanEditorScreen` | `INCITUS-Android/app/build.gradle.kts:L116`, `PlanEditorScreen.kt:L67-L68,L140` |
| Background Service | Android `Service` (`foregroundServiceType="dataSync"`) | Platform SDK 26–35 | Persistent workout notification keeping active session alive | `AndroidManifest.xml:L38-L41`, `WorkoutService.kt:L27-L197` |
| Networking | None | `N/A` | Zero network calls; fully offline application (`INTERNET` permission absent) | `AndroidManifest.xml:L4-L12` |
| Authentication / Encryption | None | `Not Implemented` | Personal offline utility; no user accounts, login, or DB/backup encryption | `AndroidManifest.xml`, `AppDatabase.kt`, `Settings.kt` |
| Unit Testing | JUnit 4 + Coroutines Test | `4.13.2` / `1.8.1` | 58 pure-JVM unit tests with fake clock/track/DAO doubles | `INCITUS-Android/app/build.gradle.kts:L121-L122`, `app/src/test/**` |
| Instrumented Testing | Compose `ui-test-junit4`, AndroidX Test (`ext:junit`, `core`, `runner`), Espresso, `room-testing` | Compose BOM `2024.09.03`, `1.3.0`, `1.7.0`, `1.7.0`, `3.7.0`, `2.6.1` | 4 Room SQLite/Schema tests + 7 Compose UI tests (incl. `StateRestorationTester`) | `INCITUS-Android/app/build.gradle.kts:L124-L137`, `app/src/androidTest/**` |
| CI/CD | GitHub Actions (`checkout@v7`, `setup-java@v6`, `setup-gradle@v6`, `upload-artifact@v7`, `android-emulator-runner@v2`) | Node 24 Actions | Automated unit tests, Lint, Debug/unsigned Release APK, API 34 emulator tests | `.github/workflows/android-ci.yml:L1-L134` |

---

## 03. COMPLETE REPOSITORY STRUCTURE

Tree derived directly from `git ls-files` (`200` tracked files; repetitive media asset directories summarized with exact counts, and untracked local directories `.toolchain/`, `.gradle/`, `.kotlin/`, `dist/`, `keystore/`, `app/build/` excluded):

```text
INCITUS_v3.0_DeepSeek/
├── .github/workflows/android-ci.yml
├── .gitignore
├── ARCHITECTURE.md
├── CHANGELOG.md
├── INCITUS-Android/README.md
├── INCITUS-Android/app/build.gradle.kts
├── INCITUS-Android/app/proguard-rules.pro
├── INCITUS-Android/app/schemas/com.incitus.data.db.AppDatabase/1.json
├── INCITUS-Android/app/src/androidTest/java/com/incitus/data/AppDatabaseIntegrationTest.kt
├── INCITUS-Android/app/src/androidTest/java/com/incitus/ui/IncitusUiTest.kt
├── INCITUS-Android/app/src/main/AndroidManifest.xml
├── INCITUS-Android/app/src/main/assets/audio/  [49 OGG files (name_*.ogg x17, tip_*.ogg x17, rest_1..3, countdown_1..3, cheer_1..5, workout_* x4)]
├── INCITUS-Android/app/src/main/java/com/incitus/AppViewModel.kt
├── INCITUS-Android/app/src/main/java/com/incitus/IncitusApp.kt
├── INCITUS-Android/app/src/main/java/com/incitus/MainActivity.kt
├── INCITUS-Android/app/src/main/java/com/incitus/data/datastore/Settings.kt
├── INCITUS-Android/app/src/main/java/com/incitus/data/db/AppDatabase.kt
├── INCITUS-Android/app/src/main/java/com/incitus/data/db/Daos.kt
├── INCITUS-Android/app/src/main/java/com/incitus/data/db/Entities.kt
├── INCITUS-Android/app/src/main/java/com/incitus/data/repo/PlanRepository.kt
├── INCITUS-Android/app/src/main/java/com/incitus/data/repo/WorkoutRepository.kt
├── INCITUS-Android/app/src/main/java/com/incitus/domain/AudioEngine.kt
├── INCITUS-Android/app/src/main/java/com/incitus/domain/ShareCardRenderer.kt
├── INCITUS-Android/app/src/main/java/com/incitus/domain/Workout.kt
├── INCITUS-Android/app/src/main/java/com/incitus/domain/WorkoutEngine.kt
├── INCITUS-Android/app/src/main/java/com/incitus/domain/WorkoutModels.kt
├── INCITUS-Android/app/src/main/java/com/incitus/domain/WorkoutTiming.kt
├── INCITUS-Android/app/src/main/java/com/incitus/service/WorkoutService.kt
├── INCITUS-Android/app/src/main/java/com/incitus/ui/HistoryDetailScreen.kt
├── INCITUS-Android/app/src/main/java/com/incitus/ui/HistoryScreen.kt
├── INCITUS-Android/app/src/main/java/com/incitus/ui/OnboardingScreen.kt
├── INCITUS-Android/app/src/main/java/com/incitus/ui/PlanEditorScreen.kt
├── INCITUS-Android/app/src/main/java/com/incitus/ui/PlanListScreen.kt
├── INCITUS-Android/app/src/main/java/com/incitus/ui/SettingsScreen.kt
├── INCITUS-Android/app/src/main/java/com/incitus/ui/ShareCardScreen.kt
├── INCITUS-Android/app/src/main/java/com/incitus/ui/ShareCardStyle.kt
├── INCITUS-Android/app/src/main/java/com/incitus/ui/WorkoutScreen.kt
├── INCITUS-Android/app/src/main/java/com/incitus/ui/components/Components.kt
├── INCITUS-Android/app/src/main/java/com/incitus/ui/theme/IncitusPalette.kt
├── INCITUS-Android/app/src/main/java/com/incitus/ui/theme/Theme.kt
├── INCITUS-Android/app/src/main/res/drawable-nodpi/  [17 WebP dual-pose illustrations (1376x768, name_<prefix>.webp)]
├── INCITUS-Android/app/src/main/res/drawable/ic_launcher_foreground.xml
├── INCITUS-Android/app/src/main/res/drawable/ic_launcher_monochrome.xml
├── INCITUS-Android/app/src/main/res/drawable/ic_notification.xml
├── INCITUS-Android/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml
├── INCITUS-Android/app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml
├── INCITUS-Android/app/src/main/res/values-night/colors.xml
├── INCITUS-Android/app/src/main/res/values-night/themes.xml
├── INCITUS-Android/app/src/main/res/values/colors.xml
├── INCITUS-Android/app/src/main/res/values/strings.xml
├── INCITUS-Android/app/src/main/res/values/themes.xml
├── INCITUS-Android/app/src/main/res/xml/backup_rules.xml
├── INCITUS-Android/app/src/main/res/xml/data_extraction_rules.xml
├── INCITUS-Android/app/src/main/res/xml/file_paths.xml
├── INCITUS-Android/app/src/test/java/com/incitus/data/PlanRepositoryTest.kt
├── INCITUS-Android/app/src/test/java/com/incitus/domain/AudioEngineTest.kt
├── INCITUS-Android/app/src/test/java/com/incitus/domain/WorkoutEngineTest.kt
├── INCITUS-Android/app/src/test/java/com/incitus/domain/WorkoutFormattingAndStreakTest.kt
├── INCITUS-Android/build.gradle.kts
├── INCITUS-Android/build.sh
├── INCITUS-Android/gradle.properties
├── INCITUS-Android/gradle/wrapper/gradle-wrapper.jar
├── INCITUS-Android/gradle/wrapper/gradle-wrapper.properties
├── INCITUS-Android/gradlew
├── INCITUS-Android/gradlew.bat
├── INCITUS-Android/keystore.properties.example
├── INCITUS-Android/settings.gradle.kts
├── INCITUS_v3.0_Design_Document.md
├── INCITUS_v3.0_Design_Document.pdf
├── Picture/  [17 WebP high-res exercise cards (archive copy, 830,652 B)]
├── README.md
├── Voice/  [49 OGG voice cues (archive copy, 620,246 B)]
```

### Directory & File Responsibilities

| Path | Classification | Responsibility |
|---|---|---|
| `INCITUS-Android/app/src/main/java/com/incitus/` | Production Kotlin | Application entry (`IncitusApp`), Activity (`MainActivity`), UDF hub (`AppViewModel`), plus `domain/`, `data/`, `service/`, `ui/` |
| `INCITUS-Android/app/src/main/java/com/incitus/domain/` | Production Kotlin | Pure-Kotlin engine (`WorkoutEngine`), schedule builder (`WorkoutTiming`), exercise catalog (`Workout`), audio (`AudioEngine`/`ExoAudioTrack`), sharing (`ShareCardRenderer`) |
| `INCITUS-Android/app/src/main/java/com/incitus/data/` | Production Kotlin | Room (`AppDatabase`, `Entities`, `Daos`), Repositories (`PlanRepository`, `WorkoutRepository`), DataStore (`Settings`) |
| `INCITUS-Android/app/src/main/java/com/incitus/service/` | Production Kotlin | Foreground service (`WorkoutService`) |
| `INCITUS-Android/app/src/main/java/com/incitus/ui/` | Production Kotlin | 8 Compose screens, `ShareCardStyle`, `components/Components.kt`, `theme/` (`IncitusPalette`, `Theme`) |
| `INCITUS-Android/app/src/test/java/com/incitus/` | First-Party Unit Tests | 4 JVM test suites (58 tests total) |
| `INCITUS-Android/app/src/androidTest/java/com/incitus/` | First-Party Instrumented Tests | Room SQLite + `MigrationTestHelper` tests (4) & Compose UI tests (7) |
| `INCITUS-Android/app/schemas/` | Schema Artifact | Exported Room v1 JSON schema (`1.json`) bundled into `androidTest` assets |
| `INCITUS-Android/app/src/main/res/` | Resources & XML | Launcher adaptive icons, notification vector, light/night themes/colors, backup/FileProvider XMLs, 17 `drawable-nodpi/*.webp` |
| `INCITUS-Android/app/src/main/assets/audio/` | Binary Assets | 49 bundled offline `.ogg` audio files |
| `INCITUS-Android/gradle/` & `INCITUS-Android/build.sh` | Build Infrastructure | Gradle 8.9 wrapper & CLI build script (`debug`, `release`, `test`, `lint`, `all`) |
| `.github/workflows/android-ci.yml` | CI/CD | Dual-job workflow (`build-and-verify` + `instrumented-tests`) |
| `README.md`, `ARCHITECTURE.md`, `CHANGELOG.md`, `INCITUS_v3.0_Design_Document.*`, `Picture/`, `Voice/` | Docs & Source Media Archives | Project docs and archived source images/voice cues (`Picture/` & `Voice/` are not compiled into the APK) |
| `.toolchain/`, `local.properties`, `keystore/`, `keystore.properties`, `dist/` | Ignored Local Environment | Gitignored local developer tools, Android SDK pointer, optional dev keystore, built APKs |

---

## 04. SYSTEM ARCHITECTURE

INCITUS implements a single-module **MVVM + Unidirectional Data Flow (UDF) + Repository** architecture using Jetpack Compose and a lightweight manual dependency container (`AppContainer`) instantiated in `IncitusApp`.

### Architectural Characteristics
1. **Layers & Dependency Direction**:
   - **UI Layer** (`com.incitus.ui.*`, `MainActivity`) depends on `AppViewModel` (`StateFlow` observation via `collectAsStateWithLifecycle()`), `domain` immutable models/helpers (`WorkoutTiming`, `Workout`, `ShareCardRenderer`), and `WorkoutService` binder via `DisposableEffect`.
   - **Coordinator Layer** (`AppViewModel`) owns active `WorkoutEngine` and `AudioEngine` instances, orchestrates coroutine flows, and interacts only with `SettingsRepository`, `PlanRepository`, and `WorkoutRepository` interfaces plus `Application` context (`ExoAudioTrack`, `stopService`).
   - **Domain Layer** (`com.incitus.domain.*`) is predominantly pure Kotlin (`WorkoutEngine`, `WorkoutTiming`, `Workout`, `WorkoutModels`), except `ExoAudioTrack` (`Context` + Media3) in `AudioEngine.kt` and `ShareCardRenderer` (`Context` + `MediaStore` + `FileProvider`).
   - **Data Layer** (`com.incitus.data.*`) owns `AppDatabase` (Room SQLite), three DAOs, Repository implementations, and `SettingsRepository` (DataStore Preferences).
   - **Service Layer** (`WorkoutService`) handles persistent foreground notification updates and pause/resume intent round-tripping back to `MainActivity`.
2. **Global Singletons & State Ownership**:
   - `IncitusApp.container` (`AppContainer`) is the single process-wide dependency root holding `AppDatabase.get(context)` singleton and the three repositories (`Settings.kt` binds a singleton `DataStore` delegate on `Context`).
   - `AppViewModel` is activity-scoped (`by viewModels()` in `MainActivity`), meaning its `StateFlow`s (`state`, `settings`, `plans`, `history`, `activePlan`, `sessionPlan`, `lastShare`) survive configuration changes unless the process is killed (`MainActivity` also declares `android:configChanges="orientation|screenSize|screenLayout|keyboardHidden|uiMode"`).

### Diagram 1: Overall System Architecture

```mermaid
flowchart TD
    MA["MainActivity (IncitusRoot)"] -->|collectAsStateWithLifecycle / intents| VM["AppViewModel (Global UDF Coordinator)"]
    MA -->|renders active tab or overlay| UI["Compose Screens (Workout, History, PlanList, PlanEditor, Onboarding, Settings, ShareCard)"]
    MA -->|startForegroundService / bindService| SVC["WorkoutService (dataSync FGS)"]
    SVC -->|ACTION_TOGGLE_PAUSE PendingIntent| MA
    VM -->|creates & owns| WE["WorkoutEngine (MonotonicClock + CONFLATED wakeSignal)"]
    VM -->|creates & owns| AE["AudioEngine (Track A + Track B)"]
    AE -->|interface AudioTrack| EXO["ExoAudioTrack (Media3 ExoPlayer x2)"]
    VM -->|reads/writes preferences| SR["SettingsRepository (DataStore Preferences)"]
    VM -->|Plan CRUD & observe| PR["PlanRepositoryImpl (Room WorkoutPlanDao)"]
    VM -->|History record & observe| WR["WorkoutRepositoryImpl (Room WorkoutHistoryDao)"]
    APP["IncitusApp / AppContainer (Manual DI)"] -->|creates singletons| SR
    APP -->|creates singletons| PR
    APP -->|creates singletons| WR
    APP -->|seeds 17 rows on create| DB["AppDatabase (Room v1 SQLite)"]
    PR --> DB
    WR --> DB
    UI -->|offscreen GraphicsLayer capture| SCR["ShareCardRenderer (Cache / MediaStore / FileProvider)"]
```

### Diagram 2: Package Dependency Graph

```mermaid
flowchart LR
    APP_PKG["com.incitus (IncitusApp, MainActivity, AppViewModel)"] --> UI_PKG["com.incitus.ui.*"]
    APP_PKG --> DOM_PKG["com.incitus.domain.*"]
    APP_PKG --> DATA_PKG["com.incitus.data.*"]
    APP_PKG --> SVC_PKG["com.incitus.service"]
    SVC_PKG -->|PendingIntent target| APP_PKG
    UI_PKG --> DOM_PKG
    UI_PKG --> DATA_PKG
    UI_PKG -->|PlanEditorRoute references AppViewModel directly| APP_PKG
    DATA_PKG --> DOM_PKG
```

*(Note the observed upward dependency: [PlanEditorScreen.kt::PlanEditorRoute](#1421-source-file-incitus-androidappsrcmainjavacomincitusuiplaneditorscreenkt) directly accepts `AppViewModel`, unlike other screens that accept plain state + lambdas.)*

### Diagram 3: Application & Activity Initialization Sequence

```mermaid
sequenceDiagram
    participant OS as Android OS
    participant App as IncitusApp
    participant Container as AppContainer
    participant DB as AppDatabase
    participant Act as MainActivity
    participant VM as AppViewModel
    participant DS as SettingsRepository

    OS->>App: onCreate()
    App->>Container: AppContainer(applicationContext)
    Container->>DB: AppDatabase.get(context) (lazy builder)
    App->>App: seedExerciseDefs() (fire-and-forget IO coroutine)
    App->>DB: exerciseDefDao().count() == 0 -> upsertAll(17 rows)
    OS->>Act: onCreate(savedInstanceState)
    Act->>Act: enableEdgeToEdge() & handleIntent(intent)
    Act->>VM: viewModels() lazy init
    VM->>DS: collect settingsRepository.settings
    VM->>DB: collect planRepo.observePlans()
    VM->>DB: collect workoutRepo.observeHistory()
    VM->>VM: combine(preferredPlanId.distinctUntilChanged, _plans) -> _activePlan
    Act->>Act: Placeholder Surface while settings == null
    DS-->>VM: emit SettingsData
    VM-->>Act: settings != null -> IncitusTheme + IncitusRoot
```

### Diagram 4: Workout Runtime Component Relationships

```mermaid
flowchart TD
    UI["WorkoutScreen (IdleContent / ActiveContent)"] -->|onStart / onPause / onResume / onSkip / onStop| VM["AppViewModel"]
    VM -->|startSession / pause / resume / skip / reset| WE["WorkoutEngine"]
    WE -->|Flow emit every ~1s or immediate wakeSignal| VM
    VM -->|onTick / announceResume / stop / release| AE["AudioEngine"]
    WE -->|StateFlow WorkoutState| ROOT["MainActivity (IncitusRoot)"]
    ROOT -->|state.phase == PRE_START or EXERCISE or REST| KEEP["view.keepScreenOn = true"]
    ROOT -->|LaunchedEffect state, service, displayPlan| SVC["WorkoutService.update(title, text, paused)"]
    WE -->|phase == FINISHED| PERSIST["AppViewModel.persistCompletion() -> WorkoutRepository + ShareData"]
```

---

## 05. MODULE-LEVEL ARCHITECTURE

| Package / Area | Responsibility | Main Classes | Dependencies | Entry Points |
|---|---|---|---|---|
| `com.incitus` | App root, DI container, single Activity host, global UDF ViewModel | `IncitusApp`, `AppContainer`, `MainActivity`, `AppViewModel` | `domain`, `data`, `service`, `ui`, AndroidX Activity/Lifecycle | [IncitusApp](#141-source-file-incitus-androidappsrcmainjavacomincitusincitusappkt), [MainActivity](#142-source-file-incitus-androidappsrcmainjavacomincitusmainactivitykt), [AppViewModel](#143-source-file-incitus-androidappsrcmainjavacomincitusappviewmodelkt) |
| `com.incitus.domain` | Timing kernel, exercise catalog, timeline builder, audio cue scheduler, share renderer | `WorkoutEngine`, `WorkoutTiming`, `Workout`, `AudioEngine`, `ExoAudioTrack`, `ShareCardRenderer`, `WorkoutModels` | Kotlin stdlib, Coroutines, Media3 ExoPlayer, Android MediaStore/FileProvider | `WorkoutEngine.start()`, `AudioEngine.onTick()`, `WorkoutTiming.buildSchedule()`, `ShareCardRenderer` |
| `com.incitus.data` | Room entities/DAOs/DB, Repositories, `IdListCodec`, `DateFormats`, DataStore settings | `AppDatabase`, `WorkoutHistoryDao`, `WorkoutPlanDao`, `ExerciseDefDao`, `PlanRepositoryImpl`, `WorkoutRepositoryImpl`, `SettingsRepository` | Room `2.6.1`, DataStore `1.1.1`, `java.time`, `domain.Workout*` | `AppDatabase.get()`, `PlanRepositoryImpl`, `WorkoutRepositoryImpl`, `SettingsRepository` |
| `com.incitus.service` | `dataSync` foreground notification lifecycle & pause toggle action | `WorkoutService`, `WorkoutService.LocalBinder` | Android NotificationCompat, `MainActivity` | `WorkoutService.onStartCommand()`, `update()`, `finish()` |
| `com.incitus.ui` | Jetpack Compose screens, procedural share styling, theme, icons/haptics | `WorkoutScreen`, `HistoryScreen`, `HistoryDetailScreen`, `PlanListScreen`, `PlanEditorScreen`, `OnboardingScreen`, `SettingsScreen`, `ShareCardScreen`, `ShareCardStyle`, `Components`, `IncitusPalette`, `Theme` | Compose Material 3, Foundation, `sh.calvin.reorderable`, `domain`, `data.db`/`datastore` | Screen `@Composable` functions |

### Key Class Analyses

#### `AppViewModel` ([AppViewModel.kt](#143-source-file-incitus-androidappsrcmainjavacomincitusappviewmodelkt))
- **Responsibility**: Central state holder and command processor (`AndroidViewModel`), exposing 7 `StateFlow` properties (`state`, `settings`, `plans`, `history`, `activePlan`, `sessionPlan`, `lastShare`).
- **Public Methods**: `startWorkout()`, `pauseWorkout()`, `resumeWorkout()`, `togglePause()`, `stopWorkout()`, `skipPhase()`, `setColorTheme()`, `setUseDynamicColor()`, `setVibrationLevel()`, `setAudioEnabled()`, `setUseDarkTheme()`, `completeOnboarding()`, `selectPlan()`, `loadPlanForEdit()`, `createPlan()`, `savePlan()`, `deletePlan()`. `resolveActivePlan()` is `internal companion object`.
- **Internal State Ownership**: Mutable refs `engine`, `audio`, `collectJob`, `sessionStartedAt`.
- **Concurrency & Lifecycle**: `init` launches 4 infinite `viewModelScope` collectors. `startWorkout()` enforces synchronous re-entrancy protection (`inProgress || collectJob?.isActive == true`) and immediately snapshots `PRE_START` tick 0. `onCleared()` cancels `collectJob`, resets `engine`, releases `audio` (`ExoAudioTrack` players), and calls `app.stopService(Intent(app, WorkoutService::class.java))`.
- **Coupling Note**: Acts as a single "god ViewModel" bridging DataStore, Room, audio playback, workout state, and service termination; acceptable for a 28-file app, though growing screens would justify Feature ViewModels.

#### `MainActivity` / `IncitusRoot` ([MainActivity.kt](#142-source-file-incitus-androidappsrcmainjavacomincitusmainactivitykt))
- **Responsibility**: Single-activity edge-to-edge host, intent handling (`ACTION_TOGGLE_PAUSE`), `POST_NOTIFICATIONS` permission launcher (deferred until `!showOnboarding`), local tab/overlay state (`tab`, `showOnboarding`, `editorPlanId`, `detailDate`, `showShare`, `lastAutoShownShareSeed`), `view.keepScreenOn`, and `WorkoutService` bind/unbind lifecycle.
- **Coupling Note**: Mixes top-level UI navigation with Android `ServiceConnection` orchestration (`DisposableEffect(workoutRunning)`) and notification text formatting (`LaunchedEffect(state, service, workoutRunning, displayPlan)`).

#### `WorkoutEngine` ([WorkoutEngine.kt](#147-source-file-incitus-androidappsrcmainjavacomincitusdomainworkoutenginekt))
- **Responsibility**: Drift-free monotonic stopwatch mapping elapsed seconds to `WorkoutState`.
- **State & Locking**: Guards `anchorMs`, `pausedAccumMs`, `pauseStartedAtMs`, `isRunning`, `isPaused`, `isFinished` with `synchronized(lock)`, keeping `Flow.emit()` and `withTimeoutOrNull(sleepMs) { wakeSignal.receive() }` outside `lock`.

#### `AudioEngine` & `ExoAudioTrack` ([AudioEngine.kt](#148-source-file-incitus-androidappsrcmainjavacomincitusdomainaudioenginekt))
- **Responsibility**: Plays dual concurrent speech streams from `asset:///audio/*.ogg` using `USAGE_MEDIA` + `AUDIO_CONTENT_TYPE_SPEECH` with `handleAudioFocus = false`. Wraps `play`/`stop`/`release` in `runCatching`. `lastKey` deduplicates repeated ticks within the same second.

#### `WorkoutService` ([WorkoutService.kt](#1410-source-file-incitus-androidappsrcmainjavacomincitusserviceworkoutservicekt))
- **Responsibility**: Maintains foreground presence (`NOTIFICATION_ID = 1001`, channel `"incitus_workout"`, `IMPORTANCE_LOW`, silent). Enforces `START_NOT_STICKY`, self-stops on `intent == null`, deduplicates identical `(title, text, paused)` updates, suppresses updates after `finish()` (`finished = true`), and checks `POST_NOTIFICATIONS` on Android 13+.

#### UI Screens Coupling Notes
- [PlanEditorScreen.kt](#1421-source-file-incitus-androidappsrcmainjavacomincitusuiplaneditorscreenkt) mixes a ViewModel-coupled route composable (`PlanEditorRoute`) with a testable pure state-in/events-out `PlanEditorScreen`.
- [ShareCardScreen.kt](#1424-source-file-incitus-androidappsrcmainjavacomincitusuisharecardscreenkt) directly invokes Android `Context`, `MediaStore`, `Toast`, and `startActivity`, creating tight Android-platform coupling inside the Composable.

---

## 06. DATA ARCHITECTURE

INCITUS uses **local-only persistence** combining Room SQLite (`incitus.db`), Jetpack DataStore Preferences (`incitus_settings`), ephemeral PNG cache files (`cacheDir/shared/`), and MediaStore / public gallery exports (`Pictures/INCITUS/`).

### 6.1 Room Database Schema (`AppDatabase`, Version `1`)
Configured in [AppDatabase.kt](#1413-source-file-incitus-androidappsrcmainjavacomincitusdatadbappdatabasekt) with `exportSchema = true` and exported schema [1.json](#1436-source-file-incitus-androidappschemascomincitusdatadbappdatabase1json) (`identityHash = "05c9b302e465b0f5f931cd16e8e763a9"`). **No database migrations exist** (`version = 1`; `fallbackToDestructiveMigration` is NOT set).

| Table | Entity Class | Columns & Types | Primary Key | Ordering / Usage |
|---|---|---|---|---|
| `workout_history` | `WorkoutHistoryEntity` | `id` (INTEGER, auto), `date` (TEXT `yyyy-MM-dd`), `startedAt` (INTEGER epoch ms), `durationSec` (INTEGER), `completedAll` (INTEGER/Boolean), `noteText` (TEXT nullable) | `id` | `ORDER BY startedAt DESC` |
| `workout_plan` | `WorkoutPlanEntity` | `id` (INTEGER, auto), `planName` (TEXT), `exerciseIds` (TEXT JSON array `[1,2,...]`), `totalSec` (INTEGER), `updatedAt` (INTEGER epoch ms) | `id` | `ORDER BY updatedAt DESC` |
| `exercise_def` | `ExerciseDefEntity` | `id` (INTEGER), `chineseName` (TEXT), `englishName` (TEXT), `blockNo` (INTEGER), `durationSec` (INTEGER), `hasSideSwitch` (INTEGER/Boolean) | `id` (explicit) | Seeded once on `IncitusApp.onCreate()`; **never read at runtime by UI/engine** |

### 6.2 Entity Lifecycle Matrix

| Entity / Store | Created | Modified | Persisted | Retrieved | Deleted | Lifecycle Owner |
|---|---|---|---|---|---|---|
| `WorkoutHistoryEntity` | `AppViewModel.persistCompletion()` only when `tick.phase == FINISHED` | Not modified in UI | `WorkoutRepositoryImpl.recordCompletion()` -> `WorkoutHistoryDao.insert()` | `AppViewModel.init` via `observeHistory()` -> `HistoryScreen` & `HistoryDetailScreen` | `WorkoutRepository.delete(id)` / `clear()` exist in DAO/Repo; **unused in production UI** | Room `AppDatabase` + `WorkoutRepositoryImpl` |
| `WorkoutPlanEntity` | `PlanEditorRoute` -> `AppViewModel.savePlan(planId <= 0)` / `createPlan()` | `AppViewModel.savePlan(planId > 0)` calls `renamePlan()` + `updateExercises()` | `PlanRepositoryImpl` recomputes `totalSec` via `WorkoutTiming.totalDurationSec()` before Room `insert`/`update` | `AppViewModel.init` (`observePlans()`) & `PlanEditorRoute` (`loadPlanForEdit()`) | `PlanListScreen` confirm dialog -> `AppViewModel.deletePlan(id)` (resets `preferredPlanId = -1L` if currently selected) | Room `AppDatabase` + `PlanRepositoryImpl` |
| `ExerciseDefEntity` | `IncitusApp.seedExerciseDefs()` if `count() == 0` | `upsertAll` only on initial empty DB | `ExerciseDefDao.upsertAll(Workout.DEFAULT_EXERCISES)` | Only checked via `dao.count()` in `IncitusApp` & tested in `AppDatabaseIntegrationTest` | Never deleted in production | `IncitusApp` + Room `AppDatabase` |
| `SettingsData` | Default values (`colorTheme=0`, `useDynamicColor=false`, `vibrationLevel=2`, `audioEnabled=true`, `hasShownOnboarding=false`, `preferredPlanId=-1L`, `useDarkTheme=0`) | `AppViewModel` `set*`, `completeOnboarding()`, `selectPlan()` | `SettingsRepository.edit()` -> `incitus_settings` DataStore protobuf preferences file | `SettingsRepository.settings` Flow (`IOException` -> `emptyPreferences()`) | Cleared only on OS app data clear/uninstall | `SettingsRepository` |
| Cached Share PNGs | `ShareCardRenderer.saveToCache()` (`GraphicsLayer` -> PNG) | Never | `context.cacheDir/shared/incitus_YYYYMMDD_HHmmss.png` | `FileProvider` URI passed to `Intent.ACTION_SEND` | `pruneOldCacheFiles()` deletes oldest beyond `MAX_CACHED_FILES = 5` (keeps newest 4 before writing 5th) | `ShareCardRenderer` |

### 6.3 Data-Flow Diagram

```mermaid
flowchart LR
    USR["User Actions"] -->|Edit/Save Plan| VM["AppViewModel"]
    VM -->|encode IDs + recompute totalSec| PR["PlanRepositoryImpl"]
    PR --> DAO_P["WorkoutPlanDao (incitus.db)"]
    DAO_P -->|Flow List WorkoutPlanEntity| VM
    USR -->|Complete 100% Workout| VM
    VM -->|recordCompletion| WR["WorkoutRepositoryImpl"]
    WR --> DAO_H["WorkoutHistoryDao (incitus.db)"]
    DAO_H -->|Flow List WorkoutHistoryEntity| VM
    USR -->|Select Theme/Audio/Plan| VM
    VM -->|Preferences.edit| DSR["SettingsRepository (incitus_settings)"]
    DSR -->|Flow SettingsData + IOException catch| VM
    VM -->|combine preferredPlanId, _plans| ACT["_activePlan (locked into _sessionPlan on Start)"]
```

### 6.4 Backup, Restore & Integrity Gaps Observed
- **Backup Rules**: [backup_rules.xml](#1441-source-file-incitus-androidappsrcmainresxmlbackup_rulesxml) and [data_extraction_rules.xml](#1442-source-file-incitus-androidappsrcmainresxmldata_extraction_rulesxml) include `<include domain="database" path="." />`, `<include domain="file" path="datastore/" />`, and `<include domain="sharedpref" path="." />`.
- **Non-Atomic Plan Update**: `AppViewModel.savePlan()` (`AppViewModel.kt:L259-L263`) executes `planRepo.renamePlan(planId, name)` and `planRepo.updateExercises(planId, exerciseIds)` sequentially without a `@Transaction` wrapper; an interruption between the two writes can leave an updated name with old exercises.
- **No Room Foreign Keys & Unused Seed Table**: `WorkoutPlanEntity.exerciseIds` stores a JSON integer string (`"[1,2,...]"`) rather than normalized join rows, and `Workout.fromIds()` silently drops unknown IDs. `exercise_def` is seeded in `IncitusApp` (`IncitusApp.kt:L40-L61`) while runtime exercise metadata always comes from static `Workout.DEFAULT_EXERCISES`.

---

## 07. BUSINESS WORKFLOWS AND EXECUTION PATHS

### Workflow 1: Cold Start & Onboarding (`Fully implemented`)
1. **Trigger**: Android launches `IncitusApp` then `MainActivity`.
2. **Path**: `IncitusApp::onCreate()` -> `AppContainer` creation & `seedExerciseDefs()` -> `MainActivity::onCreate()` -> `vm.settings.collectAsStateWithLifecycle()` -> placeholder `Surface` while `settings == null` -> `IncitusTheme` + `IncitusRoot()` -> if `!settings.hasShownOnboarding`, overlay `OnboardingScreen`.
3. **Completion**: User swipes/taps `"下一页"` across 5 pages or taps `"跳过"` / `"开始训练"` -> `vm.completeOnboarding()` -> `SettingsRepository::setHasShownOnboarding(true)` -> `showOnboarding = false` -> `LaunchedEffect(showOnboarding)` calls `requestNotificationPermission()` (Android 13+).

### Workflow 2: HIIT Workout Session Lifecycle (`Fully implemented`)

```mermaid
sequenceDiagram
    participant U as User
    participant WS as WorkoutScreen
    participant MA as MainActivity (IncitusRoot)
    participant VM as AppViewModel
    participant WE as WorkoutEngine
    participant AE as AudioEngine
    participant SVC as WorkoutService
    participant DB as WorkoutRepository

    U->>WS: Tap "开始训练"
    WS->>VM: startWorkout()
    VM->>VM: guard inProgress || collectJob.isActive
    VM->>WE: new WorkoutEngine(plan) & startSession() (sync)
    VM->>VM: _state = snapshot(), _sessionPlan = plan
    VM->>MA: workoutRunning becomes true
    MA->>SVC: startForegroundService & bindService
    VM->>WE: viewModelScope.launch { newEngine.start().collect }
    loop Every ~1s or immediate wakeSignal
        WE-->>VM: emit WorkoutState
        VM->>AE: onTick(tick)
        VM-->>MA: state update -> svc.update(title, text, paused)
        VM-->>WS: render exercise WebP, countdown, 15s side-switch flash/haptic
    end
    alt User taps Pause / Resume / Skip / Cancel
        U->>WS: Pause or Notification ACTION_TOGGLE_PAUSE
        VM->>WE: pause() / resume() + wakeSignal
        VM->>AE: stop() / announceResume()
        U->>WS: Cancel -> Confirm Dialog ("放弃") -> stopWorkout()
        VM->>WE: reset() (NO history written)
        VM->>AE: release()
        MA->>SVC: onDispose -> svc.finish() & stopService()
    else Natural Completion (totalElapsed >= totalDurationSec)
        WE-->>VM: emit phase=FINISHED
        VM->>DB: persistCompletion() -> recordCompletion()
        VM->>VM: _lastShare = ShareData(styleSeed)
        MA->>WS: showShare = true (auto once per styleSeed) & svc.finish()
    end
```

- **Exact Call Chain**: `WorkoutScreen.IdleContent` `onStart` -> `AppViewModel::startWorkout()` -> `WorkoutEngine::startSession()` & `start()` -> `AudioEngine::onTick()` -> `ExoAudioTrack::play()` -> `AppViewModel::persistCompletion()` -> `WorkoutRepositoryImpl::recordCompletion()` -> `WorkoutHistoryDao::insert()`.

### Workflow 3: Custom Plan CRUD & Live Active Plan Sync (`Fully implemented`)
- **Path**: `PlanListScreen` FAB (`editorPlanId = -1L`) or menu `"编辑计划"` (`editorPlanId = plan.id`) -> `PlanEditorRoute` (`vm.loadPlanForEdit(planId)`) -> `PlanEditorScreen` (drag reorder updates `encodedIds`, swipe `EndToStart` removes item, `"重命名"` dialog updates `name`, `"添加动作"` appends missing IDs) -> `"保存"` (`canSave = items.isNotEmpty() && !isSaving`) -> `AppViewModel::savePlan()` -> `PlanRepositoryImpl::createPlan()` or `renamePlan()` + `updateExercises()` -> `AppViewModel` `combine(_settings.preferredPlanId, _plans)` -> updates `_activePlan` immediately for idle UI while `_sessionPlan` shields any in-progress session.

### Workflow 4: Share Card Capture, Gallery Save & System Share (`Fully implemented`)
- **Path**: `ShareCardScreen` captures `ShareCardContent` using `graphicsLayer.record { drawContent() }`:
  - `"保存到本地"`: On `< API 29`, checks/requests `WRITE_EXTERNAL_STORAGE`; on `API 29+`, directly triggers `LaunchedEffect(saveSignal)` -> `ShareCardRenderer::saveToGallery()` -> inserts `MediaStore` row with `IS_PENDING = 1`, writes PNG, clears `IS_PENDING = 0` (or `resolver.delete(uri)` on failure).
  - `"分享到微信"`: `graphicsLayer.toImageBitmap().asAndroidBitmap()` -> `ShareCardRenderer::saveToCache()` (`pruneOldCacheFiles()` keeps max 5 PNGs in `cacheDir/shared/`) -> `FileProvider.getUriForFile()` -> `buildShareIntent()` (sets both `EXTRA_STREAM` and `ClipData` with `FLAG_GRANT_READ_URI_PERMISSION`) -> `context.startActivity(...)`.

### Workflow 5: History Calendar, Streak & Per-Day Detail (`Fully implemented`; Delete/Notes `Partially implemented`)
- **Path**: `AppViewModel.history` -> `HistoryScreen` parses `yyyy-MM-dd` dates, aggregates `totalMinutes` & `computeStreak(trainedDates, today)` (counts backward from `today` or `today.minusDays(1)`), highlights calendar cells, and navigates `onOpenDetail(date)` -> `HistoryDetailScreen`.
- **Gap**: `WorkoutRepository.delete(id)` and `WorkoutHistoryEntity.noteText` exist in the repository/entity layers and `HistoryDetailScreen` displays `noteText` if non-null, **but no UI exists to delete records or create/edit notes** (tracked in Issue #5).

---

## 08. SECURITY ARCHITECTURE

Because INCITUS is an offline, personal, zero-account, zero-network Android app, **most enterprise security controls (authentication, session tokens, network TLS, encryption at rest) are intentionally absent**, which still creates specific local-device attack/exposure surfaces worth documenting accurately.

| Security Domain | Status | Evidence & Exact Implementation | Assessment / Gaps |
|---|---|---|---|
| Network Communication | Absent (Offline) | No `INTERNET` permission in `AndroidManifest.xml:L4-L12`; no HTTP client libraries in `app/build.gradle.kts` | Zero network attack surface; ExoPlayer loads strictly `asset:///audio/*.ogg` (`AudioEngine.kt:L47`). |
| Authentication / Biometric / App Lock | Not Implemented | Zero auth code, `BiometricPrompt`, or keyguard lock checks | Appropriate for single-user fitness timer; anyone with unlocked physical device access sees workout history/plans. |
| Encryption at Rest / Android Keystore | Not Implemented | Standard unencrypted Room (`AppDatabase.kt:L27`) and DataStore Preferences (`Settings.kt:L41`) | Local history/settings are plaintext in app-private storage (`data/data/com.incitus`). |
| Exported Components | Protected (`exported="false"`) | `MainActivity` is the sole `exported="true"` launcher entry (`AndroidManifest.xml:L27`); `WorkoutService` (`L40`) and `FileProvider` (`L46`) explicitly declare `android:exported="false"` | Prevents external apps from starting `WorkoutService` directly or querying `FileProvider` without temporary URI grant. |
| FileProvider & URI Grant Propagation | Implemented | `file_paths.xml:L3` scopes sharing strictly to `cacheDir/shared/`; `ShareCardRenderer::buildShareIntent()` (`L172-L183`) sets `ClipData.newUri` + `FLAG_GRANT_READ_URI_PERMISSION` | Properly avoids exposing broader app files (`filesDir`/`databases/`) and avoids `Permission Denial` across OEM Sharesheets. |
| Android Backup Protection | Unencrypted (`allowBackup="true"`) | `AndroidManifest.xml:L16-L18`, `backup_rules.xml`, `data_extraction_rules.xml` back up `database`, `datastore/`, and `sharedpref` | Cloud/D2D backups copy plaintext workout history/plans; non-sensitive workout metadata only, no credentials. |
| Runtime & Manifest Permissions | Least Privilege (1 minor unused permission) | `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`, `POST_NOTIFICATIONS` (checked at runtime in `MainActivity.kt:L139-L149` and `WorkoutService.kt:L84-L93`), `VIBRATE`, `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion="28"`), and `WAKE_LOCK` (`L8`) | `WAKE_LOCK` permission is declared in `AndroidManifest.xml:L8`, while screen keep-awake actually uses `view.keepScreenOn` (`MainActivity.kt:L200`) rather than `PowerManager.WakeLock` — `WAKE_LOCK` is unused. |
| Signing & Secret Hygiene | Isolated | `.gitignore:L15-L24` ignores `keystore/`, `keystore.properties`, `*.jks`, `*.keystore`, `*.apk`, `*.aab`; `app/build.gradle.kts:L10-L39,L54-L56` conditionally applies release signing only when `keystore.properties` exists | Safe against accidental credential commits; CI builds unsigned release APKs. |
| Logging | Minimal / Safe | Production Kotlin code contains zero `android.util.Log` calls printing user data or secrets | Clean against sensitive data leakage into `logcat`. |

---

## 09. BACKGROUND PROCESSING AND CONCURRENCY

### 9.1 Threading & Async Architecture
- **Workout Timing Loop** (`WorkoutEngine.kt:L213-L253`): Cold `Flow<WorkoutState>` runs inside `AppViewModel.viewModelScope` (Main dispatcher by default). Inside `while(true)`, it enters `synchronized(lock)` briefly to compute `WorkoutState` + `sleepMs` (next whole-second boundary `16L..1000L` while running, `200L` while paused), exits `lock`, emits `state`, and suspends in `withTimeoutOrNull(sleepMs) { wakeSignal.receive() }`.
- **Synchronization Guarantees & Subtle Edge Cases**:
  - `lock` protects `anchorMs`, `pausedAccumMs`, `pauseStartedAtMs`, `isRunning`, `isPaused`, `isFinished`.
  - `wakeSignal` uses `Channel<Unit>(Channel.CONFLATED)`: rapid `pause()`/`resume()`/`skip()` calls coalesce to 1 wakeup signal cleanly without blocking callers inside `synchronized(lock)`.
  - **Observed Minor Edge Case**: `startSession()` (`WorkoutEngine.kt:L146`) and `reset()` (`L200`) drain `wakeSignal.tryReceive()` inside `lock`. While safe, `pause()`, `resume()`, and `skip()` send `wakeSignal.trySend(Unit)` immediately *after* releasing `lock`, avoiding lock contention.
- **ExoPlayer Threading** (`AudioEngine.kt:L22-L61`): `ExoPlayer` requires access from its creator Looper thread (Main thread via `viewModelScope` in `AppViewModel`). Calls from non-main threads would throw `IllegalStateException`, though `runCatching` currently catches exceptions silently if violated.
- **Background I/O** (`IncitusApp.kt:L41-L60`, `ShareCardRenderer.kt:L72,L106`):
  - `IncitusApp.seedExerciseDefs()` launches an un-awaited `CoroutineScope(SupervisorJob() + Dispatchers.IO)` fire-and-forget job on `Application.onCreate()`.
  - `ShareCardRenderer.saveToCache()` and `saveToGallery()` switch cleanly to `Dispatchers.IO`.
- **ViewModel Re-entrancy Protection** (`AppViewModel.kt:L117-L147`):
  - `if (inProgress || collectJob?.isActive == true) return` plus synchronous `newEngine.startSession(); _state.value = newEngine.snapshot()` prevents duplicate workout engines on rapid double-taps before `viewModelScope.launch` executes its first tick.

### 9.2 Foreground Service Lifecycle & Process Death
- **Manifest Declaration** ([AndroidManifest.xml:L38-L41](#1429-source-file-incitus-androidappsrcmainandroidmanifestxml)): `<service android:name=".service.WorkoutService" android:exported="false" android:foregroundServiceType="dataSync" />`.
- **Binding Lifecycle** ([MainActivity.kt:L227-L255](#142-source-file-incitus-androidappsrcmainjavacomincitusmainactivitykt)): `DisposableEffect(workoutRunning)` starts/binds `WorkoutService` when `phase` is `PRE_START`/`EXERCISE`/`REST`. Inside `onDispose`, `if (!latestRunning)` ensures configuration changes (where `workoutRunning` stays `true`) unbind without killing the service, while leaving active state (`stopWorkout()` or `FINISHED`) triggers `service?.finish()` + `context.stopService(intent)`.
- **Android 12/14+ FGS Edge Case to Review**:
  1. `startForegroundService(context, intent)` (`MainActivity.kt:L232`) triggers `WorkoutService.onStartCommand()`, which calls `startForeground(..., FOREGROUND_SERVICE_TYPE_DATA_SYNC)` (`WorkoutService.kt:L115-L129`).
  2. Look closely at `WorkoutService.finish()` (`WorkoutService.kt:L98-L113`) vs `onStartCommand()`: `WorkoutService` properly avoids `START_STICKY` (`START_NOT_STICKY` on lines `56, 69`, and stops itself when `intent == null`), preventing zombie OS restarts after process death.
  3. **Process Death Recovery**: Because `MainActivity` holds `configChanges="orientation|screenSize|screenLayout|keyboardHidden|uiMode"`, configuration changes typically do not destroy `MainActivity`; however, on full **OS process death** (`Application` kill), `WorkoutEngine` state is **ephemeral in memory** (not saved to `SavedStateHandle`/Room), so an interrupted workout resets to `IDLE` cleanly without corrupting history.
  4. **Battery Optimization / Doze**: `foregroundServiceType="dataSync"` (Android 14+ requires foreground services to declare valid types; `dataSync` has a 6-hour OS runtime limit per 24h on Android 15+, far above INCITUS's ~13-minute sessions). Doze/OEM battery savers can throttle background timers when screen is off unless exempted on physical devices (untested on physical OEM hardware, Issue #1).

---

## 10. ERROR HANDLING AND RELIABILITY

### Implemented Safeguards
1. **DataStore Read Corruption Recovery** ([Settings.kt:L57-L60](#1416-source-file-incitus-androidappsrcmainjavacomincitusdatadatastoresettingskt)): `.catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }` safely falls back to defaults instead of crashing on corrupted/unreadable preferences disk reads.
2. **Audio Playback Isolation** ([AudioEngine.kt:L44-L60,L165-L184](#148-source-file-incitus-androidappsrcmainjavacomincitusdomainaudioenginekt)): Both `ExoAudioTrack` and `AudioEngine` wrap `play`, `stop`, `release` in `runCatching`, keeping the timer loop alive even if an `.ogg` asset or codec fails.
3. **MediaStore Pending-Row Cleanup** ([ShareCardRenderer.kt:L121-L138](#149-source-file-incitus-androidappsrcmainjavacomincitusdomainsharecardrendererkt)): Inserts gallery row with `IS_PENDING = 1`, deletes the orphaned `MediaStore` URI if writing `Bitmap` fails (`L130-L133`), and clears `IS_PENDING = 0` only on success.
4. **Locale-Independent Formatting** (`WorkoutTiming.kt:L102`, `WorkoutRepository.kt:L71`, `HistoryDetailScreen.kt:L186`): Uses `Locale.US` so Arabic/Persian system locales do not break `MM:SS`, `HH:mm`, or percentage displays.
5. **Double-Action Guards**: `AppViewModel.startWorkout()` re-entrancy guard, `PlanEditorScreen` `isSaving` guard (`PlanEditorScreen.kt:L183-L195`), and `ShareCardScreen` `busy = isSaving || isSharing` guard (`ShareCardScreen.kt:L92,L190,L237`).

### Identified Failure Scenarios & Reliability Gaps
1. **Uncaught Room & DataStore Write Exceptions (`AppViewModel.kt`)**:
   - `AppViewModel.persistCompletion()` (`L205-L219`), `savePlan()` (`L259-L269`), `deletePlan()` (`L271-L278`), and all `SettingsRepository.set*()` coroutines run in `viewModelScope.launch` without `try/catch` or `CoroutineExceptionHandler`. A disk-full `SQLiteFullException` or `IOException` during write will crash the process or leave `PlanEditorScreen` stuck with `isSaving = true`.
2. **Same-Second Filename Collision in `ShareCardRenderer` (`ShareCardRenderer.kt:L75,L107`)**:
   - Both `saveToCache` and `saveToGallery` format timestamps to 1-second granularity (`yyyyMMdd_HHmmss`). Two rapid saves within the same second overwrite `cacheDir/shared/incitus_<stamp>.png` or collide on `DISPLAY_NAME`.
3. **Silent `runCatching` Swallowing Without Diagnostics (`WorkoutService.kt`, `IncitusApp.kt`, `AudioEngine.kt`)**:
   - `WorkoutService.startForegroundCompat()` (`L117-L128`) wraps `startForeground()` in `runCatching` with no logging/error recovery; on Android 12+ if `ForegroundServiceStartNotAllowedException` occurs in background, `foregroundStarted` stays `false` silently and `startForeground` is never satisfied before the OS timeout kills the app.
4. **Potential `today` Date Staleness in `HistoryScreen.kt` (`HistoryScreen.kt:L70,L386`)**:
   - `val today = remember(history) { LocalDate.now() }` does not refresh if the app stays open across midnight without `history` changing, potentially causing `isToday` or `computeStreak()` to lag by 1 day until tab recreation/workout completion.
5. **No Global UncaughtExceptionHandler / Crash Reporting**: Consistent with the offline zero-network design (`AndroidManifest.xml`), no Crashlytics/Sentry or local crash log file is installed.

---

## 11. BUILD CONFIGURATION AND DEPENDENCIES

- **Build Wrapper**: Gradle `8.9` (`gradle-wrapper.properties`, `SHA` verified via distribution URL), AGP `8.7.3`, Kotlin `2.0.20`, Compose Compiler Gradle plugin `2.0.20`, KSP `2.0.20-1.0.25`.
- **Android SDK & Versioning** (`INCITUS-Android/app/build.gradle.kts:L15-L28`):
  - `applicationId = "com.incitus"` (`debug` appends `applicationIdSuffix = ".debug"`, `versionNameSuffix = "-debug"`)
  - `minSdk = 26`, `targetSdk = 35`, `compileSdk = 35`
  - `versionCode = 310`, `versionName = "3.1"`
  - `resourceConfigurations += listOf("zh", "en")`
- **Build Variants & Release Optimization**:
  - `debug`: unminified (`isMinifyEnabled = false`), includes `ui-tooling` and `ui-test-manifest`.
  - `release`: enables `isMinifyEnabled = true` and `isShrinkResources = true` with `proguard-android-optimize.txt` + `proguard-rules.pro`.
- **Signing Strategy**:
  - `app/build.gradle.kts:L10-L39,L54-L56` loads `INCITUS-Android/keystore.properties` only if present. On CI or clean clones where `keystore.properties` does not exist, `assembleRelease` emits `app-release-unsigned.apk`.
  - `keystore.properties` and `keystore/*.jks` are excluded via `.gitignore`; `keystore.properties.example` provides the template.
- **Static Analysis & Quality Gates**:
  - `lint { abortOnError = true; checkReleaseBuilds = true }` (`app/build.gradle.kts:L88-L91`).
  - `INCITUS-Android/build.sh` defaults unconditionally to `./gradlew`, validates JDK 17+ (`java_major >= 17`, including macOS `/usr/libexec/java_home -v 17 -F`), verifies `ANDROID_HOME` / `ANDROID_SDK_ROOT` / `local.properties`, and supports `debug`, `release`, `test`, `lint`, `all`.
- **CI/CD Workflow** (`.github/workflows/android-ci.yml`):
  - Triggers: `push` (`main`, `refactor/**`, `fix/**`, `feature/**`), `pull_request` (`main`), `workflow_dispatch`.
  - `permissions: { contents: read }` and branch `concurrency` (`cancel-in-progress: true`).
  - Job 1 (`build-and-verify`): `testDebugUnitTest`, `lintDebug`, `assembleDebug`, `assembleRelease` + artifact upload.
  - Job 2 (`instrumented-tests`): runs on PR / `main` / `workflow_dispatch`; frees runner disk, configures `/dev/kvm`, runs `connectedDebugAndroidTest` via `reactivecircus/android-emulator-runner@v2` (`api-level: 34`, `target: aosp_atd`, `arch: x86_64`, `profile: Galaxy Nexus`, `swiftshader_indirect`), uploads connected test reports.

*Full contents of all build, manifest, ProGuard, CI, and schema files are embedded in Section 14 (`SRC-029`..`SRC-040`).*

---

## 12. BUILD AND TEST EVIDENCE

### 12.1 Live Execution During This Review Package Generation (`2026-12-01`)

| Command | Execution Status | Result | Notes |
|---|---|---|---|
| `./build.sh all` (runs `testDebugUnitTest`, `lintDebug`, `assembleDebug`, `assembleRelease`) | **PASSED** | `BUILD SUCCESSFUL in 18s` (106 tasks: 52 executed, 52 from cache, 2 up-to-date) | Executed in `<repo-root>/INCITUS-Android` on commit `5950ac1` after directory move. Produced `app-debug.apk` (`14M`) & signed `app-release.apk` (`3.2M` using gitignored local `keystore.properties`). |
| `testDebugUnitTest` (via `./build.sh all`) | **PASSED** | **58 / 58 passed** (`0 skipped`, `0 failures`, `0 errors`) | Parsed from `TEST-*.xml`: `PlanRepositoryTest` (10), `AudioEngineTest` (15), `WorkoutEngineTest` (27), `WorkoutFormattingAndStreakTest` (6). Pure JVM unit tests with fakes. |
| `lintDebug` (via `./build.sh all`) | **PASSED** | **0 errors**, **21 warnings** (`abortOnError = true`) | Parsed from `lint-results-debug.xml`: `OldTargetApi` (1), `GradleDependency` (16), `ObsoleteSdkInt` (1), `UnusedResources` (`ic_launcher_monochrome.xml`, 1), `MonochromeLauncherIcon` (2). |
| `adb devices` + `./gradlew connectedDebugAndroidTest` | **NOT EXECUTED** | `List of devices attached` (empty) | No physical device or emulator attached in this live pass; therefore instrumented tests were **not re-run locally on 2026-12-01**. |
| `git status --short` (before generating `CLAUDE_CODE_REVIEW.md`) | **PASSED** | Empty output (clean tree at `5950ac1`) | Confirmed zero uncommitted changes before generating this file. |
| Code coverage (`JaCoCo` / `kover`) | **NOT AVAILABLE / NOT MEASURED** | `NOT MEASURED` | No coverage plugin or report is configured in Gradle. |

### 12.2 Prior Verified Evidence for Current Commit `5950ac1` (Historical Snapshot, External to Current Run)

- **GitHub Actions CI Run `#46332630978`** (`pull_request`, head commit `5950ac102ec35db9a9ab3157864b8ae5d831682d`, executed `2026-11-30`):
  - `build-and-verify` (Job `141565720577`): `success` (`7m31s`), zero Node 20 / `setup-java@v4` deprecation warnings.
  - `instrumented-tests` (Job `141565720841`): `success` (`8m54s`), `Finished 11 tests on emulator-5554 - 14` (`API 34 aosp_atd`, 4 Room + 7 Compose UI tests).
- **Local Emulator Run Prior to Directory Move** (`Medium_Phone_API_37.0(AVD) - 17`, prior commit `e09fceb` -> identical Kotlin/test code verified at `451bdb0`/`5950ac1`): **11 / 11 passed** (`AppDatabaseIntegrationTest` 4 + `IncitusUiTest` 7).
- **Physical Android Hardware Execution**: **NOT EXECUTED / NOT VERIFIED** (tracked in GitHub Issue #1).

---

## 13. KNOWN ISSUES AND TECHNICAL RISKS

Issues listed below are objectively grounded in the current inspected source code (Sections 14–15).

### 13.1 Issue & Risk Matrix

| ID | Category | Issue | Affected Source | Severity | Evidence | Potential Impact |
|---|---|---|---|---|---|---|
| ISS-01 | Confirmed Gap | No physical-device testing performed | System-wide (`AudioEngine`, `Haptics`, `WorkoutService`, `ShareCardRenderer`) | **High** | Only emulator (`API 34`/`API 37`) & JVM tests executed (`Section 12`) | Real Bluetooth audio routing, physical vibrator amplitude, OEM FGS kill policies, and system gallery/WeChat sharesheet remain unverified. |
| ISS-02 | Confirmed Defect / Reliability Gap | Unhandled coroutine write exceptions in `AppViewModel` | [AppViewModel.kt:L205-L278](#143-source-file-incitus-androidappsrcmainjavacomincitusappviewmodelkt) | **Medium** | `persistCompletion`, `savePlan`, `deletePlan`, and `set*` call Room/DataStore inside `viewModelScope.launch` without `try/catch` or failure callback; `PlanEditorScreen` `isSaving` (`L192`) is never reset on save failure | Storage errors (`SQLiteFullException`, `IOException`) can crash the app or permanently disable the `"保存"` button on that editor session. |
| ISS-03 | Confirmed Defect / Data Integrity | Non-transactional multi-step plan update in `savePlan` | [AppViewModel.kt:L259-L263](#143-source-file-incitus-androidappsrcmainjavacomincitusappviewmodelkt) | **Medium** | Calls `planRepo.renamePlan(planId, name)` then `planRepo.updateExercises(planId, exerciseIds)` sequentially without `@Transaction` | App kill or exception between calls leaves renamed plan with old exercise list (and triggers two intermediate `_plans` emissions). |
| ISS-04 | Confirmed Architectural / Reliability Gap | `startForegroundCompat` swallows exceptions silently via `runCatching` | [WorkoutService.kt:L115-L129](#1410-source-file-incitus-androidappsrcmainjavacomincitusserviceworkoutservicekt) | **Medium** | `runCatching { startForeground(...) }` drops errors silently; Android 12+ background FGS restriction or missing foreground guarantee fails silently | OS throws `ForegroundServiceDidNotStartInTimeException` 5–10s later or drops service silently. |
| ISS-05 | Confirmed Maintainability / Dead Code | `exercise_def` Room table populated but never queried | [IncitusApp.kt:L40-L61](#141-source-file-incitus-androidappsrcmainjavacomincitusincitusappkt), `Daos.kt:L66-L76` | **Low** | `IncitusApp` inserts 17 rows into `exercise_def`; runtime code always uses static `Workout.DEFAULT_EXERCISES` | Misleading schema complexity and wasted startup DB write if `exercise_def` is never synchronized with catalog updates. |
| ISS-06 | Confirmed Unused Permission / Lint | Unused `WAKE_LOCK` permission + 21 Lint warnings | `AndroidManifest.xml:L8`, `app/build.gradle.kts`, `ic_launcher_monochrome.xml` | **Low** | Manifest declares `WAKE_LOCK` while screen stays on via `view.keepScreenOn` (`MainActivity.kt:L200`); `lintDebug` reports 21 warnings | Extra manifest permission surface and obsolete `ic_launcher_monochrome.xml` resource. |
| ISS-07 | Potential Defect | Same-second `ShareCardRenderer` cache/gallery filename collision | [ShareCardRenderer.kt:L75,L107](#149-source-file-incitus-androidappsrcmainjavacomincitusdomainsharecardrendererkt) | **Low** | Uses `yyyyMMdd_HHmmss` (`SimpleDateFormat`) without milliseconds/UUID suffix | Two share/save operations within the same second collide on filename. |
| ISS-08 | Potential Defect | Stale `today` across midnight in `HistoryScreen` + `AppDatabase.Companion` unclosed DB in instrumentation vs production singleton | [HistoryScreen.kt:L70](#1418-source-file-incitus-androidappsrcmainjavacomincitusuihistoryscreenkt) | **Low** | `val today = remember(history) { LocalDate.now() }` only recomputes when `history` list changes | Day highlight and `computeStreak()` stay on yesterday if app stays open past 00:00 without completing a workout. |
| ISS-09 | Architectural / Coupling | `AppViewModel` god-coordinator & `PlanEditorRoute` direct `AppViewModel` dependency | `AppViewModel.kt`, `MainActivity.kt`, `PlanEditorScreen.kt:L74-L112` | **Informational** | All state + service/ExoPlayer/DB orchestration sits in one ViewModel; `PlanEditorRoute` takes `AppViewModel` directly | Increases coupling for full-screen navigation tests. |
| ISS-10 | Missing Tests | Untested modules/flows in current suite | `ShareCardRenderer.kt`, `Settings.kt`, `WorkoutService.kt`, `MainActivity.kt`, `HistoryScreen.kt`, `HistoryDetailScreen.kt`, `PlanListScreen.kt`, `ShareCardScreen.kt` | **Medium** | No automated tests for `DataStore` `IOException` fallback, `MediaStore` cleanup, `WorkoutService` notification state machine, or 4 UI screens | Regressions in backup, gallery sharing, notification lifecycle, and history/plan-list UI rely on manual QA. |
| ISS-11 | Potential Flake on Dirty Hosts | Shared emulator window-focus interference during Compose UI tests | `IncitusUiTest.kt` | **Informational** | Observed on `API 37` shared emulator when background app `com.volare.probe` took window focus, triggering `No compose hierarchies found`; clean `aosp_atd` CI passed `11/11` | Instrumented UI tests must run without foreground-stealing third-party apps. |

---

## 14. COMPLETE PRODUCTION SOURCE CODE

All **28 first-party production Kotlin files** (`SRC-001`..`SRC-028`) and **25 configuration/build/schema/CI/XML files** (`SRC-029`..`SRC-053`) are embedded **100% verbatim** from disk without truncation, omission, or reformatting.

### 14.1 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/IncitusApp.kt

| Attribute | Value |
|---|---|
| ID | `SRC-001` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/IncitusApp.kt` |
| Module | :app (Application / DI) |
| Responsibility | Application subclass, manual AppContainer DI, background exercise_def Room seeding |
| Original LOC | 62 |
| Byte Size | 2232 |
| SHA-256 | `c095b0133d14b1b7ad3471a292cda66cacab7b4835e45b8fb076cb24210e9cc6` |
| Inclusion Status | `FULL` |
| Important Dependencies | android.app.Application, AppDatabase, SettingsRepository, PlanRepositoryImpl, WorkoutRepositoryImpl, Workout |
| Important Callers | Android OS manifest entry, AppViewModel |

**Source Code:**

```kotlin
package com.incitus

import android.app.Application
import android.content.Context
import com.incitus.data.db.AppDatabase
import com.incitus.data.db.ExerciseDefEntity
import com.incitus.data.datastore.SettingsRepository
import com.incitus.data.repo.PlanRepository
import com.incitus.data.repo.PlanRepositoryImpl
import com.incitus.data.repo.WorkoutRepository
import com.incitus.data.repo.WorkoutRepositoryImpl
import com.incitus.domain.Workout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 轻量手工依赖容器。个人自用项目不引入 Hilt,避免额外的编译期成本。
 */
class AppContainer(context: Context) {
    val database: AppDatabase = AppDatabase.get(context)
    val settingsRepository: SettingsRepository = SettingsRepository(context)
    val workoutRepository: WorkoutRepository = WorkoutRepositoryImpl(database.historyDao())
    val planRepository: PlanRepository = PlanRepositoryImpl(database.planDao())
}

class IncitusApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        seedExerciseDefs()
    }

    /** exercise_def 表首次创建时写入内置 17 条动作定义(§9.3)。 */
    private fun seedExerciseDefs() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            runCatching {
                val dao = container.database.exerciseDefDao()
                if (dao.count() == 0) {
                    dao.upsertAll(
                        Workout.DEFAULT_EXERCISES.map {
                            ExerciseDefEntity(
                                id = it.id,
                                chineseName = it.chineseName,
                                englishName = it.englishName,
                                blockNo = it.blockNo,
                                durationSec = it.durationSec,
                                hasSideSwitch = it.hasSideSwitch
                            )
                        }
                    )
                }
            }
        }
    }
}
```

### 14.2 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/MainActivity.kt

| Attribute | Value |
|---|---|
| ID | `SRC-002` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/MainActivity.kt` |
| Module | :app (Activity / Navigation Host) |
| Responsibility | Single-Activity Compose host, Edge-to-Edge, onboarding-gated POST_NOTIFICATIONS, tab/overlay routing, WorkoutService binding & keepScreenOn |
| Original LOC | 388 |
| Byte Size | 15464 |
| SHA-256 | `6e795140c4dee65ac1f1bb25241ed6a219c3abbedc8cd40eeb8ac15f8d0ecfb9` |
| Inclusion Status | `FULL` |
| Important Dependencies | AppViewModel, WorkoutService, IncitusTheme, all Screen Composables |
| Important Callers | Android launcher / PendingIntent |

**Source Code:**

```kotlin
package com.incitus

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.incitus.data.datastore.SettingsData
import com.incitus.domain.WorkoutPhase
import com.incitus.service.WorkoutService
import com.incitus.ui.HistoryDetailScreen
import com.incitus.ui.HistoryScreen
import com.incitus.ui.OnboardingScreen
import com.incitus.ui.PlanEditorRoute
import com.incitus.ui.PlanListScreen
import com.incitus.ui.SettingsScreen
import com.incitus.ui.ShareCardScreen
import com.incitus.ui.WorkoutScreen
import com.incitus.ui.theme.IncitusTheme
import com.incitus.ui.theme.LocalIncitusPalette
import com.incitus.ui.theme.LocalIsDarkTheme

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* 拒绝也可用,只是没有常驻通知 */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)

        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val systemDark = androidx.compose.foundation.isSystemInDarkTheme()

            val loaded = settings
            if (loaded == null) {
                // DataStore 首帧加载占位,避免引导页闪一下与深色模式闪白
                Surface(
                    color = if (systemDark) Color(0xFF151413) else Color(0xFFF5F3F0),
                    modifier = Modifier.fillMaxSize()
                ) {}
            } else {
                val dark = loaded.resolveDark(systemDark)
                // 应用内强制深/浅色时,系统栏图标也要跟着走,否则状态栏会看不清
                LaunchedEffect(dark) {
                    enableEdgeToEdge(
                        statusBarStyle = if (dark) {
                            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(
                                android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.TRANSPARENT
                            )
                        },
                        navigationBarStyle = if (dark) {
                            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(
                                android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.TRANSPARENT
                            )
                        }
                    )
                }
                IncitusTheme(
                    darkTheme = dark,
                    dynamicColor = loaded.useDynamicColor,
                    paletteIndex = loaded.colorTheme
                ) {
                    IncitusRoot(
                        vm = vm,
                        settings = loaded,
                        onRequestNotificationPermission = ::requestNotificationPermission
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == WorkoutService.ACTION_TOGGLE_PAUSE) {
            vm.togglePause()
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

private data class TabItem(val label: String, val icon: ImageVector)

private val tabs = listOf(
    TabItem("训练", Icons.Filled.PlayArrow),
    TabItem("历史", Icons.Filled.DateRange),
    TabItem("计划", Icons.AutoMirrored.Filled.List),
    TabItem("设置", Icons.Filled.Settings)
)

@Composable
private fun IncitusRoot(
    vm: AppViewModel,
    settings: SettingsData,
    onRequestNotificationPermission: () -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val plans by vm.plans.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val activePlan by vm.activePlan.collectAsStateWithLifecycle()
    val sessionPlan by vm.sessionPlan.collectAsStateWithLifecycle()
    val lastShare by vm.lastShare.collectAsStateWithLifecycle()
    val displayPlan = sessionPlan ?: activePlan

    val palette = LocalIncitusPalette.current
    val isDark = LocalIsDarkTheme.current

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showOnboarding by rememberSaveable { mutableStateOf(!settings.hasShownOnboarding) }
    var editorPlanId by rememberSaveable { mutableStateOf<Long?>(null) }
    var detailDate by rememberSaveable { mutableStateOf<String?>(null) }
    var showShare by rememberSaveable { mutableStateOf(false) }
    var lastAutoShownShareSeed by rememberSaveable { mutableStateOf<Int?>(null) }

    // 仅在首次引导结束后再请求通知权限，避免系统权限弹窗压在引导页上
    LaunchedEffect(showOnboarding) {
        if (!showOnboarding) {
            onRequestNotificationPermission()
        }
    }

    // 仅"进行中"才算占用全屏、屏幕常亮与前台服务;FINISHED 后恢复底部导航,让用户能离开
    val workoutRunning = state.phase == WorkoutPhase.PRE_START ||
        state.phase == WorkoutPhase.EXERCISE ||
        state.phase == WorkoutPhase.REST
    val latestRunning by rememberUpdatedState(workoutRunning)

    val view = LocalView.current
    DisposableEffect(workoutRunning) {
        view.keepScreenOn = workoutRunning
        onDispose { view.keepScreenOn = false }
    }

    // 整轮跑完后自动生成并弹出分享卡片(每个会话/seed 仅自动弹出一次，重建不重复打开)
    LaunchedEffect(state.phase, lastShare) {
        val share = lastShare
        if (state.phase == WorkoutPhase.FINISHED && share != null &&
            lastAutoShownShareSeed != share.styleSeed
        ) {
            lastAutoShownShareSeed = share.styleSeed
            showShare = true
        }
    }

    val planName = remember(settings.preferredPlanId, plans) {
        if (settings.preferredPlanId <= 0L) {
            "内置默认计划"
        } else {
            plans.firstOrNull { it.id == settings.preferredPlanId }?.planName ?: "内置默认计划"
        }
    }

    // ---------------- 前台服务生命周期 ----------------
    val context = LocalContext.current
    var service by remember { mutableStateOf<WorkoutService?>(null) }

    DisposableEffect(workoutRunning) {
        if (!workoutRunning) {
            return@DisposableEffect onDispose {}
        }
        val intent = Intent(context, WorkoutService::class.java)
        runCatching { ContextCompat.startForegroundService(context, intent) }
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                service = (binder as? WorkoutService.LocalBinder)?.service
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                service = null
            }
        }
        val bound = runCatching {
            context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        }.getOrDefault(false)

        onDispose {
            if (bound) runCatching { context.unbindService(connection) }
            // Activity 因配置变更重建时 workoutRunning 仍为 true，保持前台服务存活，避免被意外停止
            if (!latestRunning) {
                service?.finish()
                runCatching { context.stopService(intent) }
            }
            service = null
        }
    }

    LaunchedEffect(state, service, workoutRunning, displayPlan) {
        if (!workoutRunning) return@LaunchedEffect
        val svc = service ?: return@LaunchedEffect
        val title = when (state.phase) {
            WorkoutPhase.REST -> "休息 ${state.remainingInPhase}s"
            WorkoutPhase.PRE_START -> "准备开始"
            else -> state.currentExercise.chineseName
        }
        val text = when (state.phase) {
            WorkoutPhase.REST -> {
                val next = displayPlan.getOrNull(state.currentExerciseIndex + 1)
                if (next != null) "下一个:${next.chineseName}" else "即将进入下一个动作"
            }
            WorkoutPhase.PRE_START -> "第一个动作:${displayPlan.firstOrNull()?.chineseName ?: ""}"
            else -> "剩余 ${state.remainingInPhase}s · Block ${state.currentBlock}"
        }
        svc.update(title, text, state.isPaused)
    }

    // ---------------- 主体 ----------------
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> WorkoutScreen(
                        state = state,
                        plan = displayPlan,
                        planName = planName,
                        palette = palette,
                        isDark = isDark,
                        vibrationLevel = settings.vibrationLevel,
                        onStart = { vm.startWorkout() },
                        onPause = { vm.pauseWorkout() },
                        onResume = { vm.resumeWorkout() },
                        onSkip = { vm.skipPhase() },
                        onStop = { vm.stopWorkout() },
                        onShare = { showShare = true }
                    )

                    1 -> HistoryScreen(
                        history = history,
                        onOpenDetail = { detailDate = it }
                    )

                    2 -> PlanListScreen(
                        plans = plans,
                        preferredPlanId = settings.preferredPlanId,
                        onSelectPlan = { vm.selectPlan(it) },
                        onEditPlan = { editorPlanId = it },
                        onCreatePlan = { editorPlanId = -1L },
                        onDeletePlan = { vm.deletePlan(it) }
                    )

                    else -> SettingsScreen(
                        settings = settings,
                        onColorTheme = { vm.setColorTheme(it) },
                        onDarkTheme = { vm.setUseDarkTheme(it) },
                        onVibration = { vm.setVibrationLevel(it) },
                        onAudio = { vm.setAudioEnabled(it) },
                        onDynamicColor = { vm.setUseDynamicColor(it) }
                    )
                }
            }

            if (!workoutRunning) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    tabs.forEachIndexed { index, item ->
                        NavigationBarItem(
                            selected = tab == index,
                            onClick = { tab = index },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                indicatorColor = palette.work(isDark).copy(alpha = 0.16f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }

        if (showOnboarding) {
            OnboardingScreen(
                onFinish = {
                    vm.completeOnboarding()
                    showOnboarding = false
                }
            )
        }

        editorPlanId?.let { planId ->
            PlanEditorRoute(
                vm = vm,
                planId = planId,
                onBack = { editorPlanId = null }
            )
        }

        detailDate?.let { date ->
            HistoryDetailScreen(
                date = date,
                records = history,
                onBack = { detailDate = null }
            )
        }

        if (showShare) {
            val data = lastShare
            if (data != null) {
                ShareCardScreen(
                    data = data,
                    palette = palette,
                    isDark = isDark,
                    onClose = { showShare = false }
                )
            } else {
                LaunchedEffect(Unit) { showShare = false }
            }
        }
    }
}
```

### 14.3 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/AppViewModel.kt

| Attribute | Value |
|---|---|
| ID | `SRC-003` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/AppViewModel.kt` |
| Module | :app (ViewModel / UDF Hub) |
| Responsibility | Global StateFlow coordinator for workout state, settings, plans CRUD, history, activePlan/sessionPlan isolation, ExoPlayer & service cleanup |
| Original LOC | 283 |
| Byte Size | 10199 |
| SHA-256 | `b9d115586e0c800ee6b27f1445ed56719480b5879e2fe8a25984ce59e324665d` |
| Inclusion Status | `FULL` |
| Important Dependencies | IncitusApp.container, WorkoutEngine, AudioEngine, ExoAudioTrack, WorkoutTiming, DateFormats |
| Important Callers | MainActivity, IncitusRoot, PlanEditorRoute |

**Source Code:**

```kotlin
package com.incitus

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.incitus.data.datastore.SettingsData
import com.incitus.data.db.WorkoutHistoryEntity
import com.incitus.data.db.WorkoutPlanEntity
import com.incitus.data.repo.DateFormats
import com.incitus.data.repo.IdListCodec
import com.incitus.domain.AudioEngine
import com.incitus.domain.Exercise
import com.incitus.domain.ExoAudioTrack
import com.incitus.domain.ShareData
import com.incitus.domain.ShareMotivation
import com.incitus.domain.Workout
import com.incitus.domain.WorkoutEngine
import com.incitus.domain.WorkoutPhase
import com.incitus.domain.WorkoutState
import com.incitus.domain.WorkoutTiming
import com.incitus.service.WorkoutService
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * 全局唯一 ViewModel,承载训练状态、设置、计划与历史。
 *
 * UDF:UI 只发 intent,所有状态变更经 Domain / Repository 后回流到 [state]。
 */
class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as IncitusApp).container
    private val settingsRepo = container.settingsRepository
    private val planRepo = container.planRepository
    private val workoutRepo = container.workoutRepository

    private val _state = MutableStateFlow(WorkoutState())
    val state: StateFlow<WorkoutState> = _state.asStateFlow()

    /** null 表示 DataStore 尚未加载完成,UI 需等待,避免引导页闪一下。 */
    private val _settings = MutableStateFlow<SettingsData?>(null)
    val settings: StateFlow<SettingsData?> = _settings.asStateFlow()

    private val _plans = MutableStateFlow<List<WorkoutPlanEntity>>(emptyList())
    val plans: StateFlow<List<WorkoutPlanEntity>> = _plans.asStateFlow()

    private val _history = MutableStateFlow<List<WorkoutHistoryEntity>>(emptyList())
    val history: StateFlow<List<WorkoutHistoryEntity>> = _history.asStateFlow()

    private val _activePlan = MutableStateFlow<List<Exercise>>(Workout.DEFAULT_EXERCISES)
    val activePlan: StateFlow<List<Exercise>> = _activePlan.asStateFlow()

    /** 当前进行中会话锁定的动作列表，避免训练中途修改默认计划导致 UI/统计错位。 */
    private val _sessionPlan = MutableStateFlow<List<Exercise>?>(null)
    val sessionPlan: StateFlow<List<Exercise>?> = _sessionPlan.asStateFlow()

    private val _lastShare = MutableStateFlow<ShareData?>(null)
    val lastShare: StateFlow<ShareData?> = _lastShare.asStateFlow()

    private var engine: WorkoutEngine? = null
    private var audio: AudioEngine? = null
    private var collectJob: Job? = null
    private var sessionStartedAt: Long = 0L

    init {
        viewModelScope.launch {
            settingsRepo.settings.collect { s ->
                _settings.value = s
                audio?.enabled = s.audioEnabled
            }
        }
        viewModelScope.launch {
            planRepo.observePlans().collect { _plans.value = it }
        }
        viewModelScope.launch {
            workoutRepo.observeHistory().collect { _history.value = it }
        }
        viewModelScope.launch {
            combine(
                _settings.filterNotNull().map { it.preferredPlanId }.distinctUntilChanged(),
                _plans
            ) { planId, allPlans ->
                resolveActivePlan(planId, allPlans)
            }.collect { resolved ->
                _activePlan.value = resolved
            }
        }
    }

    internal companion object {
        fun resolveActivePlan(
            planId: Long,
            allPlans: List<WorkoutPlanEntity>
        ): List<Exercise> {
            if (planId <= 0L) return Workout.DEFAULT_EXERCISES
            val plan = allPlans.firstOrNull { it.id == planId } ?: return Workout.DEFAULT_EXERCISES
            return Workout.fromIds(IdListCodec.decode(plan.exerciseIds))
                .ifEmpty { Workout.DEFAULT_EXERCISES }
        }
    }

    // ------------------------------------------------------------ 训练控制

    private val inProgress: Boolean
        get() = _state.value.phase in setOf(
            WorkoutPhase.PRE_START,
            WorkoutPhase.EXERCISE,
            WorkoutPhase.REST
        )

    fun startWorkout() {
        if (inProgress || collectJob?.isActive == true) return
        collectJob?.cancel()
        audio?.release()

        val plan = _activePlan.value.ifEmpty { Workout.DEFAULT_EXERCISES }
        val newEngine = WorkoutEngine(plan)
        val app = getApplication<Application>()
        audio = AudioEngine(
            trackA = ExoAudioTrack(app),
            trackB = ExoAudioTrack(app),
            halfwaySec = (newEngine.totalDurationSec / 2).coerceAtLeast(1)
        ).apply {
            enabled = _settings.value?.audioEnabled ?: true
        }

        engine = newEngine
        _sessionPlan.value = newEngine.exercises
        sessionStartedAt = System.currentTimeMillis()
        _lastShare.value = null
        newEngine.startSession()
        _state.value = newEngine.snapshot()

        collectJob = viewModelScope.launch {
            newEngine.start().collect { tick ->
                _state.value = tick
                audio?.onTick(tick)
                if (tick.phase == WorkoutPhase.FINISHED) {
                    persistCompletion(tick, newEngine.exercises)
                }
            }
        }
    }

    fun pauseWorkout() {
        val current = engine ?: return
        if (!current.isRunning || current.isPaused || current.isFinished) return
        current.pause()
        audio?.stop()
    }

    fun resumeWorkout() {
        val current = engine ?: return
        if (!current.isPaused || current.isFinished) return
        current.resume()
        audio?.announceResume()
    }

    fun togglePause() {
        if (_state.value.isPaused) resumeWorkout() else pauseWorkout()
    }

    /**
     * 取消 / 结束训练。
     *
     * 规则:未跑完整轮的一律丢弃,**不写入训练历史**;
     * 只有自然完成(phase == FINISHED)时才会由 [persistCompletion] 记账。
     */
    fun stopWorkout() {
        collectJob?.cancel()
        collectJob = null
        engine?.reset()
        engine = null
        audio?.release()
        audio = null
        _sessionPlan.value = null
        _lastShare.value = null
        _state.value = WorkoutState()
    }

    /** 跳过当前动作 / 休息,直接进入下一段。 */
    fun skipPhase() {
        if (!inProgress) return
        val current = engine ?: return
        audio?.stop()
        current.skip()
    }

    override fun onCleared() {
        collectJob?.cancel()
        engine?.reset()
        audio?.release()
        audio = null
        runCatching {
            val app = getApplication<Application>()
            app.stopService(Intent(app, WorkoutService::class.java))
        }
        super.onCleared()
    }

    private suspend fun persistCompletion(tick: WorkoutState, plan: List<Exercise>) {
        workoutRepo.recordCompletion(
            startedAt = sessionStartedAt,
            duration = tick.totalElapsed,
            completedAll = true
        )
        val schedule = WorkoutTiming.buildSchedule(plan)
        _lastShare.value = ShareData(
            date = DateFormats.of(sessionStartedAt),
            startTime = DateFormats.timeOf(sessionStartedAt),
            durationSec = tick.totalElapsed,
            completedAll = true,
            motivation = ShareMotivation.pick(),
            exerciseCount = plan.size,
            blockCount = plan.map { it.blockNo }.distinct().size,
            restCount = schedule.count { it.phase == WorkoutPhase.REST },
            styleSeed = kotlin.random.Random.nextInt(0, 1_000_000)
        )
    }

    // ------------------------------------------------------------ 设置

    fun setColorTheme(index: Int) = viewModelScope.launch { settingsRepo.setColorTheme(index) }

    fun setUseDynamicColor(enabled: Boolean) =
        viewModelScope.launch { settingsRepo.setUseDynamicColor(enabled) }

    fun setVibrationLevel(level: Int) =
        viewModelScope.launch { settingsRepo.setVibrationLevel(level) }

    fun setAudioEnabled(enabled: Boolean) =
        viewModelScope.launch { settingsRepo.setAudioEnabled(enabled) }

    fun setUseDarkTheme(mode: Int) = viewModelScope.launch { settingsRepo.setUseDarkTheme(mode) }

    fun completeOnboarding() =
        viewModelScope.launch { settingsRepo.setHasShownOnboarding(true) }

    fun selectPlan(planId: Long) = viewModelScope.launch { settingsRepo.setPreferredPlanId(planId) }

    // ------------------------------------------------------------ 计划 CRUD(F14)

    suspend fun loadPlanForEdit(planId: Long): WorkoutPlanEntity? =
        if (planId <= 0L) null else planRepo.getPlan(planId)

    fun createPlan(name: String, exerciseIds: List<Int>, onCreated: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val newId = planRepo.createPlan(name, exerciseIds)
            settingsRepo.setPreferredPlanId(newId)
            onCreated(newId)
        }
    }

    fun savePlan(planId: Long, name: String, exerciseIds: List<Int>, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            if (planId <= 0L) {
                val newId = planRepo.createPlan(name, exerciseIds)
                settingsRepo.setPreferredPlanId(newId)
            } else {
                planRepo.renamePlan(planId, name)
                planRepo.updateExercises(planId, exerciseIds)
            }
            onSaved()
        }
    }

    fun deletePlan(planId: Long) {
        viewModelScope.launch {
            planRepo.deletePlan(planId)
            if (_settings.value?.preferredPlanId == planId) {
                settingsRepo.setPreferredPlanId(-1L)
            }
        }
    }
}
```

### 14.4 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/domain/WorkoutModels.kt

| Attribute | Value |
|---|---|
| ID | `SRC-004` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/domain/WorkoutModels.kt` |
| Module | :app (Domain) |
| Responsibility | Core immutable domain models: WorkoutPhase, Exercise, TimelineSegment, WorkoutState, MonotonicClock |
| Original LOC | 75 |
| Byte Size | 2195 |
| SHA-256 | `18258fee674f648b9716ae6515d3af5e7d43d81099b26fb9d73662b77ca20906` |
| Inclusion Status | `FULL` |
| Important Dependencies | Workout.DEFAULT_EXERCISES |
| Important Callers | WorkoutTiming, WorkoutEngine, AudioEngine, UI screens |

**Source Code:**

```kotlin
package com.incitus.domain

/**
 * 训练相位。
 */
enum class WorkoutPhase { IDLE, PRE_START, EXERCISE, REST, FINISHED }

/**
 * 单个训练动作定义。
 *
 * 资源契约(v3.0 §17.2):
 *  - 配图 `res/drawable/name_<audioPrefix>.webp`
 *  - 动作名语音 `assets/audio/name_<audioPrefix>.ogg`
 *  - 要点语音 `assets/audio/tip_<audioPrefix>.ogg`
 */
data class Exercise(
    val id: Int,
    val chineseName: String,
    val englishName: String,
    val blockNo: Int,
    val durationSec: Int = 30,
    val hasSideSwitch: Boolean = false,
    val audioPrefix: String,
    val category: String = "徒手",
    val difficulty: Int = 1,
    val equipment: String = "徒手(0kg)",
    val tipText: String = ""
) {
    /** 与 §8.3 命名契约一致:`name_<prefix>` */
    val imageFile: String get() = "name_$audioPrefix"
    val nameAudio: String get() = "name_$audioPrefix"
    val tipAudio: String get() = "tip_$audioPrefix"
}

/**
 * 调度表中的一个片段。总时长 = 各片段 durationSec 之和。
 */
data class TimelineSegment(
    val index: Int,
    val startSec: Int,
    val durationSec: Int,
    val phase: WorkoutPhase,
    val exerciseIndex: Int,
    val blockNo: Int,
    val isBlockRest: Boolean = false
) {
    val endSec: Int get() = startSec + durationSec
}

/**
 * UI 唯一消费的状态对象(UDF 单向数据流)。
 */
data class WorkoutState(
    val phase: WorkoutPhase = WorkoutPhase.IDLE,
    val currentExercise: Exercise = Workout.DEFAULT_EXERCISES[0],
    val currentExerciseIndex: Int = 0,
    val elapsedInPhase: Int = 0,
    val phaseDurationSec: Int = 0,
    val totalElapsed: Int = 0,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val currentBlock: Int = 1,
    val sideSwitchFlashing: Boolean = false
) {
    /** 当前相位剩余秒数,用于倒计时展示与 C 组语音判定。 */
    val remainingInPhase: Int get() = (phaseDurationSec - elapsedInPhase).coerceAtLeast(0)
}

/**
 * 可注入的单调时钟。生产实现走 [android.os.SystemClock.elapsedRealtime],
 * 单元测试注入假时钟,保证计时逻辑可在 JVM 上验证。
 */
fun interface MonotonicClock {
    fun nowMs(): Long
}
```

### 14.5 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/domain/Workout.kt

| Attribute | Value |
|---|---|
| ID | `SRC-005` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/domain/Workout.kt` |
| Module | :app (Domain) |
| Responsibility | Authoritative catalog of 17 exercises (Blocks 1-4, side-switch markers, tips, audioPrefix) & ID lookup helpers |
| Original LOC | 126 |
| Byte Size | 6433 |
| SHA-256 | `f8f733fd32f1c9cd5c09b1f20d7e14b61fc29a3172149247ffa8be61a8ee01e3` |
| Inclusion Status | `FULL` |
| Important Dependencies | Exercise |
| Important Callers | WorkoutModels, WorkoutEngine, PlanRepositoryImpl, PlanEditorScreen, AppDatabaseIntegrationTest, Tests |

**Source Code:**

```kotlin
package com.incitus.domain

/**
 * 17 个动作的权威定义(§5.2)。
 *
 * Block 划分:Block1 = #1-4,Block2 = #5-8,Block3 = #9-12,Block4 = #13-17。
 * 换边动作:#2 / #3 / #15 / #16 —— 15s 时 UI 闪烁 + 震动,无语音提示(v2.3 起)。
 */
object Workout {

    const val TOTAL_DURATION_SEC = 785

    val DEFAULT_EXERCISES: List<Exercise> = listOf(
        Exercise(
            id = 1, chineseName = "开合跳", englishName = "Jumping Jacks", blockNo = 1,
            hasSideSwitch = false, audioPrefix = "jumping_jacks",
            category = "徒手", difficulty = 1, equipment = "徒手(0kg)",
            tipText = "双脚同时外展,手臂过头顶击掌"
        ),
        Exercise(
            id = 2, chineseName = "杠铃片光环绕头", englishName = "Plate Halo", blockNo = 1,
            hasSideSwitch = true, audioPrefix = "plate_halo",
            category = "杠铃片", difficulty = 2, equipment = "10 kg",
            tipText = "双向前后交替绕头,核心收紧"
        ),
        Exercise(
            id = 3, chineseName = "杠铃片对角斜劈", englishName = "Plate Diagonal Chop", blockNo = 1,
            hasSideSwitch = true, audioPrefix = "plate_diagonal_chop",
            category = "杠铃片", difficulty = 3, equipment = "10 kg",
            tipText = "从右上到左下发力,躯干随之旋转"
        ),
        Exercise(
            id = 4, chineseName = "深蹲前推", englishName = "Squat to Chest Press", blockNo = 1,
            hasSideSwitch = false, audioPrefix = "squat_chest_press",
            category = "杠铃片", difficulty = 4, equipment = "10 kg",
            tipText = "屈髋下蹲,起身同时水平前推"
        ),
        Exercise(
            id = 5, chineseName = "高抬腿跑", englishName = "High Knees", blockNo = 2,
            hasSideSwitch = false, audioPrefix = "high_knees",
            category = "徒手", difficulty = 2, equipment = "徒手(0kg)",
            tipText = "膝盖抬至髋部高度,前脚掌落地"
        ),
        Exercise(
            id = 6, chineseName = "杠铃片前平举", englishName = "Front Plate Raise", blockNo = 2,
            hasSideSwitch = false, audioPrefix = "front_plate_raise",
            category = "杠铃片", difficulty = 2, equipment = "10 kg",
            tipText = "手臂抬至肩高,肘部微屈"
        ),
        Exercise(
            id = 7, chineseName = "贴胸抱片深蹲", englishName = "Goblet Squat (Chest Hold)", blockNo = 2,
            hasSideSwitch = false, audioPrefix = "goblet_squat",
            category = "杠铃片", difficulty = 3, equipment = "10 kg",
            tipText = "片贴胸口,髋部向后坐"
        ),
        Exercise(
            id = 8, chineseName = "深蹲推举", englishName = "Plate Thruster", blockNo = 2,
            hasSideSwitch = false, audioPrefix = "plate_thruster",
            category = "杠铃片", difficulty = 5, equipment = "10 kg",
            tipText = "蹲底起身,顺势过头推举"
        ),
        Exercise(
            id = 9, chineseName = "滑冰跳触地", englishName = "Skater Hops", blockNo = 3,
            hasSideSwitch = false, audioPrefix = "skater_hops",
            category = "徒手", difficulty = 3, equipment = "徒手(0kg)",
            tipText = "左右横跳,单脚落地缓冲"
        ),
        Exercise(
            id = 10, chineseName = "站姿杠铃片推胸", englishName = "Standing Plate Press", blockNo = 3,
            hasSideSwitch = false, audioPrefix = "standing_plate_press",
            category = "杠铃片", difficulty = 2, equipment = "10 kg",
            tipText = "片贴胸,水平向前推出"
        ),
        Exercise(
            id = 11, chineseName = "杠铃片过肩交替", englishName = "Plate Shoulder Carry", blockNo = 3,
            hasSideSwitch = false, audioPrefix = "plate_shoulder_carry",
            category = "杠铃片", difficulty = 3, equipment = "10 kg",
            tipText = "左右手交替把片从肩侧上送"
        ),
        Exercise(
            id = 12, chineseName = "杠铃片抬起上举", englishName = "Plate Pickup", blockNo = 3,
            hasSideSwitch = false, audioPrefix = "plate_pickup",
            category = "杠铃片", difficulty = 4, equipment = "10 kg",
            tipText = "屈髋拾片,全身发力上举过头"
        ),
        Exercise(
            id = 13, chineseName = "X 形开花跳", englishName = "Star Jumps (X-Jumps)", blockNo = 4,
            hasSideSwitch = false, audioPrefix = "star_jumps",
            category = "徒手", difficulty = 4, equipment = "徒手(0kg)",
            tipText = "四肢同时外展成 X 形"
        ),
        Exercise(
            id = 14, chineseName = "杠铃片颈后臂屈伸", englishName = "Overhead Plate Triceps Ext.", blockNo = 4,
            hasSideSwitch = false, audioPrefix = "plate_triceps_ext",
            category = "杠铃片", difficulty = 2, equipment = "10 kg",
            tipText = "片置脑后,肘部固定伸臂"
        ),
        Exercise(
            id = 15, chineseName = "单腿硬拉前触", englishName = "Single Leg Romanian Deadlift Reach", blockNo = 4,
            hasSideSwitch = true, audioPrefix = "single_leg_rdl",
            category = "杠铃片", difficulty = 3, equipment = "10 kg",
            tipText = "单腿支撑,躯干前倾触地"
        ),
        Exercise(
            id = 16, chineseName = "后撤弓步转体", englishName = "Reverse Lunge with Torso Twist", blockNo = 4,
            hasSideSwitch = true, audioPrefix = "reverse_lunge_twist",
            category = "杠铃片", difficulty = 4, equipment = "10 kg",
            tipText = "后撤一步,躯干向持片侧转体"
        ),
        Exercise(
            id = 17, chineseName = "杠铃片深蹲开合推", englishName = "Plate Squat Jack Press", blockNo = 4,
            hasSideSwitch = false, audioPrefix = "plate_squat_jack_press",
            category = "杠铃片", difficulty = 5, equipment = "10 kg",
            tipText = "蹲起同时开合跳并推片过头"
        )
    )

    private val byId: Map<Int, Exercise> = DEFAULT_EXERCISES.associateBy { it.id }

    fun byId(id: Int): Exercise? = byId[id]

    /** 按 id 列表还原动作序列,忽略未知 id。 */
    fun fromIds(ids: List<Int>): List<Exercise> = ids.mapNotNull { byId[it] }

    fun idsOf(exercises: List<Exercise>): List<Int> = exercises.map { it.id }
}
```

### 14.6 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/domain/WorkoutTiming.kt

| Attribute | Value |
|---|---|
| ID | `SRC-006` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/domain/WorkoutTiming.kt` |
| Module | :app (Domain) |
| Responsibility | Schedule timeline builder (5s pre-start, 30s exercise, 15s/30s rest, back-to-back finale) & Locale.US MM:SS formatter |
| Original LOC | 104 |
| Byte Size | 3310 |
| SHA-256 | `dbb113c173a4b67cb5c07c070c4dc2c3f369111dbf0c2d9eb1f2c03776e3f98a` |
| Inclusion Status | `FULL` |
| Important Dependencies | Exercise, TimelineSegment, WorkoutPhase |
| Important Callers | WorkoutEngine, PlanRepositoryImpl, WorkoutScreen, PlanEditorScreen, PlanListScreen, AppViewModel |

**Source Code:**

```kotlin
package com.incitus.domain

import java.util.Locale

/**
 * 785s 调度表构建器(§5.1)。
 *
 * 时长构成:
 *  - 起始缓冲 5s
 *  - 17 动作 × 30s = 510s
 *  - 动作间休息 15s × 12 = 180s
 *  - Block 间休息 30s × 3 = 90s
 *  - Block 4 中最后两个动作之间不插休息(终曲高潮)
 * 合计 5 + 510 + 180 + 90 = 785s
 */
object WorkoutTiming {

    const val PRE_START_SEC = 5
    const val EXERCISE_SEC = 30
    const val REST_SEC = 15
    const val BLOCK_REST_SEC = 30
    const val DEFAULT_TOTAL_SEC = 785

    /**
     * 依据动作序列构建时间轴。规则对内置计划与自定义计划通用:
     *  - Block 变化处插入 30s 休息
     *  - 同 Block 相邻动作间插入 15s 休息
     *  - 末尾两个动作之间不插休息
     */
    fun buildSchedule(exercises: List<Exercise>): List<TimelineSegment> {
        if (exercises.isEmpty()) {
            return listOf(
                TimelineSegment(
                    index = 0,
                    startSec = 0,
                    durationSec = PRE_START_SEC,
                    phase = WorkoutPhase.PRE_START,
                    exerciseIndex = 0,
                    blockNo = 1
                )
            )
        }

        val out = ArrayList<TimelineSegment>(exercises.size * 2 + 2)
        var cursor = 0

        out += TimelineSegment(
            index = out.size,
            startSec = cursor,
            durationSec = PRE_START_SEC,
            phase = WorkoutPhase.PRE_START,
            exerciseIndex = 0,
            blockNo = exercises.first().blockNo
        )
        cursor += PRE_START_SEC

        exercises.forEachIndexed { i, ex ->
            out += TimelineSegment(
                index = out.size,
                startSec = cursor,
                durationSec = ex.durationSec,
                phase = WorkoutPhase.EXERCISE,
                exerciseIndex = i,
                blockNo = ex.blockNo
            )
            cursor += ex.durationSec

            if (i < exercises.lastIndex) {
                val next = exercises[i + 1]
                val restSec = when {
                    // 终曲:最后两个动作背靠背
                    i == exercises.lastIndex - 1 -> 0
                    next.blockNo != ex.blockNo -> BLOCK_REST_SEC
                    else -> REST_SEC
                }
                if (restSec > 0) {
                    out += TimelineSegment(
                        index = out.size,
                        startSec = cursor,
                        durationSec = restSec,
                        phase = WorkoutPhase.REST,
                        exerciseIndex = i,
                        blockNo = ex.blockNo,
                        isBlockRest = restSec == BLOCK_REST_SEC
                    )
                    cursor += restSec
                }
            }
        }

        return out
    }

    /** 计划总时长(秒),用于计划列表与编辑器预估。 */
    fun totalDurationSec(exercises: List<Exercise>): Int =
        buildSchedule(exercises).lastOrNull()?.endSec ?: 0

    /** 计划总时长文本,如 "13:05"。 */
    fun formatDuration(totalSec: Int): String {
        val m = totalSec / 60
        val s = totalSec % 60
        return String.format(Locale.US, "%02d:%02d", m, s)
    }
}
```

### 14.7 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/domain/WorkoutEngine.kt

| Attribute | Value |
|---|---|
| ID | `SRC-007` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/domain/WorkoutEngine.kt` |
| Module | :app (Domain) |
| Responsibility | Pure-Kotlin monotonic-clock timing kernel with O(1) IntArray lookup table, synchronized(lock) state, Channel.CONFLATED wakeSignal, pause/resume/skip/reset |
| Original LOC | 254 |
| Byte Size | 8623 |
| SHA-256 | `16cc233bf5d2581a5581a9df4f6ce39aba0ae39fe68a7f29c63d0b7000c14212` |
| Inclusion Status | `FULL` |
| Important Dependencies | MonotonicClock, WorkoutTiming, WorkoutState, kotlinx.coroutines |
| Important Callers | AppViewModel, WorkoutEngineTest |

**Source Code:**

```kotlin
package com.incitus.domain

import android.os.SystemClock
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 生产用单调时钟。`elapsedRealtime()` 不受系统时间修改影响,是防漂移的基础。
 */
object SystemMonotonicClock : MonotonicClock {
    override fun nowMs(): Long = SystemClock.elapsedRealtime()
}

/**
 * 计时内核(§9.1)。
 *
 * 设计要点:
 *  1. 基于单调时钟累计毫秒,不使用 `System.currentTimeMillis()`,避免改时间/网络对时导致漂移。
 *  2. 阶段切换通过预构建的 `IntArray` 秒级查找表,复杂度 O(1)。
 *  3. 暂停时记录 `pauseStartedAtMs`,恢复时把暂停时长累加进 `pausedAccumMs`,计时连续。
 *  4. `start()` 返回冷流,按秒边界精确唤醒,785s 结束误差 < 50ms。
 */
class WorkoutEngine(
    val exercises: List<Exercise> = Workout.DEFAULT_EXERCISES,
    private val clock: MonotonicClock = SystemMonotonicClock
) {

    companion object {
        /** 换边动作在相位第 15s 触发 UI 闪烁 + 震动(§5.1)。 */
        const val SIDE_SWITCH_FLASH_SEC = 15
    }

    val schedule: List<TimelineSegment> = WorkoutTiming.buildSchedule(exercises)
    val totalDurationSec: Int = schedule.lastOrNull()?.endSec ?: 0

    /** 秒 -> 片段下标,构建一次即可 O(1) 查询。 */
    private val segmentBySecond: IntArray = buildLookupTable()

    /** 跳过/暂停/恢复时立刻唤醒等待中的收集协程，避免最多 1 秒的界面响应延迟。 */
    private val wakeSignal = Channel<Unit>(Channel.CONFLATED)

    private val lock = Any()

    @Volatile
    private var anchorMs = 0L

    @Volatile
    private var pausedAccumMs = 0L

    @Volatile
    private var pauseStartedAtMs: Long? = null

    @Volatile
    var isRunning: Boolean = false
        private set

    @Volatile
    var isPaused: Boolean = false
        private set

    @Volatile
    var isFinished: Boolean = false
        private set

    private fun buildLookupTable(): IntArray {
        if (totalDurationSec <= 0) return IntArray(0)
        val table = IntArray(totalDurationSec)
        var segIndex = 0
        for (sec in 0 until totalDurationSec) {
            while (segIndex < schedule.lastIndex && sec >= schedule[segIndex].endSec) {
                segIndex++
            }
            table[sec] = segIndex
        }
        return table
    }

    // ---------------------------------------------------------------- 查询

    /**
     * 纯函数:给定累计秒数返回状态。用于 UI 与单元测试。
     */
    fun lookup(totalElapsedSec: Int): WorkoutState {
        if (totalElapsedSec < 0) return WorkoutState()

        val lastExercise = exercises.lastOrNull() ?: Workout.DEFAULT_EXERCISES[0]

        if (totalElapsedSec >= totalDurationSec) {
            return WorkoutState(
                phase = WorkoutPhase.FINISHED,
                currentExercise = lastExercise,
                currentExerciseIndex = (exercises.lastIndex).coerceAtLeast(0),
                elapsedInPhase = 0,
                phaseDurationSec = 0,
                totalElapsed = totalElapsedSec,
                currentBlock = lastExercise.blockNo
            )
        }

        val seg = schedule[segmentBySecond[totalElapsedSec]]
        val elapsedInPhase = totalElapsedSec - seg.startSec
        val exercise = exercises.getOrElse(seg.exerciseIndex) { lastExercise }
        val flashing = seg.phase == WorkoutPhase.EXERCISE &&
            exercise.hasSideSwitch &&
            elapsedInPhase == SIDE_SWITCH_FLASH_SEC

        return WorkoutState(
            phase = seg.phase,
            currentExercise = exercise,
            currentExerciseIndex = seg.exerciseIndex,
            elapsedInPhase = elapsedInPhase,
            phaseDurationSec = seg.durationSec,
            totalElapsed = totalElapsedSec,
            currentBlock = seg.blockNo,
            sideSwitchFlashing = flashing
        )
    }

    /** 当前时刻的实时快照(含运行/暂停标志),供通知栏使用。 */
    fun snapshot(): WorkoutState = synchronized(lock) {
        if (!isRunning) return@synchronized WorkoutState()
        val sec = elapsedSeconds()
        lookup(sec).copy(isRunning = true, isPaused = isPaused)
    }

    internal fun elapsedMsNow(): Long = synchronized(lock) {
        if (!isRunning) return@synchronized 0L
        val nowMs = pauseStartedAtMs ?: clock.nowMs()
        (nowMs - anchorMs - pausedAccumMs).coerceAtLeast(0L)
    }

    fun elapsedSeconds(): Int = (elapsedMsNow() / 1000L).toInt()

    /** 0f..1f 的总进度。 */
    fun progress(): Float =
        if (totalDurationSec <= 0) 0f
        else (elapsedSeconds().toFloat() / totalDurationSec).coerceIn(0f, 1f)

    // ---------------------------------------------------------------- 控制

    /** 重置计时锚点并进入运行态。内部可见,便于单测直接驱动时钟。 */
    internal fun startSession() {
        synchronized(lock) {
            wakeSignal.tryReceive()
            anchorMs = clock.nowMs()
            pausedAccumMs = 0L
            pauseStartedAtMs = null
            isPaused = false
            isRunning = true
            isFinished = false
        }
    }

    fun pause() {
        synchronized(lock) {
            if (!isRunning || isPaused || isFinished) return
            pauseStartedAtMs = clock.nowMs()
            isPaused = true
        }
        wakeSignal.trySend(Unit)
    }

    fun resume() {
        synchronized(lock) {
            val pauseStart = pauseStartedAtMs ?: return
            pausedAccumMs += (clock.nowMs() - pauseStart).coerceAtLeast(0L)
            pauseStartedAtMs = null
            isPaused = false
        }
        wakeSignal.trySend(Unit)
    }

    /**
     * 跳过当前片段,直接进入下一个片段起点(动作→休息 / 休息→下一动作)。
     *
     * 实现方式是把计时锚点前移,使 `elapsed` 恰好等于下一段的 `startSec`,
     * 因此暂停状态下同样成立,且不会破坏单调时钟契约。
     */
    fun skip() {
        synchronized(lock) {
            if (!isRunning || isFinished) return
            val currentMs = elapsedMsNow()
            val currentSec = (currentMs / 1000L).toInt()
            if (currentSec >= totalDurationSec) return

            val nextStartSec = schedule.firstOrNull { it.startSec > currentSec }?.startSec
                ?: totalDurationSec
            val deltaMs = nextStartSec * 1000L - currentMs
            if (deltaMs > 0L) {
                anchorMs -= deltaMs
            }
        }
        wakeSignal.trySend(Unit)
    }

    fun reset() {
        synchronized(lock) {
            wakeSignal.tryReceive()
            isRunning = false
            isPaused = false
            isFinished = false
            anchorMs = 0L
            pausedAccumMs = 0L
            pauseStartedAtMs = null
        }
    }

    /**
     * 启动并逐秒发射状态。到 [totalDurationSec] 时发射 FINISHED 并结束。
     */
    fun start(): Flow<WorkoutState> = flow {
        synchronized(lock) {
            if (!isRunning || isFinished) startSession()
        }

        var lastEmitted: WorkoutState? = null
        while (true) {
            val (state, sleepMs) = synchronized(lock) {
                val elapsedMs = elapsedMsNow()
                val sec = (elapsedMs / 1000L).toInt()
                val rawState = lookup(sec)
                val computed = if (rawState.phase == WorkoutPhase.FINISHED) {
                    isPaused = false
                    pauseStartedAtMs = null
                    isFinished = true
                    rawState.copy(isRunning = true, isPaused = false)
                } else {
                    rawState.copy(isRunning = true, isPaused = isPaused)
                }
                val nextSleepMs = if (isPaused) {
                    200L
                } else {
                    val nextBoundary = ((elapsedMs / 1000L) + 1L) * 1000L
                    (nextBoundary - elapsedMs).coerceIn(16L, 1000L)
                }
                computed to nextSleepMs
            }

            if (state != lastEmitted) {
                emit(state)
                lastEmitted = state
            }

            if (state.phase == WorkoutPhase.FINISHED) {
                break
            }

            // 对齐到下一个整秒边界,避免 20Hz 轮询带来的电量浪费与累积误差;操作信号可即时唤醒
            withTimeoutOrNull(sleepMs) { wakeSignal.receive() }
        }
    }
}
```

### 14.8 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/domain/AudioEngine.kt

| Attribute | Value |
|---|---|
| ID | `SRC-008` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/domain/AudioEngine.kt` |
| Module | :app (Domain) |
| Responsibility | AudioTrack interface, Media3 ExoAudioTrack implementation, and dual-track AudioEngine tick/halfway/resume cue scheduler with runCatching isolation |
| Original LOC | 185 |
| Byte Size | 5575 |
| SHA-256 | `f4b70e043d01998847bc707866361a63909fd27feb4cda4c392fd1a4b1bb39e8` |
| Inclusion Status | `FULL` |
| Important Dependencies | androidx.media3.exoplayer.ExoPlayer, WorkoutState |
| Important Callers | AppViewModel, AudioEngineTest |

**Source Code:**

```kotlin
package com.incitus.domain

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import kotlin.random.Random

/**
 * 单条音轨抽象。抽成接口后 [AudioEngine] 可在 JVM 单测中用假实现验证播放事件表。
 */
interface AudioTrack {
    fun play(assetName: String)
    fun stop()
    fun release()
}

/**
 * Media3 ExoPlayer 实现。资源走 `asset:///audio/<name>.ogg`。
 */
class ExoAudioTrack(context: Context) : AudioTrack {

    private val appContext = context.applicationContext
    private var player: ExoPlayer? = null

    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        val attributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()
        val created = ExoPlayer.Builder(appContext).build().apply {
            // 双轨并行播放,不参与音频焦点抢占
            setAudioAttributes(attributes, false)
            volume = 1f
        }
        player = created
        return created
    }

    override fun play(assetName: String) {
        val p = ensurePlayer()
        runCatching {
            p.stop()
            p.clearMediaItems()
            p.setMediaItem(MediaItem.fromUri("asset:///audio/$assetName.ogg"))
            p.prepare()
            p.play()
        }
    }

    override fun stop() {
        runCatching { player?.stop() }
    }

    override fun release() {
        runCatching { player?.release() }
        player = null
    }
}

/**
 * 双轨音频引擎(§9.2)。
 *
 *  Track A:动作名 V01-V17 + C 组系统提示(休息 / 倒计时 / 开始 / 结束)
 *  Track B:动作要点 V18-V34 + 鼓励语 cheer + 半程提示(延迟 2s 入场,避免与动作名重叠)
 *
 * tick 事件表见文档 §9.2。所有播放在 [enabled] 为 false 时静默。
 */
class AudioEngine(
    private val trackA: AudioTrack,
    private val trackB: AudioTrack,
    private val random: Random = Random.Default,
    private val halfwaySec: Int = HALFWAY_SEC
) {

    companion object {
        /** 785s 的半程点(§9.2:第 390-394s 区间)。 */
        const val HALFWAY_SEC = 392
        const val TIP_DELAY_SEC = 2
    }

    var enabled: Boolean = true

    private var lastKey: String? = null
    private var halfwayPlayed = false

    /** 记录已播放的音频名,便于单测断言。 */
    val playedA: MutableList<String> = mutableListOf()
    val playedB: MutableList<String> = mutableListOf()

    fun reset() {
        lastKey = null
        halfwayPlayed = false
        playedA.clear()
        playedB.clear()
    }

    fun onTick(state: WorkoutState) {
        if (!enabled) return
        if (state.phase == WorkoutPhase.IDLE) return
        if (state.isPaused) return

        // 半程提示独立于阶段,只播一次;训练结束时不再补播
        if (!halfwayPlayed && halfwaySec > 0 && state.phase != WorkoutPhase.FINISHED &&
            state.totalElapsed >= halfwaySec
        ) {
            halfwayPlayed = true
            playB("workout_halfway")
        }

        val key = when (state.phase) {
            WorkoutPhase.PRE_START -> "pre:${state.elapsedInPhase}"
            WorkoutPhase.EXERCISE -> "ex:${state.currentExerciseIndex}:${state.elapsedInPhase}"
            WorkoutPhase.REST -> "rest:${state.currentExerciseIndex}:${state.elapsedInPhase}"
            WorkoutPhase.FINISHED -> "fin:${state.totalElapsed}"
            WorkoutPhase.IDLE -> return
        }
        if (key == lastKey) return
        lastKey = key

        when (state.phase) {
            WorkoutPhase.PRE_START -> {
                if (state.elapsedInPhase == 0) playA("workout_start")
            }

            WorkoutPhase.EXERCISE -> {
                val prefix = state.currentExercise.audioPrefix
                when (state.elapsedInPhase) {
                    0 -> playA("name_$prefix")
                    TIP_DELAY_SEC -> playB("tip_$prefix")
                }
            }

            WorkoutPhase.REST -> {
                // 15s 动作间休息时,剩余 15/14/13s 即相位第 0/1/2s;
                // 30s Block 间休息同样在此区间播放,保证两种休息都有语音引导。
                when (state.elapsedInPhase) {
                    0 -> playA("rest_1")
                    1 -> playA("rest_2")
                    2 -> playA("rest_3")
                }
                val remaining = state.phaseDurationSec - state.elapsedInPhase
                if (remaining in 1..3) {
                    playA("countdown_$remaining")
                }
            }

            WorkoutPhase.FINISHED -> {
                playA("workout_end")
                playB("cheer_${random.nextInt(1, 6)}")
            }

            WorkoutPhase.IDLE -> Unit
        }
    }

    /** 用户点继续训练时播报。 */
    fun announceResume() {
        if (!enabled) return
        playA("workout_resume")
    }

    fun release() {
        runCatching { trackA.release() }
        runCatching { trackB.release() }
    }

    /** 暂停训练时立即掐断正在播报的语音。 */
    fun stop() {
        runCatching { trackA.stop() }
        runCatching { trackB.stop() }
    }

    private fun playA(name: String) {
        playedA += name
        runCatching { trackA.play(name) }
    }

    private fun playB(name: String) {
        playedB += name
        runCatching { trackB.play(name) }
    }
}
```

### 14.9 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/domain/ShareCardRenderer.kt

| Attribute | Value |
|---|---|
| ID | `SRC-009` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/domain/ShareCardRenderer.kt` |
| Module | :app (Domain) |
| Responsibility | ShareData/ShareMotivation models, cacheDir/shared/ PNG caching with FIFO pruning (max 5), MediaStore gallery write (API 29+) / legacy Pictures fallback, FileProvider ACTION_SEND Intent builder |
| Original LOC | 185 |
| Byte Size | 6967 |
| SHA-256 | `330dc7c9370138928cbb5c126283d21ddc66855f04375e06d078f7a0bcb8ddfe` |
| Inclusion Status | `FULL` |
| Important Dependencies | FileProvider, MediaStore, Environment, ClipData |
| Important Callers | AppViewModel, ShareCardScreen |

**Source Code:**

```kotlin
package com.incitus.domain

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 分享卡片数据(F10)。
 *
 * [styleSeed] 在每次训练完成时生成一次,UI 用它派生配色 / 纹理 / 徽标,
 * 因此"每张卡片都不一样",但同一次分享不会因为重组而变来变去。
 */
data class ShareData(
    val date: String,
    val startTime: String,
    val durationSec: Int,
    val completedAll: Boolean,
    val motivation: String,
    val exerciseCount: Int = 17,
    val blockCount: Int = 4,
    val restCount: Int = 15,
    val styleSeed: Int = 0
) {
    val durationFormatted: String
        get() = WorkoutTiming.formatDuration(durationSec)

    /** 2026-10-22 -> 2026.10.22 */
    val dateDisplay: String
        get() = date.replace('-', '.')

    /** "2026.10.22 · 22:41 开始" */
    val dateTimeLine: String
        get() = "$dateDisplay · $startTime 开始"
}

object ShareMotivation {
    private val lines = listOf(
        "完成比完美更重要",
        "汗水的形状,就是坚持的形状",
        "一次训练,一次重启",
        "今天的训练,已经写进记录里",
        "专注的每一秒都算数"
    )

    fun pick(seed: Int = -1): String =
        if (seed < 0) lines.random() else lines[seed % lines.size]
}

/**
 * 分享卡片离屏渲染与分享工具(§9.5)。
 *
 * 渲染端由 `ShareCardScreen` 用 `GraphicsLayer` 抓取 Composable 像素,
 * 本对象负责落盘 + FileProvider + ACTION_SEND。
 */
object ShareCardRenderer {

    private const val SUB_DIR = "shared"
    private const val MAX_CACHED_FILES = 5

    /** 保存到 cacheDir/shared/incitus_YYYYMMDD_HHmmss.png 并返回 content:// Uri。 */
    suspend fun saveToCache(context: Context, bitmap: Bitmap): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, SUB_DIR).apply { if (!exists()) mkdirs() }
        pruneOldCacheFiles(dir)
        val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US)
            .format(java.util.Date())
        val file = File(dir, "incitus_$stamp.png")
        file.outputStream().use { out ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                "Failed to encode share card PNG"
            }
        }
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    private fun pruneOldCacheFiles(dir: File) {
        val existing = dir.listFiles { f -> f.isFile && f.name.endsWith(".png") }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        // 为即将写入的新文件预留 1 个槽位，最多保留 MAX_CACHED_FILES 张
        existing.drop(MAX_CACHED_FILES - 1).forEach { it.delete() }
    }

    /**
     * 保存到系统相册(用户在分享页选择"存到本地"时调用)。
     *
     * Android 10+ 走 MediaStore,无需任何权限;Android 9 及以下写公共 Pictures 目录,
     * 调用方需先取得 WRITE_EXTERNAL_STORAGE。
     *
     * @return 是否保存成功
     */
    suspend fun saveToGallery(context: Context, bitmap: Bitmap): Boolean = withContext(Dispatchers.IO) {
        val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US)
            .format(java.util.Date())
        val fileName = "incitus_$stamp.png"

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/INCITUS"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching false
                val written = runCatching {
                    val out = resolver.openOutputStream(uri) ?: return@runCatching false
                    out.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }.getOrDefault(false)

                if (!written) {
                    runCatching { resolver.delete(uri, null, null) }
                    return@runCatching false
                }

                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } else {
                @Suppress("DEPRECATION")
                val pictures = Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_PICTURES
                )
                val dir = File(pictures, "INCITUS")
                if (!dir.exists() && !dir.mkdirs()) return@runCatching false
                val file = File(dir, fileName)
                val ok = file.outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                if (!ok) {
                    file.delete()
                    return@runCatching false
                }
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(file.absolutePath),
                    arrayOf("image/png"),
                    null
                )
                true
            }
        }.getOrDefault(false)
    }

    /**
     * Android 7+ 兼容的图片分享 Intent。
     *
     * 注意:仅靠 `EXTRA_STREAM` + `FLAG_GRANT_READ_URI_PERMISSION` 在部分机型上
     * 无法把读权限传递给选择器(系统会抛 Permission Denial),因此显式写入
     * `ClipData`,让 Uri 授权随 Intent 一起传播。
     */
    fun buildShareIntent(context: Context, uri: Uri): Intent {
        val resolver = context.contentResolver
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(resolver, "incitus_card", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, "分享训练记录").apply {
            clipData = ClipData.newUri(resolver, "incitus_card", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
```

### 14.10 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/service/WorkoutService.kt

| Attribute | Value |
|---|---|
| ID | `SRC-010` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/service/WorkoutService.kt` |
| Module | :app (Service) |
| Responsibility | dataSync ForegroundService showing active exercise/countdown notification with pause/resume PendingIntent action, START_NOT_STICKY & finished notification suppression |
| Original LOC | 201 |
| Byte Size | 6849 |
| SHA-256 | `a22a3c93eedf0267231a770ae9b41e2fbb40f6a743ac74e80c3f02268e4bea16` |
| Inclusion Status | `FULL` |
| Important Dependencies | MainActivity, NotificationCompat, NotificationManagerCompat, ServiceInfo |
| Important Callers | MainActivity (IncitusRoot DisposableEffect), AppViewModel.onCleared() |

**Source Code:**

```kotlin
package com.incitus.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.incitus.MainActivity
import com.incitus.R

/**
 * 训练期间的前台服务(§3.2)。常驻通知展示动作名 + 倒计时 + 暂停入口,
 * 防止系统在长时间训练中回收进程。
 *
 * 同时支持绑定模式:Activity 通过 [LocalBinder] 拿到实例后推送通知内容。
 */
class WorkoutService : Service() {

    inner class LocalBinder : Binder() {
        val service: WorkoutService get() = this@WorkoutService
    }

    private val binder = LocalBinder()

    private var lastTitle: String? = null
    private var lastText: String? = null
    private var lastPaused: Boolean? = null
    private var pendingTitle: String? = null
    private var pendingText: String? = null
    private var pendingPaused: Boolean = false
    private var foregroundStarted = false
    private var active = false
    private var finished = false

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        finished = false
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        finished = false
        active = true
        if (!foregroundStarted) {
            startForegroundCompat(
                pendingTitle ?: getString(R.string.app_name),
                pendingText ?: "准备开始训练",
                pendingPaused
            )
            lastTitle = pendingTitle
            lastText = pendingText
            lastPaused = pendingPaused
        }
        return START_NOT_STICKY
    }

    /** 每秒由 UI 层推入当前状态。内容不变或服务已结束则不重复刷新，避免已结束训练再次弹出通知。 */
    fun update(title: String, text: String, paused: Boolean) {
        if (finished) return
        if (title == lastTitle && text == lastText && paused == lastPaused) return
        pendingTitle = title
        pendingText = text
        pendingPaused = paused
        if (!active && !foregroundStarted) return
        lastTitle = title
        lastText = text
        lastPaused = paused
        val notification = buildNotification(title, text, paused)
        if (!foregroundStarted) {
            startForegroundCompat(title, text, paused)
        } else {
            val canPost = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            if (canPost) {
                runCatching {
                    NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
                }
            }
        }
    }

    /** 训练结束或被放弃时调用:撤下常驻通知。 */
    fun finish() {
        finished = true
        active = false
        foregroundStarted = false
        lastTitle = null
        lastText = null
        lastPaused = null
        pendingTitle = null
        pendingText = null
        pendingPaused = false
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        runCatching {
            NotificationManagerCompat.from(this).cancel(NOTIFICATION_ID)
        }
        stopSelf()
    }

    private fun startForegroundCompat(title: String, text: String, paused: Boolean) {
        val notification = buildNotification(title, text, paused)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            foregroundStarted = true
        }
    }

    private fun buildNotification(title: String, text: String, paused: Boolean): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java).apply {
                action = ACTION_TOGGLE_PAUSE
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .addAction(
                0,
                if (paused) "继续" else "暂停",
                toggleIntent
            )
            .build()
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.channel_workout_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.channel_workout_desc)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager?.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        active = false
        foregroundStarted = false
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "incitus_workout"
        const val NOTIFICATION_ID = 1001
        const val ACTION_TOGGLE_PAUSE = "com.incitus.action.TOGGLE_PAUSE"
    }
}
```

### 14.11 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/data/db/Entities.kt

| Attribute | Value |
|---|---|
| ID | `SRC-011` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/data/db/Entities.kt` |
| Module | :app (Data / Room) |
| Responsibility | Room @Entity definitions for workout_history, workout_plan, and exercise_def tables |
| Original LOC | 43 |
| Byte Size | 1110 |
| SHA-256 | `a7dacb111edf694ca1255e0b06349908ad3ab760e0425c3e2c46bccc7444d920` |
| Inclusion Status | `FULL` |
| Important Dependencies | androidx.room.Entity, PrimaryKey |
| Important Callers | Daos, AppDatabase, Repositories, AppViewModel, UI screens |

**Source Code:**

```kotlin
package com.incitus.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 训练历史:每次完成(或中途结束)一条记录。
 */
@Entity(tableName = "workout_history")
data class WorkoutHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** yyyy-MM-dd,便于按天聚合与打卡日历查询 */
    val date: String,
    val startedAt: Long,
    val durationSec: Int,
    val completedAll: Boolean,
    val noteText: String? = null
)

/**
 * 用户训练计划(v3.0 F14 CRUD 载体)。exerciseIds 为 JSON 数组字符串,如 "[1,2,3]"。
 */
@Entity(tableName = "workout_plan")
data class WorkoutPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val planName: String,
    val exerciseIds: String,
    val totalSec: Int,
    val updatedAt: Long
)

/**
 * 动作定义(内置 17 条,可扩展)。
 */
@Entity(tableName = "exercise_def")
data class ExerciseDefEntity(
    @PrimaryKey val id: Int,
    val chineseName: String,
    val englishName: String,
    val blockNo: Int,
    val durationSec: Int,
    val hasSideSwitch: Boolean
)
```

### 14.12 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/data/db/Daos.kt

| Attribute | Value |
|---|---|
| ID | `SRC-012` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/data/db/Daos.kt` |
| Module | :app (Data / Room) |
| Responsibility | Room @Dao interfaces (WorkoutHistoryDao, WorkoutPlanDao, ExerciseDefDao) with reactive Flows and SQL queries |
| Original LOC | 76 |
| Byte Size | 2518 |
| SHA-256 | `86a68e94c75fe1d77af7212cb00a88e760e07c4d00d4087cc640d4d2d5a87097` |
| Inclusion Status | `FULL` |
| Important Dependencies | Entities, kotlinx.coroutines.flow.Flow |
| Important Callers | AppDatabase, Repositories, IncitusApp |

**Source Code:**

```kotlin
package com.incitus.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutHistoryDao {

    @Query("SELECT * FROM workout_history ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<WorkoutHistoryEntity>>

    @Query("SELECT * FROM workout_history WHERE date = :date ORDER BY startedAt DESC")
    fun observeByDate(date: String): Flow<List<WorkoutHistoryEntity>>

    @Query("SELECT * FROM workout_history WHERE date = :date ORDER BY startedAt DESC")
    suspend fun getByDate(date: String): List<WorkoutHistoryEntity>

    @Query("SELECT DISTINCT date FROM workout_history ORDER BY date DESC")
    fun observeTrainedDates(): Flow<List<String>>

    @Query("SELECT * FROM workout_history ORDER BY startedAt DESC LIMIT 1")
    suspend fun latest(): WorkoutHistoryEntity?

    @Query("SELECT COUNT(*) FROM workout_history")
    fun observeCount(): Flow<Int>

    @Insert
    suspend fun insert(entity: WorkoutHistoryEntity): Long

    @Query("DELETE FROM workout_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM workout_history")
    suspend fun clear()
}

@Dao
interface WorkoutPlanDao {

    @Query("SELECT * FROM workout_plan ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<WorkoutPlanEntity>>

    @Query("SELECT * FROM workout_plan WHERE id = :id")
    suspend fun getById(id: Long): WorkoutPlanEntity?

    @Query("SELECT * FROM workout_plan ORDER BY updatedAt DESC LIMIT 1")
    suspend fun latest(): WorkoutPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: WorkoutPlanEntity): Long

    @Query("UPDATE workout_plan SET planName = :name, updatedAt = :updatedAt WHERE id = :id")
    suspend fun rename(id: Long, name: String, updatedAt: Long)

    @Query("UPDATE workout_plan SET exerciseIds = :ids, totalSec = :totalSec, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateExercises(id: Long, ids: String, totalSec: Int, updatedAt: Long)

    @Query("DELETE FROM workout_plan WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ExerciseDefDao {

    @Query("SELECT * FROM exercise_def ORDER BY id ASC")
    suspend fun getAll(): List<ExerciseDefEntity>

    @Query("SELECT COUNT(*) FROM exercise_def")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ExerciseDefEntity>)
}
```

### 14.13 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/data/db/AppDatabase.kt

| Attribute | Value |
|---|---|
| ID | `SRC-013` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/data/db/AppDatabase.kt` |
| Module | :app (Data / Room) |
| Responsibility | RoomDatabase singleton definition (version = 1, exportSchema = true) for incitus.db |
| Original LOC | 34 |
| Byte Size | 971 |
| SHA-256 | `23bcab9e429f199072e4f31aabc00267e6ddc27929c1bc2c8000b8754b1a0143` |
| Inclusion Status | `FULL` |
| Important Dependencies | Entities, Daos, androidx.room.Room |
| Important Callers | AppContainer, AppDatabaseIntegrationTest |

**Source Code:**

```kotlin
package com.incitus.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [WorkoutHistoryEntity::class, WorkoutPlanEntity::class, ExerciseDefEntity::class],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun historyDao(): WorkoutHistoryDao
    abstract fun planDao(): WorkoutPlanDao
    abstract fun exerciseDefDao(): ExerciseDefDao

    companion object {
        private const val DB_NAME = "incitus.db"

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME
                ).build().also { instance = it }
            }
    }
}
```

### 14.14 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/data/repo/PlanRepository.kt

| Attribute | Value |
|---|---|
| ID | `SRC-014` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/data/repo/PlanRepository.kt` |
| Module | :app (Data / Repository) |
| Responsibility | IdListCodec JSON-array serializer + PlanRepository interface and PlanRepositoryImpl (auto-recomputes totalSec via WorkoutTiming) |
| Original LOC | 82 |
| Byte Size | 2710 |
| SHA-256 | `96f7222f23a4678eb4d8fe54f39ab78a7eb0086681f5c54a4ae807c16022f6f9` |
| Inclusion Status | `FULL` |
| Important Dependencies | WorkoutPlanDao, Workout, WorkoutTiming |
| Important Callers | AppContainer, AppViewModel, PlanEditorRoute, PlanListScreen, PlanRepositoryTest |

**Source Code:**

```kotlin
package com.incitus.data.repo

import com.incitus.data.db.WorkoutPlanDao
import com.incitus.data.db.WorkoutPlanEntity
import com.incitus.domain.Exercise
import com.incitus.domain.Workout
import com.incitus.domain.WorkoutTiming
import kotlinx.coroutines.flow.Flow

/**
 * 动作 id 列表 <-> JSON 字符串编解码。
 * 契约(§9.3):exerciseIds 存 `"[1,2,...]"`。
 */
object IdListCodec {

    fun encode(ids: List<Int>): String = ids.joinToString(separator = ",", prefix = "[", postfix = "]")

    fun decode(raw: String?): List<Int> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.trim()
            .removePrefix("[")
            .removeSuffix("]")
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
    }
}

/**
 * 训练计划仓储(v3.0 F14)。
 */
interface PlanRepository {
    fun observePlans(): Flow<List<WorkoutPlanEntity>>
    suspend fun getPlan(id: Long): WorkoutPlanEntity?
    suspend fun createPlan(name: String, exerciseIds: List<Int>): Long
    suspend fun renamePlan(id: Long, name: String)
    suspend fun updateExercises(id: Long, exerciseIds: List<Int>)
    suspend fun deletePlan(id: Long)
    suspend fun exercisesFor(id: Long): List<Exercise>
}

class PlanRepositoryImpl(
    private val dao: WorkoutPlanDao,
    private val now: () -> Long = { System.currentTimeMillis() }
) : PlanRepository {

    override fun observePlans(): Flow<List<WorkoutPlanEntity>> = dao.observeAll()

    override suspend fun getPlan(id: Long): WorkoutPlanEntity? = dao.getById(id)

    override suspend fun createPlan(name: String, exerciseIds: List<Int>): Long {
        val exercises = Workout.fromIds(exerciseIds)
        return dao.insert(
            WorkoutPlanEntity(
                planName = name,
                exerciseIds = IdListCodec.encode(Workout.idsOf(exercises)),
                totalSec = WorkoutTiming.totalDurationSec(exercises),
                updatedAt = now()
            )
        )
    }

    override suspend fun renamePlan(id: Long, name: String) {
        dao.rename(id, name, now())
    }

    override suspend fun updateExercises(id: Long, exerciseIds: List<Int>) {
        val exercises = Workout.fromIds(exerciseIds)
        dao.updateExercises(
            id = id,
            ids = IdListCodec.encode(Workout.idsOf(exercises)),
            totalSec = WorkoutTiming.totalDurationSec(exercises),
            updatedAt = now()
        )
    }

    override suspend fun deletePlan(id: Long) = dao.deleteById(id)

    override suspend fun exercisesFor(id: Long): List<Exercise> {
        val plan = dao.getById(id) ?: return emptyList()
        return Workout.fromIds(IdListCodec.decode(plan.exerciseIds))
    }
}
```

### 14.15 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/data/repo/WorkoutRepository.kt

| Attribute | Value |
|---|---|
| ID | `SRC-015` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/data/repo/WorkoutRepository.kt` |
| Module | :app (Data / Repository) |
| Responsibility | WorkoutRepository interface, WorkoutRepositoryImpl (ZoneId-aware completion persistence), and DateFormats Locale.US date/time utilities |
| Original LOC | 82 |
| Byte Size | 2682 |
| SHA-256 | `70f1ca065d3d78bbf39a69a8e709dfa5f8008bed21273adb141743fdf0fa76a4` |
| Inclusion Status | `FULL` |
| Important Dependencies | WorkoutHistoryDao, java.time.* |
| Important Callers | AppContainer, AppViewModel, HistoryScreen, HistoryDetailScreen |

**Source Code:**

```kotlin
package com.incitus.data.repo

import com.incitus.data.db.WorkoutHistoryDao
import com.incitus.data.db.WorkoutHistoryEntity
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/**
 * 训练历史仓储(§9.7)。ViewModel 只依赖接口,便于单测替换。
 */
interface WorkoutRepository {
    fun observeHistory(): Flow<List<WorkoutHistoryEntity>>
    fun observeTrainedDates(): Flow<List<String>>
    fun observeSessionCount(): Flow<Int>
    suspend fun latest(): WorkoutHistoryEntity?
    suspend fun recordCompletion(
        startedAt: Long,
        duration: Int,
        completedAll: Boolean,
        note: String? = null
    ): Long

    suspend fun delete(id: Long)
}

class WorkoutRepositoryImpl(
    private val dao: WorkoutHistoryDao,
    private val zoneId: ZoneId = ZoneId.systemDefault()
) : WorkoutRepository {

    override fun observeHistory(): Flow<List<WorkoutHistoryEntity>> = dao.observeAll()

    override fun observeTrainedDates(): Flow<List<String>> = dao.observeTrainedDates()

    override fun observeSessionCount(): Flow<Int> = dao.observeCount()

    override suspend fun latest(): WorkoutHistoryEntity? = dao.latest()

    override suspend fun recordCompletion(
        startedAt: Long,
        duration: Int,
        completedAll: Boolean,
        note: String?
    ): Long {
        val date = Instant.ofEpochMilli(startedAt).atZone(zoneId).toLocalDate().toString()
        return dao.insert(
            WorkoutHistoryEntity(
                date = date,
                startedAt = startedAt,
                durationSec = duration,
                completedAll = completedAll,
                noteText = note
            )
        )
    }

    override suspend fun delete(id: Long) = dao.deleteById(id)
}

/** yyyy-MM-dd 工具,UI 与仓储共用。 */
object DateFormats {
    fun of(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate().toString()

    /** HH:mm,用于分享卡片的开始时间。 */
    fun timeOf(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val t = Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalTime()
        return String.format(Locale.US, "%02d:%02d", t.hour, t.minute)
    }

    fun today(zoneId: ZoneId = ZoneId.systemDefault()): LocalDate = LocalDate.now(zoneId)

    fun parse(date: String): LocalDate? = runCatching { LocalDate.parse(date) }.getOrNull()

    fun displayMonthDay(date: String): String {
        val d = parse(date) ?: return date
        return "${d.monthValue} 月 ${d.dayOfMonth} 日"
    }
}
```

### 14.16 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/data/datastore/Settings.kt

| Attribute | Value |
|---|---|
| ID | `SRC-016` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/data/datastore/Settings.kt` |
| Module | :app (Data / DataStore) |
| Responsibility | SettingsData preferences model + SettingsRepository backed by DataStore Preferences with IOException recovery fallback |
| Original LOC | 90 |
| Byte Size | 3599 |
| SHA-256 | `3be93c2140284e763c4f20784082be24852c770bf2206422c73fb0254ff9f760` |
| Inclusion Status | `FULL` |
| Important Dependencies | androidx.datastore.preferences.* |
| Important Callers | AppContainer, AppViewModel, MainActivity, SettingsScreen |

**Source Code:**

```kotlin
package com.incitus.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/**
 * 设置项(§9.4)。
 */
data class SettingsData(
    /** 0 = 陶土橙(默认) / 1 = 雾霾蓝 / 2 = 鼠尾草绿 / 3 = 灰紫 / 4 = 燕麦 */
    val colorTheme: Int = 0,
    val useDynamicColor: Boolean = false,
    /** 0 = 关 / 1 = 弱 / 2 = 强 */
    val vibrationLevel: Int = 2,
    val audioEnabled: Boolean = true,
    val hasShownOnboarding: Boolean = false,
    /** -1 = 内置默认计划 */
    val preferredPlanId: Long = -1L,
    /** v3.0:0 = 跟随系统 / 1 = 强制亮 / 2 = 强制暗 */
    val useDarkTheme: Int = 0
) {
    /** 结合系统深色状态解析最终是否深色。 */
    fun resolveDark(systemDark: Boolean): Boolean = when (useDarkTheme) {
        1 -> false
        2 -> true
        else -> systemDark
    }
}

private val Context.incitusDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "incitus_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val COLOR_THEME = intPreferencesKey("colorTheme")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("useDynamicColor")
        val VIBRATION_LEVEL = intPreferencesKey("vibrationLevel")
        val AUDIO_ENABLED = booleanPreferencesKey("audioEnabled")
        val HAS_SHOWN_ONBOARDING = booleanPreferencesKey("hasShownOnboarding")
        val PREFERRED_PLAN_ID = longPreferencesKey("preferredPlanId")
        val USE_DARK_THEME = intPreferencesKey("useDarkTheme")
    }

    val settings: Flow<SettingsData> = context.incitusDataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
        SettingsData(
            colorTheme = prefs[Keys.COLOR_THEME] ?: 0,
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
            vibrationLevel = prefs[Keys.VIBRATION_LEVEL] ?: 2,
            audioEnabled = prefs[Keys.AUDIO_ENABLED] ?: true,
            hasShownOnboarding = prefs[Keys.HAS_SHOWN_ONBOARDING] ?: false,
            preferredPlanId = prefs[Keys.PREFERRED_PLAN_ID] ?: -1L,
            useDarkTheme = prefs[Keys.USE_DARK_THEME] ?: 0
        )
    }

    suspend fun setColorTheme(value: Int) = edit { it[Keys.COLOR_THEME] = value }

    suspend fun setUseDynamicColor(value: Boolean) = edit { it[Keys.USE_DYNAMIC_COLOR] = value }

    suspend fun setVibrationLevel(value: Int) = edit { it[Keys.VIBRATION_LEVEL] = value }

    suspend fun setAudioEnabled(value: Boolean) = edit { it[Keys.AUDIO_ENABLED] = value }

    suspend fun setHasShownOnboarding(value: Boolean) = edit { it[Keys.HAS_SHOWN_ONBOARDING] = value }

    suspend fun setPreferredPlanId(value: Long) = edit { it[Keys.PREFERRED_PLAN_ID] = value }

    suspend fun setUseDarkTheme(value: Int) = edit { it[Keys.USE_DARK_THEME] = value }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.incitusDataStore.edit { block(it) }
    }
}
```

### 14.17 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/ui/WorkoutScreen.kt

| Attribute | Value |
|---|---|
| ID | `SRC-017` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/ui/WorkoutScreen.kt` |
| Module | :app (UI / Compose) |
| Responsibility | Full-screen Idle & Active workout UI with gradient phase background, 15s side-switch haptics/flash, countdown TalkBack semantics, BackHandler stop confirmation |
| Original LOC | 737 |
| Byte Size | 25670 |
| SHA-256 | `950c8f670e3bd4a575724c76e147874ca214c66938448c1056ad14950a79121d` |
| Inclusion Status | `FULL` |
| Important Dependencies | WorkoutState, WorkoutTiming, ExerciseImage, Haptics, PauseGlyph, IncitusPalette |
| Important Callers | IncitusRoot, IncitusUiTest |

**Source Code:**

```kotlin
package com.incitus.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.incitus.domain.Exercise
import com.incitus.domain.WorkoutPhase
import com.incitus.domain.WorkoutState
import com.incitus.domain.WorkoutTiming
import com.incitus.ui.components.ExerciseImage
import com.incitus.ui.components.Haptics
import com.incitus.ui.components.PauseGlyph
import com.incitus.ui.theme.CountdownTextStyle
import com.incitus.ui.theme.IncitusPalette
import com.incitus.ui.theme.contentOn
import com.incitus.ui.theme.deepen
import com.incitus.ui.theme.lighten

/**
 * 训练主屏(§10.3)。全屏、无 TopAppBar,相位色铺满背景。
 */
@Composable
fun WorkoutScreen(
    state: WorkoutState,
    plan: List<Exercise>,
    planName: String,
    palette: IncitusPalette,
    isDark: Boolean,
    vibrationLevel: Int,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSkip: () -> Unit,
    onStop: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val phaseColor = when (state.phase) {
        WorkoutPhase.REST -> palette.restBackground(isDark)
        else -> palette.workBackground(isDark)
    }
    val bg by animateColorAsState(
        targetValue = phaseColor,
        animationSpec = tween(durationMillis = 420),
        label = "phaseBackground"
    )
    val contentColor = contentOn(bg)
    val backgroundBrush = remember(bg) {
        Brush.verticalGradient(
            colors = listOf(bg.lighten(0.05f), bg, bg.deepen(0.26f))
        )
    }

    // 换边动作第 15s:震动 + 卡片闪烁(无语音)
    LaunchedEffect(state.sideSwitchFlashing) {
        if (state.sideSwitchFlashing) {
            Haptics.sideSwitch(context, vibrationLevel)
        }
    }

    Box(modifier = modifier.fillMaxSize().background(backgroundBrush)) {
        if (state.phase == WorkoutPhase.IDLE) {
            IdleContent(
                plan = plan,
                planName = planName,
                palette = palette,
                isDark = isDark,
                contentColor = contentColor,
                onStart = onStart
            )
        } else {
            ActiveContent(
                state = state,
                plan = plan,
                contentColor = contentColor,
                onPause = onPause,
                onResume = onResume,
                onSkip = onSkip,
                onStop = onStop,
                onShare = onShare
            )
        }
    }
}

// ------------------------------------------------------------------ 空闲态

@Composable
private fun IdleContent(
    plan: List<Exercise>,
    planName: String,
    palette: IncitusPalette,
    isDark: Boolean,
    contentColor: Color,
    onStart: () -> Unit
) {
    val totalSec = WorkoutTiming.totalDurationSec(plan)
    val schedule = remember(plan) { WorkoutTiming.buildSchedule(plan) }
    val shortRests = schedule.count { it.phase == WorkoutPhase.REST && !it.isBlockRest }
    val blockRests = schedule.count { it.isBlockRest }
    val blockCount = remember(plan) { plan.map { it.blockNo }.distinct().size }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = maxHeight)
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(28.dp))

                Text(
                    text = "INCITUS",
                    color = contentColor.copy(alpha = 0.65f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 6.sp
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "高强度间歇\n杠铃片训练",
                    color = contentColor,
                    fontSize = 34.sp,
                    lineHeight = 44.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "零干扰 · 全沉浸 · 打开即练",
                    color = contentColor.copy(alpha = 0.72f),
                    fontSize = 14.sp
                )

                Spacer(Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .background(contentColor.copy(alpha = 0.14f), RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "当前计划 · $planName",
                        color = contentColor.copy(alpha = 0.92f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(Modifier.height(20.dp))

                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = contentColor.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 22.dp, horizontal = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatCell("总时长", WorkoutTiming.formatDuration(totalSec), contentColor)
                        StatDivider(contentColor)
                        StatCell("动作数", "${plan.size}", contentColor)
                        StatDivider(contentColor)
                        StatCell("Block", "$blockCount", contentColor)
                    }
                }

                Spacer(Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = contentColor.copy(alpha = 0.10f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Text(
                            text = "本轮结构",
                            color = contentColor.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "5s 准备 · ${plan.size} × 30s 训练 · ${shortRests} 次 15s 间歇 · ${blockRests} 次 30s Block 休息",
                            color = contentColor,
                            fontSize = 13.sp,
                            lineHeight = 20.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "换边动作会在第 15 秒闪烁并震动提醒",
                            color = contentColor.copy(alpha = 0.72f),
                            fontSize = 12.sp
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(24.dp))

                PrimaryAction(
                    label = "开始训练",
                    contentColor = contentColor,
                    accent = palette.work(isDark),
                    onClick = onStart,
                    leading = {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                )

                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun StatCell(title: String, value: String, contentColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            color = contentColor,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = title,
            color = contentColor.copy(alpha = 0.68f),
            fontSize = 11.sp
        )
    }
}

@Composable
private fun StatDivider(contentColor: Color) {
    Box(
        Modifier
            .height(28.dp)
            .width(1.dp)
            .background(contentColor.copy(alpha = 0.18f))
    )
}

// ------------------------------------------------------------------ 训练态

@Composable
private fun ActiveContent(
    state: WorkoutState,
    plan: List<Exercise>,
    contentColor: Color,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSkip: () -> Unit,
    onStop: () -> Unit,
    onShare: () -> Unit
) {
    val isRest = state.phase == WorkoutPhase.REST
    val isFinished = state.phase == WorkoutPhase.FINISHED
    var showStopConfirm by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = !isFinished) { showStopConfirm = true }
    BackHandler(enabled = isFinished) { onStop() }

    // 休息时提前展示下一个动作,降低认知负荷
    val displayExercise = remember(state.phase, state.currentExerciseIndex, plan) {
        if (isRest) plan.getOrElse(state.currentExerciseIndex + 1) { state.currentExercise }
        else state.currentExercise
    }

    val totalSec = remember(plan) { WorkoutTiming.totalDurationSec(plan) }
    val progress = if (totalSec <= 0) 0f else (state.totalElapsed.toFloat() / totalSec).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp)
    ) {
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BlockChip(
                text = if (isRest) "REST" else "BLOCK ${state.currentBlock}",
                contentColor = contentColor
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "${WorkoutTiming.formatDuration(state.totalElapsed)} / ${WorkoutTiming.formatDuration(totalSec)}",
                color = contentColor.copy(alpha = 0.78f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(Modifier.height(12.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp),
            color = contentColor,
            trackColor = contentColor.copy(alpha = 0.22f),
            strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {}
        )

        Spacer(Modifier.height(18.dp))

        // 动作配图卡片
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color.White,
                shadowElevation = 10.dp,
                modifier = Modifier.fillMaxSize()
            ) {
                ExerciseImage(
                    exercise = displayExercise,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    contentDescription = "${displayExercise.chineseName} 动作示范"
                )
            }

            val flashAlpha by animateFloatAsState(
                targetValue = if (state.sideSwitchFlashing) 1f else 0f,
                animationSpec = tween(durationMillis = 180),
                label = "sideSwitchFlash"
            )
            if (flashAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp)
                        .background(
                            color = Color(0xFFFFC400).copy(alpha = 0.95f * flashAlpha),
                            shape = RoundedCornerShape(50)
                        )
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "换边",
                        color = Color(0xFF1A171C),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // 动作名 + 英文名
        Text(
            text = if (isRest) "下一个:${displayExercise.chineseName}" else displayExercise.chineseName,
            color = contentColor,
            fontSize = if (isRest) 22.sp else 30.sp,
            lineHeight = 36.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = displayExercise.englishName.uppercase(),
            color = contentColor.copy(alpha = 0.62f),
            fontSize = 11.sp,
            letterSpacing = 1.6.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(6.dp))

        // 倒计时
        val countdownText = if (isFinished) {
            "完成"
        } else {
            state.remainingInPhase.toString().padStart(2, '0')
        }
        val countdownCd = when {
            isFinished -> "训练已完成"
            else -> "剩余 ${state.remainingInPhase} 秒"
        }
        Text(
            text = countdownText,
            style = if (isFinished) CountdownTextStyle.copy(fontSize = 64.sp) else CountdownTextStyle,
            color = contentColor,
            maxLines = 1,
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics { contentDescription = countdownCd },
            textAlign = TextAlign.Center
        )

        Text(
            text = phaseHint(state, displayExercise),
            color = contentColor.copy(alpha = 0.78f),
            fontSize = 13.sp,
            lineHeight = 19.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 38.dp)
        )

        Spacer(Modifier.height(14.dp))

        when {
            isFinished -> FinishedControls(
                contentColor = contentColor,
                onShare = onShare,
                onStop = onStop
            )

            else -> Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SecondaryAction(
                    label = "跳过",
                    contentColor = contentColor,
                    onClick = onSkip
                )
                Spacer(Modifier.width(26.dp))
                CircleAction(
                    onClick = { if (state.isPaused) onResume() else onPause() },
                    container = contentColor,
                    content = contentColorFor(bg = contentColor),
                    description = if (state.isPaused) "继续训练" else "暂停训练"
                ) {
                    if (state.isPaused) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(34.dp)
                        )
                    } else {
                        PauseGlyph(color = contentColorFor(bg = contentColor), size = 30.dp)
                    }
                }
                Spacer(Modifier.width(26.dp))
                SecondaryAction(
                    label = "取消",
                    contentColor = contentColor,
                    onClick = { showStopConfirm = true }
                )
            }
        }

        Spacer(Modifier.height(22.dp))
    }

    if (showStopConfirm) {
        AlertDialog(
            onDismissRequest = { showStopConfirm = false },
            title = { Text("放弃本次训练?") },
            text = {
                Text("已训练 ${WorkoutTiming.formatDuration(state.totalElapsed)},放弃后本次不会计入训练历史。")
            },
            confirmButton = {
                TextButton(onClick = {
                    showStopConfirm = false
                    onStop()
                }) { Text("放弃") }
            },
            dismissButton = {
                TextButton(onClick = { showStopConfirm = false }) { Text("继续训练") }
            }
        )
    }
}

@Composable
private fun phaseHint(state: WorkoutState, exercise: Exercise): String = when (state.phase) {
    WorkoutPhase.PRE_START -> "准备开始,调整呼吸"
    WorkoutPhase.EXERCISE -> exercise.tipText
    WorkoutPhase.REST -> if (state.phaseDurationSec >= 30) "Block 间休息,充分恢复" else "调整呼吸,准备下一个动作"
    WorkoutPhase.FINISHED -> "今天表现出色,记得补水"
    WorkoutPhase.IDLE -> ""
}

@Composable
private fun BlockChip(text: String, contentColor: Color) {
    Box(
        modifier = Modifier
            .background(contentColor.copy(alpha = 0.18f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp
        )
    }
}

@Composable
private fun FinishedControls(
    contentColor: Color,
    onShare: () -> Unit,
    onStop: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            onClick = onShare,
            shape = RoundedCornerShape(18.dp),
            color = contentColor,
            contentColor = contentColorFor(bg = contentColor),
            modifier = Modifier
                .weight(1f)
                .height(54.dp)
                .semantics { contentDescription = "生成并分享训练卡片" }
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("分享卡片", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Surface(
            onClick = onStop,
            shape = RoundedCornerShape(18.dp),
            color = contentColor.copy(alpha = 0.16f),
            contentColor = contentColor,
            modifier = Modifier
                .weight(1f)
                .height(54.dp)
                .semantics { contentDescription = "重新开始训练" }
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("重新开始", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun CircleAction(
    onClick: () -> Unit,
    container: Color,
    content: Color,
    description: String,
    contentBlock: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = container,
        contentColor = content,
        shadowElevation = 6.dp,
        modifier = Modifier
            .size(78.dp)
            .semantics { contentDescription = description }
    ) {
        Box(contentAlignment = Alignment.Center) {
            contentBlock()
        }
    }
}

@Composable
private fun SecondaryAction(
    label: String,
    contentColor: Color,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        color = contentColor.copy(alpha = 0.18f),
        contentColor = contentColor.copy(alpha = if (enabled) 0.95f else 0.55f),
        modifier = Modifier
            .height(46.dp)
            .width(78.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun PrimaryAction(
    label: String,
    contentColor: Color,
    accent: Color,
    onClick: () -> Unit,
    leading: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = contentColor,
        contentColor = contentColorFor(bg = contentColor),
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
            .semantics { contentDescription = label }
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            leading()
            Spacer(Modifier.width(10.dp))
            Text(
                text = label,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** 与 [contentOn] 相反:给定前景色反推可读的容器文字色。 */
private fun contentColorFor(bg: Color): Color = contentOn(bg)
```

### 14.18 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/ui/HistoryScreen.kt

| Attribute | Value |
|---|---|
| ID | `SRC-018` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/ui/HistoryScreen.kt` |
| Module | :app (UI / Compose) |
| Responsibility | Workout history calendar month view, summary tiles, trained-day dots, history rows, and computeStreak() algorithm |
| Original LOC | 395 |
| Byte Size | 14724 |
| SHA-256 | `33e4446e64b97bd488d7ec91c0098d5f431d03d2b6b92fea2c0ad5230acc2ba4` |
| Inclusion Status | `FULL` |
| Important Dependencies | WorkoutHistoryEntity, DateFormats, LocalIncitusPalette |
| Important Callers | IncitusRoot, WorkoutFormattingAndStreakTest |

**Source Code:**

```kotlin
package com.incitus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.incitus.data.db.WorkoutHistoryEntity
import com.incitus.data.repo.DateFormats
import com.incitus.ui.theme.LocalIncitusPalette
import com.incitus.ui.theme.LocalIsDarkTheme
import java.time.LocalDate
import java.time.YearMonth

/**
 * 训练历史 + 打卡日历(F08 / F15 入口)。
 */
@Composable
fun HistoryScreen(
    history: List<WorkoutHistoryEntity>,
    onOpenDetail: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalIncitusPalette.current
    val isDark = LocalIsDarkTheme.current
    val accent = palette.work(isDark)

    val trainedDates = remember(history) {
        history.mapNotNull { DateFormats.parse(it.date) }.toSet()
    }
    val streak = remember(trainedDates) { computeStreak(trainedDates) }
    val totalMinutes = remember(history) { history.sumOf { it.durationSec } / 60 }

    val today = remember(history) { LocalDate.now() }
    val monthState = rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    val month = remember(monthState.value) { YearMonth.parse(monthState.value) }

    val monthRecords = remember(history, month) {
        history.filter { record ->
            val d = DateFormats.parse(record.date)
            d != null && YearMonth.from(d) == month
        }
    }
    val monthDates = remember(monthRecords) {
        monthRecords.mapNotNull { DateFormats.parse(it.date) }.toSet()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = "训练历史",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryTile("连续打卡", "$streak", "天", accent, Modifier.weight(1f))
            SummaryTile("累计训练", "$totalMinutes", "分钟", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            SummaryTile("总次数", "${history.size}", "次", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
        }

        Spacer(Modifier.height(20.dp))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${month.year} 年 ${month.monthValue} 月",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = { monthState.value = month.minusMonths(1).toString() },
                        modifier = Modifier.semantics { contentDescription = "上一个月" }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                    }
                    IconButton(
                        onClick = { monthState.value = month.plusMonths(1).toString() },
                        modifier = Modifier.semantics { contentDescription = "下一个月" }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(Modifier.fillMaxWidth()) {
                    listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                val firstDay = month.atDay(1)
                val offset = firstDay.dayOfWeek.value - 1
                val days = month.lengthOfMonth()
                val cells = buildList<Int?> {
                    repeat(offset) { add(null) }
                    for (d in 1..days) add(d)
                    while (size % 7 != 0) add(null)
                }

                cells.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { day ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                if (day != null) {
                                    val date = month.atDay(day)
                                    val trained = monthDates.contains(date)
                                    val isToday = date == today
                                    DayCell(
                                        day = day,
                                        trained = trained,
                                        isToday = isToday,
                                        accent = accent,
                                        onClick = {
                                            if (trained) onOpenDetail(date.toString())
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        Text(
            text = "本月记录 · ${monthRecords.size} 次",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(10.dp))

        if (monthRecords.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 30.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "本月还没有训练记录",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "完成一次训练后会自动打卡",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        } else {
            monthRecords.forEach { record ->
                HistoryRow(record = record, accent = accent, onClick = { onOpenDetail(record.date) })
                Spacer(Modifier.height(8.dp))
            }
        }

        Spacer(Modifier.height(100.dp))
    }
}

@Composable
private fun DayCell(
    day: Int,
    trained: Boolean,
    isToday: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val bg = when {
        trained -> accent
        isToday -> MaterialTheme.colorScheme.surfaceVariant
        else -> Color.Transparent
    }
    val fg = when {
        trained -> Color.White
        isToday -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(bg)
            .then(if (trained) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics {
                contentDescription = buildString {
                    append("$day 日")
                    if (trained) append(",已训练")
                    if (isToday) append(",今天")
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "$day",
            fontSize = 12.sp,
            fontWeight = if (trained || isToday) FontWeight.Bold else FontWeight.Normal,
            color = fg
        )
    }
}

@Composable
private fun SummaryTile(
    title: String,
    value: String,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(Modifier.padding(vertical = 14.dp, horizontal = 12.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = unit,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun HistoryRow(
    record: WorkoutHistoryEntity,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "${DateFormats.displayMonthDay(record.date)},时长 ${record.durationSec / 60} 分 ${record.durationSec % 60} 秒"
            }
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = DateFormats.parse(record.date)?.dayOfMonth?.toString() ?: "--",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (record.completedAll) "完整完成" else "中途结束",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(DateFormats.displayMonthDay(record.date))
                        append(" · ")
                        append("${record.durationSec / 60}分${record.durationSec % 60}秒")
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "详情",
                fontSize = 12.sp,
                color = accent,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/** 连续打卡天数:今天或昨天为起点向前数。 */
internal fun computeStreak(dates: Set<LocalDate>, today: LocalDate = LocalDate.now()): Int {
    if (dates.isEmpty()) return 0
    var cursor = if (dates.contains(today)) today else today.minusDays(1)
    var streak = 0
    while (dates.contains(cursor)) {
        streak++
        cursor = cursor.minusDays(1)
    }
    return streak
}
```

### 14.19 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/ui/HistoryDetailScreen.kt

| Attribute | Value |
|---|---|
| ID | `SRC-019` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/ui/HistoryDetailScreen.kt` |
| Module | :app (UI / Compose) |
| Responsibility | Per-date workout breakdown screen showing daily totals, averages, and individual session cards |
| Original LOC | 220 |
| Byte Size | 9059 |
| SHA-256 | `cfa7816f9221d95da02474718a6b16285a264af180d31937dac9d4029388b51a` |
| Inclusion Status | `FULL` |
| Important Dependencies | WorkoutHistoryEntity, DateFormats, WorkoutTiming |
| Important Callers | IncitusRoot |

**Source Code:**

```kotlin
package com.incitus.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.incitus.data.db.WorkoutHistoryEntity
import com.incitus.data.repo.DateFormats
import com.incitus.domain.WorkoutTiming
import com.incitus.ui.theme.LocalIncitusPalette
import com.incitus.ui.theme.LocalIsDarkTheme
import java.util.Locale

/**
 * 训练历史详情页(v3.0 F15)。点击日历中已打卡的日期进入。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryDetailScreen(
    date: String,
    records: List<WorkoutHistoryEntity>,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val palette = LocalIncitusPalette.current
    val isDark = LocalIsDarkTheme.current
    val accent = palette.work(isDark)

    val dayRecords = remember(records, date) { records.filter { it.date == date } }
    val totalSec = dayRecords.sumOf { it.durationSec }
    val completedCount = dayRecords.count { it.completedAll }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = DateFormats.displayMonthDay(date),
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = accent.copy(alpha = 0.12f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text(
                        text = "当日累计",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${totalSec / 60} 分 ${totalSec % 60} 秒",
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Black,
                        color = accent
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        DetailMeta("训练次数", "${dayRecords.size} 次")
                        DetailMeta("完整完成", "$completedCount 次")
                        val avg = if (dayRecords.isEmpty()) 0 else totalSec / dayRecords.size
                        DetailMeta("平均时长", "${avg / 60}分${avg % 60}秒")
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = "训练明细",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(10.dp))

            dayRecords.forEachIndexed { index, record ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (record.completedAll) accent.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (record.completedAll) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Text(
                                    text = "${index + 1}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = if (record.completedAll) "第 ${index + 1} 次 · 完整完成" else "第 ${index + 1} 次 · 中途结束",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "时长 ${record.durationSec / 60}分${record.durationSec % 60}秒" +
                                    (record.noteText?.let { " · $it" } ?: ""),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = String.format(
                                Locale.US,
                                "%d%%",
                                if (record.completedAll) 100
                                else (record.durationSec * 100 / WorkoutTiming.DEFAULT_TOTAL_SEC).coerceIn(0, 100)
                            ),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun DetailMeta(title: String, value: String) {
    Column {
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = title,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
```

### 14.20 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/ui/PlanListScreen.kt

| Attribute | Value |
|---|---|
| ID | `SRC-020` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/ui/PlanListScreen.kt` |
| Module | :app (UI / Compose) |
| Responsibility | Workout plan selector listing built-in default + Room custom plans, overflow menu edit/delete with saveable confirm dialog, and FAB |
| Original LOC | 292 |
| Byte Size | 11348 |
| SHA-256 | `e589c845882d90dfc522c129e3e9de07dd96cf14a191581bd4c8393108e7c838` |
| Inclusion Status | `FULL` |
| Important Dependencies | WorkoutPlanEntity, IdListCodec, Workout, WorkoutTiming |
| Important Callers | IncitusRoot |

**Source Code:**

```kotlin
package com.incitus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.incitus.data.db.WorkoutPlanEntity
import com.incitus.data.repo.IdListCodec
import com.incitus.domain.Workout
import com.incitus.domain.WorkoutTiming
import com.incitus.ui.theme.LocalIncitusPalette
import com.incitus.ui.theme.LocalIsDarkTheme

/**
 * 训练计划列表(v3.0 F14)。
 */
@Composable
fun PlanListScreen(
    plans: List<WorkoutPlanEntity>,
    preferredPlanId: Long,
    onSelectPlan: (Long) -> Unit,
    onEditPlan: (Long) -> Unit,
    onCreatePlan: () -> Unit,
    onDeletePlan: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalIncitusPalette.current
    val isDark = LocalIsDarkTheme.current
    val accent = palette.work(isDark)

    var pendingDeleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    val pendingDelete = pendingDeleteId?.let { id -> plans.firstOrNull { it.id == id } }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = "训练计划",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "训练主屏使用当前选中的计划",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(18.dp))

            PlanCard(
                title = "内置默认计划",
                subtitle = "${Workout.DEFAULT_EXERCISES.size} 个动作 · ${WorkoutTiming.formatDuration(WorkoutTiming.totalDurationSec(Workout.DEFAULT_EXERCISES))}",
                selected = preferredPlanId <= 0L,
                accent = accent,
                onClick = { onSelectPlan(-1L) },
                onEdit = null,
                onDelete = null
            )

            Spacer(Modifier.height(10.dp))

            plans.forEach { plan ->
                val count = IdListCodec.decode(plan.exerciseIds).size
                PlanCard(
                    title = plan.planName,
                    subtitle = "$count 个动作 · ${WorkoutTiming.formatDuration(plan.totalSec)}",
                    selected = preferredPlanId == plan.id,
                    accent = accent,
                    onClick = { onSelectPlan(plan.id) },
                    onEdit = { onEditPlan(plan.id) },
                    onDelete = { pendingDeleteId = plan.id }
                )
                Spacer(Modifier.height(10.dp))
            }

            if (plans.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "还没有自定义计划",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "点右下角新建,可自由增删动作与排序",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(100.dp))
        }

        Surface(
            onClick = onCreatePlan,
            shape = CircleShape,
            color = accent,
            contentColor = androidx.compose.ui.graphics.Color.White,
            shadowElevation = 8.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 22.dp, bottom = 26.dp)
                .size(58.dp)
                .semantics { contentDescription = "新建训练计划" }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(26.dp))
            }
        }
    }

    pendingDelete?.let { plan ->
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text("删除计划") },
            text = { Text("确定删除「${plan.planName}」吗?此操作不可撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    onDeletePlan(plan.id)
                    pendingDeleteId = null
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun PlanCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) accent.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface,
        tonalElevation = if (selected) 0.dp else 1.dp,
        border = if (selected) {
            androidx.compose.foundation.BorderStroke(1.5.dp, accent.copy(alpha = 0.55f))
        } else null,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "$title,$subtitle${if (selected) ",当前使用" else ""}"
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) accent else MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = title.take(1),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onEdit != null && onDelete != null) {
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = "更多操作",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("编辑计划") },
                            leadingIcon = { Icon(Icons.Filled.Edit, null, Modifier.size(18.dp)) },
                            onClick = {
                                menuOpen = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("删除计划") },
                            leadingIcon = { Icon(Icons.Filled.Delete, null, Modifier.size(18.dp)) },
                            onClick = {
                                menuOpen = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        }
    }
}
```

### 14.21 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/ui/PlanEditorScreen.kt

| Attribute | Value |
|---|---|
| ID | `SRC-021` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/ui/PlanEditorScreen.kt` |
| Module | :app (UI / Compose) |
| Responsibility | PlanEditorRoute loader + PlanEditorScreen with reorderable drag-sort, swipe-to-dismiss removal, rename/add dialogs, rememberSaveable draft state, isSaving guard |
| Original LOC | 516 |
| Byte Size | 21217 |
| SHA-256 | `ea485007fdbf8e9d5ced3755e99d271333234c8f980d21b5c9d05cf853bb4ebb` |
| Inclusion Status | `FULL` |
| Important Dependencies | AppViewModel, IdListCodec, Workout, WorkoutTiming, sh.calvin.reorderable |
| Important Callers | IncitusRoot, IncitusUiTest |

**Source Code:**

```kotlin
package com.incitus.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.incitus.AppViewModel
import com.incitus.data.repo.IdListCodec
import com.incitus.domain.Exercise
import com.incitus.domain.Workout
import com.incitus.domain.WorkoutTiming
import com.incitus.ui.components.DragHandleGlyph
import com.incitus.ui.theme.LocalIncitusPalette
import com.incitus.ui.theme.LocalIsDarkTheme
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * 计划编辑路由:负责按 planId 预加载,再交给编辑器渲染。
 */
@Composable
fun PlanEditorRoute(
    vm: AppViewModel,
    planId: Long,
    onBack: () -> Unit
) {
    var loaded by remember(planId) { mutableStateOf(false) }
    var name by remember(planId) { mutableStateOf("") }
    var exercises by remember(planId) { mutableStateOf<List<Exercise>>(emptyList()) }

    LaunchedEffect(planId) {
        if (planId <= 0L) {
            name = "我的训练计划"
            exercises = Workout.DEFAULT_EXERCISES
        } else {
            val plan = vm.loadPlanForEdit(planId)
            name = plan?.planName ?: "训练计划"
            exercises = Workout.fromIds(IdListCodec.decode(plan?.exerciseIds))
                .distinctBy { it.id }
                .ifEmpty { Workout.DEFAULT_EXERCISES }
        }
        loaded = true
    }

    if (loaded) {
        PlanEditorScreen(
            planId = planId,
            initialName = name,
            initialExercises = exercises,
            onSave = { newName, ids ->
                vm.savePlan(planId, newName, ids) { onBack() }
            },
            onBack = onBack
        )
    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("加载中…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * 计划编辑器(v3.0 F19 真拖拽排序 + 右滑删除)。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanEditorScreen(
    planId: Long,
    initialName: String,
    initialExercises: List<Exercise>,
    onSave: (String, List<Int>) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val palette = LocalIncitusPalette.current
    val isDark = LocalIsDarkTheme.current
    val accent = palette.work(isDark)

    var name by rememberSaveable(planId) { mutableStateOf(initialName) }
    var encodedIds by rememberSaveable(planId) {
        mutableStateOf(IdListCodec.encode(initialExercises.map { it.id }))
    }
    val items = remember(encodedIds) { Workout.fromIds(IdListCodec.decode(encodedIds)) }
    var showRename by rememberSaveable(planId) { mutableStateOf(false) }
    var showAdd by rememberSaveable(planId) { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    val totalSec = remember(items) { WorkoutTiming.totalDurationSec(items) }
    val lazyListState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(lazyListState) { from, to ->
        val reordered = items.toMutableList().apply {
            val target = to.index.coerceIn(0, (size - 1).coerceAtLeast(0))
            if (from.index in indices) add(target, removeAt(from.index))
        }
        encodedIds = IdListCodec.encode(reordered.map { it.id })
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showRename = true }
                            .semantics { contentDescription = "计划名称 $name,点击重命名" }
                    ) {
                        Text(
                            text = name,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${items.size} 个动作 · ${WorkoutTiming.formatDuration(totalSec)}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    val canSave = items.isNotEmpty() && !isSaving
                    val saveColor = if (canSave) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    TextButton(
                        enabled = canSave,
                        onClick = {
                            if (canSave) {
                                isSaving = true
                                onSave(name.ifBlank { "训练计划" }, items.map { it.id })
                            }
                        },
                        modifier = Modifier.semantics { contentDescription = "保存计划" }
                    ) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = null,
                            tint = saveColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("保存", color = saveColor, fontWeight = FontWeight.SemiBold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                tonalElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { showAdd = true },
                        shape = RoundedCornerShape(16.dp),
                        color = accent.copy(alpha = 0.12f),
                        contentColor = accent,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .semantics { contentDescription = "添加动作" }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("添加动作", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Surface(
                        onClick = { showRename = true },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .height(50.dp)
                            .width(96.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("重命名", fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "请至少添加 1 个动作后才能保存计划",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(items, key = { _, ex -> ex.id }) { index, exercise ->
                    ReorderableItem(reorderState, key = exercise.id) { isDragging ->
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                if (value == SwipeToDismissBoxValue.EndToStart) {
                                    encodedIds = IdListCodec.encode(
                                        items.filterNot { it.id == exercise.id }.map { it.id }
                                    )
                                    true
                                } else {
                                    false
                                }
                            }
                        )

                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = false,
                            backgroundContent = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(MaterialTheme.colorScheme.errorContainer)
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "删除该动作",
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        ) {
                            ExerciseEditRow(
                                index = index,
                                exercise = exercise,
                                accent = accent,
                                isDragging = isDragging,
                                dragHandle = {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .draggableHandle()
                                            .semantics { contentDescription = "拖动排序 ${exercise.chineseName}" },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        DragHandleGlyph(
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRename) {
        var draft by rememberSaveable(showRename) { mutableStateOf(name) }
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("计划名称") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    label = { Text("名称") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (draft.isNotBlank()) name = draft.trim()
                    showRename = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showRename = false }) { Text("取消") }
            }
        )
    }

    if (showAdd) {
        AddExerciseDialog(
            existingIds = items.map { it.id }.toSet(),
            accent = accent,
            onDismiss = { showAdd = false },
            onAdd = { exercise ->
                if (items.none { it.id == exercise.id }) {
                    encodedIds = IdListCodec.encode((items + exercise).map { it.id })
                }
            }
        )
    }
}

@Composable
private fun ExerciseEditRow(
    index: Int,
    exercise: Exercise,
    accent: Color,
    isDragging: Boolean,
    dragHandle: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isDragging) {
            MaterialTheme.colorScheme.surfaceVariant
        } else {
            MaterialTheme.colorScheme.surface
        },
        shadowElevation = if (isDragging) 8.dp else 0.dp,
        border = if (isDragging) BorderStroke(1.dp, accent.copy(alpha = 0.5f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "第 ${index + 1} 个动作,${exercise.chineseName},${exercise.durationSec} 秒"
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${index + 1}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = exercise.chineseName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Block ${exercise.blockNo} · ${exercise.durationSec}s" +
                        if (exercise.hasSideSwitch) " · 换边" else "",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            dragHandle()
        }
    }
}

@Composable
private fun AddExerciseDialog(
    existingIds: Set<Int>,
    accent: Color,
    onDismiss: () -> Unit,
    onAdd: (Exercise) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加动作") },
        text = {
            LazyColumn(modifier = Modifier.height(360.dp)) {
                items(Workout.DEFAULT_EXERCISES.size) { i ->
                    val exercise = Workout.DEFAULT_EXERCISES[i]
                    val exists = existingIds.contains(exercise.id)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (exists) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                else Color.Transparent
                            )
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = exercise.chineseName,
                                fontSize = 14.sp,
                                color = if (exists) {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Text(
                                text = exercise.englishName,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                        if (exists) {
                            Text(
                                text = "已添加",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            TextButton(onClick = { onAdd(exercise) }) {
                                Text("添加", color = accent, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("完成") }
        }
    )
}
```

### 14.22 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/ui/OnboardingScreen.kt

| Attribute | Value |
|---|---|
| ID | `SRC-022` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/ui/OnboardingScreen.kt` |
| Module | :app (UI / Compose) |
| Responsibility | 5-page HorizontalPager onboarding flow with BoxWithConstraints+verticalScroll compact viewport support, persistent Skip, BackHandler step-back |
| Original LOC | 271 |
| Byte Size | 11234 |
| SHA-256 | `0d702c5ba15155d7db68d00200f906f46d8c70bdeec21e26b92d8185b8a4344e` |
| Inclusion Status | `FULL` |
| Important Dependencies | LocalIncitusPalette, contentOn |
| Important Callers | IncitusRoot, IncitusUiTest |

**Source Code:**

```kotlin
package com.incitus.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.incitus.ui.theme.LocalIncitusPalette
import com.incitus.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.launch

private data class OnboardingPage(
    val icon: ImageVector,
    val title: String,
    val body: String,
    val bullets: List<String>
)

private val pages = listOf(
    OnboardingPage(
        icon = Icons.Filled.PlayArrow,
        title = "欢迎使用 INCITUS",
        body = "13 分 05 秒,一套完整的杠铃片 HIIT。打开即练,不需要注册,也没有广告。",
        bullets = listOf("4 个 Block,共 17 个动作", "全程本地语音与配图,离线可用")
    ),
    OnboardingPage(
        icon = Icons.AutoMirrored.Filled.List,
        title = "训练节奏",
        body = "每个动作 30 秒,节奏由单调时钟内核驱动,785 秒的误差小于 1 秒。",
        bullets = listOf("5 秒准备 → 30 秒训练", "动作间休息 15 秒,Block 间休息 30 秒", "倒数 3 秒有语音提醒")
    ),
    OnboardingPage(
        icon = Icons.Filled.Info,
        title = "杠铃片准备",
        body = "整套动作以单片杠铃片完成,建议 10 kg。徒手动作无需器械。",
        bullets = listOf("13 个动作使用杠铃片", "4 个动作为徒手", "开始前确认地面防滑")
    ),
    OnboardingPage(
        icon = Icons.Filled.Star,
        title = "换边机制",
        body = "有 4 个动作需要左右(或双向)各做 15 秒。中途换边时不会有语音打断你。",
        bullets = listOf("第 15 秒配图卡片闪烁", "同时按设置强度震动提醒", "看屏幕或感受震动即可换边")
    ),
    OnboardingPage(
        icon = Icons.Filled.DateRange,
        title = "完成之后",
        body = "训练结束会自动打卡,可以在历史里查看连续天数,也可以生成分享卡片。",
        bullets = listOf("打卡日历与连续天数统计", "一键生成训练卡片分享到微信")
    )
)

/**
 * 首次安全引导(v3.0 F11):5 页 HorizontalPager,跳过按钮常驻。
 */
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val palette = LocalIncitusPalette.current
    val isDark = LocalIsDarkTheme.current
    val accent = palette.work(isDark)
    val contentColor = com.incitus.ui.theme.contentOn(accent)

    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val isLast = pagerState.currentPage == pages.lastIndex

    BackHandler(enabled = true) {
        if (pagerState.currentPage > 0) {
            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
        }
    }

    Surface(color = accent, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = onFinish,
                    modifier = Modifier.semantics { contentDescription = "跳过引导" }
                ) {
                    Text("跳过", color = contentColor.copy(alpha = 0.8f), fontSize = 13.sp)
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                val item = pages[page]
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = maxHeight)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 32.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .background(contentColor.copy(alpha = 0.16f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(42.dp)
                        )
                    }

                    Spacer(Modifier.height(34.dp))

                    Text(
                        text = item.title,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Black,
                        color = contentColor,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = item.body,
                        fontSize = 14.sp,
                        lineHeight = 23.sp,
                        color = contentColor.copy(alpha = 0.82f),
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(26.dp))

                    item.bullets.forEach { bullet ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .background(contentColor.copy(alpha = 0.22f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = bullet,
                                fontSize = 13.sp,
                                color = contentColor.copy(alpha = 0.88f)
                            )
                        }
                    }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(pages.size) { index ->
                    val active = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(7.dp)
                            .width(if (active) 22.dp else 7.dp)
                            .background(
                                color = contentColor.copy(alpha = if (active) 0.95f else 0.35f),
                                shape = CircleShape
                            )
                    )
                }
            }

            Surface(
                onClick = {
                    if (isLast) {
                        onFinish()
                    } else {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }
                },
                shape = RoundedCornerShape(20.dp),
                color = contentColor,
                contentColor = com.incitus.ui.theme.contentOn(contentColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp)
                    .height(58.dp)
                    .semantics { contentDescription = if (isLast) "开始训练" else "下一页" }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isLast) "开始训练" else "下一页",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(30.dp))
        }
    }
}
```

### 14.23 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/ui/SettingsScreen.kt

| Attribute | Value |
|---|---|
| ID | `SRC-023` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/ui/SettingsScreen.kt` |
| Module | :app (UI / Compose) |
| Responsibility | Settings screen: 5 Morandi palettes, 3-mode dark theme, 3-level vibration, audio toggle, Android 12+ dynamic color toggle, BuildConfig About info |
| Original LOC | 308 |
| Byte Size | 11300 |
| SHA-256 | `ab5b931cae927ba187eb73393a09e98ea27b0252fabff06456b8d66758a5a20a` |
| Inclusion Status | `FULL` |
| Important Dependencies | SettingsData, BuildConfig, IncitusPalettes |
| Important Callers | IncitusRoot, IncitusUiTest |

**Source Code:**

```kotlin
package com.incitus.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.incitus.BuildConfig
import com.incitus.data.datastore.SettingsData
import com.incitus.ui.theme.IncitusPalettes
import com.incitus.ui.theme.LocalIsDarkTheme

/**
 * 设置页(F05 / F12 / F16)。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: SettingsData,
    onColorTheme: (Int) -> Unit,
    onDarkTheme: (Int) -> Unit,
    onVibration: (Int) -> Unit,
    onAudio: (Boolean) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = "设置",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(18.dp))

        // 主题配色
        SettingsCard {
            SectionTitle("主题配色", "训练相位色独立于系统取色,不受 Dynamic Color 影响")
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IncitusPalettes.all.forEachIndexed { index, palette ->
                    val selected = settings.colorTheme == index
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(palette.workBackground(isDark))
                                .then(
                                    if (selected) {
                                        Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else Modifier
                                )
                                .clickable { onColorTheme(index) }
                                .semantics {
                                    contentDescription = "${palette.label}${if (selected) ",已选中" else ""}"
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = palette.label,
                            fontSize = 10.sp,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = IncitusPalettes.of(settings.colorTheme).scene,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(12.dp))

        // 深色模式
        SettingsCard {
            SectionTitle("主题模式", "深色变体为 5 套配色分别调校")
            Spacer(Modifier.height(12.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                val labels = listOf("跟随系统", "浅色", "深色")
                labels.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = settings.useDarkTheme == index,
                        onClick = { onDarkTheme(index) },
                        shape = SegmentedButtonDefaults.itemShape(index, labels.size),
                        label = { Text(label, fontSize = 12.sp) }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // 震动强度
        SettingsCard {
            SectionTitle("震动强度", "换边动作第 15 秒触发震动提醒")
            Spacer(Modifier.height(12.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                val labels = listOf("关闭", "弱", "强")
                labels.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = settings.vibrationLevel == index,
                        onClick = { onVibration(index) },
                        shape = SegmentedButtonDefaults.itemShape(index, labels.size),
                        label = { Text(label, fontSize = 12.sp) }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // 语音与取色
        SettingsCard {
            ToggleRow(
                title = "语音提示",
                subtitle = "动作名 + 要点 + 系统提示(共 49 条本地音频)",
                checked = settings.audioEnabled,
                onCheckedChange = onAudio
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                ToggleRow(
                    title = "动态取色",
                    subtitle = "Android 12+ 跟随壁纸取色(仅影响界面,不影响训练相位色)",
                    checked = settings.useDynamicColor,
                    onCheckedChange = onDynamicColor
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        SettingsCard {
            SectionTitle("关于", null)
            Spacer(Modifier.height(10.dp))
            InfoRow("应用", "INCITUS")
            InfoRow("版本", BuildConfig.VERSION_NAME)
            InfoRow("作者", "Jethro Lai")
            InfoRow("总时长", "13 分 05 秒(785s)")
            InfoRow("结构", "4 Block · 17 动作 · 49 条语音 · 17 张配图")
            InfoRow("数据", "全部本地存储,无网络请求")
        }

        Spacer(Modifier.height(100.dp))
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String?) {
    Text(
        text = title,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface
    )
    if (subtitle != null) {
        Spacer(Modifier.height(3.dp))
        Text(
            text = subtitle,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.size(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(64.dp)
        )
        Text(
            text = value,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
```

### 14.24 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/ui/ShareCardScreen.kt

| Attribute | Value |
|---|---|
| ID | `SRC-024` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/ui/ShareCardScreen.kt` |
| Module | :app (UI / Compose) |
| Responsibility | Share card preview using Compose GraphicsLayer capture, MediaStore save-to-gallery with legacy WRITE_EXTERNAL_STORAGE handling, and ACTION_SEND sharing |
| Original LOC | 437 |
| Byte Size | 17851 |
| SHA-256 | `e641ffed18e7c661dd57243412aa02549dbb28a8ad0e247690f4e909dbc5fef0` |
| Inclusion Status | `FULL` |
| Important Dependencies | ShareData, ShareCardStyle, ShareCardRenderer, IncitusMark |
| Important Callers | IncitusRoot |

**Source Code:**

```kotlin
package com.incitus.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.incitus.ui.components.IncitusMark
import com.incitus.domain.ShareCardRenderer
import com.incitus.domain.ShareData
import com.incitus.ui.theme.IncitusPalette
import com.incitus.ui.theme.contentOn
import kotlinx.coroutines.launch

/**
 * 分享卡片预览(v3.0 F10)。
 *
 * 用 `GraphicsLayer` 抓取卡片像素(等价于 §9.5 的 Compose 离屏渲染),
 * 再经 [ShareCardRenderer] 落盘 + FileProvider + ACTION_SEND。
 */
@Composable
fun ShareCardScreen(
    data: ShareData,
    palette: IncitusPalette,
    isDark: Boolean,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val graphicsLayer = rememberGraphicsLayer()
    var isSaving by remember { mutableStateOf(false) }
    var isSharing by remember { mutableStateOf(false) }
    val busy = isSaving || isSharing
    var saveSignal by remember { mutableIntStateOf(0) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            saveSignal += 1
        } else {
            Toast.makeText(context, "需要存储权限才能保存到相册", Toast.LENGTH_SHORT).show()
        }
    }

    // 保存到相册(Android 10+ 无需权限)
    LaunchedEffect(saveSignal) {
        if (saveSignal == 0) return@LaunchedEffect
        isSaving = true
        try {
            val bitmap = runCatching { graphicsLayer.toImageBitmap().asAndroidBitmap() }.getOrNull()
            val saved = bitmap != null && ShareCardRenderer.saveToGallery(context, bitmap)
            Toast.makeText(
                context,
                if (saved) "已保存到相册 · Pictures/INCITUS" else "保存失败,请重试",
                Toast.LENGTH_SHORT
            ).show()
        } finally {
            isSaving = false
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = maxHeight)
                    .verticalScroll(rememberScrollState())
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "训练卡片",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = onClose) {
                            Icon(Icons.Filled.Close, contentDescription = "关闭")
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.78f)
                            .clip(RoundedCornerShape(28.dp))
                            .drawWithContent {
                                graphicsLayer.record { this@drawWithContent.drawContent() }
                                drawLayer(graphicsLayer)
                            }
                    ) {
                        ShareCardContent(data = data)
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "图片仅在本地生成 · 可存相册或分享给好友",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            onClick = {
                                if (busy) return@Surface
                                val needPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                                    ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                                    ) != PackageManager.PERMISSION_GRANTED
                                if (needPermission) {
                                    permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                } else {
                                    saveSignal += 1
                                }
                            },
                            enabled = !busy,
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp)
                                .semantics { contentDescription = "保存卡片到本地相册" }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                } else {
                                    Icon(
                                        Icons.Filled.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(7.dp))
                                Text("保存到本地", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        val shareContentColor = contentOn(palette.work(isDark))
                        Surface(
                            onClick = {
                                if (busy) return@Surface
                                isSharing = true
                                scope.launch {
                                    try {
                                        runCatching {
                                            val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
                                            val uri = ShareCardRenderer.saveToCache(context, bitmap)
                                            context.startActivity(ShareCardRenderer.buildShareIntent(context, uri))
                                        }.onFailure {
                                            Toast.makeText(context, "生成卡片失败,请重试", Toast.LENGTH_SHORT).show()
                                        }
                                    } finally {
                                        isSharing = false
                                    }
                                }
                            },
                            enabled = !busy,
                            shape = RoundedCornerShape(20.dp),
                            color = palette.work(isDark),
                            contentColor = shareContentColor,
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp)
                                .semantics { contentDescription = "分享训练卡片到微信" }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isSharing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = shareContentColor
                                    )
                                } else {
                                    Icon(
                                        Icons.Filled.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(7.dp))
                                Text("分享到微信", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Surface(
                        onClick = onClose,
                        shape = RoundedCornerShape(20.dp),
                        color = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("返回训练", fontSize = 13.sp)
                        }
                    }

                    Spacer(Modifier.height(22.dp))
                }
            }
        }
    }
}

@Composable
private fun ShareCardContent(data: ShareData) {
    val style = remember(data.styleSeed) { ShareCardStyle.fromSeed(data.styleSeed) }
    val fg = Color(0xFFFDFCFA)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .shareCardBackground(style)
    ) {
        // 中部留白处放一枚随机水印,避免画面太空
        CardEmblemShape(
            emblem = style.emblem,
            color = style.accent.copy(alpha = 0.10f),
            size = 210.dp,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 64.dp, y = (-8).dp)
        )

        Column(
            Modifier
                .fillMaxSize()
                .padding(26.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IncitusMark(
                    modifier = Modifier.size(34.dp),
                    circleColor = fg,
                    boltColor = style.accent
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = "INCITUS",
                    color = fg,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 4.sp
                )
                Spacer(Modifier.weight(1f))
                CardEmblemBadge(emblem = style.emblem, accent = style.accent)
            }

            Spacer(Modifier.height(26.dp))

            Text(
                text = "训练完成",
                color = fg.copy(alpha = 0.72f),
                fontSize = 13.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = data.durationFormatted,
                color = style.accent,
                fontSize = 66.sp,
                lineHeight = 72.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-2).sp
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = data.dateTimeLine,
                color = fg.copy(alpha = 0.82f),
                fontSize = 12.sp,
                letterSpacing = 0.5.sp
            )

            Spacer(Modifier.height(20.dp))

            Box(
                modifier = Modifier
                    .width(46.dp)
                    .height(3.dp)
                    .background(style.accent.copy(alpha = 0.8f), RoundedCornerShape(2.dp))
            )

            Spacer(Modifier.height(18.dp))

            Text(
                text = data.motivation,
                color = fg,
                fontSize = 19.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                CardStat("动作", "${data.exerciseCount}", fg, style.accent)
                CardStat("Block", "${data.blockCount}", fg, style.accent)
                CardStat("间歇", "${data.restCount}", fg, style.accent)
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = "高强度间歇 · 杠铃片训练",
                color = fg.copy(alpha = 0.58f),
                fontSize = 10.sp,
                letterSpacing = 1.sp
            )
        }
    }
}

@Composable
private fun CardStat(label: String, value: String, fg: Color, accent: Color) {
    Column(
        modifier = Modifier
            .background(accent.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            text = value,
            color = fg,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            color = fg.copy(alpha = 0.68f),
            fontSize = 10.sp
        )
    }
}
```

### 14.25 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/ui/ShareCardStyle.kt

| Attribute | Value |
|---|---|
| ID | `SRC-025` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/ui/ShareCardStyle.kt` |
| Module | :app (UI / Compose) |
| Responsibility | Deterministic procedural card appearance generator (1344 combinations of 7 gradients, 4 patterns, 4 emblems, 6 accents, 2 gradient flips) & vector emblem paths |
| Original LOC | 262 |
| Byte Size | 8443 |
| SHA-256 | `902f15c0ac519d80a3c039a1799504e66d6f95d7071946915d552ce6cbbc0d7b` |
| Inclusion Status | `FULL` |
| Important Dependencies | kotlin.random.Random, Compose Canvas/DrawScope |
| Important Callers | ShareCardScreen, WorkoutFormattingAndStreakTest |

**Source Code:**

```kotlin
package com.incitus.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** 卡片底纹 */
enum class CardPattern { DOTS, RINGS, STRIPES, ARCS }

/** 卡片角落的小徽标 */
enum class CardEmblem { BOLT, PLATE, FLAME, SPARKLE }

/**
 * 分享卡片的随机外观。
 *
 * 由 [ShareData.styleSeed] 单次派生:同一张卡片反复重组结果稳定,
 * 但每次训练完成得到的卡片配色、纹理、徽标都不同。
 */
data class ShareCardStyle(
    val gradient: List<Color>,
    val accent: Color,
    val pattern: CardPattern,
    val emblem: CardEmblem,
    val flipGradient: Boolean
) {
    companion object {
        /** 全部低饱和,保证白字对比度足够 */
        private val gradients = listOf(
            listOf(Color(0xFFD2694A), Color(0xFF7E3E2B)),
            listOf(Color(0xFF6F8AA6), Color(0xFF31424F)),
            listOf(Color(0xFF7E9478), Color(0xFF3B4634)),
            listOf(Color(0xFF96839A), Color(0xFF42374A)),
            listOf(Color(0xFFA98A66), Color(0xFF4F3E2C)),
            listOf(Color(0xFFB07A6E), Color(0xFF5A342E)),
            listOf(Color(0xFF8C8F7A), Color(0xFF3D4034))
        )

        /** 点缀色:只用于徽标、数字与统计块,面积小 */
        private val accents = listOf(
            Color(0xFFF2C14E),
            Color(0xFFE8A87C),
            Color(0xFFC9D6A3),
            Color(0xFFA8C0D6),
            Color(0xFFD9B8C4),
            Color(0xFFF0D9A8)
        )

        fun fromSeed(seed: Int): ShareCardStyle {
            val random = Random(seed)
            return ShareCardStyle(
                gradient = gradients[random.nextInt(gradients.size)],
                accent = accents[random.nextInt(accents.size)],
                pattern = CardPattern.entries[random.nextInt(CardPattern.entries.size)],
                emblem = CardEmblem.entries[random.nextInt(CardEmblem.entries.size)],
                flipGradient = random.nextBoolean()
            )
        }
    }
}

/** 卡片背景:渐变 + 纹理,一次画完,方便被抓帧 */
fun Modifier.shareCardBackground(style: ShareCardStyle): Modifier = drawBehind {
    val brush = if (style.flipGradient) {
        Brush.linearGradient(
            colors = style.gradient,
            start = Offset(size.width, 0f),
            end = Offset(0f, size.height)
        )
    } else {
        Brush.linearGradient(
            colors = style.gradient,
            start = Offset(0f, 0f),
            end = Offset(size.width, size.height)
        )
    }
    drawRect(brush)
    drawCardPattern(style.pattern)
}

private fun DrawScope.drawCardPattern(pattern: CardPattern) {
    val ink = Color.White
    when (pattern) {
        CardPattern.DOTS -> {
            val step = size.width / 9f
            val radius = size.width * 0.006f
            var y = step * 0.5f
            while (y < size.height) {
                var x = step * 0.5f
                while (x < size.width) {
                    drawCircle(ink.copy(alpha = 0.11f), radius, Offset(x, y))
                    x += step
                }
                y += step
            }
        }

        CardPattern.RINGS -> {
            val origin = Offset(size.width * 0.98f, size.height * 0.04f)
            val base = size.width * 0.26f
            for (i in 1..3) {
                drawCircle(
                    color = ink.copy(alpha = 0.10f),
                    radius = base * i,
                    center = origin,
                    style = Stroke(width = size.width * 0.014f)
                )
            }
        }

        CardPattern.STRIPES -> {
            val strokeWidth = size.width * 0.13f
            var x = -size.height
            while (x < size.width + size.height) {
                drawLine(
                    color = ink.copy(alpha = 0.07f),
                    start = Offset(x, size.height),
                    end = Offset(x + size.height * 0.55f, 0f),
                    strokeWidth = strokeWidth
                )
                x += size.width * 0.30f
            }
        }

        CardPattern.ARCS -> {
            val d = size.width * 1.05f
            drawArc(
                color = ink.copy(alpha = 0.10f),
                startAngle = 180f,
                sweepAngle = 90f,
                useCenter = true,
                topLeft = Offset(size.width - d * 0.62f, size.height - d * 0.42f),
                size = Size(d, d)
            )
            drawArc(
                color = ink.copy(alpha = 0.07f),
                startAngle = 180f,
                sweepAngle = 90f,
                useCenter = true,
                topLeft = Offset(size.width - d * 0.30f, size.height - d * 0.20f),
                size = Size(d * 0.7f, d * 0.7f)
            )
        }
    }
}

/** 右上角小徽标 */
@Composable
fun CardEmblemBadge(
    emblem: CardEmblem,
    accent: Color,
    size: Dp = 42.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .background(accent.copy(alpha = 0.18f), CircleShape)
            .border(1.dp, accent.copy(alpha = 0.40f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(size * 0.52f)) {
            drawEmblem(emblem, accent, this.size.minDimension)
        }
    }
}

/** 不带底盘的纯图形,用作卡片中部的低透明度水印 */
@Composable
fun CardEmblemShape(
    emblem: CardEmblem,
    color: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier.size(size)) {
        drawEmblem(emblem, color, this.size.minDimension)
    }
}

private fun DrawScope.drawEmblem(emblem: CardEmblem, color: Color, box: Float) {
    when (emblem) {
        CardEmblem.BOLT -> drawPath(boltPath(box), color)
        CardEmblem.PLATE -> {
            drawCircle(color, radius = box * 0.46f, style = Stroke(width = box * 0.15f))
            drawCircle(color, radius = box * 0.12f)
        }

        CardEmblem.FLAME -> drawPath(flamePath(box), color)
        CardEmblem.SPARKLE -> drawPath(sparklePath(box), color)
    }
}

/** 闪电:与启动图标同一套坐标(纵向跨度 68 单位) */
private fun DrawScope.boltPath(box: Float): Path {
    val c = center
    val s = box / 68f
    val points = listOf(
        12f to -34f,
        -16f to 3f,
        -2f to 3f,
        -11f to 34f,
        18f to -8f,
        4f to -8f
    )
    return Path().apply {
        moveTo(c.x + points[0].first * s, c.y + points[0].second * s)
        for (i in 1 until points.size) {
            lineTo(c.x + points[i].first * s, c.y + points[i].second * s)
        }
        close()
    }
}

private fun DrawScope.flamePath(box: Float): Path {
    val w = box
    val h = box
    val left = center.x - w / 2f
    val top = center.y - h / 2f
    fun x(p: Float) = left + w * p
    fun y(p: Float) = top + h * p
    return Path().apply {
        moveTo(x(0.50f), y(0.04f))
        cubicTo(x(0.72f), y(0.30f), x(0.88f), y(0.46f), x(0.88f), y(0.64f))
        cubicTo(x(0.88f), y(0.84f), x(0.71f), y(0.96f), x(0.50f), y(0.96f))
        cubicTo(x(0.29f), y(0.96f), x(0.12f), y(0.84f), x(0.12f), y(0.64f))
        cubicTo(x(0.12f), y(0.46f), x(0.28f), y(0.30f), x(0.50f), y(0.04f))
        close()
    }
}

private fun DrawScope.sparklePath(box: Float): Path {
    val c = center
    val r = box / 2f
    val inner = r * 0.22f
    return Path().apply {
        moveTo(c.x, c.y - r)
        lineTo(c.x + inner, c.y - inner)
        lineTo(c.x + r, c.y)
        lineTo(c.x + inner, c.y + inner)
        lineTo(c.x, c.y + r)
        lineTo(c.x - inner, c.y + inner)
        lineTo(c.x - r, c.y)
        lineTo(c.x - inner, c.y - inner)
        close()
    }
}
```

### 14.26 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/ui/components/Components.kt

| Attribute | Value |
|---|---|
| ID | `SRC-026` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/ui/components/Components.kt` |
| Module | :app (UI / Components) |
| Responsibility | Compile-time @DrawableRes exerciseDrawableRes() mapper, ExerciseImage, IncitusMark, PauseGlyph, DragHandleGlyph, and Haptics (VibratorManager / Vibrator) |
| Original LOC | 197 |
| Byte Size | 7199 |
| SHA-256 | `ad7e684577d001bcd672f2b2967f96fda8ed97ba06d2c47c908b9050580baa9c` |
| Inclusion Status | `FULL` |
| Important Dependencies | com.incitus.R, Exercise, android.os.Vibrator/VibratorManager |
| Important Callers | WorkoutScreen, PlanEditorScreen, ShareCardScreen |

**Source Code:**

```kotlin
package com.incitus.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.incitus.R
import com.incitus.domain.Exercise

/**
 * 按命名契约映射动作配图资源 ID，避免运行时 `resources.getIdentifier` 反射查找
 * 与 `UnusedResources` 误报。
 */
@DrawableRes
fun exerciseDrawableRes(audioPrefix: String): Int = when (audioPrefix) {
    "jumping_jacks" -> R.drawable.name_jumping_jacks
    "plate_halo" -> R.drawable.name_plate_halo
    "plate_diagonal_chop" -> R.drawable.name_plate_diagonal_chop
    "squat_chest_press" -> R.drawable.name_squat_chest_press
    "high_knees" -> R.drawable.name_high_knees
    "front_plate_raise" -> R.drawable.name_front_plate_raise
    "goblet_squat" -> R.drawable.name_goblet_squat
    "plate_thruster" -> R.drawable.name_plate_thruster
    "skater_hops" -> R.drawable.name_skater_hops
    "standing_plate_press" -> R.drawable.name_standing_plate_press
    "plate_shoulder_carry" -> R.drawable.name_plate_shoulder_carry
    "plate_pickup" -> R.drawable.name_plate_pickup
    "star_jumps" -> R.drawable.name_star_jumps
    "plate_triceps_ext" -> R.drawable.name_plate_triceps_ext
    "single_leg_rdl" -> R.drawable.name_single_leg_rdl
    "reverse_lunge_twist" -> R.drawable.name_reverse_lunge_twist
    "plate_squat_jack_press" -> R.drawable.name_plate_squat_jack_press
    else -> 0
}

/**
 * 按 v3.1 命名契约 `name_<audioPrefix>.webp` 渲染动作配图（存放于 `drawable-nodpi`）。
 */
@Composable
fun ExerciseImage(
    exercise: Exercise,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    val resId = exerciseDrawableRes(exercise.audioPrefix)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (resId != 0) {
            Image(
                painter = painterResource(id = resId),
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                painter = painterResource(android.R.drawable.ic_menu_gallery),
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(72.dp)
            )
        }
    }
}

/**
 * 品牌标记:深色圆盘 + 贯穿它的黄色闪电,与启动图标同一套几何。
 * 传入尺寸对应 108×108 的图标画布。
 */
@Composable
fun IncitusMark(
    modifier: Modifier = Modifier,
    circleColor: Color = Color(0xFF0D0D0D),
    boltColor: Color = Color(0xFFFFD600)
) {
    Canvas(modifier = modifier) {
        val scale = size.minDimension / 108f
        val c = center
        drawCircle(color = circleColor, radius = 27f * scale, center = c)

        val points = listOf(
            12f to -34f,
            -16f to 3f,
            -2f to 3f,
            -11f to 34f,
            18f to -8f,
            4f to -8f
        )
        val path = Path().apply {
            moveTo(c.x + points[0].first * scale, c.y + points[0].second * scale)
            for (i in 1 until points.size) {
                lineTo(c.x + points[i].first * scale, c.y + points[i].second * scale)
            }
            close()
        }
        drawPath(path, boltColor)
    }
}

/**
 * 暂停图标(两条圆角竖条)。自绘以避免引入 material-icons-extended 增加包体。
 */
@Composable
fun PauseGlyph(color: Color, size: Dp = 26.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val barWidth = this.size.width * 0.26f
        val radius = barWidth / 2f
        val top = this.size.height * 0.12f
        val height = this.size.height * 0.76f
        drawRoundRect(
            color = color,
            topLeft = Offset(this.size.width * 0.16f, top),
            size = androidx.compose.ui.geometry.Size(barWidth, height),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(this.size.width * 0.58f, top),
            size = androidx.compose.ui.geometry.Size(barWidth, height),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius)
        )
    }
}

/** 拖拽把手图标(三条横线)。 */
@Composable
fun DragHandleGlyph(color: Color, size: Dp = 22.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val stroke = this.size.height * 0.09f
        val inset = this.size.width * 0.12f
        listOf(0.28f, 0.5f, 0.72f).forEach { y ->
            drawLine(
                color = color,
                start = Offset(inset, this.size.height * y),
                end = Offset(this.size.width - inset, this.size.height * y),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * 震动工具。换边动作在相位第 15s 触发(F12 / §5.1)。
 */
object Haptics {

    fun sideSwitch(context: Context, level: Int) {
        if (level <= 0) return
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator == null || !vibrator.hasVibrator()) return
        val durationMs = if (level >= 2) 140L else 60L
        val amplitude = if (level >= 2) VibrationEffect.DEFAULT_AMPLITUDE else 90
        runCatching {
            vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
        }
    }

    fun tap(context: Context, level: Int) {
        if (level <= 0) return
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return
        if (!vibrator.hasVibrator()) return
        runCatching {
            vibrator.vibrate(VibrationEffect.createOneShot(20L, if (level >= 2) 120 else 60))
        }
    }
}
```

### 14.27 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/ui/theme/IncitusPalette.kt

| Attribute | Value |
|---|---|
| ID | `SRC-027` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/ui/theme/IncitusPalette.kt` |
| Module | :app (UI / Theme) |
| Responsibility | 5 Morandi low-saturation workout/rest color palettes (light background, dark accent, dark background) & contentOn luminance helper |
| Original LOC | 126 |
| Byte Size | 4638 |
| SHA-256 | `fa48033308669cc035efd5caf51b4e21fc98833f1015c8f72fdba3f3e8046712` |
| Inclusion Status | `FULL` |
| Important Dependencies | androidx.compose.ui.graphics.Color |
| Important Callers | Theme, WorkoutScreen, HistoryScreen, SettingsScreen, ShareCardScreen, IncitusUiTest |

**Source Code:**

```kotlin
package com.incitus.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * 训练相位配色(§6.2)。训练相位色独立于 Material ColorScheme,
 * 因此不受 Android 12+ Dynamic Color 影响。
 *
 * v3.1 起整体改为低饱和(莫兰迪 / 性冷淡)取向:主色仍是橙色,
 * 但明度与饱和度都压低,长时间盯着不刺眼。
 *
 * 每种配色提供三种用途:
 *  - [workColor] / [restColor]       浅色模式下的**铺底**色
 *  - [workColorDark] / [restColorDark] 深色模式下的**强调**色(文字、图标、按钮)
 *  - [workColorDeep] / [restColorDeep] 深色模式下的**铺底**色
 *
 * 强调色与铺底色分离,是因为深色模式下"整屏背景要够暗"和
 * "强调色要在深色底上看得清"这两个诉求方向相反。
 */
data class IncitusPalette(
    val key: String,
    val label: String,
    val workColor: Color,
    val restColor: Color,
    val workColorDark: Color,
    val restColorDark: Color,
    val workColorDeep: Color,
    val restColorDeep: Color,
    val scene: String
) {
    /** 强调色:用于文字、图标、按钮 */
    fun work(isDark: Boolean): Color = if (isDark) workColorDark else workColor
    fun rest(isDark: Boolean): Color = if (isDark) restColorDark else restColor

    /** 铺底色:用于训练屏整屏背景 */
    fun workBackground(isDark: Boolean): Color = if (isDark) workColorDeep else workColor
    fun restBackground(isDark: Boolean): Color = if (isDark) restColorDeep else restColor
}

object IncitusPalettes {

    val all: List<IncitusPalette> = listOf(
        IncitusPalette(
            key = "clay_orange",
            label = "陶土橙",
            workColor = Color(0xFFD2694A),
            restColor = Color(0xFF7C8FA3),
            workColorDark = Color(0xFFDF8A6C),
            restColorDark = Color(0xFF9DB0C2),
            workColorDeep = Color(0xFF8E4A34),
            restColorDeep = Color(0xFF3E4A57),
            scene = "主色调,低饱和橙,克制但有温度"
        ),
        IncitusPalette(
            key = "haze_blue",
            label = "雾霾蓝",
            workColor = Color(0xFF6F8AA6),
            restColor = Color(0xFF8E9E8B),
            workColorDark = Color(0xFF93AAC2),
            restColorDark = Color(0xFFA9B8A5),
            workColorDeep = Color(0xFF3C4E60),
            restColorDeep = Color(0xFF45503F),
            scene = "冷静,长时间训练不刺眼"
        ),
        IncitusPalette(
            key = "sage",
            label = "鼠尾草绿",
            workColor = Color(0xFF7E9478),
            restColor = Color(0xFFA98E76),
            workColorDark = Color(0xFFA0B69A),
            restColorDark = Color(0xFFC3A98F),
            workColorDeep = Color(0xFF47543F),
            restColorDeep = Color(0xFF5C4A3A),
            scene = "自然,有呼吸感"
        ),
        IncitusPalette(
            key = "dusty_violet",
            label = "灰紫",
            workColor = Color(0xFF96839A),
            restColor = Color(0xFF7C8FA3),
            workColorDark = Color(0xFFB5A2B8),
            restColorDark = Color(0xFF9DB0C2),
            workColorDeep = Color(0xFF4F4253),
            restColorDeep = Color(0xFF3E4A57),
            scene = "安静的高级灰"
        ),
        IncitusPalette(
            key = "oat",
            label = "燕麦",
            workColor = Color(0xFFA98A66),
            restColor = Color(0xFF7E9478),
            workColorDark = Color(0xFFC4A582),
            restColorDark = Color(0xFFA0B69A),
            workColorDeep = Color(0xFF5E4B36),
            restColorDeep = Color(0xFF47543F),
            scene = "温暖的米色基调"
        )
    )

    fun of(index: Int): IncitusPalette = all.getOrElse(index) { all[0] }
}

/**
 * 依据背景亮度选择前景色。阈值取 0.32:
 * 浅色模式铺底(如陶土橙 0.24)用白字,深色模式铺底(0.08 左右)用白字,
 * 深色模式强调色(0.35 左右)用深字,都能拿到足够对比度。
 */
fun contentOn(background: Color): Color =
    if (background.luminance() > 0.32f) Color(0xFF1A1817) else Color(0xFFFDFCFA)

/** 同色系更深一档,用于渐变收尾。 */
fun Color.deepen(factor: Float = 0.22f): Color = Color(
    red = red * (1f - factor),
    green = green * (1f - factor),
    blue = blue * (1f - factor),
    alpha = alpha
)

/** 同色系更浅一档,用于渐变起手。 */
fun Color.lighten(factor: Float = 0.18f): Color = Color(
    red = red + (1f - red) * factor,
    green = green + (1f - green) * factor,
    blue = blue + (1f - blue) * factor,
    alpha = alpha
)
```

### 14.28 SOURCE FILE: INCITUS-Android/app/src/main/java/com/incitus/ui/theme/Theme.kt

| Attribute | Value |
|---|---|
| ID | `SRC-028` |
| Original Path | `INCITUS-Android/app/src/main/java/com/incitus/ui/theme/Theme.kt` |
| Module | :app (UI / Theme) |
| Responsibility | IncitusTheme Material 3 ColorScheme builder with dynamic color support (API 31+) and CountdownTextStyle |
| Original LOC | 117 |
| Byte Size | 4384 |
| SHA-256 | `d02d673a84b5519581044487a8e93d5b81433988d797874d52900530156718cd` |
| Inclusion Status | `FULL` |
| Important Dependencies | IncitusPalettes, MaterialTheme |
| Important Callers | MainActivity, IncitusUiTest |

**Source Code:**

```kotlin
package com.incitus.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val LocalIncitusPalette = staticCompositionLocalOf { IncitusPalettes.all[0] }
val LocalIsDarkTheme = staticCompositionLocalOf { false }

private val LightBackground = Color(0xFFF5F3F0)
private val LightSurface = Color(0xFFFCFBF9)
private val DarkBackground = Color(0xFF151413)
private val DarkSurface = Color(0xFF1E1C1B)

private val IncitusTypography = Typography().let { base ->
    base.copy(
        displayLarge = base.displayLarge.copy(fontWeight = FontWeight.Bold),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold)
    )
}

/** 超大倒计时数字专用样式(§6.3:110sp)。 */
val CountdownTextStyle = TextStyle(
    fontSize = 110.sp,
    lineHeight = 116.sp,
    fontWeight = FontWeight.Black,
    letterSpacing = (-4).sp,
    fontFeatureSettings = "tnum"
)

@Composable
fun IncitusTheme(
    darkTheme: Boolean,
    dynamicColor: Boolean,
    paletteIndex: Int,
    content: @Composable () -> Unit
) {
    val palette = IncitusPalettes.of(paletteIndex)
    val context = LocalContext.current

    val baseScheme = if (darkTheme) {
        val work = palette.workColorDark
        darkColorScheme(
            primary = work,
            onPrimary = contentOn(work),
            primaryContainer = lerp(work, DarkSurface, 0.76f),
            onPrimaryContainer = lerp(work, Color.White, 0.55f),
            secondary = palette.restColorDark,
            onSecondary = contentOn(palette.restColorDark),
            secondaryContainer = lerp(work, DarkSurface, 0.72f),
            onSecondaryContainer = lerp(work, Color.White, 0.55f),
            background = DarkBackground,
            onBackground = Color(0xFFEDEAE6),
            surface = DarkSurface,
            onSurface = Color(0xFFEDEAE6),
            surfaceVariant = Color(0xFF2A2725),
            onSurfaceVariant = Color(0xFFA8A29B),
            surfaceContainer = Color(0xFF1B1918),
            surfaceContainerHigh = Color(0xFF262322),
            outline = Color(0xFF5E5854),
            outlineVariant = Color(0xFF383432)
        )
    } else {
        val work = palette.workColor
        lightColorScheme(
            primary = work,
            onPrimary = contentOn(work),
            primaryContainer = lerp(work, LightBackground, 0.84f),
            onPrimaryContainer = lerp(work, Color.Black, 0.28f),
            secondary = palette.restColor,
            onSecondary = contentOn(palette.restColor),
            secondaryContainer = lerp(work, LightBackground, 0.84f),
            onSecondaryContainer = lerp(work, Color.Black, 0.28f),
            background = LightBackground,
            onBackground = Color(0xFF1E1C1A),
            surface = LightSurface,
            onSurface = Color(0xFF1E1C1A),
            surfaceVariant = Color(0xFFECE8E3),
            onSurfaceVariant = Color(0xFF6A645E),
            surfaceContainer = Color(0xFFFCFBF9),
            surfaceContainerHigh = Color(0xFFF0EDE8),
            outline = Color(0xFFA9A29B),
            outlineVariant = Color(0xFFDED8D1)
        )
    }

    val scheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        baseScheme
    }

    CompositionLocalProvider(
        LocalIncitusPalette provides palette,
        LocalIsDarkTheme provides darkTheme
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = IncitusTypography,
            content = content
        )
    }
}
```

### 14.29 SOURCE FILE: INCITUS-Android/app/src/main/AndroidManifest.xml

| Attribute | Value |
|---|---|
| ID | `SRC-029` |
| Original Path | `INCITUS-Android/app/src/main/AndroidManifest.xml` |
| Module | :app (Manifest) |
| Responsibility | App permissions, IncitusApp, SingleTop MainActivity with configChanges, dataSync WorkoutService, FileProvider |
| Original LOC | 54 |
| Byte Size | 2289 |
| SHA-256 | `ccd99891e09bd63582e78c5ef4ae9068d13e459d5e8fe68a6a43217d360c0ec4` |
| Inclusion Status | `FULL` |
| Important Dependencies | IncitusApp, MainActivity, WorkoutService, file_paths.xml |
| Important Callers | Android OS / AGP |

**Source Code:**

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_DATA_SYNC" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.VIBRATE" />
    <uses-permission android:name="android.permission.WAKE_LOCK" />
    <!-- 仅 Android 9 及以下保存分享卡片到相册时需要;10+ 走 MediaStore 无需权限 -->
    <uses-permission
        android:name="android.permission.WRITE_EXTERNAL_STORAGE"
        android:maxSdkVersion="28" />

    <application
        android:name=".IncitusApp"
        android:allowBackup="true"
        android:dataExtractionRules="@xml/data_extraction_rules"
        android:fullBackupContent="@xml/backup_rules"
        android:icon="@mipmap/ic_launcher"
        android:label="@string/app_name"
        android:roundIcon="@mipmap/ic_launcher_round"
        android:supportsRtl="true"
        android:theme="@style/Theme.Incitus">

        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:configChanges="orientation|screenSize|screenLayout|keyboardHidden|uiMode"
            android:launchMode="singleTop"
            android:theme="@style/Theme.Incitus"
            android:windowSoftInputMode="adjustResize">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <service
            android:name=".service.WorkoutService"
            android:exported="false"
            android:foregroundServiceType="dataSync" />

        <provider
            android:name="androidx.core.content.FileProvider"
            android:authorities="${applicationId}.fileprovider"
            android:exported="false"
            android:grantUriPermissions="true">
            <meta-data
                android:name="android.support.FILE_PROVIDER_PATHS"
                android:resource="@xml/file_paths" />
        </provider>
    </application>

</manifest>
```

### 14.30 SOURCE FILE: INCITUS-Android/build.gradle.kts

| Attribute | Value |
|---|---|
| ID | `SRC-030` |
| Original Path | `INCITUS-Android/build.gradle.kts` |
| Module | Root Gradle Project |
| Responsibility | Root Gradle plugin declarations (AGP 8.7.3, Kotlin 2.0.20, Compose plugin, KSP 2.0.20-1.0.25) |
| Original LOC | 6 |
| Byte Size | 287 |
| SHA-256 | `eaebd211f0299e66c297f14569d2be7a00bfd3085d8aadbc8a726fa6f4837ddc` |
| Inclusion Status | `FULL` |
| Important Dependencies | Gradle Plugin Portal / Google Maven |
| Important Callers | Gradle build |

**Source Code:**

```kotlin
plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.0.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.20" apply false
    id("com.google.devtools.ksp") version "2.0.20-1.0.25" apply false
}
```

### 14.31 SOURCE FILE: INCITUS-Android/app/build.gradle.kts

| Attribute | Value |
|---|---|
| ID | `SRC-031` |
| Original Path | `INCITUS-Android/app/build.gradle.kts` |
| Module | :app (Gradle Build) |
| Responsibility | Android application config (minSdk 26, targetSdk 35, versionCode 310, versionName 3.1, conditional signing, R8/Lint, KSP Room schemaLocation, ciApi34 GMD, dependencies) |
| Original LOC | 149 |
| Byte Size | 4859 |
| SHA-256 | `7f8ff8bcdb395cf12c6c176faf5b07580a3fe72063a875a2a1e9da3200c3e15c` |
| Inclusion Status | `FULL` |
| Important Dependencies | build.gradle.kts, keystore.properties (optional) |
| Important Callers | Gradle / AGP / CI |

**Source Code:**

```kotlin
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
}

android {
    namespace = "com.incitus"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.incitus"
        minSdk = 26
        targetSdk = 35
        versionCode = 310
        versionName = "3.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }
        resourceConfigurations += listOf("zh", "en")
    }

    signingConfigs {
        if (keystorePropsFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (keystorePropsFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf("-opt-in=kotlin.RequiresOptIn")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/DEPENDENCIES")
        }
    }

    testOptions {
        unitTests {
            isReturnDefaultValues = true
            isIncludeAndroidResources = false
        }
        managedDevices {
            localDevices {
                create("ciApi34") {
                    device = "Pixel 6"
                    apiLevel = 34
                    systemImageSource = "aosp-atd"
                }
            }
        }
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
    }

    sourceSets {
        getByName("androidTest").assets.srcDir("$projectDir/schemas")
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("sh.calvin.reorderable:reorderable:2.4.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")

    androidTestImplementation(platform("androidx.compose:compose-bom:2024.09.03"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:core:1.7.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.room:room-testing:2.6.1")
    androidTestImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
}
```

### 14.32 SOURCE FILE: INCITUS-Android/settings.gradle.kts

| Attribute | Value |
|---|---|
| ID | `SRC-032` |
| Original Path | `INCITUS-Android/settings.gradle.kts` |
| Module | Root Gradle Project |
| Responsibility | Plugin/dependency repository management & :app module inclusion |
| Original LOC | 24 |
| Byte Size | 532 |
| SHA-256 | `9b7d413925ac35ceee918c2d4df88be4dc59a79686960540fec686ba59665580` |
| Inclusion Status | `FULL` |
| Important Dependencies | Google, MavenCentral, GradlePluginPortal |
| Important Callers | Gradle |

**Source Code:**

```kotlin
pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "INCITUS"
include(":app")
```

### 14.33 SOURCE FILE: INCITUS-Android/gradle.properties

| Attribute | Value |
|---|---|
| ID | `SRC-033` |
| Original Path | `INCITUS-Android/gradle.properties` |
| Module | Root Gradle Project |
| Responsibility | JVM memory (-Xmx3072m), parallel/caching flags, AndroidX & nonTransitiveRClass settings |
| Original LOC | 6 |
| Byte Size | 185 |
| SHA-256 | `790bf5fa73dce25eb0078ede62d2cb8c003e60d24cdbc51cc65a276e76093e07` |
| Inclusion Status | `FULL` |
| Important Dependencies | Gradle daemon |
| Important Callers | Gradle |

**Source Code:**

```properties
org.gradle.jvmargs=-Xmx3072m -Dfile.encoding=UTF-8
org.gradle.parallel=true
org.gradle.caching=true
android.useAndroidX=true
android.nonTransitiveRClass=true
kotlin.code.style=official
```

### 14.34 SOURCE FILE: INCITUS-Android/gradle/wrapper/gradle-wrapper.properties

| Attribute | Value |
|---|---|
| ID | `SRC-034` |
| Original Path | `INCITUS-Android/gradle/wrapper/gradle-wrapper.properties` |
| Module | Gradle Wrapper |
| Responsibility | Pins Gradle 8.9 binary distribution URL & wrapper settings |
| Original LOC | 7 |
| Byte Size | 250 |
| SHA-256 | `3d91f0932da99885c41e9dc4e85c9f9a2d3bfef4f0ad87473014dc0827a94884` |
| Inclusion Status | `FULL` |
| Important Dependencies | services.gradle.org |
| Important Callers | gradlew / gradlew.bat |

**Source Code:**

```properties
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-8.9-bin.zip
networkTimeout=10000
validateDistributionUrl=true
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
```

### 14.35 SOURCE FILE: INCITUS-Android/app/proguard-rules.pro

| Attribute | Value |
|---|---|
| ID | `SRC-035` |
| Original Path | `INCITUS-Android/app/proguard-rules.pro` |
| Module | :app (R8 / ProGuard) |
| Responsibility | Keep rules for Room entities/DB, Media3 ExoPlayer, Kotlin Coroutines volatiles, and FileProvider |
| Original LOC | 16 |
| Byte Size | 549 |
| SHA-256 | `36492bde1347753c01a7a8100905abd1c5108bea125c596c2503cc53f252873a` |
| Inclusion Status | `FULL` |
| Important Dependencies | AGP R8 |
| Important Callers | assembleRelease |

**Source Code:**

```proguard
# INCITUS v3.0 - R8 rules

# Room entities / generated impls
-keep class com.incitus.data.db.** { *; }
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Media3 / ExoPlayer (consumer rules already shipped, keep for safety)
-dontwarn androidx.media3.**

# Kotlin metadata for reflection-free Compose is fine, but keep coroutines internals
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }
-dontwarn kotlinx.coroutines.**

# Keep FileProvider
-keep class androidx.core.content.FileProvider { *; }
```

### 14.36 SOURCE FILE: INCITUS-Android/app/schemas/com.incitus.data.db.AppDatabase/1.json

| Attribute | Value |
|---|---|
| ID | `SRC-036` |
| Original Path | `INCITUS-Android/app/schemas/com.incitus.data.db.AppDatabase/1.json` |
| Module | :app (Room Schema) |
| Responsibility | Exported Room v1 SQLite schema JSON for workout_history, workout_plan, exercise_def |
| Original LOC | 158 |
| Byte Size | 4677 |
| SHA-256 | `988ef014350c430e6180b0ad3663c826e7bbd678875a01dfefb58617fd64838d` |
| Inclusion Status | `FULL` |
| Important Dependencies | KSP room-compiler |
| Important Callers | AppDatabaseIntegrationTest (MigrationTestHelper) |

**Source Code:**

```json
{
  "formatVersion": 1,
  "database": {
    "version": 1,
    "identityHash": "05c9b302e465b0f5f931cd16e8e763a9",
    "entities": [
      {
        "tableName": "workout_history",
        "createSql": "CREATE TABLE IF NOT EXISTS `${TABLE_NAME}` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `date` TEXT NOT NULL, `startedAt` INTEGER NOT NULL, `durationSec` INTEGER NOT NULL, `completedAll` INTEGER NOT NULL, `noteText` TEXT)",
        "fields": [
          {
            "fieldPath": "id",
            "columnName": "id",
            "affinity": "INTEGER",
            "notNull": true
          },
          {
            "fieldPath": "date",
            "columnName": "date",
            "affinity": "TEXT",
            "notNull": true
          },
          {
            "fieldPath": "startedAt",
            "columnName": "startedAt",
            "affinity": "INTEGER",
            "notNull": true
          },
          {
            "fieldPath": "durationSec",
            "columnName": "durationSec",
            "affinity": "INTEGER",
            "notNull": true
          },
          {
            "fieldPath": "completedAll",
            "columnName": "completedAll",
            "affinity": "INTEGER",
            "notNull": true
          },
          {
            "fieldPath": "noteText",
            "columnName": "noteText",
            "affinity": "TEXT",
            "notNull": false
          }
        ],
        "primaryKey": {
          "autoGenerate": true,
          "columnNames": [
            "id"
          ]
        },
        "indices": [],
        "foreignKeys": []
      },
      {
        "tableName": "workout_plan",
        "createSql": "CREATE TABLE IF NOT EXISTS `${TABLE_NAME}` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `planName` TEXT NOT NULL, `exerciseIds` TEXT NOT NULL, `totalSec` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
        "fields": [
          {
            "fieldPath": "id",
            "columnName": "id",
            "affinity": "INTEGER",
            "notNull": true
          },
          {
            "fieldPath": "planName",
            "columnName": "planName",
            "affinity": "TEXT",
            "notNull": true
          },
          {
            "fieldPath": "exerciseIds",
            "columnName": "exerciseIds",
            "affinity": "TEXT",
            "notNull": true
          },
          {
            "fieldPath": "totalSec",
            "columnName": "totalSec",
            "affinity": "INTEGER",
            "notNull": true
          },
          {
            "fieldPath": "updatedAt",
            "columnName": "updatedAt",
            "affinity": "INTEGER",
            "notNull": true
          }
        ],
        "primaryKey": {
          "autoGenerate": true,
          "columnNames": [
            "id"
          ]
        },
        "indices": [],
        "foreignKeys": []
      },
      {
        "tableName": "exercise_def",
        "createSql": "CREATE TABLE IF NOT EXISTS `${TABLE_NAME}` (`id` INTEGER NOT NULL, `chineseName` TEXT NOT NULL, `englishName` TEXT NOT NULL, `blockNo` INTEGER NOT NULL, `durationSec` INTEGER NOT NULL, `hasSideSwitch` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        "fields": [
          {
            "fieldPath": "id",
            "columnName": "id",
            "affinity": "INTEGER",
            "notNull": true
          },
          {
            "fieldPath": "chineseName",
            "columnName": "chineseName",
            "affinity": "TEXT",
            "notNull": true
          },
          {
            "fieldPath": "englishName",
            "columnName": "englishName",
            "affinity": "TEXT",
            "notNull": true
          },
          {
            "fieldPath": "blockNo",
            "columnName": "blockNo",
            "affinity": "INTEGER",
            "notNull": true
          },
          {
            "fieldPath": "durationSec",
            "columnName": "durationSec",
            "affinity": "INTEGER",
            "notNull": true
          },
          {
            "fieldPath": "hasSideSwitch",
            "columnName": "hasSideSwitch",
            "affinity": "INTEGER",
            "notNull": true
          }
        ],
        "primaryKey": {
          "autoGenerate": false,
          "columnNames": [
            "id"
          ]
        },
        "indices": [],
        "foreignKeys": []
      }
    ],
    "views": [],
    "setupQueries": [
      "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
      "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '05c9b302e465b0f5f931cd16e8e763a9')"
    ]
  }
}
```

### 14.37 SOURCE FILE: INCITUS-Android/keystore.properties.example

| Attribute | Value |
|---|---|
| ID | `SRC-037` |
| Original Path | `INCITUS-Android/keystore.properties.example` |
| Module | Build Template |
| Responsibility | Sanitized signing configuration template for local release builds |
| Original LOC | 5 |
| Byte Size | 193 |
| SHA-256 | `ae89e546f05d9d9518ad4504fccbb2c20d3a25ae674c7d407d6dcdc8a67d3540` |
| Inclusion Status | `FULL` |
| Important Dependencies | N/A |
| Important Callers | app/build.gradle.kts (when copied to keystore.properties) |

**Source Code:**

```properties
# Copy this file to keystore.properties (gitignored) and provide your own signing keystore
storeFile=keystore/incitus-release.jks
storePassword=CHANGE_ME
keyAlias=incitus
keyPassword=CHANGE_ME
```

### 14.38 SOURCE FILE: INCITUS-Android/build.sh

| Attribute | Value |
|---|---|
| ID | `SRC-038` |
| Original Path | `INCITUS-Android/build.sh` |
| Module | Build Script |
| Responsibility | CLI build wrapper defaulting to ./gradlew with strict JDK 17+ & Android SDK validation |
| Original LOC | 111 |
| Byte Size | 3557 |
| SHA-256 | `cbdc103371228d0306e9ef4c7ac90a3999400caea7ecd7acc911ec2f02c56ca4` |
| Inclusion Status | `FULL` |
| Important Dependencies | gradlew, JDK 17+, Android SDK |
| Important Callers | Developers / Local verification |

**Source Code:**

```bash
#!/bin/bash
# INCITUS v3.1 构建脚本（macOS / Linux）
# 默认使用 Gradle Wrapper（./gradlew）与系统 JDK 17；不再假设仓库内存在可选的 .toolchain/
# 用法: ./build.sh [debug | release | test | lint | all]
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
TOOLCHAIN="$ROOT/../.toolchain"
GRADLE="$ROOT/gradlew"

if [ ! -f "$GRADLE" ]; then
  echo "错误: 未找到 Gradle Wrapper ($GRADLE)。请确认位于 INCITUS-Android 工程目录。" >&2
  exit 1
fi
if [ ! -x "$GRADLE" ]; then
  chmod +x "$GRADLE"
fi

java_major_of() {
  local java_bin="$1"
  local ver
  ver="$("$java_bin" -version 2>&1 | awk -F'"' '/version/ {print $2; exit}')"
  if [[ "$ver" == 1.* ]]; then
    echo "$ver" | cut -d. -f2
  else
    echo "$ver" | cut -d. -f1
  fi
}

select_jdk17() {
  if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
    local maj
    maj="$(java_major_of "$JAVA_HOME/bin/java" || echo 0)"
    if [ "$maj" -ge 17 ] 2>/dev/null; then
      return 0
    fi
    echo "提示: 当前 JAVA_HOME ($JAVA_HOME) 版本为 Java $maj，需要 JDK 17+，继续查找可用 JDK..." >&2
  fi

  if command -v java >/dev/null 2>&1; then
    local sys_java sys_maj sys_home
    sys_java="$(command -v java)"
    sys_maj="$(java_major_of "$sys_java" || echo 0)"
    if [ "$sys_maj" -ge 17 ] 2>/dev/null; then
      sys_home="$("$sys_java" -XshowSettings:properties -version 2>&1 | awk -F'= ' '/java\.home = / {print $2; exit}')"
      if [ -n "$sys_home" ]; then
        export JAVA_HOME="$sys_home"
      fi
      return 0
    fi
  fi

  if [ -x /usr/libexec/java_home ]; then
    local mac_jdk mac_maj
    mac_jdk="$(/usr/libexec/java_home -v 17 -F 2>/dev/null || true)"
    if [ -n "$mac_jdk" ] && [ -x "$mac_jdk/bin/java" ]; then
      mac_maj="$(java_major_of "$mac_jdk/bin/java" || echo 0)"
      if [ "$mac_maj" -ge 17 ] 2>/dev/null; then
        export JAVA_HOME="$mac_jdk"
        export PATH="$JAVA_HOME/bin:$PATH"
        return 0
      fi
    fi
  fi

  # 可选回退：仅当开发者本地额外放置了 .toolchain/ 时使用
  if [ -x "$TOOLCHAIN/jdk-17.0.20.1+1/Contents/Home/bin/java" ]; then
    export JAVA_HOME="$TOOLCHAIN/jdk-17.0.20.1+1/Contents/Home"
    export PATH="$JAVA_HOME/bin:$PATH"
    return 0
  elif [ -x "$TOOLCHAIN/jdk-17.0.20.1+1/bin/java" ]; then
    export JAVA_HOME="$TOOLCHAIN/jdk-17.0.20.1+1"
    export PATH="$JAVA_HOME/bin:$PATH"
    return 0
  fi

  echo "错误: 未检测到 JDK 17+。请安装 Temurin JDK 17 并设置 JAVA_HOME（例如 export JAVA_HOME=/path/to/jdk-17）。" >&2
  exit 1
}

check_android_sdk() {
  if [ -n "${ANDROID_HOME:-}" ] || [ -n "${ANDROID_SDK_ROOT:-}" ]; then
    return 0
  fi
  if [ -f "$ROOT/local.properties" ] && grep -Eq '^sdk\.dir=.+' "$ROOT/local.properties"; then
    return 0
  fi
  echo "错误: 未配置 Android SDK。请设置 ANDROID_HOME，或在 $ROOT/local.properties 中添加 sdk.dir=/path/to/Android/sdk。" >&2
  exit 1
}

select_jdk17
check_android_sdk

cd "$ROOT"

case "${1:-debug}" in
  debug)   "$GRADLE" --no-daemon assembleDebug ;;
  release) "$GRADLE" --no-daemon assembleRelease ;;
  test)    "$GRADLE" --no-daemon testDebugUnitTest ;;
  lint)    "$GRADLE" --no-daemon lintDebug ;;
  all)     "$GRADLE" --no-daemon testDebugUnitTest lintDebug assembleDebug assembleRelease ;;
  *)
    echo "用法: ./build.sh [debug | release | test | lint | all]" >&2
    exit 1
    ;;
esac

echo ""
echo "产物 (${ROOT}/app/build/outputs/apk/):"
find "$ROOT/app/build/outputs/apk" -name "*.apk" -exec ls -lh {} \; 2>/dev/null || true
```

### 14.39 SOURCE FILE: .github/workflows/android-ci.yml

| Attribute | Value |
|---|---|
| ID | `SRC-039` |
| Original Path | `.github/workflows/android-ci.yml` |
| Module | GitHub Actions CI |
| Responsibility | Node 24 CI pipeline: build-and-verify (unit tests, Lint, Debug & unsigned Release) + instrumented-tests (API 34 aosp_atd emulator) |
| Original LOC | 134 |
| Byte Size | 4177 |
| SHA-256 | `134865ce40d226301f51f22d07c42ada64d857c3d26a8755765ef8141728c1de` |
| Inclusion Status | `FULL` |
| Important Dependencies | actions/*@v7/@v6, gradle/actions/setup-gradle@v6, android-emulator-runner@v2 |
| Important Callers | GitHub Actions |

**Source Code:**

```yaml
name: Android CI

on:
  push:
    branches: [ main, "refactor/**", "fix/**", "feature/**" ]
  pull_request:
    branches: [ main ]
  workflow_dispatch:

permissions:
  contents: read

concurrency:
  group: "${{ github.workflow }}-${{ github.ref }}"
  cancel-in-progress: true

jobs:
  build-and-verify:
    runs-on: ubuntu-latest
    timeout-minutes: 25
    defaults:
      run:
        working-directory: INCITUS-Android

    steps:
      - name: Checkout repository
        uses: actions/checkout@v7

      - name: Set up JDK 17
        uses: actions/setup-java@v6
        with:
          distribution: temurin
          java-version: "17"
          problem-matcher: true

      - name: Set up Gradle
        uses: gradle/actions/setup-gradle@v6

      - name: Run Unit Tests
        run: ./gradlew --no-daemon testDebugUnitTest

      - name: Run Android Lint
        run: ./gradlew --no-daemon lintDebug

      - name: Build Debug APK
        run: ./gradlew --no-daemon assembleDebug

      - name: Build Unsigned Release APK (R8 & shrinkResources)
        run: ./gradlew --no-daemon assembleRelease

      - name: Upload Unit Test Report
        if: always()
        uses: actions/upload-artifact@v7
        with:
          name: unit-test-report
          path: INCITUS-Android/app/build/reports/tests/testDebugUnitTest/
          if-no-files-found: ignore

      - name: Upload Lint Report
        if: always()
        uses: actions/upload-artifact@v7
        with:
          name: lint-report
          path: INCITUS-Android/app/build/reports/lint-results-debug.html
          if-no-files-found: ignore

  instrumented-tests:
    # Run instrumented Room & Compose UI tests on PRs targeting main, manual dispatch, or main itself
    if: github.event_name == 'pull_request' || github.event_name == 'workflow_dispatch' || github.ref == 'refs/heads/main'
    runs-on: ubuntu-latest
    timeout-minutes: 35
    defaults:
      run:
        working-directory: INCITUS-Android

    steps:
      - name: Checkout repository
        uses: actions/checkout@v7

      - name: Set up JDK 17
        uses: actions/setup-java@v6
        with:
          distribution: temurin
          java-version: "17"
          problem-matcher: true

      - name: Set up Gradle
        uses: gradle/actions/setup-gradle@v6

      - name: Free disk space & enable KVM permissions
        run: |
          sudo rm -rf /usr/share/dotnet /opt/ghc "$ANDROID_HOME/ndk"* || true
          df -h
          if [ -e /dev/kvm ]; then
            echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules
            sudo udevadm control --reload-rules
            sudo udevadm trigger --name-match=kvm
            sudo chmod 666 /dev/kvm || true
            sudo usermod -aG kvm "$USER" || true
            ls -la /dev/kvm
          else
            echo "KVM not present on runner; android-emulator-runner will auto-detect acceleration"
          fi

      - name: Run Room & Compose UI Instrumented Tests
        uses: reactivecircus/android-emulator-runner@v2
        with:
          api-level: 34
          target: aosp_atd
          arch: x86_64
          profile: Galaxy Nexus
          cores: 2
          ram-size: 2048M
          disk-size: 2048M
          sdcard-path-or-size: 100M
          emulator-boot-timeout: 240
          working-directory: INCITUS-Android
          disable-animations: true
          disable-spellchecker: true
          pre-emulator-launch-script: |
            df -h
            "$ANDROID_HOME/emulator/emulator" -accel-check || true
          emulator-options: -no-window -gpu swiftshader_indirect -no-snapshot -noaudio -no-boot-anim -camera-back none -no-metrics
          script: ./gradlew --no-daemon connectedDebugAndroidTest

      - name: Upload Instrumented Test Reports & Results
        if: always()
        uses: actions/upload-artifact@v7
        with:
          name: instrumented-test-reports
          path: |
            INCITUS-Android/app/build/reports/androidTests/connected/
            INCITUS-Android/app/build/outputs/androidTest-results/connected/
          if-no-files-found: ignore
```

### 14.40 SOURCE FILE: .gitignore

| Attribute | Value |
|---|---|
| ID | `SRC-040` |
| Original Path | `.gitignore` |
| Module | Git Config |
| Responsibility | Excludes OS/IDE caches, .toolchain/, private media scratch dirs, local.properties, keystores, and APKs/AABs |
| Original LOC | 30 |
| Byte Size | 516 |
| SHA-256 | `1bc290e4ec145eb21da36d2a558eaf9e30ce137e8e9afd147cf17f53dd8508fa` |
| Inclusion Status | `FULL` |
| Important Dependencies | Git |
| Important Callers | Repository hygiene |

**Source Code:**

```text
# OS & Editor
.DS_Store
.idea/
*.iml
.workbuddy-ai/

# Local bundled toolchain & legacy scratch folders
.toolchain/
backup_pictures/
generated_animated_webp/

# Android / Gradle build & local secrets
.gradle/
.kotlin/
local.properties
keystore/
keystore.properties
.env
INCITUS-Android/.gradle/
INCITUS-Android/.kotlin/
INCITUS-Android/build/
INCITUS-Android/app/build/
INCITUS-Android/dist/
INCITUS-Android/local.properties
INCITUS-Android/keystore/
INCITUS-Android/keystore.properties
*.jks
*.keystore
*.apk
*.aab
```

### 14.41 SOURCE FILE: INCITUS-Android/app/src/main/res/xml/backup_rules.xml

| Attribute | Value |
|---|---|
| ID | `SRC-041` |
| Original Path | `INCITUS-Android/app/src/main/res/xml/backup_rules.xml` |
| Module | :app (Backup) |
| Responsibility | Legacy Android <= 11 full-backup-content rules covering Room database/, files/datastore/, sharedpref/ |
| Original LOC | 6 |
| Byte Size | 220 |
| SHA-256 | `c90de174086b1fd709c11a2a59e1e540986247ede346ee5f37a120ec238ab063` |
| Inclusion Status | `FULL` |
| Important Dependencies | AndroidManifest.xml |
| Important Callers | Android Auto Backup |

**Source Code:**

```xml
<?xml version="1.0" encoding="utf-8"?>
<full-backup-content>
    <include domain="database" path="." />
    <include domain="file" path="datastore/" />
    <include domain="sharedpref" path="." />
</full-backup-content>
```

### 14.42 SOURCE FILE: INCITUS-Android/app/src/main/res/xml/data_extraction_rules.xml

| Attribute | Value |
|---|---|
| ID | `SRC-042` |
| Original Path | `INCITUS-Android/app/src/main/res/xml/data_extraction_rules.xml` |
| Module | :app (Backup) |
| Responsibility | Android 12+ cloud-backup and device-transfer inclusion rules covering Room database/, files/datastore/, sharedpref/ |
| Original LOC | 13 |
| Byte Size | 468 |
| SHA-256 | `b370f507d53956883013c14b239a5dd9ebf98375f4d50b5e52aa4d0e472a9c62` |
| Inclusion Status | `FULL` |
| Important Dependencies | AndroidManifest.xml |
| Important Callers | Android Backup / D2D Transfer |

**Source Code:**

```xml
<?xml version="1.0" encoding="utf-8"?>
<data-extraction-rules>
    <cloud-backup>
        <include domain="database" path="." />
        <include domain="file" path="datastore/" />
        <include domain="sharedpref" path="." />
    </cloud-backup>
    <device-transfer>
        <include domain="database" path="." />
        <include domain="file" path="datastore/" />
        <include domain="sharedpref" path="." />
    </device-transfer>
</data-extraction-rules>
```

### 14.43 SOURCE FILE: INCITUS-Android/app/src/main/res/xml/file_paths.xml

| Attribute | Value |
|---|---|
| ID | `SRC-043` |
| Original Path | `INCITUS-Android/app/src/main/res/xml/file_paths.xml` |
| Module | :app (FileProvider) |
| Responsibility | Exposes cacheDir/shared/ via FileProvider for ACTION_SEND share card PNGs |
| Original LOC | 4 |
| Byte Size | 104 |
| SHA-256 | `a847e372b6f5b3295bd9cfad4ffa73502281e14ef2badca81f5483269055cce6` |
| Inclusion Status | `FULL` |
| Important Dependencies | ShareCardRenderer, AndroidManifest.xml |
| Important Callers | System Sharesheet |

**Source Code:**

```xml
<?xml version="1.0" encoding="utf-8"?>
<paths>
    <cache-path name="shared" path="shared/" />
</paths>
```

### 14.44 SOURCE FILE: INCITUS-Android/app/src/main/res/values/strings.xml

| Attribute | Value |
|---|---|
| ID | `SRC-044` |
| Original Path | `INCITUS-Android/app/src/main/res/values/strings.xml` |
| Module | :app (Resources) |
| Responsibility | App name & notification channel strings |
| Original LOC | 6 |
| Byte Size | 282 |
| SHA-256 | `4cc916213b6902ab2bcec19b36cf61d66a6fd9ad8cb6943849cd969c1aa15d67` |
| Inclusion Status | `FULL` |
| Important Dependencies | R.string |
| Important Callers | AndroidManifest.xml, WorkoutService |

**Source Code:**

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">INCITUS</string>
    <string name="channel_workout_name">训练进行中</string>
    <string name="channel_workout_desc">显示当前动作与倒计时,避免训练被系统中断</string>
</resources>
```

### 14.45 SOURCE FILE: INCITUS-Android/app/src/main/res/values/colors.xml

| Attribute | Value |
|---|---|
| ID | `SRC-045` |
| Original Path | `INCITUS-Android/app/src/main/res/values/colors.xml` |
| Module | :app (Resources) |
| Responsibility | Light window background & launcher background colors |
| Original LOC | 5 |
| Byte Size | 173 |
| SHA-256 | `c0a14cb8e3c207586328de9e9927f17e235db4fd1db111a41285d0b610ffe6ab` |
| Inclusion Status | `FULL` |
| Important Dependencies | R.color |
| Important Callers | themes.xml, ic_launcher |

**Source Code:**

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="ic_launcher_background">#FF7A00</color>
    <color name="incitus_window_bg">#F5F3F0</color>
</resources>
```

### 14.46 SOURCE FILE: INCITUS-Android/app/src/main/res/values-night/colors.xml

| Attribute | Value |
|---|---|
| ID | `SRC-046` |
| Original Path | `INCITUS-Android/app/src/main/res/values-night/colors.xml` |
| Module | :app (Resources) |
| Responsibility | Night window background color (#151413) |
| Original LOC | 4 |
| Byte Size | 116 |
| SHA-256 | `01d225da416095ac572cb54766870c2cfdd155a690b08ab97646bbc7e78bcc3c` |
| Inclusion Status | `FULL` |
| Important Dependencies | R.color |
| Important Callers | values-night/themes.xml |

**Source Code:**

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="incitus_window_bg">#151413</color>
</resources>
```

### 14.47 SOURCE FILE: INCITUS-Android/app/src/main/res/values/themes.xml

| Attribute | Value |
|---|---|
| ID | `SRC-047` |
| Original Path | `INCITUS-Android/app/src/main/res/values/themes.xml` |
| Module | :app (Resources) |
| Responsibility | Base light splash/window theme prior to Compose first frame |
| Original LOC | 9 |
| Byte Size | 460 |
| SHA-256 | `0a0e481dac2b4a0e71c49003ae71ced8c67e8e5b93cb6559c99a2f856b3f6931` |
| Inclusion Status | `FULL` |
| Important Dependencies | colors.xml |
| Important Callers | AndroidManifest.xml |

**Source Code:**

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <style name="Theme.Incitus" parent="android:Theme.Material.Light.NoActionBar">
        <item name="android:windowBackground">@color/incitus_window_bg</item>
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:navigationBarColor">@android:color/transparent</item>
        <item name="android:windowLightStatusBar">true</item>
    </style>
</resources>
```

### 14.48 SOURCE FILE: INCITUS-Android/app/src/main/res/values-night/themes.xml

| Attribute | Value |
|---|---|
| ID | `SRC-048` |
| Original Path | `INCITUS-Android/app/src/main/res/values-night/themes.xml` |
| Module | :app (Resources) |
| Responsibility | Base dark splash/window theme avoiding white cold-start flash |
| Original LOC | 9 |
| Byte Size | 455 |
| SHA-256 | `3d3da1b66438079c3cacf0464c6cb57dd5b0df012e0ba3e2636bd3414558e4d5` |
| Inclusion Status | `FULL` |
| Important Dependencies | values-night/colors.xml |
| Important Callers | AndroidManifest.xml |

**Source Code:**

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <style name="Theme.Incitus" parent="android:Theme.Material.NoActionBar">
        <item name="android:windowBackground">@color/incitus_window_bg</item>
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:navigationBarColor">@android:color/transparent</item>
        <item name="android:windowLightStatusBar">false</item>
    </style>
</resources>
```

### 14.49 SOURCE FILE: INCITUS-Android/app/src/main/res/drawable/ic_launcher_foreground.xml

| Attribute | Value |
|---|---|
| ID | `SRC-049` |
| Original Path | `INCITUS-Android/app/src/main/res/drawable/ic_launcher_foreground.xml` |
| Module | :app (Resources) |
| Responsibility | Vector foreground for adaptive launcher icon (0.94 scaled plate + lightning bolt) |
| Original LOC | 37 |
| Byte Size | 1406 |
| SHA-256 | `48d819c81589e7dcf86dabbd8940dd8d945e9cf071d04878f5ea8154907ffe5c` |
| Inclusion Status | `FULL` |
| Important Dependencies | R.drawable |
| Important Callers | ic_launcher.xml |

**Source Code:**

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">

    <!-- 整体内缩 0.94:保持原设计比例,同时让闪电尖端落在圆形遮罩安全区内 -->
    <group
        android:pivotX="54"
        android:pivotY="54"
        android:scaleX="0.94"
        android:scaleY="0.94">

        <!-- 杠铃片:黑色实心圆 -->
        <path
            android:fillColor="#0D0D0D"
            android:pathData="M54,27 A27,27 0 1,1 54,81 A27,27 0 1,1 54,27 Z" />
        <!-- 杠铃片内环纹理 -->
        <path
            android:strokeColor="#1AFFFFFF"
            android:strokeWidth="1.2"
            android:pathData="M54,31.5 A22.5,22.5 0 1,1 54,76.5 A22.5,22.5 0 1,1 54,31.5 Z" />
        <path
            android:strokeColor="#1AFFFFFF"
            android:strokeWidth="1.2"
            android:pathData="M54,47 A7,7 0 1,1 54,61 A7,7 0 1,1 54,47 Z" />

        <!-- 黄色闪电:上下伸出圆外,黑色描边保证在橙底上清晰 -->
        <path
            android:fillColor="#FFD600"
            android:strokeColor="#111111"
            android:strokeWidth="2.2"
            android:strokeLineJoin="round"
            android:pathData="M66,20 L38,57 L52,57 L43,88 L72,46 L58,46 Z" />
    </group>
</vector>
```

### 14.50 SOURCE FILE: INCITUS-Android/app/src/main/res/drawable/ic_launcher_monochrome.xml

| Attribute | Value |
|---|---|
| ID | `SRC-050` |
| Original Path | `INCITUS-Android/app/src/main/res/drawable/ic_launcher_monochrome.xml` |
| Module | :app (Resources) |
| Responsibility | Unused monochrome vector kept in repo (disabled in adaptive icon to avoid unwanted launcher tinting) |
| Original LOC | 18 |
| Byte Size | 668 |
| SHA-256 | `2fe0875b0c767644087f118b5b0e8fdd36ad84245108e8b7bd2f38a5b9eac9d4` |
| Inclusion Status | `FULL` |
| Important Dependencies | R.drawable |
| Important Callers | Currently unused (Lint UnusedResources) |

**Source Code:**

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <group
        android:pivotX="54"
        android:pivotY="54"
        android:scaleX="0.94"
        android:scaleY="0.94">
        <!-- 圆盘外轮廓 + 闪电(镂空效果由 evenOdd 实现) -->
        <path
            android:fillColor="#FFFFFF"
            android:fillType="evenOdd"
            android:pathData="M54,27 A27,27 0 1,1 54,81 A27,27 0 1,1 54,27 Z M66,20 L38,57 L52,57 L43,88 L72,46 L58,46 Z" />
    </group>
</vector>
```

### 14.51 SOURCE FILE: INCITUS-Android/app/src/main/res/drawable/ic_notification.xml

| Attribute | Value |
|---|---|
| ID | `SRC-051` |
| Original Path | `INCITUS-Android/app/src/main/res/drawable/ic_notification.xml` |
| Module | :app (Resources) |
| Responsibility | 24dp white lightning vector icon for WorkoutService notification |
| Original LOC | 11 |
| Byte Size | 427 |
| SHA-256 | `147189d65ec0e366e784c79721f43df1b69cf7512ea12e3bd59d44023fdc8e09` |
| Inclusion Status | `FULL` |
| Important Dependencies | R.drawable |
| Important Callers | WorkoutService.buildNotification |

**Source Code:**

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <!-- 与启动图标同一套闪电形状,缩放到 24dp -->
    <path
        android:fillColor="#FFFFFF"
        android:pathData="M15.2,2 L7,12.9 L11.1,12.9 L8.5,22 L17,9.6 L12.9,9.6 Z" />
</vector>
```

### 14.52 SOURCE FILE: INCITUS-Android/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml

| Attribute | Value |
|---|---|
| ID | `SRC-052` |
| Original Path | `INCITUS-Android/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` |
| Module | :app (Resources) |
| Responsibility | Adaptive launcher icon XML referencing background color and vector foreground |
| Original LOC | 5 |
| Byte Size | 270 |
| SHA-256 | `32715ff646f6b9fef7c321138e4a14556c4a1f98a87b06070b56f41643dad718` |
| Inclusion Status | `FULL` |
| Important Dependencies | colors.xml, ic_launcher_foreground.xml |
| Important Callers | AndroidManifest.xml |

**Source Code:**

```xml
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>
```

### 14.53 SOURCE FILE: INCITUS-Android/app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml

| Attribute | Value |
|---|---|
| ID | `SRC-053` |
| Original Path | `INCITUS-Android/app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml` |
| Module | :app (Resources) |
| Responsibility | Round adaptive launcher icon XML |
| Original LOC | 5 |
| Byte Size | 270 |
| SHA-256 | `32715ff646f6b9fef7c321138e4a14556c4a1f98a87b06070b56f41643dad718` |
| Inclusion Status | `FULL` |
| Important Dependencies | colors.xml, ic_launcher_foreground.xml |
| Important Callers | AndroidManifest.xml |

**Source Code:**

```xml
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>
```

---

## 15. COMPLETE TEST SOURCE CODE

All **6 first-party test files** (`TST-001`..`TST-006`, comprising 58 pure-JVM unit tests + 11 instrumented Room/Compose UI tests) are embedded **100% verbatim** from disk.

### 15.1 TEST FILE: INCITUS-Android/app/src/test/java/com/incitus/domain/WorkoutEngineTest.kt

| Attribute | Value |
|---|---|
| ID | `TST-001` |
| Original Path | `INCITUS-Android/app/src/test/java/com/incitus/domain/WorkoutEngineTest.kt` |
| Module | :app (JVM Unit Test) |
| Responsibility | Verifies 785s schedule, segment lookup(), Block boundaries, 15s side-switch flash, pause/resume drift compensation, skip wakeSignal, 1-2 exercise short plans, rapid operations, Flow termination, and pre-initialized startSession() |
| Original LOC | 405 |
| Byte Size | 13054 |
| SHA-256 | `aa6b4e780f8fe3c66ea3350ce20773b90398e7e1b9c9d0ef962d832c6f18bd59` |
| Inclusion Status | `FULL` |
| Important Dependencies | JUnit 4, kotlinx-coroutines-test, WorkoutEngine, WorkoutTiming, Workout |
| Important Callers | AppViewModel, IncitusApp tests |

**Test Coverage Notes:**
- **Cases**: 27 `@Test` methods.
- **Behaviors Tested**: Schedule totals (785s), PRE_START/EXERCISE/REST/FINISHED `lookup()`, Block 4 back-to-back finale, 15s `sideSwitchFlashing`, pause offset exclusion, `skip()` anchor shifting in running & paused states + `wakeSignal` immediate wakeup, 1- and 2-exercise plans, rapid pause/resume/skip sequences, `startSession()` preservation.
- **Missing Cases**: Real `SystemMonotonicClock` (`SystemClock.elapsedRealtime()`) runtime behavior on Android; multi-threaded stress race beyond sequential unit test calls.

**Source Code:**

```kotlin
package com.incitus.domain

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * WorkoutEngine 计时内核单测(F18 / §13 Prompt 6)。
 */
class WorkoutEngineTest {

    private class FakeClock(var now: Long = 0L) : MonotonicClock {
        override fun nowMs(): Long = now
    }

    private fun engine(clock: FakeClock = FakeClock()) =
        WorkoutEngine(Workout.DEFAULT_EXERCISES, clock)

    // ---------------------------------------------------------- 调度表

    @Test
    fun schedule_total_duration_is_785_seconds() {
        val e = engine()
        assertEquals(785, e.totalDurationSec)
        assertEquals(Workout.TOTAL_DURATION_SEC, e.totalDurationSec)
    }

    @Test
    fun schedule_matches_documented_composition() {
        val schedule = WorkoutTiming.buildSchedule(Workout.DEFAULT_EXERCISES)

        val exercises = schedule.filter { it.phase == WorkoutPhase.EXERCISE }
        val rests = schedule.filter { it.phase == WorkoutPhase.REST }
        val preStart = schedule.filter { it.phase == WorkoutPhase.PRE_START }

        assertEquals(17, exercises.size)
        assertEquals(1, preStart.size)
        assertEquals(5, preStart.first().durationSec)
        assertTrue(exercises.all { it.durationSec == 30 })

        // 动作间 15s × 12 + Block 间 30s × 3 = 15 段休息
        assertEquals(15, rests.size)
        assertEquals(12, rests.count { it.durationSec == 15 })
        assertEquals(3, rests.count { it.durationSec == 30 })

        assertEquals(5 + 17 * 30 + 12 * 15 + 3 * 30, e785())
        assertEquals(785, e785())
    }

    private fun e785() = WorkoutTiming.buildSchedule(Workout.DEFAULT_EXERCISES).last().endSec

    @Test
    fun schedule_has_no_rest_between_last_two_exercises() {
        val schedule = WorkoutTiming.buildSchedule(Workout.DEFAULT_EXERCISES)
        val lastExercise = schedule.last()
        assertEquals(WorkoutPhase.EXERCISE, lastExercise.phase)
        assertEquals(16, lastExercise.exerciseIndex)

        val secondLast = schedule[schedule.lastIndex - 1]
        assertEquals(WorkoutPhase.EXERCISE, secondLast.phase)
        assertEquals(15, secondLast.exerciseIndex)
    }

    // ---------------------------------------------------------- lookup

    @Test
    fun lookup_at_5s_returns_first_exercise() {
        val state = engine().lookup(5)
        assertEquals(WorkoutPhase.EXERCISE, state.phase)
        assertEquals(0, state.currentExerciseIndex)
        assertEquals(0, state.elapsedInPhase)
        assertEquals(30, state.phaseDurationSec)
        assertEquals(1, state.currentBlock)
        assertEquals("开合跳", state.currentExercise.chineseName)
    }

    @Test
    fun lookup_at_35s_returns_first_rest() {
        val state = engine().lookup(35)
        assertEquals(WorkoutPhase.REST, state.phase)
        assertEquals(0, state.elapsedInPhase)
        assertEquals(15, state.phaseDurationSec)
        assertEquals(0, state.currentExerciseIndex)
    }

    @Test
    fun lookup_at_block_boundary_returns_30s_block_rest() {
        // 5 + 4*30 + 3*15 = 170,即 Block1 结束后的 30s 休息
        val state = engine().lookup(170)
        assertEquals(WorkoutPhase.REST, state.phase)
        assertEquals(30, state.phaseDurationSec)
        assertEquals(1, state.currentBlock)

        val next = engine().lookup(200)
        assertEquals(WorkoutPhase.EXERCISE, next.phase)
        assertEquals(4, next.currentExerciseIndex)
        assertEquals(2, next.currentBlock)
    }

    @Test
    fun lookup_at_0s_returns_pre_start() {
        val state = engine().lookup(0)
        assertEquals(WorkoutPhase.PRE_START, state.phase)
        assertEquals(5, state.phaseDurationSec)
    }

    @Test
    fun lookup_at_784s_is_still_exercising() {
        val state = engine().lookup(784)
        assertEquals(WorkoutPhase.EXERCISE, state.phase)
        assertEquals(16, state.currentExerciseIndex)
    }

    @Test
    fun lookup_at_785s_returns_finished() {
        val state = engine().lookup(785)
        assertEquals(WorkoutPhase.FINISHED, state.phase)
        assertEquals(785, state.totalElapsed)
    }

    @Test
    fun lookup_beyond_total_stays_finished() {
        assertEquals(WorkoutPhase.FINISHED, engine().lookup(900).phase)
    }

    @Test
    fun lookup_flags_side_switch_at_15s() {
        // 动作 #2(索引 1)是换边动作,起始于 50s,第 15s 即 65s
        assertEquals(true, engine().lookup(65).sideSwitchFlashing)
        assertEquals(false, engine().lookup(64).sideSwitchFlashing)
        // 非换边动作不闪
        assertEquals(false, engine().lookup(20).sideSwitchFlashing)
    }

    // ---------------------------------------------------------- 暂停 / 恢复

    @Test
    fun pause_freezes_elapsed_and_resume_compensates_offset() {
        val clock = FakeClock(1_000L)
        val e = engine(clock)
        e.startSession()

        clock.now = 1_000L + 10_000L
        assertEquals(10, e.elapsedSeconds())

        e.pause()
        assertTrue(e.isPaused)
        clock.now = 1_000L + 15_000L // 暂停 5s
        assertEquals(10, e.elapsedSeconds())

        e.resume()
        assertFalse(e.isPaused)
        clock.now = 1_000L + 17_000L // 恢复后再走 2s
        assertEquals(12, e.elapsedSeconds())
    }

    // ---------------------------------------------------------- 跳过

    @Test
    fun skip_from_exercise_jumps_to_following_rest() {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()
        clock.now = 10_000L // 动作 1(5-34s)进行中

        e.skip()

        assertEquals(35, e.elapsedSeconds())
        assertEquals(WorkoutPhase.REST, e.lookup(e.elapsedSeconds()).phase)
    }

    @Test
    fun skip_from_rest_jumps_to_next_exercise() {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()
        clock.now = 40_000L // 第一段休息(35-49s)

        e.skip()

        assertEquals(50, e.elapsedSeconds())
        val state = e.lookup(e.elapsedSeconds())
        assertEquals(WorkoutPhase.EXERCISE, state.phase)
        assertEquals(1, state.currentExerciseIndex)
    }

    @Test
    fun skip_while_paused_keeps_paused_state() {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()
        clock.now = 10_000L
        e.pause()
        clock.now = 20_000L

        e.skip()

        assertTrue(e.isPaused)
        assertEquals(35, e.elapsedSeconds())
    }

    @Test
    fun skip_at_last_segment_finishes_workout() {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()
        clock.now = 760_000L // 最后一个动作(755-784s)

        e.skip()

        assertEquals(785, e.elapsedSeconds())
        assertEquals(WorkoutPhase.FINISHED, e.lookup(e.elapsedSeconds()).phase)
    }

    @Test
    fun reset_clears_running_state() {        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()
        clock.now = 5_000L
        e.reset()
        assertFalse(e.isRunning)
        assertEquals(0, e.elapsedSeconds())
        assertEquals(WorkoutPhase.IDLE, e.snapshot().phase)
    }

    @Test
    fun snapshot_carries_running_flag() {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()
        clock.now = 6_000L
        val snap = e.snapshot()
        assertTrue(snap.isRunning)
        assertEquals(WorkoutPhase.EXERCISE, snap.phase)
    }

    // ---------------------------------------------------------- Flow

    @Test
    fun flow_emits_finished_when_clock_reaches_785s() = runTest {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()
        clock.now = 785_000L

        val last = e.start().last()
        assertEquals(WorkoutPhase.FINISHED, last.phase)
        assertTrue(e.isFinished)
    }

    @Test
    fun flow_first_emission_at_100s_is_third_exercise() = runTest {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()
        clock.now = 100_000L

        val first = e.start().first()
        assertEquals(WorkoutPhase.EXERCISE, first.phase)
        assertEquals(2, first.currentExerciseIndex)
    }

    // ---------------------------------------------------------- 进度

    @Test
    fun progress_reaches_one_at_end() {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()
        clock.now = 785_000L
        assertEquals(1f, e.progress(), 0.0001f)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun skip_wakes_running_flow_immediately() = runTest {
        val clock = FakeClock(0L)
        val e = engine(clock)
        val emitted = mutableListOf<WorkoutState>()

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            e.start().collect { emitted += it }
        }
        assertEquals(1, emitted.size)
        assertEquals(WorkoutPhase.PRE_START, emitted.last().phase)

        clock.now = 1_000L
        e.skip()
        runCurrent()

        assertEquals(WorkoutPhase.EXERCISE, emitted.last().phase)
        assertEquals(0, emitted.last().currentExerciseIndex)
        job.cancel()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun skip_while_paused_at_last_segment_finishes_with_paused_cleared() = runTest {
        val clock = FakeClock(0L)
        val e = engine(clock)
        val emitted = mutableListOf<WorkoutState>()
        e.startSession()
        clock.now = 760_000L
        e.pause()

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            e.start().collect { emitted += it }
        }
        assertEquals(WorkoutPhase.EXERCISE, emitted.last().phase)
        assertTrue(emitted.last().isPaused)

        e.skip()
        runCurrent()

        assertEquals(WorkoutPhase.FINISHED, emitted.last().phase)
        assertFalse(emitted.last().isPaused)
        assertTrue(e.isFinished)
        job.cancel()
    }

    @Test
    fun very_short_single_exercise_plan_has_35s_and_no_rest() {
        val shortPlan = listOf(Workout.DEFAULT_EXERCISES.first())
        val e = WorkoutEngine(shortPlan, FakeClock())

        assertEquals(35, e.totalDurationSec)
        assertTrue(e.schedule.none { it.phase == WorkoutPhase.REST })
        assertEquals(WorkoutPhase.PRE_START, e.lookup(4).phase)
        assertEquals(WorkoutPhase.EXERCISE, e.lookup(5).phase)
        assertEquals(WorkoutPhase.EXERCISE, e.lookup(34).phase)
        assertEquals(WorkoutPhase.FINISHED, e.lookup(35).phase)
    }

    @Test
    fun two_exercise_plan_has_back_to_back_finale_without_rest() {
        val twoPlan = Workout.DEFAULT_EXERCISES.take(2)
        val e = WorkoutEngine(twoPlan, FakeClock())

        assertEquals(65, e.totalDurationSec)
        assertTrue(e.schedule.none { it.phase == WorkoutPhase.REST })
        assertEquals(0, e.lookup(34).currentExerciseIndex)
        assertEquals(1, e.lookup(35).currentExerciseIndex)
        assertEquals(WorkoutPhase.FINISHED, e.lookup(65).phase)
    }

    @Test
    fun rapid_consecutive_pause_resume_skip_keeps_monotonic_valid_state() {
        val clock = FakeClock(0L)
        val e = engine(clock)
        e.startSession()

        clock.now = 6_000L
        var lastElapsed = e.elapsedSeconds()

        e.pause()
        clock.now = 8_000L
        e.resume()
        clock.now = 9_000L
        e.skip()
        e.pause()
        e.skip()
        clock.now = 12_000L
        e.resume()

        val snap = e.snapshot()
        assertTrue(snap.elapsedInPhase >= 0)
        assertTrue(e.elapsedSeconds() >= lastElapsed)
        lastElapsed = e.elapsedSeconds()
        assertEquals(50, lastElapsed)
        assertEquals(WorkoutPhase.EXERCISE, snap.phase)
        assertEquals(1, snap.currentExerciseIndex)
        assertFalse(e.isPaused)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun pre_initialized_start_session_preserves_anchor_when_flow_collects() = runTest {
        val clock = FakeClock(10_000L)
        val e = engine(clock)
        e.startSession()
        val snap = e.snapshot()
        assertEquals(WorkoutPhase.PRE_START, snap.phase)
        assertEquals(0, snap.totalElapsed)

        // Advance clock 1s before Flow collection starts; anchor must not be reset
        clock.now = 11_000L
        val emitted = mutableListOf<WorkoutState>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            e.start().collect { emitted += it }
        }
        runCurrent()

        assertEquals(WorkoutPhase.PRE_START, emitted.first().phase)
        assertEquals(1, emitted.first().totalElapsed)
        job.cancel()
    }
}
```

### 15.2 TEST FILE: INCITUS-Android/app/src/test/java/com/incitus/domain/AudioEngineTest.kt

| Attribute | Value |
|---|---|
| ID | `TST-002` |
| Original Path | `INCITUS-Android/app/src/test/java/com/incitus/domain/AudioEngineTest.kt` |
| Module | :app (JVM Unit Test) |
| Responsibility | Verifies Track A/B cue dispatch table, tick deduplication, mute/pause silence, custom halfwaySec, AudioTrack exception isolation, and skip-to-finish halfway suppression |
| Original LOC | 233 |
| Byte Size | 8016 |
| SHA-256 | `0c07382f92336ed3e7d1bee7deca736258a165195c1298256aabf53540b8a5de` |
| Inclusion Status | `FULL` |
| Important Dependencies | JUnit 4, AudioEngine, FakeTrack, WorkoutState, Workout |
| Important Callers | N/A (JVM test) |

**Test Coverage Notes:**
- **Cases**: 15 `@Test` methods.
- **Behaviors Tested**: `workout_start`, `name_<prefix>`, `tip_<prefix>` (+2s delay), `rest_1..3`, `countdown_3..1`, `workout_end` + `cheer_*`, single `workout_halfway` trigger, `enabled=false`, `isPaused=true`, `announceResume()`, custom `halfwaySec`, throwing `AudioTrack` resilience, direct skip to `FINISHED`.
- **Missing Cases**: Actual Media3 `ExoAudioTrack` playback / concurrent MediaCodec hardware contention (covered only conceptually via `runCatching`).

**Source Code:**

```kotlin
package com.incitus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 双轨音频事件表单测(F18 / §9.2)。
 * 用假 AudioTrack 记录播放序列,验证"哪一秒播哪条"。
 */
class AudioEngineTest {

    private class FakeTrack : AudioTrack {
        val played = mutableListOf<String>()
        override fun play(assetName: String) {
            played += assetName
        }

        override fun stop() = Unit
        override fun release() = Unit
    }

    private class Fixture {
        val trackA = FakeTrack()
        val trackB = FakeTrack()
        val engine = AudioEngine(trackA, trackB)
    }

    private fun exerciseState(
        index: Int = 0,
        elapsedInPhase: Int = 0,
        totalElapsed: Int = 5
    ): WorkoutState {
        val ex = Workout.DEFAULT_EXERCISES[index]
        return WorkoutState(
            phase = WorkoutPhase.EXERCISE,
            currentExercise = ex,
            currentExerciseIndex = index,
            elapsedInPhase = elapsedInPhase,
            phaseDurationSec = 30,
            totalElapsed = totalElapsed
        )
    }

    private fun restState(
        elapsedInPhase: Int,
        phaseDurationSec: Int = 15,
        totalElapsed: Int = 35 + elapsedInPhase
    ) = WorkoutState(
        phase = WorkoutPhase.REST,
        currentExercise = Workout.DEFAULT_EXERCISES[0],
        currentExerciseIndex = 0,
        elapsedInPhase = elapsedInPhase,
        phaseDurationSec = phaseDurationSec,
        totalElapsed = totalElapsed
    )

    @Test
    fun pre_start_plays_workout_start_on_track_a() {
        val f = Fixture()
        f.engine.onTick(
            WorkoutState(phase = WorkoutPhase.PRE_START, elapsedInPhase = 0, phaseDurationSec = 5, totalElapsed = 0)
        )
        assertEquals(listOf("workout_start"), f.trackA.played)
        assertTrue(f.trackB.played.isEmpty())
    }

    @Test
    fun exercise_at_0s_plays_name_on_track_a() {
        val f = Fixture()
        f.engine.onTick(exerciseState(index = 0, elapsedInPhase = 0, totalElapsed = 5))
        assertEquals(listOf("name_jumping_jacks"), f.trackA.played)
        assertTrue(f.trackB.played.isEmpty())
    }

    @Test
    fun exercise_at_2s_plays_tip_on_track_b() {
        val f = Fixture()
        f.engine.onTick(exerciseState(index = 3, elapsedInPhase = 2, totalElapsed = 7))
        assertTrue(f.trackA.played.isEmpty())
        assertEquals(listOf("tip_squat_chest_press"), f.trackB.played)
    }

    @Test
    fun rest_plays_rest_cue_then_countdown() {
        val f = Fixture()
        f.engine.onTick(restState(elapsedInPhase = 0))
        f.engine.onTick(restState(elapsedInPhase = 1))
        f.engine.onTick(restState(elapsedInPhase = 2))
        f.engine.onTick(restState(elapsedInPhase = 12)) // 剩余 3s
        f.engine.onTick(restState(elapsedInPhase = 13)) // 剩余 2s
        f.engine.onTick(restState(elapsedInPhase = 14)) // 剩余 1s

        assertEquals(
            listOf("rest_1", "rest_2", "rest_3", "countdown_3", "countdown_2", "countdown_1"),
            f.trackA.played
        )
    }

    @Test
    fun block_rest_also_gets_rest_cue() {
        val f = Fixture()
        f.engine.onTick(restState(elapsedInPhase = 0, phaseDurationSec = 30, totalElapsed = 170))
        assertEquals(listOf("rest_1"), f.trackA.played)
    }

    @Test
    fun finished_plays_end_and_one_cheer() {
        val f = Fixture()
        f.engine.onTick(
            WorkoutState(phase = WorkoutPhase.FINISHED, elapsedInPhase = 0, phaseDurationSec = 0, totalElapsed = 785)
        )
        assertEquals(listOf("workout_end"), f.trackA.played)
        assertEquals(1, f.trackB.played.size)
        assertTrue(f.trackB.played.first().startsWith("cheer_"))
    }

    @Test
    fun halfway_is_played_exactly_once() {
        val f = Fixture()
        f.engine.onTick(exerciseState(index = 11, elapsedInPhase = 27, totalElapsed = 391))
        assertTrue(f.trackB.played.none { it == "workout_halfway" })

        f.engine.onTick(exerciseState(index = 11, elapsedInPhase = 28, totalElapsed = 392))
        assertTrue(f.trackB.played.contains("workout_halfway"))

        f.engine.onTick(exerciseState(index = 11, elapsedInPhase = 29, totalElapsed = 393))
        assertEquals(1, f.trackB.played.count { it == "workout_halfway" })
    }

    @Test
    fun disabled_engine_plays_nothing() {
        val f = Fixture()
        f.engine.enabled = false

        f.engine.onTick(exerciseState(index = 0, elapsedInPhase = 0, totalElapsed = 5))
        f.engine.onTick(exerciseState(index = 0, elapsedInPhase = 2, totalElapsed = 7))
        f.engine.onTick(restState(elapsedInPhase = 12))
        f.engine.onTick(
            WorkoutState(phase = WorkoutPhase.FINISHED, totalElapsed = 785)
        )
        f.engine.announceResume()

        assertTrue(f.trackA.played.isEmpty())
        assertTrue(f.trackB.played.isEmpty())
    }

    @Test
    fun same_tick_is_not_replayed() {
        val f = Fixture()
        val state = exerciseState(index = 0, elapsedInPhase = 0, totalElapsed = 5)
        f.engine.onTick(state)
        f.engine.onTick(state)
        assertEquals(listOf("name_jumping_jacks"), f.trackA.played)
    }

    @Test
    fun resume_announcement_uses_track_a() {
        val f = Fixture()
        f.engine.announceResume()
        assertEquals(listOf("workout_resume"), f.trackA.played)
    }

    @Test
    fun idle_state_is_ignored() {
        val f = Fixture()
        f.engine.onTick(WorkoutState())
        assertTrue(f.trackA.played.isEmpty())
        assertTrue(f.trackB.played.isEmpty())
    }

    @Test
    fun paused_state_does_not_play_audio() {
        val f = Fixture()
        f.engine.onTick(exerciseState(index = 0, elapsedInPhase = 0, totalElapsed = 5).copy(isPaused = true))
        f.engine.onTick(restState(elapsedInPhase = 0).copy(isPaused = true))
        assertTrue(f.trackA.played.isEmpty())
        assertTrue(f.trackB.played.isEmpty())
    }

    @Test
    fun custom_halfway_sec_triggers_for_short_plan() {
        val trackA = FakeTrack()
        val trackB = FakeTrack()
        val shortEngine = AudioEngine(trackA, trackB, halfwaySec = 100)

        shortEngine.onTick(exerciseState(index = 1, elapsedInPhase = 10, totalElapsed = 99))
        assertTrue(trackB.played.none { it == "workout_halfway" })

        shortEngine.onTick(exerciseState(index = 1, elapsedInPhase = 11, totalElapsed = 100))
        assertEquals(1, trackB.played.count { it == "workout_halfway" })

        shortEngine.onTick(exerciseState(index = 2, elapsedInPhase = 12, totalElapsed = 150))
        assertEquals(1, trackB.played.count { it == "workout_halfway" })
    }

    @Test
    fun throwing_audio_track_does_not_crash_engine() {
        val broken = object : AudioTrack {
            override fun play(assetName: String) {
                throw RuntimeException("simulated codec failure")
            }

            override fun stop() {
                throw RuntimeException("simulated stop failure")
            }

            override fun release() {
                throw RuntimeException("simulated release failure")
            }
        }
        val engine = AudioEngine(broken, broken)

        engine.onTick(exerciseState(index = 0, elapsedInPhase = 0, totalElapsed = 5))
        engine.announceResume()
        engine.stop()
        engine.release()

        assertEquals(listOf("name_jumping_jacks", "workout_resume"), engine.playedA)
    }

    @Test
    fun skipping_directly_to_finished_does_not_play_halfway_on_finish() {
        val f = Fixture()
        f.engine.onTick(exerciseState(index = 0, elapsedInPhase = 0, totalElapsed = 5))
        f.engine.onTick(
            WorkoutState(phase = WorkoutPhase.FINISHED, elapsedInPhase = 0, phaseDurationSec = 0, totalElapsed = 785)
        )

        assertTrue(f.trackB.played.none { it == "workout_halfway" })
        assertEquals(listOf("name_jumping_jacks", "workout_end"), f.trackA.played)
    }
}
```

### 15.3 TEST FILE: INCITUS-Android/app/src/test/java/com/incitus/data/PlanRepositoryTest.kt

| Attribute | Value |
|---|---|
| ID | `TST-003` |
| Original Path | `INCITUS-Android/app/src/test/java/com/incitus/data/PlanRepositoryTest.kt` |
| Module | :app (JVM Unit Test) |
| Responsibility | Verifies IdListCodec JSON serialization/deserialization, PlanRepositoryImpl CRUD using FakePlanDao, totalSec recomputation, and unknown exercise ID filtering |
| Original LOC | 172 |
| Byte Size | 5904 |
| SHA-256 | `998cdc1d4a7b5744b23056aaf8a41ce6a683142af7b198af5afbb1ad6c611b23` |
| Inclusion Status | `FULL` |
| Important Dependencies | JUnit 4, kotlinx-coroutines-test, PlanRepositoryImpl, IdListCodec, Workout |
| Important Callers | N/A (JVM test) |

**Test Coverage Notes:**
- **Cases**: 10 `@Test` methods.
- **Behaviors Tested**: `IdListCodec.encode`/`decode` (empty, spaces, null, trailing comma), `createPlan`, `renamePlan`, `updateExercises` duration recomputation, `deletePlan`, `exercisesFor`, unknown ID filtering, `observePlans()`.
- **Missing Cases**: Uses `FakePlanDao` where `observeAll()` emits a snapshot `flowOf(...)` rather than reactive SQLite invalidation (reactive Room updates are verified in `AppDatabaseIntegrationTest` instead).

**Source Code:**

```kotlin
package com.incitus.data

import com.incitus.data.db.WorkoutPlanDao
import com.incitus.data.db.WorkoutPlanEntity
import com.incitus.data.repo.IdListCodec
import com.incitus.data.repo.PlanRepositoryImpl
import com.incitus.domain.Workout
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * PlanRepository 单测(F18)。
 *
 * 说明:DAO 用内存假实现替代 Room in-memory,以保持纯 JVM 测试(无需 Robolectric),
 * 覆盖 Repository 的 id 编解码、总时长计算、重命名与删除语义。
 */
class PlanRepositoryTest {

    private class FakePlanDao : WorkoutPlanDao {
        private val store = linkedMapOf<Long, WorkoutPlanEntity>()
        private var nextId = 1L

        override fun observeAll(): Flow<List<WorkoutPlanEntity>> = flowOf(store.values.toList())

        override suspend fun getById(id: Long): WorkoutPlanEntity? = store[id]

        override suspend fun latest(): WorkoutPlanEntity? = store.values.maxByOrNull { it.updatedAt }

        override suspend fun insert(entity: WorkoutPlanEntity): Long {
            val id = if (entity.id == 0L) nextId++ else entity.id
            store[id] = entity.copy(id = id)
            return id
        }

        override suspend fun rename(id: Long, name: String, updatedAt: Long) {
            store[id]?.let { store[id] = it.copy(planName = name, updatedAt = updatedAt) }
        }

        override suspend fun updateExercises(id: Long, ids: String, totalSec: Int, updatedAt: Long) {
            store[id]?.let {
                store[id] = it.copy(exerciseIds = ids, totalSec = totalSec, updatedAt = updatedAt)
            }
        }

        override suspend fun deleteById(id: Long) {
            store.remove(id)
        }
    }

    private fun repo(dao: FakePlanDao = FakePlanDao(), clock: () -> Long = { 1_000L }) =
        dao to PlanRepositoryImpl(dao, clock)

    // ------------------------------------------------------------ codec

    @Test
    fun codec_encodes_documented_json_shape() {
        assertEquals("[1,2,3]", IdListCodec.encode(listOf(1, 2, 3)))
        assertEquals(emptyList<Int>(), IdListCodec.decode("[]"))
        assertEquals(listOf(1, 2, 3), IdListCodec.decode("[1,2,3]"))
        assertEquals(listOf(4, 5), IdListCodec.decode("[4, 5]"))
        assertEquals(emptyList<Int>(), IdListCodec.decode(null))
        assertEquals(listOf(7), IdListCodec.decode("[7,]"))
    }

    // ------------------------------------------------------------ CRUD

    @Test
    fun create_plan_then_read_back() = runTest {
        val (_, repository) = repo()
        val ids = Workout.idsOf(Workout.DEFAULT_EXERCISES)

        val id = repository.createPlan("晨练", ids)
        val stored = repository.getPlan(id)

        assertNotNull(stored)
        assertEquals("晨练", stored!!.planName)
        assertEquals(ids, IdListCodec.decode(stored.exerciseIds))
        assertEquals(785, stored.totalSec)
    }

    @Test
    fun create_plan_with_subset_computes_shorter_total() = runTest {
        val (_, repository) = repo()
        val subset = listOf(1, 2, 3)

        val id = repository.createPlan("三动作", subset)
        val stored = repository.getPlan(id)!!

        // 5s 准备 + 3×30s 动作 + 2×15s 间歇(最后两个背靠背)
        assertEquals(5 + 90 + 15, stored.totalSec)
    }

    @Test
    fun rename_plan_updates_name_and_timestamp() = runTest {
        var now = 1_000L
        val (_, repository) = repo(clock = { now })
        val id = repository.createPlan("旧名", listOf(1, 2, 3))

        now = 2_000L
        repository.renamePlan(id, "新名")

        val stored = repository.getPlan(id)!!
        assertEquals("新名", stored.planName)
        assertEquals(2_000L, stored.updatedAt)
    }

    @Test
    fun update_exercises_recomputes_total_and_order() = runTest {
        val (_, repository) = repo()
        val id = repository.createPlan("计划", listOf(1, 2, 3))

        repository.updateExercises(id, listOf(3, 2, 1, 4))

        val stored = repository.getPlan(id)!!
        assertEquals(listOf(3, 2, 1, 4), IdListCodec.decode(stored.exerciseIds))
        // 5s 准备 + 4×30s + 2×15s(最后两个动作背靠背)= 155
        assertEquals(155, stored.totalSec)
    }

    @Test
    fun delete_plan_removes_it() = runTest {
        val (_, repository) = repo()
        val id = repository.createPlan("待删", listOf(1))

        repository.deletePlan(id)

        assertNull(repository.getPlan(id))
    }

    @Test
    fun exercises_for_returns_domain_objects_in_saved_order() = runTest {
        val (_, repository) = repo()
        val id = repository.createPlan("倒序", listOf(5, 3, 1))

        val exercises = repository.exercisesFor(id)

        assertEquals(listOf("高抬腿跑", "杠铃片对角斜劈", "开合跳"), exercises.map { it.chineseName })
    }

    @Test
    fun exercises_for_unknown_id_returns_empty() = runTest {
        val (_, repository) = repo()
        assertTrue(repository.exercisesFor(999L).isEmpty())
    }

    @Test
    fun unknown_ids_are_filtered_out() = runTest {
        val (_, repository) = repo()
        val id = repository.createPlan("含脏数据", listOf(1, 999, 2))

        val stored = repository.getPlan(id)!!
        assertEquals(listOf(1, 2), IdListCodec.decode(stored.exerciseIds))
    }

    @Test
    fun observe_plans_exposes_inserted_rows() = runTest {
        val (_, repository) = repo()
        repository.createPlan("A", listOf(1))
        repository.createPlan("B", listOf(2))

        val names = repository.observePlans().first().map { it.planName }

        assertEquals(listOf("A", "B"), names)
    }
}
```

### 15.4 TEST FILE: INCITUS-Android/app/src/test/java/com/incitus/domain/WorkoutFormattingAndStreakTest.kt

| Attribute | Value |
|---|---|
| ID | `TST-004` |
| Original Path | `INCITUS-Android/app/src/test/java/com/incitus/domain/WorkoutFormattingAndStreakTest.kt` |
| Module | :app (JVM Unit Test) |
| Responsibility | Verifies Locale.US ASCII formatting under Arabic locale, computeStreak() edge cases, ShareCardStyle seed determinism, AppViewModel.resolveActivePlan fallback, and midnight timezone rollover |
| Original LOC | 103 |
| Byte Size | 4170 |
| SHA-256 | `e450db9f935f1a922b616910cfd3d29682b680830e2a7d6c018ec54a197ad5e9` |
| Inclusion Status | `FULL` |
| Important Dependencies | JUnit 4, WorkoutTiming, DateFormats, computeStreak, ShareCardStyle, AppViewModel |
| Important Callers | N/A (JVM test) |

**Test Coverage Notes:**
- **Cases**: 6 `@Test` methods.
- **Behaviors Tested**: `WorkoutTiming.formatDuration` and `DateFormats.timeOf` under `ar-EG`, `computeStreak` (empty/today/yesterday/gaps), `ShareCardStyle.fromSeed` determinism and variance, `AppViewModel.resolveActivePlan` (default, custom, edited, empty, deleted fallback), UTC vs `Asia/Shanghai` rollover.
- **Missing Cases**: `SettingsRepository` DataStore IOException recovery test; `ShareCardRenderer` cache pruning / MediaStore cleanup unit test (uses Android `Context`/`ContentResolver`).

**Source Code:**

```kotlin
package com.incitus.domain

import com.incitus.AppViewModel
import com.incitus.data.db.WorkoutPlanEntity
import com.incitus.data.repo.DateFormats
import com.incitus.ui.ShareCardStyle
import com.incitus.ui.computeStreak
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/**
 * 格式化区域无关性、连续打卡统计与分享卡片样式确定性单测。
 */
class WorkoutFormattingAndStreakTest {

    @Test
    fun format_duration_uses_ascii_digits_under_arabic_locale() {
        val prev = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("ar-EG"))
        try {
            assertEquals("13:05", WorkoutTiming.formatDuration(785))
            assertEquals("00:05", WorkoutTiming.formatDuration(5))
        } finally {
            Locale.setDefault(prev)
        }
    }

    @Test
    fun date_formats_time_of_uses_ascii_digits_under_arabic_locale() {
        val prev = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("ar-EG"))
        try {
            // 2026-10-22T09:05:00Z -> UTC 09:05
            val utc = ZoneId.of("UTC")
            val epochMs = 1792659900_000L
            val formatted = DateFormats.timeOf(epochMs, utc)
            assertEquals("09:05", formatted)
        } finally {
            Locale.setDefault(prev)
        }
    }

    @Test
    fun compute_streak_handles_empty_today_yesterday_and_gaps() {
        val today = LocalDate.of(2026, 11, 29)

        assertEquals(0, computeStreak(emptySet(), today))
        assertEquals(1, computeStreak(setOf(today), today))
        assertEquals(3, computeStreak(setOf(today, today.minusDays(1), today.minusDays(2)), today))
        // 今天尚未训练但昨天连续 2 天，仍计入连续打卡
        assertEquals(2, computeStreak(setOf(today.minusDays(1), today.minusDays(2)), today))
        // 中间断档 1 天后重置
        assertEquals(1, computeStreak(setOf(today, today.minusDays(2), today.minusDays(3)), today))
        // 不连续的历史日期，今天和昨天都没练，返回 0
        assertEquals(0, computeStreak(setOf(today.minusDays(2), today.minusDays(3)), today))
    }

    @Test
    fun share_card_style_is_deterministic_per_seed_and_varies_across_seeds() {
        assertEquals(ShareCardStyle.fromSeed(42), ShareCardStyle.fromSeed(42))
        val distinct = (0..19).map { ShareCardStyle.fromSeed(it) }.toSet()
        assertNotEquals(1, distinct.size)
    }

    @Test
    fun active_plan_resolver_tracks_edits_and_falls_back_on_deletion() {
        val customPlan = WorkoutPlanEntity(
            id = 10L,
            planName = "核心强化",
            exerciseIds = "[3,5,1]",
            totalSec = 110,
            updatedAt = 100L
        )
        val editedPlan = customPlan.copy(exerciseIds = "[16,17]", totalSec = 65, updatedAt = 200L)
        val emptyPlan = customPlan.copy(id = 11L, exerciseIds = "[]")

        assertEquals(Workout.DEFAULT_EXERCISES, AppViewModel.resolveActivePlan(-1L, listOf(customPlan)))
        assertEquals(
            listOf(3, 5, 1),
            AppViewModel.resolveActivePlan(10L, listOf(customPlan)).map { it.id }
        )
        assertEquals(
            listOf(16, 17),
            AppViewModel.resolveActivePlan(10L, listOf(editedPlan)).map { it.id }
        )
        assertEquals(Workout.DEFAULT_EXERCISES, AppViewModel.resolveActivePlan(11L, listOf(emptyPlan)))
        // 计划被删除后，回退至内置默认计划
        assertEquals(Workout.DEFAULT_EXERCISES, AppViewModel.resolveActivePlan(10L, emptyList()))
    }

    @Test
    fun date_formats_handles_timezone_midnight_rollover() {
        // 2026-10-22T16:30:00Z -> UTC 2026-10-22, Asia/Shanghai (+08:00) 2026-10-23 00:30
        val epochMs = java.time.Instant.parse("2026-10-22T16:30:00Z").toEpochMilli()
        assertEquals("2026-10-22", DateFormats.of(epochMs, ZoneId.of("UTC")))
        assertEquals("2026-10-23", DateFormats.of(epochMs, ZoneId.of("Asia/Shanghai")))
        assertEquals("00:30", DateFormats.timeOf(epochMs, ZoneId.of("Asia/Shanghai")))
    }
}
```

### 15.5 TEST FILE: INCITUS-Android/app/src/androidTest/java/com/incitus/data/AppDatabaseIntegrationTest.kt

| Attribute | Value |
|---|---|
| ID | `TST-005` |
| Original Path | `INCITUS-Android/app/src/androidTest/java/com/incitus/data/AppDatabaseIntegrationTest.kt` |
| Module | :app (Instrumented Room Test) |
| Responsibility | Verifies real Android SQLite via Room in-memory DB (PlanRepositoryImpl, WorkoutRepositoryImpl DESC history order & delete, 17-exercise seed) plus MigrationTestHelper validation of exported 1.json schema |
| Original LOC | 163 |
| Byte Size | 5929 |
| SHA-256 | `a2c5ad29e19be90767717a5c272ff042f9124609f5d6657eda11811ace600d4f` |
| Inclusion Status | `FULL` |
| Important Dependencies | AndroidJUnit4, Room, MigrationTestHelper, AppDatabase, PlanRepositoryImpl, WorkoutRepositoryImpl |
| Important Callers | CI & Emulator connectedDebugAndroidTest |

**Test Coverage Notes:**
- **Cases**: 4 `@Test` methods.
- **Behaviors Tested**: Reactive Flow updates on Room SQLite `workout_plan`, `workout_history` descending `startedAt` ordering, `observeTrainedDates` distinct count, `delete`, `exercise_def` 17-row seed, and opening/querying exported v1 schema (`1.json`) via `MigrationTestHelper`.
- **Missing Cases**: No `v1 -> v2` migration test yet because `AppDatabase` is still at `version = 1`.

**Source Code:**

```kotlin
package com.incitus.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.incitus.data.db.AppDatabase
import com.incitus.data.db.ExerciseDefEntity
import com.incitus.data.repo.IdListCodec
import com.incitus.data.repo.PlanRepositoryImpl
import com.incitus.data.repo.WorkoutRepositoryImpl
import com.incitus.domain.Workout
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneId

/**
 * Room In-Memory 集成测试：验证 SQLite 查询、DAO 排序与 Repository Flow 更新。
 */
@RunWith(AndroidJUnit4::class)
class AppDatabaseIntegrationTest {

    private lateinit var db: AppDatabase

    @get:Rule
    val migrationHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun plan_repository_crud_and_flow_updates() = runTest {
        val repo = PlanRepositoryImpl(db.planDao(), now = { 10_000L })

        val id = repo.createPlan("极速燃脂", listOf(1, 2, 3))
        var all = repo.observePlans().first()
        assertEquals(1, all.size)
        assertEquals("极速燃脂", all.first().planName)
        assertEquals(110, all.first().totalSec)

        repo.renamePlan(id, "核心强化")
        repo.updateExercises(id, listOf(4, 8))
        all = repo.observePlans().first()
        assertEquals("核心强化", all.first().planName)
        assertEquals(listOf(4, 8), IdListCodec.decode(all.first().exerciseIds))
        assertEquals(65, all.first().totalSec)

        repo.deletePlan(id)
        assertEquals(0, repo.observePlans().first().size)
        assertNull(repo.getPlan(id))
    }

    @Test
    fun workout_repository_records_and_queries_history_in_desc_order() = runTest {
        val repo = WorkoutRepositoryImpl(db.historyDao(), ZoneId.of("UTC"))

        val firstId = repo.recordCompletion(
            startedAt = 1_792_650_000_000L,
            duration = 785,
            completedAll = true
        )
        val secondId = repo.recordCompletion(
            startedAt = 1_792_660_000_000L,
            duration = 785,
            completedAll = true,
            note = "早间训练"
        )

        val history = repo.observeHistory().first()
        assertEquals(listOf(secondId, firstId), history.map { it.id })
        assertEquals(secondId, repo.latest()?.id)
        assertEquals(1, repo.observeTrainedDates().first().size)

        repo.delete(secondId)
        assertEquals(listOf(firstId), repo.observeHistory().first().map { it.id })
    }

    @Test
    fun exercise_def_dao_seeds_and_reads_all_17_exercises() = runTest {
        val dao = db.exerciseDefDao()
        dao.upsertAll(
            Workout.DEFAULT_EXERCISES.map {
                ExerciseDefEntity(
                    id = it.id,
                    chineseName = it.chineseName,
                    englishName = it.englishName,
                    blockNo = it.blockNo,
                    durationSec = it.durationSec,
                    hasSideSwitch = it.hasSideSwitch
                )
            }
        )

        assertEquals(17, dao.count())
        val rows = dao.getAll()
        assertEquals((1..17).toList(), rows.map { it.id })
    }

    @Test
    fun exported_v1_schema_creates_and_validates_cleanly() = runTest {
        val testDbName = "incitus-schema-v1-test.db"
        ApplicationProvider.getApplicationContext<android.content.Context>().deleteDatabase(testDbName)

        migrationHelper.createDatabase(testDbName, 1).use { sqLiteDb ->
            sqLiteDb.execSQL(
                "INSERT INTO workout_plan (planName, exerciseIds, totalSec, updatedAt) VALUES ('SchemaTest', '[1,2]', 65, 1000)"
            )
            sqLiteDb.query("SELECT planName, exerciseIds, totalSec FROM workout_plan").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("SchemaTest", cursor.getString(0))
                assertEquals("[1,2]", cursor.getString(1))
                assertEquals(65, cursor.getInt(2))
            }

            sqLiteDb.execSQL(
                "INSERT INTO workout_history (date, startedAt, durationSec, completedAll, noteText) VALUES ('2026-11-30', 1000, 65, 1, 'v1')"
            )
            sqLiteDb.query("SELECT date, durationSec, completedAll FROM workout_history").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("2026-11-30", cursor.getString(0))
                assertEquals(65, cursor.getInt(1))
                assertEquals(1, cursor.getInt(2))
            }
        }

        val verified = Room.databaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java,
            testDbName
        ).allowMainThreadQueries().build()
        try {
            val plans = verified.planDao().observeAll().first()
            assertEquals(listOf("SchemaTest"), plans.map { it.planName })
            val history = verified.historyDao().observeAll().first()
            assertEquals(listOf("2026-11-30"), history.map { it.date })
        } finally {
            verified.close()
            ApplicationProvider.getApplicationContext<android.content.Context>().deleteDatabase(testDbName)
        }
    }
}
```

### 15.6 TEST FILE: INCITUS-Android/app/src/androidTest/java/com/incitus/ui/IncitusUiTest.kt

| Attribute | Value |
|---|---|
| ID | `TST-006` |
| Original Path | `INCITUS-Android/app/src/androidTest/java/com/incitus/ui/IncitusUiTest.kt` |
| Module | :app (Instrumented Compose UI Test) |
| Responsibility | Verifies OnboardingScreen, WorkoutScreen, PlanEditorScreen (incl. StateRestorationTester & double-save guard), SettingsScreen, and compact 320x480dp viewport |
| Original LOC | 283 |
| Byte Size | 11037 |
| SHA-256 | `273ed4aa850e11e93dea89ff0d3e8a9e09db6f2b3af160325d442694a348ea0f` |
| Inclusion Status | `FULL` |
| Important Dependencies | AndroidJUnit4, createComposeRule, StateRestorationTester, OnboardingScreen, WorkoutScreen, PlanEditorScreen, SettingsScreen |
| Important Callers | CI & Emulator connectedDebugAndroidTest |

**Test Coverage Notes:**
- **Cases**: 7 `@Test` methods.
- **Behaviors Tested**: Onboarding 5-page next/finish & skip; compact `320.dp x 480.dp` onboarding non-clipping; active workout controls (pause/skip/cancel confirm dialog); idle->finished->share controls; PlanEditor empty guard, add, rename, save, plus `StateRestorationTester` unsaved draft survival and double-click `isSaving` guard; SettingsScreen audio toggle and About info.
- **Missing Cases**: Full end-to-end `MainActivity` + `AppViewModel` + `WorkoutService` integration UI test; `HistoryScreen`, `HistoryDetailScreen`, `PlanListScreen`, and `ShareCardScreen` Compose UI tests.

**Source Code:**

```kotlin
package com.incitus.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.incitus.data.datastore.SettingsData
import com.incitus.domain.Workout
import com.incitus.domain.WorkoutPhase
import com.incitus.domain.WorkoutState
import com.incitus.ui.theme.IncitusPalettes
import com.incitus.ui.theme.IncitusTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Jetpack Compose 关键页面与交互 UI 自动化测试。
 */
@RunWith(AndroidJUnit4::class)
class IncitusUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun onboarding_navigates_pages_and_skip_finishes() {
        var finishCount = 0
        composeRule.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                OnboardingScreen(onFinish = { finishCount++ })
            }
        }

        composeRule.onNodeWithText("欢迎使用 INCITUS").assertIsDisplayed()
        repeat(4) {
            composeRule.onNodeWithText("下一页").performClick()
        }
        composeRule.onNodeWithText("完成之后").assertIsDisplayed()
        composeRule.onNodeWithText("开始训练").performClick()
        assertEquals(1, finishCount)

        composeRule.onNodeWithText("跳过").performClick()
        assertEquals(2, finishCount)
    }

    @Test
    fun workout_screen_idle_active_stop_confirm_and_finished() {
        var started = false
        var paused = false
        var skipped = false
        var stopped = false

        composeRule.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                WorkoutScreen(
                    state = WorkoutState(
                        phase = WorkoutPhase.EXERCISE,
                        currentExercise = Workout.DEFAULT_EXERCISES[0],
                        currentExerciseIndex = 0,
                        elapsedInPhase = 3,
                        phaseDurationSec = 30,
                        totalElapsed = 8,
                        isRunning = true,
                        isPaused = false,
                        currentBlock = 1
                    ),
                    plan = Workout.DEFAULT_EXERCISES,
                    planName = "内置默认计划",
                    palette = IncitusPalettes.all[0],
                    isDark = false,
                    vibrationLevel = 2,
                    onStart = { started = true },
                    onPause = { paused = true },
                    onResume = {},
                    onSkip = { skipped = true },
                    onStop = { stopped = true },
                    onShare = {}
                )
            }
        }

        composeRule.onNodeWithText("开合跳").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("剩余 27 秒").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("暂停训练").performClick()
        assertTrue(paused)

        composeRule.onNodeWithText("跳过").performClick()
        assertTrue(skipped)

        composeRule.onNodeWithText("取消").performClick()
        composeRule.onNodeWithText("放弃本次训练?").assertIsDisplayed()
        composeRule.onNodeWithText("放弃").performClick()
        assertTrue(stopped)
    }

    @Test
    fun workout_screen_idle_starts_and_finished_renders_share_controls() {
        var phase by mutableStateOf(WorkoutPhase.IDLE)
        var started = false
        var shared = false
        var restarted = false

        composeRule.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                WorkoutScreen(
                    state = WorkoutState(
                        phase = phase,
                        totalElapsed = if (phase == WorkoutPhase.FINISHED) 785 else 0
                    ),
                    plan = Workout.DEFAULT_EXERCISES,
                    planName = "内置默认计划",
                    palette = IncitusPalettes.all[0],
                    isDark = false,
                    vibrationLevel = 2,
                    onStart = {
                        started = true
                        phase = WorkoutPhase.FINISHED
                    },
                    onPause = {},
                    onResume = {},
                    onSkip = {},
                    onStop = { restarted = true },
                    onShare = { shared = true }
                )
            }
        }

        composeRule.onNodeWithText("13:05").assertIsDisplayed()
        composeRule.onNodeWithText("开始训练").performClick()
        assertTrue(started)

        composeRule.onNodeWithContentDescription("训练已完成").assertIsDisplayed()
        composeRule.onNodeWithText("分享卡片").performClick()
        assertTrue(shared)

        composeRule.onNodeWithText("重新开始").performClick()
        assertTrue(restarted)
    }

    @Test
    fun plan_editor_empty_state_add_rename_and_save() {
        var savedName: String? = null
        var savedIds: List<Int> = emptyList()

        composeRule.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                PlanEditorScreen(
                    planId = -1L,
                    initialName = "我的训练",
                    initialExercises = emptyList(),
                    onSave = { name, ids ->
                        savedName = name
                        savedIds = ids
                    },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithText("请至少添加 1 个动作后才能保存计划").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("保存计划").assertIsNotEnabled()

        composeRule.onNodeWithContentDescription("添加动作").performClick()
        composeRule.onAllNodesWithText("添加").onFirst().performClick()
        composeRule.onNodeWithText("完成").performClick()

        composeRule.onNodeWithContentDescription("保存计划").assertIsEnabled()

        composeRule.onNodeWithContentDescription("计划名称 我的训练,点击重命名").performClick()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("清晨核心")
        composeRule.onNodeWithText("确定").performClick()

        composeRule.onNodeWithContentDescription("保存计划").performClick()
        assertEquals("清晨核心", savedName)
        assertEquals(listOf(Workout.DEFAULT_EXERCISES.first().id), savedIds)
    }

    @Test
    fun settings_screen_toggles_audio_and_renders_version() {
        var latestAudio: Boolean? = null

        composeRule.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                SettingsScreen(
                    settings = SettingsData(audioEnabled = true),
                    onColorTheme = {},
                    onDarkTheme = {},
                    onVibration = {},
                    onAudio = { latestAudio = it },
                    onDynamicColor = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("语音提示").performScrollTo().performClick()
        assertEquals(false, latestAudio)
        composeRule.onNodeWithText("INCITUS").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Jethro Lai").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun plan_editor_double_save_guard_and_state_restoration() {
        val restorationTester = StateRestorationTester(composeRule)
        var saveCount = 0
        var lastSavedName: String? = null
        var lastSavedIds: List<Int> = emptyList()

        restorationTester.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                PlanEditorScreen(
                    planId = -1L,
                    initialName = "原始计划",
                    initialExercises = emptyList(),
                    onSave = { name, ids ->
                        saveCount++
                        lastSavedName = name
                        lastSavedIds = ids
                    },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("添加动作").performClick()
        composeRule.onAllNodesWithText("添加").onFirst().performClick()
        composeRule.onNodeWithText("完成").performClick()

        composeRule.onNodeWithContentDescription("计划名称 原始计划,点击重命名").performClick()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("耐力强化")
        composeRule.onNodeWithText("确定").performClick()

        restorationTester.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("耐力强化").assertIsDisplayed()
        composeRule.onNodeWithText("1 个动作 · 00:35").assertIsDisplayed()

        val saveBtn = composeRule.onNodeWithContentDescription("保存计划")
        saveBtn.assertIsEnabled()
        saveBtn.performClick()
        saveBtn.assertIsNotEnabled()
        assertEquals(1, saveCount)
        assertEquals("耐力强化", lastSavedName)
        assertEquals(listOf(Workout.DEFAULT_EXERCISES.first().id), lastSavedIds)
    }

    @Test
    fun onboarding_renders_on_compact_viewport_without_clipping() {
        composeRule.setContent {
            IncitusTheme(darkTheme = false, dynamicColor = false, paletteIndex = 0) {
                Box(modifier = Modifier.size(320.dp, 480.dp)) {
                    OnboardingScreen(onFinish = {})
                }
            }
        }

        composeRule.onNodeWithText("欢迎使用 INCITUS").assertIsDisplayed()
        composeRule.onNodeWithText("跳过").assertIsDisplayed()
        composeRule.onNodeWithText("下一页").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("训练节奏").assertIsDisplayed()
    }
}
```

---

## 16. SOURCE CODE INDEX AND CROSS-REFERENCES

### 16.1 Complete First-Party File & Asset Index

| ID | Original File Path | Type | LOC | Inclusion Status | Section Link | SHA-256 (Prefix) |
|---|---|---|---:|---|---|---|
| `SRC-001` | `INCITUS-Android/app/src/main/java/com/incitus/IncitusApp.kt` | Production Kotlin | 62 | `FULL` | [14.1](#141-source-file-incitus-androidappsrcmainjavacomincitusincitusappkt) | `c095b0133d14...` |
| `SRC-002` | `INCITUS-Android/app/src/main/java/com/incitus/MainActivity.kt` | Production Kotlin | 388 | `FULL` | [14.2](#142-source-file-incitus-androidappsrcmainjavacomincitusmainactivitykt) | `6e795140c4de...` |
| `SRC-003` | `INCITUS-Android/app/src/main/java/com/incitus/AppViewModel.kt` | Production Kotlin | 283 | `FULL` | [14.3](#143-source-file-incitus-androidappsrcmainjavacomincitusappviewmodelkt) | `b9d115586e0c...` |
| `SRC-004` | `INCITUS-Android/app/src/main/java/com/incitus/domain/WorkoutModels.kt` | Production Kotlin | 75 | `FULL` | [14.4](#144-source-file-incitus-androidappsrcmainjavacomincitusdomainworkoutmodelskt) | `18258fee674f...` |
| `SRC-005` | `INCITUS-Android/app/src/main/java/com/incitus/domain/Workout.kt` | Production Kotlin | 126 | `FULL` | [14.5](#145-source-file-incitus-androidappsrcmainjavacomincitusdomainworkoutkt) | `f8f733fd32f1...` |
| `SRC-006` | `INCITUS-Android/app/src/main/java/com/incitus/domain/WorkoutTiming.kt` | Production Kotlin | 104 | `FULL` | [14.6](#146-source-file-incitus-androidappsrcmainjavacomincitusdomainworkouttimingkt) | `dbb113c173a4...` |
| `SRC-007` | `INCITUS-Android/app/src/main/java/com/incitus/domain/WorkoutEngine.kt` | Production Kotlin | 254 | `FULL` | [14.7](#147-source-file-incitus-androidappsrcmainjavacomincitusdomainworkoutenginekt) | `16cc233bf5d2...` |
| `SRC-008` | `INCITUS-Android/app/src/main/java/com/incitus/domain/AudioEngine.kt` | Production Kotlin | 185 | `FULL` | [14.8](#148-source-file-incitus-androidappsrcmainjavacomincitusdomainaudioenginekt) | `f4b70e043d01...` |
| `SRC-009` | `INCITUS-Android/app/src/main/java/com/incitus/domain/ShareCardRenderer.kt` | Production Kotlin | 185 | `FULL` | [14.9](#149-source-file-incitus-androidappsrcmainjavacomincitusdomainsharecardrendererkt) | `330dc7c93701...` |
| `SRC-010` | `INCITUS-Android/app/src/main/java/com/incitus/service/WorkoutService.kt` | Production Kotlin | 201 | `FULL` | [14.10](#1410-source-file-incitus-androidappsrcmainjavacomincitusserviceworkoutservicekt) | `a22a3c93eedf...` |
| `SRC-011` | `INCITUS-Android/app/src/main/java/com/incitus/data/db/Entities.kt` | Production Kotlin | 43 | `FULL` | [14.11](#1411-source-file-incitus-androidappsrcmainjavacomincitusdatadbentitieskt) | `a7dacb111edf...` |
| `SRC-012` | `INCITUS-Android/app/src/main/java/com/incitus/data/db/Daos.kt` | Production Kotlin | 76 | `FULL` | [14.12](#1412-source-file-incitus-androidappsrcmainjavacomincitusdatadbdaoskt) | `86a68e94c75f...` |
| `SRC-013` | `INCITUS-Android/app/src/main/java/com/incitus/data/db/AppDatabase.kt` | Production Kotlin | 34 | `FULL` | [14.13](#1413-source-file-incitus-androidappsrcmainjavacomincitusdatadbappdatabasekt) | `23bcab9e429f...` |
| `SRC-014` | `INCITUS-Android/app/src/main/java/com/incitus/data/repo/PlanRepository.kt` | Production Kotlin | 82 | `FULL` | [14.14](#1414-source-file-incitus-androidappsrcmainjavacomincitusdatarepoplanrepositorykt) | `96f7222f23a4...` |
| `SRC-015` | `INCITUS-Android/app/src/main/java/com/incitus/data/repo/WorkoutRepository.kt` | Production Kotlin | 82 | `FULL` | [14.15](#1415-source-file-incitus-androidappsrcmainjavacomincitusdatarepoworkoutrepositorykt) | `70f1ca065d3d...` |
| `SRC-016` | `INCITUS-Android/app/src/main/java/com/incitus/data/datastore/Settings.kt` | Production Kotlin | 90 | `FULL` | [14.16](#1416-source-file-incitus-androidappsrcmainjavacomincitusdatadatastoresettingskt) | `3be93c214028...` |
| `SRC-017` | `INCITUS-Android/app/src/main/java/com/incitus/ui/WorkoutScreen.kt` | Production Kotlin | 737 | `FULL` | [14.17](#1417-source-file-incitus-androidappsrcmainjavacomincitusuiworkoutscreenkt) | `950c8f670e3b...` |
| `SRC-018` | `INCITUS-Android/app/src/main/java/com/incitus/ui/HistoryScreen.kt` | Production Kotlin | 395 | `FULL` | [14.18](#1418-source-file-incitus-androidappsrcmainjavacomincitusuihistoryscreenkt) | `33e4446e64b9...` |
| `SRC-019` | `INCITUS-Android/app/src/main/java/com/incitus/ui/HistoryDetailScreen.kt` | Production Kotlin | 220 | `FULL` | [14.19](#1419-source-file-incitus-androidappsrcmainjavacomincitusuihistorydetailscreenkt) | `cfa7816f9221...` |
| `SRC-020` | `INCITUS-Android/app/src/main/java/com/incitus/ui/PlanListScreen.kt` | Production Kotlin | 292 | `FULL` | [14.20](#1420-source-file-incitus-androidappsrcmainjavacomincitusuiplanlistscreenkt) | `e589c845882d...` |
| `SRC-021` | `INCITUS-Android/app/src/main/java/com/incitus/ui/PlanEditorScreen.kt` | Production Kotlin | 516 | `FULL` | [14.21](#1421-source-file-incitus-androidappsrcmainjavacomincitusuiplaneditorscreenkt) | `ea485007fdbf...` |
| `SRC-022` | `INCITUS-Android/app/src/main/java/com/incitus/ui/OnboardingScreen.kt` | Production Kotlin | 271 | `FULL` | [14.22](#1422-source-file-incitus-androidappsrcmainjavacomincitusuionboardingscreenkt) | `0d702c5ba151...` |
| `SRC-023` | `INCITUS-Android/app/src/main/java/com/incitus/ui/SettingsScreen.kt` | Production Kotlin | 308 | `FULL` | [14.23](#1423-source-file-incitus-androidappsrcmainjavacomincitusuisettingsscreenkt) | `ab5b931cae92...` |
| `SRC-024` | `INCITUS-Android/app/src/main/java/com/incitus/ui/ShareCardScreen.kt` | Production Kotlin | 437 | `FULL` | [14.24](#1424-source-file-incitus-androidappsrcmainjavacomincitusuisharecardscreenkt) | `e641ffed18e7...` |
| `SRC-025` | `INCITUS-Android/app/src/main/java/com/incitus/ui/ShareCardStyle.kt` | Production Kotlin | 262 | `FULL` | [14.25](#1425-source-file-incitus-androidappsrcmainjavacomincitusuisharecardstylekt) | `902f15c0ac51...` |
| `SRC-026` | `INCITUS-Android/app/src/main/java/com/incitus/ui/components/Components.kt` | Production Kotlin | 197 | `FULL` | [14.26](#1426-source-file-incitus-androidappsrcmainjavacomincitusuicomponentscomponentskt) | `ad7e684577d0...` |
| `SRC-027` | `INCITUS-Android/app/src/main/java/com/incitus/ui/theme/IncitusPalette.kt` | Production Kotlin | 126 | `FULL` | [14.27](#1427-source-file-incitus-androidappsrcmainjavacomincitusuithemeincituspalettekt) | `fa4803330866...` |
| `SRC-028` | `INCITUS-Android/app/src/main/java/com/incitus/ui/theme/Theme.kt` | Production Kotlin | 117 | `FULL` | [14.28](#1428-source-file-incitus-androidappsrcmainjavacomincitusuithemethemekt) | `d02d673a84b5...` |
| `SRC-029` | `INCITUS-Android/app/src/main/AndroidManifest.xml` | Config / Build / XML / CI | 54 | `FULL` | [14.29](#1429-source-file-incitus-androidappsrcmainandroidmanifestxml) | `ccd99891e09b...` |
| `SRC-030` | `INCITUS-Android/build.gradle.kts` | Config / Build / XML / CI | 6 | `FULL` | [14.30](#1430-source-file-incitus-androidbuildgradlekts) | `eaebd211f029...` |
| `SRC-031` | `INCITUS-Android/app/build.gradle.kts` | Config / Build / XML / CI | 149 | `FULL` | [14.31](#1431-source-file-incitus-androidappbuildgradlekts) | `7f8ff8bcdb39...` |
| `SRC-032` | `INCITUS-Android/settings.gradle.kts` | Config / Build / XML / CI | 24 | `FULL` | [14.32](#1432-source-file-incitus-androidsettingsgradlekts) | `9b7d413925ac...` |
| `SRC-033` | `INCITUS-Android/gradle.properties` | Config / Build / XML / CI | 6 | `FULL` | [14.33](#1433-source-file-incitus-androidgradleproperties) | `790bf5fa73dc...` |
| `SRC-034` | `INCITUS-Android/gradle/wrapper/gradle-wrapper.properties` | Config / Build / XML / CI | 7 | `FULL` | [14.34](#1434-source-file-incitus-androidgradlewrappergradle-wrapperproperties) | `3d91f0932da9...` |
| `SRC-035` | `INCITUS-Android/app/proguard-rules.pro` | Config / Build / XML / CI | 16 | `FULL` | [14.35](#1435-source-file-incitus-androidappproguard-rulespro) | `36492bde1347...` |
| `SRC-036` | `INCITUS-Android/app/schemas/com.incitus.data.db.AppDatabase/1.json` | Config / Build / XML / CI | 158 | `FULL` | [14.36](#1436-source-file-incitus-androidappschemascomincitusdatadbappdatabase1json) | `988ef014350c...` |
| `SRC-037` | `INCITUS-Android/keystore.properties.example` | Config / Build / XML / CI | 5 | `FULL` | [14.37](#1437-source-file-incitus-androidkeystorepropertiesexample) | `ae89e546f05d...` |
| `SRC-038` | `INCITUS-Android/build.sh` | Config / Build / XML / CI | 111 | `FULL` | [14.38](#1438-source-file-incitus-androidbuildsh) | `cbdc10337122...` |
| `SRC-039` | `.github/workflows/android-ci.yml` | Config / Build / XML / CI | 134 | `FULL` | [14.39](#1439-source-file-githubworkflowsandroid-ciyml) | `134865ce40d2...` |
| `SRC-040` | `.gitignore` | Config / Build / XML / CI | 30 | `FULL` | [14.40](#1440-source-file-gitignore) | `1bc290e4ec14...` |
| `SRC-041` | `INCITUS-Android/app/src/main/res/xml/backup_rules.xml` | Config / Build / XML / CI | 6 | `FULL` | [14.41](#1441-source-file-incitus-androidappsrcmainresxmlbackup_rulesxml) | `c90de174086b...` |
| `SRC-042` | `INCITUS-Android/app/src/main/res/xml/data_extraction_rules.xml` | Config / Build / XML / CI | 13 | `FULL` | [14.42](#1442-source-file-incitus-androidappsrcmainresxmldata_extraction_rulesxml) | `b370f507d539...` |
| `SRC-043` | `INCITUS-Android/app/src/main/res/xml/file_paths.xml` | Config / Build / XML / CI | 4 | `FULL` | [14.43](#1443-source-file-incitus-androidappsrcmainresxmlfile_pathsxml) | `a847e372b6f5...` |
| `SRC-044` | `INCITUS-Android/app/src/main/res/values/strings.xml` | Config / Build / XML / CI | 6 | `FULL` | [14.44](#1444-source-file-incitus-androidappsrcmainresvaluesstringsxml) | `4cc916213b69...` |
| `SRC-045` | `INCITUS-Android/app/src/main/res/values/colors.xml` | Config / Build / XML / CI | 5 | `FULL` | [14.45](#1445-source-file-incitus-androidappsrcmainresvaluescolorsxml) | `c0a14cb8e3c2...` |
| `SRC-046` | `INCITUS-Android/app/src/main/res/values-night/colors.xml` | Config / Build / XML / CI | 4 | `FULL` | [14.46](#1446-source-file-incitus-androidappsrcmainresvalues-nightcolorsxml) | `01d225da4160...` |
| `SRC-047` | `INCITUS-Android/app/src/main/res/values/themes.xml` | Config / Build / XML / CI | 9 | `FULL` | [14.47](#1447-source-file-incitus-androidappsrcmainresvaluesthemesxml) | `0a0e481dac2b...` |
| `SRC-048` | `INCITUS-Android/app/src/main/res/values-night/themes.xml` | Config / Build / XML / CI | 9 | `FULL` | [14.48](#1448-source-file-incitus-androidappsrcmainresvalues-nightthemesxml) | `3d3da1b66438...` |
| `SRC-049` | `INCITUS-Android/app/src/main/res/drawable/ic_launcher_foreground.xml` | Config / Build / XML / CI | 37 | `FULL` | [14.49](#1449-source-file-incitus-androidappsrcmainresdrawableic_launcher_foregroundxml) | `48d819c81589...` |
| `SRC-050` | `INCITUS-Android/app/src/main/res/drawable/ic_launcher_monochrome.xml` | Config / Build / XML / CI | 18 | `FULL` | [14.50](#1450-source-file-incitus-androidappsrcmainresdrawableic_launcher_monochromexml) | `2fe0875b0c76...` |
| `SRC-051` | `INCITUS-Android/app/src/main/res/drawable/ic_notification.xml` | Config / Build / XML / CI | 11 | `FULL` | [14.51](#1451-source-file-incitus-androidappsrcmainresdrawableic_notificationxml) | `147189d65ec0...` |
| `SRC-052` | `INCITUS-Android/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` | Config / Build / XML / CI | 5 | `FULL` | [14.52](#1452-source-file-incitus-androidappsrcmainresmipmap-anydpi-v26ic_launcherxml) | `32715ff646f6...` |
| `SRC-053` | `INCITUS-Android/app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml` | Config / Build / XML / CI | 5 | `FULL` | [14.53](#1453-source-file-incitus-androidappsrcmainresmipmap-anydpi-v26ic_launcher_roundxml) | `32715ff646f6...` |
| `TST-001` | `INCITUS-Android/app/src/test/java/com/incitus/domain/WorkoutEngineTest.kt` | JVM Unit Test | 405 | `FULL` | [15.1](#151-test-file-incitus-androidappsrctestjavacomincitusdomainworkoutenginetestkt) | `aa6b4e780f8f...` |
| `TST-002` | `INCITUS-Android/app/src/test/java/com/incitus/domain/AudioEngineTest.kt` | JVM Unit Test | 233 | `FULL` | [15.2](#152-test-file-incitus-androidappsrctestjavacomincitusdomainaudioenginetestkt) | `0c07382f9233...` |
| `TST-003` | `INCITUS-Android/app/src/test/java/com/incitus/data/PlanRepositoryTest.kt` | JVM Unit Test | 172 | `FULL` | [15.3](#153-test-file-incitus-androidappsrctestjavacomincitusdataplanrepositorytestkt) | `998cdc1d4a7b...` |
| `TST-004` | `INCITUS-Android/app/src/test/java/com/incitus/domain/WorkoutFormattingAndStreakTest.kt` | JVM Unit Test | 103 | `FULL` | [15.4](#154-test-file-incitus-androidappsrctestjavacomincitusdomainworkoutformattingandstreaktestkt) | `e450db9f935f...` |
| `TST-005` | `INCITUS-Android/app/src/androidTest/java/com/incitus/data/AppDatabaseIntegrationTest.kt` | Instrumented Test | 163 | `FULL` | [15.5](#155-test-file-incitus-androidappsrcandroidtestjavacomincitusdataappdatabaseintegrationtestkt) | `a2c5ad29e19b...` |
| `TST-006` | `INCITUS-Android/app/src/androidTest/java/com/incitus/ui/IncitusUiTest.kt` | Instrumented Test | 283 | `FULL` | [15.6](#156-test-file-incitus-androidappsrcandroidtestjavacomincitusuiincitusuitestkt) | `273ed4aa850e...` |
| `DOC-001` | `ARCHITECTURE.md` | Project Markdown Doc | 57 | `EXCLUDED` (Doc only; see §17) | [§17](#17-omissions-redactions-and-limitations) | `4134d50fe178...` |
| `DOC-002` | `CHANGELOG.md` | Project Markdown Doc | 40 | `EXCLUDED` (Doc only; see §17) | [§17](#17-omissions-redactions-and-limitations) | `8820db9c382f...` |
| `DOC-003` | `INCITUS-Android/README.md` | Project Markdown Doc | 171 | `EXCLUDED` (Doc only; see §17) | [§17](#17-omissions-redactions-and-limitations) | `17e32f3ffca3...` |
| `DOC-004` | `INCITUS_v3.0_Design_Document.md` | Project Markdown Doc | 894 | `EXCLUDED` (Doc only; see §17) | [§17](#17-omissions-redactions-and-limitations) | `7d83c2e524fc...` |
| `DOC-005` | `README.md` | Project Markdown Doc | 125 | `EXCLUDED` (Doc only; see §17) | [§17](#17-omissions-redactions-and-limitations) | `2ec9eb08f57d...` |
| `WRP-001` | `INCITUS-Android/gradlew` | Standard Gradle Wrapper Script | 252 | `EXCLUDED` (Upstream boilerplate; see §17) | [§17](#17-omissions-redactions-and-limitations) | `a3648413b47e...` |
| `WRP-002` | `INCITUS-Android/gradlew.bat` | Standard Gradle Wrapper Script | 94 | `EXCLUDED` (Upstream boilerplate; see §17) | [§17](#17-omissions-redactions-and-limitations) | `57931b17dd22...` |
| `BIN-001` | `INCITUS-Android/app/src/main/assets/audio/*.ogg (49 files)` | Binary (OGG Vorbis Audio, 49 files) | 0 | `EXCLUDED` (Binary asset; see §16.2 & §17) | [§16.2](#162-non-text-resources--binary-assets-inventory-134-tracked-binary-files) | `N/A (Binary)` |
| `BIN-002` | `INCITUS-Android/app/src/main/res/drawable-nodpi/*.webp (17 files)` | Binary (WebP Raster (1376x768), 17 files) | 0 | `EXCLUDED` (Binary asset; see §16.2 & §17) | [§16.2](#162-non-text-resources--binary-assets-inventory-134-tracked-binary-files) | `N/A (Binary)` |
| `BIN-003` | `INCITUS-Android/gradle/wrapper/gradle-wrapper.jar` | Binary (Java JAR Binary, 1 files) | 0 | `EXCLUDED` (Binary asset; see §16.2 & §17) | [§16.2](#162-non-text-resources--binary-assets-inventory-134-tracked-binary-files) | `N/A (Binary)` |
| `BIN-004` | `INCITUS_v3.0_Design_Document.pdf` | Binary (PDF Document, 1 files) | 0 | `EXCLUDED` (Binary asset; see §16.2 & §17) | [§16.2](#162-non-text-resources--binary-assets-inventory-134-tracked-binary-files) | `N/A (Binary)` |
| `BIN-005` | `Picture/*.webp (17 files)` | Binary (WebP Raster Archive, 17 files) | 0 | `EXCLUDED` (Binary asset; see §16.2 & §17) | [§16.2](#162-non-text-resources--binary-assets-inventory-134-tracked-binary-files) | `N/A (Binary)` |
| `BIN-006` | `Voice/*.ogg (49 files)` | Binary (OGG Audio Archive, 49 files) | 0 | `EXCLUDED` (Binary asset; see §16.2 & §17) | [§16.2](#162-non-text-resources--binary-assets-inventory-134-tracked-binary-files) | `N/A (Binary)` |

### 16.2 Non-Text Resources & Binary Assets Inventory (134 Tracked Binary Files)

| ID | Original Path Pattern | File Type | File Count | Total Size | Purpose | Affects Runtime Behavior |
|---|---|---|---:|---:|---|---|
| `BIN-001` | `INCITUS-Android/app/src/main/assets/audio/*.ogg (49 files)` | OGG Vorbis Audio | 49 | 620,246 B | Offline speech prompts loaded by ExoAudioTrack via asset:///audio/<name>.ogg | Yes (Audio cues) |
| `BIN-002` | `INCITUS-Android/app/src/main/res/drawable-nodpi/*.webp (17 files)` | WebP Raster (1376x768) | 17 | 830,652 B | Bundled exercise pose illustrations rendered by Components.kt::ExerciseImage() | Yes (UI illustrations) |
| `BIN-003` | `INCITUS-Android/gradle/wrapper/gradle-wrapper.jar` | Java JAR Binary | 1 | 43,504 B | Gradle 8.9 wrapper bootstrapper binary | Build-time only |
| `BIN-004` | `INCITUS_v3.0_Design_Document.pdf` | PDF Document | 1 | 165,782 B | Exported PDF copy of historical v3.0 software design document | No (Documentation) |
| `BIN-005` | `Picture/*.webp (17 files)` | WebP Raster Archive | 17 | 830,652 B | Root archive of the 17 exercise illustrations (also mirrored in drawable-nodpi) | No (README preview / archive) |
| `BIN-006` | `Voice/*.ogg (49 files)` | OGG Audio Archive | 49 | 620,246 B | Root archive of the 49 voice cues (mirrored in assets/audio) | No (Archive) |

### 16.3 Source Coverage Calculation

- **Eligible Production Kotlin Code**: `6,148 / 6,148 LOC = 100.0%` (`28 / 28` files = **100.0%**)
- **Eligible Config / Manifest / Schema / CI / Build Scripts**: `832 / 832 LOC = 100.0%` (`25 / 25` files = **100.0%**)
- **Combined Production + Config Eligibility Coverage**: `6,980 / 6,980 LOC = 100.0%` (`53 / 53` files = **100.0%**)
- **First-Party Test Code Coverage**: `1,359 / 1,359 LOC = 100.0%` (`6 / 6` files = **100.0%**)

---

## 17. OMISSIONS, REDACTIONS AND LIMITATIONS

### 17.1 Excluded Tracked Files & Rationale
1. **Binary Media & Wrappers (`134` files)**: Cannot be meaningfully audited as source text (`assets/audio/*.ogg`, `drawable-nodpi/*.webp`, `Picture/*.webp`, `Voice/*.ogg`, `gradle-wrapper.jar`, `INCITUS_v3.0_Design_Document.pdf`). Inventoried in Section 16.2 with exact file counts and byte sizes.
   - *Review Impact*: Claude cannot visually inspect the WebP images or listen to the OGG audio files, though all resource-name mappings (`Workout.kt` <-> `Components.kt::exerciseDrawableRes()` <-> `AudioEngine.kt`) are fully inspectable in Kotlin source.
2. **Gradle Wrapper Boilerplate Scripts (`2` files, `346` LOC)**: `INCITUS-Android/gradlew` and `gradlew.bat` are unmodified Gradle 8.9 generated launch scripts (`EXCLUDED` from Section 14 to avoid noise while `gradle-wrapper.properties` is included `FULL` as `SRC-034`).
3. **Standalone Project Markdown Documentation (`5` files, `1,287` LOC)**: `README.md`, `INCITUS-Android/README.md`, `ARCHITECTURE.md`, `CHANGELOG.md`, and `INCITUS_v3.0_Design_Document.md` are excluded from verbatim code embedding because Section 3 requires inspecting actual code/config rather than relying on prior documentation.

### 17.2 Gitignored / Untracked Local Files (Excluded by Security & Build Hygiene)
- `INCITUS-Android/keystore.properties` and `INCITUS-Android/keystore/incitus-release.jks`: Excluded to prevent exposing local development signing certificates/passwords.
- `INCITUS-Android/local.properties`: Excluded (machine-specific Android SDK path).
- `.toolchain/`, `INCITUS-Android/.gradle/`, `INCITUS-Android/.kotlin/`, `INCITUS-Android/app/build/`, `INCITUS-Android/dist/`, `backup_pictures/`, `generated_animated_webp/`: Local tools, build outputs, and legacy media scratch caches.
- **Third-Party Libraries**: Compose, Material 3, Room, DataStore, Media3 ExoPlayer, Kotlin Coroutines, and `sh.calvin:reorderable` are excluded as source and documented by exact resolved version and wrapper integration points in Sections 02, 05, and 11.

### 17.3 Secret Redactions
- **None Required (`0` redactions)**: Every tracked production, config, and test file in Git was verified clean of credentials prior to embedding. `INCITUS-Android/keystore.properties.example` contains only `CHANGE_ME` placeholders and is embedded unmodified as `SRC-037`.

### 17.4 Execution & Verification Limitations
- **Instrumented Tests During This Snapshot Pass**: `adb devices` showed no active device or emulator during generation on `2026-12-01`; `connectedDebugAndroidTest` is accurately marked `NOT EXECUTED` for the live run on this date, with CI Run `#46332630978` on commit `5950ac1` cited separately as prior automated emulator verification (`11/11` passing).
- **Physical Android Hardware**: Not tested on a physical phone (`NOT VERIFIED`; Issue #1 remains OPEN).
- **Line-by-Line Code Coverage Metric**: No JaCoCo/Kover coverage plugin is configured (`NOT MEASURED`).
