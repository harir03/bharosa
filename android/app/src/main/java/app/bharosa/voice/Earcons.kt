package app.bharosa.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import app.bharosa.core.voice.Earcon

/**
 * The listening chimes (core [Earcon]): a soft rising chime when Bharosa
 * starts listening and a falling one when it stops. On silent or vibrate the
 * phone gives a short, light buzz instead and makes no sound.
 *
 * Phone-only, untested.
 */
class Earcons(private val ctx: Context) {
    private val tracks = mutableMapOf<Earcon.Kind, AudioTrack>()

    fun play(kind: Earcon.Kind) {
        val am = ctx.getSystemService(AudioManager::class.java)
        val ringer = when (am?.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> Earcon.Ringer.SILENT
            AudioManager.RINGER_MODE_VIBRATE -> Earcon.Ringer.VIBRATE
            else -> Earcon.Ringer.NORMAL
        }
        val cue = Earcon.cue(ringer)
        try {
            if (cue.sound) chime(kind) else if (cue.vibrateMs > 0) buzz(cue.vibrateMs, cue.amplitude)
        } catch (_: RuntimeException) { }   // a chime that can't play never stops listening
    }

    private fun chime(kind: Earcon.Kind) {
        val t = tracks.getOrPut(kind) {
            val pcm = Earcon.pcm(kind)
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(Earcon.RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build().also { it.write(pcm, 0, pcm.size) }
        }
        if (t.playState == AudioTrack.PLAYSTATE_PLAYING) t.stop()
        t.reloadStaticData()
        t.play()
    }

    private fun buzz(ms: Long, amplitude: Int) {
        val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
            else @Suppress("DEPRECATION") ctx.getSystemService(Vibrator::class.java)
        if (v == null || !v.hasVibrator()) return
        val amp = if (v.hasAmplitudeControl()) amplitude else VibrationEffect.DEFAULT_AMPLITUDE
        v.vibrate(VibrationEffect.createOneShot(ms, amp))
    }

    fun release() {
        for (t in tracks.values) try { t.release() } catch (_: RuntimeException) { }
        tracks.clear()
    }
}
