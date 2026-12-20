package app.bharosa.core.flow

import app.bharosa.core.Confirm
import app.bharosa.core.Ladder
import app.bharosa.core.Pick
import app.bharosa.core.RecipeId
import app.bharosa.core.Rung
import app.bharosa.core.Stage
import app.bharosa.core.Step

/*
 * The request flow, as pure Kotlin so it runs and is tested on any JVM:
 *
 *   heard text → pick → detect → (fault and needsYes: ask, wait for a yes) → fix → verify → speak
 *
 * Rules the tests in core/src/test/.../flow hold it to:
 * - "No", unclear, a dropped request and a crash never reach fix.
 * - A detect with no fault only says so.
 * - Every recipe needs a yes (Risk.needsYes, review B8). Torch, volume up and
 *   route ask a question that names the result (DoAsk.question); a port whose
 *   needsYes says false (tests only) still goes from detect straight to fix.
 * - Every stage emits a Step with its duration; every request ends with one
 *   INFO step "Total: <ending>" carrying the whole request's time, and one
 *   FlowPort.finished(Summary).
 * - A compound request ("alarm at 8 every night and add my eye doctor on
 *   Friday", deck slide 9) runs its parts one after another, each with its
 *   own detect, ask, fix and verify, then one line reads every part back.
 * - "Undo" (वापस करो, వెనక్కి, or the Undo button) puts back what the last
 *   request that ran a fix changed, through each recipe's undo(). Spoken
 *   undo asks a yes first, through the same yes gate as a fix (review B1),
 *   because undo puts the faulty state back; the Undo button is one tap,
 *   unless the change is more than 30 minutes old: then it asks too.
 * - A yes question waits at most 90 s (ASK_LIMIT_MS, on the port's clocks).
 *   Then it ends as UNCLEAR with nothing changed, Yes/No hidden, and a late
 *   tap or "haan" is ignored (review N1).
 * - A fix that left a Settings page open is verified again when Bharosa
 *   comes back to the front ([left] then [back]).
 *
 * The Android side (MainActivity) implements FlowPort. Text-to-speech and
 * speech recognition are callbacks there, so the flow is written as a chain
 * of callbacks, not as blocking calls. It is not thread-safe: call it, and
 * call its callbacks, on one thread (the main thread on Android).
 */

/** The three languages of version one. The app resolves one by its language tag. */
data class Words(val en: String, val hi: String, val te: String) {
    fun get(langTag: String): String = when (langTag.lowercase().take(2)) {
        "hi" -> hi
        "te" -> te
        else -> en
    }
    fun isBlank() = en.isBlank() && hi.isBlank() && te.isBlank()
}

/** What a recipe's detect (or verify) read. `fault` true means something is wrong, or a Do task is still to do. */
data class Found(val fault: Boolean, val readout: List<String>, val say: Words)

/** What a recipe's fix did. `opened` means a Settings page is now on screen for the person to finish. */
data class Did(val done: Boolean, val readout: String, val say: Words, val opened: Boolean = false)

/** How the person answered "shall I?". The flow decides what it means. */
sealed interface Reply {
    /**
     * What the recognizer heard (null when it heard nothing), or what the
     * person typed in the request box while Bharosa was asking ([source]
     * "typed"). Read with Confirm.read, so a typed "yes" counts like a spoken one.
     */
    data class Spoken(val text: String?, val source: String = "voice") : Reply
    /** The on-screen Yes or No button. */
    data class Tapped(val answer: Confirm.Answer) : Reply
}

/** How a request ended. Only FIXED, DONE, OPENED_PAGE, NOT_DONE and VERIFY_FAILED ran a fix. */
enum class Ending {
    FIXED,          // Fix recipe changed the phone and the read-back passed
    DONE,           // Do recipe carried out its task
    NO_FAULT,       // detect found nothing wrong; nothing changed
    DECLINED,       // the person said no
    UNCLEAR,        // the answer was neither yes nor no; nothing changed
    NO_MATCH,       // nothing understood: big-button list shown
    NOT_HEARD,      // empty speech or text
    OPENED_PAGE,    // a Settings page is open for the person to finish
    NOT_DONE,       // fix ran but reported it could not do it
    VERIFY_FAILED,  // fix ran, but the read-back still shows the fault
    ERROR,          // a recipe or the picker threw
    CANCELLED,      // a new request came in before this one finished
    MIXED,          // a compound request whose parts ended differently (see Summary.parts)
    UNDONE,         // undo put the last change back
    CANNOT_UNDO,    // nothing to undo, the recipe cannot undo, or the undo was refused
    ANSWERED,       // no recipe fit; Bharosa answered in words (FreeAnswer) and changed nothing
}

/** One part of a request: one recipe run with its own ending. A single request has one part. */
data class Part(val pick: Pick, val ending: Ending, val fixRan: Boolean)

/** One finished request, for the readout header and the meter. */
data class Summary(
    val request: Int,
    val heard: String,
    val pick: Pick?,
    val ending: Ending,
    val totalMs: Double,
    /** Part of totalMs spent waiting for the person's yes or no. */
    val waitedMs: Double,
    val steps: List<Step>,
    /** Each recipe the request ran, in order; one entry for a single request, none when nothing was picked. */
    val parts: List<Part> = emptyList(),
)

/** Everything the flow needs from the phone. MainActivity implements it; tests use a fake. */
interface FlowPort {
    /** "te-IN", "hi-IN" or "en-IN". */
    fun langTag(): String
    /** Wall clock, for Step.atMillis. */
    fun wallMillis(): Long
    /** Monotonic clock, for durations. */
    fun monoNanos(): Long

    fun needsYes(id: RecipeId): Boolean
    fun detect(id: RecipeId, slots: Map<String, String>): Found
    fun fix(id: RecipeId, slots: Map<String, String>): Did
    /** Reads the state again after a fix. Null when the recipe has no read-back (most Do intents). */
    fun verify(id: RecipeId, slots: Map<String, String>): Found?
    /** Puts back what the recipe's last fix changed. Null when the recipe cannot undo. */
    fun undo(id: RecipeId): Did? = null
    /** How long to wait after a fix before verify, for a recipe whose change lands a moment later (the clock app). */
    fun verifyDelayMs(id: RecipeId): Long = 0
    /**
     * The one detail this request lacks and Bharosa should ask for alone
     * (app.bharosa.core.fix.FollowUp.of). Null skips the follow-up; the phone's
     * port answers with FollowUp.of.
     */
    fun missing(id: RecipeId, slots: Map<String, String>): app.bharosa.core.fix.Missing? = null
    /** Calls [then] after [ms] on the flow's thread, without blocking it. */
    fun later(ms: Long, then: () -> Unit) = then()
    /**
     * A short answer in words for a request no recipe fits ([FreeAnswer]): the
     * phone's port returns Gemma's checked "reply" for [heard], or null when the
     * model is off, gave none, or the answer was refused. Default null.
     */
    fun freeAnswer(heard: String): String? = null
    /**
     * Bharosa's network calls so far (the cloud AI's requests, [NetCalls]),
     * written on every Step as `cloudCalls`. Tests may give their own count.
     */
    fun cloudCalls(): Int = NetCalls.total

    /** Speaks, then calls [then] once speech is over (or at once if it cannot speak). */
    fun say(text: String, then: () -> Unit)
    /** Shows Yes/No and listens; calls [then] once with the reply. */
    fun askYes(then: (Reply) -> Unit)
    /** A pending ask was dropped: hide Yes/No and stop listening. */
    fun stopAsking()
    /** Ladder rung 4: bring the big-button list into view. */
    fun showButtons()

    /** A request began (sample battery and heat here). */
    fun started(request: Int)
    fun step(step: Step)
    fun finished(summary: Summary)
}

/**
 * What the picker step chose: the requests heard, in spoken order, and the ladder's trace for the readout (null without a ladder).
 * [refused] is true when the sentence only says what NOT to do ("don't turn on the torch") and so [picks]
 * is empty on purpose: the flow then says "Okay, I won't change anything" instead of the big-button list.
 * [LadderTrace.choose] sets it from [app.bharosa.core.Matcher.refused].
 */
data class Chosen(val picks: List<Pick>, val trace: String? = null, val refused: Boolean = false)

class Flow internal constructor(
    private val port: FlowPort,
    private val choose: (String) -> Chosen,
    @Suppress("UNUSED_PARAMETER") marker: Unit,
) {
    /** One request per sentence from any picker (tests, MatcherPicker::pick). Unchanged single-request path. */
    constructor(port: FlowPort, pick: (String) -> Pick?) : this(port, { t: String -> Chosen(listOfNotNull(pick(t))) }, Unit)

    /**
     * The fallback ladder: every request heard in the sentence (Ladder.run with
     * all = true), rungs in Ladder.hotSkips skipped while [hot] says so, and the
     * per-rung trace added to the PICKED step.
     */
    constructor(port: FlowPort, ladder: Ladder, hot: () -> Boolean = { false }) :
        this(port, { t: String -> LadderTrace.choose(ladder, t, hot()) }, Unit)

    private var count = 0
    private var current: Req? = null
    /** The parts whose fix ran in the last request that ran one; what "undo" puts back. */
    private var undoable: List<Pick> = emptyList()
    /** When [undoable] was saved, on both clocks (see [olderThan]). */
    private var undoableMono = 0L
    private var undoableWall = 0L
    /** Fixes that left a Settings page open, read back when Bharosa is in front again. */
    private val pages = mutableListOf<PageWait>()

    private class PageWait(val request: Int, val pick: Pick, var armed: Boolean = false)

    private inner class Req(val n: Int, val heard: String, val t0: Long) {
        val steps = mutableListOf<Step>()
        /** The part running now. */
        var pick: Pick? = null
        var first: Pick? = null
        var asking = false
        var waitedNanos = 0L
        /** Parts still to run, and how many the request has in all. */
        val queue = ArrayDeque<Pick>()
        var size = 1
        val parts = mutableListOf<Part>()
        /** What was last spoken for each finished part, for the final read-back. */
        val partSays = mutableListOf<Words>()
        var said: Words? = null
        var fixRan = false
        val ranFix = mutableListOf<Pick>()
        /** Recipes already asked for a missing detail in this request ([FollowUp]); asked once each. */
        val askedMissing = mutableSetOf<RecipeId>()
    }

    /** True from heard/tapped until the request's Total step. */
    val busy: Boolean get() = current != null

    /** Milliseconds since the current request began, for a live timer; null when idle. */
    fun elapsedMs(): Double? = current?.let { ms(it.t0) }

    /** True when there is a change that "undo" would put back. */
    val canUndo: Boolean get() = undoable.isNotEmpty()

    /**
     * Text from the recognizer or the typed box. [listenMs] is the time the ear
     * took, when known; [detail] (the recognizer's timing line) is added to the HEARD step.
     */
    fun heard(text: String?, source: String = "voice", listenMs: Double? = null, detail: String? = null) {
        val r = begin(text?.trim().orEmpty())
        val tail = detail?.let { " · $it" } ?: ""
        if (r.heard.isEmpty()) {
            record(r, Stage.HEARD, "Heard ($source): nothing$tail", listenMs)
            port.showButtons()
            speak(r, NOT_HEARD) { end(r, Ending.NOT_HEARD) }
            return
        }
        record(r, Stage.HEARD, "Heard ($source): \"${r.heard}\"$tail", listenMs)
        if (UndoWords.isUndo(r.heard)) { askUndo(r); return }
        val t = port.monoNanos()
        val chosen = try {
            choose(r.heard)
        } catch (e: Exception) {
            record(r, Stage.ERROR, "Picker threw ${e.javaClass.simpleName}: ${e.message}", ms(t))
            Chosen(emptyList())
        }
        val trace = chosen.trace?.let { ". $it" } ?: ""
        val picks = chosen.picks
        if (picks.isEmpty() && chosen.refused) {
            record(r, Stage.PICKED, "Picked: nothing; the request says not to do it, so nothing is changed$trace", ms(t))
            speak(r, SAID_NO) { end(r, Ending.DECLINED) }
            return
        }
        if (picks.isEmpty()) {
            if (answerInWords(r, trace, t)) return
            record(r, Stage.PICKED, "Picked: nothing; showing the big-button list (rung ${Rung.BUTTONS.step})$trace", ms(t))
            port.showButtons()
            speak(r, NOT_UNDERSTOOD) { end(r, Ending.NO_MATCH) }
            return
        }
        if (picks.size == 1) {
            record(r, Stage.PICKED, describe(picks[0]) + trace, ms(t))
            run(r, picks[0])
            return
        }
        record(r, Stage.PICKED, "Picked ${picks.size} requests: " + picks.joinToString(" + ") { it.recipe.name } + trace, ms(t))
        r.size = picks.size
        r.queue.addAll(picks.drop(1))
        startPart(r, picks[0])
    }

    /**
     * No recipe fits: money or code questions get a fixed safe line, "what can
     * you do?" gets the list, and anything else gets the model's checked answer.
     * False when there is nothing to say, so the big-button list shows as before.
     */
    private fun answerInWords(r: Req, trace: String, t: Long): Boolean {
        val (why, words) = when {
            FreeAnswer.aboutMoneyOrCodes(r.heard) -> "money, a bank or a code: Bharosa does not help with these" to FreeAnswer.MONEY_LINE
            FreeAnswer.asksWhatCanYouDo(r.heard) -> "asked what Bharosa can do" to FreeAnswer.CAN_DO
            else -> {
                val a = try { port.freeAnswer(r.heard) } catch (e: Exception) { null }
                if (a == null) return false
                "${app.bharosa.core.model.ModelLabel.now} answered in words" to FreeAnswer.words(a)
            }
        }
        record(r, Stage.PICKED, "Picked: no task fits; $why$trace", ms(t))
        record(r, Stage.INFO, "Answered in words; nothing on the phone changed", null)
        speak(r, words) { end(r, Ending.ANSWERED) }
        return true
    }

    /** A tap on the big-button list (ladder rung 4). */
    fun tapped(id: RecipeId, slots: Map<String, String> = emptyMap()) {
        val r = begin("[tap] $id")
        record(r, Stage.HEARD, "Tapped: $id", null)
        val p = Pick(id, slots, Rung.BUTTONS, 1.0, listOf("big-button list"))
        record(r, Stage.PICKED, describe(p), 0.0)
        run(r, p)
    }

    /**
     * The on-screen Undo button: one tap puts the last change back, unless that
     * change is more than [UNDO_ASK_AFTER_MS] old (review should-fix 5): then it
     * asks a yes first, as spoken undo does, because the phone may have changed since.
     */
    fun undo(source: String = "tap") {
        val r = begin("[undo]")
        record(r, Stage.HEARD, "Undo ($source)", null)
        if (undoable.isNotEmpty() && undoIsOld()) { askUndo(r); return }
        undoLast(r)
    }

    /** A line from the phone side (recognizer, speech engine). Kept with the current request if there is one. */
    fun note(text: String) {
        val r = current
        if (r != null) record(r, Stage.INFO, text, null)
        else port.step(Step(port.wallMillis(), Stage.INFO, text, null, port.langTag(), port.cloudCalls()))
    }

    /**
     * "Stop" (core/voice/StopWords, the app's StopBus, 20 Dec): end the request
     * now, whatever it waits for. A pending question is dropped with no answer,
     * so nothing more changes; speech still in flight finds the request gone and
     * goes no further. A change already made stays, and Undo still puts it back.
     * False when nothing was running.
     */
    fun stop(source: String = "voice"): Boolean {
        val r = current ?: return false
        if (r.asking) { r.asking = false; port.stopAsking() }
        record(r, Stage.INFO, "Stopped ($source): nothing more was changed", null)
        end(r, Ending.CANCELLED)
        return true
    }

    /** Bharosa went to the background (Activity.onPause). Settings pages opened before now wait for the person. */
    fun left() {
        pages.forEach { it.armed = true }
    }

    /**
     * Bharosa is in front again (Activity.onResume): read back each recipe
     * whose fix left a Settings page open, and log one VERIFY step for it.
     * Nothing is spoken and nothing is changed. Each page is read back once.
     */
    fun back() {
        val due = pages.filter { it.armed }
        if (due.isEmpty()) return
        pages.removeAll(due)
        for (w in due) {
            val t = port.monoNanos()
            val head = "After return to Bharosa (request ${w.request}, ${w.pick.recipe}): "
            val (stage, line) = try {
                val v = port.verify(w.pick.recipe, w.pick.slots)
                Stage.VERIFY to (if (v == null) "no read-back for this task" else verdict(v))
            } catch (e: Exception) {
                Stage.ERROR to "verify threw ${e.javaClass.simpleName}: ${e.message}"
            }
            val r = current
            if (r != null && r.n == w.request) record(r, stage, head + line, ms(t))
            else port.step(Step(port.wallMillis(), stage, head + line, ms(t), port.langTag(), port.cloudCalls()))
        }
    }

    // ---- stages -----------------------------------------------------------

    private fun startPart(r: Req, p: Pick) {
        record(r, Stage.INFO, "Part ${r.parts.size + 1} of ${r.size}: " + describe(p).removePrefix("Picked: "), null)
        run(r, p)
    }

    private fun run(r: Req, p: Pick) {
        r.pick = p
        if (r.first == null) r.first = p
        if (p.recipe !in r.askedMissing) {
            val m = try { port.missing(p.recipe, p.slots) } catch (e: Exception) { null }
            if (m != null) { followUp(r, p, m); return }
        }
        r.fixRan = false
        r.said = null
        val t = port.monoNanos()
        val found = try {
            port.detect(p.recipe, p.slots)
        } catch (e: Exception) {
            crash(r, "detect", e, t, DETECT_CRASHED); return
        }
        record(r, Stage.DETECT, readout(found.readout) + if (found.fault) " → fault" else " → no fault", ms(t))
        if (!found.fault) {
            speak(r, found.say) { partEnd(r, Ending.NO_FAULT) }
            return
        }
        if (!port.needsYes(p.recipe)) {
            speak(r, found.say) { fix(r, p) }
            return
        }
        speak(r, question(p) ?: if (found.say.isBlank()) SHALL_I else found.say) { ask(r, p) }
    }

    /**
     * Asks only for the missing detail ([FollowUp]), listens once, and runs the
     * part again with the detail added. Nothing changes here: the yes question
     * still comes after, with the full read-back. "No" ends the part; silence
     * or an answer with no time goes on as before the follow-up existed.
     */
    private fun followUp(r: Req, p: Pick, m: app.bharosa.core.fix.Missing) {
        r.askedMissing += p.recipe
        record(r, Stage.INFO, m.readout, null)
        val q = Words(m.question.en, m.question.hi, m.question.te)
        speak(r, q) {
            val t = port.monoNanos()
            val w = port.wallMillis()
            r.asking = true
            var closed = false
            fun close(note: String) {
                closed = true
                r.asking = false
                port.stopAsking()
                r.waitedNanos += port.monoNanos() - t
                record(r, Stage.ASK, "Waited for the missing ${m.slot}", ms(t))
                record(r, Stage.ANSWER, note, null)
            }
            port.askYes(once { reply ->
                if (closed || current !== r || r.pick !== p) return@once
                if (olderThan(t, w, ASK_LIMIT_MS)) {
                    close("UNCLEAR (no answer within ${ASK_LIMIT_MS / 1000} s; a late answer was ignored)")
                    speak(r, ASK_RAN_OUT) { partEnd(r, Ending.UNCLEAR) }
                    return@once
                }
                val text = (reply as? Reply.Spoken)?.text.orEmpty()
                val filled = if (reply is Reply.Spoken) app.bharosa.core.fix.FollowUp.fill(p.recipe, p.slots, text) else null
                val said = when (reply) {
                    is Reply.Spoken -> if (text.isBlank()) "${reply.source}, nothing heard" else "${reply.source} \"$text\""
                    is Reply.Tapped -> "tap ${reply.answer}"
                }
                when {
                    filled != null -> {
                        close("Missing ${m.slot} given ($said): ${filled["hour"]}:${filled["minute"]?.padStart(2, '0')}")
                        run(r, p.copy(slots = filled))
                    }
                    (reply is Reply.Tapped && reply.answer == Confirm.Answer.NO) ||
                        (reply is Reply.Spoken && Confirm.read(text) == Confirm.Answer.NO) -> {
                        close("NO ($said)")
                        speak(r, SAID_NO) { partEnd(r, Ending.DECLINED) }
                    }
                    else -> {
                        close("No ${m.slot} in the answer ($said); going on without it")
                        val nc = app.bharosa.core.fix.FollowUp.NOT_CAUGHT
                        speak(r, Words(nc.en, nc.hi, nc.te)) { run(r, p) }
                    }
                }
            })
            port.later(ASK_LIMIT_MS) {
                if (!closed && current === r && r.pick === p && olderThan(t, w, ASK_LIMIT_MS)) {
                    close("UNCLEAR (no answer within ${ASK_LIMIT_MS / 1000} s)")
                    speak(r, ASK_RAN_OUT) { partEnd(r, Ending.UNCLEAR) }
                }
            }
        }
    }

    private fun ask(r: Req, p: Pick) = gate(r, { r.pick === p }) { fix(r, p) }

    /**
     * The yes gate: shows Yes/No and listens, then runs [onYes] only on a
     * spoken or tapped YES. NO and UNCLEAR end the part (or the request) with
     * nothing changed. A reply that arrives after the request was dropped,
     * or after [still] turns false, is ignored.
     */
    private fun gate(r: Req, still: () -> Boolean, onYes: () -> Unit) {
        val t = port.monoNanos()
        val w = port.wallMillis()
        r.asking = true
        // Closed once this ask is answered or has run out, so neither path can act twice.
        var closed = false
        fun runOut(late: Reply?) {
            closed = true
            r.asking = false
            port.stopAsking()
            r.waitedNanos += port.monoNanos() - t
            record(r, Stage.ASK, "Waited for a yes", ms(t))
            val lateNote = when (late) {
                null -> ""
                is Reply.Spoken -> "; a late ${late.source} answer was ignored"
                is Reply.Tapped -> "; a late tap was ignored"
            }
            record(r, Stage.ANSWER, "UNCLEAR (no answer within ${ASK_LIMIT_MS / 1000} s$lateNote)", null)
            if (r.queue.isNotEmpty()) {
                record(r, Stage.INFO, "Not asked: ${r.queue.size} later part(s) (" + r.queue.joinToString(" + ") { it.recipe.name } +
                    "), as nobody answered", null)
                r.queue.clear()
            }
            speak(r, ASK_RAN_OUT) { partEnd(r, Ending.UNCLEAR) }
        }
        port.askYes(once { reply ->
            if (closed || current !== r || !still()) return@once
            // A Yes tapped long after the question (someone else, a phone that changed since) never acts (review N1).
            if (olderThan(t, w, ASK_LIMIT_MS)) { runOut(reply); return@once }
            closed = true
            r.asking = false
            r.waitedNanos += port.monoNanos() - t
            record(r, Stage.ASK, "Waited for a yes", ms(t))
            val answer = when (reply) {
                is Reply.Spoken -> Confirm.read(reply.text.orEmpty())
                is Reply.Tapped -> reply.answer
            }
            val how = when (reply) {
                is Reply.Spoken -> if (reply.text.isNullOrBlank()) "${reply.source}, nothing heard" else "${reply.source} \"${reply.text}\""
                is Reply.Tapped -> "tap"
            }
            record(r, Stage.ANSWER, "$answer ($how)", null)
            when (answer) {
                Confirm.Answer.YES -> onYes()
                Confirm.Answer.NO -> speak(r, SAID_NO) { partEnd(r, Ending.DECLINED) }
                Confirm.Answer.UNCLEAR -> speak(r, SAID_UNCLEAR) { partEnd(r, Ending.UNCLEAR) }
            }
        })
        // Silence: end the ask once the time is up. On a port whose later() runs at once
        // (the default), the time is not up yet, and only the check above guards a late reply.
        port.later(ASK_LIMIT_MS) {
            if (!closed && current === r && still() && olderThan(t, w, ASK_LIMIT_MS)) runOut(null)
        }
    }

    /**
     * True when at least [limitMs] has passed since ([mono0], [wall0]) on either clock.
     * The monotonic clock can stop while the phone sleeps; the wall clock can jump.
     * Either one passing the limit counts, so a doubt ends the ask (the safe side).
     */
    private fun olderThan(mono0: Long, wall0: Long, limitMs: Long): Boolean =
        port.monoNanos() - mono0 >= limitMs * 1_000_000 || port.wallMillis() - wall0 >= limitMs

    private fun undoIsOld() = olderThan(undoableMono, undoableWall, UNDO_ASK_AFTER_MS)

    private fun fix(r: Req, p: Pick) {
        val t = port.monoNanos()
        r.fixRan = true
        r.ranFix += p
        val did = try {
            port.fix(p.recipe, p.slots)
        } catch (e: Exception) {
            crash(r, "fix", e, t, FIX_CRASHED); return
        }
        val head = when {
            did.done -> "Done: "
            did.opened -> "Opened page: "
            else -> "Not done: "
        }
        record(r, Stage.FIX, head + did.readout, ms(t))
        when {
            !did.done && did.opened -> {
                pages.removeAll { it.pick.recipe == p.recipe }
                pages += PageWait(r.n, p)
                record(r, Stage.VERIFY, "Skipped for now: a Settings page is open for the person to finish; read back when Bharosa is in front again", null)
                speak(r, did.say) { partEnd(r, Ending.OPENED_PAGE) }
            }
            !did.done -> {
                record(r, Stage.VERIFY, "Skipped: the fix reported it could not do it", null)
                speak(r, did.say) { partEnd(r, Ending.NOT_DONE) }
            }
            else -> {
                val wait = port.verifyDelayMs(p.recipe)
                if (wait > 0) port.later(wait) { if (current === r && r.pick === p) verify(r, p, did, wait) }
                else verify(r, p, did, 0)
            }
        }
    }

    private fun verify(r: Req, p: Pick, did: Did, waitedMs: Long) {
        val ok = if (p.recipe.kind == RecipeId.Kind.DO) Ending.DONE else Ending.FIXED
        val pre = if (waitedMs > 0) "(after a $waitedMs ms wait) " else ""
        val t = port.monoNanos()
        val v = try {
            port.verify(p.recipe, p.slots)
        } catch (e: Exception) {
            crash(r, "verify", e, t, VERIFY_CRASHED); return
        }
        when {
            v == null -> {
                record(r, Stage.VERIFY, pre + "No read-back for this task; the fix reported done", ms(t))
                speak(r, did.say) { partEnd(r, ok) }
            }
            cannotRead(v) -> {
                // The fix reported done and the read-back can neither confirm nor deny it: say what verify says.
                record(r, Stage.VERIFY, pre + verdict(v), ms(t))
                speak(r, if (v.say.isBlank()) did.say else v.say) { partEnd(r, ok) }
            }
            !v.fault -> {
                record(r, Stage.VERIFY, pre + verdict(v), ms(t))
                speak(r, did.say) { partEnd(r, ok) }
            }
            else -> {
                record(r, Stage.VERIFY, pre + verdict(v), ms(t))
                speak(r, VERIFY_FAILED) { partEnd(r, Ending.VERIFY_FAILED) }
            }
        }
    }

    /**
     * Torch, volume up and route: the flow's own question that names the
     * result ([DoAsk.question]), whatever their detect says (the app's detect
     * for these says nothing, or says "Opening the way…", which is not a question).
     */
    private fun question(p: Pick): Words? =
        app.bharosa.core.fix.DoAsk.question(p.recipe, p.slots)?.let { Words(it.en, it.hi, it.te) }

    private fun crash(r: Req, where: String, e: Exception, t: Long, line: Words) {
        record(r, Stage.ERROR, "$where threw ${e.javaClass.simpleName}: ${e.message}", ms(t))
        speak(r, line) { partEnd(r, Ending.ERROR) }
    }

    /** One part is over: run the next, or read every part back, or end a single request. */
    private fun partEnd(r: Req, ending: Ending) {
        if (current !== r) return
        val p = r.pick ?: return end(r, ending)
        r.parts += Part(p, ending, r.fixRan)
        r.partSays += r.said ?: Words("", "", "")
        val next = r.queue.removeFirstOrNull()
        when {
            next != null -> startPart(r, next)
            r.parts.size > 1 -> {
                record(r, Stage.INFO, "Read back: " + r.parts.joinToString(", ") { "${it.pick.recipe} ${it.ending}" }, null)
                speak(r, Parts.readBack(r.parts, r.partSays)) { end(r, Parts.overall(r.parts.map { it.ending })) }
            }
            else -> end(r, ending)
        }
    }

    // ---- undo -------------------------------------------------------------

    /** Spoken undo: say what would be put back and wait for a yes, as for a fix. */
    private fun askUndo(r: Req) {
        val targets = undoable
        if (targets.isEmpty()) {
            record(r, Stage.UNDO, "Nothing to undo: no fix has run since the app started, or it was already put back", null)
            speak(r, NOTHING_TO_UNDO) { end(r, Ending.CANNOT_UNDO) }
            return
        }
        val old = undoIsOld()
        val who = if (r.heard == "[undo]") "Undo button" else "Spoken undo"
        val why = if (old) " (the change is more than ${UNDO_ASK_AFTER_MS / 60_000} minutes old)" else ""
        record(r, Stage.UNDO, "$who of " + targets.joinToString(" + ") { it.recipe.name } + ": asking for a yes first$why", null)
        speak(r, undoQuestion(targets.map { it.recipe }, old)) { gate(r, { true }) { undoLast(r) } }
    }

    private fun undoLast(r: Req) {
        val targets = undoable.reversed()
        undoable = emptyList()
        if (targets.isEmpty()) {
            record(r, Stage.UNDO, "Nothing to undo: no fix has run since the app started, or it was already put back", null)
            speak(r, NOTHING_TO_UNDO) { end(r, Ending.CANNOT_UNDO) }
            return
        }
        undoNext(r, ArrayDeque(targets), mutableListOf())
    }

    private fun undoNext(r: Req, queue: ArrayDeque<Pick>, endings: MutableList<Ending>) {
        if (current !== r) return
        val p = queue.removeFirstOrNull() ?: return end(r, Parts.overall(endings))
        val t = port.monoNanos()
        val did = try {
            port.undo(p.recipe)
        } catch (e: Exception) {
            record(r, Stage.ERROR, "undo ${p.recipe} threw ${e.javaClass.simpleName}: ${e.message}", ms(t))
            endings += Ending.CANNOT_UNDO
            speak(r, UNDO_CRASHED) { undoNext(r, queue, endings) }
            return
        }
        val (ending, line, say) = when {
            did == null -> Triple(Ending.CANNOT_UNDO, "this task has no undo", CANNOT_UNDO_THIS)
            did.done -> Triple(Ending.UNDONE, "Done: " + did.readout, did.say)
            did.opened -> Triple(Ending.OPENED_PAGE, "Opened page: " + did.readout, did.say)
            else -> Triple(Ending.CANNOT_UNDO, "Not done: " + did.readout, did.say)
        }
        record(r, Stage.UNDO, "${p.recipe}: $line", ms(t))
        endings += ending
        speak(r, say) { undoNext(r, queue, endings) }
    }

    // ---- plumbing ---------------------------------------------------------

    private fun begin(heard: String): Req {
        current?.let { old ->
            if (old.asking) { old.asking = false; port.stopAsking() }
            record(old, Stage.INFO, "Dropped: a new request came in; nothing more was changed", null)
            end(old, Ending.CANCELLED)
        }
        val r = Req(++count, heard, port.monoNanos())
        current = r
        port.started(r.n)
        return r
    }

    private fun speak(r: Req, words: Words, then: () -> Unit) {
        val text = words.get(port.langTag())
        if (text.isBlank()) { then(); return }
        r.said = words
        val t = port.monoNanos()
        var used = false
        port.say(text) {
            if (used || current !== r) return@say
            used = true
            record(r, Stage.SPEAK, text, ms(t))
            then()
        }
    }

    private fun end(r: Req, ending: Ending) {
        if (current !== r) return
        if (r.ranFix.isNotEmpty()) {
            undoable = r.ranFix.toList()
            undoableMono = port.monoNanos()
            undoableWall = port.wallMillis()
        }
        val total = ms(r.t0)
        record(r, Stage.INFO, "Total: $ending", total)
        current = null
        port.finished(Summary(r.n, r.heard, r.first, ending, total, r.waitedNanos / 1e6, r.steps.toList(), r.parts.toList()))
    }

    private fun record(r: Req, stage: Stage, text: String, ms: Double?) {
        val s = Step(port.wallMillis(), stage, text, ms, port.langTag(), port.cloudCalls())
        r.steps += s
        port.step(s)
    }

    private fun ms(fromNanos: Long) = (port.monoNanos() - fromNanos) / 1e6

    private fun describe(p: Pick): String {
        val slots = if (p.slots.isEmpty()) "" else " " + p.slots.entries.joinToString(", ", "{", "}") { "${it.key}=${it.value}" }
        val why = if (p.why.isEmpty()) "" else "; why: " + p.why.joinToString(", ")
        return "Picked: ${p.recipe}$slots by ${p.rung.label} (rung ${p.rung.step}), score ${"%.2f".format(java.util.Locale.US, p.score)}$why"
    }

    private fun readout(lines: List<String>) = if (lines.isEmpty()) "(no readout)" else lines.joinToString("; ")

    /** Recipes mark a read-back that could not tell with a readout line "Verify: CANNOT READ …" (core/fix Common.verifyLine). */
    private fun cannotRead(v: Found) = v.readout.any { it.startsWith("Verify: CANNOT READ") }

    private fun verdict(v: Found) = when {
        cannotRead(v) -> "CANNOT READ: "
        !v.fault -> "PASS: "
        else -> "FAIL: "
    } + readout(v.readout)

    /** A callback that runs at most once, so a double callback from TTS or a tap can't act twice. */
    private fun <T> once(f: (T) -> Unit): (T) -> Unit {
        var used = false
        return { v -> if (!used) { used = true; f(v) } }
    }

    companion object {
        // Lines the flow itself speaks. The Hindi and Telugu in NOT_HEARD, NOT_UNDERSTOOD,
        // SAID_NO, SAID_UNCLEAR and FIX_CRASHED were already in MainActivity before the flow moved here.
        val NOT_HEARD = Words(
            "I didn't hear that. Please try again, or tap a problem below.",
            "मैंने सुना नहीं। फिर से बोलिए, या नीचे कोई समस्या दबाइए।",
            "నాకు వినిపించలేదు. మళ్ళీ చెప్పండి, లేదా కింద ఒక సమస్య నొక్కండి.",
        )
        val NOT_UNDERSTOOD = Words(
            "I didn't understand. Please tap your problem below.",
            "मैं समझ नहीं पाया। नीचे अपनी समस्या दबाइए।",
            "నాకు అర్థం కాలేదు. కింద మీ సమస్య నొక్కండి.",
        )
        val SAID_NO = Words("Okay, I won't change anything.", "ठीक है, मैं कुछ नहीं बदलूँगा।", "సరే, నేను ఏమీ మార్చను.")
        val SAID_UNCLEAR = Words(
            "I'll leave it as it is. Ask me again when you're ready.",
            "मैं इसे वैसे ही छोड़ रहा हूँ। जब चाहें फिर पूछिए।",
            "అలాగే వదిలేస్తున్నాను. మీకు కావాలంటే మళ్ళీ అడగండి.",
        )
        val SHALL_I = Words(
            "I found the problem. Shall I fix it?",
            "मुझे समस्या मिल गई। क्या मैं इसे ठीक कर दूँ?",          // needs native check
            "సమస్య దొరికింది. సరిచేయమంటారా?",                      // needs native check
        )
        val DETECT_CRASHED = Words(
            "Something went wrong while checking. Nothing was changed.",
            "जाँच करते समय कुछ गड़बड़ हुई। कुछ नहीं बदला गया।",        // needs native check
            "చెక్ చేస్తుంటే ఏదో తప్పు జరిగింది. ఏమీ మారలేదు.",          // needs native check
        )
        val FIX_CRASHED = Words(
            "Something went wrong while fixing. Please ask me again, or ask someone to check the phone.",
            "ठीक करते समय कुछ गड़बड़ हुई। फिर से पूछिए, या किसी से फ़ोन दिखवाइए।",     // needs native check
            "సరిచేస్తుంటే ఏదో తప్పు జరిగింది. మళ్ళీ అడగండి, లేదా ఎవరితోనైనా ఫోన్ చూపించండి.", // needs native check
        )
        val VERIFY_CRASHED = Words(
            "I made the change, but I could not check it. Please ask me again.",
            "मैंने बदलाव कर दिया, पर जाँच नहीं पाया। फिर से पूछिए।",       // needs native check
            "మార్పు చేశాను, కానీ చెక్ చేయలేకపోయాను. మళ్ళీ అడగండి.",       // needs native check
        )
        val NOTHING_TO_UNDO = Words(app.bharosa.core.fix.Common.NOTHING_TO_UNDO.en,
            app.bharosa.core.fix.Common.NOTHING_TO_UNDO.hi, app.bharosa.core.fix.Common.NOTHING_TO_UNDO.te)
        val CANNOT_UNDO_THIS = Words(
            "I can't put that one back myself.",
            "इसे मैं खुद वापस नहीं कर सकता।",                       // needs native check
            "దాన్ని నేను వెనక్కి పెట్టలేను.",                         // needs native check
        )
        val UNDO_CRASHED = Words(
            "Something went wrong while putting it back. Please ask someone to check the phone.",
            "वापस करते समय कुछ गड़बड़ हुई। किसी से फ़ोन दिखवाइए।",        // needs native check
            "వెనక్కి పెడుతుంటే ఏదో తప్పు జరిగింది. ఎవరితోనైనా ఫోన్ చూపించండి.", // needs native check
        )
        /**
         * "Shall I undo my last change (Call ringing)? Then calls will be silent again."
         * Names each change and says what undo will do to the phone (UndoPreview, review N2).
         * [old]: the change is more than [UNDO_ASK_AFTER_MS] old, and the question says so.
         */
        fun undoQuestion(ids: List<RecipeId>, old: Boolean = false): Words {
            fun names(tag: String) = ids.joinToString(", ") { Parts.NAMES[it]?.get(tag) ?: it.name }
            val fx = UndoPreview.effects(ids)
            val pre = if (old) UNDO_OLD else Words("", "", "")
            return Words(
                "Shall I undo my last change (${names("en")})? " + pre.en + "Then ${fx.en}.",
                "क्या मैं अपना पिछला बदलाव (${names("hi")}) हटा दूँ? " + pre.hi + "तब ${fx.hi}।",          // needs native check
                "నా చివరి మార్పు (${names("te")}) తీసేయమంటారా? " + pre.te + "అప్పుడు ${fx.te}.",          // needs native check
            )
        }
        private val UNDO_OLD = Words(
            "It was made more than 30 minutes ago. ",
            "यह 30 मिनट से ज़्यादा पहले किया गया था। ",                  // needs native check
            "అది 30 నిమిషాల కంటే ముందు చేశాను. ",                        // needs native check
        )
        /** How long a yes question waits before it ends as UNCLEAR with nothing changed (review N1). */
        const val ASK_LIMIT_MS = 90_000L
        /** Past this age the Undo button asks a yes before it puts a change back (review should-fix 5). Keep UNDO_OLD in step. */
        const val UNDO_ASK_AFTER_MS = 30 * 60_000L
        /** Said when nobody answered a yes question in time. */
        val ASK_RAN_OUT = Words(
            "I'll leave it as it is. Ask me again any time.",
            "मैं इसे वैसे ही छोड़ रहा हूँ। जब चाहें फिर से पूछिए।",            // needs native check
            "అలాగే వదిలేస్తున్నాను. ఎప్పుడైనా మళ్ళీ అడగండి.",               // needs native check
        )
        val VERIFY_FAILED = Words(
            "I made the change, but the problem is still there. Please ask someone to check the phone.",
            "मैंने बदलाव किया, पर समस्या अभी भी है। किसी से फ़ोन दिखवाइए।",   // needs native check
            "మార్పు చేశాను, కానీ సమస్య ఇంకా ఉంది. ఎవరితోనైనా ఫోన్ చూపించండి.", // needs native check
        )
    }
}
