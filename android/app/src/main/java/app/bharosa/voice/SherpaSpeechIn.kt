package app.bharosa.voice

import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import app.bharosa.Lang
import app.bharosa.core.voice.AsrKind
import app.bharosa.core.voice.AsrLookup
import app.bharosa.core.voice.Endpointer
import app.bharosa.core.voice.Engine
import app.bharosa.core.voice.EngineChoice
import app.bharosa.core.voice.ListenLimits
import app.bharosa.core.voice.ListenTiming
import app.bharosa.core.voice.ModelLayout
import app.bharosa.core.voice.ModelStore
import app.bharosa.core.voice.Verdict
import app.bharosa.core.voice.chooseEngine
import app.bharosa.core.voice.isLoud
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineNemoEncDecCtcModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutionException
import java.util.concurrent.Future
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.ThreadFactory
import java.util.concurrent.TimeUnit

/**
 * Offline speech in with sherpa-onnx: AudioRecord at 16 kHz mono, Silero VAD
 * (or an energy gate when silero_vad.onnx is missing) to find the end of the
 * utterance, then IndicConformer (NeMo CTC or transducer) decodes it.
 *
 * PHONE-ONLY, UNTESTED. Compiled on the cloud computer against android-all and
 * the sherpa-onnx Kotlin API at the pinned commit; never run. Needs on the phone:
 * libsherpa-onnx-jni.so + libonnxruntime.so in the APK and a model folder
 * (tools/models/README.md). Use it through [AutoSpeechIn], which falls back
 * to [app.bharosa.Ear] whenever [choice] says sherpa can't be used.
 *
 * Threads: recording and VAD run on one thread ("bharosa-mic"); model load
 * and decode on another ("bharosa-asr"), so the model loads while the person
 * is already speaking. Nothing heavy runs on the main thread.
 *
 * Caller must hold RECORD_AUDIO (MainActivity checks it before listening).
 */
class SherpaSpeechIn(
    private val ctx: Context,
    private val log: (String) -> Unit,
    private val roots: () -> List<File> = { Voices.modelRoots(ctx) },
    private val limits: ListenLimits = ListenLimits(),
    /** Free the recognizer (350 to 900 MB, stack.md section 7) after this long without a listen. */
    private val idleUnloadMs: Long = 5 * 60_000L,
) : SpeechIn {

    private val main = Handler(Looper.getMainLooper())
    private val mic = single("bharosa-mic")
    private val asr = single("bharosa-asr")
    private val nativeLibs by lazy { Voices.nativeLibsPresent(ctx) }

    /** Changed only on the main thread; read everywhere. */
    @Volatile private var session = 0
    @Volatile override var lastTiming: ListenTiming? = null
        private set

    /** Load failures in this process, by model folder. */
    private val loadErrors = ConcurrentHashMap<String, String>()
    @Volatile private var loadingDir: String? = null
    @Volatile private var loadedDir: String? = null
    @Volatile private var released = false

    // Touched only on the asr thread.
    private var loaded: Loaded? = null
    private var unloadToken = 0

    // Touched only on the mic thread.
    private var vad: Vad? = null
    private var vadTried = false

    private class Loaded(val dir: String, val model: AsrLookup.Found, val recognizer: OfflineRecognizer)

    private class Recorded(val samples: FloatArray?, val verdict: Verdict, val speechEndedAt: Long?, val audioMs: Long)

    // ---- choosing -------------------------------------------------------

    fun lookup(lang: Lang): AsrLookup = ModelStore.findAsr(roots(), lang.code)

    /** Whether sherpa can serve [lang] right now, and why (pure decision in core). */
    fun choice(lang: Lang): EngineChoice {
        val l = lookup(lang)
        val dir = (l as? AsrLookup.Found)?.dir?.path
        // One unfinished load may be the app being swiped away; two in a row is treated as a crash.
        val crashed = dir != null && dir != loadingDir && dir != loadedDir &&
            ModelStore.unfinishedLoads(File(dir, ModelLayout.LOADING_MARKER)) >= 2
        return chooseEngine(l, nativeLibs, crashed, dir?.let { loadErrors[it] })
    }

    override val available: Boolean get() = Lang.entries.any { choice(it).engine == Engine.SHERPA }

    override fun engineFor(lang: Lang): String {
        val c = choice(lang)
        if (c.engine != Engine.SHERPA) return "sherpa-onnx not used: ${c.why}"
        val v = if (ModelStore.findVad(roots()) != null) "Silero VAD" else "energy gate (no ${ModelLayout.VAD_FILE})"
        return "sherpa-onnx (${c.why}, $v, cap ${limits.maxMs / 1000} s, ${threads()} threads, ${lang.tag})"
    }

    // ---- listening ------------------------------------------------------

    /** Loads the model for [lang] in the background so the first listen is quick. */
    override fun prepare(lang: Lang) {
        val l = lookup(lang) as? AsrLookup.Found ?: return
        if (choice(lang).engine != Engine.SHERPA) return
        asr.execute {
            try {
                val ms = ensureLoaded(l)
                if (ms != null) log("Speech model ready: ${l.label} ($ms ms)")
            } catch (_: Throwable) { /* logged in ensureLoaded */ }
        }
    }

    override fun listen(lang: Lang, onText: (String?) -> Unit) {
        if (released) { main.post { onText(null) }; return }
        val c = choice(lang)
        val model = lookup(lang) as? AsrLookup.Found
        val my = ++session
        if (c.engine != Engine.SHERPA || model == null) {
            log("sherpa-onnx can't listen in ${lang.tag}: ${c.why}")
            post(my) { onText(null) }
            return
        }
        val t0 = SystemClock.elapsedRealtime()
        log("Listening (sherpa-onnx, ${model.label}, ${lang.tag}, up to ${limits.maxMs / 1000} s)")
        val load: Future<Long?> = asr.submit<Long?> { ensureLoaded(model) }
        val level = app.bharosa.entry.Level.start()
        mic.execute {
            val rec = try {
                record(my)
            } catch (e: Exception) {
                log("Microphone failed: ${e.javaClass.simpleName}: ${e.message}")
                null
            } finally {
                app.bharosa.entry.Level.end(level)
            }
            if (session != my) return@execute
            if (rec?.samples == null) {
                val v = rec?.verdict ?: Verdict.NO_SPEECH
                lastTiming = ListenTiming(Engine.SHERPA, SystemClock.elapsedRealtime() - t0, verdict = v)
                log(if (rec == null) "Nothing recorded" else "No speech heard (${lastTiming?.totalMs} ms)")
                post(my) { onText(null) }
                return@execute
            }
            asr.execute { decode(my, t0, rec, load, onText) }
        }
    }

    override fun stop() {
        session++
        app.bharosa.entry.Level.end()
    }

    /** Stops listening and frees the model, the VAD and both threads. The object can't be used after. */
    fun release() {
        if (released) return
        released = true
        session++
        mic.execute { vad?.release(); vad = null }
        asr.execute { loaded?.recognizer?.release(); loaded = null; loadedDir = null }
        mic.shutdown(); asr.shutdown()
    }

    // ---- mic thread -----------------------------------------------------

    private fun record(my: Int): Recorded {
        val rate = limits.sampleRate
        val minBuf = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuf <= 0) throw IllegalStateException("AudioRecord.getMinBufferSize returned $minBuf")
        // The caller logs this and answers "nothing recorded"; the microphone permission is optional.
        if (ctx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            throw SecurityException("microphone permission not granted")
        val ar = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION, rate,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
            maxOf(minBuf, rate / 5 * 2), // at least 200 ms of 16-bit samples
        )
        if (ar.state != AudioRecord.STATE_INITIALIZED) {
            ar.release()
            throw IllegalStateException("AudioRecord did not initialise (mic busy or no permission)")
        }
        val v = vadOrNull()
        v?.reset()
        val window = 512 // Silero's window at 16 kHz, 32 ms
        val chunk = ShortArray(window)
        val floats = FloatArray(window)
        val audio = FloatArray(limits.maxSamples)
        val ep = Endpointer(limits)
        var verdict = Verdict.CONTINUE
        var verdictAt = 0L
        try {
            ar.startRecording()
            while (session == my && verdict == Verdict.CONTINUE) {
                val n = ar.read(chunk, 0, window)
                if (n <= 0) { log("Microphone read error $n"); break }
                val room = minOf(n, audio.size - ep.total)
                for (i in 0 until n) floats[i] = chunk[i] / 32768.0f
                app.bharosa.entry.Level.samples(floats, n)
                if (room > 0) System.arraycopy(floats, 0, audio, ep.total, room)
                val speech = if (v != null) {
                    v.acceptWaveform(if (n == window) floats else floats.copyOf(n))
                    val s = v.isSpeechDetected()
                    while (!v.empty()) v.pop() // we keep our own buffer; drop VAD segments
                    s
                } else {
                    isLoud(floats, 0, n)
                }
                verdict = ep.feed(room, speech)
                if (verdict != Verdict.CONTINUE) verdictAt = SystemClock.elapsedRealtime()
            }
        } finally {
            try { ar.stop() } catch (_: IllegalStateException) {}
            ar.release()
        }
        val audioMs = ep.total * 1000L / limits.sampleRate
        if (session != my) return Recorded(null, Verdict.NO_SPEECH, null, audioMs)
        val range = ep.range()
        if (verdict == Verdict.NO_SPEECH || verdict == Verdict.CONTINUE || range == null) {
            return Recorded(null, if (verdict == Verdict.CONTINUE) Verdict.NO_SPEECH else verdict, null, audioMs)
        }
        val lastSpeech = ep.lastSpeech ?: ep.total
        val endedAt = verdictAt - (ep.total - lastSpeech) * 1000L / limits.sampleRate
        val samples = audio.copyOfRange(range.first, range.last + 1)
        return Recorded(samples, verdict, endedAt, samples.size * 1000L / limits.sampleRate)
    }

    private fun vadOrNull(): Vad? {
        if (vadTried) return vad
        vadTried = true
        val f = ModelStore.findVad(roots())
        if (f == null) {
            log("No ${ModelLayout.VAD_DIR}/${ModelLayout.VAD_FILE}: an energy gate ends the utterance instead")
            return null
        }
        vad = try {
            Vad(
                assetManager = null,
                config = VadModelConfig(
                    sileroVadModelConfig = SileroVadModelConfig(
                        model = f.path,
                        threshold = 0.5f,
                        minSilenceDuration = 0.25f,
                        minSpeechDuration = 0.25f,
                        windowSize = 512,
                        maxSpeechDuration = limits.maxMs / 1000f + 1f, // our Endpointer caps first
                    ),
                    sampleRate = limits.sampleRate,
                    numThreads = 1,
                    provider = "cpu",
                ),
            )
        } catch (e: Throwable) {
            log("Silero VAD failed to load (${e.javaClass.simpleName}: ${e.message}); using the energy gate")
            null
        }
        return vad
    }

    // ---- asr thread -----------------------------------------------------

    /** Returns the load time in ms if it loaded now, null if already loaded; throws if it can't load. */
    private fun ensureLoaded(model: AsrLookup.Found): Long? {
        unloadToken++
        val dir = model.dir.path
        val cur = loaded
        if (cur != null && cur.dir == dir && cur.model.files == model.files) return null
        loadErrors[dir]?.let { throw IllegalStateException(it) }
        cur?.recognizer?.release()
        loaded = null; loadedDir = null
        val marker = File(model.dir, ModelLayout.LOADING_MARKER)
        loadingDir = dir
        try { marker.writeText("${ModelStore.unfinishedLoads(marker) + 1}\n") } catch (_: Exception) {}
        val t = SystemClock.elapsedRealtime()
        try {
            val f = model.files
            val mc = OfflineModelConfig(
                tokens = model.path(f.tokens),
                numThreads = threads(),
                provider = "cpu",
                modelType = f.kind.sherpaModelType,
                debug = false,
            )
            when (f.kind) {
                AsrKind.NEMO_CTC -> mc.nemo = OfflineNemoEncDecCtcModelConfig(model = model.path(f.model!!))
                AsrKind.NEMO_TRANSDUCER -> mc.transducer = OfflineTransducerModelConfig(
                    encoder = model.path(f.encoder!!), decoder = model.path(f.decoder!!), joiner = model.path(f.joiner!!),
                )
            }
            val config = OfflineRecognizerConfig(
                featConfig = FeatureConfig(sampleRate = limits.sampleRate, featureDim = model.featureDim),
                modelConfig = mc,
                decodingMethod = "greedy_search",
            )
            val r = OfflineRecognizer(assetManager = null, config = config)
            loaded = Loaded(dir, model, r)
            loadedDir = dir
            return SystemClock.elapsedRealtime() - t
        } catch (e: Throwable) {
            // UnsatisfiedLinkError (no .so), ExceptionInInitializerError, or the API's require() on a bad config.
            val why = "${e.javaClass.simpleName}: ${e.message}"
            loadErrors[dir] = why
            log("Speech model ${model.label} failed to load: $why. Using Android's recognizer from now on.")
            throw e
        } finally {
            try { marker.delete() } catch (_: Exception) {}
            loadingDir = null
        }
    }

    private fun decode(my: Int, t0: Long, rec: Recorded, load: Future<Long?>, onText: (String?) -> Unit) {
        if (session != my) return
        val loadMs = try {
            load.get()
        } catch (e: ExecutionException) {
            post(my) { onText(null) }
            return
        }
        val l = loaded ?: run { post(my) { onText(null) }; return }
        val t = SystemClock.elapsedRealtime()
        val text = try {
            val stream = l.recognizer.createStream()
            try {
                stream.acceptWaveform(rec.samples!!, limits.sampleRate)
                l.recognizer.decode(stream)
                l.recognizer.getResult(stream).text.trim()
            } finally {
                stream.release()
            }
        } catch (e: Exception) {
            log("Decode failed: ${e.javaClass.simpleName}: ${e.message}")
            ""
        }
        val now = SystemClock.elapsedRealtime()
        val timing = ListenTiming(
            Engine.SHERPA,
            totalMs = now - t0,
            afterSpeechMs = rec.speechEndedAt?.let { now - it },
            loadMs = loadMs,
            audioMs = rec.audioMs,
            decodeMs = now - t,
            verdict = rec.verdict,
        )
        lastTiming = timing
        log(timing.line())
        scheduleUnload()
        post(my) { onText(text.ifBlank { null }) }
    }

    private fun scheduleUnload() {
        val token = ++unloadToken
        asr.schedule({
            if (token == unloadToken && loaded != null) {
                log("Speech model unloaded after ${idleUnloadMs / 1000} s idle: ${loaded?.model?.label}")
                loaded?.recognizer?.release(); loaded = null; loadedDir = null
            }
        }, idleUnloadMs, TimeUnit.MILLISECONDS)
    }

    // ---- helpers --------------------------------------------------------

    /** stack.md: 2 to 4 CPU threads for speech. */
    private fun threads() = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)

    private fun post(my: Int, block: () -> Unit) {
        main.post { if (session == my) block() }
    }

    private fun single(name: String) = ScheduledThreadPoolExecutor(1, ThreadFactory { r ->
        Thread(r, name).apply { isDaemon = true }
    }).apply {
        removeOnCancelPolicy = true
        executeExistingDelayedTasksAfterShutdownPolicy = false
    }
}
