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
     * Opens WhatsApp or SMS with [message] (and the screenshot or photo, when there is one)
     * ready for [person]. Never sends: the elder presses Send. False when it could not open.
     */
    fun prepareAsk(person: TrustedPerson, about: TrustedAsk.About, message: String): Boolean
    fun observe(onChange: () -> Unit): Unsubscribe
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
    /** Newest first. */
    fun entries(limit: Int = 50): List<FeedEntry>
    fun undo(id: String)
    /** Opens the place the change was made (a Settings page, the alarm list). */
    fun open(id: String)
    fun observe(onChange: () -> Unit): Unsubscribe
}

// ---- guided setup -----------------------------------------------------------

enum class SetupStep { LANGUAGE, PERMISSIONS, DOWNLOADS, TRUSTED, DONE }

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
)

interface OnboardingController {
    fun permissions(): List<PermissionItem>
    /** Opens the right Settings page with the guide (ring, pointer, spoken step) for [key]. */
    fun guide(key: String)
    fun downloads(langTag: String): List<DownloadItem>
    fun startDownload(key: String)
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
    /** Nothing could be read; the verdict box says why. */
    data object Nothing : Checked
}

data class CheckOutcome(val about: TrustedAsk.About, val checked: Checked, val verdict: app.bharosa.core.ui.Verdict, val spoken: Words)

interface ScreenCheck {
    /** Reads the app behind Bharosa and checks it for scam signs. */
    fun checkScreen(done: (CheckOutcome) -> Unit)
    fun checkText(text: String, fromScreen: Boolean, done: (CheckOutcome) -> Unit)
    fun checkPhoto(bytes: ByteArray, fromScreen: Boolean, done: (CheckOutcome) -> Unit)
}
