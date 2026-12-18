package app.bharosa.access

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import app.bharosa.core.access.Box
import app.bharosa.service

/**
 * What the elder sees while Bharosa works on another app's page: a pill at
 * the top ("Bharosa is pressing the switch") and a ring round the switch it
 * is about to press. In guided mode (core GuideJob) the ring pulses and an
 * arrow points at the control the person should press, with the step's words. The window takes no touches and no focus
 * (FLAG_NOT_TOUCHABLE, FLAG_NOT_FOCUSABLE), as reference app A's overlay does, so it
 * can never press anything itself. Phone-only, untested.
 */
class Overlay(private val ctx: Context) {
    private val wm = ctx.service<WindowManager>()
    private var view: Face? = null

    private class Face(ctx: Context) : View(ctx) {
        var pill: String = ""
        var ring: Box? = null
        /** Guided mode: an arrow points at the ring and the ring pulses, so the eye finds it. */
        var arrow: Boolean = false
        private var bright = true
        private val d = ctx.resources.displayMetrics.density
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 0, 105, 92) }
        private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 22 * d; textAlign = Paint.Align.CENTER }
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 193, 7); style = Paint.Style.STROKE; strokeWidth = 7 * d }
        private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 193, 7); style = Paint.Style.FILL }
        private val pulse = object : Runnable {
            override fun run() { bright = !bright; invalidate(); if (arrow && ring != null) postDelayed(this, 550) }
        }

        fun restartPulse() { removeCallbacks(pulse); bright = true; if (arrow && ring != null) postDelayed(pulse, 550) }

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
            val r = ring?.let { b ->
                val pad = 8 * d
                RectF(b.left - loc[0] - pad, b.top - loc[1] - pad, b.right - loc[0] + pad, b.bottom - loc[1] + pad)
            }
            if (pill.isNotEmpty()) {
                val w = width * 0.92f
                val lines = wrap(pill, w - 32 * d)
                val h = (18 + 30 * lines.size) * d
                // The words go to the bottom when the control sits under the top band, so they never cover it.
                val top = if (r != null && r.top < (48 + 40) * d + h) height - h - 96 * d else 48 * d
                c.drawRoundRect(RectF((width - w) / 2, top, (width + w) / 2, top + h), 24 * d, 24 * d, bg)
                lines.forEachIndexed { i, l -> c.drawText(l, width / 2f, top + (38 + 30 * i) * d, txt) }
            }
            if (r != null) {
                ringPaint.alpha = if (bright) 255 else 110
                c.drawRoundRect(r, 16 * d, 16 * d, ringPaint)
                if (arrow) {
                    // A thick arrow above the ring pointing down at it, or below pointing up when there is no room above.
                    val cx = r.centerX(); val size = 34 * d; val gap = 10 * d
                    val path = Path()
                    if (r.top > size * 2 + gap) {
                        val tip = r.top - gap
                        path.moveTo(cx, tip); path.lineTo(cx - size, tip - size); path.lineTo(cx - size / 3, tip - size)
                        path.lineTo(cx - size / 3, tip - size * 2); path.lineTo(cx + size / 3, tip - size * 2)
                        path.lineTo(cx + size / 3, tip - size); path.lineTo(cx + size, tip - size)
                    } else {
                        val tip = r.bottom + gap
                        path.moveTo(cx, tip); path.lineTo(cx - size, tip + size); path.lineTo(cx - size / 3, tip + size)
                        path.lineTo(cx - size / 3, tip + size * 2); path.lineTo(cx + size / 3, tip + size * 2)
                        path.lineTo(cx + size / 3, tip + size); path.lineTo(cx + size, tip + size)
                    }
                    path.close()
                    arrowPaint.alpha = ringPaint.alpha
                    c.drawPath(path, arrowPaint)
                }
            }
        }
    }

    fun show(pill: String, ring: Box? = null, arrow: Boolean = false) {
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
        v.pill = pill; v.ring = ring; v.arrow = arrow; v.restartPulse(); v.invalidate()
    }

    fun hide() {
        view?.let { try { wm.removeView(it) } catch (_: RuntimeException) { } }
        view = null
    }
}
