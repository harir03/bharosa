package app.bharosa.access

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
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
import app.bharosa.core.access.CursorPath
import app.bharosa.service

/**
 * What the elder sees while Bharosa works on another app's page: a words
 * pill, a ring round the control, and a pointer (an arrow cursor) that glides
 * to that control and gives one short press pulse when it lands, so the
 * person sees what is being changed. In guided mode (core GuideJob) the ring
 * also pulses. With no ring the pill sits at the top and the cursor hides;
 * with a ring the pill sits beside the cursor, never over the control
 * (core CursorPath). With animations turned off in Settings the cursor jumps.
 * The window takes no touches and no focus (FLAG_NOT_TOUCHABLE,
 * FLAG_NOT_FOCUSABLE), so it can never press anything itself. Phone-only, untested.
 */
class Overlay(private val ctx: Context) {
    private val wm = ctx.service<WindowManager>()
    private var view: Face? = null

    private class Face(ctx: Context) : View(ctx) {
        var pill: String = ""
        var ring: Box? = null
        /** Guided mode: the ring pulses, so the eye finds it. */
        var arrow: Boolean = false
        private var bright = true
        private val d = ctx.resources.displayMetrics.density

        // Blueprint pill: deep blue, white words, a hairline cyan edge.
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 0x0b, 0x35, 0x77) }
        private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0x8f, 0xd3, 0xff); style = Paint.Style.STROKE; strokeWidth = 1 * d }
        private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 22 * d; textAlign = Paint.Align.CENTER }
        // High-visibility yellow: it sits over other apps' colours.
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 193, 7); style = Paint.Style.STROKE; strokeWidth = 7 * d }
        private val pressFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 193, 7); style = Paint.Style.FILL }
        private val pressEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 3 * d }
        // The cursor: white body, dark outline, a soft offset shadow.
        private val cursorFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
        private val cursorLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0x0b, 0x1f, 0x3a); style = Paint.Style.STROKE; strokeWidth = 2.5f * d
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
        var reduced = false
        private var aimed: Box? = null
        private var from: CursorPath.Pt? = null
        private var tip: CursorPath.Pt? = null
        private var startMs = 0L
        private var landedMs = -1L

        private val pulse = object : Runnable {
            override fun run() { bright = !bright; invalidate(); if (arrow && ring != null) postDelayed(this, 550) }
        }

        fun restartPulse() { removeCallbacks(pulse); bright = true; if (arrow && ring != null) postDelayed(pulse, 550) }

        /** A new control to point at: glide from wherever the cursor is now. The same control again changes nothing. */
        fun aim(b: Box?) {
            if (b == null || !cursorOn) { aimed = null; from = null; tip = null; landedMs = -1L; return }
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

        override fun onDraw(c: Canvas) {
            val loc = IntArray(2); getLocationOnScreen(loc)
            val dx = loc[0].toFloat(); val dy = loc[1].toFloat()
            val r = ring?.let { b ->
                val pad = 8 * d
                RectF(b.left - dx - pad, b.top - dy - pad, b.right - dx + pad, b.bottom - dy + pad)
            }
            if (r != null) {
                ringPaint.alpha = if (bright) 255 else 110
                c.drawRoundRect(r, 16 * d, 16 * d, ringPaint)
            }

            // The cursor: where it is in its glide, then the press pulse once it lands.
            val b = aimed
            if (b != null && width > 0 && height > 0) {
                val to = CursorPath.tipFor(CursorPath.area(b, dx, dy), width, height)
                val dur = CursorPath.durationMs(from, to, reduced)
                val now = SystemClock.uptimeMillis()
                val p = CursorPath.at(from, to, now - startMs, dur)
                tip = p
                var moving = now - startMs < dur
                if (!moving && landedMs < 0) landedMs = now
                val press = if (reduced || landedMs < 0) null else CursorPath.press(now - landedMs)
                if (press != null) {
                    moving = true
                    val radius = (8 + 34 * press) * d
                    pressFill.alpha = ((1 - press) * 110).toInt()
                    pressEdge.alpha = ((1 - press) * 230).toInt()
                    c.drawCircle(to.x, to.y, radius, pressFill)
                    c.drawCircle(to.x, to.y, radius, pressEdge)
                }
                val facing = CursorPath.facing(p, size, width, height)
                // The shadow always falls down and right, whichever way the cursor faces.
                for (shade in listOf(true, false)) {
                    c.save()
                    c.translate(p.x + if (shade) 1.5f * d else 0f, p.y + if (shade) 3 * d else 0f)
                    c.scale(facing.dx.toFloat(), facing.dy.toFloat())
                    if (shade) c.drawPath(pointer, cursorShade) else { c.drawPath(pointer, cursorFill); c.drawPath(pointer, cursorLine) }
                    c.restore()
                }
                if (moving) postInvalidateOnAnimation()
            }

            if (pill.isNotEmpty()) {
                val maxW = width * 0.92f
                val lines = wrap(pill, maxW - 32 * d)
                val h = (18 + 30 * lines.size) * d
                val w = if (r == null) maxW else minOf(maxW, (lines.maxOfOrNull { txt.measureText(it) } ?: 0f) + 40 * d)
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
                val box = RectF(left, top, left + w, top + h)
                c.drawRoundRect(box, 24 * d, 24 * d, bg)
                c.drawRoundRect(box, 24 * d, 24 * d, edge)
                lines.forEachIndexed { i, l -> c.drawText(l, left + w / 2f, top + (38 + 30 * i) * d, txt) }
            }
        }
    }

    /** Animations off in Settings (or "Remove animations"): the cursor jumps instead of gliding. */
    private fun reducedMotion(): Boolean =
        try { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
        catch (_: RuntimeException) { false }

    /**
     * Shows [pill]; with a [ring], also the ring and the cursor gliding to it.
     * [arrow] makes the ring pulse (guided mode). [cursor] false keeps the ring without the pointer.
     */
    fun show(pill: String, ring: Box? = null, arrow: Boolean = false, cursor: Boolean = true) {
        val v = view ?: Face(ctx).also { f ->
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply { gravity = Gravity.TOP or Gravity.START }
            try { wm.addView(f, lp) } catch (_: RuntimeException) { return }
            view = f
        }
        v.pill = pill; v.ring = ring; v.arrow = arrow
        v.cursorOn = cursor; v.reduced = reducedMotion()
        v.aim(ring?.takeUnless { it.empty })
        v.restartPulse(); v.invalidate()
    }

    fun hide() {
        view?.let { try { wm.removeView(it) } catch (_: RuntimeException) { } }
        view = null
    }
}
