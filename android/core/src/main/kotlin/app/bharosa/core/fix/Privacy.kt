package app.bharosa.core.fix

import app.bharosa.core.access.GuideStep
import app.bharosa.core.access.GuideWant

/*
 * MIC_BLOCKED and CAMERA_BLOCKED. Two things can block a sensor for an app:
 * - the app's own permission (Microphone, Camera), which Bharosa reads with
 *   PackageManager.checkPermission for the named app, and
 * - Android 12's switch that blocks the sensor for every app ("Microphone
 *   access", "Camera access" in Privacy settings and Quick Settings). Android
 *   gives apps no way to read that switch (reading it is a system API), so
 *   Bharosa says it can't read it, opens the Privacy page, and in guided mode
 *   points at the switch; the guide sees it turn on.
 * Bharosa never changes another app's permission itself: Android keeps that
 * choice for the person. Verify reads the app's permission again, and for the
 * switch takes what the guide saw on screen.
 */

enum class Sensor(val readout: String, val permission: String) {
    MIC("microphone", "android.permission.RECORD_AUDIO"),
    CAMERA("camera", "android.permission.CAMERA"),
}

data class SensorState(
    val sensor: Sensor,
    /** The app the person named (AppBook name), or null. */
    val appName: String?,
    val appInstalled: Boolean,
    /** The named app holds the permission; null when no app was named or it is not installed. */
    val appGranted: Boolean?,
    /** Android 12+ has the switch that blocks the sensor for every app (SensorPrivacyManager.supportsSensorToggle). */
    val toggleExists: Boolean,
)

enum class SensorCause { APP_DENIED, SWITCH_MAY_BLOCK }

data class SensorPlan(val fault: Boolean, val cause: SensorCause?, val readout: List<String>, val say: Tri, val guide: Tri?)

object Privacy {
    private fun word(s: Sensor) = when (s) {
        Sensor.MIC -> Tri("microphone", "माइक", "మైక్")
        Sensor.CAMERA -> Tri("camera", "कैमरा", "కెమెరా")
    }

    fun readout(s: SensorState): List<String> = listOfNotNull(
        s.appName?.let { a -> "App: $a: " + when { !s.appInstalled -> "not installed"
            s.appGranted == true -> "${s.sensor.permission} granted"; else -> "${s.sensor.permission} NOT granted" } },
        "Android ${s.sensor.readout} switch (12+): " + if (s.toggleExists) "on this phone; its state can't be read by apps" else "not on this phone",
    )

    fun cause(s: SensorState): SensorCause? = when {
        s.appName != null && s.appInstalled && s.appGranted == false -> SensorCause.APP_DENIED
        s.toggleExists -> SensorCause.SWITCH_MAY_BLOCK
        else -> null
    }

    fun decide(s: SensorState): SensorPlan {
        val c = cause(s)
        val w = word(s.sensor)
        val a = s.appName
        val lines = readout(s) + when (c) {
            null -> listOf("Fault: none found")
            SensorCause.APP_DENIED -> listOf("Fault: $a may not use the ${s.sensor.readout}",
                "Plan: open $a's app page; the person allows ${s.sensor.readout} under Permissions")
            SensorCause.SWITCH_MAY_BLOCK -> listOf("Fault: cannot read; Android's ${s.sensor.readout} switch may block every app",
                "Plan: open Privacy settings; guided mode points at '${switchLabel(s.sensor)}'")
        }
        val say = when (c) {
            SensorCause.APP_DENIED -> Tri("$a is not allowed to use the ${w.en}. Shall I open its page so you can allow it?",
                "$a को ${w.hi} इस्तेमाल करने की अनुमति नहीं है। क्या मैं उसका पेज खोलूँ, ताकि आप अनुमति दें?",          // needs native check
                "$a కి ${w.te} వాడే అనుమతి లేదు. అనుమతి ఇవ్వడానికి దాని పేజీ తెరవమంటారా?")                            // needs native check
            SensorCause.SWITCH_MAY_BLOCK -> Tri(
                (if (a != null && s.appGranted == true) "$a may use the ${w.en}. " else "") +
                    "Android also has a switch that blocks the ${w.en} for every app, and I can't read it. Shall I open it so you can check it is on?",
                (if (a != null && s.appGranted == true) "$a को ${w.hi} की अनुमति है। " else "") +
                    "Android में एक स्विच है जो हर ऐप के लिए ${w.hi} बंद कर देता है, उसे मैं पढ़ नहीं सकता। क्या मैं उसे खोलूँ, ताकि आप देखें कि वह चालू है?",  // needs native check
                (if (a != null && s.appGranted == true) "$a కి ${w.te} అనుమతి ఉంది. " else "") +
                    "ఆండ్రాయిడ్‌లో అన్ని యాప్‌లకూ ${w.te} ఆపేసే స్విచ్ ఉంది, దాన్ని నేను చదవలేను. అది ఆన్‌లో ఉందో చూడటానికి తెరవమంటారా?")   // needs native check
            null -> when {
                a != null && !s.appInstalled -> Tri("$a is not on this phone.", "$a इस फ़ोन पर नहीं है।", "$a ఈ ఫోన్‌లో లేదు.")   // needs native check
                a != null -> Tri("$a may use the ${w.en}. If it still does not work, close $a and open it again.",
                    "$a को ${w.hi} की अनुमति है। फिर भी न चले, तो $a बंद करके फिर खोलिए।",          // needs native check
                    "$a కి ${w.te} అనుమతి ఉంది. ఇంకా పని చేయకపోతే, $a మూసి మళ్ళీ తెరవండి.")      // needs native check
                else -> Tri("Which app can't use the ${w.en}? Say it with the app's name, like 'WhatsApp ${w.en} is not working'.",
                    "किस ऐप में ${w.hi} नहीं चल रहा? ऐप के नाम के साथ बोलिए, जैसे 'व्हाट्सएप का ${w.hi} नहीं चल रहा'।",   // needs native check
                    "ఏ యాప్‌లో ${w.te} పనిచేయట్లేదు? యాప్ పేరుతో చెప్పండి, ఉదాహరణకు 'వాట్సాప్ ${w.te} పనిచేయట్లేదు'.")     // needs native check
            }
        }
        return SensorPlan(c != null, c, lines, say, c?.let { guide(s, it) })
    }

    /** Android's permission controller (AOSP, and Google's on Play phones). */
    val PERMISSION_PACKAGES = setOf("com.android.permissioncontroller", "com.google.android.permissioncontroller")

    fun switchLabel(s: Sensor) = when (s) { Sensor.MIC -> "Microphone access"; Sensor.CAMERA -> "Camera access" }

    fun guide(s: SensorState, c: SensorCause): Tri {
        val w = word(s.sensor)
        return when (c) {
            SensorCause.APP_DENIED -> Tri("Tap 'Permissions', then '${w.en.replaceFirstChar { it.uppercase() }}', then 'Allow only while using the app'.",
                "'अनुमतियाँ' दबाइए, फिर '${w.hi}', फिर 'ऐप इस्तेमाल करते समय ही अनुमति दें'।",                 // needs native check
                "'అనుమతులు' నొక్కండి, తర్వాత '${w.te}', తర్వాత 'యాప్ వాడుతున్నప్పుడు మాత్రమే అనుమతించు'.")       // needs native check
            SensorCause.SWITCH_MAY_BLOCK -> Tri("Find '${switchLabel(s.sensor)}' on this page and turn it on.",
                "इस पेज पर '${w.hi} एक्सेस' ढूँढिए और उसे चालू कीजिए।",                    // needs native check
                "ఈ పేజీలో '${w.te} యాక్సెస్' వెతికి ఆన్ చేయండి.")                           // needs native check
        }
    }

    /** Guided mode: the app's Permissions row, the sensor's row, the allow option; or the Privacy page's switch. */
    fun guideWant(s: SensorState): GuideWant? {
        val w = word(s.sensor)
        return when (cause(s)) {
            SensorCause.APP_DENIED -> GuideWant(listOf(
                GuideStep(listOf("Permissions", "अनुमतियां", "अनुमतियाँ", "అనుమతులు"),
                    Tri("Tap 'Permissions'.", "'अनुमतियाँ' दबाइए।", "'అనుమతులు' నొక్కండి.")),                       // needs native check
                GuideStep(listOf(w.en.replaceFirstChar { it.uppercase() }, w.hi, w.te, if (s.sensor == Sensor.MIC) "Microphone" else "Camera"),
                    Tri("Tap '${w.en.replaceFirstChar { it.uppercase() }}'.", "'${w.hi}' दबाइए।", "'${w.te}' నొక్కండి.")), // needs native check
                GuideStep(listOf("Allow only while using the app", "Allow", "ऐप इस्तेमाल करते समय ही अनुमति दें", "अनुमति दें",
                    "యాప్ వాడుతున్నప్పుడు మాత్రమే అనుమతించు", "అనుమతించు"),
                    Tri("Choose 'Allow only while using the app'.", "'ऐप इस्तेमाल करते समय ही अनुमति दें' चुनिए।",   // needs native check
                        "'యాప్ వాడుతున్నప్పుడు మాత్రమే అనుమతించు' ఎంచుకోండి."), wantChecked = true)),                    // needs native check
                mustShow = listOfNotNull(s.appName),
                // App info is in Settings; its Permissions pages are in Android's permission controller.
                inPackages = app.bharosa.core.access.TapWant.SETTINGS_PACKAGES + PERMISSION_PACKAGES,
                done = Tri("Done. ${s.appName} may use the ${w.en} now.", "हो गया। ${s.appName} अब ${w.hi} इस्तेमाल कर सकता है।",   // needs native check
                    "అయిపోయింది. ${s.appName} ఇప్పుడు ${w.te} వాడగలదు."))                                                         // needs native check
            SensorCause.SWITCH_MAY_BLOCK -> GuideWant(listOf(
                GuideStep(listOf(switchLabel(s.sensor), "${w.hi} एक्सेस", "${w.te} యాక్సెస్", if (s.sensor == Sensor.MIC) "Mic access" else "Camera"),
                    guide(s, SensorCause.SWITCH_MAY_BLOCK), wantChecked = true)),
                // Android 13+ may show Privacy in the permission controller (Security & privacy) rather than Settings.
                inPackages = app.bharosa.core.access.TapWant.SETTINGS_PACKAGES + PERMISSION_PACKAGES,
                done = Tri("The ${w.en} switch is on.", "${w.hi} का स्विच चालू है।", "${w.te} స్విచ్ ఆన్‌లో ఉంది."))   // needs native check
            null -> null
        }
    }

    /**
     * Read back after the page. [guideSawOn] is true when guided mode saw the
     * Privacy switch read "on" on screen (GuideEnd.DONE), null without a guide.
     */
    fun verify(cause: SensorCause, after: SensorState, guideSawOn: Boolean?): Verdict {
        val w = word(after.sensor)
        return when (cause) {
            SensorCause.APP_DENIED -> if (after.appGranted == true) Verdict(Result.PASS,
                listOf(Common.verifyLine(Result.PASS, "${after.appName}: ${after.sensor.permission} granted")),
                Checked.line("${after.appName} may use the ${w.en} now.", "${after.appName} अब ${w.hi} इस्तेमाल कर सकता है।",   // needs native check
                    "${after.appName} ఇప్పుడు ${w.te} వాడగలదు."))                                                             // needs native check
            else Verdict(Result.FAIL, listOf(Common.verifyLine(Result.FAIL, "${after.appName}: ${after.sensor.permission} still not granted")),
                Tri("${after.appName} still may not use the ${w.en}.", "${after.appName} को अब भी ${w.hi} की अनुमति नहीं है।",   // needs native check
                    "${after.appName} కి ఇంకా ${w.te} అనుమతి లేదు."))                                                          // needs native check
            SensorCause.SWITCH_MAY_BLOCK -> if (guideSawOn == true) Verdict(Result.PASS,
                listOf(Common.verifyLine(Result.PASS, "'${switchLabel(after.sensor)}' read as on, on screen, by guided mode")),
                Checked.line("the ${w.en} switch is on.", "${w.hi} का स्विच चालू है।", "${w.te} స్విచ్ ఆన్‌లో ఉంది."))    // needs native check
            else Verdict(Result.CANNOT_READ,
                listOf(Common.verifyLine(Result.CANNOT_READ, "Android gives apps no read of the ${after.sensor.readout} switch")),
                Tri("I can't read that switch myself. Try the app again; if it still fails, ask me again.",
                    "उस स्विच को मैं खुद नहीं पढ़ सकता। ऐप फिर से आज़माइए; फिर भी न चले, तो मुझसे दोबारा पूछिए।",   // needs native check
                    "ఆ స్విచ్‌ని నేను చదవలేను. యాప్ మళ్ళీ ప్రయత్నించండి; ఇంకా పని చేయకపోతే, మళ్ళీ అడగండి."))        // needs native check
        }
    }
}
