# 原始 APK 与源码重建记录

本仓库的第一版源码并非来自原始工程目录，而是在只有 APK 的情况下恢复和重写的。记录这些信息是为了方便溯源、核对和后续维护。

## 原始文件

| 项目 | 值 |
| --- | --- |
| 文件名 | `base.apk.1` |
| 文件大小 | 9,520,573 字节 |
| SHA-256 | `4508a9b83870329549e26195818e84fb21898040919e7059b8b33bef29e5d764` |
| 应用名 | 睡眠定时 |
| 包名 | `com.sleeppause.app` |
| versionName / versionCode | 1.0 / 1 |
| minSdk / targetSdk / compileSdk | 26 / 35 / 35 |
| 构建类型 | Debug（清单 `android:debuggable="true"`） |
| 原生库 | 仅 AndroidX graphics-path（Compose） |
| 资产 | 无 `assets/` 目录 |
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

## 恢复过程

1. `androguard` 解析清单、权限、组件和签名证书。
2. JADX 1.5.7 将 dex 反编译为 Java；业务类约 80 个，主要逻辑集中在 `PauseController` 和 `MainScreenKt`。
3. 根据 JADX 输出和 Kotlin 元数据重写为 Kotlin + Jetpack Compose，保留原包名、类职责、设置项和界面文案。
4. 资源（应用名、启动图标、主题色）按原 APK 的资源值重建；通知图标改为应用自有矢量图。
5. 应用业务类分散在 8 个 dex 中，未发现同一业务类在多个 dex 重复定义；这些 dex 分别承载第三方库、R 类、服务、核心类、接收器、UI、Activity 和 Kotlin 运行时。

## 有意修改的行为

这些修改是为了让“兜底静音”、重启恢复和界面可用性符合原界面的承诺。详见 [CHANGELOG.md](../CHANGELOG.md)。

| 问题 | 原行为 | 当前行为 |
| --- | --- | --- |
| 快速路径不静音 | `PauseReceiver` 调用 `stopAll(..., thorough = false)`，但静音动作只在非最后一轮触发；一轮模式下永远不会静音 | 最后一轮若仍有声音，同样执行兜底静音 |
| 智能模式条件反了（反编译视图） | JADX 显示 `smartMode || !screenOn || now >= deadline` 时执行 | 按 smali 核实后实现为：`smartMode && screenOn && now < deadline` 时等待，其余执行 |
| 静音后状态残留 | `PauseReceiver` 在静音分支 break，未清 `endElapsed`，也未 `finish()` | 无论是否静音，都清理定时并结束广播 |
| 重启后恢复不可靠 | 只保存 `elapsedRealtime` 截止时间，重启后时基重置 | 同时保存墙钟截止时间，开机后重建单调时钟截止时间 |
| 通知使用权按钮不可点 | “去授权”按钮在未授权状态下被禁用 | 按钮始终可点，未授权时能进入系统设置 |
| Edge-to-edge 内容贴边 | 滚动态根布局未处理系统栏 insets | 使用 `WindowInsets.safeDrawing` |
| 恢复音量失败 | 即使异常也清空已保存音量 | 仅在恢复成功时清空 |
| 点击开始后界面不刷新 | “现在时间”状态只在运行分支读取，启动后没有触发重组 | 增加 `timerEnd` 状态，并在启动/取消/回到前台时更新 |
| 静音且已停止时仍显示失败 | `success = !stillPlaying && !muted` | `success = !stillPlaying`；是否静音由独立字段驱动恢复按钮 |

## 未包含的内容

- 原始调试 APK 未提交到仓库（调试签名、可调试且已过期）。
- 原始 dex、反编译生成的 Java 文件、JADX 输出和工具链均未提交；它们只保留在本地分析目录。
- 没有把原 APK 中的 AndroidX 默认资源打包进来；只保留了应用实际使用的启动图标和主题色。
