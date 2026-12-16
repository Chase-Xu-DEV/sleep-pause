package com.sleeppause.app.core

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import com.sleeppause.app.service.MediaNotificationListener
import com.sleeppause.app.util.isNotificationListenerEnabled
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Tries to stop whatever is currently playing.
 *
 * Three mechanisms are attempted, from gentle to forceful:
 *  1. Pause active MediaSession controllers through the notification listener.
 *  2. Play silence while holding audio focus, asking other players to pause.
 *  3. If [Prefs.forceMute] is enabled and sound is still active, set the media
 *     stream volume to zero and remember the previous value for later restore.
 */
object PauseController {
    private const val FOCUS_HOLD_MS = 12_000L
    private const val QUICK_HOLD_MS = 6_000L

    data class Report(
        val timeText: String,
        val lines: List<String>,
        val success: Boolean,
        val muted: Boolean,
    ) {
        fun toText(): String = buildString {
            append(timeText)
            lines.forEach { append('\n').append(it) }
        }
    }

    /**
     * @param thorough true runs up to two focus-hold rounds (24 s total);
     *                 false runs one 6 s round. Both paths can mute as a fallback.
     */
    suspend fun stopAll(
        context: Context,
        prefs: Prefs,
        thorough: Boolean = true,
    ): Report = withContext(Dispatchers.Main) {
        val app = context.applicationContext
        val audio = app.getSystemService(AudioManager::class.java)
            ?: return@withContext Report(
                timeText = nowText(),
                lines = listOf("① 无法访问音频服务"),
                success = false,
                muted = false,
            )

        val lines = mutableListOf<String>()
        var muted = false
        var stillPlaying = true

        val paused = pauseActiveSessions(app)
        lines += if (paused.isEmpty()) {
            "① 媒体会话：没有可直接控制的播放会话"
        } else {
            "① 已通过媒体会话暂停：${paused.joinToString("、")}"
        }

        val rounds = if (thorough) 2 else 1
        val holdMs = if (thorough) FOCUS_HOLD_MS else QUICK_HOLD_MS
        var round = 1
        while (round <= rounds) {
            val activeBefore = audio.isMusicActive
            val isLastRound = round == rounds

            // During non-final rounds, mute early only when playback was already
            // active before we asked for focus. The final attempt mutes after the
            // hold, if the app still reports active playback.
            var needMute = false
            val muteAction: (suspend () -> Unit)? =
                if (!isLastRound && activeBefore && prefs.forceMute) {
                    needMute = true
                    { muteMedia(audio, prefs) }
                } else {
                    null
                }

            occupyAudioOutput(app, holdMs, muteAction)
            delay(700)

            stillPlaying = audio.isMusicActive
            if (needMute) muted = true

            var resultText = when {
                needMute -> "仍未停下，已把媒体音量降到 0"
                stillPlaying -> "检测到仍有声音"
                else -> "已无声音"
            }

            // Crucially, this also covers the quick one-round path used by the
            // alarm receiver. Without it, the advertised mute fallback would
            // never run for a normal timer expiry.
            if (isLastRound && stillPlaying && prefs.forceMute) {
                muteMedia(audio, prefs)
                muted = true
                resultText = "仍未停下，已把媒体音量降到 0"
            }

            lines += "② 第 $round 轮：抢占音频焦点 ${holdMs / 1000} 秒 → $resultText"

            if (!stillPlaying || round == rounds) break
            round++
        }

        lines += when {
            muted -> "③ 已静音兜底：早上打开本应用点「恢复媒体音量」即可还原"
            stillPlaying -> "③ 无法确认是否停止（兜底静音已关闭）"
            else -> "③ 确认已停止播放"
        }

        Report(
            timeText = nowText(),
            lines = lines,
            // "success" means no active media stream remains. Muting is tracked
            // separately because it still requires a manual volume restore.
            success = !stillPlaying,
            muted = muted,
        )
    }

    private suspend fun occupyAudioOutput(
        context: Context,
        holdMs: Long,
        onActive: (suspend () -> Unit)?,
    ) {
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        val attributes = mediaAttributes()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes)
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

    private fun mediaAttributes(): AudioAttributes =
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

    private fun createSilentTrack(): AudioTrack {
        val minBuffer = maxOf(
            AudioTrack.getMinBufferSize(
                44_100,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ),
            4096,
        )
        val format = AudioFormat.Builder()
            .setSampleRate(44_100)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        return AudioTrack.Builder()
            .setAudioAttributes(mediaAttributes())
            .setAudioFormat(format)
            .setBufferSizeInBytes(minBuffer)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    private fun pauseActiveSessions(context: Context): List<String> {
        if (!isNotificationListenerEnabled(context)) return emptyList()
        val manager = context.getSystemService(MediaSessionManager::class.java)
            ?: return emptyList()
        val sessions = try {
            manager.getActiveSessions(
                ComponentName(context, MediaNotificationListener::class.java),
            )
        } catch (_: Exception) {
            return emptyList()
        }

        val activeStates = setOf(
            PlaybackState.STATE_PLAYING,
            PlaybackState.STATE_CONNECTING,
            PlaybackState.STATE_SKIPPING_TO_NEXT,
            PlaybackState.STATE_BUFFERING,
            PlaybackState.STATE_ERROR,
            PlaybackState.STATE_FAST_FORWARDING,
            PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM,
        )

        val names = mutableListOf<String>()
        for (controller in sessions) {
            if (controller.packageName == context.packageName) continue
            val state = controller.playbackState?.state ?: PlaybackState.STATE_NONE
            if (state !in activeStates) continue
            runCatching { controller.transportControls.pause() }
            names += appLabel(context, controller.packageName)
        }
        return names
    }

    private fun muteMedia(audio: AudioManager, prefs: Prefs) {
        val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (prefs.mutedOriginalVolume < 0) {
            prefs.mutedOriginalVolume = current
        }
        runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0) }
    }

    /**
     * Restores the media volume saved by [muteMedia].
     *
     * @return true when a volume was restored.
     */
    fun restoreVolume(context: Context, prefs: Prefs): Boolean {
        val saved = prefs.mutedOriginalVolume
        if (saved < 0) return false
        val audio = context.getSystemService(AudioManager::class.java) ?: return false
        val restored = runCatching {
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, saved, AudioManager.FLAG_SHOW_UI)
        }.isSuccess

        if (restored) {
            prefs.mutedOriginalVolume = -1
            Notifier.cancel(context, Notifier.ID_MUTED)
        }
        return restored
    }

    fun isMuted(prefs: Prefs): Boolean = prefs.mutedOriginalVolume >= 0

    private fun appLabel(context: Context, packageName: String): String = try {
        val info = context.packageManager.getApplicationInfo(packageName, 0)
        context.packageManager.getApplicationLabel(info).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        packageName
    }

    internal fun nowText(): String =
        SimpleDateFormat("MM-dd HH:mm:ss", Locale.CHINA).format(Date())
}
