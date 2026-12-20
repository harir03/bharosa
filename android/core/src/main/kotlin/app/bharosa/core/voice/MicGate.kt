package app.bharosa.core.voice

/**
 * Whether one of Bharosa's microphones is listening right now (for a request,
 * for a yes or no, or for "Do it" in a step task). While it is, Bharosa says
 * nothing that came from someone else: a message read aloud ("Ravi says: yes,
 * do it") or a shared text would be heard by that same microphone and could
 * count as the person's own yes (security review, 20 Dec).
 *
 * Each listener [open]s with its own key and [close]s it; a listener that never
 * closes (a recognizer that died) stops counting after [MAX_OPEN_MS], longer
 * than any one listen (core ListenLimits caps them at about 10 s). Thread-safe;
 * the clock is passed in so this stays testable.
 */
class MicGate(private val maxOpenMs: Long = MAX_OPEN_MS) {
    private val open = HashMap<String, Long>()

    @Synchronized fun open(key: String, nowMs: Long) { open[key] = nowMs }

    @Synchronized fun close(key: String) { open.remove(key) }

    /** True while any listener opened in the last [maxOpenMs] is still open. */
    @Synchronized fun listening(nowMs: Long): Boolean {
        open.entries.removeAll { nowMs - it.value >= maxOpenMs || nowMs < it.value - maxOpenMs }
        return open.isNotEmpty()
    }

    companion object {
        const val MAX_OPEN_MS = 20_000L
        /** The app's one gate (app/voice, app/notify, app/access share it in one process). */
        val shared = MicGate()
    }
}
