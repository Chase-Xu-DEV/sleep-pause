# 项目来源、原始文件与修改记录

## 当前基线

2026-12-17 收到作者提供的原始 Android Studio 工程：

- 作者提供的源码工程目录：`SleepPause/`
- 源码压缩包：`SleepPause-源码.zip`（76,165 字节，由作者于 2026-12-17 提供）
  - SHA-256：`24140dff70b4121671214ecdf889f4577ab5ffc8744be5ac264021c28cee022e`
- 源码包内 `SleepPause.apk` 的 SHA-256 与之前分析的 `base.apk.1` **完全一致**。

当前仓库 `app/src/main/java` 以这份原始源码为基线，只做了少量明确记录在本文件中的修复与加固。
此前（2026-12-16）根据 APK 反编译重建的等价实现已被替换。

## 原始 APK（同一工程的编译产物）

| 项目 | 值 |
| --- | --- |
| 文件名 | `base.apk.1`（与源码包内的 `SleepPause.apk` 相同） |
| 文件大小 | 9,520,573 字节 |
| SHA-256 | `4508a9b83870329549e26195818e84fb21898040919e7059b8b33bef29e5d764` |
| 应用名 | 睡眠定时 |
| 包名 | `com.sleeppause.app` |
| versionName / versionCode | 1.0 / 1 |
| minSdk / targetSdk / compileSdk | 26 / 35 / 35 |
| 构建类型 | Debug（清单 `android:debuggable="true"`） |
| 网络权限 | 未申请 `INTERNET` |

### 签名信息

原始 APK 使用 Android Debug 证书：

- Subject / Issuer：`CN=Android Debug, O=Android, C=US`
- 证书 SHA-256：`88c27a9cde1fc5a67d599f42dc79b4f8f029717d66ee35defbd4cf7369ccc89e`

该证书由开发环境自动生成，不适合作为正式发布签名。正式版本需要维护者自己的密钥库。

## 原始组件

- `com.sleeppause.app.MainActivity`（Compose 入口）
- `com.sleeppause.app.service.SleepTimerService`（前台倒计时服务）
- `com.sleeppause.app.service.MediaNotificationListener`（通知监听服务，用于获取媒体会话）
- `com.sleeppause.app.receiver.PauseReceiver`（到点执行）
- `com.sleeppause.app.receiver.BootReceiver`（开机/应用更新后重新排程）
- 核心类：`AlarmScheduler`、`Notifier`、`PauseController`、`Prefs`

## 相对原始源码的修改

### 本次（2026-12-17）

| 文件 | 修改 |
| --- | --- |
| `ui/MainScreen.kt` | 增加 `timerEnd` 状态与 `SharedPreferences` 监听。原版在未运行时不会读取 `now`，点击开始后没有触发 Composable 重组，顶部倒计时保持旧状态。现在启动/取消、通知栏停止、到点清理和回到前台都会立即同步；同时用安全区 insets 包裹页面，电池按钮改为打开系统电池优化列表，“去授权”按钮始终可点，保活卡片改写为通用 Android 指引。 |
| `core/Prefs.kt` | 新增 `endWall`、`setDeadline()`、`clearTimer()` 和变更监听注册/注销接口；`tryClaim` 保留同步 `commit()`。 |
| `service/SleepTimerService.kt` | 启动时同时写入单调时钟和墙钟截止时间；清理时同时清空两者。 |
| `receiver/PauseReceiver.kt` | 结束时同时清理 `endWall` 并取消闹钟。 |
| `core/AlarmScheduler.kt`、`receiver/BootReceiver.kt` | 开机后按时钟重建单调时钟截止时间；必要时尝试拉起前台服务。 |
| `util/Util.kt` | `formatDuration` 使用 `Locale.ROOT`；电池优化打开系统列表；精确闹钟入口加 API 31 判断。 |
| `core/PauseController.kt` | 恢复音量仅在实际恢复成功时清空保存值。 |
| `MainActivity.kt` | 深色系统栏样式，`onNewIntent` 调用 `setIntent`。 |
| `core/Notifier.kt` | 使用应用自有通知图标（`ic_stat_*`）。 |

### 开源整理中的其他改动（保留）

- `app/build.gradle.kts`、`gradle/libs.versions.toml`：Release 开启 R8 与资源压缩；签名信息通过
  `RELEASE_KEYSTORE_FILE` 等环境变量提供；Debug / Release 均不在仓库保存密钥。
- `AndroidManifest.xml`：`allowBackup="false"`，移除竖屏锁定，精确闹钟 `<queries>`，自定义圆角图标。
- 新增 `docs/`、README、PRIVACY、CONTRIBUTING、SECURITY、CHANGELOG、GitHub Actions 与模板。
- 未使用原版默认的 Android 平台通知图标，改为 `res/drawable/ic_stat_*.xml`。

## 关于此前反编译重建版的说明

2026-12-16 曾根据 dex/JADX 输出重建过一版 Kotlin 代码。该版曾声称修复：

- 快速模式（`thorough=false`）不触发静音兜底；
- 智能模式判断条件取反；
- 静音后未清理 `endElapsed` / 未结束广播。

拿到真正的原始源码后核对发现，原源码的对应逻辑分别是：

- `needMute = isLastRound && activeBefore && prefs.forceMute`，单轮模式下 `isLastRound` 即为 true，
  到点快速路径本来就会静音；
- `smartMode && isScreenOn && now < deadline` 才等待，条件本来就是正确的；
- `PauseReceiver` 在 `finally` 中清理并 `finish()`。

因此这些“修复”属于重建版自身的问题，不是原版缺陷。当前仓库已回到原版逻辑，不再保留这些错误描述。
唯一未保留的重建版行为修正：报告中的 `success` 仍按原版 `!stillPlaying && !muted` 计算；
静音兜底成功但播放未完全停止时，通知标题仍是“已尽力停止，声音可能还在”。

## 未包含的内容

- 原始调试 APK 未提交到仓库（调试签名、可调试标记，不适合发布）。
- 原始的 `.gradle/`、`.kotlin/`、`app/build/` 构建缓存和 `local.properties` 未提交。
- 反编译生成的 Java、JADX 输出与分析工具均未提交。
