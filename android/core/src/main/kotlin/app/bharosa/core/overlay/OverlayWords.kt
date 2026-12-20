package app.bharosa.core.overlay

import app.bharosa.core.fix.Tri

/**
 * Every new line on the overlays of draft 4, in English, Hindi and Telugu.
 * English is the default. Hindi and Telugu lines need a native check.
 * Labels are shown in capitals on the cards (mono labels and buttons); the
 * Hindi and Telugu scripts have no capitals and stay as written.
 */
object OverlayWords {
    private fun t(en: String, hi: String, te: String) = Tri(en, hi, te)

    // Buttons (short, so they fit a third of the caption box).                         // needs native check (hi, te)
    val AGAIN = t("Again", "फिर से", "మళ్ళీ")
    val SKIP = t("Skip", "छोड़ें", "వదిలేయి")
    val STOP = t("Stop", "रोकें", "ఆపు")
    val DO_IT = t("Do it", "करो", "చెయ్యి")
    val NEXT = t("Next", "आगे", "తర్వాత")
    val CLOSE = t("Close", "बंद करें", "మూసేయి")
    val SOMEONE_ELSE = t("Someone else", "कोई और", "ఇంకొకరు")
    val BLOCK = t("Block", "ब्लॉक", "బ్లాక్")
    val READ_TO_ME = t("Read it to me", "पढ़कर सुनाओ", "చదివి వినిపించు")
    val YES_SEND = t("Yes, send", "हाँ, भेजें", "అవును, పంపు")
    val NO = t("No", "नहीं", "వద్దు")
    val BLOCK_NUMBER = t("Block this number", "यह नंबर ब्लॉक करें", "ఈ నంబర్ బ్లాక్ చేయి")
    /** %s: the trusted person's name, with the relation in brackets when known. */
    val ASK = t("Ask %s", "%s से पूछो", "%sని అడుగు")
    val ASK_SOMEONE = t("Ask someone you trust", "किसी भरोसेमंद से पूछो", "నమ్మకమైన వారిని అడుగు")
    val CALL = t("Call %s", "%s को फ़ोन करें", "%sకి ఫోన్ చేయి")

    // Mono labels over the words.
    val STEP_OF = t("Step %1\$d of %2\$d", "चरण %1\$d / %2\$d", "అడుగు %1\$d / %2\$d")
    val STEP = t("Step %d", "चरण %d", "అడుగు %d")
    val N_OF = t("%1\$d of %2\$d", "%2\$d में %1\$d", "%2\$dలో %1\$d")
    val READING = t("Reading this screen", "स्क्रीन पढ़ रहा हूँ", "స్క్రీన్ చదువుతున్నాను")
    val LISTENING = t("Listening", "सुन रहा हूँ", "వింటున్నాను")
    val SCAM_CHECK = t("Scam check", "धोखे की जाँच", "మోసం తనిఖీ")
    val PHOTO_CHECK = t("Photo check", "फ़ोटो की जाँच", "ఫోటో తనిఖీ")
    val SCREEN_CHECK = t("Screen check", "स्क्रीन की जाँच", "స్క్రీన్ తనిఖీ")
    /** The eyebrow over "Send Ravi this screen?": "Ask" then the person in blue. */
    val ASK_EYEBROW = t("Ask", "पूछें", "అడగండి")
    /** %1: the name; %2: the time the message was opened for them. */
    val SENT_TO = t("Sent to %1\$s · %2\$s", "%1\$s को भेजा · %2\$s", "%1\$sకి పంపారు · %2\$s")
    /** %s: the name with the relation. */
    val REPLIED = t("%s replied", "%s का जवाब", "%s జవాబు")

    // Verdict headlines.
    val LOOKS_SCAM = t("Looks like a scam", "धोखा लगता है", "మోసంలా ఉంది")
    val BE_CAREFUL = t("Be careful", "सावधान रहिए", "జాగ్రత్త")
    val NO_SIGNS = t("No usual warning signs", "आम ख़तरे के निशान नहीं", "మామూలు హెచ్చరికలు లేవు")
    val LIKELY_AI = t("Likely made by AI", "शायद AI से बनी", "AI తో చేసినట్టుంది")
    val NOTHING_AI = t("Nothing points to AI", "AI का कोई निशान नहीं", "AI గుర్తు ఏదీ లేదు")
    val CANT_TELL = t("Can't tell from the screen", "स्क्रीन से पता नहीं चलता", "స్క్రీన్ నుంచి చెప్పలేను")
    val NOT_CHECKED = t("Couldn't check this screen", "यह स्क्रीन नहीं जाँच सका", "ఈ స్క్రీన్ చూడలేకపోయాను")
    /** %s: the trusted person's first name. */
    val SAYS_SCAM = t("%s says: scam", "%s: धोखा है", "%s: మోసం")
    val SAYS_SAFE = t("%s says: safe", "%s: सही है", "%s: సరైనదే")

    // Lines.
    val DONT_PAY = t("Don't pay, don't tap the link, don't share any code.",
        "पैसे न भेजें, लिंक न दबाएँ, कोई कोड न बताएँ।",
        "డబ్బు పంపకండి, లింక్ నొక్కకండి, ఏ కోడ్ చెప్పకండి.")
    val NOT_SURE = t("Not sure? Ask someone you trust.", "पक्का नहीं? किसी भरोसेमंद से पूछिए।", "అనుమానమా? నమ్మకమైన వారిని అడగండి.")
    val SEND_HEAD = t("Send %s this screen?", "%s को यह स्क्रीन भेजें?", "%sకి ఈ స్క్రీన్ పంపాలా?")
    val SCREEN_PICTURE = t("Screen picture", "स्क्रीन की तस्वीर", "స్క్రీన్ ఫోటో")
    val SCREEN_WORDS = t("Words on the screen", "स्क्रीन के शब्द", "స్క్రీన్‌లోని మాటలు")
    /** %s: the question the person asked, in quotes. */
    val WITH_QUESTION = t("With your question: \u201C%s\u201D Codes and numbers are hidden.",
        "आपके सवाल के साथ: \u201C%s\u201D कोड और नंबर छिपे रहेंगे।",
        "మీ ప్రశ్నతో పాటు: \u201C%s\u201D కోడ్‌లు, నంబర్లు దాచబడతాయి.")
    val CODES_HIDDEN = t("Codes and numbers are hidden.", "कोड और नंबर छिपे रहेंगे।", "కోడ్‌లు, నంబర్లు దాచబడతాయి.")
    val YOU_PRESS_SEND = t("It opens in WhatsApp or messages. You press Send.",
        "यह WhatsApp या मैसेज में खुलेगा। भेजें आप दबाइए।",
        "ఇది WhatsApp లేదా మెసేజ్‌లో తెరుచుకుంటుంది. పంపు మీరే నొక్కండి.")
    val HOW_TO_BLOCK = t("To block it: open the chat, tap the name or number at the top, then Block or Report. I don't press it for you.",
        "ब्लॉक करने के लिए: चैट खोलिए, ऊपर नाम या नंबर दबाइए, फिर ब्लॉक या रिपोर्ट। मैं इसे खुद नहीं दबाता।",
        "బ్లాక్ చేయడానికి: చాట్ తెరిచి, పైన పేరు లేదా నంబర్ నొక్కి, బ్లాక్ లేదా రిపోర్ట్ నొక్కండి. నేను దాన్ని నొక్కను.")
    val ASK_ME = t("Ask me about this", "इसके बारे में पूछिए", "దీని గురించి అడగండి")
    val OPEN_BHAROSA = t("Open Bharosa", "भरोसा खोलें", "భరోసా తెరువు")
    val STOPPED = t("Stopped.", "रोक दिया।", "ఆపేశాను.")
}

/** Upper case for the Latin labels; Devanagari and Telugu have no capitals and are left as they are. */
fun caps(s: String): String = s.uppercase()
