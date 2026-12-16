# 隐私说明 / Privacy Policy

生效日期：2026-12-16

## 中文

### 概述

「睡眠定时」（以下称“本应用”）是一个完全在设备本地运行的工具。**本应用没有申请网络访问权限，不会向任何服务器发送数据。**

### 我们收集什么

不收集。本应用不收集、不上传、不出售任何个人信息、设备标识、使用统计或崩溃日志，也没有账号体系、广告 SDK 或第三方分析 SDK。

### 本地保存的数据

为了完成定时和恢复音量，本应用会在设备本地的 `SharedPreferences`（文件名为 `sleep_pause`）中保存：

- 上次选择的定时时长；
- 智能模式、兜底静音等开关；
- 定时任务的截止时间；
- 最后一次执行的文字报告；
- 兜底静音前的媒体音量。

这些数据只用于本应用的功能，不会离开设备。应用已关闭 Android 自动备份（`android:allowBackup="false"`）。

### 通知使用权

本应用会请求“通知使用权”（Notification Access），用于通过 `MediaSessionManager` 读取当前活动的媒体会话，并向其他播放器发送暂停指令。本应用不读取、不保存、不上传通知内容。相关代码位于：

- `app/src/main/java/com/sleeppause/app/service/MediaNotificationListener.kt`
- `app/src/main/java/com/sleeppause/app/core/PauseController.kt`

### 权限说明

- `POST_NOTIFICATIONS`：显示倒计时、执行结果和静音提醒。
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE`：在定时期间保持前台服务。
- `SCHEDULE_EXACT_ALARM`：在服务被系统回收后按计划唤醒执行。
- `MODIFY_AUDIO_SETTINGS`：在兜底静音时调整媒体音量，并在用户点击后恢复。
- `RECEIVE_BOOT_COMPLETED`：重启后恢复尚未到期的定时。
- 通知使用权对应的 `BIND_NOTIFICATION_LISTENER_SERVICE` 是由系统绑定的服务权限，不是普通运行时权限。

本应用**没有**申请 `INTERNET`、位置、通讯录、短信、相机、麦克风等权限。

### 删除数据

卸载应用即可删除本地保存的全部设置和记录。

### 联系方式

如有隐私相关问题，请通过本仓库的 GitHub Issues 联系维护者。

## English

SleepPause is a local-only utility. It does **not** request the `INTERNET`
permission and does not collect, upload, sell or share any personal data,
device identifiers, analytics or crash reports.

It stores timer duration, mode switches, deadline, the last run report and the
pre-mute media volume locally in `SharedPreferences` (`sleep_pause`). Automatic
Android backup is disabled.

Notification Access is used only to obtain active media sessions and issue
pause commands. Notification contents are not read, stored or uploaded. The
relevant source files are listed above.

Uninstalling the app removes all locally stored data.

For privacy questions, please open an issue in this repository.
