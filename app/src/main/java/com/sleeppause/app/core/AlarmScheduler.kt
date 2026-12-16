package com.sleeppause.app.core

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import com.sleeppause.app.receiver.PauseReceiver

object AlarmScheduler {
    const val ACTION_PAUSE = "com.sleeppause.app.action.PAUSE"
    private const val REQ = 2001

    fun schedule(context: Context, atElapsed: Long) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = pendingIntent(context)
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        try {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, atElapsed, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, atElapsed, pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, atElapsed, pi)
        }
    }

    fun cancel(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        am.cancel(pendingIntent(context))
    }

    /**
     * Re-arms the alarm after a reboot or an app update.
     *
     * @param afterBoot true for BOOT_COMPLETED. In that case the stored
     * elapsedRealtime deadline is meaningless and is rebuilt from [Prefs.endWall].
     * @return true when a timer is still active and an alarm was scheduled.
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
            // An update does not reset elapsedRealtime, so the old deadline is usable.
            scheduleAtEnd(context, prefs, storedElapsed)
            return true
        }

        if (storedElapsed > 0L) {
            // Old data without a wall-clock deadline cannot be trusted after a reboot.
            prefs.clearTimer()
        }
        return false
    }

    private fun scheduleAtEnd(context: Context, prefs: Prefs, end: Long) {
        val at = if (prefs.smartMode) {
            end + prefs.smartMaxWaitMin * 60_000L
        } else {
            end
        }
        schedule(context, at)
    }

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, PauseReceiver::class.java).setAction(ACTION_PAUSE)
        return PendingIntent.getBroadcast(
            context,
            REQ,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
