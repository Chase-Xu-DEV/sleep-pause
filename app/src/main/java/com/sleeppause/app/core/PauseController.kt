package com.sleeppause.app.core

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import com.sleeppause.app.service.MediaNotificationListener
import com.sleeppause.app.util.isNotificationListenerEnabled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 停止当前所有媒体播放。
 *
 * 三层手段（从温和到强硬）：
 *  1. 通过媒体会话（需要「通知使用权」）直接对播放器发 pause，这是最精准的方式；
 *  2. 抢占音频焦点：播放一段无声音频并持有焦点，系统会让其他播放器收到 AUDIOFOCUS_LOSS 而暂停，
 *     对微信小程序这类没有媒体通知的播放同样有效；
 *  3. 若以上都失败，把媒体音量降到 0（宁可没声音，也不能响一整夜）。
 */
object PauseController {

    private const val FOCUS_HOLD_MS = 12_000L
    private const val QUICK_HOLD_MS = 6_000L

    data class Report(
        val timeText: String,
        val lines: List<String>,
        val success: Boolean,
        val muted: Boolean
    ) {
        fun toText(): String = buildString {
            append(timeText)
            lines.forEach { append('\n').append(it) }
        }
    }

    /**
     * @param thorough true = 完整流程（两轮抢焦点，服务里用）；
     *                 false = 快速流程（一轮，约 7 秒，闹钟广播里用，避免广播超时被系统打断）
     */
    suspend fun stopAll(
        context: Context,
        prefs: Prefs,
        thorough: Boolean = true
    ): Report = withContext(Dispatchers.Main) {
        val app = context.applicationContext
        val audio = app.getSystemService(AudioManager::class.java)
        val lines = mutableListOf<String>()
        var muted = false

        // ① 通过媒体会话直接暂停
        val paused = pauseActiveSessions(app)
        lines += if (paused.isEmpty()) {
            "① 媒体会话：没有可直接控制的播放会话"
        } else {
            "① 已通过媒体会话暂停：" + paused.joinToString("、")
        }

        // ② 抢占音频焦点
        val rounds = if (thorough) 2 else 1
        val holdMs = if (thorough) FOCUS_HOLD_MS else QUICK_HOLD_MS
        var stillPlaying = true
        for (round in 1..rounds) {
            val isLastRound = round == rounds
            val activeBefore = audio.isMusicActive
            val needMute = isLastRound && activeBefore && prefs.forceMute

            val muteAction: (suspend () -> Unit)? = if (needMute) {
                {
                    // 此刻本应用是「活跃播放器」，Android 12+ 才允许在后台调节音量
                    val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                    if (prefs.mutedOriginalVolume < 0) prefs.mutedOriginalVolume = current
                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
                }
            } else {
                null
            }
            occupyAudioOutput(app, holdMs, onActive = muteAction)

            delay(700)
            stillPlaying = audio.isMusicActive
            if (needMute) muted = true
            lines += "② 第 $round 轮：抢占音频焦点 ${holdMs / 1000} 秒 → " + when {
                needMute -> "仍未停下，已把媒体音量降到 0"
                stillPlaying -> "检测到仍有声音"
                else -> "已无声音"
            }
            if (!stillPlaying) break
        }

        // ③ 结果
        when {
            muted -> lines += "③ 已静音兜底：早上打开本应用点「恢复媒体音量」即可还原"
            !stillPlaying -> lines += "③ 确认已停止播放"
            else -> lines += "③ 无法确认是否停止（兜底静音已关闭）"
        }

        Report(nowText(), lines, !stillPlaying && !muted, muted)
    }

    /** 对所有正在播放的媒体会话发送暂停指令，返回被暂停的应用名 */
    private fun pauseActiveSessions(context: Context): List<String> {
        if (!isNotificationListenerEnabled(context)) return emptyList()
        val msm = context.getSystemService(MediaSessionManager::class.java) ?: return emptyList()
        val controllers: List<MediaController> = try {
            msm.getActiveSessions(ComponentName(context, MediaNotificationListener::class.java))
        } catch (e: Exception) {
            emptyList()
        }
        val names = mutableListOf<String>()
        for (controller in controllers) {
            if (controller.packageName == context.packageName) continue
            val state = controller.playbackState?.state ?: PlaybackState.STATE_NONE
            val active = state in setOf(
                PlaybackState.STATE_PLAYING,
                PlaybackState.STATE_BUFFERING,
                PlaybackState.STATE_CONNECTING,
                PlaybackState.STATE_FAST_FORWARDING,
                PlaybackState.STATE_REWINDING,
                PlaybackState.STATE_SKIPPING_TO_NEXT,
                PlaybackState.STATE_SKIPPING_TO_PREVIOUS
            )
            if (active) {
                runCatching { controller.transportControls.pause() }
                names += appLabel(context, controller.packageName)
            }
        }
        return names
    }

    /**
     * 播放一段无声音频并持有音频焦点 [holdMs] 毫秒。
     * 在此期间本应用是「活跃播放器」，因此也允许在后台调节音量。
     */
    private suspend fun occupyAudioOutput(
        context: Context,
        holdMs: Long,
        onActive: (suspend () -> Unit)? = null
    ) {
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener { }
            .build()
        runCatching { audio.requestAudioFocus(request) }

        val track = createSilentTrack()
        try {
            runCatching { track.play() }
            coroutineScope {
                val feeder = launch(Dispatchers.Default) {
                    val silence = ShortArray(2048)
                    while (isActive) {
                        runCatching { track.write(silence, 0, silence.size) }
                        delay(250)
                    }
                }
                try {
                    delay(700)
                    onActive?.invoke()
                    delay(holdMs)
                } finally {
                    feeder.cancel()
                }
            }
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
            runCatching { audio.abandonAudioFocusRequest(request) }
        }
    }

    private fun createSilentTrack(): AudioTrack {
        val sampleRate = 44100
        val minBuffer = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)
        val format = AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(format)
            .setBufferSizeInBytes(minBuffer)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    /** 恢复被兜底静音掉的媒体音量，返回是否确实恢复了 */
    fun restoreVolume(context: Context, prefs: Prefs): Boolean {
        val saved = prefs.mutedOriginalVolume
        if (saved < 0) return false
        val audio = context.getSystemService(AudioManager::class.java) ?: return false
        val restored = runCatching {
            audio.setStreamVolume(
                AudioManager.STREAM_MUSIC, saved, AudioManager.FLAG_SHOW_UI
            )
        }.isSuccess
        if (restored) {
            prefs.mutedOriginalVolume = -1
            Notifier.cancel(context, Notifier.ID_MUTED)
        }
        return restored
    }

    fun isMuted(prefs: Prefs): Boolean = prefs.mutedOriginalVolume >= 0

    private fun appLabel(context: Context, pkg: String): String = try {
        val info = context.packageManager.getApplicationInfo(pkg, 0)
        context.packageManager.getApplicationLabel(info).toString()
    } catch (e: PackageManager.NameNotFoundException) {
        pkg
    }

    private fun nowText(): String =
        SimpleDateFormat("MM-dd HH:mm:ss", Locale.CHINA).format(Date())
}
