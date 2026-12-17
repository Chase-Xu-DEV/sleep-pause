package com.sleeppause.app.util

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.getSystemService
import com.sleeppause.app.service.MediaNotificationListener
import java.util.Locale

fun formatDuration(ms: Long): String {
    val total = (if (ms < 0) 0L else ms) / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.ROOT, "%02d:%02d", m, s)
}

fun isScreenOn(context: Context): Boolean {
    val pm = context.getSystemService<PowerManager>() ?: return false
    return pm.isInteractive
}

/** 是否已在系统「通知使用权」中授权本应用 */
fun isNotificationListenerEnabled(context: Context): Boolean {
    val flat = Settings.Secure.getString(
        context.contentResolver, "enabled_notification_listeners"
    ) ?: return false
    val mine = ComponentName(context, MediaNotificationListener::class.java).flattenToString()
    return flat.split(":").any { it.equals(mine, ignoreCase = true) }
}

fun notificationListenerIntent(): Intent =
    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

fun appDetailsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
    }

/**
 * 打开系统「电池优化」列表，让用户找到本应用并设为不优化。
 *
 * 这里不申请 REQUEST_IGNORE_BATTERY_OPTIMIZATIONS：没有该权限时，
 * 一键授权页面会立刻退出，而且该权限在 Play 政策中受限。
 */
fun batteryOptimizationIntent(): Intent =
    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

@SuppressLint("InlinedApi")
fun exactAlarmIntent(context: Context): Intent? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    return Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
        data = Uri.fromParts("package", context.packageName, null)
    }.takeIf { it.resolveActivity(context.packageManager) != null }
}
