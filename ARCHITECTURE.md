# INCITUS Architecture & Decisions

## 1. 分层架构概览

INCITUS 采用单模块 Jetpack Compose + MVVM + UDF (Unidirectional Data Flow) + Repository 分层架构：

```text
Compose UI Screens (WorkoutScreen / HistoryScreen / PlanListScreen / PlanEditorScreen / SettingsScreen / OnboardingScreen / ShareCardScreen)
        │  collectAsStateWithLifecycle()           │ user intents
        ▼                                          ▼
                   AppViewModel (Single Activity UDF Hub)
        ├──► Domain Layer (Pure Kotlin / Zero UI Coupling)
        │      ├── WorkoutEngine (MonotonicClock + O(1) IntArray lookup + synchronized(lock) + CONFLATED wakeSignal)
        │      ├── AudioEngine (Dual AudioTrack abstraction -> ExoAudioTrack)
        │      ├── WorkoutTiming & Workout (Schedule builder & 17-exercise catalog)
        │      └── ShareCardRenderer (Cache pruning + MediaStore safe write + FileProvider)
        ├──► Data Layer
        │      ├── PlanRepository / WorkoutRepository (Interfaces & Room impls)
        │      ├── AppDatabase (Room v1, exportSchema = true -> app/schemas/, tables: workout_history, workout_plan, exercise_def)
        │      └── SettingsRepository (DataStore Preferences + IOException recovery)
        └──► Service Layer
               └── WorkoutService (START_NOT_STICKY ForegroundService tied to active workout lifecycle)
```

---

## 2. 关键数据流

1. **训练执行流**：`AppViewModel.startWorkout()` 通过 `inProgress || collectJob?.isActive == true` 防护连点重入，同步初始化 `newEngine.startSession()` 与快照状态后锁定 `_sessionPlan`，再收集 `engine.start()`；每帧经 `StateFlow<WorkoutState>` 驱动 `WorkoutScreen` 与 `AudioEngine.onTick()`，同时在 `workoutRunning` 为真期间绑定更新 `WorkoutService` 并维持 `view.keepScreenOn = true`。`AppViewModel.onCleared()` 在宿主退出时停止残余服务。
2. **计划热响应流**：`AppViewModel` 通过 `combine(settingsRepo.settings.preferredPlanId.distinctUntilChanged(), planRepo.observePlans())` 联合订阅；用户在 `PlanEditorScreen` 编辑（由 `rememberSaveable` 保持配置变更未保存草稿）、重排或删除计划后，`_activePlan` 自动实时刷新，且不影响正在进行的 `_sessionPlan`。
3. **分享卡片生成流**：`ShareCardScreen` 利用 Compose `GraphicsLayer.record` 离屏捕获卡片位图；分享时先清理 `cacheDir/shared/` 历史缓存（保留最新 5 张），保存相册时在写入失败后主动清理 Pending URI。

---

## 3. 架构决策记录 (ADR)

### ADR-001：保留轻量手工 DI 容器 (`AppContainer`) 与单一 `AppViewModel`
* **背景**：工程规模紧凑，`IncitusApp` 中已实现清晰的接口抽象（`WorkoutRepository`、`PlanRepository`、`AudioTrack`、`MonotonicClock`）。
* **决策**：继续保留 `AppContainer` 与单一 `AppViewModel`，不引入 Hilt/Dagger。
* **权衡**：避免新增注解处理与构建耗时；未来若拆分多模块或复杂表单，可再按屏幕拆分 Feature ViewModel。

### ADR-002：将 17 张动作 WebP 迁至 `drawable-nodpi/` 并改用 Compose `Image` + `@DrawableRes`
* **背景**：1376×768 位图原先置于无密度限定符目录 `res/drawable/`（系统按 `mdpi` 160dpi 自动放大），且使用 `AndroidView(ImageView)` 与反射 `resources.getIdentifier` 触发 Lint 警告。
* **决策**：迁移至 `res/drawable-nodpi/`，并在 `Components.kt` 通过 `exerciseDrawableRes()` 编译期 `when` 映射直接传给原生 Compose `Image`。
* **结果**：消除多余位图缩放与视图互操作开销，清除相关 Lint 警告。

### ADR-003：`WorkoutService` 使用 `START_NOT_STICKY` 与生命周期绑定防护
* **背景**：纯本地训练场景无需系统在进程意外终止后空重启服务；否则会出现无活动引擎支撑的僵尸通知。
* **决策**：`WorkoutService.onStartCommand` 对 `intent == null` 调用 `stopSelf()` 并返回 `START_NOT_STICKY`；同时通过 `DisposableEffect(workoutRunning)` 内的 `rememberUpdatedState` 区分配置重建与主动退出，`AppViewModel.onCleared()` 主动 `stopService` 兜底，`finished` 状态锁防止结束后通知重现。

### ADR-004：保持 Room v1 Schema 并启用 Schema 导出与验证
* **背景**：现有 Room 数据库（`incitus.db` v1）已在用户侧存有数据，当前无需结构变更，但未来演进（Issue #5）需要可靠迁移基线。
* **决策**：保持 `version = 1`，开启 `exportSchema = true` 并将 `1.json` 导出到 `app/schemas/` 纳入 Git 跟踪，在 `AppDatabaseIntegrationTest` 中引入 `MigrationTestHelper` 验证 v1 建库与读取契约，同时在 `backup_rules.xml` / `data_extraction_rules.xml` 中正确纳入 WAL/SHM 与 `datastore/`。

### ADR-005：CI 采用 Node 24 Actions 与 `android-emulator-runner@v2` 隔离仪器化 Job
* **背景**：原单 Job CI 仅跑 JVM 单测与 Lint，且 `v4` 系列 Action 触发 Node 20 弃用警告；而直接在 GitHub Actions `ubuntu-latest` 上使用 Gradle Managed Devices 快照建库易因无头快照异常退出而失败。
* **决策**：将 Actions 全面升级至当前支持 Node 24 的版本（`actions/checkout@v7`、`actions/setup-java@v6`、`gradle/actions/setup-gradle@v6`、`actions/upload-artifact@v7`、`reactivecircus/android-emulator-runner@v2`），拆出独立的 `instrumented-tests` Job 在 API 34 `aosp_atd`（`swiftshader_indirect`）上运行 `connectedDebugAndroidTest`，同时保留 `app/build.gradle.kts` 中的 `ciApi34` GMD 配置供本地调试使用。
