package app.bharosa.trusted

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.provider.MediaStore
import app.bharosa.core.check.AiCheck
import app.bharosa.core.check.ScamCheck
import app.bharosa.core.trusted.Channel
import app.bharosa.core.trusted.Relation
import app.bharosa.core.trusted.TrustedAsk
import app.bharosa.core.trusted.TrustedCodec
import app.bharosa.core.trusted.TrustedList
import app.bharosa.core.trusted.TrustedMessage
import app.bharosa.core.trusted.TrustedPerson

/**
 * The trusted people list, kept in SharedPreferences as JSON (core TrustedCodec).
 * It stays on the phone; the backup rules keep it out of cloud backup.
 */
class TrustedStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("trusted", Context.MODE_PRIVATE)

    fun load(): TrustedList = TrustedCodec.fromJson(prefs.getString(KEY, null))
    fun save(list: TrustedList) { prefs.edit().putString(KEY, TrustedCodec.toJson(list)).apply() }

    fun add(p: TrustedPerson): TrustedList = load().add(p).also(::save)
    fun remove(index: Int): TrustedList = load().remove(index).also(::save)
    fun move(from: Int, to: Int): TrustedList = load().move(from, to).also(::save)

    /** The last ask (who and when, never the words), for the reply over the app (core TrustedReply). */
    fun saveAsk(r: app.bharosa.core.trusted.AskRecord) { prefs.edit().putString(KEY_ASK, app.bharosa.core.trusted.TrustedReply.encode(r)).apply() }
    fun lastAsk(): app.bharosa.core.trusted.AskRecord? = app.bharosa.core.trusted.TrustedReply.decode(prefs.getString(KEY_ASK, null))

    private companion object { const val KEY = "people"; const val KEY_ASK = "last_ask" }
}

/**
 * Picking a person from the phone's contacts with the system picker
 * (ACTION_PICK on the phone numbers list). The picker grants Bharosa the one
 * picked row only, so no contacts permission is needed or asked for.
 */
object ContactPick {
    const val REQ = 61

    fun intent(): Intent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)

    /**
     * The picked contact as a trusted person. The relation is guessed from the
     * contact's name ("Ravi Son", "Beta", "అమ్మాయి"), else OTHER; WhatsApp when
     * it is installed, else SMS. Null when nothing was picked or it can't be read.
     */
    fun person(ctx: Context, data: Intent?): TrustedPerson? {
        val uri = data?.data ?: return null
        return try {
            ctx.contentResolver.query(uri, arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)?.use { c ->
                if (!c.moveToFirst()) return null
                val name = c.getString(0)?.trim().orEmpty()
                val number = c.getString(1)?.trim().orEmpty()
                if (number.none { it.isDigit() }) return null
                TrustedPerson(name.ifEmpty { number }, Relation.inText(name) ?: Relation.OTHER,
                    if (AskTrusted.whatsApp(ctx) != null) Channel.WHATSAPP else Channel.SMS, number)
            }
        } catch (_: RuntimeException) { null }
    }
}

/**
 * After a scam check or an AI-or-not check: "ask first trusted person" or "ask
 * someone else". Builds a WhatsApp message (with the photo, for a picture) or
 * an SMS, addressed to that person, and opens it. The person reads it and
 * presses Send; Bharosa never sends anything.
 *
 * Phone-only, untested.
 */
class AskTrusted(private val act: Context) {
    /** The app whose screen was checked (for Block in the reply over the app, UI draft 4); empty when not known. */
    var checkedPkg: String = ""


    /** What was checked, kept for a few minutes so the person can ask about it. */
    sealed interface What {
        val atMillis: Long
        /** [screenshot]: the checked screen's picture, only where core ScreenPicture.mayAttach allowed it (screen checks). */
        data class Text(val message: String, val check: ScamCheck.Result?, override val atMillis: Long,
                        val screenshot: app.bharosa.core.trusted.ScreenPicture.Kept? = null) : What
        data class Photo(val bytes: ByteArray?, val check: AiCheck.Result?, override val atMillis: Long,
                         val screenshot: app.bharosa.core.trusted.ScreenPicture.Kept? = null) : What
        /** A shared voice note, call recording or video (SharedMedia); [file] is its copy in the cache, null when it can't go along. */
        data class Recording(val kind: app.bharosa.core.check.MediaKind, val check: app.bharosa.core.check.RecordingCheck.Result,
                             val file: java.io.File?, override val atMillis: Long) : What
    }

    /** What happened, for the caption, the voice and the log. */
    sealed interface Outcome {
        /** The message is open in WhatsApp or SMS for the person to send. [say]: what Bharosa says. [log]: the step-log line. */
        data class Opened(val person: TrustedPerson, val index: Int, val say: String, val log: String) : Outcome
        /** Nobody fits: pick someone from contacts ([ContactPick]); [say] explains. */
        data class PickContact(val say: String) : Outcome
        /** Neither WhatsApp nor an SMS app could open it. */
        data class Failed(val say: String) : Outcome
    }

    val store = TrustedStore(act)
    /** The person asked last, for "someone else". */
    var lastAsked: Int? = null; private set

    /** "Ask first trusted person". */
    fun askFirst(what: What, lang: String, who: String? = null): Outcome = ask(TrustedAsk.Pick.Person(0), what, lang, who)

    /** "Ask someone else": the next person after the last asked, or contacts when there is nobody else. */
    fun askSomeoneElse(what: What, lang: String, who: String? = null): Outcome {
        val list = store.load()
        val next = list.after(lastAsked ?: -1)
        return ask(next?.let { TrustedAsk.Pick.Person(it) } ?: TrustedAsk.Pick.SomeoneElse, what, lang, who)
    }

    /** By voice: "ask my son", "beta se poocho", "maa abbayini adugu". */
    fun askBySaying(said: String, what: What, lang: String, who: String? = null): Outcome =
        ask(TrustedAsk.pick(said, store.load(), lastAsked), what, lang, who)

    fun ask(pick: TrustedAsk.Pick, what: What, lang: String, who: String? = null): Outcome {
        val list = store.load()
        return when (pick) {
            TrustedAsk.Pick.NobodySaved -> Outcome.PickContact(TrustedMessage.nobody(lang))
            TrustedAsk.Pick.SomeoneElse -> Outcome.PickContact(TrustedMessage.nobody(lang))
            is TrustedAsk.Pick.NoOneWith -> Outcome.PickContact(TrustedMessage.noOneWith(pick.relation, lang))
            is TrustedAsk.Pick.Person -> {
                val p = list.people.getOrNull(pick.index) ?: return Outcome.PickContact(TrustedMessage.nobody(lang))
                open(p, pick.index, what, lang, who)
            }
        }
    }

    /** Opens the prepared message to [p]. WhatsApp first when chosen and installed; otherwise, or if it fails, SMS. */
    fun open(p: TrustedPerson, index: Int, what: What, lang: String, who: String? = null): Outcome {
        // A recording, or a screen check's screenshot, goes along as a file (openWithFile); a photo as before.
        if (what is What.Recording) return openRecording(p, index, what, lang, who)
        val shot = when (what) { is What.Text -> what.screenshot; is What.Photo -> what.screenshot; else -> null }?.get(System.currentTimeMillis())
            ?.takeIf { AiCheck.isImage(it) }
        if (shot != null) {
            val text = when (what) {
                is What.Text -> TrustedMessage.forText(what.message, what.check, lang, who)
                is What.Photo -> TrustedMessage.forPhoto(what.check, lang, who, photoAttached = true)
                else -> ""
            } + " " + TrustedMessage.SCREENSHOT_NOTE.get(lang)
            val f = saveShot(shot)
            if (f != null) openWithFile(p, index, f, "image/jpeg", text, lang)?.let { return it.first }
        }
        val wa = if (p.channel == Channel.WHATSAPP) whatsApp(act) else null
        if (wa != null) {
            // Only real picture bytes are ever saved and attached (security review).
            val image = (what as? What.Photo)?.bytes?.takeIf { AiCheck.isImage(it) }?.let { saveForSharing(it) }
            val text = when (what) {
                is What.Text -> TrustedMessage.forText(what.message, what.check, lang, who)
                is What.Photo -> TrustedMessage.forPhoto(what.check, lang, who, photoAttached = image != null)
                is What.Recording -> TrustedMessage.forRecording(what.kind, what.check, lang, who, attached = false)
            }
            val i = Intent(Intent.ACTION_SEND).apply {
                setPackage(wa)
                type = if (image != null) "image/*" else "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                // Opens the chat with this person; WhatsApp ignores it if it can't, and the person picks the chat.
                putExtra("jid", p.waNumber + "@s.whatsapp.net")
                if (image != null) { putExtra(Intent.EXTRA_STREAM, image); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            }
            if (start(i)) return opened(p, index, what is What.Photo && image != null, Channel.WHATSAPP, lang)
        }
        val text = when (what) {
            is What.Text -> TrustedMessage.forText(what.message, what.check, lang, who)
            is What.Photo -> TrustedMessage.forPhoto(what.check, lang, who, photoAttached = false)
            is What.Recording -> TrustedMessage.forRecording(what.kind, what.check, lang, who, attached = false)
        }
        val sms = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(p.digits))).putExtra("sms_body", text)
        if (start(sms)) return opened(p, index, false, Channel.SMS, lang)
        return Outcome.Failed(FAILED.get(lang))
    }

    /**
     * A recording (Hari, 20 Dec: "send the recording and stuff to them and ask whether it is AI
     * scam or not"): the file itself goes along ([openWithFile]); when it can't (over 64 MB, not
     * whole, unreadable), the words go alone and Bharosa says why.
     */
    private fun openRecording(p: TrustedPerson, index: Int, what: What.Recording, lang: String, who: String?): Outcome {
        val f = what.file?.takeIf { it.isFile && what.check.attachable }
        if (f != null) {
            val text = TrustedMessage.forRecording(what.kind, what.check, lang, who, attached = true)
            openWithFile(p, index, f, app.bharosa.core.trusted.AskFiles.mimeOf(f.name), text, lang)?.let { (o, via) ->
                return if (o is Outcome.Opened) o.copy(log = TrustedMessage.logRecording(p, true, via)) else o
            }
        }
        // Words only: WhatsApp text, else SMS, as for a message.
        val text = TrustedMessage.forRecording(what.kind, what.check, lang, who, attached = false)
        val why = if (what.check.tooBig) app.bharosa.core.check.RecordingCheck.TOO_BIG.get(lang) else null
        val wa = if (p.channel == Channel.WHATSAPP) whatsApp(act) else null
        if (wa != null && start(Intent(Intent.ACTION_SEND).setPackage(wa).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                .putExtra("jid", p.waNumber + "@s.whatsapp.net")))
            return withWhy(opened(p, index, false, Channel.WHATSAPP, lang), why, TrustedMessage.logRecording(p, false, "WhatsApp"))
        if (start(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(p.digits))).putExtra("sms_body", text)))
            return withWhy(opened(p, index, false, Channel.SMS, lang), why, TrustedMessage.logRecording(p, false, "SMS"))
        return Outcome.Failed(FAILED.get(lang))
    }

    private fun withWhy(o: Outcome, why: String?, log: String): Outcome =
        if (o is Outcome.Opened) o.copy(say = listOfNotNull(why, o.say).joinToString(" "), log = log) else o

    /**
     * Opens a message with [f] (from Bharosa's cache, AskFileProvider) attached, read-only, for the
     * one app that opens it: WhatsApp to [p] when chosen and installed, else the phone's messages app
     * (MMS) to [p]'s number, else the share menu. The person presses Send. Null when none opened.
     * The second value names the way, for the log.
     */
    private fun openWithFile(p: TrustedPerson, index: Int, f: java.io.File, mime: String, text: String, lang: String): Pair<Outcome, String>? {
        val uri = AskFileProvider.uri(act, f)
        fun send(pkg: String?) = Intent(Intent.ACTION_SEND).apply {
            if (pkg != null) setPackage(pkg)
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, text)
            clipData = android.content.ClipData.newRawUri("", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val wa = if (p.channel == Channel.WHATSAPP) whatsApp(act) else null
        if (wa != null && start(send(wa).putExtra("jid", p.waNumber + "@s.whatsapp.net")))
            return opened(p, index, true, Channel.WHATSAPP, lang) to "WhatsApp"
        val sms = try { android.provider.Telephony.Sms.getDefaultSmsPackage(act) } catch (_: RuntimeException) { null }
        if (sms != null && start(send(sms).putExtra("address", p.digits).putExtra("sms_body", text)))
            return opened(p, index, true, Channel.SMS, lang) to "messages (MMS)"
        val chooser = Intent.createChooser(send(null), CHOOSE.get(lang)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (start(chooser)) {
            val o = opened(p, index, true, p.channel, lang)
            return (if (o is Outcome.Opened) o.copy(say = CHOOSE_THEN.get(lang).format(p.name) + " " + o.say) else o) to "share menu"
        }
        return null
    }

    /** A screen check's screenshot as a file in Bharosa's cache (15 minutes), for [openWithFile]. */
    private fun saveShot(bytes: ByteArray): java.io.File? = try {
        AskFileProvider.newFile(act, app.bharosa.core.trusted.AskFiles.Kind.SCREENSHOT, "image/jpeg").also { it.writeBytes(bytes) }
    } catch (_: Exception) { null }

    private fun opened(p: TrustedPerson, index: Int, photo: Boolean, ch: Channel, lang: String): Outcome {
        lastAsked = index
        // Who was asked and when (no message words), so their reply can show over the app (core TrustedReply).
        // The messaging app opened is kept too: only its notifications can be the reply (review 20 Dec).
        val via = when (ch) {
            Channel.WHATSAPP -> whatsApp(act)
            Channel.SMS -> try { android.provider.Telephony.Sms.getDefaultSmsPackage(act) } catch (_: RuntimeException) { null }
        }.orEmpty()
        store.saveAsk(app.bharosa.core.trusted.AskRecord(p.name, p.relation.name, p.digits, checkedPkg, System.currentTimeMillis(), via))
        return Outcome.Opened(p, index, TrustedMessage.ready(p, lang), TrustedMessage.logLine(p, photo, ch))
    }

    /** From the accessibility service (the check sheet over another app) the message opens as a new task. */
    private fun start(i: Intent): Boolean = try {
        if (act !is Activity) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        act.startActivity(i); true
    } catch (_: RuntimeException) { false }

    /**
     * The checked picture as a gallery item Bharosa owns (Pictures/Bharosa), so
     * WhatsApp can be given it: the sharing app's own link can't be passed on.
     * Made only when the person asks someone; ones older than half an hour are
     * removed first and whenever Bharosa comes back ([cleanup]).
     * Null when it can't be saved (the message then goes without the photo).
     */
    private fun saveForSharing(bytes: ByteArray): Uri? = try {
        cleanOld()
        val mime = when {
            bytes.size > 3 && bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte() -> "image/png"
            bytes.size > 12 && String(bytes, 8, 4, Charsets.ISO_8859_1) == "WEBP" -> "image/webp"
            else -> "image/jpeg"
        }
        val ext = mime.substringAfter('/').replace("jpeg", "jpg")
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "bharosa_check_${System.currentTimeMillis()}.$ext")
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            put(MediaStore.Images.Media.RELATIVE_PATH, FOLDER)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val r = act.contentResolver
        val uri = r.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri != null) {
            r.openOutputStream(uri)?.use { it.write(bytes) }
            r.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        }
        uri
    } catch (_: Exception) { null }

    private fun cleanOld() = cleanup(act)

    companion object {
        /** How long after a check "ask my son" still refers to it. */
        const val FRESH_MS = 15 * 60_000L
        private const val FOLDER = "Pictures/Bharosa/"
        private val FAILED = app.bharosa.core.flow.Words(
            "I couldn't open WhatsApp or messages on this phone.",
            "इस फ़ोन पर WhatsApp या मैसेज नहीं खुल सका।",                 // needs native check
            "ఈ ఫోన్‌లో WhatsApp గానీ మెసేజ్‌లు గానీ తెరవలేకపోయాను.")      // needs native check

        private val CHOOSE = app.bharosa.core.flow.Words("Send with", "इससे भेजें", "దీనితో పంపండి")                 // needs native check
        private val CHOOSE_THEN = app.bharosa.core.flow.Words(
            "Pick WhatsApp or Messages, then choose %s.",
            "WhatsApp या मैसेज चुनिए, फिर %s को चुनिए।",                                              // needs native check
            "WhatsApp లేదా మెసేజ్‌లు ఎంచుకుని, తర్వాత %s ని ఎంచుకోండి.")                                    // needs native check

        /** How long a picture saved for WhatsApp stays in the gallery (security review: was a day). */
        private const val KEEP_SHARED_SEC = 30 * 60L

        /**
         * Removes Bharosa's own pictures saved for a trusted person once they are
         * [KEEP_SHARED_SEC] old (it owns them, so no permission is needed). Called
         * before each new one and whenever Bharosa's screen comes back, so a
         * checked picture doesn't linger in the gallery or a photo backup.
         */
        fun cleanup(ctx: Context) {
            // Recordings and screenshots in Bharosa's own cache (AskFileProvider): 30 and 15 minutes.
            AskFileProvider.cleanup(ctx)
            val before = System.currentTimeMillis() / 1000 - KEEP_SHARED_SEC
            try {
                ctx.contentResolver.delete(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    "${MediaStore.Images.Media.RELATIVE_PATH}=? AND ${MediaStore.Images.Media.DATE_ADDED}<?", arrayOf(FOLDER, before.toString()))
            } catch (_: RuntimeException) { }
        }

        /** The WhatsApp package installed (WhatsApp, else WhatsApp Business), or null. */
        fun whatsApp(ctx: Context): String? = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
            try { ctx.packageManager.getPackageInfo(pkg, 0); true } catch (_: Exception) { false }
        }
    }
}
