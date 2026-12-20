package app.bharosa.voice

import android.content.Context
import android.os.SystemClock
import app.bharosa.Ear
import app.bharosa.Lang
import app.bharosa.Mouth
import app.bharosa.core.voice.Engine
import app.bharosa.core.voice.EngineChoice
import app.bharosa.core.voice.ListenTiming
import app.bharosa.core.voice.MicGate
import app.bharosa.core.voice.ModelLayout
import app.bharosa.core.voice.VoiceProblem
import dalvik.system.BaseDexClassLoader
import java.io.File

/**
 * Picks the voice engines. Speech in is sherpa-onnx (IndicConformer) for a
 * language whose model folder is on the phone and whose native libraries are
 * in the APK; Android's SpeechRecognizer ([Ear]) otherwise. Speech out is
 * Android TextToSpeech ([Mouth]) for now.
 *
 * Usage from an Activity (the app builder wires this in; MainActivity is not
 * changed here):
 *
 *     val voices = Voices.create(this, ::line)
 *     voices.input.prepare(lang)                 // optional: load the model early
 *     line(voices.input.engineFor(lang))         // readout: which engine and model
 *     voices.input.listen(lang) { text -> ... }  // then voices.input.lastTiming for the readout
 *     voices.output.say(lang, text) { ... }
 *     // onDestroy: voices.release()
 */
object Voices {

    /**
     * Where models are looked for, first match wins:
     * 1. external files dir, `/sdcard/Android/data/app.bharosa/files/models` (adb push works here);
     * 2. internal files dir, `/data/data/app.bharosa/files/models` (adb push + run-as on a debug build).
     */
    fun modelRoots(ctx: Context): List<File> =
        listOfNotNull(ctx.getExternalFilesDir(null), ctx.filesDir).map { File(it, ModelLayout.MODELS) }

    /**
     * True if the APK carries sherpa-onnx's JNI library and the ONNX Runtime it
     * links against. Asks the class loader for the path, which works whether
     * the libraries are extracted or stay uncompressed in the APK. Loads nothing.
     */
    fun nativeLibsPresent(ctx: Context): Boolean = try {
        val cl = ctx.classLoader as? BaseDexClassLoader
        cl != null && cl.findLibrary("sherpa-onnx-jni") != null && cl.findLibrary("onnxruntime") != null
    } catch (_: Throwable) {
        false
    }

    fun create(ctx: Context, log: (String) -> Unit, onProblem: (VoiceProblem, Lang) -> Unit = { _, _ -> }): VoiceSet {
        val ear = Ear(ctx, log)
        val input = AutoSpeechIn(ear, SherpaSpeechIn(ctx, log), log)
        return VoiceSet(input, Mouth(ctx, log, onProblem), ear)
    }
}

class VoiceSet(val input: AutoSpeechIn, val output: SpeechOut, private val ear: Ear? = null) {
    /** For the voice check line: is there any recognizer, and an on-device one? */
    fun recognizer(): Pair<Boolean, Boolean> = (ear?.available ?: input.available) to (ear?.onDevice() ?: false)

    fun release() {
        input.release()
        output.shutdown()
    }
}

/**
 * Speech in that asks, at every listen, whether sherpa can serve the language
 * and otherwise uses Android's recognizer. Each time the choice for a language
 * changes, one readout line says which engine and why.
 */
class AutoSpeechIn(
    private val android: Ear,
    private val sherpa: SherpaSpeechIn,
    private val log: (String) -> Unit,
) : SpeechIn {
    private var current: SpeechIn? = null
    private val said = mutableMapOf<Lang, EngineChoice>()

    /** Which engine would serve [lang] now, and why. */
    fun choice(lang: Lang): EngineChoice = sherpa.choice(lang)

    override val available: Boolean get() = android.available || sherpa.available

    override fun prepare(lang: Lang) {
        if (sherpa.choice(lang).engine == Engine.SHERPA) sherpa.prepare(lang)
    }

    override fun listen(lang: Lang, onText: (String?) -> Unit) {
        val c = sherpa.choice(lang)
        if (said[lang] != c) {
            said[lang] = c
            log("Voice in for ${lang.tag}: ${c.engine.label}. ${c.why}")
        }
        val target: SpeechIn = if (c.engine == Engine.SHERPA) sherpa else android
        if (current != null && current !== target) current?.stop()
        current = target
        // While this mic listens, nobody else's words are read aloud (core/voice/MicGate).
        MicGate.shared.open(gate, SystemClock.elapsedRealtime())
        target.listen(lang) { text -> MicGate.shared.close(gate); onText(text) }
    }

    override fun stop() {
        sherpa.stop()
        android.stop()
        MicGate.shared.close(gate)
    }

    private val gate = "speech-in@" + System.identityHashCode(this)

    override fun finish() { current?.finish() }

    override fun engineFor(lang: Lang): String {
        val c = sherpa.choice(lang)
        return if (c.engine == Engine.SHERPA) sherpa.engineFor(lang)
        else "${android.engineFor(lang)}. sherpa-onnx not used: ${c.why}"
    }

    override val lastTiming: ListenTiming? get() = current?.lastTiming

    override val lastProblem: VoiceProblem? get() = current?.lastProblem

    fun release() {
        android.stop()
        sherpa.release()
    }
}
