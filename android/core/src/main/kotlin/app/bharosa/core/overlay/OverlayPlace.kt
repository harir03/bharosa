package app.bharosa.core.overlay

import app.bharosa.core.access.CursorPath

/**
 * Where the caption box and the step task bar go on the screen (draft 4):
 * the caption beside its control, under it when there is room, else above,
 * never over the control or the cursor; the task bar at the bottom unless
 * the control is in the lower half, then at the top. Any one unit (px or dp).
 */
object OverlayPlace {
    /** Cards are never laid out narrower than this, however big the phone's font size. */
    const val MIN_CARD_DP = 300f

    /**
     * How much bigger the cards draw for the phone's font size ([fontScale], Settings > Display):
     * the font scale, never below 1, and never so big that a card on a screen [screenWDp] wide
     * would be laid out narrower than [MIN_CARD_DP] (then as big as still fits).
     */
    fun scale(fontScale: Float, screenWDp: Float): Float =
        minOf(fontScale.takeIf { it.isFinite() } ?: 1f, screenWDp / MIN_CARD_DP).coerceAtLeast(1f)

    /** The caption box is the screen's width less [margin] each side, at most [max] wide. */
    fun captionWidth(screenW: Float, margin: Float, max: Float): Float = minOf(screenW - 2 * margin, max)

    /** The caption's left and top. No [target]: centred, at [minTop]. */
    fun caption(target: CursorPath.Area?, cursor: Float, cardW: Float, cardH: Float, screenW: Int, screenH: Int, gap: Float, minTop: Float): CursorPath.Pt {
        if (target == null) return CursorPath.Pt((screenW - cardW) / 2f, minTop)
        val tip = CursorPath.tipFor(target, screenW, screenH)
        val f = CursorPath.facing(tip, cursor, screenW, screenH)
        val p = CursorPath.bubble(target, tip, f, cursor, cardW, cardH, screenW, screenH, gap, minTop, below = true)
        // Centred like the draft's caption box when it spans most of the screen.
        return CursorPath.Pt(((screenW - cardW) / 2f).coerceAtLeast(0f).takeIf { cardW > screenW * 0.7f } ?: p.x, p.y)
    }

    /** The task bar's top: at the bottom (above [bottomInset]) unless [target] sits in the lower half, then under [minTop]. */
    fun bar(target: CursorPath.Area?, barH: Float, screenH: Int, minTop: Float, bottomInset: Float, margin: Float): Float {
        val bottom = screenH - bottomInset - margin - barH
        return if (target != null && (target.top + target.bottom) / 2f > screenH / 2f) minTop else bottom
    }
}
