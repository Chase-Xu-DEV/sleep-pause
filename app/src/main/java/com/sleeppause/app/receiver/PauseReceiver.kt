package com.sleeppause.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.sleeppause.app.core.AlarmScheduler
import com.sleeppause.app.core.Notifier
import com.sleeppause.app.core.PauseController
import com.sleeppause.app.core.Prefs
import com.sleeppause.app.service.SleepTimerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PauseReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = Prefs(context)
        val end = prefs.endElapsed
        if (end <= 0L || !prefs.tryClaim(end)) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob()).launch(Dispatchers.Main) {
            try {
                Notifier.createChannels(context)
                runCatching {
                    context.stopService(Intent(context, SleepTimerService::class.java))
                }

                val report = runCatching {
                    // The receiver has a short execution budget, so use the
                    // quick round. Mute fallback still works in this mode.
                    PauseController.stopAll(context, prefs, thorough = false)
                }.getOrElse { error ->
                    Log.e(TAG, "Failed to stop playback", error)
                    PauseController.Report(
                        timeText = PauseController.nowText(),
                        lines = listOf("执行失败：${error.message ?: error.javaClass.simpleName}"),
                        success = false,
                        muted = false,
                    )
                }

                prefs.lastReport = report.toText()
                Notifier.notify(context, Notifier.ID_RESULT, Notifier.result(context, report))
                if (report.muted) {
                    Notifier.notify(context, Notifier.ID_MUTED, Notifier.muted(context))
                }
            } catch (error: Throwable) {
                Log.e(TAG, "Unexpected timer failure", error)
            } finally {
                prefs.clearTimer()
                AlarmScheduler.cancel(context)
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val TAG = "PauseReceiver"
    }
}
