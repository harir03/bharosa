package app.bharosa.ui2.app

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.Settings
import android.speech.tts.TextToSpeech
import app.bharosa.Lang
import app.bharosa.core.RecipeId
import app.bharosa.core.check.AiCheck
import app.bharosa.core.check.ScamCheck
import app.bharosa.core.flow.Parts
import app.bharosa.core.flow.VoiceClaims
import app.bharosa.core.flow.Words
import app.bharosa.core.ui.ActivityLog
import app.bharosa.core.ui.CheckVerdict
import app.bharosa.core.ui.TrustedAsk
import app.bharosa.model.CloudEngine
import app.bharosa.model.PickedModel
import app.bharosa.ui.FirstRun
import app.bharosa.ui2.contracts.ActivityFeed
import app.bharosa.ui2.contracts.Channel
import app.bharosa.ui2.contracts.CheckOutcome
import app.bharosa.ui2.contracts.Checked
import app.bharosa.ui2.contracts.DownloadItem
import app.bharosa.ui2.contracts.DownloadState
import app.bharosa.ui2.contracts.FeedEntry
import app.bharosa.ui2.contracts.OnboardingController
import app.bharosa.ui2.contracts.PermissionItem
import app.bharosa.ui2.contracts.ScreenCheck
import app.bharosa.ui2.contracts.TrustedPeople
import app.bharosa.ui2.contracts.TrustedPerson
import app.bharosa.ui2.contracts.Unsubscribe
import java.io.File

/*
 * Simple adapters so the new screens run today. Each one is meant to be
 * replaced by the full part another worker builds, through the same contract
 * (ui2/contracts/Contracts.kt). Phone-only, untested.
 */

/** Listeners for an adapter, called on the main thread. */
private class Listeners {
    private val all = mutableListOf<() -> Unit>()
    fun add(l: () -> Unit): Unsubscribe { all += l; return Unsubscribe { all -= l } }
    fun fire() = all.toList().forEach { it() }
}

/**
 * "What I did" over files/steps.jsonl (core/ui/ActivityLog). Undo is offered on
 * the newest change only, while the Flow can still undo it; Open goes to the
 * Settings page or app where the change was made.
 */
class StepLogFeed(private val ctx: Context, private val file: File, private val canUndoNow: () -> Boolean) : ActivityFeed {
    var onUndo: () -> Unit = {}
    private val listeners = Listeners()
    private var last: List<ActivityLog.Entry> = emptyList()

    private fun id(e: ActivityLog.Entry) = "${e.atMillis}-${e.request}"

    override fun entries(limit: Int): List<FeedEntry> {
        val lines = tail(file, TAIL_BYTES)
        last = ActivityLog.parse(lines, limit)
        val newestChange = last.firstOrNull { it.changed }
        return last.map { e ->
            val id = e.recipe?.let { runCatching { RecipeId.valueOf(it) }.getOrNull() }
            FeedEntry(
                id = id(e), atMillis = e.atMillis,
                title = id?.let { Parts.NAMES[it] } ?: Words(e.heard ?: "—", e.heard ?: "—", e.heard ?: "—"),
                heard = e.heard, status = ActivityLog.status(e.ending), changed = e.changed,
                canUndo = e === newestChange && e === last.first() && canUndoNow(),
                canOpen = id != null && place(id) != null,
            )
        }
    }

    override fun undo(id: String) { if (last.firstOrNull()?.let(::id) == id) onUndo(); listeners.fire() }

    override fun open(id: String) {
        val e = last.firstOrNull { id(it) == id } ?: return
        val r = e.recipe?.let { runCatching { RecipeId.valueOf(it) }.getOrNull() } ?: return
        val i = place(r) ?: return
        try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: ActivityNotFoundException) { } catch (_: SecurityException) { }
    }

    override fun observe(onChange: () -> Unit): Unsubscribe = listeners.add(onChange)

    /** The last [bytes] of the log as lines (the log only grows), dropping the first, cut line. */
    private fun tail(f: File, bytes: Long): List<String> = try {
        if (!f.isFile) emptyList() else java.io.RandomAccessFile(f, "r").use { r ->
            val start = (r.length() - bytes).coerceAtLeast(0)
            r.seek(start)
            val buf = ByteArray((r.length() - start).toInt())
            r.readFully(buf)
            String(buf, Charsets.UTF_8).lines().let { if (start > 0) it.drop(1) else it }
        }
    } catch (_: Exception) { emptyList() }

    private companion object { const val TAIL_BYTES = 512L * 1024 }

    /** Where a change of this kind can be seen and changed by hand. */
    private fun place(id: RecipeId): Intent? = when (id) {
        RecipeId.CALLS_SILENT, RecipeId.VOLUME_UP, RecipeId.APP_NOTIFICATIONS -> Intent(Settings.ACTION_SOUND_SETTINGS)
        RecipeId.TEXT_TOO_SMALL, RecipeId.SCREEN_DIM -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
        RecipeId.DATA_SAVER -> Intent(Settings.ACTION_WIRELESS_SETTINGS)
        RecipeId.MESSAGES_LATE -> Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        RecipeId.PHONE_FULL -> Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
        RecipeId.SET_ALARM -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
        RecipeId.CALENDAR_ADD -> Intent(Intent.ACTION_VIEW, Uri.parse("content://com.android.calendar/time/${System.currentTimeMillis()}"))
        else -> null
    }
}

/**
 * Setup with no pointer: each permission opens its page (the full controller
 * from the onboarding worker adds the guided cursor). Downloads: the phone's
 * voice per language, the offline model file, and whether cloud AI is on.
 */
class BasicSetup(private val act: Activity, private val hasVoice: (Lang) -> Boolean?) : OnboardingController {
    private val listeners = Listeners()

    override fun permissions(): List<PermissionItem> = listOf(
        PermissionItem("mic", Words("Microphone", "माइक्रोफ़ोन", "మైక్రోఫోన్"), VoiceClaims.MIC_WHY, FirstRun.hasMic(act), false),
        PermissionItem("dnd", Words("Do Not Disturb access", "डू नॉट डिस्टर्ब की अनुमति", "డూ నాట్ డిస్టర్బ్ అనుమతి"),   // needs native check
            Words("So Bharosa can make calls ring again.", "ताकि भरोसा कॉल की घंटी वापस ला सके।", "కాల్స్ మళ్ళీ మోగేలా చేయడానికి."), FirstRun.hasDndAccess(act), false),   // needs native check
        PermissionItem("write", Words("Change system settings", "सिस्टम सेटिंग बदलना", "సిస్టమ్ సెట్టింగ్‌లు మార్చడం"),   // needs native check
            Words("For bigger letters and a brighter screen.", "बड़े अक्षर और तेज़ रोशनी के लिए।", "పెద్ద అక్షరాలు, ఎక్కువ వెలుతురు కోసం."), FirstRun.canWriteSettings(act), false),   // needs native check
        PermissionItem("access", Words("Press switches for you", "आपके लिए बटन दबाना", "మీ కోసం స్విచ్‌లు నొక్కడం"),   // needs native check
            Words("Accessibility: after your yes, Bharosa presses one switch. Optional.", "सुलभता: आपकी हाँ के बाद भरोसा एक बटन दबाता है। ज़रूरी नहीं।", "యాక్సెసిబిలిటీ: మీ అవును తర్వాత భరోసా ఒక స్విచ్ నొక్కుతుంది. తప్పనిసరి కాదు."),   // needs native check
            app.bharosa.access.BharosaAccess.enabledInSettings(act), true),
        PermissionItem("calendar", Words("Calendar (read only)", "कैलेंडर (सिर्फ़ पढ़ना)", "క్యాలెండర్ (చదవడానికి మాత్రమే)"),   // needs native check
            Words("To check a visit you added was saved. Optional.", "जोड़ी हुई मुलाक़ात सेव हुई या नहीं, यह देखने के लिए। ज़रूरी नहीं।", "చేర్చిన అపాయింట్‌మెంట్ సేవ్ అయిందో చూడడానికి. తప్పనిసరి కాదు."),   // needs native check
            FirstRun.canReadCalendar(act), true),
    )

    override fun guide(key: String) {
        when (key) {
            "mic" -> act.requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), Session.REQ_MIC + 50)
            "calendar" -> act.requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), Session.REQ_MIC + 51)
            "dnd" -> open(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            "write" -> open(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + act.packageName)))
            "access" -> open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    }

    override fun downloads(langTag: String): List<DownloadItem> {
        val langs = Lang.entries.map { l ->
            val v = hasVoice(l)
            DownloadItem("voice-${l.tag}", Words("${l.label} voice", "${l.label} आवाज़", "${l.label} గొంతు"),   // needs native check
                when (v) { true -> DownloadState.DONE; false -> DownloadState.WAITING; null -> DownloadState.NOT_ON_PHONE })
        }
        val gemma = PickedModel(act).there
        val cloud = CloudEngine.enabled(act)
        return langs + listOf(
            DownloadItem("gemma", Words("Offline AI (Gemma)", "ऑफ़लाइन AI (जेम्मा)", "ఆఫ్‌లైన్ AI (జెమ్మా)"), if (gemma) DownloadState.DONE else DownloadState.WAITING),
            DownloadItem("cloud", Words("Cloud AI (uses internet)", "क्लाउड AI (इंटरनेट)", "క్లౌడ్ AI (ఇంటర్నెట్)"), if (cloud) DownloadState.DONE else DownloadState.NOT_ON_PHONE, null, if (cloud) "ON" else "OFF"),
        )
    }

    override fun startDownload(key: String) {
        when {
            key.startsWith("voice-") -> open(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA), Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
            key == "gemma" -> open(PickedModel(act).browserIntent())
        }
    }

    override val finished: Boolean get() = FirstRun.done(act)
    override fun finish() { FirstRun.markDone(act); listeners.fire() }
    override fun observe(onChange: () -> Unit): Unsubscribe = listeners.add(onChange)

    private fun open(vararg intents: Intent) {
        for (i in intents) try { act.startActivity(i); return } catch (_: ActivityNotFoundException) { } catch (_: SecurityException) { }
    }
}

/**
 * Trusted people picked from the phone's contacts (the picker grants read
 * access to the one number picked; no contacts permission). Kept in this
 * app's preferences, never sent anywhere. Asking opens WhatsApp or SMS with
 * the message ready; the person presses Send.
 */
class ContactsTrusted(private val act: Activity) : TrustedPeople {
    private val listeners = Listeners()
    private val prefs = act.getSharedPreferences("trusted", Context.MODE_PRIVATE)
    private class Row(val p: TrustedPerson, val number: String)

    private fun rows(): List<Row> = prefs.getString("people", "").orEmpty().lines().filter { it.isNotBlank() }.mapNotNull { l ->
        val f = l.split('\t')
        if (f.size < 5) null else Row(TrustedPerson(f[0], f[1], f[2].ifBlank { null }, runCatching { Channel.valueOf(f[3]) }.getOrDefault(Channel.SMS)), f[4])
    }

    private fun save(r: List<Row>) {
        prefs.edit().putString("people", r.joinToString("\n") { listOf(it.p.id, clean(it.p.name), clean(it.p.relation.orEmpty()), it.p.channel.name, clean(it.number)).joinToString("\t") }).apply()
        listeners.fire()
    }

    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ')

    override fun list(): List<TrustedPerson> = rows().map { it.p }

    override fun addFromContacts() {
        try { @Suppress("DEPRECATION") act.startActivityForResult(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI), Session.REQ_CONTACT) }
        catch (_: ActivityNotFoundException) { }
    }

    /** The picker's answer: the name and number of one phone entry. WhatsApp when it is installed, else SMS. */
    fun onPicked(uri: Uri?) {
        uri ?: return
        val cols = arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER)
        val (name, number) = try {
            act.contentResolver.query(uri, cols, null, null, null)?.use { c -> if (c.moveToFirst()) (c.getString(0) ?: "") to (c.getString(1) ?: "") else null }
        } catch (_: Exception) { null } ?: return
        if (number.isBlank()) return
        val wa = try { act.packageManager.getPackageInfo("com.whatsapp", 0); true } catch (_: PackageManager.NameNotFoundException) { false }
        save(rows() + Row(TrustedPerson(System.currentTimeMillis().toString(), name.ifBlank { number }, null, if (wa) Channel.WHATSAPP else Channel.SMS), number))
    }

    override fun move(id: String, up: Boolean) {
        val r = rows().toMutableList()
        val i = r.indexOfFirst { it.p.id == id }
        val j = if (up) i - 1 else i + 1
        if (i < 0 || j !in r.indices) return
        r[i] = r[j].also { r[j] = r[i] }
        save(r)
    }

    override fun remove(id: String) = save(rows().filter { it.p.id != id })

    override fun prepareAsk(person: TrustedPerson, about: TrustedAsk.About, message: String): Boolean {
        val n = rows().firstOrNull { it.p.id == person.id }?.number ?: return false
        val digits = n.filter { it.isDigit() || it == '+' }
        val i = when (person.channel) {
            // WhatsApp's own send link, handled inside WhatsApp: the chat opens with the text typed in, not sent.
            Channel.WHATSAPP -> Intent(Intent.ACTION_VIEW, Uri.parse("whatsapp://send?phone=${digits.trimStart('+')}&text=${Uri.encode(message)}")).setPackage("com.whatsapp")
            Channel.SMS -> Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$digits")).putExtra("sms_body", message)
        }
        return try { act.startActivity(i); true } catch (_: ActivityNotFoundException) { false }
    }

    override fun observe(onChange: () -> Unit): Unsubscribe = listeners.add(onChange)
}

/**
 * The scam check and AI-or-not through core/check, as MainActivity does them:
 * the checklist first, then the on-phone model's opinion ([opinion], blocking,
 * may be null) which can only add a warning. The screen behind Bharosa is read
 * through the accessibility service; a screen with a password field is not read.
 */
class BasicCheck(private val act: Activity, private val opinion: (String) -> ScamCheck.Verdict?) : ScreenCheck {
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    override fun checkScreen(done: (CheckOutcome) -> Unit) {
        val fw = app.bharosa.access.BharosaAccess.frontWords()
        when {
            fw == null -> done(nothing(ScamCheck.NOTHING_TO_READ))
            fw.privateScreen || fw.text == null -> done(nothing(ScamCheck.PRIVATE_SCREEN))
            else -> checkText(fw.text, fromScreen = true, done = done)
        }
    }

    private fun nothing(w: Words) = CheckOutcome(TrustedAsk.About.SCAM, Checked.Nothing,
        app.bharosa.core.ui.Verdict(app.bharosa.core.ui.ScreenWords.CANT_CHECK, app.bharosa.core.ui.Tone.PLAIN, listOf(w)), w)

    override fun checkText(text: String, fromScreen: Boolean, done: (CheckOutcome) -> Unit) {
        val rules = ScamCheck.check(text)
        Thread {
            val r = ScamCheck.withModel(rules, try { opinion(text) } catch (_: Exception) { null })
            main.post { if (!act.isDestroyed) done(CheckOutcome(TrustedAsk.About.SCAM, Checked.Message(text, fromScreen), CheckVerdict.of(r), ScamCheck.words(r))) }
        }.start()
    }

    override fun checkPhoto(bytes: ByteArray, fromScreen: Boolean, done: (CheckOutcome) -> Unit) {
        val r = AiCheck.check(bytes)
        done(CheckOutcome(TrustedAsk.About.AI_PHOTO, Checked.Photo(bytes, fromScreen), CheckVerdict.of(r), AiCheck.words(r)))
    }
}
