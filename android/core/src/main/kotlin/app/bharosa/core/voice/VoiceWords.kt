package app.bharosa.core.voice

import app.bharosa.core.flow.Words
import java.util.Locale

/**
 * The words of "Choose your voice" (setup and Settings > Voice), in English,
 * Hindi and Telugu. Words(en, hi, te). Every Hindi and Telugu line: needs native check.
 */
object VoiceWords {
    val TITLE = Words("Which voice should Bharosa speak in?", "भरोसा किस आवाज़ में बोले?", "భరోసా ఏ గొంతుతో మాట్లాడాలి?")          // needs native check
    val WHY = Words(
        "Tap Play to hear a voice. Then tap Use this voice.",
        "आवाज़ सुनने के लिए 'सुनिए' दबाइए। फिर 'यह आवाज़ लो' दबाइए।",                          // needs native check
        "గొంతు వినడానికి 'వినండి' నొక్కండి. తర్వాత 'ఈ గొంతు వాడు' నొక్కండి.")                   // needs native check
    val PLAY = Words("Play", "सुनिए", "వినండి")                                                     // needs native check
    val USE = Words("Use this voice", "यह आवाज़ लो", "ఈ గొంతు వాడు")                                  // needs native check
    val CHOSEN = Words("Chosen", "चुनी गई", "ఎంచుకున్నారు")                                         // needs native check
    val VOICE_N = Words("Voice %d", "आवाज़ %d", "గొంతు %d")                                          // needs native check
    val FEMALE = Words("Woman's voice", "महिला की आवाज़", "ఆడ గొంతు")                                 // needs native check
    val MALE = Words("Man's voice", "पुरुष की आवाज़", "మగ గొంతు")                                     // needs native check
    val OTHER_ACCENT = Words("Other accent", "दूसरा लहजा", "వేరే యాస")                                // needs native check
    val NEEDS_INTERNET = Words("Needs internet", "इंटरनेट चाहिए", "ఇంటర్నెట్ కావాలి")                     // needs native check
    val NONE_INSTALLED = Words(
        "No %s voice is on this phone yet. Until you get one, Bharosa shows its words on screen.",
        "इस फ़ोन पर अभी %s आवाज़ नहीं है। जब तक नहीं आती, भरोसा अपनी बात स्क्रीन पर लिखेगा।",          // needs native check
        "ఈ ఫోన్‌లో ఇంకా %s గొంతు లేదు. అది వచ్చే వరకు భరోసా మాటలు స్క్రీన్ మీద చూపిస్తుంది.")      // needs native check
    val NO_ENGINE = Words(
        "This phone has no app that speaks. Bharosa shows its words on screen.",
        "इस फ़ोन में बोलने वाला ऐप नहीं है। भरोसा अपनी बात स्क्रीन पर लिखेगा।",                      // needs native check
        "ఈ ఫోన్‌లో మాట్లాడే యాప్ లేదు. భరోసా మాటలు స్క్రీన్ మీద చూపిస్తుంది.")                       // needs native check
    val GET_VOICE = Words("Get voice", "आवाज़ लाइए", "గొంతు తెచ్చుకోండి")                               // needs native check
    val LOADING = Words("Looking for voices…", "आवाज़ें ढूँढ रहा हूँ…", "గొంతులు వెతుకుతున్నాను…")        // needs native check
    val SPEED = Words("Speaking speed", "बोलने की रफ़्तार", "మాట్లాడే వేగం")                              // needs native check
    val SLOWER = Words("Slower", "धीरे", "నెమ్మదిగా")                                                 // needs native check
    val NORMAL = Words("Normal", "सामान्य", "మామూలుగా")                                              // needs native check
    val FASTER = Words("Faster", "तेज़", "వేగంగా")                                                   // needs native check
    /** The Settings row, and the title of the voice page opened from it. */
    val VOICE = Words("Voice", "आवाज़", "గొంతు")                                                     // needs native check
    /** A voice packed inside Bharosa (no download, no internet). */
    val BHAROSA_VOICE = Words("Bharosa voice · works offline", "भरोसा की आवाज़ · बिना इंटरनेट", "భరోసా గొంతు · ఇంటర్నెట్ లేకుండా")   // needs native check
    val BHAROSA_VOICE_N = Words("Bharosa voice %d · works offline", "भरोसा की आवाज़ %d · बिना इंटरनेट", "భరోసా గొంతు %d · ఇంటర్నెట్ లేకుండా")   // needs native check
    /** Under the Settings row when no voice was chosen. */
    val USUAL = Words("The phone's usual voice", "फ़ोन की अपनी आवाज़", "ఫోన్ మామూలు గొంతు")               // needs native check
    /** The Settings row when a voice is chosen but the phone's voices have not been read yet. */
    val YOUR_CHOICE = Words("Your chosen voice", "आपकी चुनी हुई आवाज़", "మీరు ఎంచుకున్న గొంతు")          // needs native check
    /** Said in the new voice once it is chosen. */
    val SAVED = Words("I will speak in this voice now.", "अब मैं इसी आवाज़ में बोलूँगा।", "ఇకపై ఈ గొంతుతో మాట్లాడతాను.")  // needs native check
    /** What Play says, in the language the voice is for. */
    val SAMPLE = Words(
        "Namaste. I am Bharosa. I will speak to you like this.",
        "नमस्ते। मैं भरोसा हूँ। मैं आपसे ऐसे बोलूँगा।",                                                 // needs native check
        "నమస్తే. నేను భరోసా. మీతో ఇలా మాట్లాడతాను.")                                                   // needs native check

    /** The three languages' names, each in the three languages, for [NONE_INSTALLED]. */
    private val LANG_NAMES = mapOf(
        "en" to Words("English", "अंग्रेज़ी", "ఇంగ్లీష్"),                                                  // needs native check
        "hi" to Words("Hindi", "हिंदी", "హిందీ"),
        "te" to Words("Telugu", "तेलुगु", "తెలుగు"),
    )

    /** "Voice 3" in each language, in 0-9 digits whatever the phone's locale (a Marathi phone gave "Voice ३"). */
    fun voiceN(n: Int) = Words(VOICE_N.en.format(Locale.ROOT, n), VOICE_N.hi.format(Locale.ROOT, n), VOICE_N.te.format(Locale.ROOT, n))

    /** "Bharosa voice · works offline"; numbered (n >= 1) when the language has two. */
    fun bharosaVoice(n: Int) = if (n <= 0) BHAROSA_VOICE
        else Words(BHAROSA_VOICE_N.en.format(Locale.ROOT, n), BHAROSA_VOICE_N.hi.format(Locale.ROOT, n), BHAROSA_VOICE_N.te.format(Locale.ROOT, n))

    /** "No Telugu voice is on this phone yet…", for the voices of [langTag]. */
    fun noneInstalled(langTag: String): Words {
        val name = LANG_NAMES[langTag.lowercase().take(2)] ?: LANG_NAMES.getValue("en")
        return Words(NONE_INSTALLED.en.format(name.en), NONE_INSTALLED.hi.format(name.hi), NONE_INSTALLED.te.format(name.te))
    }
}
