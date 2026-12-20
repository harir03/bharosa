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
 * Bharosa's look, "bold dark" (20 Dec, replaces the blue blueprint):
 * near-black night #07080d with a soft cyan and violet glow behind each
 * screen, raised dark cards, one electric cyan #5be1ff for labels and the one
 * primary action, and the mic as a large glowing orb, the only round thing on
 * the home screen. The same in light and dark mode, so the demo video and the
 * phone always match.
 * Built only from Android's own ready-made widgets (Button, TextView,
 * Toolbar, LinearLayout, GridLayout); Material Components and Compose come
 * from Google's Maven, which the cloud build machine cannot reach.
 *
 * Contrast on #07080d: ink #f5f7ff about 19:1, body #a7b0c6 about 9:1, cyan
 * #5be1ff about 13:1; dark ink #04121a on the cyan button about 12:1; on the
 * raised card #12151e every text colour stays above 7:1 (WCAG AA needs 4.5:1).
 *
 * Elder-first rules kept: text 20 sp and up for anything to read, every
 * button at least 64 dp tall (Android's minimum is 48 dp), the pressed state
 * always visible (ripple), labels in words, never colour alone.
 */
class Kit(private val ctx: Context) {
    private val d = ctx.resources.displayMetrics.density
    fun dp(v: Int) = (v * d).toInt()

    // The night palette; the same in light and dark mode.
    val surface = Color.rgb(0x07, 0x08, 0x0d)
    val card = Color.rgb(0x12, 0x15, 0x1e)
    val container = Color.rgb(0x1a, 0x1f, 0x2c)
    val onContainer = Color.rgb(0xf5, 0xf7, 0xff)
    val onSurface = Color.rgb(0xf5, 0xf7, 0xff)
    val muted = Color.rgb(0xa7, 0xb0, 0xc6)
    val cyan = Color.rgb(0x5b, 0xe1, 0xff)
    val violet = Color.rgb(0x8b, 0x7c, 0xff)
    val outline = Color.argb(120, 0x5b, 0xe1, 0xff)
    private val hairline = Color.argb(40, 0xff, 0xff, 0xff)
    /** The one cyan button per screen, with dark ink on it. */
    val primary = cyan
    val onPrimary = Color.rgb(0x04, 0x12, 0x1a)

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
        background = pressable(bg, if (style == Style.FILLED && fill == null) onPrimary else fg, 20,
            when (style) { Style.OUTLINED -> outline; Style.TONAL -> hairline; else -> null })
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

    /** A raised dark card with a hairline edge, for the caption and the details. */
    fun card(fill: Int = card, padDp: Int = 16) = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(padDp), dp(padDp), dp(padDp), dp(padDp))
        background = rounded(fill, 24, hairline, 1)
    }

    /**
     * The mic: a round cyan-to-violet orb inside two soft glow rings, [sizeDp]
     * across, with its label inside. The rings breathe slowly (a 2.4 s alpha
     * pulse) so the one thing to press is easy to find; the press shows as a ripple.
     */
    fun orb(text: String, sizeDp: Int = 216, onClick: () -> Unit) = Button(ctx).apply {
        this.text = text
        isAllCaps = false
        textSize = 24f
        gravity = Gravity.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(onPrimary)
        stateListAnimator = null
        val ring = dp(18)
        val glowOuter = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.argb(34, 0x5b, 0xe1, 0xff)) }
        val glowInner = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.argb(60, 0x8b, 0x7c, 0xff)) }
        val core = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(cyan, Color.rgb(0x6f, 0xa8, 0xff), violet)).apply {
            shape = GradientDrawable.OVAL
            setStroke(dp(2), Color.argb(160, 255, 255, 255))
        }
        val layers = android.graphics.drawable.LayerDrawable(arrayOf(glowOuter, glowInner, core)).apply {
            setLayerInset(1, ring / 2, ring / 2, ring / 2, ring / 2)
            setLayerInset(2, ring, ring, ring, ring)
        }
        val mask = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }
        background = RippleDrawable(ColorStateList.valueOf(Color.argb(80, 255, 255, 255)), layers, mask)
        setPadding(ring + dp(12), ring + dp(12), ring + dp(12), ring + dp(12))
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply { gravity = Gravity.CENTER_HORIZONTAL }
        android.animation.ValueAnimator.ofInt(255, 110).apply {
            duration = 2400; repeatMode = android.animation.ValueAnimator.REVERSE; repeatCount = android.animation.ValueAnimator.INFINITE
            addUpdateListener { a -> val v = a.animatedValue as Int; glowOuter.alpha = v; glowInner.alpha = (v + 255) / 2; invalidate() }
            addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) { start() }
                override fun onViewDetachedFromWindow(v: View) { cancel() }
            })
        }
        setOnClickListener { onClick() }
    }

    /** A small round dot, as a leading icon on a tile (cyan for a fix, violet for a task); the tile's words say what it does. */
    fun dot(color: Int, sizeDp: Int = 12) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL; setColor(color); setSize(dp(sizeDp), dp(sizeDp))
    }

    /** A small mono, upper-case cyan label above a section (one per section), like a drawing's tag. */
    fun eyebrow(t: String) = TextView(ctx).apply {
        text = t.uppercase(); textSize = 15f; setTextColor(cyan); letterSpacing = 0.12f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setPadding(0, dp(22), 0, dp(6))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isAccessibilityHeading = true
    }

    /** The night behind a screen: near-black with a cyan glow at the top and a violet one low down. */
    fun grid(): android.graphics.drawable.Drawable = NightGlow(surface, cyan, violet)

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

/**
 * The night background: [fill], then a soft radial [top] glow centred above
 * the screen and a fainter [low] glow at the lower right, both fading to
 * nothing well before the text, so it never lowers contrast.
 */
class NightGlow(private val fill: Int, private val top: Int, private val low: Int) : android.graphics.drawable.Drawable() {
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    private fun glow(c: Int, a: Int) = Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))
    override fun draw(c: android.graphics.Canvas) {
        val b = bounds
        c.drawColor(fill)
        if (b.width() <= 0 || b.height() <= 0) return
        val w = b.width().toFloat()
        val r1 = w * 0.9f
        paint.shader = android.graphics.RadialGradient(b.exactCenterX(), b.top - w * 0.15f, r1,
            intArrayOf(glow(top, 70), glow(top, 18), Color.TRANSPARENT), floatArrayOf(0f, 0.55f, 1f), android.graphics.Shader.TileMode.CLAMP)
        c.drawCircle(b.exactCenterX(), b.top - w * 0.15f, r1, paint)
        val r2 = w * 0.8f
        val cy = b.top + minOf(b.height().toFloat(), w * 2.1f)
        paint.shader = android.graphics.RadialGradient(b.right.toFloat(), cy, r2,
            intArrayOf(glow(low, 40), Color.TRANSPARENT), null, android.graphics.Shader.TileMode.CLAMP)
        c.drawCircle(b.right.toFloat(), cy, r2, paint)
        paint.shader = null
    }
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(cf: android.graphics.ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = android.graphics.PixelFormat.OPAQUE
}
