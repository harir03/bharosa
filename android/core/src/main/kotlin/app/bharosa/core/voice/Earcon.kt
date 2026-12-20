package app.bharosa.core.voice

import kotlin.math.PI
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The short sounds when Bharosa starts and stops listening (built 20 Dec), so
 * the person knows when to speak without looking. A soft two-note chime: up
 * for "listening", down for "done". With the phone on silent or vibrate it
 * gives a gentle buzz instead, and never a sound.
 *
 * [pcm] makes the chime as 16-bit mono samples (sine notes with a smooth
 * start and end, so there is no click); the app plays them with AudioTrack.
 */
object Earcon {
    enum class Kind { START, STOP }
    /** The phone's ringer mode, as AudioManager reports it. */
    enum class Ringer { NORMAL, VIBRATE, SILENT }

    data class Cue(val sound: Boolean, val vibrateMs: Long, val amplitude: Int)

    /** Gentle: short and well under full strength (255). */
    private const val BUZZ_MS = 35L
    private const val BUZZ_AMPLITUDE = 70

    fun cue(ringer: Ringer): Cue = when (ringer) {
        Ringer.NORMAL -> Cue(sound = true, vibrateMs = 0, amplitude = 0)
        Ringer.VIBRATE, Ringer.SILENT -> Cue(sound = false, vibrateMs = BUZZ_MS, amplitude = BUZZ_AMPLITUDE)
    }

    const val RATE = 22_050
    /** Two notes of this length each. */
    const val NOTE_MS = 70
    private const val FADE_MS = 12
    /** Peak level: well below full scale, so the chime is soft. */
    private const val PEAK = 0.35

    /** Notes in Hz: a rising fifth to start, falling to stop. */
    fun notes(kind: Kind): Pair<Double, Double> = when (kind) {
        Kind.START -> 660.0 to 990.0
        Kind.STOP -> 990.0 to 660.0
    }

    fun pcm(kind: Kind, rate: Int = RATE): ShortArray {
        val (a, b) = notes(kind)
        val n = rate * NOTE_MS / 1000
        val fade = rate * FADE_MS / 1000
        val out = ShortArray(n * 2)
        for (note in 0..1) {
            val f = if (note == 0) a else b
            for (i in 0 until n) {
                val env = min(1.0, min(i.toDouble() / fade, (n - 1 - i).toDouble() / fade)).coerceAtLeast(0.0)
                val v = sin(2 * PI * f * i / rate) * env * PEAK
                out[note * n + i] = (v * Short.MAX_VALUE).roundToInt().toShort()
            }
        }
        return out
    }
}
