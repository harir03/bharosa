package app.bharosa.core.access

/**
 * One tap the elder already said yes to, for example "turn on WhatsApp's
 * notifications": Bharosa opened the page, and this job finds the switch,
 * shows where it will press, checks the screen is unchanged, presses it once
 * and reads it back. It never retries a press and never presses anything
 * else. Pure logic; the service in app/access drives it with screen copies
 * and the clock.
 */
data class TapWant(
    /** Words on the page that prove it is the right one, e.g. the app's name "WhatsApp". */
    val mustShow: List<String>,
    /** Labels of the switch, in every language and maker wording we know. */
    val labels: List<String>,
    /** Words from RISKY that this one switch may still contain (none today). */
    val allowed: List<String> = emptyList(),
    /** The switch should end up on (true) or off (false). */
    val turnOn: Boolean = true,
    /** Only act in these apps (Settings). Empty means any app the guard allows. */
    val inPackages: Set<String> = SETTINGS_PACKAGES,
) {
    companion object {
        /** AOSP and the makers we know; vivo/OriginOS assumed com.android.settings until a phone shows otherwise. */
        val SETTINGS_PACKAGES = setOf("com.android.settings", "com.vivo.settings", "com.samsung.android.settings")
    }
}

enum class TapEnd(val readout: String, val done: Boolean) {
    TURNED("switch pressed and read back", true),
    ALREADY("switch was already set", true),
    NOT_CHANGED("switch pressed but did not change", false),
    PRESS_FAILED("Android did not accept the press", false),
    TOUCHED("stopped: the person touched the screen", false),
    SCREEN_CHANGED("stopped: the screen changed before the press", false),
    REFUSED("stopped: screen not allowed", false),
    MISSED("stopped: switch not found safely", false),
    TIMED_OUT("stopped: page did not show in time", false),
}

sealed class TapNext {
    /** Not the right page yet; wait for the next screen. */
    object Wait : TapNext()
    /** Draw the pointer on the switch now, then call beforePress after POINT_MS. */
    data class Point(val target: Target) : TapNext()
    /** Press this node once. */
    data class Press(val target: Target) : TapNext()
    /** Read the screen again after CHECK_MS and call afterPress. */
    object Check : TapNext()
    data class End(val end: TapEnd, val detail: String) : TapNext()
}

class TapJob(val want: TapWant, startMs: Long, private val limitMs: Long = LIMIT_MS) {
    companion object {
        /** How long to wait for the page to open. */
        const val LIMIT_MS = 8_000L
        /** How long the pointer shows before the press, so the elder sees where it lands. */
        const val POINT_MS = 900L
        /** Wait before reading the switch again. */
        const val CHECK_MS = 500L
    }

    private val deadline = startMs + limitMs
    private enum class Phase { LOOKING, POINTING, PRESSED, OVER }
    private var phase = Phase.LOOKING
    private var seen: Screen? = null
    private var target: Target? = null
    var end: TapEnd? = null; private set

    val over get() = phase == Phase.OVER

    private fun finish(e: TapEnd, detail: String): TapNext.End { phase = Phase.OVER; end = e; return TapNext.End(e, detail) }

    private fun rightPage(s: Screen): Boolean =
        (want.inPackages.isEmpty() || s.pkg in want.inPackages) &&
            want.mustShow.all { m -> s.nodes.any { it.visible && it.label.contains(m, ignoreCase = true) } }

    /** A new screen while looking. */
    fun onScreen(s: Screen, nowMs: Long): TapNext {
        if (phase != Phase.LOOKING) return TapNext.Wait
        if (nowMs > deadline) return finish(TapEnd.TIMED_OUT, "no page in ${limitMs} ms")
        // The guard comes before the page test, so a lock screen or an OTP pop-up stops the job at once.
        Guard.refuse(s)?.let { r ->
            return if (s.pkg == Guard.OWN_PACKAGE) TapNext.Wait else finish(TapEnd.REFUSED, r.readout)
        }
        if (!rightPage(s)) return TapNext.Wait
        return when (val f = Finder.find(s, want.labels, want.allowed)) {
            is Found.Refused -> finish(TapEnd.REFUSED, f.why.readout)
            is Found.Missed -> if (f.why == Miss.NOT_FOUND) TapNext.Wait else finish(TapEnd.MISSED, f.why.readout)
            is Found.Hit -> {
                if (f.target.checked == want.turnOn) return finish(TapEnd.ALREADY, "'${f.target.label}' already ${onOff(want.turnOn)}")
                seen = s; target = f.target; phase = Phase.POINTING
                TapNext.Point(f.target)
            }
        }
    }

    /** Called when the timer runs out (no screen came). */
    fun tick(nowMs: Long): TapNext =
        if (phase == Phase.LOOKING && nowMs > deadline) finish(TapEnd.TIMED_OUT, "no page in ${limitMs} ms") else TapNext.Wait

    /** After the pointer showed: press only if nothing moved. */
    fun beforePress(now: Screen): TapNext {
        if (phase != Phase.POINTING) return TapNext.Wait
        val t = target!!
        if (!Finder.sameScreen(seen!!, t, now, want.labels, want.allowed)) return finish(TapEnd.SCREEN_CHANGED, "'${t.label}' moved or a new window came")
        phase = Phase.PRESSED
        return TapNext.Press(t)
    }

    fun pressed(accepted: Boolean): TapNext =
        if (phase != Phase.PRESSED) TapNext.Wait
        else if (!accepted) finish(TapEnd.PRESS_FAILED, "ACTION_CLICK returned false")
        else TapNext.Check

    /** Read back; never press again, whatever it says. */
    fun afterPress(now: Screen): TapNext {
        if (phase != Phase.PRESSED) return TapNext.Wait
        val t = target!!
        val again = Finder.find(now, want.labels, want.allowed) as? Found.Hit
        val state = again?.target?.checked
        return if (state == want.turnOn) finish(TapEnd.TURNED, "'${t.label}' now ${onOff(want.turnOn)}")
        else finish(TapEnd.NOT_CHANGED, "'${t.label}' reads " + (state?.let(::onOff) ?: "unknown"))
    }

    /** The elder touched the screen: stop at once, whatever the phase (reference app A stops on TYPE_TOUCH_INTERACTION_START). */
    fun touched(): TapNext = if (phase == Phase.OVER || phase == Phase.PRESSED) TapNext.Wait else finish(TapEnd.TOUCHED, "touch during the fix")

    private fun onOff(b: Boolean) = if (b) "on" else "off"
}
