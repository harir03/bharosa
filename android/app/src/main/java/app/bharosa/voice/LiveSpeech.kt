package app.bharosa.voice

/**
 * Live listening for a screen that wants it (the new UI in app/src/compose):
 * the words heard so far, the voice level for a waveform, and a way to end
 * listening early and keep what was heard (push-to-talk release, the Stop
 * button). Android's recognizer (Ear) reports here; with no listener set
 * nothing changes. Main thread only. sherpa-onnx gives no partial words or
 * level, so the screen just shows "Listening…" then.
 */
object LiveSpeech {
    /** Words heard so far (partial results). */
    @Volatile var onPartial: ((String) -> Unit)? = null
    /** Voice level, 0..1. */
    @Volatile var onLevel: ((Float) -> Unit)? = null
    /** Set by the engine that is listening now: stop and deliver what was heard. */
    @Volatile internal var finisher: (() -> Unit)? = null

    /** Ends listening now; the words heard so far still arrive as the result. No-op when nothing listens. */
    fun finish() { finisher?.invoke() }

    /** SpeechRecognizer's RMS in dB (about -2 to 10) as 0..1. */
    fun level(rmsDb: Float): Float = ((rmsDb + 2f) / 12f).coerceIn(0f, 1f)
}
