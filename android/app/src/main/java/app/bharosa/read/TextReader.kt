package app.bharosa.read

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import app.bharosa.Lang
import app.bharosa.core.read.ReaderState
import app.bharosa.voice.StopBus

/**
 * Reads long text aloud (core [ReaderState]): part by part, with play and
 * pause, back, next and four speeds (0.75, 1, 1.25, 1.5). Its own
 * TextToSpeech, so the speed never changes Bharosa's other speech. "Stop"
 * anywhere (StopBus) pauses it where it is. Text comes from Share > Read
 * aloud with Bharosa, or from "read this" after a share.
 *
 * Phone-only, untested.
 */
class TextReader(
    private val ctx: Context,
    /** Called on the main thread after every change, for a screen to draw (part n of m, playing, speed). */
    private val onChange: (ReaderState?) -> Unit = {},
) {
    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ready = false
    private var lang = Lang.EN
    private var waiting: (() -> Unit)? = null
    /** The voice packed in the APK, when it is the voice for the language (falls back to the phone's voice). */
    private val packed = app.bharosa.voice.PackedSpeaker(ctx)
    var state: ReaderState? = null; private set
    private val unregister = StopBus.register("read aloud") { stop() }

    val playing: Boolean get() = state?.playing == true

    /** Starts reading [text] from the top in [lang]. False when there is nothing to read. */
    fun start(text: String, lang: Lang): Boolean {
        val s = ReaderState(text)
        if (s.isEmpty) return false
        stop()
        this.lang = lang
        state = s
        whenReady { apply(s.play()) }
        return true
    }

    fun toggle() { state?.let { s -> whenReady { apply(s.toggle()) } } }
    fun pause() { state?.let { apply(it.pause()) } }
    fun next() { state?.let { apply(it.next()) } }
    fun back() { state?.let { apply(it.back()) } }
    fun faster() { state?.let { apply(it.faster()) } }
    fun slower() { state?.let { apply(it.slower()) } }

    /** StopBus and barge-in: silent, keeps the place. */
    fun stop() { state?.let { apply(it.stop()) } }

    fun release() {
        unregister()
        waiting = null
        try { tts?.stop(); tts?.shutdown() } catch (_: RuntimeException) { }
        packed.release()
        tts = null; ready = false; state = null
    }

    private fun whenReady(then: () -> Unit) {
        // A packed voice needs no engine start-up.
        if (ready || app.bharosa.voice.SpokenVoice.packedFor(ctx, lang.tag) != null) { then(); return }
        whenReadyPhone(then)
    }

    private fun whenReadyPhone(then: () -> Unit) {
        if (ready) { then(); return }
        waiting = then
        if (tts != null) return
        tts = TextToSpeech(ctx) { status ->
            main.post {
                ready = status == TextToSpeech.SUCCESS
                val w = waiting; waiting = null
                if (ready) w?.invoke() else onChange(state)
            }
        }.apply {
            setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) { done(utteranceId, false) }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) { done(utteranceId, true) }
                override fun onError(utteranceId: String?, errorCode: Int) { done(utteranceId, true) }
            })
        }
    }

    private fun done(id: String?, failed: Boolean) {
        val ticket = id?.removePrefix(PREFIX)?.toIntOrNull() ?: return
        main.post { state?.let { apply(it.done(ticket, failed)) } }
    }

    private fun apply(d: ReaderState.Do) {
        val t = tts
        when (d) {
            is ReaderState.Do.Speak -> if (packed.speak(lang.tag, d.text, d.rate) { done(PREFIX + d.ticket, false) }) {
                try { t?.stop() } catch (_: RuntimeException) { }
            } else if (t != null && ready) {
                // The chosen voice; the reader's own speed on top of the person's chosen speed.
                app.bharosa.voice.SpokenVoice.apply(ctx, t, lang.locale, d.rate)
                if (t.speak(d.text, TextToSpeech.QUEUE_FLUSH, null, PREFIX + d.ticket) != TextToSpeech.SUCCESS) {
                    state?.let { s -> main.post { apply(s.done(d.ticket, failed = true)) } }
                }
            } else {
                // The packed voice failed before the phone's engine was started: start it, then say this line.
                state?.let { s -> waiting = null; whenReadyPhone { apply(s.play()) } }
            }
            ReaderState.Do.Silence, ReaderState.Do.Finished -> { packed.stop(); try { t?.stop() } catch (_: RuntimeException) { } }
            ReaderState.Do.Nothing -> {}
        }
        onChange(state)
    }

    private companion object { const val PREFIX = "read-" }
}
