# 发布检查清单

按顺序完成即可从本地工程变成一个可公开下载的 GitHub 仓库。

## 1. 做决定

- [ ] 确认许可证。当前默认是 MIT；如果要用 Apache-2.0 / GPL-3.0 或保留所有权利，请先替换 `LICENSE`，并同步修改 README 徽章和许可证说明。
- [ ] 确认版权署名。`LICENSE` 现在写的是 “SleepPause contributors”；可以改成你的名字或 GitHub ID。
- [ ] 确认仓库名（本工程暂用 `sleep-pause`）。如果改名，README 和文档中的“睡眠定时”不受影响。
- [ ] 决定是否公开源码，还是先私有仓库试用。

## 2. 提交到 GitHub

- [ ] 设置 Git 身份：
  ```bash
  git config user.name "你的名字"
  git config user.email "你的 GitHub 邮箱"
  ```
- [ ] 在 GitHub 新建空仓库 `sleep-pause`（不要勾选 README、.gitignore、License，避免冲突）。
- [ ] 推送本地仓库：
  ```bash
  git branch -M main
  git remote add origin https://github.com/<你的账号>/sleep-pause.git
  git push -u origin main
  ```
- [ ] 在仓库 About 中填写简介，主题建议：`android`、`kotlin`、`jetpack-compose`、`sleep-timer`、`media`、`privacy`。
- [ ] 可选：开启 Discussions、Wiki、Sponsors。

## 3. 验证自动构建

- [ ] 推送后进入 Actions，确认 `Android CI` 成功。
- [ ] 下载 `sleep-pause-debug` artifact，装到真机做一次冒烟测试。

## 4. 准备正式签名

- [ ] 生成发布密钥库（Android Studio → Build → Generate Signed Bundle / APK，或用 README 里的 `keytool` 命令）。
- [ ] 把 `.jks` 和密码保存到密码管理器；**不要**提交进仓库或聊天工具。
- [ ] 在 GitHub 仓库 Settings → Secrets and variables → Actions 添加：
  - `ANDROID_KEYSTORE_BASE64`：`base64 -i release.jks` 的结果（macOS 可先 `base64 -i release.jks | pbcopy`）
  - `ANDROID_KEYSTORE_PASSWORD`
  - `ANDROID_KEY_ALIAS`
  - `ANDROID_KEY_PASSWORD`
- [ ] 本地或用 Actions 构建 signed release，确认 `app/build/outputs/apk/release/app-release.apk` 存在。
- [ ] 用 `apksigner verify --print-certs app-release.apk` 核对签名证书是新的发布证书，而不是 Android Debug。

## 5. 真机验收

- [ ] 全新安装，确认首次启动会依次请求通知权限。
- [ ] 首页四项权限状态与系统设置一致；点击“去授权/去设置”都能进入对应页面。
- [ ] 授予通知使用权后，用音乐 App 播放并点击“立即测试暂停”，确认“最近一次执行”显示媒体会话暂停。
- [ ] 测试微信小程序、至少一个视频 App 和一个音乐 App。
- [ ] 测试关闭“兜底静音”时，播放器忽略暂停的情况下报告为“无法确认是否停止”。
- [ ] 测试开启“兜底静音”时，播放器忽略暂停后媒体音量变为 0，通知出现“恢复音量”，点击可恢复原音量。
- [ ] 测试定时开始、取消、倒计时、到点执行。
- [ ] 测试智能模式：到点后屏幕亮着时等待，熄屏后执行；屏幕一直亮着时到达最长等待时间后执行。
- [ ] 测试重启手机后定时是否仍然存在（未到期时）。
- [ ] 测试 Android 13+ 拒绝通知权限时的界面提示。
- [ ] 记录测试机型和系统版本，必要时在 README 的已知限制中补充。

## 6. 发布

- [ ] 更新 `app/build.gradle.kts` 中的 `versionCode` / `versionName`。
- [ ] 更新 `CHANGELOG.md`。
- [ ] 提交并推送：
  ```bash
  git add -A
  git commit -m "chore: release v1.0.0"
  git tag v1.0.0
  git push origin main
  git push origin v1.0.0
  ```
- [ ] 确认 `Release` workflow 成功，GitHub Releases 页面出现带 APK 的发布。
- [ ] 下载 release APK，再次在真机安装确认。
- [ ] 可选：补充应用截图到 `docs/images/` 并更新 README。

## 7. 发布后

- [ ] 检查仓库根目录没有 `local.properties`、`.jks`、密码或构建产物。
- [ ] 确认 Release 附件的 SHA-256，并把它写进 release notes（可选）。
- [ ] 把原版调试包从本地 `/tmp` 或下载目录清理掉，避免误装。
- [ ] 给仓库加 topic，方便别人搜索到。
