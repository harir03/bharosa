package app.bharosa.access

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import app.bharosa.core.access.Guard
import app.bharosa.core.access.Refusal
import app.bharosa.core.access.pick
import app.bharosa.core.drive.AppBook
import app.bharosa.core.drive.BookApp
import app.bharosa.core.drive.Proposal
import app.bharosa.core.drive.StepNext
import app.bharosa.core.drive.StepPage
import app.bharosa.core.drive.StepPlanner
import app.bharosa.core.drive.StepPrompt
import app.bharosa.core.drive.StepWords
import app.bharosa.core.fix.Tri
import app.bharosa.model.ModelEngine
import java.util.concurrent.Executors

/**
 * Does a task in another app for the person, one step at a time, inside
 * Bharosa's accessibility service. A bar over the screen shows what Bharosa
 * is about to do, with four big buttons: Speak, Do it, Move (bar to the top
 * or bottom) and Stop. Every step that changes something waits for "Do it"
 * (a tap, or a spoken yes); only opening an app and scrolling run at once.
 *
 * The steps come from core/drive/StepPlanner: its local route (open an app,
 * search in it) needs no model; anything more asks Gemma 4 E2B on the phone,
 * when the Gradle build carries it and the model file is on the phone.
 * Between the yes and the press the page is read again, and Bharosa acts
 * only if it is the same page and the button is where it was.
 *
 * Phone-only, untested: never run on a phone or emulator yet.
 */
internal class StepRunner(private val svc: BharosaAccess, private val lang: String, private val onEnd: (String) -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val wm = svc.getSystemService(WindowManager::class.java)
    private var planner: StepPlanner? = null
    private var bar: LinearLayout? = null
    private var label: TextView? = null
    private var doIt: Button? = null
    private var mic: SpeechRecognizer? = null
    /** Bumped on every stop or new plan, so late model replies and timers do nothing. */
    private var epoch = 0
    private var pending: StepNext.Confirm? = null
    /** The node boxes on the page the proposal was made on, by target number. */
    private var pendingBoxes: Map<String, Rect> = emptyMap()
    @Volatile var lastEventMs = 0L
    val active get() = planner != null

    private fun w(t: Tri) = t.pick(lang)

    fun start(goal: String) {
        stop(null)
        planner = StepPlanner(goal, SystemClock.elapsedRealtime(), lang)
        try { showBar() } catch (_: RuntimeException) { end(w(NO_BAR)); return }
        say(w(START))
        plan()
    }

    // ---- the loop ----------------------------------------------------------

    private fun plan() {
        val pl = planner ?: return
        val id = ++epoch
        disableDoIt()
        if (pl.overLimit(SystemClock.elapsedRealtime())) return end(w(LIMIT))
        val snap = if (pl.app == null) null else readPage() ?: return
        val page = snap?.let { StepPage.of(it.screen) }
        if (page?.private == true) return end(w(PRIVATE))
        pl.local(page)?.let { return handle(it, page, snap) }
        val engine = ModelEngine.shared
        if (engine == null || !engine.ready) {
            // No model in this build or no model file: the local route is all there is.
            return if (pl.app != null) end(w(LOCAL_DONE)) else pause(w(NEED_MODEL))
        }
        label?.text = w(THINKING)
        val user = StepPrompt.user(pl.goal, pl.app?.name, pl.history(), page?.text.orEmpty())
        worker.execute {
            val reply = engine.askWith(StepPrompt.SYSTEM, user, StepPrompt.SCHEMA, StepPrompt.MAX_OUTPUT_TOKENS)
            main.post {
                if (id != epoch || planner !== pl) return@post
                pl.countModelStep()
                val p = Proposal.parse(reply) ?: return@post pause(w(NO_ANSWER))
                handle(p, page, snap)
            }
        }
    }

    /** Reads the page in front; null (and paused or ended) when it may not be read. */
    private fun readPage(): Snap? {
        val s = Snapshot.take(svc)
        if (s == null || !WindowRules.allowedNow(svc)) { pause(w(NOT_IN_FRONT)); return null }
        when (Guard.refuse(s.screen)) {
            null -> {}
            Refusal.PASSWORD_FIELD, Refusal.PRIVATE_SCREEN -> { end(w(PRIVATE)); return null }
            else -> { pause(w(NOT_IN_FRONT)); return null }
        }
        return s
    }

    private fun handle(p: Proposal, pageThen: StepPage?, snapThen: Snap?) {
        val pl = planner ?: return
        val now = if (pl.app == null || p.action in setOf("open", "ask")) null else Snapshot.take(svc)?.let { StepPage.of(it.screen) }
        when (val next = pl.decide(p, pageThen?.text.orEmpty(), now)) {
            is StepNext.Open -> open(next.app, next.say)
            is StepNext.Scroll -> { scroll(snapThen, pageThen); }
            is StepNext.Confirm -> {
                pending = next
                pendingBoxes = boxes(snapThen, pageThen)
                val words = w(next.describe) + " " + w(PRESS_DO_IT)
                label?.text = words; say(words)
                pendingBoxes[next.target]?.let { b -> svc.ring(words, b) }
                doIt?.apply { isEnabled = true; alpha = 1f }
            }
            is StepNext.Ask -> pause(w(next.say))
            is StepNext.Pause -> pause(w(next.why))
            is StepNext.End -> end(w(next.say))
        }
    }

    private fun boxes(snap: Snap?, page: StepPage?): Map<String, Rect> {
        if (snap == null || page == null) return emptyMap()
        return page.targets.mapValues { (_, i) -> snap.screen.nodes[i].box.let { Rect(it.left, it.top, it.right, it.bottom) } }
    }

    /** "Do it": read the page again and act only if it is the page the person said yes to. */
    private fun confirmed() {
        val c = pending ?: return
        pending = null
        disableDoIt()
        svc.unring()
        val pl = planner ?: return
        val snap = readPage() ?: return
        val page = StepPage.of(snap.screen)
        if (!StepPage.samePage(page, c.page)) return pause(w(PAGE_MOVED))
        val ok = when (c.action) {
            "tap" -> tap(snap, page, c.target)
            "search" -> page.searchField?.let { snap.infos.getOrNull(it) }?.let { FieldWriter.write(it, c.target, submit = true) } == true
            "back" -> svc.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
            else -> false
        }
        pl.pressed(ok)
        if (ok) settleThenPlan() else pause(w(REFUSED))
    }

    private fun tap(snap: Snap, page: StepPage, target: String): Boolean {
        val i = page.targets[target] ?: return false
        val node = snap.infos.getOrNull(i) ?: return false
        val r = Rect().also { node.getBoundsInScreen(it) }
        // The button must still be where it was when the person said yes.
        if (r.isEmpty || r != pendingBoxes[target] || !node.isEnabled || !node.isVisibleToUser) return false
        if (Guard.risky(snap.screen.nodes[i].label)) return false
        if (node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        // No click action: touch the middle of the button instead.
        TouchPath(svc, screenRect()).tap(r.exactCenterX(), r.exactCenterY()) { done -> if (!done) main.post { pause(w(REFUSED)) } }
        return true
    }

    private fun scroll(snap: Snap?, page: StepPage?) {
        val node = page?.scroll?.let { snap?.infos?.getOrNull(it) }
        if (node != null && node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) { planner?.pressed(true); settleThenPlan(); return }
        TouchPath(svc, screenRect()).scrollDown { ok -> main.post { planner?.pressed(ok); if (ok) settleThenPlan() else pause(w(REFUSED)) } }
    }

    private fun open(app: BookApp, words: Tri) {
        val pl = planner ?: return
        val intent = launchIntent(app)
        if (intent == null) return pause(w(Tri("${app.name} is not on this phone.", "इस फ़ोन पर ${app.name} नहीं है।", "ఈ ఫోన్‌లో ${app.name} లేదు.")))  // needs native check (hi, te)
        try { svc.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: RuntimeException) { return pause(w(REFUSED)) }
        if (app.handOver) return end(w(pl.handOver(app).say))
        say(w(words)); label?.text = w(words)
        settleThenPlan()
    }

    /** The app's own launcher entry: a package we know, else an installed app with that name on the home screen. */
    private fun launchIntent(app: BookApp): Intent? {
        val pm = svc.packageManager
        for (p in app.packages) pm.getLaunchIntentForPackage(p)?.let { return it }
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val hits = pm.queryIntentActivities(main, PackageManager.MATCH_DEFAULT_ONLY)
        val hit = hits.firstOrNull { r -> val l = r.loadLabel(pm).toString().lowercase(); l == app.name.lowercase() || l in app.words }
        return hit?.let { pm.getLaunchIntentForPackage(it.activityInfo.packageName) }
    }

    /** Wait until the screen has been quiet for 300 ms (at most 3 s), then plan the next step. */
    private fun settleThenPlan() {
        val id = ++epoch
        val start = SystemClock.elapsedRealtime()
        main.postDelayed(object : Runnable {
            override fun run() {
                if (id != epoch || planner == null) return
                val now = SystemClock.elapsedRealtime()
                if (now - start < 3000 && now - lastEventMs < 300) { main.postDelayed(this, 200); return }
                plan()
            }
        }, 650)
    }

    // ---- speaking with the person -------------------------------------------

    private fun listen() {
        if (planner == null) return
        val keep = pending
        epoch++
        mic?.destroy(); mic = null
        if (!app.bharosa.assist.Recognizers.available(svc) ||
            svc.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            label?.text = w(NO_EAR); return
        }
        label?.text = w(LISTENING)
        val id = epoch
        val r = app.bharosa.assist.Recognizers.create(svc)
        mic = r
        // While this mic listens for "Do it", nobody else's words are read aloud (core/voice/MicGate).
        app.bharosa.core.voice.MicGate.shared.open(GATE, SystemClock.elapsedRealtime())
        r.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                app.bharosa.core.voice.MicGate.shared.close(GATE)
                if (id != epoch) return
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                heard(text, keep)
            }
            override fun onError(error: Int) { app.bharosa.core.voice.MicGate.shared.close(GATE); if (id == epoch) { pending = keep; label?.text = w(NOT_HEARD) ; if (keep != null) doIt?.apply { isEnabled = true; alpha = 1f } } }
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, when (lang.take(2)) { "hi" -> "hi-IN"; "te" -> "te-IN"; else -> "en-IN" })
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true))
    }

    private fun heard(text: String, waiting: StepNext.Confirm?) {
        if (text.isBlank()) { pending = waiting; label?.text = w(NOT_HEARD); return }
        if (StepWords.isStop(text)) return stop(w(STOPPED))
        if (waiting != null && StepWords.isDoIt(text)) { pending = waiting; confirmed(); return }
        planner?.personSaid(text)
        plan()
    }

    private fun say(text: String) = svc.speak(text)

    // ---- the bar -------------------------------------------------------------

    private fun pause(words: String) {
        epoch++
        label?.text = words; say(words)
    }

    private fun end(words: String) {
        val bye = words
        stop(bye)
    }

    /** Ends the task. [words] are said and kept on the bar for a moment. */
    fun stop(words: String?) {
        epoch++
        pending = null
        mic?.destroy(); mic = null; app.bharosa.core.voice.MicGate.shared.close(GATE)
        svc.unring()
        val had = planner != null
        planner = null
        if (words != null) { label?.text = words; say(words) }
        val b = bar
        bar = null
        if (b != null) main.postDelayed({ try { wm.removeViewImmediate(b) } catch (_: RuntimeException) {} }, if (words != null) 2500 else 0)
        if (had) onEnd(words ?: "stopped")
    }

    private fun disableDoIt() { doIt?.apply { isEnabled = false; alpha = 0.45f } }

    private fun screenRect(): Rect = wm.maximumWindowMetrics.bounds

    private fun button(text: String, fill: Int, onClick: () -> Unit) = Button(svc).apply {
        this.text = text; textSize = 18f; isAllCaps = false; setTextColor(Color.WHITE)
        background = GradientDrawable().apply { setColor(fill); cornerRadius = 28 * resources.displayMetrics.density }
        setOnClickListener { onClick() }
    }

    private fun showBar() {
        val d = svc.resources.displayMetrics.density
        val b = LinearLayout(svc).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.argb(240, 22, 26, 25))
            setPadding((12 * d).toInt(), (10 * d).toInt(), (12 * d).toInt(), (14 * d).toInt())
        }
        label = TextView(svc).apply { setTextColor(Color.WHITE); textSize = 20f; maxLines = 4; setPadding((8 * d).toInt(), (6 * d).toInt(), (8 * d).toInt(), (8 * d).toInt()) }
        b.addView(label)
        val row = LinearLayout(svc).apply { orientation = LinearLayout.HORIZONTAL }
        val teal = Color.rgb(0, 105, 92)
        doIt = button(w(DO_IT), Color.rgb(46, 125, 50)) { confirmed() }
        val move = button(w(MOVE), Color.rgb(60, 66, 64)) {
            val lp = bar?.layoutParams as? WindowManager.LayoutParams ?: return@button
            lp.gravity = if (lp.gravity == Gravity.TOP) Gravity.BOTTOM else Gravity.TOP
            bar?.let { wm.updateViewLayout(it, lp) }
        }
        for (x in listOf(button(w(SPEAK), teal) { listen() }, doIt!!, move, button(w(STOP), Color.rgb(198, 40, 40)) { stop(w(STOPPED)) })) {
            row.addView(x, LinearLayout.LayoutParams(0, (64 * d).toInt(), 1f).apply { setMargins((4 * d).toInt(), (6 * d).toInt(), (4 * d).toInt(), 0) })
        }
        b.addView(row)
        disableDoIt()
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP }
        wm.addView(b, lp)
        bar = b
    }

    companion object {
        /** The step task's key in core/voice/MicGate. */
        private const val GATE = "step-task"
        private fun t(en: String, hi: String, te: String) = Tri(en, hi, te)
        // Hindi and Telugu lines need a native check.
        val START = t("I'll do this step by step. Before each tap I show it and wait for Do it. Say stop, or press Stop, at any time.",
            "मैं यह एक-एक कदम करूँगा। हर बार दबाने से पहले दिखाऊँगा और 'करो' का इंतज़ार करूँगा। कभी भी 'रुको' कहिए या रोकें दबाइए।",
            "నేను ఇది ఒక్కో అడుగు చేస్తాను. ప్రతిసారి నొక్కే ముందు చూపించి 'చెయ్యి' కోసం ఆగుతాను. ఎప్పుడైనా 'ఆపు' అనండి లేదా ఆపు నొక్కండి.")
        val PRESS_DO_IT = t("Press Do it, or say yes.", "'करो' दबाइए, या हाँ कहिए।", "'చెయ్యి' నొక్కండి, లేదా అవును అనండి.")
        val THINKING = t("Reading the screen…", "स्क्रीन पढ़ रहा हूँ…", "స్క్రీన్ చదువుతున్నాను…")
        val LIMIT = t("That took too many steps, so I stopped.", "बहुत कदम हो गए, इसलिए मैं रुक गया।", "చాలా అడుగులు అయ్యాయి, అందుకే ఆగాను.")
        val PRIVATE = t("This page is private (a password, OTP or payment). The rest is yours, so I stopped.",
            "यह पेज निजी है (पासवर्ड, ओटीपी या भुगतान)। आगे का काम आपका है, इसलिए मैं रुक गया।",
            "ఈ పేజీ ప్రైవేట్ (పాస్‌వర్డ్, ఓటీపీ లేదా చెల్లింపు). మిగతాది మీది, అందుకే ఆగాను.")
        val LOCAL_DONE = t("Done as far as I can go here. The rest is yours on the screen.",
            "यहाँ तक मैं कर सका। आगे स्क्रीन पर आप कीजिए।", "ఇక్కడి వరకు చేశాను. మిగతాది స్క్రీన్‌పై మీరు చేయండి.")
        val NEED_MODEL = t("For this I need the Gemma model on the phone. I can open an app and search in it: say, for example, 'open YouTube and search bhajans'.",
            "इसके लिए फ़ोन पर Gemma मॉडल चाहिए। मैं ऐप खोलकर उसमें खोज सकता हूँ, जैसे 'YouTube खोलो'।",
            "దీనికి ఫోన్‌లో Gemma మోడల్ కావాలి. నేను యాప్ తెరిచి అందులో వెతకగలను, ఉదా: 'యూట్యూబ్ తెరువు'.")
        val NO_ANSWER = t("I couldn't work out the next step. Tell me what to do, or press Stop.",
            "अगला कदम समझ नहीं आया। बताइए क्या करूँ, या रोकें दबाइए।", "తర్వాతి అడుగు అర్థం కాలేదు. ఏం చేయాలో చెప్పండి, లేదా ఆపు నొక్కండి.")
        val NOT_IN_FRONT = t("I can't read this screen. Open the app again, then press Speak.",
            "मैं यह स्क्रीन नहीं पढ़ सकता। ऐप फिर खोलिए, फिर बोलिए दबाइए।", "ఈ స్క్రీన్ చదవలేను. యాప్ మళ్ళీ తెరిచి, మాట్లాడండి నొక్కండి.")
        val PAGE_MOVED = t("The page changed, so I did nothing.", "पेज बदल गया, इसलिए मैंने कुछ नहीं किया।", "పేజీ మారింది, అందుకే ఏమీ చేయలేదు.")
        val REFUSED = t("The phone didn't take that step.", "फ़ोन ने वह कदम नहीं लिया।", "ఫోన్ ఆ అడుగు తీసుకోలేదు.")
        val NO_BAR = t("I can't show my buttons over other apps on this phone.", "इस फ़ोन पर मैं दूसरे ऐप के ऊपर बटन नहीं दिखा सकता।", "ఈ ఫోన్‌లో ఇతర యాప్‌ల పైన నా బటన్లు చూపలేను.")
        val NO_EAR = t("I can't listen on this phone. Use the buttons.", "इस फ़ोन पर मैं सुन नहीं सकता। बटन दबाइए।", "ఈ ఫోన్‌లో వినలేను. బటన్లు వాడండి.")
        val LISTENING = t("Listening…", "सुन रहा हूँ…", "వింటున్నాను…")
        val NOT_HEARD = t("I didn't hear that.", "मैंने सुना नहीं।", "నాకు వినిపించలేదు.")
        val STOPPED = t("Stopped.", "रोक दिया।", "ఆపేశాను.")
        val SPEAK = t("Speak", "बोलिए", "మాట్లాడు")
        val DO_IT = t("Do it", "करो", "చెయ్యి")
        val MOVE = t("Move", "हटाओ", "జరుపు")
        val STOP = t("Stop", "रोकें", "ఆపు")
    }
}
