# Changelog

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
