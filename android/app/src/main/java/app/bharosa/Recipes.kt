package app.bharosa

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Uri
import android.os.PowerManager
import android.provider.AlarmClock
import android.provider.Settings
import app.bharosa.core.RecipeId

/** Lines Bharosa speaks, in the three languages of version one. */
data class Say(val en: String, val hi: String, val te: String) {
    fun get(lang: Lang) = when (lang) { Lang.EN -> en; Lang.HI -> hi; Lang.TE -> te }
}

/** What a recipe found before touching anything. */
data class Check(
    val fault: Boolean,
    val readout: List<String>,   // shown on the step readout, in English, for judges
    val say: Say,                // spoken to the person
)

/** What a recipe did. `opened` means a Settings page is now on screen for the person. */
data class Outcome(val done: Boolean, val readout: String, val say: Say, val opened: Boolean = false)

/**
 * A tested recipe: detect the fault through a public API, then fix it with
 * the most direct API the platform allows (executor order in stack.md §3).
 * Version one has no accessibility service, so where Android gives no API
 * the recipe opens the exact Settings page and says which switch to press.
 */
interface Recipe {
    val id: RecipeId
    /** Fix recipes change the phone, so they wait for a spoken yes first. */
    val needsYes: Boolean get() = id.kind == RecipeId.Kind.FIX
    fun detect(ctx: Context, slots: Map<String, String>): Check
    fun fix(ctx: Context, slots: Map<String, String>): Outcome
    /** Reads the state again after a fix; the readout shows whether it passed. */
    fun verify(ctx: Context, slots: Map<String, String>): Check = detect(ctx, slots)
    /** Puts back what fix changed, where the recipe can. Null means it cannot undo. */
    fun undo(ctx: Context): Outcome? = null
}

object Recipes {
    val all: Map<RecipeId, Recipe> = listOf(
        CallsSilent, AppNotifications, DataSaver, TextTooSmall, ScreenDim, TorchOn, SetAlarm, VolumeUp,
    ).associateBy { it.id }

    /** Big-button labels for ladder step 4, when nothing was understood. */
    val labels: Map<RecipeId, Say> = mapOf(
        RecipeId.CALLS_SILENT to Say("Calls not ringing", "कॉल की घंटी नहीं बज रही", "కాల్ మోగట్లేదు"),
        RecipeId.APP_NOTIFICATIONS to Say("WhatsApp messages not coming", "व्हाट्सएप मैसेज नहीं आ रहे", "వాట్సాప్ మెసేజులు రావట్లేదు"),
        RecipeId.DATA_SAVER to Say("Internet not working", "इंटरनेट नहीं चल रहा", "ఇంటర్నెట్ రావట్లేదు"),
        RecipeId.TEXT_TOO_SMALL to Say("Text too small", "अक्षर छोटे हैं", "అక్షరాలు చిన్నగా ఉన్నాయి"),
        RecipeId.SCREEN_DIM to Say("Screen too dark", "स्क्रीन अंधेरी है", "స్క్రీన్ చీకటిగా ఉంది"),
        RecipeId.TORCH_ON to Say("Turn on torch", "टॉर्च जलाओ", "టార్చ్ వెయ్యి"),
        RecipeId.SET_ALARM to Say("Alarm at 6 in the morning", "सुबह 6 बजे अलार्म", "ఉదయం 6కి అలారం"),
        RecipeId.VOLUME_UP to Say("Louder", "आवाज़ बढ़ाओ", "వాల్యూమ్ పెంచు"),
    )
}

internal fun open(ctx: Context, vararg intents: Intent): Boolean {
    for (i in intents) {
        try {
            ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return true
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        }
    }
    return false
}

private fun nm(ctx: Context) = ctx.service<NotificationManager>()
private fun am(ctx: Context) = ctx.service<AudioManager>()

private fun dndOn(ctx: Context): Boolean {
    val f = nm(ctx).currentInterruptionFilter
    return f != NotificationManager.INTERRUPTION_FILTER_ALL && f != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
}

private val ASK_POLICY = Say(
    "Please allow Bharosa on this page once, then ask me again.",
    "इस पेज पर एक बार भरोसा को अनुमति दीजिए, फिर मुझसे दोबारा पूछिए।",
    "ఈ పేజీలో ఒక్కసారి భరోసాకు అనుమతి ఇవ్వండి, తర్వాత మళ్ళీ అడగండి.",
)

private val ASK_WRITE = Say(
    "Please turn on 'Modify system settings' for Bharosa on this page, then ask me again.",
    "इस पेज पर भरोसा के लिए 'सिस्टम सेटिंग बदलें' चालू कीजिए, फिर दोबारा पूछिए।",
    "ఈ పేజీలో భరోసాకు 'సిస్టమ్ సెట్టింగ్‌లు మార్చు' ఆన్ చేయండి, తర్వాత మళ్ళీ అడగండి.",
)

private fun askWriteSettings(ctx: Context): Outcome {
    open(ctx, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + ctx.packageName)))
    return Outcome(false, "WRITE_SETTINGS not granted: opened its Settings page", ASK_WRITE, opened = true)
}

/** Do Not Disturb, silent or vibrate mode, or ring volume at zero. */
object CallsSilent : Recipe {
    override val id = RecipeId.CALLS_SILENT

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val dnd = dndOn(ctx)
        val mode = am(ctx).ringerMode
        val vol = am(ctx).getStreamVolume(AudioManager.STREAM_RING)
        val lines = listOf(
            "Do Not Disturb: " + if (dnd) "ON" else "off",
            "Ringer mode: " + when (mode) {
                AudioManager.RINGER_MODE_SILENT -> "SILENT"
                AudioManager.RINGER_MODE_VIBRATE -> "VIBRATE"
                else -> "normal"
            },
            "Ring volume: $vol / ${am(ctx).getStreamMaxVolume(AudioManager.STREAM_RING)}",
        )
        val fault = dnd || mode != AudioManager.RINGER_MODE_NORMAL || vol == 0
        val say = when {
            dnd -> Say("Do Not Disturb is on, so calls are not ringing. Shall I turn it off?",
                "डू नॉट डिस्टर्ब चालू है, इसलिए घंटी नहीं बज रही। क्या मैं इसे बंद कर दूँ?",
                "డూ నాట్ డిస్టర్బ్ ఆన్‌లో ఉంది, అందుకే కాల్ మోగట్లేదు. ఆఫ్ చేయమంటారా?")
            mode != AudioManager.RINGER_MODE_NORMAL -> Say("The phone is on silent. Shall I turn the ringer on?",
                "फ़ोन साइलेंट पर है। क्या मैं घंटी चालू कर दूँ?",
                "ఫోన్ సైలెంట్‌లో ఉంది. రింగ్ ఆన్ చేయమంటారా?")
            vol == 0 -> Say("The ring volume is at zero. Shall I turn it up?",
                "घंटी की आवाज़ शून्य पर है। क्या मैं बढ़ा दूँ?",
                "రింగ్ వాల్యూమ్ సున్నాలో ఉంది. పెంచమంటారా?")
            else -> Say("Sound for calls looks fine. Do Not Disturb is off and the ringer is on.",
                "कॉल की आवाज़ ठीक है। डू नॉट डिस्टर्ब बंद है और घंटी चालू है।",
                "కాల్ సౌండ్ బాగానే ఉంది. డూ నాట్ డిస్టర్బ్ ఆఫ్‌లో ఉంది, రింగ్ ఆన్‌లో ఉంది.")
        }
        return Check(fault, lines, say)
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val n = nm(ctx)
        if ((dndOn(ctx) || am(ctx).ringerMode == AudioManager.RINGER_MODE_SILENT) && !n.isNotificationPolicyAccessGranted) {
            open(ctx, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            return Outcome(false, "Notification policy access not granted: opened its Settings page", ASK_POLICY, opened = true)
        }
        val did = mutableListOf<String>()
        if (dndOn(ctx)) { n.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL); did += "DND off" }
        val a = am(ctx)
        try {
            if (a.ringerMode != AudioManager.RINGER_MODE_NORMAL) { a.ringerMode = AudioManager.RINGER_MODE_NORMAL; did += "ringer normal" }
            if (a.getStreamVolume(AudioManager.STREAM_RING) == 0) {
                a.setStreamVolume(AudioManager.STREAM_RING, (a.getStreamMaxVolume(AudioManager.STREAM_RING) * 0.7).toInt(), 0)
                did += "ring volume 70%"
            }
        } catch (e: SecurityException) {
            return Outcome(false, "Audio change refused: ${e.message}", ASK_POLICY)
        }
        val ok = !detect(ctx, slots).fault
        return Outcome(ok, "Fixed: ${did.joinToString()}; re-check " + if (ok) "passed" else "FAILED",
            if (ok) Say("Done. Calls will ring now.", "हो गया। अब कॉल की घंटी बजेगी।", "అయిపోయింది. ఇప్పుడు కాల్ మోగుతుంది.")
            else Say("I could not fix it fully.", "मैं इसे पूरी तरह ठीक नहीं कर पाया।", "నేను పూర్తిగా సరిచేయలేకపోయాను."))
    }
}

/** "Messages from one app aren't coming." */
object AppNotifications : Recipe {
    override val id = RecipeId.APP_NOTIFICATIONS

    private fun pkg(slots: Map<String, String>) = slots["package"] ?: "com.whatsapp"

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val p = pkg(slots)
        val installed = try { ctx.packageManager.getApplicationInfo(p, 0); true } catch (_: PackageManager.NameNotFoundException) { false }
        if (!installed) {
            return Check(false, listOf("$p: not installed"),
                Say("That app is not on this phone.", "यह ऐप इस फ़ोन पर नहीं है।", "ఆ యాప్ ఈ ఫోన్‌లో లేదు."))
        }
        val dnd = dndOn(ctx)
        val pm = ctx.service<PowerManager>()
        val unrestricted = pm.isIgnoringBatteryOptimizations(p)
        val lines = listOf(
            "App: $p (installed)",
            "Do Not Disturb: " + if (dnd) "ON" else "off",
            "Battery optimisation for app: " + if (unrestricted) "off (good)" else "ON (may stop it in background)",
            "App's notification switch: cannot be read by an app; page opened for the person",
        )
        val say = if (dnd) Say("Do Not Disturb is on, so messages are hidden. Shall I turn it off?",
            "डू नॉट डिस्टर्ब चालू है, इसलिए मैसेज छिप रहे हैं। क्या मैं इसे बंद कर दूँ?",
            "డూ నాట్ డిస్టర్బ్ ఆన్‌లో ఉంది, అందుకే మెసేజులు కనిపించట్లేదు. ఆఫ్ చేయమంటారా?")
        else Say("Shall I open this app's notification page so we can turn notifications on?",
            "क्या मैं इस ऐप का नोटिफिकेशन पेज खोलूँ, ताकि नोटिफिकेशन चालू करें?",
            "ఈ యాప్ నోటిఫికేషన్ పేజీ తెరవమంటారా? అక్కడ నోటిఫికేషన్లు ఆన్ చేద్దాం.")
        // Always offered: the notification switch is the usual cause and cannot be read.
        return Check(true, lines, say)
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        if (dndOn(ctx)) return CallsSilent.fix(ctx, slots)
        val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg(slots))
        val ok = open(ctx, i)
        return Outcome(false, "Opened notification settings for ${pkg(slots)}: $ok", Say(
            "Turn on the switch at the top that says 'Show notifications'.",
            "सबसे ऊपर 'नोटिफिकेशन दिखाएँ' वाला स्विच चालू कीजिए।",
            "పైన 'నోటిఫికేషన్లు చూపించు' అనే స్విచ్ ఆన్ చేయండి."), opened = ok)
    }
}

/** Data Saver, airplane mode, or no network. */
object DataSaver : Recipe {
    override val id = RecipeId.DATA_SAVER

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val cm = ctx.service<ConnectivityManager>()
        val saver = cm.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
        val airplane = Settings.Global.getInt(ctx.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
        val connected = cm.activeNetwork != null
        val lines = listOf(
            "Airplane mode: " + if (airplane) "ON" else "off",
            "Data Saver (as it applies to Bharosa): " + if (saver) "ON" else "off",
            "Active network: " + if (connected) "yes" else "none",
        )
        val say = when {
            airplane -> Say("Airplane mode is on, so there is no internet. Shall I open the internet controls?",
                "एयरप्लेन मोड चालू है, इसलिए इंटरनेट नहीं है। क्या मैं इंटरनेट सेटिंग खोलूँ?",
                "ఎయిర్‌ప్లేన్ మోడ్ ఆన్‌లో ఉంది, అందుకే ఇంటర్నెట్ లేదు. ఇంటర్నెట్ సెట్టింగ్ తెరవమంటారా?")
            saver -> Say("Data Saver is on, so apps can't use the internet in the background. Shall I open it?",
                "डेटा सेवर चालू है, इसलिए ऐप्स पीछे से इंटरनेट नहीं ले पा रहे। क्या मैं इसे खोलूँ?",
                "డేటా సేవర్ ఆన్‌లో ఉంది, అందుకే యాప్‌లకు ఇంటర్నెట్ అందట్లేదు. తెరవమంటారా?")
            !connected -> Say("The phone has no network now. Shall I open the internet controls?",
                "फ़ोन पर अभी कोई नेटवर्क नहीं है। क्या मैं इंटरनेट सेटिंग खोलूँ?",
                "ఫోన్‌కి ఇప్పుడు నెట్‌వర్క్ లేదు. ఇంటర్నెట్ సెట్టింగ్ తెరవమంటారా?")
            else -> Say("Internet looks fine. Data Saver is off.", "इंटरनेट ठीक है। डेटा सेवर बंद है।", "ఇంటర్నెట్ బాగానే ఉంది. డేటా సేవర్ ఆఫ్‌లో ఉంది.")
        }
        return Check(airplane || saver || !connected, lines, say)
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val cm = ctx.service<ConnectivityManager>()
        val saver = cm.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
        // No public setter exists for any of these, so open the closest page.
        val ok = if (saver) open(ctx,
            Intent("android.settings.DATA_SAVER_SETTINGS"),   // AOSP page, not a public constant
            Intent(Settings.ACTION_DATA_USAGE_SETTINGS),
            Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
        else open(ctx, Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY), Intent(Settings.ACTION_WIRELESS_SETTINGS))
        return Outcome(false, "Opened ${if (saver) "Data Saver" else "internet"} page: $ok", if (saver)
            Say("Turn off the Data Saver switch on this page.", "इस पेज पर डेटा सेवर का स्विच बंद कीजिए।", "ఈ పేజీలో డేటా సేవర్ స్విచ్ ఆఫ్ చేయండి.")
        else Say("Turn off airplane mode, or turn on mobile data, on this panel.",
            "इस पैनल पर एयरप्लेन मोड बंद कीजिए, या मोबाइल डेटा चालू कीजिए।",
            "ఈ ప్యానెల్‌లో ఎయిర్‌ప్లేన్ మోడ్ ఆఫ్ చేయండి, లేదా మొబైల్ డేటా ఆన్ చేయండి."), opened = ok)
    }
}

object TextTooSmall : Recipe {
    override val id = RecipeId.TEXT_TOO_SMALL
    private const val TARGET = 1.3f

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val scale = Settings.System.getFloat(ctx.contentResolver, Settings.System.FONT_SCALE, 1f)
        return Check(scale < 1.15f, listOf("Font scale: $scale (target $TARGET)"),
            if (scale < 1.15f) Say("The text is at normal size. Shall I make it bigger?",
                "अक्षर सामान्य आकार में हैं। क्या मैं इन्हें बड़ा कर दूँ?",
                "అక్షరాలు మామూలు సైజులో ఉన్నాయి. పెద్దవి చేయమంటారా?")
            else Say("The text is already large.", "अक्षर पहले से बड़े हैं।", "అక్షరాలు ఇప్పటికే పెద్దగా ఉన్నాయి."))
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        if (!Settings.System.canWrite(ctx)) return askWriteSettings(ctx)
        return try {
            Settings.System.putFloat(ctx.contentResolver, Settings.System.FONT_SCALE, TARGET)
            Outcome(true, "FONT_SCALE written: $TARGET",
                Say("Done. The letters are bigger now.", "हो गया। अब अक्षर बड़े हैं।", "అయిపోయింది. ఇప్పుడు అక్షరాలు పెద్దగా ఉన్నాయి."))
        } catch (e: RuntimeException) {
            // Some Android builds refuse FONT_SCALE to third-party apps. Untested on OriginOS.
            open(ctx, Intent(Settings.ACTION_DISPLAY_SETTINGS))
            Outcome(false, "FONT_SCALE write refused (${e.javaClass.simpleName}); opened Display settings",
                Say("Tap 'Font size' on this page and move it to the right.",
                    "इस पेज पर 'फ़ॉन्ट साइज़' दबाइए और उसे दाईं ओर कीजिए।",
                    "ఈ పేజీలో 'ఫాంట్ సైజ్' నొక్కి కుడివైపుకి జరపండి."), opened = true)
        }
    }
}

object ScreenDim : Recipe {
    override val id = RecipeId.SCREEN_DIM

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val cr = ctx.contentResolver
        val auto = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, 0) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        val level = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 128)
        val timeout = Settings.System.getInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, 60000)
        val dim = !auto && level < 80
        val quick = timeout < 30000
        return Check(dim || quick, listOf(
            "Brightness: $level (auto ${if (auto) "on" else "off"})",
            "Screen timeout: ${timeout / 1000} s",
        ), when {
            dim -> Say("The screen brightness is low. Shall I make it brighter?",
                "स्क्रीन की रोशनी कम है। क्या मैं बढ़ा दूँ?", "స్క్రీన్ వెలుతురు తక్కువగా ఉంది. పెంచమంటారా?")
            quick -> Say("The screen turns off after ${timeout / 1000} seconds. Shall I make it one minute?",
                "स्क्रीन ${timeout / 1000} सेकंड में बंद हो जाती है। क्या मैं इसे एक मिनट कर दूँ?",
                "స్క్రీన్ ${timeout / 1000} సెకన్లలో ఆఫ్ అవుతుంది. ఒక నిమిషం చేయమంటారా?")
            else -> Say("Brightness and screen timeout look fine.", "रोशनी और स्क्रीन टाइमआउट ठीक हैं।", "వెలుతురు, స్క్రీన్ టైమౌట్ బాగానే ఉన్నాయి.")
        })
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        if (!Settings.System.canWrite(ctx)) return askWriteSettings(ctx)
        val cr = ctx.contentResolver
        val did = mutableListOf<String>()
        val auto = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, 0) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        if (!auto && Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 128) < 80) {
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, 200)  // 0-255 on AOSP; OEM scales vary
            did += "brightness 200"
        }
        if (Settings.System.getInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, 60000) < 30000) {
            Settings.System.putInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, 60000)
            did += "timeout 60 s"
        }
        val ok = !detect(ctx, slots).fault
        return Outcome(ok, "Wrote ${did.joinToString()}; re-check " + if (ok) "passed" else "FAILED",
            Say("Done. The screen is brighter and stays on longer.", "हो गया। स्क्रीन अब ज़्यादा रोशन है।", "అయిపోయింది. స్క్రీన్ ఇప్పుడు బాగా కనిపిస్తుంది."))
    }
}

object TorchOn : Recipe {
    override val id = RecipeId.TORCH_ON
    override fun detect(ctx: Context, slots: Map<String, String>) =
        Check(true, listOf("Task: torch"), Say("", "", ""))

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val cam = ctx.service<CameraManager>()
        val camId = cam.cameraIdList.firstOrNull {
            cam.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return Outcome(false, "No camera with a flash", Say("This phone has no torch.", "इस फ़ोन में टॉर्च नहीं है।", "ఈ ఫోన్‌లో టార్చ్ లేదు."))
        cam.setTorchMode(camId, true)
        return Outcome(true, "CameraManager.setTorchMode($camId, true)",
            Say("The torch is on.", "टॉर्च जल गई।", "టార్చ్ వెలిగింది."))
    }
}

object SetAlarm : Recipe {
    override val id = RecipeId.SET_ALARM
    override fun detect(ctx: Context, slots: Map<String, String>) =
        Check(true, listOf("Task: alarm at ${slots["hour"] ?: "?"}:${(slots["minute"] ?: "0").padStart(2, '0')}"), Say("", "", ""))

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val h = slots["hour"]?.toIntOrNull()
            ?: return Outcome(false, "No hour heard", Say("Please say the time too, like 'alarm at 6'.",
                "समय भी बोलिए, जैसे 'सुबह 6 बजे अलार्म'।", "సమయం కూడా చెప్పండి, ఉదాహరణకు 'ఉదయం 6కి అలారం'."))
        val m = slots["minute"]?.toIntOrNull() ?: 0
        val ok = open(ctx, Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, h).putExtra(AlarmClock.EXTRA_MINUTES, m)
            .putExtra(AlarmClock.EXTRA_MESSAGE, "Bharosa").putExtra(AlarmClock.EXTRA_SKIP_UI, true))
        val t = "%d:%02d".format(h, m)
        return Outcome(ok, "AlarmClock.ACTION_SET_ALARM $t: $ok",
            Say("Alarm set for $t.", "$t का अलार्म लग गया।", "$t కి అలారం పెట్టాను."))
    }
}

object VolumeUp : Recipe {
    override val id = RecipeId.VOLUME_UP
    override fun detect(ctx: Context, slots: Map<String, String>) =
        Check(true, listOf("Task: volume up"), Say("", "", ""))

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val a = am(ctx)
        val streams = listOf(AudioManager.STREAM_RING, AudioManager.STREAM_MUSIC, AudioManager.STREAM_VOICE_CALL)
        val before = streams.map { a.getStreamVolume(it) }
        try {
            for (s in streams) {
                val target = maxOf(a.getStreamVolume(s), (a.getStreamMaxVolume(s) * 0.85).toInt())
                a.setStreamVolume(s, target, if (s == AudioManager.STREAM_RING) AudioManager.FLAG_SHOW_UI else 0)
            }
        } catch (e: SecurityException) {
            return Outcome(false, "Volume change refused: ${e.message}", ASK_POLICY)
        }
        val after = streams.map { a.getStreamVolume(it) }
        return Outcome(true, "Ring/media/call volume $before -> $after",
            Say("I turned the volume up.", "मैंने आवाज़ बढ़ा दी।", "వాల్యూమ్ పెంచాను."))
    }
}
