# INCITUS v3.1.3 · Android

高强度间歇 + 杠铃片训练提示系统。当前 Gradle 工程版本为 **`v3.1.3`（`versionCode = 313`）**，按 [INCITUS_v3.0_Design_Document.md](../INCITUS_v3.0_Design_Document.md) 实现，并完成了 v3.1 全套动作卡片重绘与系统性稳定性、测试、CI/CD 现代化改造，以及 v3.1.1 的对比度合规、锁屏唤醒锁、横屏自适应与数据一致性修复。`minSdk 26 / targetSdk 35 / compileSdk 35`，Jetpack Compose + MVVM + UDF + Repository 架构，离线优先、零广告、零账户。

作者：**Jethro Lai**

---

## 1. 环境准备与快速开始（干净克隆可复现）

### 环境要求
* **JDK 17**（Eclipse Temurin 17，设置 `JAVA_HOME`）
* **Android SDK Platform `35`** & **Build-Tools `35.0.0`**
* 配置 `ANDROID_HOME` 环境变量，或在 `INCITUS-Android/local.properties` 写入：
  ```properties
  sdk.dir=<你的 Android SDK 绝对路径>
  ```

### 构建与检查命令

`build.sh` 默认直接调用 Gradle Wrapper（`./gradlew`）：

```bash
cd INCITUS-Android

./gradlew --no-daemon testDebugUnitTest   # 或 ./build.sh test（116 个纯 JVM 单测）
./gradlew --no-daemon lintDebug           # 或 ./build.sh lint（Android Lint，abortOnError = true）
./gradlew --no-daemon assembleDebug       # 或 ./build.sh debug（Debug APK）
./gradlew --no-daemon assembleRelease     # 或 ./build.sh release（R8 混淆与资源压缩 Release APK）
./build.sh all                            # 依次执行 test + lint + debug + release
```

构建产物位置（已被 `.gitignore` 忽略，不入库）：

| 类型 | 默认输出路径 | 说明 |
|---|---|---|
| Debug APK | `app/build/outputs/apk/debug/app-debug.apk` | `com.incitus.debug`，可调试安装包 |
| Release APK | `app/build/outputs/apk/release/app-release-unsigned.apk`（无 `keystore.properties` 时）或 `app-release.apk`（已配置本地签名时） | 开启 `isMinifyEnabled = true` 与 `isShrinkResources = true` |

Android Studio 可直接打开 `INCITUS-Android/` 目录导入。

---

### v3.1.3 视觉修订与功能增强

- 首页采用暖纸白底、炭黑训练总览卡和主题色主按钮，突出时长、动作数量与首个动作预览。
- 引导、计划、历史与设置统一文字层级、留白、圆角和细边框；深浅主题与五套配色继续保留。
- 训练总览内容可滚动，开始按钮固定可达；时长按实际字体测量适配窄屏和系统大字号。
- 新增主题颜色角色对比度，以及首页、小屏、空计划、计划切换和配色选择的回归测试。
- 接入 17 个动作演示视频（`assets/videos/exercise_<audioPrefix>.mp4`），复用 Media3 ExoPlayer 静音循环播放，首帧前与失败时回退现有 WebP 静态图。
- 历史记录支持删除确认、撤销与备注编辑；计划编辑器支持单动作动作/休息时长覆盖，数据库升级到 v2 并保留 v1 数据。
- 分享卡片导出统一压到不透明黑色底板，修复圆角外露白。

## 2. 反馈调整记录（v3.1）

| # | 反馈 | 实现 |
|---|---|---|
| 1 | 图标：橙底 + 黑色圆 + 黄色闪电；黑圆太大、闪电要贯穿 | 黑圆直径缩到 38，橙色重新成为主色；闪电纵向拉长贯穿。`<monochrome>` 图层同步调整，桌面图标遵循现有设计策略 |
| 2 | 训练界面加跳过 / 取消 | 底部改为 `跳过` · `暂停` · `取消` 三键。`WorkoutEngine.skip()` 把计时锚点前移到下一片段起点（暂停态同样成立）；取消需二次确认 |
| 3 | 未完成的训练一律舍弃 | `stopWorkout()` 不写库；仅自然完成（`FINISHED`）才经 `persistCompletion()` 记入历史 |
| 4 | 配色太饱和，换性冷淡风 | 5 套莫兰迪低饱和配色 + 独立深色变体，界面中性色采用暖纸白 / 暖炭黑 |
| 5 | 完成后生成分享图，可选择存本地 | 训练完成自动弹出分享卡（同一 `styleSeed` 会话重建不重复弹出）；「保存到本地」Android 10+ 走 MediaStore 免权限并带失败 URI 清理 |
| 6 | 分享图太单调，要有随机性；补开始时间 | 每张卡片由 `styleSeed` 确定性派生配色 / 底纹 / 徽标 / 点缀色 / 水印（1344 种组合），日期行包含 `HH:mm 开始`。详见 §2.1 |
| — | 关于页写作者 | 设置 → 关于 → 作者：**Jethro Lai** |

### 2.1 分享卡片的随机性

每次训练完成时生成一个 `styleSeed`，由它确定性地派生卡片外观——**同一次分享旋转重建结果稳定，不同次训练则各不相同**。

| 维度 | 取值 |
|---|---|
| 渐变底色 | 7 组（陶土 / 雾霾蓝 / 鼠尾草 / 灰紫 / 燕麦 / 陶棕 / 橄榄），每组两段 |
| 底纹 | 4 种：点阵 / 同心圆 / 斜纹 / 双层扇形 |
| 徽标 | 4 种：闪电 / 杠铃片 / 火焰 / 星芒 |
| 点缀色 | 6 种低饱和亮色，用于大号时长、徽标、统计块、水印 |
| 励志语 | 5 条随机 |
| 水印 | 与徽标同形，10% 透明度压在右侧留白处 |

组合数：`7 × 4 × 4 × 6 × 2 = 1344`。

---

## 3. 功能实现对照（设计文档第 4 章）

| ID | 功能 | 状态 | 实现位置 |
|---|---|---|---|
| F01 | 训练主引擎 | ✅ | `ui/WorkoutScreen.kt` |
| F02 | 防漂移计时内核 | ✅ 785s 调度表 + 单调时钟 + 状态锁 | `domain/WorkoutEngine.kt` |
| F03 | 双轨音频引擎 | ✅ Track A/B 独立 ExoPlayer + 容错 | `domain/AudioEngine.kt` |
| F04 | 动作配图 | ✅ 17 张 WebP（`drawable-nodpi/`）+ `@DrawableRes` 编译期映射 | `ui/components/Components.kt` |
| F05 | MD3 主题 | ✅ 5 套低饱和配色 + Dynamic Color | `ui/theme/*` |
| F06 | ForegroundService | ✅ `START_NOT_STICKY` + 常驻通知 + 结束防护 | `service/WorkoutService.kt` |
| F07 | Room 三表 | ✅ 历史 / 计划 / 动作定义（`exportSchema = true`） | `data/db/*` · `app/schemas/` |
| F08 | 历史 + 打卡日历 | ✅ 月视图 + 连续天数 | `ui/HistoryScreen.kt` |
| F09 | 计划编辑器 | ✅ 防双击保存 + 配置变更状态保留 | `ui/PlanEditorScreen.kt` |
| F10 | 分享卡片 | ✅ `GraphicsLayer` 抓帧 → PNG → 分享 / 存相册 | `ui/ShareCardScreen.kt` · `domain/ShareCardRenderer.kt` |
| F11 | 首次安全引导 | ✅ 5 页 `HorizontalPager` + 小屏滚动适配 | `ui/OnboardingScreen.kt` |
| F12 | 震动强度 | ✅ 三档 SegmentedButton | `ui/SettingsScreen.kt` |
| F14 | 自定义计划 CRUD | ✅ 新建 / 重命名 / 增删 / 切换 / 热同步 | `ui/PlanListScreen.kt` · `data/repo/PlanRepository.kt` |
| F15 | 历史详情页 | ✅ | `ui/HistoryDetailScreen.kt` |
| F16 | 深色模式 | ✅ 三态 + 每套配色独立深色变体 | `ui/theme/Theme.kt` |
| F17 | TalkBack | ✅ 关键元素 `contentDescription` | 各 Screen |
| F18 | 自动化测试 | ✅ JVM 116 + Room/迁移 8 + Compose UI 18 + 分享导出 7 + 视频资源 1 | `app/src/test/**` · `app/src/androidTest/**` |
| F19 | 真拖拽排序 | ✅ `sh.calvin.reorderable:2.4.0` | `ui/PlanEditorScreen.kt` |

---

## 4. 785 秒时间轴

```text
5s 准备
17 × 30s 训练                = 510s
12 × 15s 动作间休息          = 180s
 3 × 30s Block 间休息        =  90s
------------------------------------
合计                          = 785s (13:05)
```

Block 划分：`1–4 / 5–8 / 9–12 / 13–17`。**Block 4 内最后两个动作（16→17）之间不插休息**（终曲高潮），因此 15s 间歇为 12 次而非 15 次。

---

## 5. 资源契约

| 资源 | 位置 | 命名 |
|---|---|---|
| 配图 17 张 | `app/src/main/res/drawable-nodpi/` | `name_<prefix>.webp` |
| 动作名语音 17 条 | `app/src/main/assets/audio/` | `name_<prefix>.ogg` |
| 动作要点语音 17 条 | 同上 | `tip_<prefix>.ogg` |
| 系统提示 15 条 | 同上 | `rest_1..3` / `countdown_1..3` / `workout_start\|halfway\|end\|resume` / `cheer_1..5` |

---

## 6. 架构与关键决策

详见仓库根目录 [ARCHITECTURE.md](../ARCHITECTURE.md)。核心工程契约包括：
1. **单调时钟 + 状态锁**：`WorkoutEngine` 注入 `MonotonicClock`，状态读取与跃迁受 `synchronized(lock)` 保护，且发射流与等待唤醒信号置于锁外。
2. **进行中计划隔离**：`AppViewModel.startWorkout()` 通过 `_sessionPlan` 锁定本轮训练序列，并同步初始化 `engine.startSession()` 与状态快照防连点双开；`onCleared()` 兜底清理 `WorkoutService`。
3. **Room Schema 导出**：启用 `exportSchema = true`，`1.json` 纳入版本管理并通过 `MigrationTestHelper` 验证创表与读取完整性。

---

## 7. 自动化测试

```bash
cd INCITUS-Android

# 纯 JVM 单元测试（116 用例）
./gradlew --no-daemon testDebugUnitTest

# 仪器化测试：连接模拟器/设备（34 用例 = 8 Room/迁移 + 18 Compose UI + 7 分享导出 + 1 视频资源）
./gradlew --no-daemon connectedDebugAndroidTest

# 仪器化测试：Gradle Managed Devices（ciApi34: Pixel 6 API 34 aosp-atd）
./gradlew --no-daemon ciApi34DebugAndroidTest
```

* `WorkoutEngineTest`（37）：785s 调度表、各阶段 `lookup()`、Block 边界、换边闪烁、暂停/恢复补偿、跳过与 `wakeSignal`、1~2 动作极短计划、高频连击与预初始化 `startSession` 保护。
* `ExerciseTimingTest`（9）：单动作时长覆盖编解码、脏数据夹取、自定义动作/休息时长与 785s 默认计划兼容。
* `AudioEngineTest`（18）：双轨事件表、去重、静音与暂停静默、动态半程阈值、音轨异常容错、直接跳过至完成保护。
* `PlanRepositoryTest`（14）：JSON 编解码、CRUD 往返、总时长重算、脏 ID 过滤、时长覆盖持久化与过滤。
* `WorkoutFormattingAndStreakTest`（6）：跨 Locale ASCII 格式化、`computeStreak`、`ShareCardStyle` 确定性、`resolveActivePlan` 热切换、跨零点日期边界。
* `AppDatabaseIntegrationTest`（8，`androidTest`）：Room In-Memory CRUD/Flow、历史倒序查询、17 动作种子入库、导出的 `1.json` Schema 建库验证、**v1→v2 迁移保行与 `2.json` 校验**、历史删除/恢复/备注与计划时长覆盖往返。
* `IncitusUiTest`（18，`androidTest`）：引导页翻页/跳过与小屏适配、训练空闲/进行/放弃弹窗/完成分享交互、计划编辑器双击保存保护与状态恢复、设置音频开关；首页两倍字号与空计划、计划选择、窄屏配色选择；历史删除确认/撤销、备注编辑、自定义时长保存。
* `ShareCardStorageTest` / `ShareCardExportTest`（7，`androidTest`）：缓存/相册写入、失败清理、并发唯一性、真实抓帧圆角透明→导出不透明黑像素断言。
* `ExerciseVideoAssetsTest`（1，`androidTest`）：17 个 MP4 随 APK 打包且文件名与动作前缀一一对应。

---

## 8. 模拟器验证范围与局限性

v3.1.3 本地自动化仪器化测试与 Release 手工冒烟已在 **Android 模拟器（`Medium_Phone_API_37.0(AVD) - 17`，1080×2400）** 验证；仓库另配置 GitHub Actions `aosp_atd`（API 34），本次未触发远程 CI。
* 首次引导、延迟通知权限、计时/暂停/跳过/取消、前台服务通知撤下、R8 Release 编译均在模拟器环境表现正常。
* 17 个动作演示视频已在模拟器逐动作运行（无 ExoPlayer/MediaCodec 错误），并验证缺失资源时回退现有 WebP 静态图且训练不中断；视频体积实测使 Release APK 增加约 2.61 MiB。
* **真机实测尚未完成**（见 Issue #1）：物理扬声器/蓝牙音频焦点、真实震动马达手感、国产 OEM 后台策略及系统 Sharesheet/相册落盘仍需在真实 Android 手机上回归验收；检查清单见 [docs/PHYSICAL_DEVICE_QA.md](../docs/PHYSICAL_DEVICE_QA.md)。

---

## 9. 发布与签名安全策略

当前仅将配置模板 `keystore.properties.example` 纳入 Git；**`.jks` / `.keystore` / `keystore.properties` 严禁入库**。正式发布规范如下：

1. **本地签名构建**：复制模板为 `INCITUS-Android/keystore.properties`，指向本地受保护的正式 keystore（`keystore/` 已被 `.gitignore` 忽略），仅用于本地签名打包验证。
2. **CI 日常检查**：PR 与日常分支推送仅执行**未签名** `assembleRelease` 验证 R8 混淆与资源压缩，不依赖任何私钥或 Secrets。
3. **GitHub Releases 自动发布流水线（Issue #2，已落地）**：`.github/workflows/release.yml` 在推送 `v*` Tag 时从 GitHub Encrypted Secrets（`SIGNING_KEYSTORE_BASE64`、`SIGNING_KEY_ALIAS`、`SIGNING_STORE_PASSWORD`、`SIGNING_KEY_PASSWORD`）解码 keystore，运行单测、构建签名 `assembleRelease` / `bundleRelease`，用 `apksigner verify` 校验签名并创建附带 APK/AAB 的 draft GitHub Release；`workflow_dispatch` 可仅构建并上传校验产物，不创建 Release。密钥材料仍仅保存在本地与加密 Secrets 中，Git 历史零密钥提交。


## 工程审查与性能基准（2026-12-15）

本轮修复及测试、JFR 与原始性能数据、架构取舍和验证边界见 [工程审查报告](../docs/ENGINEERING_REVIEW_2026-12-15.md)。显式运行 `./gradlew benchmarkWorkout` 可生成宿主 JVM 对照数据和 JFR；结果不代表设备端整体性能。
