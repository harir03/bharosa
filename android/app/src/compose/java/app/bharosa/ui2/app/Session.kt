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
import app.bharosa.core.flow.NetCalls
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
import app.bharosa.ui2.contracts.CheckOutcome
import app.bharosa.ui2.contracts.Checked
import app.bharosa.ui2.contracts.SetupStep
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
    /** Sentences whose cloud AI call failed: answered with CloudHealth.DOWN instead of "I didn't understand". */
    private val cloudDown = ConcurrentHashMap.newKeySet<String>()
    private val modelThread = Executors.newSingleThreadExecutor()
    @Volatile private var modelLoading = false
    // Rung 2 (embedding) only when ONNX Runtime and its model file are on the phone; see embed/EmbedEngine.
    private val embedRung = app.bharosa.embed.EmbedEngine.rung(act)
    // Before the voices: their start-up lines go to flow.note (as in MainActivity, where the Flow is made first).
    private val flow: Flow = Flow(port(), Ladder(listOfNotNull(ModelPicker { modelAnswers[it.trim()] }, embedRung, KeywordPicker()))) { hot() }
    private val cam = app.bharosa.explain.CameraExplain(act) { lang.tag }
    private val voices: VoiceSet = Voices.create(act, ::note) { p, l -> act.runOnUiThread { tellVoice(p, l) } }
    private var engineKind = Engine.ANDROID
    private var awaiting: ((Reply) -> Unit)? = null
    private var atStart = PhoneMeter.Reading(null, null, null)
    /** The recipe the running part is about (set by detect), for "Will change" and the English gloss. */
    private var current: RecipeId? = null
    private var lastSaid = ""
    /** NetCalls.total when the sentence now running was heard: the requests since then went over the internet (the cloud AI). */
    private var netAtHeard = NetCalls.total
    /** Bharosa's network calls (cloud AI requests, from any part of the app) since the running request was heard. */
    private val netCalls get() = NetCalls.total - netAtHeard
    /** The last scam or AI check, for the sheet's Ask buttons and a spoken "ask my son" (fresh for AskTrusted.FRESH_MS). */
    private var lastResult: CheckOutcome? = null
    /** The last recording shared or picked, for "is this recording real?" and "ask my son" (fresh for AskTrusted.FRESH_MS). */
    private var lastRecording: CheckOutcome? = null
    /** The last text shared to Bharosa, for "read this". */
    private var lastText: String? = null
    private val earcons = app.bharosa.voice.Earcons(act)
    /** Reading aloud ends (finished, paused or stopped): Home stops showing "speaking" unless a line is still being said. */
    private val reader = app.bharosa.read.TextReader(act) { st -> if (st?.playing != true && !voices.output.speaking) s.speaking = false }
    /** The mic is open for a request (not for a yes): its closing chime is still owed. */
    private var micOpen = false
    /** "Stop" anywhere (StopBus) stops this screen's speech, mic, question and request. */
    private val stopReg = app.bharosa.voice.StopBus.register("screen") { src -> stopHere(src) }

    // The full parts, through the contracts in ui2/contracts (see Adapters.kt).
    private val feed = FeedAdapter(log.file, { flow.canUndo }, { flow.undo("list") }) { id -> rerun(id) }
    private val setup = GuidedSetup(act, { line -> tell(line) }) { f -> onModelFile(f) }
    private val people = TrustedAdapter(act) { lang.tag }.also { it.onAsked = { r -> showAsk(r) } }
    private val check = CheckAdapter(act, { lang.tag }, ::scamOpinion) { line -> note(line) }
    /** "Choose your voice": its own TextToSpeech, made the first time the step or the page shows. */
    private val voicePick = VoiceAdapter(act)
    private var voiceOpened = false
    private val subs = mutableListOf<Unsubscribe>()
    /** A wired or Bluetooth headset's button starts and stops listening while this screen is in front (as MainActivity). */
    private val headset = app.bharosa.entry.HeadsetButton(act) { start -> onHeadset(start) }

    init {
        ModelEngine.shared = model
        app.bharosa.core.model.ModelLabel.now = ModelEngine.label(model)
        app.bharosa.access.BharosaAccess.lang = lang.tag
        voices.input.prepare(lang)
        engineKind = voices.input.choice(lang).engine
        s.lang = lang.tag
        // The store outlives this screen (ViewModel); a question or request from the screen before can't be answered here.
        s.ask = null
        if (s.phase != Phase.IDLE && s.phase != Phase.DONE) s.phase = Phase.IDLE
        s.setupDone = setup.finished
        s.tasks = taskList(Recipes.labels.mapValues { it.value.words() })
        s.settings = s.settings.copy(showDetails = prefs().getBoolean("details_open", true), readAloud = app.bharosa.notify.MessageReader.enabled(act))
        subs += feed.observe { s.feed = feed.entries() }
        subs += setup.observe { onSetupChanged() }
        subs += people.observe { s.trusted = people.list() }
        subs += voicePick.observe { if (voiceOpened) s.voice = voicePick.state(lang.tag) }
        voiceFromSaved()
        feed.refresh()
        s.trusted = people.list()
        refreshSetup()
        refreshCloud()
        val version = runCatching { act.packageManager.getPackageInfo(act.packageName, 0).versionName }.getOrNull() ?: "?"
        flow.note("Bharosa $version (new screens). " + (if (cloud()) "Cloud AI ON: model requests go over the internet to Gemini." else "Cloud AI off: no internet used by Bharosa.") + " Log: ${log.file.path}")
        flow.note("Voice in (${lang.tag}): ${VoiceClaims.voiceIn(engineKind)}. ${voices.input.engineFor(lang)}")
        flow.note("Embedding rung: ${app.bharosa.embed.EmbedEngine.status}")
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
        s.speaking = true
        voices.output.say(lang, text) { s.speaking = false; then() }
    }

    // ---- lifecycle (from ComposeMainActivity) ------------------------------------

    fun restore(state: Bundle?) = cam.restore(state)
    fun save(out: Bundle) = cam.save(out)

    fun resumed() {
        flow.back()
        // A picture saved for WhatsApp (Ask a trusted person) leaves the gallery after half an hour.
        Thread { app.bharosa.trusted.AskTrusted.cleanup(act) }.start()
        engineKind = voices.input.choice(lang).engine
        setup.resume()
        refreshSetup()
        // Back from the voice app's install page: read the phone's voices again.
        if (voiceOpened) voicePick.refresh()
        feed.refresh()
        s.settings = s.settings.copy(readAloud = app.bharosa.notify.MessageReader.enabled(act))
        // The step task and the screen tour (accessibility service) call the cloud too: show how their last call went.
        refreshCloud()
        headset.on()
        // A Gemma download that ended while no setup screen ran (review, 20 Dec): move it into place and load it.
        if (setup.idle) app.bharosa.setup.SetupRunner.adoptFinishedGemma(act)?.let { onModelFile(it) }
    }

    fun paused() { headset.off(); flow.left() }

    /** A key from the window (ComposeMainActivity.dispatchKeyEvent): true when it was a headset key, used up here. */
    fun onKey(e: android.view.KeyEvent): Boolean = headset.onKey(e)

    private fun onHeadset(start: Boolean) {
        if (destroyed || !s.setupDone) return
        if (!start) { micFinish(); flow.note("Headset button: stopped listening"); return }
        flow.note("Headset button: listening")
        // Waiting for a yes: listen for it again (the press after a missed answer), as MainActivity does.
        val waiting = awaiting
        if (waiting != null) port().askYes(waiting) else if (!flow.busy) micStart()
    }

    fun destroy() {
        destroyed = true
        headset.off()
        main.removeCallbacksAndMessages(null)
        awaiting = null
        LiveSpeech.onPartial = null; LiveSpeech.onLevel = null
        subs.forEach { it.close() }
        stopReg()
        setup.destroy()
        voicePick.destroy()
        reader.release(); earcons.release()
        modelThread.execute { model?.close() }
        modelThread.shutdown()
        voices.release(); log.close()
    }

    /**
     * One way in from outside (EntryIntents.take): the tile, floating mic, widget,
     * side-key sheet and Share. Same rules as MainActivity.onEntry: nothing runs
     * before setup is finished; words said in the side-key sheet can answer a
     * waiting yes or no, a widget shortcut never can; Read aloud reads the text.
     */
    fun handle(request: EntryRequest) {
        if (!s.setupDone) { flow.note("Ignored before setup is finished: ${request.from}"); return }
        when (request) {
            is EntryRequest.Listen -> main.postDelayed({ if (!destroyed && !flow.busy && awaiting == null) micStart() }, 300)
            is EntryRequest.Heard -> {
                if (awaiting != null) { deliver(Reply.Spoken(request.said, "the assistant sheet")); return }
                if (flow.busy) { flow.note("Ignored while busy: \"${request.said}\" from the ${request.from}"); return }
                main.post { if (!destroyed) hear(request.said, "voice", null, "said in the side-key assistant sheet") }
            }
            is EntryRequest.Task -> {
                val said = request.shortcut.sentence.get(lang.tag)
                if (awaiting != null) { flow.note("Widget shortcut ignored: Bharosa is waiting for a yes or no"); return }
                if (flow.busy) { flow.note("Ignored while busy: \"$said\" from the ${request.from}"); return }
                main.post { if (!destroyed) hear(said, "tapped", null, "the home-screen widget's shortcut") }
            }
            is EntryRequest.SharedText ->
                // Never while Bharosa waits for a yes: a shared "haan" read aloud must not answer it (security review).
                if (awaiting != null) flow.note("Shared text ignored: Bharosa is waiting for a yes or no")
                // Kept as lastText (review O13), so "read this" afterwards reads it again, as onShared and the old screen do.
                else if (request.readAloud) { lastText = request.text; main.postDelayed({ if (!destroyed) readAloud(request.text, "shared") }, 300) }
                else main.postDelayed({ if (!destroyed) onShared(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, request.text)) }, 600)
            is EntryRequest.SharedPicture ->
                if (awaiting != null) flow.note("Shared picture ignored: Bharosa is waiting for a yes or no")
                else main.postDelayed({ if (!destroyed) onShared(Intent(Intent.ACTION_SEND).setType(request.mime).putExtra(Intent.EXTRA_STREAM, request.uri)) }, 600)
            is EntryRequest.SharedMedia ->
                if (awaiting != null) flow.note("Shared recording ignored: Bharosa is waiting for a yes or no")
                else main.postDelayed({ if (!destroyed) readRecording(request.uri, request.mime, request.kind, request.caption) }, 600)
        }
    }

    fun onPermission(requestCode: Int) {
        setup.permissionResult(requestCode)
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
            REQ_PICK_PHOTO -> data?.data?.takeIf { resultCode == Activity.RESULT_OK }?.let { uri ->
                val mime = runCatching { act.contentResolver.getType(uri) }.getOrNull().orEmpty()
                val kind = app.bharosa.core.check.RecordingCheck.kindOf(mime)
                if (kind != null && app.bharosa.core.entry.SharedUri.acceptable(uri.scheme, uri.authority, act.packageName)) readRecording(uri, mime, kind, null)
                else readPhoto(uri, fromScreen = false)
            }
            REQ_SPEECH_APP -> {
                val text = data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
                if (resultCode == Activity.RESULT_OK && !text.isNullOrBlank()) hear(text, "voice", null, "the phone's voice-typing screen")
                else { s.phase = Phase.IDLE; flow.note("Voice-typing screen closed with no text") }
            }
            app.bharosa.trusted.ContactPick.REQ -> people.onPicked(if (resultCode == Activity.RESULT_OK) data else null)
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
        // Barge-in: pressing the mic while Bharosa talks or reads stops the talking first.
        hush()
        s.phase = Phase.LISTENING; s.live = ""; s.liveEnglish = null; s.level = 0f; s.hint = null; s.done = null
        val t0 = System.nanoTime()
        val before = ear.lastTiming
        val chosen = ear.choice(lang).engine
        micOpen = true
        earcons.play(app.bharosa.core.voice.Earcon.Kind.START)
        ear.listen(lang) { text ->
            if (destroyed) return@listen
            if (micOpen) { micOpen = false; earcons.play(app.bharosa.core.voice.Earcon.Kind.STOP) }
            val t = ear.lastTiming?.takeIf { it !== before }
            val ms = t?.afterSpeechMs?.toDouble() ?: t?.totalMs?.toDouble() ?: ((System.nanoTime() - t0) / 1e6)
            engineKind = t?.engine ?: chosen
            s.level = 0f
            val problem = ear.lastProblem
            if (text.isNullOrBlank() && problem != null) { tellVoice(problem, lang); return@listen }
            hear(text, "voice", ms, VoiceClaims.heardDetail(engineKind, t?.line()))
        }
    }

    /** Hold released, or a tap while listening: end listening now and keep what was heard. */
    override fun micFinish() { voices.input.finish(); LiveSpeech.finish() }

    /** Barge-in: stop Bharosa's speech and pause reading aloud (the place is kept). */
    override fun hush() {
        voicePick.stop()
        if (voices.output.speaking) voices.output.stop()
        if (reader.playing) reader.pause()
        s.speaking = false
    }

    override fun holding(on: Boolean) { if (on && s.phase == Phase.LISTENING) s.caption = ScreenWords.LET_GO.now() }

    /** Close the mic (stop anywhere): nothing heard is used. */
    private fun micStop() {
        if (micOpen) { micOpen = false; earcons.play(app.bharosa.core.voice.Earcon.Kind.STOP) }
        voices.input.stop()
    }

    override fun chooseLang(tag: String) {
        val l = Lang.entries.firstOrNull { it.tag == tag } ?: return
        lang = l
        prefs().edit().putString("lang", l.tag).apply()
        app.bharosa.access.BharosaAccess.lang = l.tag
        voices.input.prepare(l)
        engineKind = voices.input.choice(l).engine
        s.lang = l.tag
        s.trusted = people.list()
        refreshSetup()
        if (voiceOpened) refreshVoice() else voiceFromSaved()   // the voices of the new language
        app.bharosa.entry.BharosaWidget.refresh(act)   // the home-screen widget's words follow the language
        flow.note("Language: ${l.tag}. Voice in: ${VoiceClaims.voiceIn(engineKind)}. ${voices.input.engineFor(l)}")
        voiceCheck()
    }

    // ---- a request -----------------------------------------------------------------

    /**
     * As MainActivity.hear: "stop" stops everything; then a sentence no task
     * fits may be "ask my son" (about the last check), "read this", "is this
     * real?" (the screen check), "what is on this screen?" or a task in
     * another app; else the model (when loaded and the phone is not hot)
     * reads the sentence before the Flow picks, and keywords still decide on
     * disagreement.
     */
    private fun hear(text: String?, source: String, listenMs: Double? = null, detail: String? = null) {
        val m = model
        val said = text?.trim().orEmpty()
        if (app.bharosa.core.voice.StopWords.isStop(said)) { stopAll(source, said); return }
        s.live = said
        s.phase = Phase.THINKING
        netAtHeard = NetCalls.total
        val kw = if (said.isEmpty()) null else Matcher.read(said)
        if (said.isNotEmpty()) app.bharosa.access.BharosaAccess.stopExplain()
        val plain = kw != null && kw.matches.isEmpty() && kw.refused.isEmpty()
        if (plain && onTrustedAsk(said)) return
        if (plain && onReadAsk(said)) return
        if (plain && onRecordingAsk(said)) return
        if (plain && onCheckAsk(said)) return
        if (plain && onExplain(said)) return
        if (plain && onScreenTask(said, source)) return
        if (m == null || !m.ready || kw == null || kw.refused.isNotEmpty() || kw.matches.size > 1 || hot()) {
            flow.heard(text, source, listenMs, detail); return
        }
        s.caption = ScreenWords.THINKING.now()
        val t0 = System.nanoTime()
        val job = modelThread.submit<String?> { m.ask(said) }
        Thread {
            val raw = try { job.get(if (cloud()) app.bharosa.core.model.CloudAi.WAIT_MS else MODEL_WAIT_MS, TimeUnit.MILLISECONDS) } catch (_: Exception) { job.cancel(true); null }
            val ms = (System.nanoTime() - t0) / 1e6
            main.post {
                if (destroyed) return@post
                if (raw != null) modelAnswers[said] = raw
                val failed = raw == null && m is CloudEngine
                if (failed) cloudDown += said
                try {
                    flow.heard(text, source, listenMs, listOfNotNull(detail,
                        "${ModelEngine.label(m)} ${if (raw != null) "replied" else "gave no reply"} in ${"%.0f".format(ms)} ms" +
                            (if (raw != null) m.lastRate?.label()?.let { ", $it" } ?: "" else "") +
                            (if (m is CloudEngine) " (over the internet)" else "") +
                            (if (failed) " · ${app.bharosa.core.model.CloudHealth.line()}" else "")).joinToString(" · "))
                } finally { modelAnswers.remove(said); cloudDown.remove(said) }
                refreshCloud()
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
            ?: if (heard.trim() in cloudDown) app.bharosa.core.model.CloudHealth.DOWN.get(lang.tag) else null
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
                micOpen = false
                earcons.play(app.bharosa.core.voice.Earcon.Kind.START)
                voices.input.listen(lang) { text ->
                    if (destroyed) return@listen
                    earcons.play(app.bharosa.core.voice.Earcon.Kind.STOP)
                    if (awaiting == null) return@listen          // already answered by a tap
                    // "Stop" while asking stops everything; it is a no as well, so nothing changes.
                    if (app.bharosa.core.voice.StopWords.isStop(text)) { stopAll("voice", text.orEmpty()); return@listen }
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
            // The model's speed, only when it answered during this request.
            val rate = model?.lastRate?.takeIf { it.atMillis >= System.currentTimeMillis() - summary.totalMs - 1000 }
            val sample = MeterSample(
                System.currentTimeMillis(), summary.request, summary.pick?.recipe?.name, summary.ending.name,
                summary.totalMs, atStart.batteryPct, end.batteryPct, atStart.thermal, end.thermal, atStart.tempC, end.tempC,
                rate?.perSecond, rate?.estimated ?: false, netCalls,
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
                    canUndo = flow.canUndo && changed && e != Ending.UNDONE, details = details(summary, end, rate))
                s.phase = Phase.DONE
            }
            current = null
            // StepLog writes on its own thread; read the feed once the meter line is on disk.
            main.postDelayed({ if (!destroyed) feed.refresh() }, 400)
        }
    }

    private fun details(summary: Summary, end: PhoneMeter.Reading, rate: app.bharosa.core.model.TokenRate?): List<TaskDetails.Row> {
        val m = model
        val by = when (summary.pick?.rung) {
            Rung.MODEL -> if (m is CloudEngine) "${ModelEngine.label(m)} (cloud AI, internet)" else "${GemmaPrompt.MODEL} on this phone"
            Rung.KEYWORDS -> "Keywords on this phone"
            Rung.BUTTONS -> "Big button"
            Rung.EMBEDDING -> "Embeddings on this phone"
            null -> if (summary.ending == Ending.ANSWERED && m != null) ModelEngine.label(m) else "—"
        }
        return TaskDetails.rows(TaskDetails.Inputs(summary.steps, summary.totalMs, atStart.batteryPct, end.batteryPct,
            atStart.tempC, end.tempC, phone.ram(), netCalls, by, rate?.perSecond, rate?.estimated ?: false))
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
            CheckKeys.SCAM -> screenCheck(app.bharosa.core.check.ScreenAsk.SCAM)
            CheckKeys.AI -> pickPhoto()
            CheckKeys.EXPLAIN -> { s.live = ScreenWords.EXPLAIN_SCREEN.now(); onExplain(null) }
            CheckKeys.CAMERA -> camera()
            else -> runCatching { RecipeId.valueOf(key) }.getOrNull()?.let(::rerun)
        }
    }

    /** A big button, or Open on a "What I did" row: the recipe runs again and asks its yes. */
    private fun rerun(id: RecipeId) {
        s.route = Routes.HOME
        s.live = Recipes.labels[id]?.words()?.now().orEmpty()
        flow.tapped(id, BigButtons.slots(id))
    }

    // ---- checks, explain, steps in other apps (as MainActivity) ---------------------

    /** "Is this a scam?", "is this real?", "is this photo made by AI?" (core ScreenJudge.ask): the screen check. False when none. */
    private fun onCheckAsk(said: String): Boolean {
        val ask = app.bharosa.core.check.ScreenJudge.ask(said) ?: return false
        flow.note("Heard: \"$said\" · screen check ($ask) of the app behind Bharosa")
        screenCheck(ask)
        return true
    }

    /**
     * The app behind Bharosa, through the accessibility service (its words and,
     * with Gemma on the phone, one screenshot). With the service off: a photo
     * is picked for "made by AI?", and otherwise the sheet says how to share
     * the message or turn the service on.
     */
    private fun screenCheck(ask: app.bharosa.core.check.ScreenAsk) {
        s.phase = Phase.IDLE
        if (check.checkScreen(ask, ::showResult)) { s.caption = app.bharosa.core.check.ScreenJudge.CHECKING.now(); return }
        flow.note("Screen check: the accessibility service is off" + if (ask == app.bharosa.core.check.ScreenAsk.AI_IMAGE) "; pick a photo instead" else "")
        if (ask == app.bharosa.core.check.ScreenAsk.AI_IMAGE) pickPhoto() else showResult(check.needsAccess(ask))
    }

    private fun showResult(o: CheckOutcome) = show(o, null)

    /** [photo]: the picture already decoded small off the main thread (readPhoto); else it is decoded here. */
    private fun show(o: CheckOutcome, photo: androidx.compose.ui.graphics.ImageBitmap?) {
        if (destroyed) return
        lastResult = o
        val photo = photo ?: (o.checked as? Checked.Photo)?.bytes?.let(::preview)
        val rec = o.checked as? Checked.Recording
        s.result = ResultCard(o.about, (o.checked as? Checked.Message)?.text ?: rec?.caption, photo,
            (o.checked as? Checked.Message)?.fromScreen ?: (o.checked as? Checked.Photo)?.fromScreen ?: (rec == null), o.verdict, rec?.kind)
        // A screen check's screenshot is kept for a trusted person 15 minutes at most (core ScreenPicture).
        o.screenshot?.let { k -> main.postDelayed({ k.drop() }, app.bharosa.core.trusted.ScreenPicture.KEEP_MS) }
        s.phase = Phase.IDLE
        tell(o.spoken.now())
    }

    /**
     * The picture for the sheet, decoded at most PreviewSize.MAX_SIDE px (review, 20 Dec): a 50 MP
     * photo decoded whole is hundreds of MB and more than the canvas draws. Null when unreadable.
     */
    private fun preview(b: ByteArray): androidx.compose.ui.graphics.ImageBitmap? = runCatching {
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size, bounds)
        val n = app.bharosa.core.ui.PreviewSize.sample(bounds.outWidth, bounds.outHeight)
        if (n == 0) null
        else android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = n })?.asImageBitmap()
    }.getOrNull()

    private fun pickPhoto() {
        s.phase = Phase.IDLE
        tell(ScreenWords.PICK_PHOTO_OR_RECORDING.now())
        // A photo, or (20 Dec) a voice note or video to send to a trusted person.
        val i = Intent(Intent.ACTION_GET_CONTENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE)
            .putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "audio/*", "video/*"))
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
            if (bytes == null) {
                main.post { if (!destroyed) { flow.note("AI check: could not open the picture"); tell(AiCheck.SHARE_A_PHOTO.now()) } }
                return@Thread
            }
            // Review, 20 Dec: the label check reads up to 24 MB and the picture is decoded; both stay off the main thread.
            check.checkPhoto(bytes, fromScreen) { o -> val img = preview(bytes); main.post { show(o, img) } }
        }.start()
    }

    private fun onShared(i: Intent) {
        val type = i.type.orEmpty()
        if (type.startsWith("text/")) {
            val text = i.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() } ?: return
            i.action = null
            lastText = text
            // Share > "Read aloud with Bharosa" (the .ReadAloud alias) reads it instead of checking it.
            if (i.component?.className?.endsWith(".ReadAloud") == true) { readAloud(text, "a shared text"); return }
            check.checkText(text.takeLast(app.bharosa.core.check.ScamCheck.MAX_TEXT), fromScreen = false, done = ::showResult)
        } else if (type.startsWith("image/")) {
            @Suppress("DEPRECATION") val uri = i.getParcelableExtra<Uri>(Intent.EXTRA_STREAM) ?: return
            i.action = null
            if (!app.bharosa.core.entry.SharedUri.acceptable(uri.scheme, uri.authority, act.packageName)) { flow.note("AI check: refused a shared address that is not another app's picture"); return }
            readPhoto(uri, fromScreen = false)
        }
    }

    /**
     * A shared or picked voice note, call recording or video (20 Dec): Bharosa can't tell
     * an AI voice from the sound, and the sheet says so; it checks the words that came with it,
     * reads any AI label in the file, and offers to send it to a trusted person.
     */
    private fun readRecording(uri: Uri, mime: String, kind: app.bharosa.core.check.MediaKind, caption: String?) {
        if (!app.bharosa.core.entry.SharedUri.acceptable(uri.scheme, uri.authority, act.packageName)) { flow.note("Recording check: refused an address that is not another app's file"); return }
        s.phase = Phase.IDLE
        s.caption = ScreenWords.THINKING.now()
        check.checkRecording(uri, mime, kind, caption) { o ->
            if (o == null) { tell(app.bharosa.core.check.RecordingCheck.COULD_NOT_OPEN.now()); return@checkRecording }
            lastRecording = o
            show(o, null)
        }
    }

    /** "Is this recording real?", "ye recording asli hai?" (core RecordingAsk): the recording shared lately, else how to share one. */
    private fun onRecordingAsk(said: String): Boolean {
        val rec = lastRecording?.takeIf { System.currentTimeMillis() - it.atMillis < app.bharosa.trusted.AskTrusted.FRESH_MS }
        return when (app.bharosa.core.check.RecordingAsk.route(said, rec?.let { System.currentTimeMillis() - it.atMillis })) {
            app.bharosa.core.check.RecordingAsk.Route.SHOW_RECORDING -> {
                flow.note("Heard: \"$said\" · the recording shared ${(System.currentTimeMillis() - rec!!.atMillis) / 60_000} min ago")
                show(rec, null); true
            }
            app.bharosa.core.check.RecordingAsk.Route.SHARE_FIRST -> {
                flow.note("Heard: \"$said\" · no recording shared lately")
                s.phase = Phase.IDLE
                tell(app.bharosa.core.check.RecordingCheck.SHARE_A_RECORDING.now()); true
            }
            app.bharosa.core.check.RecordingAsk.Route.NONE -> false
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

    /** "Ask Ravi (son)": WhatsApp (with the photo) or SMS opens with the message ready; the person presses Send. */
    override fun askTrusted(id: String) {
        val o = lastResult ?: return
        val p = people.list().firstOrNull { it.id == id } ?: return
        showAsk(people.ask(o, p, null, lang.tag))
    }

    /** The next person after the one asked last, else the contact picker (the person picked is asked). */
    override fun askSomeoneElse() {
        val o = lastResult ?: return
        showAsk(people.ask(o, null, null, lang.tag))
    }

    private fun showAsk(r: app.bharosa.ui2.contracts.AskResult) {
        if (destroyed) return
        if (r is app.bharosa.ui2.contracts.AskResult.Opened) flow.note(r.log)
        if (r is app.bharosa.ui2.contracts.AskResult.PickContact) flow.note("Trusted list: nobody fits; the contact picker opened")
        tell(r.say)
    }

    private fun freshCheck(): CheckOutcome? = lastResult?.takeIf { System.currentTimeMillis() - it.atMillis < app.bharosa.trusted.AskTrusted.FRESH_MS }

    /** "Ask my son", "beta se poocho", "maa abbayini adugu" after a check. False when it is not such a sentence. */
    private fun onTrustedAsk(said: String): Boolean {
        val o = freshCheck() ?: return false
        if (!people.isAsk(said)) return false
        flow.note("Heard: \"$said\" · ask a trusted person about the last check")
        s.phase = Phase.IDLE
        showAsk(people.ask(o, null, said, lang.tag))
        return true
    }

    // ---- stop anywhere and read aloud ---------------------------------------------------

    /** StopBus: this screen's speech, mic and yes question, the flow, and the service's jobs. Changes nothing on the phone. */
    private fun stopHere(source: String) {
        if (destroyed) return
        voices.output.stop()
        micStop()
        if (awaiting != null) { awaiting = null; s.ask = null }
        flow.stop(source)
        app.bharosa.access.BharosaAccess.stopEverything()
        if (s.phase != Phase.DONE) s.phase = Phase.IDLE
    }

    /** "Stop", "ruko", "ఆపు": stops everything that runs (StopBus), then shows that it stopped. */
    private fun stopAll(source: String, said: String) {
        app.bharosa.voice.StopBus.stop(source)
        flow.note("Heard ($source): \"$said\" · stop: speech, listening and any task stopped; nothing more changed")
        s.caption = ScreenWords.STOPPED.now()
        s.speaking = false
    }

    /** "Read this": the last shared text, else the words on the app behind Bharosa (never a password screen). */
    private fun onReadAsk(said: String): Boolean {
        if (!app.bharosa.core.read.ReadWords.isReadAsk(said)) return false
        val seen = app.bharosa.access.BharosaAccess.frontWords()?.takeIf { !it.privateScreen }
        // Never a payment or bank app, nor a screen with card, account or password details (security review).
        val refused = seen?.let { f -> app.bharosa.core.read.ReadWords.screenRefusal(f.text, app.bharosa.core.explain.ExplainTour.moneyApp(f.pkg,
            try { act.packageManager.getApplicationLabel(act.packageManager.getApplicationInfo(f.pkg, 0)).toString() } catch (_: Exception) { null })) }
        val front = seen?.takeIf { refused == null }
        val text = lastText ?: front?.text
        flow.note("Heard: \"$said\" · read aloud: " + when { lastText != null -> "the last shared text"; text != null -> "the screen of ${front?.pkg}"; refused != null -> "refused, a private or money screen of ${seen?.pkg}"; else -> "nothing to read" })
        s.phase = Phase.IDLE
        if (text == null) { tell((refused ?: app.bharosa.core.read.ReadWords.NOTHING_TO_READ).now()); return true }
        readAloud(text, null)
        return true
    }

    /** Reads [text] aloud part by part (read/TextReader). Codes in it are said as "a code", never read out. */
    private fun readAloud(text: String, from: String?) {
        if (awaiting != null || app.bharosa.core.voice.MicGate.shared.listening(android.os.SystemClock.elapsedRealtime())) {
            flow.note("Read aloud skipped: Bharosa is listening or waiting for a yes or no"); return
        }
        val safe = app.bharosa.core.notify.ReadAloud.hideCodes(text, ScreenWords.CODE_HIDDEN.now())
        if (from != null) flow.note("Read aloud: $from, ${safe.length} characters, read on this phone")
        if (!reader.start(safe, lang)) { tell(app.bharosa.core.read.ReadWords.NOTHING_TO_READ.now()); return }
        s.caption = ScreenWords.READING.now()
        s.speaking = true
    }

    override fun readResult() { lastResult?.let { tell(it.spoken.now()) } }
    override fun closeResult() { s.result = null; lastResult?.screenshot?.drop(); lastResult = null }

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

    /** Setup's download of the Gemma file finished: load the on-phone model from it. */
    private fun onModelFile(f: File) {
        flow.note("Model: the Gemma file finished downloading (${f.length() / (1024 * 1024)} MB); loading it")
        if (!CloudEngine.enabled(act)) switchEngine()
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
        val line = if (m is CloudEngine) listOfNotNull(note, app.bharosa.core.model.CloudHealth.line()).joinToString(" · ")
        else listOfNotNull(note, words.get(lang), listOfNotNull(picked.name, m?.status).joinToString(" · ").takeIf { it.isNotEmpty() }).joinToString("\n")
        s.cloud = cloud()
        s.settings = s.settings.copy(cloud = CloudEngine.enabled(act), modelLine = line)
    }

    /**
     * "Read my messages aloud" (notify/MessageReader): off by default; on needs
     * Android's notification access too, which opens with the guide (pointer on
     * Bharosa's switch, once the accessibility service is on).
     */
    override fun setReadAloud(on: Boolean) {
        val mr = app.bharosa.notify.MessageReader
        mr.setEnabled(act, on)
        s.settings = s.settings.copy(readAloud = on)
        if (!on) {
            app.bharosa.voice.StopBus.stop("settings")
            flow.note("Read messages aloud: turned off")
            tell(ScreenWords.READ_MESSAGES_STOPPED.now())
            return
        }
        val access = mr.hasAccess(act)
        flow.note("Read messages aloud: turned on" + if (access) "" else "; asking for notification access")
        if (access) { tell(app.bharosa.core.notify.ReadAloud.TURNED_ON.now()); return }
        tell(ScreenWords.READ_MESSAGES_ACCESS.now())
        val step = app.bharosa.core.setup.PlanStep.NOTIFICATION_LISTENER
        if (step.perm !in app.bharosa.setup.PhoneProbe.unavailable(act)) setup.guideOne(step.name, lang.tag)
        else if (!open(mr.accessSettings(act))) open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    override fun setShowDetails(on: Boolean) {
        prefs().edit().putBoolean("details_open", on).apply()
        s.settings = s.settings.copy(showDetails = on)
    }

    private fun open(vararg intents: Intent): Boolean {
        for (i in intents) try { act.startActivity(i); return true } catch (_: ActivityNotFoundException) { } catch (_: SecurityException) { }
        return false
    }

    /** The side key opens the default digital assistant: Android's "Assist & voice input" page, else Default apps. */
    override fun openAssistantSettings() {
        open(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS), Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS), Intent(Settings.ACTION_SETTINGS))
    }

    /** The launcher's own "add widget" confirm; launchers that can't get the steps said and shown. */
    override fun pinWidget() {
        if (app.bharosa.entry.BharosaWidget.pin(act)) flow.note("Widget: asked the launcher to add Ask Bharosa to the home screen")
        else tell(ScreenWords.WIDGET_HELP.now())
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

    /** The floating mic lives in the accessibility service: guided on when it is off, else its Settings page. */
    override fun openBubbleSettings() {
        val step = app.bharosa.core.setup.PlanStep.ACCESSIBILITY
        if (!app.bharosa.access.BharosaAccess.enabledInSettings(act)) setup.guideOne(step.name, lang.tag)
        else open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    override fun rerunSetup() { s.route = Routes.SETUP; setupGo(SetupStep.PERMISSIONS) }

    // ---- setup and trusted people ---------------------------------------------------------

    private fun refreshSetup() {
        s.permissions = setup.permissions()
        s.downloads = setup.downloads(lang.tag)
        s.guide = setup.current()
        s.downloadsStarted = setup.downloadsStarted
    }

    /** The guide moved on by itself (a permission came on, the downloads settled): the screen follows one step on. */
    private fun onSetupChanged() {
        refreshSetup()
        val g = setup.step() ?: return
        val on = s.setupStep
        if ((on == SetupStep.PERMISSIONS || on == SetupStep.DOWNLOADS) && g.ordinal == on.ordinal + 1) { s.setupStep = g; refreshSetup() }
    }

    override fun guide(key: String) = setup.guide(key)
    override fun startDownload(key: String) = setup.startDownload(key)
    override fun guidePrimary() = setup.primary()
    override fun guideAgain() = setup.again()
    override fun guideSkip() = setup.skip()

    override fun setupGo(step: SetupStep) {
        s.setupStep = step
        if (step == SetupStep.VOICE) refreshVoice()
        // The guide says the permissions and downloads steps itself (one voice at a time).
        setup.enter(step, lang.tag)
        refreshSetup()
        val say = when (step) {
            SetupStep.LANGUAGE -> ScreenWords.CHOOSE_LANGUAGE
            SetupStep.VOICE -> app.bharosa.core.voice.VoiceWords.TITLE
            SetupStep.PERMISSIONS, SetupStep.DOWNLOADS -> null
            SetupStep.TRUSTED -> ScreenWords.TRUSTED_WHY
            SetupStep.DONE -> ScreenWords.READY_WHY
        }
        say?.let { tell(it.now()) }
    }

    override fun finishSetup() {
        setup.finish()
        flow.note("Setup finished")
        FirstRun.markDone(act)    // the old screen skips its own first run too
        s.setupDone = true
        s.route = Routes.HOME
        voiceCheck()
    }

    // ---- choose your voice ------------------------------------------------------------

    /** Until the voice step shows, the Settings row reads the saved choice without asking the phone for its voices. */
    private fun voiceFromSaved() {
        val v = app.bharosa.voice.SpokenVoice.saved(act)
        s.voice = app.bharosa.ui2.contracts.VoiceStep(chosen = v.voiceFor(lang.tag), pace = v.pace)
    }

    private fun refreshVoice() {
        voiceOpened = true
        s.voice = voicePick.state(lang.tag)
    }

    override fun openVoice() {
        refreshVoice()
        s.route = Routes.VOICE
        tell(app.bharosa.core.voice.VoiceWords.TITLE.now())
    }

    /** Play: Bharosa stops talking first, so the sample is the one voice heard. */
    override fun playVoice(name: String?) {
        if (voices.output.speaking) voices.output.stop()
        if (reader.playing) reader.pause()
        voicePick.play(name, lang.tag)
    }

    /** Saved at once; Bharosa then says so in the voice just chosen (its own voice now uses it). */
    override fun chooseVoice(name: String?) {
        voicePick.choose(name, lang.tag)
        flow.note("Voice for ${lang.tag}: " + (name?.takeIf { it.isNotBlank() } ?: "the phone's usual voice"))
        tell(app.bharosa.core.voice.VoiceWords.SAVED.now())
    }

    override fun choosePace(p: app.bharosa.core.voice.SpeechPace) {
        if (voices.output.speaking) voices.output.stop()
        voicePick.pace(p, lang.tag)
        flow.note("Speaking speed: ${p.name} (${p.rate})")
    }

    override fun getVoice() = voicePick.getVoice()
    override fun leaveVoice() = voicePick.stop()
    override fun enterVoice() { if (!voiceOpened) refreshVoice() }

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
    }
}
