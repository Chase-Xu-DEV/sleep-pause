package com.sleeppause.app.util

import android.os.PowerManager
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.sleeppause.app.service.MediaNotificationListener
import java.util.Locale

/** Formats a non-negative millisecond duration as mm:ss (or h:mm:ss). */
fun formatDuration(ms: Long): String {
    val totalSeconds = (if (ms < 0) 0L else ms) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }
}

fun isScreenOn(context: Context): Boolean {
    val pm = ContextCompat.getSystemService(context, PowerManager::class.java) ?: return false
    return pm.isInteractive
}

fun isNotificationListenerEnabled(context: Context): Boolean {
    val flat = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners",
    ) ?: return false
    val mine = ComponentName(context, MediaNotificationListener::class.java).flattenToString()
    return flat.split(':').any { it.equals(mine, ignoreCase = true) }
}

fun notificationListenerIntent(): Intent =
    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

fun appDetailsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(
        Uri.fromParts("package", context.packageName, null),
    )

/**
 * Opens the system battery-optimization list. The app deliberately does not
 * declare REQUEST_IGNORE_BATTERY_OPTIMIZATIONS: without it, the one-tap request
 * activity exits immediately, and the permission is discouraged by Play policy.
 */
fun batteryOptimizationIntent(): Intent =
    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

@SuppressLint("InlinedApi")
fun exactAlarmIntent(context: Context): Intent? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(
        Uri.fromParts("package", context.packageName, null),
    )
    return if (intent.resolveActivity(context.packageManager) != null) intent else null
}
