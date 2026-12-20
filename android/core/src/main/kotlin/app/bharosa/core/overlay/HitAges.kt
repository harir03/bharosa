package app.bharosa.core.overlay

import kotlin.math.abs

/**
 * When each button of a card over another app came to where it is on the
 * screen, so a touch that starts on a button that has only just appeared or
 * moved under the finger is not taken as a press (review 20 Dec). The step
 * task bar turns "Speak" into "Do it" in the same place when a step arrives,
 * the bar jumps between the top and the bottom of the screen, and the check
 * sheet turns "Ask Ravi" into "Send Ravi this screen?" with its Yes: a tap
 * meant for the old button, or for the app under a sheet that has just
 * risen, must not become the yes. A button that stays put with the same
 * words keeps its age when the card's words change around it.
 *
 * [update] takes the buttons in screen dp (the card's place on the screen
 * added). Pure; app/access/PaperCardView uses it.
 */
class HitAges(private val settleMs: Long = SETTLE_MS) {
    private var seen: Map<String, Pair<Hit, Long>> = emptyMap()

    /** The card's buttons as they are on the screen now. */
    fun update(hits: List<Hit>, nowMs: Long) {
        val before = seen
        seen = hits.associate { h ->
            val old = before[h.id]
            h.id to (h to if (old != null && same(old.first, h)) old.second else nowMs)
        }
    }

    /** True when a touch that went down at [downAtMs] on [id] may press it. */
    fun pressable(id: String, downAtMs: Long): Boolean = seen[id]?.let { downAtMs - it.second >= settleMs } ?: false

    private fun same(a: Hit, b: Hit) = a.label == b.label &&
        abs(a.l - b.l) < 1f && abs(a.t - b.t) < 1f && abs(a.r - b.r) < 1f && abs(a.b - b.b) < 1f

    companion object {
        /** Long enough to stop a tap already on its way; short against a deliberate press. */
        const val SETTLE_MS = 500L
    }
}
