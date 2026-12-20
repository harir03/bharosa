package app.bharosa.access

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import app.bharosa.core.access.Bubble
import app.bharosa.core.access.pick
import app.bharosa.core.overlay.OverlayCards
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
    private val paper = PaperPaint(ctx)
    /** "Ask me about this" beside the mic for a few seconds after it shows (draft 4, frame 10); it takes no touches. */
    private val tip = OverWindow(ctx)
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    /** Held to hide: stays hidden until the service is connected again. */
    var dismissed = false
        private set

    private class Face(ctx: Context, private val paper: PaperPaint) : View(ctx) {
        private val d = ctx.resources.displayMetrics.density
        private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }

        /** Five bars that move with the voice while Bharosa listens (entry/MicBars, core/entry/VoiceBars). */
        val bars = app.bharosa.entry.MicBars(this)

        init { contentDescription = "Ask Bharosa" }

        // Draft 4, frame 10: a blue round mic with a paper ring and a thin blue edge (core OverlayCards.mic).
        override fun onDraw(c: Canvas) {
            val size = width / d
            c.save(); c.scale(d, d)
            val ops = OverlayCards.mic(size)
            paper.draw(c, if (bars.on) ops.take(3) else ops)
            c.restore()
            if (bars.on) { val r = (size / 2f - 7f) * d; bars.draw(c, width / 2f, height / 2f, r * 0.9f, r * 0.8f, ink) }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        if (dismissed || view != null) return
        // Never over a locked phone or a dark screen; the service shows it again on unlock (review 20 Dec).
        if (ScreenLock.lockedOrDark(ctx)) return
        val f = Face(ctx, paper)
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
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; startX = p.x; startY = p.y; downAt = SystemClock.uptimeMillis(); tip.hide() }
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
        showTip(p)
    }

    private fun showTip(p: WindowManager.LayoutParams) {
        val lang = BharosaAccess.lang
        val card = OverlayCards.micCaption(paper, app.bharosa.core.overlay.OverlayWords.ASK_ME.pick(lang))
        val v = PaperCardView(ctx, paper, { card }).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
        val w = (card.w * v.unit).toInt(); val h = (card.h * v.unit).toInt()
        val left = p.x > ctx.resources.displayMetrics.widthPixels / 2
        val x = if (left) p.x - w - (8 * d).toInt() else p.x + size + (8 * d).toInt()
        tip.show(v, x.coerceAtLeast(0), p.y + (size - h) / 2, touchable = false, w = w, h = h)
        main.removeCallbacksAndMessages(null)
        main.postDelayed({ tip.hide() }, TIP_MS)
    }

    fun hide() {
        view?.let { it.bars.detach(); try { wm.removeView(it) } catch (_: RuntimeException) { } }
        view = null
        main.removeCallbacksAndMessages(null); tip.hide()
    }

    private fun openListening() {
        // Note the app under the bubble first, so "what is this screen?" can go back to it.
        (ctx as? BharosaAccess)?.rememberFront()
        try {
            ctx.startActivity(app.bharosa.Entry.listen(ctx, app.bharosa.Entry.FROM_BUBBLE))
        } catch (_: RuntimeException) { }
    }

    companion object { const val HOLD_MS = 900L; const val TIP_MS = 4_000L }
}
