package app.bharosa.assist

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.FrameLayout
import app.bharosa.Lang
import app.bharosa.core.entry.EntryWords
import app.bharosa.core.flow.Words
import app.bharosa.entry.MicBars

/**
 * The assistant sheet, as frame 05 of UI draft 4: the app behind dims, a
 * paper sheet with the dot grid, a grab handle, the Bharosa header with a
 * small Close box, the words heard in quotes, a mono status line and the
 * mic (blue when idle; ink with five paper bars that move with the voice
 * while it listens), and Open Bharosa. Tapping the dimmed app closes it.
 * Phone-only, untested.
 */
@SuppressLint("SetTextI18n", "ViewConstructor")
class Sheet(
    private val ctx: Context,
    private val lang: Lang,
    private val onMic: () -> Unit,
    private val onOpen: () -> Unit,
    private val onClose: () -> Unit,
) {
    private val d = ctx.resources.displayMetrics.density
    private fun dp(v: Int) = (v * d).toInt()
    private fun say(w: Words) = w.get(lang.tag)

    private val paper = app.bharosa.access.PaperPaint(ctx)
    private var statusText = ""
    private var heardText: String? = null
    private var listening = false

    /** The sheet itself (UI draft 4, frame 05): core OverlayCards.sheet in the Reading view. */
    private val card = app.bharosa.access.PaperCardView(ctx, paper, ::build) { id ->
        when (id) {
            app.bharosa.core.overlay.OverlayCards.ID_CLOSE -> onClose()
            app.bharosa.core.overlay.OverlayCards.ID_MIC -> onMic()
            OPEN -> onOpen()
        }
    }.apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }

    /** While listening: the ink mic with five paper bars that move with the voice, over the card's mic. */
    private val mic = Disc(ctx).apply {
        contentDescription = say(EntryWords.ASK)
        setOnClickListener { onMic() }
        visibility = View.GONE
    }
    private var bottomPad = 0f

    private fun build(w: Float): app.bharosa.core.overlay.Card {
        val tag = lang.tag
        val open = app.bharosa.core.overlay.Btn(OPEN, app.bharosa.core.overlay.OverlayWords.OPEN_BHAROSA.get(tag), app.bharosa.core.overlay.Btn.Style.PLAIN, app.bharosa.core.overlay.Icon.ARROW)
        val v = app.bharosa.core.overlay.SheetView.Reading(heardText, statusText, busy = listening, action = open.takeUnless { listening })
        return app.bharosa.core.overlay.OverlayCards.sheet(paper, w, v, app.bharosa.core.overlay.OverlayWords.CLOSE.get(tag), bottomPad)
    }

    private fun app.bharosa.core.fix.Tri.get(tag: String) = when (tag.lowercase().take(2)) { "hi" -> hi; "te" -> te; else -> en }

    val root: View = FrameLayout(ctx).apply {
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        setBackgroundColor(app.bharosa.core.overlay.Paper.SCRIM)
        setOnClickListener { onClose() }
        val holder = FrameLayout(ctx)
        holder.addView(card, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        holder.addView(mic, FrameLayout.LayoutParams(dp(88), dp(88)))
        addView(holder, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        // Keep the buttons above the navigation bar.
        setOnApplyWindowInsetsListener { _, insets ->
            val bottom = if (Build.VERSION.SDK_INT >= 30) insets.getInsets(WindowInsets.Type.systemBars()).bottom
            else @Suppress("DEPRECATION") insets.systemWindowInsetBottom
            bottomPad = bottom / card.unit
            refresh()
            insets
        }
    }

    private fun refresh() {
        card.update(::build)
        card.post {
            // The live mic sits exactly on the card's mic.
            val h = card.card?.hits?.firstOrNull { it.id == app.bharosa.core.overlay.OverlayCards.ID_MIC } ?: return@post
            val lp = mic.layoutParams as FrameLayout.LayoutParams
            val u = card.unit
            lp.leftMargin = ((h.l + 10f) * u).toInt(); lp.topMargin = ((h.t + 10f) * u).toInt()
            lp.width = ((h.r - h.l - 20f) * u).toInt(); lp.height = ((h.b - h.t - 20f) * u).toInt()
            mic.layoutParams = lp
            mic.visibility = if (listening) View.VISIBLE else View.GONE
            mic.invalidate()
        }
    }

    fun attach() = mic.bars.attach()
    fun detach() = mic.bars.detach()

    fun listening() { listening = true; statusText = say(EntryWords.LISTENING); heardText = null; refresh() }
    fun idle(w: Words = EntryWords.TAP_TO_SPEAK) { listening = false; statusText = say(w); refresh() }
    fun heard(text: String) { heardText = text; refresh() }

    /** The blue round mic: a white mic shape when idle; ink with five paper bars while listening. */
    private class Disc(ctx: Context) : View(ctx) {
        val bars = MicBars(this)
        private val disc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BLUE }
        private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }

        init { isClickable = true; isFocusable = true }

        override fun onDraw(c: Canvas) {
            val cx = width / 2f; val cy = height / 2f; val r = minOf(width, height) / 2f
            disc.color = if (bars.on) INK else BLUE
            c.drawCircle(cx, cy, r, disc)
            if (bars.on) { ink.color = PAPER; bars.draw(c, cx, cy, r * 0.9f, r * 0.8f, ink); return }
            ink.color = Color.WHITE
            val w = r * 0.32f; val h = r * 0.62f
            line.strokeWidth = r * 0.07f
            c.drawRoundRect(RectF(cx - w / 2, cy - h * 0.75f, cx + w / 2, cy + h * 0.25f), w / 2, w / 2, ink)
            c.drawArc(RectF(cx - w, cy - h * 0.45f, cx + w, cy + h * 0.45f), 0f, 180f, false, line)
            c.drawLine(cx, cy + h * 0.45f, cx, cy + h * 0.7f, line)
        }
    }

    companion object {
        private const val OPEN = "open"
        /** The paper look (ui2/theme/Theme.kt): paper, ink, Bharosa blue. */
        val PAPER = Color.rgb(0xf1, 0xef, 0xe9)
        val INK = Color.rgb(0x12, 0x12, 0x11)
        val BLUE = Color.rgb(0x1d, 0x55, 0xe0)
    }
}
