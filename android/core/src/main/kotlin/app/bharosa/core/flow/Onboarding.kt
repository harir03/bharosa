package app.bharosa.core.flow

/**
 * The first-run steps, one per screen, in the order the person meets them.
 * The app (ui/FirstRun.kt) reads the phone and asks these functions what to
 * show and where to go next; every decision here is tested on the JVM.
 */
enum class OnboardStep(val optional: Boolean, val kind: OnboardStep.Kind) {
    LANGUAGE(false, Kind.CHOICE),
    MIC(false, Kind.ASK_IN_PLACE),
    CALENDAR(true, Kind.ASK_IN_PLACE),
    DND(false, Kind.SETTINGS_PAGE),
    WRITE_SETTINGS(false, Kind.SETTINGS_PAGE),
    ACCESSIBILITY(true, Kind.SETTINGS_PAGE),
    LANGUAGES(false, Kind.DOWNLOADS),
    START(false, Kind.FINISH);

    enum class Kind { CHOICE, ASK_IN_PLACE, SETTINGS_PAGE, DOWNLOADS, FINISH }

    /** 1-based, as shown in "Step 2 of 8". */
    val number: Int get() = ordinal + 1

    /** A permission Android grants (a dialog in place or a Settings page). */
    val isPermission: Boolean get() = kind == Kind.ASK_IN_PLACE || kind == Kind.SETTINGS_PAGE
}

/** What the one white button on a step does. */
enum class Primary { NONE, ALLOW, OPEN_SETTING, DOWNLOAD, NEXT, START }

object Onboarding {
    val STEPS: List<OnboardStep> = OnboardStep.entries
    val TOTAL: Int get() = STEPS.size
    val PERMISSIONS: List<OnboardStep> = STEPS.filter { it.isPermission }

    /**
     * Where the screen opens. The first time: the language. Reopened later
     * (from the Permissions menu, first run already done): the first
     * permission still missing, or the languages when all are allowed.
     */
    fun start(reopened: Boolean, granted: (OnboardStep) -> Boolean): OnboardStep =
        if (!reopened) OnboardStep.LANGUAGE
        else PERMISSIONS.firstOrNull { !granted(it) } ?: OnboardStep.LANGUAGES

    /** The step after [step]; START stays START. Skip and Next both go here, nothing is remembered as refused. */
    fun next(step: OnboardStep): OnboardStep = STEPS.getOrElse(step.ordinal + 1) { OnboardStep.START }

    /** The step before [step]; LANGUAGE stays LANGUAGE. */
    fun back(step: OnboardStep): OnboardStep = STEPS.getOrElse(step.ordinal - 1) { OnboardStep.LANGUAGE }

    /**
     * Called when the screen comes back (onResume, a permission result).
     * It moves on by itself only when the person pressed this step's button
     * and the permission is now granted; a step opened already allowed waits
     * for Next, so the person can read where they are.
     */
    fun advanceOnReturn(step: OnboardStep, pressed: Boolean, granted: Boolean): Boolean =
        step.isPermission && pressed && granted

    /**
     * The white button. A permission already granted shows Next. The
     * languages step shows Download while the chosen language misses
     * something the phone can fetch, else Next. [missing] matters only there.
     */
    fun primary(step: OnboardStep, granted: Boolean, missing: Boolean = false): Primary = when (step.kind) {
        OnboardStep.Kind.CHOICE -> Primary.NONE
        OnboardStep.Kind.ASK_IN_PLACE -> if (granted) Primary.NEXT else Primary.ALLOW
        OnboardStep.Kind.SETTINGS_PAGE -> if (granted) Primary.NEXT else Primary.OPEN_SETTING
        OnboardStep.Kind.DOWNLOADS -> if (missing) Primary.DOWNLOAD else Primary.NEXT
        OnboardStep.Kind.FINISH -> Primary.START
    }

    /** Skip is shown while there is something to skip: not on the language, not on Start, not once allowed. */
    fun showSkip(step: OnboardStep, granted: Boolean, missing: Boolean = false): Boolean = when (step.kind) {
        OnboardStep.Kind.CHOICE, OnboardStep.Kind.FINISH -> false
        OnboardStep.Kind.DOWNLOADS -> missing
        else -> !granted
    }

    /** Back is shown on every step but the first. */
    fun showBack(step: OnboardStep): Boolean = step != OnboardStep.LANGUAGE

    /** Permissions the person skipped that Bharosa really needs (not the optional ones), for the Start screen. */
    fun missingNeeded(granted: (OnboardStep) -> Boolean): List<OnboardStep> =
        PERMISSIONS.filter { !it.optional && !granted(it) }

    // ---- Words. Hindi and Telugu lines need a native check. ----

    fun stepOf(step: OnboardStep): Words = Words(
        "Step ${step.number} of $TOTAL",
        "चरण ${step.number} / $TOTAL",     // needs native check
        "దశ ${step.number} / $TOTAL",      // needs native check
    )

    fun label(p: Primary): Words = when (p) {
        Primary.NONE -> Words("", "", "")
        Primary.ALLOW -> Words("Allow", "अनुमति दें", "అనుమతించు")                                 // needs native check
        Primary.OPEN_SETTING -> Words("Open the setting", "सेटिंग खोलें", "సెట్టింగ్ తెరవండి")       // needs native check
        Primary.DOWNLOAD -> Words("Download", "डाउनलोड करें", "డౌన్‌లోడ్ చేయండి")                    // needs native check
        Primary.NEXT -> Words("Next", "आगे", "తర్వాత")                                             // needs native check
        Primary.START -> Words("Start", "शुरू करें", "ప్రారంభించు")                                 // needs native check
    }

    val SKIP = Words("Skip", "छोड़ें", "వదిలేయండి")            // needs native check
    val BACK = Words("Back", "पीछे", "వెనక్కి")                // needs native check
    val ALLOWED = Words("✓ Allowed", "✓ अनुमति है", "✓ అనుమతి ఉంది")        // needs native check
    val NOT_YET = Words("○ Not yet", "○ अभी नहीं", "○ ఇంకా లేదు")            // needs native check
    val APP_INFO = Words("Open App info", "ऐप की जानकारी खोलें", "యాప్ సమాచారం తెరవండి")   // needs native check

    /** Step 1 is read before a language is chosen, so it is shown in all three. */
    val CHOOSE_LANGUAGE = Words("Choose your language", "अपनी भाषा चुनें", "మీ భాష ఎంచుకోండి")   // needs native check
    val CHOOSE_WHY = Words(
        "Bharosa will speak and listen in this language. You can change it later on the home screen.",
        "भरोसा इसी भाषा में बोलेगा और सुनेगा। बाद में होम स्क्रीन पर बदल सकते हैं।",          // needs native check
        "భరోసా ఈ భాషలోనే మాట్లాడుతుంది, వింటుంది. తర్వాత హోమ్ స్క్రీన్‌లో మార్చవచ్చు.",        // needs native check
    )

    val LANGUAGES_TITLE = Words("Languages on this phone", "इस फ़ोन पर भाषाएँ", "ఈ ఫోన్‌లో భాషలు")   // needs native check
    val LANGUAGES_WHY = Words(
        "So Bharosa can hear and speak without the internet. The phone's own speech service downloads a language; " +
            "Bharosa downloads nothing itself; it uses the internet only for its cloud AI.",
        "ताकि भरोसा बिना इंटरनेट सुन और बोल सके। भाषा फ़ोन की अपनी आवाज़ सेवा डाउनलोड करती है; " +   // needs native check
            "भरोसा खुद कुछ डाउनलोड नहीं करता; इंटरनेट सिर्फ़ अपने क्लाउड AI के लिए इस्तेमाल करता है।",                 // needs native check
        "భరోసా ఇంటర్నెట్ లేకుండా వినడానికి, మాట్లాడటానికి. భాషను ఫోన్ సొంత స్పీచ్ సేవ డౌన్‌లోడ్ చేస్తుంది; " +   // needs native check
            "భరోసా తనంతట తాను ఏదీ డౌన్‌లోడ్ చేయదు; ఇంటర్నెట్‌ను తన క్లౌడ్ AI కోసమే వాడుతుంది.",                         // needs native check
    )

    val READY_TITLE = Words("Ready", "तैयार", "సిద్ధం")   // needs native check
    val READY_WHY = Words(
        "You can change any of these later: menu, Permissions.",
        "इनमें से कुछ भी बाद में बदल सकते हैं: मेन्यू, अनुमतियाँ।",          // needs native check
        "వీటిలో ఏదైనా తర్వాత మార్చవచ్చు: మెనూ, అనుమతులు.",                 // needs native check
    )
    val NO_MIC_LINE = Words(
        "Without the microphone, Bharosa can't hear you; you can type instead.",
        "माइक के बिना भरोसा आपकी बात नहीं सुन सकता; आप लिखकर बता सकते हैं।",     // needs native check
        "మైక్ లేకుండా భరోసా మీ మాట వినలేదు; మీరు టైప్ చేసి చెప్పవచ్చు.",          // needs native check
    )
}
