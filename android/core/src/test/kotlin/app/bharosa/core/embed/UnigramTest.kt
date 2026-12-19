package app.bharosa.core.embed

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** The unigram tokenizer on a small made-up vocab (the real one has 250 002 pieces). */
class UnigramTest {
    private val S = UnigramTokenizer.SPACE
    private val phone = UnigramTokenizer.normalize("फ़ोन")   // NFKC splits the nukta letter: pieces are stored normalized

    private val vocab = listOf(
        "<s>" to 0.0, "<pad>" to 0.0, "</s>" to 0.0, "<unk>" to 0.0,
        S to -2.0,              // 4
        "${S}hello" to -1.0,    // 5
        "${S}hell" to -3.0,     // 6
        "o" to -2.0,            // 7
        "${S}wor" to -2.0,      // 8
        "ld" to -2.0,           // 9
        "${S}world" to -1.5,    // 10
        "${S}$phone" to -1.0,   // 11
        "${S}a" to -4.0,        // 12
        "b" to -4.0,            // 13
        "${S}ab" to -9.0,       // 14
    )
    private val tok = UnigramTokenizer(vocab, unkId = 3)

    @Test fun wholeWordsWin() {
        assertEquals(listOf("${S}hello", "${S}world"), tok.pieces("hello world"))
        assertContentEquals(intArrayOf(0, 5, 10, 2), tok.encode("hello world"))
    }

    @Test fun viterbiTakesTheBestTotalNotTheLongestPiece() {
        // ▁ab alone scores -9; ▁a + b scores -8, so the split wins.
        assertEquals(listOf("${S}a", "b"), tok.pieces("ab"))
        // ▁hello (-1) beats ▁hell + o (-5).
        assertEquals(listOf("${S}hello"), tok.pieces("hello"))
    }

    @Test fun unknownCharactersBecomeOneUnknownToken() {
        assertEquals(listOf("${S}hell", "xy"), tok.pieces("hellxy"))
        assertContentEquals(intArrayOf(0, 6, 3, 2), tok.encode("hellxy"))
    }

    @Test fun anEmojiIsOneUnknownNotTwoHalves() {
        assertEquals(listOf(S, "\uD83D\uDE00"), tok.pieces("\uD83D\uDE00"))
        assertContentEquals(intArrayOf(0, 5, 4, 3, 2), tok.encode("hello \uD83D\uDE00"))
    }

    @Test fun hindiWordMatchesItsNormalizedPiece() {
        assertContentEquals(intArrayOf(0, 11, 2), tok.encode("फ़ोन"))
        assertContentEquals(intArrayOf(0, 11, 2), tok.encode("फ़ोन"))   // the composed and decomposed spellings agree
    }

    @Test fun whitespaceAndWidthAreNormalized() {
        assertContentEquals(tok.encode("hello world"), tok.encode("  hello\t\n world  "))
        assertContentEquals(tok.encode("hello"), tok.encode("ｈｅｌｌｏ"))
        assertContentEquals(intArrayOf(0, 2), tok.encode("   "))
    }

    @Test fun longInputIsCutButKeepsTheEndToken() {
        val short = UnigramTokenizer(vocab, unkId = 3, maxTokens = 4)
        assertContentEquals(intArrayOf(0, 5, 10, 2), short.encode("hello world hello world"))
    }

    @Test fun readsTokenizerJson() {
        val json = """
            {"version": "1.0", "added_tokens": [{"id": 0, "content": "<s>"}],
             "normalizer": {"type": "Sequence", "normalizers": []},
             "pre_tokenizer": {"type": "Metaspace", "replacement": "\u2581"},
             "model": {"type": "Unigram", "unk_id": 3, "vocab": [
               ["<s>", 0.0], ["<pad>", 0.0], ["</s>", 0.0], ["<unk>", 0.0],
               ["\u2581hello", -1.5], ["\u2581\"q\"", -2e0], ["o\\/k", -3.25]
             ], "byte_fallback": false}}
        """.trimIndent()
        val t = UnigramTokenizer.fromTokenizerJson(json)
        assertEquals(7, t.size)
        assertEquals(3, t.unkId)
        assertContentEquals(intArrayOf(0, 4, 5, 2), t.encode("hello \"q\""))
    }

    @Test fun refusesOtherTokenizerTypes() {
        assertFailsWith<IllegalArgumentException> {
            UnigramTokenizer.fromTokenizerJson("""{"model": {"type": "BPE", "vocab": {}, "merges": []}}""")
        }
        assertFailsWith<IllegalArgumentException> { UnigramTokenizer.fromTokenizerJson("""{"normalizer": null}""") }
    }
}
