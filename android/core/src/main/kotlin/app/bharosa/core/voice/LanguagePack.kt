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
        PackState.READY -> Tri("Listening: ready, works offline", "सुनना: तैयार, बिना इंटरनेट") to false     // needs native check (hi)
        PackState.DOWNLOADING -> Tri("Listening: downloading…", "सुनना: डाउनलोड हो रहा है…") to false                 // needs native check (hi)
        PackState.CAN_DOWNLOAD -> Tri("Listening: not on the phone yet", "सुनना: अभी फ़ोन पर नहीं") to true              // needs native check (hi)
        PackState.ONLINE_ONLY -> Tri("Listening: needs the internet on this phone", "सुनना: इस फ़ोन पर इंटरनेट चाहिए") to false  // needs native check (hi)
        PackState.NOT_SUPPORTED -> Tri("Listening: this phone doesn't offer it", "सुनना: यह फ़ोन नहीं देता") to false           // needs native check (hi)
        PackState.UNKNOWN -> Tri("Listening: check in the phone's speech settings", "सुनना: फ़ोन की आवाज़ सेटिंग देखिए") to false  // needs native check (hi)
    }

    fun voiceLine(hasVoice: Boolean?): Pair<Tri, Boolean> = when (hasVoice) {
        true -> Tri("Speaking: voice ready", "बोलना: आवाज़ तैयार") to false                                                  // needs native check (hi)
        false -> Tri("Speaking: no voice yet", "बोलना: अभी आवाज़ नहीं") to true                                         // needs native check (hi)
        null -> Tri("Speaking: starting…", "बोलना: शुरू हो रहा है…") to false                                             // needs native check (hi)
    }
}
