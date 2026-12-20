package app.bharosa.voice

import app.bharosa.Lang
import app.bharosa.core.voice.ListenTiming
import app.bharosa.core.voice.VoiceProblem

/**
 * Speech in: listens for one utterance in [Lang] (capped at about 10 s, see
 * core's ListenLimits) and hands back the text.
 *
 * Contract for every implementation:
 * - [listen] calls `onText` once, on the main thread, with the text or null
 *   when nothing usable was heard.
 * - After [stop], the pending `onText` is not called.
 * - A new [listen] cancels the one before it.
 */
interface SpeechIn {
    /** True if this can listen at all on this phone (for some language). */
    val available: Boolean

    fun listen(lang: Lang, onText: (String?) -> Unit)

    fun stop()

    /** Optional: get ready to listen in [lang] (load a model in the background). Default does nothing. */
    fun prepare(lang: Lang) {}

    /** Engine and model this would use for [lang], one line for the readout. */
    fun engineFor(lang: Lang): String

    /** Timings of the last finished listen, or null before the first. */
    val lastTiming: ListenTiming?

    /** Why the last listen gave no text, when it failed for a reason the person should hear. Null after a good listen. */
    val lastProblem: VoiceProblem? get() = null

    /**
     * Hold to talk, released (20 Dec): end listening now and deliver what was
     * heard so far. An engine that ends on silence by itself may simply go on
     * until then (the default), so nothing said is lost.
     */
    fun finish() {}
}

/** Speech out: says [text] in [lang], then calls `then` on the main thread (at once if it cannot speak). */
interface SpeechOut {
    fun say(lang: Lang, text: String, then: () -> Unit = {})

    /** True once the engine started, false if it failed, null while it starts. */
    val ready: Boolean? get() = null

    /** True if a voice for [lang] is installed, false if not, null when it can't tell yet. */
    fun hasVoice(lang: Lang): Boolean? = null

    /** True while a line is being said or waits to be said (for barge-in: the mic stops speech first). */
    val speaking: Boolean get() = false

    /** Stop anywhere (StopBus) and barge-in: stop talking now. A `then` of a cut-off line still runs. */
    fun stop() {}

    fun shutdown()
}

/** Language code used for model folders: te, hi, en. */
val Lang.code: String get() = locale.language
