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
import app.bharosa.core.flow.Readout
import app.bharosa.core.flow.Reply
import app.bharosa.core.flow.Summary
import app.bharosa.core.flow.TypedInput
import app.bharosa.core.flow.VoiceClaims
import app.bharosa.core.model.GemmaPrompt
import app.bharosa.core.model.ModelPicker
import app.bharosa.core.voice.Engine
import app.bharosa.ui.FirstRun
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

    private var lang = Lang.TE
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

    private var firstRun: FirstRun? = null
    private var home: View? = null
    private lateinit var scroll: ScrollView
    private lateinit var header: TextView
    private lateinit var status: TextView
    private lateinit var meterLine: TextView
    private lateinit var caption: TextView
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

    private val onHome get() = home != null && firstRun == null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        log = StepLog(File(filesDir, "steps.jsonl"))
        bridge = RecipeBridge(this)
        phone = PhoneMeter(this)
        model = ModelEngine.create(this)
        flow = Flow(port, Ladder(listOf(ModelPicker { modelAnswers[it.trim()] }, KeywordPicker()))) { hot() }
        voices = Voices.create(this, ::line)
        app.bharosa.access.BharosaAccess.lang = lang.tag
        voices.input.prepare(lang)
        readEngine()
        home = buildHome()
        if (FirstRun.done(this)) showHome() else showFirstRun()
        val version = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "?"
        flow.note("Bharosa $version. No internet permission. Log: ${log.file.path}")
        flow.note("Voice in (${lang.tag}): ${VoiceClaims.voiceIn(engineKind)}. $engine")
        loadModel()
        listenIfAsked(intent)
    }

    /** Opened again from the side key (assistant), the Quick Settings tile or the launcher. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        listenIfAsked(intent)
    }

    /**
     * The side key (ACTION_ASSIST, once Bharosa is the digital assistant app)
     * and the "Ask Bharosa" tile open Bharosa already listening, so the elder
     * only speaks. Nothing changes without the usual yes. Not while a request
     * is running, and not before the first-run screen is done.
     */
    private fun listenIfAsked(i: Intent?) {
        val asked = i?.action == Intent.ACTION_ASSIST || i?.action == Intent.ACTION_VOICE_COMMAND || i?.getBooleanExtra(EXTRA_LISTEN, false) == true
        if (!asked || firstRun != null || flow.busy) return
        i?.removeExtra(EXTRA_LISTEN)
        flow.note(if (i?.action == Intent.ACTION_ASSIST || i?.action == Intent.ACTION_VOICE_COMMAND) "Opened from the assistant key: listening" else "Opened from the Ask Bharosa tile: listening")
        main.postDelayed({ if (!destroyed && !flow.busy) mic() }, 300)
    }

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
        val captionText = caption.text
        val typedText = typed.text.toString()
        val yesNoShown = yesNo.visibility
        home = buildHome()
        caption.text = captionText
        typed.setText(typedText)
        yesNo.visibility = yesNoShown
        if (firstRun != null) showFirstRun() else showHome()
        flow.note("Screen settings changed (text size, display size, dark mode or rotation): screen redrawn, request kept")
    }

    /** Ladder rule: heavy rungs are skipped at THERMAL_STATUS_SEVERE or worse. Read fresh for every request. */
    private fun hot(): Boolean = (phone.thermal() ?: PowerManager.THERMAL_STATUS_NONE) >= PowerManager.THERMAL_STATUS_SEVERE

    override fun onResume() {
        super.onResume()
        firstRun?.refresh()
        // Back from a Settings page a fix opened: read it back and log a VERIFY step.
        flow.back()
        readEngine()
        main.removeCallbacks(ticker)
        main.post(ticker)
    }

    override fun onPause() {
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
        modelThread.execute { model?.close() }
        modelThread.shutdown()
        voices.release(); log.close()
        super.onDestroy()
    }

    private fun showFirstRun() {
        val f = FirstRun(this) { firstRun = null; showHome() }
        firstRun = f
        setContentView(app.bharosa.ui.EdgeToEdge.wrap(f.view()))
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
                voices.input.listen(lang) { text ->
                    if (awaiting == null) return@listen          // already answered by a tap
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
            main.removeCallbacks(ticker); main.post(ticker)
        }

        override fun step(step: Step) {
            log.append(step.toJsonLine())
            show(step)
        }

        override fun finished(summary: Summary) {
            val end = phone.read()
            reading = end; readAt = System.currentTimeMillis()
            val sample = MeterSample(
                System.currentTimeMillis(), summary.request, summary.pick?.recipe?.name, summary.ending.name,
                summary.totalMs, atStart.batteryPct, end.batteryPct, atStart.thermal, end.thermal, atStart.tempC, end.tempC,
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
        header.text = Readout.header(reading.thermal, reading.batteryPct, reading.tempC, lastTotalMs, flow.elapsedMs(), ram)
        status.text = VoiceClaims.status(lang.label, engineKind, model?.takeIf { it.ready }?.let { "${GemmaPrompt.MODEL} on this phone (${it.status})" })
    }

    // ---- input ------------------------------------------------------------

    private fun hasMic() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun mic() {
        if (!hasMic()) { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC); return }
        val ear = voices.input
        if (!ear.available) { flow.note("No speech recognizer on this phone; type or tap instead"); return }
        val t0 = System.nanoTime()
        val before = ear.lastTiming
        val chosen = ear.choice(lang).engine
        ear.listen(lang) { text ->
            if (destroyed) return@listen
            // HEARD shows the wait the speaker feels: ms from the end of speech to text, when the engine reports it.
            val t = ear.lastTiming?.takeIf { it !== before }
            val ms = t?.afterSpeechMs?.toDouble() ?: t?.totalMs?.toDouble() ?: ((System.nanoTime() - t0) / 1e6)
            engine = ear.engineFor(lang)
            // Review B4: the engine that actually produced this text, so the readout says where the audio went.
            engineKind = t?.engine ?: chosen
            hear(text, "voice", ms, VoiceClaims.heardDetail(engineKind, t?.line()))
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        when (requestCode) {
            FirstRun.REQ_MIC, FirstRun.REQ_CALENDAR -> firstRun?.refresh()
            REQ_MIC -> if (hasMic()) mic() else flow.note("Microphone permission refused; type or tap instead")
        }
    }

    /** Should-fix 8: a blank box sends nothing, so a stray Go or Enter never cancels a pending yes. */
    private fun go() {
        val t = TypedInput.text(typed.text.toString()) ?: return
        typed.setText("")
        hear(t, "typed")
    }

    // ---- the model rung (Gemma 4 E2B) --------------------------------------

    /** Loads the model in the background when its file is on the phone; keywords work meanwhile. */
    private fun loadModel() {
        val m = model
        if (m == null) { flow.note("Model: none in this build; keywords pick (rung 3)"); return }
        modelThread.execute {
            val t0 = System.nanoTime()
            val ok = m.load()
            val ms = (System.nanoTime() - t0) / 1e6
            main.post {
                if (destroyed) return@post
                flow.note(if (ok) "Model: ${GemmaPrompt.MODEL} ${m.status}, loaded in ${"%.0f".format(ms)} ms, on this phone"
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
        val kw = if (said.isEmpty()) null else Matcher.read(said)
        if (m == null || !m.ready || kw == null || kw.refused.isNotEmpty() || kw.matches.size > 1 || hot()) {
            flow.heard(text, source, listenMs, detail); return
        }
        caption.text = THINKING.get(lang.tag)
        val t0 = System.nanoTime()
        val job = modelThread.submit<String?> { m.ask(said) }
        Thread {
            val raw = try { job.get(MODEL_WAIT_MS, TimeUnit.MILLISECONDS) } catch (_: Exception) { job.cancel(true); null }
            val ms = (System.nanoTime() - t0) / 1e6
            main.post {
                if (destroyed) return@post
                if (raw != null) modelAnswers[said] = raw
                try {
                    flow.heard(text, source, listenMs, listOfNotNull(detail,
                        "${GemmaPrompt.MODEL} ${if (raw != null) "replied" else "gave no reply"} in ${"%.0f".format(ms)} ms").joinToString(" · "))
                } finally { modelAnswers.remove(said) }
            }
        }.start()
    }

    // ---- the screen -------------------------------------------------------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun bigButton(text: String, color: Int, onClick: () -> Unit) = Button(this).apply {
        this.text = text
        textSize = 22f
        isAllCaps = false
        setBackgroundColor(color)
        setTextColor(Color.WHITE)
        setPadding(dp(12), dp(16), dp(12), dp(16))
        setOnClickListener { onClick() }
    }

    private fun title(text: String) = TextView(this).apply {
        this.text = text; textSize = 16f; setTypeface(typeface, Typeface.BOLD); setPadding(0, dp(16), 0, dp(4))
    }

    private fun buildHome(): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(24))
        }
        col.addView(TextView(this).apply { text = "Bharosa"; textSize = 32f; setTypeface(typeface, Typeface.BOLD) })
        header = TextView(this).apply {
            textSize = 15f; setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            setBackgroundColor(Color.rgb(20, 20, 20)); setTextColor(Color.WHITE)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        col.addView(header)
        status = TextView(this).apply { textSize = 13f; setPadding(0, dp(4), 0, 0) }
        col.addView(status)
        val meterRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        meterLine = TextView(this).apply { textSize = 13f }
        meterRow.addView(meterLine, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        meterRow.addView(Button(this).apply {
            text = "Reset meter"; textSize = 12f; isAllCaps = false
            setOnClickListener { meter.reset(); meterLine.text = meter.summary(); flow.note("Meter reset") }
        })
        col.addView(meterRow)

        val langs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (l in Lang.entries) {
            langs.addView(Button(this).apply {
                text = l.label; textSize = 18f; isAllCaps = false
                setOnClickListener {
                    lang = l
                    app.bharosa.access.BharosaAccess.lang = l.tag
                    voices.input.prepare(l)          // load the speech model for this language early, if there is one
                    readEngine()
                    refreshHeader()
                    flow.note("Language: ${l.tag}. Voice in: ${VoiceClaims.voiceIn(engineKind)}. $engine")
                }
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        col.addView(langs)

        col.addView(bigButton("🎤  మాట్లాడండి · बोलिए · Speak", Color.rgb(0, 105, 92)) { mic() },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(110)).apply { topMargin = dp(12) })

        // Large caption of what Bharosa is saying, for people who can't hear it well.
        caption = TextView(this).apply { textSize = 24f; setPadding(0, dp(12), 0, dp(4)) }
        col.addView(caption)

        val typeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        typed = EditText(this).apply {
            hint = "Or type what's wrong"; textSize = 18f; imeOptions = EditorInfo.IME_ACTION_GO; isSingleLine = true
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
        typeRow.addView(typed, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        typeRow.addView(Button(this).apply { text = "Go"; setOnClickListener { go() } })
        col.addView(typeRow)

        yesNo = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; visibility = View.GONE }
        yesNo.addView(bigButton("అవును · हाँ · Yes", Color.rgb(46, 125, 50)) { deliver(Reply.Tapped(Confirm.Answer.YES)) },
            LinearLayout.LayoutParams(0, dp(90), 1f).apply { rightMargin = dp(8) })
        yesNo.addView(bigButton("వద్దు · नहीं · No", Color.rgb(198, 40, 40)) { deliver(Reply.Tapped(Confirm.Answer.NO)) },
            LinearLayout.LayoutParams(0, dp(90), 1f))
        col.addView(yesNo, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })

        val readoutRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        readoutRow.addView(title("Step readout"), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        // Puts back what the last request changed (same as saying "undo", "वापस करो", "వెనక్కి").
        readoutRow.addView(Button(this).apply {
            text = "↩ వెనక్కి · वापस · Undo"; textSize = 16f; isAllCaps = false   // needs native check
            setOnClickListener { flow.undo("tap") }
        })
        col.addView(readoutRow)
        readout = TextView(this).apply {
            typeface = Typeface.MONOSPACE; textSize = 12f
            setBackgroundColor(Color.rgb(20, 20, 20)); setTextColor(Color.rgb(170, 255, 170))
            setPadding(dp(8), dp(8), dp(8), dp(8)); setTextIsSelectable(true)
        }
        col.addView(readout)

        buttonsTitle = title("Or tap your problem")
        col.addView(buttonsTitle)
        for ((id, label) in Recipes.labels) {
            col.addView(Button(this).apply {
                textSize = 18f; isAllCaps = false; gravity = Gravity.START or Gravity.CENTER_VERTICAL
                text = "${label.te}  ·  ${label.hi}  ·  ${label.en}"
                setOnClickListener { flow.tapped(id, BigButtons.slots(id)) }
            })
        }
        col.addView(Button(this).apply {
            text = "అనుమతులు · अनुमतियाँ · Permissions"; textSize = 14f; isAllCaps = false   // needs native check
            setOnClickListener { showFirstRun() }
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(16) })

        scroll = ScrollView(this).apply { addView(col) }
        return scroll
    }

    companion object {
        /** The longest the model may take on one sentence before the keywords pick alone. */
        const val MODEL_WAIT_MS = 6_000L
        /** Shown while the model reads the sentence (Hindi and Telugu need a native check, like the other lines). */
        private val THINKING = app.bharosa.core.flow.Words("One moment…", "एक पल…", "ఒక్క క్షణం…")
        private const val REQ_MIC = 1
        /** Intent extra: open already listening (the Ask Bharosa tile). */
        const val EXTRA_LISTEN = "app.bharosa.LISTEN"
        private const val MAX_LINES = 300
    }
}
