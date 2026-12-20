package app.bharosa.ui2.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.bharosa.core.flow.Words
import app.bharosa.core.ui.HomeStatus
import app.bharosa.core.ui.Phase
import app.bharosa.core.ui.ScreenWords
import app.bharosa.core.ui.Tone
import app.bharosa.ui2.kit.Eyebrow
import app.bharosa.ui2.kit.Glyph
import app.bharosa.ui2.kit.Ico
import app.bharosa.ui2.kit.LanguageChip
import app.bharosa.ui2.kit.Radius
import app.bharosa.ui2.kit.RowCard
import app.bharosa.ui2.kit.SecondaryButton
import app.bharosa.ui2.kit.StatusChip
import app.bharosa.ui2.kit.ToneButton
import app.bharosa.ui2.kit.TopBar
import app.bharosa.ui2.kit.Waveform
import app.bharosa.ui2.kit.helper
import app.bharosa.ui2.kit.t
import app.bharosa.ui2.state.AskCard
import app.bharosa.ui2.state.DoneCard
import app.bharosa.ui2.state.UiActions
import app.bharosa.ui2.state.UiStore
import app.bharosa.ui2.theme.Ink

/** The home tab: what shows depends on where the request is (idle, listening, asking, done). */
@Composable
fun HomeTab(s: UiStore, a: UiActions) {
    Column(Modifier.fillMaxSize()) {
        TopBar("Bharosa") { StatusChip(HomeStatus.chip(s.phase, s.cloud, s.lang)) }
        val ask = s.ask
        val done = s.done
        when {
            s.phase == Phase.ASKING && ask != null -> AskBody(ask, a)
            s.phase == Phase.DONE && done != null -> DoneBody(done, s.settings.showDetails, a)
            s.phase == Phase.LISTENING || s.phase == Phase.THINKING || s.phase == Phase.WORKING -> ListeningBody(s)
            else -> IdleBody(s, a)
        }
    }
}

/** Under the content on Home, just above the bar: "Tap to speak" and the language beside the mic. */
@Composable
fun MicCaption(s: UiStore, a: UiActions) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        val listening = s.phase == Phase.LISTENING
        // While Bharosa talks or reads, the mic stops it first: say so, in white so it is seen.
        val line = when { listening -> ScreenWords.TAP_TO_STOP; s.speaking -> ScreenWords.TAP_TO_INTERRUPT; else -> ScreenWords.TAP_TO_SPEAK }
        Text(line.t(), style = MaterialTheme.typography.bodyMedium, color = if (s.speaking && !listening) Ink.Text else Ink.Muted,
            modifier = Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(8.dp))
        LanguageChip(s.lang) { a.chooseLang(it) }
    }
}

@Composable
private fun Body(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp), content = content)
}

@Composable
private fun IdleBody(s: UiStore, a: UiActions) = Body {
    Spacer(Modifier.height(12.dp))
    Eyebrow(ScreenWords.GREETING.t() + (s.name?.let { ", $it" } ?: ""))
    Spacer(Modifier.height(8.dp))
    Text(ScreenWords.WHATS_WRONG.t(), style = MaterialTheme.typography.displaySmall, color = Ink.Text, modifier = Modifier.semantics { heading() })
    ScreenWords.WHATS_WRONG.helper()?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Ink.Muted) }
    Spacer(Modifier.height(10.dp))
    Text(ScreenWords.PRESS_MIC.t(), style = MaterialTheme.typography.bodyLarge, color = Ink.Muted)
    s.hint?.let { Spacer(Modifier.height(12.dp)); HintBox(it) }
    if (s.caption.isNotBlank() && s.hint == null) {
        Spacer(Modifier.height(12.dp))
        SaidLine(s.caption, s.speaking)
    }
    Spacer(Modifier.height(24.dp))
    Eyebrow(ScreenWords.OFTEN_ASKED.t())
    Spacer(Modifier.height(8.dp))
    Often(ScreenWords.OFTEN_CALLS, ScreenWords.FIX_MY_PHONE) { a.task("CALLS_SILENT") }
    Often(ScreenWords.OFTEN_SCAM, ScreenWords.CHECK_MY_SCREEN) { a.task("SCAM_CHECK") }
    Often(ScreenWords.OFTEN_AI, ScreenWords.CHECK_MY_SCREEN) { a.task("AI_CHECK") }
}

/**
 * The line Bharosa said last. While it is being said (or read aloud), a speaker
 * and "Bharosa is speaking" sit over it, so it is clear the mic will stop it.
 */
@Composable
private fun SaidLine(text: String, speaking: Boolean) {
    Column(
        Modifier.fillMaxWidth().clip(Radius).background(Ink.Raised.copy(alpha = 0.92f)).border(1.dp, if (speaking) Ink.Edge else Ink.Line, Radius).padding(14.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        if (speaking) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Glyph(Ico.SPEAKER, Ink.Text, 20.dp)
                Spacer(Modifier.width(8.dp))
                Eyebrow(ScreenWords.SPEAKING.t(), color = Ink.Text)
            }
            Spacer(Modifier.height(6.dp))
        }
        Text(text, style = MaterialTheme.typography.titleMedium, color = Ink.Text)
    }
}

@Composable
private fun Often(title: Words, group: Words, onClick: () -> Unit) {
    RowCard(title.t(), sub = group.t(), onClick = onClick, modifier = Modifier.padding(bottom = 8.dp))
}

/** Why voice isn't working (no recognizer, no language pack, no voice): amber, read aloud too. */
@Composable
fun HintBox(text: String) {
    Text(
        text, style = MaterialTheme.typography.bodyLarge, color = Ink.Amber,
        modifier = Modifier.fillMaxWidth().clip(Radius).background(Ink.Amber.copy(alpha = 0.07f)).border(1.dp, Ink.Amber.copy(alpha = 0.45f), Radius)
            .padding(14.dp).semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun ListeningBody(s: UiStore) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(24.dp))
        if (s.live.isNotBlank() || s.phase == Phase.LISTENING) {
            Eyebrow(ScreenWords.YOU_SAID.t())
            Spacer(Modifier.height(10.dp))
        }
        if (s.live.isNotBlank()) {
            Text(s.live, style = MaterialTheme.typography.displaySmall, color = Ink.Text, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        } else if (s.phase == Phase.LISTENING) {
            Text(ScreenWords.LISTENING.t(), style = MaterialTheme.typography.displaySmall, color = Ink.Muted)
        }
        s.liveEnglish?.takeIf { !s.lang.startsWith("en") }?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = Ink.Muted) }
        if (s.caption.isNotBlank() && s.phase != Phase.LISTENING) {
            Spacer(Modifier.height(28.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (s.speaking) { Glyph(Ico.SPEAKER, Ink.Text, 20.dp); Spacer(Modifier.width(8.dp)) }
                Eyebrow(if (s.speaking) ScreenWords.SPEAKING.t() else "Bharosa", color = if (s.speaking) Ink.Text else Ink.Muted)
            }
            Spacer(Modifier.height(8.dp))
            Text(s.caption, style = MaterialTheme.typography.titleLarge, color = Ink.Text, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        Spacer(Modifier.weight(1f))
        if (s.phase == Phase.LISTENING) Box(Modifier.fillMaxWidth().padding(bottom = 12.dp), contentAlignment = Alignment.Center) { Waveform(s.level) }
    }
}

@Composable
private fun AskBody(ask: AskCard, a: UiActions) = Body {
    Spacer(Modifier.height(16.dp))
    Eyebrow(ScreenWords.FOUND.t())
    Spacer(Modifier.height(10.dp))
    Text(ask.cause, style = MaterialTheme.typography.headlineSmall, color = Ink.Text, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    Spacer(Modifier.height(16.dp))
    ask.willChange?.let { change ->
        Row(
            Modifier.fillMaxWidth().clip(Radius).background(Ink.Raised.copy(alpha = 0.92f)).border(1.dp, Ink.Line, Radius).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Eyebrow(ScreenWords.WILL_CHANGE.t(), modifier = Modifier.width(120.dp))
            Text(change, style = MaterialTheme.typography.titleMedium, color = Ink.Text, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
    }
    Row(verticalAlignment = Alignment.Top) {
        // Top-aligned: with big text the note wraps, and the icon stays by its first line.
        Glyph(Ico.UNDO, Ink.Muted, 20.dp, Modifier.padding(top = 3.dp))
        Spacer(Modifier.width(10.dp))
        Text((if (ask.canUndo) ScreenWords.UNDO_NOTE else ScreenWords.NO_UNDO_NOTE).t(), style = MaterialTheme.typography.bodyMedium, color = Ink.Muted)
    }
    Spacer(Modifier.height(20.dp))
    ToneButton(ScreenWords.YES_DO_IT, Tone.GOOD, Ico.CHECK, onClick = { a.yes() })
    Spacer(Modifier.height(12.dp))
    ToneButton(ScreenWords.NO_LEAVE_IT, Tone.BAD, Ico.CLOSE, onClick = { a.no() })
    Spacer(Modifier.height(12.dp))
    // "You can also say yes or no": body size, it is how most people will answer.
    Text(ScreenWords.SAY_YES.t(), style = MaterialTheme.typography.bodyLarge, color = Ink.Muted)
}

@Composable
private fun DoneBody(d: DoneCard, showDetails: Boolean, a: UiActions) = Body {
    Spacer(Modifier.height(16.dp))
    Row(verticalAlignment = Alignment.Top) {
        Glyph(if (d.ok) Ico.CIRCLE_CHECK else Ico.CLOSE, if (d.ok) Ink.Green else Ink.Muted, 32.dp, Modifier.padding(top = 2.dp))
        Spacer(Modifier.width(12.dp))
        Text(d.line, style = MaterialTheme.typography.headlineSmall, color = Ink.Text, modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
    }
    Spacer(Modifier.height(20.dp))
    if (d.canUndo) SecondaryButton(ScreenWords.UNDO.t(), onClick = { a.undo() }, icon = Ico.UNDO)
    if (d.details.isNotEmpty()) {
        Spacer(Modifier.height(16.dp))
        var open by rememberSaveable { mutableStateOf(showDetails) }
        val label = ScreenWords.DETAILS.t()
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(Radius).clickable(role = Role.Button) { open = !open }
                // TalkBack says "expanded" / "collapsed".
                .semantics { if (open) collapse { open = false; true } else expand { open = true; true } }
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = Ink.Text, modifier = Modifier.weight(1f))
            Glyph(if (open) Ico.UP else Ico.DOWN, Ink.Muted)
        }
        AnimatedVisibility(open) { Readout(d.details) }
    }
}

/** Label and value per row, mono labels, for a helper or a judge. */
@Composable
fun Readout(rows: List<app.bharosa.core.ui.TaskDetails.Row>) {
    Column(Modifier.fillMaxWidth().clip(Radius).background(Ink.Raised).border(1.dp, Ink.Line, Radius).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (r in rows) Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
            Eyebrow(r.label, modifier = Modifier.width(132.dp))
            Text(r.value, style = MaterialTheme.typography.bodyMedium, color = Ink.Text, modifier = Modifier.weight(1f))
        }
    }
}
