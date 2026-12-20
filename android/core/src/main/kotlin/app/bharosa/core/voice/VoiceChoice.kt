package app.bharosa.core.voice

import app.bharosa.core.flow.Words

/**
 * "Choose your voice" (Hari, 20 Dec: "Ask the person to choose the voice at the
 * onboarding"). The phone's TextToSpeech voices for the chosen language, shown
 * simply as "Voice 1, Voice 2…", the speaking speed, and the saved choice that
 * every place Bharosa speaks applies (app/voice/SpokenVoice).
 *
 * Pure logic: the app reads android.speech.tts.Voice into [TtsVoice] values.
 */

/** One voice as the phone lists it. [localeTag] like "te-IN"; [features] as the engine names them. */
data class TtsVoice(
    val name: String,
    val localeTag: String,
    val networkRequired: Boolean,
    /** The engine lists it but its data is not on the phone (TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED). */
    val notInstalled: Boolean = false,
    /** android.speech.tts.Voice.QUALITY_*: 100 very low … 500 very high; 300 normal. */
    val quality: Int = 300,
    val features: Set<String> = emptySet(),
)

enum class VoiceGender { FEMALE, MALE }

/** One choice on the voice step: "Voice [number]", with a plain note when Android gives one. */
data class VoiceOption(
    val name: String,
    val number: Int,
    val gender: VoiceGender?,
    val needsInternet: Boolean,
    /** The voice is for another country's way of speaking the language (an en-US voice when en-IN is chosen). */
    val otherAccent: Boolean,
) {
    val label: Words get() = VoiceWords.voiceN(number)
    /** "Woman's voice · Needs internet", or null when there is nothing plain to say. */
    val note: Words? get() = VoiceChoice.note(this)
}

/** The speaking speed: three steps, Normal by default. */
enum class SpeechPace(val rate: Float, val words: Words) {
    SLOWER(0.85f, VoiceWords.SLOWER),
    NORMAL(1.0f, VoiceWords.NORMAL),
    FASTER(1.15f, VoiceWords.FASTER);

    companion object {
        fun ofName(name: String?): SpeechPace = entries.firstOrNull { it.name == name } ?: NORMAL
    }
}

/**
 * What the person chose: a voice name per language ("te" → "te-in-x-tef-local")
 * and one speed. No voice for a language means the engine's usual voice.
 */
data class VoiceSaved(val voices: Map<String, String> = emptyMap(), val pace: SpeechPace = SpeechPace.NORMAL) {
    fun voiceFor(langTag: String): String? = voices[key(langTag)]

    fun withVoice(langTag: String, name: String?): VoiceSaved =
        copy(voices = if (name.isNullOrBlank()) voices - key(langTag) else voices + (key(langTag) to name))

    fun withPace(p: SpeechPace): VoiceSaved = copy(pace = p)

    /** One line for SharedPreferences: "v1;pace=SLOWER;te=te-in-x-tef-local". */
    fun encode(): String = buildString {
        append("v1;pace=").append(pace.name)
        for ((k, v) in voices.toSortedMap()) append(';').append(esc(k)).append('=').append(esc(v))
    }

    companion object {
        private fun key(langTag: String) = langTag.trim().lowercase().take(2)

        private fun esc(s: String) = buildString { for (c in s) if (c == '%' || c == ';' || c == '=') append('%').append("%02X".format(c.code)) else append(c) }

        private fun unesc(s: String): String? {
            val out = StringBuilder()
            var i = 0
            while (i < s.length) {
                val c = s[i]
                if (c == '%') {
                    if (i + 2 >= s.length) return null
                    val code = s.substring(i + 1, i + 3).toIntOrNull(16) ?: return null
                    out.append(code.toChar()); i += 3
                } else { out.append(c); i++ }
            }
            return out.toString()
        }

        /** Reads [encode]'s line back; anything it cannot read gives the defaults (never throws). */
        fun decode(s: String?): VoiceSaved {
            if (s.isNullOrBlank()) return VoiceSaved()
            val parts = s.split(';')
            if (parts.first() != "v1") return VoiceSaved()
            var pace = SpeechPace.NORMAL
            val voices = mutableMapOf<String, String>()
            for (p in parts.drop(1)) {
                val eq = p.indexOf('=')
                if (eq <= 0) continue
                val k = unesc(p.substring(0, eq)) ?: continue
                val v = unesc(p.substring(eq + 1)) ?: continue
                if (k == "pace") pace = SpeechPace.ofName(v)
                else if (k.length == 2 && v.isNotBlank()) voices[k] = v
            }
            return VoiceSaved(voices, pace)
        }
    }
}

/** Where "Get voice" goes: the speech engine [pkg]'s own page, or (null) whichever app answers. */
data class GetVoice(val pkg: String?)

object VoiceChoice {
    /** The most voices shown: more is a list nobody can compare by ear. */
    const val MAX = 6

    /** TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED. */
    const val FEATURE_NOT_INSTALLED = "notInstalled"

    private fun norm(tag: String) = tag.trim().replace('_', '-').lowercase()
    /** Some engines name locales the old three-letter way (Locale("hin", "IND") reads back as "hin"). */
    private val ISO3 = mapOf("eng" to "en", "hin" to "hi", "tel" to "te")
    private fun lang(tag: String) = norm(tag).substringBefore('-').let { ISO3[it] ?: it }
    /** The country: the second part when it is one ("en-IN-x-lvariant-f00" is India), else null. */
    private fun region(tag: String) = norm(tag).split('-').getOrNull(1)?.takeIf { it.length == 2 || (it.length == 3 && it.all(Char::isDigit)) }
    /** 0: the country asked for (or none asked), 1: the voice names no country, 2: another country. */
    private fun accent(v: TtsVoice, want: String?) = when (region(v.localeTag)) { want -> 0; null -> 1; else -> if (want == null) 0 else 2 }

    /** Google lists one voice twice ("…-local" and "…-network"): the same voice, so it is shown once. */
    private fun sameVoice(name: String) = name.lowercase().removeSuffix("-local").removeSuffix("-network")

    /**
     * The voices for [langTag] ("te-IN"), best first: those that work without
     * internet before those that need it, then the voices for India before other
     * countries' ("en-US" for English), then Android's quality, then by name, so the
     * numbers stay the same each time. Voices whose data is not on the phone are
     * left out. At most [max]; the [chosen] voice, when the phone has it, is always
     * on the list. A voice that names no country ranks between India's and others'.
     */
    fun options(all: List<TtsVoice>, langTag: String, max: Int = MAX, chosen: String? = null): List<VoiceOption> {
        val want = region(langTag)
        val l = lang(langTag)
        val ranked = all.asSequence()
            .filter { it.name.isNotBlank() && !it.notInstalled && FEATURE_NOT_INSTALLED !in it.features && lang(it.localeTag) == l }
            .sortedWith(compareBy<TtsVoice>({ it.networkRequired }, { accent(it, want) }, { -it.quality }, { it.name }))
            .distinctBy { sameVoice(it.name) }
            .toList()
        var picked = ranked.take(max.coerceAtLeast(0))
        // The chosen voice stays on the list even when newer voices rank above it (it takes the last place).
        ranked.firstOrNull { it.name == chosen }?.let { c -> if (c !in picked && picked.isNotEmpty()) picked = picked.dropLast(1) + c }
        return picked.mapIndexed { i, v ->
            VoiceOption(v.name, i + 1, gender(v), v.networkRequired, accent(v, want) == 2)
        }
    }

    /**
     * A man's or woman's voice only when the voice says so plainly: a word "female"
     * or "male" (or "woman", "man") in its name, or a feature like "gender=female".
     * Otherwise null: Bharosa does not guess from how a name sounds.
     */
    fun gender(v: TtsVoice): VoiceGender? {
        val words = (v.name.lowercase().split(Regex("[^a-z]+")) + v.features.flatMap { it.lowercase().split(Regex("[^a-z]+")) }).toSet()
        val female = "female" in words || "woman" in words
        val male = "male" in words || "man" in words
        return when {
            female && !male -> VoiceGender.FEMALE
            male && !female -> VoiceGender.MALE
            else -> null
        }
    }

    /** The plain note under "Voice n"; null when Android gives nothing to say. */
    fun note(o: VoiceOption): Words? {
        val parts = listOfNotNull(
            when (o.gender) { VoiceGender.FEMALE -> VoiceWords.FEMALE; VoiceGender.MALE -> VoiceWords.MALE; null -> null },
            VoiceWords.OTHER_ACCENT.takeIf { o.otherAccent },
            VoiceWords.NEEDS_INTERNET.takeIf { o.needsInternet },
        )
        if (parts.isEmpty()) return null
        return Words(parts.joinToString(" · ") { it.en }, parts.joinToString(" · ") { it.hi }, parts.joinToString(" · ") { it.te })
    }

    /**
     * Which app "Get voice" opens (review V6). ACTION_INSTALL_TTS_DATA is
     * implicit: with two speech engines it could open the other engine's page, or
     * a chooser. Aimed at [engine] (the engine Bharosa speaks with) when that
     * engine has the page; else any app that has it ([GetVoice.pkg] null); null
     * when no app has it, so the button is not shown. [opens] says whether an app
     * answers the page when aimed at that package (null: any package).
     */
    fun getVoice(engine: String?, opens: (pkg: String?) -> Boolean): GetVoice? {
        val own = engine?.trim()?.takeIf { it.isNotEmpty() }
        if (own != null && opens(own)) return GetVoice(own)
        return GetVoice(null).takeIf { opens(null) }
    }

    /**
     * The voice part of the Settings row: the chosen voice's label ("Voice 2"),
     * the phone's usual voice when none is chosen, or "Your chosen voice" when a
     * voice is chosen but the list has not been read yet (review V9: the row
     * showed only the speed until the voice page had been opened once).
     */
    fun summary(options: List<VoiceOption>, chosen: String?): Words =
        if (chosen.isNullOrEmpty()) VoiceWords.USUAL
        else options.firstOrNull { it.name == chosen }?.label ?: VoiceWords.YOUR_CHOICE

    /**
     * The saved voice for [langTag] when the phone still has it, else null (the
     * engine's usual voice): a voice removed since it was chosen is not asked for.
     */
    fun usable(saved: VoiceSaved, all: List<TtsVoice>, langTag: String): String? {
        val name = saved.voiceFor(langTag) ?: return null
        return name.takeIf { n -> all.any { it.name == n && !it.notInstalled && FEATURE_NOT_INSTALLED !in it.features && lang(it.localeTag) == lang(langTag) } }
    }
}
