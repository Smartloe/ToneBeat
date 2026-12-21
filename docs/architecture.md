# 架构与取舍

## 状态机与计时

`TrainingEngine` 是纯 reducer：输入只有 `Start / AdvanceTo / Cancel`，输出新状态和一次性 Effect。`TrainingSessionDriver` 只启动一个协程，用 `select` 在控制指令和下一阶段截止时间之间等待；到点后用单调时钟一次性补齐所有跨过的边界。

阶段完全按时间自动推进：`CONTRACT → HOLD → RELAX → 下一次 CONTRACT`，最后一组 `RELAX` 结束后进入 `COMPLETE` 并产生唯一一次 `Completed`。应用不判断“做得对不对”，也没有按住/松开手势或达标率；一组是否记录只取决于是否走完全部阶段。每个阶段切换发出一次 `PhaseCue` 用于触感/提示音；一次补齐跨多个阶段时只保留最后一个提示，避免卡顿后连发。

计时权威只在引擎/驱动。界面用 `withFrameNanos` 读取同一个 `MonotonicClock` 和阶段截止时间绘制进度；一次卡顿不会让画面反向决定阶段。

## 取消策略

- Activity `onStop` 且不是配置变更 → `onHostStop()` 取消活动会话。
- 请求 “结束”、系统返回键、离开训练路由 → 取消；完成后“回到首页”也走取消重置。
- `ViewModel.onCleared` 关闭驱动通道并释放 `SoundPool`。
- 不做进程死亡恢复，不做后台前台服务；不产生后台声音或震动。

## 跟练交互

训练页不需要触屏：用户跟着圆环、震动和提示音做动作，页面只有“结束”按钮和系统返回键用于中途退出。卡片不再挂任何 pointerInput，避免与系统手势冲突。待机页的“开始”圆环与按钮都可以启动；设置尚未读完时的启动点击会被记住，加载完成后按保存的预设开始。“失焦/退后台/锁屏即取消”的策略保持不变，避免用户在看不见或听不到提示时继续计时。

## 动画与反馈

- 圆环：中心是柔和径向渐变的“呼吸光晕”，`CONTRACT` 时半径 0.94→0.70，`HOLD` 停在 0.70，`RELAX` 从 0.70 展开回 0.94；外圈进度弧显示当前阶段剩余时间。阶段文字与秒数只做 0.94→1.0 的同步缩放（约 6%），保持居中、不裁切；系统关闭动画时使用各阶段静态半径 + 文字倒计时。
- 进度写入 `MutableFloatState`，只在 Canvas 的绘制阶段读取，不驱动整页重组；系统关闭动画时使用各阶段静态半径 + 文字倒计时。
- 触感/提示音由 `ToneBeatViewModel` 消费引擎 Effect 时调用；绝不在 Composable 中触发。
- 震动使用 `USAGE_TOUCH` 普通触感用途，不申请闹钟用途，不绕过系统策略；提示音与背景音乐使用 `USAGE_MEDIA`（媒体音量通道，不受系统触摸音开关影响），默认关闭，打开开关时会立即播放一声试听。
- 配乐 `program_music.m4a` 为 58 秒文件，`MediaPlayer` 在会话 active 时从头循环播放（87 秒会话会在 58 秒处重播），完成/取消/退后台停止；提示音由 `SoundPool` 叠加，默认关闭，打开开关时立即试听一声。

## 混合节奏单轨流程

- 单一 `TrainingPrograms.Default` 显式保存 50 个 `TrainingRep(kind, liftMs, releaseMs)`：五个 10 次循环（每轮 17.4 秒）交替排列快收 25 次（400ms + 800ms = 1200ms）、中等 15 次（800ms + 1000ms = 1800ms）、长保持 10 次（1500ms + 1500ms = 3000ms），共 50 次 / 87 秒。三类滑块混合出现，不再分成三段。阶段/次数由引擎时间推进，无触屏判定。
- `TrainingEngine` 每次按 `program.cursorFor(globalRep)` 取当前 `kind` 与升降时长，`TrainingState` 只保留 `globalRep`，不再有阶段索引；`TrainingSessionDriver` 仍以单调时钟单协程推进。
- `ToneBeatViewModel.startTraining()` 先进入 3 秒本地倒计时状态（`countdown=3→2→1`），再调用 `driver.start(program)`；取消/退后台/失焦会取消倒计时且不开始。倒计时不属于打卡时长。
- `TrainingPhase`: `IDLE / LIFT / RELEASE / COMPLETE`。每次阶段切换产生 `PhaseCue`，`LIFT` 与 `RELEASE` 分别触发提示音与震动；整轮完成产生唯一 `Completed(totalReps=50, durationMs=87000)` 并按既有 `sessionId` 幂等记录一组 / 50 次 / 87 秒。
- 界面：`FallingNoteChart` 是 `:core:rhythm` 的纯逻辑排程，为每个 `TrainingRep` 生成一个方块（共 50 个）：`hitAtMs` 对齐 `LIFT` 起点，`durationMs = liftMs`，所有方块统一 68dp 宽（与快收短方块一致），仅高度随时长变化。`FallingRhythmStage` 用帧回调读取同一单调时钟按 100dp/s 绘制 AXIS 工业纸感画面：基准线位于画布高度 68%，中央单轴细线、左侧 +1s..+4s 刻度；方块沿轴下落并在基准线硬裁切，未激活为墨色、激活期间变橙并显示剩余秒数；机械夹钳 `[ ]` 在收紧期间插值收拢到方块宽度，放松期间张开到 144dp；基准线下方 34dp 绘制细进度条。放松阶段无方块，因此每个收紧提示都对应一个到线方块。借鉴 K-FLOW 原型叠加纸感橙色特效：命中瞬间两层椭圆涟漪与 6 个方形粒子（420ms）、放松时基线短刻度扩散（280ms）、收紧期间 7 个上升火花、方块内部向上扫光（长保持叠加双相位正弦流动波形）、快/中激活块中心菱形与基线接触色条、描边剩余秒数标签；全部为无状态帧计算，不参与判定，系统关闭动画时冻结为静态画面。画面不接收触控、不计分。
- 配色与形状为 AXIS 工业纸感主题：背景 `#F2F1EC`、表面 `#E5E3DC`、墨色 `#18181A`、次级文字 `#6E6C66`、细线 `#D8D6CE`，画面激活块/夹钳/主按钮使用单一橙色 `#FF4D00`（Material primary 采用可读性更好的 `#B83800` 供文字控件使用）；所有圆角为 0、无阴影/发光，字体仅 Normal(400) 与 SemiBold(600)，数字/标签使用等宽字体；状态栏与导航栏为深色图标，夜间模式资源也固定纸感浅色。首页为等宽大号 `50` 与三行滑块规格；练习页头部显示大号等宽剩余时长、`REP xx / 50` 与状态徽章（聚力 · 快收/收紧/保持 或 舒缓 · 放松），底部为三格滑块标识与 `结束 / END` 控制条。
- 配乐 `program_music.m4a` 58 秒随会话循环播放并在完成/取消/退后台停止；每个阶段边界仍由 `PhaseCue` 触发震动与提示音（`SoundPool`，默认关闭）。

## 数据

两个独立 typed DataStore + kotlinx.serialization JSON：

```text
settings.json  SettingsV1(schemaVersion=1, soundEnabled=false, hapticsEnabled=true,
                          reminderEnabled=false, reminderMinuteOfDay=1200, presetId="beginner",
                          trainingMode="follow")  // legacy fields kept for compatibility
stats.json     StatsV1(schemaVersion=1, lastRecordedSessionId="",
                      days[{date, sessions, reps, durationMs}])
```

- 未知字段忽略、缺省字段取默认值；未来 `schemaVersion` 拒绝写入，防降级覆盖；损坏文件回退默认值。
- 保留最近 365 天；`recordCompleted` 按 `sessionId` 幂等，按完成日本地日期归档；写失败保留队列并允许重试。
- 连续天数从今天向前算；今天还没练时从昨天起算，断一天清零。

## 提醒

`ReminderScheduler` 只在开关为开且通知权限已授予时入队唯一的 24 小时周期任务，初始延迟算到下一个本地设定时间。应用启动只做权限回收校对，不重排已开启的排程，避免每次打开 App 把提醒往后推。改时间或重新开启时用 `REPLACE` 重排。通知文案保持中性。

## 应用更新（GitHub Releases）

- 启动时由 `ToneBeatViewModel` 自动检查一次；设置页可手动重查。主路径 `ManifestReleaseSource` 读取 `https://github.com/Smartloe/ToneBeat/releases/latest/download/latest.json`（最新**正式** Release 的固定名称资产），不调用 REST API，避免运营商共享出口触发未登录 60 次/小时限流；失败时 `FallbackReleaseSource` 再尝试 `GithubReleaseClient` 的 Releases API。两条路径都只接受 GitHub HTTPS 域名。
- 版本比较只取 `x.y.z` 数值，`v0.1.4-mvp > 0.1.3` 才提示；后缀不参与排序。
- 下载到 `cache/updates/ToneBeat-<tag>.apk`，先写 `.part`，校验 `size` 与 `sha256`（manifest 必填；API 路径使用 Release 的 digest，若有）后原子改名；失败删除临时文件。
- 更新弹窗用轻量 Markdown 渲染器显示 Release 说明（标题、列表、粗体、斜体、行内代码、链接文本、代码块），不再直接显示 `###`、`**` 原文；内容超出高度时可滚动。
- 安装通过 `FileProvider` 暴露缓存目录、`ACTION_VIEW` + `application/vnd.android.package-archive` 交给系统安装器；首次需要用户到系统设置允许“安装未知应用”。不会尝试静默安装或绕过系统确认。
- 签名：Android 覆盖安装要求新旧 APK 证书一致，因此后续版本必须用同一签名密钥构建；换签名需用户卸载重装。
- 隐私边界：网络仅用于更新检查与下载；DataStore 中的练习数据不上传，也不引入统计/广告/崩溃上报 SDK。

## 备选方案与代价

- **Proto DataStore / Room**：结构更强/查询更强，但 MVP 只有两个小文档，JSON schema 版本足以覆盖，避免 protoc 构建链；若增加逐次历史再迁移 Room。
- **AlarmManager 精确提醒**：需要精确闹钟权限且更费电，提醒场景不需要，选择 WorkManager 的近似送达。
- **前台服务保持训练**：可后台继续，但需要常驻通知并带来后台提示风险和更多权限；MVP 明确退后台取消。
- **Hilt**：模块少、依赖简单，手动容器足够，少两个构建插件。
