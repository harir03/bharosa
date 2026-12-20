package app.bharosa.ui2.kit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.bharosa.core.flow.Words
import app.bharosa.core.ui.Chip
import app.bharosa.core.ui.Tone
import app.bharosa.core.ui.Verdict
import app.bharosa.ui2.theme.Ink
import app.bharosa.ui2.theme.LocalFonts
import app.bharosa.ui2.theme.Size

/** The elder's language tag ("te-IN"), for every line on screen. */
val LocalLang = staticCompositionLocalOf { "te-IN" }

/** These words in the elder's language. */
@Composable
fun Words.t(): String = get(LocalLang.current)

/** English under the chosen language, smaller, for a helper; null when English is chosen. */
@Composable
fun Words.helper(): String? = if (LocalLang.current.startsWith("en")) null else en

val Radius = RoundedCornerShape(10.dp)

/** Bharosa's mark: a white ring with a dot. Not Vercel's triangle. */
@Composable
fun Mark(size: Dp = 22.dp, color: Color = Ink.White) {
    Canvas(Modifier.size(size).clearAndSetSemantics { }) {
        val r = this.size.minDimension / 2
        val stroke = r * 0.26f
        drawCircle(color, radius = r - stroke / 2, style = Stroke(stroke))
        drawCircle(color, radius = r * 0.30f, center = Offset(this.size.width / 2, this.size.height / 2))
    }
}

/** A small mono uppercase label (one per block, never a sentence). */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = Ink.Muted) {
    // Wide letter spacing breaks Telugu and Devanagari clusters apart, so only Latin labels get it.
    val latin = text.all { it.code < 0x0250 }
    val style = MaterialTheme.typography.labelSmall.let { if (latin) it else it.copy(letterSpacing = 0.sp, fontSize = 14.sp) }
    Text(text.uppercase(), modifier = modifier, style = style, color = color)
}

@Composable
fun StatusChip(chip: Chip, modifier: Modifier = Modifier) {
    val c = if (chip.tone == Tone.PLAIN) Ink.Muted else Ink.of(chip.tone)
    val say = chip.say.t()
    Row(
        modifier
            .border(1.dp, if (chip.tone == Tone.PLAIN) Ink.Line2 else c.copy(alpha = 0.45f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .semantics { contentDescription = say },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (chip.tone != Tone.PLAIN) {
            Box(Modifier.size(6.dp).background(c, CircleShape))
            Spacer(Modifier.width(6.dp))
        }
        Text(chip.text, style = MaterialTheme.typography.labelSmall, color = c, maxLines = 1)
    }
}

/** A plain pill with mono text, e.g. "FIRST", "STEP 2 OF 5". */
@Composable
fun Tag(text: String, color: Color = Ink.Muted) {
    Text(
        text.uppercase(), style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1,
        modifier = Modifier.border(1.dp, Ink.Line2, CircleShape).padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/** The top of every screen: the mark and a name (or a back arrow and a title), a chip on the right. */
@Composable
fun TopBar(title: String, onBack: (() -> Unit)? = null, right: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = Size.Target).padding(start = if (onBack != null) 4.dp else 20.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            val back = app.bharosa.core.ui.ScreenWords.BACK.t()
            Box(
                Modifier.size(Size.Target).clip(CircleShape).clickable(role = Role.Button, onClickLabel = back) { onBack() }
                    .semantics { contentDescription = back },
                contentAlignment = Alignment.Center,
            ) { Glyph(Ico.BACK, Ink.Text, 28.dp) }
        } else {
            Mark()
            Spacer(Modifier.width(10.dp))
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = Ink.Text, modifier = Modifier.weight(1f).semantics { heading() }, maxLines = 1, overflow = TextOverflow.Ellipsis)
        right()
    }
}

/** A tappable row on a faint raised card: title, a smaller line under it, a chevron. At least 72 dp tall. */
@Composable
fun RowCard(
    title: String,
    modifier: Modifier = Modifier,
    sub: String? = null,
    lead: Ico? = null,
    trail: Ico? = Ico.RIGHT,
    onClick: (() -> Unit)? = null,
    right: @Composable RowScope.() -> Unit = {},
) {
    val base = modifier.fillMaxWidth().clip(Radius).background(Ink.Raised.copy(alpha = 0.92f)).border(1.dp, Ink.Line, Radius)
    Row(
        (if (onClick != null) base.clickable(role = Role.Button) { onClick() } else base).heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (lead != null) { Glyph(lead, Ink.Text, 26.dp); Spacer(Modifier.width(14.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Ink.Text)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodyMedium, color = Ink.Muted)
        }
        right()
        if (trail != null && onClick != null) { Spacer(Modifier.width(8.dp)); Glyph(trail, Ink.Muted, 22.dp) }
    }
}

/** The one white button on a screen. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: Ico? = null, enabled: Boolean = true) {
    Button(
        onClick = onClick, enabled = enabled, shape = Radius,
        modifier = modifier.fillMaxWidth().heightIn(min = Size.Target),
        colors = ButtonDefaults.buttonColors(containerColor = Ink.White, contentColor = Ink.Page, disabledContainerColor = Ink.Raised2, disabledContentColor = Ink.Muted),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) { ButtonInside(text, icon, if (enabled) Ink.Page else Ink.Muted) }
}

/** Everything that is not the primary action: hairline border, white ink. */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: Ico? = null, color: Color = Ink.Text) {
    OutlinedButton(
        onClick = onClick, shape = Radius,
        modifier = modifier.fillMaxWidth().heightIn(min = Size.Target),
        border = BorderStroke(1.dp, Ink.Line2),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.Transparent, contentColor = color),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) { ButtonInside(text, icon, color) }
}

/**
 * Yes and No: outlined in the status colour with a faint fill of it (Geist's
 * way of showing status), big, with the English under the chosen language.
 */
@Composable
fun ToneButton(words: Words, tone: Tone, icon: Ico, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Ink.of(tone)
    OutlinedButton(
        onClick = onClick, shape = Radius,
        modifier = modifier.fillMaxWidth().heightIn(min = 80.dp),
        border = BorderStroke(1.5.dp, c.copy(alpha = 0.7f)),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = c.copy(alpha = 0.10f), contentColor = c),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Glyph(icon, c, 28.dp)
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(words.t(), fontSize = Size.Big, fontWeight = FontWeight.SemiBold, color = c, fontFamily = LocalFonts.current.sans)
            words.helper()?.let { Text(it, fontSize = 15.sp, color = c.copy(alpha = 0.8f), fontFamily = LocalFonts.current.sans) }
        }
    }
}

@Composable
private fun ButtonInside(text: String, icon: Ico?, color: Color) {
    if (icon != null) { Glyph(icon, color, 22.dp); Spacer(Modifier.width(10.dp)) }
    Text(text, style = MaterialTheme.typography.labelLarge, color = color, textAlign = TextAlign.Center)
}

/** A switch on a row the whole width of which can be pressed. */
@Composable
fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, sub: String? = null, lead: Ico? = null) {
    Row(
        Modifier.fillMaxWidth().clip(Radius).toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 72.dp).padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (lead != null) { Glyph(lead, Ink.Text, 26.dp); Spacer(Modifier.width(14.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Ink.Text)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodyMedium, color = Ink.Muted)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked, onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Ink.Page, checkedTrackColor = Ink.White, checkedBorderColor = Ink.White,
                uncheckedThumbColor = Ink.Muted, uncheckedTrackColor = Ink.Raised2, uncheckedBorderColor = Ink.Line2,
            ),
        )
    }
}

/** A thin progress line: white on the hairline colour. */
@Composable
fun ProgressLine(fraction: Float, modifier: Modifier = Modifier, color: Color = Ink.White) {
    Box(modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Ink.Line)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(4.dp).clip(CircleShape).background(color))
    }
}

/** A hairline between blocks. */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Ink.Line))
}

/** Someone else's words, quoted: a bar on the left, grey text. */
@Composable
fun Quote(text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth()) {
        Box(Modifier.width(2.dp).heightIn(min = 24.dp).background(Ink.Line2))
        Spacer(Modifier.width(12.dp))
        Text("\u201C$text\u201D", style = MaterialTheme.typography.bodyMedium, color = Ink.Muted, modifier = Modifier.padding(vertical = 2.dp))
    }
}

/** The verdict of a check: tinted box, title in the status colour, reasons as a list. Never "safe". */
@Composable
fun VerdictBox(v: Verdict, modifier: Modifier = Modifier) {
    val c = if (v.tone == Tone.PLAIN) Ink.Text else Ink.of(v.tone)
    Column(
        modifier.fillMaxWidth().clip(Radius).background(if (v.tone == Tone.PLAIN) Ink.Raised else c.copy(alpha = 0.07f))
            .border(1.dp, if (v.tone == Tone.PLAIN) Ink.Line2 else c.copy(alpha = 0.5f), Radius).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(v.title.t(), style = MaterialTheme.typography.headlineSmall, color = c, modifier = Modifier.semantics { heading() })
        for (r in v.reasons) Row {
            Text("•", style = MaterialTheme.typography.bodyLarge, color = c)
            Spacer(Modifier.width(10.dp))
            Text(r.t(), style = MaterialTheme.typography.bodyLarge, color = Ink.Text)
        }
    }
}

/** A round initial, for a trusted person. */
@Composable
fun Avatar(name: String) {
    Box(Modifier.size(44.dp).clip(CircleShape).background(Ink.Raised2).border(1.dp, Ink.Line2, CircleShape), contentAlignment = Alignment.Center) {
        Text(name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = Ink.Text)
    }
}

/** A square button for one icon (move up, remove): 64 dp, with a spoken name. */
@Composable
fun IconAction(i: Ico, label: String, onClick: () -> Unit, tint: Color = Ink.Text) {
    Box(
        Modifier.size(Size.Target).clip(Radius).clickable(role = Role.Button, onClickLabel = label) { onClick() }.semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Glyph(i, tint, 24.dp) }
}
