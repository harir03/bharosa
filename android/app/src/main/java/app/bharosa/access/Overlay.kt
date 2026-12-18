package app.bharosa.access

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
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
 * is about to press. The window takes no touches and no focus
 * (FLAG_NOT_TOUCHABLE, FLAG_NOT_FOCUSABLE), as reference app A's overlay does, so it
 * can never press anything itself. Phone-only, untested.
 */
class Overlay(private val ctx: Context) {
    private val wm = ctx.service<WindowManager>()
    private var view: Face? = null

    private class Face(ctx: Context) : View(ctx) {
        var pill: String = ""
        var ring: Box? = null
        private val d = ctx.resources.displayMetrics.density
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 0, 105, 92) }
        private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 20 * d; textAlign = Paint.Align.CENTER }
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 193, 7); style = Paint.Style.STROKE; strokeWidth = 6 * d }

        private fun wrap(t: String, max: Float): List<String> = t.split('\n').flatMap { para ->
            val out = mutableListOf<String>(); var line = ""
            for (word in para.split(' ')) {
                val next = if (line.isEmpty()) word else "$line $word"
                if (txt.measureText(next) <= max || line.isEmpty()) line = next else { out += line; line = word }
            }
            out + line
        }

        override fun onDraw(c: Canvas) {
            if (pill.isNotEmpty()) {
                val w = width * 0.92f
                val top = 48 * d
                val lines = wrap(pill, w - 32 * d)
                val h = (16 + 28 * lines.size) * d
                c.drawRoundRect(RectF((width - w) / 2, top, (width + w) / 2, top + h), 24 * d, 24 * d, bg)
                lines.forEachIndexed { i, l -> c.drawText(l, width / 2f, top + (36 + 28 * i) * d, txt) }
            }
            ring?.let { b ->
                val loc = IntArray(2); getLocationOnScreen(loc)
                val pad = 8 * d
                c.drawRoundRect(RectF(b.left - loc[0] - pad, b.top - loc[1] - pad, b.right - loc[0] + pad, b.bottom - loc[1] + pad), 16 * d, 16 * d, ringPaint)
            }
        }
    }

    fun show(pill: String, ring: Box? = null) {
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
        v.pill = pill; v.ring = ring; v.invalidate()
    }

    fun hide() {
        view?.let { try { wm.removeView(it) } catch (_: RuntimeException) { } }
        view = null
    }
}
