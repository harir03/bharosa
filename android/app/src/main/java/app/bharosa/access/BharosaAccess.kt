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
import app.bharosa.MainActivity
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
 * res/xml/bharosa_access.xml limits events to the Settings packages.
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

        /** Stop a running step task (Bharosa came to the front with a new request). */
        fun stopDrive() { running?.let { s -> s.main.post { s.runner?.stop(null) } } }

        /** The last job's end, once; a job still running is stopped and reads as null. */
        fun takeEnd(): TapEnd? {
            running?.let { s -> s.main.post { s.cancel() } }
            return lastEnd.also { lastEnd = null }
        }
    }

    internal val main = Handler(Looper.getMainLooper())
    private var job: TapJob? = null
    private var guide: GuideJob? = null
    /** Shown when the tap job ends without pressing. */
    private var guideAfterTap: GuideWant? = null
    private var tts: TextToSpeech? = null
    @Volatile private var ttsReady = false
    private var pendingSay: String? = null
    private var overlay: Overlay? = null
    private var bubble: MicBubble? = null
    private var pill = ""
    private var snapQueued = false
    internal var runner: StepRunner? = null
    private val ticker = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            job?.let { handle(it.tick(now)) }
            guide?.let { guided(it.tick(now)) }
            if (job != null || guide != null) main.postDelayed(this, 500)
        }
    }

    override fun onServiceConnected() {
        running = this; overlay = Overlay(this); bubble = MicBubble(this).also { it.show() }
        tts = TextToSpeech(this) { st ->
            ttsReady = st == TextToSpeech.SUCCESS
            main.post { pendingSay?.let { pendingSay = null; say(it) } }
        }
    }

    override fun onUnbind(intent: Intent?): Boolean { stopAll(); return super.onUnbind(intent) }

    override fun onDestroy() { stopAll(); super.onDestroy() }

    override fun onInterrupt() { job?.let { handle(it.touched()) }; tts?.stop() }

    private fun stopAll() {
        main.removeCallbacksAndMessages(null)
        runner?.stop(null); runner = null
        job = null; guide = null; overlay?.hide(); overlay = null; bubble?.hide(); bubble = null
        tts?.shutdown(); tts = null; ttsReady = false
        if (running === this) running = null
    }

    private fun start(want: TapWant, pill: Tri, guideIfNotPressed: GuideWant?) {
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

    private fun guided(next: GuideNext) {
        val g = guide ?: return
        when (next) {
            GuideNext.Wait -> {}
            is GuideNext.Show -> {
                val words = next.say.pick(lang)
                overlay?.show(words, next.target?.box, arrow = next.target != null)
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
        bubble?.hide()
        runner?.stop(null)
        runner = StepRunner(this, lang) { last -> lastDetail = "steps: $last"; overlay?.hide(); bubble?.show(); onEnd(last) }.also { it.start(goal) }
    }

    internal fun speak(text: String) {
        tts?.stop()
        say(text)
    }

    /** A ring on the control Bharosa is about to press, with the words beside it. */
    internal fun ring(words: String, r: android.graphics.Rect) {
        overlay?.show(words, app.bharosa.core.access.Box(r.left, r.top, r.right, r.bottom), arrow = true)
    }

    internal fun unring() { overlay?.hide() }

    private fun say(text: String) {
        val t = tts
        if (t == null || !ttsReady) { pendingSay = text; return }
        t.language = when (lang.take(2)) { "hi" -> Locale("hi", "IN"); "te" -> Locale("te", "IN"); else -> Locale("en", "IN") }
        t.speak(text, TextToSpeech.QUEUE_ADD, null, "bharosa-guide")
    }

    private fun backToBharosa() {
        try {
            startActivity(Intent(this, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        } catch (_: RuntimeException) { performGlobalAction(GLOBAL_ACTION_BACK) }
        bubble?.show()
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        runner?.takeIf { it.active }?.let { it.lastEventMs = SystemClock.elapsedRealtime() }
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
