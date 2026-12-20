package app.bharosa.access

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import app.bharosa.core.access.Found
import app.bharosa.core.access.Finder
import app.bharosa.core.access.GuideEnd
import app.bharosa.core.access.GuideJob
import app.bharosa.core.access.GuideNext
import app.bharosa.core.access.GuideWant
import app.bharosa.core.access.pick
import app.bharosa.core.fix.Common
import app.bharosa.core.fix.Tri
import java.util.Locale
import app.bharosa.core.access.TapEnd
import app.bharosa.core.access.TapJob
import app.bharosa.core.access.TapNext
import app.bharosa.core.access.TapWant

/**
 * Bharosa's accessibility service. It does two things, each only after the
 * elder said yes: press one named switch on one Settings page and read it
 * back (TapJob), or, where Bharosa may not or could not press, show the
 * person which control to press (GuideJob: ring, arrow, the step spoken and
 * captioned, then "Done" when the screen shows the change).
 * Every rule (locked phone, permission dialogs, password and OTP screens,
 * pay/send/delete labels, two matching rows, the screen moving before the
 * press, a touch from the elder) lives in core's Guard, Finder and TapJob,
 * which are JVM-tested. This class only feeds them screens and does what
 * they return. With no armed job it ignores every event.
 *
 * Explaining a screen (ExplainRunner, "what is this screen?") only reads
 * and points: it rings a button and says what it is, and never presses.
 * For it, the service notes which app was last in front (its package name
 * only, from window changes), and takes one snapshot of that app when the
 * floating mic is tapped, kept for two minutes at most.
 *
 * Phone-only, untested on a real phone.
 */
class BharosaAccess : AccessibilityService() {

    companion object {
        @Volatile private var running: BharosaAccess? = null
        @Volatile private var lastEnd: TapEnd? = null
        @Volatile var lastDetail: String = ""; private set
        @Volatile private var guideEnd: GuideEnd? = null
        /** The language Bharosa speaks now ("en", "hi", "te"), set by the screen; the guide speaks in it. */
        @Volatile var lang: String = "en"

        /** The service is on and bound (the person turned Bharosa on in Accessibility settings). */
        fun connected(): Boolean = running != null

        /** Called on the main thread each time the service binds (onboarding moves on and brings Bharosa back). */
        @Volatile var onBound: (() -> Unit)? = null

        /** Bring Bharosa's screen back to the front (a bound service may start it from the background). False when the service is off. */
        fun bringBack(): Boolean {
            val s = running ?: return false
            s.main.post { s.backToBharosa() }
            return true
        }

        /**
         * The words on the app that was in front when the floating mic was
         * tapped (kept 2 minutes), or on the app in front now, for "is this a
         * scam?" (core/check/ScamCheck). Labels only, never typed text.
         * [FrontWords.privateScreen] is true when that screen had a password or
         * PIN field, so nothing was read. Null when the service is off or there
         * is no recent other app.
         */
        fun frontWords(): FrontWords? = running?.frontWordsNow()

        /** True when the service is listed as on in Settings, even if not bound yet. */
        fun enabledInSettings(ctx: Context): Boolean {
            val list = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            return list.split(':').any { it.startsWith(ctx.packageName + "/") }
        }

        /** Arm a tap job before opening the page. False when the service is off. */
        fun arm(want: TapWant, pill: Tri, guideIfNotPressed: GuideWant?): Boolean {
            val s = running ?: return false
            lastEnd = null; lastDetail = ""; guideEnd = null
            s.main.post { s.start(want, pill, guideIfNotPressed) }
            return true
        }

        /** Start guided mode before opening the page. False when the service is off (then only the spoken step is left). */
        fun guide(want: GuideWant): Boolean {
            val s = running ?: return false
            lastDetail = ""; guideEnd = null
            s.main.post { s.startGuide(want, null) }
            return true
        }

        /** Back in Bharosa: stop a running guide and say how the last one ended (null if none ended). */
        fun stopGuide(): GuideEnd? {
            running?.let { s -> s.main.post { s.cancelGuide() } }
            return guideEnd.also { guideEnd = null }
        }

        /**
         * Do [goal] in other apps, step by step (StepRunner), in [langTag]'s words.
         * False when the service is off. [onEnd] gets the last words, on the main thread.
         */
        fun drive(goal: String, langTag: String, onEnd: (String) -> Unit = {}): Boolean {
            val s = running ?: return false
            lang = langTag
            s.main.post { s.startDrive(goal, onEnd) }
            return true
        }

        /**
         * "What is this screen?": bring back the app that was in front before
         * Bharosa and tour it (ring a button, say what it is, next), in
         * [langTag]'s words. Only reads and points, never presses. The service
         * says every line itself; [onEnd] gets the last words (for the caption
         * or log, not to be spoken again), on the main thread. False when the
         * service is off.
         */
        fun explain(langTag: String, onEnd: (String) -> Unit = {}): Boolean {
            val s = running ?: return false
            lang = langTag
            s.main.post { s.startExplain(onEnd) }
            return true
        }

        /**
         * "Is this real?" / "Is this a scam?" on another app's screen
         * (access/ScreenCheck, core/check/ScreenJudge): the app in front now,
         * or the one in front before Bharosa (brought back first, as for
         * "what is this screen?"). [onVerdict] gets the verdict for a sheet, on
         * the main thread; with [returnToBharosa] Bharosa comes back to the
         * front first. [allowCloudImage] lets the labelled cloud AI see the
         * screenshot (off by default; the screen's words never go to it).
         * False when the service is off.
         */
        fun checkScreen(ask: app.bharosa.core.check.ScreenAsk, langTag: String, allowCloudImage: Boolean = false,
                        returnToBharosa: Boolean = true, overApp: Boolean = false, heard: String? = null,
                        onVerdict: (app.bharosa.core.check.ScreenVerdict) -> Unit): Boolean {
            val s = running ?: return false
            lang = langTag
            s.main.post { s.startScreenCheck(ask, allowCloudImage, returnToBharosa && !overApp, onVerdict, if (overApp) heard ?: "" else null) }
            return true
        }

        /**
         * The trusted person asked last ([rec]) answered (app/notify/MessageReader saw it):
         * their words over whatever is in front (UI draft 4, frame 09). False when the service is off.
         */
        fun showReply(rec: app.bharosa.core.trusted.AskRecord, words: String): Boolean {
            val s = running ?: return false
            s.main.post { s.overApp.reply(rec, words) }
            return true
        }

        /** Stop a running explain tour (a new request). */
        fun stopExplain() { running?.let { s -> s.main.post { s.explainer?.stop(null) } } }

        /** Stop a running step task (Bharosa came to the front with a new request). */
        fun stopDrive() { running?.let { s -> s.main.post { s.runner?.stop(null) } } }

        /**
         * Stop anywhere (voice/StopBus, 20 Dec): the step task, the screen tour,
         * the guide or a tap job, and the service's own speech, all at once.
         */
        fun stopEverything() {
            running?.let { s -> s.main.post { s.runner?.stop(null); s.explainer?.stop(null); s.cancel(); s.hush() } }
        }

        /** The last job's end, once; a job still running is stopped and reads as null. */
        fun takeEnd(): TapEnd? {
            running?.let { s -> s.main.post { s.cancel() } }
            return lastEnd.also { lastEnd = null }
        }
    }

    internal val main = Handler(Looper.getMainLooper())
    private val FRONT_FOR_MS = 10 * 60_000L
    private val SNAP_FOR_MS = 2 * 60_000L
    private var job: TapJob? = null
    private var guide: GuideJob? = null
    /** Shown when the tap job ends without pressing. */
    private var guideAfterTap: GuideWant? = null
    private var tts: TextToSpeech? = null
    @Volatile private var ttsReady = false
    private var pendingSay: String? = null
    /** The voice packed in the APK, when it is the voice for the language (falls back to the phone's voice). */
    private val packed by lazy { app.bharosa.voice.PackedSpeaker(this) }
    internal var overlay: Overlay? = null
    /** The check sheet over other apps (UI draft 4, frames 05 to 09). */
    internal val overApp by lazy {
        // The floating mic stays off while the check sheet is up (it was drawn over the verdict's buttons), and comes back after.
        OverAppCheck(this).also { it.sheet.onHidden = { if (idleAfter(null)) bubble?.show() } }
    }
    private var bubble: MicBubble? = null
    private var pill = ""
    private var snapQueued = false
    internal var runner: StepRunner? = null
    internal var explainer: ExplainRunner? = null
    /** The app last in front that is not Bharosa (package name only), and when. */
    private var frontPkg: String? = null
    private var frontAt = 0L
    /** One snapshot of that app, taken only when the floating mic is tapped. */
    private var frontSnap: Snap? = null
    private var frontSnapAt = 0L
    /** Labels of the front app at the mic tap, for the scam check; see [frontWords]. */
    @Volatile private var frontText: FrontWords? = null
    @Volatile private var frontTextAt = 0L
    @Volatile internal var lastEventAt = 0L
    private val ticker = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            job?.let { handle(it.tick(now)) }
            guide?.let { guided(it.tick(now)) }
            if (job != null || guide != null) main.postDelayed(this, 500)
        }
    }

    /**
     * Screen off: everything over other apps comes down at once (the check sheet, a trusted
     * person's reply, the task bar, the guide's marks, the floating mic) and any job, tour or
     * guide stops, because Android draws accessibility windows over the lock screen. Unlocked:
     * the floating mic comes back. Review 20 Dec ("nothing shows over a locked phone").
     */
    private val lockWatch = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            when (i?.action) {
                Intent.ACTION_SCREEN_OFF -> screenOff()
                // Unlocked, or the screen on with no lock set: the floating mic again (MicBubble.show checks the lock).
                Intent.ACTION_USER_PRESENT, Intent.ACTION_SCREEN_ON -> if (job == null && guide == null && runner == null) bubble?.show()
            }
        }
    }

    internal fun screenOff() {
        runner?.stop(null)
        explainer?.stop(null)
        checker?.stop(); checker = null
        cancel(); hush()
        overApp.sheet.hide()
        overlay?.hide()
        bubble?.hide()
    }

    override fun onServiceConnected() {
        try {
            val f = android.content.IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_USER_PRESENT); addAction(Intent.ACTION_SCREEN_ON) }
            if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(lockWatch, f, Context.RECEIVER_NOT_EXPORTED) else registerReceiver(lockWatch, f)
        } catch (_: RuntimeException) { }
        running = this; overlay = Overlay(this); bubble = MicBubble(this).also { it.show() }
        tts = TextToSpeech(this) { st ->
            ttsReady = st == TextToSpeech.SUCCESS
            main.post { pendingSay?.let { pendingSay = null; say(it) } }
        }
        main.post { onBound?.invoke() }
    }

    override fun onUnbind(intent: Intent?): Boolean { stopAll(); return super.onUnbind(intent) }

    override fun onDestroy() { stopAll(); super.onDestroy() }

    override fun onInterrupt() { job?.let { handle(it.touched()) }; tts?.stop(); packed.stop() }

    private fun stopAll() {
        try { unregisterReceiver(lockWatch) } catch (_: RuntimeException) { }
        main.removeCallbacksAndMessages(null)
        runner?.stop(null); runner = null
        explainer?.stop(null); explainer = null; frontSnap = null
        checker?.stop(); checker = null
        job = null; guide = null; overlay?.hide(); overlay = null; bubble?.hide(); bubble = null; overApp.sheet.hide()
        tts?.shutdown(); tts = null; ttsReady = false
        packed.release()
        if (running === this) running = null
    }

    private fun start(want: TapWant, pill: Tri, guideIfNotPressed: GuideWant?) {
        explainer?.stop(null)
        guide = null
        this.pill = pill.pick(lang); this.guideAfterTap = guideIfNotPressed
        job = TapJob(want, SystemClock.elapsedRealtime())
        bubble?.hide()   // never on the page while Bharosa presses
        overlay?.show(this.pill)
        main.removeCallbacks(ticker)
        main.postDelayed(ticker, 500)
        queueSnap()
    }

    private fun cancel() {
        cancelGuide()
        if (job == null) return
        job = null; main.removeCallbacksAndMessages(null); overlay?.hide(); bubble?.show()
    }

    // ---- guided mode -------------------------------------------------------

    internal fun startGuide(want: GuideWant, intro: Tri?) {
        explainer?.stop(null)
        job = null
        guide = GuideJob(want, SystemClock.elapsedRealtime())
        bubble?.hide()   // never over the control the person must press
        overlay?.show(want.steps.first().say.pick(lang))
        intro?.let { say(it.pick(lang)) }
        main.removeCallbacks(ticker)
        main.postDelayed(ticker, 500)
        queueSnap()
    }

    internal fun cancelGuide() { guide?.let { guided(it.cancel()) } }

    /** The guide's caption buttons (UI draft 4): Again, Skip, and Stop filled ink. */
    private fun guideButtons() = listOf(
        app.bharosa.core.overlay.Btn("again", app.bharosa.core.overlay.OverlayWords.AGAIN.pick(lang)),
        app.bharosa.core.overlay.Btn("skip", app.bharosa.core.overlay.OverlayWords.SKIP.pick(lang)),
        app.bharosa.core.overlay.Btn("stop", app.bharosa.core.overlay.OverlayWords.STOP.pick(lang), app.bharosa.core.overlay.Btn.Style.INK),
    )

    /** Again says the step once more; Skip points at the next step; Stop ends the guide. None of them presses anything. */
    private fun guideButton(id: String) {
        val g = guide ?: return
        when (id) {
            "again" -> guided(g.again())
            "skip" -> guided(g.skip())
            "stop" -> { guided(g.cancel()); speak(app.bharosa.core.overlay.OverlayWords.STOPPED.pick(lang)) }
        }
    }

    private fun guided(next: GuideNext) {
        val g = guide ?: return
        when (next) {
            GuideNext.Wait -> {}
            is GuideNext.Show -> {
                val words = next.say.pick(lang)
                val n = g.want.steps.size
                val label = if (n > 1) app.bharosa.core.overlay.OverlayWords.STEP_OF.pick(lang).format(next.step + 1, n) else "BHAROSA"
                overlay?.show(words, next.target?.box, arrow = next.target != null, label = label, buttons = guideButtons(), onButton = ::guideButton)
                if (next.speak) say(words)
                lastDetail = "guide step ${next.step + 1}: ${next.why}"
            }
            is GuideNext.End -> {
                guide = null; guideEnd = next.end; lastDetail = "guide: ${next.end.readout} (${next.detail})"
                main.removeCallbacks(ticker)
                if (next.end == GuideEnd.DONE) {
                    // Show "Done" for a moment, then back to Bharosa, which reads the setting and says the result.
                    overlay?.show(g.want.done.pick(lang))
                    main.postDelayed({ overlay?.hide(); backToBharosa() }, 1_500)
                } else {
                    overlay?.hide(); bubble?.show()
                }
            }
        }
    }

    // ---- doing a task in other apps (StepRunner) ----------------------------

    internal fun startDrive(goal: String, onEnd: (String) -> Unit) {
        cancel()
        explainer?.stop(null)
        bubble?.hide()
        runner?.stop(null)
        runner = StepRunner(this, lang) { last -> lastDetail = "steps: $last"; bubble?.show(); onEnd(last) }.also { it.start(goal) }
    }

    // ---- explaining a screen (ExplainRunner) ----------------------------------

    /**
     * The floating mic was tapped over another app: note it and take one
     * snapshot of it now, before Bharosa opens, in case it cannot be brought
     * back later. Private, locked and system screens are not kept.
     */
    internal fun rememberFront() {
        val s = Snapshot.take(this) ?: return
        val pkg = s.screen.pkg
        if (pkg.isEmpty() || pkg == packageName) return
        frontPkg = pkg; frontAt = SystemClock.elapsedRealtime()
        if (app.bharosa.core.access.Guard.refuse(s.screen) == null) { frontSnap = s; frontSnapAt = frontAt } else frontSnap = null
        frontText = wordsOf(s.screen); frontTextAt = frontAt
    }

    private fun wordsOf(screen: app.bharosa.core.access.Screen): FrontWords? {
        if (screen.pkg.isEmpty() || screen.pkg == packageName || screen.locked || !screen.screenOn) return null
        val text = app.bharosa.core.check.ScamCheck.textOf(screen)
        return FrontWords(screen.pkg, text, privateScreen = text == null)
    }

    private fun frontWordsNow(): FrontWords? {
        val now = SystemClock.elapsedRealtime()
        frontText?.takeIf { now - frontTextAt < SNAP_FOR_MS }?.let { return it }
        if (bharosaInFront()) return null
        return Snapshot.take(this)?.let { wordsOf(it.screen) }
    }

    /** A window change from an ordinary app (not Bharosa, not a keyboard or system window): remember its package. */
    private fun noteFront(e: AccessibilityEvent) {
        val pkg = e.packageName?.toString() ?: return
        if (pkg == packageName || pkg in app.bharosa.core.access.Guard.BLOCKED_PACKAGES) return
        val active = try { windows.firstOrNull { it.isActive } } catch (_: SecurityException) { null } ?: return
        if (active.type != android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION) return
        if (active.root?.packageName?.toString() != pkg) return
        if (frontPkg != pkg) frontSnap = null
        frontPkg = pkg; frontAt = SystemClock.elapsedRealtime()
    }

    /** The package of the ordinary app window in front, or null. */
    private fun activeAppPkg(): String? = try {
        windows.firstOrNull { it.isActive }?.takeIf { it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION }?.root?.packageName?.toString()
    } catch (_: SecurityException) { null }

    /** Bharosa's own activity is the window in front (not one of its overlays). */
    private fun bharosaInFront(): Boolean = try {
        windows.firstOrNull { it.isActive }?.let { it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION && it.root?.packageName?.toString() == packageName } == true
    } catch (_: SecurityException) { false }

    internal fun startExplain(onEnd: (String) -> Unit) {
        cancel()
        runner?.stop(null)
        explainer?.stop(null)
        val words = { t: Tri -> t.pick(lang) }
        val end = { w: String -> overlay?.hide(); bubble?.show(); frontSnap = null; onEnd(w) }
        val now = SystemClock.elapsedRealtime()
        val pkg = frontPkg?.takeIf { now - frontAt < FRONT_FOR_MS }
        if (pkg == null) { speak(words(app.bharosa.core.explain.ExplainWords.NO_APP)); end(words(app.bharosa.core.explain.ExplainWords.NO_APP)); return }
        val label = appLabel(pkg)
        if (app.bharosa.core.explain.ExplainTour.moneyApp(pkg, label)) {
            val w = words(app.bharosa.core.explain.ExplainWords.MONEY_APP); speak(w); end(w); return
        }
        val fallback = frontSnap?.takeIf { it.screen.pkg == pkg && now - frontSnapAt < SNAP_FOR_MS }
        val ex = ExplainRunner(this, lang, label) { r, w -> if (explainer === r) { explainer = null; end(w) } else onEnd(w) }
        explainer = ex
        bubble?.hide()   // never over the button being explained
        caption(words(app.bharosa.core.explain.ExplainWords.READING))
        // Bring that app back: its launcher entry resumes its task as it was; else Back out of Bharosa.
        val launch = packageManager.getLaunchIntentForPackage(pkg)
        val opened = launch != null && try { startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (_: RuntimeException) { false }
        if (!opened) performGlobalAction(GLOBAL_ACTION_BACK)
        // Wait until it is in front and quiet for 400 ms (at most 4 s), then tour a fresh snapshot.
        val start = SystemClock.elapsedRealtime()
        main.postDelayed(object : Runnable {
            override fun run() {
                if (explainer !== ex) return
                val t = SystemClock.elapsedRealtime()
                val snap = Snapshot.take(this@BharosaAccess)
                if (snap != null && snap.screen.pkg == pkg && t - lastEventAt >= 400) { ex.start(snap, ring = true); return }
                if (t - start < 4_000) { main.postDelayed(this, 250); return }
                // Not back in front: say what was on it from the snapshot taken at the mic tap, without rings.
                if (fallback != null) ex.start(fallback, ring = false) else ex.stop(words(app.bharosa.core.explain.ExplainWords.NOT_BACK))
            }
        }, 600)
    }

    // ---- "is this real?" on another app's screen (ScreenCheck) -----------------

    private var checker: ScreenCheck? = null

    internal fun startScreenCheck(ask: app.bharosa.core.check.ScreenAsk, allowCloudImage: Boolean, returnToBharosa: Boolean,
                                  onVerdict: (app.bharosa.core.check.ScreenVerdict) -> Unit, heardOverApp: String? = null) {
        checker?.stop()
        val over = heardOverApp != null
        val done = { v: app.bharosa.core.check.ScreenVerdict ->
            checker = null
            overlay?.hide()
            if (!over || !overApp.sheet.shown) bubble?.show()
            // Over the app (the side-key sheet): the verdict stays there, in the check sheet.
            if (over) overApp.show(v) else if (returnToBharosa) backToBharosa()
            onVerdict(v)
        }
        if (over) {
            // The sheet shows at once; the screen is read once the assistant's own sheet has gone.
            overApp.reading(heardOverApp?.takeIf { it.isNotBlank() })
            main.postDelayed({ if (overApp.sheet.shown) runScreenCheck(ask, allowCloudImage, done) }, 350)
            return
        }
        runScreenCheck(ask, allowCloudImage, done)
    }

    private fun runScreenCheck(ask: app.bharosa.core.check.ScreenAsk, allowCloudImage: Boolean, done: (app.bharosa.core.check.ScreenVerdict) -> Unit) {
        val c = ScreenCheck(this, ask, allowCloudImage, done)
        checker = c
        val now = SystemClock.elapsedRealtime()
        val inFront = activeAppPkg()?.takeIf { it != packageName && it !in app.bharosa.core.access.Guard.BLOCKED_PACKAGES }
        val pkg = inFront ?: frontPkg?.takeIf { now - frontAt < FRONT_FOR_MS }
        if (pkg == null) { c.run(Snap(app.bharosa.core.access.Screen("", app.bharosa.core.access.WindowKind.OTHER, false, true, emptyList()), emptyList())); return }
        bubble?.hide()
        if (!overApp.sheet.shown) caption(app.bharosa.core.check.ScreenJudge.CHECKING.get(lang))
        if (inFront == null) {
            // Bring that app back as it was, then check a fresh snapshot once it is quiet (at most 4 s).
            val launch = packageManager.getLaunchIntentForPackage(pkg)
            val opened = launch != null && try { startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (_: RuntimeException) { false }
            if (!opened) performGlobalAction(GLOBAL_ACTION_BACK)
        }
        val start = SystemClock.elapsedRealtime()
        main.postDelayed(object : Runnable {
            override fun run() {
                if (checker !== c) return
                val t = SystemClock.elapsedRealtime()
                val snap = Snapshot.take(this@BharosaAccess)
                if (snap != null && snap.screen.pkg == pkg && t - lastEventAt >= 400) { c.run(snap); return }
                if (t - start < 4_000) { main.postDelayed(this, 250); return }
                // Not back in front: the words read at the mic tap, if any, without a picture.
                val fw = frontText?.takeIf { it.pkg == pkg && SystemClock.elapsedRealtime() - frontTextAt < SNAP_FOR_MS }
                c.runWords(pkg, fw?.text, fw?.privateScreen == true)
            }
        }, if (inFront != null) 0L else 600L)
    }

    /** The person closed the check sheet while the screen was being read: stop, quietly. */
    internal fun stopScreenCheck() { checker?.stop(); checker = null; overlay?.hide(); bubble?.show() }

    /** Take Bharosa's marks and the floating mic off the screen for a screenshot. */
    internal fun hideMarksForShot() { overlay?.hide(); bubble?.hide(); overApp.sheet.away() }

    /** Back after the screenshot: the "checking" caption (or the check sheet) again. */
    internal fun showMarksAfterShot() {
        if (overApp.sheet.shown) overApp.sheet.back() else caption(app.bharosa.core.check.ScreenJudge.CHECKING.get(lang))
    }

    /**
     * How to block the sender, said and shown in the caption box (UI draft 4):
     * Bharosa only explains and never presses Block or Report itself. With
     * [pkg], that app (where the message came) is brought to the front first.
     */
    internal fun howToBlock(pkg: String?) {
        if (pkg != null) packageManager.getLaunchIntentForPackage(pkg)?.let { i ->
            try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: RuntimeException) { }
        }
        val w = app.bharosa.core.overlay.OverlayWords.HOW_TO_BLOCK.pick(lang)
        overlay?.show(w)
        speak(w)
        main.postDelayed({ if (job == null && guide == null && runner == null && explainer == null && checker == null) overlay?.hide() }, 12_000)
    }

    /** The step task bar (UI draft 4, frame 03): its words, label and buttons, with the cursor on [ring] when there is one. */
    internal fun taskBar(words: String, label: String, buttons: List<app.bharosa.core.overlay.Btn>, onButton: (String) -> Unit, ring: android.graphics.Rect?) {
        overlay?.show(words, ring?.let { app.bharosa.core.access.Box(it.left, it.top, it.right, it.bottom) }, arrow = ring != null,
            label = label, buttons = buttons, onButton = onButton, bar = true)
    }

    /** A screen tour's stop (UI draft 4, frame 04): the numbered boxes so far, the caption with Again and Next. */
    internal fun tour(words: String, ring: android.graphics.Rect?, label: String, buttons: List<app.bharosa.core.overlay.Btn>,
                      onButton: (String) -> Unit, tags: List<Pair<Int, android.graphics.Rect>>) {
        fun box(r: android.graphics.Rect) = app.bharosa.core.access.Box(r.left, r.top, r.right, r.bottom)
        overlay?.show(words, ring?.let(::box), arrow = false, cursor = false, label = label, buttons = buttons, onButton = onButton,
            bar = true, tags = tags.map { it.first to box(it.second) })
    }

    private fun appLabel(pkg: String): String? = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Exception) { null }

    /** Words on the screen with no ring (the tour's first line). */
    internal fun caption(words: String) { overlay?.show(words) }

    /** Stop speaking now. */
    internal fun hush() { tts?.stop(); packed.stop(); pendingSay = null }

    /** Still speaking (or waiting for the voice to start). */
    internal fun speaking(): Boolean = pendingSay != null || tts?.isSpeaking == true || packed.speaking

    internal fun speak(text: String) {
        tts?.stop()
        packed.stop()
        say(text)
    }

    /** A ring on the control Bharosa is about to press, with the words beside it. */
    internal fun ring(words: String, r: android.graphics.Rect) {
        overlay?.show(words, app.bharosa.core.access.Box(r.left, r.top, r.right, r.bottom), arrow = true)
    }

    internal fun unring() { overlay?.hide() }

    /** Nothing but the ended step task [r] uses the overlay now: no other running task, guide, tap job, tour or check. */
    internal fun idleAfter(r: StepRunner?): Boolean =
        (runner === r || runner?.active != true) && job == null && guide == null && explainer == null && checker == null

    private fun say(text: String) {
        val locale = when (lang.take(2)) { "hi" -> Locale("hi", "IN"); "te" -> Locale("te", "IN"); else -> Locale("en", "IN") }
        // The packed voice, when it is the voice for the language (no engine start-up); else the phone's.
        if (packed.speak(locale.toLanguageTag(), text) {}) return
        val t = tts
        if (t == null || !ttsReady) { pendingSay = text; return }
        // The language, then the voice and speed the person chose (setup's voice step).
        app.bharosa.voice.SpokenVoice.apply(this, t, locale)
        t.speak(text, TextToSpeech.QUEUE_ADD, null, "bharosa-guide")
    }

    internal fun backToBharosa() {
        try {
            startActivity(app.bharosa.Entry.open(this))
        } catch (_: RuntimeException) { performGlobalAction(GLOBAL_ACTION_BACK) }
        bubble?.show()
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        lastEventAt = SystemClock.elapsedRealtime()
        runner?.takeIf { it.active }?.let { it.lastEventMs = SystemClock.elapsedRealtime() }
        if (e?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) noteFront(e)
        explainer?.takeIf { it.touring }?.let { ex ->
            // The person touched or moved on, or Bharosa came back to the front: the tour stops at once.
            when (e?.eventType) {
                // Bharosa's own caption buttons (Again, Next) do not end the tour.
                AccessibilityEvent.TYPE_TOUCH_INTERACTION_START -> ex.stop(null)
                AccessibilityEvent.TYPE_VIEW_CLICKED -> if (e.packageName?.toString() != packageName) ex.stop(null)
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                    // A heads-up notification (system UI) or a keyboard does not end it; the app or Bharosa moving does.
                    val p = e.packageName?.toString()
                    if (p == packageName) ex.onWindowChange(null, bharosaInFront())
                    else if (p == ex.pkg || activeAppPkg().let { it != null && it != ex.pkg }) ex.onWindowChange(p, false)
                }
                else -> {}
            }
        }
        val j = job
        if (j == null && guide == null) return
        when (e?.eventType) {
            // A touch stops a press Bharosa is about to make; in guided mode the person is meant to touch.
            AccessibilityEvent.TYPE_TOUCH_INTERACTION_START -> j?.let { handle(it.touched()) }
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> queueSnap()
            else -> {}
        }
    }

    /** Content events come in bursts; read the screen once per burst. */
    private fun queueSnap() {
        if (snapQueued) return
        snapQueued = true
        main.postDelayed({
            snapQueued = false
            if (job == null && guide == null) return@postDelayed
            val s = Snapshot.take(this) ?: return@postDelayed
            val now = SystemClock.elapsedRealtime()
            job?.let { handle(it.onScreen(s.screen, now)); return@postDelayed }
            guide?.let { guided(it.onScreen(s.screen, now)) }
        }, 150)
    }

    private fun handle(next: TapNext) {
        val j = job ?: return
        when (next) {
            TapNext.Wait -> {}
            is TapNext.Point -> {
                overlay?.show(pill, next.target.box)
                main.postDelayed({
                    val now = Snapshot.take(this)
                    if (now == null) handle(TapNext.End(TapEnd.SCREEN_CHANGED, "screen unreadable before the press"))
                    else when (val n = j.beforePress(now.screen)) {
                        is TapNext.Press -> press(j, now)
                        else -> handle(n)
                    }
                }, TapJob.POINT_MS)
            }
            is TapNext.Press -> {} // handled in Point, with the fresh snapshot
            TapNext.Check -> main.postDelayed({
                val now = Snapshot.take(this)
                handle(if (now == null) TapNext.End(TapEnd.NOT_CHANGED, "screen unreadable after the press") else j.afterPress(now.screen))
            }, TapJob.CHECK_MS)
            is TapNext.End -> finish(next.end, next.detail)
        }
    }

    /** Press the node found again on the fresh screen (same label and box, checked by beforePress). */
    private fun press(j: TapJob, now: Snap) {
        val hit = Finder.find(now.screen, j.want.labels, j.want.allowed) as? Found.Hit
        val node = hit?.let { now.infos.getOrNull(it.target.click) }
        val ok = node?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        handle(j.pressed(ok))
    }

    private fun finish(end: TapEnd, detail: String) {
        lastEnd = end; lastDetail = detail
        job = null
        main.removeCallbacks(ticker)
        if (end.done) {
            overlay?.hide()
            // Back to Bharosa, which reads the switch back and says the result.
            // A bound accessibility service may start an activity from the background.
            main.postDelayed({ backToBharosa() }, 400)
        } else {
            // Not pressed: leave the page open and guide the person to the switch (ring, arrow, spoken step).
            val g = guideAfterTap
            if (g != null && end != TapEnd.REFUSED) startGuide(g, Common.COULD_NOT_PRESS)
            else { overlay?.hide(); bubble?.show() }
        }
    }
}

/** What [BharosaAccess.frontWords] read: the app, its words (null if it was a private screen). */
data class FrontWords(val pkg: String, val text: String?, val privateScreen: Boolean)
