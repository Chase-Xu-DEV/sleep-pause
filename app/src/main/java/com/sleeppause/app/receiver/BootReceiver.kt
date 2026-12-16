package com.sleeppause.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.sleeppause.app.core.AlarmScheduler
import com.sleeppause.app.core.Prefs
import com.sleeppause.app.service.SleepTimerService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val afterBoot = when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> true
            Intent.ACTION_MY_PACKAGE_REPLACED -> false
            else -> return
        }
        val prefs = Prefs(context)
        val stillRunning = AlarmScheduler.rescheduleAfterBoot(context, prefs, afterBoot)
        if (stillRunning) {
            // Best effort: restore the countdown notification and the smart-mode
            // screen-off loop. If the system blocks the foreground start, the
            // alarm scheduled above is still the fallback.
            SleepTimerService.revive(context)
        }
    }
}
