package app.bharosa.core.read

import app.bharosa.core.Matcher
import app.bharosa.core.flow.Words

/**
 * "Read this aloud" (built 20 Dec): long text (a shared message, a letter, a
 * page) is cut into parts at sentence ends, including the Hindi danda (।),
 * and read one part at a time, with back, next, pause, and four speeds.
 * app/read/TextReader.kt speaks each part with TextToSpeech.
 */
object Chunker {
    const val MAX = 400
    /** Longest text taken; anything after it is dropped. */
    const val LIMIT = 20_000

    /** After . ! ? and a space, after a danda (। ॥) with or without one, and at line breaks. */
    private val SENTENCE_END = Regex("(?<=[.!?])\\s+|(?<=[।॥])\\s*|\\n+")

    /** Sentences packed into parts of at most [max] characters; a sentence longer than that is cut at a comma or a space. */
    fun split(text: String, max: Int = MAX): List<String> {
        val t = text.take(LIMIT).replace("\r", "").replace(Regex("[ \\t]+"), " ").trim()
        if (t.isEmpty()) return emptyList()
        val sentences = t.split(SENTENCE_END).map { it.trim() }.filter { it.isNotEmpty() }.flatMap { cut(it, max) }
        val parts = mutableListOf<String>()
        val cur = StringBuilder()
        for (s in sentences) {
            if (cur.isNotEmpty() && cur.length + 1 + s.length > max) { parts += cur.toString(); cur.clear() }
            if (cur.isNotEmpty()) cur.append(' ')
            cur.append(s)
        }
        if (cur.isNotEmpty()) parts += cur.toString()
        return parts
    }

    /** One over-long sentence into pieces of at most [max]: at the last comma, else the last space, else hard. */
    private fun cut(s: String, max: Int): List<String> {
        if (s.length <= max) return listOf(s)
        val out = mutableListOf<String>()
        var rest = s
        while (rest.length > max) {
            val window = rest.substring(0, max)
            val at = listOf(window.lastIndexOf(", "), window.lastIndexOf("، "), window.lastIndexOf(' ')).firstOrNull { it > max / 3 }
            val end = if (at == null) max else at + 1
            out += rest.substring(0, end).trim()
            rest = rest.substring(end).trim()
        }
        if (rest.isNotEmpty()) out += rest
        return out
    }
}

/**
 * Where the reading is: which part, how fast, playing or paused. Every
 * command returns what the app should do. Each part spoken gets a new
 * [ticket]; a "done" for an old ticket (a part cut off by back, next or pause)
 * is ignored, so it never skips a part.
 */
class ReaderState(text: String, max: Int = Chunker.MAX) {
    val parts: List<String> = Chunker.split(text, max)
    var position = 0; private set
    var rateIndex = 1; private set   // RATES[1] = 1.0, normal speed
    var playing = false; private set
    var ticket = 0; private set

    val rate: Float get() = RATES[rateIndex]
    val isEmpty: Boolean get() = parts.isEmpty()

    sealed interface Do {
        data class Speak(val text: String, val rate: Float, val ticket: Int, val position: Int, val of: Int) : Do
        /** Stop speaking; nothing more. */
        data object Silence : Do
        /** All read: stop, and the reader goes back to the start. */
        data object Finished : Do
        data object Nothing : Do
    }

    fun play(): Do {
        if (parts.isEmpty()) return Do.Nothing
        playing = true
        return speak()
    }

    fun pause(): Do {
        if (!playing) return Do.Nothing
        playing = false
        ticket++
        return Do.Silence
    }

    fun toggle(): Do = if (playing) pause() else play()

    fun next(): Do {
        if (position + 1 >= parts.size) return Do.Nothing
        position++
        return if (playing) speak() else Do.Nothing
    }

    fun back(): Do {
        if (parts.isEmpty()) return Do.Nothing
        if (position > 0) position--
        return if (playing) speak() else Do.Nothing
    }

    fun faster(): Do = setRate(rateIndex + 1)
    fun slower(): Do = setRate(rateIndex - 1)

    /** A new speed starts the part again at once when playing. */
    fun setRate(index: Int): Do {
        val i = index.coerceIn(0, RATES.size - 1)
        if (i == rateIndex) return Do.Nothing
        rateIndex = i
        return if (playing) speak() else Do.Nothing
    }

    /** TextToSpeech finished the part with [id]. [failed]: it could not speak it. */
    fun done(id: Int, failed: Boolean = false): Do {
        if (!playing || id != ticket) return Do.Nothing
        if (failed) { playing = false; ticket++; return Do.Silence }
        if (position + 1 < parts.size) { position++; return speak() }
        playing = false
        position = 0
        ticket++
        return Do.Finished
    }

    /** Stop (StopBus): silent, and stays where it was. */
    fun stop(): Do = pause()

    private fun speak(): Do {
        ticket++
        return Do.Speak(parts[position], rate, ticket, position, parts.size)
    }

    companion object {
        val RATES = floatArrayOf(0.75f, 1.0f, 1.25f, 1.5f)
    }
}

/** "Read this", "padh ke sunao", "చదివి వినిపించు". // needs native check */
object ReadWords {
    private const val MAX_WORDS = 6
    private val WORDS = listOf(
        "read this", "read it", "read aloud", "read out", "read it out", "read this out", "read to me", "read this to me", "read it to me",
        "padho", "padhiye", "padh ke sunao", "padhkar sunao", "padh do", "padh dijiye",
        "पढ़ो", "पढ़िए", "पढ़िये", "पढ़कर सुनाओ", "पढ़ के सुनाओ", "पढ़ दो", "पढ़ दीजिए",
        "chaduvu", "chadavandi", "chadivi vinipinchu", "chadivi vinipinchandi",
        "చదువు", "చదవండి", "చదివి వినిపించు", "చదివి వినిపించండి",
    ).map(Matcher::normalize)

    /** A short sentence (at most [MAX_WORDS] words) with a read word in it. */
    fun isReadAsk(text: String): Boolean {
        val norm = Matcher.normalize(text)
        if (norm.split(' ').size > MAX_WORDS) return false
        // "Don't read this", "mat padho": no wins.
        if (app.bharosa.core.match.Negation.saysDont(text)) return false
        val n = " $norm "
        return WORDS.any { n.contains(" $it ") }
    }

    /**
     * Why "read this" won't read the app behind Bharosa (security review, 20 Dec),
     * or null when it may: a payment or bank app, or a screen with card,
     * account, Aadhaar, balance or password details ([ReadAloud.screenMayBeRead]).
     * The same lines the screen tour says for those screens.
     */
    fun screenRefusal(text: String?, moneyApp: Boolean): Words? = when {
        moneyApp -> app.bharosa.core.explain.ExplainWords.MONEY_APP.let { Words(it.en, it.hi, it.te) }
        text != null && !app.bharosa.core.notify.ReadAloud.screenMayBeRead(text, moneyApp = false) ->
            app.bharosa.core.explain.ExplainWords.PRIVATE.let { Words(it.en, it.hi, it.te) }
        else -> null
    }

    val NOTHING_TO_READ = Words(
        "To have something read aloud, share the text to Bharosa and pick Read aloud.",
        "कुछ पढ़वाने के लिए उस लेख को भरोसा पर शेयर कीजिए और 'पढ़कर सुनाओ' चुनिए।",          // needs native check
        "ఏదైనా చదివించాలంటే, ఆ రాతను భరోసాకు షేర్ చేసి 'చదివి వినిపించు' ఎంచుకోండి.")         // needs native check
}
