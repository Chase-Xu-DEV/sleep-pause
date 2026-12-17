package com.sleeppause.app.core

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import com.sleeppause.app.receiver.PauseReceiver

/**
 * 定时兜底：即便前台服务被系统回收，闹钟也能在指定时刻把进程拉起来执行暂停。
 */
object AlarmScheduler {

    private const val REQ = 2001
    const val ACTION_PAUSE = "com.sleeppause.app.action.PAUSE"

    fun schedule(context: Context, atElapsed: Long) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = pendingIntent(context)
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            am.canScheduleExactAlarms()
        try {
            if (canExact) {
                am.setExactAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP, atElapsed, pi
                )
            } else {
                am.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP, atElapsed, pi
                )
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, atElapsed, pi)
        }
    }

    fun cancel(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        am.cancel(pendingIntent(context))
    }

    /**
     * 重启或应用更新后恢复定时。
     *
     * @param afterBoot true 表示来自 BOOT_COMPLETED：elapsedRealtime 的时基已经重置，
     *                  必须用墙钟截止时间重新推算；更新安装不会重置时基。
     * @return true 表示任务仍有效并已重新排程
     */
    fun rescheduleAfterBoot(context: Context, prefs: Prefs, afterBoot: Boolean): Boolean {
        val wall = prefs.endWall
        val storedElapsed = prefs.endElapsed

        if (wall > 0L) {
            val remaining = wall - System.currentTimeMillis()
            if (remaining <= 0L) {
                prefs.clearTimer()
                return false
            }
            val end = SystemClock.elapsedRealtime() + remaining
            prefs.setDeadline(end, wall)
            scheduleAtEnd(context, prefs, end)
            return true
        }

        if (storedElapsed > 0L && !afterBoot) {
            scheduleAtEnd(context, prefs, storedElapsed)
            return true
        }

        if (storedElapsed > 0L) {
            // 旧版本只保存了单调时钟截止时间，重启后无法可靠还原，直接清理。
            prefs.clearTimer()
        }
        return false
    }

    private fun scheduleAtEnd(context: Context, prefs: Prefs, end: Long) {
        val at = if (prefs.smartMode) end + prefs.smartMaxWaitMin * 60_000L else end
        schedule(context, at)
    }

    private fun pendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context, REQ,
            Intent(context, PauseReceiver::class.java).setAction(ACTION_PAUSE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}
