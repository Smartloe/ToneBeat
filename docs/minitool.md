# 小红书小工具版（离线 H5）

`minitool/` 是 ToneBeat 的小红书小工具实现，使用离线 H5（`index.html` + 根目录 `style.css` / `app.js` + `audio/program_music.m4a` 包内配乐）实现，不联网、不上传练习数据。

> 注意：`assets/` 会被平台当作按需优化静态资源目录，入口 JS/CSS 必须放在 `assets/` 之外（否则已发布版本可能提示“资源下载失败”）；本工具体积很小，所有资源都随主包下发，不使用 `assets/`。

## 产物

构建好的 zip：`dist/ToneBeat-minitool.zip`

重新打包（必须进入 `minitool/` 压缩目录内容，保证 `index.html` 在 zip 根目录）：

```bash
cd minitool
zip -q -r ../dist/ToneBeat-minitool.zip . -x '*.DS_Store'
```

静态审计：

```bash
python3 ~/.claude/skills/minitool-zip-builder/scripts/audit_artifact.py ./minitool
python3 ~/.claude/skills/minitool-zip-builder/scripts/audit_artifact.py ./dist/ToneBeat-minitool.zip
```

## 功能范围

- 混合节奏 50 次 / 约 87 秒：快收 25 次（400ms 收紧 + 800ms 放松）、中等 15 次（800ms + 1000ms）、长保持 10 次（1500ms + 1500ms），固定顺序与 Android 版一致。
- 3-2-1 倒计时、自动推进、无需触屏；结束/取消不记记录；页面不可见（切后台/锁屏）自动取消当前会话，恢复后回到首页。
- AXIS 工业纸感界面 + K-FLOW 特效：单轴下落方块（统一 68px 宽，高度随时长变化）、到线变橙、夹钳夹紧、命中涟漪/粒子、上升火花、内部扫光、长保持流动波形。
- 本地统计：今日组数、今日次数、连续天数、最近 7 天；按日记录本地时间，最多保留 365 天。
- 本地设置：声音与配乐（默认关，58 秒配乐循环）、震动（默认开）、清除本地记录。
- 平台能力（均做能力/版本检测并静默降级）：
  - Storage 9.46+：`getStorage` / `setStorage`；旧于 9.46 的客户端才使用本地兼容路径；9.46+ 调用失败不切回浏览器存储，显示“记录保存失败 / 重试”。
  - `vibrateShort` 9.50+：收紧中/重、放松轻、完成重。
  - `setKeepScreenOn` 9.55+：倒计时与跟练期间常亮，结束/取消/页面隐藏时撤销。
  - `share({ type: "card" })` 9.53+：设置页“分享小工具”，仅方法存在且版本满足时显示。
- 明确不做：后台每日提醒（移动端容器不支持系统通知/推送）、排行榜（平台排行榜仍为内测，且与本地数据不上传约束冲突）、网络请求、账号、云同步和自更新。

## 上传前验证

本地 Chrome 冒烟测试只能排查脚本错误与布局问题，不能替代平台验收。上传前后必须：

1. 在小红书创作服务平台上传 `dist/ToneBeat-minitool.zip`，在平台模拟器完成完整 87 秒流程、取消、设置、记录、清除记录验证。
2. 用 Android 真机扫码验证（建议同时检查旧版 WebView 降级：无平台能力时仍能完成训练）。
3. 用 iOS 真机扫码验证（音频在用户点击后播放、震动/常亮能力按客户端版本降级）。
4. 送审前按平台要求填写类目与隐私说明；本工具不使用 `apiCloudStore` 授权，不上传昵称头像。

## 已知限制

- 小工具存储按工具隔离，清除缓存或删除小工具可能丢失记录；不保证永久保留。
- PC 模拟器 `setKeepScreenOn` 不实际保持常亮，真机验证以平台实际行为为准。
- 旧客户端（低于 9.50/9.55/9.53）无震动/常亮/分享，界面与训练流程不受影响。
