package app.bharosa.setup

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import app.bharosa.core.access.CursorIdle
import app.bharosa.service

/**
 * The hint over Settings for the one step the real cursor can't do: turning
 * on Bharosa's accessibility service (before it is on, Bharosa can't read the
 * page, so it can't point at the exact switch). Shown only when "display over
 * other apps" is already allowed: the paper caption box of UI draft 4 with
 * the step and an ink pointer above it, at the bottom of the screen, away
 * from the switch. No buttons: this window can't take touches.
 *
 * It takes no touches. It is drawn at 80% opacity, the most Android 12+ lets
 * an app's overlay have without blocking touches to the page under it. Many
 * Settings builds (AOSP 12+) hide other apps' overlays on their pages, so
 * this may not show at all there; the spoken picture guide in Bharosa,
 * before the page opens, is the step that always works. Phone-only, untested.
 */
class SettingsHint(private val ctx: Context) {
    private val wm = ctx.service<WindowManager>()
    private var view: View? = null

    private class Pointer(ctx: Context, private val reduced: Boolean) : View(ctx) {
        private val d = ctx.resources.displayMetrics.density
        private val idle = CursorIdle(reduced)
        // The paper look's pointer (UI draft 4): ink with a white edge.
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0x12, 0x12, 0x11) }
        private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 2.5f * d; strokeJoin = Paint.Join.ROUND }
        private val size = 46 * d
        private val path = Path().apply {
            val pts = listOf(0f to 0f, 0f to .86f, .23f to .66f, .37f to .98f, .51f to .92f, .38f to .61f, .66f to .61f)
            moveTo(pts[0].first * size, pts[0].second * size)
            for (i in 1 until pts.size) lineTo(pts[i].first * size, pts[i].second * size)
            close()
        }

        override fun onMeasure(w: Int, h: Int) = setMeasuredDimension((size * 1.4f).toInt(), (size * 1.2f).toInt())

        override fun onDraw(c: Canvas) {
            c.save()
            c.translate(width / 2f - size * .2f, 4 * d)
            c.rotate(idle.angle(SystemClock.uptimeMillis()))
            c.drawPath(path, fill); c.drawPath(path, line)
            c.restore()
            if (!reduced) postInvalidateOnAnimation()
        }
    }

    /** Can show: "display over other apps" is allowed. */
    fun allowed(): Boolean = try { Settings.canDrawOverlays(ctx) } catch (_: RuntimeException) { false }

    fun show(words: String, label: String = "BHAROSA") {
        hide()
        if (!allowed()) return
        val d = ctx.resources.displayMetrics.density
        val reduced = try { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f } catch (_: RuntimeException) { false }
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            addView(Pointer(ctx, reduced))
            // The caption box of UI draft 4: paper, an ink edge, a blue mono label, bold ink words.
            val paper = app.bharosa.access.PaperPaint(ctx)
            val w = app.bharosa.core.overlay.OverlayPlace.captionWidth(ctx.resources.displayMetrics.widthPixels / d, 12f, 440f)
            addView(app.bharosa.access.PaperCardView(ctx, paper, { ww -> app.bharosa.core.overlay.OverlayCards.caption(paper, ww, label, words) }),
                LinearLayout.LayoutParams((w * d).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = (48 * d).toInt()
            alpha = 0.8f
            title = "Bharosa hint"
        }
        try { wm.addView(col, lp); view = col } catch (_: RuntimeException) { }
    }

    fun hide() {
        view?.let { try { wm.removeView(it) } catch (_: RuntimeException) { } }
        view = null
    }
}
