package app.bharosa.assist

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import app.bharosa.Lang
import app.bharosa.core.entry.EntryWords
import app.bharosa.core.flow.Words
import app.bharosa.entry.MicBars

/**
 * The assistant sheet, in the app's paper look (20 Dec): paper, square, an
 * ink rule on top, at the bottom of the screen over the app the person was
 * in, with ink words, a small blue "BHAROSA" label and a big blue round mic.
 * While Bharosa listens the mic turns ink and shows five paper bars that
 * move with the voice. Tapping above the sheet closes it. Plain views only.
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

    private val status = TextView(ctx).apply {
        setTextColor(INK)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }
    private val heard = TextView(ctx).apply {
        setTextColor(INK)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
        gravity = Gravity.CENTER
        visibility = View.GONE
    }
    private val mic = Disc(ctx).apply {
        contentDescription = say(EntryWords.ASK)
        setOnClickListener { onMic() }
    }

    val root: View = FrameLayout(ctx).apply {
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        setBackgroundColor(Color.argb(110, 0x12, 0x12, 0x11))
        setOnClickListener { onClose() }
        val sheet = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            isClickable = true   // taps on the sheet don't close it
            background = android.graphics.drawable.LayerDrawable(arrayOf(
                GradientDrawable().apply { setColor(PAPER) },
                // The ink rule along the top edge only.
                GradientDrawable().apply { setColor(INK) },
            )).apply { setLayerHeight(1, maxOf(1, dp(1) * 3 / 2)); setLayerGravity(1, Gravity.TOP) }
            setPadding(dp(24), dp(20), dp(24), dp(24))
            addView(TextView(ctx).apply {
                text = "BHAROSA"
                setTextColor(BLUE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                letterSpacing = 0.12f
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            })
            addView(status, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) })
            addView(heard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
            addView(mic, LinearLayout.LayoutParams(dp(112), dp(112)).apply { topMargin = dp(20); bottomMargin = dp(20) })
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(button(say(EntryWords.OPEN)) { onOpen() }, LinearLayout.LayoutParams(0, dp(56), 1f).apply { marginEnd = dp(8) })
            row.addView(button(say(EntryWords.CLOSE)) { onClose() }, LinearLayout.LayoutParams(0, dp(56), 1f).apply { marginStart = dp(8) })
            addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            // Keep the buttons above the navigation bar.
            setOnApplyWindowInsetsListener { v, insets ->
                val bottom = if (Build.VERSION.SDK_INT >= 30) insets.getInsets(WindowInsets.Type.systemBars()).bottom
                else @Suppress("DEPRECATION") insets.systemWindowInsetBottom
                v.setPadding(dp(24), dp(20), dp(24), dp(24) + bottom)
                insets
            }
        }
        addView(sheet, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
    }

    private fun button(label: String, tap: () -> Unit) = TextView(ctx).apply {
        text = label
        setTextColor(INK)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        gravity = Gravity.CENTER
        // Square, paper, an ink edge: the website's button.
        background = GradientDrawable().apply { setColor(PAPER); cornerRadius = dp(2).toFloat(); setStroke(maxOf(1, dp(1)), INK) }
        isClickable = true; isFocusable = true
        setOnClickListener { tap() }
    }

    fun attach() = mic.bars.attach()
    fun detach() = mic.bars.detach()

    fun listening() { status.text = say(EntryWords.LISTENING); heard.visibility = View.GONE }
    fun idle(w: Words = EntryWords.TAP_TO_SPEAK) { status.text = say(w) }
    fun heard(text: String) { heard.text = "\u201C$text\u201D"; heard.visibility = View.VISIBLE }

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
        /** The paper look (ui2/theme/Theme.kt): paper, ink, Bharosa blue. */
        val PAPER = Color.rgb(0xf1, 0xef, 0xe9)
        val INK = Color.rgb(0x12, 0x12, 0x11)
        val BLUE = Color.rgb(0x1d, 0x55, 0xe0)
    }
}
