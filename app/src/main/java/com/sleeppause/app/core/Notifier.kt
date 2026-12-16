package com.sleeppause.app.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.sleeppause.app.MainActivity
import com.sleeppause.app.R
import com.sleeppause.app.service.SleepTimerService

object Notifier {
    const val ID_TIMER = 1001
    const val ID_RESULT = 1002
    const val ID_MUTED = 1003

    private const val CH_TIMER = "sleep_timer"
    private const val CH_ALERT = "sleep_alert"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val timer = NotificationChannel(
            CH_TIMER,
            "定时倒计时",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            setShowBadge(false)
            enableVibration(false)
        }
        val alert = NotificationChannel(
            CH_ALERT,
            "执行结果与静音提醒",
            NotificationManager.IMPORTANCE_HIGH,
        )
        nm.createNotificationChannel(timer)
        nm.createNotificationChannel(alert)
    }

    fun timer(context: Context, content: String): Notification =
        NotificationCompat.Builder(context, CH_TIMER)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle("睡眠定时已开启")
            .setContentText(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(mainPendingIntent(context))
            .addAction(0, "停止定时", stopPendingIntent(context))
            .build()

    fun result(context: Context, report: PauseController.Report): Notification {
        val builder = NotificationCompat.Builder(context, CH_ALERT)
            .setSmallIcon(R.drawable.ic_stat_pause)
            .setContentTitle(
                if (report.success) "已停止播放 ✔" else "已尽力停止，声音可能还在",
            )
            .setContentText(report.lines.lastOrNull().orEmpty())
            .setStyle(NotificationCompat.BigTextStyle().bigText(report.toText()))
            .setAutoCancel(true)
            .setContentIntent(mainPendingIntent(context))
        if (report.muted) {
            builder.addAction(0, "恢复音量", restoreVolumePendingIntent(context))
        }
        return builder.build()
    }

    fun muted(context: Context): Notification =
        NotificationCompat.Builder(context, CH_ALERT)
            .setSmallIcon(R.drawable.ic_stat_moon)
            .setContentTitle("媒体音量已静音")
            .setContentText("定时暂停没能完全生效，已把媒体音量降到 0。点此恢复。")
            .setOngoing(false)
            .setAutoCancel(false)
            .setContentIntent(restoreVolumePendingIntent(context))
            .addAction(0, "恢复音量", restoreVolumePendingIntent(context))
            .build()

    fun notify(context: Context, id: Int, notification: Notification) {
        context.getSystemService(NotificationManager::class.java)?.notify(id, notification)
    }

    fun cancel(context: Context, id: Int) {
        context.getSystemService(NotificationManager::class.java)?.cancel(id)
    }

    private fun mainPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            10,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun restoreVolumePendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_RESTORE_VOLUME, true)
        }
        return PendingIntent.getActivity(
            context,
            11,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun stopPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, SleepTimerService::class.java)
            .setAction(SleepTimerService.ACTION_STOP)
        return PendingIntent.getService(
            context,
            12,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
