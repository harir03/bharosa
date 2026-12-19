package app.bharosa.core.explain

import app.bharosa.core.fix.Tri

/**
 * "What is this screen?", "explain this", "ये क्या है?", "ఇది ఏమిటి?":
 * the person wants Bharosa to point at the screen in front and say what
 * its buttons are. [wantsCamera]: they want Bharosa to look through the
 * camera at a thing and say how to use it.
 *
 * Only reading and pointing: an explain request never presses anything.
 * Hindi and Telugu phrases (and the romanised ones) need a native check.
 */
object ExplainWords {
    private val SCREEN_EN = listOf(
        "what is this screen", "what's this screen", "whats this screen", "what is on the screen", "what's on the screen",
        "whats on the screen", "what is on my screen", "what's on my screen", "what is this page", "what's this page",
        "what is this app", "what's this app", "explain this", "explain the screen", "explain my screen", "explain this screen",
        "explain this page", "explain this app", "explain it", "what am i looking at", "what does this screen do",
        "tell me about this screen", "show me the buttons", "what are these buttons", "what is this", "what's this", "whats this",
    )
    private val SCREEN_HI_ROMAN = listOf(
        "ye kya hai", "yeh kya hai", "ya kya hai", "yah kya hai", "screen pe kya hai", "screen par kya hai", "samjhao", "samjhaiye",
        "samjha do", "ye screen kya hai", "is screen ko samjhao", "ye kya dikh raha hai",
    )
    private val SCREEN_HI = listOf(   // needs native check
        "ये क्या है", "यह क्या है", "स्क्रीन पर क्या है", "स्क्रीन पे क्या है", "समझाओ", "समझाइए", "समझा दो", "ये स्क्रीन क्या है",
        "यह स्क्रीन क्या है", "ये क्या दिख रहा है",
    )
    private val SCREEN_TE_ROMAN = listOf(
        "idi emiti", "idi enti", "idhi emiti", "idhi enti", "identi", "idhenti", "vivarinchu", "vivarinchandi", "screen meeda emundi",
        "screen lo emundi", "ee screen emiti",
    )
    private val SCREEN_TE = listOf(   // needs native check
        "ఇది ఏమిటి", "ఇది ఏంటి", "ఇదేంటి", "ఇదేమిటి", "వివరించు", "వివరించండి", "స్క్రీన్ మీద ఏముంది", "స్క్రీన్‌లో ఏముంది",
        "ఈ స్క్రీన్ ఏమిటి",
    )

    /** Asks that point at the camera, checked before [wants] ("what is this thing" with the camera). */
    private val CAMERA_EN = listOf(
        "look at this", "look through the camera", "use the camera", "open the camera and tell", "point the camera",
        "camera explain", "explain with the camera", "what is this thing", "what's this thing", "how do i use this thing",
        "how does this thing work",
    )
    private val CAMERA_HI_ROMAN = listOf("camera se dekho", "camera se batao", "ise dekho", "isko dekho", "ye cheez kya hai", "dekho ye kya hai")
    private val CAMERA_HI = listOf("कैमरे से देखो", "कैमरा से देखो", "कैमरे से बताओ", "इसे देखो", "इसको देखो", "ये चीज़ क्या है", "देखो ये क्या है")   // needs native check
    private val CAMERA_TE_ROMAN = listOf("camera tho chudu", "camera lo chudu", "idi chudu", "ee vastuvu emiti")
    private val CAMERA_TE = listOf("కెమెరాతో చూడు", "కెమెరాలో చూడు", "ఇది చూడు", "ఈ వస్తువు ఏమిటి", "దీన్ని చూడు")   // needs native check

    /** Do-requests that only start like a question ("what is this app's battery use") are still a screen ask; these are not. */
    private val NOT_SCREEN = listOf("what is this number", "what is the time", "what's the time", "what is this song")

    fun wants(text: String): Boolean {
        val t = norm(text)
        if (t.isEmpty() || NOT_SCREEN.any { has(t, it) } || wantsCamera(text)) return false
        return (SCREEN_EN + SCREEN_HI_ROMAN + SCREEN_TE_ROMAN).any { has(t, it) } || (SCREEN_HI + SCREEN_TE).any { it in t }
    }

    fun wantsCamera(text: String): Boolean {
        val t = norm(text)
        if (t.isEmpty()) return false
        val camera = CAMERA_WORDS.any { it in t }
        // "look at this screen" is about the screen; "open the camera" alone is an app to open.
        if (!camera && SCREEN_WORDS.any { it in t }) return false
        if (camera && (QUESTION_ROMAN.any { has(t, it) } || QUESTION_INDIC.any { it in t })) return true
        return (CAMERA_EN + CAMERA_HI_ROMAN + CAMERA_TE_ROMAN).any { has(t, it) } || (CAMERA_HI + CAMERA_TE).any { it in t }
    }

    private val CAMERA_WORDS = listOf("camera", "कैमरा", "कैमरे", "కెమెరా")
    private val SCREEN_WORDS = listOf("screen", "page", "app", "स्क्रीन", "पेज", "ऐप", "స్క్రీన్", "పేజీ", "యాప్")
    private val QUESTION_ROMAN = listOf("what", "how", "explain", "tell", "kya", "kaise", "batao", "emiti", "enti", "ela")
    private val QUESTION_INDIC = listOf("क्या", "कैसे", "बताओ", "ఏమిటి", "ఏంటి", "ఎలా")   // needs native check

    private fun has(t: String, phrase: String) = Regex("(?<![\\p{L}])" + Regex.escape(phrase) + "(?![\\p{L}])").containsMatchIn(t)

    private fun norm(s: String) = s.lowercase().replace('’', '\'').replace(Regex("[.!?।,]"), " ").trim().replace(Regex("\\s+"), " ")

    // ---- what Bharosa says around a tour (Hindi and Telugu need a native check) ----

    val PRIVATE = Tri(
        "This page is private (a password, OTP, PIN or card). I won't read it out. The rest is yours.",
        "यह पेज निजी है (पासवर्ड, ओटीपी, पिन या कार्ड)। मैं इसे नहीं पढ़ूँगा। आगे आप देखिए।",            // needs native check
        "ఈ పేజీ ప్రైవేట్ (పాస్‌వర్డ్, ఓటీపీ, పిన్ లేదా కార్డ్). నేను దీన్ని చదవను. మిగతాది మీరు చూడండి.",  // needs native check
    )
    val MONEY_APP = Tri(
        "This is a payment or bank app. I don't read inside it; the screen is yours.",
        "यह भुगतान या बैंक का ऐप है। मैं इसके अंदर नहीं पढ़ता; स्क्रीन आपकी है।",                // needs native check
        "ఇది చెల్లింపు లేదా బ్యాంక్ యాప్. నేను దీని లోపల చదవను; స్క్రీన్ మీది.",                  // needs native check
    )
    val LOCKED = Tri(
        "The phone is locked. Unlock it, open the app, then ask me again.",
        "फ़ोन लॉक है। इसे खोलिए, ऐप खोलिए, फिर मुझसे पूछिए।",                                       // needs native check
        "ఫోన్ లాక్ అయి ఉంది. అన్‌లాక్ చేసి, యాప్ తెరిచి, మళ్ళీ అడగండి.",                            // needs native check
    )
    val SYSTEM_SCREEN = Tri(
        "This is a system screen that I may not read.",
        "यह सिस्टम की स्क्रीन है, इसे मैं नहीं पढ़ सकता।",                                           // needs native check
        "ఇది సిస్టమ్ స్క్రీన్, దీన్ని నేను చదవలేను.",                                                // needs native check
    )
    val NO_APP = Tri(
        "Open the app you want me to explain, tap my floating mic, and ask again.",
        "जिस ऐप को समझना है उसे खोलिए, मेरा तैरता माइक दबाइए, और फिर पूछिए।",                        // needs native check
        "మీకు వివరించాల్సిన యాప్ తెరిచి, నా తేలే మైక్ నొక్కి, మళ్ళీ అడగండి.",                        // needs native check
    )
    val NO_BUTTONS = Tri(
        "I can't find any buttons to show on this screen.",
        "इस स्क्रीन पर दिखाने लायक कोई बटन नहीं मिला।",                                               // needs native check
        "ఈ స్క్రీన్‌పై చూపించడానికి బటన్లు కనిపించలేదు.",                                             // needs native check
    )
    val READING = Tri("Reading the screen…", "स्क्रीन पढ़ रहा हूँ…", "స్క్రీన్ చదువుతున్నాను…")    // needs native check (hi, te)
    val DONE = Tri(
        "That's all on this screen. Ask me again any time.",
        "इस स्क्रीन पर इतना ही। कभी भी फिर पूछिए।",                                                    // needs native check
        "ఈ స్క్రీన్‌పై ఇంతే. ఎప్పుడైనా మళ్ళీ అడగండి.",                                                 // needs native check
    )
    val NOT_BACK = Tri(
        "I couldn't bring that app back to the front. Open it, tap my floating mic, and ask again.",
        "वह ऐप सामने नहीं आया। उसे खोलिए, मेरा तैरता माइक दबाइए, और फिर पूछिए।",                    // needs native check
        "ఆ యాప్ ముందుకు రాలేదు. దాన్ని తెరిచి, నా తేలే మైక్ నొక్కి, మళ్ళీ అడగండి.",                // needs native check
    )

    /** The local tour's lines, with %s for the button's words or the app's name. */
    val BUTTON = Tri("This button says '%s'.", "इस बटन पर लिखा है '%s'।", "ఈ బటన్ మీద '%s' అని ఉంది.")   // needs native check (hi, te)
    val BUTTON_ON = Tri("This button says '%s'. It is on now.", "इस बटन पर लिखा है '%s'। यह अभी चालू है।", "ఈ బటన్ మీద '%s' అని ఉంది. ఇది ఇప్పుడు ఆన్‌లో ఉంది.")   // needs native check (hi, te)
    val APP_INTRO = Tri("This is %s. I'll show you its buttons one by one.", "यह %s है। मैं इसके बटन एक-एक करके दिखाता हूँ।", "ఇది %s. దీని బటన్లు ఒక్కొక్కటిగా చూపిస్తాను.")   // needs native check (hi, te)
    val SCREEN_INTRO = Tri("I'll show you the buttons on this screen one by one.", "मैं इस स्क्रीन के बटन एक-एक करके दिखाता हूँ।", "ఈ స్క్రీన్ బటన్లు ఒక్కొక్కటిగా చూపిస్తాను.")   // needs native check (hi, te)
}
