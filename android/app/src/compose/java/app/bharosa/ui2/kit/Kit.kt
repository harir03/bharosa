package app.bharosa.ui2.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.bharosa.core.flow.Words
import app.bharosa.core.ui.Chip
import app.bharosa.core.ui.Tone
import app.bharosa.core.ui.Verdict
import app.bharosa.ui2.theme.Ink
import app.bharosa.ui2.theme.LocalFonts
import app.bharosa.ui2.theme.Size

/** The elder's language tag ("te-IN"), for every line on screen. */
val LocalLang = staticCompositionLocalOf { "en-IN" }

/** These words in the elder's language. */
@Composable
fun Words.t(): String = get(LocalLang.current)

/** English under the chosen language, smaller, for a helper; null when English is chosen. */
@Composable
fun Words.helper(): String? = if (LocalLang.current.startsWith("en")) null else en

/** Square corners, as the website's sheet (2 dp only softens the pixels). */
val Radius = RoundedCornerShape(2.dp)

/** Bharosa's mark, as on the website: a blue square with a white tick. */
@Composable
fun Mark(size: Dp = 22.dp, color: Color = Ink.Blue) {
    Box(
        Modifier.size(size).clearAndSetSemantics { }.background(color).drawBehind {
            val w = this.size.width
            val s = w * 0.13f
            drawLine(Ink.White, Offset(w * 0.25f, w * 0.52f), Offset(w * 0.43f, w * 0.70f), s, StrokeCap.Square)
            drawLine(Ink.White, Offset(w * 0.43f, w * 0.70f), Offset(w * 0.76f, w * 0.33f), s, StrokeCap.Square)
        },
    )
}

/** True when every letter is Latin (the mono label style and capitals suit it). */
fun isLatin(text: String) = text.all { it.code < 0x0250 }

/**
 * The style of a small label. Latin: JetBrains Mono, uppercase, wide spacing (the
 * website's labels). Telugu and Hindi: the mono font has neither script, so the
 * fallback came out at mono's wide word gaps and letter spacing pulled the
 * clusters apart ("మొ ద ట"); they get Inter's fallback at 16 sp, no extra spacing.
 */
@Composable
fun labelStyle(text: String): TextStyle {
    val base = MaterialTheme.typography.labelSmall
    return if (isLatin(text)) base else base.copy(fontFamily = LocalFonts.current.sans, letterSpacing = 0.sp, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium)
}

/**
 * Text set in capitals when it is Latin (labels, titles, button words), while
 * TalkBack still reads it as written: all-capital words can be spelt out letter by letter.
 */
@Composable
fun CapsText(
    text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE, textAlign: TextAlign? = null, overflow: TextOverflow = TextOverflow.Clip,
) {
    if (!isLatin(text)) { Text(text, style = style, color = color, maxLines = maxLines, textAlign = textAlign, overflow = overflow, modifier = modifier); return }
    // The capitals are drawn inside; the box around them carries the words as written.
    // A centred label in a wider box (a tab's "HOME") sits in the middle, not at the box's left edge.
    val at = when (textAlign) { TextAlign.Center -> Alignment.TopCenter; TextAlign.End, TextAlign.Right -> Alignment.TopEnd; else -> Alignment.TopStart }
    Box(modifier.clearAndSetSemantics { this.text = AnnotatedString(text) }, contentAlignment = at) {
        Text(text.uppercase(), style = style, color = color, maxLines = maxLines, textAlign = textAlign, overflow = overflow)
    }
}

/**
 * A screen's big headline: Inter Tight ExtraBold in capitals, tight (Latin). Telugu
 * and Hindi keep the phone's font with room between lines: their marks above and
 * below the letters were cut at the Latin line height.
 */
@Composable
fun Headline(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.displaySmall, color: Color = Ink.Text, live: Boolean = false, heading: Boolean = true) {
    val latin = isLatin(text)
    // Headlines are already big: past 1.15x they stop growing (as Android 14 scales large text less), so at
    // 1.3x the Yes and No under a long question stay on the first screen instead of below the fold.
    val fs = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val k = if (fs > 1.15f) 1.15f / fs else 1f
    val capped = if (k < 1f) style.copy(fontSize = style.fontSize * k, lineHeight = style.lineHeight * k) else style
    val st = if (latin) capped else capped.copy(letterSpacing = 0.sp, lineHeight = capped.fontSize * 1.4f, fontWeight = FontWeight.Bold, fontFamily = LocalFonts.current.sans)
    if (!latin) {
        Text(text, style = st, color = color, modifier = modifier.semantics { if (heading) heading(); if (live) liveRegion = LiveRegionMode.Polite })
        return
    }
    Box(modifier.clearAndSetSemantics {
        this.text = AnnotatedString(text)
        if (heading) heading()
        if (live) liveRegion = LiveRegionMode.Polite
    }) { Text(text.uppercase(), style = st, color = color) }
}

/**
 * A small mono label (one per block, never a sentence). [num] puts the website's
 * blue "[01]" before it; TalkBack reads only the label, as written.
 */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = Ink.Faint, num: Int? = null) {
    val shown = if (isLatin(text)) text.uppercase() else text
    val st = labelStyle(text)
    if (text.isEmpty() && num != null) {
        // The number alone: decorative (the header's cell says the step).
        Text("[%02d]".format(num), modifier = modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.labelSmall, color = Ink.Blue)
        return
    }
    if (num == null) {
        if (shown == text) Text(text, modifier = modifier, style = st, color = color)
        else Box(modifier.clearAndSetSemantics { this.text = AnnotatedString(text) }) { Text(shown, style = st, color = color) }
    } else {
        val mono = MaterialTheme.typography.labelSmall
        val s = buildAnnotatedString {
            withStyle(SpanStyle(color = Ink.Blue, fontFamily = mono.fontFamily, letterSpacing = mono.letterSpacing, fontSize = mono.fontSize)) { append("[%02d] ".format(num)) }
            append(shown)
        }
        Box(modifier.clearAndSetSemantics { this.text = AnnotatedString(text) }) { Text(s, style = st, color = color) }
    }
}

/** The status in the header's right-hand cell: a dot and a mono word; on ink (listening) the words are paper. */
@Composable
fun StatusChip(chip: Chip, modifier: Modifier = Modifier, onInk: Boolean = false) {
    val c = when {
        onInk -> Ink.Page
        chip.tone == Tone.GOOD -> Ink.Blue
        chip.tone == Tone.PLAIN -> Ink.Muted
        else -> Ink.of(chip.tone)
    }
    val say = chip.say.t()
    Row(
        // One node: TalkBack says the status in the person's language, not the mono label too.
        modifier.clearAndSetSemantics { contentDescription = say },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (chip.tone != Tone.PLAIN || onInk) {
            Box(Modifier.size(7.dp).background(c, CircleShape))
            Spacer(Modifier.width(7.dp))
        }
        Text(chip.text, style = labelStyle(chip.text), color = c, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** A mono tag, e.g. "FIRST", "STEP 2 OF 5": boxed in ink, or plain when it sits in the header's cell. */
@Composable
fun Tag(text: String, color: Color = Ink.Muted, boxed: Boolean = true) {
    CapsText(
        text, style = labelStyle(text), color = color, maxLines = 1,
        modifier = if (boxed) Modifier.border(1.dp, Ink.Edge).padding(horizontal = 8.dp, vertical = 4.dp) else Modifier,
    )
}

/** The website's ruler: a rule with a tick every 24 dp hanging under it. */
@Composable
fun Ruler(modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().height(7.dp).drawBehind {
            val px = 1.dp.toPx()
            drawLine(Ink.Line, Offset(0f, px / 2), Offset(size.width, px / 2), px)
            val step = 24.dp.toPx()
            var x = 0f
            while (x <= size.width) { drawLine(Ink.Line, Offset(x + px / 2, 0f), Offset(x + px / 2, size.height), px); x += step }
        },
    )
}

/**
 * The top of every screen, as the website's header: the blue mark and a capital name (or a
 * back arrow in its own cell and the title), then a cell on the right (a status, a step) behind
 * a vertical rule; a ruler with tick marks under it all. [fill] fills the right cell (ink while
 * listening). When the cell and the title don't fit side by side (Hindi, big text, "CLOUD AI ·
 * USES INTERNET"), the cell's words move under the title instead of squeezing the title to nothing.
 */
@Composable
fun TopBar(title: String, onBack: (() -> Unit)? = null, fill: Color? = null, right: @Composable RowScope.() -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Size.Rail)) {
        Layout(
            modifier = Modifier.fillMaxWidth(),
            content = {
                if (onBack != null) {
                    val back = app.bharosa.core.ui.ScreenWords.BACK.t()
                    Box(
                        Modifier.size(Size.Target).clickable(role = Role.Button, onClickLabel = back) { onBack() }
                            .semantics { contentDescription = back }
                            .drawBehind { drawLine(Ink.Line, Offset(size.width - 0.5f, 0f), Offset(size.width - 0.5f, size.height), 1.dp.toPx()) },
                        contentAlignment = Alignment.Center,
                    ) { Glyph(Ico.BACK, Ink.Text, 28.dp) }
                } else {
                    Row(Modifier.padding(start = 12.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) { Mark() }
                }
                Box(Modifier.padding(start = if (onBack != null) 14.dp else 0.dp)) {
                    CapsText(title, style = MaterialTheme.typography.titleLarge, color = Ink.Text, modifier = Modifier.semantics { heading() }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, content = right)
                Box(Modifier.background(Ink.Line))
                Box(Modifier.background(fill ?: Color.Transparent))
            },
        ) { ms, c ->
            val loose = Constraints(maxWidth = c.maxWidth)
            val lead = ms[0].measure(loose)
            val room = (c.maxWidth - lead.width).coerceAtLeast(0)
            val chipW = ms[2].maxIntrinsicWidth(Constraints.Infinity)
            // The cell's own padding alone is not a chip.
            val hasChip = chipW > 28.dp.roundToPx()
            val gap = 8.dp.roundToPx()
            val inline = !hasChip || ms[1].maxIntrinsicWidth(Constraints.Infinity) + gap + chipW <= room
            val chip = ms[2].measure(Constraints(maxWidth = room))
            val text = ms[1].measure(Constraints(maxWidth = if (inline && hasChip) room - chip.width - gap else room))
            val target = Size.Target.roundToPx()
            val rowH = maxOf(target, lead.height, text.height, if (inline) chip.height else 0)
            val below = if (inline || !hasChip) 0 else chip.height + 12.dp.roundToPx()
            val rule = ms[3].measure(Constraints.fixed(1.dp.roundToPx(), rowH))
            val cell = ms[4].measure(Constraints.fixed(if (inline && hasChip) chip.width else 0, rowH))
            layout(c.maxWidth, rowH + below) {
                lead.placeRelative(0, (rowH - lead.height) / 2)
                text.placeRelative(lead.width, (rowH - text.height) / 2)
                if (hasChip && inline) {
                    cell.placeRelative(c.maxWidth - chip.width, 0)
                    rule.placeRelative(c.maxWidth - chip.width - rule.width, 0)
                    chip.placeRelative(c.maxWidth - chip.width, (rowH - chip.height) / 2)
                } else if (hasChip) {
                    chip.placeRelative((lead.width - 14.dp.roundToPx()).coerceAtLeast(0), rowH)
                }
            }
        }
        Ruler()
    }
}

/** The square cell with an arrow at the end of a ruled row (decorative: the row is the button). */
@Composable
fun ArrowCell(icon: Ico = Ico.ARROW_RIGHT, color: Color = Ink.Text) {
    Box(Modifier.size(40.dp).border(1.dp, color), contentAlignment = Alignment.Center) { Glyph(icon, color, 20.dp) }
}

/** The small line under a row's title: mono capitals when it is a label ([mono]) in Latin letters, else a plain grey line. */
@Composable
private fun SubLine(sub: String, mono: Boolean) {
    if (mono && isLatin(sub)) CapsText(sub, style = MaterialTheme.typography.labelSmall, color = Ink.Faint, modifier = Modifier.padding(top = 3.dp))
    else Text(sub, style = MaterialTheme.typography.bodyMedium, color = Ink.Muted)
}

private fun DrawScope.rule(bottom: Boolean) {
    val px = 1.dp.toPx()
    val y = if (bottom) size.height - px / 2 else px / 2
    drawLine(Ink.Line, Offset(0f, y), Offset(size.width, y), px)
}

/**
 * A ruled row, as the website's tables: title, a smaller line under it, a square arrow cell
 * when it can be pressed, a rule under it. At least 72 dp tall. [lead] an icon before the words;
 * [monoSub] sets the line under the title as a mono label (a group name), not a sentence or names.
 */
@Composable
fun RowCard(
    title: String,
    modifier: Modifier = Modifier,
    sub: String? = null,
    lead: Ico? = null,
    trail: Ico? = Ico.ARROW_RIGHT,
    onClick: (() -> Unit)? = null,
    monoSub: Boolean = false,
    right: @Composable RowScope.() -> Unit = {},
) {
    val base = modifier.fillMaxWidth().drawBehind { rule(bottom = true) }
    Row(
        // Not pressable: title and line under it still read as one item with TalkBack.
        (if (onClick != null) base.clickable(role = Role.Button) { onClick() } else base.semantics(mergeDescendants = true) {})
            .heightIn(min = 72.dp).padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (lead != null) { Glyph(lead, Ink.Text, 26.dp); Spacer(Modifier.width(14.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Ink.Text)
            if (sub != null) SubLine(sub, monoSub)
        }
        right()
        if (trail != null && onClick != null) { Spacer(Modifier.width(12.dp)); ArrowCell(if (trail == Ico.RIGHT) Ico.ARROW_RIGHT else trail) }
    }
}

/**
 * The website's square button: words in mono capitals (Telugu and Hindi in their own script)
 * and, for a full-width button, an arrow in its own cell behind a rule. 64 dp tall at least.
 */
@Composable
private fun SheetButton(
    text: String, onClick: () -> Unit, modifier: Modifier, fill: Color, edge: Color, ink: Color,
    icon: Ico?, arrow: Boolean, enabled: Boolean, minHeight: Dp = Size.Target, big: Boolean = false, helper: String? = null,
) {
    // Not ready yet: paper with a faint edge and muted words, so a black or blue fill always means "press me"
    // ("CONTINUE WHEN DONE" read as the live button at 45 % ink).
    val fill = if (enabled) fill else Ink.Page
    val edge = if (enabled) edge else Ink.Line2
    val ink = if (enabled) ink else Ink.Muted
    val latin = isLatin(text)
    val base = MaterialTheme.typography.labelLarge
    val st = when {
        !latin -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = if (big) Size.Lead else Size.Body)
        big -> base.copy(fontSize = Size.Body, letterSpacing = 0.08.em)
        else -> base
    }
    // The rule before the arrow: the edge's colour on paper, the words' colour (faded) on a filled button.
    val divider = if (fill == Ink.Page) edge else ink.copy(alpha = 0.45f)
    Row(
        modifier.fillMaxWidth().heightIn(min = minHeight).height(IntrinsicSize.Min).clip(Radius).background(fill).border(1.dp, edge, Radius)
            .clickable(enabled = enabled, role = Role.Button) { onClick() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            // Half-width buttons (no arrow) keep their sides narrow: "వదిలేయండి" at big text broke mid-word with 18 dp.
            Modifier.weight(1f).padding(start = if (arrow) 18.dp else 8.dp, end = if (arrow) 10.dp else 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (arrow) Arrangement.Start else Arrangement.Center,
        ) {
            if (icon != null) { Glyph(icon, ink, if (big) 26.dp else 22.dp); Spacer(Modifier.width(if (arrow) 12.dp else 8.dp)) }
            // A half-width button centres its words, also when they wrap ("USE THIS / VOICE").
            Column(horizontalAlignment = if (arrow) Alignment.Start else Alignment.CenterHorizontally) {
                CapsText(text, style = st, color = ink, textAlign = if (arrow) null else TextAlign.Center)
                // 16 sp at 90 %: the English under the chosen language.
                helper?.let { Text(it, fontSize = 16.sp, color = ink.copy(alpha = 0.9f), fontFamily = LocalFonts.current.sans) }
            }
        }
        if (arrow) {
            Box(Modifier.fillMaxHeight().width(1.dp).background(divider))
            Box(Modifier.width(56.dp).fillMaxHeight(), contentAlignment = Alignment.Center) { Glyph(Ico.ARROW_RIGHT, ink, 22.dp) }
        }
    }
}

/** The screen's one main action: Bharosa blue, white words ([ink] true: black, for setup's Next as the draft has it). */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: Ico? = null, enabled: Boolean = true, ink: Boolean = false, arrow: Boolean = true) {
    val fill = if (ink) Ink.Text else Ink.Blue
    SheetButton(text, onClick, modifier, fill, fill, if (ink) Ink.Page else Ink.White, icon, arrow, enabled)
}

/** Everything that is not the main action: paper, an ink edge, ink words. */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: Ico? = null, color: Color = Ink.Text, arrow: Boolean = true, edge: Color = Ink.Edge) {
    SheetButton(text, onClick, modifier, Ink.Page, edge, color, icon, arrow, true)
}

/**
 * Yes and No, big: Yes filled green with white words, No outlined in red with red
 * words, the English under the chosen language.
 */
@Composable
fun ToneButton(words: Words, tone: Tone, icon: Ico, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Ink.of(tone)
    val good = tone == Tone.GOOD
    SheetButton(
        words.t(), onClick, modifier, if (good) c else Ink.Page, c, if (good) Ink.White else c, icon, arrow = true, enabled = true,
        minHeight = 80.dp, big = true, helper = words.helper(),
    )
}

/** A switch on a ruled row the whole width of which can be pressed. */
@Composable
fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, sub: String? = null, lead: Ico? = null) {
    Row(
        Modifier.fillMaxWidth().drawBehind { rule(bottom = true) }
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 72.dp).padding(horizontal = 4.dp, vertical = 12.dp),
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
                checkedThumbColor = Ink.Page, checkedTrackColor = Ink.Text, checkedBorderColor = Ink.Text,
                uncheckedThumbColor = Ink.Muted, uncheckedTrackColor = Ink.Page, uncheckedBorderColor = Ink.Edge,
            ),
        )
    }
}

/** A thin square progress line: ink on a rule. */
@Composable
fun ProgressLine(fraction: Float, modifier: Modifier = Modifier, color: Color = Ink.Text) {
    // TalkBack reads the percentage.
    Box(modifier.fillMaxWidth().height(4.dp).background(Ink.Line).progressSemantics(fraction.coerceIn(0f, 1f))) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(4.dp).background(color))
    }
}

/** A ruled line between blocks (and over the first row of a ruled list). */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Ink.Line))
}

/** Someone else's words, quoted: a blue bar on the left, grey text. */
@Composable
fun Quote(text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(Modifier.width(2.dp).fillMaxHeight().background(Ink.Blue))
        Spacer(Modifier.width(12.dp))
        Text("\u201C$text\u201D", style = MaterialTheme.typography.bodyMedium, color = Ink.Muted, modifier = Modifier.padding(vertical = 2.dp))
    }
}

/**
 * The website's box: an ink edge on paper with blue "+" marks on two corners.
 * [edge] another colour for a warning; [thick] the edge's width.
 */
@Composable
fun PlusBox(modifier: Modifier = Modifier, edge: Color = Ink.Edge, fill: Color = Ink.Raised, thick: Dp = 1.dp, pad: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().drawWithContent {
            drawContent()
            val arm = 6.dp.toPx(); val w = 1.5.dp.toPx()
            for (p in listOf(Offset(0f, 0f), Offset(size.width, size.height))) {
                drawLine(Ink.Blue, Offset(p.x - arm, p.y), Offset(p.x + arm, p.y), w)
                drawLine(Ink.Blue, Offset(p.x, p.y - arm), Offset(p.x, p.y + arm), w)
            }
        }.background(fill).border(thick, edge).padding(pad),
        content = content,
    )
}

/** A colour with alpha laid on paper, as one solid colour (so the dot grid does not show through). */
fun Color.overPaper(): Color {
    val a = alpha
    return Color(red * a + Ink.Page.red * (1 - a), green * a + Ink.Page.green * (1 - a), blue * a + Ink.Page.blue * (1 - a), 1f)
}

/**
 * The verdict of a check: outlined in its colour (red: a scam; amber: be careful) with a faint
 * fill of it, a capital headline in that colour, the reasons as a list. Never "safe".
 */
@Composable
fun VerdictBox(v: Verdict, modifier: Modifier = Modifier) {
    val c = if (v.tone == Tone.PLAIN) Ink.Text else Ink.of(v.tone)
    Column(
        modifier.fillMaxWidth().background(if (v.tone == Tone.PLAIN) Ink.Raised else c.copy(alpha = 0.05f).overPaper())
            .border(1.5.dp, c).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Headline(v.title.t(), style = MaterialTheme.typography.headlineSmall, color = c)
        for (r in v.reasons) Row {
            Text("•", style = MaterialTheme.typography.bodyLarge, color = c)
            Spacer(Modifier.width(10.dp))
            // Reasons come from the checks in lower case ("it threatens you…"): each starts with a capital here.
            Text(r.t().trim().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyLarge, color = Ink.Text)
        }
    }
}

/** A square initial, for a trusted person. */
@Composable
fun Avatar(name: String) {
    // Decorative: the name beside it is read instead of the initial.
    Box(Modifier.size(44.dp).clearAndSetSemantics { }.background(Ink.Raised2).border(1.dp, Ink.Edge), contentAlignment = Alignment.Center) {
        Text(name.take(1).uppercase(), style = MaterialTheme.typography.titleLarge, color = Ink.Text)
    }
}

/** A square button for one icon (move up, remove): 64 dp, with a spoken name. */
@Composable
fun IconAction(i: Ico, label: String, onClick: () -> Unit, tint: Color = Ink.Text) {
    Box(
        Modifier.size(Size.Target).clickable(role = Role.Button, onClickLabel = label) { onClick() }.semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.size(44.dp).border(1.dp, Ink.Line2), contentAlignment = Alignment.Center) { Glyph(i, tint, 22.dp) } }
}

/**
 * A segmented choice (language, speed): one ink-edged strip, the chosen cell filled ink.
 * Each cell is 64 dp tall and is read as selected or not; words may take two lines.
 */
@Composable
fun Segmented(options: List<String>, chosen: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min).border(1.dp, Ink.Edge)) {
        options.forEachIndexed { i, label ->
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(Ink.Edge))
            val on = i == chosen
            Box(
                Modifier.weight(1f).fillMaxHeight().heightIn(min = Size.Target).background(if (on) Ink.Text else Color.Transparent)
                    .clickable(role = Role.RadioButton) { onPick(i) }.semantics { selected = on }.padding(horizontal = 6.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                val st = if (isLatin(label)) MaterialTheme.typography.labelSmall.copy(fontSize = 15.sp, letterSpacing = 0.06.em)
                else MaterialTheme.typography.titleMedium.copy(fontSize = Size.Small, lineHeight = 24.sp)
                CapsText(label, style = st, color = if (on) Ink.Page else Ink.Text, textAlign = TextAlign.Center, maxLines = 2)
            }
        }
    }
}

/** The website's stat strip: a few big numbers in ruled cells, each with a mono word under it. */
@Composable
fun StatStrip(stats: List<Pair<Int, String>>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min).drawBehind { rule(bottom = false); rule(bottom = true) }) {
        stats.forEachIndexed { i, (n, label) ->
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(Ink.Line))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 10.dp).semantics(mergeDescendants = true) {}) {
                Text("$n", style = MaterialTheme.typography.displaySmall, color = Ink.Text)
                Eyebrow(label)
            }
        }
    }
}
