# 发布与更新流程

应用内更新通过 GitHub Releases 工作：应用启动时读取 `Smartloe/ToneBeat` 的 Releases 列表，发现 `x.y.z` 更高的版本后提示用户下载 APK，再交给系统安装器。

## 发布一个新版本

1. 修改 `app/build.gradle.kts`：
   - `versionCode` 加 1
   - `versionName` 改为新的 `x.y.z`（例如 `0.1.2`）
2. 构建并执行门禁：

   ```bash
   ./gradlew testDebugUnitTest lintDebug assembleDebug
   ```

3. **必须用与已安装版本相同的签名密钥构建**，否则系统会拒绝覆盖安装。当前 debug 构建沿用本机 `~/.android/debug.keystore`；如果换机器或改用 GitHub Actions 构建，需要配置固定 keystore，不能使用 CI 每次随机生成的 debug key。
4. 以 `v<versionName>-mvp` 为 tag 创建 GitHub Release（预发布即可，更新器会读取 prerelease）：
   - 上传 APK 附件；建议命名为 `ToneBeat-<versionName>-mvp-debug.apk`
   - 在 Release 说明写更新内容（会显示在更新弹窗里）
5. 用旧版本设备验证：自动检查出现新版本 → 下载 → 允许未知来源 → 系统安装 → 数据保留。

## 签名一致性检查

```bash
apksigner verify --print-certs app/build/outputs/apk/debug/app-debug.apk
```

新旧 APK 的证书 SHA-256 必须一致。GitHub UI 上的 Release 附件不会改变 APK 签名；本地构建请保留同一 `~/.android/debug.keystore`。

## 已知限制

- 第一次从没有更新器的旧版本升级，需要手动安装一次带更新器的 APK；之后才会在应用内提示更新。
- Android 不允许应用静默安装 APK，用户每次都需要在系统安装界面确认。
- 未登录 GitHub API 限制为每小时 60 次检查/下载请求；应用只在启动和手动点击时检查。
- Release 不提供 `digest` 时只校验文件大小；如果 API 返回 `sha256:` digest，则额外校验 SHA-256。
