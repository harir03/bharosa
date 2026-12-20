package app.bharosa.core.voice

import app.bharosa.core.Matcher

/**
 * "Stop" in Telugu, Hindi and English (built 20 Dec on Hari's ask "stop
 * anywhere"). The app's StopBus ends everything that is running when this
 * says yes: speech, a yes question, a task in another app, the guide, the
 * screen tour, reading aloud.
 *
 * Only a sentence that is nothing but a stop counts ("stop", "bas karo",
 * "ఆపండి", "please stop talking"). A sentence that names something else is a
 * request, not a stop: "stop the torch" turns the torch off, "calls stop ho
 * gaye" is a problem to fix, "torch aapu" is the torch. So every word must be
 * a stop word or a filler from the lists below. // needs native check
 */
object StopWords {
    private val STOP = listOf(
        // English
        "stop", "stop it", "stop that", "stop talking", "stop speaking", "stop reading", "be quiet", "quiet", "silence",
        "shut up", "enough", "that's enough", "cancel", "halt", "pause", "hush",
        // Hindi, Devanagari
        "रुको", "रुकिए", "रुकिये", "रुक", "रुक जाओ", "रुक जाइए", "बस", "बस करो", "बस कीजिए", "बस बस", "बंद करो", "बंद कीजिए",
        "चुप", "चुप करो", "चुप हो जाओ", "ठहरो", "स्टॉप", "रहने दो", "छोड़ो",
        // Hindi, Roman
        "ruko", "rukiye", "rukie", "ruk", "ruk jao", "ruk jaiye", "bas", "bas karo", "bas kijiye", "bus karo", "band karo", "band kijiye",
        "chup", "chup karo", "chup ho jao", "thehro", "rehne do", "rahne do", "chhodo", "chodo",
        // Telugu, script
        "ఆపు", "ఆపండి", "ఆపేయి", "ఆపేయండి", "ఆగు", "ఆగండి", "ఆగిపో", "చాలు", "చాలండి", "ఇక చాలు", "ఊరుకో", "ఊరుకోండి", "స్టాప్", "వద్దు ఆపు",
        // Telugu, Roman
        "aapu", "apu", "aapandi", "apandi", "aapeyi", "aapeyandi", "aagu", "agu", "aagandi", "agandi", "aagipo", "chaalu", "chalu",
        "chaalandi", "ika chaalu", "oorukoo", "uruko", "oorukondi",
    ).map(Matcher::normalize)

    /** Words that may stand beside a stop without changing it. */
    private val FILLER = listOf(
        "please", "pls", "now", "right", "now", "bharosa", "ok", "okay", "just", "it", "that", "talking", "speaking", "reading",
        "everything", "all", "this", "the", "oh",
        "अब", "जी", "भरोसा", "प्लीज़", "प्लीज", "भी", "सब", "यह", "ये", "अभी",
        "ab", "ji", "abhi", "sab", "ye", "yeh", "na", "naa",
        "ఇప్పుడు", "భరోసా", "ప్లీజ్", "అంతా", "ఇక", "ippudu", "ika", "antha", "anta",
    ).map(Matcher::normalize).toSet()

    private const val MAX_WORDS = 5

    fun isStop(text: String?): Boolean {
        if (text == null) return false
        val tokens = Matcher.normalize(text).split(' ').filter { it.isNotEmpty() }
        if (tokens.isEmpty() || tokens.size > MAX_WORDS) return false
        val covered = BooleanArray(tokens.size)
        var found = false
        for (w in STOP) {
            val ws = w.split(' ')
            for (i in 0..tokens.size - ws.size) {
                if (tokens.subList(i, i + ws.size) == ws) {
                    found = true
                    for (k in ws.indices) covered[i + k] = true
                }
            }
        }
        return found && tokens.indices.all { covered[it] || tokens[it] in FILLER }
    }
}
