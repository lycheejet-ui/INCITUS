# INCITUS — 高强度间歇 + 杠铃片训练 Android 应用

**INCITUS** 是一款离线优先、零广告、零账户的原生 Android HIIT 训练提示应用，专注于 **13 分 05 秒（785 秒）**、**4 个 Block × 17 个杠铃片与徒手动作** 的精准计时、双轨语音引导与双姿态教学示范。

* **当前版本**：`v3.1.3`（`versionCode = 313`，以 [app/build.gradle.kts](INCITUS-Android/app/build.gradle.kts) 为准）
* **平台支持**：Android `minSdk 26` / `targetSdk 35` / `compileSdk 35`
* **作者**：Jethro Lai

<p align="center">
  <img src="Picture/name_jumping_jacks.webp" alt="Jumping Jacks 双姿态示范图" width="46%" />
  <img src="Picture/name_plate_thruster.webp" alt="Plate Thruster 双姿态示范图" width="46%" />
</p>

---

## 核心功能（v3.1 已实现）

* **防漂移单调时钟引擎（`WorkoutEngine`）**：基于 `SystemClock.elapsedRealtime()` 累计毫秒，785s（5s 准备 + 17×30s 训练 + 12×15s 间歇 + 3×30s Block 休息）整程精准同步，支持即时响应的暂停、恢复、跳过与取消（中途放弃不写历史）。
* **双轨并行语音引擎（`AudioEngine`）**：基于 Media3 ExoPlayer 的独立双音轨（Track A 动作名与系统提示 / Track B 动作要点、半程提醒与完成鼓励），动态适配自定义计划半程节点。
* **锁屏可用的训练会话**：`WorkoutService` 以 `dataSync` 前台服务运行并持有 `PARTIAL_WAKE_LOCK`，锁屏进入 Doze 后逐秒语音与换边震动不会被系统挂起。
* **横屏与大字号自适应**：训练主屏按可用空间在双栏 / 单栏之间切换，倒计时字号按物理尺寸封顶，底部控制区始终可达。
* **17 套统一重绘教学卡片**：1376×768 双姿态矢量插画 WebP，存放于 `drawable-nodpi/` 通过编译期 `@DrawableRes` 查找渲染。
* **自定义训练计划（`PlanRepository`）**：基于 Room 的计划创建、重命名、增删动作与 `reorderable` 真实拖拽排序；保存后实时同步到默认激活计划，同时进行中训练使用 `sessionPlan` 与后续编辑隔离。
* **打卡日历与训练分享卡**：月视图历史打卡与连续天数统计；训练完成后通过 Compose `GraphicsLayer` 离屏抓帧生成莫兰迪风格分享卡片（1344 种组合），支持写入相册（MediaStore）或系统分享。
* **Material 3 与无障碍**：5 套低饱和莫兰迪配色方案 + 深色变体 + Android 12+ 动态取色，全链路 TalkBack `contentDescription` 适配。

---

## 技术栈

| 类别 | 技术 / 版本 |
|---|---|
| 语言与运行环境 | Kotlin `2.0.20` · JDK `17` |
| UI 框架 | Jetpack Compose BOM `2024.09.03` · Material 3 |
| 架构模式 | MVVM + UDF (`StateFlow`) + Repository |
| 持久层 | Room `2.6.1`（KSP `2.0.20-1.0.25`，启用 `exportSchema = true`）· DataStore Preferences `1.1.1` |
| 媒体引擎 | AndroidX Media3 ExoPlayer `1.4.1` |
| 交互组件 | `sh.calvin.reorderable` `2.4.0` |
| 构建与质检 | Gradle `8.9` Wrapper · AGP `8.7.3` · Android Lint (`abortOnError = true`) · JUnit 4 + Coroutines Test + Room Schema/In-Memory + Compose UI Test |

---

## 架构与文档导航

```text
Compose UI (Screens) ──collectAsStateWithLifecycle──► AppViewModel (UDF Coordinator)
                                                         ├── Domain (WorkoutEngine / AudioEngine / WorkoutTiming / ShareCardRenderer)
                                                         ├── Data   (Room AppDatabase + Daos / PlanRepository / WorkoutRepository / DataStore)
                                                         └── Service (WorkoutService foreground notification lifecycle)
```

* [Android 工程详细说明](INCITUS-Android/README.md) — 时间轴、17 动作资源契约、测试细节、签发与发布策略
* [架构与 ADR 决策记录](ARCHITECTURE.md) — 分层架构图、关键数据流与工程权衡
* [工程审查与性能证据](docs/ENGINEERING_REVIEW_2026-12-15.md) — 缺陷、回归验证、原始基准与已知风险
* [版本变更记录](CHANGELOG.md) — `v3.0.0` → `v3.1.0` → `v3.1.0-modernization` → `v3.1.3` 演进明细
* [权威软件设计文档](INCITUS_v3.0_Design_Document.md) — 产品设计规范、时间轴、音频脚本与持久化设计

---

## 从干净克隆构建与测试（无需内置私有工具链）

仓库通过 `.gitignore` 排除了本地签名密钥、APK 产物及个人工具链目录；任何开发者克隆代码后按以下步骤即可直接构建：

### 1. 环境准备

1. 安装 **JDK 17**（推荐 Eclipse Temurin 17）并确保 `JAVA_HOME` 指向 JDK 17。
2. 安装 **Android SDK Platform `35`** 与 **Android SDK Build-Tools `35.0.0`**。
3. 配置 Android SDK 路径（二选一）：
   * 设置环境变量 `ANDROID_HOME`（推荐用于 CI/命令行），或
   * 在 `INCITUS-Android/local.properties` 中写入一行：
     ```properties
     sdk.dir=<你的 Android SDK 绝对路径>
     ```

### 2. 使用 Gradle Wrapper 或 `build.sh`

```bash
cd INCITUS-Android

# 1) 运行纯 JVM 单元测试（116 个用例）
./gradlew --no-daemon testDebugUnitTest

# 2) 运行 Android Lint 静态检查（0 error 门禁）
./gradlew --no-daemon lintDebug

# 3) 构建 Debug APK
./gradlew --no-daemon assembleDebug

# 4) 构建未签名 Release APK（验证 R8 混淆与资源压缩）
./gradlew --no-daemon assembleRelease

# 或直接通过构建脚本执行以上全流程（默认调用 ./gradlew）
./build.sh all
```

### 3. 运行仪器化测试（Room 集成/Schema 校验 + Compose UI）

```bash
cd INCITUS-Android

# 方式 A：在已连接的模拟器或设备上运行（8 个 Room/迁移 + 18 个 Compose UI + 7 个分享导出 + 1 个视频资源测试）
./gradlew --no-daemon connectedDebugAndroidTest

# 方式 B：本地使用 Gradle Managed Devices (ciApi34: Pixel 6 API 34 aosp-atd)
./gradlew --no-daemon ciApi34DebugAndroidTest
```

### 4. 发布与签名策略摘要

* 仓库内仅提交模板 [INCITUS-Android/keystore.properties.example](INCITUS-Android/keystore.properties.example)，**严禁提交任何 `.jks` / `.keystore` / `keystore.properties`**。
* CI 对 PR 默认构建**未签名 Release APK** 验证 R8 与资源压缩；推送 `v*` Tag 时由 `.github/workflows/release.yml` 通过受保护的 GitHub Actions Secrets 解码签名 keystore，自动构建签名 Release APK/AAB、校验签名并创建 draft GitHub Release（详见 [INCITUS-Android/README.md §9](INCITUS-Android/README.md#9-发布与签名安全策略)）。

---

## 版本状态与演进路线图

| 阶段 | 状态 | 内容摘要 |
|---|---|---|
| **v3.1.3（当前版本）** | 本地修订构建 | 暖纸白与炭黑视觉体系、训练总览重构、统一页面层级、主题文字对比度、17 个动作演示视频接入、分享卡片黑色圆角底板、历史记录删除/备注与单动作自定义时长（Room v2 迁移）、Tag 自动签名发布流水线；116 JVM + 34 仪器化测试 |
| **v3.1.2** | 已发布 | 渐变相位对比度全链路 WCAG AA、死代码清理与重组期重复计算优化；叠加锁屏唤醒锁、横屏/大字号自适应、跳过完成度语义、设置流 IO 恢复、计划事务化更新、monochrome 图标；80 JVM + 15 仪器化测试 |
| **v3.1** | 已发布 | 全套 17 张动作重绘 WebP、并发/生命周期/数据一致性修复、Room Schema 导出、Node 24 双 Job CI |
| **v3.2（进行中）** | 自动化已落地 | CI 托管仪器化测试（Issue #3）、Room Schema v1→v2 迁移基础设施（Issue #4）、正式签名 Secrets 与 Tag 自动发布（Issue #2）已完成；真机全功能回归验收（Issue #1）待物理设备执行，检查清单见 [docs/PHYSICAL_DEVICE_QA.md](docs/PHYSICAL_DEVICE_QA.md) |
| **v4.0（远期规划）** | 需求已提前交付 | 历史记录单条删除 / 备注管理及动作自定义训练/休息时长（Issue #5）已在 v3.1.3 实现 |

---

## GitHub 开发流程

* `main` 分支始终保持可编译、可测试、通过门禁的稳定基线；
* 所有修复与改造在独立分支（`refactor/*`、`fix/*`、`feature/*`）推进并提交 Pull Request，通过 `.github/workflows/android-ci.yml` 的 `build-and-verify` 与 `instrumented-tests` 检查后由人工 Review 合并。

---

## 许可证

本项目基于 [MIT License](LICENSE) 发布，Copyright (c) 2026 Jethro Lai。

第三方依赖（Jetpack Compose、Material 3、Room、DataStore、Media3 ExoPlayer、`sh.calvin.reorderable` 等）分别遵循其各自的许可证，详见各依赖的发布说明。
