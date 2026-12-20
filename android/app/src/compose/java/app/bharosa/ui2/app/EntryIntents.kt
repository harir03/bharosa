package app.bharosa.ui2.app

import android.content.Intent
import android.net.Uri
import app.bharosa.Entry
import app.bharosa.core.entry.ScreenRead
import app.bharosa.core.entry.Shortcut

/**
 * What an intent asks of the Compose screen: the same ways in as the old
 * MainActivity (side key, tile, widget mic and shortcuts, floating mic,
 * assistant sheet, Share and Share > Read aloud). Nothing here changes the
 * phone: a sentence is heard like a spoken one, so the usual "Shall I…?" and
 * the yes still come first.
 */
sealed interface EntryRequest {
    /** Where it came from, for the readout (Entry.FROM_*, or [FROM_SHARE]). */
    val from: String

    /** Open listening: the side key (ACTION_ASSIST / VOICE_COMMAND), the tile, the widget's mic, the floating mic. */
    data class Listen(override val from: String) : EntryRequest

    /** Words said in the assistant sheet and the screen it read. Only with this process's token (Entry.read). */
    data class Heard(val said: String, val screen: ScreenRead?, override val from: String = Entry.FROM_ASSISTANT) : EntryRequest

    /** A home-screen widget shortcut: one of Bharosa's own fixed sentences. Never an answer to a waiting yes/no. */
    data class Task(val shortcut: Shortcut, override val from: String = Entry.FROM_WIDGET) : EntryRequest

    /** Shared text: scam-checked, or read aloud when shared to the ReadAloud alias. */
    data class SharedText(val text: String, val readAloud: Boolean) : EntryRequest { override val from get() = FROM_SHARE }

    /** A shared picture (content Uri, read once in memory), checked for AI labels. */
    data class SharedPicture(val uri: Uri, val mime: String) : EntryRequest { override val from get() = FROM_SHARE }

    companion object { const val FROM_SHARE = "share" }
}

object EntryIntents {
    /** The class-name end of Share > "Read aloud with Bharosa" (activity-alias in both manifests). */
    const val READ_ALOUD_ALIAS = ".ReadAloud"

    /** Reads an intent; null when it asks for nothing (the launcher, a plain return to the app). Changes nothing. */
    fun parse(i: Intent?): EntryRequest? {
        if (i == null) return null
        if (i.action == Intent.ACTION_SEND) {
            val type = i.type.orEmpty()
            if (type.startsWith("text/")) {
                val text = i.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() } ?: return null
                return EntryRequest.SharedText(text, readAloud = i.component?.className?.endsWith(READ_ALOUD_ALIAS) == true)
            }
            if (type.startsWith("image/")) {
                @Suppress("DEPRECATION") val uri = i.getParcelableExtra<Uri>(Intent.EXTRA_STREAM) ?: return null
                return EntryRequest.SharedPicture(uri, type)
            }
            return null
        }
        // Heard words and the screen text are taken only with the token (Entry.read checks it).
        val ask = Entry.read(i)
        if (ask != null) {
            ask.heard?.let { return EntryRequest.Heard(it, ask.screen, ask.from) }
            ask.task?.let { return EntryRequest.Task(it, ask.from) }
            if (ask.listen) return EntryRequest.Listen(ask.from)
        }
        if (i.action == Intent.ACTION_ASSIST || i.action == Intent.ACTION_VOICE_COMMAND) return EntryRequest.Listen(Entry.FROM_ASSISTANT)
        return null
    }

    /**
     * [parse], then takes the request off the intent so a return to the app or a
     * rotation doesn't run it twice, and keeps or forgets the side key's screen
     * as MainActivity.onEntry / listenIfAsked do.
     */
    fun take(i: Intent?): EntryRequest? {
        val r = parse(i) ?: return null
        Entry.clear(i)
        if (i != null && (i.action == Intent.ACTION_SEND || i.action == Intent.ACTION_ASSIST || i.action == Intent.ACTION_VOICE_COMMAND)) i.action = null
        when (r) {
            is EntryRequest.Heard -> if (Entry.freshScreen() == null && r.screen != null) Entry.keepScreen(r.screen, null)
            is EntryRequest.Task -> Entry.forgetScreen()
            is EntryRequest.Listen -> if (r.from != Entry.FROM_ASSISTANT) Entry.forgetScreen()
            else -> {}
        }
        return r
    }
}

/**
 * Bridge until [Session] takes an [EntryRequest] itself. Session.kt is owned by
 * another change; when it gets a member `fun handle(request: EntryRequest)` that
 * member wins over this extension and this function can be deleted.
 *
 * Here it goes through what Session.onIntent already reads (listening, Share
 * text, Share picture), so Session's own guards (setup finished, not busy)
 * still apply. Words said in the assistant sheet, widget shortcuts and Read
 * aloud have no public way in yet: the first two open listening so the person
 * says it again, and Read aloud falls back to the scam check of the shared text.
 */
fun Session.handle(request: EntryRequest) {
    when (request) {
        is EntryRequest.Listen, is EntryRequest.Heard, is EntryRequest.Task ->
            onIntent(Intent().putExtra(Entry.EXTRA_LISTEN, true), first = true)
        is EntryRequest.SharedText ->
            onIntent(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, request.text), first = true)
        is EntryRequest.SharedPicture ->
            onIntent(Intent(Intent.ACTION_SEND).setType(request.mime).putExtra(Intent.EXTRA_STREAM, request.uri), first = true)
    }
}
