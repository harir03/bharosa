package app.bharosa.core.ui

/**
 * The big mic: a tap toggles listening, a hold is push-to-talk.
 *
 * Press while idle: listening starts at once (no wait to find out which it is).
 * Release after [HOLD_MS] or more: it was a hold, so listening finishes and the
 * words go on. Release sooner: it was a tap, so listening carries on until the
 * person stops talking or taps Stop. Press while listening: that is the Stop
 * button, and listening finishes on release (what was heard is kept).
 */
object MicGesture {
    const val HOLD_MS = 450L

    enum class Act { START, FINISH, NONE }

    fun onPress(listening: Boolean): Act = if (listening) Act.NONE else Act.START

    fun onRelease(wasListeningAtPress: Boolean, heldMs: Long): Act = when {
        wasListeningAtPress -> Act.FINISH
        heldMs >= HOLD_MS -> Act.FINISH
        else -> Act.NONE
    }
}
