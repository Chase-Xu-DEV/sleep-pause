package com.sleeppause.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.sleeppause.app.core.AlarmScheduler
import com.sleeppause.app.core.Notifier
import com.sleeppause.app.core.PauseController
import com.sleeppause.app.core.Prefs
import com.sleeppause.app.service.SleepTimerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 精确闹钟的兜底触发点：前台服务若被系统杀掉，闹钟依然会把进程拉起来执行暂停。
 */
class PauseReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val prefs = Prefs(context)
        val end = prefs.endElapsed
        if (end <= 0) return
        if (!prefs.tryClaim(end)) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob()).launch(Dispatchers.Main) {
            try {
                Notifier.createChannels(context)
                runCatching {
                    context.stopService(Intent(context, SleepTimerService::class.java))
                }
                // 广播里执行时间有限，走快速流程（一轮，约 7 秒）
                val report = PauseController.stopAll(context, prefs, thorough = false)
                prefs.lastReport = report.toText()
                Notifier.notify(context, Notifier.ID_RESULT, Notifier.result(context, report))
                if (report.muted) {
                    Notifier.notify(context, Notifier.ID_MUTED, Notifier.muted(context))
                }
            } finally {
                prefs.clearTimer()
                AlarmScheduler.cancel(context)
                pendingResult.finish()
            }
        }
    }
}
