package app.bharosa.ui2

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.bharosa.core.ui.Phase
import app.bharosa.ui2.kit.BottomBar
import app.bharosa.ui2.kit.LocalLang
import app.bharosa.ui2.kit.MicButton
import app.bharosa.ui2.kit.Tab
import app.bharosa.ui2.screens.MicCaption
import app.bharosa.ui2.screens.ResultSheet
import app.bharosa.ui2.state.UiActions
import app.bharosa.ui2.state.UiStore
import app.bharosa.ui2.theme.paper

/**
 * Every screen sits in this frame: the dotted paper with its two side rules, the screen itself, and
 * (outside setup) the bottom bar with the mic in its middle. On Home the line
 * "Tap to speak" and the language sit just above the bar, beside the mic.
 * A scam-check or AI-or-not result opens as a sheet over whatever is showing.
 */
@Composable
fun Frame(s: UiStore, a: UiActions, tab: Tab?, onTab: (Tab) -> Unit, showBar: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLang provides s.lang) {
        Box(Modifier.fillMaxSize().paper()) {
            // While a result sheet is up, TalkBack reads only the sheet (the screen behind is dimmed and can't be pressed).
            val behind = if (s.result != null) Modifier.clearAndSetSemantics { } else Modifier
            Column(Modifier.fillMaxSize().safeDrawingPadding().then(behind)) {
                Box(Modifier.weight(1f).fillMaxWidth()) { content() }
                if (showBar) {
                    if (tab == Tab.HOME) MicCaption(s, a)
                    BottomBar(tab, { onTab(it) }) {
                        MicButton(listening = s.phase == Phase.LISTENING, onStart = { a.micStart() }, onFinish = { a.micFinish() },
                            onHush = { a.hush() }, onHolding = { a.holding(it) })
                    }
                }
            }
            s.result?.let { Box(Modifier.fillMaxSize().safeDrawingPadding()) { ResultSheet(s, it, a) } }
        }
    }
}
