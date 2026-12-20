package app.bharosa.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import app.bharosa.core.voice.PackedVoice
import app.bharosa.core.voice.PhoneStep
import app.bharosa.core.voice.SpeakRoute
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
     * Sets the phone voice for [locale] on [tts] and the chosen speed times [rateTimes]
     * (the reader's own speed). Tries, in order (core VoiceChoice.phoneSteps): the
     * chosen voice, the locale ("en-IN"), the language alone ("en"), then the best
     * installed voice of the language. Returns TextToSpeech.LANG_AVAILABLE (or better)
     * when one worked, else the engine's answer for the locale, so a caller still sees a
     * truly missing voice. (20 Dec: only setLanguage("en-IN") was tried, and its failure
     * also skipped the chosen voice; a phone with en-US voices was told "install English".)
     */
    fun apply(ctx: Context, tts: TextToSpeech, locale: Locale, rateTimes: Float = 1f): Int {
        val s = saved(ctx)
        val tag = locale.toLanguageTag()
        var all = try { voicesOf(tts) } catch (_: RuntimeException) { emptyList() }
        val want = s.voiceFor(tag)
        // Review (20 Dec): each engine keeps its list from its first line; a voice installed since
        // (Get voice, the downloads step) and then chosen was never found. Read again, once per name.
        if (want != null && want != VoiceChoice.PHONE_USUAL && all.none { it.name == want } &&
            synchronized(cache) { relooked.put(tts, want) != want }) {
            forget(tts); all = try { voicesOf(tts) } catch (_: RuntimeException) { emptyList() }
        }
        var result = TextToSpeech.LANG_NOT_SUPPORTED
        var first: Int? = null
        for (step in VoiceChoice.phoneSteps(s, all.map(::read), tag)) {
            val r = try {
                when (step) {
                    is PhoneStep.UseVoice -> all.firstOrNull { it.name == step.name }
                        ?.let { if (tts.setVoice(it) == TextToSpeech.SUCCESS) TextToSpeech.LANG_AVAILABLE else TextToSpeech.LANG_NOT_SUPPORTED }
                        ?: TextToSpeech.LANG_NOT_SUPPORTED
                    is PhoneStep.UseLanguage -> tts.setLanguage(Locale.forLanguageTag(step.tag))
                }
            } catch (_: RuntimeException) { TextToSpeech.LANG_NOT_SUPPORTED }
            if (step is PhoneStep.UseLanguage && first == null) first = r
            if (r >= TextToSpeech.LANG_AVAILABLE) { result = r; break }
        }
        if (result < TextToSpeech.LANG_AVAILABLE) result = first ?: result
        try { tts.setSpeechRate(s.pace.rate * rateTimes) } catch (_: RuntimeException) { }
        return result
    }

    /** Sets one voice and speed for a sample (the voice step's Play), without saving anything. */
    fun preview(tts: TextToSpeech, locale: Locale, name: String?, pace: SpeechPace): Int {
        val all = try { voicesOf(tts) } catch (_: RuntimeException) { emptyList() }
        val one = VoiceSaved().withVoice(locale.toLanguageTag(), name?.takeIf { it.isNotBlank() && it != VoiceChoice.PHONE_USUAL })
        var result = TextToSpeech.LANG_NOT_SUPPORTED
        for (step in VoiceChoice.phoneSteps(one, all.map(::read), locale.toLanguageTag())) {
            val r = try {
                when (step) {
                    is PhoneStep.UseVoice -> all.firstOrNull { it.name == step.name }
                        ?.let { if (tts.setVoice(it) == TextToSpeech.SUCCESS) TextToSpeech.LANG_AVAILABLE else TextToSpeech.LANG_NOT_SUPPORTED }
                        ?: TextToSpeech.LANG_NOT_SUPPORTED
                    is PhoneStep.UseLanguage -> tts.setLanguage(Locale.forLanguageTag(step.tag))
                }
            } catch (_: RuntimeException) { TextToSpeech.LANG_NOT_SUPPORTED }
            if (r >= TextToSpeech.LANG_AVAILABLE) { result = r; break }
        }
        try { tts.setSpeechRate(pace.rate) } catch (_: RuntimeException) { }
        return result
    }

    /**
     * Does Bharosa have a voice for [locale]: a packed voice that works, or any installed
     * phone voice of the language (any country), or the engine answering the locale or
     * the language alone. Null when [tts] is null (not started).
     */
    fun hasVoice(ctx: Context, tts: TextToSpeech?, locale: Locale): Boolean {
        if (packedFor(ctx, locale.toLanguageTag()) != null) return true
        val t = tts ?: return false
        val code = try { t.isLanguageAvailable(locale) } catch (_: RuntimeException) { TextToSpeech.LANG_NOT_SUPPORTED }
        val bare = try { t.isLanguageAvailable(Locale(locale.language)) } catch (_: RuntimeException) { TextToSpeech.LANG_NOT_SUPPORTED }
        return VoiceChoice.phoneHas(voices(t), locale.toLanguageTag(), code, bare)
    }

    /** The APK's packed voices as plain values. */
    fun packed(): List<PackedVoice> = try {
        BundledVoices.all().map { PackedVoice(it.id, it.lang, it.female) }
    } catch (_: RuntimeException) { emptyList() }

    /** Whether packed voice [id] can play on this phone. */
    fun packedWorks(ctx: Context, id: String): Boolean = try { BundledVoices.available(ctx, id) } catch (_: Throwable) { false }

    /** The packed voice to speak [langTag] in (the chosen one, or the default when nothing is chosen), or null: the phone's voice. */
    fun packedFor(ctx: Context, langTag: String): String? =
        (VoiceChoice.route(saved(ctx), langTag, packed()) { packedWorks(ctx, it) } as? SpeakRoute.Packed)?.id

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

/**
 * One surface's packed-voice speaker (Mouth, the guide, the reader, messages). Speaks
 * a line in the packed voice when that is the voice for the language and it plays;
 * otherwise says no, and the caller uses the phone's TextToSpeech (a packed voice that
 * fails falls back silently). Made lazily: nothing is loaded until a packed voice is used.
 */
class PackedSpeaker(private val ctx: Context) {
    private var tts: BundledTts? = null

    /** True: [text] is being said in the packed voice and [onDone] follows (on whatever thread the engine uses). */
    fun speak(langTag: String, text: String, rateTimes: Float = 1f, onDone: () -> Unit): Boolean {
        val id = SpokenVoice.packedFor(ctx, langTag) ?: return false
        return try {
            val t = tts ?: BundledTts(ctx.applicationContext ?: ctx).also { tts = it }
            t.speak(id, text, SpokenVoice.saved(ctx).pace.rate * rateTimes, onDone)
        } catch (_: Throwable) { false }
    }

    val speaking: Boolean get() = try { tts?.speaking == true } catch (_: Throwable) { false }

    fun stop() { try { tts?.stop() } catch (_: Throwable) { } }

    fun release() { try { tts?.release() } catch (_: Throwable) { }; tts = null }
}
