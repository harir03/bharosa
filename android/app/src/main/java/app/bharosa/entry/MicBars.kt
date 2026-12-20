package app.bharosa.entry

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import app.bharosa.core.entry.VoiceBars

/**
 * Five bars that move with the voice while Bharosa listens, for a round mic
 * button ([view] draws them with [draw] when [on]). Watches [Level] between
 * [attach] and [detach]; the bar motion is core/entry/VoiceBars.
 */
class MicBars(private val view: View) : Level.Watcher {
    private val bars = VoiceBars()
    private val box = RectF()
    var on = false
        private set
    private var attached = false

    private val frame = object : Runnable {
        override fun run() {
            val more = bars.advance(SystemClock.uptimeMillis())
            view.invalidate()
            if (more && attached) view.postOnAnimation(this)
        }
    }

    fun attach() { if (!attached) { attached = true; on = Level.listening; Level.watch(this); view.invalidate() } }

    fun detach() {
        attached = false
        Level.unwatch(this)
        view.removeCallbacks(frame)
        bars.reset(); on = false
    }

    override fun onListening(on: Boolean) {
        this.on = on
        if (!on) { bars.reset(); view.removeCallbacks(frame) }
        view.invalidate()
    }

    override fun onLevel(level: Float) {
        if (!on || !attached) return
        if (bars.level(level, SystemClock.uptimeMillis())) view.postOnAnimation(frame)
    }

    /** Draws the bars centred on (cx, cy), filling a [w] by [h] box, in [paint]. */
    fun draw(c: Canvas, cx: Float, cy: Float, w: Float, h: Float, paint: Paint) {
        val n = VoiceBars.BARS
        val gap = w / (n * 2 - 1)
        for (i in 0 until n) {
            val bh = h * bars.drawn(i)
            val left = cx - w / 2 + i * gap * 2
            box.set(left, cy - bh / 2, left + gap, cy + bh / 2)
            c.drawRoundRect(box, gap / 2, gap / 2, paint)
        }
    }
}
