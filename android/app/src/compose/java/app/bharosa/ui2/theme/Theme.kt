package app.bharosa.ui2.theme

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.bharosa.core.ui.Tone

/**
 * The website's look (Vercel's Geist system, as studied in docs/design-studio):
 * black page, white ink, grey secondary text, hairline borders, a faint
 * blueprint grid, Geist Sans for words and Geist Mono for small uppercase labels.
 * Status colours only for status. One white primary button per screen.
 */
object Ink {
    val Page = Color(0xFF000000)
    val Raised = Color(0xFF0A0A0A)
    val Raised2 = Color(0xFF111111)
    val Line = Color(0xFF262626)
    val Line2 = Color(0xFF333333)
    /**
     * The outline of anything that can be pressed or switched (secondary buttons,
     * language choices, the language pill, an off switch): 3.6:1 on the page, so
     * the edge of a control passes WCAG 1.4.11 (3:1). Card hairlines stay [Line].
     */
    val Edge = Color(0xFF666666)
    val Text = Color(0xFFEDEDED)
    val Muted = Color(0xFFA1A1A1)
    val Red = Color(0xFFFF6166)
    val Amber = Color(0xFFFFB224)
    val Green = Color(0xFF62C073)
    val White = Color(0xFFFFFFFF)

    fun of(t: Tone): Color = when (t) { Tone.GOOD -> Green; Tone.WARN -> Amber; Tone.BAD -> Red; Tone.PLAIN -> Text }
}

/** Geist Sans and Geist Mono; the app loads them from res/font, the previews from the npm package's files. */
data class Fonts(val sans: FontFamily, val mono: FontFamily)

val LocalFonts = staticCompositionLocalOf { Fonts(FontFamily.SansSerif, FontFamily.Monospace) }

/**
 * Text sizes for older eyes: body 20 sp, secondary lines 18 sp, nothing that must
 * be read below 16 sp; Latin mono labels 14 sp (a status like DONE or 62% is read there) (Telugu and Hindi labels 16 sp, see Kit.label).
 */
object Size {
    val Title = 30.sp
    val Big = 26.sp
    val Lead = 22.sp
    val Body = 20.sp
    val Small = 18.sp
    val Label = 14.sp
    /** Minimum touch target for anything the elder presses. */
    val Target = 64.dp
}

@Composable
fun BharosaTheme(fonts: Fonts, content: @Composable () -> Unit) {
    val sans = fonts.sans
    val type = Typography(
        displaySmall = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = Size.Title, lineHeight = 36.sp, letterSpacing = (-0.02).em),
        headlineSmall = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = Size.Big, lineHeight = 32.sp, letterSpacing = (-0.01).em),
        titleLarge = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = Size.Lead, lineHeight = 28.sp),
        titleMedium = TextStyle(fontFamily = sans, fontWeight = FontWeight.Medium, fontSize = Size.Body, lineHeight = 26.sp),
        bodyLarge = TextStyle(fontFamily = sans, fontWeight = FontWeight.Normal, fontSize = Size.Body, lineHeight = 28.sp),
        bodyMedium = TextStyle(fontFamily = sans, fontWeight = FontWeight.Normal, fontSize = Size.Small, lineHeight = 26.sp),
        labelLarge = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = Size.Body, lineHeight = 24.sp),
        labelSmall = TextStyle(fontFamily = fonts.mono, fontWeight = FontWeight.Normal, fontSize = Size.Label, lineHeight = 18.sp, letterSpacing = 0.1.em),
    )
    val colors = darkColorScheme(
        primary = Ink.White, onPrimary = Ink.Page,
        secondary = Ink.Text, onSecondary = Ink.Page,
        background = Ink.Page, onBackground = Ink.Text,
        surface = Ink.Page, onSurface = Ink.Text,
        surfaceVariant = Ink.Raised2, onSurfaceVariant = Ink.Muted,
        outline = Ink.Line2, error = Ink.Red, onError = Ink.Page,
    )
    CompositionLocalProvider(LocalFonts provides fonts) {
        MaterialTheme(colorScheme = colors, typography = type, content = content)
    }
}

/**
 * The drafting grid behind every screen: 16 dp minor lines and 64 dp major
 * lines at very low alpha, so text never fights it.
 */
fun Modifier.blueprint(): Modifier = this.background(Ink.Page).drawBehind {
    val minor = 16.dp.toPx(); val major = 64.dp.toPx()
    val faint = Color.White.copy(alpha = 0.022f); val strong = Color.White.copy(alpha = 0.045f)
    var x = 0f
    while (x < size.width) { drawLine(faint, Offset(x, 0f), Offset(x, size.height), 1f); x += minor }
    var y = 0f
    while (y < size.height) { drawLine(faint, Offset(0f, y), Offset(size.width, y), 1f); y += minor }
    x = 0f
    while (x < size.width) { drawLine(strong, Offset(x, 0f), Offset(x, size.height), 1f); x += major }
    y = 0f
    while (y < size.height) { drawLine(strong, Offset(0f, y), Offset(size.width, y), 1f); y += major }
}
