package app.bharosa.core.access

import app.bharosa.core.fix.Tri

/**
 * Guided mode: where Bharosa may not or cannot press a switch itself (no
 * public API, the tap job stopped, or a choice Android keeps for the person),
 * it shows the person which control to press. On each new screen of the
 * Settings app it finds the step's control by its label, the overlay draws a
 * ring and an arrow on it, and the step is spoken and captioned once. When
 * the last control reads as wanted (on, off, or the chosen option), the job
 * ends DONE and Bharosa says so; its recipe's verify then reads the real
 * setting back.
 *
 * It never presses anything. It points only at what the Finder finds safely:
 * one row with that label, not greyed out, on a screen the Guard allows, and
 * never at a label that pays, sends, deletes or signs in. Touches don't stop
 * it (the person is meant to touch), but a lock screen, a password or OTP
 * screen, or going back to Bharosa does. Pure logic; app/access drives it.
 */
data class GuideStep(
    /** Labels of the control for this step, in every language and maker wording we know. */
    val labels: List<String>,
    /** Spoken and captioned when this step comes up. */
    val say: Tri,
    /** The control should end up on (true) or off (false), or chosen (true, for an option). Null: a row to tap that opens the next page. */
    val wantChecked: Boolean? = null,
    /** Only the whole label (a dialog button like "Allow"), never a longer label that starts with it, and no loose match. */
    val whole: Boolean = false,
)

data class GuideWant(
    val steps: List<GuideStep>,
    /** Words that prove the first page is the right one (the app's name); not needed once a step showed. */
    val mustShow: List<String> = emptyList(),
    val inPackages: Set<String> = TapWant.SETTINGS_PACKAGES,
    /** Said when the last control reads as wanted. */
    val done: Tri,
    /**
     * Onboarding only: the page is Android's runtime permission dialog that
     * Bharosa itself asked for, and the guide points at its Allow button.
     * Still never a press (the guide has none) and never in installers or system UI.
     */
    val pointInPermissionDialog: Boolean = false,
    /**
     * The guide is armed just before the page opens: until a step has shown,
     * Bharosa's own screen means "not open yet" (wait), not "the person went
     * back" (stop). Used by onboarding, where the page or dialog opens a moment later.
     */
    val waitForPage: Boolean = false,
) {
    init { require(steps.isNotEmpty()) { "a guide needs a step" } }
}

enum class GuideEnd(val readout: String, val done: Boolean) {
    DONE("the person made the change; it shows on screen", true),
    REFUSED("stopped: screen not allowed", false),
    LEFT("stopped: back in Bharosa", false),
    TIMED_OUT("stopped: no change in time", false),
    CANCELLED("stopped by Bharosa", false),
}

sealed class GuideNext {
    object Wait : GuideNext()
    /**
     * Show step [step]: ring and arrow on [target] when it is found safely,
     * caption only when not. [speak] is true the first time a step shows.
     */
    data class Show(val step: Int, val target: Target?, val say: Tri, val speak: Boolean, val why: String) : GuideNext()
    data class End(val end: GuideEnd, val detail: String) : GuideNext()
}

class GuideJob(val want: GuideWant, startMs: Long, private val limitMs: Long = LIMIT_MS) {
    companion object {
        /** An elder may take a while to find and press it; after this the guide goes quiet. */
        const val LIMIT_MS = 90_000L
    }

    private val deadline = startMs + limitMs
    private var shown = -1
    /** Steps before this one were skipped by the person (the overlay's Skip): they are not pointed at again. */
    private var floor = 0
    private var lastTarget: Target? = null
    var end: GuideEnd? = null; private set
    val over get() = end != null
    /** The step on screen now, -1 before the first. */
    val step get() = shown

    private fun finish(e: GuideEnd, detail: String): GuideNext.End { end = e; return GuideNext.End(e, detail) }

    private fun show(i: Int, target: Target?, why: String): GuideNext.Show {
        val speak = i != shown
        shown = i
        lastTarget = target
        return GuideNext.Show(i, target, want.steps[i].say, speak, why)
    }

    fun onScreen(s: Screen, nowMs: Long): GuideNext {
        if (over) return GuideNext.Wait
        if (nowMs > deadline) return finish(GuideEnd.TIMED_OUT, "no change in ${limitMs / 1000} s")
        Guard.refuse(s, want.pointInPermissionDialog)?.let { r ->
            if (r == Refusal.OWN_APP && shown < 0 && want.waitForPage) return GuideNext.Wait
            return if (r == Refusal.OWN_APP) finish(GuideEnd.LEFT, "the person went back to Bharosa")
            else finish(GuideEnd.REFUSED, r.readout)
        }
        if (want.inPackages.isNotEmpty() && s.pkg !in want.inPackages) return GuideNext.Wait
        if (shown < 0 && !want.mustShow.all { m -> s.nodes.any { it.visible && it.label.contains(m, ignoreCase = true) } }) return GuideNext.Wait
        val last = want.steps.lastIndex
        // The furthest step on screen wins, so a page that shows two steps points at the later one.
        for (i in last downTo floor) {
            val st = want.steps[i]
            when (val f = Finder.find(s, st.labels, loose = !st.whole, pointInPermissionDialog = want.pointInPermissionDialog, whole = st.whole)) {
                is Found.Refused -> return finish(GuideEnd.REFUSED, f.why.readout)
                is Found.Missed -> when (f.why) {
                    Miss.NOT_FOUND -> continue
                    // Seen but not safe to point at: say the step, draw no ring.
                    else -> return show(i, null, "'${st.labels.first()}': ${f.why.readout}")
                }
                is Found.Hit -> {
                    val w = st.wantChecked
                    if (w != null && f.target.checked == w) {
                        if (i == last) return finish(GuideEnd.DONE, "'${f.target.label}' reads ${if (w) "on" else "off"}")
                        // This step is already right; the next control is on another page.
                        return show(i + 1, null, "'${f.target.label}' already set; next: '${want.steps[i + 1].labels.first()}'")
                    }
                    return show(i, f.target, "pointing at '${f.target.label}'")
                }
            }
        }
        // Nothing of ours on this page (a page in between, or a scroll): keep the words, drop the ring.
        return show(maxOf(shown, floor), null, "no step's control on this page")
    }

    fun tick(nowMs: Long): GuideNext =
        if (!over && nowMs > deadline) finish(GuideEnd.TIMED_OUT, "no change in ${limitMs / 1000} s") else GuideNext.Wait

    /** The overlay's Again: the step on screen now, said once more (with its ring, if it had one). */
    fun again(): GuideNext = if (over || shown < 0) GuideNext.Wait
        else GuideNext.Show(shown, lastTarget, want.steps[shown].say, true, "said again")

    /**
     * The overlay's Skip: leave this step and point at the next one (said at
     * once, its ring once it is found on a page). Skipping the last step ends
     * the guide as CANCELLED; it never counts as done.
     */
    fun skip(): GuideNext {
        if (over) return GuideNext.Wait
        val next = maxOf(shown, floor) + 1
        if (next > want.steps.lastIndex) return finish(GuideEnd.CANCELLED, "the person skipped the last step")
        floor = next
        return show(next, null, "the person skipped to step ${next + 1}")
    }

    fun cancel(): GuideNext = if (over) GuideNext.Wait else finish(GuideEnd.CANCELLED, "a new request or the service stopped")
}

/** The words of a [Tri] for a language tag ("en", "hi", "te"; anything else is English). */
fun Tri.pick(langTag: String): String = when (langTag.lowercase().take(2)) {
    "hi" -> hi
    "te" -> te
    else -> en
}
