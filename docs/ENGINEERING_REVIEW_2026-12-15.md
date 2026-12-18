# INCITUS 工程审查与改进（2026-12-15）

本次覆盖计时与调度、音频控制、完成记录协调、Room 计划更新、分享文件生命周期、训练控件布局，以及构建、Lint 和既有回归测试。保留 Kotlin / Compose / Room / DataStore / Media3 技术栈、数据库 v1、785 秒默认时间轴、跳过完成度规则与公共页面入口。本报告不是整个平台、真机行为或依赖安全性的全面认证。

## 已修复的问题与证据

| 问题 | 修复 | 回归依据 |
|---|---|---|
| reset 后旧计时流持续运行；重用引擎时旧流跟随新会话 | 每个会话独立 Channel；切换状态后关闭旧 Channel，立即结束旧收集器；关闭信号时直接退出 | reset、暂停时 reset、立即重启且新流先消费等测试 |
| 暂停期间仍每 200 ms 唤醒 | 暂停完全等待操作信号，恢复/跳过即时唤醒 | 虚拟时钟推进 60 秒，断言没有新增周期 timeout，并验证恢复状态 |
| 调用方修改 List 后，动作与已经构建的时间轴错位 | 引擎复制输入列表形成会话快照 | 构造后清空外部列表仍维持两动作训练 |
| 恢复调度过晚时，完成记录虚增训练时长 | FINISHED 的 totalElapsed 封顶到计划总时长 | 假时钟从 0 跳到 900 秒，记录仍为 785 秒 |
| 静音只阻止后续播放，不能停止已播放音轨 | enabled 从 true 变为 false 时立即停止双轨；重复设置不重复执行 | 停止次数、A 轨失败仍停止 B 轨等测试 |
| 完成写入挂起期间取消/重开，旧任务仍可能发布分享卡；时间戳依赖可变会话字段 | 开始时间局部捕获；完成写入保留 NonCancellable，发布卡片前检查取消；音轨释放独立于写库等待 | ViewModel 三项测试覆盖取消、两会话竞争和磁盘失败兼容行为 |
| 更新计划依赖外部正确注入事务执行器，默认构造存在半更新风险 | 名称、动作、总时长、时间戳收敛为单条 UPDATE，删除两次 UPDATE 和事务执行器注入 | JVM CRUD；SQLite 触发器拒绝动作更新时整行保持原值 |
| 分享缓存编码/授权失败留下残留；并发保存可能碰撞与超出缓存上限 | createTempFile 唯一文件名；Mutex 串行写入和淘汰；成功后淘汰到 5 张；失败删除新文件 | 12 次并发保存 URI 唯一、最多 5 个可解码 PNG、FileProvider 实际读取、失败不破坏已有缓存 |
| MediaStore 发布失败/更新 0 行时留下 Pending URI；旧系统编码异常留下文件 | 写入/发布共用失败回收逻辑，验证发布结果，保留取消传播 | JVM 发布异常、0 行、清理失败、取消等测试；模拟器验证发布可读取和失败行删除 |
| 窄横屏固定 286 dp 控制行超出右栏，“取消”被裁掉 | 按可用宽度调整按钮与间距，极窄栏改纵排，保留至少 48 dp 的宽度 | 原有横屏测试首先真实失败；修复后验证三按钮可见及暂停、跳过、取消确认交互 |

最初新增的 6 项计时/音频测试均在原实现上失败；修复后全部通过。并发回归还捕获了同步关闭 Channel 可能重入旧流的问题，最终实现先完成状态切换，并识别关闭结果退出，避免持锁唤醒造成忙循环。

## 性能测量

使用本机 OpenJDK 17.0.21 / macOS aarch64，固定 256 MB JVM 堆，5 批预热、9 批采样，报告中位数。ThreadMXBean 记录当前线程分配字节；JFR 采集执行栈、对象分配采样与 GC。默认计划每批 100,000 次，1,700 动作压力计划每批 1,000 次；lookup 每批 500,000 次。

| 路径 | 修改前 ns/op | 修改后 ns/op | 修改前 B/op | 修改后 B/op |
|---|---:|---:|---:|---:|
| 17 动作总时长 | 349.47 | 22.73 | 1,504 | 0 |
| 1,700 动作压力总时长 | 35,942.08 | 1,708.58 | 149,640 | 0 |

优化范围仅为 `totalDurationSec`：直接累计时长，避免仅为求和构建 TimelineSegment 列表；与 buildSchedule 共用休息规则，并以固定种子生成 500 组空、短、重排、跨 Block、可变时长计划验证相等。skip 直接使用当前片段 endSec，删除对后续片段的线性扫描。

JFR 修改前采到 64 个执行样本及 8,036 个分配样本，其首个项目栈帧位于 `WorkoutTiming.buildSchedule`。这些是采样事件数，不能当作总分配对象数。修改前和优化后各自的 9 批原始数据见 [baseline.json](performance/2026-12-15/baseline.json) 与 [after.json](performance/2026-12-15/after.json)。在同一 JVM 中先后运行旧、新算法的配对对照见 [paired.json](performance/2026-12-15/paired.json)，上表使用同进程中位数，减少不同进程 JIT 热身差异；对应 JFR 记录见 [paired-profile.jfr](performance/2026-12-15/paired-profile.jfr)。

最终基准另外保留了“先构建调度表再取末段”的参考实现，支持在同一 JVM 中与直接累计作对照，数据见 [paired.json](performance/2026-12-15/paired.json)。基准为显式运行任务，不给 CI 加入易抖动的时间门禁，也不随 APK 打包。

这些是宿主 JVM 微基准，受 JIT、逃逸分析和机器负载影响，不能外推为 Android ART、首屏、帧率、耗电或整机的同比提升。lookup 保持原有 O(1) 秒级表；其约 6 ns/op 的绝对耗时仅作为测量参照，不声称有优化收益。暂停无周期 timeout 的测试证明定时任务消除，尚未测量真机功耗。

```bash
cd INCITUS-Android
./gradlew --no-daemon benchmarkWorkout
# 输出：app/build/reports/benchmarks/results.json 与 profile.jfr
# 自定义结果目录：-PbenchmarkOutputDir=/tmp/incitus-benchmark
# 在 JDK Mission Control 打开 profile.jfr，或使用：
jfr print --events jdk.ExecutionSample,jdk.ObjectAllocationSample app/build/reports/benchmarks/profile.jfr
```

## 构建与验证

- 修改前基线：80 个 JVM 测试通过，Lint 0 error，Debug / Release 构建通过。
- 修改后：99 个 JVM 测试通过；没有失败、错误或跳过。
- 仪器化：21 个测试通过（5 个 Room/Schema、11 个 Compose UI、5 个分享存储），没有跳过；设备为现有 API 37 模拟器 `Medium_Phone_API_37.0`，无界面运行。
- Lint：0 error、17 条原有 warning（OldTargetApi 与 GradleDependency）；未增加屏蔽项。
- Debug / Release 编译、R8 和资源压缩通过；没有升级或增加依赖。
- `git diff --check` 通过；数据库 schema v1 文件未修改。

```bash
cd INCITUS-Android
./gradlew --offline --no-daemon testDebugUnitTest lintDebug assembleDebug assembleRelease connectedDebugAndroidTest benchmarkWorkout
```

正式测试结果由 `app/build/test-results/testDebugUnitTest/`、`app/build/outputs/androidTest-results/connected/` 与 `app/build/reports/` 提供。仪器化测试会临时创建分享图片并在结束时删除本次生成的行与文件。

## 架构取舍

1. 保留单模块、手工依赖容器和单 ViewModel；增加内部构造注入用于测试实际协调代码，不引入 DI 框架或新的层次。
2. 数据一致性由单条 SQL 自身保证，移除生产与测试必须分别正确注入事务的复杂度；保留 repository 接口和未知 ID 更新无操作的兼容行为。
3. 继续用 O(1) lookup；默认 785 个 Int 的有效载荷约 3.1 KB，当前没有证据支持更换算法或拆分模块。
4. 已完成写入与可取消 UI 发布分别处理。文件写入统一最小的成功/失败回收契约，Android 端负责 URI、权限与目录语义。
5. 删除项均有调用关系依据：计划 DAO 的旧两步更新仅由原 repository 使用，事务注入仅由容器与相关测试使用；未删除资源、实体、历史库表或未理解的业务代码。

## 未完成与已知风险

- API 26/28 的旧相册权限分支未在本轮设备实测；API 34 CI 未在本地重新执行。需补真实手机上的蓝牙、扬声器、震动、锁屏/Doze、OEM 后台策略和系统分享面板回归。
- 本轮未做依赖 CVE 数据库核查或全面供应链审计；17 条依赖/target 警告仍需独立升级、兼容测试后处理。
- 训练所有权仍在 ViewModel，前台服务通过进程内桥接收状态；进程死亡不恢复会话，唤醒锁有固定超时。长暂停和平台服务政策仍需专项验证。
- 历史落库失败仍记录日志并允许生成分享卡，保留原行为；后续应设计用户可见错误、重试和持久化幂等标识，避免直接追加重试产生重复记录。
- 计划/历史观察流目前错误后只记录日志；大历史量也仍全量查询。尚无代表数据集的设备 Profiling，不据此宣称已解决数据库扩展性问题。
