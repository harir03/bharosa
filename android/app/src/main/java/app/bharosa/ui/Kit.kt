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
 * Bharosa's look, built only from Android's own ready-made widgets (Button,
 * TextView, Toolbar, LinearLayout, GridLayout) and the phone's own theme
 * (Theme.DeviceDefault.DayNight, res/values/themes.xml). On Android 12+ the
 * colours are the phone's Material You colours (system_accent1/neutral1),
 * so Bharosa matches the rest of the phone; on Android 10 and 11 a fixed
 * teal palette with the same roles. Dark mode follows the phone.
 *
 * Why not Material Components or Compose: both come only from Google's Maven,
 * which the cloud build machine cannot reach (403), so the cloud APK could not
 * be built with them. The roles below are Material 3's (primary, on-primary,
 * container, surface, outline), so moving to MDC on the laptop build is a swap
 * of widgets, not a redesign.
 *
 * Elder-first rules kept: text 20 sp and up for anything to read, every
 * button at least 64 dp tall (Android's minimum is 48 dp), the pressed state
 * always visible (ripple), labels in words, never colour alone.
 */
class Kit(private val ctx: Context) {
    private val d = ctx.resources.displayMetrics.density
    fun dp(v: Int) = (v * d).toInt()

    val dark: Boolean = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    private val dynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    private fun sys(id: Int, fallback: Int): Int = if (dynamic) ctx.getColor(id) else fallback

    // Material 3 roles. Light/dark tones follow the M3 tonal mapping (primary 40/80, container 90/30, surface 98/6).
    val primary = if (dark) sys(android.R.color.system_accent1_200, Color.rgb(128, 213, 197)) else sys(android.R.color.system_accent1_600, Color.rgb(0, 105, 92))
    val onPrimary = if (dark) sys(android.R.color.system_accent1_800, Color.rgb(0, 55, 48)) else Color.WHITE
    val container = if (dark) sys(android.R.color.system_accent1_700, Color.rgb(0, 80, 70)) else sys(android.R.color.system_accent1_100, Color.rgb(178, 236, 224))
    val onContainer = if (dark) sys(android.R.color.system_accent1_100, Color.rgb(178, 236, 224)) else sys(android.R.color.system_accent1_900, Color.rgb(0, 32, 27))
    val surface = if (dark) sys(android.R.color.system_neutral1_900, Color.rgb(20, 24, 23)) else sys(android.R.color.system_neutral1_10, Color.rgb(250, 252, 251))
    val card = if (dark) sys(android.R.color.system_neutral1_800, Color.rgb(37, 43, 41)) else sys(android.R.color.system_neutral2_50, Color.rgb(232, 240, 237))
    val onSurface = if (dark) sys(android.R.color.system_neutral1_100, Color.rgb(224, 227, 225)) else sys(android.R.color.system_neutral1_900, Color.rgb(25, 28, 27))
    val muted = if (dark) sys(android.R.color.system_neutral2_200, Color.rgb(190, 201, 197)) else sys(android.R.color.system_neutral2_700, Color.rgb(63, 73, 70))
    val outline = if (dark) sys(android.R.color.system_neutral2_400, Color.rgb(137, 147, 144)) else sys(android.R.color.system_neutral2_500, Color.rgb(111, 121, 118))

    /** Yes and No keep fixed, well-known colours (green, red) in both modes, always with the word on them. */
    val yes = Color.rgb(46, 125, 50)
    val no = Color.rgb(198, 40, 40)

    private fun rounded(fill: Int, radiusDp: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(fill); cornerRadius = radiusDp * d
        stroke?.let { setStroke(dp(2), it) }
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
            Style.OUTLINED -> Color.TRANSPARENT to primary
        }
        background = pressable(bg, fg, 20, if (style == Style.OUTLINED) outline else null)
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

    /** A rounded card (surface container) holding a column. */
    fun card(fill: Int = card, padDp: Int = 16) = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(padDp), dp(padDp), dp(padDp), dp(padDp))
        background = rounded(fill, 24)
    }

    /** One choice of several (the language row): the chosen one filled, the rest outlined, so it never relies on colour alone. */
    fun segment(t: String, chosen: Boolean, onClick: () -> Unit) =
        button((if (chosen) "✓ " else "") + t, if (chosen) Style.FILLED else Style.OUTLINED, 20f, onClick = onClick).apply {
            contentDescription = t + if (chosen) ", chosen" else ""
        }

    fun row() = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }

    fun matchWrap(topDp: Int = 0) = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(topDp) }
    fun weight(rightDp: Int = 0, heightDp: Int? = null) =
        LinearLayout.LayoutParams(0, heightDp?.let(::dp) ?: LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(rightDp) }

    fun gap(h: Int) = View(ctx).apply { layoutParams = LinearLayout.LayoutParams(1, dp(h)) }

    fun sp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, ctx.resources.displayMetrics)
}
