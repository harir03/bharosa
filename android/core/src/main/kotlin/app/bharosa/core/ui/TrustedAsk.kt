package app.bharosa.core.ui

import app.bharosa.core.flow.Words

/**
 * Asking a trusted person about a message or photo. Bharosa only prepares the
 * message in WhatsApp or SMS; the person presses Send themselves.
 */
object TrustedAsk {
    /** RECORDING: a shared voice note, call recording or video (20 Dec). */
    enum class About { SCAM, AI_PHOTO, RECORDING }

    /** "Ask Ravi (son)", the primary button; "Ask Ravi" with no relation. */
    fun buttonLabel(name: String, relation: String?, langTag: String): String {
        val who = if (relation.isNullOrBlank()) name else "$name ($relation)"
        return ScreenWords.ASK_NAMED.get(langTag).format(who)
    }

    /**
     * What the trusted person gets, in [langTag] (the elder's language, which their
     * family reads too). It goes from the elder's own phone, so it speaks as "I".
     */
    fun message(about: About, langTag: String): String = when (about) {
        About.SCAM -> Words(
            "I got this message. Bharosa thinks it may be a scam. Is it real? Please reply Safe or Scam.",
            "मुझे यह मैसेज मिला। भरोसा को लगता है यह धोखा हो सकता है। क्या यह असली है? कृपया सही या धोखा लिखकर बताइए।",          // needs native check
            "నాకు ఈ మెసేజ్ వచ్చింది. ఇది మోసం కావచ్చని భరోసా అనుకుంటోంది. ఇది నిజమేనా? సరైనది లేదా మోసం అని జవాబు ఇవ్వండి.")  // needs native check
        About.AI_PHOTO -> Words(
            "I saw this photo. Bharosa thinks it may be made by AI. Is it real?",
            "मैंने यह फ़ोटो देखी। भरोसा को लगता है यह AI से बनी हो सकती है। क्या यह असली है?",                                   // needs native check
            "నేను ఈ ఫోటో చూశాను. ఇది AI తో చేసింది కావచ్చని భరోసా అనుకుంటోంది. ఇది నిజమేనా?")                                // needs native check
        About.RECORDING -> Words(
            "I got this recording. " + app.bharosa.core.trusted.TrustedMessage.RECORDING_ASK.en,
            "मुझे यह रिकॉर्डिंग मिली है। " + app.bharosa.core.trusted.TrustedMessage.RECORDING_ASK.hi,                          // needs native check
            "నాకు ఈ రికార్డింగ్ వచ్చింది. " + app.bharosa.core.trusted.TrustedMessage.RECORDING_ASK.te)                      // needs native check
    }.get(langTag)
}
