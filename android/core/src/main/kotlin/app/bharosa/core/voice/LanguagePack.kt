package app.bharosa.core.voice

import app.bharosa.core.fix.Tri

/**
 * Whether the phone can hear a language without the internet, from what
 * Android's on-device recognizer reports (RecognitionSupport, Android 13+):
 * installed, being downloaded, downloadable, or online only. Bharosa itself
 * has no internet permission, so it never downloads anything; it asks
 * Android to fetch the language (SpeechRecognizer.triggerModelDownload), the
 * way the phone's own settings would. Voices for speaking are fetched by the
 * phone's text-to-speech engine in the same way.
 */
enum class PackState(val readout: String) {
    READY("ready, works offline"),
    DOWNLOADING("downloading"),
    CAN_DOWNLOAD("can be downloaded"),
    ONLINE_ONLY("works only with the internet"),
    NOT_SUPPORTED("not offered by this phone"),
    UNKNOWN("this phone can't tell (Android 12 or older, or no on-device recognizer)"),
}

object LanguagePack {
    private fun has(list: List<String>, tag: String): Boolean {
        val lang = tag.lowercase().take(2)
        return list.any { it.lowercase().replace('_', '-').let { l -> l == tag.lowercase() || l.take(2) == lang && (l.length == 2 || l[2] == '-') } }
    }

    fun speechState(tag: String, installed: List<String>, pending: List<String>, supported: List<String>, online: List<String>): PackState = when {
        has(installed, tag) -> PackState.READY
        has(pending, tag) -> PackState.DOWNLOADING
        has(supported, tag) -> PackState.CAN_DOWNLOAD
        has(online, tag) -> PackState.ONLINE_ONLY
        else -> PackState.NOT_SUPPORTED
    }

    /** The line shown beside a language, and whether it gets a Download button. */
    fun speechLine(s: PackState): Pair<Tri, Boolean> = when (s) {
        PackState.READY -> Tri("Listening: ready, works offline", "सुनना: तैयार, बिना इंटरनेट", "వినడం: సిద్ధం, ఇంటర్నెట్ లేకుండా") to false     // needs native check (hi, te)
        PackState.DOWNLOADING -> Tri("Listening: downloading…", "सुनना: डाउनलोड हो रहा है…", "వినడం: డౌన్‌లోడ్ అవుతోంది…") to false                 // needs native check (hi, te)
        PackState.CAN_DOWNLOAD -> Tri("Listening: not on the phone yet", "सुनना: अभी फ़ोन पर नहीं", "వినడం: ఇంకా ఫోన్‌లో లేదు") to true              // needs native check (hi, te)
        PackState.ONLINE_ONLY -> Tri("Listening: needs the internet on this phone", "सुनना: इस फ़ोन पर इंटरनेट चाहिए", "వినడం: ఈ ఫోన్‌లో ఇంటర్నెట్ కావాలి") to false  // needs native check (hi, te)
        PackState.NOT_SUPPORTED -> Tri("Listening: this phone doesn't offer it", "सुनना: यह फ़ोन नहीं देता", "వినడం: ఈ ఫోన్ ఇవ్వదు") to false           // needs native check (hi, te)
        PackState.UNKNOWN -> Tri("Listening: check in the phone's speech settings", "सुनना: फ़ोन की आवाज़ सेटिंग देखिए", "వినడం: ఫోన్ స్పీచ్ సెట్టింగ్స్ చూడండి") to false  // needs native check (hi, te)
    }

    fun voiceLine(hasVoice: Boolean?): Pair<Tri, Boolean> = when (hasVoice) {
        true -> Tri("Speaking: voice ready", "बोलना: आवाज़ तैयार", "మాట్లాడటం: గొంతు సిద్ధం") to false                                                  // needs native check (hi, te)
        false -> Tri("Speaking: no voice yet", "बोलना: अभी आवाज़ नहीं", "మాట్లాడటం: ఇంకా గొంతు లేదు") to true                                         // needs native check (hi, te)
        null -> Tri("Speaking: starting…", "बोलना: शुरू हो रहा है…", "మాట్లాడటం: మొదలవుతోంది…") to false                                             // needs native check (hi, te)
    }
}
