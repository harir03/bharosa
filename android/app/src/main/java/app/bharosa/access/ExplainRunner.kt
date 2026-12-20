package app.bharosa.access

import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import app.bharosa.core.access.pick
import app.bharosa.core.drive.StepPage
import app.bharosa.core.explain.ExplainTour
import app.bharosa.core.explain.ExplainWords
import app.bharosa.core.explain.Tour
import app.bharosa.model.ModelEngine
import java.util.concurrent.Executors

/**
 * "What is this screen?": a tour of another app's screen, inside Bharosa's
 * accessibility service. Bharosa says what the screen is, then rings one
 * button at a time and says what it is (ExplainTour: Gemma 4 E2B on the
 * phone picks up to 5 buttons and says what each does; without the model,
 * the first buttons are read out as they are). It only reads and points:
 * nothing is ever pressed.
 *
 * A stop lasts until its words have been said (at least 1.2 s; 3.5 s when
 * no voice is heard; never more than 12 s). The tour ends at once when the
 * person touches the screen or a button, the page changes, another app or
 * Bharosa comes to the front, or a new request starts. A private page, a
 * locked phone, a system screen or a payment app is never toured.
 *
 * Phone-only, untested: never run on a phone or emulator yet.
 */
internal class ExplainRunner(
    private val svc: BharosaAccess,
    private val lang: String,
    /** The phone's own label for the app (for unlisted apps and money words), if known. */
    private val label: String?,
    private val onEnd: (ExplainRunner, String) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    /** Bumped on every stop, so a late model reply or timer does nothing. */
    private var epoch = 0
    private var over = false
    /** The app being toured, and the page text the tour was made from. */
    var pkg: String? = null; private set
    private var pageText = ""
    /** True while rings are drawn over the app: touches and window changes stop the tour. */
    @Volatile var touring = false; private set

    private fun w(t: app.bharosa.core.fix.Tri) = t.pick(lang)

    /**
     * Tour [snap]'s screen. [ring]: the app is in front, so each button is
     * ringed; false for the snapshot taken at the mic tap (words only).
     */
    fun start(snap: Snap, ring: Boolean) {
        if (over) return
        val id = ++epoch
        val s = snap.screen
        pkg = s.pkg
        ExplainTour.refusal(s, lang, label)?.let { return stop(it) }
        val page = StepPage.of(s)
        if (page.private) return stop(w(ExplainWords.PRIVATE))
        pageText = page.text
        touring = ring
        val app = ExplainTour.appName(s.pkg, label)
        val local = { ExplainTour.local(s, page, app, lang) }
        val engine = ModelEngine.current(svc)
        if (engine == null || !engine.ready) return play(local(), ring)
        svc.caption(w(ExplainWords.READING))
        val user = ExplainTour.user(app, page, lang)
        var answered = false
        worker.execute {
            val reply = try { engine.askWith(ExplainTour.SYSTEM, user, ExplainTour.SCHEMA, ExplainTour.MAX_OUTPUT_TOKENS) } catch (_: Throwable) { null }
            main.post {
                if (id != epoch || answered) return@post
                answered = true
                play(ExplainTour.parse(reply, s, page) ?: local(), ring)
            }
        }
        // A slow model never keeps the person waiting long: the local tour goes instead.
        main.postDelayed({ if (id == epoch && !answered) { answered = true; play(local(), ring) } }, MODEL_WAIT_MS)
    }

    /** A window change while touring: [eventPkg] is the event's package. */
    fun onWindowChange(eventPkg: String?, bharosaInFront: Boolean) {
        if (!touring) return
        if (bharosaInFront || (eventPkg != null && eventPkg != svc.packageName)) stop(null)
    }

    private fun play(tour: Tour, ring: Boolean) {
        if (over) return
        if (tour.end) return stop(tour.intro)
        val lines = ArrayList<Pair<String, Rect?>>()
        if (tour.intro.isNotBlank()) lines += tour.intro to null
        for (st in tour.stops) lines += st.say to (if (ring) Rect(st.box.left, st.box.top, st.box.right, st.box.bottom) else null)
        step(lines, 0, ++epoch)
    }

    private var lines: List<Pair<String, Rect?>> = emptyList()
    private var at = 0

    private fun step(lines: List<Pair<String, Rect?>>, i: Int, id: Int) {
        if (id != epoch || over) return
        if (i >= lines.size) return stop(w(ExplainWords.DONE))
        this.lines = lines; at = i
        val (say, box) = lines[i]
        // Before each ring, the page must still be the page the tour was made from.
        if (box != null) {
            val now = Snapshot.take(svc)?.takeIf { it.screen.pkg == pkg }?.let { StepPage.of(it.screen) }
            if (!StepPage.samePage(now, pageText)) return stop(null)
        }
        // Draft 4, frame 04: every stop so far keeps its dashed box and number; the caption says "2 of 3", Again and Next.
        val stops = lines.withIndex().filter { it.value.second != null }
        val n = stops.indexOfFirst { it.index == i }
        val label = if (n >= 0) app.bharosa.core.overlay.OverlayWords.N_OF.pick(lang).format(n + 1, stops.size) else "BHAROSA"
        val tags = stops.filter { it.index <= i }.mapIndexed { k, s -> (k + 1) to s.value.second!! }
        svc.tour(say, box, label, listOf(
            app.bharosa.core.overlay.Btn("again", app.bharosa.core.overlay.OverlayWords.AGAIN.pick(lang)),
            app.bharosa.core.overlay.Btn("next", app.bharosa.core.overlay.OverlayWords.NEXT.pick(lang), app.bharosa.core.overlay.Btn.Style.INK, app.bharosa.core.overlay.Icon.ARROW),
        ), ::pressed, if (touring) tags else emptyList())
        svc.speak(say)
        val began = SystemClock.elapsedRealtime()
        var heard = false
        main.postDelayed(object : Runnable {
            override fun run() {
                if (id != epoch || over) return
                val talking = svc.speaking()
                if (talking) heard = true
                val t = SystemClock.elapsedRealtime() - began
                val next = t >= MAX_STOP_MS || (!talking && t >= if (heard) MIN_STOP_MS else QUIET_STOP_MS)
                if (next) step(lines, i + 1, id) else main.postDelayed(this, 250)
            }
        }, 250)
    }

    /** Again: this stop once more. Next: the next stop now. Neither presses anything in the app. */
    private fun pressed(id: String) {
        if (over) return
        when (id) {
            "again" -> step(lines, at, ++epoch)
            "next" -> step(lines, at + 1, ++epoch)
        }
    }

    /**
     * Ends the tour. [words] are said and shown for a moment; null (a touch,
     * the page moved, a new request) ends it quietly at once.
     */
    fun stop(words: String?) {
        if (over) return
        over = true
        epoch++
        touring = false
        worker.shutdownNow()
        svc.unring()
        if (words == null) {
            svc.hush()
            onEnd(this, "stopped")
            return
        }
        svc.caption(words)
        svc.speak(words)
        main.postDelayed({ onEnd(this, words) }, 2_500)
    }

    companion object {
        const val MODEL_WAIT_MS = 20_000L
        const val MIN_STOP_MS = 1_200L
        const val QUIET_STOP_MS = 3_500L
        const val MAX_STOP_MS = 12_000L
    }
}
