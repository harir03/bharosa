package app.bharosa

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.bharosa.core.Confirm
import app.bharosa.core.KeywordPicker
import app.bharosa.core.Ladder
import app.bharosa.core.Matcher
import app.bharosa.core.RecipeId
import app.bharosa.core.Stage
import app.bharosa.core.Step
import app.bharosa.core.flow.BigButtons
import app.bharosa.core.flow.Did
import app.bharosa.core.flow.Flow
import app.bharosa.core.flow.FlowPort
import app.bharosa.core.flow.Found
import app.bharosa.core.flow.Meter
import app.bharosa.core.flow.MeterSample
import app.bharosa.core.flow.NetCalls
import app.bharosa.core.flow.Readout
import app.bharosa.core.flow.Reply
import app.bharosa.core.flow.Summary
import app.bharosa.core.flow.TypedInput
import app.bharosa.core.flow.VoiceClaims
import app.bharosa.core.model.GemmaPrompt
import app.bharosa.core.model.GemmaReply
import app.bharosa.core.model.ModelPicker
import app.bharosa.core.voice.Engine
import app.bharosa.core.voice.VoiceHelp
import app.bharosa.core.voice.VoiceProblem
import app.bharosa.core.access.pick
import app.bharosa.ui.FirstRun
import app.bharosa.ui.Kit
import app.bharosa.ui.UiWords
import app.bharosa.ui.PhoneMeter
import app.bharosa.ui.RecipeBridge
import app.bharosa.ui.StepLog
import app.bharosa.model.ModelEngine
import app.bharosa.voice.VoiceSet
import app.bharosa.voice.Voices
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * One screen: pick a language, tap the mic (or type, or tap a problem), and
 * watch the readout. The request itself runs in core's Flow over the fallback
 * ladder (keywords only today; rungs skipped while the phone is SEVERE hot or
 * worse); this Activity is its FlowPort (recipes, speech, the Yes/No buttons,
 * undo) and draws every Step on screen and into files/steps.jsonl, so a judge
 * on the mirrored big screen sees what the phone understood, which rung
 * answered, what it did and how long each stage took.
 *
 * Phone-only, untested: everything in this file. It compiles against
 * android-all (API 35) on the cloud computer; it has not run on a phone.
 */
class MainActivity : Activity() {

    private var lang = Lang.EN
    private lateinit var voices: VoiceSet
    /** voices.input.engineFor(lang), read when the language changes, after a listen and on resume. */
    private var engine = "?"
    /** Which engine serves [lang] now (sherpa = on this phone, Android = the phone's speech service), for the privacy lines (review B4). */
    private var engineKind = Engine.ANDROID
    /** Set in onDestroy: callbacks that arrive later (TTS, the alarm's delayed verify, voice threads) do nothing. */
    private var destroyed = false
    private lateinit var bridge: RecipeBridge
    private lateinit var phone: PhoneMeter
    private lateinit var log: StepLog
    private lateinit var flow: Flow
    /** Gemma 4 E2B (ladder rung 1), or null in the cloud APK, which has no LiteRT-LM. */
    private var model: ModelEngine? = null
    /** The model's raw reply for the sentence being picked, keyed by the trimmed sentence. */
    private val modelAnswers = ConcurrentHashMap<String, String>()
    /** One background thread: loads the model, then answers one sentence at a time. */
    private val modelThread = Executors.newSingleThreadExecutor()
    private var modelLoadNoted = false
    private val meter = Meter()
    private val main = Handler(Looper.getMainLooper())
    /** A headset's button starts and stops listening while Bharosa is in front (entry/HeadsetButton). */
    private val headset by lazy { app.bharosa.entry.HeadsetButton(this) { start -> onHeadset(start) } }

    private var firstRun: FirstRun? = null
    /** The Languages screen from the menu (null when it isn't showing). */
    private var languageCard: app.bharosa.ui.LanguageCard? = null
    /** The "Gemma model" screen from the menu (null when it isn't showing) and its state line. */
    private var modelScreen: View? = null
    private var modelLine: TextView? = null
    /** True while the model thread is loading the model. */
    @Volatile private var modelLoading = false
    private val picked by lazy { app.bharosa.model.PickedModel(this) }
    /** "What should I do here?" with the camera: the photo goes to Gemma, the answer is spoken. */
    private val cam by lazy { app.bharosa.explain.CameraExplain(this) { lang.tag } }

    // ---- 20 Dec: stop anywhere, hold to talk, chimes, trusted people, read aloud, today's list ----
    private val earcons by lazy { app.bharosa.voice.Earcons(this) }
    private val askTrusted by lazy { app.bharosa.trusted.AskTrusted(this) }
    private val reader by lazy { app.bharosa.read.TextReader(this) }
    /** The last scam or AI check, for "ask my son" and the Ask buttons (fresh for AskTrusted.FRESH_MS). */
    private var lastCheck: app.bharosa.trusted.AskTrusted.What? = null
    /** The last text shared to Bharosa, for "read this" while the screen is open. Not saved. */
    private var lastText: String? = null
    /** True from mic() until its listen returns (or is stopped). */
    private var micOpen = false
    private var stopReg: (() -> Unit)? = null
    /** A contact is being picked for the trusted list; ask them about [lastCheck] when it comes back. */
    private var askAfterPick = false
    private var trustedRow: LinearLayout? = null
    /** "What I did today" for a screen: today's entries and their Undo (ui/ActivityFeed). */
    val activityFeed by lazy { app.bharosa.ui.ActivityFeed(log.file, { flow.canUndo }) { flow.undo("list") } }
    private var home: View? = null
    private lateinit var scroll: ScrollView
    private lateinit var header: TextView
    private lateinit var status: TextView
    private lateinit var meterLine: TextView
    private lateinit var caption: TextView
    private lateinit var hint: TextView
    private lateinit var readout: TextView
    private lateinit var buttonsTitle: TextView
    private lateinit var yesNo: LinearLayout
    private lateinit var typed: EditText

    private val lines = ArrayDeque<String>()
    private var awaiting: ((Reply) -> Unit)? = null
    private var reading = PhoneMeter.Reading(null, null, null)
    private var ram: Readout.Ram? = null
    private var readAt = 0L
    private var atStart = PhoneMeter.Reading(null, null, null)
    private var lastTotalMs: Double? = null
    /** NetCalls.total when hear() handed a sentence on (before the model's request), for the request it starts. */
    private var netMark: Int? = null
    /** NetCalls.total when the running request began; the meter line gets the difference. */
    private var netAtStart = 0

    private val onHome get() = home != null && firstRun == null && languageCard == null && modelScreen == null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cam.restore(savedInstanceState)
        log = StepLog(File(filesDir, "steps.jsonl"))
        bridge = RecipeBridge(this)
        phone = PhoneMeter(this)
        model = ModelEngine.create(this)
        ModelEngine.shared = model
        app.bharosa.core.model.ModelLabel.now = ModelEngine.label(model)
        // Rung 2 (embedding) only when ONNX Runtime and its model file are on the phone; see embed/EmbedEngine.
        val embedRung = app.bharosa.embed.EmbedEngine.rung(this)
        flow = Flow(port, Ladder(listOfNotNull(ModelPicker { modelAnswers[it.trim()] }, embedRung, KeywordPicker()))) { hot() }
        lang = savedLang()
        stopReg = app.bharosa.voice.StopBus.register("screen") { src -> stopHere(src) }
        voices = Voices.create(this, ::line) { p, l -> runOnUiThread { tellVoice(p, l) } }
        app.bharosa.access.BharosaAccess.lang = lang.tag
        voices.input.prepare(lang)
        readEngine()
        home = buildHome()
        if (FirstRun.done(this)) showHome() else showFirstRun()
        val version = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "?"
        flow.note("Bharosa $version. " + (if (cloud()) "Cloud AI ON: model requests go over the internet to Gemini (turn off on the model screen)." else "Cloud AI off: no internet used by Bharosa.") + " Log: ${log.file.path}")
        flow.note("Voice in (${lang.tag}): ${VoiceClaims.voiceIn(engineKind)}. $engine")
        flow.note("Embedding rung: ${app.bharosa.embed.EmbedEngine.status}")
        loadModel()
        main.postDelayed({ voiceCheck() }, 1500)   // text to speech needs a moment to start
        listenIfAsked(intent)
        if (savedInstanceState == null) main.postDelayed({ if (!destroyed) onShared(intent) }, 600)
    }

    // ---- voice problems, said where the person can see them (19 Dec) ------

    /** The saved language, else English (a fresh install starts in English). */
    private fun savedLang(): Lang {
        val tag = VoiceHelp.startTag(getSharedPreferences("ui", MODE_PRIVATE).getString("lang", null), java.util.Locale.getDefault().language)
        return Lang.entries.first { it.tag.startsWith(tag) }
    }

    /** One readout line on what voice will work, and a hint on screen when something is missing. */
    private fun voiceCheck() {
        if (destroyed) return
        val (rec, onDevice) = voices.recognizer()
        val out = voices.output
        flow.note(VoiceHelp.checkLine(rec, onDevice, out.ready, out.hasVoice(lang), lang.tag))
        when {
            !rec -> tellVoice(VoiceProblem.NO_RECOGNIZER, lang, speak = false)
            out.ready == false -> tellVoice(VoiceProblem.NO_TTS, lang)
            out.hasVoice(lang) == false -> tellVoice(VoiceProblem.NO_VOICE_FOR_LANGUAGE, lang)
            else -> hint.visibility = View.GONE
        }
    }

    /**
     * Shows the problem under the caption and, for a problem with hearing,
     * says it too (if the phone can speak). Before 19 Dec these went only to
     * the step readout, so the mic looked dead.
     */
    private fun tellVoice(p: VoiceProblem, l: Lang, speak: Boolean = true) {
        if (destroyed) return
        val words = VoiceHelp.words(p, l.label).pick(l.tag)
        hint.text = words
        hint.visibility = View.VISIBLE
        flow.note("Voice: ${p.readout} (${l.tag})")
        val outputProblem = p == VoiceProblem.NO_TTS || p == VoiceProblem.NO_VOICE_FOR_LANGUAGE
        if (speak && !outputProblem) voices.output.say(lang, words)
        if (p == VoiceProblem.NO_RECOGNIZER && onHome) scroll.post { scroll.smoothScrollTo(0, typed.top) }
    }

    /** No recognition service: some phones still have an app that answers the speech intent (a voice-typing screen). */
    private fun speechApp(): Boolean {
        val i = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, lang.tag)
            .putExtra(android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        if (i.resolveActivity(packageManager) == null) return false
        return try {
            @Suppress("DEPRECATION") startActivityForResult(i, REQ_SPEECH_APP)
            flow.note("No speech service; opened the phone's voice-typing screen")
            true
        } catch (_: android.content.ActivityNotFoundException) { false }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        cam.save(outState)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == app.bharosa.explain.CameraExplain.REQ_CAMERA_EXPLAIN) {
            caption.text = THINKING.get(lang.tag)
            cam.onResult(resultCode == RESULT_OK) { said -> runOnUiThread { if (!destroyed) { caption.text = said; voices.output.say(lang, said) } } }
            return
        }
        if (requestCode == REQ_PICK_MODEL) { onModelPicked(if (resultCode == RESULT_OK) data?.data else null); return }
        if (requestCode == app.bharosa.trusted.ContactPick.REQ) { onTrustedPicked(if (resultCode == RESULT_OK) data else null); return }
        if (requestCode != REQ_SPEECH_APP) return
        val text = data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (resultCode == RESULT_OK && !text.isNullOrBlank()) hear(text, "voice", null, "the phone's voice-typing screen")
        else flow.note("Voice-typing screen closed with no text")
    }

    /** Opened again from the side key (assistant), the Quick Settings tile or the launcher. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        listenIfAsked(intent)
        onShared(intent)
    }

    /**
     * The side key (ACTION_ASSIST, once Bharosa is the digital assistant app)
     * and the "Ask Bharosa" tile open Bharosa already listening, so the elder
     * only speaks. Nothing changes without the usual yes. Not while a request
     * is running, and not before the first-run screen is done.
     */
    private fun listenIfAsked(i: Intent?) {
        val ask = Entry.read(i)
        if (ask != null && (ask.heard != null || ask.task != null)) { onEntry(ask, i); return }
        // The tile, the widget's mic or the floating mic: a request about another screen than the side key's.
        if (ask != null && ask.from != Entry.FROM_ASSISTANT) Entry.forgetScreen()
        val asked = i?.action == Intent.ACTION_ASSIST || i?.action == Intent.ACTION_VOICE_COMMAND || i?.getBooleanExtra(EXTRA_LISTEN, false) == true
        if (!asked || firstRun != null || flow.busy) return
        i?.removeExtra(EXTRA_LISTEN)
        flow.note(if (i?.action == Intent.ACTION_ASSIST || i?.action == Intent.ACTION_VOICE_COMMAND) "Opened from the assistant key: listening" else "Opened from the Ask Bharosa tile: listening")
        main.postDelayed({ if (!destroyed && !flow.busy) mic() }, 300)
    }

    /**
     * Words said in the side-key assistant sheet, or a widget shortcut (Entry):
     * heard as if said here, so the usual "Shall I…?" and yes still come first.
     * Words said in the sheet can answer a question Bharosa is waiting on; a
     * shortcut never does.
     */
    private fun onEntry(ask: Entry.Ask, i: Intent?) {
        Entry.clear(i)
        if (firstRun != null) return
        if (ask.heard != null) { if (Entry.freshScreen() == null && ask.screen != null) Entry.keepScreen(ask.screen, null) } else Entry.forgetScreen()
        val said = ask.heard ?: ask.task!!.sentence.get(lang.tag)
        if (awaiting != null) {
            if (ask.heard != null) deliver(Reply.Spoken(said, "the assistant sheet"))
            else flow.note("Widget shortcut \"${ask.task?.id}\" ignored: Bharosa is waiting for a yes or no")
            return
        }
        if (flow.busy) { flow.note("Ignored while busy: \"$said\" from the ${ask.from}"); return }
        main.post {
            if (destroyed) return@post
            if (ask.heard != null) hear(said, "voice", null, "said in the side-key assistant sheet")
            else hear(said, "tapped", null, "the home-screen widget's ${ask.task?.id} shortcut")
        }
    }

    /** A headset button while Bharosa is in front (entry/HeadsetButton): start or stop listening. */
    private fun onHeadset(start: Boolean) {
        if (destroyed || firstRun != null) return
        if (!start) { voices.input.stop(); flow.note("Headset button: stopped listening"); return }
        flow.note("Headset button: listening")
        val waiting = awaiting
        if (waiting != null) port.askYes(waiting) else if (!flow.busy) mic()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean = headset.onKey(event) || super.dispatchKeyEvent(event)

    /** A line from the voice engines; they may call from a background thread. */
    private fun line(t: String) = runOnUiThread { if (!destroyed) flow.note(t) }

    private fun readEngine() {
        engine = voices.input.engineFor(lang)
        engineKind = voices.input.choice(lang).engine
    }

    /**
     * Review B3: the manifest declares configChanges, so a font-size fix
     * (FONT_SCALE), display size, dark mode or rotation no longer destroys
     * the Activity mid-request; Flow (with its undo), the voices and the
     * readout lines survive. Text sizes were turned into pixels when the
     * views were built, so the screen is built again here with the new
     * configuration, keeping what it showed. Phone-only, untested.
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (destroyed) return
        redrawHome()
        flow.note("Screen settings changed (text size, display size, dark mode or rotation): screen redrawn, request kept")
    }

    /** Ladder rule: heavy rungs are skipped at THERMAL_STATUS_SEVERE or worse. Read fresh for every request. */
    private fun hot(): Boolean = (phone.thermal() ?: PowerManager.THERMAL_STATUS_NONE) >= PowerManager.THERMAL_STATUS_SEVERE

    override fun onResume() {
        super.onResume()
        Thread { app.bharosa.trusted.AskTrusted.cleanup(this) }.start()
        firstRun?.refresh()
        languageCard?.refresh()
        // Back from a Settings page a fix opened: read it back and log a VERIFY step.
        flow.back()
        readEngine()
        main.removeCallbacks(ticker)
        main.post(ticker)
        headset.on()
    }

    override fun onPause() {
        headset.off()
        flow.left()
        main.removeCallbacks(ticker)
        super.onPause()
    }

    override fun onDestroy() {
        destroyed = true
        // Review B3 / should-fix 10: drop every posted callback (ticker, the alarm's delayed verify),
        // so nothing runs against this Activity or writes to the closed log after this.
        main.removeCallbacksAndMessages(null)
        awaiting = null
        stopReg?.invoke(); stopReg = null
        reader.release(); earcons.release()
        modelThread.execute { model?.close() }
        modelThread.shutdown()
        languageCard?.destroy()
        firstRun?.close()
        voices.release(); log.close()
        super.onDestroy()
    }

    private fun showFirstRun() {
        val f = FirstRun(this, lang = lang, onLang = ::chooseLang, voiceOut = voices.output, startAt = firstRun?.step) { firstRun = null; showHome() }
        firstRun?.close()
        firstRun = f
        setContentView(app.bharosa.ui.EdgeToEdge.wrap(f.view()))
    }

    /** Builds the home screen again (new language, text size or dark mode), keeping what it showed. */
    private fun redrawHome() {
        val captionText = caption.text
        val typedText = typed.text.toString()
        val yesNoShown = yesNo.visibility
        val hintText = hint.text
        val hintShown = hint.visibility
        home = buildHome()
        caption.text = captionText
        hint.text = hintText
        hint.visibility = hintShown
        typed.setText(typedText)
        yesNo.visibility = yesNoShown
        when {
            firstRun != null -> showFirstRun()
            languageCard != null -> showLanguages()
            else -> showHome()
        }
    }

    /** Menu → Languages: which languages can listen and speak on this phone, with a Download button for each. */
    private fun showLanguages() {
        languageCard?.destroy()
        val k = Kit(this)
        val card = app.bharosa.ui.LanguageCard(this, lang, voices.output)
        languageCard = card
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = k.grid()
            setPadding(k.dp(16), k.dp(8), k.dp(16), k.dp(24))
        }
        col.addView(android.widget.Toolbar(this).apply {
            title = say(UiWords.LANGUAGES)
            setTitleTextColor(k.onSurface)
        })
        col.addView(card.view())
        col.addView(k.button(say(UiWords.BACK), Kit.Style.TONAL) { closeLanguages() })
        setContentView(app.bharosa.ui.EdgeToEdge.wrap(android.widget.ScrollView(this).apply { addView(col) }))
    }

    private fun closeLanguages() {
        languageCard?.destroy(); languageCard = null
        voiceCheck()
        showHome()
    }

    /**
     * The "Gemma model" screen: what the model is doing now, how to get the
     * file (the browser downloads it; Bharosa has no internet permission),
     * and the system file picker to choose it. Keywords keep working without it.
     */
    /** The cloud AI answers now (labelled; core/model/CloudAi). */
    private fun cloud(): Boolean = model is app.bharosa.model.CloudEngine

    private fun waitMs(): Long = if (cloud()) app.bharosa.core.model.CloudAi.WAIT_MS else MODEL_WAIT_MS

    /** Pick the engine again (a file was picked, or cloud AI turned on or off) and load it. */
    private fun switchEngine() {
        model?.let { m -> modelLoading = true; modelThread.execute { m.close() } }
        model = ModelEngine.create(this)
        ModelEngine.shared = model
        app.bharosa.core.model.ModelLabel.now = ModelEngine.label(model)
        loadModel()
        refreshHeader()
    }

    private fun toggleCloud() {
        val on = !app.bharosa.model.CloudEngine.enabled(this)
        app.bharosa.model.CloudEngine.setEnabled(this, on)
        flow.note(if (on) "Cloud AI turned ON by the person: model requests may go over the internet" else "Cloud AI turned OFF by the person: no internet used by Bharosa")
        switchEngine()
        modelScreen?.let { showModel() }
    }

    private fun showModel() {
        val k = Kit(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = k.grid()
            setPadding(k.dp(16), k.dp(8), k.dp(16), k.dp(24))
        }
        col.addView(android.widget.Toolbar(this).apply { title = say(UiWords.MODEL); setTitleTextColor(k.onSurface) })
        val card = k.card(k.card, 20)
        val line = k.text("", 22f, bold = true, color = k.onContainer).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        card.addView(line)
        col.addView(card, k.matchWrap(8))
        col.addView(k.text(say(UiWords.MODEL_STEPS), 20f).apply { setPadding(0, k.dp(16), 0, k.dp(8)) })
        col.addView(k.button(say(UiWords.MODEL_GET), Kit.Style.FILLED) { openModelPage() }, k.matchWrap(8))
        col.addView(k.button(say(UiWords.MODEL_PICK), Kit.Style.TONAL) { pickModel() }, k.matchWrap(12))
        col.addView(k.text(CLOUD_WHY.get(lang.tag), 18f).apply { setPadding(0, k.dp(16), 0, k.dp(8)) })
        col.addView(k.button((if (app.bharosa.model.CloudEngine.enabled(this)) CLOUD_TURN_OFF else CLOUD_TURN_ON).get(lang.tag), Kit.Style.OUTLINED) { toggleCloud() }, k.matchWrap(12))
        col.addView(k.button(say(UiWords.BACK), Kit.Style.OUTLINED) { closeModel() }, k.matchWrap(24))
        val v = app.bharosa.ui.EdgeToEdge.wrap(android.widget.ScrollView(this).apply { addView(col) })
        modelScreen = v; modelLine = line
        refreshModel()
        setContentView(v)
    }

    private fun closeModel() { modelScreen = null; modelLine = null; showHome() }

    /** The state line on the model screen, with the engine's own status under it for a helper. */
    private fun refreshModel(note: Say? = null) {
        val line = modelLine ?: return
        val m = model
        val st = app.bharosa.core.model.ModelFile.state(engine = m != null, picked = picked.there, loading = modelLoading,
            ready = m?.ready == true, failed = m != null && !m.ready && m.status.startsWith("failed"))
        val words = when (st) {
            app.bharosa.core.model.ModelFile.State.NO_ENGINE -> UiWords.MODEL_NO_ENGINE
            app.bharosa.core.model.ModelFile.State.NO_FILE -> UiWords.MODEL_NO_FILE
            app.bharosa.core.model.ModelFile.State.PICKED -> UiWords.MODEL_PICKED
            app.bharosa.core.model.ModelFile.State.LOADING -> UiWords.MODEL_LOADING
            app.bharosa.core.model.ModelFile.State.READY -> UiWords.MODEL_READY
            app.bharosa.core.model.ModelFile.State.FAILED -> UiWords.MODEL_FAILED
        }
        val detail = listOfNotNull(picked.name, m?.status).joinToString(" · ")
        if (m is app.bharosa.model.CloudEngine) {
            line.text = listOfNotNull(note?.let(::say), CLOUD_ON.get(lang.tag), app.bharosa.core.model.CloudHealth.line()).joinToString("\n\n"); return
        }
        line.text = listOfNotNull(note?.let(::say), say(words), detail.takeIf { it.isNotEmpty() }).joinToString("\n\n")
    }

    private fun openModelPage() {
        try {
            startActivity(picked.browserIntent())
            flow.note("Model: opened ${app.bharosa.core.model.ModelFile.PAGE} in the browser (Bharosa itself has no internet permission)")
        } catch (_: android.content.ActivityNotFoundException) { refreshModel(UiWords.MODEL_NO_BROWSER) }
    }

    private fun pickModel() {
        try {
            @Suppress("DEPRECATION") startActivityForResult(picked.pickIntent(), REQ_PICK_MODEL)
        } catch (_: android.content.ActivityNotFoundException) { refreshModel(UiWords.MODEL_FAILED) }
    }

    /** The picker's answer: keep the file if it looks right, then start the model again with it. */
    private fun onModelPicked(uri: android.net.Uri?) {
        if (uri == null) { refreshModel(); return }
        when (picked.accept(uri)) {
            app.bharosa.core.model.ModelFile.Verdict.WRONG_KIND -> { flow.note("Model: the picked file is not a .litertlm file"); refreshModel(UiWords.MODEL_WRONG_KIND) }
            app.bharosa.core.model.ModelFile.Verdict.TOO_SMALL -> { flow.note("Model: the picked file is too small to be the model"); refreshModel(UiWords.MODEL_TOO_SMALL) }
            app.bharosa.core.model.ModelFile.Verdict.OK -> {
                flow.note("Model: picked ${picked.name}; the file stays where it is and is read in place")
                switchEngine()
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (modelScreen != null) { closeModel(); return }
        if (languageCard != null) { closeLanguages(); return }
        @Suppress("DEPRECATION") super.onBackPressed()
    }

    /** "What is on this screen?" / "what should I do here?" → explain a page or look through the camera. */
    private fun onExplain(said: String): Boolean {
        val words = app.bharosa.core.explain.ExplainWords
        if (words.wantsCamera(said)) { camera(); return true }
        if (!words.wants(said)) return false
        flow.note("Heard: \"$said\" · explain the screen, one control at a time")
        if (app.bharosa.access.BharosaAccess.explain(lang.tag) { last -> runOnUiThread { if (!destroyed) flow.note("Explain: $last") } }) return true
        caption.text = NEED_ACCESS.get(lang.tag)
        voices.output.say(lang, NEED_ACCESS.get(lang.tag))
        return true
    }

    private fun camera() {
        cam.blocker()?.let { caption.text = it; voices.output.say(lang, it); return }
        val i = cam.start() ?: run {
            val no = app.bharosa.explain.CameraExplain.NO_CAMERA.let { t -> when (lang) { Lang.TE -> t.te; Lang.HI -> t.hi; Lang.EN -> t.en } }
            caption.text = no; voices.output.say(lang, no); return
        }
        try {
            @Suppress("DEPRECATION") startActivityForResult(i, app.bharosa.explain.CameraExplain.REQ_CAMERA_EXPLAIN)
            flow.note(if (cloud()) "Camera opened: the photo goes over the internet to ${ModelEngine.label(model)}, then it is deleted" else "Camera opened: the photo goes to ${GemmaPrompt.MODEL} on this phone, then it is deleted")
        } catch (_: android.content.ActivityNotFoundException) {
            cam.cancel()
            val no = app.bharosa.explain.CameraExplain.NO_CAMERA.let { t -> when (lang) { Lang.TE -> t.te; Lang.HI -> t.hi; Lang.EN -> t.en } }
            caption.text = no; voices.output.say(lang, no)
        }
    }

    private fun showHome() {
        val h = home ?: return
        (h.parent as? android.view.ViewGroup)?.removeView(h)
        setContentView(app.bharosa.ui.EdgeToEdge.wrap(h))
        readout.text = lines.joinToString("\n")
        meterLine.text = meter.summary()
        refreshHeader()
    }

    // ---- the port: what the flow asks of the phone ------------------------

    private val port = object : FlowPort {
        override fun langTag() = lang.tag
        override fun wallMillis() = System.currentTimeMillis()
        override fun monoNanos() = System.nanoTime()

        override fun needsYes(id: RecipeId) = bridge.needsYes(id)
        override fun detect(id: RecipeId, slots: Map<String, String>): Found = bridge.detect(id, slots)
        override fun fix(id: RecipeId, slots: Map<String, String>): Did = bridge.fix(id, slots)
        override fun verify(id: RecipeId, slots: Map<String, String>): Found? = bridge.verify(id, slots)
        override fun undo(id: RecipeId): Did? = bridge.undo(id)
        override fun verifyDelayMs(id: RecipeId): Long = bridge.verifyDelayMs(id)
        override fun missing(id: RecipeId, slots: Map<String, String>) = app.bharosa.core.fix.FollowUp.of(id, slots)
        /** Posted on the main looper, so the flow never blocks the main thread while it waits. */
        override fun later(ms: Long, then: () -> Unit) { main.postDelayed({ if (!destroyed) then() }, ms) }
        /** Gemma's checked "reply" from the same answer that named no task (core/flow/FreeAnswer). */
        override fun freeAnswer(heard: String): String? = modelAnswers[heard.trim()]?.let { GemmaReply.parse(it)?.answer }

        override fun say(text: String, then: () -> Unit) {
            if (destroyed) return
            caption.text = text
            voices.output.say(lang, text, then)
        }

        /** Listens for haan / avunu / yes; the on-screen Yes and No buttons answer too. */
        override fun askYes(then: (Reply) -> Unit) {
            if (destroyed) return
            awaiting = then
            yesNo.visibility = View.VISIBLE
            if (hasMic() && voices.input.available) {
                readEngine()
                flow.note(VoiceClaims.listeningForYes(engineKind))
                micOpen = false
                earcons.play(app.bharosa.core.voice.Earcon.Kind.START)
                voices.input.listen(lang) { text ->
                    if (destroyed) return@listen
                    earcons.play(app.bharosa.core.voice.Earcon.Kind.STOP)
                    if (awaiting == null) return@listen          // already answered by a tap
                    // "Stop" while asking stops everything (20 Dec); it is a no as well, so nothing changes.
                    if (app.bharosa.core.voice.StopWords.isStop(text)) { stopAll("voice", text.orEmpty()); return@listen }
                    if (text.isNullOrBlank()) {
                        // Nothing heard: keep Yes/No up and wait for a tap. Silence never acts.
                        flow.note("No spoken answer; waiting for a tap on Yes or No")
                        return@listen
                    }
                    deliver(Reply.Spoken(text))
                }
            }
        }

        override fun stopAsking() {
            awaiting = null
            voices.input.stop()
            yesNo.visibility = View.GONE
        }

        override fun showButtons() {
            if (onHome) scroll.post { scroll.smoothScrollTo(0, buttonsTitle.top) }
        }

        override fun started(request: Int) {
            atStart = phone.read()
            reading = atStart; readAt = System.currentTimeMillis()
            netAtStart = netMark ?: NetCalls.total
            netMark = null
            main.removeCallbacks(ticker); main.post(ticker)
        }

        override fun step(step: Step) {
            log.append(step.toJsonLine())
            show(step)
        }

        override fun finished(summary: Summary) {
            val end = phone.read()
            reading = end; readAt = System.currentTimeMillis()
            // The model's speed, only when it answered during this request.
            val rate = model?.lastRate?.takeIf { it.atMillis >= System.currentTimeMillis() - summary.totalMs - 1000 }
            val sample = MeterSample(
                System.currentTimeMillis(), summary.request, summary.pick?.recipe?.name, summary.ending.name,
                summary.totalMs, atStart.batteryPct, end.batteryPct, atStart.thermal, end.thermal, atStart.tempC, end.tempC,
                rate?.perSecond, rate?.estimated ?: false, NetCalls.total - netAtStart,
            )
            meter.add(sample)
            log.append(sample.toJsonLine())
            lastTotalMs = summary.totalMs
            yesNo.visibility = View.GONE
            meterLine.text = meter.summary()
            refreshHeader()
        }
    }

    private fun deliver(reply: Reply) {
        val cb = awaiting ?: return
        awaiting = null
        voices.input.stop()
        yesNo.visibility = View.GONE
        cb(reply)
    }

    // ---- readout ----------------------------------------------------------

    private fun show(step: Step) {
        val text = (if (step.stage == Stage.HEARD) "────\n" else "") + Readout.line(step)
        runOnUiThread {
            lines.addLast(text)
            while (lines.size > MAX_LINES) lines.removeFirst()
            readout.text = lines.joinToString("\n")
        }
    }

    /** Live timer while a request runs (every 100 ms); heat and battery are read again every 2 s. */
    private val ticker = object : Runnable {
        override fun run() {
            val now = System.currentTimeMillis()
            if (now - readAt > 2000) { reading = phone.read(); ram = phone.ram(); readAt = now }
            refreshHeader()
            main.postDelayed(this, if (flow.busy) 100L else 2000L)
        }
    }

    private fun refreshHeader() {
        header.text = Readout.header(reading.thermal, reading.batteryPct, reading.tempC, lastTotalMs, flow.elapsedMs(), ram, model?.lastRate,
            NetCalls.total, cloud())
        status.text = VoiceClaims.status(lang.label, engineKind,
            model?.takeIf { it.ready }?.let { if (cloud()) "${ModelEngine.label(it)} (${it.status})" else "${GemmaPrompt.MODEL} on this phone (${it.status})" }, cloud = cloud())
    }

    // ---- input ------------------------------------------------------------

    private fun hasMic() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun mic() {
        if (!hasMic()) { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC); return }
        val ear = voices.input
        if (!ear.available) { if (!speechApp()) tellVoice(VoiceProblem.NO_RECOGNIZER, lang); return }
        // Barge-in (20 Dec): pressing the mic while Bharosa talks or reads stops the talking first.
        if (voices.output.speaking) voices.output.stop()
        if (reader.playing) reader.pause()
        val t0 = System.nanoTime()
        val before = ear.lastTiming
        val chosen = ear.choice(lang).engine
        micOpen = true
        earcons.play(app.bharosa.core.voice.Earcon.Kind.START)
        ear.listen(lang) { text ->
            if (destroyed) return@listen
            if (micOpen) { micOpen = false; earcons.play(app.bharosa.core.voice.Earcon.Kind.STOP) }
            // HEARD shows the wait the speaker feels: ms from the end of speech to text, when the engine reports it.
            val t = ear.lastTiming?.takeIf { it !== before }
            val ms = t?.afterSpeechMs?.toDouble() ?: t?.totalMs?.toDouble() ?: ((System.nanoTime() - t0) / 1e6)
            engine = ear.engineFor(lang)
            // Review B4: the engine that actually produced this text, so the readout says where the audio went.
            engineKind = t?.engine ?: chosen
            val problem = ear.lastProblem
            if (text.isNullOrBlank() && problem != null) { tellVoice(problem, lang); return@listen }
            hint.visibility = View.GONE
            hear(text, "voice", ms, VoiceClaims.heardDetail(engineKind, t?.line()))
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        when (requestCode) {
            FirstRun.REQ_MIC, FirstRun.REQ_CALENDAR -> firstRun?.refresh()
            REQ_MIC -> if (hasMic()) mic() else tellVoice(VoiceProblem.MIC_REFUSED, lang)
        }
    }

    /** Should-fix 8: a blank box sends nothing, so a stray Go or Enter never cancels a pending yes. */
    private fun go() {
        val t = TypedInput.text(typed.text.toString()) ?: return
        typed.setText("")
        // While Bharosa is asking ("Shall I…?", "What time on Friday?"), the typed words are the
        // answer, as if spoken. Before 19 Dec they started a new request and dropped the old one.
        if (awaiting != null) { deliver(Reply.Spoken(t, "typed")); return }
        hear(t, "typed")
    }

    // ---- scam check and AI-or-not (core/check, 20 Dec) ------------------------

    /** Says [w] in the current language and shows it as the caption. Changes nothing on the phone. */
    private fun tell(w: app.bharosa.core.flow.Words) {
        val t = w.get(lang.tag)
        caption.text = t
        voices.output.say(lang, t)
    }

    /**
     * "Is this a scam?" reads the app behind Bharosa (the screen the floating
     * mic was tapped on); "is this made by AI?" asks for a photo through Share.
     * Both only read and speak. False when the sentence is neither.
     */
    private fun onCheck(said: String): Boolean {
        if (app.bharosa.core.check.AiCheck.isAsk(said)) {
            // Asked from the side key over a post: some apps print an AI label on it (core/entry/ScreenAi).
            Entry.freshScreen()?.takeIf { !it.privateScreen && it.text != null }?.let { sc ->
                val found = app.bharosa.core.entry.ScreenAi.labelled(sc.text)
                flow.note("Heard: \"$said\" · AI-or-not on the screen of ${sc.pkg}: " + if (found) "an AI label is shown" else "no AI label shown")
                tell(if (found) app.bharosa.core.entry.ScreenAi.LABEL_FOUND else app.bharosa.core.entry.ScreenAi.NO_LABEL)
                return true
            }
            flow.note("Heard: \"$said\" · AI-or-not: share a photo to Bharosa to check it")
            tell(app.bharosa.core.check.AiCheck.SHARE_A_PHOTO)
            return true
        }
        if (!app.bharosa.core.check.ScamCheck.isAsk(said)) return false
        // The screen the side key was held on (assistant sheet) comes first; else the floating mic's.
        val fw = Entry.freshScreen()?.let { app.bharosa.access.FrontWords(it.pkg, it.text, it.privateScreen) }
            ?: app.bharosa.access.BharosaAccess.frontWords()
        val shot = Entry.freshShot()
        val m = model
        when {
            fw != null && fw.text == null && !fw.privateScreen && shot != null && m != null && m.ready && m.sees && !cloud() && !hot() -> {
                // No words to read (a picture of a message): Gemma on this phone copies them out of the screenshot.
                caption.text = THINKING.get(lang.tag)
                modelThread.execute {
                    val words = app.bharosa.core.entry.ShotPrompt.clean(m.askImage(app.bharosa.core.entry.ShotPrompt.SYSTEM,
                        app.bharosa.core.entry.ShotPrompt.USER, shot, app.bharosa.core.entry.ShotPrompt.MAX_OUTPUT_TOKENS))
                    main.post {
                        if (destroyed) return@post
                        if (words == null) { flow.note("Heard: \"$said\" · scam check: no words read from the screen picture of ${fw.pkg}"); tell(app.bharosa.core.check.ScamCheck.NOTHING_TO_READ) }
                        else scamCheck(words, "a picture of the screen of ${fw.pkg}, its words copied out by ${GemmaPrompt.MODEL} on this phone")
                    }
                }
            }
            fw == null -> {
                flow.note("Heard: \"$said\" · scam check: no other app's screen to read (floating mic not used, or accessibility off)")
                tell(app.bharosa.core.check.ScamCheck.NOTHING_TO_READ)
            }
            fw.privateScreen || fw.text == null -> {
                flow.note("Heard: \"$said\" · scam check: ${fw.pkg} shows a password or PIN field, so it was not read")
                tell(app.bharosa.core.check.ScamCheck.PRIVATE_SCREEN)
            }
            else -> scamCheck(fw.text, "the screen of ${fw.pkg}")
        }
        return true
    }

    /**
     * The checklist first; then, when Gemma is loaded and the phone is not hot,
     * its one-word opinion (at most [MODEL_WAIT_MS]), which can only add a warning.
     */
    private fun scamCheck(text: String, from: String) {
        val rules = app.bharosa.core.check.ScamCheck.check(text)
        val m = model
        if (m == null || !m.ready || hot() || cloud()) {
            flow.note("${rules.readout} · from $from · checklist only, " + (if (cloud()) "never sent to the cloud AI" else "no model"))
            tell(app.bharosa.core.check.ScamCheck.words(rules))
            rememberCheck(app.bharosa.trusted.AskTrusted.What.Text(text, rules, System.currentTimeMillis()))
            return
        }
        caption.text = THINKING.get(lang.tag)
        val t0 = System.nanoTime()
        val job = modelThread.submit<String?> {
            m.askWith(app.bharosa.core.check.ScamPrompt.SYSTEM, app.bharosa.core.check.ScamPrompt.user(text),
                app.bharosa.core.check.ScamPrompt.SCHEMA, app.bharosa.core.check.ScamPrompt.MAX_OUTPUT_TOKENS)
        }
        Thread {
            val raw = try { job.get(MODEL_WAIT_MS, TimeUnit.MILLISECONDS) } catch (_: Exception) { job.cancel(true); null }
            val ms = (System.nanoTime() - t0) / 1e6
            main.post {
                if (destroyed) return@post
                val said = app.bharosa.core.check.ScamPrompt.parse(raw)
                val r = app.bharosa.core.check.ScamCheck.withModel(rules, said)
                flow.note("${r.readout} · from $from · ${GemmaPrompt.MODEL} on this phone said ${said ?: "nothing"} in ${"%.0f".format(ms)} ms")
                tell(app.bharosa.core.check.ScamCheck.words(r))
                rememberCheck(app.bharosa.trusted.AskTrusted.What.Text(text, r, System.currentTimeMillis()))
            }
        }.start()
    }

    /**
     * Shared to Bharosa: text is scam-checked, a picture is checked for AI
     * labels. The picture is read from the sharing app's content Uri once, in
     * memory. Since 20 Dec it stays in memory (up to 8 MB) for 15 minutes so the
     * person can send it to a trusted person; only then is a copy saved to
     * Pictures/Bharosa for WhatsApp to read (removed after half an hour). Shared text
     * is kept in memory for "read this"; Share > Read aloud reads it instead.
     */
    private fun onShared(i: Intent?) {
        if (i?.action != Intent.ACTION_SEND || firstRun != null) return
        val type = i.type.orEmpty()
        if (type.startsWith("text/")) {
            // EXTRA_TEXT is a CharSequence: styled text from some apps reads as null through getStringExtra.
            val text = i.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.takeIf { it.isNotBlank() } ?: return
            i.action = null
            lastText = text
            // Share > "Read aloud with Bharosa" (the .ReadAloud alias) reads it instead of checking it.
            if (i.component?.className?.endsWith(".ReadAloud") == true) { readAloud(text, "a shared text"); return }
            scamCheck(text.takeLast(app.bharosa.core.check.ScamCheck.MAX_TEXT), "a shared message")
            return
        }
        if (type.startsWith("image/")) {
            @Suppress("DEPRECATION") val uri = i.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM) ?: return
            i.action = null
            // Only another app's content:// picture, never a file or Bharosa's own data (core SharedUri).
            if (!app.bharosa.core.entry.SharedUri.acceptable(uri.scheme, uri.authority, packageName)) { flow.note("AI check: refused a shared address that is not another app's picture"); return }
            caption.text = THINKING.get(lang.tag)
            Thread {
                val bytes = try {
                    contentResolver.openInputStream(uri)?.use { input ->
                        val out = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(64 * 1024)
                        while (out.size() < MAX_PHOTO_BYTES) { val n = input.read(buf); if (n < 0) break; out.write(buf, 0, n) }
                        out.toByteArray()
                    }
                } catch (_: Exception) { null }
                main.post {
                    if (destroyed) return@post
                    if (bytes == null) { flow.note("AI check: could not open the shared picture"); tell(app.bharosa.core.check.AiCheck.SHARE_A_PHOTO); return@post }
                    val r = app.bharosa.core.check.AiCheck.check(bytes)
                    flow.note("${r.readout} · ${bytes.size / 1024} KB shared picture, read on this phone")
                    tell(app.bharosa.core.check.AiCheck.words(r))
                    // Kept in memory only, and only while it can still be sent to a trusted person.
                    rememberCheck(app.bharosa.trusted.AskTrusted.What.Photo(bytes.takeIf { it.size <= MAX_ASK_PHOTO_BYTES }, r, System.currentTimeMillis()))
                }
            }.start()
            return
        }
        // A voice note, call recording or video (20 Dec): said plainly that the sound can't be judged; the
        // words with it are checked, and the Ask buttons send the recording itself (trusted/SharedMedia, AskTrusted).
        val kind = app.bharosa.core.check.RecordingCheck.kindOf(type) ?: return
        @Suppress("DEPRECATION") val media = i.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM) ?: return
        i.action = null
        if (!app.bharosa.core.entry.SharedUri.acceptable(media.scheme, media.authority, packageName)) { flow.note("Recording check: refused a shared address that is not another app's file"); return }
        val words = i.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
        caption.text = THINKING.get(lang.tag)
        Thread {
            val read = try { app.bharosa.trusted.SharedMedia.read(this, media, type, kind, words) } catch (_: Exception) { null }
            main.post {
                if (destroyed) return@post
                if (read == null) { flow.note("Recording check: could not open the shared recording"); tell(app.bharosa.core.check.RecordingCheck.COULD_NOT_OPEN); return@post }
                flow.note(read.result.readout + " · read on this phone")
                tell(app.bharosa.core.check.RecordingCheck.words(read.result))
                rememberCheck(app.bharosa.trusted.AskTrusted.What.Recording(kind, read.result, read.file, read.atMillis))
            }
        }.start()
    }

    // ---- stop anywhere, trusted people, read aloud (20 Dec) -------------------

    /** StopBus: this screen's speech, mic and yes question, the flow, and the service's jobs. Changes nothing on the phone. */
    private fun stopHere(source: String) {
        if (destroyed) return
        voices.output.stop()
        micStop()
        if (awaiting != null) { awaiting = null; yesNo.visibility = View.GONE }
        flow.stop(source)
        app.bharosa.access.BharosaAccess.stopEverything()
    }

    /** "Stop", "ruko", "ఆపు": stops everything that runs (StopBus), then shows that it stopped. */
    private fun stopAll(source: String, said: String) {
        app.bharosa.voice.StopBus.stop(source)
        flow.note("Heard ($source): \"$said\" · stop: speech, listening and any task stopped; nothing more changed")
        caption.text = STOPPED.get(lang.tag)
    }

    private fun micStop() {
        if (micOpen) { micOpen = false; earcons.play(app.bharosa.core.voice.Earcon.Kind.STOP) }
        voices.input.stop()
    }

    private fun freshCheck(): app.bharosa.trusted.AskTrusted.What? =
        lastCheck?.takeIf { System.currentTimeMillis() - it.atMillis < app.bharosa.trusted.AskTrusted.FRESH_MS }

    private fun rememberCheck(w: app.bharosa.trusted.AskTrusted.What) {
        lastCheck = w
        trustedRow?.visibility = View.VISIBLE
    }

    /** "Ask my son", "beta se poocho", "maa abbayini adugu" after a check. False when it is not such a sentence. */
    private fun onTrustedAsk(said: String): Boolean {
        val what = freshCheck() ?: return false
        if (!app.bharosa.core.trusted.TrustedAsk.isAsk(said, askTrusted.store.load())) return false
        flow.note("Heard: \"$said\" · ask a trusted person about the last check")
        showAsk(askTrusted.askBySaying(said, what, lang.tag))
        return true
    }

    /** The Ask buttons: the first person on the list, or the next one after the last asked. */
    private fun askTrustedButton(first: Boolean) {
        val what = freshCheck() ?: run { trustedRow?.visibility = View.GONE; return }
        showAsk(if (first) askTrusted.askFirst(what, lang.tag) else askTrusted.askSomeoneElse(what, lang.tag))
    }

    private fun showAsk(o: app.bharosa.trusted.AskTrusted.Outcome) {
        when (o) {
            is app.bharosa.trusted.AskTrusted.Outcome.Opened -> { flow.note(o.log); caption.text = o.say; voices.output.say(lang, o.say) }
            is app.bharosa.trusted.AskTrusted.Outcome.PickContact -> {
                caption.text = o.say; voices.output.say(lang, o.say)
                askAfterPick = true
                try { @Suppress("DEPRECATION") startActivityForResult(app.bharosa.trusted.ContactPick.intent(), app.bharosa.trusted.ContactPick.REQ) }
                catch (_: RuntimeException) { askAfterPick = false; flow.note("Trusted list: no contacts app to pick from") }
            }
            is app.bharosa.trusted.AskTrusted.Outcome.Failed -> { caption.text = o.say; voices.output.say(lang, o.say) }
        }
    }

    /** A contact came back from the picker: add them to the trusted list, then ask them if that is why it was opened. */
    private fun onTrustedPicked(data: Intent?) {
        val wanted = askAfterPick
        askAfterPick = false
        val p = app.bharosa.trusted.ContactPick.person(this, data)
        if (p == null) { flow.note("Trusted list: no contact picked"); return }
        val list = askTrusted.store.add(p)
        flow.note("Trusted list: added a ${p.relation.say.en} (${list.size} on the list)")
        val what = freshCheck()
        if (wanted && what != null) {
            // The person picked, also when a full list did not take them (index -1; review, 20 Dec).
            val i = list.indexOf(p)
            showAsk(askTrusted.open(list.people.getOrNull(i) ?: p, i, what, lang.tag))
        }
    }

    /** "Read this": the last shared text, else the words on the app behind Bharosa (never a password screen). */
    private fun onReadAsk(said: String): Boolean {
        if (!app.bharosa.core.read.ReadWords.isReadAsk(said)) return false
        val seen = app.bharosa.access.BharosaAccess.frontWords()?.takeIf { !it.privateScreen }
        // Never a payment or bank app, nor a screen with card, account or password details (security review).
        val refused = seen?.let { f -> app.bharosa.core.read.ReadWords.screenRefusal(f.text, app.bharosa.core.explain.ExplainTour.moneyApp(f.pkg,
            try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(f.pkg, 0)).toString() } catch (_: Exception) { null })) }
        val front = seen?.takeIf { refused == null }
        val text = lastText ?: front?.text
        flow.note("Heard: \"$said\" · read aloud: " + when { lastText != null -> "the last shared text"; text != null -> "the screen of ${front?.pkg}"; refused != null -> "refused, a private or money screen of ${seen?.pkg}"; else -> "nothing to read" })
        if (text == null) { tell((refused ?: app.bharosa.core.read.ReadWords.NOTHING_TO_READ)); return true }
        readAloud(text, null)
        return true
    }

    /** Reads [text] aloud part by part (read/TextReader). Codes in it are said as "a code", never read out. */
    private fun readAloud(text: String, from: String?) {
        // Never while a mic listens: shared words read aloud must not be heard as the person's yes (security review).
        if (app.bharosa.core.voice.MicGate.shared.listening(android.os.SystemClock.elapsedRealtime())) { flow.note("Read aloud skipped: Bharosa is listening"); return }
        val safe = app.bharosa.core.notify.ReadAloud.hideCodes(text, CODE_HIDDEN.get(lang.tag))
        if (from != null) flow.note("Read aloud: ${from}, ${safe.length} characters, read on this phone")
        if (!reader.start(safe, lang)) { tell(app.bharosa.core.read.ReadWords.NOTHING_TO_READ); return }
        caption.text = READING.get(lang.tag)
    }

    /** The menu's "Read my messages aloud": off by default; on needs Android's notification access too. */
    private fun toggleReadMessages() {
        val mr = app.bharosa.notify.MessageReader
        if (mr.enabled(this)) {
            mr.setEnabled(this, false)
            app.bharosa.voice.StopBus.stop("menu")
            flow.note("Read messages aloud: turned off")
            tell(READ_MESSAGES_STOPPED)
        } else {
            mr.setEnabled(this, true)
            flow.note("Read messages aloud: turned on" + if (mr.hasAccess(this)) "" else "; asking for notification access")
            if (mr.hasAccess(this)) tell(app.bharosa.core.notify.ReadAloud.TURNED_ON)
            else {
                tell(READ_MESSAGES_ACCESS)
                try { startActivity(mr.accessSettings(this)) } catch (_: RuntimeException) {
                    try { startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } catch (_: RuntimeException) { }
                }
            }
        }
        redrawHome()
    }

    // ---- tasks in other apps (access/StepRunner) -----------------------------

    /**
     * A request no recipe knows that names an app ("open YouTube and search
     * bhajans", "send Ravi a WhatsApp saying I reached"): Bharosa does it in
     * that app one step at a time, each step waiting for the person's Do it.
     * Without the model only opening an app and searching in it work.
     * Returns false when this is not such a request, so the flow handles it.
     */
    private fun onScreenTask(said: String, source: String): Boolean {
        if (app.bharosa.core.flow.UndoWords.isUndo(said)) return false
        val local = app.bharosa.core.drive.StepPlanner(said, 0).local(null)
        val named = app.bharosa.core.drive.AppBook.mentioned(said)?.first
        val modelReady = model?.ready == true
        if (local == null && !(named != null && modelReady)) return false
        flow.note("Heard ($source): \"$said\" · a task in ${named?.name ?: "an app"}, done step by step on the screen")
        if (app.bharosa.access.BharosaAccess.drive(said, lang.tag) { last -> runOnUiThread { if (!destroyed) flow.note("Steps ended: $last") } }) {
            caption.text = DRIVING.get(lang.tag)
            return true
        }
        // No accessibility service: opening the app still works from here; anything more needs the service.
        val pkgIntent = named?.packages?.firstNotNullOfOrNull { packageManager.getLaunchIntentForPackage(it) }
        if (local?.action == "open" && pkgIntent != null && local.target == named.name && !said.lowercase().let { t -> listOf("search", "खोज", "వెతుకు").any { it in t } }) {
            startActivity(pkgIntent)
            flow.note("Opened ${named.name} (accessibility service off, so no steps inside it)")
            return true
        }
        caption.text = NEED_ACCESS.get(lang.tag)
        voices.output.say(lang, NEED_ACCESS.get(lang.tag))
        flow.note("Steps on the screen need Bharosa's accessibility service; it is off")
        return true
    }

    // ---- the model rung (Gemma 4 E2B) --------------------------------------

    /** Loads the model in the background when its file is on the phone; keywords work meanwhile. */
    private fun loadModel() {
        val m = model
        if (m == null) { flow.note("Model: none in this build; keywords pick (rung 3)"); return }
        modelLoading = true
        refreshModel()
        modelThread.execute {
            val t0 = System.nanoTime()
            val ok = try { m.load() } finally { modelLoading = false }
            val ms = (System.nanoTime() - t0) / 1e6
            main.post {
                if (destroyed) return@post
                refreshModel()
                flow.note(if (m is app.bharosa.model.CloudEngine) "Model: ${ModelEngine.label(m)}. Requests go over the internet to Bharosa's server and Google Gemini; keywords still decide on disagreement"
                    else if (ok) "Model: ${GemmaPrompt.MODEL} ${m.status}, loaded in ${"%.0f".format(ms)} ms, on this phone"
                    else "Model: ${GemmaPrompt.MODEL} ${m.status}; keywords pick (rung 3)")
            }
        }
    }

    /**
     * The Flow is synchronous, so the model answers first, on its own thread,
     * and the sentence goes to the Flow when the reply is back (or after
     * [MODEL_WAIT_MS]). ModelPicker then reads the reply; the keywords still
     * decide when they disagree. Skipped when the phone is hot, for empty
     * text, and for a "don't" or two requests in one sentence (keywords decide those).
     */
    private fun hear(text: String?, source: String, listenMs: Double? = null, detail: String? = null) {
        val m = model
        val said = text?.trim().orEmpty()
        if (app.bharosa.core.voice.StopWords.isStop(said)) { stopAll(source, said); return }
        val kw = if (said.isEmpty()) null else Matcher.read(said)
        if (said.isNotEmpty()) app.bharosa.access.BharosaAccess.stopExplain()
        if (kw != null && kw.matches.isEmpty() && kw.refused.isEmpty() && onTrustedAsk(said)) return
        if (kw != null && kw.matches.isEmpty() && kw.refused.isEmpty() && onReadAsk(said)) return
        if (kw != null && kw.matches.isEmpty() && kw.refused.isEmpty() && onCheck(said)) return
        if (kw != null && kw.matches.isEmpty() && kw.refused.isEmpty() && onExplain(said)) return
        if (kw != null && kw.matches.isEmpty() && kw.refused.isEmpty() && onScreenTask(said, source)) return
        netMark = NetCalls.total
        if (m == null || !m.ready || kw == null || kw.refused.isNotEmpty() || kw.matches.size > 1 || hot()) {
            flow.heard(text, source, listenMs, detail); return
        }
        caption.text = THINKING.get(lang.tag)
        val t0 = System.nanoTime()
        val job = modelThread.submit<String?> { m.ask(said) }
        Thread {
            val raw = try { job.get(waitMs(), TimeUnit.MILLISECONDS) } catch (_: Exception) { job.cancel(true); null }
            val ms = (System.nanoTime() - t0) / 1e6
            main.post {
                if (destroyed) return@post
                if (raw != null) modelAnswers[said] = raw
                try {
                    flow.heard(text, source, listenMs, listOfNotNull(detail,
                        "${ModelEngine.label(m)} ${if (raw != null) "replied" else "gave no reply"} in ${"%.0f".format(ms)} ms" +
                            (if (raw != null) m.lastRate?.label()?.let { ", $it" } ?: "" else "") +
                            (if (m is app.bharosa.model.CloudEngine) " (over the internet)" else "")).joinToString(" · "))
                } finally { modelAnswers.remove(said) }
            }
        }.start()
    }

    // ---- the screen -------------------------------------------------------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun say(w: Say) = w.get(lang)
    /** The chosen language large; English under it, smaller, for a helper or a judge, unless English is chosen. */
    private fun twoLine(w: Say) = if (lang == Lang.EN) w.en else "${w.get(lang)}\n${w.en}"

    /**
     * The home screen, top to bottom in the order an elder needs it: the
     * language, what Bharosa is saying (big caption), Yes and No right under
     * it while Bharosa asks, the mic, typing, the problem tiles, undo. The
     * live numbers and the step readout (for judges and testing) sit in a
     * "Details" card at the end, open or closed as last left.
     * Built from Android's own widgets with the phone's theme (ui/Kit.kt).
     */
    private fun buildHome(): View {
        val k = Kit(this)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = k.grid() }

        val bar = android.widget.Toolbar(this).apply {
            title = "Bharosa"
            subtitle = say(UiWords.SUBTITLE)
            setTitleTextColor(k.onSurface); setSubtitleTextColor(k.muted)
            menu.add(0, MENU_DETAILS, 0, say(UiWords.DETAILS)).setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER)
            menu.add(0, MENU_PERMISSIONS, 1, say(UiWords.PERMISSIONS)).setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER)
            menu.add(0, MENU_LANGUAGES, 2, say(UiWords.LANGUAGES)).setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER)
            menu.add(0, MENU_MODEL, 3, say(UiWords.MODEL)).setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER)
            menu.add(0, MENU_READ_MESSAGES, 4, say(if (app.bharosa.notify.MessageReader.enabled(this@MainActivity)) READ_MESSAGES_OFF else READ_MESSAGES_ON))
                .setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER)
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    MENU_DETAILS -> { toggleDetails(); true }
                    MENU_PERMISSIONS -> { showFirstRun(); true }
                    MENU_LANGUAGES -> { showLanguages(); true }
                    MENU_MODEL -> { showModel(); true }
                    MENU_READ_MESSAGES -> { toggleReadMessages(); true }
                    else -> false
                }
            }
        }
        root.addView(bar)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(k.dp(16), k.dp(4), k.dp(16), k.dp(32))
        }

        // Language: three choices, the chosen one filled and ticked.
        val langs = k.row()
        Lang.entries.forEachIndexed { i, l ->
            langs.addView(k.segment(l.label, l == lang) { chooseLang(l) }, k.weight(if (i < Lang.entries.size - 1) 8 else 0))
        }
        col.addView(langs, k.matchWrap())

        // The mic: the one big action, a glowing orb at the top of the screen.
        val mic = k.orb(twoLine(UiWords.SPEAK)) { mic() }.apply {
            textSize = if (lang == Lang.EN) 26f else 21f
            setCompoundDrawablesRelativeWithIntrinsicBounds(0, android.R.drawable.ic_btn_speak_now, 0, 0)
            compoundDrawablePadding = k.dp(4)
            compoundDrawableTintList = android.content.res.ColorStateList.valueOf(k.onPrimary)
            contentDescription = say(UiWords.SPEAK)
        }
        col.addView(mic, (mic.layoutParams as LinearLayout.LayoutParams).apply { topMargin = k.dp(20) })
        // Hold to talk (20 Dec): hold the orb and let go to send; a tap still listens, a tap while listening stops.
        app.bharosa.voice.HoldToTalkTouch.attach(mic, app.bharosa.voice.HoldToTalkTouch(
            listening = { micOpen },
            speaking = { voices.output.speaking || reader.playing },
            onHush = { voices.output.stop(); if (reader.playing) reader.pause() },
            onStart = { mic() },
            onSend = { voices.input.finish() },
            onStop = { micStop() },
            onHolding = { h -> if (h) caption.text = LET_GO.get(lang.tag) },
        ))

        // What Bharosa is saying, large, for people who can't hear it well: a speech bubble under the orb.
        val talk = k.card(k.card, 20)
        talk.addView(k.eyebrow("Bharosa").apply { setPadding(0, 0, 0, k.dp(6)); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO })
        caption = k.text(say(UiWords.PROMPT), 26f, bold = true, color = k.onContainer).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        talk.addView(caption)
        // Why voice is not working, when it isn't (VoiceHelp). Hidden otherwise.
        hint = k.text("", 18f, color = k.onContainer).apply {
            visibility = View.GONE
            setPadding(0, k.dp(10), 0, 0)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        talk.addView(hint)
        col.addView(talk, k.matchWrap(20))

        // After a scam or AI check: ask a trusted person (20 Dec). Hidden until there is a check to ask about.
        val ask = k.row().apply { visibility = if (freshCheck() != null) View.VISIBLE else View.GONE }
        ask.addView(k.button(twoLine(ASK_FIRST), Kit.Style.TONAL, 19f) { askTrustedButton(first = true) }, k.weight(12))
        ask.addView(k.button(twoLine(ASK_ELSE), Kit.Style.OUTLINED, 19f) { askTrustedButton(first = false) }, k.weight(0))
        trustedRow = ask
        col.addView(ask, k.matchWrap(12))

        // Yes and No, right under the question while Bharosa asks.
        yesNo = k.row().apply { visibility = View.GONE }
        yesNo.addView(k.button(twoLine(UiWords.YES), Kit.Style.FILLED, 26f, fill = k.yes) { deliver(Reply.Tapped(Confirm.Answer.YES)) }, k.weight(12, 104))
        yesNo.addView(k.button(twoLine(UiWords.NO), Kit.Style.FILLED, 26f, fill = k.no) { deliver(Reply.Tapped(Confirm.Answer.NO)) }, k.weight(0, 104))
        col.addView(yesNo, k.matchWrap(12))

        // Or type it.
        val typeRow = k.row()
        typed = EditText(this).apply {
            hint = say(UiWords.TYPE_HINT); textSize = 20f; imeOptions = EditorInfo.IME_ACTION_GO; isSingleLine = true
            setTextColor(k.onSurface); setHintTextColor(k.muted)
            minHeight = k.dp(64)
            setPadding(k.dp(16), k.dp(12), k.dp(16), k.dp(12))
            background = android.graphics.drawable.GradientDrawable().apply { setColor(k.card); cornerRadius = k.dp(32).toFloat(); setStroke(k.dp(1), k.outline) }
            // Should-fix 8: a hardware Enter (scrcpy) arrives as key down and key up; send once, on down.
            setOnEditorActionListener { _, actionId, event ->
                val key = when {
                    event == null -> null
                    event.action == KeyEvent.ACTION_DOWN -> TypedInput.Key.DOWN
                    else -> TypedInput.Key.UP
                }
                if (TypedInput.sends(actionId == EditorInfo.IME_ACTION_GO, key)) go()
                true
            }
        }
        typeRow.addView(typed, k.weight(8))
        typeRow.addView(k.button(say(UiWords.GO), Kit.Style.TONAL, 20f) { go() })
        col.addView(typeRow, k.matchWrap(16))

        // Or tap the problem: two tiles a row.
        buttonsTitle = k.eyebrow(say(UiWords.TAP_PROBLEM))
        col.addView(buttonsTitle)
        val grid = android.widget.GridLayout(this).apply { columnCount = 2 }
        var n = 0
        for ((id, label) in Recipes.labels) {
            val tile = k.button(twoLine(label), Kit.Style.TONAL, 19f) { flow.tapped(id, BigButtons.slots(id)) }.apply {
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                minHeight = k.dp(104); minimumHeight = k.dp(104)
                // A cyan dot on a fix for the phone, a violet one on an everyday task.
                setCompoundDrawablesRelativeWithIntrinsicBounds(k.dot(if (id.kind == RecipeId.Kind.FIX) k.cyan else k.violet), null, null, null)
                compoundDrawablePadding = k.dp(12)
            }
            val lp = android.widget.GridLayout.LayoutParams(
                android.widget.GridLayout.spec(n / 2), android.widget.GridLayout.spec(n % 2, 1f)).apply {
                width = 0
                setMargins(if (n % 2 == 0) 0 else k.dp(6), k.dp(6), if (n % 2 == 0) k.dp(6) else 0, k.dp(6))
            }
            grid.addView(tile, lp)
            n++
        }
        col.addView(grid, k.matchWrap())

        // Puts back what the last request changed (same as saying "undo", "वापस करो", "వెనక్కి").
        col.addView(k.button("↩  " + twoLine(UiWords.UNDO), Kit.Style.OUTLINED, 20f) { flow.undo("tap") }, k.matchWrap(16))

        // Details for judges and testing: live numbers and every step.
        val details = k.card(k.card, 12)
        header = TextView(this).apply {
            textSize = 15f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD); setTextColor(k.onSurface)
        }
        details.addView(header)
        status = k.text("", 14f, color = k.muted).apply { setPadding(0, k.dp(6), 0, 0) }
        details.addView(status)
        val meterRow = k.row()
        meterLine = k.text("", 14f, color = k.muted)
        meterRow.addView(meterLine, k.weight(8))
        meterRow.addView(k.button("Reset meter", Kit.Style.OUTLINED, 15f) { meter.reset(); meterLine.text = meter.summary(); flow.note("Meter reset") })
        details.addView(meterRow, k.matchWrap(8))
        details.addView(k.text("Step readout", 16f, bold = true).apply { setPadding(0, k.dp(12), 0, k.dp(4)) })
        readout = TextView(this).apply {
            typeface = Typeface.MONOSPACE; textSize = 12f
            setBackgroundColor(Color.rgb(4, 5, 8)); setTextColor(Color.rgb(124, 245, 196))
            setPadding(k.dp(8), k.dp(8), k.dp(8), k.dp(8)); setTextIsSelectable(true)
        }
        details.addView(readout)
        detailsCard = details
        details.visibility = if (detailsOpen()) View.VISIBLE else View.GONE
        col.addView(k.button(say(UiWords.DETAILS) + "  ▾", Kit.Style.OUTLINED, 18f) { toggleDetails() }, k.matchWrap(24))
        col.addView(details, k.matchWrap(8))

        scroll = ScrollView(this).apply { addView(col) }
        root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        return root
    }

    private var detailsCard: View? = null
    /** Open by default, so the step readout shows in the demo; closing it is remembered. */
    private fun detailsOpen() = getSharedPreferences("ui", MODE_PRIVATE).getBoolean("details_open", true)

    private fun toggleDetails() {
        val open = !detailsOpen()
        getSharedPreferences("ui", MODE_PRIVATE).edit().putBoolean("details_open", open).apply()
        detailsCard?.visibility = if (open) View.VISIBLE else View.GONE
        if (open) scroll.post { detailsCard?.let { scroll.smoothScrollTo(0, it.top) } }
    }

    private fun chooseLang(l: Lang) {
        lang = l
        getSharedPreferences("ui", MODE_PRIVATE).edit().putString("lang", l.tag).apply()
        app.bharosa.access.BharosaAccess.lang = l.tag
        app.bharosa.entry.BharosaWidget.refresh(this)   // the home-screen widget's words follow the language
        voices.input.prepare(l)          // load the speech model for this language early, if there is one
        readEngine()
        redrawHome()
        flow.note("Language: ${l.tag}. Voice in: ${VoiceClaims.voiceIn(engineKind)}. $engine")
        voiceCheck()
    }

    companion object {
        /** The longest the model may take on one sentence before the keywords pick alone. */
        const val MODEL_WAIT_MS = 6_000L
        private val CLOUD_ON = app.bharosa.core.flow.Words(
            "Cloud AI is on. Your requests go over the internet to Google Gemini. Bharosa still asks before changing anything.",
            "क्लाउड AI चालू है। आपके अनुरोध इंटरनेट से Google Gemini तक जाते हैं। कुछ भी बदलने से पहले भरोसा अब भी पूछता है।",     // needs native check
            "క్లౌడ్ AI ఆన్‌లో ఉంది. మీ అభ్యర్థనలు ఇంటర్నెట్ ద్వారా Google Gemini కి వెళ్తాయి. ఏదైనా మార్చే ముందు భరోసా ఇప్పటికీ అడుగుతుంది.")  // needs native check
        private val CLOUD_WHY = app.bharosa.core.flow.Words(
            "Cloud AI: with no model file on the phone, Bharosa can use Google Gemini over the internet. The scam check never uses it.",
            "क्लाउड AI: फ़ोन पर मॉडल फ़ाइल न हो तो भरोसा इंटरनेट से Google Gemini इस्तेमाल कर सकता है। धोखे की जाँच इसे कभी इस्तेमाल नहीं करती।", // needs native check
            "క్లౌడ్ AI: ఫోన్‌లో మోడల్ ఫైల్ లేకపోతే భరోసా ఇంటర్నెట్ ద్వారా Google Gemini వాడగలదు. మోసం తనిఖీ దాన్ని ఎప్పుడూ వాడదు.")     // needs native check
        private val CLOUD_TURN_OFF = app.bharosa.core.flow.Words("Turn cloud AI off", "क्लाउड AI बंद करें", "క్లౌడ్ AI ఆపండి")   // needs native check
        private val CLOUD_TURN_ON = app.bharosa.core.flow.Words("Turn cloud AI on (uses internet)", "क्लाउड AI चालू करें (इंटरनेट)", "క్లౌడ్ AI ఆన్ చేయండి (ఇంటర్నెట్)") // needs native check
        /** A shared picture is read up to this size for its AI labels (they sit near the start). */
        private const val MAX_PHOTO_BYTES = 24 * 1024 * 1024
        /** Shown while the model reads the sentence (Hindi and Telugu need a native check, like the other lines). */
        private val THINKING = app.bharosa.core.flow.Words("One moment…", "एक पल…", "ఒక్క క్షణం…")
        private const val REQ_MIC = 1
        private val DRIVING = app.bharosa.core.flow.Words(
            "I'm doing it on the screen now. Watch the bar at the top: press Do it for each step, or Stop.",
            "मैं अभी स्क्रीन पर कर रहा हूँ। ऊपर की पट्टी देखिए: हर कदम के लिए 'करो' दबाइए, या रोकें।",          // needs native check
            "ఇప్పుడు స్క్రీన్‌పై చేస్తున్నాను. పైన ఉన్న పట్టీ చూడండి: ప్రతి అడుగుకు 'చెయ్యి' నొక్కండి, లేదా ఆపు.")  // needs native check
        private val NEED_ACCESS = app.bharosa.core.flow.Words(
            "To do things inside apps, turn on Bharosa in Settings, Accessibility. Open Permissions from the menu to find it.",
            "ऐप के अंदर काम करने के लिए सेटिंग, सुलभता में भरोसा चालू कीजिए। मेनू में अनुमतियाँ खोलिए।",          // needs native check
            "యాప్‌లలో పనులు చేయడానికి సెట్టింగ్స్, యాక్సెసిబిలిటీలో భరోసాను ఆన్ చేయండి. మెనూలో అనుమతులు తెరవండి.")  // needs native check
        private const val REQ_SPEECH_APP = 2
        /** Intent extra: open already listening (the Ask Bharosa tile). */
        const val EXTRA_LISTEN = "app.bharosa.LISTEN"
        private const val MAX_LINES = 300
        private const val MENU_DETAILS = 1
        private const val MENU_PERMISSIONS = 2
        private const val MENU_LANGUAGES = 3
        private const val MENU_MODEL = 4
        private const val REQ_PICK_MODEL = 41
        private const val MENU_READ_MESSAGES = 5
        /** A shared picture up to this size is kept in memory to send to a trusted person. */
        private const val MAX_ASK_PHOTO_BYTES = 8 * 1024 * 1024
        // 20 Dec lines. Hindi and Telugu need a native check, like the others.
        private val STOPPED = app.bharosa.core.flow.Words("Stopped.", "रोक दिया।", "ఆపేశాను.")                                 // needs native check
        private val LET_GO = app.bharosa.core.flow.Words("Listening. Let go when you're done.", "सुन रहा हूँ। बोलकर छोड़ दीजिए।", "వింటున్నాను. చెప్పాక వదలండి.") // needs native check
        private val READING = app.bharosa.core.flow.Words("Reading it aloud. Say stop to stop.", "पढ़कर सुना रहा हूँ। रोकने के लिए 'रुको' कहिए।",
            "చదివి వినిపిస్తున్నాను. ఆపాలంటే 'ఆపు' అనండి.")                                                                // needs native check
        private val CODE_HIDDEN = app.bharosa.core.flow.Words("a code", "एक कोड", "ఒక కోడ్")
        private val ASK_FIRST = Say("Ask someone I trust", "भरोसेमंद से पूछो", "నమ్మినవారిని అడుగు")                       // needs native check
        private val ASK_ELSE = Say("Ask someone else", "किसी और से पूछो", "ఇంకొకరిని అడుగు")                              // needs native check
        private val READ_MESSAGES_ON = Say("Read my messages aloud", "मेरे संदेश पढ़कर सुनाओ", "నా సందేశాలు చదివి వినిపించు") // needs native check
        private val READ_MESSAGES_OFF = Say("Stop reading my messages", "संदेश पढ़ना बंद करो", "సందేశాలు చదవడం ఆపు")         // needs native check
        private val READ_MESSAGES_STOPPED = app.bharosa.core.flow.Words("I won't read your messages aloud any more.",
            "अब मैं आपके संदेश नहीं पढ़ूँगा।", "ఇక మీ సందేశాలు చదవను.")                                                     // needs native check
        private val READ_MESSAGES_ACCESS = app.bharosa.core.flow.Words(
            "One more step: on the next page, turn on Bharosa so it can see new messages.",
            "एक कदम और: अगले पेज पर भरोसा चालू कीजिए ताकि वह नए संदेश देख सके।",
            "ఇంకో అడుగు: తర్వాతి పేజీలో భరోసాను ఆన్ చేయండి, అప్పుడు కొత్త సందేశాలు చూడగలదు.")                            // needs native check
    }
}
