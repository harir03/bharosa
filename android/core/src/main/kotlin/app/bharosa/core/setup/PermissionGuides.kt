package app.bharosa.core.setup

import app.bharosa.core.access.GuideStep
import app.bharosa.core.access.GuideWant
import app.bharosa.core.access.TapWant
import app.bharosa.core.fix.Tri

/** Everything onboarding asks for, one entry per permission. */
enum class Perm(val readout: String) {
    ACCESSIBILITY("Accessibility service (BharosaAccess)"),
    MIC("Microphone (RECORD_AUDIO)"),
    NOTIFICATIONS("Show notifications (POST_NOTIFICATIONS, Android 13+)"),
    CALENDAR("Calendar (READ_CALENDAR)"),
    CONTACTS("Contacts (READ_CONTACTS)"),
    DND("Do Not Disturb access (notification policy)"),
    WRITE_SETTINGS("Modify system settings (WRITE_SETTINGS)"),
    NOTIFICATION_LISTENER("Notification access (read notifications aloud)"),
    OVERLAY("Display over other apps (SYSTEM_ALERT_WINDOW)"),
    BATTERY("Battery unrestricted (ignore battery optimisations)"),
}

/**
 * Where the cursor points on each permission page, found by label in the
 * Finder's way (core/access/Finder: exact, then loose). One GuideStep per
 * page; the furthest step on screen wins, so a phone that skips a page (or
 * shows the switch straight away) points at the right control at once.
 *
 * Labels: AOSP/Pixel are from AOSP's strings; Samsung One UI and vivo
 * OriginOS/Funtouch wordings are what those builds are known to show, and the
 * Hindi and Telugu wordings are guesses until read off a phone in those
 * languages (needs native check). A page's own title (e.g. "Modify system
 * settings") is left out of the switch labels, so the pointer never lands on
 * the heading. The guide never presses; it only points,
 * and the onboarding moves on when Android reports the permission granted,
 * whatever the guide saw.
 */
object PermissionGuides {

    /** Settings packages plus vivo's separate permission manager (assumed until seen on a phone). */
    val PAGES = TapWant.SETTINGS_PACKAGES + setOf("com.vivo.permissionmanager", "com.iqoo.secure")

    // ---- shared buttons --------------------------------------------------------

    /** The confirm button of a Settings dialog ("Allow access for Bharosa?"). */
    val ALLOW = listOf("Allow", "OK", "अनुमति दें", "अनुमति दें।", "అనుమతించు", "అనుమతించండి")   // needs native check (hi, te)

    private fun appRow(appName: String) = GuideStep(
        listOf(appName),
        Tri("Tap '$appName' in the list.", "सूची में '$appName' दबाइए।", "జాబితాలో '$appName' నొక్కండి."))   // needs native check

    private val CONFIRM = GuideStep(ALLOW,
        Tri("Tap 'Allow'.", "'अनुमति दें' दबाइए।", "'అనుమతించు' నొక్కండి."), whole = true)   // needs native check

    private fun done(what: Tri) = Tri("Done. ${what.en} is allowed.", "हो गया। ${what.hi} की अनुमति है।", "అయిపోయింది. ${what.te} అనుమతి ఉంది.")   // needs native check

    // ---- Settings pages ----------------------------------------------------------

    /** Do Not Disturb access: a list of apps, then the app's switch (AOSP) or a switch in the list (One UI, OriginOS), then "Allow". */
    val DND_SWITCH = listOf(
        "Allow Do Not Disturb", "Allow Do Not Disturb access", "Allow access to Do Not Disturb", "Permit Do Not Disturb",
        "डू नॉट डिस्टर्ब की अनुमति दें", "परेशान न करें की अनुमति दें",   // needs native check
        "అంతరాయం కలిగించవద్దు అనుమతించు", "డూ నాట్ డిస్టర్బ్ అనుమతించు",   // needs native check
    )

    fun dnd(appName: String) = GuideWant(
        steps = listOf(
            appRow(appName),
            GuideStep(DND_SWITCH, Tri("Turn on the switch at the top.", "सबसे ऊपर का स्विच चालू कीजिए।", "పైన ఉన్న స్విచ్ ఆన్ చేయండి."), wantChecked = true), // needs native check
            CONFIRM,
        ),
        inPackages = PAGES,
        waitForPage = true,
        done = done(PlanWords.title(PlanStep.DND)),
    )

    /** Modify system settings: the app's own page (AOSP), or a list first on some builds. */
    val WRITE_SWITCH = listOf(
        "Allow modifying system settings", "Permit modifying system settings", "Allow modification of system settings",
        "Allow permission",
        "सिस्टम सेटिंग में बदलाव की अनुमति दें", "सिस्टम सेटिंग बदलने की अनुमति दें",   // needs native check
        "సిస్టమ్ సెట్టింగ్‌లను సవరించడాన్ని అనుమతించు", "సిస్టమ్ సెట్టింగ్‌లు మార్చడానికి అనుమతించు",   // needs native check
    )

    fun writeSettings(appName: String) = GuideWant(
        steps = listOf(
            appRow(appName),
            GuideStep(WRITE_SWITCH, Tri("Turn on 'Allow modifying system settings'.", "'सिस्टम सेटिंग में बदलाव की अनुमति दें' चालू कीजिए।", // needs native check
                "'సిస్టమ్ సెట్టింగ్‌లను సవరించడాన్ని అనుమతించు' ఆన్ చేయండి."), wantChecked = true),   // needs native check
        ),
        inPackages = PAGES,
        waitForPage = true,
        done = done(PlanWords.title(PlanStep.WRITE_SETTINGS)),
    )

    /** Notification access: Android 11+ opens Bharosa's own page; older ones a list. Then a confirm dialog. */
    val LISTENER_SWITCH = listOf(
        "Allow notification access", "Allow notification read, reply and control",
        "सूचना की ऐक्सेस दें", "सूचना ऐक्सेस की अनुमति दें", "नोटिफ़िकेशन ऐक्सेस की अनुमति दें",   // needs native check
        "నోటిఫికేషన్ యాక్సెస్‌ను అనుమతించు", "నోటిఫికేషన్ యాక్సెస్ అనుమతించు",   // needs native check
    )

    fun notificationListener(appName: String) = GuideWant(
        steps = listOf(
            appRow(appName),
            GuideStep(LISTENER_SWITCH, Tri("Turn on 'Allow notification access'.", "'सूचना ऐक्सेस की अनुमति दें' चालू कीजिए।", // needs native check
                "'నోటిఫికేషన్ యాక్సెస్‌ను అనుమతించు' ఆన్ చేయండి."), wantChecked = true),   // needs native check
            CONFIRM,
        ),
        inPackages = PAGES,
        waitForPage = true,
        done = done(PlanWords.title(PlanStep.NOTIFICATION_LISTENER)),
    )

    /** Display over other apps: Android 11+ always opens the list of apps first, then the app's switch. */
    val OVERLAY_SWITCH = listOf(
        "Allow display over other apps", "Permit drawing over other apps", "Display pop-up windows",
        "Appear on top", "Allow permission", "Draw over other apps",
        "अन्य ऐप्स के ऊपर दिखाने की अनुमति दें", "दूसरे ऐप के ऊपर दिखाएं",   // needs native check
        "ఇతర యాప్‌ల పైన చూపడానికి అనుమతించు", "ఇతర యాప్‌లపై ప్రదర్శించు",   // needs native check
    )

    fun overlay(appName: String) = GuideWant(
        steps = listOf(
            appRow(appName),
            GuideStep(OVERLAY_SWITCH, Tri("Turn on 'Allow display over other apps'.", "'अन्य ऐप्स के ऊपर दिखाने की अनुमति दें' चालू कीजिए।", // needs native check
                "'ఇతర యాప్‌ల పైన చూపడానికి అనుమతించు' ఆన్ చేయండి."), wantChecked = true),   // needs native check
        ),
        inPackages = PAGES,
        waitForPage = true,
        done = done(PlanWords.title(PlanStep.OVERLAY)),
    )

    /**
     * Battery: Android's own "Let app always run in background?" dialog
     * (ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, in the Settings app), so
     * one Allow. [batteryAppInfo] is the fallback when that dialog does not open.
     */
    fun battery() = GuideWant(
        steps = listOf(CONFIRM),
        inPackages = PAGES,
        waitForPage = true,
        done = done(PlanWords.title(PlanStep.BATTERY)),
    )

    /** Fallback: App info > App battery usage > Unrestricted, the same path the messages-late fix guides (fix/AppBattery). */
    fun batteryAppInfo(appName: String) = app.bharosa.core.fix.AppBattery.guideWant(
        app.bharosa.core.fix.AppBatteryState(OWN_PACKAGE, appName, installed = true, ignoringBatteryOptimizations = false)).copy(waitForPage = true)

    const val OWN_PACKAGE = "app.bharosa"
    /** Bharosa's name as Android's dialogs print it (res/values/strings.xml app_name, one for every language). */
    const val APP_NAME = "Bharosa"

    // ---- runtime permission dialogs ------------------------------------------------

    /**
     * The Allow button of Android's runtime permission dialog, matched whole
     * (so "Allow" is never "Allow all the time"). The microphone offers
     * "While using the app" (Android 11+) where others say "Allow".
     */
    fun dialogAllow(p: Perm): List<String> = when (p) {
        Perm.MIC -> listOf("While using the app", "Allow only while using the app", "Allow while using the app", "Allow",
            "ऐप का इस्तेमाल करते समय", "ऐप इस्तेमाल करते समय", "अनुमति दें",                          // needs native check
            "యాప్‌ను ఉపయోగిస్తున్నప్పుడు", "యాప్ వినియోగంలో ఉన్నప్పుడు", "అనుమతించు")                 // needs native check
        else -> listOf("Allow", "अनुमति दें", "అనుమతించు", "అనుమతించండి")                         // needs native check
    }

    /**
     * The guide armed just before Bharosa asks Android for a runtime permission: the pointer on the dialog's Allow.
     * Only on a dialog that names Bharosa (security review, 20 Dec): the guide waits up to 90 s, and must
     * never tell the person to allow another app's request that pops up meanwhile.
     */
    fun dialog(p: Perm, appName: String = APP_NAME): GuideWant = GuideWant(
        steps = listOf(GuideStep(dialogAllow(p), PlanWords.dialogSay(p), whole = true)),
        mustShow = listOf(appName),
        inPackages = app.bharosa.core.access.Guard.PERMISSION_DIALOG_PACKAGES,
        done = done(PlanWords.title(PlanWords.stepOf(p))),
        pointInPermissionDialog = true,
        waitForPage = true,
    )

    /** Android stopped showing the dialog ("don't ask again"): App info > Permissions > the permission > Allow. */
    fun appInfo(p: Perm): GuideWant {
        val name = PlanWords.permName(p)
        val allowOption = when (p) {
            Perm.MIC -> listOf("Allow only while using the app", "While using the app", "Allow while using the app")
            else -> listOf("Allow")
        } + listOf("अनुमति दें", "అనుమతించు")   // needs native check
        return GuideWant(
            steps = listOf(
                GuideStep(listOf("Permissions", "App permissions", "अनुमतियां", "अनुमतियाँ", "అనుమతులు"),   // needs native check
                    Tri("Tap 'Permissions'.", "'अनुमतियाँ' दबाइए।", "'అనుమతులు' నొక్కండి.")),          // needs native check
                GuideStep(listOf(name.en, name.hi, name.te),
                    Tri("Tap '${name.en}'.", "'${name.hi}' दबाइए।", "'${name.te}' నొక్కండి.")),        // needs native check
                GuideStep(allowOption, Tri("Choose 'Allow'.", "'अनुमति दें' चुनिए।", "'అనుమతించు' ఎంచుకోండి."), wantChecked = true, whole = true), // needs native check
            ),
            inPackages = PAGES,
            waitForPage = true,
            done = done(name),
        )
    }

    /** The guide for a Settings-page step; null for steps with no page (language, downloads, the summary). */
    fun forStep(step: PlanStep, appName: String): GuideWant? = when (step) {
        PlanStep.DND -> dnd(appName)
        PlanStep.WRITE_SETTINGS -> writeSettings(appName)
        PlanStep.NOTIFICATION_LISTENER -> notificationListener(appName)
        PlanStep.OVERLAY -> overlay(appName)
        PlanStep.BATTERY -> battery()
        PlanStep.MIC, PlanStep.NOTIFICATIONS, PlanStep.CALENDAR, PlanStep.CONTACTS -> dialog(step.perm!!, appName)
        else -> null
    }
}
