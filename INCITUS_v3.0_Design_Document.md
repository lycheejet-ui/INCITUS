# INCITUS v3.0 Android 软件设计文档

> 高强度间歇 + 杠铃片训练提示系统 · Android 原生应用
> 版本 **v3.0** · 2026 年 10 月 · 本文档为**本项目的权威规范**,优先级高于 v2.3 及之前所有版本

| 项目 | 值 |
|---|---|
| 版本 | v3.0 — 2026 年 10 月 |
| 平台 | Android minSdk 26 / targetSdk 35 |
| 开发环境 | macOS 或 Windows + Android Studio Ladybug |
| 架构 | Jetpack Compose + MVVM + UDF + Repository |
| 用途 | 个人自用 · 非商业发布 |
| 文档优先级 | **v3.0 为最新;本文档与 v2.3 冲突时以 v3.0 为准** |

---

## 第 0 章 版本演进历史

| 版本 | 里程碑 | 主要变更 |
|---|---|---|
| v1.0-1.1 | 奠基版 | 17 动作硬编码 · 单调时钟 · 基础 TTS |
| v1.2 | 稳定版 | 防漂移 WorkoutEngine · 双轨音频 · 矢量插画 |
| v1.3 | 增强版 | M3 主题 · DataStore · 完整设置页 |
| v1.4 | 优化版 | 5 套配色 · Dynamic Color · 真人体配图规范 |
| v2.0 | 架构版 | ForegroundService · Room 三表 · 微信分享 · 计划编辑器 |
| v2.1 | 设计版 | MD3 全面落地 · 语音台本 52 条 · 配图 Prompt 规范 |
| v2.2 | 修正版 | 17 动作权威修正 · 杠铃片抬起上举 · CJK 字体修复 |
| v2.3 | 骨架版 | 去除换边提示 V35-V37 · 台本 49 条 · 换边改 UI 视觉 |
| **v3.0** | **完整版** | **F10/F11 升级为 P1 全部实现 · 自定义训练计划 CRUD · 深色模式 · reorderable 真拖拽 · TalkBack 可访问性 · 单元测试覆盖 ≥ 70% · 资源命名契约正式确认为 `name_<prefix>.webp`** |

---

## 第 1 章 产品概述与定位

### 1.1 产品愿景

INCITUS 是一款专为 HIIT 训练设计的 Android 原生应用,聚焦高强度间歇训练与杠铃片甩片训练的动作提示引导。以 "零干扰、全沉浸" 为核心,提供精准语音播报、配图展示与节奏管理,让使用者专注于训练本身。

### 1.2 产品定位

| 项目 | 说明 |
|---|---|
| 目标用户 | 个人健身爱好者,有一定训练基础 |
| 发布方式 | 侧载 APK,非 Play 商店发布 |
| 商业属性 | 零广告 · 零内购 · 零账户体系 |

### 1.3 五大设计哲学(v3.0 继承,全部不变)

1. **零学习成本**:打开即练,无需注册登录
2. **防漂移精准**:单调时钟内核,785s 误差 < 1 秒
3. **全沉浸体验**:训练时全屏,无弹窗无广告
4. **包体透明**:优化本地资源与启动性能,记录并报告实际 APK 体积;不设固定大小上限,不牺牲离线素材质量
5. **离线优先**:全部语音图片本地化,无网络依赖

### 1.4 v3.0 新增产品目标

1. **完整功能化**:v2.3 标为 P2/P3 的 F10(分享卡片)、F11(首次引导)升级为 P1 必做
2. **可测试性**:核心模块(`WorkoutEngine` / `AudioEngine` / `WorkoutRepository`)单元测试覆盖率 ≥ 70%
3. **可访问性**:全链路 TalkBack 读屏支持,倒计时数字 `contentDescription` 规范
4. **深色模式**:适配 Material3 Dark + 为 5 套 Palette 各自定义深色变体
5. **用户编辑**:支持 CRUD 多套命名训练计划,持久化到 Room

---

## 第 2 章 系统开发环境

### 2.1 开发工具链

| 项目 | 要求 |
|---|---|
| 操作系统 | macOS(Apple Silicon / Intel)或 Windows 11 |
| IDE | Android Studio Ladybug(2024.2+)或 Hedgehog+ |
| JDK | 17(推荐 JBR 17,随 AS 分发) |
| Gradle | 8.9 |
| AGP | 8.5.2 |
| Kotlin | 2.0.20 |
| KSP | 2.0.20-1.0.25 |
| Android SDK | platform-tools / platforms;android-35 / build-tools;35.0.0 |

### 2.2 核心依赖库

| 库名称 | 版本 | 用途 |
|---|---|---|
| Jetpack Compose BOM | 2024.09.03 | UI 框架全家桶 |
| Material3 | 1.3.0 | MD3 主题与组件 |
| Lifecycle ViewModel | 2.8.6 | MVVM 架构 |
| Lifecycle Runtime Compose | 2.8.6 | `collectAsStateWithLifecycle` |
| Room | 2.6.1 | 本地数据库 |
| DataStore Preferences | 1.1.1 | 设置持久化 |
| Kotlin Coroutines | 1.8.1 | 异步计时与 IO |
| Media3 ExoPlayer | 1.4.1 | 音频播放引擎 |
| WorkManager | 2.9.1 | 后台任务(可选) |
| **sh.calvin:reorderable** | **2.4.0** | **v3.0 新增:真拖拽排序** |

### 2.3 快速启动命令

```bash
./gradlew assembleDebug      # 编译 Debug APK
./gradlew assembleRelease    # 编译 Release APK
./gradlew installDebug       # 编译并安装到已连接设备
./gradlew test               # 跑单元测试(v3.0 必过)
./gradlew connectedCheck     # 跑仪器测试
```

---

## 第 3 章 软件架构

### 3.1 五层分层架构(v3.0 调整)

| 层 | 组件 | 职责 |
|---|---|---|
| UI (Compose) | `WorkoutScreen` / `HistoryScreen` / `PlanEditorScreen` / `SettingsScreen` / `OnboardingScreen` / `ShareCardScreen` | 全屏布局,响应 `WorkoutState` 渲染,无业务逻辑 |
| ViewModel | `AppViewModel` / `PlanEditorViewModel` / `HistoryViewModel` | UDF 状态流;生命周期感知;协调 Domain 层 |
| **Repository (v3.0 新增)** | `WorkoutRepository` / `PlanRepository` / `SettingsRepository` | 封装数据源;ViewModel 只依赖 Repository 接口;便于单测 Mock |
| Domain | `WorkoutEngine` / `AudioEngine` / `ShareCardRenderer` | 纯 Kotlin;单调时钟计时;双轨音频;离屏渲染分享卡片 |
| Data | Room `AppDatabase` + DAO · DataStore · assets · drawable | 持久化与资源 |

### 3.2 ForegroundService 后台保活

`WorkoutService` 继承 `Service`,绑定模式运行。训练中发出常驻通知(动作名+倒计时+暂停按钮),防止系统杀进程。

- 通知权限:`FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_DATA_SYNC` + `POST_NOTIFICATIONS`
- 绑定:`Activity.bindService()` / `unbindService()`
- 每秒更新通知内容
- Android 14+ 声明 `foregroundServiceType="dataSync"`

### 3.3 导航设计

轻量级单栈导航,**5 个主屏幕**通过 `BottomNavigationBar` + 条件覆盖切换:

```
训练主屏 / 历史打卡 / 计划编辑 / 设置
   ↓ 首次启动一次
  首次引导(OnboardingScreen,覆盖式)
   ↓ 训练完成触发
  分享卡片预览(ShareCardScreen,覆盖式)
```

训练中隐藏底部导航栏(文档 §6.1 TopAppBar 规则)。

### 3.4 UDF 单向数据流

```
用户事件 ──→ ViewModel.intent()
                │
                ↓
          Domain 操作 (engine.pause / audio.playOnTick)
                │
                ↓
         Repository (写 Room / DataStore)
                │
                ↓
         StateFlow<WorkoutState> emit
                │
                ↓
    UI collectAsStateWithLifecycle → 重组
```

---

## 第 4 章 功能树

| ID | 功能名 | 说明 | 版本 | 优先级 | v3.0 状态 |
|---|---|---|---|---|---|
| F01 | 训练主引擎 | 全屏计时 + 配图 + 语音提示 | v1.0 | P0 | 已完成(v2.3 骨架) |
| F02 | 防漂移计时内核 | 单调时钟 785s 契约 | v1.2 | P0 | 已完成 |
| F03 | 双轨音频引擎 | Opus + TTS 双轨 | v1.2 | P0 | 已完成 |
| F04 | 动作配图展示 | WebP 真人体比例插画 | v1.4 | P1 | 已完成 |
| F05 | MD3 主题系统 | 5 套配色 + Dynamic Color | v2.1 | P1 | 已完成 |
| F06 | ForegroundService | 后台保活 + 常驻通知 | v2.0 | P0 | 已完成 |
| F07 | Room 数据库 | 历史/计划/动作三表 | v2.0 | P1 | 已完成(待填保存逻辑) |
| F08 | 训练历史+打卡日历 | 月视图 + Streak | v2.0 | P1 | 已完成 |
| F09 | 训练计划编辑器 | 拖拽排序 + 右滑删除 | v2.0 | P1 | 简化版(↑↓按钮) |
| F10 | **微信分享卡片** | Compose 离屏渲染 PNG | v2.0 → **v3.0 升 P1** | **P1** | **待开发** |
| F11 | **首次安全引导** | 5 页卡片引导 | v2.1 → **v3.0 升 P1** | **P1** | **待开发** |
| F12 | 震动强度设置 | 三档 SegmentedButton | v2.1 | P3 | 已完成 |
| F13 | 无声循环动画 | 结构已预留待素材 | v2.x | P4 | 待定 |
| **F14** | **自定义训练计划 CRUD** | 多套命名计划 · 新建/编辑/删除 | **v3.0** | **P1** | **待开发** |
| **F15** | **训练历史详情页** | 点击某天查看该次完成度/时长 | **v3.0** | **P2** | **待开发** |
| **F16** | **深色模式** | 5 套 Palette Dark Variant + 系统跟随 | **v3.0** | **P2** | **待开发** |
| **F17** | **TalkBack 可访问性** | 全链路读屏 · 倒计时数字 contentDescription | **v3.0** | **P2** | **待开发** |
| **F18** | **单元测试覆盖** | 核心模块 ≥ 70% | **v3.0** | **P1** | **待开发** |
| **F19** | **真拖拽排序** | 集成 `sh.calvin:reorderable` 库 | **v3.0** | **P1** | **待开发** |

---

## 第 5 章 训练动作规范表

### 5.1 时长构成

**总时长 785s = 运动 510s + 休息 275s**

- 17 动作 × 30s = 510s
- 起始缓冲 5s
- 动作间休息 15s × 12 = 180s
- Block 间休息 30s × 3 = 90s
- Block 4 中第 16 与第 17 动作间**不插休息**(终曲高潮,文档 §5 备注)
- 换边动作(#2 / #3 / #15 / #16):15s 时 UI 卡片闪烁 + 震动,**无语音提示**(v2.3 起)

> **v3.0 时长契约校准**:v2.3 文档中 "动作间休息 15s × 11 = 165s" 为笔误;经调度表核算实为 12 次 × 15s = 180s,总和凑足 785s。本版正式修正。

### 5.2 17 动作完整规范

| # | Block | 中文名 | 英文名 | 类别 | 难度 | 器械 | 换边机制 |
|---|---|---|---|---|---|---|---|
| 1 | Block 1 | 开合跳 | Jumping Jacks | 徒手 | 1 | 徒手(0kg) | 单阶段(30s) |
| 2 | Block 1 | 杠铃片光环绕头 | Plate Halo | 杠铃片 | 2 | 10 kg | 双向各 15s(中途换向) |
| 3 | Block 1 | 杠铃片对角斜劈 | Plate Diagonal Chop | 杠铃片 | 3 | 10 kg | 左右各 15s(中途换边) |
| 4 | Block 1 | 深蹲前推 | Squat to Chest Press | 杠铃片 | 4 | 10 kg | 单阶段(30s) |
| 5 | Block 2 | 高抬腿跑 | High Knees | 徒手 | 2 | 徒手(0kg) | 单阶段(30s) |
| 6 | Block 2 | 杠铃片前平举 | Front Plate Raise | 杠铃片 | 2 | 10 kg | 单阶段(30s) |
| 7 | Block 2 | 贴胸抱片深蹲 | Goblet Squat (Chest Hold) | 杠铃片 | 3 | 10 kg | 单阶段(30s) |
| 8 | Block 2 | 深蹲推举 | Plate Thruster | 杠铃片 | 5 | 10 kg | 单阶段(30s) |
| 9 | Block 3 | 滑冰跳触地 | Skater Hops | 徒手 | 3 | 徒手(0kg) | 单阶段(30s) |
| 10 | Block 3 | 站姿杠铃片推胸 | Standing Plate Press | 杠铃片 | 2 | 10 kg | 单阶段(30s) |
| 11 | Block 3 | 杠铃片过肩交替 | Plate Shoulder Carry | 杠铃片 | 3 | 10 kg | 逐次左右交替(无需停顿) |
| 12 | Block 3 | 杠铃片抬起上举 | Plate Pickup | 杠铃片 | 4 | 10 kg | 单阶段(30s) |
| 13 | Block 4 | X 形开花跳 | Star Jumps (X-Jumps) | 徒手 | 4 | 徒手(0kg) | 单阶段(30s) |
| 14 | Block 4 | 杠铃片颈后臂屈伸 | Overhead Plate Triceps Ext. | 杠铃片 | 2 | 10 kg | 单阶段(30s) |
| 15 | Block 4 | 单腿硬拉前触 | Single Leg Romanian Deadlift Reach | 杠铃片 | 3 | 10 kg | 左右各 15s(中途换边) |
| 16 | Block 4 | 后撤弓步转体 | Reverse Lunge with Torso Twist | 杠铃片 | 4 | 10 kg | 左右各 15s(中途换边) |
| 17 | Block 4 | 杠铃片深蹲开合推 | Plate Squat Jack Press | 杠铃片 | 5 | 10 kg | 终曲高潮(30s 练完止) |

---

## 第 6 章 UI 规范与配色系统

### 6.1 MD3 组件规范

- `TopAppBar`:训练主屏隐藏,设置页显示
- `BottomNavigationBar`:4 个 Tab(训练 / 历史 / 计划 / 设置)
- `FloatingActionButton`:训练屏开始 / 暂停
- `Card (ElevatedCard)`:动作信息展示,圆角 12 dp
- `SegmentedButton`:震动强度三档
- `LinearProgressIndicator`:训练总进度条

### 6.2 五套主题配色

| 主题名 | 训练色 Work | 休息色 Rest | 深色 Work (v3.0) | 深色 Rest (v3.0) | 场景 |
|---|---|---|---|---|---|
| 活力橙(默认) | `#FF5A1F` | `#1E88E5` | `#FF7A3F` | `#4FC3F7` | 运动感强,视觉冲击力最大 |
| 海洋蓝 | `#1E88E5` | `#00897B` | `#64B5F6` | `#4DB6AC` | 沉稳,长时间训练不刺眼 |
| 森林绿 | `#2E7D32` | `#5C6BC0` | `#66BB6A` | `#7986CB` | 自然清新 |
| 罗兰紫 | `#7E57C2` | `#00838F` | `#B39DDB` | `#4DD0E1` | 高级感 |
| 炽热红 | `#D32F2F` | `#0288D1` | `#EF5350` | `#4FC3F7` | 极限冲刺感 |

Android 12+ 支持 Dynamic Color。训练相位色走独立 `IncitusPalette`,**不受 Dynamic Color 影响**。

### 6.3 字号推导

| 元素 | 字号 |
|---|---|
| 动作名称 | `displayLarge` (57 sp) |
| 倒计时数字 | 110 sp (超越 displayLarge,追求视觉震撼) |
| Block 标签 | `labelLarge` (14 sp) |
| 进度文本 | `labelSmall` (12 sp) |

---

## 第 7 章 语音台本规范(49 条)

v3.0 继承 v2.3 的 49 条台本,无变更。

### 7.1 台本结构

| 组 | 范围 | 用途 | 文件命名 |
|---|---|---|---|
| A 组 | V01-V17 | 17 条动作名称 | `name_<prefix>.ogg` |
| B 组 | V18-V34 | 17 条动作要点提示 | `tip_<prefix>.ogg` |
| C 组 | V35-V49 | 15 条系统提示 | `rest_1..3.ogg` / `countdown_1..3.ogg` / `workout_start/halfway/end/resume.ogg` / `cheer_1..5.ogg` |

### 7.2 C 组 15 条完整台本

| 编号 | 类别 | 中文台本 |
|---|---|---|
| V35 | 休息 | 好!休息十五秒,调整呼吸 |
| V36 | 休息 | 做得不错!稍微休息一下 |
| V37 | 休息 | 休息,准备迎接下一个动作 |
| V38 | 倒计时 | 三 |
| V39 | 倒计时 | 二 |
| V40 | 倒计时 | 一 |
| V41 | 流程 | 训练开始,加油! |
| V42 | 流程 | 已完成一半,继续保持! |
| V43 | 流程 | 训练完成!今天表现出色! |
| V44 | 流程 | 继续训练,加油! |
| V45 | 激励 | 坚持住,快到了! |
| V46 | 激励 | 很好!再来几秒! |
| V47 | 激励 | 不要停,继续燃烧! |
| V48 | 激励 | 每一次坚持都是进步! |
| V49 | 激励 | 最后冲刺,全力爆发! |

### 7.3 TTS 平台

| 平台 | 免费额度 | 备注 |
|---|---|---|
| CosyVoice3(推荐) | 5 万字 / 月 | 中文最自然,阿里云控制台 |
| Azure TTS | 50 万字 / 月 | zh-CN-YunfanMultilingualNeural 男声 |
| Fish Audio | 2 万字 / 月 | 支持声音克隆,UI 友好 |

### 7.4 ffmpeg 批量转换(macOS)

```bash
for f in *.wav; do
  ffmpeg -i "$f" -c:a libopus -b:a 32k "${f%.wav}.ogg"
done
```

---

## 第 8 章 配图规范(v3.0 命名契约)

### 8.1 配图风格

真人体比例插画(非火柴人):

- 起始位(姿势1)与顶峰位(姿势2)双帧对比
- 彩色填充(肤色渐变 + 运动服装)
- 虚线轨迹箭头标注运动路径
- 白色背景,干净清晰

### 8.2 导出与集成规范

| 项目 | 规格 |
|---|---|
| 导出格式 | WebP,白色背景,无透明通道 |
| 分辨率 | 1024 × 1024 px |
| 单张目标大小 | ≤ 150 KB |

### 8.3 **v3.0 配图文件命名契约(重要变更)**

v2.3 文档中建议 `exercise_01_jumping_jacks.webp` 风格。v3.0 **正式确认**采用与 Voice 一致的 `name_<prefix>.webp` 命名,与 `name_<prefix>.ogg` 一一对应,降低资源对齐心智负担。

**17 张配图完整清单**(存放于 `app/src/main/res/drawable/`):

| 序号 | 文件名(WebP) | 中文动作名 |
|---|---|---|
| 01 | `name_jumping_jacks.webp` | 开合跳 |
| 02 | `name_plate_halo.webp` | 杠铃片光环绕头 |
| 03 | `name_plate_diagonal_chop.webp` | 杠铃片对角斜劈 |
| 04 | `name_squat_chest_press.webp` | 深蹲前推 |
| 05 | `name_high_knees.webp` | 高抬腿跑 |
| 06 | `name_front_plate_raise.webp` | 杠铃片前平举 |
| 07 | `name_goblet_squat.webp` | 贴胸抱片深蹲 |
| 08 | `name_plate_thruster.webp` | 深蹲推举 |
| 09 | `name_skater_hops.webp` | 滑冰跳触地 |
| 10 | `name_standing_plate_press.webp` | 站姿杠铃片推胸 |
| 11 | `name_plate_shoulder_carry.webp` | 杠铃片过肩交替 |
| 12 | `name_plate_pickup.webp` | 杠铃片抬起上举 |
| 13 | `name_star_jumps.webp` | X 形开花跳 |
| 14 | `name_plate_triceps_ext.webp` | 杠铃片颈后臂屈伸 |
| 15 | `name_single_leg_rdl.webp` | 单腿硬拉前触 |
| 16 | `name_reverse_lunge_twist.webp` | 后撤弓步转体 |
| 17 | `name_plate_squat_jack_press.webp` | 杠铃片深蹲开合推 |

> **代码中查找**:`context.resources.getIdentifier("name_" + audioPrefix, "drawable", packageName)`。`audioPrefix` 字段取自 `Workout.DEFAULT_EXERCISES`,与 WebP 后缀严格一致。

---

## 第 9 章 关键模块设计

### 9.1 WorkoutEngine 计时内核

使用 `SystemClock.elapsedRealtime()` 单调时钟,防系统时间漂移。暂停时记 `pauseStartMs`,恢复时累加到 `pausedOffsetMs`。

- 以 `Flow<WorkoutState>` 每秒 emit 状态
- 阶段切换基于 `totalElapsed` 查**预构建调度表**,O(1) 复杂度
- 误差契约:785s 结束误差 < 50 ms
- 通过 `WorkoutService` 绑定防杀进程

### 9.2 AudioEngine 双轨

| 轨道 | 内容 | 实现 |
|---|---|---|
| Track A | 动作名播报 V01-V17 + 系统提示 C 组 | OGG/Opus 预录,Media3 ExoPlayer |
| Track B | 动作要点提示 V18-V34 + 鼓励语 cheer | 同上,独立 ExoPlayer 实例,与 A 轨并行播放 |

tick 事件表(`AudioEngine.onTick(state)` 实现):

| 阶段 | 时机 | 触发音频 |
|---|---|---|
| PRE_START | 第 0s | `workout_start.ogg` |
| EXERCISE | 第 0s | `name_<prefix>.ogg` (Track A) |
| EXERCISE | 第 2s | `tip_<prefix>.ogg` (Track B,延迟入场) |
| EXERCISE | 全程中点(第 390-394s)第 0s | `workout_halfway.ogg` (Track B) |
| REST | 剩余 15/14/13s | `rest_1/2/3.ogg` (轮换降重复感) |
| REST | 剩余 3/2/1s | `countdown_3/2/1.ogg` |
| FINISHED | 第 0s | `workout_end.ogg` + `cheer_[1-5].ogg` (随机轮换) |
| 用户恢复 | — | `workout_resume.ogg` |

### 9.3 Room 三表结构

```kotlin
// WorkoutHistory : 训练历史(每次完成一条)
id / date (yyyy-MM-dd) / startedAt (ms) / durationSec / completedAll / noteText

// WorkoutPlan : 用户训练计划(v3.0 F14 CRUD 载体)
id / planName / exerciseIds (JSON "[1,2,...]") / totalSec / updatedAt

// ExerciseDef : 动作定义(内置 17 条可扩展)
id / chineseName / englishName / blockNo / durationSec / hasSideSwitch
```

### 9.4 DataStore 设置项

| Key | 类型 | 说明 |
|---|---|---|
| `colorTheme` | Int 0-4 | 主题配色(0 = 活力橙默认) |
| `useDynamicColor` | Boolean | Android 12+ Dynamic Color |
| `vibrationLevel` | Int 0-2 | 震动强度(0=关 / 1=弱 / 2=强) |
| `audioEnabled` | Boolean | 语音提示总开关 |
| `hasShownOnboarding` | Boolean | 首次引导已显示(F11) |
| `preferredPlanId` | Long | 上次使用的训练计划 id (-1 = 内置默认) |
| **`useDarkTheme`** | **Int 0-2 (v3.0)** | **0=跟随系统 / 1=强制亮 / 2=强制暗** |

### 9.5 ShareCardRenderer(v3.0 新增,F10)

- `Composable` 离屏渲染为 `Bitmap`(用 `ComposeView.drawToBitmap`)
- 卡片内容:Logo + 时长 + 日期 + 激励语 + 本次主题色
- 保存到 `cacheDir/shared/incitus_YYYYMMDD_HHmm.png`
- 通过 FileProvider 分享:`authorities="${applicationId}.fileprovider"`,`ACTION_SEND` + `type="image/png"` 兼容 Android 7+

### 9.6 OnboardingPager(v3.0 新增,F11)

- Compose `HorizontalPager` 实现 5 页滑动引导
- 页面:**欢迎 → 训练节奏说明 → 杠铃片准备 → 换边机制 → 完成提示**
- 跳过按钮永驻右上角
- 完成后调用 `settingsRepo.setHasShownOnboarding(true)`

### 9.7 WorkoutRepository(v3.0 新增)

```kotlin
interface WorkoutRepository {
    val currentPlan: Flow<List<Exercise>>
    suspend fun loadPlanById(id: Long): List<Exercise>
    suspend fun savePlan(name: String, exercises: List<Exercise>): Long
    suspend fun deletePlan(id: Long)
    suspend fun recordCompletion(startedAt: Long, duration: Int, completedAll: Boolean)
}
```

ViewModel 层只依赖 Repository 接口,便于单元测试 Mock。

---

## 第 10 章 框架代码骨架

### 10.1 WorkoutState 数据模型

```kotlin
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
)
enum class WorkoutPhase { IDLE, PRE_START, EXERCISE, REST, FINISHED }
```

### 10.2 AppViewModel 骨架

```kotlin
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(WorkoutState())
    val state: StateFlow<WorkoutState> = _state.asStateFlow()
    private val engine = WorkoutEngine()
    private val audio  = AudioEngine(app)
    private val repo   = WorkoutRepositoryImpl(AppDatabase.get(app))

    fun startWorkout() {
        viewModelScope.launch {
            engine.start().collect { tick ->
                _state.value = tick
                audio.onTick(tick)
                if (tick.phase == FINISHED) {
                    repo.recordCompletion(workoutStartedAt, tick.totalElapsed, true)
                }
            }
        }
        startForegroundService()
    }
    fun pauseWorkout()  = engine.pause().also { audio.announceResume() }
    fun resumeWorkout() = engine.resume()
}
```

### 10.3 WorkoutScreen Compose 骨架

```kotlin
@Composable
fun WorkoutScreen(vm: AppViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize()
        .background(if (state.phase == EXERCISE) WorkColor else RestColor)) {
        Column(horizontalAlignment = CenterHorizontally) {
            BlockLabel(state.currentBlock)
            ExerciseImage(state.currentExercise)      // v3.0 WebP from drawable
            ExerciseName(state.currentExercise)
            CountdownTimer(state.elapsedInPhase)
            TotalProgress(state.totalElapsed)
        }
        PauseButton(onClick = vm::pauseWorkout)
    }
}
```

### 10.4 ShareCardScreen 骨架(v3.0 新增)

```kotlin
@Composable
fun ShareCardScreen(data: ShareData, onShare: (Uri) -> Unit) {
    val view = LocalView.current
    val ctx = LocalContext.current
    Column(Modifier.testTag("shareCard")) {
        LogoHeader()
        Text(data.durationFormatted, style = displayLarge)
        Text(data.motivationText)
        ThemeBadge(data.palette)
        Button(onClick = {
            val bitmap = view.drawToBitmap()
            val uri = saveAndGetUri(ctx, bitmap)
            onShare(uri)
        }) { Text("分享到微信") }
    }
}
```

---

## 第 11 章 项目文件结构(v3.0 增量)

```
app/
├── src/
│   ├── main/
│   │   ├── AndroidManifest.xml
│   │   ├── assets/
│   │   │   └── audio/                          # 49 条 OGG/Opus
│   │   │       ├── name_jumping_jacks.ogg      # V01-V17
│   │   │       ├── tip_jumping_jacks.ogg       # V18-V34
│   │   │       ├── rest_1.ogg rest_2.ogg rest_3.ogg
│   │   │       ├── countdown_3.ogg countdown_2.ogg countdown_1.ogg
│   │   │       ├── workout_start.ogg workout_halfway.ogg workout_end.ogg
│   │   │       ├── workout_resume.ogg
│   │   │       └── cheer_1.ogg ... cheer_5.ogg
│   │   ├── java/com/incitus/
│   │   │   ├── MainActivity.kt
│   │   │   ├── IncitusApp.kt
│   │   │   ├── AppViewModel.kt
│   │   │   ├── data/
│   │   │   │   ├── db/{AppDatabase, Entities, WorkoutHistoryDao, WorkoutPlanDao}.kt
│   │   │   │   ├── datastore/Settings.kt
│   │   │   │   └── repo/{WorkoutRepository, PlanRepository}.kt           # v3.0 新增
│   │   │   ├── domain/
│   │   │   │   ├── WorkoutModels.kt
│   │   │   │   ├── Workout.kt
│   │   │   │   ├── WorkoutEngine.kt
│   │   │   │   ├── AudioEngine.kt
│   │   │   │   └── ShareCardRenderer.kt                                   # v3.0 新增
│   │   │   ├── service/WorkoutService.kt
│   │   │   └── ui/
│   │   │       ├── WorkoutScreen.kt
│   │   │       ├── HistoryScreen.kt
│   │   │       ├── HistoryDetailScreen.kt                                 # v3.0 新增 F15
│   │   │       ├── PlanEditorScreen.kt
│   │   │       ├── PlanListScreen.kt                                      # v3.0 新增 F14
│   │   │       ├── OnboardingScreen.kt                                    # v3.0 新增 F11
│   │   │       ├── ShareCardScreen.kt                                     # v3.0 新增 F10
│   │   │       ├── SettingsScreen.kt
│   │   │       ├── theme/{Theme, IncitusPalette, DarkPalette}.kt          # DarkPalette v3.0 新增
│   │   │       └── components/{ExerciseImage, CountdownTimer, ...}.kt
│   │   └── res/
│   │       ├── drawable/
│   │       │   ├── name_jumping_jacks.webp                                # 17 张,文件名 = name_<prefix>
│   │       │   ├── name_plate_halo.webp
│   │       │   └── ... (共 17 张)
│   │       ├── values/{strings, colors, themes}.xml
│   │       ├── values-night/themes.xml
│   │       └── xml/{file_paths, backup_rules, data_extraction_rules}.xml
│   └── test/                                                              # v3.0 新增单测目录
│       └── java/com/incitus/
│           ├── domain/WorkoutEngineTest.kt
│           ├── domain/AudioEngineTest.kt
│           └── data/WorkoutRepositoryTest.kt
├── build.gradle.kts
└── proguard-rules.pro
```

---

## 第 12 章 v3.0 开发里程碑

共约 12 个工作日。

| 里程碑 | 工期 | 目标 | 关键任务 |
|---|---|---|---|
| M1 | 1 天 | Repository 层抽取 | `WorkoutRepository` / `PlanRepository` 接口 + 实现 · ViewModel 重构依赖 |
| M2 | 2 天 | **F10 微信分享卡片** | `ShareCardRenderer` · Compose → Bitmap · FileProvider · ACTION_SEND |
| M3 | 2 天 | **F14 自定义训练计划 CRUD** | 新建 / 命名 / 保存 / 加载 / 删除 · 列表 → 编辑双页 |
| M4 | 1 天 | **F19 真拖拽排序** | 集成 `sh.calvin:reorderable` · PlanEditorScreen 重构 |
| M5 | 1 天 | **F11 首次引导** | 5 页 HorizontalPager · DataStore `hasShownOnboarding` 标记 |
| M6 | 1 天 | **F16 深色模式** | 5 套 Palette Dark Variant · values-night · 系统跟随切换 |
| M7 | 1 天 | **F17 TalkBack 可访问性** | 全链路 `contentDescription` · 焦点顺序 · 倒计时每秒 announce |
| M8 | 1 天 | **F15 训练历史详情页** | 点击日期 → 详情 Scaffold · 历史记录列表 |
| M9 | 2 天 | **F18 单元测试覆盖** | WorkoutEngineTest(调度表 / 暂停 / FINISHED) · AudioEngineTest · RepositoryTest |

### 12.1 v3.0 验收清单(15 项)

- [ ] 785s 后精确停止,误差 < 1s(单测验证)
- [ ] 切换后台再切回,训练状态完整保留
- [ ] 17 动作语音与换边同步
- [ ] 5 套主题实时切换不闪烁
- [ ] 换边动作 15s 时:进度条闪烁 + 震动正常
- [ ] 训练完成历史正确写入 Room
- [ ] 打卡日历高亮已训练日期
- [ ] 计划编辑器**真拖拽**排序 + 右滑删除正常保存(F19)
- [ ] 分享卡片生成正确可分享微信(**F10**)
- [ ] 首次启动显示 5 页引导,再次启动不显示(**F11**)
- [ ] 自定义训练计划可新建、编辑、删除、切换(**F14**)
- [ ] 历史日期可点击查看详情(**F15**)
- [ ] 深色模式所有屏幕显示正常(**F16**)
- [ ] TalkBack 读屏可完整朗读所有关键元素(**F17**)
- [ ] 核心模块单元测试通过率 100%,行覆盖 ≥ 70%(**F18**)
- [ ] 记录 Release APK 实际体积,冷启动 < 1.5s

---

## 第 13 章 AI 开发 Prompt(可直接粘贴 Cursor / Copilot / Claude Code)

### Prompt 1:ShareCardRenderer

```
为 INCITUS v3.0 实现 ShareCardRenderer:
- 一个 @Composable fun ShareCardContent(data: ShareData) 定义卡片 UI
- 工具函数 fun renderToBitmap(view: ComposeView): Bitmap 使用 view.drawToBitmap()
- 工具函数 suspend fun saveToCache(ctx: Context, bmp: Bitmap): Uri
  - 保存到 File(ctx.cacheDir, "shared/incitus_${System.currentTimeMillis()}.png")
  - 通过 FileProvider.getUriForFile(ctx, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
- 分享:Intent(ACTION_SEND).putExtra(EXTRA_STREAM, uri).setType("image/png")
- 必须 FLAG_GRANT_READ_URI_PERMISSION
- 参照 app/src/main/res/xml/file_paths.xml 已存在的 shared/ 配置
```

### Prompt 2:自定义训练计划 CRUD(F14)

```
为 INCITUS v3.0 实现自定义训练计划功能:
- 新增 PlanRepository 接口 + Impl,依赖 WorkoutPlanDao
- CRUD:createPlan(name) / updatePlan(id, name, ids) / deletePlan(id)
  - updatePlan 为**单事务**语义："改名 + 换动作"必须原子完成，
    避免两步写入之间被中断留下"新名字 + 旧动作列表"的半更新数据。
  - 早期设计中的独立 renamePlan / updateExercises 已合并进 updatePlan 并移除；
    只读的 exercisesFor 亦无调用方，已移除。
- 新增 PlanListScreen:LazyColumn 展示所有计划,点击进入编辑,长按菜单删除
- PlanEditorScreen 改为接受 planId 参数,-1 表示新建
- 保存按钮调用 repo.updatePlan(id, name, plan.map { it.id })
- totalSec 由 WorkoutTiming.totalDurationSec(exercises) 从实际调度表推导
  (含 5s 准备 + 动作段 + 15s/30s 间歇,终曲背靠背不插休息)
- DataStore 的 preferredPlanId 存"最近使用"
```

### Prompt 3:真拖拽排序(F19)

```
为 INCITUS v3.0 PlanEditorScreen 集成 sh.calvin.reorderable:reorderable:2.4.0:
- rememberReorderableLazyColumnState(lazyListState) { from, to -> plan = plan.toMutableList().apply { add(to.index, removeAt(from.index)) } }
- 每个 ReorderableItem 包裹 Card
- 删除原来的 ↑↓ 按钮,保留 DragHandle Icon 作为拖拽把手
- 右滑删除保持已有的 pointerInput 逻辑(或替换为 Material3 SwipeToDismissBox)
```

### Prompt 4:首次引导(F11)

```
为 INCITUS v3.0 实现 OnboardingScreen:
- 5 页 HorizontalPager:欢迎 / 训练节奏(13分05秒结构说明)/ 杠铃片准备(10kg 建议)/ 换边机制(15s 闪烁+震动)/ 完成提示(分享与历史)
- 每页纯 Compose,无图片(用 Material Icons + 文字)
- 底部 PageIndicator (Row 的 5 个圆点)
- 跳过按钮 TopAppBar actions
- 完成后 settingsRepo.setHasShownOnboarding(true),Navigation 回训练主屏
- MainActivity 的 setContent 内判定:hasShownOnboarding == false 时覆盖显示 OnboardingScreen
```

### Prompt 5:深色模式(F16)

```
为 INCITUS v3.0 扩展 IncitusPalette 加入 Dark Variant:
- 新建 data class IncitusPalette(val workColor: Color, val restColor: Color, val workColorDark: Color, val restColorDark: Color)
- 在 IncitusTheme 内根据 isSystemInDarkTheme() 选择
- values-night/themes.xml 对应深色基础主题
- 设置页新增"主题模式"SegmentedButton:跟随系统 / 浅色 / 深色
- DataStore 增加 useDarkTheme Int 0-2
```

### Prompt 6:单元测试(F18)

```
为 INCITUS v3.0 核心模块编写 JUnit4 + Kotlin Coroutines Test 单测:

WorkoutEngineTest(app/src/test):
- 测调度表总时长 = 785s
- 测 lookup(5) 返回 EXERCISE phase · exerciseIndex=0 · elapsedInPhase=0
- 测 lookup(35) 返回 REST phase (第一次动作间休息)
- 测 Block 边界:lookup(5 + 4*30 + 3*15) 应为 Block 1 到 Block 2 的 30s 休息
- 测 lookup(785) 返回 FINISHED
- 用 runTest + TestDispatcher 测暂停恢复的 offset 补偿

AudioEngineTest(用 Mockk Mock ExoPlayer):
- 验 EXERCISE 第 0s 调 trackA.play("name_<prefix>")
- 验 EXERCISE 第 2s 调 trackB.play("tip_<prefix>")
- 验 REST 剩余 3s 调 trackA.play("countdown_3")
- 验 enabled=false 时不触发任何 play

PlanRepositoryTest(用 Room in-memory):
- Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
- 测 createPlan + getById 往返
- 测 deletePlan 后 getById 返回 null
```

---

## 第 14 章 附录 A/B:数据 Schema + 资源清单

### A.1 workout.json 结构

```json
{
  "version": "3.0",
  "totalDuration": 785,
  "blocks": [
    {
      "blockNo": 1,
      "exercises": [
        {
          "id": 1,
          "chineseName": "开合跳",
          "englishName": "Jumping Jacks",
          "duration": 30,
          "hasSideSwitch": false,
          "audioPrefix": "jumping_jacks",
          "imageFile": "name_jumping_jacks"
        }
      ]
    }
  ]
}
```

### A.2 数据不变量

- D1:`totalDuration = 运动 + 休息 = 785s`
- D2:Block 间休息固定 30s,动作间休息 15s
- D3:`hasSideSwitch=true` 的动作 duration 必须 30s(左右各 15s)
- D4:`audioPrefix` 与 `assets/audio/name_<prefix>.ogg` 一一对应
- D5:**v3.0 契约:`imageFile` = `"name_<prefix>"`,与 `res/drawable/name_<prefix>.webp` 一一对应**
- D6:v2.3 起 `switch_*.ogg` 不集成到 APK;v3.0 继承此约定

### B.1 v3.0 音频清单(49 条,不变)

路径:`app/src/main/assets/audio/`
预估:49 条 × 3s ≈ 0.57 MB(OGG/Opus 32kbps)

- A 组(V01-V17):`name_jumping_jacks.ogg` 至 `name_plate_squat_jack_press.ogg`
- B 组(V18-V34):`tip_jumping_jacks.ogg` 至 `tip_plate_squat_jack_press.ogg`
- C 组(V35-V49):`rest_1/2/3.ogg` · `countdown_3/2/1.ogg` · `workout_start/halfway/end/resume.ogg` · `cheer_1/2/3/4/5.ogg`

### B.2 v3.0 配图清单(17 张,**命名契约正式确认**)

路径:`app/src/main/res/drawable/`
预估:17 张 × ~120 KB ≈ 2 MB(WebP)

全部 17 张见 §8.3 完整清单,**命名严格为 `name_<prefix>.webp`**(与 Voice 的 `name_<prefix>.ogg` 对齐)。

---

## 第 15 章 v3.0 变更一览(delta from v2.3)

### 15.1 功能变更

| 类型 | 项 | v2.3 | v3.0 |
|---|---|---|---|
| 升级 | F10 微信分享卡片 | P2 待开发 | **P1 必做** |
| 升级 | F11 首次安全引导 | P3 待开发 | **P1 必做** |
| 新增 | F14 自定义训练计划 CRUD | — | **P1** |
| 新增 | F15 训练历史详情页 | — | **P2** |
| 新增 | F16 深色模式 | — | **P2** |
| 新增 | F17 TalkBack 可访问性 | — | **P2** |
| 新增 | F18 单元测试覆盖 ≥ 70% | — | **P1** |
| 新增 | F19 真拖拽排序(reorderable 库) | 简化版 ↑↓ | **P1** |

### 15.2 架构变更

- 新增 **Repository 层**(data/repo/),ViewModel 不再直接依赖 DAO
- 新增 **test 源集**(app/src/test/),用于 JUnit4 单测

### 15.3 规范变更

- **配图命名契约正式确认**:`name_<prefix>.webp`(非文档 §8.3 旧风格的 `exercise_01_` 前缀)
- **总时长计算修正**:动作间休息为 12 次(不是 v2.3 笔误的 11 次),数学总和 785s
- **包体策略调整**:取消固定 APK 大小上限,按离线素材质量实测并报告实际体积
- **DataStore 新增 `useDarkTheme` 字段**

### 15.4 依赖变更

| 库 | v2.3 | v3.0 |
|---|---|---|
| sh.calvin:reorderable | — | 2.4.0(新增) |
| 其余 | 保持 | 保持 |

---

## 第 16 章 当前实现状态(供接手 AI 快速了解)

本节描述**接手 v3.0 开发时,v2.3 骨架工程已有的实现**。继承方若收到的是 v2.3 工程(`C:\Users\zhijiel\INCITUS-Android\` 或 Mac 上的对应拷贝),可按本节快速定位已完成与待开发。

### 16.1 已完成(可直接使用)

| 模块 | 文件 | 完成度 |
|---|---|---|
| 工程结构 | `settings.gradle.kts` / `build.gradle.kts` / `app/build.gradle.kts` | 100% |
| Manifest | `AndroidManifest.xml` | 100%(权限、Service、FileProvider 全配) |
| 17 动作数据 | `domain/Workout.kt` | 100%,`imageFile = "name_<prefix>"` 已对齐 v3.0 契约 |
| 时序模型 | `domain/WorkoutModels.kt` + `WorkoutTiming` | 100% |
| 计时内核 | `domain/WorkoutEngine.kt` | 100%,785s 调度表 + 单调时钟 + 暂停恢复 |
| 双轨音频 | `domain/AudioEngine.kt` | 100%,49 条音频事件表完整 |
| ForegroundService | `service/WorkoutService.kt` | 100%,Android 14 dataSync 已声明 |
| Room 三表 | `data/db/*` | 100% schema,DAO 齐全 |
| DataStore | `data/datastore/Settings.kt` | 100%(需 v3.0 补 `useDarkTheme` 字段) |
| 5 套 Palette | `ui/theme/IncitusPalette.kt` + `Theme.kt` | 100%(需 v3.0 加 Dark Variant) |
| MainActivity + 导航 | `MainActivity.kt` | 100%,4 Tab BottomNav |
| AppViewModel | `AppViewModel.kt` | 90%,待抽 Repository |
| WorkoutScreen | `ui/WorkoutScreen.kt` | 100%,含 WebP 配图集成 |
| HistoryScreen | `ui/HistoryScreen.kt` | 85%,月视图 + Streak |
| PlanEditorScreen | `ui/PlanEditorScreen.kt` | 60%,UI 完整但 **保存按钮未落库** |
| SettingsScreen | `ui/SettingsScreen.kt` | 95%,5 色块 + 震动 + 语音 + Dynamic Color |
| 资源 | `assets/audio/*.ogg` × 49 + `res/drawable/name_*.webp` × 17 | 100% |

### 16.2 待开发(v3.0 范围)

| ID | 文件 / 位置 | 具体任务 |
|---|---|---|
| F10 | 新增 `ui/ShareCardScreen.kt` + `domain/ShareCardRenderer.kt` | Compose 离屏渲染 + FileProvider 分享 |
| F11 | 新增 `ui/OnboardingScreen.kt` | 5 页 HorizontalPager,首启展示 |
| F14 | 新增 `ui/PlanListScreen.kt` + `data/repo/PlanRepository.kt` | 多套命名计划 CRUD |
| F15 | 新增 `ui/HistoryDetailScreen.kt` | 点击日期查看该日训练详情 |
| F16 | 修改 `ui/theme/IncitusPalette.kt` + 新建 `values-night/colors.xml` | Palette Dark Variant,系统跟随 |
| F17 | 修改所有 `ui/*Screen.kt` | 加 contentDescription + Modifier.semantics |
| F18 | 新增 `app/src/test/java/com/incitus/**` | 单元测试(JUnit4 + Mockk + runTest) |
| F19 | 修改 `ui/PlanEditorScreen.kt` | 集成 reorderable 库,替换 ↑↓ 按钮 |
| — | 修改 `ui/PlanEditorScreen.kt` | 保存按钮真正调 PlanRepository.save |
| — | 修改 `data/datastore/Settings.kt` | 增加 `useDarkTheme` Int 字段 |
| — | 修改 `AppViewModel.kt` | 依赖 Repository 而非 Dao,便于 Mock |

### 16.3 已知遗留 TODO(代码中搜 `TODO:` 可定位)

- `ui/PlanEditorScreen.kt:122`:`onClick = { /* TODO: 保存到 Room */ }`
- (接手时 grep 一遍 `TODO`)

---

## 第 17 章 资源契约(接手 AI 必读)

### 17.1 资源目录物理位置

| 位置 | 路径(当前工程) |
|---|---|
| 原始素材 | `C:\Users\zhijiel\Downloads\INCITUS\Picture\`(17 张 WebP) `\Voice\`(49 条 OGG) |
| 已集成到工程 | `C:\Users\zhijiel\INCITUS-Android\app\src\main\res\drawable\` `\app\src\main\assets\audio\` |

### 17.2 命名契约(v3.0 权威)

- 配图:`name_<prefix>.webp` ×17,**不**用 `exercise_01_` 风格
- 语音:`name_<prefix>.ogg` ×17 + `tip_<prefix>.ogg` ×17 + 15 条系统提示
- `<prefix>` 固定为 17 个值,见 §5.2 与 §8.3

### 17.3 代码到资源的映射

- **图片**:`context.resources.getIdentifier("name_" + ex.audioPrefix, "drawable", packageName)` → `Int resId`
- **音频**:`asset:///audio/name_${ex.audioPrefix}.ogg` → `Media3 MediaItem.fromUri(Uri.parse(...))`

### 17.4 增减资源的流程

1. 美术 / 音频产出新素材,命名严格遵守 §17.2 契约
2. 复制到 `Downloads\INCITUS\Picture\` 或 `Voice\`
3. 复制到工程对应目录
4. 若新增动作:`Workout.DEFAULT_EXERCISES` 补新项(或走 ExerciseDef 表动态扩展)
5. 若新增 cheer / rest 变体:在 `AudioEngine` 的事件表加轮换逻辑

---

## 附录:给接手 AI 的一句话总结

> **你继承的是一份 v2.3 完成度 90% 的 Android Compose 工程。资源(17 张 WebP + 49 条 OGG)已全部对齐 v3.0 命名契约(`name_<prefix>.*`),计时内核与音频引擎已完工。你需要做的是把 v2.3 标为"待开发"的 F10 / F11 升级为必做,并新增 F14-F19 共 6 个功能,把工程做到 feature-complete,单元测试覆盖率 ≥ 70%。按离线素材质量与设备体验优化并报告实际 APK 体积,不设固定上限。详细任务拆解见第 12 章里程碑;AI Prompt 见第 13 章可直接粘贴到 Cursor。资源在 `C:\Users\zhijiel\Downloads\INCITUS\Picture` 与 `\Voice`,工程在 `C:\Users\zhijiel\INCITUS-Android\`。**
