package app.bharosa.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import app.bharosa.core.voice.SpeechPace
import app.bharosa.core.voice.TtsVoice
import app.bharosa.core.voice.VoiceChoice
import app.bharosa.core.voice.VoiceSaved
import java.util.Locale
import java.util.WeakHashMap

/**
 * The voice and speed the person chose (setup's "Choose your voice", Settings >
 * Voice), applied wherever Bharosa speaks: the main screens' voice (Mouth), the
 * accessibility guide, messages read aloud and the text reader. Each of those has
 * its own TextToSpeech; each calls [apply] in place of setLanguage.
 *
 * Kept in its own SharedPreferences file ("voice"), one line (core VoiceSaved).
 * Phone-only, untested.
 */
object SpokenVoice {
    private const val PREFS = "voice"
    private const val KEY = "choice"

    /** The phone's voices for each TextToSpeech, read once (the list is an IPC call). */
    private val cache = WeakHashMap<TextToSpeech, List<Voice>>()
    /** The chosen name already looked for again in each TextToSpeech's list (once, not on every line). */
    private val relooked = WeakHashMap<TextToSpeech, String>()

    fun saved(ctx: Context): VoiceSaved =
        VoiceSaved.decode(ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null))

    fun save(ctx: Context, v: VoiceSaved) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, v.encode()).apply()
    }

    /**
     * Sets [locale] on [tts], then the chosen voice for that language (when the
     * phone still has it) and the chosen speed times [rateTimes] (the reader's own
     * speed). Returns setLanguage's result, so a caller still sees a missing voice.
     */
    fun apply(ctx: Context, tts: TextToSpeech, locale: Locale, rateTimes: Float = 1f): Int {
        val r = tts.setLanguage(locale)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) return r
        val s = saved(ctx)
        val want = s.voiceFor(locale.toLanguageTag())
        // Nothing chosen for this language: setLanguage already gave the engine's usual voice (no list read).
        if (want != null) try {
            var all = voicesOf(tts)
            // Review (20 Dec): each engine keeps its list from its first line; a voice installed since
            // (Get voice, the downloads step) and then chosen was never found by Mouth or the guide. Read again.
            if (all.none { it.name == want } && synchronized(cache) { relooked.put(tts, want) != want }) { forget(tts); all = voicesOf(tts) }
            VoiceChoice.usable(s, all.map(::read), locale.toLanguageTag())?.let { name ->
                all.firstOrNull { it.name == name }?.let { tts.voice = it }
            }
        } catch (_: RuntimeException) { }
        try { tts.setSpeechRate(s.pace.rate * rateTimes) } catch (_: RuntimeException) { }
        return r
    }

    /** Sets one voice and speed for a sample (the voice step's Play), without saving anything. */
    fun preview(tts: TextToSpeech, locale: Locale, name: String?, pace: SpeechPace): Int {
        val r = tts.setLanguage(locale)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) return r
        try { name?.let { n -> voicesOf(tts).firstOrNull { it.name == n }?.let { tts.voice = it } } } catch (_: RuntimeException) { }
        try { tts.setSpeechRate(pace.rate) } catch (_: RuntimeException) { }
        return r
    }

    /** The phone's voices as plain values, for core VoiceChoice. Empty when the engine can't list them. */
    fun voices(tts: TextToSpeech): List<TtsVoice> = try { voicesOf(tts).map(::read) } catch (_: RuntimeException) { emptyList() }

    /** Forget [tts]'s list (a voice was just installed). */
    fun forget(tts: TextToSpeech) { synchronized(cache) { cache.remove(tts) } }

    private fun voicesOf(tts: TextToSpeech): List<Voice> = synchronized(cache) {
        cache[tts] ?: (tts.voices?.toList() ?: emptyList()).also { if (it.isNotEmpty()) cache[tts] = it }
    }

    private fun read(v: Voice) = TtsVoice(
        name = v.name,
        localeTag = v.locale.toLanguageTag(),
        networkRequired = v.isNetworkConnectionRequired,
        notInstalled = v.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) == true,
        quality = v.quality,
        features = v.features ?: emptySet(),
    )
}
