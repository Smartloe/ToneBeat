# 节拍提拉（ToneBeat）

一个原生 Android 的两分钟节拍练习应用：跟着圆环收紧、保持、放松。不需要账号，练习数据只保存在本机；只有检查/下载 GitHub Releases 更新时会访问网络。

> 本应用仅提供节奏提示和本地练习记录，不构成医疗建议。如有不适，请停止并咨询专业人员。

## 当前 MVP 功能

- 新手节奏：收缩 3 秒 / 保持 3 秒 / 放松 6 秒，10 次 1 组
- 进阶节奏：收缩 4 秒 / 保持 4 秒 / 放松 8 秒，10 次 1 组
- 状态机：待机 → 收缩 → 保持 → 放松 → 下一次 → 完成；取消、退后台、锁屏回到待机
- 自动跟练：阶段按时间自动推进（收紧 → 保持 → 放松循环），不需要按住或触碰屏幕；圆环、震动和提示音提示当前阶段
- 节奏落块模式（可选）：4 条轨道、每 0.5 秒（120 BPM）一个音符块，颜色与文字对应收紧/保持/放松；落在判定线附近点按对应轨道，按误差给 Perfect / Good，漏掉记 Miss，并显示连击与得分；得分只用于本组游戏反馈，不作为动作是否标准的判断，也不进健康统计
- 呼吸光晕圆环：收缩时柔光圆由舒展 0.94 收到 0.70，保持阶段维持，放松阶段重新展开到 0.94；外圈为当前阶段剩余时间弧；中心阶段文字与秒数随开合同步做 6% 缩放（不挤压、不遮挡）；系统关闭动画时退化为静态圆环 + 文字倒计时
- 本地打卡：今日完成组数、连续天数、今日次数、用时、最近 7 天；完成一组自动记录，取消或中途退出不记
- 震动默认开启，背景轻音乐与阶段提示音默认关闭；音乐按预设整轮循环（新手 12 秒、进阶 16 秒），收紧段递进脉冲、保持段稳定节拍、放松段下行舒缓，各段之间交叉淡入淡出，训练结束/取消自动停止
- 每日本地提醒（WorkManager，非精确时间），Android 13+ 按需请求通知权限
- 应用内更新：启动时读取最新 Release 的静态 `latest.json` 清单（不走有 IP 限额的 GitHub API）；确认说明后下载，交给系统安装器，需用户允许“安装未知应用”（Android 不允许应用静默安装 APK）。更新说明支持标题、列表、粗体、行内代码等基础 Markdown 排版。
- 待机页圆环本身可点击开始，开始按钮位于首屏卡片内；磁盘设置尚未读完时的点击会被记住，加载完成后按保存的预设启动

明确不做：账号、云同步、社交、排行榜、付费、广告、医疗诊断或疗效结论、Health Connect、后台前台服务。

## 技术栈

Kotlin 2.1.21 · Jetpack Compose + Material 3 · Coroutines/StateFlow · typed DataStore（带版本 JSON schema）· WorkManager · Gradle 8.11.1 / AGP 8.10.1 / JDK 17 / compileSdk 36 / minSdk 26

```text
:app                 入口、导航、主题、手动 DI、Manifest
:feature:training    Compose 页面、ViewModel、呼吸圆环、节奏落块板、触感/提示音实现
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

## 已知限制（MVP）

- 只有本地存储与单机记录；没有账号、同步、导出或跨设备迁移。
- 提醒使用 WorkManager 周期任务，可能受 Doze/厂商省电策略延后；不申请精确闹钟。
- 时区或系统时间被手动修改后，提醒可能偏点；重新保存提醒时间会重排。
- 训练不会在后台继续：退后台、锁屏或切换应用会取消本次训练，不记打卡。
- 自动更新不是静默安装：Android 要求用户在系统弹窗确认；首次从旧版升级到带更新器的版本需手动安装一次，之后版本才会在应用内提示。
- 应用内更新要求新旧 APK 使用同一签名证书；自动构建发布必须使用固定签名密钥，否则系统会拒绝覆盖安装。
- 更新检查优先读取 GitHub 最新正式 Release 的 `latest.json` 资产，不再受未登录 API 每小时 60 次限制；仍需设备能访问 `github.com` 与 GitHub 下载域名，离线时只在设置页显示“检查失败”，不影响训练和本地数据。
- 未上架应用商店；无障碍仅提供语义标签，训练页的自动提示尚无语音播报替代。
