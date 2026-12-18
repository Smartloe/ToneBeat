# 架构与取舍

## 状态机与计时

`TrainingEngine` 是纯 reducer：输入是带时间戳的 `Start / AdvanceTo / PointerDown / PointerUp / PointerCancel / Cancel`，输出新状态和一次性 Effect。`TrainingSessionDriver` 只启动一个协程，用 `select` 在“下一条输入”和“下一阶段截止时间”之间等待；到点后用单调时钟一次性补齐所有跨过的边界。输入与边界进入同一串行队列，所以“到点”和“松开”在同一毫秒不会竞态。

一次达标的条件：本次 `CONTRACT` 内发生新的按下 → 一直按到 `HOLD` 结束 → 在 `RELAX` 结束前正常松开。系统取消指针不算有效松开；到下一次 `CONTRACT` 仍按着不算新一次按下。任何未达标都不中断训练。

计时权威只在引擎/驱动。界面用 `withFrameNanos` 读取同一个 `MonotonicClock` 和阶段截止时间绘制进度；一次卡顿不会让画面反向决定阶段。

## 取消策略

- Activity `onStop` 且不是配置变更 → `onHostStop()` 取消活动会话。
- 请求 “结束”、系统返回键、离开训练路由 → 取消；完成后“回到首页”也走取消重置。
- `ViewModel.onCleared` 关闭驱动通道并释放 `SoundPool`。
- 不做进程死亡恢复，不做后台前台服务；不产生后台声音或震动。

## 手势

活动训练页不使用 `combinedClickable`。跟随区域用 `awaitEachGesture` 在 Initial pass 取得首个按下点，`waitForUpOrCancellation` 等待抬起；只跟踪主指针。回调只上报 `Down / Up / Cancel`，时间戳由同一时钟在驱动侧打上。手势区域与“结束”按钮分离，并留出左右 24dp 供系统返回手势使用。

## 动画与反馈

- 圆环：收缩时半径 1.0→0.35，保持时固定在 0.35 并消耗外侧进度弧，放松时 0.35→1.0。
- 进度写入 `MutableFloatState`，只在 Canvas 的绘制阶段读取，不驱动整页重组。
- 触感/提示音由 `ToneBeatViewModel` 消费引擎 Effect 时调用；绝不在 Composable 中触发。
- 震动使用 `USAGE_TOUCH` 普通触感用途，不申请闹钟用途，不绕过系统策略；提示音使用 `USAGE_ASSISTANCE_SONIFICATION`，默认关闭。

## 数据

两个独立 typed DataStore + kotlinx.serialization JSON：

```text
settings.json  SettingsV1(schemaVersion=1, soundEnabled=false, hapticsEnabled=true,
                          reminderEnabled=false, reminderMinuteOfDay=1200, presetId="beginner")
stats.json     StatsV1(schemaVersion=1, lastRecordedSessionId="",
                      days[{date, sessions, reps, compliantReps, durationMs}])
```

- 未知字段忽略、缺省字段取默认值；未来 `schemaVersion` 拒绝写入，防降级覆盖；损坏文件回退默认值。
- 保留最近 365 天；`recordCompleted` 按 `sessionId` 幂等，按完成日本地日期归档；写失败保留队列并允许重试。
- 连续天数从今天向前算；今天还没练时从昨天起算，断一天清零。

## 提醒

`ReminderScheduler` 只在开关为开且通知权限已授予时入队唯一的 24 小时周期任务，初始延迟算到下一个本地设定时间。应用启动只做权限回收校对，不重排已开启的排程，避免每次打开 App 把提醒往后推。改时间或重新开启时用 `REPLACE` 重排。通知文案保持中性。

## 应用更新（GitHub Releases）

- 启动时由 `ToneBeatViewModel` 自动检查一次；设置页可手动重查。`GithubReleaseClient` 读取 `GET /repos/Smartloe/ToneBeat/releases?per_page=10`，跳过 draft 与没有 APK 的 Release，并包含 prerelease（MVP 走 prerelease 发布）。
- 版本比较只取 `x.y.z` 数值，`v0.1.2-mvp > 0.1.1` 才提示；后缀不参与排序。
- 下载到 `cache/updates/ToneBeat-<tag>.apk`，先写 `.part`，校验 `size` 与 Release 提供的 `sha256` digest 后原子改名；失败删除临时文件。
- 安装通过 `FileProvider` 暴露缓存目录、`ACTION_VIEW` + `application/vnd.android.package-archive` 交给系统安装器；首次需要用户到系统设置允许“安装未知应用”。不会尝试静默安装或绕过系统确认。
- 签名：Android 覆盖安装要求新旧 APK 证书一致，因此后续版本必须用同一签名密钥构建；换签名需用户卸载重装。
- 隐私边界：网络仅用于更新检查与下载；DataStore 中的练习数据不上传，也不引入统计/广告/崩溃上报 SDK。

## 备选方案与代价

- **Proto DataStore / Room**：结构更强/查询更强，但 MVP 只有两个小文档，JSON schema 版本足以覆盖，避免 protoc 构建链；若增加逐次历史再迁移 Room。
- **AlarmManager 精确提醒**：需要精确闹钟权限且更费电，提醒场景不需要，选择 WorkManager 的近似送达。
- **前台服务保持训练**：可后台继续，但需要常驻通知并带来后台提示风险和更多权限；MVP 明确退后台取消。
- **Hilt**：模块少、依赖简单，手动容器足够，少两个构建插件。
