package app.bharosa.core.voice

import app.bharosa.core.fix.Tri

/**
 * Why voice did not work, in words the person can act on. Before 19 Dec a
 * missing recognizer or voice only left a line in the step readout, so the
 * mic looked dead ("Voice doesn't work", Hari, 19 Dec). Now each problem is
 * captioned and, where a voice exists, spoken.
 *
 * Error codes are android.speech.SpeechRecognizer.ERROR_* (values checked
 * against the Android 16 framework jar). Pure logic; app/Voice.kt and
 * MainActivity use it.
 */
enum class VoiceProblem(val readout: String) {
    /** No speech recognition service on the phone (many emulator images, some phones without Google's app). */
    NO_RECOGNIZER("no speech recognizer on this phone"),
    MIC_REFUSED("microphone permission refused"),
    /** The recognizer has no model for this language (Telugu is often missing). */
    LANGUAGE_MISSING("the recognizer has no model for this language"),
    /** The recognizer wanted the internet (no offline pack) and there is none. */
    NEEDS_INTERNET("the recognizer needs the internet for this language"),
    /** It listened but heard nothing it could use. Handled as "I didn't hear that". */
    NOTHING_HEARD("nothing heard"),
    /** The microphone gave no audio (on an emulator: host microphone off). */
    NO_AUDIO("the microphone gave no audio"),
    BUSY("the recognizer is busy"),
    RECOGNIZER_FAILED("the recognizer failed"),
    /** Text to speech: no engine, or it failed to start. */
    NO_TTS("no text-to-speech engine"),
    /** Text to speech works but has no voice for this language, so the line is shown, not spoken. */
    NO_VOICE_FOR_LANGUAGE("no voice for this language"),
}

object VoiceHelp {
    // android.speech.SpeechRecognizer.ERROR_*
    const val ERROR_NETWORK_TIMEOUT = 1
    const val ERROR_NETWORK = 2
    const val ERROR_AUDIO = 3
    const val ERROR_SERVER = 4
    const val ERROR_CLIENT = 5
    const val ERROR_SPEECH_TIMEOUT = 6
    const val ERROR_NO_MATCH = 7
    const val ERROR_RECOGNIZER_BUSY = 8
    const val ERROR_INSUFFICIENT_PERMISSIONS = 9
    const val ERROR_TOO_MANY_REQUESTS = 10
    const val ERROR_SERVER_DISCONNECTED = 11
    const val ERROR_LANGUAGE_NOT_SUPPORTED = 12
    const val ERROR_LANGUAGE_UNAVAILABLE = 13

    fun fromError(code: Int): VoiceProblem = when (code) {
        ERROR_SPEECH_TIMEOUT, ERROR_NO_MATCH -> VoiceProblem.NOTHING_HEARD
        ERROR_LANGUAGE_NOT_SUPPORTED, ERROR_LANGUAGE_UNAVAILABLE -> VoiceProblem.LANGUAGE_MISSING
        ERROR_NETWORK, ERROR_NETWORK_TIMEOUT -> VoiceProblem.NEEDS_INTERNET
        ERROR_AUDIO -> VoiceProblem.NO_AUDIO
        ERROR_INSUFFICIENT_PERMISSIONS -> VoiceProblem.MIC_REFUSED
        ERROR_RECOGNIZER_BUSY, ERROR_TOO_MANY_REQUESTS -> VoiceProblem.BUSY
        else -> VoiceProblem.RECOGNIZER_FAILED
    }

    /** Problems the person must hear about; NOTHING_HEARD stays the flow's own "I didn't hear that". */
    fun tellsPerson(p: VoiceProblem) = p != VoiceProblem.NOTHING_HEARD

    /**
     * What to show and say. [language] is the chosen language's own name
     * (తెలుగు, हिंदी, English), so the person knows which pack is missing.
     */
    fun words(p: VoiceProblem, language: String): Tri = when (p) {
        VoiceProblem.NO_RECOGNIZER -> Tri(
            "This phone has no speech recognition, so I can't hear you. Please type below or tap your problem.",
            "इस फ़ोन में आवाज़ पहचानने की सुविधा नहीं है, इसलिए मैं सुन नहीं सकता। नीचे लिखिए या अपनी दिक्कत दबाइए।",          // needs native check
            "ఈ ఫోన్‌లో మాట గుర్తించే సౌకర్యం లేదు, అందుకే నాకు వినిపించదు. కింద టైప్ చేయండి లేదా మీ సమస్య నొక్కండి.")    // needs native check
        VoiceProblem.MIC_REFUSED -> Tri(
            "I may not use the microphone. Allow it in Permissions, or type below.",
            "मुझे माइक की अनुमति नहीं है। अनुमतियों में इसे चालू कीजिए, या नीचे लिखिए।",                                    // needs native check
            "నాకు మైక్ అనుమతి లేదు. అనుమతులులో ఆన్ చేయండి, లేదా కింద టైప్ చేయండి.")                                      // needs native check
        VoiceProblem.LANGUAGE_MISSING -> Tri(
            "This phone can't recognise $language speech yet. Pick another language above, or add $language in the phone's speech settings.",
            "यह फ़ोन अभी $language की आवाज़ नहीं पहचानता। ऊपर दूसरी भाषा चुनिए, या फ़ोन की आवाज़ सेटिंग में $language जोड़िए।",   // needs native check
            "ఈ ఫోన్ ఇంకా $language మాటలు గుర్తించదు. పైన వేరే భాష ఎంచుకోండి, లేదా ఫోన్ స్పీచ్ సెట్టింగ్స్‌లో $language జోడించండి.") // needs native check
        VoiceProblem.NEEDS_INTERNET -> Tri(
            "This phone needs the internet to hear $language. Turn the internet on, pick another language, or type below.",
            "यह फ़ोन $language सुनने के लिए इंटरनेट माँगता है। इंटरनेट चालू कीजिए, दूसरी भाषा चुनिए, या नीचे लिखिए।",          // needs native check
            "$language వినడానికి ఈ ఫోన్‌కి ఇంటర్నెట్ కావాలి. ఇంటర్నెట్ ఆన్ చేయండి, వేరే భాష ఎంచుకోండి, లేదా కింద టైప్ చేయండి.") // needs native check
        VoiceProblem.NO_AUDIO -> Tri(
            "The microphone gave no sound. Check that nothing else is using it, or type below.",
            "माइक से कोई आवाज़ नहीं आई। देखिए कोई और ऐप माइक तो नहीं ले रहा, या नीचे लिखिए।",                               // needs native check
            "మైక్ నుండి శబ్దం రాలేదు. వేరే యాప్ మైక్ వాడుతోందేమో చూడండి, లేదా కింద టైప్ చేయండి.")                           // needs native check
        VoiceProblem.BUSY -> Tri(
            "The speech service is busy. Please tap Speak again in a moment.",
            "आवाज़ की सेवा अभी व्यस्त है। थोड़ी देर में फिर से बोलिए दबाइए।",                                                // needs native check
            "స్పీచ్ సేవ ఇప్పుడు బిజీగా ఉంది. కొంచెం సేపయ్యాక మళ్ళీ మాట్లాడండి నొక్కండి.")                                  // needs native check
        VoiceProblem.RECOGNIZER_FAILED -> Tri(
            "The speech service stopped. Please tap Speak again, or type below.",
            "आवाज़ की सेवा रुक गई। फिर से बोलिए दबाइए, या नीचे लिखिए।",                                                       // needs native check
            "స్పీచ్ సేవ ఆగిపోయింది. మళ్ళీ మాట్లాడండి నొక్కండి, లేదా కింద టైప్ చేయండి.")                                    // needs native check
        VoiceProblem.NO_TTS -> Tri(
            "This phone has no text-to-speech, so I will show my words here instead of saying them.",
            "इस फ़ोन में बोलकर सुनाने की सुविधा नहीं है, इसलिए मैं अपनी बात यहाँ लिखकर दिखाऊँगा।",                              // needs native check
            "ఈ ఫోన్‌లో మాట్లాడి వినిపించే సౌకర్యం లేదు, అందుకే నా మాటలు ఇక్కడ రాసి చూపిస్తాను.")                           // needs native check
        VoiceProblem.NO_VOICE_FOR_LANGUAGE -> Tri(
            "This phone has no $language voice, so I will show my words here. You can add one in the phone's text-to-speech settings.",
            "इस फ़ोन में $language आवाज़ नहीं है, इसलिए मैं अपनी बात यहाँ दिखाऊँगा। फ़ोन की टेक्स्ट-टू-स्पीच सेटिंग में इसे जोड़ सकते हैं।", // needs native check
            "ఈ ఫోన్‌లో $language గొంతు లేదు, అందుకే నా మాటలు ఇక్కడ చూపిస్తాను. ఫోన్ టెక్స్ట్-టు-స్పీచ్ సెట్టింగ్స్‌లో జోడించవచ్చు.") // needs native check
        VoiceProblem.NOTHING_HEARD -> Tri(
            "I didn't hear that. Please try again, or tap a problem below.",
            "मैंने सुना नहीं। फिर से बोलिए, या नीचे कोई समस्या दबाइए।",
            "నాకు వినిపించలేదు. మళ్ళీ చెప్పండి, లేదా కింద ఒక సమస్య నొక్కండి.")
    }

    /**
     * One readout line at start-up and after a language change, so a judge
     * (or Hari on an emulator) can see at a glance what voice will work.
     */
    fun checkLine(recognizer: Boolean, onDevice: Boolean, tts: Boolean?, voiceForLanguage: Boolean?, langTag: String): String =
        "Voice check ($langTag): speech in " + when {
            !recognizer -> "NONE (type or tap)"
            onDevice -> "yes, on-device recognizer"
            else -> "yes, system recognizer"
        } + "; speech out " + when (tts) {
            null -> "starting"
            false -> "NONE (captions only)"
            true -> if (voiceForLanguage == false) "yes, but NO $langTag voice (captions only)" else "yes"
        }

    /**
     * The language to start in: the one the person chose ([saved]) when set,
     * else English (a fresh install opens in English and its language step has
     * English picked; Telugu and Hindi are one tap away). [phoneLanguage] is no
     * longer used to pick, so a Hindi phone also starts in English (20 Dec).
     */
    @Suppress("UNUSED_PARAMETER")
    fun startTag(saved: String?, phoneLanguage: String): String {
        val known = listOf("te", "hi", "en")
        saved?.lowercase()?.take(2)?.let { if (it in known) return it }
        return DEFAULT_TAG
    }

    /** The language a fresh install starts in. */
    const val DEFAULT_TAG = "en"
}
