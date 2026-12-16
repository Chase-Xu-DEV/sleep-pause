package com.sleeppause.app.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.ServiceCompat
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
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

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
            stopForegroundAndSelf()
            return START_NOT_STICKY
        }

        val end = prefs.endElapsed
        if (end <= 0L) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(
            Notifier.timer(
                this,
                "剩余 ${formatDuration(end - SystemClock.elapsedRealtime())}",
            ),
        )
        AlarmScheduler.schedule(this, alarmAt(end))
        startLoop(end)
        return START_STICKY
    }

    private fun startForeground(notification: android.app.Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, Notifier.ID_TIMER, notification, type)
    }

    private fun alarmAt(end: Long): Long =
        if (prefs.smartMode) {
            end + prefs.smartMaxWaitMin * 60_000L
        } else {
            end
        }

    private fun startLoop(end: Long) {
        job?.cancel()
        job = scope.launch {
            val deadline = alarmAt(end)
            while (isActive) {
                val now = SystemClock.elapsedRealtime()
                if (now >= end) {
                    // Smart mode waits for the screen to go dark, up to the
                    // configured deadline. It is not a "stop immediately" switch.
                    if (!prefs.smartMode || !isScreenOn(this@SleepTimerService) || now >= deadline) {
                        perform(end)
                        return@launch
                    }
                    updateNotif("等你熄屏后再暂停…")
                    delay(30_000L)
                } else {
                    updateNotif("剩余 ${formatDuration(end - now)}")
                    delay((end - now).coerceIn(1_000L, 10_000L))
                }
            }
        }
    }

    private suspend fun perform(end: Long) {
        updateNotif("正在停止播放…")
        if (prefs.tryClaim(end)) {
            val report = runCatching {
                PauseController.stopAll(this, prefs, thorough = true)
            }.getOrElse { error ->
                PauseController.Report(
                    timeText = PauseController.nowText(),
                    lines = listOf("执行失败：${error.message ?: error.javaClass.simpleName}"),
                    success = false,
                    muted = false,
                )
            }
            prefs.lastReport = report.toText()
            Notifier.notify(this, Notifier.ID_RESULT, Notifier.result(this, report))
            if (report.muted) {
                Notifier.notify(this, Notifier.ID_MUTED, Notifier.muted(this))
            }
        }
        prefs.clearTimer()
        AlarmScheduler.cancel(this)
        stopForegroundAndSelf()
    }

    private fun stopForegroundAndSelf() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun updateNotif(text: String) {
        Notifier.notify(this, Notifier.ID_TIMER, Notifier.timer(this, text))
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        job?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.sleeppause.app.action.STOP"

        fun start(context: Context, durationMin: Int) {
            val prefs = Prefs(context)
            val nowElapsed = SystemClock.elapsedRealtime()
            val nowWall = System.currentTimeMillis()
            val durationMs = durationMin * 60_000L
            prefs.durationMin = durationMin
            prefs.setDeadline(nowElapsed + durationMs, nowWall + durationMs)
            context.startForegroundService(Intent(context, SleepTimerService::class.java))
        }

        fun stop(context: Context) {
            Prefs(context).clearTimer()
            AlarmScheduler.cancel(context)
            context.stopService(Intent(context, SleepTimerService::class.java))
        }

        fun revive(context: Context) {
            runCatching {
                context.startForegroundService(Intent(context, SleepTimerService::class.java))
            }
        }
    }
}
