package app.bharosa.core.flow

/**
 * Requests none of the 12 recipes fit (20 Dec, Hari: "it doesn't understand
 * what I ask, it only does the pre-built commands").
 *
 * Before this, anything outside the recipes got "I didn't understand". Now:
 * - "what can you do?" gets a fixed list of what Bharosa does (works with no model);
 * - money, bank, OTP, PIN or password questions get one fixed, safe line;
 * - anything else gets the short answer Gemma 4 E2B wrote in the same reply
 *   that named no task (GemmaPrompt "reply"), after [check].
 * The answer is only spoken. Nothing on the phone changes, so no yes is asked.
 */
object FreeAnswer {
    /** Longest answer spoken; a longer one is cut at a sentence end. */
    const val MAX_CHARS = 320

    private val MONEY_EN = listOf(
        "money", "pay", "payment", "upi", "bank", "loan", "otp", "pin", "password", "passcode", "cvv",
        "card number", "account number", "kyc", "transfer", "rupees", "rs.", "₹", "invest", "crypto", "lottery",
    )
    private val MONEY_INDIC = listOf(
        "पैसे", "पैसा", "भुगतान", "बैंक", "लोन", "ओटीपी", "पिन", "पासवर्ड", "रुपये", "खाता",
        "డబ్బు", "చెల్లింపు", "బ్యాంక్", "బ్యాంకు", "లోన్", "ఓటీపీ", "పిన్", "పాస్‌వర్డ్", "రూపాయ", "ఖాతా",
    )
    private val enWords = MONEY_EN.map { Regex("(?<![a-z])" + Regex.escape(it) + "(?![a-z])") }

    /** True when the text is about money, a bank, codes or passwords, in English, Hindi or Telugu. */
    fun aboutMoneyOrCodes(text: String): Boolean {
        val l = text.lowercase()
        return enWords.any { it.containsMatchIn(l) } || MONEY_INDIC.any { it in text }
    }

    private val LINK = Regex("(https?://|www\\.|\\b[a-z0-9-]+\\.(com|in|org|net|co|io|ly|xyz|app)\\b)", RegexOption.IGNORE_CASE)
    /** Six or more digits in a row (spaces and dashes allowed): a phone number, OTP or account number. */
    private val LONG_NUMBER = Regex("\\d(?:[\\s-]?\\d){5,}")
    private val MARKUP = Regex("[<>{}\\[\\]`*#|]")

    /**
     * The model's answer, cleaned, or null when it must not be spoken: empty,
     * a link, a long number, markup, money or code advice, or the model
     * talking about itself as a task picker.
     */
    fun check(raw: String?): String? {
        var s = raw?.replace(Regex("\\s+"), " ")?.trim() ?: return null
        if (s.length < 2) return null
        if (LINK.containsMatchIn(s) || LONG_NUMBER.containsMatchIn(s) || MARKUP.containsMatchIn(s)) return null
        if (aboutMoneyOrCodes(s)) return null
        val l = s.lowercase()
        if (listOf("none", "recipe", "json", "as an ai").any { l == it || l.startsWith("$it ") || l.contains("\"$it") }) return null
        if (s.length > MAX_CHARS) {
            val cut = s.take(MAX_CHARS)
            val end = listOf(cut.lastIndexOf(". "), cut.lastIndexOf("। "), cut.lastIndexOf("? "), cut.lastIndexOf("! ")).max()
            s = if (end > 40) cut.take(end + 1) else return null
        }
        return s
    }

    private val WHAT_CAN_EN = listOf(
        "what can you do", "what all can you do", "what do you do", "how can you help", "what can i ask", "help me", "help",
        "what are you", "who are you",
    )
    private val WHAT_CAN_INDIC = listOf(
        "तुम क्या कर सकते", "आप क्या कर सकते", "क्या कर सकते हो", "क्या कर सकते हैं", "मदद",
        "నువ్వు ఏమి చేయగలవు", "మీరు ఏమి చేయగలరు", "ఏం చేయగలవు", "ఏమి చేయగలవు", "సహాయం",
    )

    /** "What can you do?" in English, Hindi or Telugu (the whole sentence, not a word inside a request). */
    fun asksWhatCanYouDo(text: String): Boolean {
        val l = text.lowercase().replace(Regex("[?.!,।]"), " ").replace(Regex("\\s+"), " ").trim()
        if (l.isEmpty() || l.split(' ').size > 8) return false
        return WHAT_CAN_EN.any { l == it || l.startsWith("$it ") || l.endsWith(" $it") || (it.length > 6 && it in l) } ||
            WHAT_CAN_INDIC.any { it in text }
    }

    val CAN_DO = Words(
        "I can fix silent calls, missing or late messages, mobile data, small text, a dim screen and a full phone. " +
            "I can turn on the torch, raise the volume, set an alarm, add a doctor's visit, find the way, " +
            "explain what is on your screen, and check if a message looks like a scam. Just tell me in your own words.",
        "मैं बिना घंटी की कॉल, न आने वाले या देर से आने वाले मैसेज, मोबाइल डेटा, छोटे अक्षर, धुंधली स्क्रीन और भरा फ़ोन ठीक कर सकता हूँ। " +
            "टॉर्च जला सकता हूँ, आवाज़ बढ़ा सकता हूँ, अलार्म लगा सकता हूँ, डॉक्टर की तारीख जोड़ सकता हूँ, रास्ता बता सकता हूँ, " +
            "स्क्रीन पर क्या है समझा सकता हूँ, और बता सकता हूँ कि कोई मैसेज धोखा तो नहीं। अपने शब्दों में बोलिए।",      // needs native check
        "రింగ్ కాని కాల్స్, రాని లేదా ఆలస్యంగా వచ్చే మెసేజ్‌లు, మొబైల్ డేటా, చిన్న అక్షరాలు, చీకటి స్క్రీన్, నిండిన ఫోన్ సరిచేయగలను. " +
            "టార్చ్ వేయగలను, సౌండ్ పెంచగలను, అలారం పెట్టగలను, డాక్టర్ తేదీ చేర్చగలను, దారి చూపగలను, " +
            "స్క్రీన్ మీద ఏముందో చెప్పగలను, మెసేజ్ మోసమా కాదా చూడగలను. మీ మాటల్లో చెప్పండి.",                   // needs native check
    )

    val MONEY_LINE = Words(
        "I don't help with money, payments, bank details, OTPs or passwords. Please ask a family member you trust, and never share a code with a caller.",
        "मैं पैसे, भुगतान, बैंक, ओटीपी या पासवर्ड में मदद नहीं करता। किसी भरोसेमंद घरवाले से पूछिए, और फ़ोन करने वाले को कभी कोड मत बताइए।",   // needs native check
        "డబ్బు, చెల్లింపులు, బ్యాంక్, ఓటీపీ, పాస్‌వర్డ్ విషయంలో నేను సహాయం చేయను. నమ్మకమైన కుటుంబ సభ్యుడిని అడగండి, ఫోన్ చేసిన వాళ్లకు ఎప్పుడూ కోడ్ చెప్పకండి.", // needs native check
    )

    /** The model's answer, spoken as is: it already answered in the person's language. */
    fun words(answer: String) = Words(answer, answer, answer)
}
