# INCITUS — 高强度间歇 + 杠铃片训练 Android 应用

**INCITUS** 是一款离线优先、零广告、零账户的原生 Android HIIT 训练提示应用，专注于 13 分 05 秒（785s）4 Block × 17 个杠铃片与徒手动作的精准计时、双轨语音引导与双姿态教学示范。

* **当前版本**: `v3.1` (`versionCode = 310`)
* **平台支持**: Android `minSdk 26` / `targetSdk 35` / `compileSdk 35`
* **作者**: Jethro Lai

---

## 核心功能

* **防漂移单调时钟引擎 (`WorkoutEngine`)**：基于 `SystemClock.elapsedRealtime()` 累计毫秒，785s（5s 准备 + 17×30s 训练 + 12×15s 间歇 + 3×30s Block 休息）整程精准同步，支持即时响应的暂停、恢复、跳过与取消（未完成训练不写历史）。
* **双轨并行语音引擎 (`AudioEngine`)**：基于 Media3 ExoPlayer 的独立双音轨（Track A 动作名与系统提示 / Track B 动作要点、半程提醒与完成鼓励），动态适配自定义计划半程节点。
* **17 套统一重绘教学卡片**：双姿态矢量插画 WebP（1376×768），存放于 `drawable-nodpi/` 通过编译期 `@DrawableRes` 查找渲染。
* **自定义训练计划 (`PlanRepository`)**：基于 Room 的计划创建、重命名、增删动作与 `reorderable` 真实拖拽排序；保存后实时同步到当前激活训练计划。
* **打卡日历与训练分享卡**：月视图历史打卡与连续天数统计；训练完成后通过 Compose `GraphicsLayer` 离屏抓帧生成随机莫兰迪风格分享卡片（1344 种视觉组合），支持写入相册（MediaStore）或系统分享。
* **Material 3 与无障碍**：5 套低饱和莫兰迪配色方案 + 深色变体 + Android 12+ 动态取色，全链路 TalkBack `contentDescription` 适配。

---

## 技术栈

| 类别 | 技术 / 版本 |
|---|---|
| 语言 | Kotlin `2.0.20` (JVM Target `17`) |
| UI 框架 | Jetpack Compose BOM `2024.09.03` · Material 3 |
| 架构模式 | MVVM + UDF (`StateFlow`) + Repository |
| 持久层 | Room `2.6.1` (KSP `2.0.20-1.0.25`) · DataStore Preferences `1.1.1` |
| 媒体引擎 | AndroidX Media3 ExoPlayer `1.4.1` |
| 交互组件 | `sh.calvin.reorderable` `2.4.0` |
| 构建与质检 | Gradle `8.9` · AGP `8.7.3` · Android Lint (`abortOnError = true`) · JUnit 4 + Coroutines Test `1.8.1` + Room In-Memory + Compose UI Test |

---

## 目录结构

```text
INCITUS_v3.0_DeepSeek/
├── .github/workflows/android-ci.yml  # GitHub Actions CI（单测 + Lint + Debug 构建）
├── INCITUS-Android/                  # Android 原生工程根目录
│   ├── app/src/main/java/com/incitus/
│   │   ├── IncitusApp.kt             # Application 与手工 DI 容器 (AppContainer)
│   │   ├── MainActivity.kt           # 导航宿主、Edge-to-Edge、keepScreenOn 与服务绑定
│   │   ├── AppViewModel.kt           # 全局 UDF 状态协调器
│   │   ├── domain/                   # WorkoutEngine / AudioEngine / WorkoutTiming / ShareCardRenderer
│   │   ├── data/                     # Room (AppDatabase, Daos, Entities) / DataStore / Repositories
│   │   ├── service/                  # WorkoutService 前台保活与通知管理
│   │   └── ui/                       # Compose 页面、主题与可复用组件
│   ├── app/src/main/res/drawable-nodpi/  # 17 张 WebP 双姿态教学卡片
│   ├── app/src/main/assets/audio/        # 49 条本地 OGG 语音提示
│   ├── app/src/test/java/com/incitus/    # 纯 JVM 单元测试（57 个用例）
│   ├── app/src/androidTest/java/com/incitus/ # Room 集成测试（3 用例）与 Compose UI 测试（5 用例）
│   ├── keystore.properties.example   # 签名配置模板（正式keystore需本地配置，已 gitignore）
│   └── build.sh                      # macOS / Linux 构建脚本
├── Picture/                          # 根目录留档的高清动作图册
├── Voice/                            # 原始本地语音归档
├── INCITUS_v3.0_Design_Document.md   # 权威软件设计文档
├── ARCHITECTURE.md                   # 架构说明与技术决策记录 (ADR)
└── CHANGELOG.md                      # 版本演进与现代化改造记录
```

---

## 环境要求与构建运行

### 环境要求
* JDK 17（本地开发目录 `.toolchain/jdk-17.0.20.1+1` 已内置，或使用系统 Temurin JDK 17）
* Android SDK Platform `35` & Build-Tools `35.0.0`（在 `INCITUS-Android/local.properties` 配置 `sdk.dir`）

### 签名配置（仅 Release 包需要）
```bash
cp INCITUS-Android/keystore.properties.example INCITUS-Android/keystore.properties
# 填入本地 keystore 路径与口令（keystore/ 与 keystore.properties 均已被 .gitignore 忽略）
```

### 常用命令
```bash
cd INCITUS-Android

./build.sh test     # 运行 57 个纯 JVM 单元测试
./build.sh lint     # 运行 Android Lint 静态检查（abortOnError = true）
./build.sh debug    # 构建 Debug APK
./build.sh release  # 构建混淆压缩 + 签名的 Release APK
./build.sh all      # 依次执行 test + lint + debug + release

# 仪器化测试（需连接 Android 设备或模拟器：3 项 Room 集成测试 + 5 项 Compose UI 测试）
./gradlew --no-daemon connectedDebugAndroidTest
```

如需安装到已连接的设备或模拟器：
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## GitHub 开发流程

* 主分支 `main` 保持可构建、可测试的稳定状态；
* 新功能、缺陷修复与重构均在独立分支（如 `refactor/*`、`fix/*`、`feature/*`）开发，并遵循 Conventional Commits 规范（`feat:`、`fix:`、`perf:`、`refactor:`、`test:`、`docs:`、`chore:`）；
* 所有推送和面向 `main` 的 Pull Request 均会自动触发 `.github/workflows/android-ci.yml` 执行 `testDebugUnitTest`、`lintDebug`、`assembleDebug` 与无签名 `assembleRelease`（验证 R8 混淆与资源压缩）。
