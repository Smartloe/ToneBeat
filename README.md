# 节拍提拉（ToneBeat）

一个原生 Android 的两分钟节拍练习应用：跟着圆环收紧、保持、放松。不需要账号，练习数据只保存在本机；只有检查/下载 GitHub Releases 更新时会访问网络。

> 本应用仅提供节奏提示和本地练习记录，不构成医疗建议。如有不适，请停止并咨询专业人员。

## 当前 MVP 功能

- 混合节奏 50 次 / 约 87 秒（1 分 27 秒）：快收 25 次（400ms 收紧 + 800ms 放松 = 1.2s）、中等 15 次（800ms + 1000ms = 1.8s）、长保持 10 次（1500ms + 1500ms = 3.0s）三类滑块交替排列；开始前 3-2-1 倒计时，无需触屏
- 单轴下落方块（AXIS 工业风）：每个收紧节拍一个直角方块（下落方块统一为 68dp 宽，仅高度随收紧时长变化）沿中央细轴下落，到基准线硬裁切；到线期间变橙并提示收紧，两侧机械夹钳同步夹紧；命中时扩散涟漪与方形粒子、收紧期间上升火花/内部扫光与长保持流动波形；放松阶段无方块、夹钳张开
- 工业纸感浅色界面（参考 AXIS + K-FLOW 特效）：纸感底 `#F2F1EC`、墨色 `#18181A`、细线 `#D8D6CE`、单一橙色强调 `#FF4D00`；零圆角、零阴影/发光、仅 400/600 两种字重；顶部大号等宽剩余时长 + 次数/状态徽章，底部三格滑块图例与结束条；系统关闭动画时退化为静态画面
- 本地打卡：今日完成组数、连续天数、今日次数、用时、最近 7 天；完成一组自动记录，取消或中途退出不记
- 震动默认开启；58 秒配乐循环播放（长于配乐的会话继续循环）与阶段提示音默认关闭，打开声音会在设置页试听；阶段切换触发震动/提示音
- 每日本地提醒（WorkManager，非精确时间），Android 13+ 按需请求通知权限
- 应用内更新：启动时读取最新 Release 的静态 `latest.json` 清单（不走有 IP 限额的 GitHub API）；确认说明后下载，交给系统安装器，需用户允许“安装未知应用”（Android 不允许应用静默安装 APK）。更新说明支持标题、列表、粗体、行内代码等基础 Markdown 排版。
- 点“开始练习”后先 3-2-1 倒计时（可取消），倒计时结束自动开始；练习中只有“结束”/返回可中断；退后台、锁屏、失焦会取消且不记打卡

明确不做：账号、云同步、社交、排行榜、付费、广告、医疗诊断或疗效结论、Health Connect、后台前台服务。

## 技术栈

Kotlin 2.1.21 · Jetpack Compose + Material 3 · Coroutines/StateFlow · typed DataStore（带版本 JSON schema）· WorkManager · Gradle 8.11.1 / AGP 8.10.1 / JDK 17 / compileSdk 36 / minSdk 26
图标使用 Material Icons 标准矢量路径（`res/drawable`）。

```text
:app                 入口、导航、主题、手动 DI、Manifest
:feature:training    Compose 页面、ViewModel、单轨下落音符、触感/提示音实现
:core:data           settings.json / stats.json DataStore、统计、提醒调度、GitHub Releases 更新检查/下载
:core:rhythm         纯 Kotlin 状态机、驱动、时钟/触感端口（无 Android 依赖）
```

设计取舍与验证策略见 `docs/architecture.md`；真机验收清单见 `docs/qa/mvp-checklist.md`；发布新版本见 `docs/release.md`。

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

- 设置存于 `files/tonebeat/settings.json`，统计存于 `files/tonebeat/stats.json`，均通过 typed DataStore 原子写入；练习数据不上传。
- `android:allowBackup="false"` 且 `data_extraction_rules.xml` 排除云备份与设备迁移。
- 网络仅用于更新：`github.com` 的 `/releases/latest/download/latest.json` 读取清单（主路径，无 API 限额）；失败时回退 `api.github.com`（仅兼容/兜底）；APK 下载走 `github.com` / `objects.githubusercontent.com` / `release-assets.githubusercontent.com` 等 GitHub HTTPS 域名。更新下载到应用缓存目录 `cache/updates`，通过 `FileProvider` 只读交给系统安装器；校验文件大小与 SHA-256，拒绝非白名单域名和 HTTP 重定向。
- 权限：`VIBRATE`、`POST_NOTIFICATIONS`（Android 13+ 按需）、`INTERNET`（仅更新）、`REQUEST_INSTALL_PACKAGES`（把更新 APK 交给系统安装器）；WorkManager 合并 `WAKE_LOCK`、`RECEIVE_BOOT_COMPLETED`、`ACCESS_NETWORK_STATE`，其 `FOREGROUND_SERVICE` 声明已显式移除。无精确闹钟、相机、麦克风或健康数据权限。
- 统计以 `sessionId` 幂等；同一组完成只记一次；取消或未完成不记。

## 小红书小工具版

仓库内 `minitool/` 提供离线 H5 小工具版（无 Apple 开发者账号/签名过期问题），产物为 `dist/ToneBeat-minitool.zip`。功能包含 50 次混合节奏 / 约 87 秒、3-2-1 倒计时、AXIS 工业纸感界面与 K-FLOW 特效、本地统计/设置、配乐、震动（9.50+）、屏幕常亮（9.55+）、分享（9.53+）；后台每日提醒和线上排行榜受平台能力限制不包含。详见 [docs/minitool.md](docs/minitool.md)。

## 已知限制（MVP）

- 只有本地存储与单机记录；没有账号、同步、导出或跨设备迁移。
- 提醒使用 WorkManager 周期任务，可能受 Doze/厂商省电策略延后；不申请精确闹钟。
- 时区或系统时间被手动修改后，提醒可能偏点；重新保存提醒时间会重排。
- 训练不会在后台继续：退后台、锁屏或切换应用会取消本次训练，不记打卡。
- 自动更新不是静默安装：Android 要求用户在系统弹窗确认；首次从旧版升级到带更新器的版本需手动安装一次，之后版本才会在应用内提示。
- 应用内更新要求新旧 APK 使用同一签名证书；自动构建发布必须使用固定签名密钥，否则系统会拒绝覆盖安装。
- 更新检查优先读取 GitHub 最新正式 Release 的 `latest.json` 资产，不再受未登录 API 每小时 60 次限制；仍需设备能访问 `github.com` 与 GitHub 下载域名，离线时只在设置页显示“检查失败”，不影响训练和本地数据。
- 未上架应用商店；无障碍仅提供语义标签，训练页的自动提示尚无语音播报替代。
