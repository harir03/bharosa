package app.bharosa.ui

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Bharosa's look: the "quiet blueprint" of the showcase site
 * (ui-studio project/CREATIVE_DIRECTION.md, knowledge/DESIGN_SYSTEM.md):
 * blueprint blue #0b3577, white ink #f3f7ff, body #c3d3ef, one cyan #8fd3ff
 * for labels, a faint drafting grid behind everything, frames (darker fill,
 * hairline cyan border) only around the caption, the problem tiles and the
 * details, and one white primary button per screen (the mic).
 * Built only from Android's own ready-made widgets (Button, TextView,
 * Toolbar, LinearLayout, GridLayout); Material Components and Compose come
 * from Google's Maven, which the cloud build machine cannot reach.
 *
 * Contrast on #0b3577: white ink about 11:1, body #c3d3ef about 8:1, cyan
 * #8fd3ff about 7.6:1 (WCAG AA needs 4.5:1 for text).
 *
 * Elder-first rules kept: text 20 sp and up for anything to read, every
 * button at least 64 dp tall (Android's minimum is 48 dp), the pressed state
 * always visible (ripple), labels in words, never colour alone.
 */
class Kit(private val ctx: Context) {
    private val d = ctx.resources.displayMetrics.density
    fun dp(v: Int) = (v * d).toInt()

    // The blueprint palette; the same in light and dark mode, like a drawing.
    val surface = Color.rgb(0x0b, 0x35, 0x77)
    val card = Color.rgb(0x08, 0x29, 0x5e)
    val container = Color.rgb(0x14, 0x48, 0x8c)
    val onContainer = Color.rgb(0xf3, 0xf7, 0xff)
    val onSurface = Color.rgb(0xf3, 0xf7, 0xff)
    val muted = Color.rgb(0xc3, 0xd3, 0xef)
    val cyan = Color.rgb(0x8f, 0xd3, 0xff)
    val outline = Color.argb(140, 0x8f, 0xd3, 0xff)
    /** The one white button per screen, with blueprint ink on it. */
    val primary = Color.rgb(0xf3, 0xf7, 0xff)
    val onPrimary = surface

    /** Yes and No keep fixed, well-known colours (green, red) in both modes, always with the word on them. */
    val yes = Color.rgb(46, 125, 50)
    val no = Color.rgb(198, 40, 40)

    private fun rounded(fill: Int, radiusDp: Int, stroke: Int? = null, strokeDp: Int = 2) = GradientDrawable().apply {
        setColor(fill); cornerRadius = radiusDp * d
        stroke?.let { setStroke(dp(strokeDp), it) }
    }

    /** The phone's own ripple on a rounded shape, so every press shows. */
    private fun pressable(fill: Int, ink: Int, radiusDp: Int, stroke: Int? = null) =
        RippleDrawable(ColorStateList.valueOf(Color.argb(60, Color.red(ink), Color.green(ink), Color.blue(ink))),
            rounded(fill, radiusDp, stroke), rounded(Color.WHITE, radiusDp))

    enum class Style { FILLED, TONAL, OUTLINED }

    fun button(text: String, style: Style = Style.TONAL, sizeSp: Float = 22f, fill: Int? = null, onClick: () -> Unit) = Button(ctx).apply {
        this.text = text
        isAllCaps = false
        textSize = sizeSp
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        minHeight = dp(64); minimumHeight = dp(64)
        setPadding(dp(20), dp(14), dp(20), dp(14))
        stateListAnimator = null
        val (bg, fg) = when (style) {
            Style.FILLED -> (fill ?: primary) to (if (fill != null) Color.WHITE else onPrimary)
            Style.TONAL -> container to onContainer
            Style.OUTLINED -> Color.TRANSPARENT to cyan
        }
        background = pressable(bg, if (style == Style.FILLED && fill == null) surface else fg, 14,
            when (style) { Style.OUTLINED -> outline; Style.TONAL -> Color.argb(90, 0x8f, 0xd3, 0xff); else -> null })
        setTextColor(fg)
        setOnClickListener { onClick() }
    }

    fun text(t: String = "", sizeSp: Float = 20f, bold: Boolean = false, color: Int = onSurface) = TextView(ctx).apply {
        text = t; textSize = sizeSp; setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setLineSpacing(0f, 1.15f)
    }

    /** A section heading, read aloud by TalkBack as a heading. */
    fun heading(t: String) = text(t, 20f, bold = true).apply {
        setPadding(0, dp(24), 0, dp(8))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isAccessibilityHeading = true
    }

    /** A frame: darker blueprint with a hairline cyan border, for the caption and the details only. */
    fun card(fill: Int = card, padDp: Int = 16) = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(padDp), dp(padDp), dp(padDp), dp(padDp))
        background = rounded(fill, 10, Color.argb(110, 0x8f, 0xd3, 0xff), 1)
    }

    /** A small mono, upper-case cyan label above a section (one per section), like a drawing's tag. */
    fun eyebrow(t: String) = TextView(ctx).apply {
        text = t.uppercase(); textSize = 15f; setTextColor(cyan); letterSpacing = 0.08f
        typeface = Typeface.MONOSPACE
        setPadding(0, dp(22), 0, dp(6))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isAccessibilityHeading = true
    }

    /** The drafting grid behind a screen: faint minor lines every 24 dp, a little stronger every 120 dp. */
    fun grid(): android.graphics.drawable.Drawable = BlueprintGrid(surface, dp(24))

    /** One choice of several (the language row): the chosen one filled and ticked, the rest outlined, so it never relies on colour alone. */
    fun segment(t: String, chosen: Boolean, onClick: () -> Unit) =
        button((if (chosen) "✓ " else "") + t, if (chosen) Style.TONAL else Style.OUTLINED, 20f, onClick = onClick).apply {
            contentDescription = t + if (chosen) ", chosen" else ""
        }

    fun row() = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }

    fun matchWrap(topDp: Int = 0) = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(topDp) }
    fun weight(rightDp: Int = 0, heightDp: Int? = null) =
        LinearLayout.LayoutParams(0, heightDp?.let(::dp) ?: LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(rightDp) }

    fun gap(h: Int) = View(ctx).apply { layoutParams = LinearLayout.LayoutParams(1, dp(h)) }

    fun sp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, ctx.resources.displayMetrics)
}

/** Blueprint paper: the fill, then a faint grid. Lines are white at 5% (minor) and 9% (major, every fifth). */
class BlueprintGrid(private val fill: Int, private val step: Int) : android.graphics.drawable.Drawable() {
    private val minor = android.graphics.Paint().apply { color = Color.argb(13, 255, 255, 255); strokeWidth = 1f }
    private val major = android.graphics.Paint().apply { color = Color.argb(23, 255, 255, 255); strokeWidth = 1f }
    override fun draw(c: android.graphics.Canvas) {
        val b = bounds
        c.drawColor(fill)
        var i = 0
        var x = b.left.toFloat()
        while (x < b.right) { c.drawLine(x, b.top.toFloat(), x, b.bottom.toFloat(), if (i % 5 == 0) major else minor); x += step; i++ }
        i = 0
        var y = b.top.toFloat()
        while (y < b.bottom) { c.drawLine(b.left.toFloat(), y, b.right.toFloat(), y, if (i % 5 == 0) major else minor); y += step; i++ }
    }
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(cf: android.graphics.ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = android.graphics.PixelFormat.OPAQUE
}
