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
import app.bharosa.core.flow.Words
import app.bharosa.core.voice.HoldToTalk
import kotlinx.coroutines.withTimeoutOrNull
import app.bharosa.core.ui.ScreenWords
import app.bharosa.ui2.theme.Ink
import app.bharosa.ui2.theme.Size

/**
 * The big white mic (core/voice/HoldToTalk decides). Press: Bharosa stops
 * talking first (barge-in) and listening starts at once. Let go after a hold:
 * what was heard is sent. A short tap: listening goes on until the person
 * stops talking; a tap while listening ends it and keeps what was heard (it
 * shows a Stop square then). TalkBack's double tap toggles listening.
 */
@Composable
fun MicButton(
    listening: Boolean,
    onStart: () -> Unit,
    onFinish: () -> Unit,
    size: Dp = 84.dp,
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
    val halo = if (listening) 0.14f else 0.06f
    fun run(a: HoldToTalk.Act) = when (a) {
        HoldToTalk.Act.HUSH -> hush()
        HoldToTalk.Act.START -> start()
        HoldToTalk.Act.SEND, HoldToTalk.Act.STOP -> finish()
        HoldToTalk.Act.KEEP -> {}
    }
    Box(
        Modifier.size(size + 36.dp)
            .drawBehind {
                drawCircle(Color.White.copy(alpha = halo / 2), radius = this.size.minDimension / 2)
                drawCircle(Color.White.copy(alpha = halo), radius = size.toPx() / 2 + 9.dp.toPx())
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
            Modifier.size(size).clip(CircleShape).background(Ink.White)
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
        ) { Glyph(if (listening) Ico.STOP else Ico.MIC, Ink.Page, if (listening) 28.dp else 34.dp) }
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
            Box(Modifier.width(4.dp).height(h.dp).clip(RoundedCornerShape(2.dp)).background(Ink.White))
        }
    }
}

/** The three languages, each named in its own script. */
val LANGS = listOf("te-IN" to "తెలుగు", "hi-IN" to "हिंदी", "en-IN" to "English")

fun langLabel(tag: String) = LANGS.firstOrNull { it.first == tag }?.second ?: tag

/** The language beside the mic: a pill that opens the three languages. 64 dp tall to press. */
@Composable
fun LanguageChip(lang: String, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val name = ScreenWords.LANGUAGE.t()
    Box {
        Row(
            Modifier.heightIn(min = Size.Target).clip(CircleShape).clickable(role = Role.Button, onClickLabel = name) { open = true }
                // Read once as "Language: తెలుగు" (the pill's own text no longer read a second time).
                .clearAndSetSemantics { contentDescription = "$name: ${langLabel(lang)}" }.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.border(1.dp, Ink.Edge, CircleShape).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(langLabel(lang), style = MaterialTheme.typography.bodyMedium, color = Ink.Text)
                Spacer(Modifier.width(6.dp))
                Glyph(Ico.DOWN, Ink.Muted, 18.dp)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for ((tag, label) in LANGS) DropdownMenuItem(
                text = { Text(label, fontSize = Size.Lead, color = Ink.Text) },
                // The language in use has a tick, not only a "selected" flag for TalkBack.
                leadingIcon = { if (tag == lang) Glyph(Ico.CHECK, Ink.White, 22.dp) else Spacer(Modifier.size(22.dp)) },
                onClick = { open = false; onPick(tag) },
                modifier = Modifier.heightIn(min = Size.Target).semantics { selected = tag == lang },
            )
        }
    }
}

enum class Tab { HOME, TASKS, DID, SETTINGS }

/**
 * The bottom bar: Home and All tasks on the left, the mic in the middle, What I
 * did and Settings on the right. Each tab is a 64 dp target with its name under
 * the icon (labels may wrap to two lines in Telugu).
 */
@Composable
fun BottomBar(tab: Tab?, onTab: (Tab) -> Unit, mic: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Ink.Page).drawBehind { drawLine(Ink.Line, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, 0f), 1f) }
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TabItem(Tab.HOME, Ico.HOME, ScreenWords.HOME, tab, onTab, Modifier.weight(1f))
        TabItem(Tab.TASKS, Ico.TASKS, ScreenWords.ALL_TASKS, tab, onTab, Modifier.weight(1f))
        Box(Modifier.widthIn(min = 112.dp), contentAlignment = Alignment.Center) { mic() }
        TabItem(Tab.DID, Ico.HISTORY, ScreenWords.WHAT_I_DID, tab, onTab, Modifier.weight(1f))
        TabItem(Tab.SETTINGS, Ico.SETTINGS, ScreenWords.SETTINGS, tab, onTab, Modifier.weight(1f))
    }
}

@Composable
private fun TabItem(me: Tab, icon: Ico, words: Words, now: Tab?, onTab: (Tab) -> Unit, modifier: Modifier) {
    val on = me == now
    val c = if (on) Ink.White else Ink.Muted
    val label = words.t()
    Column(
        modifier.heightIn(min = 72.dp).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Tab) { onTab(me) }
            .semantics { selected = on }.padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Glyph(icon, c, 26.dp)
        Spacer(Modifier.height(4.dp))
        // A tab is ~70 dp wide: past 1.15x text, "Settings" broke mid-word ("Setting / s"). The label stops
        // growing at 1.15x (the icon and the screen's own text still follow the phone's size).
        val fs = androidx.compose.ui.platform.LocalDensity.current.fontScale
        val k = if (fs > 1.15f) 1.15f / fs else 1f
        Text(label, color = c, fontSize = 14.sp * k, lineHeight = 17.sp * k, textAlign = TextAlign.Center, maxLines = 2,
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp))
    }
}
