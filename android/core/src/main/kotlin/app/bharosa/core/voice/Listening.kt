package app.bharosa.core.voice

import kotlin.math.sqrt

/*
 * When to stop listening, which engine to use, and the readout line.
 * Pure Kotlin, tested on the JVM. The numbers are first guesses and must be
 * tuned with real elderly speakers on a phone (stack.md: cap about 10 s,
 * because recognizer memory grows with utterance length).
 */

data class ListenLimits(
    val sampleRate: Int = 16_000,
    /** Hard cap on one utterance (stack.md section 1). */
    val maxMs: Int = 10_000,
    /** Give up if nobody has spoken by then. */
    val noSpeechMs: Int = 6_000,
    /** Silence after speech that ends the utterance. Elders pause, so this is generous. */
    val endSilenceMs: Int = 1_200,
    /** Less speech than this counts as a cough or a click, not words. */
    val minSpeechMs: Int = 250,
    /** Kept before the first speech chunk: the VAD reports speech about 250 ms late. */
    val leadPadMs: Int = 500,
    /** Kept after the last speech chunk. */
    val tailPadMs: Int = 300,
) {
    fun samples(ms: Int) = (ms.toLong() * sampleRate / 1000).toInt()
    val maxSamples get() = samples(maxMs)
}

enum class Verdict { CONTINUE, END_OF_SPEECH, CAPPED, NO_SPEECH }

/**
 * Fed one audio chunk at a time with whether it held speech (from Silero VAD,
 * or from [isLoud] when no VAD model is present), it says when to stop and
 * which samples to hand to the recognizer.
 */
class Endpointer(private val limits: ListenLimits = ListenLimits()) {
    var total = 0; private set
    var firstSpeech: Int? = null; private set
    var lastSpeech: Int? = null; private set
    private var speechSamples = 0

    fun feed(n: Int, speech: Boolean): Verdict {
        require(n >= 0)
        val start = total
        total += n
        if (speech && n > 0) {
            if (firstSpeech == null) firstSpeech = start
            lastSpeech = total
            speechSamples += n
        }
        val enough = speechSamples >= limits.samples(limits.minSpeechMs)
        val last = lastSpeech
        return when {
            total >= limits.maxSamples -> Verdict.CAPPED
            !enough && total >= limits.samples(limits.noSpeechMs) -> Verdict.NO_SPEECH
            enough && last != null && total - last >= limits.samples(limits.endSilenceMs) -> Verdict.END_OF_SPEECH
            else -> Verdict.CONTINUE
        }
    }

    /** Samples to decode, padded and clipped to what was recorded; null when there was no real speech. */
    fun range(): IntRange? {
        val first = firstSpeech ?: return null
        val last = lastSpeech ?: return null
        if (speechSamples < limits.samples(limits.minSpeechMs)) return null
        val from = maxOf(0, first - limits.samples(limits.leadPadMs))
        val to = minOf(total, last + limits.samples(limits.tailPadMs))
        return from until to
    }
}

/** Root mean square of samples in -1..1. */
fun rms(samples: FloatArray, from: Int = 0, n: Int = samples.size - from): Float {
    if (n <= 0) return 0f
    var sum = 0.0
    for (i in from until from + n) sum += samples[i] * samples[i]
    return sqrt(sum / n).toFloat()
}

/** Energy gate used only when silero_vad.onnx is missing. 0.02 is about -34 dBFS; tune on the phone. */
fun isLoud(samples: FloatArray, from: Int = 0, n: Int = samples.size - from, gate: Float = 0.02f) = rms(samples, from, n) >= gate

enum class Engine(val label: String) { SHERPA("sherpa-onnx"), ANDROID("Android SpeechRecognizer") }

data class EngineChoice(val engine: Engine, val why: String)

/**
 * Sherpa only when its model folder is complete, its native libraries are in
 * the APK, and the last load of this model neither failed nor crashed.
 */
fun chooseEngine(
    lookup: AsrLookup,
    nativeLibsPresent: Boolean,
    lastLoadCrashed: Boolean = false,
    lastLoadError: String? = null,
): EngineChoice = when {
    lookup is AsrLookup.Missing -> EngineChoice(Engine.ANDROID, "no sherpa model: ${lookup.reason}")
    !nativeLibsPresent -> EngineChoice(Engine.ANDROID, "sherpa-onnx native libraries (libsherpa-onnx-jni.so) are not in this APK")
    lastLoadCrashed -> EngineChoice(Engine.ANDROID,
        "the last two loads of ${(lookup as AsrLookup.Found).label} never finished (the app crashed or was closed while loading); delete ${ModelLayout.LOADING_MARKER} in its folder to retry")
    lastLoadError != null -> EngineChoice(Engine.ANDROID, "model load failed: $lastLoadError")
    else -> {
        val f = lookup as AsrLookup.Found
        EngineChoice(Engine.SHERPA, "${f.files.kind.label} model ${f.label}")
    }
}

/** Timings of one listen, for the readout and steps.jsonl. All in milliseconds. */
data class ListenTiming(
    val engine: Engine,
    /** Mic open to text. */
    val totalMs: Long,
    /** End of speech (as the engine saw it) to text: the wait the speaker feels. */
    val afterSpeechMs: Long? = null,
    /** Model load time, when this listen had to load the model. */
    val loadMs: Long? = null,
    /** Length of audio handed to the recognizer. */
    val audioMs: Long? = null,
    /** Time spent in the recognizer's decode call. */
    val decodeMs: Long? = null,
    val verdict: Verdict? = null,
) {
    fun line(): String = buildString {
        append("Speech to text (").append(engine.label).append("): ")
        if (afterSpeechMs != null) append(afterSpeechMs).append(" ms after speech ended, ")
        append(totalMs).append(" ms from mic open")
        val extra = listOfNotNull(
            audioMs?.let { "audio ${it} ms" },
            decodeMs?.let { "decode ${it} ms" },
            loadMs?.let { "model load ${it} ms" },
            verdict?.takeIf { it == Verdict.CAPPED }?.let { "stopped at the length cap" },
        )
        if (extra.isNotEmpty()) append(" (").append(extra.joinToString(", ")).append(')')
    }
}
