package com.sleeppause.app.core

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences

/**
 * 应用配置与运行状态。
 * 所有时间均以 SystemClock.elapsedRealtime() 为基准（不受用户改时间影响）。
 */
class Prefs(context: Context) {

    private val sp = context.applicationContext
        .getSharedPreferences("sleep_pause", Context.MODE_PRIVATE)
    private val lock = Any()

    /** 定时时长（分钟），默认 60 分钟 */
    var durationMin: Int
        get() = sp.getInt(KEY_DURATION, 60)
        set(value) = sp.edit().putInt(KEY_DURATION, value).apply()

    /** 智能模式：到点时若屏幕还亮着（人还醒着），等熄屏后再暂停 */
    var smartMode: Boolean
        get() = sp.getBoolean(KEY_SMART, true)
        set(value) = sp.edit().putBoolean(KEY_SMART, value).apply()

    /** 智能模式下的最长等待时间（分钟），超时后强制执行 */
    var smartMaxWaitMin: Int
        get() = sp.getInt(KEY_SMART_MAX, 120)
        set(value) = sp.edit().putInt(KEY_SMART_MAX, value).apply()

    /** 兜底：常规手段无效时把媒体音量降到 0 */
    var forceMute: Boolean
        get() = sp.getBoolean(KEY_FORCE_MUTE, true)
        set(value) = sp.edit().putBoolean(KEY_FORCE_MUTE, value).apply()

    /** 任务结束时刻（elapsedRealtime），0 表示当前没有任务 */
    var endElapsed: Long
        get() = sp.getLong(KEY_END, 0L)
        set(value) = sp.edit().putLong(KEY_END, value).apply()

    /** 任务结束时刻（墙钟），用于重启后重建 elapsedRealtime 截止时间 */
    var endWall: Long
        get() = sp.getLong(KEY_END_WALL, 0L)
        set(value) = sp.edit().putLong(KEY_END_WALL, value).apply()

    /** 一次性写入两个截止时间，避免读到只有其中一个的中间状态 */
    fun setDeadline(elapsed: Long, wall: Long) {
        sp.edit()
            .putLong(KEY_END, elapsed)
            .putLong(KEY_END_WALL, wall)
            .apply()
    }

    /** 结束当前任务，同时清空两个截止时间 */
    fun clearTimer() {
        sp.edit()
            .putLong(KEY_END, 0L)
            .putLong(KEY_END_WALL, 0L)
            .apply()
    }

    /** 供 Compose 页面监听定时/执行结果等变化（同一进程，回调在主线程） */
    fun registerChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        sp.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        sp.unregisterOnSharedPreferenceChangeListener(listener)
    }

    /** 兜底静音前的原始音量，-1 表示当前没有处于静音状态 */
    var mutedOriginalVolume: Int
        get() = sp.getInt(KEY_MUTED_VOL, -1)
        set(value) = sp.edit().putInt(KEY_MUTED_VOL, value).apply()

    /** 最近一次执行结果 */
    var lastReport: String
        get() = sp.getString(KEY_REPORT, "") ?: ""
        set(value) = sp.edit().putString(KEY_REPORT, value).apply()

    /**
     * 抢占执行权：服务和闹钟两条触发路径只会有一条真正执行。
     * @return true 表示当前调用方抢到了执行权
     */
    @SuppressLint("ApplySharedPref") // 抢占结果必须同步落盘，不能等异步 apply
    fun tryClaim(endToken: Long): Boolean = synchronized(lock) {
        if (sp.getLong(KEY_HANDLED, -1L) == endToken) return false
        sp.edit().putLong(KEY_HANDLED, endToken).commit()
        return true
    }

    fun isRunning(): Boolean = endElapsed > 0

    companion object {
        private const val KEY_DURATION = "duration_min"
        private const val KEY_SMART = "smart_mode"
        private const val KEY_SMART_MAX = "smart_max_wait"
        private const val KEY_FORCE_MUTE = "force_mute"
        private const val KEY_END = "end_elapsed"
        private const val KEY_END_WALL = "end_wall"
        private const val KEY_MUTED_VOL = "muted_original_volume"
        private const val KEY_REPORT = "last_report"
        private const val KEY_HANDLED = "handled_end"
    }
}
