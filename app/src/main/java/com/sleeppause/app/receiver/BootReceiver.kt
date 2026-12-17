package com.sleeppause.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.sleeppause.app.core.AlarmScheduler
import com.sleeppause.app.core.Prefs
import com.sleeppause.app.service.SleepTimerService

/**
 * 重启 / 升级后重新挂上闹钟，并尝试恢复前台倒计时通知。
 * 少数系统需要额外允许自启动/后台运行，首页有通用保活提示。
 */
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
            // 尽力恢复倒计时通知与智能模式循环；即使系统拦截前台服务启动，
            // 上面排好的闹钟仍然是保底。
            SleepTimerService.revive(context)
        }
    }
}
