package com.example.data.media

import android.content.Context
import android.media.AudioManager
import android.media.RingtoneManager
import android.media.ToneGenerator
import com.example.data.model.NotificationTonePreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Lightweight, Robolectric-safe in-app audio cue player respecting [NotificationTonePreset]
 * and the user's in-app sound preference.
 */
object WesalSoundPlayer {
    private val soundScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun playSendCue(enabled: Boolean, tone: NotificationTonePreset) {
        if (!enabled || tone == NotificationTonePreset.SILENT) return
        val toneType = when (tone) {
            NotificationTonePreset.CRYSTAL_CHIME -> ToneGenerator.TONE_PROP_ACK
            NotificationTonePreset.SOFT_PULSE -> ToneGenerator.TONE_PROP_BEEP
            NotificationTonePreset.AURORA_DROP -> ToneGenerator.TONE_SUP_PIP
            NotificationTonePreset.SYSTEM_DEFAULT -> ToneGenerator.TONE_PROP_BEEP
            NotificationTonePreset.SILENT -> return
        }
        playToneSafely(toneType, tone.toneDurationMs.coerceAtMost(95))
    }

    fun playReceiveCue(enabled: Boolean, tone: NotificationTonePreset, context: Context? = null) {
        if (!enabled || tone == NotificationTonePreset.SILENT) return
        if (tone == NotificationTonePreset.SYSTEM_DEFAULT && context != null) {
            soundScope.launch {
                val playedSystem = runCatching {
                    val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    if (uri != null) {
                        val ringtone = RingtoneManager.getRingtone(context.applicationContext, uri)
                        ringtone?.play()
                        delay(700L)
                        ringtone?.stop()
                        true
                    } else false
                }.getOrDefault(false)
                if (!playedSystem) {
                    playToneSafely(ToneGenerator.TONE_PROP_BEEP2, 110)
                }
            }
            return
        }
        val toneType = when (tone) {
            NotificationTonePreset.CRYSTAL_CHIME -> ToneGenerator.TONE_PROP_BEEP2
            NotificationTonePreset.SOFT_PULSE -> ToneGenerator.TONE_PROP_ACK
            NotificationTonePreset.AURORA_DROP -> ToneGenerator.TONE_SUP_CONFIRM
            NotificationTonePreset.SYSTEM_DEFAULT -> ToneGenerator.TONE_PROP_BEEP2
            NotificationTonePreset.SILENT -> return
        }
        playToneSafely(toneType, tone.toneDurationMs)
    }

    fun playReactionCue(enabled: Boolean, tone: NotificationTonePreset) {
        if (!enabled || tone == NotificationTonePreset.SILENT) return
        playToneSafely(ToneGenerator.TONE_PROP_BEEP, 55)
    }

    fun previewTone(context: Context?, tone: NotificationTonePreset) {
        if (tone == NotificationTonePreset.SILENT) return
        playReceiveCue(enabled = true, tone = tone, context = context)
    }

    private fun playToneSafely(toneType: Int, durationMs: Int) {
        if (durationMs <= 0) return
        soundScope.launch {
            runCatching {
                val generator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 55)
                try {
                    generator.startTone(toneType, durationMs)
                    delay(durationMs.toLong() + 40L)
                } finally {
                    generator.release()
                }
            }
        }
    }
}
