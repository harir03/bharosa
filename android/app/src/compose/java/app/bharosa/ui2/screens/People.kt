package app.bharosa.ui2.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.bharosa.core.flow.Words
import app.bharosa.core.ui.ScreenWords
import app.bharosa.core.ui.TrustedAsk
import app.bharosa.ui2.contracts.Channel
import app.bharosa.ui2.contracts.TrustedPerson
import app.bharosa.ui2.kit.Avatar
import app.bharosa.ui2.kit.CapsText
import app.bharosa.ui2.kit.Eyebrow
import app.bharosa.ui2.kit.Hairline
import app.bharosa.ui2.kit.PlusBox
import app.bharosa.ui2.kit.Ruler
import app.bharosa.ui2.theme.Size
import app.bharosa.ui2.theme.paper
import androidx.compose.ui.draw.drawBehind
import app.bharosa.ui2.kit.Glyph
import app.bharosa.ui2.kit.Ico
import app.bharosa.ui2.kit.IconAction
import app.bharosa.ui2.kit.PrimaryButton
import app.bharosa.ui2.kit.Quote
import app.bharosa.ui2.kit.Radius
import app.bharosa.ui2.kit.SecondaryButton
import app.bharosa.ui2.kit.Tag
import app.bharosa.ui2.kit.TopBar
import app.bharosa.ui2.kit.VerdictBox
import app.bharosa.ui2.kit.t
import app.bharosa.ui2.state.ResultCard
import app.bharosa.ui2.state.UiActions
import app.bharosa.ui2.state.UiStore
import app.bharosa.ui2.theme.Ink

private fun Channel.label() = when (this) { Channel.WHATSAPP -> "WhatsApp"; Channel.SMS -> "SMS" }

/** Trusted people as its own screen (from Settings). */
@Composable
fun TrustedScreen(s: UiStore, a: UiActions, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopBar(ScreenWords.TRUSTED_PEOPLE.t(), onBack = onBack)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Size.Pad).padding(bottom = 20.dp)) { TrustedList(s, a) }
    }
}

/** The list, Add from contacts and a preview of what they get; also the setup step. */
@Composable
fun TrustedList(s: UiStore, a: UiActions) {
    Spacer(Modifier.height(16.dp))
    Text(ScreenWords.TRUSTED_WHY.t(), style = MaterialTheme.typography.bodyLarge, color = Ink.Muted)
    Spacer(Modifier.height(16.dp))
    if (s.trusted.isEmpty()) {
        // Empty: say who to add, so the screen is not a lone button.
        PlusBox(Modifier.padding(bottom = 16.dp).semantics(mergeDescendants = true) {}) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Glyph(Ico.PEOPLE, Ink.Muted, 28.dp)
                Spacer(Modifier.width(14.dp))
                Text(ScreenWords.NO_TRUSTED_YET.t(), style = MaterialTheme.typography.bodyLarge, color = Ink.Text, modifier = Modifier.weight(1f))
            }
        }
    } else Hairline()
    s.trusted.forEachIndexed { i, p -> PersonRow(p, first = i == 0, last = i == s.trusted.lastIndex, a) }
    Spacer(Modifier.height(16.dp))
    SecondaryButton(ScreenWords.ADD_FROM_CONTACTS.t(), onClick = { a.addTrusted() }, icon = Ico.ADD_PERSON)
    Spacer(Modifier.height(26.dp))
    Eyebrow(ScreenWords.THEY_WILL_GET.t())
    Spacer(Modifier.height(8.dp))
    Quote(TrustedAsk.message(TrustedAsk.About.SCAM, s.lang))
}

@Composable
private fun PersonRow(p: TrustedPerson, first: Boolean, last: Boolean, a: UiActions) {
    // A ruled row: the person, then their buttons on the right under them.
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp).padding(top = 12.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(p.name)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                Text(p.name, style = MaterialTheme.typography.titleMedium, color = Ink.Text)
                Text(listOfNotNull(p.relation, p.channel.label()).joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = Ink.Muted)
            }
            if (first) Tag(ScreenWords.FIRST.t())
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (!first) IconAction(Ico.ARROW_UP, "${ScreenWords.MOVE_UP.t()}: ${p.name}", { a.moveTrusted(p.id, true) })
            if (!last) IconAction(Ico.ARROW_DOWN, "${ScreenWords.MOVE_DOWN.t()}: ${p.name}", { a.moveTrusted(p.id, false) })
            IconAction(Ico.REMOVE, "${ScreenWords.REMOVE.t()}: ${p.name}", { a.removeTrusted(p.id) }, tint = Ink.Red)
        }
    }
    Hairline()
}

/**
 * The result of a scam check or AI-or-not, as a sheet over the screen: what
 * was checked (the quoted message or the photo), the verdict, the reasons, and
 * one white button to ask the first trusted person. Never says "safe".
 */
@Composable
fun ResultSheet(s: UiStore, r: ResultCard, a: UiActions) {
    val scam = r.about == TrustedAsk.About.SCAM
    val rec = r.recording
    val title = when {
        rec == app.bharosa.core.check.MediaKind.VIDEO -> app.bharosa.core.check.RecordingCheck.TITLE_VIDEO
        rec != null -> app.bharosa.core.check.RecordingCheck.TITLE
        scam -> ScreenWords.SCAM_CHECK
        else -> ScreenWords.PHOTO_CHECK
    }.t()
    // The dimmed screen behind takes the taps (they went through to Home before), and closes nothing by accident.
    Box(Modifier.fillMaxSize().background(Ink.Text.copy(alpha = 0.45f)).pointerInput(Unit) { detectTapGestures { } }, contentAlignment = Alignment.BottomCenter) {
        // A sheet of the same paper, square, with an ink edge on top, the header and its ruler.
        Column(
            Modifier.fillMaxWidth().heightIn(max = 760.dp).semantics { paneTitle = title }.paper()
                .drawBehind { drawLine(Ink.Edge, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, 0f), 1.5.dp.toPx()) }
                .verticalScroll(rememberScrollState()).padding(bottom = 20.dp),
        ) {
            Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.width(40.dp).height(4.dp).background(Ink.Line2))
            }
            Column(Modifier.padding(horizontal = Size.Rail)) {
                Row(Modifier.heightIn(min = 56.dp).padding(start = 12.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    app.bharosa.ui2.kit.Mark()
                    Spacer(Modifier.width(10.dp))
                    CapsText(title, style = MaterialTheme.typography.titleLarge, color = Ink.Text, modifier = Modifier.weight(1f).semantics { heading() })
                    Tag(if (r.fromScreen) "FROM SCREEN" else "SHARED")
                }
                Ruler()
            }
            Column(Modifier.padding(horizontal = Size.Pad)) {
            Spacer(Modifier.height(16.dp))
            if (rec != null) {
                // A recording can't be shown here: a plain block says what it is (20 Dec).
                PlusBox(Modifier.semantics(mergeDescendants = true) {}) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Glyph(if (rec == app.bharosa.core.check.MediaKind.VIDEO) Ico.IMAGE else Ico.MIC, Ink.Text, 28.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(title, style = MaterialTheme.typography.titleMedium, color = Ink.Text)
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
            if (r.quoted != null) {
                Eyebrow((if (rec != null) app.bharosa.core.check.RecordingCheck.CAPTION_HEAD else ScreenWords.MESSAGE_ON_SCREEN).t(), num = 1)
                Spacer(Modifier.height(8.dp))
                Quote(r.quoted.take(400))
                Spacer(Modifier.height(14.dp))
            }
            if (!scam && rec == null) {
                val photo = r.photo
                val photoLabel = ScreenWords.PHOTO_CHECK.t()
                val m = Modifier.fillMaxWidth().height(220.dp).border(1.dp, Ink.Edge)
                if (photo != null) Image(photo, contentDescription = photoLabel, contentScale = ContentScale.Crop, modifier = m)
                else Box(m.background(Brush.linearGradient(listOf(Color(0xFFD9A46B), Color(0xFF7A5C8E), Color(0xFF2F4A6E)))).semantics { contentDescription = photoLabel })
                Spacer(Modifier.height(14.dp))
            }
            // The verdict is read out as the sheet opens.
            VerdictBox(r.verdict, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            Spacer(Modifier.height(12.dp))
            Text((if (scam) ScreenWords.NOT_SURE_ASK else ScreenWords.NOT_SURE_ONLY).t(), style = MaterialTheme.typography.bodyLarge, color = Ink.Muted)
            Spacer(Modifier.height(16.dp))
            val first = s.trusted.firstOrNull()
            if (first != null) {
                PrimaryButton(TrustedAsk.buttonLabel(first.name, first.relation, s.lang), onClick = { a.askTrusted(first.id) }, icon = Ico.MESSAGE)
                Spacer(Modifier.height(10.dp))
                SecondaryButton(ScreenWords.ASK_SOMEONE_ELSE.t(), onClick = { a.askSomeoneElse() })
            } else {
                PrimaryButton(ScreenWords.ASK_SOMEONE.t(), onClick = { a.askSomeoneElse() }, icon = Ico.MESSAGE)
            }
            Spacer(Modifier.height(10.dp))
            SecondaryButton(ScreenWords.READ_TO_ME.t(), onClick = { a.readResult() }, icon = Ico.SPEAKER)
            Spacer(Modifier.height(10.dp))
            SecondaryButton(ScreenWords.CLOSE.t(), onClick = { a.closeResult() }, color = Ink.Muted, arrow = false)
            Spacer(Modifier.height(10.dp))
            Text(ScreenWords.SEND_NOTE.t(), style = MaterialTheme.typography.bodyMedium, color = Ink.Muted)
            }
        }
    }
}
