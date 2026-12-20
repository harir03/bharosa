package app.bharosa.ui2.contracts

import app.bharosa.core.flow.Words
import app.bharosa.core.ui.TrustedAsk

/*
 * What the new screens need from parts other workers build. The screens only
 * read these types; app/ holds simple adapters so the app runs today, and the
 * integrator swaps in the full versions (see each interface). Nothing here
 * touches Android, so the desktop previews (android/composecheck) use them too.
 */

/** Stop listening for changes. */
fun interface Unsubscribe { fun close() }

// ---- trusted people ---------------------------------------------------------

enum class Channel { WHATSAPP, SMS }

/**
 * One person Bharosa may ask, in ask order. [relation] is how the elder named
 * them ("son", "बेटी"), shown as typed. The number stays with the implementation;
 * the screens never show it.
 */
data class TrustedPerson(val id: String, val name: String, val relation: String?, val channel: Channel)

interface TrustedPeople {
    /** In ask order: the first is asked first. */
    fun list(): List<TrustedPerson>
    /** Opens the phone's contact picker; the new person arrives through [observe]. */
    fun addFromContacts()
    fun move(id: String, up: Boolean)
    fun remove(id: String)
    /**
     * Opens WhatsApp (with the photo, when there is one) or SMS with a message about
     * [check] ready for [person]; null [person] is "someone else" (the next one after the
     * last asked, else the contact picker). [said]: a spoken "ask my son" picks the person
     * instead. Never sends: the elder presses Send.
     */
    fun ask(check: CheckOutcome, person: TrustedPerson?, said: String?, langTag: String): AskResult
    /** "Ask my son", "beta se poocho": a sentence that asks someone on the list (or anyone) about a check. */
    fun isAsk(said: String): Boolean
    fun observe(onChange: () -> Unit): Unsubscribe
}

/** What became of an ask: [say] is shown and said; [log] goes to the step log. */
sealed interface AskResult {
    val say: String
    data class Opened(override val say: String, val log: String) : AskResult
    /** Nobody on the list fits: the contact picker opened; the person picked is asked. */
    data class PickContact(override val say: String) : AskResult
    data class Failed(override val say: String) : AskResult
}

// ---- what I did -------------------------------------------------------------

data class FeedEntry(
    val id: String,
    val atMillis: Long,
    /** In the elder's language, e.g. "Call ringing". */
    val title: Words,
    /** What was heard, as heard. */
    val heard: String?,
    /** "done", "you said no", "page open for you" in the elder's language. */
    val status: Words,
    val changed: Boolean,
    val canUndo: Boolean,
    val canOpen: Boolean,
)

interface ActivityFeed {
    /** Newest first: the last read of the log. */
    fun entries(limit: Int = 50): List<FeedEntry>
    /** Read the log again (off the main thread); [observe] hears when it is read. */
    fun refresh()
    fun undo(id: String)
    /** Opens the place the change was made (a Settings page, the alarm list). */
    fun open(id: String)
    fun observe(onChange: () -> Unit): Unsubscribe
}

// ---- guided setup -----------------------------------------------------------

/** VOICE: "Choose your voice", right after the language (Hari, 20 Dec). */
enum class SetupStep { LANGUAGE, VOICE, PERMISSIONS, DOWNLOADS, TRUSTED, DONE }

data class PermissionItem(val key: String, val title: Words, val why: Words, val granted: Boolean, val optional: Boolean)

enum class DownloadState { WAITING, RUNNING, DONE, FAILED, NOT_ON_PHONE }

/** One line of the downloads checklist: speech and voice per language, the offline AI, the cloud AI. */
data class DownloadItem(
    val key: String,
    val title: Words,
    val state: DownloadState,
    /** 0..1 while it runs, when the phone reports it. */
    val progress: Float? = null,
    /** "1.1 / 2.6 GB", "CONNECTED". */
    val detail: String? = null,
    /** A line under the title: why it failed, or why this phone can't. */
    val note: Words? = null,
)

/**
 * The guided step on screen now (core/setup/OnboardingPlan's StepView): what is
 * said and captioned, and its buttons. [key] is the permission row it is on, or
 * "DOWNLOADS" on the downloads step.
 */
data class GuideCard(
    val key: String,
    val title: Words,
    val caption: Words,
    /** The big button ("Allow", "Open the setting", "Download everything", "Next"). */
    val primary: Words?,
    val again: Boolean,
    val skip: Boolean,
    /** The spoken picture guide, one line a picture (accessibility only). */
    val picture: List<Words> = emptyList(),
)

interface OnboardingController {
    fun permissions(): List<PermissionItem>
    /** Opens the right Settings page or dialog with the guide (pointer, spoken step) for [key], then walks on to the next. */
    fun guide(key: String)
    fun downloads(langTag: String): List<DownloadItem>
    /** Starts every download (the first press) or tries a failed one again. */
    fun startDownload(key: String)
    /** The guided step showing now, or null when no guide runs. */
    fun current(): GuideCard?
    /** Which screen step the guide is on now (it moves on by itself when a permission comes on or downloads settle). */
    fun step(): SetupStep?
    /** The screen is on [step] now ([langTag] for what is said): the guide starts there. */
    fun enter(step: SetupStep, langTag: String)
    fun primary()
    fun again()
    fun skip()
    /** One permission on its own (from Settings), with the guide; nothing after it. */
    fun guideOne(key: String, langTag: String)
    /** Setup was finished once (the app opens on Home after this). */
    val finished: Boolean
    fun finish()
    fun observe(onChange: () -> Unit): Unsubscribe
}

// ---- scam check and AI-or-not -------------------------------------------------

/** What was checked, for the top of the result sheet. */
sealed interface Checked {
    /** A message read from the screen or shared to Bharosa. [fromScreen] picks the chip "FROM SCREEN" or "SHARED". */
    data class Message(val text: String, val fromScreen: Boolean) : Checked
    /** A photo; [bytes] are shown on the sheet and dropped with it. */
    class Photo(val bytes: ByteArray?, val fromScreen: Boolean) : Checked
    /**
     * A shared voice note, call recording or video (20 Dec). [caption]: the words that came
     * with it, if any. [file]: its copy in Bharosa's cache to attach, null when it can't go.
     */
    class Recording(val kind: app.bharosa.core.check.MediaKind, val caption: String?, val file: java.io.File?, val mime: String) : Checked
    /** Nothing could be read; the verdict box says why. */
    data object Nothing : Checked
}

/**
 * A finished check. [scam], [photo] and [recording] are the raw results behind [verdict] (for a
 * message to a trusted person); [photoBytes] stay in memory only while it can be sent.
 */
class CheckOutcome(
    val about: TrustedAsk.About,
    val checked: Checked,
    val verdict: app.bharosa.core.ui.Verdict,
    val spoken: Words,
    val scam: app.bharosa.core.check.ScamCheck.Result? = null,
    val photo: app.bharosa.core.check.AiCheck.Result? = null,
    val atMillis: Long = System.currentTimeMillis(),
    /** A shared recording's check (with [Checked.Recording]). */
    val recording: app.bharosa.core.check.RecordingCheck.Result? = null,
    /** The checked screen's picture for a trusted person, where allowed (core ScreenPicture); gone after 15 minutes. */
    val screenshot: app.bharosa.core.trusted.ScreenPicture.Kept? = null,
)

interface ScreenCheck {
    /**
     * Reads the app behind Bharosa and checks it: [ask] says for a scam, an AI picture
     * or both ("is this real?"). False when it can't read other apps (the screen then
     * falls back to a photo or a shared message).
     */
    fun checkScreen(ask: app.bharosa.core.check.ScreenAsk, done: (CheckOutcome) -> Unit): Boolean
    fun checkText(text: String, fromScreen: Boolean, done: (CheckOutcome) -> Unit)
    fun checkPhoto(bytes: ByteArray, fromScreen: Boolean, done: (CheckOutcome) -> Unit)
}

// ---- choose your voice ----------------------------------------------------------

/** What the voice step can show: still reading the phone's voices, the list, none for the language, or no speech app at all. */
enum class VoiceListState { LOADING, READY, NONE_INSTALLED, NO_ENGINE }

/**
 * The voice step (setup and Settings > Voice): the phone's voices for the
 * language ("Voice 1, Voice 2…", core VoiceChoice), which one is chosen (null:
 * the phone's usual voice), the speed, and whether "Get voice" can open the
 * voice app's install page. [playing]: the voice whose sample is being said.
 */
data class VoiceStep(
    val state: VoiceListState = VoiceListState.LOADING,
    val options: List<app.bharosa.core.voice.VoiceOption> = emptyList(),
    val chosen: String? = null,
    val pace: app.bharosa.core.voice.SpeechPace = app.bharosa.core.voice.SpeechPace.NORMAL,
    val canGetVoice: Boolean = false,
    val playing: String? = null,
)

interface VoiceChooser {
    /** The step for [langTag] now; [observe] hears when the phone's list has been read. */
    fun state(langTag: String): VoiceStep
    /** Says the sample sentence in [name] (null: the usual voice) at the chosen speed, in [langTag]. */
    fun play(name: String?, langTag: String)
    /** Saves [name] as the voice for [langTag] (null: the phone's usual voice). */
    fun choose(name: String?, langTag: String)
    /** Saves the speed and says the sample at it. */
    fun pace(p: app.bharosa.core.voice.SpeechPace, langTag: String)
    /** Opens the voice app's install page (TextToSpeech's ACTION_INSTALL_TTS_DATA). */
    fun getVoice()
    /** Read the phone's voices again (back from the install page). */
    fun refresh()
    fun stop()
    fun observe(onChange: () -> Unit): Unsubscribe
}
