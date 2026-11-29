# Changelog

## [3.1.0-modernization] - 2026-11-29

### Fixed
- **WorkoutService / MainActivity**：修复训练结束 (`FINISHED`) 后状态微调意外重新弹出常驻通知的生命周期竞争；新增 Android 13+ `POST_NOTIFICATIONS` 显式权限检查以消除 Lint Error；训练期间开启 `view.keepScreenOn` 防止屏幕息屏；延迟至首次引导结束后请求通知权限并修复深色模式冷启动白屏闪烁。
- **AppViewModel / WorkoutEngine / AudioEngine**：
  - 通过 `combine(preferredPlanId, observePlans())` 修复编辑或删除当前选中计划后训练页仍加载旧快照的问题；
  - 新增 `AppViewModel.onCleared()` 释放 ExoPlayer 实例，防止进程/Activity 重建资源泄漏；
  - 为 `WorkoutEngine` 引入 `Channel.CONFLATED` `wakeSignal`，使暂停、恢复、跳过实现毫秒级即时唤醒；在暂停态跳过最后一段完成训练时正确清除 `isPaused` 状态；
  - 为 `AudioEngine` 增加 `state.isPaused` 保护与可配置的 `halfwaySec`，支持短自定义计划的准确半程提示。
- **Data & Storage**：为 DataStore 增加 `IOException` 兜底恢复；修正 `backup_rules.xml` 与 `data_extraction_rules.xml` 以正确覆盖 Room WAL/SHM 与 `datastore/`；`ShareCardRenderer` 增加分享缓存淘汰（最多保留 5 张）与 MediaStore `IS_PENDING` 写入失败清理；时长与时间格式化统一锁定 `Locale.US` 避免非 ASCII 数字。
- **UI/UX & Accessibility**：为训练进行中补充 `BackHandler` 二次确认防误退；修复引导页 `BackHandler` 及小屏/大字号下的可滚动适配；支持点击计划编辑器标题重命名、空计划禁止保存提示及自定义计划去重加载；拆分子按钮独立加载态；提升设置页开关的整行无障碍语义并修复大字号文字截断。

### Performance
- 将 17 张 1376×768 动作教学 WebP 从 `res/drawable/` 迁至 `res/drawable-nodpi/`，消除高密度屏幕上的非预期位图倍率放大。
- `ExerciseImage` 从 `AndroidView(ImageView)` + `resources.getIdentifier` 重构为纯 Compose `Image` + 编译期 `@DrawableRes` 查找。

### Tooling, Tests & Docs
- 新增 8 个回归单元测试，纯 JVM 测试套件扩充至 **50 个用例**并全部通过。
- 开启 `lint { abortOnError = true; checkReleaseBuilds = true }`，迁平 `mipmap-anydpi-v26` 至 `mipmap-anydpi/`，为 `build.sh` 新增 `lint` 命令。
- 建立 Git 基线管理（`main` + `refactor/modernization`）、安全 `.gitignore`、`keystore.properties.example`、GitHub Actions CI (`.github/workflows/android-ci.yml`) 及项目文档 (`README.md` / `ARCHITECTURE.md` / `CHANGELOG.md`)。

---

## [3.1.0] - 2026-11-07
- 彻底重绘全部 17 套动作双姿态矢量示范卡（统一现代渐变寸头、深碳黑轮廓跑鞋、标准 10kg 杠铃片与运动生物力学校准），背景纯白化并压缩为轻量 WebP。
- 应用版本号升级为 `3.1`（`versionCode = 310`），产出 Release APK（3.2 MB）与 Debug APK（14 MB）。

## [3.0.0] - 2026-10-22
- 基于 `INCITUS_v3.0_Design_Document.md` 完成 785s 引擎、双轨音频、Room 三表、自定义计划 CRUD 与真拖拽排序、深色模式、莫兰迪配色与随机分享卡片。
