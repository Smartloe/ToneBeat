# 节拍提拉（ToneBeat）

一个原生 Android 的两分钟节拍练习应用：跟着圆环收紧、保持、放松。数据只保存在本机，不需要账号，不联网。

> 本应用仅提供节奏提示和本地练习记录，不构成医疗建议。如有不适，请停止并咨询专业人员。

## 当前 MVP 功能

- 新手节奏：收缩 3 秒 / 保持 3 秒 / 放松 6 秒，10 次 1 组
- 进阶节奏：收缩 4 秒 / 保持 4 秒 / 放松 8 秒，10 次 1 组
- 状态机：待机 → 收缩 → 保持 → 放松 → 下一次 → 完成；取消、退后台、锁屏回到待机
- 手势跟随：收缩阶段按住、保持阶段不松开、放松阶段松开记“达标”；快速点击、提前松开、系统取消记为未达标，训练继续
- 圆环动画与文字、秒数同步；系统关闭动画时退化为静态图形 + 文字倒计时
- 本地打卡：今日完成组数、连续天数、今日达标次数、最近 7 天
- 震动默认开启，提示音默认静音；两项都可独立关闭
- 每日本地提醒（WorkManager，非精确时间），Android 13+ 按需请求通知权限

明确不做：账号、云同步、社交、排行榜、付费、广告、医疗诊断或疗效结论、Health Connect、后台前台服务。

## 技术栈

Kotlin 2.1.21 · Jetpack Compose + Material 3 · Coroutines/StateFlow · typed DataStore（带版本 JSON schema）· WorkManager · Gradle 8.11.1 / AGP 8.10.1 / JDK 17 / compileSdk 36 / minSdk 26

```text
:app                 入口、导航、主题、手动 DI、Manifest
:feature:training    Compose 页面、ViewModel、手势适配、触感/提示音实现
:core:data           settings.json / stats.json DataStore、统计、提醒调度
:core:rhythm         纯 Kotlin 状态机、驱动、时钟/触感端口（无 Android 依赖）
```

设计取舍与验证策略见 `docs/architecture.md`；真机验收清单见 `docs/qa/mvp-checklist.md`。

## 本地构建

需要 JDK 17 与 Android SDK（platform 36、build-tools 36.0.0）。`local.properties` 或 `ANDROID_HOME` 指向 SDK。

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。安装：

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

CI 在 `.github/workflows/android-ci.yml` 中执行同样的三条任务。Codex 评审由仓库安装的 GitHub App 触发；`AGENTS.md` 是评审规则。

## 数据与权限

- 设置存于 `files/tonebeat/settings.json`，统计存于 `files/tonebeat/stats.json`，均通过 typed DataStore 原子写入。
- `android:allowBackup="false"` 且 `data_extraction_rules.xml` 排除云备份与设备迁移；无 `INTERNET` 权限。
- 权限只主动申请 `VIBRATE`（普通权限）和 `POST_NOTIFICATIONS`（Android 13+，仅用户开启提醒时请求）。WorkManager 合并清单还会带入 `WAKE_LOCK`、`RECEIVE_BOOT_COMPLETED`、`ACCESS_NETWORK_STATE`（用于重启后恢复提醒与约束跟踪，不联网）；其 `FOREGROUND_SERVICE` 声明已在本应用 Manifest 中显式移除，APK 中不存在 `INTERNET` 和 `FOREGROUND_SERVICE`。
- 统计以 `sessionId` 幂等；同一组完成只记一次；取消或未完成不记。

## 已知限制（MVP）

- 只有本地存储与单机记录；没有账号、同步、导出或跨设备迁移。
- 提醒使用 WorkManager 周期任务，可能受 Doze/厂商省电策略延后；不申请精确闹钟。
- 时区或系统时间被手动修改后，提醒可能偏点；重新保存提醒时间会重排。
- 训练不会在后台继续：退后台、锁屏或切换应用会取消本次训练，不记打卡。
- 未上架应用商店；无障碍仅提供语义标签，长按跟随交互尚未提供替代操作。
