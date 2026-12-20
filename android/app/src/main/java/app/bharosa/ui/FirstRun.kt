package app.bharosa.ui

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.bharosa.Lang
import app.bharosa.access.BharosaAccess
import app.bharosa.core.flow.OnboardStep
import app.bharosa.core.flow.Onboarding
import app.bharosa.core.flow.Primary
import app.bharosa.core.flow.VoiceClaims
import app.bharosa.core.flow.Words
import app.bharosa.service
import app.bharosa.voice.SpeechOut

/**
 * First run, one step per screen (core/flow/Onboarding.kt decides the order
 * and the buttons): 1 the language, then Microphone, Calendar (optional),
 * Do Not Disturb access, Modify system settings, Accessibility (optional),
 * the languages on the phone (ui/LanguageCard.kt), and Start. Step 1 is in
 * all three languages; every later step only in the one chosen.
 *
 * Each step: "STEP 2 OF 8", the title, one sentence of why, whether it is
 * allowed, one white button (Allow, Open the setting, Download, Next or
 * Start) and an outlined Skip. After the person presses the button and comes
 * back allowed (a dialog result or onResume, both call [refresh]), it moves
 * to the next step by itself. Shown until Start; remembered in
 * SharedPreferences. Reopened from the Permissions menu it shows the same
 * steps, opening at the first permission still missing.
 *
 * Phone-only, untested: the Settings pages differ between Android builds
 * (OriginOS included), and the look has not been checked on a screen.
 */
class FirstRun(
    private val activity: Activity,
    lang: Lang = Lang.TE,
    /** Called when the person picks a language on step 1 (save it, load its speech model). */
    private val onLang: (Lang) -> Unit = {},
    /** Reads each step aloud in the chosen language, and tells the Languages step whether a voice is installed. */
    private val voiceOut: SpeechOut? = null,
    /** The step to open at, e.g. [step] of the screen this one replaces; null = the first-run rule (Onboarding.start). */
    startAt: OnboardStep? = null,
    private val onDone: () -> Unit,
) {

    companion object {
        const val PREFS = "bharosa"
        const val KEY_DONE = "first_run_done"
        private const val KEY_MIC_ASKED = "mic_asked"
        const val REQ_MIC = 21
        const val REQ_CALENDAR = 22
        private const val KEY_CAL_ASKED = "calendar_asked"

        fun done(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_DONE, false)
        fun markDone(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_DONE, true).apply()

        fun hasMic(ctx: Context) = ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        fun hasDndAccess(ctx: Context) = ctx.service<NotificationManager>().isNotificationPolicyAccessGranted
        fun canWriteSettings(ctx: Context) = Settings.System.canWrite(ctx)
        fun canReadCalendar(ctx: Context) = ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
    }

    class Item(val title: Words, val why: Words, val granted: () -> Boolean, val open: () -> Unit, val step: OnboardStep? = null)

    val items: List<Item> = listOf(
        Item(
            Words("Microphone", "माइक्रोफ़ोन", "మైక్రోఫోన్"),
            // Review B4: the mic also opens by itself to hear a yes, and the phone's speech service may use the internet.
            VoiceClaims.MIC_WHY,
            { hasMic(activity) },
            ::openMic,
            OnboardStep.MIC,
        ),
        Item(
            Words("Calendar (optional)", "कैलेंडर (ज़रूरी नहीं)", "క్యాలెండర్ (తప్పనిసరి కాదు)"),  // needs native check
            Words(
                "So Bharosa can check that a visit you added was saved. It only reads; it never changes or deletes an event.",
                "ताकि भरोसा देख सके कि आपकी जोड़ी हुई मुलाक़ात सेव हुई। यह सिर्फ़ पढ़ता है, कुछ बदलता या मिटाता नहीं।",  // needs native check
                "మీరు చేర్చిన అపాయింట్‌మెంట్ సేవ్ అయిందో భరోసా చూడడానికి. ఇది చదువుతుంది మాత్రమే, ఏదీ మార్చదు, తొలగించదు.",  // needs native check
            ),
            { canReadCalendar(activity) },
            ::openCalendar,
            OnboardStep.CALENDAR,
        ),
        Item(
            Words("Do Not Disturb access", "डू नॉट डिस्टर्ब की अनुमति", "డూ నాట్ డిస్టర్బ్ అనుమతి"),  // needs native check
            Words(
                "So Bharosa can turn off Do Not Disturb when calls or messages stop coming.",
                "ताकि कॉल या मैसेज न आएँ तो भरोसा 'डू नॉट डिस्टर्ब' बंद कर सके।",                   // needs native check
                "కాల్స్ లేదా మెసేజులు రాకపోతే భరోసా 'డూ నాట్ డిస్టర్బ్' ఆఫ్ చేయడానికి.",                  // needs native check
            ),
            { hasDndAccess(activity) },
            { open(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) },
            OnboardStep.DND,
        ),
        Item(
            Words("Modify system settings", "सिस्टम सेटिंग बदलने की अनुमति", "సిస్టమ్ సెట్టింగ్‌లు మార్చే అనుమతి"),  // needs native check
            Words(
                "So Bharosa can make the letters bigger and the screen brighter when you ask.",
                "ताकि आपके कहने पर भरोसा अक्षर बड़े और स्क्रीन ज़्यादा रोशन कर सके।",               // needs native check
                "మీరు అడిగినప్పుడు భరోసా అక్షరాలు పెద్దవి, స్క్రీన్ ప్రకాశవంతంగా చేయడానికి.",             // needs native check
            ),
            { canWriteSettings(activity) },
            { open(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + activity.packageName))) },
            OnboardStep.WRITE_SETTINGS,
        ),
        Item(
            Words("Accessibility (optional)", "सुलभता (ज़रूरी नहीं)", "యాక్సెసిబిలిటీ (తప్పనిసరి కాదు)"),  // needs native check
            Words(
                "So Bharosa can press a Settings switch for you after you say yes. " +
                    "Bharosa was installed from a file, so Android may grey the switch out. Then: tap Open App info below, " +
                    "tap the three dots at the top, tap Allow restricted settings, and come back here.",
                "ताकि आपके हाँ कहने पर भरोसा सेटिंग का स्विच खुद दबा सके। " +                                                    // needs native check
                    "भरोसा फ़ाइल से इंस्टॉल हुआ है, इसलिए Android स्विच को धुंधला कर सकता है। तब: नीचे 'ऐप की जानकारी खोलें' दबाएँ, " +  // needs native check
                    "ऊपर तीन बिंदु दबाएँ, 'Allow restricted settings' दबाएँ, और यहाँ लौट आएँ।",                                       // needs native check
                "మీరు సరే అన్నాక భరోసా సెట్టింగ్స్ స్విచ్ తనే నొక్కడానికి. " +                                                        // needs native check
                    "భరోసా ఫైల్ నుండి ఇన్‌స్టాల్ అయింది, కాబట్టి Android స్విచ్‌ను బూడిద రంగులో ఆపేయవచ్చు. అప్పుడు: కింద 'యాప్ సమాచారం తెరవండి' నొక్కండి, " +  // needs native check
                    "పైన మూడు చుక్కలు నొక్కండి, 'Allow restricted settings' నొక్కండి, మళ్ళీ ఇక్కడికి రండి.",                           // needs native check
            ),
            { BharosaAccess.enabledInSettings(activity) },
            { open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
            OnboardStep.ACCESSIBILITY,
        ),
    )

    /** The language every step after the first is shown and spoken in. */
    var lang: Lang = lang
        private set

    /** The step on screen now. Pass it as startAt when this screen is rebuilt, so the person keeps their place. */
    var step: OnboardStep = startAt ?: Onboarding.start(reopened = done(activity)) { grantedFor(it) }
        private set

    /** True once the person pressed this step's white button; then coming back allowed moves on by itself. */
    private var pressed = false
    private var closed = false

    private val languages = LanguageCard(activity, lang, voiceOut) { if (step == OnboardStep.LANGUAGES) updateControls() }

    private var body: LinearLayout? = null
    private var stateLine: TextView? = null
    private var primary: Button? = null
    private var skip: Button? = null
    private var appInfo: Button? = null

    private fun item(s: OnboardStep) = items.firstOrNull { it.step == s }
    private fun grantedFor(s: OnboardStep): Boolean = item(s)?.granted?.invoke() ?: false
    private fun Words.now() = get(lang.tag)

    private fun dp(v: Int) = (v * activity.resources.displayMetrics.density).toInt()

    private fun open(i: Intent) {
        try { activity.startActivity(i) } catch (_: ActivityNotFoundException) {
            // Some builds hide the page; the app's own info page is the next best.
            appDetails()
        }
    }

    private fun appDetails() {
        try {
            activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + activity.packageName)))
        } catch (_: ActivityNotFoundException) { }
    }

    /**
     * The microphone is a runtime permission, so ask in place. Once the person
     * has refused with "don't ask again", Android shows no dialog, so open the
     * app's info page instead, where Permissions → Microphone lives.
     */
    private fun openMic() {
        if (hasMic(activity)) return
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val askedBefore = prefs.getBoolean(KEY_MIC_ASKED, false)
        if (askedBefore && !activity.shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
            appDetails()
        } else {
            prefs.edit().putBoolean(KEY_MIC_ASKED, true).apply()
            activity.requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC)
        }
    }

    /** Runtime permission like the mic: ask in place, or the app's info page once Android stops showing the dialog. */
    private fun openCalendar() {
        if (canReadCalendar(activity)) return
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_CAL_ASKED, false) && !activity.shouldShowRequestPermissionRationale(Manifest.permission.READ_CALENDAR)) {
            appDetails()
        } else {
            prefs.edit().putBoolean(KEY_CAL_ASKED, true).apply()
            activity.requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), REQ_CALENDAR)
        }
    }

    /** Call from onResume and after a permission result: the person may have just come back from Settings or a dialog. */
    fun refresh() {
        if (closed) return
        if (Onboarding.advanceOnReturn(step, pressed, grantedFor(step))) {
            go(Onboarding.next(step))
            return
        }
        if (step == OnboardStep.LANGUAGES) languages.refresh()
        updateControls()
    }

    /** Lets go of the language checks; called by Start. Call it too if the screen is dropped without Start. */
    fun close() {
        closed = true
        languages.destroy()
    }

    private fun go(s: OnboardStep) {
        step = s
        pressed = false
        render()
        if (s != OnboardStep.LANGUAGE) voiceOut?.say(lang, "${titleOf(s).now()}. ${whyOf(s).now()}")
    }

    private fun titleOf(s: OnboardStep): Words = when (s) {
        OnboardStep.LANGUAGE -> Onboarding.CHOOSE_LANGUAGE
        OnboardStep.LANGUAGES -> Onboarding.LANGUAGES_TITLE
        OnboardStep.START -> Onboarding.READY_TITLE
        else -> item(s)?.title ?: Words("", "", "")
    }

    private fun whyOf(s: OnboardStep): Words = when (s) {
        OnboardStep.LANGUAGE -> Onboarding.CHOOSE_WHY
        OnboardStep.LANGUAGES -> Onboarding.LANGUAGES_WHY
        OnboardStep.START -> Onboarding.READY_WHY
        else -> item(s)?.why ?: Words("", "", "")
    }

    private fun missingLanguage() = languages.missing(lang)

    private fun press(p: Primary) {
        when (p) {
            Primary.ALLOW, Primary.OPEN_SETTING -> { pressed = true; item(step)?.open?.invoke() }
            Primary.DOWNLOAD -> languages.download(lang)
            Primary.NEXT -> go(Onboarding.next(step))
            Primary.START -> { markDone(activity); close(); onDone() }
            Primary.NONE -> {}
        }
    }

    private fun pickLanguage(l: Lang) {
        lang = l
        languages.lang = l
        // Move on first, so a screen rebuilt by onLang (startAt = step) opens at the microphone.
        go(Onboarding.next(OnboardStep.LANGUAGE))
        onLang(l)
    }

    /** The state line, the white button and Skip, read again from the phone. */
    private fun updateControls() {
        val k = Kit(activity)
        val granted = grantedFor(step)
        val missing = step == OnboardStep.LANGUAGES && missingLanguage()
        stateLine?.apply {
            when {
                step.isPermission -> {
                    text = (if (granted) Onboarding.ALLOWED else Onboarding.NOT_YET).now()
                    setTextColor(if (granted) k.onSurface else k.muted)
                    visibility = View.VISIBLE
                }
                step == OnboardStep.START -> {
                    text = summary()
                    setTextColor(k.onSurface)
                    visibility = View.VISIBLE
                }
                else -> visibility = View.GONE
            }
        }
        val p = Onboarding.primary(step, granted, missing)
        primary?.apply {
            visibility = if (p == Primary.NONE) View.GONE else View.VISIBLE
            text = Onboarding.label(p).now()
            setOnClickListener { press(p) }
        }
        skip?.visibility = if (Onboarding.showSkip(step, granted, missing)) View.VISIBLE else View.GONE
        appInfo?.visibility = if (step == OnboardStep.ACCESSIBILITY && !granted) View.VISIBLE else View.GONE
    }

    /** Start screen: each permission with ✓ or ○, and what skipping the microphone means. */
    private fun summary(): String {
        val lines = Onboarding.PERMISSIONS.map { s ->
            (if (grantedFor(s)) "✓ " else "○ ") + (item(s)?.title?.now() ?: s.name)
        }
        val noMic = if (OnboardStep.MIC in Onboarding.missingNeeded { grantedFor(it) }) "\n\n" + Onboarding.NO_MIC_LINE.now() else ""
        return lines.joinToString("\n") + noMic
    }

    /** The screen: a column on the blueprint grid, rebuilt for each step. */
    fun view(): View {
        val k = Kit(activity)
        val col = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(36))
        }
        body = col
        render()
        return ScrollView(activity).apply {
            background = k.grid()
            isFillViewport = true
            addView(col)
        }
    }

    private fun render() {
        val col = body ?: return
        val k = Kit(activity)
        col.removeAllViews()
        stateLine = null; primary = null; skip = null; appInfo = null

        if (Onboarding.showBack(step)) {
            col.addView(k.button("‹ " + Onboarding.BACK.now(), Kit.Style.OUTLINED, 20f) { go(Onboarding.back(step)) },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(64)))
        }

        val first = step == OnboardStep.LANGUAGE
        val stepWords = Onboarding.stepOf(step)
        col.addView(k.eyebrow(if (first) "${stepWords.te} · ${stepWords.hi} · ${stepWords.en}" else stepWords.now()))
        val title = titleOf(step)
        val why = whyOf(step)
        col.addView(k.text(if (first) "${title.te}\n${title.hi}\n${title.en}" else title.now(), 30f, bold = true).apply {
            if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
            setPadding(0, 0, 0, dp(10))
        })
        col.addView(k.text(if (first) "${why.te}\n${why.hi}\n${why.en}" else why.now(), if (first) 20f else 22f, color = k.muted)
            .apply { setPadding(0, 0, 0, dp(14)) })

        when (step) {
            OnboardStep.LANGUAGE -> for (l in Lang.entries) {
                val chosen = done(activity) && l == lang
                col.addView(k.button((if (chosen) "✓ " else "") + l.label, Kit.Style.TONAL, 30f) { pickLanguage(l) }.apply {
                    contentDescription = l.label + if (chosen) ", chosen" else ""
                }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(96)).apply { topMargin = dp(14) })
            }
            OnboardStep.LANGUAGES -> col.addView(languages.view(), k.matchWrap(4))
            else -> {}
        }

        val state = k.text("", 22f, bold = true).apply { setPadding(0, dp(10), 0, dp(10)) }
        stateLine = state
        col.addView(state)

        val bottom = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val p = k.button("", Kit.Style.FILLED, 24f) {}
        primary = p
        bottom.addView(p, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(84)).apply { topMargin = dp(12) })
        val info = k.button(Onboarding.APP_INFO.now(), Kit.Style.TONAL, 22f) { appDetails() }
        appInfo = info
        bottom.addView(info, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(72)).apply { topMargin = dp(12) })
        val s = k.button(Onboarding.SKIP.now(), Kit.Style.OUTLINED, 22f) { go(Onboarding.next(step)) }
        skip = s
        bottom.addView(s, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(72)).apply { topMargin = dp(12) })
        col.addView(bottom, k.matchWrap(8))

        updateControls()
        col.post { (col.parent as? ScrollView)?.scrollTo(0, 0) }
    }
}
