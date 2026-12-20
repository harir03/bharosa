package app.bharosa.core.access

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Marks Bharosa can draw over any app, in black and white: a dashed white
 * box with corner ticks round a target, a white arrow, and a caption bubble
 * (black, #333 hairline, white words) beside the pointer. Pure geometry here;
 * app/access/Overlay draws it. Every white stroke gets a thin dark halo when
 * drawn, so it shows on white Settings pages too.
 */
sealed class Mark {
    /** Dashed white box with corner ticks round [box]. */
    data class Frame(val box: Box) : Mark()
    /** A white arrow from (fx, fy) to (tx, ty), screen pixels. */
    data class Arrow(val fx: Float, val fy: Float, val tx: Float, val ty: Float) : Mark()
    /** A caption bubble; beside [near] when given, else at the top. */
    data class Caption(val text: String, val near: Box? = null) : Mark()
}

data class Seg(val x1: Float, val y1: Float, val x2: Float, val y2: Float)

object MarkShapes {
    /** The two short lines of an arrow head at (tx, ty), [len] long, opening [spreadDeg] each side. */
    fun arrowHead(fx: Float, fy: Float, tx: Float, ty: Float, len: Float, spreadDeg: Double = 28.0): List<Seg> {
        val a = atan2((ty - fy).toDouble(), (tx - fx).toDouble())
        val s = Math.toRadians(spreadDeg)
        return listOf(a + Math.PI - s, a + Math.PI + s).map { b ->
            Seg(tx, ty, tx + (len * cos(b)).toFloat(), ty + (len * sin(b)).toFloat())
        }
    }

    /** Eight short lines at the corners of [box] grown by [pad], each [tick] long. */
    fun cornerTicks(box: Box, pad: Float, tick: Float): List<Seg> {
        val l = box.left - pad; val t = box.top - pad; val r = box.right + pad; val b = box.bottom + pad
        return listOf(
            Seg(l, t, l + tick, t), Seg(l, t, l, t + tick),
            Seg(r, t, r - tick, t), Seg(r, t, r, t + tick),
            Seg(l, b, l + tick, b), Seg(l, b, l, b - tick),
            Seg(r, b, r - tick, b), Seg(r, b, r, b - tick),
        )
    }

    /**
     * An arrow pointing at [target] from the side with more room, toward the
     * screen's middle: it ends [gap] outside the box and is [length] long,
     * kept on a [w] x [h] screen.
     */
    fun arrowTo(target: Box, w: Int, h: Int, length: Float, gap: Float): Mark.Arrow {
        val cx = target.centerX.toFloat(); val cy = target.centerY.toFloat()
        var dx = w / 2f - cx; var dy = h / 2f - cy
        val n = hypot(dx, dy)
        if (n < 1f) { dx = 0f; dy = 1f } else { dx /= n; dy /= n }
        // Leave the box: the distance from its centre to its edge along (dx, dy), plus the gap.
        val hw = (target.right - target.left) / 2f; val hh = (target.bottom - target.top) / 2f
        val edge = minOf(if (dx != 0f) hw / kotlin.math.abs(dx) else Float.MAX_VALUE, if (dy != 0f) hh / kotlin.math.abs(dy) else Float.MAX_VALUE)
        val tx = cx + dx * (edge + gap); val ty = cy + dy * (edge + gap)
        val fx = (tx + dx * length).coerceIn(0f, w.toFloat()); val fy = (ty + dy * length).coerceIn(0f, h.toFloat())
        return Mark.Arrow(fx, fy, tx, ty)
    }

    /** Dash and gap lengths of the target box's outline. */
    fun dashes(density: Float): FloatArray = floatArrayOf(10 * density, 7 * density)
}
