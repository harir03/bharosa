package app.bharosa.core.access

/**
 * The floating mic (slide 7): a round button that stays on the screen over
 * other apps while Bharosa's accessibility service is on. A tap opens
 * Bharosa listening; a drag moves it, and on release it goes to the nearer
 * side of the screen so it never sits over the middle of a page. It is
 * hidden while Bharosa presses a switch itself (TapJob), so it can never be
 * under a press. Pure rules here; the window is app/access/MicBubble.kt.
 */
object Bubble {
    /** A press that moved less than this (dp) and lasted under [TAP_MS] is a tap. */
    const val SLOP_DP = 10f
    const val TAP_MS = 400L
    const val SIZE_DP = 64

    fun isTap(dxPx: Float, dyPx: Float, ms: Long, density: Float): Boolean {
        val slop = SLOP_DP * density
        return ms < TAP_MS && dxPx * dxPx + dyPx * dyPx <= slop * slop
    }

    /** x of the bubble's left edge after release: 0 (left) or screen width minus its size (right). */
    fun snapX(leftPx: Int, sizePx: Int, screenWidthPx: Int): Int =
        if (leftPx + sizePx / 2 < screenWidthPx / 2) 0 else (screenWidthPx - sizePx).coerceAtLeast(0)

    /** Keeps the bubble fully on the screen top to bottom. */
    fun clampY(topPx: Int, sizePx: Int, screenHeightPx: Int): Int =
        topPx.coerceIn(0, (screenHeightPx - sizePx).coerceAtLeast(0))
}
