<p align="center">
  <img src="docs/images/icon.png" width="120" alt="睡眠定时图标" />
</p>

<h1 align="center">睡眠定时 · SleepPause</h1>

<p align="center">
  一个只在本地运行的 Android 定时停止播放工具。<br/>
  到点后尝试暂停当前媒体，播放器不配合时再用音频焦点和媒体音量兜底。
</p>

<p align="center">
  <a href="https://github.com/Chase-Xu-DEV/sleep-pause/actions/workflows/android.yml"><img alt="Android CI" src="https://github.com/Chase-Xu-DEV/sleep-pause/actions/workflows/android.yml/badge.svg" /></a>
  <img alt="Platform" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white" />
  <img alt="Language" src="https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white" />
  <img alt="License" src="https://img.shields.io/badge/license-MIT-blue.svg" />
  <img alt="No Internet" src="https://img.shields.io/badge/INTERNET-permission%20not%20requested-success" />
</p>

---

## 功能

- **定时停止播放**：选择 15/30/45/60/90/120 分钟，或自定义 1–1440 分钟。
- **三级停止机制**：
  1. 通过通知使用权读取媒体会话，直接对其他播放器调用 `pause()`；
  2. 播放静音并抢占音频焦点，促使不响应暂停指令的播放器让出声音；
  3. 如果仍然检测到声音，且开启了「兜底静音」，把媒体音量降到 0。
- **兜底可恢复**：应用会记住静音前的音量，通知和首页都能一键恢复。
- **智能模式**：到点时如果屏幕还亮着，就等待熄屏后再停止，最长等待 120 分钟。
- **执行报告**：记录每一轮尝试的结果，方便确认是哪一级机制起了作用。
- **隐私友好**：没有 `INTERNET` 权限，没有账号、统计或广告；设置只保存在本机。
- **可自定义**：兜底静音可以关闭；媒体音量的恢复操作不会自动静默执行。

## 截图

<table>
  <tr>
    <td align="center"><img src="docs/images/screenshot-timer.png" width="240" alt="倒计时界面" /><br/><sub>倒计时</sub></td>
    <td align="center"><img src="docs/images/screenshot-permissions.png" width="240" alt="权限与设置" /><br/><sub>权限与调试</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/images/screenshot-report.png" width="240" alt="正常执行报告" /><br/><sub>到点执行报告</sub></td>
    <td align="center"><img src="docs/images/screenshot-fallback.png" width="240" alt="兜底静音报告" /><br/><sub>兜底静音报告</sub></td>
  </tr>
  <tr>
    <td colspan="2" align="center"><img src="docs/images/screenshot-keepalive.png" width="240" alt="通用后台保活提示" /><br/><sub>通用 Android 后台保活提示（展开）</sub></td>
  </tr>
</table>

<sub>以上为 Android 15 模拟器上的真实运行画面（Debug 构建；界面与 Release 相同）。截图中四项权限均已授权，测试音频由 `stagefright` 播放，用于验证音频焦点与兜底静音。</sub>

## 使用前须知

这个应用依赖 Android 的几项系统能力，**首次使用请按首页的「必要权限」逐项授权**：

| 权限 | 用途 | 不授权的后果 |
| --- | --- | --- |
| 通知使用权 | 获取活动媒体会话，直接暂停其他播放器 | 只能靠音频焦点和静音兜底 |
| 通知 | 显示倒计时、执行结果和静音提醒 | 看不到运行状态（Android 13+ 需授权） |
| 精确闹钟 | 前台服务被杀后，到点唤醒执行 | 可能延迟执行，取决于系统调度 |
| 忽略电池优化 | 降低服务被系统杀掉的概率 | 长时间定时更容易失败 |

> **关于通知使用权**：这是 Android 中权限较大的授权。本应用只通过它读取「活动的媒体会话」并发送暂停指令，不读取、不上传通知内容。代码完全公开，可自行审阅 [`MediaNotificationListener.kt`](app/src/main/java/com/sleeppause/app/service/MediaNotificationListener.kt) 和 [`PauseController.kt`](app/src/main/java/com/sleeppause/app/core/PauseController.kt)。

**电池优化与后台保活**：点击「去设置」会打开系统的电池优化列表（不是一键授权对话框），找到「睡眠定时」并选择「不优化 / 无限制」。首页「后台保活提示」给出的是**通用 Android 步骤**：关闭电池优化、允许后台活动，按需开启“自启动 / 关联启动”，在系统管理工具中取消省电限制，并在最近任务里锁定本应用。原生 Android 通常完成前两步即可；不同厂商的菜单名称和路径不同，可在系统设置里搜索“电池优化”“自启动”“后台运行”。

## 安装

- 从本仓库的 **Releases** 页面下载已签名的 APK。
- 也可以按下方步骤从源码构建。
- 最低支持 **Android 8.0（API 26）**，目标 SDK 35。
- 如果你之前安装过开发阶段由其他电脑签名（Android Debug）的版本，需要先卸载旧版再安装正式包；签名不同无法覆盖安装，旧版的本地设置不会保留。

## 构建

### 环境要求

- JDK 17
- Android SDK Platform 35、Build-Tools 35.0.0
- 推荐直接使用 Android Studio，或命令行 Gradle Wrapper

### 命令行

1. 克隆仓库。
2. 在仓库根目录确认 Android SDK 路径。Android Studio 会自动生成 `local.properties`；命令行构建也可以设置 `ANDROID_HOME`，或在根目录创建：
   ```properties
   sdk.dir=/path/to/Android/sdk
   ```
3. 运行：

   ```bash
   ./gradlew assembleDebug
   ```

   Debug APK 输出在 `app/build/outputs/apk/debug/app-debug.apk`。

4. 单元测试：

   ```bash
   ./gradlew testDebugUnitTest
   ```

### 生成签名 Release

项目**不会**在仓库中保存签名密钥。请自己生成并妥善保管：

```bash
keytool -genkeypair -v \
  -keystore sleep-pause-release.jks \
  -alias sleep-pause \
  -keyalg RSA -keysize 4096 -validity 10000
```

然后把密钥信息通过环境变量提供给 Gradle：

```bash
export RELEASE_KEYSTORE_FILE="$PWD/sleep-pause-release.jks"
export RELEASE_KEYSTORE_PASSWORD='你的密钥库密码'
export RELEASE_KEY_ALIAS='sleep-pause'
export RELEASE_KEY_PASSWORD='你的密钥密码'

./gradlew assembleRelease
```

输出为 `app/build/outputs/apk/release/app-release.apk`。如果没有设置这些环境变量，`assembleRelease` 会生成 `app-release-unsigned.apk`，不能直接安装。

> 把 `.jks` 文件、密码和 `local.properties` 留在本地。`.gitignore` 已忽略常见密钥文件，但请不要强制提交它们。

## 工作原理

1. **媒体会话暂停**  
   `MediaNotificationListener` 是一个空的 `NotificationListenerService`，它让应用有资格调用 `MediaSessionManager.getActiveSessions()`。`PauseController` 遍历活动会话，对正在播放的控制器调用 `pause()`。这是最精准的一级。

2. **音频焦点抢占**  
   应用创建一条静音的 `AudioTrack`，申请短暂的音乐音频焦点并保持 6–12 秒。对于遵守 Android 音频焦点规则的播放器，这会让它主动暂停。

3. **媒体音量兜底**  
   如果焦点抢占后 `AudioManager.isMusicActive` 仍然为真，并且「兜底静音」开启，应用会保存当前媒体音量并降到 0。恢复必须由用户触发（通知或首页按钮），不会偷偷改回去。

定时逻辑由前台服务负责每秒更新倒计时，同时用 `AlarmManager` 安排一个到点广播作为服务被杀时的最后保障。计时截止时间同时保存了单调时钟和墙钟两个版本，因此重启设备后仍有机会恢复。

## 验证情况

本仓库在 Android 15（API 35）模拟器上完成过以下验证：

- `./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease` 通过（lint 0 errors）。
- **顶部倒计时同步**：点击「30 分」并点「开始」后立即抓取界面，顶部已显示“距离自动暂停还有 29:xx”和“取消定时”；不再需要其他操作触发刷新。前台运行时通过通知栏「停止定时」停掉任务，顶部也自动回到“当前没有定时任务”。
- 1 分钟定时：到点执行、写入报告、清理定时状态并发出结果通知。
- 通知使用权、通知、精确闹钟、电池优化四项权限的显示和跳转；点击「电池优化」会打开系统「App battery usage」列表。
- 首页「后台保活提示」为通用 Android 步骤，在 Android 15 上可以展开查看并打开电池优化 / 应用详情页面。
- 使用 `stagefright` 播放一段没有 MediaSession、不会响应音频焦点的测试音（因此只能走焦点抢占和兜底静音）：
  - 定时到点走 `PauseReceiver` 的快速路径（报告为“第 1 轮…6 秒”），检测到仍在播放后将媒体音量从 5 降到 0；
  - 同时出现“已尽力停止，声音可能还在”和“媒体音量已静音”通知；
  - 点击“恢复媒体音量”后音量回到 5。
- “立即测试暂停”（完整流程）同样触发兜底静音：两轮 12 秒后仍检测到声音，媒体音量 5 → 0，恢复后回到 5。
- 智能模式：到点时屏幕亮着则等待，熄屏后在 30 秒轮询周期内执行。

尚未在真实手机、微信小程序和国产 ROM 上验证；不同系统和播放器的媒体实现会影响结果。

## 隐私

- 应用没有申请 `INTERNET` 权限，代码中没有网络请求。
- 不收集设备标识、使用统计或崩溃日志。
- 设置、最后一次执行报告和静音前音量只保存在本机 `SharedPreferences`（`sleep_pause`）中。
- 不允许 Android 自动备份应用数据（`android:allowBackup="false"`）。

详见 [PRIVACY.md](PRIVACY.md)。

## 已知限制

- **通知使用权是敏感权限**。如果不想授予，应用仍可尝试音频焦点和静音兜底，但精准暂停能力会下降。
- **媒体会话不一定存在**。某些小程序、Web 播放器或特殊播放器不会暴露可控制的媒体会话；这时只能依赖焦点和音量。
- **静音会影响所有媒体**。兜底静音降低的是系统媒体音量，不是只针对某一个 App；恢复前其他声音也会变小。
- **不同厂商的杀后台策略差异很大**。已经提供了电池优化、精确闹钟和保活指引，但不能保证所有系统都能准时执行。
- **智能模式最多等待 120 分钟**。如果到点后屏幕一直亮着，到达最长等待时间后仍会停止；这是有意设计，避免无限等待。智能模式在到点后以 30 秒为间隔检查屏幕状态，因此熄屏后最多可能再等约 30 秒才执行。
- **微信小程序等场景需要先实测**。建议睡前先播放目标内容，点一次「立即测试暂停」，确认实际设备上能停下来再使用定时。

## 项目来源与源码说明

- 第一版仓库是在**只有 APK、没有原始工程源码**的情况下，根据 JADX 反编译结果重建的等价工程。
- **2026-12-17** 作者提供了原始 Android Studio 工程源码；当前仓库的 app 代码已切换为**以这份原始源码为基线**，并在其上完成本次修复与开源整理。
- 最初的原始 APK 是 `android:debuggable="true"` 的调试构建，使用 Android Debug 证书签名；它不适合作为正式发布包。正式版本请使用发布工作流构建和签名。
- 相对原始源码做了哪些修改、以及原 APK / 源码包的可核验信息，见 [docs/source-notes.md](docs/source-notes.md) 和 [CHANGELOG.md](CHANGELOG.md)。

## 贡献

欢迎提交 Issue 和 Pull Request。先读一下 [CONTRIBUTING.md](CONTRIBUTING.md)。

## 许可证

[MIT](LICENSE)。如果你打算以其他许可证发布，请在合并社区贡献前完成调整；许可证相关选择建议咨询专业人士。

---

<details>
<summary><strong>English summary</strong></summary>

**SleepPause** is a local-only Android sleep timer. At the chosen time it tries to
pause the active media session, then holds audio focus with a silent track, and
finally mutes the media stream (with an explicit restore action) when enabled.
It needs Notification Access for precise media control, plus notifications,
exact-alarm and battery-optimization permissions for reliable execution. The app
requests **no INTERNET permission** and stores settings locally.

Requires Android 8.0+ (API 26), targets API 35. Build with JDK 17 and
`./gradlew assembleDebug`. After an initial APK-only reconstruction, the app code
is now based on the original Android Studio source provided by the author; see
`CHANGELOG.md` and `docs/source-notes.md` for the fixes and provenance notes.

</details>
