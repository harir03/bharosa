package app.bharosa.ui2.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.graphics.Color
import app.bharosa.ui2.kit.Glyph
import app.bharosa.ui2.kit.Radius
import app.bharosa.ui2.theme.Size
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.bharosa.core.flow.Words
import app.bharosa.core.ui.ScreenWords
import app.bharosa.ui2.contracts.FeedEntry
import app.bharosa.ui2.kit.Eyebrow
import app.bharosa.ui2.kit.Hairline
import app.bharosa.ui2.kit.Ico
import app.bharosa.ui2.kit.LANGS
import app.bharosa.ui2.kit.RowCard
import app.bharosa.ui2.kit.SecondaryButton
import app.bharosa.ui2.kit.SwitchRow
import app.bharosa.ui2.kit.TopBar
import app.bharosa.ui2.kit.helper
import app.bharosa.ui2.kit.t
import app.bharosa.ui2.state.TaskGroup
import app.bharosa.ui2.state.TaskItem
import app.bharosa.ui2.state.UiActions
import app.bharosa.ui2.state.UiStore
import app.bharosa.ui2.theme.Ink
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun Page(title: String, onBack: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopBar(title, onBack)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp), content = content)
    }
}

@Composable
private fun Section(w: Words) {
    Spacer(Modifier.height(20.dp))
    Eyebrow(w.t(), modifier = Modifier.semantics { heading() })
    Spacer(Modifier.height(8.dp))
}

/**
 * All tasks: the no-voice way in. Big buttons in three groups, the chosen
 * language large and English under it (Recipes.labels and the checks).
 */
@Composable
fun TasksTab(s: UiStore, a: UiActions) = Page(ScreenWords.ALL_TASKS.t()) {
    for ((group, title) in listOf(TaskGroup.FIX to ScreenWords.FIX_MY_PHONE, TaskGroup.EVERYDAY to ScreenWords.EVERYDAY, TaskGroup.CHECK to ScreenWords.CHECK_MY_SCREEN)) {
        val items = s.tasks.filter { it.group == group }
        if (items.isEmpty()) continue
        Section(title)
        for (t in items) TaskButton(t) { a.task(t.key) }
    }
}

@Composable
private fun TaskButton(t: TaskItem, onClick: () -> Unit) {
    val icon = when (t.group) { TaskGroup.FIX -> Ico.PHONE; TaskGroup.EVERYDAY -> Ico.LIST; TaskGroup.CHECK -> if (t.key == "AI_CHECK") Ico.IMAGE else Ico.SHIELD }
    RowCard(t.label.t(), sub = t.label.helper(), lead = icon, onClick = onClick, modifier = Modifier.padding(bottom = 8.dp))
}

/** What I did: newest first, with Undo on the last change and Open where there is a page to go back to. */
@Composable
fun DidTab(s: UiStore, a: UiActions) = Page(ScreenWords.WHAT_I_DID.t()) {
    Spacer(Modifier.height(8.dp))
    if (s.feed.isEmpty()) {
        // Empty: a quiet card that says what will appear here, and the way to start.
        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth().clip(Radius).border(1.dp, Ink.Line, Radius).padding(20.dp).semantics(mergeDescendants = true) {}) {
            Glyph(Ico.HISTORY, Ink.Muted, 28.dp)
            Spacer(Modifier.height(12.dp))
            Text(ScreenWords.NOTHING_YET.t(), style = MaterialTheme.typography.bodyLarge, color = Ink.Text)
            Spacer(Modifier.height(6.dp))
            Text(ScreenWords.PRESS_MIC.t(), style = MaterialTheme.typography.bodyMedium, color = Ink.Muted)
        }
    }
    val clock = SimpleDateFormat("d MMM, HH:mm", Locale.US)
    for (e in s.feed) FeedRow(e, clock.format(Date(e.atMillis)), a)
}

@Composable
private fun FeedRow(e: FeedEntry, time: String, a: UiActions) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        // Title, time, result and what was heard read as one item; Undo and Open stay their own buttons.
        Column(Modifier.semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(e.title.t(), style = MaterialTheme.typography.titleMedium, color = Ink.Text, modifier = Modifier.weight(1f))
            Eyebrow(time)
        }
        Text(e.status.t(), style = MaterialTheme.typography.bodyMedium, color = if (e.changed) Ink.Green else Ink.Muted)
        e.heard?.let { Text("\u201C$it\u201D", style = MaterialTheme.typography.bodyMedium, color = Ink.Muted) }
        }
        if (e.canUndo || e.canOpen) {
            Spacer(Modifier.height(8.dp))
            Row {
                if (e.canUndo) SecondaryButton(ScreenWords.UNDO.t(), onClick = { a.feedUndo(e.id) }, icon = Ico.UNDO, modifier = Modifier.weight(1f))
                if (e.canUndo && e.canOpen) Spacer(Modifier.width(10.dp))
                if (e.canOpen) SecondaryButton(ScreenWords.OPEN.t(), onClick = { a.feedOpen(e.id) }, icon = Ico.OPEN, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(10.dp))
        Hairline()
    }
}

/** Settings: language, cloud AI, the Gemma model, voice, reading aloud, trusted people, ways to open, setup again, details. */
@Composable
fun SettingsTab(s: UiStore, a: UiActions, openTrusted: () -> Unit) = Page(ScreenWords.SETTINGS.t()) {
    Section(ScreenWords.LANGUAGE)
    Row {
        LANGS.forEachIndexed { i, (tag, label) ->
            if (i > 0) Spacer(Modifier.width(8.dp))
            LangButton(label, tag == s.lang, Modifier.weight(1f)) { a.chooseLang(tag) }
        }
    }
    Section(Words("AI", "AI", "AI"))
    SwitchRow(ScreenWords.CLOUD_AI.t(), s.settings.cloud, { a.setCloud(it) }, sub = ScreenWords.CLOUD_AI_WHY.t(), lead = Ico.CLOUD)
    Spacer(Modifier.height(8.dp))
    RowCard(ScreenWords.GEMMA_MODEL.t(), sub = s.settings.modelLine.takeIf { it.isNotBlank() }, lead = Ico.CHIP, trail = null)
    Spacer(Modifier.height(8.dp))
    SecondaryButton(ScreenWords.GET_MODEL.t(), onClick = { a.getModel() }, icon = Ico.DOWNLOAD)
    Spacer(Modifier.height(8.dp))
    SecondaryButton(ScreenWords.PICK_FILE.t(), onClick = { a.pickModel() }, icon = Ico.OPEN)
    Spacer(Modifier.height(12.dp))
    Hairline()
    Spacer(Modifier.height(8.dp))
    // The voice Bharosa speaks in and its speed (the setup's voice step, on its own page).
    RowCard(app.bharosa.core.voice.VoiceWords.VOICE.t(), sub = voiceSummary(s), lead = Ico.SPEAKER, onClick = { a.openVoice() }, modifier = Modifier.padding(bottom = 8.dp))
    SwitchRow(ScreenWords.READ_ALOUD.t(), s.settings.readAloud, { a.setReadAloud(it) }, lead = Ico.SPEAKER)
    RowCard(ScreenWords.TRUSTED_PEOPLE.t(), sub = s.trusted.joinToString(", ") { it.name }.takeIf { it.isNotBlank() }, lead = Ico.PEOPLE, onClick = openTrusted, modifier = Modifier.padding(vertical = 8.dp))
    var ways by rememberSaveable { mutableStateOf(false) }
    RowCard(ScreenWords.WAYS_TO_OPEN.t(), lead = Ico.MIC, trail = if (ways) Ico.UP else Ico.DOWN, onClick = { ways = !ways },
        modifier = Modifier.semantics { if (ways) collapse { ways = false; true } else expand { ways = true; true } })
    if (ways) Column(Modifier.padding(start = 12.dp, top = 8.dp)) {
        RowCard(ScreenWords.WAY_SIDE_KEY.t(), onClick = { a.openAssistantSettings() }, trail = Ico.OPEN, modifier = Modifier.padding(bottom = 8.dp))
        RowCard(ScreenWords.WAY_TILE.t(), onClick = { a.openTileHelp() }, trail = Ico.OPEN, modifier = Modifier.padding(bottom = 8.dp))
        RowCard(ScreenWords.WAY_WIDGET.t(), onClick = { a.pinWidget() }, trail = Ico.OPEN, modifier = Modifier.padding(bottom = 8.dp))
        RowCard(ScreenWords.WAY_BUBBLE.t(), onClick = { a.openBubbleSettings() }, trail = Ico.OPEN)
    }
    RowCard(ScreenWords.PERMISSIONS.t(), lead = Ico.SETTINGS, onClick = { a.rerunSetup() }, modifier = Modifier.padding(vertical = 8.dp))
    SwitchRow(ScreenWords.SHOW_DETAILS.t(), s.settings.showDetails, { a.setShowDetails(it) }, lead = Ico.LIST)
}

/** One of three language choices: white when chosen. */
@Composable
fun LangButton(label: String, chosen: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    // Chosen: a white outline and a tick, so the screen's one white button stays its main action.
    OutlinedButton(
        onClick = onClick, shape = Radius,
        modifier = modifier.fillMaxWidth().heightIn(min = Size.Target).semantics { selected = chosen },
        border = BorderStroke(if (chosen) 2.dp else 1.dp, if (chosen) Ink.White else Ink.Edge),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = if (chosen) Ink.Raised2 else Color.Transparent, contentColor = Ink.Text),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
    ) {
        if (chosen) { Glyph(Ico.CHECK, Ink.White, 20.dp); Spacer(Modifier.width(8.dp)) }
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (chosen) Ink.White else Ink.Text, maxLines = 1)
    }
}
