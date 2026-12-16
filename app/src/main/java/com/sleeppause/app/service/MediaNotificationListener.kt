package com.sleeppause.app.service

import android.service.notification.NotificationListenerService

/**
 * Exists only to receive notification-listener access. MediaSessionManager
 * requires a component implementing this service before it returns active
 * media sessions.
 */
class MediaNotificationListener : NotificationListenerService()
