package app.bharosa.core.notify

import app.bharosa.core.flow.Words

/**
 * "Read my messages aloud" (built 20 Dec): new WhatsApp and SMS messages are
 * read out as "<sender> says <text>". Off until the person turns it on, and
 * only for WhatsApp and the phone's SMS app.
 *
 * Never read aloud: one-time codes, PINs, passwords, bank and payment alerts,
 * and messages from business senders (SMS headers like "VM-HDFCBK", which is
 * where codes and bank alerts come from). Those are skipped with no sound at
 * all, so a code is never heard by whoever is nearby. Links are said as "a
 * link", never spelled out. Pure rules; app/notify/MessageReader.kt listens.
 */
object ReadAloud {

    /** WhatsApp, WhatsApp Business and the usual SMS apps; the phone's default SMS app is added at run time. */
    val APPS = setOf(
        "com.whatsapp", "com.whatsapp.w4b",
        "com.google.android.apps.messaging", "com.samsung.android.messaging", "com.android.mms", "com.android.messaging",
        "com.vivo.message", "com.oneplus.mms", "com.miui.mms",
    )

    enum class Skip { NOT_A_MESSAGE_APP, EMPTY, CODE_OR_PASSWORD, MONEY, BUSINESS_SENDER, GROUP_SUMMARY }

    sealed interface Decision {
        data class Read(val line: Words) : Decision
        data class Quiet(val why: Skip) : Decision
    }

    /** Longest message text read; the rest is "and more". */
    const val MAX_CHARS = 280

    // ---- what is never read ----------------------------------------------------

    private fun rx(vararg p: String) = Regex(p.joinToString("|"), RegexOption.IGNORE_CASE)

    private val CODE = rx("\\botp\\b", "one[- ]?time", "verification", "\\bcode\\b", "\\bpin\\b", "\\bmpin\\b", "password", "passcode", "\\bcvv\\b",
        "do not share", "don'?t share", "never share", "login", "log in", "sign in", "security key",
        "ओटीपी", "कोड", "पिन", "पासवर्ड", "सत्यापन", "शेयर न करें", "किसी को न बताएं",
        "ఓటీపీ", "కోడ్", "పిన్", "పాస్‌వర్డ్", "పాస్వర్డ్", "ధృవీకరణ", "ఎవరితోనూ పంచుకోవద్దు")
    /** A 4 to 8 digit number on its own, in any script (४५६७, ౪౫౬౭), the shape of a code (a year like 2026 is not one). */
    private val CODE_SHAPE = Regex("(?<![\\p{Nd}₹.,/:-])(?!(?:19|20)\\d\\d(?!\\p{Nd}))\\p{Nd}{4,8}(?!\\p{Nd}|[.,/:-]\\p{Nd})")
    /**
     * What [hideCodes] hides once the text talks of a code: any 4 to 8 digit
     * number, also after a letter and dash ("G-482913"), and codes split by
     * spaces or dashes ("482-913", "48 29 13").
     */
    private val CODE_MASK = Regex("(?<![\\p{Nd}₹.,])\\p{Nd}{4,8}(?!\\p{Nd}|[.,]\\p{Nd})|(?<![\\p{Nd}₹.,])\\p{Nd}{2,4}(?:[ -]\\p{Nd}{2,4}){1,3}(?!\\p{Nd}|[.,]\\p{Nd})")
    private val MONEY = rx("debited", "credited", "\\ba/?c\\b", "account no", "acct", "\\bupi\\b", "\\bimps\\b", "\\bneft\\b", "\\brtgs\\b", "\\btxn\\b",
        "transaction", "avl bal", "available balance", "\\bbalance\\b", "\\bemi\\b", "\\bloan\\b", "credit card", "debit card", "net ?banking",
        "\\bbank\\b", "payment", "\\bpaid\\b", "₹", "\\brs\\.? ?\\d", "\\binr\\b",
        "डेबिट", "क्रेडिट", "खाते", "खाता", "बैंक", "भुगतान", "बैलेंस", "शेष राशि", "लेनदेन", "रुपये",
        "డెబిట్", "క్రెడిట్", "ఖాతా", "బ్యాంక్", "బ్యాంకు", "చెల్లింపు", "బ్యాలెన్స్", "లావాదేవీ", "రూపాయలు")
    /** Indian business SMS headers: two letters, a dash, then letters ("VM-HDFCBK", "AD-SBIINB-S"); or a short number. */
    private val BUSINESS = Regex("^([A-Z]{2}-[A-Z0-9]{3,9}(-[A-Z])?|\\d{3,6})$")
    private val URL = Regex("(https?://\\S+|www\\.\\S+|\\b[a-z0-9-]{2,}\\.(com|in|net|org|co|ly|me|io|app|xyz|link|info)(/\\S*)?)", RegexOption.IGNORE_CASE)

    fun isCodeOrPassword(text: String): Boolean = CODE.containsMatchIn(text) || CODE_SHAPE.containsMatchIn(text)

    /**
     * Any run of 4 to 8 digits, with or without a dash, dot, colon or letter
     * next to it ("G-482913", "OTP:482913", "482913."), and a 6-digit code
     * written in two halves ("482 913", "482-913"). Used only once the text
     * talks of a code, so over-hiding a year or an amount there is fine. A
     * 10-digit phone number stays (a trusted person may want the scammer's number).
     */
    private val ANY_CODE = Regex("(?<!\\d)\\d{3}[ -]\\d{3}(?!\\d)|(?<!\\d)\\d{4,8}(?!\\d)")

    /**
     * For reading long text aloud: when the text talks of an OTP, PIN, code or
     * password, every code-shaped number in it is said as [hidden] instead, so a
     * code is never read out. Other text is left as it is.
     * Security review (20 Dec): a code next to a dash or colon ("G-482913",
     * "OTP:482913") or split in two ("482 913") used to be read out.
     */
    fun hideCodes(text: String, hidden: String): String = if (talksOfCode(text)) maskCodes(text, hidden) else text

    /** The text speaks of an OTP, PIN, password, login or "do not share" (English, Hindi, Telugu). */
    fun talksOfCode(text: String): Boolean = CODE.containsMatchIn(text)

    /** Every code-shaped number in [text] as [hidden], whatever the text says (see [hideCodes]). */
    fun maskCodes(text: String, hidden: String): String = ANY_CODE.replace(CODE_MASK.replace(text, hidden), hidden)

    /** Words that mark a screen holding card, account, ID or password details (never read aloud). */
    private val PRIVATE_DATA = rx("card number", "\\bcvv\\b", "\\bexpiry\\b", "valid thru", "account number", "a/c no", "acct no", "\\bifsc\\b",
        "aadhaar", "pan card", "pan number", "upi pin", "\\bmpin\\b", "atm pin", "password", "passcode", "available balance", "avl bal",
        "कार्ड नंबर", "खाता संख्या", "आधार", "पासवर्ड", "కార్డు నంబర్", "కార్డ్ నంబర్", "ఖాతా నంబర్", "ఆధార్", "పాస్‌వర్డ్", "పాస్వర్డ్")

    /**
     * "Read this" on another app's screen (security review, 20 Dec): never a
     * payment or bank app ([moneyApp], from core/explain/ExplainTour.moneyApp),
     * and never a screen showing card, account, Aadhaar, balance or password
     * details, the same screens the screen tour refuses. A screen with only an
     * OTP message on it may be read, with the code hidden ([hideCodes]).
     */
    fun screenMayBeRead(text: String?, moneyApp: Boolean): Boolean =
        text != null && !moneyApp && !PRIVATE_DATA.containsMatchIn(text)
    fun isMoney(text: String): Boolean = MONEY.containsMatchIn(text)
    fun isBusinessSender(sender: String): Boolean = BUSINESS.matches(sender.trim())

    /**
     * What to do with one notification. [defaultSms] is the phone's default
     * SMS app (Telephony.Sms.getDefaultSmsPackage), counted as a message app.
     */
    fun decide(pkg: String, sender: String?, text: String?, lang: String, defaultSms: String? = null, groupSummary: Boolean = false): Decision {
        if (pkg !in APPS && pkg != defaultSms) return Decision.Quiet(Skip.NOT_A_MESSAGE_APP)
        if (groupSummary) return Decision.Quiet(Skip.GROUP_SUMMARY)
        val body = text?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        val who = sender?.trim().orEmpty()
        if (body.isEmpty()) return Decision.Quiet(Skip.EMPTY)
        if (isBusinessSender(who)) return Decision.Quiet(Skip.BUSINESS_SENDER)
        // The sender's name is spoken too, so it is checked as well ("HDFC Bank", "OTP service").
        if (isCodeOrPassword(body) || isCodeOrPassword(who)) return Decision.Quiet(Skip.CODE_OR_PASSWORD)
        if (isMoney(body) || isMoney(who)) return Decision.Quiet(Skip.MONEY)
        return Decision.Read(line(who.ifEmpty { null }, body))
    }

    /** "<sender> says: <text>" in each language; links become "a link", long text is cut. */
    fun line(sender: String?, body: String): Words {
        fun clean(link: String): String {
            val t = URL.replace(body) { link }
            return if (t.length > MAX_CHARS) t.take(MAX_CHARS).substringBeforeLast(' ') + "…" else t
        }
        val en = clean("a link"); val hi = clean("एक लिंक"); val te = clean("ఒక లింక్")
        return if (sender == null) Words("New message: $en", "नया संदेश: $hi", "కొత్త సందేశం: $te")            // needs native check
        else Words("$sender says: $en", "$sender का संदेश: $hi", "$sender నుంచి సందేశం: $te")                   // needs native check
    }

    /**
     * Not the time to read aloud: on a call, with the phone on silent or
     * vibrate, or with Do Not Disturb on. A message that comes then is not
     * saved to read later either (it would be read at a surprising moment).
     */
    fun quietTime(ringerNormal: Boolean, inCall: Boolean, dndOn: Boolean): Boolean = !ringerNormal || inCall || dndOn

    /** Said once when the person turns reading on. */
    val TURNED_ON = Words(
        "I'll read new WhatsApp and SMS messages aloud. I never read codes, passwords or bank messages. Say stop to stop me.",
        "मैं नए WhatsApp और SMS संदेश पढ़कर सुनाऊँगा। कोड, पासवर्ड या बैंक के संदेश कभी नहीं पढ़ूँगा। रोकने के लिए 'रुको' कहिए।",   // needs native check
        "కొత్త WhatsApp, SMS సందేశాలు చదివి వినిపిస్తాను. కోడ్‌లు, పాస్‌వర్డ్‌లు, బ్యాంక్ సందేశాలు ఎప్పుడూ చదవను. ఆపాలంటే 'ఆపు' అనండి.") // needs native check
}

/**
 * The queue of lines waiting to be read: at most [max], oldest dropped first,
 * the same line not twice in a row (WhatsApp posts one message more than once),
 * and [clear] for Stop.
 */
class ReadQueue(private val max: Int = 5) {
    private val q = ArrayDeque<Pair<String, Words>>()
    private var lastKey: String? = null

    val size get() = q.size

    /** [key]: the notification key and text, to drop repeats. False when dropped as a repeat. */
    fun offer(key: String, line: Words): Boolean {
        if (key == lastKey || q.any { it.first == key }) return false
        if (q.size >= max) q.removeFirst()
        q.addLast(key to line)
        return true
    }

    fun next(): Words? = q.removeFirstOrNull()?.let { lastKey = it.first; it.second }

    fun clear() = q.clear()
}
