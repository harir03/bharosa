package app.bharosa.entry

import android.os.Handler
import android.os.Looper
import app.bharosa.core.entry.VoiceLevel
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicInteger

/**
 * Whether Bharosa is listening right now, and how loud the voice is, from
 * whichever engine listens (Android's recognizer in Voice.kt, sherpa-onnx in
 * voice/SherpaSpeechIn.kt). The floating mic draws its bars from this, the
 * assistant sheet too, and the headset route ([MicRoute]) picks the headset's
 * microphone just before listening starts. Display and routing only.
 */
object Level {
    interface Watcher {
        /** Main thread. */
        fun onListening(on: Boolean) {}
        /** Main thread; 0 (silence) to 1 (loud). */
        fun onLevel(level: Float) {}
    }

    private val main = Handler(Looper.getMainLooper())
    private val watchers = CopyOnWriteArraySet<Watcher>()
    private val gen = AtomicInteger()
    @Volatile var listening = false
        private set

    /** Called on the listening thread, before the microphone opens (the headset route). */
    @Volatile var beforeListen: (() -> Unit)? = null
    /** Called after listening ends (the headset route is let go). */
    @Volatile var afterListen: (() -> Unit)? = null

    fun watch(w: Watcher) { watchers += w; if (listening) main.post { w.onListening(true) } }
    fun unwatch(w: Watcher) { watchers -= w }

    /** Listening starts; returns this listen's number for [end]. */
    fun start(): Int {
        val g = gen.incrementAndGet()
        try { beforeListen?.invoke() } catch (_: RuntimeException) { }
        if (!listening) {
            listening = true
            main.post { if (listening) for (w in watchers) w.onListening(true) }
        }
        return g
    }

    /** Listening [g] ended (any listen, when [g] is null). A later listen that already started keeps going. */
    fun end(g: Int? = null) {
        if (g != null && g != gen.get()) return
        if (!listening) return
        listening = false
        try { afterListen?.invoke() } catch (_: RuntimeException) { }
        main.post { if (!listening) for (w in watchers) w.onListening(false) }
    }

    /** Android's recognizer: onRmsChanged. */
    fun rms(db: Float) = post(VoiceLevel.fromRmsDb(db))

    /** sherpa's microphone loop: one chunk of samples (-1..1). */
    fun samples(s: FloatArray, n: Int) = post(VoiceLevel.fromSamples(s, n))

    private fun post(l: Float) {
        if (!listening || watchers.isEmpty()) return
        main.post { for (w in watchers) w.onLevel(l) }
    }
}
