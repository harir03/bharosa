package app.bharosa.core.access

/**
 * The pointer Bharosa draws over another app's page (app/access/Overlay.kt):
 * an arrow cursor that glides to the control the person should press (guided
 * mode) or that Bharosa is about to press (step-by-step tasks), then gives one
 * short press pulse. Pure maths here so it runs on a plain JVM; all positions
 * are in pixels in the overlay window's own coordinates.
 *
 * The cursor is drawn with its tip at [Pt]; its body hangs down and to the
 * right of the tip, mirrored when that would leave the screen ([facing]).
 */
object CursorPath {
    /** How long a glide takes. */
    const val GLIDE_MS = 450L
    /** How long the press pulse (a circle that grows and fades once) takes; glide + pulse stay under TapJob.POINT_MS. */
    const val PRESS_MS = 420L

    data class Pt(val x: Float, val y: Float)

    /** Which way the cursor's body hangs from its tip: +1 right/down, -1 left/up. */
    data class Facing(val dx: Int, val dy: Int)

    /** A rectangle in floats (the target, the cursor body, the words bubble). */
    data class Area(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val width get() = right - left
        val height get() = bottom - top
        fun overlaps(o: Area) = left < o.right && o.left < right && top < o.bottom && o.top < bottom
    }

    fun area(b: Box, dx: Float = 0f, dy: Float = 0f) =
        Area(b.left - dx, b.top - dy, b.right - dx, b.bottom - dy)

    /** Keeps a point on the screen (0..w, 0..h). */
    fun clamp(p: Pt, w: Int, h: Int): Pt =
        Pt(p.x.coerceIn(0f, w.toFloat().coerceAtLeast(0f)), p.y.coerceIn(0f, h.toFloat().coerceAtLeast(0f)))

    /** Where the tip ends for a target: the target's centre, so the tip touches it, kept on screen. */
    fun tipFor(target: Area, w: Int, h: Int): Pt =
        clamp(Pt((target.left + target.right) / 2f, (target.top + target.bottom) / 2f), w, h)

    /** The body hangs right and down, unless that would run off the right or bottom edge. */
    fun facing(tip: Pt, size: Float, w: Int, h: Int): Facing =
        Facing(if (tip.x + size > w && tip.x - size >= 0) -1 else 1, if (tip.y + size > h && tip.y - size >= 0) -1 else 1)

    /** The square the cursor's body covers, for a tip, its size and facing. */
    fun body(tip: Pt, size: Float, f: Facing): Area {
        val x2 = tip.x + f.dx * size; val y2 = tip.y + f.dy * size
        return Area(minOf(tip.x, x2), minOf(tip.y, y2), maxOf(tip.x, x2), maxOf(tip.y, y2))
    }

    /** Ease-out (cubic): fast at the start, slowing as it lands. t is clamped to 0..1. */
    fun ease(t: Float): Float { val u = 1f - t.coerceIn(0f, 1f); return 1f - u * u * u }

    /**
     * How long the glide from [from] to [to] lasts: 0 for a first appearance
     * (no [from]), a glide of zero length, or reduced motion (the cursor jumps).
     */
    fun durationMs(from: Pt?, to: Pt, reducedMotion: Boolean): Long =
        if (from == null || reducedMotion || (from.x == to.x && from.y == to.y)) 0L else GLIDE_MS

    /** The tip at [elapsedMs] into a glide; at the target once the glide is over or has no length. */
    fun at(from: Pt?, to: Pt, elapsedMs: Long, durationMs: Long = GLIDE_MS): Pt {
        if (from == null || durationMs <= 0L || elapsedMs >= durationMs) return to
        val k = ease(elapsedMs.coerceAtLeast(0L).toFloat() / durationMs)
        return Pt(from.x + (to.x - from.x) * k, from.y + (to.y - from.y) * k)
    }

    /** The press pulse at [elapsedMs] after arrival: progress 0..1, or null once it is over. */
    fun press(elapsedMs: Long, durationMs: Long = PRESS_MS): Float? =
        if (elapsedMs < 0L || elapsedMs >= durationMs || durationMs <= 0L) null else elapsedMs.toFloat() / durationMs

    /**
     * Where the words bubble goes (its left and top), so it never covers the
     * target or the cursor: above both if there is room, else below, else on
     * the side with more room; always kept on screen, centred on the tip
     * across. [minTop] keeps it under the status bar. [below] tries under
     * them first (the caption boxes of UI draft 4), then above.
     */
    fun bubble(
        target: Area, tip: Pt, f: Facing, cursorSize: Float,
        bw: Float, bh: Float, w: Int, h: Int, gap: Float, minTop: Float = 0f, below: Boolean = false,
    ): Pt {
        val c = body(tip, cursorSize, f)
        val spanTop = minOf(target.top, c.top); val spanBottom = maxOf(target.bottom, c.bottom)
        val above = spanTop - gap - bh
        val under = spanBottom + gap
        val roomAbove = spanTop - gap - minTop
        val roomBelow = h - spanBottom - gap
        val top = when {
            below && under + bh <= h -> under
            above >= minTop -> above
            under + bh <= h -> under
            roomAbove >= roomBelow -> above
            else -> under
        }
        val maxTop = (h - bh).coerceAtLeast(minTop)
        val maxLeft = (w - bw).coerceAtLeast(0f)
        return Pt((tip.x - bw / 2f).coerceIn(0f, maxLeft), top.coerceIn(minTop.coerceAtMost(maxTop), maxTop))
    }
}
