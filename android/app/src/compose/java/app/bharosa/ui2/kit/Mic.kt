package app.bharosa.ui2.kit

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.em
import app.bharosa.core.flow.Words
import app.bharosa.core.voice.HoldToTalk
import kotlinx.coroutines.withTimeoutOrNull
import app.bharosa.core.ui.ScreenWords
import app.bharosa.ui2.theme.Ink
import app.bharosa.ui2.theme.Size

/**
 * The big blue mic (core/voice/HoldToTalk decides). Press: Bharosa stops
 * talking first (barge-in) and listening starts at once. Let go after a hold:
 * what was heard is sent. A short tap: listening goes on until the person
 * stops talking; a tap while listening ends it and keeps what was heard (it
 * turns ink with a paper Stop square then). TalkBack's double tap toggles listening.
 * Round, the one round thing on the sheet: a paper gap and a thin ring around it.
 */
@Composable
fun MicButton(
    listening: Boolean,
    onStart: () -> Unit,
    onFinish: () -> Unit,
    size: Dp = 80.dp,
    onHush: () -> Unit = {},
    onHolding: (Boolean) -> Unit = {},
) {
    val now by rememberUpdatedState(listening)
    val start by rememberUpdatedState(onStart)
    val finish by rememberUpdatedState(onFinish)
    val hush by rememberUpdatedState(onHush)
    val hold by rememberUpdatedState(onHolding)
    val logic = remember { HoldToTalk() }
    val label = (if (listening) ScreenWords.STOP else ScreenWords.MIC).t()
    val ring = if (listening) Ink.Text else Ink.Blue.copy(alpha = 0.35f)
    val disc = if (listening) Ink.Text else Ink.Blue
    fun run(a: HoldToTalk.Act) = when (a) {
        HoldToTalk.Act.HUSH -> hush()
        HoldToTalk.Act.START -> start()
        HoldToTalk.Act.SEND, HoldToTalk.Act.STOP -> finish()
        HoldToTalk.Act.KEEP -> {}
    }
    Box(
        Modifier.size(size + 36.dp)
            .drawBehind {
                // Listening: a faint ink halo; always: paper, then a thin ring 8 dp out.
                if (listening) drawCircle(Ink.Text.copy(alpha = 0.06f), radius = this.size.minDimension / 2)
                drawCircle(Ink.Page, radius = size.toPx() / 2 + 9.dp.toPx())
                drawCircle(ring, radius = size.toPx() / 2 + 8.5.dp.toPx(), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
            }
            .semantics {
                role = Role.Button
                contentDescription = label
                onClick(label) {
                    if (now) finish() else { hush(); start() }
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(size).clip(CircleShape).background(disc)
                .pointerInput(Unit) {
                    detectTapGestures(onPress = {
                        // Speaking is not known here: HUSH is always asked for, and the session stops only what talks.
                        val acts = logic.down(System.currentTimeMillis(), now, speaking = true)
                        if (acts.isEmpty()) return@detectTapGestures
                        acts.forEach(::run)
                        var released = withTimeoutOrNull(logic.holdMs) { tryAwaitRelease() }
                        if (released == null) {
                            if (logic.holding(System.currentTimeMillis())) hold(true)
                            released = tryAwaitRelease()
                            hold(false)
                        }
                        val t = System.currentTimeMillis()
                        (if (released) logic.up(t) else logic.cancel(t))?.let(::run)
                    })
                },
            contentAlignment = Alignment.Center,
        ) {
            // Listening: a solid paper square (the Stop sign), as the draft; else the white mic.
            if (listening) Box(Modifier.size(26.dp).background(Ink.Page)) else Glyph(Ico.MIC, Ink.White, 36.dp)
        }
    }
}

/** Bars that follow the voice level (0..1) while listening; still when the level is 0. */
@Composable
fun Waveform(level: Float, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition()
    val phase by t.animateFloat(0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse))
    val shape = listOf(0.35f, 0.6f, 0.85f, 0.55f, 1f, 0.7f, 0.9f, 0.5f, 0.3f)
    Row(modifier.height(40.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        shape.forEachIndexed { i, s ->
            val wobble = if (i % 2 == 0) phase else 1f - phase
            val h = 6f + 34f * s * (0.25f + 0.75f * level.coerceIn(0f, 1f)) * (0.7f + 0.3f * wobble)
            Box(Modifier.width(4.dp).height(h.dp).background(Ink.Text))
        }
    }
}

/** The three languages, each named in its own script. */
val LANGS = listOf("te-IN" to "తెలుగు", "hi-IN" to "हिंदी", "en-IN" to "English")

fun langLabel(tag: String) = LANGS.firstOrNull { it.first == tag }?.second ?: tag

/** The language beside the mic: a square ink-edged box ("ENGLISH ▾") that opens the three languages. 64 dp tall to press. */
@Composable
fun LanguageChip(lang: String, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val name = ScreenWords.LANGUAGE.t()
    Box {
        Row(
            Modifier.heightIn(min = Size.Target).clickable(role = Role.Button, onClickLabel = name) { open = true }
                // Read once as "Language: తెలుగు" (the pill's own text no longer read a second time).
                .clearAndSetSemantics { contentDescription = "$name: ${langLabel(lang)}" }.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.border(1.dp, Ink.Edge).padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val l = langLabel(lang)
                Text(if (isLatin(l)) l.uppercase() else l, style = if (isLatin(l)) MaterialTheme.typography.labelSmall.copy(fontSize = 16.sp) else MaterialTheme.typography.bodyMedium, color = Ink.Text)
                Spacer(Modifier.width(6.dp))
                Glyph(Ico.DOWN, Ink.Text, 18.dp)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.background(Ink.Page).border(1.dp, Ink.Edge)) {
            for ((tag, label) in LANGS) DropdownMenuItem(
                text = { Text(label, fontSize = Size.Lead, color = Ink.Text) },
                // The language in use has a tick, not only a "selected" flag for TalkBack.
                leadingIcon = { if (tag == lang) Glyph(Ico.CHECK, Ink.Text, 22.dp) else Spacer(Modifier.size(22.dp)) },
                onClick = { open = false; onPick(tag) },
                modifier = Modifier.heightIn(min = Size.Target).semantics { selected = tag == lang },
            )
        }
    }
}

enum class Tab { HOME, TASKS, DID, SETTINGS }

/**
 * The bottom bar: Home and All tasks on the left, the mic in the middle, What I
 * did and Settings on the right, between the page's side rules, a rule over it.
 * Each tab is a 64 dp target with its name under the icon in mono capitals (Telugu
 * and Hindi in their own script, and they may wrap to two lines); the tab you are on is blue.
 */
@Composable
fun BottomBar(tab: Tab?, onTab: (Tab) -> Unit, mic: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Size.Rail).background(Ink.Page)
            .drawBehind { drawLine(Ink.Line, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, 0f), 1.dp.toPx()) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TabItem(Tab.HOME, Ico.HOME, ScreenWords.HOME, tab, onTab, Modifier.weight(1f))
        TabItem(Tab.TASKS, Ico.TASKS, ScreenWords.ALL_TASKS, tab, onTab, Modifier.weight(1f))
        Box(Modifier.widthIn(min = 116.dp), contentAlignment = Alignment.Center) { mic() }
        TabItem(Tab.DID, Ico.HISTORY, ScreenWords.WHAT_I_DID, tab, onTab, Modifier.weight(1f))
        TabItem(Tab.SETTINGS, Ico.SETTINGS, ScreenWords.SETTINGS, tab, onTab, Modifier.weight(1f))
    }
}

@Composable
private fun TabItem(me: Tab, icon: Ico, words: Words, now: Tab?, onTab: (Tab) -> Unit, modifier: Modifier) {
    val on = me == now
    val c = if (on) Ink.Blue else Ink.Muted
    val label = words.t()
    // Icons on one line whatever the label: each tab is the same height and starts its icon at the same
    // place, so a one-line label ("HOME") and a two-line one ("ALL / TASKS") no longer sit at different heights.
    Column(
        modifier.heightIn(min = 108.dp).clickable(role = Role.Tab) { onTab(me) }
            .semantics { selected = on }.padding(top = 30.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Top,
    ) {
        Glyph(icon, c, 26.dp)
        Spacer(Modifier.height(5.dp))
        // A tab is ~70 dp wide: past 1.15x text, "Settings" broke mid-word ("Setting / s"). The label stops
        // growing at 1.15x (the icon and the screen's own text still follow the phone's size).
        val fs = androidx.compose.ui.platform.LocalDensity.current.fontScale
        val k = if (fs > 1.15f) 1.15f / fs else 1f
        // Latin: mono capitals at 13 sp, no extra spacing, not grown with the phone's text size:
        // "SETTINGS" is 62 dp wide in a 68 dp tab (at 14 sp it touched the page's side rule).
        val latin = isLatin(label)
        val st = if (latin) MaterialTheme.typography.labelSmall.copy(fontSize = 13.sp / fs.coerceAtLeast(1f), lineHeight = 16.sp / fs.coerceAtLeast(1f), letterSpacing = 0.sp)
        else MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp * k, lineHeight = 17.sp * k)
        CapsText(label, style = st, color = c, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.fillMaxWidth())
    }
}
