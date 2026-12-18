package app.bharosa.access

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import app.bharosa.MainActivity
import app.bharosa.core.access.Found
import app.bharosa.core.access.Finder
import app.bharosa.core.access.TapEnd
import app.bharosa.core.access.TapJob
import app.bharosa.core.access.TapNext
import app.bharosa.core.access.TapWant

/**
 * Bharosa's accessibility service. It does one thing: after the elder said
 * yes, press one named switch on one Settings page, then read it back.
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

        /** The service is on and bound (the person turned Bharosa on in Accessibility settings). */
        fun connected(): Boolean = running != null

        /** True when the service is listed as on in Settings, even if not bound yet. */
        fun enabledInSettings(ctx: Context): Boolean {
            val list = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            return list.split(':').any { it.startsWith(ctx.packageName + "/") }
        }

        /** Arm a tap job before opening the page. False when the service is off. */
        fun arm(want: TapWant, pill: String, fallback: String): Boolean {
            val s = running ?: return false
            lastEnd = null; lastDetail = ""
            s.main.post { s.start(want, pill, fallback) }
            return true
        }

        /** The last job's end, once; a job still running is stopped and reads as null. */
        fun takeEnd(): TapEnd? {
            running?.let { s -> s.main.post { s.cancel() } }
            return lastEnd.also { lastEnd = null }
        }
    }

    internal val main = Handler(Looper.getMainLooper())
    private var job: TapJob? = null
    private var overlay: Overlay? = null
    private var bubble: MicBubble? = null
    private var pill = ""
    private var fallback = ""
    private var snapQueued = false
    private val ticker = object : Runnable {
        override fun run() {
            val j = job ?: return
            handle(j.tick(SystemClock.elapsedRealtime()))
            if (job != null) main.postDelayed(this, 500)
        }
    }

    override fun onServiceConnected() { running = this; overlay = Overlay(this); bubble = MicBubble(this).also { it.show() } }

    override fun onUnbind(intent: Intent?): Boolean { stopAll(); return super.onUnbind(intent) }

    override fun onDestroy() { stopAll(); super.onDestroy() }

    override fun onInterrupt() { job?.let { handle(it.touched()) } }

    private fun stopAll() {
        main.removeCallbacksAndMessages(null)
        job = null; overlay?.hide(); overlay = null; bubble?.hide(); bubble = null
        if (running === this) running = null
    }

    private fun start(want: TapWant, pill: String, fallback: String) {
        this.pill = pill; this.fallback = fallback
        job = TapJob(want, SystemClock.elapsedRealtime())
        bubble?.hide()   // never on the page while Bharosa presses
        overlay?.show(pill)
        main.postDelayed(ticker, 500)
        queueSnap()
    }

    private fun cancel() {
        if (job == null) return
        job = null; main.removeCallbacksAndMessages(null); overlay?.hide(); bubble?.show()
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        val j = job ?: return
        when (e?.eventType) {
            AccessibilityEvent.TYPE_TOUCH_INTERACTION_START -> handle(j.touched())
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
            val j = job ?: return@postDelayed
            val s = Snapshot.take(this) ?: return@postDelayed
            handle(j.onScreen(s.screen, SystemClock.elapsedRealtime()))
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
            main.postDelayed({
                try {
                    startActivity(Intent(this, MainActivity::class.java).addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                } catch (_: RuntimeException) { performGlobalAction(GLOBAL_ACTION_BACK) }
                bubble?.show()
            }, 400)
        } else {
            // Not pressed: leave the page open and show which switch to press.
            overlay?.show(fallback)
            // The mic comes back only after the guide, so it never covers the switch the elder must press.
            main.postDelayed({ overlay?.hide(); bubble?.show() }, 15_000)
        }
    }
}
