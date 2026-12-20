package app.bharosa.ui2.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.bharosa.core.ui.ScreenWords
import app.bharosa.ui2.contracts.DownloadItem
import app.bharosa.ui2.contracts.DownloadState
import app.bharosa.ui2.contracts.GuideCard
import app.bharosa.ui2.contracts.PermissionItem
import app.bharosa.ui2.contracts.SetupStep
import app.bharosa.ui2.kit.Eyebrow
import app.bharosa.ui2.kit.Glyph
import app.bharosa.ui2.kit.Ico
import app.bharosa.ui2.kit.LANGS
import app.bharosa.ui2.kit.PrimaryButton
import app.bharosa.ui2.kit.ProgressLine
import app.bharosa.ui2.kit.Radius
import app.bharosa.ui2.kit.SecondaryButton
import app.bharosa.ui2.kit.Tag
import app.bharosa.ui2.kit.TopBar
import app.bharosa.ui2.kit.helper
import app.bharosa.ui2.kit.t
import app.bharosa.ui2.state.UiActions
import app.bharosa.ui2.state.UiStore
import app.bharosa.ui2.theme.Ink

private val ORDER = SetupStep.entries

/**
 * Guided setup: language, then the permissions (each opens its page with the
 * pointer), then the downloads checklist, then trusted people, then done.
 * Every step can be gone back to; optional permissions can be skipped.
 */
@Composable
fun SetupScreen(s: UiStore, a: UiActions) {
    val step = s.setupStep
    val n = step.ordinal + 1
    Column(Modifier.fillMaxSize()) {
        TopBar(ScreenWords.SETUP.t(), onBack = if (step != SetupStep.LANGUAGE) ({ a.setupGo(ORDER[step.ordinal - 1]) }) else null) {
            Tag(ScreenWords.STEP_OF.get("en-IN").format(n, ORDER.size))
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            when (step) {
                SetupStep.LANGUAGE -> LanguageStep(s, a)
                SetupStep.PERMISSIONS -> PermissionsStep(s, a)
                SetupStep.DOWNLOADS -> DownloadsStep(s, a)
                SetupStep.TRUSTED -> TrustedList(s, a)
                SetupStep.DONE -> DoneStep()
            }
        }
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val next = ORDER.getOrNull(step.ordinal + 1)
            when {
                step == SetupStep.DONE -> PrimaryButton(ScreenWords.START.t(), onClick = { a.finishSetup() })
                step == SetupStep.DOWNLOADS && !s.downloadsStarted -> {
                    // "Download everything": each item by the phone's own service, the voices one page at a time.
                    PrimaryButton((s.guide?.primary ?: ScreenWords.DOWNLOAD).t(), onClick = { a.startDownload("") }, icon = Ico.DOWNLOAD)
                    SecondaryButton(ScreenWords.SKIP.t(), onClick = { a.setupGo(next!!) })
                }
                step == SetupStep.DOWNLOADS -> {
                    val ready = s.downloads.none { it.state == DownloadState.RUNNING || it.state == DownloadState.WAITING }
                    PrimaryButton((if (ready) ScreenWords.NEXT else ScreenWords.CONTINUE_WHEN_DONE).t(), onClick = { a.setupGo(next!!) }, enabled = ready)
                    if (!ready) SecondaryButton(ScreenWords.SKIP.t(), onClick = { a.setupGo(next!!) })
                }
                step == SetupStep.PERMISSIONS -> {
                    val needed = s.permissions.filter { !it.optional }.all { it.granted }
                    val guiding = s.guide?.let { g -> s.permissions.any { it.key == g.key } } == true
                    // While the guide shows a step, its button is the screen's one white button.
                    if (guiding) SecondaryButton((if (needed) ScreenWords.NEXT else ScreenWords.SKIP).t(), onClick = { a.setupGo(next!!) })
                    else {
                        PrimaryButton(ScreenWords.NEXT.t(), onClick = { a.setupGo(next!!) }, enabled = needed)
                        if (!needed) SecondaryButton(ScreenWords.SKIP.t(), onClick = { a.setupGo(next!!) })
                    }
                }
                next != null -> PrimaryButton(ScreenWords.NEXT.t(), onClick = { a.setupGo(next) })
            }
        }
    }
}

@Composable
private fun Heading(title: String, sub: String?, why: String) {
    Spacer(Modifier.height(16.dp))
    Text(title, style = MaterialTheme.typography.displaySmall, color = Ink.Text, modifier = Modifier.semantics { heading() })
    sub?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Ink.Muted) }
    Spacer(Modifier.height(8.dp))
    Text(why, style = MaterialTheme.typography.bodyLarge, color = Ink.Muted)
    Spacer(Modifier.height(20.dp))
}

@Composable
private fun ColumnScope.LanguageStep(s: UiStore, a: UiActions) {
    Heading(ScreenWords.CHOOSE_LANGUAGE.t(), ScreenWords.CHOOSE_LANGUAGE.helper(), "")
    for ((tag, label) in LANGS) {
        LangButton(label, tag == s.lang, Modifier.fillMaxWidth()) { a.chooseLang(tag) }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun PermissionsStep(s: UiStore, a: UiActions) {
    Heading(ScreenWords.ALLOW_TITLE.t(), ScreenWords.ALLOW_TITLE.helper(), ScreenWords.ALLOW_WHY.t())
    s.guide?.takeIf { g -> s.permissions.any { it.key == g.key } }?.let { GuidePanel(it, a) }
    for (p in s.permissions) PermissionRow(p) { a.guide(p.key) }
}

/**
 * The permission the guide is on now: what it is, the line Bharosa said (the
 * picture guide for accessibility), its one big button, Again and Skip. Once
 * Android reports it on, the guide moves to the next by itself.
 */
@Composable
private fun GuidePanel(g: GuideCard, a: UiActions) {
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp).clip(Radius).background(Ink.Raised2).border(2.dp, Ink.Line2, Radius).padding(16.dp)) {
        Text(g.title.t(), style = MaterialTheme.typography.titleLarge, color = Ink.Text, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(6.dp))
        Text(g.caption.t(), style = MaterialTheme.typography.bodyLarge, color = Ink.Text)
        g.picture.forEachIndexed { i, line ->
            Spacer(Modifier.height(6.dp))
            Text("${i + 1}. ${line.t()}", style = MaterialTheme.typography.bodyMedium, color = Ink.Muted)
        }
        Spacer(Modifier.height(12.dp))
        g.primary?.let { PrimaryButton(it.t(), onClick = { a.guidePrimary() }, icon = Ico.RIGHT) }
        if (g.again || g.skip) {
            Spacer(Modifier.height(8.dp))
            Row {
                if (g.again) SecondaryButton(ScreenWords.AGAIN.t(), onClick = { a.guideAgain() }, modifier = Modifier.weight(1f))
                if (g.again && g.skip) Spacer(Modifier.width(10.dp))
                if (g.skip) SecondaryButton(ScreenWords.SKIP.t(), onClick = { a.guideSkip() }, modifier = Modifier.weight(1f), color = Ink.Muted)
            }
        }
    }
}

@Composable
private fun PermissionRow(p: PermissionItem, onShow: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(Radius).background(Ink.Raised.copy(alpha = 0.92f)).border(1.dp, Ink.Line, Radius).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.title.t(), style = MaterialTheme.typography.titleMedium, color = Ink.Text, modifier = Modifier.weight(1f))
            if (p.granted) { Glyph(Ico.CHECK, Ink.Green); Spacer(Modifier.width(6.dp)); Eyebrow(ScreenWords.ALLOWED.t(), color = Ink.Green) }
            else if (p.optional) Eyebrow(ScreenWords.OPTIONAL.t())
        }
        Text(p.why.t(), style = MaterialTheme.typography.bodyMedium, color = Ink.Muted)
        if (!p.granted) { Spacer(Modifier.height(10.dp)); SecondaryButton(ScreenWords.SHOW_ME.t(), onClick = onShow, icon = Ico.RIGHT) }
    }
}

@Composable
private fun DownloadsStep(s: UiStore, a: UiActions) {
    Heading(ScreenWords.DOWNLOADS_TITLE.t(), ScreenWords.DOWNLOADS_TITLE.helper(), ScreenWords.DOWNLOADS_WHY.t())
    for (d in s.downloads) DownloadRow(d) { a.startDownload(d.key) }
}

@Composable
fun DownloadRow(d: DownloadItem, onStart: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(Radius).background(Ink.Raised.copy(alpha = 0.92f)).border(1.dp, Ink.Line, Radius).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(d.title.t(), style = MaterialTheme.typography.titleMedium, color = Ink.Text, modifier = Modifier.weight(1f))
            val (label, c) = when (d.state) {
                DownloadState.DONE -> (d.detail ?: ScreenWords.DONE_LABEL.t()) to Ink.Green
                DownloadState.RUNNING -> (d.detail ?: d.progress?.let { "${(it * 100).toInt()}%" } ?: "…") to Ink.Muted
                DownloadState.FAILED -> (d.detail ?: "!") to Ink.Red
                DownloadState.WAITING, DownloadState.NOT_ON_PHONE -> (d.detail ?: "") to Ink.Muted
            }
            Eyebrow(label, color = c)
        }
        d.note?.let { Text(it.t(), style = MaterialTheme.typography.bodyMedium, color = if (d.state == DownloadState.FAILED) Ink.Red else Ink.Muted) }
        when (d.state) {
            DownloadState.RUNNING -> { Spacer(Modifier.height(10.dp)); ProgressLine(d.progress ?: 0.05f) }
            DownloadState.DONE -> { Spacer(Modifier.height(10.dp)); ProgressLine(1f) }
            DownloadState.WAITING, DownloadState.FAILED -> { Spacer(Modifier.height(10.dp)); SecondaryButton(ScreenWords.DOWNLOAD.t(), onClick = onStart, icon = Ico.DOWNLOAD) }
            DownloadState.NOT_ON_PHONE -> {}
        }
    }
}

@Composable
private fun DoneStep() {
    Heading(ScreenWords.READY_TITLE.t(), ScreenWords.READY_TITLE.helper(), ScreenWords.READY_WHY.t())
}
