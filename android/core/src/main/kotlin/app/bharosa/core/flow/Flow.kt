package app.bharosa.core.flow

import app.bharosa.core.Confirm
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
 * - Recipes that need no yes (the Do recipes) go from detect straight to fix.
 * - Every stage emits a Step with its duration; every request ends with one
 *   INFO step "Total: <ending>" carrying the whole request's time, and one
 *   FlowPort.finished(Summary).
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
    /** What the recognizer heard; null when it heard nothing. Read with Confirm.read. */
    data class Spoken(val text: String?) : Reply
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
}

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

class Flow(private val port: FlowPort, private val pick: (String) -> Pick?) {

    private var count = 0
    private var current: Req? = null

    private inner class Req(val n: Int, val heard: String, val t0: Long) {
        val steps = mutableListOf<Step>()
        var pick: Pick? = null
        var asking = false
        var waitedNanos = 0L
    }

    /** True from heard/tapped until the request's Total step. */
    val busy: Boolean get() = current != null

    /** Milliseconds since the current request began, for a live timer; null when idle. */
    fun elapsedMs(): Double? = current?.let { ms(it.t0) }

    /** Text from the recognizer or the typed box. [listenMs] is the time the ear took, when known. */
    fun heard(text: String?, source: String = "voice", listenMs: Double? = null) {
        val r = begin(text?.trim().orEmpty())
        if (r.heard.isEmpty()) {
            record(r, Stage.HEARD, "Heard ($source): nothing", listenMs)
            port.showButtons()
            speak(r, NOT_HEARD) { end(r, Ending.NOT_HEARD) }
            return
        }
        record(r, Stage.HEARD, "Heard ($source): \"${r.heard}\"", listenMs)
        val t = port.monoNanos()
        val p = try {
            pick(r.heard)
        } catch (e: Exception) {
            record(r, Stage.ERROR, "Picker threw ${e.javaClass.simpleName}: ${e.message}", ms(t))
            null
        }
        if (p == null) {
            record(r, Stage.PICKED, "Picked: nothing; showing the big-button list (rung ${Rung.BUTTONS.step})", ms(t))
            port.showButtons()
            speak(r, NOT_UNDERSTOOD) { end(r, Ending.NO_MATCH) }
            return
        }
        record(r, Stage.PICKED, describe(p), ms(t))
        run(r, p)
    }

    /** A tap on the big-button list (ladder rung 4). */
    fun tapped(id: RecipeId, slots: Map<String, String> = emptyMap()) {
        val r = begin("[tap] $id")
        record(r, Stage.HEARD, "Tapped: $id", null)
        val p = Pick(id, slots, Rung.BUTTONS, 1.0, listOf("big-button list"))
        record(r, Stage.PICKED, describe(p), 0.0)
        run(r, p)
    }

    /** A line from the phone side (recognizer, speech engine). Kept with the current request if there is one. */
    fun note(text: String) {
        val r = current
        if (r != null) record(r, Stage.INFO, text, null)
        else port.step(Step(port.wallMillis(), Stage.INFO, text, null, port.langTag()))
    }

    // ---- stages -----------------------------------------------------------

    private fun run(r: Req, p: Pick) {
        r.pick = p
        val t = port.monoNanos()
        val found = try {
            port.detect(p.recipe, p.slots)
        } catch (e: Exception) {
            crash(r, "detect", e, t, DETECT_CRASHED); return
        }
        record(r, Stage.DETECT, readout(found.readout) + if (found.fault) " → fault" else " → no fault", ms(t))
        if (!found.fault) {
            speak(r, found.say) { end(r, Ending.NO_FAULT) }
            return
        }
        if (!port.needsYes(p.recipe)) {
            speak(r, found.say) { fix(r, p) }
            return
        }
        speak(r, if (found.say.isBlank()) SHALL_I else found.say) { ask(r, p) }
    }

    private fun ask(r: Req, p: Pick) {
        val t = port.monoNanos()
        r.asking = true
        port.askYes(once { reply ->
            if (current !== r) return@once
            r.asking = false
            r.waitedNanos += port.monoNanos() - t
            record(r, Stage.ASK, "Waited for a yes", ms(t))
            val answer = when (reply) {
                is Reply.Spoken -> Confirm.read(reply.text.orEmpty())
                is Reply.Tapped -> reply.answer
            }
            val how = when (reply) {
                is Reply.Spoken -> if (reply.text.isNullOrBlank()) "voice, nothing heard" else "voice \"${reply.text}\""
                is Reply.Tapped -> "tap"
            }
            record(r, Stage.ANSWER, "$answer ($how)", null)
            when (answer) {
                Confirm.Answer.YES -> fix(r, p)
                Confirm.Answer.NO -> speak(r, SAID_NO) { end(r, Ending.DECLINED) }
                Confirm.Answer.UNCLEAR -> speak(r, SAID_UNCLEAR) { end(r, Ending.UNCLEAR) }
            }
        })
    }

    private fun fix(r: Req, p: Pick) {
        val t = port.monoNanos()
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
                record(r, Stage.VERIFY, "Skipped: a Settings page is open for the person to finish", null)
                speak(r, did.say) { end(r, Ending.OPENED_PAGE) }
            }
            !did.done -> {
                record(r, Stage.VERIFY, "Skipped: the fix reported it could not do it", null)
                speak(r, did.say) { end(r, Ending.NOT_DONE) }
            }
            else -> verify(r, p, did)
        }
    }

    private fun verify(r: Req, p: Pick, did: Did) {
        val ok = if (p.recipe.kind == RecipeId.Kind.DO) Ending.DONE else Ending.FIXED
        val t = port.monoNanos()
        val v = try {
            port.verify(p.recipe, p.slots)
        } catch (e: Exception) {
            crash(r, "verify", e, t, VERIFY_CRASHED); return
        }
        if (v == null) {
            record(r, Stage.VERIFY, "No read-back for this task; the fix reported done", ms(t))
            speak(r, did.say) { end(r, ok) }
            return
        }
        if (!v.fault) {
            record(r, Stage.VERIFY, "PASS: " + readout(v.readout), ms(t))
            speak(r, did.say) { end(r, ok) }
        } else {
            record(r, Stage.VERIFY, "FAIL: " + readout(v.readout), ms(t))
            speak(r, VERIFY_FAILED) { end(r, Ending.VERIFY_FAILED) }
        }
    }

    private fun crash(r: Req, where: String, e: Exception, t: Long, line: Words) {
        record(r, Stage.ERROR, "$where threw ${e.javaClass.simpleName}: ${e.message}", ms(t))
        speak(r, line) { end(r, Ending.ERROR) }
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
        val total = ms(r.t0)
        record(r, Stage.INFO, "Total: $ending", total)
        current = null
        port.finished(Summary(r.n, r.heard, r.pick, ending, total, r.waitedNanos / 1e6, r.steps.toList()))
    }

    private fun record(r: Req, stage: Stage, text: String, ms: Double?) {
        val s = Step(port.wallMillis(), stage, text, ms, port.langTag())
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
        val VERIFY_FAILED = Words(
            "I made the change, but the problem is still there. Please ask someone to check the phone.",
            "मैंने बदलाव किया, पर समस्या अभी भी है। किसी से फ़ोन दिखवाइए।",   // needs native check
            "మార్పు చేశాను, కానీ సమస్య ఇంకా ఉంది. ఎవరితోనైనా ఫోన్ చూపించండి.", // needs native check
        )
    }
}
