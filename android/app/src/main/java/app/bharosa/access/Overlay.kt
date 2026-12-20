package app.bharosa.access

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import app.bharosa.core.access.Box
import app.bharosa.core.access.CursorIdle
import app.bharosa.core.access.CursorPath
import app.bharosa.core.access.InkMarks
import app.bharosa.core.access.Mark
import app.bharosa.core.access.MarkShapes
import app.bharosa.service

/**
 * What the elder sees while Bharosa works on another app's page, in the
 * website's paper look (20 Dec): a caption box (paper, an ink edge, square,
 * a small blue mono label such as "BHAROSA" over ink words), a dashed blue
 * box with blue "+" corners round the control, and a pointer (an ink arrow
 * cursor with a white edge) that glides to that control, gives one short
 * blue press pulse when it lands, and then rocks gently while it waits (core
 * CursorIdle). In guided mode (core GuideJob) the box also pulses. With no
 * box the caption sits at the top and the cursor hides; with a box the
 * caption sits beside the cursor, never over the control (core CursorPath).
 * Extra marks ([mark]: boxes, arrows, more captions; core InkMarks) can be
 * drawn over any app. Every blue stroke has a thin white halo, so it shows
 * on dark pages too. With animations turned off in Settings the cursor
 * jumps, the box does not pulse and the cursor does not rock.
 *
 * The window takes no touches and no focus (FLAG_NOT_TOUCHABLE,
 * FLAG_NOT_FOCUSABLE), so it can never press anything itself. It is an
 * accessibility overlay (drawn by the service). Phone-only, untested.
 */
class Overlay(private val ctx: Context) {
    private val wm = ctx.service<WindowManager>()
    private var view: Face? = null

    private class Face(ctx: Context) : View(ctx) {
        var pill: String = ""
        /** The small mono label over the main caption ("BHAROSA", or a step). */
        var label: String = "BHAROSA"
        var ring: Box? = null
        /** Guided mode: the box pulses and the cursor rocks while it waits. */
        var arrow: Boolean = false
        private var bright = true
        private val d = ctx.resources.displayMetrics.density
        val marks = InkMarks<Mark>()

        // Caption box: paper, an ink edge, square corners, ink words, a soft shadow; a blue mono label on top.
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(0xfa, 0xf1, 0xef, 0xe9)
            setShadowLayer(8 * d, 0f, 4 * d, Color.argb(0x40, 0, 0, 0))
        }
        private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; style = Paint.Style.STROKE; strokeWidth = 1.5f * d }
        private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK; textSize = 22 * d; textAlign = Paint.Align.LEFT
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        }
        private val labelTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BLUE; textSize = 13 * d; letterSpacing = 0.1f
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
        }
        // Target box: dashed blue outline, blue "+" corners, each over a white halo.
        private val dash = DashPathEffect(MarkShapes.dashes(d), 0f)
        private val boxLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BLUE; style = Paint.Style.STROKE; strokeWidth = 3 * d; pathEffect = dash }
        private val boxHalo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(200, 255, 255, 255); style = Paint.Style.STROKE; strokeWidth = 6 * d; pathEffect = dash }
        private val tickLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BLUE; style = Paint.Style.STROKE; strokeWidth = 3 * d; strokeCap = Paint.Cap.SQUARE }
        private val tickHalo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(200, 255, 255, 255); style = Paint.Style.STROKE; strokeWidth = 6 * d; strokeCap = Paint.Cap.SQUARE }
        private val pressFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BLUE; style = Paint.Style.FILL }
        private val pressEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BLUE; style = Paint.Style.STROKE; strokeWidth = 2 * d }
        // The cursor: ink body, a white edge (so it shows on dark pages), a soft offset shadow.
        private val cursorFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; style = Paint.Style.FILL }
        private val cursorLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 2.5f * d
            strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
        }
        private val cursorShade = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(80, 0, 0, 0); style = Paint.Style.FILL }

        /** The cursor's size (its tip at 0,0, the body hanging right and down). */
        private val size = 46 * d
        private val pointer = Path().apply {
            fun p(x: Float, y: Float) = x * size to y * size
            val pts = listOf(p(0f, 0f), p(0f, 0.86f), p(0.23f, 0.66f), p(0.37f, 0.98f), p(0.51f, 0.92f), p(0.38f, 0.61f), p(0.66f, 0.61f))
            moveTo(pts[0].first, pts[0].second)
            for (i in 1 until pts.size) lineTo(pts[i].first, pts[i].second)
            close()
        }

        // Cursor state, in this window's coordinates.
        var cursorOn = true
        private var idle = CursorIdle()
        var reduced = false
            set(v) { if (v != field) idle = CursorIdle(v); field = v }
        private var aimed: Box? = null
        private var from: CursorPath.Pt? = null
        private var tip: CursorPath.Pt? = null
        private var startMs = 0L
        private var landedMs = -1L

        private val pulse = object : Runnable {
            override fun run() { bright = !bright; invalidate(); if (arrow && ring != null && !reduced) postDelayed(this, 550) }
        }

        fun restartPulse() { removeCallbacks(pulse); bright = true; if (arrow && ring != null && !reduced) postDelayed(pulse, 550) }

        /** A new control to point at: glide from wherever the cursor is now. The same control again changes nothing. */
        fun aim(b: Box?) {
            if (b == null || !cursorOn) { aimed = null; from = null; tip = null; landedMs = -1L; idle.reset(); return }
            if (b == aimed) return
            from = tip; aimed = b; startMs = SystemClock.uptimeMillis(); landedMs = -1L
        }

        override fun onDetachedFromWindow() { removeCallbacks(pulse); super.onDetachedFromWindow() }

        private fun wrap(t: String, max: Float): List<String> = t.split('\n').flatMap { para ->
            val out = mutableListOf<String>(); var line = ""
            for (word in para.split(' ')) {
                val next = if (line.isEmpty()) word else "$line $word"
                if (txt.measureText(next) <= max || line.isEmpty()) line = next else { out += line; line = word }
            }
            out + line
        }

        /** The dashed blue box round [b], square, with a blue "+" on its top-left and bottom-right corners. */
        private fun frame(c: Canvas, b: RectF, alpha: Int) {
            boxLine.alpha = alpha; tickLine.alpha = alpha
            val r = 2 * d
            c.drawRoundRect(b, r, r, boxHalo)
            c.drawRoundRect(b, r, r, boxLine)
            val arm = 9 * d
            for ((x, y) in listOf(b.left to b.top, b.right to b.bottom)) {
                for (p in listOf(tickHalo, tickLine)) { c.drawLine(x - arm, y, x + arm, y, p); c.drawLine(x, y - arm, x, y + arm, p) }
            }
        }

        private fun arrowMark(c: Canvas, a: Mark.Arrow, dx: Float, dy: Float) {
            val fx = a.fx - dx; val fy = a.fy - dy; val tx = a.tx - dx; val ty = a.ty - dy
            val head = MarkShapes.arrowHead(fx, fy, tx, ty, 18 * d)
            tickLine.alpha = 255
            for (p in listOf(tickHalo, tickLine)) {
                c.drawLine(fx, fy, tx, ty, p)
                for (s in head) c.drawLine(s.x1, s.y1, s.x2, s.y2, p)
            }
        }

        /** Room for the mono label over a caption's words. */
        val labelH = 22 * d

        /**
         * A caption box [w] x [h] at (left, top): square, paper, an ink edge, the words from the left;
         * with a [tag], a small blue mono label over them ([h] then includes [labelH]).
         */
        private fun bubble(c: Canvas, lines: List<String>, left: Float, top: Float, w: Float, h: Float, tag: String? = null) {
            val box = RectF(left, top, left + w, top + h)
            val radius = 2 * d
            c.drawRoundRect(box, radius, radius, bg)
            c.drawRoundRect(box, radius, radius, edge)
            val off = if (tag != null) labelH else 0f
            if (tag != null) c.drawText(tag.uppercase(), left + 20 * d, top + 26 * d, labelTxt)
            lines.forEachIndexed { i, l -> c.drawText(l, left + 20 * d, top + off + (38 + 30 * i) * d, txt) }
        }

        override fun onDraw(c: Canvas) {
            val loc = IntArray(2); getLocationOnScreen(loc)
            val dx = loc[0].toFloat(); val dy = loc[1].toFloat()
            val now = SystemClock.uptimeMillis()
            var animating = false

            // Extra marks first, under the cursor and the main caption.
            marks.prune(now)
            for (m in marks.items()) when (m) {
                is Mark.Frame -> frame(c, RectF(m.box.left - dx, m.box.top - dy, m.box.right - dx, m.box.bottom - dy), 255)
                is Mark.Arrow -> arrowMark(c, m, dx, dy)
                is Mark.Caption -> {
                    val lines = wrap(m.text, width * 0.8f)
                    val h = (18 + 30 * lines.size) * d
                    val w = minOf(width * 0.92f, (lines.maxOfOrNull { txt.measureText(it) } ?: 0f) + 40 * d)
                    val near = m.near
                    val top = when {
                        near == null -> 48 * d
                        near.bottom - dy + 12 * d + h < height -> near.bottom - dy + 12 * d
                        else -> near.top - dy - 12 * d - h
                    }
                    val left = if (near == null) (width - w) / 2 else (near.centerX - dx - w / 2).coerceIn(8 * d, maxOf(8 * d, width - w - 8 * d))
                    bubble(c, lines, left, top, w, h)
                }
            }
            marks.nextExpiry()?.let { e -> postInvalidateDelayed((e - now).coerceAtLeast(16)) }

            val r = ring?.let { b ->
                val pad = 8 * d
                RectF(b.left - dx - pad, b.top - dy - pad, b.right - dx + pad, b.bottom - dy + pad)
            }
            if (r != null) frame(c, r, if (bright) 255 else 120)

            // The cursor: where it is in its glide, the press pulse once it lands, then the idle rocking.
            val b = aimed
            if (b != null && width > 0 && height > 0) {
                val to = CursorPath.tipFor(CursorPath.area(b, dx, dy), width, height)
                val dur = CursorPath.durationMs(from, to, reduced)
                val p = CursorPath.at(from, to, now - startMs, dur)
                tip = p
                var moving = now - startMs < dur
                if (!moving && landedMs < 0) { landedMs = now; idle.move(startMs, dur + CursorPath.PRESS_MS) }
                val press = if (reduced || landedMs < 0) null else CursorPath.press(now - landedMs)
                if (press != null) {
                    moving = true
                    val radius = (8 + 34 * press) * d
                    pressFill.alpha = ((1 - press) * 60).toInt()
                    pressEdge.alpha = ((1 - press) * 230).toInt()
                    c.drawCircle(to.x, to.y, radius, pressFill)
                    c.drawCircle(to.x, to.y, radius, pressEdge)
                }
                val facing = CursorPath.facing(p, size, width, height)
                val rock = if (arrow && !moving) idle.angle(now) else 0f
                // The shadow always falls down and right, whichever way the cursor faces.
                for (shade in listOf(true, false)) {
                    c.save()
                    c.translate(p.x + if (shade) 1.5f * d else 0f, p.y + if (shade) 3 * d else 0f)
                    c.rotate(rock)
                    c.scale(facing.dx.toFloat(), facing.dy.toFloat())
                    if (shade) c.drawPath(pointer, cursorShade) else { c.drawPath(pointer, cursorFill); c.drawPath(pointer, cursorLine) }
                    c.restore()
                }
                if (moving || (arrow && !reduced)) animating = true
            }

            if (pill.isNotEmpty()) {
                val maxW = width * 0.92f
                val lines = wrap(pill, maxW - 40 * d)
                val tag = label.takeIf { it.isNotBlank() }
                val h = (18 + 30 * lines.size) * d + if (tag != null) labelH else 0f
                val w = if (r == null) maxW else minOf(maxW, maxOf(lines.maxOfOrNull { txt.measureText(it) } ?: 0f, tag?.let { labelTxt.measureText(it.uppercase()) } ?: 0f) + 40 * d)
                val (left, top) = if (r == null) {
                    (width - w) / 2 to 48 * d
                } else {
                    // Beside the cursor at its landing place, above if there is room, never over the control.
                    val target = CursorPath.Area(r.left, r.top, r.right, r.bottom)
                    val land = CursorPath.tipFor(target, width, height)
                    val f = CursorPath.facing(land, size, width, height)
                    val pos = CursorPath.bubble(target, land, f, if (b != null) size else 0f, w, h, width, height, gap = 14 * d, minTop = 40 * d)
                    pos.x to pos.y
                }
                bubble(c, lines, left, top, w, h, tag)
            }
            if (animating) postInvalidateOnAnimation()
        }
    }

    /** Animations off in Settings (or "Remove animations"): the cursor jumps and does not rock. */
    private fun reducedMotion(): Boolean =
        try { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
        catch (_: RuntimeException) { false }

    private fun face(): Face? = view ?: Face(ctx).let { f ->
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }
        try { wm.addView(f, lp) } catch (_: RuntimeException) { return null }
        f.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        view = f
        f
    }

    /**
     * Shows [pill]; with a [ring], also the target box and the cursor gliding to it.
     * [arrow] makes the box pulse and the cursor rock (guided mode). [cursor] false keeps the box without the pointer.
     * [label] is the small blue mono label over the caption (blank: none).
     */
    fun show(pill: String, ring: Box? = null, arrow: Boolean = false, cursor: Boolean = true, label: String = "BHAROSA") {
        val v = face() ?: return
        v.pill = pill; v.ring = ring; v.arrow = arrow; v.label = label
        v.cursorOn = cursor; v.reduced = reducedMotion()
        v.aim(ring?.takeUnless { it.empty })
        v.restartPulse(); v.invalidate()
    }

    /**
     * One more mark over the page: a dashed box ([Mark.Frame]), an arrow, or a
     * caption bubble. The newest caption stays until [clearMarks]; an older one
     * goes a moment after a newer one comes (core InkMarks).
     */
    fun mark(m: Mark) {
        val v = face() ?: return
        val now = SystemClock.uptimeMillis()
        when (m) {
            is Mark.Caption -> v.marks.addCaption(m, m.near ?: Box(0, 0, maxOf(v.width, 1), (120 * ctx.resources.displayMetrics.density).toInt()), now)
            else -> v.marks.addStroke(m, now)
        }
        v.invalidate()
    }

    /** An arrow pointing at [target] from the side with more room. */
    fun arrowTo(target: Box) {
        val v = face() ?: return
        val d = ctx.resources.displayMetrics.density
        val w = if (v.width > 0) v.width else ctx.resources.displayMetrics.widthPixels
        val h = if (v.height > 0) v.height else ctx.resources.displayMetrics.heightPixels
        mark(MarkShapes.arrowTo(target, w, h, length = 90 * d, gap = 14 * d))
    }

    fun clearMarks() { view?.let { if (it.marks.clear()) it.invalidate() } }

    private companion object {
        /** The paper look's ink and Bharosa blue (ui2/theme/Theme.kt). */
        val INK = Color.rgb(0x12, 0x12, 0x11)
        val BLUE = Color.rgb(0x1d, 0x55, 0xe0)
    }

    /** Nothing of Bharosa's is drawn now (a screenshot will show only the app). */
    val hidden: Boolean get() = view == null

    fun hide() {
        view?.let { try { wm.removeView(it) } catch (_: RuntimeException) { } }
        view = null
    }
}
