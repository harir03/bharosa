package app.bharosa.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.LinearLayout
import app.bharosa.Lang
import app.bharosa.core.fix.Tri
import app.bharosa.core.flow.Words
import app.bharosa.core.voice.LanguagePack
import app.bharosa.core.voice.PackState
import app.bharosa.voice.SpeechOut

/**
 * The three languages and whether this phone can hear and speak each one
 * without the internet, with a Download button where something is missing.
 *
 * Bharosa has no INTERNET permission and downloads nothing itself. Listening:
 * on Android 13+ it asks the phone's on-device recognizer what it has
 * (checkRecognitionSupport) and, on Download, asks Android to fetch the
 * language (triggerModelDownload), as the phone's own settings would. On
 * older Android it can't tell, so it offers the phone's speech settings.
 * Speaking: the text-to-speech engine says whether it has a voice, and
 * Download opens the engine's own "install voice data" page.
 *
 * Used on the onboarding's Languages step and from the home screen menu:
 * `LanguageCard(activity, lang, voiceOut).view()`, then `refresh()` when the
 * screen comes back, and `destroy()` when it goes away (recognizers made for
 * the checks are also destroyed by themselves once they answer).
 *
 * Phone-only, untested: which languages the on-device recognizer offers, and
 * whether it asks before downloading, differ between phones.
 */
class LanguageCard(
    private val activity: Activity,
    lang: Lang,
    private val voiceOut: SpeechOut?,
    /** Called on the main thread when a state changes (the onboarding updates its white button). */
    private val onChange: () -> Unit = {},
) {
    /** The language the card's own words are in (the chosen one). */
    var lang: Lang = lang
        set(v) { field = v; render() }

    private val k = Kit(activity)
    private val main = Handler(Looper.getMainLooper())
    /** Destroys recognizers that have answered; never cleared, so none is left bound. */
    private val reaper = Handler(Looper.getMainLooper())
    private val speech = mutableMapOf<Lang, PackState>()
    private val live = mutableListOf<SpeechRecognizer>()
    private var root: LinearLayout? = null
    /** Bumped by refresh() and destroy(), so a late answer from an older check is dropped. */
    private var gen = 0
    private var destroyed = false
    private var voicePolls = 0

    private fun Tri.pick(l: Lang) = when (l) { Lang.TE -> te; Lang.HI -> hi; Lang.EN -> en }
    private fun Words.pick(l: Lang) = get(l.tag)

    fun view(): View {
        destroyed = false
        val col = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        root = col
        render()
        refresh()
        return col
    }

    /** Reads every state again. Call when the screen comes back (from a download page or the speech settings). */
    fun refresh() {
        if (destroyed) return
        val my = ++gen
        voicePolls = 0
        for (l in Lang.entries) {
            if (Build.VERSION.SDK_INT >= 33 && onDeviceAvailable()) check(l, my)
            else speech[l] = PackState.UNKNOWN
        }
        render()
        pollVoice(my)
    }

    /** True if the phone can fetch something missing for [l]: listening it offers to download, or a voice. */
    fun missing(l: Lang): Boolean = canFetchSpeech(l) || canFetchVoice(l)

    /** Fetches what is missing for [l]: listening first, then the voice. */
    fun download(l: Lang) {
        when {
            canFetchSpeech(l) -> fetchSpeech(l)
            canFetchVoice(l) -> openSafely(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
        }
    }

    fun destroy() {
        destroyed = true
        gen++
        main.removeCallbacksAndMessages(null)
        for (r in live.toList()) r.destroy()
        live.clear()
    }

    // ---- Listening ----

    private fun onDeviceAvailable(): Boolean =
        Build.VERSION.SDK_INT >= 31 && try { SpeechRecognizer.isOnDeviceRecognitionAvailable(activity) } catch (_: RuntimeException) { false }

    private fun recognizeIntent(l: Lang) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, l.tag)

    private fun drop(r: SpeechRecognizer) {
        if (live.remove(r)) reaper.post { r.destroy() }
    }

    private fun check(l: Lang, my: Int) {
        if (Build.VERSION.SDK_INT < 33) return
        val r = try { SpeechRecognizer.createOnDeviceSpeechRecognizer(activity) } catch (_: RuntimeException) {
            speech[l] = PackState.UNKNOWN; return
        }
        live += r
        var finished = false
        fun end(state: PackState?) {
            if (finished) return
            finished = true
            drop(r)
            if (my != gen || destroyed) return
            if (state != null) speech[l] = state
            render(); onChange()
        }
        try {
            r.checkRecognitionSupport(recognizeIntent(l), activity.mainExecutor, object : RecognitionSupportCallback {
                override fun onSupportResult(s: RecognitionSupport) {
                    end(LanguagePack.speechState(l.tag, s.installedOnDeviceLanguages, s.pendingOnDeviceLanguages,
                        s.supportedOnDeviceLanguages, s.onlineLanguages))
                }
                override fun onError(error: Int) { end(PackState.UNKNOWN) }
            })
        } catch (_: RuntimeException) { end(PackState.UNKNOWN); return }
        // No answer in 8 s: keep what was known before and let the recognizer go.
        main.postDelayed({ end(speech[l] ?: PackState.UNKNOWN) }, 8_000)
    }

    private fun fetchSpeech(l: Lang) {
        if (Build.VERSION.SDK_INT < 33) return
        val r = try { SpeechRecognizer.createOnDeviceSpeechRecognizer(activity) } catch (_: RuntimeException) { return }
        live += r
        try { r.triggerModelDownload(recognizeIntent(l)) } catch (_: RuntimeException) { drop(r); return }
        speech[l] = PackState.DOWNLOADING
        render(); onChange()
        // The download runs in the phone's speech service; this recognizer only asked for it.
        main.postDelayed({ drop(r) }, 15_000)
        main.postDelayed({ refresh() }, 6_000)
    }

    private fun canFetchSpeech(l: Lang) = Build.VERSION.SDK_INT >= 33 && speech[l] == PackState.CAN_DOWNLOAD

    private fun speechSettings() = Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)

    // ---- Speaking ----

    private fun installVoice() = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)

    private fun canFetchVoice(l: Lang) = voiceOut?.hasVoice(l) == false && resolves(installVoice())

    /** The engine starts in the background, so "can't tell yet" is read again for about 10 s. */
    private fun pollVoice(my: Int) {
        val out = voiceOut ?: return
        if (Lang.entries.none { out.hasVoice(it) == null } || out.ready == false || voicePolls >= 10) return
        voicePolls++
        main.postDelayed({ if (my == gen && !destroyed) { render(); onChange(); pollVoice(my) } }, 1_000)
    }

    // ---- Screen ----

    private fun resolves(i: Intent) = try { activity.packageManager.resolveActivity(i, 0) != null } catch (_: RuntimeException) { false }

    private fun openSafely(i: Intent) {
        try { activity.startActivity(i) } catch (_: ActivityNotFoundException) { } catch (_: SecurityException) { }
    }

    private fun render() {
        val col = root ?: return
        col.removeAllViews()
        val ui = lang
        for (l in Lang.entries) {
            val card = k.card(k.card, 16)
            card.addView(k.text((if (l == ui) "✓ " else "") + l.label, 24f, bold = true).apply {
                if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
                if (l == ui) contentDescription = l.label + ", " + CHOSEN.pick(ui)
            })

            val state = speech[l] ?: PackState.UNKNOWN
            val (hear, offer) = LanguagePack.speechLine(state)
            card.addView(k.text(hear.pick(ui), 20f, color = if (state == PackState.READY) k.onSurface else k.muted).apply { setPadding(0, k.dp(10), 0, k.dp(6)) })
            when {
                offer && Build.VERSION.SDK_INT >= 33 ->
                    card.addView(k.button(DOWNLOAD_LISTENING.pick(ui), Kit.Style.TONAL, 20f) { fetchSpeech(l) }, k.matchWrap(4))
                state == PackState.UNKNOWN && resolves(speechSettings()) ->
                    card.addView(k.button(SPEECH_SETTINGS.pick(ui), Kit.Style.TONAL, 20f) { openSafely(speechSettings()) }, k.matchWrap(4))
            }

            voiceOut?.let { out ->
                if (out.ready == false) {
                    card.addView(k.text(NO_ENGINE.pick(ui), 20f, color = k.muted).apply { setPadding(0, k.dp(12), 0, k.dp(6)) })
                } else {
                    val has = out.hasVoice(l)
                    val (say, voiceOffer) = LanguagePack.voiceLine(has)
                    card.addView(k.text(say.pick(ui), 20f, color = if (has == true) k.onSurface else k.muted).apply { setPadding(0, k.dp(12), 0, k.dp(6)) })
                    if (voiceOffer && resolves(installVoice())) {
                        card.addView(k.button(DOWNLOAD_VOICE.pick(ui), Kit.Style.TONAL, 20f) { openSafely(installVoice()) }, k.matchWrap(4))
                    }
                }
            }
            col.addView(card, k.matchWrap(12))
        }
    }

    companion object {
        val DOWNLOAD_LISTENING = Words("Download listening", "सुनना डाउनलोड करें", "వినడం డౌన్‌లోడ్ చేయండి")     // needs native check
        val DOWNLOAD_VOICE = Words("Download voice", "आवाज़ डाउनलोड करें", "గొంతు డౌన్‌లోడ్ చేయండి")          // needs native check
        val SPEECH_SETTINGS = Words("Open speech settings", "आवाज़ सेटिंग खोलें", "స్పీచ్ సెట్టింగ్స్ తెరవండి")   // needs native check
        val NO_ENGINE = Words("Speaking: no text-to-speech on this phone", "बोलना: इस फ़ोन पर बोलने वाली सेवा नहीं", "మాట్లాడటం: ఈ ఫోన్‌లో మాట్లాడే సేవ లేదు")  // needs native check
        val CHOSEN = Words("chosen", "चुनी हुई", "ఎంచుకున్నది")   // needs native check
    }
}
