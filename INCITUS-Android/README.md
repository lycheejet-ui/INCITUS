# INCITUS v3.1 · Android

高强度间歇 + 杠铃片训练提示系统。按 `INCITUS_v3.0_Design_Document.md` 实现，并完成了 v3.1 全套动作卡片重绘与系统性稳定性/性能优化改造。`minSdk 26 / targetSdk 35`，Jetpack Compose + MVVM + UDF + Repository 架构，离线优先、零广告、零账户。

作者:**Jethro Lai**

---

## 1. 快速开始

```bash
# 环境:JDK 17 + Android SDK(platform 35 / build-tools 35.0.0)
# 本机已内置工具链于 ../.toolchain/(Temurin JDK 17.0.20 + Gradle 8.9)

./build.sh debug      # Debug APK
./build.sh release    # Release APK(R8 + 资源压缩 + release 签名)
./build.sh test       # 单元测试
./build.sh lint       # Android Lint 静态检查(abortOnError = true)
./build.sh all        # 测试 + Lint + 两个 APK
```

产物(`dist/`):

| 类型 | 文件 | 体积 |
|---|---|---|
| Release | `INCITUS-v3.1-release.apk` | ≈ 3.2 MB |
| Debug | `INCITUS-v3.1-debug.apk` | ≈ 14 MB |

Release 签名模板见 `keystore.properties.example`。复制为 `keystore.properties` 并配置自用 `keystore/incitus-release.jks`（两者均已在 `.gitignore` 中排除）。**这是自用签名,重新打包前请自行替换并妥善保管**。

Android Studio 直接打开 `INCITUS-Android/` 目录即可,`local.properties` 需在本机指向有效 Android SDK。

---

## 2. 反馈调整记录

| # | 反馈 | 实现 |
|---|---|---|
| 1 | 图标:橙底 + 黑色圆 + 黄色闪电;黑圆太大、闪电要贯穿 | 黑圆直径由 60 缩到 38,橙色重新成为主色;闪电纵向拉长到 48,上下都探出圆外形成贯穿。`<monochrome>` 图层同步改成「圆被闪电切开的负形」 |
| 2 | 训练界面加跳过 / 取消 | 底部改为 `跳过` · `暂停` · `取消` 三键。跳过由 `WorkoutEngine.skip()` 把计时锚点前移到下一片段起点(暂停态同样成立);取消需二次确认 |
| 3 | 未完成的训练一律舍弃 | `stopWorkout()` 不再写库;只有自然跑完(FINISHED)才记账。历史页因此只会出现「完整完成」 |
| 4 | 配色太饱和,换性冷淡风 | 5 套配色全部改为低饱和莫兰迪色,主色仍是橙色(陶土橙);界面中性色改为暖纸白 / 暖炭黑 |
| 5 | 完成后生成分享图,可选择存本地 | 训练完成自动弹出卡片;新增「保存到本地」,Android 10+ 走 MediaStore 免权限,9 及以下写公共 Pictures 目录 |
| 6 | 分享图太单调,要有随机性;补开始时间 | 每张卡片随机配色 / 底纹 / 徽标 / 点缀色 / 水印(1344 种组合),日期行补上「HH:mm 开始」。详见 §2.1 |
| — | 关于页写作者 | 设置 → 关于 → 作者:**Jethro Lai** |

### 2.1 分享卡片的随机性

每次训练完成时生成一个 `styleSeed`,由它确定性地派生出卡片外观——**同一次分享反复重组结果稳定,不同次分享则各不相同**。

| 维度 | 取值 |
|---|---|
| 渐变底色 | 7 组(陶土 / 雾霾蓝 / 鼠尾草 / 灰紫 / 燕麦 / 陶棕 / 橄榄),每组两段 |
| 底纹 | 4 种:点阵 / 同心圆 / 斜纹 / 双层扇形 |
| 徽标 | 4 种:闪电 / 杠铃片 / 火焰 / 星芒 |
| 点缀色 | 6 种低饱和亮色,用于大号时长、徽标、统计块、水印 |
| 励志语 | 5 条随机 |
| 水印 | 与徽标同形,10% 透明度压在右侧留白处 |

组合数 7 × 4 × 4 × 6 × 2(渐变方向)= 1344,基本不会重复。

### 配色方案(v3.1)

| 主题 | 训练色 | 休息色 | 深色铺底 | 场景 |
|---|---|---|---|---|
| 陶土橙(默认) | `#D2694A` | `#7C8FA3` | `#8E4A34` | 主色调,低饱和橙,克制但有温度 |
| 雾霾蓝 | `#6F8AA6` | `#8E9E8B` | `#3C4E60` | 冷静,长时间训练不刺眼 |
| 鼠尾草绿 | `#7E9478` | `#A98E76` | `#47543F` | 自然,有呼吸感 |
| 灰紫 | `#96839A` | `#7C8FA3` | `#4F4253` | 安静的高级灰 |
| 燕麦 | `#A98A66` | `#7E9478` | `#5E4B36` | 温暖的米色基调 |

每种配色拆成三种用途:浅色铺底 / 深色强调 / 深色铺底。分开的原因很实际——深色模式下"整屏背景要够暗"和"强调色要在深色底上看得清"这两个诉求方向相反,用同一个颜色会顾此失彼。

---

## 3. 功能实现对照(设计文档第 4 章)

| ID | 功能 | 状态 | 实现位置 |
|---|---|---|---|
| F01 | 训练主引擎 | ✅ | `ui/WorkoutScreen.kt` |
| F02 | 防漂移计时内核 | ✅ 785s 调度表 + 单调时钟 | `domain/WorkoutEngine.kt` |
| F03 | 双轨音频引擎 | ✅ Track A/B 独立 ExoPlayer | `domain/AudioEngine.kt` |
| F04 | 动作配图 | ✅ 17 张 WebP（`drawable-nodpi/`）+ `@DrawableRes` 编译期映射 | `ui/components/Components.kt` |
| F05 | MD3 主题 | ✅ 5 套低饱和配色 + Dynamic Color | `ui/theme/*` |
| F06 | ForegroundService | ✅ 常驻通知 + 暂停入口 | `service/WorkoutService.kt` |
| F07 | Room 三表 | ✅ 历史 / 计划 / 动作定义 | `data/db/*` |
| F08 | 历史 + 打卡日历 | ✅ 月视图 + 连续天数 | `ui/HistoryScreen.kt` |
| F09 | 计划编辑器 | ✅ | `ui/PlanEditorScreen.kt` |
| F10 | 分享卡片 | ✅ 抓帧 → PNG → 分享 / 存相册 | `ui/ShareCardScreen.kt` · `domain/ShareCardRenderer.kt` |
| F11 | 首次安全引导 | ✅ 5 页 HorizontalPager + 跳过 | `ui/OnboardingScreen.kt` |
| F12 | 震动强度 | ✅ 三档 SegmentedButton | `ui/SettingsScreen.kt` |
| F14 | 自定义计划 CRUD | ✅ 新建 / 重命名 / 增删 / 删除 / 切换 | `ui/PlanListScreen.kt` · `data/repo/PlanRepository.kt` |
| F15 | 历史详情页 | ✅ | `ui/HistoryDetailScreen.kt` |
| F16 | 深色模式 | ✅ 三态 + 每套配色独立深色变体 | `ui/theme/Theme.kt` |
| F17 | TalkBack | ✅ 关键元素 `contentDescription` | 各 Screen |
| F18 | 单元测试 & 仪器测试 | ✅ JVM 57 + Room 3 + Compose UI 5 全部通过 | `app/src/test/**` · `app/src/androidTest/**` |
| F19 | 真拖拽排序 | ✅ `sh.calvin:reorderable` 2.4.0 | `ui/PlanEditorScreen.kt` |

---

## 4. 785 秒时间轴

```
5s 准备
17 × 30s 训练                = 510s
12 × 15s 动作间休息          = 180s
 3 × 30s Block 间休息        =  90s
------------------------------------
合计                          = 785s (13:05)
```

Block 划分:1–4 / 5–8 / 9–12 / 13–17。**Block 4 内最后两个动作(16→17)之间不插休息**(终曲高潮),因此 15s 间歇是 12 次而非 15 次。

调度表由 `WorkoutTiming.buildSchedule()` 依据动作序列动态生成,对自定义计划同样成立;`WorkoutEngine` 在构造时预构建 `IntArray` 秒级查找表,阶段查询为 O(1)。

---

## 5. 资源契约

| 资源 | 位置 | 命名 |
|---|---|---|
| 配图 17 张 | `app/src/main/res/drawable-nodpi/` | `name_<prefix>.webp` |
| 动作名语音 17 条 | `app/src/main/assets/audio/` | `name_<prefix>.ogg` |
| 动作要点语音 17 条 | 同上 | `tip_<prefix>.ogg` |
| 系统提示 15 条 | 同上 | `rest_1..3` / `countdown_1..3` / `workout_start\|halfway\|end\|resume` / `cheer_1..5` |

代码侧通过 `audioPrefix` 单一字段派生出图片与两条语音的资源名(`Exercise.imageFile` / `nameAudio` / `tipAudio`),避免三处命名漂移。

---

## 6. 架构与关键决策

```
UI (Compose)  ← StateFlow ←  AppViewModel  ← Repository ← Room / DataStore
                                   ↑
                    WorkoutEngine(纯 Kotlin) · AudioEngine(双轨)
```

1. **计时内核纯 Kotlin**:`MonotonicClock` 以函数接口注入,生产用 `SystemClock.elapsedRealtime()`,单测注入假时钟,因此暂停/恢复补偿与跳过逻辑可在 JVM 上确定性验证。
2. **Repository 层**:`WorkoutRepository` / `PlanRepository` 均为接口,ViewModel 只依赖接口。
3. **分享卡片抓帧**:用 Compose 1.7 的 `GraphicsLayer.record` + `toImageBitmap()`,等价于文档 §9.5 的"Compose 离屏渲染",且不依赖 View 互操作。
4. **跳过实现**:不重建引擎,只把 `anchorMs` 前移使 `elapsed` 落到下一片段起点,暂停态同样正确,也不会破坏单调时钟契约。
5. **计划总时长**:`totalSec` 入库前由 `WorkoutTiming.totalDurationSec()` 实时计算,不信任调用方。

### 与文档的少量偏差(均为实现细节)

- **`AudioEngine` 休息语音触发点**:文档写"剩余 15/14/13s",实现按相位第 0/1/2s 触发。对 15s 动作间休息二者完全等价,同时让 30s 的 Block 间休息也有引导语音。
- **倒计时展示**:显示相位**剩余**秒数(而非 `elapsedInPhase`),与 C 组倒计时语音的判定口径一致。
- **`PlanRepositoryTest` 用内存假 DAO** 替代 Room in-memory,以避免引入 Robolectric,保持纯 JVM 测试。
- **TalkBack**:倒计时数字提供 `contentDescription`("剩余 N 秒"),但未做每秒强制播报——那会让读屏在训练中持续打断,实际体验不可用。

---

## 7. 测试

```bash
./build.sh test                               # 57 个纯 JVM 单元测试
./gradlew --no-daemon connectedDebugAndroidTest # 8 个仪器化测试（需连接设备/模拟器）
```

57 个纯 JVM 单元测试 + 8 个仪器化测试:

- `WorkoutEngineTest`(26)— 785s 总时长、各阶段 `lookup()`、Block 边界、换边闪烁、暂停/恢复 offset 补偿、跳过与 `wakeSignal` 即时唤醒、1~2 动作极短计划、高频连击并发安全、Flow 终态
- `AudioEngineTest`(15)— 双轨事件表、重复 tick 去重、`enabled=false` 静默、暂停态静音、动态半程阈值、音轨异常容错、直接跳至结束不误播半程
- `PlanRepositoryTest`(10)— id JSON 编解码、CRUD 往返、总时长重算、脏数据过滤
- `WorkoutFormattingAndStreakTest`(6)— 阿拉伯语区域下的 ASCII 数字格式、`computeStreak` 边界、`ShareCardStyle` 确定性、计划热解析与跨时区跨天
- `AppDatabaseIntegrationTest`(3, androidTest)— Room In-Memory 真实 SQLite CRUD/Flow、历史倒序与去重、17 动作种子入库
- `IncitusUiTest`(5, androidTest)— Compose 引导翻页/跳过、训练空闲/进行/放弃弹窗/完成态交互、计划编辑器空校验/添加/重命名/保存、设置音频开关

---

## 8. 已验证的真机/模拟器行为

在 API 37 arm64 模拟器上实测通过(**Debug 与 R8 压缩后的 Release 均单独验证**):

- 首次启动显示 5 页引导,完成后不再出现
- 训练计时逐秒递减,结束精确停在总时长
- 暂停冻结计时,继续后无跳变;**跳过**正确落到下一片段
- **取消训练不写入历史**(放弃 00:39 后历史条数不变)
- 前台服务常驻通知,结束后自动撤下
- 计划编辑器拖拽换序、右滑删除、保存后落库并成为当前计划
- 打卡日历高亮当日、连续天数统计、点击日期进详情
- 训练完成**自动弹出分享卡片**,连续 5 轮得到 5 种不同配色 / 底纹 / 徽标组合
- 卡片日期行显示「2026.10.22 · 22:53 开始」
- 「保存到本地」写入 `Pictures/INCITUS/`,`分享到微信` 唤起系统面板且缩略图可预览
- 5 套配色 / 深色模式 / Dynamic Color 实时切换
- Release APK:`apksigner` 校验通过(v2 签名方案),安装启动无崩溃

### 打包前需替换的项

`keystore/incitus-release.jks` 是开发期临时自签证书。正式分发前请生成自己的 keystore,
并同步修改 `keystore.properties`;若文件不存在,Gradle 会自动跳过 release 签名(产出未签名包)。

### 关于启动图标

图标采用用户提供的新设计:**橙色底(#FF7A00) + 深色杠铃片圆盘(带内环纹理) + 贯穿圆身的黄色闪电(#FFD600,黑色描边)**。

三处工程化处理:

1. **整体内缩 0.94**。原稿闪电纵向到 ±34 单位、加上 2.2 描边会顶到 36 的圆形遮罩边界,
   在圆形图标遮罩下尖端会被削平。用 `<group scale>` 整体缩到 94%,比例不变、尖端留出余量。
2. **背景色并入 `values/colors.xml`**。设计稿单独给了 `ic_launcher_background.xml`,
   但同名颜色已在 colors.xml 中定义,直接放入会重复资源报错,因此只合并色值。
3. **移除了 `<monochrome>` 层**。部分启动器(如本机模拟器上的 Launcher3)在检测到该层后
   会对图标做主题化重着色,导致桌面显示与设计稿不符;去掉后桌面与应用信息页渲染一致。
   代价是 Android 13+「主题图标」不再生效——如果你更看重主题图标,可以把
   `ic_launcher_monochrome.xml` 加回去(文件仍在工程里)。

