package app.bharosa.core.fix

/**
 * MESSAGES_LATE ("WhatsApp messages come late", "only when I open it").
 * Android's battery optimisation can hold an app's messages until the app
 * is opened. PowerManager.isIgnoringBatteryOptimizations(pkg) reads it, so
 * detect and verify are real reads. No public API lets one app change
 * another app's battery setting, so after the yes Bharosa opens that app's
 * own page (ACTION_APPLICATION_DETAILS_SETTINGS) and says which choice to
 * tap ("Unrestricted"); the person taps it. Verify reads it back.
 */
data class AppBatteryState(
    val packageName: String,
    val appName: String,
    val installed: Boolean,
    /** true: Android won't hold the app in the background (good). */
    val ignoringBatteryOptimizations: Boolean,
)

data class AppBatteryPlan(val fault: Boolean, val readout: List<String>, val say: Tri, val guide: Tri?)

object AppBattery {
    fun readout(s: AppBatteryState): List<String> =
        if (!s.installed) listOf("App: ${s.packageName}: not installed")
        else listOf("App: ${s.appName} (${s.packageName}), installed",
            "Battery optimisation for app: " + if (s.ignoringBatteryOptimizations) "off (unrestricted)" else "ON (Android may hold its messages)")

    fun decide(s: AppBatteryState): AppBatteryPlan {
        val lines = readout(s)
        if (!s.installed) return AppBatteryPlan(false, lines + "Fault: none on the phone (app missing)",
            Tri("${s.appName} is not on this phone.", "${s.appName} इस फ़ोन पर नहीं है।", "${s.appName} ఈ ఫోన్‌లో లేదు."), null) // needs native check (hi, te)
        if (s.ignoringBatteryOptimizations) return AppBatteryPlan(false, lines + "Fault: none (battery saving does not hold ${s.appName})",
            Tri("Battery saving is not holding ${s.appName} back. If messages are still late, the internet may be slow.",
                "बैटरी बचत ${s.appName} को नहीं रोक रही। फिर भी मैसेज देर से आएँ, तो इंटरनेट धीमा हो सकता है।",   // needs native check
                "బ్యాటరీ సేవింగ్ ${s.appName}ని ఆపట్లేదు. ఇంకా మెసేజులు ఆలస్యమైతే, ఇంటర్నెట్ నెమ్మదిగా ఉండవచ్చు."), null) // needs native check
        return AppBatteryPlan(true, lines + listOf("Fault: battery optimisation holds ${s.appName} in the background",
            "Plan: open ACTION_APPLICATION_DETAILS_SETTINGS for ${s.packageName}; the person taps Unrestricted"),
            Tri("Battery saving is holding ${s.appName} back, so its messages wait until you open it. Shall I open its page, so we can let it run?",
                "बैटरी बचत ${s.appName} को रोक रही है, इसलिए मैसेज ऐप खोलने पर ही आते हैं। क्या मैं उसका पेज खोलूँ, ताकि उसे चलने दें?", // needs native check
                "బ్యాటరీ సేవింగ్ ${s.appName}ని ఆపుతోంది, అందుకే తెరిస్తేనే మెసేజులు వస్తాయి. దాని పేజీ తెరవమంటారా? అది నడిచేలా చేద్దాం."), // needs native check
            GUIDE)
    }

    /** AOSP 12+: App info > App battery usage > Unrestricted. vivo builds may call it "Battery" > "Allow background activity" (assumed until tested). */
    val GUIDE = Tri("Tap 'App battery usage' or 'Battery', then choose 'Unrestricted' or 'Allow background activity'.",
        "'ऐप बैटरी उपयोग' या 'बैटरी' दबाइए, फिर 'अप्रतिबंधित' या 'बैकग्राउंड में चलने दें' चुनिए।",        // needs native check
        "'యాప్ బ్యాటరీ వినియోగం' లేదా 'బ్యాటరీ' నొక్కండి, తర్వాత 'అపరిమితం' లేదా 'బ్యాక్‌గ్రౌండ్‌లో అనుమతించు' ఎంచుకోండి.") // needs native check

    /**
     * Guided mode for the app's battery page, one step a page: App info >
     * "App battery usage" (or "Battery") > on Android 15+ "Allow background
     * usage" > "Unrestricted". On Android 12 to 14 the options show at once,
     * and the furthest step on screen wins, so the guide points straight at
     * Unrestricted. Labels for vivo/OriginOS and the Hindi and Telugu wordings
     * are assumed until read off a phone (needs native check).
     */
    fun guideWant(s: AppBatteryState) = app.bharosa.core.access.GuideWant(
        steps = listOf(
            app.bharosa.core.access.GuideStep(
                listOf("App battery usage", "Battery", "ऐप बैटरी उपयोग", "बैटरी", "యాప్ బ్యాటరీ వినియోగం", "బ్యాటరీ"),
                Tri("Tap 'App battery usage'.", "'ऐप बैटरी उपयोग' दबाइए।", "'యాప్ బ్యాటరీ వినియోగం' నొక్కండి.")), // needs native check
            app.bharosa.core.access.GuideStep(
                listOf("Allow background usage", "Allow background activity", "बैकग्राउंड में उपयोग की अनुमति दें", "బ్యాక్‌గ్రౌండ్ వినియోగాన్ని అనుమతించు"),
                Tri("Tap 'Allow background usage'.", "'बैकग्राउंड में उपयोग की अनुमति दें' दबाइए।", "'బ్యాక్‌గ్రౌండ్ వినియోగాన్ని అనుమతించు' నొక్కండి.")), // needs native check
            app.bharosa.core.access.GuideStep(
                listOf("Unrestricted", "अप्रतिबंधित", "అపరిమితం"),
                Tri("Choose 'Unrestricted'.", "'अप्रतिबंधित' चुनिए।", "'అపరిమితం' ఎంచుకోండి."), // needs native check
                wantChecked = true),
        ),
        mustShow = listOf(s.appName),
        done = Tri("Done. ${s.appName} can run in the background now.", "हो गया। ${s.appName} अब बैकग्राउंड में चल सकता है।",
            "అయిపోయింది. ${s.appName} ఇప్పుడు బ్యాక్‌గ్రౌండ్‌లో నడుస్తుంది."), // needs native check
    )

    /** Read back after the page: PASS when Android no longer holds the app, FAIL when it still does. */
    fun verify(after: AppBatteryState): Verdict =
        if (after.ignoringBatteryOptimizations) Verdict(Result.PASS, listOf(Common.verifyLine(Result.PASS, "battery optimisation off for ${after.packageName}")),
            Tri("Done. ${after.appName} can run in the background now, so messages should come on time.",
                "हो गया। ${after.appName} अब बैकग्राउंड में चल सकता है, मैसेज समय पर आने चाहिए।",          // needs native check
                "అయిపోయింది. ${after.appName} ఇప్పుడు బ్యాక్‌గ్రౌండ్‌లో నడుస్తుంది, మెసేజులు సమయానికి రావాలి.")) // needs native check
        else Verdict(Result.FAIL, listOf(Common.verifyLine(Result.FAIL, "battery optimisation still on for ${after.packageName}")),
            Tri("Battery saving still holds ${after.appName}. ${GUIDE.en}", "बैटरी बचत अब भी ${after.appName} को रोक रही है। ${GUIDE.hi}", // needs native check
                "బ్యాటరీ సేవింగ్ ఇంకా ${after.appName}ని ఆపుతోంది. ${GUIDE.te}"))                                  // needs native check
}
