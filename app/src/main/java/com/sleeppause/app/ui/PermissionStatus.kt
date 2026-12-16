package com.sleeppause.app.ui

import android.app.AlarmManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.sleeppause.app.util.isNotificationListenerEnabled

internal data class PermissionStatus(
    val listener: Boolean,
    val battery: Boolean,
    val exactAlarm: Boolean,
    val postNotification: Boolean,
) {
    companion object {
        fun from(context: Context): PermissionStatus {
            val powerManager =
                ContextCompat.getSystemService(context, PowerManager::class.java)
            val battery = powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false

            val exactAlarm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ContextCompat.getSystemService(context, AlarmManager::class.java)
                    ?.canScheduleExactAlarms() ?: false
            } else {
                true
            }

            return PermissionStatus(
                listener = isNotificationListenerEnabled(context),
                battery = battery,
                exactAlarm = exactAlarm,
                postNotification = NotificationManagerCompat.from(context).areNotificationsEnabled(),
            )
        }
    }
}
