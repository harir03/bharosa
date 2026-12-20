package app.bharosa.ui2.theme

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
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
 * The website's paper look (draft 3, 20 Dec): warm paper with a faint dot grid,
 * black ink, ruled lines with tick marks and blue "+" corners, big tight capital
 * headlines (Inter Tight), Inter for words, JetBrains Mono for small uppercase
 * labels. Bharosa blue fills only the mic and the one main action of a screen
 * (small blue marks: the "[01]" numbers, "+" corners, the tab you are on, the
 * chosen voice). Green is Yes, red is No and danger, amber is a warning.
 *
 * Contrast on paper #F1EFE9 (WCAG): ink 16.3:1, [Ink.Muted] 7.7:1, [Ink.Faint] 4.9:1,
 * blue 5.3:1, red 4.8:1, green 4.7:1, amber 5.2:1; white on blue 6.1:1, on green
 * 5.4:1. The website's lighter grey #8A857B is only 3.2:1, so no text uses it.
 */
object Ink {
    /** Paper behind everything. */
    val Page = Color(0xFFF1EFE9)
    /** A box on the page: the same paper, so the dot grid stops under its words. */
    val Raised = Color(0xFFF1EFE9)
    /** A pressed-in or chosen surface: a shade darker than paper. */
    val Raised2 = Color(0xFFE6E3DB)
    /** Ruled lines (the website's rgba(18,18,17,.16)). */
    val Line = Color(0x29121211)
    /** A stronger rule (a quiet box's edge). */
    val Line2 = Color(0x4D121211)
    /** The edge of anything that can be pressed or switched: ink, 16:1 (WCAG 1.4.11 needs 3:1). */
    val Edge = Color(0xFF121211)
    val Text = Color(0xFF121211)
    /** Second lines and notes: 7.7:1 on paper. */
    val Muted = Color(0xFF4D4A44)
    /** Small mono labels: 4.9:1 on paper (darker than the website's #8A857B, which fails 4.5:1). */
    val Faint = Color(0xFF6B675F)
    /** Bharosa blue: the mic and the screen's one main action. */
    val Blue = Color(0xFF1D55E0)
    val Red = Color(0xFFC4321F)
    val Amber = Color(0xFF8A5A00)
    val Green = Color(0xFF1F7A3A)
    val White = Color(0xFFFFFFFF)

    fun of(t: Tone): Color = when (t) { Tone.GOOD -> Green; Tone.WARN -> Amber; Tone.BAD -> Red; Tone.PLAIN -> Text }
}

/**
 * Inter Tight (headlines), Inter (words) and JetBrains Mono (labels); the app loads them from
 * res/font, the previews from the same files. Telugu and Hindi come from the phone's own fonts.
 */
data class Fonts(val display: FontFamily, val sans: FontFamily, val mono: FontFamily)

val LocalFonts = staticCompositionLocalOf { Fonts(FontFamily.SansSerif, FontFamily.SansSerif, FontFamily.Monospace) }

/**
 * Text sizes for older eyes: body 20 sp, secondary lines 18 sp, nothing that must
 * be read below 16 sp; Latin mono labels 14 sp (Telugu and Hindi labels 16 sp, see Kit.labelStyle).
 */
object Size {
    val Title = 34.sp
    val Big = 27.sp
    val Lead = 22.sp
    val Body = 20.sp
    val Small = 18.sp
    val Label = 14.sp
    /** Minimum touch target for anything the elder presses. */
    val Target = 64.dp
    /** Where the page's two ruled side lines sit; the header and the bottom bar span between them. */
    val Rail = 12.dp
    /** Text starts this far from the screen's edge. */
    val Pad = 24.dp
}

@Composable
fun BharosaTheme(fonts: Fonts, content: @Composable () -> Unit) {
    val sans = fonts.sans
    val type = Typography(
        // Headlines: Inter Tight ExtraBold, tight; Kit.Headline sets Latin ones in capitals.
        displaySmall = TextStyle(fontFamily = fonts.display, fontWeight = FontWeight.ExtraBold, fontSize = Size.Title, lineHeight = 35.sp, letterSpacing = (-0.035).em),
        headlineSmall = TextStyle(fontFamily = fonts.display, fontWeight = FontWeight.ExtraBold, fontSize = Size.Big, lineHeight = 29.sp, letterSpacing = (-0.03).em),
        titleLarge = TextStyle(fontFamily = fonts.display, fontWeight = FontWeight.Bold, fontSize = Size.Lead, lineHeight = 28.sp, letterSpacing = (-0.01).em),
        titleMedium = TextStyle(fontFamily = sans, fontWeight = FontWeight.Medium, fontSize = Size.Body, lineHeight = 27.sp),
        bodyLarge = TextStyle(fontFamily = sans, fontWeight = FontWeight.Normal, fontSize = Size.Body, lineHeight = 29.sp),
        bodyMedium = TextStyle(fontFamily = sans, fontWeight = FontWeight.Normal, fontSize = Size.Small, lineHeight = 26.sp),
        labelLarge = TextStyle(fontFamily = fonts.mono, fontWeight = FontWeight.Medium, fontSize = Size.Small, lineHeight = 24.sp, letterSpacing = 0.06.em),
        labelSmall = TextStyle(fontFamily = fonts.mono, fontWeight = FontWeight.Medium, fontSize = Size.Label, lineHeight = 19.sp, letterSpacing = 0.08.em),
    )
    val colors = lightColorScheme(
        primary = Ink.Blue, onPrimary = Ink.White,
        secondary = Ink.Text, onSecondary = Ink.Page,
        background = Ink.Page, onBackground = Ink.Text,
        surface = Ink.Page, onSurface = Ink.Text,
        surfaceVariant = Ink.Raised2, onSurfaceVariant = Ink.Muted,
        outline = Ink.Edge, error = Ink.Red, onError = Ink.White,
    )
    CompositionLocalProvider(LocalFonts provides fonts) {
        MaterialTheme(colorScheme = colors, typography = type, content = content)
    }
}

/**
 * The paper behind every screen: a faint dot every 18 dp (the website's dotted
 * sheet) and the two ruled side lines [Size.Rail] in from the edges.
 */
fun Modifier.paper(): Modifier = this.background(Ink.Page).drawBehind {
    val step = 18.dp.toPx(); val r = 1.1.dp.toPx()
    val dot = Color(0x24121211)
    var y = step / 2
    while (y < size.height) {
        var x = step / 2
        while (x < size.width) { drawCircle(dot, r, Offset(x, y)); x += step }
        y += step
    }
    val rail = Size.Rail.toPx()
    drawLine(Ink.Line, Offset(rail, 0f), Offset(rail, size.height), 1.dp.toPx())
    drawLine(Ink.Line, Offset(size.width - rail, 0f), Offset(size.width - rail, size.height), 1.dp.toPx())
}
