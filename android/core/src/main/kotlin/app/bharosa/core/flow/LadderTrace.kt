package app.bharosa.core.flow

import app.bharosa.core.Ladder
import app.bharosa.core.Matcher
import app.bharosa.core.Rung

/**
 * The ladder's per-rung trace as one readout line, for example
 * "Ladder: 1 on-device model: not in this build · 2 embedding picker: not in this build · 3 keyword matcher: answered (0.3 ms)".
 * Rungs after the one that answered were not tried and are left out; rung 4
 * (the big-button list) is listed only when nothing answered.
 */
object LadderTrace {
    fun choose(ladder: Ladder, text: String, hot: Boolean): Chosen {
        val res = ladder.run(text, hot, all = true)
        // A sentence that only says what NOT to do ("don't turn on the torch") is a refusal, not a miss:
        // the flow then says "Okay, I won't change anything" instead of showing the big buttons.
        val refused = res.picks.isEmpty() && Matcher.refused(text)
        return Chosen(res.picks, line(ladder, res, hot), refused)
    }

    fun line(ladder: Ladder, res: Ladder.Result, hot: Boolean): String {
        val built = ladder.pickers.map { it.rung }.toSet()
        val last = res.pick?.rung?.step ?: Rung.BUTTONS.step
        val rungs = Rung.entries.filter { it.step <= last }.map { rung ->
            val tries = res.attempts.filter { it.rung == rung }
            val what = when {
                rung == Rung.BUTTONS -> "shown"
                tries.isEmpty() && rung !in built -> "not in this build"
                tries.isEmpty() -> "not tried"
                else -> tries.joinToString(", ") { a ->
                    when (a.outcome) {
                        Ladder.Outcome.ANSWERED -> "answered (${Readout.millis(a.ms)})"
                        Ladder.Outcome.NO_ANSWER -> "no answer (${Readout.millis(a.ms)})"
                        Ladder.Outcome.SKIPPED_HOT -> "skipped, phone hot"
                        Ladder.Outcome.FAILED -> "failed: ${a.note ?: "error"} (${Readout.millis(a.ms)})"
                    }
                }
            }
            "${rung.step} ${rung.label}: $what"
        }
        return (if (hot) "Ladder (phone hot, heavy rungs skipped): " else "Ladder: ") + rungs.joinToString(" · ")
    }
}
