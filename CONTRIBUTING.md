# 贡献指南

感谢你愿意改进「睡眠定时」。

## 开始之前

- 先搜索已有的 Issue，避免重复。
- 如果是较大的新功能或行为变动，建议先开 Issue 讨论，再写代码。
- 请保持项目“本地运行、无网络权限、无遥测”的原则。引入网络请求、统计 SDK 或账号体系的改动不会被接受，除非经过明确讨论并同步更新隐私说明。

## 开发环境

- JDK 17
- Android SDK Platform 35、Build-Tools 35.0.0
- Android Studio（推荐）或命令行 Gradle Wrapper

```bash
./gradlew testDebugUnitTest assembleDebug
```

Debug APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。

## 代码约定

- 使用 Kotlin；UI 使用 Jetpack Compose + Material 3。
- 核心行为集中在 `core/`，服务在 `service/`，广播接收器在 `receiver/`，界面在 `ui/`。
- 目前界面文案是内联中文字符串。若你愿意，将文案迁移到 `res/values/strings.xml` 是一个很好的首个贡献。
- 修改停止逻辑时，请说明影响的是哪一级机制（媒体会话 / 音频焦点 / 兜底静音），以及是否覆盖了 `PauseReceiver` 的快速路径和 `SleepTimerService` 的完整路径。
- 不要把签名密钥、`local.properties`、`*.jks` 或任何密码提交进仓库。

## 提交 Pull Request

1. 从 `main` 创建分支。
2. 保持改动聚焦，附带必要的说明和测试。
3. 确认 `./gradlew testDebugUnitTest assembleDebug` 可以通过。
4. 如果改动涉及权限、后台策略或隐私行为，请同步更新 README、PRIVACY.md 和 CHANGELOG.md。
5. 在 PR 描述中说明：改了什么、为什么改、怎么验证。

## 报告问题

请尽量在 Issue 中提供：

- 手机型号、Android 版本、系统版本（例如 ColorOS 版本）；
- 正在播放的内容来自哪个 App（微信小程序、音乐 App、视频 App 等）；
- 是否已授予通知使用权、通知权限、精确闹钟、电池优化；
- 首页「最近一次执行」的完整文字；
- 复现步骤和你期望的结果。

请勿在 Issue 中粘贴任何敏感的个人信息。

## 行为准则

请保持尊重、就事论事。技术分歧可以讨论，人身攻击、骚扰或歧视性言论会被移除。
