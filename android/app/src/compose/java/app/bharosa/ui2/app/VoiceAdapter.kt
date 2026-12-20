package app.bharosa.ui2.app

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import app.bharosa.core.voice.GetVoice
import app.bharosa.core.voice.SpeechPace
import app.bharosa.core.voice.VoiceChoice
import app.bharosa.core.voice.VoiceOption
import app.bharosa.core.voice.VoiceWords
import app.bharosa.ui2.contracts.Unsubscribe
import app.bharosa.ui2.contracts.VoiceChooser
import app.bharosa.ui2.contracts.VoiceListState
import app.bharosa.ui2.contracts.VoiceStep
import app.bharosa.voice.SpokenVoice
import java.util.Locale

/**
 * "Choose your voice": lists the phone's TextToSpeech voices for the language
 * (core VoiceChoice), says the sample in one on Play, and saves the choice and
 * the speed (app/voice/SpokenVoice), which every place Bharosa speaks applies.
 * Its own TextToSpeech, made when the step is first shown, so a sample never
 * changes the voice of a line Bharosa is saying. Nothing is sent anywhere.
 * Phone-only, untested.
 */
class VoiceAdapter(private val act: Activity) : VoiceChooser {
    private val main = Handler(Looper.getMainLooper())
    private val listeners = mutableListOf<() -> Unit>()
    private var tts: TextToSpeech? = null
    /** Null until TextToSpeech's start-up has answered. */
    private var ready: Boolean? = null
    private var playing: String? = null
    /** The id of the sample now playing: t.stop() before a new sample calls onStop for the old one later. */
    private var sampleId: String? = null
    private var samples = 0
    private var shut = false
    /** Where Get voice goes, read once per refresh (review V10: every Play, stop and end asked the package manager). */
    private var getVoiceAt: GetVoice? = null
    private var getVoiceRead = false

    private fun fire() = listeners.toList().forEach { it() }

    private fun start() {
        if (tts != null || shut || ready == false) return
        getVoiceRead = false   // the engine is known now: aim Get voice at it
        tts = try {
            TextToSpeech(act) { st -> main.post { if (!shut) { ready = st == TextToSpeech.SUCCESS; fire() } } }.also {
                it.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) { ended(utteranceId) }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { ended(utteranceId) }
                    override fun onStop(utteranceId: String?, interrupted: Boolean) { ended(utteranceId) }
                })
            }
        } catch (_: RuntimeException) { ready = false; null }
    }

    /** Only the sample now playing ends the mark (review, 20 Dec: the old sample's late onStop cleared the new one's). */
    private fun ended(id: String?) = main.post { if (playing != null && id == sampleId) { playing = null; sampleId = null; fire() } }

    /**
     * Get voice opens the install page of the engine Bharosa speaks with (review V6: the implicit intent could open
     * another engine's page, or a chooser), else any app's (core VoiceChoice.getVoice); null when no app has it.
     */
    private fun getVoiceTarget(): GetVoice? {
        if (!getVoiceRead) {
            val engine = try { tts?.defaultEngine } catch (_: RuntimeException) { null }
            getVoiceAt = VoiceChoice.getVoice(engine) { pkg ->
                try { act.packageManager.resolveActivity(installVoice(pkg), 0) != null } catch (_: RuntimeException) { false }
            }
            getVoiceRead = true
        }
        return getVoiceAt
    }
    private fun installVoice(pkg: String?) = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply { if (pkg != null) setPackage(pkg) }
    private fun canGet() = getVoiceTarget() != null
    private fun locale(tag: String) = Locale.forLanguageTag(tag)

    override fun state(langTag: String): VoiceStep {
        start()
        val saved = SpokenVoice.saved(act)
        val t = tts
        if (ready == null && t != null) return VoiceStep(VoiceListState.LOADING, pace = saved.pace, canGetVoice = canGet())
        if (ready != true || t == null) return VoiceStep(VoiceListState.NO_ENGINE, pace = saved.pace, canGetVoice = canGet())
        val all = SpokenVoice.voices(t)
        var chosen = VoiceChoice.usable(saved, all, langTag)
        var options = VoiceChoice.options(all, langTag, chosen = chosen)
        if (options.isEmpty()) {
            // Some engines list no voices but still speak the language: one choice, the engine's usual voice ("").
            val code = try { t.isLanguageAvailable(locale(langTag)) } catch (_: RuntimeException) { TextToSpeech.LANG_NOT_SUPPORTED }
            if (code < TextToSpeech.LANG_AVAILABLE) {
                return VoiceStep(VoiceListState.NONE_INSTALLED, pace = saved.pace, canGetVoice = canGet())
            }
            options = listOf(VoiceOption("", 1, null, needsInternet = false, otherAccent = false))
            chosen = ""
        }
        return VoiceStep(VoiceListState.READY, options, chosen, saved.pace, canGet(), playing)
    }

    override fun play(name: String?, langTag: String) {
        val t = tts ?: return
        if (ready != true) return
        try { t.stop() } catch (_: RuntimeException) { }
        val r = SpokenVoice.preview(t, locale(langTag), name?.takeIf { it.isNotBlank() }, SpokenVoice.saved(act).pace)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) { playing = null; fire(); return }
        val id = "voice-sample-" + (++samples)
        sampleId = id
        playing = name ?: ""
        fire()
        if (t.speak(VoiceWords.SAMPLE.get(langTag), TextToSpeech.QUEUE_FLUSH, null, id) != TextToSpeech.SUCCESS) { playing = null; sampleId = null; fire() }
    }

    override fun choose(name: String?, langTag: String) {
        stop()
        SpokenVoice.save(act, SpokenVoice.saved(act).withVoice(langTag, name?.takeIf { it.isNotBlank() }))
        fire()
    }

    override fun pace(p: SpeechPace, langTag: String) {
        SpokenVoice.save(act, SpokenVoice.saved(act).withPace(p))
        val s = state(langTag)
        // The sample at the new speed, in the voice Bharosa will use: the chosen one, or the phone's usual voice
        // (review, 20 Dec: it played Voice 1 when nothing was chosen, which Bharosa does not speak in).
        if (s.state == VoiceListState.READY) play(s.chosen, langTag) else fire()
    }

    override fun getVoice() {
        stop()
        val to = getVoiceTarget() ?: return
        try { act.startActivity(installVoice(to.pkg)) } catch (_: ActivityNotFoundException) { } catch (_: SecurityException) { }
    }

    override fun refresh() {
        tts?.let { SpokenVoice.forget(it) }
        getVoiceRead = false   // a speech app or its install page may have come or gone since
        // No speech app before: one may have been installed since; ask again.
        if (ready == false) { try { tts?.shutdown() } catch (_: RuntimeException) { }; tts = null; ready = null }
        fire()
    }

    override fun stop() {
        sampleId = null
        if (playing != null) { playing = null; fire() }
        try { tts?.stop() } catch (_: RuntimeException) { }
    }

    override fun observe(onChange: () -> Unit): Unsubscribe { listeners += onChange; return Unsubscribe { listeners -= onChange } }

    fun destroy() {
        shut = true
        listeners.clear()
        try { tts?.shutdown() } catch (_: RuntimeException) { }
        tts = null
    }
}
