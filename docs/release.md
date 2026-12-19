# 发布与更新流程

应用内更新通过 GitHub Releases 工作：应用启动时读取最新正式 Release 的 `latest.json` 资产，发现 `x.y.z` 更高的版本后提示用户下载 APK，再交给系统安装器。失败时回退 GitHub Releases API（可能有 IP 限流）。

## 自动发布（推荐）

`.github/workflows/release.yml` 在推送 `v*` tag 时自动执行：校验 tag 与 `versionName` 一致 → 解码签名 keystore → 跑单测/Lint → 构建签名 `app-release.apk` → 生成 `latest.json`（版本、tag、说明、APK 地址、大小、SHA-256）→ 创建/更新正式 GitHub Release 并上传 APK 与 `latest.json`。

### 一次性配置仓库 Secrets

需要 4 个 Repository secrets（Settings → Secrets and variables → Actions）：

| Secret | 值 |
|---|---|
| `KEYSTORE_BASE64` | keystore 文件 base64：`base64 < ~/.android/debug.keystore` |
| `KEYSTORE_PASSWORD` | keystore 密码（本机 debug keystore 为 `android`） |
| `KEY_ALIAS` | 别名（本机 debug keystore 为 `androiddebugkey`） |
| `KEY_PASSWORD` | 密钥密码（本机 debug keystore 为 `android`） |

也可以用 `gh` 在本机直接写入，密钥不会出现在聊天或日志里：

```bash
base64 < ~/.android/debug.keystore | tr -d '\n' | gh secret set KEYSTORE_BASE64
printf '%s' 'android' | gh secret set KEYSTORE_PASSWORD
printf '%s' 'androiddebugkey' | gh secret set KEY_ALIAS
printf '%s' 'android' | gh secret set KEY_PASSWORD
```

**签名必须与已安装版本一致**：当前 `0.1.11` 使用本机 `~/.android/debug.keystore`（证书 SHA-256 `984d4db2...dfaf7ae`）。把同一文件配成 secrets 后，Actions 构建的包可直接覆盖 `0.1.11` 及之后的本机发布包。若改用全新正式 keystore，签名会变化，所有已安装设备都需要卸载重装一次（本地记录会丢失），之后保持新密钥不变即可。不要把 keystore 提交到仓库或发到聊天里。

### 日常发版

1. 修改 `app/build.gradle.kts`：`versionCode` +1，`versionName` 改为新版本（例如 `0.1.12`）。
2. 提交并合并到 `main`。
3. 在仓库新增 `release-notes/v0.1.12-mvp.md`（tag 同名文件，基础 Markdown，会同时用于 GitHub Release 说明与 `latest.json` 的 `notes`）。
4. 在 `main` 上创建 tag 并推送：

   ```bash
   git tag -a v0.1.12-mvp -m "Release 0.1.12"
   git push origin v0.1.12-mvp
   ```

   更新说明优先取 `release-notes/<tag>.md`；没有该文件时回退到 tag 注释。建议始终提供说明文件，避免显示成 commit message。

5. 等待 `Release APK` workflow 完成；它会自动创建正式 Release（APK + `latest.json`）。

## 手动发布（备用）

## 发布一个新版本

1. 修改 `app/build.gradle.kts`：
   - `versionCode` 加 1
   - `versionName` 改为新的 `x.y.z`（例如 `0.1.2`）
2. 构建并执行门禁：

   ```bash
   ./gradlew testDebugUnitTest lintDebug assembleDebug
   ```

3. **必须用与已安装版本相同的签名密钥构建**，否则系统会拒绝覆盖安装。当前 debug 构建沿用本机 `~/.android/debug.keystore`；如果换机器或改用 GitHub Actions 构建，需要配置固定 keystore，不能使用 CI 每次随机生成的 debug key。
4. 计算 APK 大小与 SHA-256，在 Release 中额外上传固定名称 **`latest.json`**（必须是**正式 Release，不要勾选 prerelease**，否则 `/releases/latest/` 不会指向它）：

   ```json
   {
     "version": "0.1.5",
     "tag": "v0.1.5-mvp",
     "notes": "### 更新内容\n- 修复...",
     "apkUrl": "https://github.com/Smartloe/ToneBeat/releases/download/v0.1.5-mvp/ToneBeat-0.1.5-mvp-debug.apk",
     "size": 12345678,
     "sha256": "<64位小写 SHA-256>"
   }
   ```

   `notes` 支持基础 Markdown（标题、列表、粗体、斜体、行内代码、链接文本、代码块），应用弹窗会排版显示。
5. 以 `v<versionName>-mvp` 为 tag 创建 GitHub Release（正式版，不勾 prerelease）：
   - 上传 APK 附件；命名为 `ToneBeat-<versionName>-mvp-debug.apk`
   - 上传 `latest.json`
   - 在 Release 说明写更新内容
6. 用旧版本设备验证：自动检查出现新版本 → 下载 → 允许未知来源 → 系统安装 → 数据保留。

## 签名一致性检查

```bash
apksigner verify --print-certs app/build/outputs/apk/debug/app-debug.apk
```

新旧 APK 的证书 SHA-256 必须一致。GitHub UI 上的 Release 附件不会改变 APK 签名；本地构建请保留同一 `~/.android/debug.keystore`。

## 已知限制

- 第一次从没有更新器的旧版本升级，需要手动安装一次带更新器的 APK；之后才会在应用内提示更新。
- Android 不允许应用静默安装 APK，用户每次都需要在系统安装界面确认。
- 主路径不调用 GitHub API，因此没有 60 次/小时的未登录 API 限额；仍需要设备能访问 `github.com` 以及 GitHub 的 release-assets/objects 下载域名。API 仅作为清单读取失败时的回退，仍可能被运营商共享出口限流。
- `latest.json` 必须随新 Release 一起更新，且该 Release 必须是正式版（非 prerelease）；`/releases/latest/download/latest.json` 永远指向最新的正式 Release。
- Release 不提供 `digest` 时只校验文件大小；如果 API 返回 `sha256:` digest，则额外校验 SHA-256。
