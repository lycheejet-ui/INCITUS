# INCITUS Architecture & Decisions

## 1. 分层架构概览

INCITUS 采用单模块 Jetpack Compose + MVVM + UDF (Unidirectional Data Flow) + Repository 分层架构：

```text
Compose UI Screens (WorkoutScreen / HistoryScreen / PlanListScreen / PlanEditorScreen / SettingsScreen / OnboardingScreen / ShareCardScreen)
        │  collectAsStateWithLifecycle()           │ user intents
        ▼                                          ▼
                   AppViewModel (Single Activity UDF Hub)
        ├──► Domain Layer (Pure Kotlin / Zero UI Coupling)
        │      ├── WorkoutEngine (MonotonicClock + O(1) IntArray lookup + CONFLATED wakeSignal)
        │      ├── AudioEngine (Dual AudioTrack abstraction -> ExoAudioTrack)
        │      ├── WorkoutTiming & Workout (Schedule builder & 17-exercise catalog)
        │      └── ShareCardRenderer (Cache pruning + MediaStore safe write + FileProvider)
        ├──► Data Layer
        │      ├── PlanRepository / WorkoutRepository (Interfaces & Room impls)
        │      ├── AppDatabase (Room v1: workout_history, workout_plan, exercise_def)
        │      └── SettingsRepository (DataStore Preferences + IOException recovery)
        └──► Service Layer
               └── WorkoutService (ForegroundService tied strictly to running workout lifecycle)
```

---

## 2. 关键数据流

1. **训练执行流**：`AppViewModel.startWorkout()` 构建 `WorkoutEngine` 与对应动态半程的 `AudioEngine`，启动协程收集 `engine.start()`；每帧通过 `StateFlow<WorkoutState>` 驱动 `WorkoutScreen`，同时驱动 `AudioEngine.onTick()`，并在 `WorkoutRunning` 为真期间绑定更新 `WorkoutService` 与维持 `view.keepScreenOn = true`。
2. **计划热响应流**：`AppViewModel` 通过 `combine(settingsRepo.settings.preferredPlanId, planRepo.observePlans())` 联合订阅；用户在 `PlanEditorScreen` 修改、重排或删除当前选中计划后，`_activePlan` 自动实时刷新。
3. **分享卡片生成流**：`ShareCardScreen` 利用 Compose `GraphicsLayer.record` 离屏捕获卡片位图；分享时先清理 `cacheDir/shared/` 历史缓存（保留最新 5 张），保存相册时在写入失败后主动清理 Pending URI。

---

## 3. 架构决策记录 (ADR)

### ADR-001：保留轻量手工 DI 容器 (`AppContainer`) 与单一 `AppViewModel`
* **背景**：工程规模紧凑（27 个 Kotlin 源文件，无多模块复用需求），`IncitusApp` 中已实现清晰的接口抽象（`WorkoutRepository`、`PlanRepository`、`AudioTrack`、`MonotonicClock`）。
* **决策**：继续保留 `AppContainer` 与单一 `AppViewModel`，不引入 Hilt/Dagger。
* **权衡**：避免新增注解处理与构建耗时；未来若拆分为独立功能模块或增加复杂异步表单，可按屏幕逐个拆分 Feature ViewModel。

### ADR-002：将 17 张动作 WebP 迁至 `drawable-nodpi/` 并改用 Compose `Image` + `@DrawableRes`
* **背景**：1376×768 位图原先置于无密度限定符目录 `res/drawable/`（Android 默认视作 `mdpi` 160dpi），在 480dpi 设备上被系统放大 3 倍（面积/内存暴涨 9 倍），且使用 `AndroidView(ImageView)` 与反射 `resources.getIdentifier` 触发多条 Lint 警告。
* **决策**：迁移至 `res/drawable-nodpi/`，并在 `Components.kt` 通过 `exerciseDrawableRes()` 编译期 `when` 映射直接传给原生 Compose `Image`。
* **结果**：显著降低训练页内存峰值与视图互操作开销，同时消除 17 条 `IconLocation`、17 条 `UnusedResources` 与 `DiscouragedApi` Lint 警告。

### ADR-003：延续 `FOREGROUND_SERVICE_DATA_SYNC` 并通过显式运行期生命周期防止通知复活
* **背景**：Android 14+ 要求声明明确的前台服务类型；若更换为 `health` 等受限权限，或改用更重型的定时服务，会引入 Play 审核与权限变动。
* **决策**：保持自用离线场景下稳定的 `dataSync`，并将 `WorkoutService` 的绑定严格收敛在 `DisposableEffect(workoutRunning)` 内，同时在 `WorkoutService` 内加入 `finished` 状态与 Android 13+ `POST_NOTIFICATIONS` 显式权限检查。

### ADR-004：保持 Room v1 Schema 与当前稳定依赖版本
* **背景**：现有 Room 数据库（`incitus.db` v1）已在真机/用户侧存有历史打卡和自定义计划，AGP 8.7.3 + Kotlin 2.0.20 + Compose BOM 2024.09.03 编译运行稳定。
* **决策**：不升级无关大版本依赖，也不破坏 Room v1 表结构，仅修正 `backup_rules.xml` / `data_extraction_rules.xml` 使 Room WAL 文件与 DataStore 偏好设置均被纳入备份恢复范围。
