# 安全说明

## 报告安全问题

如果你发现可能影响用户安全或隐私的问题，例如：

- 意外的网络访问或数据外传；
- 权限滥用；
- 通知使用权被用于读取无关内容；
- 广播接收器或导出的组件被其他应用利用；
- 签名或构建流程中的风险；

请不要直接公开一个可利用细节完整的 Issue。请通过仓库的 GitHub Security Advisories（Security 标签页）私下联系维护者，或在 Issue 中只描述影响范围并请求私下沟通。

## 设计上的安全边界

- 应用不申请 `INTERNET` 权限。
- 发布版本中 `MainActivity` 是唯一导出的 Activity（启动入口）。
- `MediaNotificationListener` 按 Android 要求导出，但受 `BIND_NOTIFICATION_LISTENER_SERVICE` 系统权限保护，只有用户显式授权后系统才能绑定。
- `PauseReceiver` 不导出。
- `BootReceiver` 导出，但只响应 `BOOT_COMPLETED` 和 `MY_PACKAGE_REPLACED`。
- `SleepTimerService` 不导出，前台服务类型为 `specialUse`，并在清单中声明了用途。
- 应用数据不参与 Android 自动备份。

## 支持的版本

目前只维护最新的发布版本和 `main` 分支。
