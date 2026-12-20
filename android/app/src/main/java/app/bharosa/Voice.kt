package app.bharosa

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import app.bharosa.core.voice.Engine
import app.bharosa.core.voice.ListenTiming
import app.bharosa.core.voice.VoiceHelp
import app.bharosa.core.voice.VoiceProblem
import app.bharosa.voice.SpeechIn
import app.bharosa.voice.SpeechOut
import java.util.Locale

enum class Lang(val locale: Locale, val tag: String, val label: String) {
    TE(Locale("te", "IN"), "te-IN", "తెలుగు"),
    HI(Locale("hi", "IN"), "hi-IN", "हिंदी"),
    EN(Locale("en", "IN"), "en-IN", "English"),
}

/**
 * Speech in, version one: Android's own SpeechRecognizer, the on-device one
 * where the phone has it (Android 12+). Bharosa itself has no INTERNET
 * permission, but whether the system recognizer runs offline for Telugu
 * depends on the phone's language packs, so the stage demo runs in airplane
 * mode to prove it. The sherpa-onnx recognizer (voice/SherpaSpeechIn.kt) is
 * used instead when its model files are on the phone; this stays the fallback.
 */
class Ear(private val ctx: Context, private val log: (String) -> Unit) : SpeechIn {
    private var rec: SpeechRecognizer? = null
    private val main = Handler(Looper.getMainLooper())
    /** Bumped by listen() and stop(), so a retry posted before stop() does not start listening again. */
    private var session = 0
    /** This ear's key in core/voice/MicGate. */
    private val GATE = "ear@" + System.identityHashCode(this)
    /** This listen's number in entry/Level (the floating mic's bars, the headset route). */
    private var level = 0

    /** Bharosa's own pass-through recognizer (assist/BharosaRecognition) doesn't count: it needs a real one behind it. */
    override val available: Boolean get() = app.bharosa.assist.Recognizers.available(ctx)

    override var lastTiming: ListenTiming? = null
        private set

    override var lastProblem: VoiceProblem? = null
        private set

    fun onDevice(): Boolean = Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx)

    override fun engineFor(lang: Lang): String {
        val onDevice = onDevice()
        return "${Engine.ANDROID.label} (${if (onDevice) "on-device, system one as retry" else "system, offline preferred"}, ${lang.tag})"
    }

    override fun listen(lang: Lang, onText: (String?) -> Unit) {
        lastProblem = null
        start(lang, preferOnDevice = true, ++session, onText)
    }

    private fun start(lang: Lang, preferOnDevice: Boolean, mySession: Int, onText: (String?) -> Unit) {
        if (mySession != session) return
        rec?.destroy()
        val onDevice = preferOnDevice && Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx)
        val r = if (onDevice && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(ctx)
        else app.bharosa.assist.Recognizers.create(ctx)
        rec = r
        level = app.bharosa.entry.Level.start()
        val t0 = SystemClock.elapsedRealtime()
        // While this mic listens, nobody else's words are read aloud (core/voice/MicGate).
        app.bharosa.core.voice.MicGate.shared.open(GATE, t0)
        var speechEnded: Long? = null
        log("Listening (${if (onDevice) "on-device recognizer" else "system recognizer, offline preferred"}, ${lang.tag})")
        app.bharosa.voice.LiveSpeech.finisher = { if (mySession == session) r.stopListening() }
        r.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                val now = SystemClock.elapsedRealtime()
                val t = ListenTiming(Engine.ANDROID, totalMs = now - t0, afterSpeechMs = speechEnded?.let { now - it })
                lastTiming = t
                log(t.line())
                app.bharosa.entry.Level.end(level)
                app.bharosa.core.voice.MicGate.shared.close(GATE)
                onText(text)
            }
            override fun onError(error: Int) {
                if (onDevice && error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    // The on-device recognizer often lacks Telugu; try the system one once.
                    log("On-device recognizer error $error, trying the system recognizer")
                    main.post { start(lang, preferOnDevice = false, mySession, onText) }
                } else {
                    val p = VoiceHelp.fromError(error)
                    lastProblem = p.takeIf { VoiceHelp.tellsPerson(it) }
                    log("Speech error $error: ${p.readout}")
                    app.bharosa.entry.Level.end(level)
                    app.bharosa.core.voice.MicGate.shared.close(GATE)
                    onText(null)
                }
            }
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                app.bharosa.entry.Level.rms(rmsdB)
                app.bharosa.voice.LiveSpeech.onLevel?.invoke(app.bharosa.voice.LiveSpeech.level(rmsdB))
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { speechEnded = SystemClock.elapsedRealtime() }
            override fun onPartialResults(partialResults: Bundle?) {
                partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }
                    ?.let { app.bharosa.voice.LiveSpeech.onPartial?.invoke(it) }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.tag)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            // Live words for the new UI (voice/LiveSpeech); the results themselves are unchanged.
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true))
    }

    override fun stop() { session++; rec?.destroy(); rec = null; app.bharosa.entry.Level.end(); app.bharosa.core.voice.MicGate.shared.close(GATE) }

    /** Hold to talk released: the recognizer stops taking sound and returns what it heard (onResults). */
    override fun finish() { rec?.stopListening() }
}

/**
 * Speech out: Android TextToSpeech with the phone's installed Indic voice.
 * Review should-fix 9: a line said before the engine is ready waits for it
 * (it used to be skipped without a word), and an utterance cut off by the next
 * QUEUE_FLUSH calls back through onStop (it used to stay in [pending]).
 * Phone-only, untested.
 */
class Mouth(
    private val ctx: Context,
    private val log: (String) -> Unit,
    /** Called once per problem and language (no engine, no voice for a language), on the main thread. */
    private val onProblem: (VoiceProblem, Lang) -> Unit = { _, _ -> },
) : SpeechOut {
    private val told = mutableSetOf<Pair<VoiceProblem, Lang>>()
    private fun tell(p: VoiceProblem, lang: Lang) { if (told.add(p to lang)) onProblem(p, lang) }
    private val main = Handler(Looper.getMainLooper())
    private var ready_ = false
    /** False until TextToSpeech's init callback has run, with or without success. */
    private var initDone = false
    private val pending = mutableMapOf<String, () -> Unit>()
    /** Lines said before init finished, spoken in order once it has. Main thread only. */
    private val early = mutableListOf<Triple<Lang, String, () -> Unit>>()
    private var shut = false
    private var n = 0
    /** The voice packed in the APK, used when it is the voice for the language (voice/SpokenVoice.PackedSpeaker). */
    private val packed = app.bharosa.voice.PackedSpeaker(ctx)
    /** The packed line now playing and its `then` (called once: on its end or when cut off). Main thread. */
    private var packedLine = 0
    private var packedThen: (() -> Unit)? = null
    private val tts: TextToSpeech = TextToSpeech(ctx) { status ->
        main.post {
            ready_ = status == TextToSpeech.SUCCESS
            initDone = true
            log("Text to speech " + if (ready_) "ready" else "FAILED ($status)")
            val waiting = early.toList()
            early.clear()
            for ((lang, text, then) in waiting) speak(lang, text, then, TextToSpeech.QUEUE_ADD)
        }
    }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) { finish(utteranceId) }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { finish(utteranceId) }
            override fun onError(utteranceId: String?, errorCode: Int) { finish(utteranceId) }
            /** Called when QUEUE_FLUSH or stop() cuts an utterance off; onDone is not called then. */
            override fun onStop(utteranceId: String?, interrupted: Boolean) { finish(utteranceId) }
        })
    }

    private fun finish(id: String?) {
        val cb = synchronized(pending) { pending.remove(id) } ?: return
        main.post(cb)
    }

    /** Speaks, then calls [then] on the main thread when done (or at once if it cannot speak). */
    override fun say(lang: Lang, text: String, then: () -> Unit) {
        if (text.isBlank() || shut) { main.post(then); return }
        // A voice packed in the APK needs no engine start-up: it speaks at once when it is the voice for the language.
        if (sayPacked(lang, text, then)) return
        if (!initDone) {
            log("Text to speech not ready yet; this line waits for it")
            early += Triple(lang, text, then)
            return
        }
        speak(lang, text, then, TextToSpeech.QUEUE_FLUSH)
    }

    override val speaking: Boolean get() = early.isNotEmpty() || packedThen != null || packed.speaking || synchronized(pending) { pending.isNotEmpty() }

    /** Says [text] in the packed voice when that is the voice for [lang]; false: use the phone's voice. */
    private fun sayPacked(lang: Lang, text: String, then: () -> Unit): Boolean {
        cutPacked()
        if (initDone && ready_) try { tts.stop() } catch (_: RuntimeException) { }   // as QUEUE_FLUSH would
        val line = ++packedLine
        packedThen = then
        val ok = packed.speak(lang.tag, text) { main.post { if (line == packedLine) { val t = packedThen; packedThen = null; t?.invoke() } } }
        if (!ok) { if (line == packedLine) packedThen = null; return false }
        return true
    }

    /** The packed line now playing is cut off: its `then` still runs (as onStop does for the phone's voice). */
    private fun cutPacked() {
        packedLine++
        val t = packedThen ?: return
        packedThen = null
        packed.stop()
        main.post(t)
    }

    /** Cuts the line off now; TextToSpeech's onStop then runs its `then`, and lines waiting for the engine are dropped. */
    override fun stop() {
        val waiting = early.toList()
        early.clear()
        for (w in waiting) main.post(w.third)   // as for a cut-off line: the caller's next step still runs (and checks for itself)
        cutPacked()
        if (initDone && !shut) try { tts.stop() } catch (_: RuntimeException) { }
    }

    override val ready: Boolean? get() = if (!initDone) null else readyFlag()
    /** A packed voice counts as a way to speak, even on a phone with no speech app. */
    private fun readyFlag() = ready_ || Lang.entries.any { app.bharosa.voice.SpokenVoice.packedFor(ctx, it.tag) != null }

    /**
     * A packed voice for the language, or any installed phone voice of it (any country: an
     * en-US voice counts for English), or the engine saying yes to the locale or the language
     * alone (20 Dec: only isLanguageAvailable("en-IN") was asked, so an English phone was told
     * to install English).
     */
    override fun hasVoice(lang: Lang): Boolean? {
        if (app.bharosa.voice.SpokenVoice.packedFor(ctx, lang.tag) != null) return true
        if (!initDone || !ready_) return null
        return try { app.bharosa.voice.SpokenVoice.hasVoice(ctx, tts, lang.locale) } catch (_: RuntimeException) { null }
    }

    private fun speak(lang: Lang, text: String, then: () -> Unit, mode: Int) {
        if (!ready_ || shut) {
            log("Text to speech not ready; not spoken (caption only): $text")
            if (initDone && !shut) tell(VoiceProblem.NO_TTS, lang)
            main.post(then); return
        }
        // The language, then the voice and speed the person chose (setup's voice step).
        val r = app.bharosa.voice.SpokenVoice.apply(ctx, tts, lang.locale)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            // Before 19 Dec this spoke anyway in the default voice, which reads Telugu or
            // Devanagari as silence or noise. Now the line stays on screen and the person is told once.
            log("No ${lang.tag} voice installed on this phone; caption only: $text")
            tell(VoiceProblem.NO_VOICE_FOR_LANGUAGE, lang)
            main.post(then); return
        }
        val id = "u${n++}"
        synchronized(pending) { pending[id] = then }
        if (tts.speak(text, mode, null, id) != TextToSpeech.SUCCESS) finish(id)
    }

    override fun shutdown() {
        shut = true
        packedLine++; packedThen = null
        packed.release()
        early.clear()
        synchronized(pending) { pending.clear() }
        tts.shutdown()
    }
}
