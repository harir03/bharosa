package app.bharosa.voice

import android.content.Context
import android.content.res.AssetManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.util.Log
import app.bharosa.core.voice.TeluguScript
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Speaks with a voice from [BundledVoices], fully on the phone (sherpa-onnx running a VITS voice
 * model). The model loads on first use on a background thread and stays loaded for later lines;
 * switching to a voice with another model frees the old one. Audio streams to an [AudioTrack]
 * sentence by sentence, so speech starts before the whole line is made.
 */
class BundledTts(ctx: Context) {
    private val app = ctx.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val worker: ExecutorService = Executors.newSingleThreadExecutor { r -> Thread(r, "bharosa-tts").apply { isDaemon = true } }

    private var tts: OfflineTts? = null      // touched on the worker thread only
    private var ttsDir: String? = null
    @Volatile private var track: AudioTrack? = null
    private val generation = AtomicInteger(0)
    @Volatile private var current: Utterance? = null
    @Volatile private var released = false

    private class Utterance(val gen: Int, val onDone: () -> Unit) {
        val finished = AtomicBoolean(false)
    }

    val speaking: Boolean get() = current != null

    /** Speak [text] with voice [id] at [speed] (1.0 normal, 0.85 slower). Returns false at once if the voice can't run. */
    fun speak(id: String, text: String, speed: Float = 1f, onDone: () -> Unit = {}): Boolean {
        if (released || text.isBlank()) return false
        val model = BundledVoices.model(id) ?: return false
        if (!BundledVoices.available(app, id)) return false
        stop()
        val u = Utterance(generation.incrementAndGet(), onDone)
        current = u
        val spoken = if (model.teluguToDevanagari) TeluguScript.toDevanagari(text) else text
        try {
            worker.execute { run(u, model.dir, spoken, speed) }
        } catch (t: Throwable) {
            finish(u)
            return false
        }
        return true
    }

    /** Short sample in that voice's language, for the picker's Play button. */
    fun sample(id: String, onDone: () -> Unit = {}): Boolean {
        val v = BundledVoices.byId(id) ?: return false
        return speak(id, SAMPLES[v.lang] ?: SAMPLES.getValue("en"), 1f, onDone)
    }

    fun stop() {
        generation.incrementAndGet()
        val t = track
        if (t != null) try { t.pause(); t.flush() } catch (_: Throwable) {}
        current?.let { finish(it) }
    }

    fun release() {
        if (released) return
        stop()
        released = true
        try {
            worker.execute {
                try { tts?.release() } catch (_: Throwable) {}
                tts = null; ttsDir = null
                try { track?.release() } catch (_: Throwable) {}
                track = null
            }
        } catch (_: Throwable) {}
        worker.shutdown()
    }

    // ---- worker thread ----

    private fun run(u: Utterance, dir: String, text: String, speed: Float) {
        try {
            if (u.gen != generation.get()) return
            val engine = load(dir) ?: return
            if (u.gen != generation.get()) return
            val sampleRate = engine.sampleRate()
            val at = trackFor(sampleRate)
            at.play()
            var written = 0L
            engine.generateWithCallback(text, 0, speed.coerceIn(0.5f, 2f)) { samples ->
                written += writeAll(at, samples, u)
                if (u.gen != generation.get()) 0 else 1
            }
            if (u.gen == generation.get()) waitForDrain(at, u, written, sampleRate)
        } catch (t: Throwable) {
            Log.w(TAG, "bundled voice failed: ${t.message}")
        } finally {
            finish(u)
        }
    }

    private fun load(dir: String): OfflineTts? {
        if (ttsDir == dir) tts?.let { return it }
        try { tts?.release() } catch (_: Throwable) {}
        tts = null; ttsDir = null
        val dataDir = espeakDir() ?: return null
        val cfg = OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                vits = OfflineTtsVitsModelConfig(
                    model = "${BundledVoices.ASSET_ROOT}/$dir/model.onnx",
                    tokens = "${BundledVoices.ASSET_ROOT}/$dir/tokens.txt",
                    dataDir = dataDir,
                ),
                numThreads = THREADS,
                debug = false,
                provider = "cpu",
            ),
            maxNumSentences = 1,
        )
        val engine = OfflineTts(assetManager = app.assets, config = cfg)
        tts = engine; ttsDir = dir
        return engine
    }

    private fun trackFor(rate: Int): AudioTrack {
        track?.let { if (it.sampleRate == rate) { it.pause(); it.flush(); return it }; it.release() }
        val min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        val t = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(min, rate * 4 / 2))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        track = t
        return t
    }

    /** Writes without ever blocking for good: a stop (pause + flush) ends the loop. */
    private fun writeAll(at: AudioTrack, samples: FloatArray, u: Utterance): Int {
        var off = 0
        while (off < samples.size && u.gen == generation.get()) {
            val n = at.write(samples, off, samples.size - off, AudioTrack.WRITE_NON_BLOCKING)
            if (n < 0) break
            if (n == 0) Thread.sleep(10) else off += n
        }
        return off
    }

    /** Lets the last written audio play out before onDone, unless stopped. */
    private fun waitForDrain(at: AudioTrack, u: Utterance, frames: Long, rate: Int) {
        try {
            val deadline = System.currentTimeMillis() + frames * 1000 / rate.coerceAtLeast(1) + 2_000
            while (u.gen == generation.get() && System.currentTimeMillis() < deadline &&
                (at.playbackHeadPosition.toLong() and 0xFFFFFFFFL) < frames) Thread.sleep(20)
            if (u.gen == generation.get()) { at.pause(); at.flush() }
        } catch (_: Throwable) {}
    }

    /** espeak-ng-data must be a real folder: copied from the APK once per app version. */
    private fun espeakDir(): String? {
        val root = File(app.filesDir, "bundled-voices")
        val dest = File(root, BundledVoices.ESPEAK_DIR)
        val stamp = File(root, "copied.version")
        val version = appVersion()
        if (dest.isDirectory && stamp.isFile && stamp.readText() == version) return dest.absolutePath
        return try {
            dest.deleteRecursively()
            copyAssetDir(app.assets, "${BundledVoices.ASSET_ROOT}/${BundledVoices.ESPEAK_DIR}", dest)
            stamp.writeText(version)
            dest.absolutePath
        } catch (t: Throwable) {
            Log.w(TAG, "could not copy voice data: ${t.message}")
            null
        }
    }

    private fun appVersion(): String = try {
        val p = app.packageManager.getPackageInfo(app.packageName, 0)
        "${p.longVersionCode}-${p.lastUpdateTime}"
    } catch (_: Throwable) { "0" }

    private fun copyAssetDir(am: AssetManager, path: String, dest: File) {
        val children = am.list(path).orEmpty()
        if (children.isEmpty()) {
            dest.parentFile?.mkdirs()
            am.open(path).use { input -> dest.outputStream().use { input.copyTo(it) } }
            return
        }
        dest.mkdirs()
        for (c in children) copyAssetDir(am, "$path/$c", File(dest, c))
    }

    private fun finish(u: Utterance) {
        if (!u.finished.compareAndSet(false, true)) return
        if (current === u) current = null
        main.post { try { u.onDone() } catch (t: Throwable) { Log.w(TAG, "onDone: ${t.message}") } }
    }

    companion object {
        private const val TAG = "BundledTts"
        private val THREADS = Runtime.getRuntime().availableProcessors().coerceIn(1, 4)

        // Hindi and Telugu sample lines need native check.
        private val SAMPLES = mapOf(
            "en" to "Hello, I am Bharosa. I will help you with your phone.",
            "hi" to "नमस्ते, मैं भरोसा हूँ। मैं आपके फ़ोन में मदद के लिए हूँ।",
            "te" to "నమస్కారం, నేను భరోసా. మీ ఫోన్‌లో మీకు సహాయం చేస్తాను.",
        )
    }
}
