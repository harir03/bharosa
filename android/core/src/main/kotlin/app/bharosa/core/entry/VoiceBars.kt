package app.bharosa.core.entry

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * How loud the person is speaking, as one number from 0 (silence) to 1
 * (loud), from either voice engine: Android's recognizer reports RMS in dB
 * (about -2 to 10), and Bharosa's own recognizer reads raw samples.
 */
object VoiceLevel {
    /** Android's onRmsChanged range in practice: below [RMS_QUIET] is silence, [RMS_LOUD] is a loud voice. */
    const val RMS_QUIET = 0f
    const val RMS_LOUD = 10f

    /** Raw audio: below [DBFS_QUIET] is silence, [DBFS_LOUD] is a loud voice close to the phone. */
    const val DBFS_QUIET = -55f
    const val DBFS_LOUD = -12f

    fun fromRmsDb(rmsDb: Float): Float =
        if (rmsDb.isNaN()) 0f else ((rmsDb - RMS_QUIET) / (RMS_LOUD - RMS_QUIET)).coerceIn(0f, 1f)

    /** Samples in -1..1 (sherpa's float buffer). */
    fun fromSamples(samples: FloatArray, count: Int = samples.size): Float {
        val n = count.coerceAtMost(samples.size)
        if (n <= 0) return 0f
        var sum = 0.0
        for (i in 0 until n) sum += samples[i].toDouble() * samples[i]
        return fromDbfs(dbfs(sqrt(sum / n)))
    }

    /** 16-bit PCM samples. */
    fun fromPcm16(samples: ShortArray, count: Int = samples.size): Float {
        val n = count.coerceAtMost(samples.size)
        if (n <= 0) return 0f
        var sum = 0.0
        for (i in 0 until n) { val v = samples[i] / 32768.0; sum += v * v }
        return fromDbfs(dbfs(sqrt(sum / n)))
    }

    private fun dbfs(rms: Double): Float = if (rms <= 1e-9) -120f else (20 * log10(rms)).toFloat()

    private fun fromDbfs(db: Float): Float = ((db - DBFS_QUIET) / (DBFS_LOUD - DBFS_QUIET)).coerceIn(0f, 1f)
}

// Slightly longer than a 40 ms audio sample. Both rise and fall cover 90% in about 200 ms.
private const val SPRING_TIME_MS = 52f

/**
 * Five bars on the floating mic while Bharosa listens, moving with the voice.
 * One level comes in ([level]); each bar gets a share of it (the middle bar
 * tallest) with a small alternating wobble so the bars don't move as one
 * block. Each bar follows its target on a critically damped spring, so the
 * motion is smooth at any frame rate and comes to rest at zero in silence.
 * Display only: nothing here listens.
 */
class VoiceBars {
    val heights = FloatArray(BARS)
    private val targets = FloatArray(BARS)
    private val velocities = FloatArray(BARS)
    private var lastUpdate = -1L
    private var sample = 0

    /** A new loudness (0..1) at [nowMs]. Returns true when the bars were at rest and now need frames. */
    fun level(loudness: Float, nowMs: Long): Boolean {
        val l = if (loudness.isNaN()) 0f else loudness.coerceIn(0f, 1f)
        sample++
        val bands = FloatArray(BARS) { i ->
            if (l == 0f) 0f else (l * SHAPE[i] * WOBBLE[(i + sample) % WOBBLE.size]).coerceIn(0f, 1f)
        }
        return bands(bands, nowMs)
    }

    /** Per-bar targets (0..1). Returns true when the bars were at rest and now need frames. */
    fun bands(bands: FloatArray, nowMs: Long): Boolean {
        // Audio arrives between frames: follow the old targets up to this sample's time.
        advance(nowMs)
        var changed = false
        for (i in targets.indices) {
            val next = bands.getOrElse(i) { 0f }
            // Ignore tiny changes, but always let silence bring a bar back to zero.
            if (abs(next - targets[i]) >= .04f || (next == 0f && targets[i] != 0f)) {
                targets[i] = next
                changed = true
            }
        }
        if (!changed || lastUpdate >= 0) return false
        lastUpdate = nowMs
        return true
    }

    /** Moves the bars to [nowMs]. Returns whether another frame is needed. */
    fun advance(nowMs: Long): Boolean {
        if (lastUpdate < 0) return false
        if (nowMs <= lastUpdate) return true
        // Exact critically damped spring, velocity per spring time constant.
        val dt = (nowMs - lastUpdate) / SPRING_TIME_MS
        val decay = exp(-dt)
        var moving = false
        for (i in heights.indices) {
            val offset = heights[i] - targets[i]
            val step = (velocities[i] + offset) * dt
            val next = (offset + step) * decay
            val velocity = (velocities[i] - step) * decay
            if (abs(next) < .005f && abs(velocity) < .005f) {
                heights[i] = targets[i]
                velocities[i] = 0f
            } else {
                heights[i] = (targets[i] + next).coerceIn(0f, 1f)
                velocities[i] = velocity
                moving = true
            }
        }
        lastUpdate = if (moving) nowMs else -1L
        return moving
    }

    /** Back to rest at once (listening ended). */
    fun reset() {
        heights.fill(0f); targets.fill(0f); velocities.fill(0f); lastUpdate = -1L
    }

    /** Each bar's drawn height as a share of the tallest, never below [MIN_SHARE] so the bars stay visible. */
    fun drawn(i: Int): Float = MIN_SHARE + (1 - MIN_SHARE) * heights[i].coerceIn(0f, 1f)

    companion object {
        const val BARS = 5
        const val MIN_SHARE = 0.18f
        private val SHAPE = floatArrayOf(.55f, .8f, 1f, .8f, .55f)
        private val WOBBLE = floatArrayOf(1f, .78f, .92f, .7f)
    }
}
