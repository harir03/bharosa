package app.bharosa.core.embed

import java.text.Normalizer

/**
 * The SentencePiece unigram tokenizer of XLM-RoBERTa, which
 * multilingual-e5-small uses, in plain Kotlin (no native library), read from
 * the model's Hugging Face tokenizer.json ([fromTokenizerJson]).
 *
 * What it does, following the tokenizer.json pipeline:
 * - normalize: Unicode NFKC, then runs of whitespace to one space, trimmed.
 *   The real normalizer is SentencePiece's "precompiled charsmap"
 *   (nmt_nfkc); NFKC is the same for ordinary Hindi and English text but
 *   can differ on rare control or compatibility characters. // approximation
 * - pre-tokenize (Metaspace): each word gets "▁" in front.
 * - model (Unigram): per word, the split into vocabulary pieces with the
 *   highest total log-probability (Viterbi). A character no piece covers
 *   becomes the unknown token with the lowest score minus 10, and unknown
 *   tokens side by side become one, as in Hugging Face's Unigram.
 * - post-process: <s> ids </s>, cut to [maxTokens].
 *
 * Ids are positions in the vocab list, which in tokenizer.json already
 * include the fairseq offset (<s>=0, <pad>=1, </s>=2, <unk>=3).
 */
class UnigramTokenizer(
    pieces: List<Pair<String, Double>>,
    val unkId: Int,
    val bosId: Int = 0,
    val eosId: Int = 2,
    val maxTokens: Int = 128,
) {
    private val ids = HashMap<String, Int>(pieces.size * 2)
    private val scores = DoubleArray(pieces.size)
    private val maxPieceChars: Int
    private val unkScore: Double

    init {
        require(pieces.isNotEmpty()) { "empty vocab" }
        require(unkId in pieces.indices) { "unk id $unkId out of range" }
        require(maxTokens >= 2) { "maxTokens must leave room for <s> and </s>" }
        var longest = 1
        var min = Double.MAX_VALUE
        pieces.forEachIndexed { i, (p, s) ->
            scores[i] = s
            if (i != unkId && i != bosId && i != eosId) {
                ids.putIfAbsent(p, i)
                if (p.length > longest) longest = p.length
            }
            if (s < min) min = s
        }
        maxPieceChars = longest
        unkScore = min - UNK_PENALTY
    }

    val size: Int get() = scores.size

    /** Token ids with <s> and </s>, at most [maxTokens]. */
    fun encode(text: String): IntArray {
        val out = ArrayList<Int>()
        out += bosId
        for (word in words(text)) {
            for (id in viterbi(word)) {
                if (out.size >= maxTokens - 1) break
                out += id
            }
            if (out.size >= maxTokens - 1) break
        }
        out += eosId
        return out.toIntArray()
    }

    /** The pieces of [text] without <s> and </s>, for tests and the readout. */
    fun pieces(text: String): List<String> = words(text).flatMap { w -> split(w).map { it.second } }

    private fun words(text: String): List<String> = normalize(text).split(' ').filter { it.isNotEmpty() }.map { SPACE + it }

    private fun viterbi(word: String): List<Int> = split(word).map { it.first }

    /** The best split of one word as (id, piece) pairs. */
    private fun split(word: String): List<Pair<Int, String>> {
        val n = word.length
        val best = DoubleArray(n + 1) { Double.NEGATIVE_INFINITY }
        val from = IntArray(n + 1) { -1 }
        val idAt = IntArray(n + 1) { -1 }
        best[0] = 0.0
        var i = 0
        while (i < n) {
            if (best[i] == Double.NEGATIVE_INFINITY) { i++; continue }
            if (Character.isLowSurrogate(word[i])) { i++; continue }   // never start inside a surrogate pair
            val charEnd = i + Character.charCount(word.codePointAt(i))
            var coveredOne = false
            var end = i + 1
            val last = minOf(n, i + maxPieceChars)
            while (end <= last) {
                if (end < n && Character.isLowSurrogate(word[end])) { end++; continue }
                val id = ids[word.substring(i, end)]
                if (id != null) {
                    if (end == charEnd) coveredOne = true
                    val s = best[i] + scores[id]
                    if (s > best[end]) { best[end] = s; from[end] = i; idAt[end] = id }
                }
                end++
            }
            if (!coveredOne) {
                val s = best[i] + unkScore
                if (s > best[charEnd]) { best[charEnd] = s; from[charEnd] = i; idAt[charEnd] = unkId }
            }
            i = charEnd
        }
        val outRev = ArrayList<Pair<Int, String>>()
        var at = n
        while (at > 0) {
            val f = from[at]
            check(f >= 0) { "no split for \"$word\"" }
            outRev += idAt[at] to word.substring(f, at)
            at = f
        }
        outRev.reverse()
        // Unknown pieces side by side become one unknown token.
        val fused = ArrayList<Pair<Int, String>>(outRev.size)
        for (p in outRev) {
            val prev = fused.lastOrNull()
            if (p.first == unkId && prev != null && prev.first == unkId) fused[fused.size - 1] = unkId to prev.second + p.second
            else fused += p
        }
        return fused
    }

    companion object {
        /** SentencePiece's word-start mark (U+2581), the Metaspace replacement. */
        const val SPACE = "\u2581"
        /** kUnkPenalty in SentencePiece and Hugging Face's Unigram. */
        const val UNK_PENALTY = 10.0

        fun normalize(text: String): String =
            Normalizer.normalize(text, Normalizer.Form.NFKC).replace(WS, " ").trim()

        private val WS = Regex("\\s+")

        /**
         * Reads the "model" object of a Hugging Face tokenizer.json: type must
         * be "Unigram"; unk_id and the vocab list of [piece, score] pairs.
         * A purpose-made scanner, not a full JSON parser: the real file is
         * about 17 MB with 250 002 pieces, too big for core's small Json reader.
         */
        fun fromTokenizerJson(json: String, maxTokens: Int = 128): UnigramTokenizer {
            val model = keyAt(json, "model", 0) ?: throw IllegalArgumentException("no \"model\" in tokenizer.json")
            val type = keyAt(json, "type", model) ?: throw IllegalArgumentException("no model type")
            val scan = Scan(json, type)
            val typeName = scan.string()
            require(typeName == "Unigram") { "model type is $typeName, not Unigram" }
            val unk = keyAt(json, "unk_id", model)?.let { Scan(json, it).number().toInt() } ?: throw IllegalArgumentException("no unk_id")
            val vocabAt = keyAt(json, "vocab", model) ?: throw IllegalArgumentException("no vocab")
            val v = Scan(json, vocabAt)
            val pieces = ArrayList<Pair<String, Double>>(256_000)
            v.expect('[')
            if (!v.peekIs(']')) {
                while (true) {
                    v.expect('[')
                    val piece = v.string()
                    v.expect(',')
                    val score = v.number()
                    v.expect(']')
                    pieces += piece to score
                    if (v.peekIs(',')) { v.expect(','); continue }
                    break
                }
            }
            v.expect(']')
            return UnigramTokenizer(pieces, unk, maxTokens = maxTokens)
        }

        /** Position just after `"key":` (whitespace skipped), searching from [from]; null if absent. */
        private fun keyAt(json: String, key: String, from: Int): Int? {
            val needle = "\"$key\""
            var at = json.indexOf(needle, from)
            while (at >= 0) {
                var k = at + needle.length
                while (k < json.length && json[k].isWhitespace()) k++
                if (k < json.length && json[k] == ':') {
                    k++
                    while (k < json.length && json[k].isWhitespace()) k++
                    return k
                }
                at = json.indexOf(needle, at + 1)
            }
            return null
        }
    }

    private class Scan(val s: String, var i: Int) {
        fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
        fun peekIs(c: Char): Boolean { ws(); return i < s.length && s[i] == c }
        fun expect(c: Char) { ws(); require(i < s.length && s[i] == c) { "expected '$c' at $i" }; i++ }
        fun string(): String {
            expect('"')
            val b = StringBuilder()
            while (true) {
                require(i < s.length) { "unterminated string" }
                val c = s[i++]
                when (c) {
                    '"' -> return b.toString()
                    '\\' -> {
                        require(i < s.length) { "bad escape" }
                        when (val e = s[i++]) {
                            '"', '\\', '/' -> b.append(e)
                            'b' -> b.append('\b'); 'f' -> b.append('\u000C'); 'n' -> b.append('\n')
                            'r' -> b.append('\r'); 't' -> b.append('\t')
                            'u' -> { require(i + 4 <= s.length) { "bad \\u" }; b.append(s.substring(i, i + 4).toInt(16).toChar()); i += 4 }
                            else -> throw IllegalArgumentException("bad escape \\$e")
                        }
                    }
                    else -> b.append(c)
                }
            }
        }
        fun number(): Double {
            ws()
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++
            require(i > start) { "expected a number at $start" }
            return s.substring(start, i).toDouble()
        }
    }
}
