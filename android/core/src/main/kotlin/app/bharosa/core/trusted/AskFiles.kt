package app.bharosa.core.trusted

import app.bharosa.core.access.Refusal
import app.bharosa.core.notify.ReadAloud

/**
 * Files Bharosa hands to WhatsApp or the messages app for a trusted person
 * (Hari, 20 Dec): a shared recording, or a screenshot from the screen check.
 * They sit in Bharosa's private cache (app/trusted/AskFileProvider serves them
 * read-only, to the one app the person picks, by a one-time grant) and are
 * deleted after a while, as the checked pictures are (security review S6).
 * Pure rules for names and ages, so the provider can refuse anything else.
 */
object AskFiles {
    enum class Kind(val prefix: String, val keepMs: Long) {
        /** A shared voice note, call recording or video: half an hour, as the pictures saved for WhatsApp. */
        RECORDING("rec_", 30 * 60_000L),
        /** A screenshot of the checked screen: 15 minutes. */
        SCREENSHOT("shot_", 15 * 60_000L),
    }

    /** The cache folder's name (under the app's cache dir). */
    const val DIR = "ask"

    private val NAME = Regex("^(rec|shot)_[0-9]{1,20}_[0-9a-f]{8}\\.(m4a|mp4|3gp|ogg|opus|mp3|aac|amr|wav|flac|webm|mkv|jpg)$")

    /** Extensions by MIME type; anything else is saved as .bin and never served. */
    private val EXT = mapOf(
        "audio/mp4" to "m4a", "audio/m4a" to "m4a", "audio/x-m4a" to "m4a", "audio/aac" to "aac", "audio/aacp" to "aac",
        "audio/ogg" to "ogg", "application/ogg" to "ogg", "audio/opus" to "opus", "audio/mpeg" to "mp3", "audio/mp3" to "mp3",
        "audio/amr" to "amr", "audio/3gpp" to "3gp", "audio/wav" to "wav", "audio/x-wav" to "wav", "audio/flac" to "flac", "audio/webm" to "webm",
        "video/mp4" to "mp4", "video/3gpp" to "3gp", "video/webm" to "webm", "video/x-matroska" to "mkv", "image/jpeg" to "jpg",
    )

    /** MIME type a served file is given, from its own extension. */
    private val MIME = mapOf(
        "m4a" to "audio/mp4", "aac" to "audio/aac", "ogg" to "audio/ogg", "opus" to "audio/ogg", "mp3" to "audio/mpeg", "amr" to "audio/amr",
        "wav" to "audio/wav", "flac" to "audio/flac", "mp4" to "video/mp4", "3gp" to "video/3gpp", "webm" to "video/webm", "mkv" to "video/x-matroska",
        "jpg" to "image/jpeg",
    )

    /** A new file name: kind, time, 8 random hex digits, and an extension from [mime] (a video falls back to mp4, audio to m4a). */
    fun name(kind: Kind, nowMillis: Long, mime: String?, random: Long): String {
        val m = mime?.trim()?.lowercase().orEmpty()
        val ext = EXT[m] ?: when {
            kind == Kind.SCREENSHOT -> "jpg"
            m.startsWith("video/") -> "mp4"
            else -> "m4a"
        }
        return kind.prefix + nowMillis + "_" + java.lang.Long.toHexString(random and 0xFFFFFFFFL).padStart(8, '0') + "." + ext
    }

    /** True only for a name [name] made: no folders, no dots but the extension's. The provider serves nothing else. */
    fun valid(name: String): Boolean = NAME.matches(name)

    fun mimeOf(name: String): String = MIME[name.substringAfterLast('.', "")] ?: "application/octet-stream"

    fun kindOf(name: String): Kind? = Kind.entries.firstOrNull { name.startsWith(it.prefix) }

    /** True when a file of this name, last changed at [modifiedMillis], is past its keep time (or not ours: delete it too). */
    fun expired(name: String, modifiedMillis: Long, nowMillis: Long): Boolean {
        val k = kindOf(name) ?: return true
        return !valid(name) || nowMillis - modifiedMillis >= k.keepMs || modifiedMillis > nowMillis + 60_000L
    }
}

/**
 * The screenshot from a screen check, attached for a trusted person (Hari, 20 Dec)
 * only when it can hold nothing secret: never a screen the Guard refuses (OTP, PIN,
 * password, card or account labels, the lock screen, system screens), never a
 * payment or bank app, never a screen whose words were not read (in doubt: words
 * only), and never one whose words speak of a code or show a code-shaped number.
 */
object ScreenPicture {
    /** How long a screenshot is kept in memory for "ask my son" after the check. */
    const val KEEP_MS = 15 * 60_000L

    /** 4 to 8 digits standing alone (a year is fine), or a code in two halves: "482913", "48 29 13", "482-913". */
    private val CODE_LIKE = Regex("(?<!\\p{Nd})(?!(?:19|20)\\d\\d(?!\\p{Nd}))\\p{Nd}{4,8}(?!\\p{Nd})|(?<!\\p{Nd})\\p{Nd}{2,4}(?:[ -]\\p{Nd}{2,4}){1,3}(?!\\p{Nd})")

    fun mayAttach(refusal: Refusal?, moneyApp: Boolean, text: String?): Boolean {
        if (refusal != null || moneyApp || text.isNullOrBlank()) return false
        if (ReadAloud.isCodeOrPassword(text) || ReadAloud.talksOfCode(text)) return false
        if (!ReadAloud.screenMayBeRead(text, moneyApp)) return false
        return !CODE_LIKE.containsMatchIn(text)
    }

    /** A screenshot kept in memory; [get] gives nothing once it is [KEEP_MS] old and forgets it. */
    class Kept(bytes: ByteArray, val atMillis: Long) {
        @Volatile private var bytes: ByteArray? = bytes
        fun get(nowMillis: Long): ByteArray? {
            if (nowMillis - atMillis >= KEEP_MS || nowMillis < atMillis - 60_000L) bytes = null
            return bytes
        }
        fun drop() { bytes = null }
    }
}
