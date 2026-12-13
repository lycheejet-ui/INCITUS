# Changelog

## [3.1.2] - 2026-12-13

### Fixed — 相位渐变对比度（`IncitusPalette` / `WorkoutScreen`）

- **渐变铺底跌破 WCAG AA**：训练屏 `Brush.verticalGradient` 的深色端点并非纯色 `work` / `rest`，浅色模式下 `deepen(0.26f)` 把陶土橙的相对亮度从 0.243 压到 0.180，深色前景对比度由 4.94:1 跌到 **2.98:1**。原有 `ThemeContrastTest` 只测纯色铺底，该缺陷完全未覆盖。修复方式为新增 `phaseGradientStops()` 统一生成三停靠点渐变，**浅色模式只提亮**（`lighten` 0.22/0.17/0.12）不再压暗，配合 `contentOnGradient()` 取"渐变最差停靠点"而非中间值来选择深/浅前景。20 个组合（5 配色 × 2 模式 × 2 相位）主文字实测最差 **5.75:1**。
- **次要文字 alpha 合成跌破 AA**：原实现用 `contentColor.copy(alpha = 0.62f–0.78f)`，与背景合成后对比度线性跌落至 **2.07:1**（最差为 haze_blue 浅色）。改为 `softContentOn()`：显式混色并二分夹取，保证"混合后的合成色"对渐变最差背景 ≥ 4.5:1；当偏好幅度本身安全时直接采用（实际允许 t = 0.17～0.34）。
- **辅助容器底纹**：`BlockChip` / `SecondaryAction` / `FinishedControls` / `WorkoutProgressBar` 的半透明底改为 `tintAwayFrom()` / `blend()`，底纹方向始终远离前景亮度，不再出现"前景与底纹同向变浅"。
- **新增 `GradientContrastTest`（8 用例）**：锁定渐变恒为三停靠点、每个停靠点满足 AA、浅色模式只提亮、次要文字夹取后达标、`preferBlend = 1f` 的极端输入仍守住 4.5:1、`tintAwayFrom` 在 6 档幅度下单调不降、`contentOnGradient` 取最差停靠点而非中间值、`blend` 端点精确与越界夹取。

### Changed — 死代码清理

- **仓储层**：`WorkoutRepository` 删除 `observeTrainedDates` / `observeSessionCount` / `latest` / `delete`；`WorkoutHistoryDao` 由 9 个方法收窄至 2 个（`observeAll` / `insert`）。`PlanRepository` 删除接口层 `renamePlan` / `updateExercises` / `exercisesFor`（生产全部走原子的 `updatePlan`），DAO 层保留因 `updatePlan` 依赖。`WorkoutPlanDao.latest` 删除。
- **启动期无效 IO**：`IncitusApp.seedExerciseDefs()` 在 `onCreate()` 向 `exercise_def` 写入 17 条，但全工程无任何读取方，且与首屏渲染争抢 IO 线程。移除调用；**表结构与 `ExerciseDefDao` 保留**，属 schema v1 契约，删除需破坏性迁移且收益为负。
- **常量与参数**：删除零引用的 `WorkoutTiming.DEFAULT_TOTAL_SEC`；删除 `PrimaryAction` 中从未被使用的 `accent` 参数，连带移除 `IdleContent` 因此失效的 `palette` / `isDark` 入参。`Workout.TOTAL_DURATION_SEC` 保留（`WorkoutEngineTest` 引用）。

### Performance

- **组合期重复构建调度表**：`WorkoutScreen.IdleContent` 中 `totalDurationSec(plan)` 与 `buildSchedule(plan)` 各自构建一次 785s 时间轴，每次重组重复分配 `ArrayList` + 30 余个 `TimelineSegment`。改为先 `remember` 调度表、总时长直接取末段 `endSec`。
- **计划列表逐帧解码与格式化**：`PlanListScreen` 的内置计划副标题在每次重组都重建整套调度表，自定义计划则逐条 `IdListCodec.decode` + `String.format`；该 `Column` 处在 `verticalScroll` 中，滚动每帧触发。两处均提升为 `remember`（自定义计划依赖 `plans`），滚动期间不再产生解码与格式化分配。

### Tests

- 纯 JVM 单测 **72 → 80**（新增 `GradientContrastTest` 8 个）。
- 仪器化测试 **15**（`plan_repository_crud_and_flow_updates` 改调单事务 `updatePlan`；`workout_repository_records_and_queries_history_in_desc_order` 改为锁定"`date` 由 `startedAt` + 时区派生"契约，替换已删除 API 的断言）。

### Verification

- `testDebugUnitTest` 80/80 通过；`compileDebugAndroidTestKotlin` 通过。
- `lintDebug` **0 error / 17 warning**，全部为 `GradleDependency`（16）与 `OldTargetApi`（1）的版本升级提示，无代码质量问题。
- `assembleDebug`（14 MB）与 `assembleRelease`（3.2 MB，含 R8 + `lintVitalRelease`）均 BUILD SUCCESSFUL。

### Version

- 版本号 `3.1.1` → `3.1.2`（`versionCode = 312`）。

---

## [3.1.1] - 2026-12-07

### Fixed — 训练可靠性与无障碍

- **锁屏语音丢失（`WorkoutService` / `AndroidManifest.xml`）**：计时协程依赖 `delay`，设备锁屏进入 Doze 后 CPU 挂起会导致整秒 state 被丢弃，单调时钟只保证时间正确、不补发被跳过的事件。前台服务现于训练期间持有 `PARTIAL_WAKE_LOCK`（60 分钟兜底超时，`finish()` / `onDestroy()` 立即释放），并补齐 `Log.w` 诊断。
- **前台服务类型语义错配**：`foregroundServiceType` 由 `mediaPlayback` 改为 `dataSync`，权限同步替换为 `FOREGROUND_SERVICE_DATA_SYNC`，与设计文档 §3.2 及服务实际职责（计时 + 通知，不承载播放）一致。
- **换边提醒漏帧即丢失（`WorkoutEngine` / `WorkoutScreen`）**：闪烁窗口由单帧 `elapsedInPhase == 15` 扩展为 15–16s 两秒窗口；UI 侧按动作索引去重触发震动，窗口内任意一帧到达即可补发且只发一次。
- **训练屏横屏 / 大字号溢出（`WorkoutScreen`）**：`ActiveContent` 拆分为横屏双栏与竖屏单列两套布局；竖屏列可滚动兜底，倒计时字号按可用高度换算物理尺寸并封顶 110sp，避免系统字号放大后按钮被裁出屏幕。
- **对比度不达 WCAG AA（`IncitusPalette.contentOn`）**：前景色由固定阈值 0.32 改为显式比较深/浅候选色的对比度取优。默认陶土橙铺底由 3.50:1（白字）提升到 4.94:1（深字），5 套配色 20 个铺底组合最差 4.94:1，全部满足 AA 正文 4.5:1。
- **跳过到底仍记为完整完成（`WorkoutEngine` / `AppViewModel`）**：新增 `skippedExerciseCount`（仅统计被跨越的动作段，跳过休息不计），`persistCompletion` 据此写入 `completedAll`，连点跳过不再刷出"完整完成 13:05"记录；历史与详情页文案改为"完整完成 / 含跳过"，并移除用 785s 硬编码分母的百分比。

### Fixed — 数据与状态一致性

- **设置流 IO 异常后永久冻结（`SettingsRepository`）**：`catch { emit(lastKnown) }` 会终止整条流，导致此后 `edit()` 写入不再被观察。改为 `retryWhen` 指数退避（250ms→5s 封顶）重试，异常期间继续显示 `lastKnown`，恢复后自动接上。
- **计划更新非原子（`PlanRepository` / `IncitusApp`）**：新增 `updatePlan()`，经注入的 `RoomDatabase.withTransaction` 单事务完成"改名 + 换动作"，消除半更新窗口；`AppViewModel.savePlan` 改用它。
- **写入异常未捕获（`AppViewModel`）**：`savePlan` / `deletePlan` / 全部设置写入统一 `runCatching + Log.e`；`savePlan` 新增 `onError` 回调，编辑器保存失败时复位 `isSaving` 并提示"保存失败,请重试"，不再永久禁用保存按钮。
- **同秒文件名冲突（`ShareCardRenderer`）**：缓存与相册文件名时间戳精确到毫秒（`yyyyMMdd_HHmmss_SSS`）。
- **跨零点日期陈旧（`HistoryScreen`）**：`today` 改为每分钟刷新的状态，连续打卡天数同步以该日期计算。
- **死代码与文案**：移除未被调用的 `AppViewModel.createPlan`；分享按钮文案由"分享到微信"改为"分享"（实际走系统选择器）；训练屏"本轮结构"摘要改为从调度表推导，不再硬编码 `30s`。

### Fixed — 资源与质检

- 补齐 adaptive-icon 的 `<monochrome>` 声明，Android 13+ 主题图标生效，同时消除 `MonochromeLauncherIcon` 与 `UnusedResources` 三条 Lint 警告。
- 新增 `app/lint.xml`，对 `mipmap-anydpi-v26` 的 `ObsoleteSdkInt` 做定向屏蔽并注明 AAPT2 合并限制。Lint 警告由 20 条降至 16 条（剩余 15 条 `GradleDependency` + 1 条 `OldTargetApi`，均为依赖/目标版本升级建议）。

### Tests

- 纯 JVM 单测 **58 → 72**：新增 `ThemeContrastTest`（3，配色对比度回归）、`WorkoutEngineTest` 跳过计数与闪烁窗口（4）、`PlanRepositoryTest` 事务性更新（1）。
- 仪器化测试 **11 → 15**：新增 `workout_screen_landscape_keeps_controls_reachable`（640×360dp 横屏下暂停/跳过/取消/动作名均可见）。
- 版本号 `3.1` → `3.1.1`（`versionCode = 311`）。

---

## [3.1.0-modernization] - 2026-11-30

### Security & Governance
- 将 GitHub 仓库可见性修正为 `PRIVATE`，并在可达 Git 历史全量扫描确认零签名私钥、密钥与本地 APK 泄漏后进一步加固 `.gitignore`。
- 明确本地签名与未来 Tag 自动发布的隔离策略（`keystore.properties.example` 模板入库，CI 执行未签名 `assembleRelease` 验证 R8/Shrink）。

### Fixed
- **WorkoutService / MainActivity / AppViewModel**：
  - 将 `WorkoutService.onStartCommand` 改为 `START_NOT_STICKY` 并拦截 `intent == null` 空重启；`AppViewModel.onCleared()` 主动停止残余 `WorkoutService`，避免异常退出后遗留僵尸前台通知；
  - `AppViewModel.startWorkout()` 同步完成 `startSession()` + 快照写入并用 `inProgress || collectJob?.isActive == true` 防重入，消除极速双击触发并发会话窗口；
  - 修复训练结束（`FINISHED`）后通知复现竞争，补全 Android 13+ `POST_NOTIFICATIONS` 检查与引导页结束后延迟请求，开启 `keepScreenOn`，通过 `rememberUpdatedState` 防止配置重建误杀服务，并以 `rememberSaveable` 防止 `ShareCardScreen` 重开；
  - 通过 `combine(_settings, _plans)` 去重订阅实时同步激活计划，新增 `_sessionPlan` 隔离进行中的训练，并在 `onCleared()` 释放 `ExoPlayer` 实例；
  - 为 `WorkoutEngine` 引入 `synchronized(lock)` 与 `Channel.CONFLATED` `wakeSignal`；为 `AudioEngine` 增加 `state.isPaused` 保护、`runCatching` 音轨容错及自定义计划 `halfwaySec`。
- **UI/UX & State Restoration**：
  - `PlanEditorScreen` 使用 `rememberSaveable(planId)` 保持未保存的计划名称与动作列表跨越屏幕旋转/配置重建，叠加 `isSaving` 防双击保存与 TopAppBar 标题溢出省略；
  - `OnboardingScreen` 为每一页引入 `BoxWithConstraints` + `verticalScroll`，修复紧凑小屏或大字号下内容裁剪；
  - `WorkoutScreen` 放弃训练弹窗与 `PlanListScreen` 删除确认弹窗改用 `rememberSaveable` 保持弹窗状态；补充全链路 `BackHandler` 与 TalkBack 语义描述。
- **Data & Storage**：
  - DataStore `IOException` 兜底恢复；修正 `backup_rules.xml` 与 `data_extraction_rules.xml`；`ShareCardRenderer` 缓存上限淘汰（最多保留 5 张）与 MediaStore `IS_PENDING` 写入失败清理；统一 `Locale.US` 格式化。

### Performance
- 将 17 张 1376×768 动作教学 WebP 从 `res/drawable/` 迁至 `res/drawable-nodpi/`。
- `ExerciseImage` 从 `AndroidView(ImageView)` + `resources.getIdentifier` 重构为纯 Compose `Image` + 编译期 `@DrawableRes` 查找。

### Database, CI/CD, Tests & Docs
- 开启 Room `exportSchema = true`（保持 `version = 1`），导出 `app/schemas/com.incitus.data.db.AppDatabase/1.json` 并引入 `room-testing` `MigrationTestHelper` v1 Schema 验证测试。
- 纯 JVM 回归单测扩充至 **58 个用例**，仪器化测试扩充至 **11 个用例**（4 个 Room In-Memory / Schema 测试 + 7 个 Compose UI 测试，含 `StateRestorationTester` 与紧凑视口测试）。
- 升级 GitHub Actions 至 Node 24 版本（`actions/checkout@v7`、`actions/setup-java@v6`、`gradle/actions/setup-gradle@v6`、`actions/upload-artifact@v7`、`reactivecircus/android-emulator-runner@v2`），新增独立 `instrumented-tests` Job 在 API 34 `aosp_atd` 模拟器上运行 `connectedDebugAndroidTest`（保留本地 `ciApi34` GMD 配置），配置最小 `contents: read` 权限与 `concurrency` 取消机制。
- 将 `INCITUS-Android/build.sh` 标准化为基于 Gradle Wrapper 与系统 JDK 17，移除私有 `.toolchain/` 前提假设，对齐全部文档版本为 `v3.1`（`versionCode = 310`）并验证干净克隆离线/无内置工具链构建通过。

---

## [3.1.0] - 2026-11-07
- 彻底重绘全部 17 套动作双姿态矢量示范卡（统一现代渐变寸头、深碳黑轮廓跑鞋、标准 10kg 杠铃片与运动生物力学校准），背景纯白化并压缩为轻量 WebP。
- 应用版本号升级为 `3.1`（`versionCode = 310`）。

## [3.0.0] - 2026-10-22
- 基于 `INCITUS_v3.0_Design_Document.md` 完成 785s 引擎、双轨音频、Room 三表、自定义计划 CRUD 与真拖拽排序、深色模式、莫兰迪配色与随机分享卡片。
