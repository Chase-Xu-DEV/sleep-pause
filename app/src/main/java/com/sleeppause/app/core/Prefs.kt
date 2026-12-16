package com.sleeppause.app.core

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences

/**
 * Tiny wrapper around SharedPreferences.
 *
 * [endElapsed] is a monotonic deadline (SystemClock.elapsedRealtime) used while
 * the process stays alive. [endWall] is the same deadline in wall-clock time and
 * lets the timer survive a reboot, after which elapsedRealtime() restarts.
 */
class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    var durationMin: Int
        get() = sp.getInt(KEY_DURATION, 60)
        set(value) = sp.edit().putInt(KEY_DURATION, value).apply()

    var smartMode: Boolean
        get() = sp.getBoolean(KEY_SMART, true)
        set(value) = sp.edit().putBoolean(KEY_SMART, value).apply()

    var smartMaxWaitMin: Int
        get() = sp.getInt(KEY_SMART_MAX, 120)
        set(value) = sp.edit().putInt(KEY_SMART_MAX, value).apply()

    var forceMute: Boolean
        get() = sp.getBoolean(KEY_FORCE_MUTE, true)
        set(value) = sp.edit().putBoolean(KEY_FORCE_MUTE, value).apply()

    var endElapsed: Long
        get() = sp.getLong(KEY_END, 0L)
        set(value) = sp.edit().putLong(KEY_END, value).apply()

    var endWall: Long
        get() = sp.getLong(KEY_END_WALL, 0L)
        set(value) = sp.edit().putLong(KEY_END_WALL, value).apply()

    var mutedOriginalVolume: Int
        get() = sp.getInt(KEY_MUTED_VOL, -1)
        set(value) = sp.edit().putInt(KEY_MUTED_VOL, value).apply()

    var lastReport: String
        get() = sp.getString(KEY_REPORT, "").orEmpty()
        set(value) = sp.edit().putString(KEY_REPORT, value).apply()

    /** Stores both deadlines in a single editor transaction. */
    fun setDeadline(elapsed: Long, wall: Long) {
        sp.edit()
            .putLong(KEY_END, elapsed)
            .putLong(KEY_END_WALL, wall)
            .apply()
    }

    /** Clears both deadlines, ending the current timer. */
    fun clearTimer() {
        sp.edit()
            .putLong(KEY_END, 0L)
            .putLong(KEY_END_WALL, 0L)
            .apply()
    }

    /**
     * Returns true exactly once for a given [endToken], so the alarm receiver
     * and the foreground service cannot both execute the same timer.
     */
    @SuppressLint("ApplySharedPref") // commit() must persist before the claim returns
    fun tryClaim(endToken: Long): Boolean = synchronized(lock) {
        if (sp.getLong(KEY_HANDLED, -1L) == endToken) {
            false
        } else {
            sp.edit().putLong(KEY_HANDLED, endToken).commit()
            true
        }
    }

    val isRunning: Boolean
        get() = endElapsed > 0

    private companion object {
        const val PREFS_NAME = "sleep_pause"
        const val KEY_DURATION = "duration_min"
        const val KEY_SMART = "smart_mode"
        const val KEY_SMART_MAX = "smart_max_wait"
        const val KEY_FORCE_MUTE = "force_mute"
        const val KEY_END = "end_elapsed"
        const val KEY_END_WALL = "end_wall"
        const val KEY_MUTED_VOL = "muted_original_volume"
        const val KEY_REPORT = "last_report"
        const val KEY_HANDLED = "handled_end"
    }
}
