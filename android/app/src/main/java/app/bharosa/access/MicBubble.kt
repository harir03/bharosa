package app.bharosa.access

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import app.bharosa.core.access.Bubble
import app.bharosa.service

/**
 * The floating mic over other apps, shown by Bharosa's accessibility service
 * (TYPE_ACCESSIBILITY_OVERLAY, so no "draw over other apps" permission).
 * Tap: Bharosa opens and listens. Drag: it moves, then goes to the nearer
 * side. Hold for about a second: it hides until the service starts again.
 * It never presses anything in another app. A tap also notes which app is
 * under it (one snapshot, for "what is this screen?"). While Bharosa
 * listens, five bars on it move with the voice. Phone-only, untested.
 */
class MicBubble(private val ctx: Context) {
    private val wm = ctx.service<WindowManager>()
    private val d = ctx.resources.displayMetrics.density
    private val size = (Bubble.SIZE_DP * d).toInt()
    private var view: Face? = null
    private var lp: WindowManager.LayoutParams? = null
    /** Held to hide: stays hidden until the service is connected again. */
    var dismissed = false
        private set

    private class Face(ctx: Context) : View(ctx) {
        private val d = ctx.resources.displayMetrics.density
        // Bharosa blue, as the app's mic (the paper look, 20 Dec).
        private val disc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(245, 0x1d, 0x55, 0xe0) }
        private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 3 * d; strokeCap = Paint.Cap.ROUND }

        /** Five bars that move with the voice while Bharosa listens (entry/MicBars, core/entry/VoiceBars). */
        val bars = app.bharosa.entry.MicBars(this)

        init { contentDescription = "Ask Bharosa" }

        override fun onDraw(c: Canvas) {
            val cx = width / 2f; val cy = height / 2f; val r = width / 2f
            c.drawCircle(cx, cy, r, disc)
            if (bars.on) { bars.draw(c, cx, cy, r * 0.9f, r * 0.8f, ink); return }
            val w = r * 0.32f; val h = r * 0.62f
            c.drawRoundRect(RectF(cx - w / 2, cy - h * 0.75f, cx + w / 2, cy + h * 0.25f), w / 2, w / 2, ink)
            c.drawArc(RectF(cx - w, cy - h * 0.45f, cx + w, cy + h * 0.45f), 0f, 180f, false, line)
            c.drawLine(cx, cy + h * 0.45f, cx, cy + h * 0.7f, line)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        if (dismissed || view != null) return
        val f = Face(ctx)
        val p = WindowManager.LayoutParams(size, size,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            val m = ctx.resources.displayMetrics
            x = m.widthPixels - size
            y = (m.heightPixels * 0.55f).toInt()
        }
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var downAt = 0L
        f.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; startX = p.x; startY = p.y; downAt = SystemClock.uptimeMillis() }
                MotionEvent.ACTION_MOVE -> {
                    p.x = startX + (e.rawX - downX).toInt(); p.y = startY + (e.rawY - downY).toInt()
                    try { wm.updateViewLayout(f, p) } catch (_: RuntimeException) { }
                }
                MotionEvent.ACTION_UP -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    val ms = SystemClock.uptimeMillis() - downAt
                    val m = ctx.resources.displayMetrics
                    when {
                        Bubble.isTap(dx, dy, ms, d) -> openListening()
                        Bubble.isTap(dx, dy, 0, d) && ms >= HOLD_MS -> { dismissed = true; hide() }
                        else -> {
                            p.x = Bubble.snapX(p.x, size, m.widthPixels); p.y = Bubble.clampY(p.y, size, m.heightPixels)
                            try { wm.updateViewLayout(f, p) } catch (_: RuntimeException) { }
                        }
                    }
                }
            }
            true
        }
        try { wm.addView(f, p) } catch (_: RuntimeException) { return }
        view = f; lp = p
        f.bars.attach()
    }

    fun hide() {
        view?.let { it.bars.detach(); try { wm.removeView(it) } catch (_: RuntimeException) { } }
        view = null
    }

    private fun openListening() {
        // Note the app under the bubble first, so "what is this screen?" can go back to it.
        (ctx as? BharosaAccess)?.rememberFront()
        try {
            ctx.startActivity(app.bharosa.Entry.listen(ctx, app.bharosa.Entry.FROM_BUBBLE))
        } catch (_: RuntimeException) { }
    }

    companion object { const val HOLD_MS = 900L }
}
