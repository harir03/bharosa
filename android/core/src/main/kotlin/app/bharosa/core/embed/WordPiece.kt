package app.bharosa.core.embed

import java.text.Normalizer

/**
 * The BERT tokenizer (basic tokenization, then WordPiece) for sentence
 * models that ship a vocab.txt, such as LaBSE or a multilingual BERT
 * sentence model. Pure Kotlin so it is tested on the JVM.
 *
 * Steps, as in BERT's tokenization.py: drop control characters, put spaces
 * around punctuation and CJK characters, optionally lower-case and strip
 * accents (uncased models only: stripping marks would break Indic vowel
 * signs, so it is off unless [lowercase] is on), then split each word into
 * the longest pieces in the vocabulary, inner pieces marked "##".
 * SentencePiece models (XLM-R, multilingual-e5) need their own tokenizer
 * and are not read here.
 */
class WordPiece(
    private val vocab: Map<String, Int>,
    private val lowercase: Boolean,
    private val maxLen: Int = 128,
    private val maxCharsPerWord: Int = 100,
) {
    val cls = vocab["[CLS]"] ?: error("vocab has no [CLS]")
    val sep = vocab["[SEP]"] ?: error("vocab has no [SEP]")
    val unk = vocab["[UNK]"] ?: error("vocab has no [UNK]")

    /** Token ids with [CLS] first and [SEP] last, at most [maxLen], and the matching attention mask (all 1). */
    data class Encoded(val ids: LongArray, val mask: LongArray, val pieces: List<String>)

    companion object {
        /** vocab.txt: one token a line, the line number is its id. */
        fun readVocab(lines: Sequence<String>): Map<String, Int> {
            val out = HashMap<String, Int>()
            lines.forEachIndexed { i, l -> val t = l.trimEnd('\n', '\r'); if (t.isNotEmpty() && t !in out) out[t] = i }
            return out
        }

        /** An uncased vocabulary has no token with a capital Latin letter in it. */
        fun looksUncased(vocab: Map<String, Int>): Boolean =
            vocab.keys.none { k -> !k.startsWith("[") && k.any { it in 'A'..'Z' } }

        private fun isPunct(c: Char): Boolean {
            val cp = c.code
            if (cp in 33..47 || cp in 58..64 || cp in 91..96 || cp in 123..126) return true
            return when (Character.getType(c).toByte()) {
                Character.CONNECTOR_PUNCTUATION, Character.DASH_PUNCTUATION, Character.START_PUNCTUATION,
                Character.END_PUNCTUATION, Character.INITIAL_QUOTE_PUNCTUATION, Character.FINAL_QUOTE_PUNCTUATION,
                Character.OTHER_PUNCTUATION -> true
                else -> false
            }
        }

        private fun isCjk(cp: Int) = cp in 0x4E00..0x9FFF || cp in 0x3400..0x4DBF || cp in 0x20000..0x2A6DF ||
            cp in 0xF900..0xFAFF || cp in 0x2F800..0x2FA1F
    }

    /** Words after BERT's basic tokenization. */
    fun basic(text: String): List<String> {
        val sb = StringBuilder()
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val ch = String(Character.toChars(cp))
            i += Character.charCount(cp)
            if (cp == 0 || cp == 0xFFFD) continue
            if (Character.isWhitespace(cp)) { sb.append(' '); continue }
            if (Character.getType(cp) == Character.CONTROL.toInt() || Character.getType(cp) == Character.FORMAT.toInt()) {
                // ZWJ/ZWNJ shape Indic text; they are dropped like other format characters, as BERT does.
                continue
            }
            if (isCjk(cp) || (ch.length == 1 && isPunct(ch[0]))) sb.append(' ').append(ch).append(' ') else sb.append(ch)
        }
        return sb.toString().split(' ').filter { it.isNotEmpty() }.map { w ->
            if (!lowercase) w else Normalizer.normalize(w.lowercase(), Normalizer.Form.NFD)
                .filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
        }
    }

    /** One word into pieces, longest match first; [UNK] when a part is missing or the word is too long. */
    fun pieces(word: String): List<String> {
        if (word.length > maxCharsPerWord) return listOf("[UNK]")
        val out = ArrayList<String>()
        var start = 0
        while (start < word.length) {
            var end = word.length
            var hit: String? = null
            while (start < end) {
                val sub = (if (start > 0) "##" else "") + word.substring(start, end)
                if (sub in vocab) { hit = sub; break }
                end--
            }
            if (hit == null) return listOf("[UNK]")
            out += hit
            start = end
        }
        return out
    }

    fun encode(text: String): Encoded {
        val ps = basic(text).flatMap(::pieces).take(maxLen - 2)
        val ids = LongArray(ps.size + 2)
        ids[0] = cls.toLong()
        ps.forEachIndexed { k, p -> ids[k + 1] = (vocab[p] ?: unk).toLong() }
        ids[ids.lastIndex] = sep.toLong()
        return Encoded(ids, LongArray(ids.size) { 1L }, ps)
    }
}
