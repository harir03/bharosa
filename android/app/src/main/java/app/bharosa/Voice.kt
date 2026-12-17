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

    override val available: Boolean get() = SpeechRecognizer.isRecognitionAvailable(ctx)

    override var lastTiming: ListenTiming? = null
        private set

    override fun engineFor(lang: Lang): String {
        val onDevice = Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx)
        return "${Engine.ANDROID.label} (${if (onDevice) "on-device, system one as retry" else "system, offline preferred"}, ${lang.tag})"
    }

    override fun listen(lang: Lang, onText: (String?) -> Unit) = start(lang, preferOnDevice = true, ++session, onText)

    private fun start(lang: Lang, preferOnDevice: Boolean, mySession: Int, onText: (String?) -> Unit) {
        if (mySession != session) return
        rec?.destroy()
        val onDevice = preferOnDevice && Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx)
        val r = if (onDevice && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(ctx)
        else SpeechRecognizer.createSpeechRecognizer(ctx)
        rec = r
        val t0 = SystemClock.elapsedRealtime()
        var speechEnded: Long? = null
        log("Listening (${if (onDevice) "on-device recognizer" else "system recognizer, offline preferred"}, ${lang.tag})")
        r.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                val now = SystemClock.elapsedRealtime()
                val t = ListenTiming(Engine.ANDROID, totalMs = now - t0, afterSpeechMs = speechEnded?.let { now - it })
                lastTiming = t
                log(t.line())
                onText(text)
            }
            override fun onError(error: Int) {
                if (onDevice && error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    // The on-device recognizer often lacks Telugu; try the system one once.
                    log("On-device recognizer error $error, trying the system recognizer")
                    main.post { start(lang, preferOnDevice = false, mySession, onText) }
                } else {
                    log("Speech error $error")
                    onText(null)
                }
            }
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { speechEnded = SystemClock.elapsedRealtime() }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.tag)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1))
    }

    override fun stop() { session++; rec?.destroy(); rec = null }
}

/**
 * Speech out: Android TextToSpeech with the phone's installed Indic voice.
 * Review should-fix 9: a line said before the engine is ready waits for it
 * (it used to be skipped without a word), and an utterance cut off by the next
 * QUEUE_FLUSH calls back through onStop (it used to stay in [pending]).
 * Phone-only, untested.
 */
class Mouth(ctx: Context, private val log: (String) -> Unit) : SpeechOut {
    private val main = Handler(Looper.getMainLooper())
    private var ready = false
    /** False until TextToSpeech's init callback has run, with or without success. */
    private var initDone = false
    private val pending = mutableMapOf<String, () -> Unit>()
    /** Lines said before init finished, spoken in order once it has. Main thread only. */
    private val early = mutableListOf<Triple<Lang, String, () -> Unit>>()
    private var shut = false
    private var n = 0
    private val tts: TextToSpeech = TextToSpeech(ctx) { status ->
        main.post {
            ready = status == TextToSpeech.SUCCESS
            initDone = true
            log("Text to speech " + if (ready) "ready" else "FAILED ($status)")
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
        if (!initDone) {
            log("Text to speech not ready yet; this line waits for it")
            early += Triple(lang, text, then)
            return
        }
        speak(lang, text, then, TextToSpeech.QUEUE_FLUSH)
    }

    private fun speak(lang: Lang, text: String, then: () -> Unit, mode: Int) {
        if (!ready || shut) {
            log("Text to speech not ready; not spoken (caption only): $text")
            main.post(then); return
        }
        val r = tts.setLanguage(lang.locale)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            log("No ${lang.tag} voice installed on this phone; speaking in the default voice")
        }
        val id = "u${n++}"
        synchronized(pending) { pending[id] = then }
        if (tts.speak(text, mode, null, id) != TextToSpeech.SUCCESS) finish(id)
    }

    override fun shutdown() {
        shut = true
        early.clear()
        synchronized(pending) { pending.clear() }
        tts.shutdown()
    }
}
