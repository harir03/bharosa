package app.bharosa.ui2.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import app.bharosa.core.flow.Words
import app.bharosa.core.ui.Phase
import app.bharosa.core.ui.TaskDetails
import app.bharosa.core.ui.TrustedAsk
import app.bharosa.core.ui.Verdict
import app.bharosa.ui2.contracts.DownloadItem
import app.bharosa.ui2.contracts.FeedEntry
import app.bharosa.ui2.contracts.PermissionItem
import app.bharosa.ui2.contracts.SetupStep
import app.bharosa.ui2.contracts.TrustedPerson

/** "Shall I…?": what was found, what will change, and whether undo is possible. */
data class AskCard(val cause: String, val willChange: String?, val canUndo: Boolean)

/** After a request: the line Bharosa said, a tick or not, Undo, and the Details rows. */
data class DoneCard(val line: String, val ok: Boolean, val canUndo: Boolean, val details: List<TaskDetails.Row>)

enum class TaskGroup { FIX, EVERYDAY, CHECK }

/** One big button on "All tasks". [key] is a RecipeId name or a check ("SCAM_CHECK", "AI_CHECK", "EXPLAIN_SCREEN", "CAMERA"). */
data class TaskItem(val key: String, val label: Words, val group: TaskGroup)

data class SettingsState(
    val cloud: Boolean = false,
    /** The model screen's state line, in the elder's language. */
    val modelLine: String = "",
    val readAloud: Boolean = false,
    val showDetails: Boolean = true,
)

/** The result sheet of a scam check or an AI-or-not check. */
data class ResultCard(
    val about: TrustedAsk.About,
    val quoted: String?,
    val photo: ImageBitmap?,
    val fromScreen: Boolean,
    val verdict: Verdict,
    /** A shared recording (voice note, call recording or video); [quoted] is then the words that came with it. */
    val recording: app.bharosa.core.check.MediaKind? = null,
)

/**
 * Everything the new screens show, as Compose state. The app's session
 * (app/Session.kt) writes it; the screens only read it and call [UiActions].
 * Kept in a ViewModel on the phone, so it outlives a rotation.
 */
class UiStore {
    /** English until the session reads the saved choice (a fresh install stays English). */
    var lang by mutableStateOf("en-IN")
    var phase by mutableStateOf(Phase.IDLE)
    var cloud by mutableStateOf(false)
    /** The elder's name for the greeting, when known. */
    var name by mutableStateOf<String?>(null)
    /** What Bharosa is saying now (every spoken line is also shown). */
    var caption by mutableStateOf("")
    /** Bharosa is saying a line or reading aloud now: the mic then stops it (barge-in), and Home says so. */
    var speaking by mutableStateOf(false)
    /** Why voice can't work, when it can't. */
    var hint by mutableStateOf<String?>(null)
    /** Words heard so far, in the chosen script. */
    var live by mutableStateOf("")
    /** The English meaning, once Bharosa understood it. */
    var liveEnglish by mutableStateOf<String?>(null)
    /** Microphone level 0..1 for the waveform. */
    var level by mutableStateOf(0f)
    var ask by mutableStateOf<AskCard?>(null)
    var done by mutableStateOf<DoneCard?>(null)
    var result by mutableStateOf<ResultCard?>(null)
    var settings by mutableStateOf(SettingsState())
    var tasks by mutableStateOf<List<TaskItem>>(emptyList())
    var feed by mutableStateOf<List<FeedEntry>>(emptyList())
    var trusted by mutableStateOf<List<TrustedPerson>>(emptyList())
    var setupStep by mutableStateOf(SetupStep.LANGUAGE)
    var permissions by mutableStateOf<List<PermissionItem>>(emptyList())
    var downloads by mutableStateOf<List<DownloadItem>>(emptyList())
    /** The guided step on screen (said, captioned, with its own buttons); null when no guide runs. */
    var guide by mutableStateOf<app.bharosa.ui2.contracts.GuideCard?>(null)
    /** The voice step: the phone's voices for the language, the chosen one, the speed. */
    var voice by mutableStateOf(app.bharosa.ui2.contracts.VoiceStep())
    /** "Download everything" was pressed on the downloads step. */
    var downloadsStarted by mutableStateOf(false)
    /** The app opens on setup until it is finished once. */
    var setupDone by mutableStateOf(false)
    /** A screen the session wants shown (a route name); the navigation clears it once shown. */
    var route by mutableStateOf<String?>(null)
}

/** What the screens can ask for. The session does the work; nothing here changes the phone without a yes. */
interface UiActions {
    fun micStart() {}
    /** End listening now and keep what was heard (hold released, or a tap while listening). */
    fun micFinish() {}
    /** Barge-in: the mic was pressed while Bharosa talks or reads; stop talking first. */
    fun hush() {}
    /** The mic press now counts as a hold (true) or ended (false). */
    fun holding(on: Boolean) {}
    fun chooseLang(tag: String) {}
    fun yes() {}
    fun no() {}
    fun undo() {}
    fun closeDone() {}
    fun task(key: String) {}
    fun feedUndo(id: String) {}
    fun feedOpen(id: String) {}
    fun setCloud(on: Boolean) {}
    fun getModel() {}
    fun pickModel() {}
    fun setReadAloud(on: Boolean) {}
    fun setShowDetails(on: Boolean) {}
    fun openAssistantSettings() {}
    fun openTileHelp() {}
    fun openBubbleSettings() {}
    fun pinWidget() {}
    fun rerunSetup() {}
    fun guide(key: String) {}
    fun startDownload(key: String) {}
    /** The guided step's own buttons. */
    fun guidePrimary() {}
    fun guideAgain() {}
    fun guideSkip() {}
    fun setupGo(step: app.bharosa.ui2.contracts.SetupStep) {}
    /** The voice step: hear a voice, choose it, the speed, get a voice for the language. */
    fun playVoice(name: String?) {}
    fun chooseVoice(name: String?) {}
    fun choosePace(p: app.bharosa.core.voice.SpeechPace) {}
    fun getVoice() {}
    /** Settings > Voice: the voice step on its own page. */
    fun openVoice() {}
    /** The voice page or step was left: a sample still playing stops. */
    fun leaveVoice() {}
    /** The voice page or step is on screen (also after the screen was made again): the phone's voices are read. */
    fun enterVoice() {}
    fun finishSetup() {}
    fun addTrusted() {}
    fun moveTrusted(id: String, up: Boolean) {}
    fun removeTrusted(id: String) {}
    fun askTrusted(id: String) {}
    fun askSomeoneElse() {}
    fun readResult() {}
    fun closeResult() {}
}
