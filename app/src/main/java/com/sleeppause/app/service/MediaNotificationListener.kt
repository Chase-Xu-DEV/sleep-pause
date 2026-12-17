package com.sleeppause.app.service

import android.service.notification.NotificationListenerService

/**
 * 本身不做任何通知处理。
 * 只要用户在系统设置里授予了「通知使用权」，系统就会绑定本服务，
 * PauseController 才能通过 MediaSessionManager 拿到其他 App 的播放会话并发送暂停指令。
 */
class MediaNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        // 无需处理
    }

    override fun onListenerDisconnected() {
        // 无需处理
    }
}
