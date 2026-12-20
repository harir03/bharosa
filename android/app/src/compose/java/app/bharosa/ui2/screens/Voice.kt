package app.bharosa.ui2.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.bharosa.core.ui.ScreenWords
import app.bharosa.core.voice.SpeechPace
import app.bharosa.core.voice.VoiceOption
import app.bharosa.core.voice.VoiceWords
import app.bharosa.ui2.contracts.VoiceListState
import app.bharosa.ui2.kit.Eyebrow
import app.bharosa.ui2.kit.Glyph
import app.bharosa.ui2.kit.Ico
import app.bharosa.ui2.kit.PrimaryButton
import app.bharosa.ui2.kit.Radius
import app.bharosa.ui2.kit.SecondaryButton
import app.bharosa.ui2.kit.TopBar
import app.bharosa.ui2.kit.helper
import app.bharosa.ui2.kit.t
import app.bharosa.ui2.state.UiActions
import app.bharosa.ui2.state.UiStore
import app.bharosa.ui2.theme.Ink

/**
 * "Choose your voice" (setup step 2, and Settings > Voice): the phone's voices
 * for the chosen language as "Voice 1, Voice 2…", each with Play and Use this
 * voice, then the speaking speed. With no voice for the language it says so and
 * offers Get voice; Bharosa then shows its words on screen.
 */
@Composable
fun ColumnScope.VoiceChoices(s: UiStore, a: UiActions) {
    // Leaving the step or the page (Next, Back, the system Back) stops a sample still playing.
    // Showing it reads the phone's voices if nothing has yet (review, 20 Dec: after the screen was made again
    // on the voice step or page, it stayed on "Looking for voices…").
    DisposableEffect(Unit) { a.enterVoice(); onDispose { a.leaveVoice() } }
    val v = s.voice
    when (v.state) {
        VoiceListState.LOADING -> Text(VoiceWords.LOADING.t(), style = MaterialTheme.typography.bodyLarge, color = Ink.Muted)
        VoiceListState.NONE_INSTALLED, VoiceListState.NO_ENGINE -> NoVoice(
            if (v.state == VoiceListState.NO_ENGINE) VoiceWords.NO_ENGINE.t() else VoiceWords.noneInstalled(s.lang).t(), v.canGetVoice, a,
        )
        VoiceListState.READY -> {
            for (o in v.options) VoiceCard(o, chosen = o.name == v.chosen, playing = o.name == v.playing, a)
            Spacer(Modifier.height(12.dp))
            Eyebrow(VoiceWords.SPEED.t(), modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            // One under another: side by side, "Normal" with its tick was cut to "Norma" (and Hindi at big text more so).
            for (p in SpeechPace.entries) {
                LangButton(p.words.t(), p == v.pace) { a.choosePace(p) }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

/** One voice: its number, a plain note, Play, and Use this voice (a tick and "Chosen" once it is the one). */
@Composable
private fun VoiceCard(o: VoiceOption, chosen: Boolean, playing: Boolean, a: UiActions) {
    // Chosen: a white edge, as the chosen language is shown.
    Column(
        Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(Radius).background(if (chosen) Ink.Raised2 else Ink.Raised.copy(alpha = 0.92f))
            .border(if (chosen) 2.dp else 1.dp, if (chosen) Ink.White else Ink.Line, Radius).padding(16.dp)
            .semantics { selected = chosen },
    ) {
        Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
            Text(o.label.t(), style = MaterialTheme.typography.titleLarge, color = Ink.Text, modifier = Modifier.weight(1f))
            if (chosen) { Glyph(Ico.CHECK, Ink.Green); Spacer(Modifier.width(6.dp)); Eyebrow(VoiceWords.CHOSEN.t(), color = Ink.Green) }
            else if (playing) Glyph(Ico.SPEAKER, Ink.Muted)
        }
        o.note?.let { Text(it.t(), style = MaterialTheme.typography.bodyMedium, color = Ink.Muted) }
        Spacer(Modifier.height(10.dp))
        // One height for both: "Use this voice" takes two lines and Play stood shorter beside it.
        Row(Modifier.height(IntrinsicSize.Min)) {
            SecondaryButton(VoiceWords.PLAY.t(), onClick = { a.playVoice(o.name) }, modifier = Modifier.weight(1f).fillMaxHeight(), icon = Ico.SPEAKER)
            if (!chosen) {
                Spacer(Modifier.width(10.dp))
                SecondaryButton(VoiceWords.USE.t(), onClick = { a.chooseVoice(o.name) }, modifier = Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun NoVoice(line: String, canGet: Boolean, a: UiActions) {
    Column(
        Modifier.fillMaxWidth().clip(Radius).background(Ink.Amber.copy(alpha = 0.06f)).border(1.dp, Ink.Amber.copy(alpha = 0.5f), Radius).padding(16.dp),
    ) {
        Text(line, style = MaterialTheme.typography.bodyLarge, color = Ink.Text)
        if (canGet) {
            Spacer(Modifier.height(12.dp))
            SecondaryButton(VoiceWords.GET_VOICE.t(), onClick = { a.getVoice() }, icon = Ico.DOWNLOAD)
        }
    }
}

/** Settings > Voice: the same choices on their own page. */
@Composable
fun VoiceScreen(s: UiStore, a: UiActions, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopBar(VoiceWords.VOICE.t(), onBack)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(8.dp))
            Text(VoiceWords.TITLE.t(), style = MaterialTheme.typography.headlineSmall, color = Ink.Text, modifier = Modifier.semantics { heading() })
            VoiceWords.TITLE.helper()?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Ink.Muted) }
            if (s.voice.state == VoiceListState.READY) { Spacer(Modifier.height(8.dp)); Text(VoiceWords.WHY.t(), style = MaterialTheme.typography.bodyLarge, color = Ink.Muted) }
            Spacer(Modifier.height(16.dp))
            VoiceChoices(s, a)
            Spacer(Modifier.height(20.dp))
        }
        Column(Modifier.fillMaxWidth().padding(20.dp)) { PrimaryButton(ScreenWords.DONE_LABEL.t(), onClick = onBack) }
    }
}

/** The Settings row's line: the chosen voice ("Voice 2") or the phone's usual one, and the speed. */
@Composable
fun voiceSummary(s: UiStore): String {
    val v = s.voice
    val name = v.options.firstOrNull { it.name == v.chosen && it.name.isNotEmpty() }?.label?.t()
        ?: if (v.chosen.isNullOrEmpty()) VoiceWords.USUAL.t() else null
    return listOfNotNull(name, v.pace.words.t()).joinToString(" · ")
}
