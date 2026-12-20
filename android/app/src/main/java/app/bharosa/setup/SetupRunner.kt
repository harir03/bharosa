package app.bharosa.setup

import android.app.Activity
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.ModelDownloadListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import app.bharosa.core.setup.FailReason
import app.bharosa.core.setup.GemmaDownload
import app.bharosa.core.setup.ItemState
import app.bharosa.core.setup.SetupId
import app.bharosa.core.setup.SetupItems
import app.bharosa.core.voice.LanguagePack
import app.bharosa.core.voice.PackState
import app.bharosa.model.CloudEngine
import app.bharosa.model.NativeGemmaEngine
import app.bharosa.model.PickedModel
import app.bharosa.service
import java.io.File
import java.util.Locale

/**
 * Fetches everything onboarding sets up (core/setup/SetupItems), each by the
 * phone's own service, never by Bharosa's network code:
 * - listening packs for te-IN, hi-IN, en-IN: Android 13+ asks the on-device
 *   recognizer what it has (checkRecognitionSupport) and to fetch what is
 *   missing (triggerModelDownload; with progress on Android 14+). Older
 *   Android can't tell, so those items are skipped with a readout line;
 * - voices: the text-to-speech engine says whether it has each one; a
 *   missing one opens the engine's own install page (ACTION_INSTALL_TTS_DATA),
 *   one at a time, and is read again when Bharosa comes back;
 * - the Gemma model file: the system DownloadManager saves it where an
 *   adb-pushed file goes (PickedModel.pushed), under a temporary name until
 *   complete, on Wi-Fi only by default; then [onModelFile] tells the app to load it;
 * - the cloud AI: one small labelled request through CloudEngine, only when it is on.
 *
 * [onChange] runs on the main thread after every change, for the screen.
 * Call [start] when the person taps Download everything, [resume] from
 * onResume, [retry] for a failed item, [destroy] when the screen goes.
 * Phone-only, untested.
 */
class SetupRunner(
    private val activity: Activity,
    private val onChange: (SetupItems) -> Unit,
    private val onModelFile: (File) -> Unit = {},
    /** The model file is several GB: by default it waits for Wi-Fi rather than use mobile data. */
    private val wifiOnly: Boolean = true,
) {
    val items = SetupItems()
    private val main = Handler(Looper.getMainLooper())
    private val prefs = activity.getSharedPreferences("setup", Context.MODE_PRIVATE)
    private val live = mutableListOf<SpeechRecognizer>()
    private var tts: TextToSpeech? = null
    @Volatile private var ttsReady: Boolean? = null
    private var destroyed = false
    private var started = false
    /** When Bharosa came back from a voice's install page (the voice may still be installing). */
    private var voiceBackAt = 0L
    private val now get() = SystemClock.elapsedRealtime()

    private val ticker = object : Runnable {
        override fun run() {
            if (destroyed) return
            pollGemma()
            pollVoices()
            items.tick(now)
            changed()
            if (!items.settled) main.postDelayed(this, 1_000)
        }
    }

    /** Checks every item (nothing is fetched yet). */
    fun check() {
        if (destroyed) return
        for (id in SetupId.entries) items.checking(id, now)
        checkSpeech()
        startTts()
        checkGemma()
        checkCloud()
        changed()
    }

    /** "Download everything": fetch what is missing, the background items together, voice pages one by one. */
    fun start() {
        if (destroyed) return
        started = true
        if (items.all.any { it.state == ItemState.UNKNOWN }) check()
        launchNeeded()
        main.removeCallbacks(ticker); main.post(ticker)
    }

    fun retry(id: SetupId) { if (items.retry(id)) { launchNeeded(); main.removeCallbacks(ticker); main.post(ticker) } }

    fun skip(id: SetupId) { items.skip(id); changed() }

    /** Bharosa is in front again: read the voices and the listening packs once more. */
    fun resume() {
        if (destroyed) return
        if (SetupId.entries.any { it.isVoice && items[it].state == ItemState.WORKING }) voiceBackAt = now
        checkSpeech()
        readVoices()
        if (started) launchNeeded()
        changed()
    }

    fun destroy() {
        destroyed = true
        main.removeCallbacksAndMessages(null)
        for (r in live.toList()) try { r.destroy() } catch (_: RuntimeException) { }
        live.clear()
        try { tts?.shutdown() } catch (_: RuntimeException) { }
        tts = null
    }

    private fun changed() { if (!destroyed) onChange(items) }

    private fun launchNeeded() {
        for (id in items.toStart()) {
            if (!items.started(id, now)) continue
            when {
                id.isSpeech -> fetchSpeech(id)
                id.isVoice -> openVoicePage(id)
                id == SetupId.GEMMA -> fetchGemma()
                id == SetupId.CLOUD_AI -> pingCloud()
            }
        }
        changed()
    }

    // ---- listening packs ---------------------------------------------------------

    private fun recognizeIntent(tag: String) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)

    private fun onDevice(): Boolean = Build.VERSION.SDK_INT >= 33 &&
        try { SpeechRecognizer.isOnDeviceRecognitionAvailable(activity) } catch (_: RuntimeException) { false }

    private fun checkSpeech() {
        val speech = SetupId.entries.filter { it.isSpeech }
        if (!onDevice()) {
            // Android 12 or older (or no on-device recognizer): it can't say; the phone's online listening is used.
            speech.forEach { if (!items[it].state.settled) items.skip(it) }
            return
        }
        for (id in speech) checkOne(id)
    }

    private fun drop(r: SpeechRecognizer) { if (live.remove(r)) main.post { try { r.destroy() } catch (_: RuntimeException) { } } }

    private fun checkOne(id: SetupId) {
        if (Build.VERSION.SDK_INT < 33) return
        val tag = id.langTag ?: return
        val r = try { SpeechRecognizer.createOnDeviceSpeechRecognizer(activity) } catch (_: RuntimeException) { return }
        live += r
        var done = false
        fun end(state: PackState?) {
            if (done) return
            done = true
            drop(r)
            if (destroyed || state == null) return
            when (state) {
                PackState.READY -> items.checked(id, have = true, canGet = false, nowMs = now)
                PackState.CAN_DOWNLOAD -> items.checked(id, have = false, canGet = true, nowMs = now)
                PackState.DOWNLOADING -> { items.checked(id, have = false, canGet = true, nowMs = now); items.started(id, now) }
                else -> items.checked(id, have = false, canGet = false, nowMs = now)
            }
            if (started) launchNeeded() else changed()
        }
        try {
            r.checkRecognitionSupport(recognizeIntent(tag), activity.mainExecutor, object : RecognitionSupportCallback {
                override fun onSupportResult(s: RecognitionSupport) {
                    end(LanguagePack.speechState(tag, s.installedOnDeviceLanguages, s.pendingOnDeviceLanguages,
                        s.supportedOnDeviceLanguages, s.onlineLanguages))
                }
                override fun onError(error: Int) { end(PackState.UNKNOWN) }
            })
        } catch (_: RuntimeException) { end(PackState.UNKNOWN); return }
        main.postDelayed({ end(null) }, 8_000)
    }

    private fun fetchSpeech(id: SetupId) {
        if (Build.VERSION.SDK_INT < 33) { items.finished(id, false, FailReason.ENGINE, now); return }
        val tag = id.langTag ?: return
        val r = try { SpeechRecognizer.createOnDeviceSpeechRecognizer(activity) } catch (_: RuntimeException) {
            items.finished(id, false, FailReason.ENGINE, now); return
        }
        live += r
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                r.triggerModelDownload(recognizeIntent(tag), activity.mainExecutor, object : ModelDownloadListener {
                    override fun onProgress(completedPercent: Int) { items.progress(id, completedPercent.toLong(), 100); changed() }
                    override fun onSuccess() { items.finished(id, true, nowMs = now); drop(r); changed() }
                    override fun onScheduled() { changed() }   // waits for the phone's own conditions (Wi-Fi, charging)
                    override fun onError(error: Int) {
                        items.finished(id, false, if (error == SpeechRecognizer.ERROR_NETWORK || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT) FailReason.NO_NETWORK else FailReason.ENGINE, now)
                        drop(r); changed()
                    }
                })
            } else {
                r.triggerModelDownload(recognizeIntent(tag))
                // Android 13 says nothing back: read the support list again until it shows the language.
                main.postDelayed({ drop(r) }, 15_000)
                pollSpeech(id, 0)
            }
        } catch (_: RuntimeException) { drop(r); items.finished(id, false, FailReason.ENGINE, now) }
    }

    private fun pollSpeech(id: SetupId, n: Int) {
        main.postDelayed({
            if (destroyed || items[id].state != ItemState.WORKING) return@postDelayed
            checkOne(id)
            if (n < 200) pollSpeech(id, n + 1)
        }, 6_000)
    }

    // ---- voices ------------------------------------------------------------------

    private fun installVoice() = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
    private fun resolves(i: Intent) = try { activity.packageManager.resolveActivity(i, 0) != null } catch (_: RuntimeException) { false }

    private fun startTts() {
        if (tts != null) { readVoices(); return }
        tts = try {
            TextToSpeech(activity) { st -> main.post { ttsReady = st == TextToSpeech.SUCCESS; readVoices() } }
        } catch (_: RuntimeException) { ttsReady = false; readVoices(); null }
    }

    private fun readVoices() {
        val t = tts
        for (id in SetupId.entries.filter { it.isVoice }) {
            val tag = id.langTag ?: continue
            // A voice packed in the APK is already there: nothing to install (it works without the engine too).
            if (app.bharosa.voice.SpokenVoice.packedFor(activity, tag) != null) { items.checked(id, have = true, canGet = false, nowMs = now); continue }
            if (ttsReady == false || t == null) { if (ttsReady == false) items.checked(id, false, false, now); continue }
            if (ttsReady != true) continue
            val code = try { t.isLanguageAvailable(Locale.forLanguageTag(tag)) } catch (_: RuntimeException) { TextToSpeech.LANG_NOT_SUPPORTED }
            // Any installed voice of the language counts (en-US for English), not only the en-IN locale
            // (Hari, 20 Dec: "it asks me to install English" on a phone with an English voice).
            val have = app.bharosa.voice.SpokenVoice.hasVoice(activity, t, Locale.forLanguageTag(tag))
            items.checked(id, have = have,
                canGet = !have && code == TextToSpeech.LANG_MISSING_DATA && resolves(installVoice()), nowMs = now)
        }
    }

    private fun openVoicePage(id: SetupId) {
        try { activity.startActivity(installVoice()) } catch (_: ActivityNotFoundException) {
            items.finished(id, false, FailReason.ENGINE, now)
        } catch (_: SecurityException) { items.finished(id, false, FailReason.ENGINE, now) }
    }

    /** After the person came back from a voice page: give the engine 45 s to finish, then call it not done (they can try again). */
    private fun pollVoices() {
        if (voiceBackAt == 0L) return
        readVoices()
        val working = SetupId.entries.filter { it.isVoice && items[it].state == ItemState.WORKING }
        if (working.isEmpty()) { voiceBackAt = 0L; if (started) launchNeeded(); return }
        if (now - voiceBackAt > 45_000) {
            working.forEach { items.finished(it, false, FailReason.REFUSED, now) }
            voiceBackAt = 0L
            if (started) launchNeeded()
        }
    }

    // ---- the Gemma model file ------------------------------------------------------

    private val model by lazy { PickedModel(activity) }
    private val dm by lazy { activity.service<DownloadManager>() }
    private fun partial() = File(activity.getExternalFilesDir(null), GemmaDownload.PARTIAL)

    /** Is an on-phone engine in this build at all (the Kotlin one or the native one)? */
    private fun engineInBuild(): Boolean =
        (try { Class.forName("app.bharosa.model.GemmaEngine"); true } catch (_: Throwable) { false }) || NativeGemmaEngine.present(activity)

    private fun checkGemma() {
        when {
            model.there -> items.checked(SetupId.GEMMA, have = true, canGet = false, nowMs = now)
            !engineInBuild() -> items.checked(SetupId.GEMMA, have = false, canGet = false, nowMs = now)
            prefs.getLong(KEY_DL, -1L) >= 0 -> {   // a download from before is still going
                items.checked(SetupId.GEMMA, have = false, canGet = true, nowMs = now)
                items.started(SetupId.GEMMA, now)
                main.removeCallbacks(ticker); main.post(ticker)
            }
            else -> items.checked(SetupId.GEMMA, have = false, canGet = true, nowMs = now)
        }
    }

    private fun fetchGemma() {
        try {
            partial().delete()
            val req = DownloadManager.Request(Uri.parse(GemmaDownload.URL))
                .setTitle("Gemma model for Bharosa")
                .setDescription(app.bharosa.core.model.GemmaPrompt.FILE)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                .setDestinationInExternalFilesDir(activity, null, GemmaDownload.PARTIAL)
                .setAllowedOverMetered(!wifiOnly)
                .setAllowedOverRoaming(false)
            prefs.edit().putLong(KEY_DL, dm.enqueue(req)).apply()
        } catch (_: RuntimeException) {
            items.finished(SetupId.GEMMA, false, FailReason.ENGINE, now)
        }
    }

    private fun pollGemma() {
        val id = prefs.getLong(KEY_DL, -1L)
        if (id < 0 || items[SetupId.GEMMA].state != ItemState.WORKING) return
        val (status, reason, done, total) = try {
            dm.query(DownloadManager.Query().setFilterById(id))?.use { c ->
                if (!c.moveToFirst()) null
                else listOf(
                    c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)).toLong(),
                    c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)).toLong(),
                    c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                    c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)),
                )
            }
        } catch (_: RuntimeException) { null } ?: run {
            // The download is gone (cleared by the person): call it failed so it can be tried again.
            prefs.edit().remove(KEY_DL).apply()
            items.finished(SetupId.GEMMA, false, FailReason.UNKNOWN, now)
            return
        }
        items.progress(SetupId.GEMMA, done, total.takeIf { it > 0 }, now)
        val end = GemmaDownload.end(status.toInt(), reason.toInt()) ?: return
        prefs.edit().remove(KEY_DL).apply()
        if (!end.first) { partial().delete(); items.finished(SetupId.GEMMA, false, end.second, now); return }
        val target = place(activity) ?: run { items.finished(SetupId.GEMMA, false, FailReason.UNKNOWN, now); return }
        items.finished(SetupId.GEMMA, true, nowMs = now)
        onModelFile(target)
    }

    // ---- the cloud AI ----------------------------------------------------------------

    private fun checkCloud() {
        if (!CloudEngine.enabled(activity)) items.checked(SetupId.CLOUD_AI, have = false, canGet = false, nowMs = now)
        else items.checked(SetupId.CLOUD_AI, have = false, canGet = true, nowMs = now)
    }

    /** One small request to the labelled cloud AI, off the main thread: a reply means it is connected. */
    private fun pingCloud() {
        Thread {
            val reply = try {
                CloudEngine(activity).askWith(PING_SYSTEM, "ping", PING_SCHEMA, 16)
            } catch (_: Exception) { null }
            main.post {
                if (destroyed) return@post
                if (reply != null) items.finished(SetupId.CLOUD_AI, true, nowMs = now)
                else items.finished(SetupId.CLOUD_AI, false, FailReason.NO_NETWORK, now)
                changed()
            }
        }.apply { isDaemon = true }.start()
    }

    companion object {
        /**
         * A Gemma download that ended while no SetupRunner was alive (review, 20 Dec).
         * Only [pollGemma] moved the finished file into place, so leaving setup while
         * the 2.5 GB file was still downloading left it unused as a .part file for good.
         * Call when no SetupRunner runs (it would race this one). The model file once it
         * is in place, else null: no download, still running, failed or gone.
         */
        fun adoptFinishedGemma(ctx: Context): File? {
            val prefs = ctx.getSharedPreferences("setup", Context.MODE_PRIVATE)
            val id = prefs.getLong(KEY_DL, -1L)
            if (id < 0) return null
            val row = try {
                ctx.getSystemService(DownloadManager::class.java)?.query(DownloadManager.Query().setFilterById(id))?.use { c ->
                    if (!c.moveToFirst()) null
                    else c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) to c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                }
            } catch (_: RuntimeException) { return null }   // can't tell now; asked again next time
            if (row == null) { prefs.edit().remove(KEY_DL).apply(); return null }   // the download was cleared
            val end = GemmaDownload.end(row.first, row.second) ?: return null      // still running
            prefs.edit().remove(KEY_DL).apply()
            if (!end.first) { File(ctx.getExternalFilesDir(null), GemmaDownload.PARTIAL).delete(); return null }
            return place(ctx)
        }

        /** The finished .part file moved to the model's place; null (and the .part deleted) when it is missing, too small or can't be moved. */
        private fun place(ctx: Context): File? {
            val part = File(ctx.getExternalFilesDir(null), GemmaDownload.PARTIAL)
            val target = PickedModel(ctx).pushed
            val ok = part.isFile && GemmaDownload.keep(part.length()) && run {
                target.parentFile?.mkdirs()
                target.delete()
                part.renameTo(target)
            }
            if (!ok) { part.delete(); return null }
            return target
        }

        private const val KEY_DL = "gemma_download_id"
        private const val PING_SYSTEM = "Connection check. Reply only with JSON {\"ok\": true}."
        private const val PING_SCHEMA = "{\"type\":\"object\",\"properties\":{\"ok\":{\"type\":\"boolean\"}},\"required\":[\"ok\"]}"
    }
}
