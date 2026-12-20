package app.bharosa.core.setup

import app.bharosa.core.fix.Tri

/**
 * Every line the cursor-guided onboarding shows or says, in English, Hindi
 * and Telugu. The Hindi and Telugu lines need a native check, like the rest
 * of the app's Indic text.
 */
object PlanWords {

    fun counter(s: PlanStep): Tri = Tri(
        "Step ${s.number} of ${OnboardingPlan.TOTAL}",
        "चरण ${s.number} / ${OnboardingPlan.TOTAL}",      // needs native check
        "దశ ${s.number} / ${OnboardingPlan.TOTAL}",       // needs native check
    )

    // ---- buttons -------------------------------------------------------------------
    val ALLOW = Tri("Allow", "अनुमति दें", "అనుమతించు")                                   // needs native check
    val OPEN_SETTING = Tri("Open the setting", "सेटिंग खोलें", "సెట్టింగ్ తెరవండి")         // needs native check
    val OPEN_APP_INFO = Tri("Open App info", "ऐप की जानकारी खोलें", "యాప్ సమాచారం తెరవండి") // needs native check
    val NEXT = Tri("Next", "आगे", "తర్వాత")                                               // needs native check
    val AGAIN = Tri("Again", "फिर से", "మళ్ళీ")                                            // needs native check
    val SKIP = Tri("Skip", "छोड़ें", "వదిలేయండి")                                           // needs native check
    val BACK = Tri("Back", "पीछे", "వెనక్కి")                                               // needs native check
    val DOWNLOAD_ALL = Tri("Download everything", "सब डाउनलोड करें", "అన్నీ డౌన్‌లోడ్ చేయండి") // needs native check
    val START = Tri("Start", "शुरू करें", "ప్రారంభించు")                                    // needs native check

    // ---- per step --------------------------------------------------------------------

    fun permName(p: Perm): Tri = when (p) {
        Perm.ACCESSIBILITY -> Tri("Accessibility", "सुलभता", "యాక్సెసిబిలిటీ")                              // needs native check
        Perm.MIC -> Tri("Microphone", "माइक्रोफ़ोन", "మైక్రోఫోన్")
        Perm.NOTIFICATIONS -> Tri("Notifications", "सूचनाएं", "నోటిఫికేషన్‌లు")                                // needs native check
        Perm.CALENDAR -> Tri("Calendar", "कैलेंडर", "క్యాలెండర్")
        Perm.CONTACTS -> Tri("Contacts", "संपर्क", "కాంటాక్ట్‌లు")                                          // needs native check
        Perm.DND -> Tri("Do Not Disturb access", "डू नॉट डिस्टर्ब की अनुमति", "డూ నాట్ డిస్టర్బ్ అనుమతి")      // needs native check
        Perm.WRITE_SETTINGS -> Tri("Modify system settings", "सिस्टम सेटिंग बदलने की अनुमति", "సిస్టమ్ సెట్టింగ్‌లు మార్చే అనుమతి") // needs native check
        Perm.NOTIFICATION_LISTENER -> Tri("Notification access", "सूचना ऐक्सेस", "నోటిఫికేషన్ యాక్సెస్")      // needs native check
        Perm.OVERLAY -> Tri("Display over other apps", "दूसरे ऐप्स के ऊपर दिखाना", "ఇతర యాప్‌ల పైన చూపడం")      // needs native check
        Perm.BATTERY -> Tri("Battery: unrestricted", "बैटरी: बिना रोक", "బ్యాటరీ: పరిమితి లేకుండా")             // needs native check
    }

    fun stepOf(p: Perm): PlanStep = PlanStep.entries.first { it.perm == p }

    fun title(s: PlanStep): Tri = s.perm?.let(::permName) ?: when (s) {
        PlanStep.LANGUAGE -> Tri("Choose your language", "अपनी भाषा चुनें", "మీ భాష ఎంచుకోండి")                // needs native check
        PlanStep.DOWNLOADS -> Tri("Get everything ready", "सब कुछ तैयार करें", "అన్నీ సిద్ధం చేద్దాం")          // needs native check
        PlanStep.TRUSTED_PEOPLE -> Tri("People you trust", "भरोसेमंद लोग", "నమ్మకమైన వ్యక్తులు")                // needs native check
        else -> Tri("Ready", "तैयार", "సిద్ధం")                                                             // needs native check
    }

    fun why(s: PlanStep): Tri = when (s) {
        PlanStep.LANGUAGE -> Tri("Bharosa will speak and listen in this language.",
            "भरोसा इसी भाषा में बोलेगा और सुनेगा।", "భరోసా ఈ భాషలోనే మాట్లాడుతుంది, వింటుంది.")                     // needs native check
        PlanStep.ACCESSIBILITY -> Tri("So Bharosa can see the screen and show you with a pointer where to tap. It presses a switch only after you say yes.",
            "ताकि भरोसा स्क्रीन देख सके और पॉइंटर से दिखा सके कि कहाँ दबाना है। आपके हाँ कहने पर ही यह कोई स्विच दबाता है।", // needs native check
            "భరోసా స్క్రీన్ చూసి, ఎక్కడ నొక్కాలో పాయింటర్‌తో చూపడానికి. మీరు సరే అంటేనే స్విచ్ నొక్కుతుంది.")      // needs native check
        PlanStep.MIC -> Tri("So Bharosa can hear you. It also opens by itself for a moment to hear your yes.",
            "ताकि भरोसा आपकी बात सुन सके। आपका हाँ सुनने के लिए यह थोड़ी देर अपने आप भी खुलता है।",               // needs native check
            "భరోసా మీ మాట వినడానికి. మీ సరే వినడానికి కాసేపు తనంతట తానే కూడా తెరుచుకుంటుంది.")                     // needs native check
        PlanStep.NOTIFICATIONS -> Tri("So Bharosa can remind you, for example about a medicine.",
            "ताकि भरोसा आपको याद दिला सके, जैसे दवा के बारे में।", "భరోసా మీకు గుర్తు చేయడానికి, ఉదాహరణకు మందుల గురించి.") // needs native check
        PlanStep.CALENDAR -> Tri("So Bharosa can check that a visit you added was saved. It only reads.",
            "ताकि भरोसा देख सके कि आपकी जोड़ी मुलाक़ात सेव हुई। यह सिर्फ़ पढ़ता है।",                                  // needs native check
            "మీరు చేర్చిన అపాయింట్‌మెంట్ సేవ్ అయిందో భరోసా చూడడానికి. ఇది చదువుతుంది మాత్రమే.")                    // needs native check
        PlanStep.CONTACTS -> Tri("So Bharosa can find a name you say, like your son or daughter. It only reads.",
            "ताकि आप जो नाम बोलें, जैसे बेटा या बेटी, भरोसा उसे ढूँढ सके। यह सिर्फ़ पढ़ता है।",                          // needs native check
            "మీరు చెప్పే పేరు, మీ అబ్బాయి లేదా అమ్మాయి లాంటివి, భరోసా వెతకడానికి. ఇది చదువుతుంది మాత్రమే.")           // needs native check
        PlanStep.DND -> Tri("So Bharosa can turn off Do Not Disturb when calls or messages stop coming.",
            "ताकि कॉल या मैसेज न आएँ तो भरोसा 'डू नॉट डिस्टर्ब' बंद कर सके।",                                       // needs native check
            "కాల్స్ లేదా మెసేజులు రాకపోతే భరోసా 'డూ నాట్ డిస్టర్బ్' ఆఫ్ చేయడానికి.")                                // needs native check
        PlanStep.WRITE_SETTINGS -> Tri("So Bharosa can make the letters bigger and the screen brighter when you ask.",
            "ताकि आपके कहने पर भरोसा अक्षर बड़े और स्क्रीन ज़्यादा रोशन कर सके।",                                  // needs native check
            "మీరు అడిగినప్పుడు భరోసా అక్షరాలు పెద్దవి, స్క్రీన్ ప్రకాశవంతంగా చేయడానికి.")                             // needs native check
        PlanStep.NOTIFICATION_LISTENER -> Tri("So Bharosa can read new messages and notifications aloud to you.",
            "ताकि भरोसा नए मैसेज और सूचनाएं पढ़कर सुना सके।", "భరోసా కొత్త మెసేజులు, నోటిఫికేషన్‌లు చదివి వినిపించడానికి.") // needs native check
        PlanStep.OVERLAY -> Tri("So Bharosa's pointer and words can show on top of other apps.",
            "ताकि भरोसा का पॉइंटर और शब्द दूसरे ऐप्स के ऊपर दिख सकें।", "భరోసా పాయింటర్, మాటలు ఇతర యాప్‌ల పైన కనిపించడానికి.") // needs native check
        PlanStep.BATTERY -> Tri("So the phone does not stop Bharosa to save battery, and reminders come on time.",
            "ताकि बैटरी बचाने के लिए फ़ोन भरोसा को न रोके और याद दिलाना समय पर हो।",                                  // needs native check
            "బ్యాటరీ ఆదా కోసం ఫోన్ భరోసాను ఆపకుండా, గుర్తు చేయడం సమయానికి జరగడానికి.")                               // needs native check
        PlanStep.DOWNLOADS -> Tri("The languages, the voices and the AI, so nothing is missing later. The phone downloads them itself.",
            "भाषाएँ, आवाज़ें और AI, ताकि बाद में कुछ कम न रहे। फ़ोन इन्हें खुद डाउनलोड करता है।",                            // needs native check
            "భాషలు, గొంతులు, AI, తర్వాత ఏదీ తక్కువ కాకుండా. ఫోన్ వీటిని తనే డౌన్‌లోడ్ చేస్తుంది.")                         // needs native check
        PlanStep.TRUSTED_PEOPLE -> Tri("Someone Bharosa can suggest you call when something looks wrong.",
            "कोई ऐसा व्यक्ति जिसे कुछ गड़बड़ लगने पर फ़ोन करने का सुझाव भरोसा दे।",                                    // needs native check
            "ఏదైనా తేడాగా ఉంటే ఫోన్ చేయమని భరోసా సూచించే వ్యక్తి.")                                                   // needs native check
        PlanStep.SUMMARY -> Tri("You can change any of these later from the menu.",
            "इनमें से कुछ भी बाद में मेन्यू से बदल सकते हैं।", "వీటిలో ఏదైనా తర్వాత మెనూ నుంచి మార్చవచ్చు.")              // needs native check
    }

    /** Said in the dialog, beside the pointer on Allow. */
    fun dialogSay(p: Perm): Tri = when (p) {
        Perm.MIC -> Tri("Tap 'While using the app'.", "'ऐप का इस्तेमाल करते समय' दबाइए।", "'యాప్‌ను ఉపయోగిస్తున్నప్పుడు' నొక్కండి.") // needs native check
        else -> Tri("Tap 'Allow'.", "'अनुमति दें' दबाइए।", "'అనుమతించు' నొక్కండి.")                              // needs native check
    }

    /** The line under the title while the step waits, and what is said when the page opens. */
    fun instruction(s: PlanStep, cursor: Boolean, details: Boolean, appName: String): Tri = when (s.kind) {
        PlanKind.ACCESS_FIRST -> accessGo(details, appName)
        PlanKind.DIALOG -> Tri("Tap ${ALLOW.en} below. Android will ask; ${dialogSay(s.perm!!).en}",
            "नीचे '${ALLOW.hi}' दबाइए। Android पूछेगा; ${dialogSay(s.perm).hi}",                                  // needs native check
            "కింద '${ALLOW.te}' నొక్కండి. Android అడుగుతుంది; ${dialogSay(s.perm).te}")                         // needs native check
        PlanKind.SETTINGS_PAGE -> if (cursor) Tri("I will open the page and point at what to tap.",
            "मैं पेज खोलूँगा और दिखाऊँगा कि कहाँ दबाना है।", "నేను పేజీ తెరిచి ఎక్కడ నొక్కాలో చూపిస్తాను.")                   // needs native check
            else pageSteps(s, appName)
        PlanKind.DOWNLOADS -> Tri("Tap ${DOWNLOAD_ALL.en}. You can keep using the phone meanwhile.",
            "'${DOWNLOAD_ALL.hi}' दबाइए। इस बीच फ़ोन इस्तेमाल करते रहिए।",                                         // needs native check
            "'${DOWNLOAD_ALL.te}' నొక్కండి. ఈలోగా ఫోన్ వాడుకోవచ్చు.")                                            // needs native check
        PlanKind.PLACEHOLDER -> Tri("This comes in a later version. Tap Next.", "यह अगले संस्करण में आएगा। आगे दबाइए।",  // needs native check
            "ఇది తర్వాతి వెర్షన్‌లో వస్తుంది. తర్వాత నొక్కండి.")                                                     // needs native check
        PlanKind.CHOICE -> Tri("Tap your language.", "अपनी भाषा दबाइए।", "మీ భాష నొక్కండి.")                       // needs native check
        PlanKind.FINISH -> why(s)
    }

    /** With no cursor yet: the path in words, said before the page opens. */
    private fun pageSteps(s: PlanStep, appName: String): Tri = when (s) {
        PlanStep.DND, PlanStep.OVERLAY, PlanStep.NOTIFICATION_LISTENER -> Tri(
            "On the next page, tap '$appName', then turn on its switch, then tap Allow if asked.",
            "अगले पेज पर '$appName' दबाइए, फिर उसका स्विच चालू कीजिए, पूछे तो 'अनुमति दें' दबाइए।",                     // needs native check
            "తర్వాతి పేజీలో '$appName' నొక్కండి, దాని స్విచ్ ఆన్ చేయండి, అడిగితే 'అనుమతించు' నొక్కండి.")                 // needs native check
        PlanStep.BATTERY -> Tri("Android will ask to let $appName run in the background. Tap Allow.",
            "Android पूछेगा कि $appName को बैकग्राउंड में चलने दें या नहीं। 'अनुमति दें' दबाइए।",                         // needs native check
            "$appName బ్యాక్‌గ్రౌండ్‌లో నడవాలా అని Android అడుగుతుంది. 'అనుమతించు' నొక్కండి.")                           // needs native check
        else -> Tri("On the next page, turn on the switch at the top, then come back.",
            "अगले पेज पर सबसे ऊपर का स्विच चालू कीजिए, फिर वापस आइए।",                                          // needs native check
            "తర్వాతి పేజీలో పైన ఉన్న స్విచ్ ఆన్ చేసి, మళ్ళీ రండి.")                                               // needs native check
    }

    /** Said when the step comes up: the title, why, and what to do. */
    fun intro(s: PlanStep, cursor: Boolean, appName: String): Tri {
        val t = title(s); val w = why(s); val i = instruction(s, cursor, details = true, appName = appName)
        if (s == PlanStep.ACCESSIBILITY) {
            val a = ACCESS_INTRO
            return Tri("${t.en}. ${w.en} ${a.en}", "${t.hi}। ${w.hi} ${a.hi}", "${t.te}. ${w.te} ${a.te}")
        }
        return Tri("${t.en}. ${w.en} ${i.en}", "${t.hi}। ${w.hi} ${i.hi}", "${t.te}. ${w.te} ${i.te}")
    }

    fun granted(s: PlanStep): Tri {
        val t = title(s)
        return Tri("${t.en}: done.", "${t.hi}: हो गया।", "${t.te}: అయిపోయింది.")   // needs native check
    }

    val NOT_YET = Tri("It is not on yet. Tap Again and I will show you, or Skip.",
        "अभी चालू नहीं हुआ। 'फिर से' दबाइए, मैं दिखाऊँगा, या 'छोड़ें' दबाइए।",                                       // needs native check
        "ఇంకా ఆన్ కాలేదు. 'మళ్ళీ' నొక్కండి, నేను చూపిస్తాను, లేదా 'వదిలేయండి' నొక్కండి.")                              // needs native check

    // ---- accessibility, before the cursor can work -------------------------------------

    private val ACCESS_INTRO = Tri("Look at the pictures. Then tap Open the setting, and I will wait here.",
        "चित्र देखिए। फिर 'सेटिंग खोलें' दबाइए, मैं यहीं इंतज़ार करूँगा।",                                          // needs native check
        "చిత్రాలు చూడండి. తర్వాత 'సెట్టింగ్ తెరవండి' నొక్కండి, నేను ఇక్కడే వేచి ఉంటాను.")                              // needs native check

    /** Said as the page opens. */
    fun accessGo(details: Boolean, appName: String): Tri = if (details) Tri(
        "On the next page, turn on 'Use $appName' at the top, then tap Allow.",
        "अगले पेज पर सबसे ऊपर 'Use $appName' चालू कीजिए, फिर 'अनुमति दें' दबाइए।",                                 // needs native check
        "తర్వాతి పేజీలో పైన 'Use $appName' ఆన్ చేసి, తర్వాత 'అనుమతించు' నొక్కండి.")                                  // needs native check
    else Tri(
        "On the next page, find '$appName' under Downloaded apps or Installed apps, tap it, turn on its switch, then tap Allow.",
        "अगले पेज पर 'डाउनलोड किए गए ऐप' या 'इंस्टॉल किए गए ऐप' में '$appName' ढूँढकर दबाइए, उसका स्विच चालू कीजिए, फिर 'अनुमति दें' दबाइए।", // needs native check
        "తర్వాతి పేజీలో 'డౌన్‌లోడ్ చేసిన యాప్‌లు' లేదా 'ఇన్‌స్టాల్ చేసిన యాప్‌లు'లో '$appName' వెతికి నొక్కండి, దాని స్విచ్ ఆన్ చేసి, 'అనుమతించు' నొక్కండి.") // needs native check

    /** The picture guide shown in Bharosa before leaving, one line per picture, numbered. */
    fun accessPicture(details: Boolean, appName: String): List<Tri> {
        val find = listOf(
            Tri("Find '$appName' under Downloaded apps or Installed apps.",
                "'डाउनलोड किए गए ऐप' या 'इंस्टॉल किए गए ऐप' में '$appName' ढूँढिए।",                                   // needs native check
                "'డౌన్‌లోడ్ చేసిన యాప్‌లు' లేదా 'ఇన్‌స్టాల్ చేసిన యాప్‌లు'లో '$appName' వెతకండి."),                          // needs native check
            Tri("Tap '$appName'.", "'$appName' दबाइए।", "'$appName' నొక్కండి."),
        )
        val turnOn = listOf(
            Tri("Turn on the switch 'Use $appName'.", "'Use $appName' स्विच चालू कीजिए।", "'Use $appName' స్విచ్ ఆన్ చేయండి."),  // needs native check
            Tri("Android asks to allow full control: tap Allow.", "Android पूरा नियंत्रण देने को पूछेगा: 'अनुमति दें' दबाइए।",   // needs native check
                "పూర్తి నియంత్రణ ఇవ్వాలా అని Android అడుగుతుంది: 'అనుమతించు' నొక్కండి."),                                   // needs native check
            Tri("Bharosa comes back by itself.", "भरोसा अपने आप वापस आ जाएगा।", "భరోసా తనంతట తానే తిరిగి వస్తుంది."),         // needs native check
        )
        return ((if (details) emptyList() else find) + turnOn).mapIndexed { i, t -> numbered(i + 1, t) }
    }

    private fun numbered(n: Int, t: Tri) = Tri("$n. ${t.en}", "$n. ${t.hi}", "$n. ${t.te}")

    /** Android 13+: a sideloaded app's switch is greyed out until "Allow restricted settings" in App info. */
    val RESTRICTED_HELP = Tri(
        "If the switch was grey, Android needs one more step: tap Open App info, tap the three dots at the top, tap 'Allow restricted settings', then come back and tap Again.",
        "अगर स्विच धुंधला था, तो एक कदम और: 'ऐप की जानकारी खोलें' दबाइए, ऊपर तीन बिंदु दबाइए, 'Allow restricted settings' दबाइए, फिर लौटकर 'फिर से' दबाइए।", // needs native check
        "స్విచ్ బూడిద రంగులో ఉంటే ఇంకో అడుగు: 'యాప్ సమాచారం తెరవండి' నొక్కండి, పైన మూడు చుక్కలు నొక్కండి, 'Allow restricted settings' నొక్కండి, తిరిగి వచ్చి 'మళ్ళీ' నొక్కండి.") // needs native check

    val RESTRICTED_GO = Tri("Tap the three dots at the top, then 'Allow restricted settings'.",
        "ऊपर तीन बिंदु दबाइए, फिर 'Allow restricted settings' दबाइए।",                                                // needs native check
        "పైన మూడు చుక్కలు నొక్కండి, తర్వాత 'Allow restricted settings' నొక్కండి.")                                     // needs native check

    // ---- downloads and the end ---------------------------------------------------------

    val DOWNLOADS_DONE = Tri("Downloads finished.", "डाउनलोड पूरे हुए।", "డౌన్‌లోడ్‌లు పూర్తయ్యాయి.")             // needs native check

    fun summaryLine(s: PlanStep, on: Boolean): Tri {
        val t = title(s)
        return if (on) Tri("✓ ${t.en}: on", "✓ ${t.hi}: चालू", "✓ ${t.te}: ఆన్")                                  // needs native check
        else Tri("○ ${t.en}: off", "○ ${t.hi}: बंद", "○ ${t.te}: ఆఫ్")                                            // needs native check
    }

    fun summarySay(missingNeeded: List<PlanStep>): Tri {
        if (missingNeeded.isEmpty()) return Tri("Everything Bharosa needs is on. Tap Start.",
            "भरोसा को जो चाहिए वह सब चालू है। 'शुरू करें' दबाइए।", "భరోసాకు కావాల్సినవన్నీ ఆన్‌లో ఉన్నాయి. 'ప్రారంభించు' నొక్కండి.") // needs native check
        val names = missingNeeded.map { title(it) }
        return Tri(
            "Still off: ${names.joinToString(", ") { it.en }}. Bharosa will tell you when it needs one. Tap Start.",
            "अभी बंद: ${names.joinToString(", ") { it.hi }}। ज़रूरत पड़ने पर भरोसा बताएगा। 'शुरू करें' दबाइए।",             // needs native check
            "ఇంకా ఆఫ్: ${names.joinToString(", ") { it.te }}. అవసరమైనప్పుడు భరోసా చెబుతుంది. 'ప్రారంభించు' నొక్కండి.")     // needs native check
    }
}
