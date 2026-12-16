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
 * mode to prove it. Day 2 replaces this with IndicConformer via sherpa-onnx.
 */
class Ear(private val ctx: Context, private val log: (String) -> Unit) {
    private var rec: SpeechRecognizer? = null
    private val main = Handler(Looper.getMainLooper())

    val available get() = SpeechRecognizer.isRecognitionAvailable(ctx)

    fun listen(lang: Lang, onText: (String?) -> Unit) = start(lang, preferOnDevice = true, onText)

    private fun start(lang: Lang, preferOnDevice: Boolean, onText: (String?) -> Unit) {
        rec?.destroy()
        val onDevice = preferOnDevice && Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx)
        val r = if (onDevice && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(ctx)
        else SpeechRecognizer.createSpeechRecognizer(ctx)
        rec = r
        val t0 = System.currentTimeMillis()
        log("Listening (${if (onDevice) "on-device recognizer" else "system recognizer, offline preferred"}, ${lang.tag})")
        r.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                log("Speech to text: ${System.currentTimeMillis() - t0} ms")
                onText(text)
            }
            override fun onError(error: Int) {
                if (onDevice && error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    // The on-device recognizer often lacks Telugu; try the system one once.
                    log("On-device recognizer error $error, trying the system recognizer")
                    main.post { start(lang, preferOnDevice = false, onText) }
                } else {
                    log("Speech error $error")
                    onText(null)
                }
            }
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.tag)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1))
    }

    fun stop() { rec?.destroy(); rec = null }
}

/** Speech out: Android TextToSpeech with the phone's installed Indic voice. */
class Mouth(ctx: Context, private val log: (String) -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    private var ready = false
    private val pending = mutableMapOf<String, () -> Unit>()
    private var n = 0
    private val tts: TextToSpeech = TextToSpeech(ctx) { status ->
        ready = status == TextToSpeech.SUCCESS
        log("Text to speech " + if (ready) "ready" else "FAILED ($status)")
    }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) { finish(utteranceId) }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { finish(utteranceId) }
        })
    }

    private fun finish(id: String?) {
        val cb = synchronized(pending) { pending.remove(id) } ?: return
        main.post(cb)
    }

    /** Speaks, then calls [then] on the main thread when done (or at once if it cannot speak). */
    fun say(lang: Lang, text: String, then: () -> Unit = {}) {
        if (!ready || text.isBlank()) { main.post(then); return }
        val r = tts.setLanguage(lang.locale)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            log("No ${lang.tag} voice installed on this phone; speaking in the default voice")
        }
        val id = "u${n++}"
        synchronized(pending) { pending[id] = then }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
    }

    fun shutdown() = tts.shutdown()
}
