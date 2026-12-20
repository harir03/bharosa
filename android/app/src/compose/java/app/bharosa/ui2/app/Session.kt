package app.bharosa.ui2.app

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import app.bharosa.Lang
import app.bharosa.Recipes
import app.bharosa.core.Confirm
import app.bharosa.core.KeywordPicker
import app.bharosa.core.Ladder
import app.bharosa.core.Matcher
import app.bharosa.core.RecipeId
import app.bharosa.core.Rung
import app.bharosa.core.Step
import app.bharosa.core.access.pick
import androidx.compose.ui.graphics.asImageBitmap
import app.bharosa.core.check.AiCheck
import app.bharosa.core.flow.BigButtons
import app.bharosa.core.flow.Did
import app.bharosa.core.flow.Ending
import app.bharosa.core.flow.Flow
import app.bharosa.core.flow.FlowPort
import app.bharosa.core.flow.Found
import app.bharosa.core.flow.Meter
import app.bharosa.core.flow.MeterSample
import app.bharosa.core.flow.Parts
import app.bharosa.core.flow.Reply
import app.bharosa.core.flow.Summary
import app.bharosa.core.flow.VoiceClaims
import app.bharosa.core.flow.Words
import app.bharosa.core.model.GemmaPrompt
import app.bharosa.core.model.GemmaReply
import app.bharosa.core.model.ModelPicker
import app.bharosa.core.ui.Phase
import app.bharosa.core.ui.ScreenWords
import app.bharosa.core.ui.TaskDetails
import app.bharosa.core.ui.TrustedAsk
import app.bharosa.core.voice.Engine
import app.bharosa.core.voice.VoiceHelp
import app.bharosa.core.voice.VoiceProblem
import app.bharosa.model.CloudEngine
import app.bharosa.model.ModelEngine
import app.bharosa.model.PickedModel
import app.bharosa.ui.FirstRun
import app.bharosa.ui.PhoneMeter
import app.bharosa.ui.RecipeBridge
import app.bharosa.ui.StepLog
import app.bharosa.ui.words
import app.bharosa.ui2.contracts.ActivityFeed
import app.bharosa.ui2.contracts.CheckOutcome
import app.bharosa.ui2.contracts.Checked
import app.bharosa.ui2.contracts.OnboardingController
import app.bharosa.ui2.contracts.ScreenCheck
import app.bharosa.ui2.contracts.SetupStep
import app.bharosa.ui2.contracts.TrustedPeople
import app.bharosa.ui2.contracts.Unsubscribe
import app.bharosa.ui2.state.AskCard
import app.bharosa.ui2.state.CheckKeys
import app.bharosa.ui2.state.DoneCard
import app.bharosa.ui2.state.ResultCard
import app.bharosa.ui2.state.UiActions
import app.bharosa.ui2.state.UiStore
import app.bharosa.ui2.state.taskList
import app.bharosa.voice.LiveSpeech
import app.bharosa.voice.VoiceSet
import app.bharosa.voice.Voices
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * The new screens' side of a request: the same pieces MainActivity wires
 * (core Flow over the ladder, Voices, RecipeBridge, PhoneMeter, StepLog, the
 * model engines), with the screen state in [UiStore] instead of views. The
 * request logic itself stays in core (Flow, Matcher, checks); this class only
 * connects it to the phone and to the screen, the way MainActivity does.
 * Every change still waits for a spoken or tapped yes (Flow), and "no" wins.
 * Phone-only, untested.
 */
class Session(private val act: Activity, private val s: UiStore) : UiActions {
    private val main = Handler(Looper.getMainLooper())
    private var destroyed = false
    private var lang = savedLang()
    private val log = StepLog(File(act.filesDir, "steps.jsonl"))
    private val bridge = RecipeBridge(act)
    private val phone = PhoneMeter(act)
    private val meter = Meter()
    private val picked = PickedModel(act)
    private var model: ModelEngine? = ModelEngine.create(act)
    private val modelAnswers = ConcurrentHashMap<String, String>()
    private val modelThread = Executors.newSingleThreadExecutor()
    @Volatile private var modelLoading = false
    // Before the voices: their start-up lines go to flow.note (as in MainActivity, where the Flow is made first).
    private val flow: Flow = Flow(port(), Ladder(listOf(ModelPicker { modelAnswers[it.trim()] }, KeywordPicker()))) { hot() }
    private val cam = app.bharosa.explain.CameraExplain(act) { lang.tag }
    private val voices: VoiceSet = Voices.create(act, ::note) { p, l -> act.runOnUiThread { tellVoice(p, l) } }
    private var engineKind = Engine.ANDROID
    private var awaiting: ((Reply) -> Unit)? = null
    private var atStart = PhoneMeter.Reading(null, null, null)
    /** The recipe the running part is about (set by detect), for "Will change" and the English gloss. */
    private var current: RecipeId? = null
    private var lastSaid = ""
    /** Requests that went over the internet for the request now running (the cloud AI). */
    private var netCalls = 0
    private var lastResult: CheckOutcome? = null

    // The parts other workers build, through the contracts in ui2/contracts (see Adapters.kt).
    private val feed: ActivityFeed = StepLogFeed(act, log.file) { flow.canUndo }.also { it.onUndo = { flow.undo("tap") } }
    private val setup: OnboardingController = BasicSetup(act, { voices.output.hasVoice(it) })
    private val people: TrustedPeople = ContactsTrusted(act)
    private val check: ScreenCheck = BasicCheck(act, ::scamOpinion)
    private val subs = mutableListOf<Unsubscribe>()

    init {
        ModelEngine.shared = model
        app.bharosa.core.model.ModelLabel.now = ModelEngine.label(model)
        app.bharosa.access.BharosaAccess.lang = lang.tag
        voices.input.prepare(lang)
        engineKind = voices.input.choice(lang).engine
        s.lang = lang.tag
        s.setupDone = setup.finished
        s.tasks = taskList(Recipes.labels.mapValues { it.value.words() })
        s.settings = s.settings.copy(showDetails = prefs().getBoolean("details_open", true), readAloud = prefs().getBoolean("read_aloud", false))
        subs += feed.observe { s.feed = feed.entries() }
        subs += setup.observe { refreshSetup() }
        subs += people.observe { s.trusted = people.list() }
        s.feed = feed.entries()
        s.trusted = people.list()
        refreshSetup()
        refreshCloud()
        val version = runCatching { act.packageManager.getPackageInfo(act.packageName, 0).versionName }.getOrNull() ?: "?"
        flow.note("Bharosa $version (new screens). " + (if (cloud()) "Cloud AI ON: model requests go over the internet to Gemini." else "Cloud AI off: no internet used by Bharosa.") + " Log: ${log.file.path}")
        flow.note("Voice in (${lang.tag}): ${VoiceClaims.voiceIn(engineKind)}. ${voices.input.engineFor(lang)}")
        LiveSpeech.onPartial = { t -> if (s.phase == Phase.LISTENING) s.live = t }
        LiveSpeech.onLevel = { l -> s.level = l }
        loadModel()
        main.postDelayed({ voiceCheck() }, 1500)
    }

    private fun prefs() = act.getSharedPreferences("ui", Activity.MODE_PRIVATE)
    private fun Words.now() = get(lang.tag)
    private fun note(t: String) = act.runOnUiThread { if (!destroyed) flow.note(t) }
    private fun cloud(): Boolean = model is CloudEngine
    private fun hot(): Boolean = (phone.thermal() ?: PowerManager.THERMAL_STATUS_NONE) >= PowerManager.THERMAL_STATUS_SEVERE

    private fun savedLang(): Lang {
        val tag = VoiceHelp.startTag(prefs().getString("lang", null), java.util.Locale.getDefault().language)
        return Lang.entries.first { it.tag.startsWith(tag) }
    }

    /** Shows [text] and says it (every spoken line is on screen too). */
    private fun tell(text: String, then: () -> Unit = {}) {
        s.caption = text
        lastSaid = text
        voices.output.say(lang, text, then)
    }

    // ---- lifecycle (from ComposeMainActivity) ------------------------------------

    fun restore(state: Bundle?) = cam.restore(state)
    fun save(out: Bundle) = cam.save(out)

    fun resumed() {
        flow.back()
        engineKind = voices.input.choice(lang).engine
        refreshSetup()
        s.feed = feed.entries()
    }

    fun paused() = flow.left()

    fun destroy() {
        destroyed = true
        main.removeCallbacksAndMessages(null)
        awaiting = null
        LiveSpeech.onPartial = null; LiveSpeech.onLevel = null
        subs.forEach { it.close() }
        modelThread.execute { model?.close() }
        modelThread.shutdown()
        voices.release(); log.close()
    }

    /** The side key, the Ask Bharosa tile (EXTRA_LISTEN) and Share to Bharosa. */
    fun onIntent(i: Intent?, first: Boolean) {
        if (i == null || !first) return
        val asked = i.action == Intent.ACTION_ASSIST || i.action == Intent.ACTION_VOICE_COMMAND || i.getBooleanExtra(app.bharosa.MainActivity.EXTRA_LISTEN, false)
        if (asked && s.setupDone && !flow.busy) {
            i.removeExtra(app.bharosa.MainActivity.EXTRA_LISTEN)
            flow.note("Opened from the assistant key or the tile: listening")
            main.postDelayed({ if (!destroyed && !flow.busy) micStart() }, 300)
        }
        if (i.action == Intent.ACTION_SEND && s.setupDone) main.postDelayed({ if (!destroyed) onShared(i) }, 600)
    }

    fun onPermission(requestCode: Int) {
        refreshSetup()
        if (requestCode == REQ_MIC) { if (hasMic()) micStart() else tellVoice(VoiceProblem.MIC_REFUSED, lang) }
    }

    fun onResult(requestCode: Int, resultCode: Int, data: Intent?) {
        when (requestCode) {
            app.bharosa.explain.CameraExplain.REQ_CAMERA_EXPLAIN -> {
                s.caption = ScreenWords.THINKING.now()
                cam.onResult(resultCode == Activity.RESULT_OK) { said -> act.runOnUiThread { if (!destroyed) tell(said) } }
            }
            REQ_PICK_MODEL -> onModelPicked(if (resultCode == Activity.RESULT_OK) data?.data else null)
            REQ_PICK_PHOTO -> data?.data?.takeIf { resultCode == Activity.RESULT_OK }?.let { readPhoto(it, fromScreen = false) }
            REQ_SPEECH_APP -> {
                val text = data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
                if (resultCode == Activity.RESULT_OK && !text.isNullOrBlank()) hear(text, "voice", null, "the phone's voice-typing screen")
                else { s.phase = Phase.IDLE; flow.note("Voice-typing screen closed with no text") }
            }
            REQ_CONTACT -> (people as? ContactsTrusted)?.onPicked(if (resultCode == Activity.RESULT_OK) data?.data else null)
        }
    }

    // ---- voice -------------------------------------------------------------------

    private fun hasMic() = act.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun voiceCheck() {
        if (destroyed) return
        val (rec, onDevice) = voices.recognizer()
        val out = voices.output
        flow.note(VoiceHelp.checkLine(rec, onDevice, out.ready, out.hasVoice(lang), lang.tag))
        when {
            !rec -> tellVoice(VoiceProblem.NO_RECOGNIZER, lang, speak = false)
            out.ready == false -> tellVoice(VoiceProblem.NO_TTS, lang)
            out.hasVoice(lang) == false -> tellVoice(VoiceProblem.NO_VOICE_FOR_LANGUAGE, lang)
            else -> s.hint = null
        }
    }

    /** Why voice can't work, on screen (amber) and, for a hearing problem, said. */
    private fun tellVoice(p: VoiceProblem, l: Lang, speak: Boolean = true) {
        if (destroyed) return
        val words = VoiceHelp.words(p, l.label).pick(l.tag)
        s.hint = words
        if (s.phase == Phase.LISTENING) s.phase = Phase.IDLE
        flow.note("Voice: ${p.readout} (${l.tag})")
        val outputProblem = p == VoiceProblem.NO_TTS || p == VoiceProblem.NO_VOICE_FOR_LANGUAGE
        if (speak && !outputProblem) voices.output.say(lang, words)
    }

    /** No recognition service: the phone may still have a voice-typing screen. */
    private fun speechApp(): Boolean {
        val i = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, lang.tag)
            .putExtra(android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        if (i.resolveActivity(act.packageManager) == null) return false
        return try {
            @Suppress("DEPRECATION") act.startActivityForResult(i, REQ_SPEECH_APP)
            flow.note("No speech service; opened the phone's voice-typing screen")
            true
        } catch (_: ActivityNotFoundException) { false }
    }

    override fun micStart() {
        if (!hasMic()) { act.requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC); return }
        // While Bharosa waits for a yes, the mic is already listening for it: a press only shows that.
        if (awaiting != null) return
        val ear = voices.input
        if (!ear.available) { if (!speechApp()) tellVoice(VoiceProblem.NO_RECOGNIZER, lang); return }
        s.phase = Phase.LISTENING; s.live = ""; s.liveEnglish = null; s.level = 0f; s.hint = null; s.done = null
        val t0 = System.nanoTime()
        val before = ear.lastTiming
        val chosen = ear.choice(lang).engine
        ear.listen(lang) { text ->
            if (destroyed) return@listen
            val t = ear.lastTiming?.takeIf { it !== before }
            val ms = t?.afterSpeechMs?.toDouble() ?: t?.totalMs?.toDouble() ?: ((System.nanoTime() - t0) / 1e6)
            engineKind = t?.engine ?: chosen
            s.level = 0f
            val problem = ear.lastProblem
            if (text.isNullOrBlank() && problem != null) { tellVoice(problem, lang); return@listen }
            hear(text, "voice", ms, VoiceClaims.heardDetail(engineKind, t?.line()))
        }
    }

    /** Push-to-talk released, or Stop pressed: end listening and keep what was heard. */
    override fun micFinish() { LiveSpeech.finish() }

    override fun chooseLang(tag: String) {
        val l = Lang.entries.firstOrNull { it.tag == tag } ?: return
        lang = l
        prefs().edit().putString("lang", l.tag).apply()
        app.bharosa.access.BharosaAccess.lang = l.tag
        voices.input.prepare(l)
        engineKind = voices.input.choice(l).engine
        s.lang = l.tag
        refreshSetup()
        flow.note("Language: ${l.tag}. Voice in: ${VoiceClaims.voiceIn(engineKind)}. ${voices.input.engineFor(l)}")
        voiceCheck()
    }

    // ---- a request -----------------------------------------------------------------

    /**
     * As MainActivity.hear: the screen checks and the explain and app-step
     * requests first; then the model (when loaded and the phone is not hot)
     * reads the sentence before the Flow picks, and keywords still decide on
     * disagreement.
     */
    private fun hear(text: String?, source: String, listenMs: Double? = null, detail: String? = null) {
        val m = model
        val said = text?.trim().orEmpty()
        s.live = said
        s.phase = Phase.THINKING
        netCalls = 0
        val kw = if (said.isEmpty()) null else Matcher.read(said)
        if (said.isNotEmpty()) app.bharosa.access.BharosaAccess.stopExplain()
        val plain = kw != null && kw.matches.isEmpty() && kw.refused.isEmpty()
        if (plain && onCheckAsk(said)) return
        if (plain && onExplain(said)) return
        if (plain && onScreenTask(said, source)) return
        if (m == null || !m.ready || kw == null || kw.refused.isNotEmpty() || kw.matches.size > 1 || hot()) {
            flow.heard(text, source, listenMs, detail); return
        }
        s.caption = ScreenWords.THINKING.now()
        val t0 = System.nanoTime()
        val job = modelThread.submit<String?> { m.ask(said) }
        if (m is CloudEngine) netCalls++
        Thread {
            val raw = try { job.get(if (cloud()) app.bharosa.core.model.CloudAi.WAIT_MS else MODEL_WAIT_MS, TimeUnit.MILLISECONDS) } catch (_: Exception) { job.cancel(true); null }
            val ms = (System.nanoTime() - t0) / 1e6
            main.post {
                if (destroyed) return@post
                if (raw != null) modelAnswers[said] = raw
                try {
                    flow.heard(text, source, listenMs, listOfNotNull(detail,
                        "${ModelEngine.label(m)} ${if (raw != null) "replied" else "gave no reply"} in ${"%.0f".format(ms)} ms" +
                            (if (m is CloudEngine) " (over the internet)" else "")).joinToString(" · "))
                } finally { modelAnswers.remove(said) }
            }
        }.start()
    }

    private fun port() = object : FlowPort {
        override fun langTag() = lang.tag
        override fun wallMillis() = System.currentTimeMillis()
        override fun monoNanos() = System.nanoTime()
        override fun needsYes(id: RecipeId) = bridge.needsYes(id)
        override fun detect(id: RecipeId, slots: Map<String, String>): Found {
            current = id
            Recipes.labels[id]?.let { s.liveEnglish = it.en }
            return bridge.detect(id, slots)
        }
        override fun fix(id: RecipeId, slots: Map<String, String>): Did { s.phase = Phase.WORKING; return bridge.fix(id, slots) }
        override fun verify(id: RecipeId, slots: Map<String, String>): Found? = bridge.verify(id, slots)
        override fun undo(id: RecipeId): Did? = bridge.undo(id)
        override fun verifyDelayMs(id: RecipeId): Long = bridge.verifyDelayMs(id)
        override fun missing(id: RecipeId, slots: Map<String, String>) = app.bharosa.core.fix.FollowUp.of(id, slots)
        override fun later(ms: Long, then: () -> Unit) { main.postDelayed({ if (!destroyed) then() }, ms) }
        override fun freeAnswer(heard: String): String? = modelAnswers[heard.trim()]?.let { GemmaReply.parse(it)?.answer }
        override fun say(text: String, then: () -> Unit) { if (!destroyed) tell(text, then) }

        /** Listens for haan / avunu / yes; the Yes and No buttons answer too. Silence never acts. */
        override fun askYes(then: (Reply) -> Unit) {
            if (destroyed) return
            awaiting = then
            val id = current
            s.ask = AskCard(lastSaid, id?.let { Parts.NAMES[it]?.now() }, id != null && app.bharosa.core.ui.AskFacts.canUndo(id))
            s.phase = Phase.ASKING
            if (hasMic() && voices.input.available) {
                engineKind = voices.input.choice(lang).engine
                flow.note(VoiceClaims.listeningForYes(engineKind))
                voices.input.listen(lang) { text ->
                    if (awaiting == null) return@listen
                    if (text.isNullOrBlank()) { flow.note("No spoken answer; waiting for a tap on Yes or No"); return@listen }
                    deliver(Reply.Spoken(text))
                }
            }
        }

        override fun stopAsking() {
            awaiting = null
            voices.input.stop()
            s.ask = null
            if (s.phase == Phase.ASKING) s.phase = Phase.WORKING
        }

        /** Nothing understood: the big buttons. */
        override fun showButtons() { s.route = Routes.TASKS }

        override fun started(request: Int) {
            atStart = phone.read()
            s.done = null
            if (s.phase == Phase.IDLE || s.phase == Phase.DONE) s.phase = Phase.THINKING
        }

        override fun step(step: Step) { log.append(step.toJsonLine()) }

        override fun finished(summary: Summary) {
            val end = phone.read()
            val sample = MeterSample(
                System.currentTimeMillis(), summary.request, summary.pick?.recipe?.name, summary.ending.name,
                summary.totalMs, atStart.batteryPct, end.batteryPct, atStart.thermal, end.thermal, atStart.tempC, end.tempC,
            )
            meter.add(sample)
            log.append(sample.toJsonLine())
            awaiting = null
            s.ask = null
            val e = summary.ending
            if (e == Ending.NO_MATCH || e == Ending.NOT_HEARD || e == Ending.CANCELLED) { s.phase = Phase.IDLE }
            else {
                val changed = e == Ending.FIXED || e == Ending.DONE || e == Ending.MIXED || e == Ending.UNDONE
                s.done = DoneCard(lastSaid, ok = changed || e == Ending.NO_FAULT || e == Ending.OPENED_PAGE || e == Ending.ANSWERED,
                    canUndo = flow.canUndo && changed && e != Ending.UNDONE, details = details(summary, end))
                s.phase = Phase.DONE
            }
            current = null
            // StepLog writes on its own thread; read the feed once the meter line is on disk.
            main.postDelayed({ if (!destroyed) s.feed = feed.entries() }, 400)
        }
    }

    private fun details(summary: Summary, end: PhoneMeter.Reading): List<TaskDetails.Row> {
        val m = model
        val by = when (summary.pick?.rung) {
            Rung.MODEL -> if (m is CloudEngine) "${ModelEngine.label(m)} (cloud AI, internet)" else "${GemmaPrompt.MODEL} on this phone"
            Rung.KEYWORDS -> "Keywords on this phone"
            Rung.BUTTONS -> "Big button"
            Rung.EMBEDDING -> "Embeddings on this phone"
            null -> if (summary.ending == Ending.ANSWERED && m != null) ModelEngine.label(m) else "—"
        }
        return TaskDetails.rows(TaskDetails.Inputs(summary.steps, summary.totalMs, atStart.batteryPct, end.batteryPct,
            atStart.tempC, end.tempC, phone.ram(), netCalls, by, null))
    }

    private fun deliver(reply: Reply) {
        val cb = awaiting ?: return
        awaiting = null
        voices.input.stop()
        s.ask = null
        s.phase = Phase.WORKING
        cb(reply)
    }

    override fun yes() = deliver(Reply.Tapped(Confirm.Answer.YES))
    override fun no() = deliver(Reply.Tapped(Confirm.Answer.NO))
    override fun undo() { s.done = null; flow.undo("tap") }
    override fun closeDone() { s.done = null; s.phase = Phase.IDLE }

    /** A big button on All tasks or an Often asked row. */
    override fun task(key: String) {
        s.route = Routes.HOME
        when (key) {
            CheckKeys.SCAM -> check.checkScreen(::showResult)
            CheckKeys.AI -> pickPhoto()
            CheckKeys.EXPLAIN -> { s.live = ScreenWords.EXPLAIN_SCREEN.now(); onExplain(null) }
            CheckKeys.CAMERA -> camera()
            else -> {
                val id = runCatching { RecipeId.valueOf(key) }.getOrNull() ?: return
                s.live = Recipes.labels[id]?.words()?.now().orEmpty()
                flow.tapped(id, BigButtons.slots(id))
            }
        }
    }

    // ---- checks, explain, steps in other apps (as MainActivity) ---------------------

    /** "Is this a scam?" reads the screen behind; "is this made by AI?" picks a photo. False when neither. */
    private fun onCheckAsk(said: String): Boolean {
        if (AiCheck.isAsk(said)) { flow.note("Heard: \"$said\" · AI-or-not: pick a photo"); pickPhoto(); return true }
        if (!app.bharosa.core.check.ScamCheck.isAsk(said)) return false
        flow.note("Heard: \"$said\" · scam check of the screen behind Bharosa")
        check.checkScreen(::showResult)
        return true
    }

    private fun showResult(o: CheckOutcome) {
        if (destroyed) return
        lastResult = o
        val photo = (o.checked as? Checked.Photo)?.bytes?.let { b ->
            runCatching { android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size) }.getOrNull()?.asImageBitmap()
        }
        s.result = ResultCard(o.about, (o.checked as? Checked.Message)?.text, photo,
            (o.checked as? Checked.Message)?.fromScreen ?: (o.checked as? Checked.Photo)?.fromScreen ?: true, o.verdict)
        s.phase = Phase.IDLE
        tell(o.spoken.now())
    }

    private fun pickPhoto() {
        s.phase = Phase.IDLE
        tell(ScreenWords.PICK_PHOTO.now())
        val i = Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE)
        try { @Suppress("DEPRECATION") act.startActivityForResult(i, REQ_PICK_PHOTO) } catch (_: ActivityNotFoundException) { tell(AiCheck.SHARE_A_PHOTO.now()) }
    }

    /** A picture is read once, in memory, up to [MAX_PHOTO_BYTES], and not kept. */
    private fun readPhoto(uri: Uri, fromScreen: Boolean) {
        s.caption = ScreenWords.THINKING.now()
        Thread {
            val bytes = try {
                act.contentResolver.openInputStream(uri)?.use { input ->
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(64 * 1024)
                    while (out.size() < MAX_PHOTO_BYTES) { val n = input.read(buf); if (n < 0) break; out.write(buf, 0, n) }
                    out.toByteArray()
                }
            } catch (_: Exception) { null }
            main.post {
                if (destroyed) return@post
                if (bytes == null) { flow.note("AI check: could not open the picture"); tell(AiCheck.SHARE_A_PHOTO.now()); return@post }
                check.checkPhoto(bytes, fromScreen, ::showResult)
            }
        }.start()
    }

    private fun onShared(i: Intent) {
        val type = i.type.orEmpty()
        if (type.startsWith("text/")) {
            val text = i.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() } ?: return
            i.action = null
            check.checkText(text.takeLast(app.bharosa.core.check.ScamCheck.MAX_TEXT), fromScreen = false, done = ::showResult)
        } else if (type.startsWith("image/")) {
            @Suppress("DEPRECATION") val uri = i.getParcelableExtra<Uri>(Intent.EXTRA_STREAM) ?: return
            i.action = null
            readPhoto(uri, fromScreen = false)
        }
    }

    /** The model's one-word opinion on a message (checklist first; it can only add a warning). Off for the cloud AI. */
    private fun scamOpinion(text: String): app.bharosa.core.check.ScamCheck.Verdict? {
        val m = model ?: return null
        if (!m.ready || hot() || cloud()) return null
        val job = modelThread.submit<String?> {
            m.askWith(app.bharosa.core.check.ScamPrompt.SYSTEM, app.bharosa.core.check.ScamPrompt.user(text),
                app.bharosa.core.check.ScamPrompt.SCHEMA, app.bharosa.core.check.ScamPrompt.MAX_OUTPUT_TOKENS)
        }
        val raw = try { job.get(MODEL_WAIT_MS, TimeUnit.MILLISECONDS) } catch (_: Exception) { job.cancel(true); null }
        return app.bharosa.core.check.ScamPrompt.parse(raw)
    }

    /** "What is on this screen?" / "what should I do here?". [said] null: the All tasks button. */
    private fun onExplain(said: String?): Boolean {
        val words = app.bharosa.core.explain.ExplainWords
        if (said != null && words.wantsCamera(said)) { camera(); return true }
        if (said != null && !words.wants(said)) return false
        flow.note("Explain the screen, one control at a time")
        s.phase = Phase.IDLE
        if (app.bharosa.access.BharosaAccess.explain(lang.tag) { last -> note("Explain: $last") }) return true
        tell(ScreenWords.NEED_ACCESS.now())
        return true
    }

    private fun camera() {
        s.phase = Phase.IDLE
        cam.blocker()?.let { tell(it); return }
        val no = app.bharosa.explain.CameraExplain.NO_CAMERA.let { t -> when (lang) { Lang.TE -> t.te; Lang.HI -> t.hi; Lang.EN -> t.en } }
        val i = cam.start() ?: run { tell(no); return }
        try {
            @Suppress("DEPRECATION") act.startActivityForResult(i, app.bharosa.explain.CameraExplain.REQ_CAMERA_EXPLAIN)
            flow.note(if (cloud()) "Camera opened: the photo goes over the internet to ${ModelEngine.label(model)}, then it is deleted" else "Camera opened: the photo goes to ${GemmaPrompt.MODEL} on this phone, then it is deleted")
        } catch (_: ActivityNotFoundException) { cam.cancel(); tell(no) }
    }

    /** A task in another app, done step by step with a Do it per step (access/StepRunner), as MainActivity.onScreenTask. */
    private fun onScreenTask(said: String, source: String): Boolean {
        if (app.bharosa.core.flow.UndoWords.isUndo(said)) return false
        val local = app.bharosa.core.drive.StepPlanner(said, 0).local(null)
        val named = app.bharosa.core.drive.AppBook.mentioned(said)?.first
        if (local == null && !(named != null && model?.ready == true)) return false
        flow.note("Heard ($source): \"$said\" · a task in ${named?.name ?: "an app"}, done step by step on the screen")
        s.phase = Phase.IDLE
        if (app.bharosa.access.BharosaAccess.drive(said, lang.tag) { last -> note("Steps ended: $last") }) { tell(ScreenWords.DRIVING.now()); return true }
        val pkgIntent = named?.packages?.firstNotNullOfOrNull { act.packageManager.getLaunchIntentForPackage(it) }
        if (local?.action == "open" && pkgIntent != null && local.target == named.name && !said.lowercase().let { t -> listOf("search", "खोज", "వెతుకు").any { it in t } }) {
            act.startActivity(pkgIntent)
            flow.note("Opened ${named.name} (accessibility service off, so no steps inside it)")
            return true
        }
        tell(ScreenWords.NEED_ACCESS.now())
        return true
    }

    // ---- the result sheet ------------------------------------------------------------

    override fun askTrusted(id: String) {
        val o = lastResult ?: return
        val p = people.list().firstOrNull { it.id == id } ?: return
        if (!people.prepareAsk(p, o.about, TrustedAsk.message(o.about, lang.tag))) askSomeoneElse()
    }

    /** The phone's share sheet with the question ready; the person picks who and presses Send. */
    override fun askSomeoneElse() {
        val o = lastResult ?: return
        val text = TrustedAsk.message(o.about, lang.tag) + ((o.checked as? Checked.Message)?.text?.let { "\n\n\u201C${it.take(500)}\u201D" } ?: "")
        try { act.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)) }
        catch (_: ActivityNotFoundException) { }
    }

    override fun readResult() { lastResult?.let { tell(it.spoken.now()) } }
    override fun closeResult() { s.result = null; lastResult = null }

    // ---- what I did -------------------------------------------------------------------

    override fun feedUndo(id: String) = feed.undo(id)
    override fun feedOpen(id: String) = feed.open(id)

    // ---- settings ---------------------------------------------------------------------

    override fun setCloud(on: Boolean) {
        CloudEngine.setEnabled(act, on)
        flow.note(if (on) "Cloud AI turned ON by the person: model requests may go over the internet" else "Cloud AI turned OFF by the person: no internet used by Bharosa")
        switchEngine()
    }

    override fun getModel() {
        try { act.startActivity(picked.browserIntent()); flow.note("Model: opened ${app.bharosa.core.model.ModelFile.PAGE} in the browser") }
        catch (_: ActivityNotFoundException) { refreshCloud(app.bharosa.ui.UiWords.MODEL_NO_BROWSER.get(lang)) }
    }

    override fun pickModel() {
        try { @Suppress("DEPRECATION") act.startActivityForResult(picked.pickIntent(), REQ_PICK_MODEL) }
        catch (_: ActivityNotFoundException) { refreshCloud(app.bharosa.ui.UiWords.MODEL_FAILED.get(lang)) }
    }

    private fun onModelPicked(uri: Uri?) {
        if (uri == null) { refreshCloud(); return }
        when (picked.accept(uri)) {
            app.bharosa.core.model.ModelFile.Verdict.WRONG_KIND -> refreshCloud(app.bharosa.ui.UiWords.MODEL_WRONG_KIND.get(lang))
            app.bharosa.core.model.ModelFile.Verdict.TOO_SMALL -> refreshCloud(app.bharosa.ui.UiWords.MODEL_TOO_SMALL.get(lang))
            app.bharosa.core.model.ModelFile.Verdict.OK -> { flow.note("Model: picked ${picked.name}"); switchEngine() }
        }
    }

    private fun switchEngine() {
        model?.let { m -> modelLoading = true; modelThread.execute { m.close() } }
        model = ModelEngine.create(act)
        ModelEngine.shared = model
        app.bharosa.core.model.ModelLabel.now = ModelEngine.label(model)
        loadModel()
        refreshCloud()
    }

    private fun loadModel() {
        val m = model ?: run { flow.note("Model: none in this build; keywords pick (rung 3)"); refreshCloud(); return }
        modelLoading = true
        refreshCloud()
        modelThread.execute {
            val ok = try { m.load() } finally { modelLoading = false }
            main.post {
                if (destroyed) return@post
                refreshCloud()
                flow.note("Model: ${ModelEngine.label(m)} ${m.status}" + if (!ok) "; keywords pick (rung 3)" else "")
            }
        }
    }

    /** The cloud switch and the model's state line (same words as the old model screen). */
    private fun refreshCloud(note: String? = null) {
        val m = model
        val st = app.bharosa.core.model.ModelFile.state(engine = m != null, picked = picked.there, loading = modelLoading,
            ready = m?.ready == true, failed = m != null && !m.ready && m.status.startsWith("failed"))
        val w = app.bharosa.ui.UiWords
        val words = when (st) {
            app.bharosa.core.model.ModelFile.State.NO_ENGINE -> w.MODEL_NO_ENGINE
            app.bharosa.core.model.ModelFile.State.NO_FILE -> w.MODEL_NO_FILE
            app.bharosa.core.model.ModelFile.State.PICKED -> w.MODEL_PICKED
            app.bharosa.core.model.ModelFile.State.LOADING -> w.MODEL_LOADING
            app.bharosa.core.model.ModelFile.State.READY -> w.MODEL_READY
            app.bharosa.core.model.ModelFile.State.FAILED -> w.MODEL_FAILED
        }
        val line = if (m is CloudEngine) listOfNotNull(note, m.status).joinToString(" · ")
        else listOfNotNull(note, words.get(lang), listOfNotNull(picked.name, m?.status).joinToString(" · ").takeIf { it.isNotEmpty() }).joinToString("\n")
        s.cloud = cloud()
        s.settings = s.settings.copy(cloud = CloudEngine.enabled(act), modelLine = line)
    }

    override fun setReadAloud(on: Boolean) {
        // Stored for the message reader another part builds (key "read_aloud" in the "ui" preferences).
        prefs().edit().putBoolean("read_aloud", on).apply()
        s.settings = s.settings.copy(readAloud = on)
    }

    override fun setShowDetails(on: Boolean) {
        prefs().edit().putBoolean("details_open", on).apply()
        s.settings = s.settings.copy(showDetails = on)
    }

    private fun open(vararg intents: Intent): Boolean {
        for (i in intents) try { act.startActivity(i); return true } catch (_: ActivityNotFoundException) { } catch (_: SecurityException) { }
        return false
    }

    override fun openAssistantSettings() {
        open(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS), Intent(Settings.ACTION_VOICE_INPUT_SETTINGS), Intent(Settings.ACTION_SETTINGS))
    }

    /** Android 13+ asks to add the Ask Bharosa tile in one tap; older phones get the steps said and shown. */
    override fun openTileHelp() {
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                act.getSystemService(android.app.StatusBarManager::class.java).requestAddTileService(
                    android.content.ComponentName(act, app.bharosa.ui.AskTile::class.java), "Ask Bharosa",
                    android.graphics.drawable.Icon.createWithResource(act, app.bharosa.R.drawable.ic_bharosa), act.mainExecutor) { }
                return
            } catch (_: RuntimeException) { }
        }
        tell(ScreenWords.TILE_HELP.now())
    }

    override fun openBubbleSettings() { open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }

    override fun rerunSetup() { s.setupStep = SetupStep.PERMISSIONS; refreshSetup(); s.route = Routes.SETUP }

    // ---- setup and trusted people ---------------------------------------------------------

    private fun refreshSetup() {
        s.permissions = setup.permissions()
        s.downloads = setup.downloads(lang.tag)
    }

    override fun guide(key: String) = setup.guide(key)
    override fun startDownload(key: String) = setup.startDownload(key)
    override fun setupGo(step: SetupStep) {
        s.setupStep = step
        refreshSetup()
        val say = when (step) {
            SetupStep.LANGUAGE -> ScreenWords.CHOOSE_LANGUAGE
            SetupStep.PERMISSIONS -> ScreenWords.ALLOW_WHY
            SetupStep.DOWNLOADS -> ScreenWords.DOWNLOADS_WHY
            SetupStep.TRUSTED -> ScreenWords.TRUSTED_WHY
            SetupStep.DONE -> ScreenWords.READY_WHY
        }
        tell(say.now())
    }

    override fun finishSetup() {
        setup.finish()
        FirstRun.markDone(act)    // the old screen skips its own first run too
        s.setupDone = true
        s.route = Routes.HOME
        voiceCheck()
    }

    override fun addTrusted() = people.addFromContacts()
    override fun moveTrusted(id: String, up: Boolean) = people.move(id, up)
    override fun removeTrusted(id: String) = people.remove(id)

    companion object {
        /** The longest the on-phone model may take on one sentence before the keywords pick alone (as MainActivity). */
        const val MODEL_WAIT_MS = 6_000L
        const val MAX_PHOTO_BYTES = 24 * 1024 * 1024
        // Request codes; MainActivity uses 1, 2, 21, 22, 31 and 41, so these are their own.
        const val REQ_MIC = 101
        const val REQ_SPEECH_APP = 102
        const val REQ_PICK_MODEL = 141
        const val REQ_PICK_PHOTO = 142
        const val REQ_CONTACT = 143
    }
}
