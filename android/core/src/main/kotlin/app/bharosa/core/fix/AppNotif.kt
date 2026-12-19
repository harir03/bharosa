package app.bharosa.core.fix

/**
 * Everything APP_NOTIFICATIONS can read. What it cannot read: whether the
 * other app's own notification switch is on. Android has no public API that
 * tells one app about another app's notification setting
 * (NotificationManager.areNotificationsEnabled() answers only for the
 * calling app), so the recipe opens that app's notification page and says
 * which switch to press, and verify says CANNOT READ for that part.
 */
data class AppNotifState(
    val packageName: String,
    /** Spoken name, e.g. "WhatsApp"; the package name when unknown. */
    val appName: String,
    val installed: Boolean,
    val filter: Filter,
    /** PowerManager.isIgnoringBatteryOptimizations(pkg): true means Android won't stop it in the background. */
    val ignoringBatteryOptimizations: Boolean,
    val policyAccess: Boolean,
)

enum class AppNotifCause { NOT_INSTALLED, DND_ON, SWITCH_UNREADABLE, BATTERY_OPTIMISED }

sealed class AppNotifAction(val readout: String) {
    /** Turn Do Not Disturb off directly (needs notification-policy access). */
    object TurnOffDnd : AppNotifAction("interruption filter -> ALL")
    /** Open Settings.ACTION_APP_NOTIFICATION_SETTINGS with EXTRA_APP_PACKAGE. */
    data class OpenAppNotificationPage(val pkg: String) : AppNotifAction("open ACTION_APP_NOTIFICATION_SETTINGS for $pkg")
}

data class AppNotifPlan(
    val fault: Boolean,
    val causes: List<AppNotifCause>,
    val action: AppNotifAction?,
    val blockedBy: Permission?,
    val readout: List<String>,
    val say: Tri,
    /** Said once the notification page is open: which switch to press. */
    val guide: Tri?,
)

object AppNotif {
    const val DEFAULT_PACKAGE = "com.whatsapp"
    private val PKG = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")

    /** The package from slot "package", or WhatsApp when it is missing or not a package name. */
    fun packageFrom(slots: Map<String, String>): String =
        slots["package"]?.trim()?.takeIf { PKG.matches(it) && it.length <= 200 } ?: DEFAULT_PACKAGE

    fun readout(s: AppNotifState): List<String> =
        if (!s.installed) listOf("App: ${s.packageName}: not installed")
        else listOf(
            "App: ${s.appName} (${s.packageName}), installed",
            "Do Not Disturb: " + s.filter.readout,
            "Battery optimisation for app: " + if (s.ignoringBatteryOptimizations) "off (good)" else "ON (may stop it in the background)",
            "App's notification switch: no public API reads it; its page is opened for the person",
            Common.permissionLine(Permission.NOTIFICATION_POLICY, s.policyAccess),
        )

    fun causes(s: AppNotifState): List<AppNotifCause> = buildList {
        if (!s.installed) { add(AppNotifCause.NOT_INSTALLED); return@buildList }
        if (s.filter.dndOn) add(AppNotifCause.DND_ON)
        add(AppNotifCause.SWITCH_UNREADABLE)
        if (!s.ignoringBatteryOptimizations) add(AppNotifCause.BATTERY_OPTIMISED)
    }

    /**
     * Not installed: no fault on the phone, say so. DND on: turn it off
     * directly, which explains hidden messages for every app. Otherwise:
     * always offer the app's notification page, because the switch is the
     * usual cause and cannot be read. Battery optimisation is a readout hint.
     */
    fun decide(s: AppNotifState): AppNotifPlan = decide(s, canTap = false)

    /**
     * canTap: Bharosa's accessibility service is on, so after the yes it can
     * press the switch itself (TapJob) instead of asking the elder to.
     */
    fun decide(s: AppNotifState, canTap: Boolean): AppNotifPlan {
        val causes = causes(s)
        if (!s.installed) return AppNotifPlan(false, causes, null, null, readout(s) + "Fault: none on the phone (app missing)",
            Tri("${s.appName} is not on this phone.", "${s.appName} इस फ़ोन पर नहीं है।", "${s.appName} ఈ ఫోన్‌లో లేదు."), null) // needs native check (hi, te)
        val action = if (s.filter.dndOn) AppNotifAction.TurnOffDnd else AppNotifAction.OpenAppNotificationPage(s.packageName)
        val blocked = if (action == AppNotifAction.TurnOffDnd && !s.policyAccess) Permission.NOTIFICATION_POLICY else null
        val lines = readout(s) + listOf(
            "Fault: " + causes.joinToString(),
            "Plan: " + action.readout + if (blocked != null) " (blocked: needs ${blocked.readout})" else "",
        ) + if (AppNotifCause.BATTERY_OPTIMISED in causes)
            listOf("Next if still missing or late: MESSAGES_LATE (the app's battery page, AppBattery.kt)") else emptyList()
        val say = if (action == AppNotifAction.TurnOffDnd)
            Tri("Do Not Disturb is on, so messages are hidden. Shall I turn it off?",
                "डू नॉट डिस्टर्ब चालू है, इसलिए मैसेज छिप रहे हैं। क्या मैं इसे बंद कर दूँ?",
                "డూ నాట్ డిస్టర్బ్ ఆన్‌లో ఉంది, అందుకే మెసేజులు కనిపించట్లేదు. ఆఫ్ చేయమంటారా?")
        else if (canTap) Tri("Shall I turn on ${s.appName} notifications? I will open its page and press the switch for you.",
            "क्या मैं ${s.appName} के नोटिफिकेशन चालू कर दूँ? मैं उसका पेज खोलकर स्विच दबा दूँगा।",          // needs native check
            "${s.appName} నోటిఫికేషన్లు ఆన్ చేయమంటారా? దాని పేజీ తెరిచి నేనే స్విచ్ నొక్కుతాను.")          // needs native check
        else Tri("Shall I open the notification page of ${s.appName}, so we can turn its notifications on?",
            "क्या मैं ${s.appName} का नोटिफिकेशन पेज खोलूँ, ताकि नोटिफिकेशन चालू करें?",        // needs native check
            "${s.appName} నోటిఫికేషన్ పేజీ తెరవమంటారా? అక్కడ నోటిఫికేషన్లు ఆన్ చేద్దాం.")     // needs native check
        val guide = if (action is AppNotifAction.OpenAppNotificationPage) GUIDE else null
        return AppNotifPlan(true, causes, action, blocked, lines, say, guide)
    }

    /** Which switch to press. AOSP calls it "Show notifications"; vivo builds often "Allow notifications" (assumed until tested on OriginOS). */
    val GUIDE = Tri(
        "Turn on the switch at the top, called 'Show notifications' or 'Allow notifications'.",
        "सबसे ऊपर 'नोटिफिकेशन दिखाएँ' या 'नोटिफिकेशन की अनुमति दें' वाला स्विच चालू कीजिए।",  // needs native check
        "పైన 'నోటిఫికేషన్లు చూపించు' లేదా 'నోటిఫికేషన్లను అనుమతించు' అనే స్విచ్ ఆన్ చేయండి.", // needs native check
    )

    /**
     * Labels of the app's main notification switch. AOSP 13+ says "All <app>
     * notifications", older AOSP "Show notifications", many makers "Allow
     * notifications". The Hindi and Telugu wordings are guesses until read off
     * a phone in those languages (needs native check).
     */
    fun switchLabels(appName: String): List<String> = listOf(
        "All $appName notifications", "Show notifications", "Allow notifications",
        "सभी $appName सूचनाएं", "सूचनाएं दिखाएं", "सूचनाएँ दिखाएँ", "सूचनाओं की अनुमति दें", "नोटिफ़िकेशन की अनुमति दें",
        "అన్ని $appName నోటిఫికేషన్‌లు", "నోటిఫికేషన్‌లను చూపు", "నోటిఫికేషన్‌లను అనుమతించు",
    )

    /** The tap job for the page path: on the app's own notification page in Settings, turn the main switch on. */
    fun tapWant(s: AppNotifState) = app.bharosa.core.access.TapWant(
        mustShow = listOf(s.appName), labels = switchLabels(s.appName), turnOn = true)

    /** Guided mode, when the tap job could not press the switch: point at it and wait for the person to turn it on. */
    fun guideWant(s: AppNotifState) = app.bharosa.core.access.GuideWant(
        steps = listOf(app.bharosa.core.access.GuideStep(switchLabels(s.appName), GUIDE, wantChecked = true)),
        mustShow = listOf(s.appName),
        done = Tri("Done. ${s.appName} notifications are on.", "हो गया। ${s.appName} के नोटिफिकेशन चालू हैं।",
            "అయిపోయింది. ${s.appName} నోటిఫికేషన్లు ఆన్ అయ్యాయి."), // needs native check (hi, te)
    )

    /** Said while Bharosa presses the switch itself. */
    val PRESSING = Tri("I am pressing the switch now. Please don't touch the screen.",
        "मैं अभी स्विच दबा रहा हूँ। कृपया स्क्रीन को न छुएँ।",      // needs native check
        "నేను ఇప్పుడు స్విచ్ నొక్కుతున్నాను. దయచేసి స్క్రీన్ తాకకండి.") // needs native check

    /** After a tap job: PASS only when the switch was read back on. Null end: the old page path. */
    fun verifyTap(action: AppNotifAction, after: AppNotifState, end: app.bharosa.core.access.TapEnd?): Verdict {
        if (action !is AppNotifAction.OpenAppNotificationPage || end == null) return verify(action, after)
        return if (end.done) Verdict(Result.PASS, listOf(Common.verifyLine(Result.PASS, "switch read back on (${end.readout}); DND ${after.filter.readout}")),
            Tri("Done. ${after.appName} notifications are on.", "हो गया। ${after.appName} के नोटिफिकेशन चालू हैं।", "అయిపోయింది. ${after.appName} నోటిఫికేషన్లు ఆన్ అయ్యాయి.")) // needs native check (hi, te)
        else Verdict(Result.CANNOT_READ, listOf(Common.verifyLine(Result.CANNOT_READ, "tap ${end.name}: ${end.readout}")),
            Tri("I could not press it safely. ${GUIDE.en}", "मैं इसे सुरक्षित रूप से नहीं दबा पाया। ${GUIDE.hi}", "నేను దాన్ని సురక్షితంగా నొక్కలేకపోయాను. ${GUIDE.te}")) // needs native check (hi, te)
    }

    /**
     * After the fix. For the DND path PASS or FAIL comes from the filter.
     * For the page path the switch cannot be read, so CANNOT READ, and the
     * person is asked whether the switch is on now.
     */
    fun verify(action: AppNotifAction, after: AppNotifState): Verdict = when (action) {
        AppNotifAction.TurnOffDnd -> {
            val r = if (after.filter.dndOn) Result.FAIL else Result.PASS
            Verdict(r, listOf(Common.verifyLine(r, "DND " + after.filter.readout)),
                if (r == Result.PASS) Tri("Done. Messages will show now.", "हो गया। अब मैसेज दिखेंगे।", "అయిపోయింది. ఇప్పుడు మెసేజులు కనిపిస్తాయి.") // needs native check (hi, te)
                else Common.NOT_FULLY)
        }
        is AppNotifAction.OpenAppNotificationPage -> Verdict(Result.CANNOT_READ,
            listOf(Common.verifyLine(Result.CANNOT_READ, "no public API reads ${action.pkg}'s notification switch; DND ${after.filter.readout}")),
            Tri("Is the switch on now? If messages still don't come, tell me again.",
                "क्या स्विच अब चालू है? अगर मैसेज फिर भी न आएँ, तो मुझे फिर बताइए।",    // needs native check
                "స్విచ్ ఇప్పుడు ఆన్‌లో ఉందా? ఇంకా మెసేజులు రాకపోతే మళ్ళీ చెప్పండి."))   // needs native check
    }
}
