package app.bharosa.core.access

import kotlin.math.PI
import kotlin.math.sin

/**
 * The pointer's gentle idle rocking while it waits on a control: one
 * continuous rocking phase through glides, presses and quick changes of
 * target, eased out when the pointer moves and back in when it rests.
 * With reduced motion (animations off in Settings) the angle is always 0.
 * Pure; app/access/Overlay rotates the pointer about its tip by [angle] degrees.
 */
class CursorIdle(private val reduced: Boolean = false) {
    companion object {
        const val PERIOD_MS = 4800L
        private const val FADE_OUT_MS = 150f
        private const val REST_MS = 240L
        private const val FADE_IN_MS = 480f
    }

    private var riseAt = 0L
    private var fallAt = 0L
    private var resumeAt = 0L

    fun reset() {
        resumeAt = 0L
    }

    /** The pointer starts a glide or a press at [now] lasting [duration] ms: rocking eases out, then back in after a short rest. */
    fun move(now: Long, duration: Long) {
        // Further moves extend the pause without restarting the fade out.
        if (now >= resumeAt) {
            riseAt = resumeAt
            fallAt = now
        }
        resumeAt = maxOf(resumeAt, now + duration + REST_MS)
    }

    /** Degrees to rotate the pointer about its tip at [now]; within about ±4. */
    fun angle(now: Long): Float {
        if (reduced) return 0f
        // If a move interrupts a fade in, continue that curve while easing it back to zero.
        val strength = if (now >= resumeAt) ease((now - resumeAt) / FADE_IN_MS)
            else ease((now - riseAt) / FADE_IN_MS) * (1f - ease((now - fallAt) / FADE_OUT_MS))
        val phase = (now % PERIOD_MS) * (2 * PI / PERIOD_MS)
        return (strength * (-3.5 * sin(phase) - .75 * sin(2 * phase))).toFloat()
    }

    private fun ease(progress: Float): Float {
        val x = progress.coerceIn(0f, 1f)
        return x * x * (3 - 2 * x)
    }
}
