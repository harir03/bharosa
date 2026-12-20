package app.bharosa.core.voice

/**
 * The mic button's timing (built 20 Dec on Hari's ask "hold to talk"):
 * press and hold records and letting go sends; a short tap still works as
 * before, listening until the person stops speaking, and a tap while
 * listening stops it.
 *
 * - Press: if Bharosa is talking, its speech stops first ([Act.HUSH], barge-in).
 *   If it was not listening, listening starts at once ([Act.START]), so no
 *   word is lost while the press is judged.
 * - Release after [holdMs] or more: a hold, so what was heard is sent now
 *   ([Act.SEND]).
 * - Release sooner: a tap. If the press started listening, it goes on until
 *   the recognizer hears silence ([Act.KEEP]). If it was already listening,
 *   the tap stops it ([Act.STOP]).
 * - A second press within [bounceMs] of the last release is ignored (a shaky
 *   double press). A cancelled touch (the system took it) sends a hold and
 *   keeps a tap, so speech is never thrown away.
 *
 * Pure timing; app/voice/HoldToTalkTouch.kt feeds it touch events.
 */
class HoldToTalk(val holdMs: Long = HOLD_MS, val bounceMs: Long = BOUNCE_MS) {

    enum class Act { HUSH, START, SEND, KEEP, STOP }

    private var downAt = -1L
    private var wasListening = false
    private var lastUpAt = Long.MIN_VALUE / 2

    val pressed: Boolean get() = downAt >= 0

    /** Finger down. [listening]: the mic is open now; [speaking]: Bharosa is talking. */
    fun down(now: Long, listening: Boolean, speaking: Boolean): List<Act> {
        if (pressed || now - lastUpAt < bounceMs) return emptyList()
        downAt = now
        wasListening = listening
        val acts = mutableListOf<Act>()
        if (speaking) acts += Act.HUSH
        if (!listening) acts += Act.START
        return acts
    }

    /** True once the press has lasted long enough to count as a hold (the app can show "release to send"). */
    fun holding(now: Long): Boolean = pressed && !wasListening && now - downAt >= holdMs

    /** Finger up. */
    fun up(now: Long): Act? {
        if (!pressed) return null
        val held = now - downAt
        val was = wasListening
        downAt = -1
        lastUpAt = now
        return when {
            was -> Act.STOP
            held >= holdMs -> Act.SEND
            else -> Act.KEEP
        }
    }

    /** The touch was cancelled (a scroll took it, the window lost focus). */
    fun cancel(now: Long): Act? {
        if (!pressed) return null
        val held = now - downAt
        val was = wasListening
        downAt = -1
        lastUpAt = now
        return when {
            was -> null            // it was already listening and stays so
            held >= holdMs -> Act.SEND
            else -> Act.KEEP
        }
    }

    companion object {
        /** Long enough that an older person's slow tap is still a tap. */
        const val HOLD_MS = 600L
        const val BOUNCE_MS = 250L
    }
}
