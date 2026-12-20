package app.bharosa

import android.content.ActivityNotFoundException
import android.content.Context
import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.provider.Settings
import app.bharosa.access.BharosaAccess
import app.bharosa.core.RecipeId
import app.bharosa.core.fix.Alarm
import app.bharosa.core.fix.AlarmPlan
import app.bharosa.core.fix.AppNotif
import app.bharosa.core.fix.AppNotifAction
import app.bharosa.core.fix.AppBattery
import app.bharosa.core.fix.AppBatteryState
import app.bharosa.core.fix.Common
import app.bharosa.core.fix.Display
import app.bharosa.core.fix.DisplayChange
import app.bharosa.core.fix.Event
import app.bharosa.core.fix.EventPlan
import app.bharosa.core.fix.Filter
import app.bharosa.core.fix.FontState
import app.bharosa.core.fix.Network
import app.bharosa.core.fix.Permission
import app.bharosa.core.fix.Result
import app.bharosa.core.fix.Risk
import app.bharosa.core.fix.Route
import app.bharosa.core.fix.ScreenState
import app.bharosa.core.fix.Sound
import app.bharosa.core.fix.SoundChange
import app.bharosa.core.fix.SoundState
import app.bharosa.core.fix.Storage
import app.bharosa.core.fix.StorageAction
import app.bharosa.core.fix.StorageState
import app.bharosa.core.fix.Tri
import app.bharosa.core.fix.Verdict
import app.bharosa.recipes.Apply
import app.bharosa.recipes.Intents
import app.bharosa.recipes.Read
import app.bharosa.recipes.PhoneIntents
import app.bharosa.recipes.PhoneRead
import app.bharosa.recipes.SensorRecipe
import app.bharosa.core.fix.Bluetooth
import app.bharosa.core.fix.CallFamily
import app.bharosa.core.fix.Keyboard
import app.bharosa.core.fix.KeyboardCause
import app.bharosa.core.fix.OpenApp
import app.bharosa.core.fix.Reminder
import app.bharosa.core.fix.ReminderPlan
import app.bharosa.core.fix.ReminderWay
import app.bharosa.core.fix.Rotate
import app.bharosa.core.fix.RotateState
import app.bharosa.core.fix.Sensor
import app.bharosa.core.fix.Timer
import app.bharosa.core.fix.TimerPlan
import app.bharosa.core.fix.TodayCalendar
import app.bharosa.core.fix.Wifi
import java.time.LocalDateTime

/** Lines Bharosa speaks, in the three languages of version one. */
data class Say(val en: String, val hi: String, val te: String) {
    fun get(lang: Lang) = when (lang) { Lang.EN -> en; Lang.HI -> hi; Lang.TE -> te }
}

internal fun Tri.say() = Say(en, hi, te)

/** What a recipe found before touching anything. From verify(), `fault` true means the re-check FAILED. */
data class Check(
    val fault: Boolean,
    val readout: List<String>,   // shown on the step readout, in English, for judges
    val say: Say,                // spoken to the person
)

private fun Verdict.check() = Check(result == Result.FAIL, readout, say.say())

/** What a recipe did. `opened` means a Settings page is now on screen for the person. */
data class Outcome(val done: Boolean, val readout: String, val say: Say, val opened: Boolean = false)

/**
 * A tested recipe: detect the fault through a public API, then fix it with
 * the most direct API the platform allows (executor order in stack.md §3).
 * Where Android gives no API the recipe opens the exact Settings page and
 * says which switch to press. With Bharosa's accessibility service on
 * (access/BharosaAccess.kt), APP_NOTIFICATIONS presses that switch itself
 * after the yes, then reads it back.
 *
 * Decisions live in core/fix (pure Kotlin, JVM-tested); a recipe here only
 * reads the phone, calls the decision and applies it. All of it is
 * phone-only and untested on a real phone.
 */
interface Recipe {
    val id: RecipeId
    /** Every recipe waits for a yes (spoken or tapped) before it changes anything. See core Risk. */
    val needsYes: Boolean get() = Risk.needsYes(id)
    fun detect(ctx: Context, slots: Map<String, String>): Check
    fun fix(ctx: Context, slots: Map<String, String>): Outcome
    /** Reads the state again after a fix; the readout starts "Verify: PASS", "Verify: FAIL" or "Verify: CANNOT READ". */
    fun verify(ctx: Context, slots: Map<String, String>): Check = detect(ctx, slots)
    /**
     * Puts back what the last fix changed, from values remembered in memory
     * (lost if the app process dies). Null means this recipe cannot undo.
     */
    fun undo(ctx: Context): Outcome? = null
}

object Recipes {
    val all: Map<RecipeId, Recipe> = listOf(
        CallsSilent, AppNotifications, MessagesLate, DataSaver, TextTooSmall, ScreenDim, PhoneFull,
        TorchOn, SetAlarm, VolumeUp, CalendarAdd, Navigate,
        BluetoothAudio, WifiOff, MicBlocked, CameraBlocked, RotateStuck, KeyboardLanguage,
        TimerTask, ReminderTask, OpenAppTask, CallFamilyTask, CalendarToday,
    ).associateBy { it.id }

    /** Big-button labels for ladder step 4, when nothing was understood. */
    val labels: Map<RecipeId, Say> = mapOf(
        RecipeId.CALLS_SILENT to Say("Calls not ringing", "कॉल की घंटी नहीं बज रही", "కాల్ మోగట్లేదు"),
        RecipeId.APP_NOTIFICATIONS to Say("WhatsApp messages not coming", "व्हाट्सएप मैसेज नहीं आ रहे", "వాట్సాప్ మెసేజులు రావట్లేదు"),
        RecipeId.MESSAGES_LATE to Say("Messages come late", "मैसेज देर से आते हैं", "మెసేజులు ఆలస్యంగా వస్తున్నాయి"),   // needs native check
        RecipeId.DATA_SAVER to Say("Internet not working", "इंटरनेट नहीं चल रहा", "ఇంటర్నెట్ రావట్లేదు"),
        RecipeId.TEXT_TOO_SMALL to Say("Text too small", "अक्षर छोटे हैं", "అక్షరాలు చిన్నగా ఉన్నాయి"),
        RecipeId.SCREEN_DIM to Say("Screen too dark", "स्क्रीन अंधेरी है", "స్క్రీన్ చీకటిగా ఉంది"),
        RecipeId.PHONE_FULL to Say("Phone is full", "फ़ोन भर गया है", "ఫోన్ నిండిపోయింది"),   // needs native check
        RecipeId.TORCH_ON to Say("Turn on torch", "टॉर्च जलाओ", "టార్చ్ వెయ్యి"),
        RecipeId.SET_ALARM to Say("Alarm at 6 in the morning", "सुबह 6 बजे अलार्म", "ఉదయం 6కి అలారం"),
        RecipeId.VOLUME_UP to Say("Louder", "आवाज़ बढ़ाओ", "వాల్యూమ్ పెంచు"),
        RecipeId.CALENDAR_ADD to Say("Add a doctor's visit",
            "डॉक्टर की मुलाक़ात जोड़ो",          // needs native check
            "డాక్టర్ దగ్గరికి వెళ్ళడం చేర్చు"),    // needs native check
        RecipeId.NAVIGATE to Say("Way to the hospital",
            "अस्पताल का रास्ता",                 // needs native check
            "ఆసుపత్రికి దారి"),                  // needs native check
        // Added 20 Dec. Taps use BigButtons.slots (timer 5 minutes, open WhatsApp, call my son). // needs native check (hi, te)
        RecipeId.BLUETOOTH_AUDIO to Say("Earphones not connecting", "ईयरफ़ोन नहीं जुड़ रहे", "ఇయర్‌ఫోన్లు కనెక్ట్ అవ్వట్లేదు"),
        RecipeId.WIFI_OFF to Say("Wi-Fi not working", "वाई-फ़ाई नहीं चल रहा", "వై-ఫై పనిచేయట్లేదు"),
        RecipeId.MIC_BLOCKED to Say("Microphone not working", "माइक नहीं चल रहा", "మైక్ పనిచేయట్లేదు"),
        RecipeId.CAMERA_BLOCKED to Say("Camera not working", "कैमरा नहीं चल रहा", "కెమెరా పనిచేయట్లేదు"),
        RecipeId.ROTATE_STUCK to Say("Screen doesn't turn", "स्क्रीन नहीं घूमती", "స్క్రీన్ తిరగట్లేదు"),
        RecipeId.KEYBOARD_LANGUAGE to Say("Keyboard language", "कीबोर्ड की भाषा", "కీబోర్డ్ భాష"),
        RecipeId.TIMER to Say("Timer for 5 minutes", "5 मिनट का टाइमर", "5 నిమిషాల టైమర్"),
        RecipeId.REMINDER to Say("Remind me of something", "कुछ याद दिलाओ", "ఏదైనా గుర్తు చేయి"),
        RecipeId.OPEN_APP to Say("Open WhatsApp", "व्हाट्सएप खोलो", "వాట్సాప్ తెరువు"),
        RecipeId.CALL_FAMILY to Say("Call my son", "बेटे को फ़ोन करो", "అబ్బాయికి కాల్ చేయి"),
        RecipeId.CALENDAR_TODAY to Say("Today's calendar", "आज का कैलेंडर", "ఈరోజు క్యాలెండర్"),
    )
}

/** Starts the first intent some app answers. Never throws. */
internal fun open(ctx: Context, vararg intents: Intent): Boolean = open(ctx, intents.toList())

/** Back from a guided page: stop the guide and add how it ended to the readout. The setting itself was read by [c]. */
internal fun guidedVerify(c: Check): Check {
    val end = BharosaAccess.stopGuide() ?: return c
    return c.copy(readout = c.readout + "Guide: ${end.readout}")
}

internal fun open(ctx: Context, intents: List<Intent>): Boolean {
    for (i in intents) {
        try {
            ctx.startActivity(Intent(i).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return true
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        }
    }
    return false
}

/** Opens the page where the person grants `p` once. */
private fun askPermission(ctx: Context, p: Permission): Outcome {
    val ok = open(ctx, Intents.permissionPage(ctx, p))
    return Outcome(false, "${p.readout} not granted: " + (if (ok) "opened its Settings page" else "could not open its Settings page"),
        Common.ask(p).say(), opened = ok)
}

private fun nothingToUndo() = Outcome(false, "Undo: nothing remembered from a fix", Common.NOTHING_TO_UNDO.say())

/** Do Not Disturb, silent or vibrate mode, or ring volume at zero. */
object CallsSilent : Recipe {
    override val id = RecipeId.CALLS_SILENT
    @Volatile private var before: SoundState? = null

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val p = Sound.decide(Read.sound(ctx))
        return Check(p.fault, p.readout, p.say.say())
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val s = Read.sound(ctx)
        val p = Sound.decide(s)
        if (!p.fault) return Outcome(true, "Nothing to change: " + p.readout.last(), p.say.say())
        p.blockedBy?.let { return askPermission(ctx, it) }
        before = s
        val did = try { Apply.sound(ctx, p.changes) } catch (e: SecurityException) {
            // Some builds refuse a ringer or volume change even with access; ask for it again.
            return askPermission(ctx, Permission.NOTIFICATION_POLICY).let {
                it.copy(readout = "Audio change refused (${e.message}); " + it.readout)
            }
        }
        val v = Sound.verify(Read.sound(ctx))
        return Outcome(v.result == Result.PASS, "Fixed: ${did.joinToString()}; " + v.readout.joinToString(), v.say.say())
    }

    override fun verify(ctx: Context, slots: Map<String, String>) = Sound.verify(Read.sound(ctx)).check()

    override fun undo(ctx: Context): Outcome {
        val b = before ?: return nothingToUndo()
        val changes = Sound.undo(b, Read.sound(ctx))
        return try {
            val did = Apply.sound(ctx, changes)
            before = null
            Outcome(true, "Undo: " + did.ifEmpty { listOf("nothing differed") }.joinToString(), Common.UNDONE.say())
        } catch (e: SecurityException) {
            Outcome(false, "Undo refused: ${e.message}", Common.NOT_FULLY.say())
        }
    }
}

/** "Messages from one app aren't coming." */
object AppNotifications : Recipe {
    override val id = RecipeId.APP_NOTIFICATIONS
    @Volatile private var lastAction: AppNotifAction? = null
    @Volatile private var filterBefore: Filter? = null
    /** A tap job was armed by the last fix; verify reads its end. */
    @Volatile private var tapArmed = false

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val p = AppNotif.decide(Read.appNotif(ctx, AppNotif.packageFrom(slots)), canTap = BharosaAccess.connected())
        return Check(p.fault, p.readout, p.say.say())
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val pkg = AppNotif.packageFrom(slots)
        val s = Read.appNotif(ctx, pkg)
        val canTap = BharosaAccess.connected()
        val p = AppNotif.decide(s, canTap)
        tapArmed = false
        val action = p.action ?: return Outcome(false, p.readout.last(), p.say.say())
        p.blockedBy?.let { return askPermission(ctx, it) }
        lastAction = action
        return when (action) {
            AppNotifAction.TurnOffDnd -> {
                filterBefore = s.filter
                try {
                    Apply.sound(ctx, listOf(SoundChange.SetFilter(Filter.ALL)))
                } catch (e: SecurityException) {
                    return askPermission(ctx, Permission.NOTIFICATION_POLICY)
                }
                val v = AppNotif.verify(action, Read.appNotif(ctx, pkg))
                Outcome(v.result == Result.PASS, "Fixed: ${action.readout}; " + v.readout.joinToString(), v.say.say())
            }
            is AppNotifAction.OpenAppNotificationPage -> {
                // With the accessibility service on, arm the tap job first so it sees the page open.
                val tap = canTap && BharosaAccess.arm(AppNotif.tapWant(s), AppNotif.PRESSING, AppNotif.guideWant(s))
                val ok = open(ctx, Intents.appNotifications(action.pkg))
                if (tap && !ok) BharosaAccess.takeEnd()   // stops the job
                tapArmed = tap && ok
                Outcome(false, "${action.readout}: " + (if (ok) "opened" else "no page answered") +
                    (if (tapArmed) "; accessibility service will press the switch" else ""),
                    (if (!ok) Common.NOT_FULLY else if (tapArmed) AppNotif.PRESSING else AppNotif.GUIDE).say(), opened = ok)
            }
        }
    }

    override fun verify(ctx: Context, slots: Map<String, String>): Check {
        val s = Read.appNotif(ctx, AppNotif.packageFrom(slots))
        val action = lastAction ?: AppNotif.decide(s).action ?: return detect(ctx, slots)
        if (tapArmed) {
            tapArmed = false
            val end = BharosaAccess.takeEnd()
            val v = AppNotif.verifyTap(action, s, end)
            return Check(v.result == Result.FAIL, v.readout + listOfNotNull(BharosaAccess.lastDetail.takeIf { end != null && it.isNotEmpty() }?.let { "Tap: $it" }), v.say.say())
        }
        return AppNotif.verify(action, s).check()
    }

    override fun undo(ctx: Context): Outcome {
        val f = filterBefore ?: return nothingToUndo()
        if (f == Filter.UNKNOWN) return nothingToUndo()
        return try {
            val did = Apply.sound(ctx, listOf(SoundChange.SetFilter(f)))
            filterBefore = null
            Outcome(true, "Undo: " + did.joinToString(), Common.UNDONE.say())
        } catch (e: SecurityException) {
            Outcome(false, "Undo refused: ${e.message}", Common.NOT_FULLY.say())
        }
    }
}

/** Data Saver, airplane mode, or no network. No public setter for any of them, so it opens the page. */
/**
 * Messages late: battery optimisation holds the app until it is opened.
 * Reads it (PowerManager), opens the app's own page after the yes and says
 * to tap Unrestricted; the person taps it. Verify reads it back.
 */
object MessagesLate : Recipe {
    override val id = RecipeId.MESSAGES_LATE

    private fun state(ctx: Context, slots: Map<String, String>): AppBatteryState {
        val s = Read.appNotif(ctx, AppNotif.packageFrom(slots))
        return AppBatteryState(s.packageName, s.appName, s.installed, s.ignoringBatteryOptimizations)
    }

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val p = AppBattery.decide(state(ctx, slots))
        return Check(p.fault, p.readout, p.say.say())
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val s = state(ctx, slots)
        val p = AppBattery.decide(s)
        if (!p.fault) return Outcome(true, "Nothing to change: " + p.readout.last(), p.say.say())
        // Guided mode when the accessibility service is on: it points at each control and speaks the step.
        val guided = BharosaAccess.connected() && BharosaAccess.guide(AppBattery.guideWant(s))
        val ok = open(ctx, Intents.appBattery(s.packageName))
        if (guided && !ok) BharosaAccess.stopGuide()
        return Outcome(false, "Opened ${s.packageName} app page: $ok" + (if (guided && ok) "; guided mode points at each step" else ""),
            (if (!ok) Common.NOT_FULLY else if (guided) Common.GUIDING else p.guide!!).say(), opened = ok)
    }

    override fun verify(ctx: Context, slots: Map<String, String>) = guidedVerify(AppBattery.verify(state(ctx, slots)).check())
    // undo: null. The person chose the setting on the page.
}

object DataSaver : Recipe {
    override val id = RecipeId.DATA_SAVER

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val p = Network.decide(Read.net(ctx))
        return Check(p.fault, p.readout, p.say.say())
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val p = Network.decide(Read.net(ctx))
        val page = p.page ?: return Outcome(true, "Nothing to change: online, Data Saver off", p.say.say())
        val want = Network.guideWant(page)
        val guided = want != null && BharosaAccess.connected() && BharosaAccess.guide(want)
        val ok = open(ctx, Intents.netPage(page))
        if (guided && !ok) BharosaAccess.stopGuide()
        return Outcome(false, "Opened $page page: $ok" + (if (guided && ok) "; guided mode points at the switch" else ""),
            (if (!ok) Common.NOT_FULLY else if (guided) Common.GUIDING else p.guide!!).say(), opened = ok)
    }

    override fun verify(ctx: Context, slots: Map<String, String>) = guidedVerify(Network.verify(Read.net(ctx)).check())
    // undo: null. Bharosa changed nothing; the person used the switch.
}

object TextTooSmall : Recipe {
    override val id = RecipeId.TEXT_TOO_SMALL
    @Volatile private var before: FontState? = null

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val p = Display.decideFont(Read.font(ctx))
        return Check(p.fault, p.readout, p.say.say())
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val s = Read.font(ctx)
        val p = Display.decideFont(s)
        if (!p.fault) return Outcome(true, "Nothing to change: font scale ${s.scale}", p.say.say())
        p.blockedBy?.let { return askPermission(ctx, it) }
        before = s
        val did = try { Apply.display(ctx, p.changes) } catch (e: RuntimeException) {
            // Some Android builds refuse FONT_SCALE to third-party apps. Untested on OriginOS.
            before = null
            val ok = open(ctx, Intent(Settings.ACTION_DISPLAY_SETTINGS))
            return Outcome(false, "FONT_SCALE write refused (${e.javaClass.simpleName}); opened Display settings: $ok",
                Display.FONT_BY_HAND.say(), opened = ok)
        }
        val v = Display.verifyFont(Read.font(ctx))
        return Outcome(v.result == Result.PASS, "Wrote ${did.joinToString()}; " + v.readout.joinToString(), v.say.say())
    }

    override fun verify(ctx: Context, slots: Map<String, String>) = Display.verifyFont(Read.font(ctx)).check()

    override fun undo(ctx: Context): Outcome {
        val b = before ?: return nothingToUndo()
        return undoDisplay(ctx, Display.undoFont(b, Read.font(ctx))) { before = null }
    }
}

private fun undoDisplay(ctx: Context, changes: List<DisplayChange>, forget: () -> Unit): Outcome =
    if (!Settings.System.canWrite(ctx)) Outcome(false, "Undo: WRITE_SETTINGS no longer granted", Common.NOT_FULLY.say())
    else try {
        val did = Apply.display(ctx, changes)
        forget()
        Outcome(true, "Undo: " + did.ifEmpty { listOf("nothing differed") }.joinToString(), Common.UNDONE.say())
    } catch (e: RuntimeException) {
        Outcome(false, "Undo refused: ${e.javaClass.simpleName}", Common.NOT_FULLY.say())
    }

object ScreenDim : Recipe {
    override val id = RecipeId.SCREEN_DIM
    @Volatile private var before: ScreenState? = null

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val p = Display.decideScreen(Read.screen(ctx))
        return Check(p.fault, p.readout, p.say.say())
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val s = Read.screen(ctx)
        val p = Display.decideScreen(s)
        if (!p.fault) return Outcome(true, "Nothing to change", p.say.say())
        p.blockedBy?.let { return askPermission(ctx, it) }
        before = s
        val did = try { Apply.display(ctx, p.changes) } catch (e: RuntimeException) {
            return Outcome(false, "Settings write refused (${e.javaClass.simpleName})", Common.NOT_FULLY.say())
        }
        val v = Display.verifyScreen(Read.screen(ctx))
        return Outcome(v.result == Result.PASS, "Wrote ${did.joinToString()}; " + v.readout.joinToString(), v.say.say())
    }

    override fun verify(ctx: Context, slots: Map<String, String>) = Display.verifyScreen(Read.screen(ctx)).check()

    override fun undo(ctx: Context): Outcome {
        val b = before ?: return nothingToUndo()
        return undoDisplay(ctx, Display.undoScreen(b, Read.screen(ctx))) { before = null }
    }
}

/**
 * Phone full. After the yes, asks Android to move videos older than a year
 * to the bin (MediaStore.createTrashRequest): Android shows its own dialog,
 * so nothing moves without a second tap on Allow, and the bin keeps them
 * about 30 days. No undo here; the person restores from Photos or Files.
 */
object PhoneFull : Recipe {
    override val id = RecipeId.PHONE_FULL
    const val TRASH_REQUEST = 4107
    @Volatile private var before: StorageState? = null
    @Volatile private var action: StorageAction? = null

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val p = Storage.decide(Read.storage(ctx))
        return Check(p.fault, p.readout, p.say.say())
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val uris = mutableListOf<Uri>()
        val s = Read.storage(ctx, uris)
        val p = Storage.decide(s)
        if (!p.fault) return Outcome(true, "Nothing to change: " + Storage.readout(s).first(), p.say.say())
        p.blockedBy?.let { return askVideos(ctx) }
        before = s
        action = p.action
        if (p.action == StorageAction.TRASH_OLD_VIDEOS && Build.VERSION.SDK_INT >= 30 && uris.isNotEmpty() && ctx is Activity) {
            try {
                val pi = MediaStore.createTrashRequest(ctx.contentResolver, uris, true)
                ctx.startIntentSenderForResult(pi.intentSender, TRASH_REQUEST, null, 0, 0, 0)
                return Outcome(false, "Asked Android to move ${uris.size} videos to the bin; its dialog is up",
                    Storage.ANDROID_ASKS.say(), opened = true)
            } catch (e: IntentSender.SendIntentException) {
            } catch (e: RuntimeException) {
            }
        }
        action = StorageAction.OPEN_STORAGE_PAGE
        val ok = open(ctx, Intents.storagePage())
        return Outcome(false, "Opened storage page: $ok", (if (ok) Storage.PAGE_GUIDE else Common.NOT_FULLY).say(), opened = ok)
    }

    /** READ_MEDIA_VIDEO is a runtime permission: Android's own prompt from the activity, else the app page. */
    private fun askVideos(ctx: Context): Outcome {
        if (ctx is Activity) {
            ctx.requestPermissions(arrayOf(Read.videoPermission()), TRASH_REQUEST + 1)
            return Outcome(false, "${Permission.VIDEOS.readout} not granted: asked with Android's prompt",
                Common.ask(Permission.VIDEOS).say(), opened = true)
        }
        return askPermission(ctx, Permission.VIDEOS)
    }

    override fun verify(ctx: Context, slots: Map<String, String>): Check {
        val b = before
        val a = action
        val now = Read.storage(ctx)
        if (b == null || a == null) return Storage.verify(StorageAction.OPEN_STORAGE_PAGE, now, now).check()
        return Storage.verify(a, b, now).check()
    }
    // undo: null. The bin is Android's; Photos or Files puts videos back for 30 days.
}

object TorchOn : Recipe {
    override val id = RecipeId.TORCH_ON
    @Volatile private var litCamera: String? = null

    override fun detect(ctx: Context, slots: Map<String, String>) =
        Check(true, listOf("Task: torch"), Say("", "", ""))

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val noTorch = Say("This phone has no torch.", "इस फ़ोन में टॉर्च नहीं है।", "ఈ ఫోన్‌లో టార్చ్ లేదు.")
        return try {
            val cam = ctx.service<CameraManager>()
            val camId = cam.cameraIdList.firstOrNull {
                cam.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return Outcome(false, "No camera with a flash", noTorch)
            cam.setTorchMode(camId, true)
            litCamera = camId
            Outcome(true, "CameraManager.setTorchMode($camId, true)", Say("The torch is on.", "टॉर्च जल गई।", "టార్చ్ వెలిగింది."))
        } catch (e: CameraAccessException) {
            // The camera is busy (another app has it) or disabled by policy.
            Outcome(false, "Torch refused: CameraAccessException ${e.reason}", Say("The torch is busy right now. Please try again.",
                "टॉर्च अभी किसी और काम में है। फिर से कोशिश कीजिए।",       // needs native check
                "టార్చ్ ఇప్పుడు వేరే పనిలో ఉంది. మళ్ళీ ప్రయత్నించండి."))     // needs native check
        } catch (e: IllegalArgumentException) {
            Outcome(false, "Torch refused: ${e.message}", noTorch)
        }
    }

    override fun undo(ctx: Context): Outcome {
        val camId = litCamera ?: return nothingToUndo()
        return try {
            ctx.service<CameraManager>().setTorchMode(camId, false)
            litCamera = null
            Outcome(true, "CameraManager.setTorchMode($camId, false)", Say("The torch is off.",
                "टॉर्च बंद हो गई।",     // needs native check
                "టార్చ్ ఆపేశాను."))      // needs native check
        } catch (e: Exception) {
            Outcome(false, "Torch off refused: ${e.javaClass.simpleName}", Common.NOT_FULLY.say())
        }
    }
}

object VolumeUp : Recipe {
    override val id = RecipeId.VOLUME_UP
    private val streams = listOf(AudioManager.STREAM_RING, AudioManager.STREAM_MUSIC, AudioManager.STREAM_VOICE_CALL)
    @Volatile private var before: List<Int>? = null

    override fun detect(ctx: Context, slots: Map<String, String>) =
        Check(true, listOf("Task: volume up"), Say("", "", ""))

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val a = ctx.service<AudioManager>()
        val was = streams.map { a.getStreamVolume(it) }
        before = was
        try {
            for (s in streams) {
                val target = maxOf(a.getStreamVolume(s), (a.getStreamMaxVolume(s) * 0.85).toInt())
                a.setStreamVolume(s, target, if (s == AudioManager.STREAM_RING) AudioManager.FLAG_SHOW_UI else 0)
            }
        } catch (e: SecurityException) {
            return Outcome(false, "Volume change refused: ${e.message}", Common.ASK_POLICY.say())
        }
        val after = streams.map { a.getStreamVolume(it) }
        return Outcome(true, "Ring/media/call volume $was -> $after",
            Say("I turned the volume up.", "मैंने आवाज़ बढ़ा दी।", "వాల్యూమ్ పెంచాను."))
    }

    override fun undo(ctx: Context): Outcome {
        val b = before ?: return nothingToUndo()
        val a = ctx.service<AudioManager>()
        return try {
            streams.zip(b).forEach { (s, v) -> a.setStreamVolume(s, v, 0) }
            before = null
            Outcome(true, "Undo: ring/media/call volume -> $b", Common.UNDONE.say())
        } catch (e: SecurityException) {
            Outcome(false, "Undo refused: ${e.message}", Common.NOT_FULLY.say())
        }
    }
}

/** Alarm, once or every day (slot repeat=daily), with a label such as "BP tablet". Creates something, so it waits for a yes. */
object SetAlarm : Recipe {
    override val id = RecipeId.SET_ALARM
    @Volatile private var last: AlarmPlan? = null

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val d = Alarm.plan(slots)
        // No hour: fault=false, so the screen says ASK_TIME and waits for a new request.
        return Check(d.plan != null, d.readout, d.say.say())
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val d = Alarm.plan(slots)
        val p = d.plan ?: return Outcome(false, d.readout.joinToString(), d.say.say())
        val ok = open(ctx, Intents.alarm(p))
        if (ok) last = p
        // Not verified here: the clock app sets the alarm after this returns. Call verify() a moment later.
        return Outcome(ok, "AlarmClock.ACTION_SET_ALARM ${p.readout}, days ${p.days}: " + if (ok) "sent" else "no clock app answered",
            (if (ok) Alarm.done(p) else Common.NOT_FULLY).say())
    }

    override fun verify(ctx: Context, slots: Map<String, String>): Check {
        val p = last ?: Alarm.plan(slots).plan ?: return detect(ctx, slots)
        return Alarm.verify(p, LocalDateTime.now(), Read.nextAlarm(ctx)).check()
    }

    /** No public API deletes an alarm: open the alarm list and say how. */
    override fun undo(ctx: Context): Outcome {
        if (last == null) return nothingToUndo()
        val ok = open(ctx, Intents.showAlarms())
        return Outcome(false, "No public API deletes an alarm; ACTION_SHOW_ALARMS: " + if (ok) "opened" else "no clock app answered",
            (if (ok) Alarm.UNDO_BY_HAND else Common.NOT_FULLY).say(), opened = ok)
    }
}

/** "Add my eye doctor on Friday": opens the calendar's new-event page filled in. Creates something, so it waits for a yes. */
object CalendarAdd : Recipe {
    override val id = RecipeId.CALENDAR_ADD
    private const val KEEP_MS = 10 * 60 * 1000L
    /** The plan read back in detect, reused by fix so the event is exactly what the person said yes to. */
    @Volatile private var readBack: Triple<Map<String, String>, EventPlan, Long>? = null

    private fun plan(slots: Map<String, String>): EventPlan {
        val r = readBack
        if (r != null && r.first == slots && System.currentTimeMillis() - r.third < KEEP_MS) return r.second
        return Event.plan(slots, LocalDateTime.now()).plan
    }

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val d = Event.plan(slots, LocalDateTime.now())
        readBack = Triple(slots, d.plan, System.currentTimeMillis())
        return Check(true, d.readout, d.say.say())
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val p = plan(slots)
        val ok = open(ctx, Intents.event(p))
        return Outcome(false, "ACTION_INSERT Events ${p.readout}: " + if (ok) "calendar opened, waits for Save" else "no calendar app answered",
            (if (ok) Event.guide(p) else Common.NOT_FULLY).say(), opened = ok)
    }

    /** On return from the calendar app: PASS when the event is in CalendarContract (needs the optional READ_CALENDAR). */
    override fun verify(ctx: Context, slots: Map<String, String>): Check {
        val p = plan(slots)
        return Event.verify(p, java.time.ZoneId.systemDefault(), Read.calendar(ctx, p)).check()
    }
    // undo: null. The event exists only once the person taps Save, and Bharosa only reads the calendar; it never deletes events.
}

/** "Route to the hospital": opens a maps app. Like every recipe it waits for a yes first (Risk). */
object Navigate : Recipe {
    override val id = RecipeId.NAVIGATE

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val p = Route.plan(slots)
        return Check(true, listOf("Task: route to '${p.query}' (${p.geoUri})"), Route.say(p).say())
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val p = Route.plan(slots)
        val ok = open(ctx, Intents.route(p))
        return Outcome(ok, "ACTION_VIEW ${p.geoUri} (fallbacks: ${p.navigationUri}, maps web search): " + if (ok) "opened" else "no app answered",
            (if (ok) Route.say(p) else Route.NO_MAPS).say(), opened = ok)
    }
    // verify: the default (detect). Whether the map found a route cannot be read. undo: null.
}

// ---- added 20 Dec: six phone fixes and five everyday tasks (core/fix Radio, Privacy, Rotate, Keyboard, Tasks) ----

/** Earphones not connecting: Bluetooth off, the earphones not connected, or none paired. No app may switch Bluetooth, so it opens the page. */
object BluetoothAudio : Recipe {
    override val id = RecipeId.BLUETOOTH_AUDIO

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val p = Bluetooth.decide(PhoneRead.bt(ctx))
        return Check(p.fault, p.readout, p.say.say())
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val s = PhoneRead.bt(ctx)
        val p = Bluetooth.decide(s)
        if (!p.fault) return Outcome(true, "Nothing to change: " + p.readout.last(), p.say.say())
        val want = Bluetooth.guideWant(s)
        val guided = want != null && BharosaAccess.connected() && BharosaAccess.guide(want)
        val ok = open(ctx, PhoneIntents.bluetooth())
        if (guided && !ok) BharosaAccess.stopGuide()
        return Outcome(false, "Opened Bluetooth page (${p.cause}): $ok" + (if (guided && ok) "; guided mode points at the step" else ""),
            (if (!ok) Common.NOT_FULLY else if (guided) Common.GUIDING else p.guide!!).say(), opened = ok)
    }

    override fun verify(ctx: Context, slots: Map<String, String>) = guidedVerify(Bluetooth.verify(PhoneRead.bt(ctx)).check())
    // undo: null. The person used the switch or tapped the earphones.
}

/** Wi-Fi off, not joined, or joined with no internet. Opens the Wi-Fi panel (Settings.Panel.ACTION_WIFI). */
object WifiOff : Recipe {
    override val id = RecipeId.WIFI_OFF

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val p = Wifi.decide(PhoneRead.wifi(ctx))
        return Check(p.fault, p.readout, p.say.say())
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val p = Wifi.decide(PhoneRead.wifi(ctx))
        val cause = p.cause ?: return Outcome(true, "Nothing to change: " + p.readout.last(), p.say.say())
        val want = Wifi.guideWant(cause)
        val guided = want != null && BharosaAccess.connected() && BharosaAccess.guide(want)
        val ok = open(ctx, PhoneIntents.wifi())
        if (guided && !ok) BharosaAccess.stopGuide()
        return Outcome(false, "Opened Wi-Fi panel ($cause): $ok" + (if (guided && ok) "; guided mode points at the switch" else ""),
            (if (!ok) Common.NOT_FULLY else if (guided) Common.GUIDING else p.guide!!).say(), opened = ok)
    }

    override fun verify(ctx: Context, slots: Map<String, String>) = guidedVerify(Wifi.verify(PhoneRead.wifi(ctx)).check())
    // undo: null. The person used the panel.
}

/** "They can't hear me on WhatsApp": the app's microphone permission, or Android 12's microphone switch. */
object MicBlocked : Recipe {
    override val id = RecipeId.MIC_BLOCKED
    private val r = SensorRecipe(Sensor.MIC)
    override fun detect(ctx: Context, slots: Map<String, String>) = r.detect(ctx, slots)
    override fun fix(ctx: Context, slots: Map<String, String>) = r.fix(ctx, slots)
    override fun verify(ctx: Context, slots: Map<String, String>) = r.verify(ctx, slots)
    // undo: null. Android keeps the permission choice for the person.
}

/** "The camera is black in WhatsApp": the app's camera permission, or Android 12's camera switch. */
object CameraBlocked : Recipe {
    override val id = RecipeId.CAMERA_BLOCKED
    private val r = SensorRecipe(Sensor.CAMERA)
    override fun detect(ctx: Context, slots: Map<String, String>) = r.detect(ctx, slots)
    override fun fix(ctx: Context, slots: Map<String, String>) = r.fix(ctx, slots)
    override fun verify(ctx: Context, slots: Map<String, String>) = r.verify(ctx, slots)
    // undo: null.
}

/** Auto-rotate: ACCELEROMETER_ROTATION through WRITE_SETTINGS, read back, and put back on undo. */
object RotateStuck : Recipe {
    override val id = RecipeId.ROTATE_STUCK
    @Volatile private var before: RotateState? = null

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val p = Rotate.decide(PhoneRead.rotate(ctx), Rotate.wantsStill(slots))
        return Check(p.fault, p.readout, p.say.say())
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val s = PhoneRead.rotate(ctx)
        val still = Rotate.wantsStill(slots)
        val p = Rotate.decide(s, still)
        val to = p.to ?: return Outcome(true, "Nothing to change: auto-rotate ${s.auto}", p.say.say())
        p.blockedBy?.let { return askPermission(ctx, it) }
        before = s
        try { PhoneRead.setRotate(ctx, to) } catch (e: RuntimeException) {
            before = null
            val ok = open(ctx, Intent(Settings.ACTION_DISPLAY_SETTINGS))
            return Outcome(false, "ACCELEROMETER_ROTATION write refused (${e.javaClass.simpleName}); opened Display settings: $ok",
                Common.NOT_FULLY.say(), opened = ok)
        }
        val v = Rotate.verify(PhoneRead.rotate(ctx), still)
        return Outcome(v.result == Result.PASS, "Wrote ACCELEROMETER_ROTATION ${if (to) 1 else 0}; " + v.readout.joinToString(), v.say.say())
    }

    override fun verify(ctx: Context, slots: Map<String, String>) = Rotate.verify(PhoneRead.rotate(ctx), Rotate.wantsStill(slots)).check()

    override fun undo(ctx: Context): Outcome {
        val b = before ?: return nothingToUndo()
        val back = Rotate.undo(b, PhoneRead.rotate(ctx)) ?: run { before = null; return Outcome(true, "Undo: nothing differed", Common.UNDONE.say()) }
        if (!Settings.System.canWrite(ctx)) return Outcome(false, "Undo: WRITE_SETTINGS no longer granted", Common.NOT_FULLY.say())
        return try {
            PhoneRead.setRotate(ctx, back)
            before = null
            Outcome(true, "Undo: ACCELEROMETER_ROTATION -> ${if (back) 1 else 0}", Common.UNDONE.say())
        } catch (e: RuntimeException) {
            Outcome(false, "Undo refused: ${e.javaClass.simpleName}", Common.NOT_FULLY.say())
        }
    }
}

/** Keyboard language: the picker when the language is added, else the keyboard's language page (guided). */
object KeyboardLanguage : Recipe {
    override val id = RecipeId.KEYBOARD_LANGUAGE

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val p = Keyboard.decide(PhoneRead.keyboard(ctx), Keyboard.want(slots))
        return Check(p.fault, p.readout, p.say.say())
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val want = Keyboard.want(slots)
        val p = Keyboard.decide(PhoneRead.keyboard(ctx), want)
        val cause = p.cause ?: return Outcome(true, "Nothing to change: " + p.readout.last(), p.say.say())
        if (cause == KeyboardCause.SWITCH) {
            // Android's own keyboard picker, over Bharosa (it shows only while Bharosa is in front).
            return try {
                ctx.service<android.view.inputmethod.InputMethodManager>().showInputMethodPicker()
                Outcome(false, "InputMethodManager.showInputMethodPicker: shown", p.guide!!.say(), opened = true)
            } catch (e: RuntimeException) {
                val ok = open(ctx, PhoneIntents.keyboardLanguages(PhoneRead.keyboardId(ctx)))
                Outcome(false, "Keyboard picker refused (${e.javaClass.simpleName}); opened keyboard settings: $ok",
                    (if (ok) Keyboard.guide(KeyboardCause.ADD, want!!) else Common.NOT_FULLY).say(), opened = ok)
            }
        }
        val w = Keyboard.guideWant(cause, want!!)
        val guided = w != null && BharosaAccess.connected() && BharosaAccess.guide(w)
        val ok = open(ctx, PhoneIntents.keyboardLanguages(PhoneRead.keyboardId(ctx)))
        if (guided && !ok) BharosaAccess.stopGuide()
        return Outcome(false, "Opened the keyboard's language settings: $ok" + (if (guided && ok) "; guided mode points at each step" else ""),
            (if (!ok) Common.NOT_FULLY else if (guided) Common.GUIDING else p.guide!!).say(), opened = ok)
    }

    override fun verify(ctx: Context, slots: Map<String, String>): Check {
        val want = Keyboard.want(slots) ?: return detect(ctx, slots)
        return guidedVerify(Keyboard.verify(want, PhoneRead.keyboard(ctx)).check())
    }
    // undo: null. The person chose the language.
}

/** "Timer for 10 minutes": AlarmClock.ACTION_SET_TIMER. No public read of timers, so no read-back; undo asks the clock to dismiss it. */
object TimerTask : Recipe {
    override val id = RecipeId.TIMER
    @Volatile private var last: TimerPlan? = null

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val d = Timer.plan(slots)
        return Check(d.plan != null, d.readout, d.say.say())
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val d = Timer.plan(slots)
        val p = d.plan ?: return Outcome(false, d.readout.joinToString(), d.say.say())
        val ok = open(ctx, PhoneIntents.timer(p))
        if (ok) last = p
        return Outcome(ok, "AlarmClock.ACTION_SET_TIMER ${p.readout}: " + if (ok) "sent" else "no clock app answered",
            (if (ok) Timer.done(p) else Common.NOT_FULLY).say())
    }

    override fun undo(ctx: Context): Outcome {
        if (last == null) return nothingToUndo()
        val ok = open(ctx, PhoneIntents.dismissTimer())
        if (ok) last = null
        return Outcome(ok, "AlarmClock.ACTION_DISMISS_TIMER: " + if (ok) "sent" else "no clock app answered",
            (if (ok) Timer.UNDONE else Common.NOT_FULLY).say())
    }
}

/** "Remind me to pay the bill tomorrow at 5": an alarm with that label within a day, else a calendar entry. Read back first. */
object ReminderTask : Recipe {
    override val id = RecipeId.REMINDER
    private const val KEEP_MS = 10 * 60 * 1000L
    /** The plan read back in detect, reused by fix so it is exactly what the person said yes to. */
    @Volatile private var readBack: Triple<Map<String, String>, ReminderPlan, Long>? = null
    @Volatile private var last: ReminderPlan? = null

    private fun plan(slots: Map<String, String>): ReminderPlan? {
        val r = readBack
        if (r != null && r.first == slots && System.currentTimeMillis() - r.third < KEEP_MS) return r.second
        return Reminder.plan(slots, LocalDateTime.now()).plan
    }

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val d = Reminder.plan(slots, LocalDateTime.now())
        d.plan?.let { readBack = Triple(slots, it, System.currentTimeMillis()) }
        return Check(d.plan != null, d.readout, d.say.say())
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val p = plan(slots) ?: Reminder.plan(slots, LocalDateTime.now()).let { return Outcome(false, it.readout.joinToString(), it.say.say()) }
        val today = java.time.LocalDate.now()
        return when (p.way) {
            ReminderWay.ALARM -> {
                val ok = open(ctx, Intents.alarm(p.alarm))
                if (ok) last = p
                Outcome(ok, "AlarmClock.ACTION_SET_ALARM ${p.readout}: " + if (ok) "sent" else "no clock app answered",
                    (if (ok) Reminder.done(p, today) else Common.NOT_FULLY).say())
            }
            ReminderWay.CALENDAR -> {
                val ok = open(ctx, Intents.event(p.event))
                if (ok) last = p
                Outcome(false, "ACTION_INSERT Events ${p.readout}: " + if (ok) "calendar opened, waits for Save" else "no calendar app answered",
                    (if (ok) Event.guide(p.event) else Common.NOT_FULLY).say(), opened = ok)
            }
        }
    }

    override fun verify(ctx: Context, slots: Map<String, String>): Check {
        val p = last ?: plan(slots) ?: return detect(ctx, slots)
        val zone = java.time.ZoneId.systemDefault()
        return Reminder.verify(p, LocalDateTime.now(), Read.nextAlarm(ctx), zone,
            if (p.way == ReminderWay.CALENDAR) Read.calendar(ctx, p.event, zone) else null).check()
    }

    /** An alarm: no public API deletes one, so the alarm list opens. A calendar entry stays (Bharosa never deletes events). */
    override fun undo(ctx: Context): Outcome {
        val p = last ?: return nothingToUndo()
        if (p.way == ReminderWay.CALENDAR) return Outcome(false, "Undo: a calendar entry stays; Bharosa never deletes events", Common.NOT_FULLY.say())
        val ok = open(ctx, Intents.showAlarms())
        return Outcome(false, "No public API deletes an alarm; ACTION_SHOW_ALARMS: " + if (ok) "opened" else "no clock app answered",
            (if (ok) Alarm.UNDO_BY_HAND else Common.NOT_FULLY).say(), opened = ok)
    }
}

/** "Open WhatsApp": launches an AppBook app. Payment and bank apps are only opened; Bharosa never acts inside them. */
object OpenAppTask : Recipe {
    override val id = RecipeId.OPEN_APP

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val p = OpenApp.plan(slots)
        val app = p.app ?: return Check(false, listOf("Task: open an app; no known app named (${p.asked ?: "none"})"), OpenApp.WHICH.say())
        val pkg = PhoneRead.installed(ctx, app)
            ?: return Check(false, listOf("Task: open ${app.name}; not installed (${app.packages.joinToString()})"), OpenApp.notInstalled(app.name).say())
        return Check(true, listOf("Task: open ${app.name} ($pkg)" + if (p.handOver) "; money app: only opened, never acted in" else ""),
            OpenApp.ask(p).say())
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val p = OpenApp.plan(slots)
        val pkg = PhoneRead.installed(ctx, p.app) ?: return Outcome(false, "No installed package for ${p.asked}", OpenApp.WHICH.say())
        val launch = PhoneIntents.launch(ctx, pkg) ?: return Outcome(false, "$pkg has no launcher page", Common.NOT_FULLY.say())
        val ok = open(ctx, launch)
        return Outcome(ok, "Launched $pkg: $ok" + if (p.handOver) " (hand-over app: Bharosa does nothing inside it)" else "",
            (if (ok) OpenApp.opened(p) else Common.NOT_FULLY).say(), opened = ok)
    }
    // verify: the default (detect); RecipeBridge gives OPEN_APP no read-back. undo: null (Bharosa can't close another app).
}

/** "Call my son": the dialer opens with the number (ACTION_DIAL); the person presses call. Bharosa never calls. */
object CallFamilyTask : Recipe {
    override val id = RecipeId.CALL_FAMILY

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val c = CallFamily.callee(slots)
        val p = CallFamily.plan(c, if (c.any) PhoneRead.number(ctx, c) else null, PhoneRead.canReadContacts(ctx))
        return Check(c.any, p.readout, p.say.say())
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val c = CallFamily.callee(slots)
        val n = PhoneRead.number(ctx, c)
        if (n != null) {
            val ok = open(ctx, PhoneIntents.dial(n.number))
            return Outcome(ok, "ACTION_DIAL …${CallFamily.lastDigits(n.number)} (${n.source}): " + if (ok) "dialer open, waits for the person's press" else "no dialer answered",
                (if (ok) CallFamily.dialed(c) else Common.NOT_FULLY).say(), opened = ok)
        }
        val ok = open(ctx, PhoneIntents.contacts())
        return Outcome(false, "No number for ${c.relation ?: c.name}; opened contacts: $ok", (if (ok) CallFamily.CONTACTS_OPEN else Common.NOT_FULLY).say(), opened = ok)
    }
    // verify: none (a call can't be read back). undo: null (nothing changed until the person presses call).
}

/** "What is on my calendar today?": reads CalendarContract.Instances (optional READ_CALENDAR) and reads the day out after a yes. */
object CalendarToday : Recipe {
    override val id = RecipeId.CALENDAR_TODAY
    const val CALENDAR_REQUEST = 4207

    override fun detect(ctx: Context, slots: Map<String, String>): Check {
        val today = java.time.LocalDate.now()
        val day = TodayCalendar.date(slots, today)
        val (fault, lines, say) = TodayCalendar.decide(PhoneRead.dayEvents(ctx, day), day, today)
        return Check(fault, lines, say.say())
    }

    override fun fix(ctx: Context, slots: Map<String, String>): Outcome {
        val day = TodayCalendar.date(slots, java.time.LocalDate.now())
        val events = PhoneRead.dayEvents(ctx, day)
        if (events == null) {
            // Android's own prompt from the activity, else the app page. Optional: nothing else needs it.
            (ctx as? Activity)?.let {
                it.requestPermissions(arrayOf(android.Manifest.permission.READ_CALENDAR), CALENDAR_REQUEST)
                return Outcome(false, "READ_CALENDAR not granted: asked with Android's prompt", Common.ASK_POLICY.say(), opened = true)
            }
            val ok = open(ctx, PhoneIntents.appPage(ctx.packageName))
            return Outcome(false, "READ_CALENDAR not granted: app page opened: $ok", Common.ASK_POLICY.say(), opened = ok)
        }
        return Outcome(true, "Read ${events.size} event(s) for $day aloud", TodayCalendar.summary(events).say())
    }
    // verify: none (nothing changed). undo: null.
}
