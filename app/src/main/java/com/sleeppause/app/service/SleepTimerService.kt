package com.sleeppause.app.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import com.sleeppause.app.core.AlarmScheduler
import com.sleeppause.app.core.Notifier
import com.sleeppause.app.core.PauseController
import com.sleeppause.app.core.Prefs
import com.sleeppause.app.util.formatDuration
import com.sleeppause.app.util.isScreenOn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 前台服务：显示倒计时通知，到点后执行暂停。
 * 即使它被系统回收，AlarmScheduler 里的精确闹钟也会在同样时刻兜底触发。
 */
class SleepTimerService : Service() {

    private lateinit var prefs: Prefs
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        Notifier.createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            AlarmScheduler.cancel(this)
            prefs.clearTimer()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val end = prefs.endElapsed
        if (end <= 0) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(
            Notifier.ID_TIMER,
            Notifier.timer(this, "剩余 ${formatDuration(end - SystemClock.elapsedRealtime())}")
        )
        AlarmScheduler.schedule(this, alarmAt(end))
        startLoop(end)
        return START_STICKY
    }

    /** 智能模式下，闹钟作为「最迟强制执行」的兜底时刻 */
    private fun alarmAt(end: Long): Long =
        if (prefs.smartMode) end + prefs.smartMaxWaitMin * 60_000L else end

    private fun startLoop(end: Long) {
        job?.cancel()
        job = scope.launch {
            val deadline = alarmAt(end)
            while (isActive) {
                val now = SystemClock.elapsedRealtime()
                if (now >= end) {
                    // 智能模式：人还醒着（屏幕亮着）就再等等，最长等到 deadline
                    if (prefs.smartMode && isScreenOn(this@SleepTimerService) && now < deadline) {
                        updateNotif("等你熄屏后再暂停…")
                        delay(30_000)
                        continue
                    }
                    break
                }
                updateNotif("剩余 ${formatDuration(end - now)}")
                delay((end - now).coerceIn(1_000L, 10_000L))
            }
            perform(end)
        }
    }

    private suspend fun perform(end: Long) {
        updateNotif("正在停止播放…")
        if (prefs.tryClaim(end)) {
            val report = PauseController.stopAll(this@SleepTimerService, prefs)
            prefs.lastReport = report.toText()
            Notifier.notify(
                this@SleepTimerService, Notifier.ID_RESULT,
                Notifier.result(this@SleepTimerService, report)
            )
            if (report.muted) {
                Notifier.notify(
                    this@SleepTimerService, Notifier.ID_MUTED,
                    Notifier.muted(this@SleepTimerService)
                )
            }
        }
        prefs.clearTimer()
        AlarmScheduler.cancel(this@SleepTimerService)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun updateNotif(text: String) {
        Notifier.notify(this, Notifier.ID_TIMER, Notifier.timer(this, text))
    }

    override fun onBind(intent: Intent?) = null

    override fun onDestroy() {
        job?.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.sleeppause.app.action.STOP"

        fun start(context: Context, durationMin: Int) {
            val prefs = Prefs(context)
            val nowElapsed = SystemClock.elapsedRealtime()
            val durationMs = durationMin * 60_000L
            prefs.durationMin = durationMin
            prefs.setDeadline(
                elapsed = nowElapsed + durationMs,
                wall = System.currentTimeMillis() + durationMs
            )
            val intent = Intent(context, SleepTimerService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            Prefs(context).clearTimer()
            AlarmScheduler.cancel(context)
            context.stopService(Intent(context, SleepTimerService::class.java))
        }

        /** 服务已被系统回收时，用它把定时重新拉起来（保留原结束时刻） */
        fun revive(context: Context) {
            val intent = Intent(context, SleepTimerService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }
    }
}
