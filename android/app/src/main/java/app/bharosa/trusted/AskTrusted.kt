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

    private companion object { const val KEY = "people" }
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
class AskTrusted(private val act: Activity) {

    /** What was checked, kept for a few minutes so the person can ask about it. */
    sealed interface What {
        val atMillis: Long
        data class Text(val message: String, val check: ScamCheck.Result?, override val atMillis: Long) : What
        data class Photo(val bytes: ByteArray?, val check: AiCheck.Result?, override val atMillis: Long) : What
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
        val wa = if (p.channel == Channel.WHATSAPP) whatsApp(act) else null
        if (wa != null) {
            // Only real picture bytes are ever saved and attached (security review).
            val image = (what as? What.Photo)?.bytes?.takeIf { AiCheck.isImage(it) }?.let { saveForSharing(it) }
            val text = when (what) {
                is What.Text -> TrustedMessage.forText(what.message, what.check, lang, who)
                is What.Photo -> TrustedMessage.forPhoto(what.check, lang, who, photoAttached = image != null)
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
        }
        val sms = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(p.digits))).putExtra("sms_body", text)
        if (start(sms)) return opened(p, index, false, Channel.SMS, lang)
        return Outcome.Failed(FAILED.get(lang))
    }

    private fun opened(p: TrustedPerson, index: Int, photo: Boolean, ch: Channel, lang: String): Outcome {
        lastAsked = index
        return Outcome.Opened(p, index, TrustedMessage.ready(p, lang), TrustedMessage.logLine(p, photo, ch))
    }

    private fun start(i: Intent): Boolean = try { act.startActivity(i); true } catch (_: RuntimeException) { false }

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

        /** How long a picture saved for WhatsApp stays in the gallery (security review: was a day). */
        private const val KEEP_SHARED_SEC = 30 * 60L

        /**
         * Removes Bharosa's own pictures saved for a trusted person once they are
         * [KEEP_SHARED_SEC] old (it owns them, so no permission is needed). Called
         * before each new one and whenever Bharosa's screen comes back, so a
         * checked picture doesn't linger in the gallery or a photo backup.
         */
        fun cleanup(ctx: Context) {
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
