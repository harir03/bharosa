package app.bharosa.core.flow

import app.bharosa.core.voice.Engine

/**
 * What the screen may claim about privacy, worded from the engine actually
 * used (review B4). Since 20 Dec Bharosa has the INTERNET permission for its
 * cloud AI (core/model/CloudAi), which the status line names whenever it is on;
 * with it off, Bharosa's own network calls are 0. Speech in is another matter:
 * - sherpa-onnx runs in Bharosa's own process, so the audio stays on the phone;
 * - Android's SpeechRecognizer is the phone's speech service (usually
 *   Google's). EXTRA_PREFER_OFFLINE is only a hint, and Ear retries the
 *   system recognizer when the on-device one lacks the language, so it may
 *   send audio over the internet unless airplane mode is on.
 * The judges read these lines on the mirror, so they must be checkable.
 */
object VoiceClaims {
    /**
     * The header counter: Bharosa's own network calls since the app started
     * (flow/NetCalls, the cloud AI's requests). Never "cloud calls": that would
     * claim the speech service too. "Bharosa network calls: 0" with the cloud AI
     * off and nothing sent; "Bharosa network calls: 3 (cloud AI on)";
     * "Bharosa network calls: 3 (cloud AI now off)" after it was turned off.
     */
    fun network(calls: Int, cloudOn: Boolean): String = "Bharosa network calls: $calls" + when {
        cloudOn -> " (cloud AI on)"
        calls > 0 -> " (cloud AI now off)"
        else -> ""
    }

    /** Short form for the status line and the readout. */
    fun voiceIn(engine: Engine): String = when (engine) {
        Engine.SHERPA -> "on this phone (sherpa-onnx), audio stays on the phone"
        Engine.ANDROID -> "phone's speech service (Android), may use the internet unless airplane mode is on"
    }

    /** The status line under the header. */
    fun status(langLabel: String, engine: Engine, model: String? = null, cloud: Boolean = false): String =
        "Language: $langLabel  ·  Voice in: ${voiceIn(engine)}  ·  " +
            "Picker: ladder, ${model?.let { "$it, then keyword matcher" } ?: "keyword matcher (no model loaded)"}  ·  " +
            (if (cloud) "Cloud AI on: requests go over the internet" else "No internet used by Bharosa")

    /** Added to the HEARD step of a spoken request, and noted before the mic opens for a yes. */
    fun heardDetail(engine: Engine, timing: String?): String =
        "voice in: ${voiceIn(engine)}" + (timing?.let { "; $it" } ?: "")

    fun listeningForYes(engine: Engine): String =
        "Listening for yes or no (the mic opened by itself after the question). Voice in: ${voiceIn(engine)}"

    /** First-run screen, microphone: when the mic opens, and where the audio may go. */
    val MIC_WHY = Words(
        "So Bharosa can hear you. The microphone opens when you tap the big button, and again by itself " +
            "after Bharosa asks a question, to hear your yes or no. Bharosa uses the internet only for its cloud AI, and you can turn that off. " +
            "When a language has no speech model on the phone, the phone's own speech service listens, " +
            "and it may use the internet unless airplane mode is on.",
        "ताकि भरोसा आपकी बात सुन सके। बड़ा बटन दबाने पर माइक खुलता है, और भरोसा के सवाल पूछने के बाद " +   // needs native check
            "आपकी हाँ या ना सुनने के लिए अपने आप फिर खुलता है। भरोसा इंटरनेट सिर्फ़ अपने क्लाउड AI के लिए इस्तेमाल करता है, जिसे आप बंद कर सकते हैं। " +    // needs native check
            "जिस भाषा का बोली मॉडल फ़ोन पर नहीं है, उसमें फ़ोन की अपनी बोली पहचान सेवा सुनती है, " +           // needs native check
            "और एयरप्लेन मोड चालू न हो तो वह इंटरनेट इस्तेमाल कर सकती है।",                                  // needs native check
        "భరోసా మీ మాట వినడానికి. పెద్ద బటన్ నొక్కినప్పుడు మైక్ తెరుచుకుంటుంది, భరోసా ప్రశ్న అడిగిన తర్వాత " +  // needs native check
            "మీ అవును లేదా వద్దు వినడానికి మళ్ళీ దానంతట అదే తెరుచుకుంటుంది. భరోసా ఇంటర్నెట్‌ను తన క్లౌడ్ AI కోసమే వాడుతుంది, దాన్ని మీరు ఆపవచ్చు. " +     // needs native check
            "ఏ భాషకు ఫోన్‌లో మాట మోడల్ లేదో, ఆ భాషలో ఫోన్ సొంత మాట గుర్తింపు సేవ వింటుంది, " +                     // needs native check
            "ఎయిర్‌ప్లేన్ మోడ్ ఆన్‌లో లేకపోతే అది ఇంటర్నెట్ వాడవచ్చు.",                                          // needs native check
    )
}
