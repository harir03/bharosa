package app.bharosa.core.embed

import app.bharosa.core.KeywordPicker
import app.bharosa.core.Ladder
import app.bharosa.core.RecipeId
import app.bharosa.core.Rung
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A fake embedder for the JVM: character trigrams hashed into 512 numbers.
 * Sentences that share many letters come out close, which is enough to test
 * the picker's rules (threshold, margin, keywords in charge, fall-through).
 */
class TrigramEmbedder : Embedder {
    override val name = "trigram test embedder"
    var calls = 0
    override fun embed(text: String): FloatArray? {
        calls++
        if (text == "FAIL") return null
        val v = FloatArray(512)
        val t = " " + text.lowercase() + " "
        for (i in 0 until t.length - 2) v[Math.floorMod(t.substring(i, i + 3).hashCode(), 512)] += 1f
        return v
    }
}

class EmbeddingTest {
    private val examples = mapOf(
        RecipeId.TORCH_ON to listOf("i need some light please", "मुझे उजाला चाहिए", "నాకు వెలుగు కావాలి"),
        RecipeId.VOLUME_UP to listOf("the sound is far too soft", "आवाज़ धीमी है", "శబ్దం తక్కువగా ఉంది"),
        RecipeId.WIFI_OFF to listOf("the home wifi does not connect", "wifi nahi chal raha", "వైఫై రావట్లేదు"),
    )
    private fun picker(threshold: Double = 0.6, margin: Double = 0.05) = EmbeddingPicker(TrigramEmbedder(), examples, threshold, margin)

    @Test fun answersWhenTheKeywordsFindNothing() {
        val p = picker().pick("i need some light")!!
        assertEquals(RecipeId.TORCH_ON, p.recipe); assertEquals(Rung.EMBEDDING, p.rung)
        assertTrue(p.score >= 0.6, "${p.score}")
        assertTrue(p.why.any { it.contains("keywords found nothing") })
        assertEquals(RecipeId.TORCH_ON, picker().pick("मुझे उजाला चाहिए अभी")!!.recipe)
        assertEquals(RecipeId.VOLUME_UP, picker(threshold = 0.5).pick("శబ్దం చాలా తక్కువగా ఉంది")!!.recipe)
    }

    @Test fun belowTheThresholdOrTooCloseItSaysNothing() {
        val strict = picker(threshold = 0.99)
        assertNull(strict.pick("i need some light")); assertTrue(strict.lastNote.contains("below"), strict.lastNote)
        val wide = picker(threshold = 0.0, margin = 0.99)
        assertNull(wide.pick("i need some light")); assertTrue(wide.lastNote.contains("margin"), wide.lastNote)
    }

    @Test fun keywordsStayInCharge() {
        // Keywords say WIFI_OFF and so does the nearest example: the keywords' slots are kept.
        val agree = picker().pick("the home wifi does not connect at all")!!
        assertEquals(RecipeId.WIFI_OFF, agree.recipe); assertTrue(agree.why.any { it.contains("keywords agree") })
        // The nearest example is the torch, but the keywords heard the volume: keywords decide on the next rung.
        val p = picker(threshold = 0.3)
        assertNull(p.pick("i need some light, volume up")); assertTrue(p.lastNote.contains("keywords decide"), p.lastNote)
        assertNull(p.pick("don't turn on the torch")); assertTrue(p.lastNote.contains("don't"))
        assertNull(p.pick("set an alarm at 6 and turn on the torch")); assertTrue(p.lastNote.contains("two requests"))
    }

    @Test fun theLadderFallsThroughToKeywords() {
        val emb = picker()
        val ladder = Ladder(listOf(KeywordPicker(), emb))
        val kw = ladder.run("turn on the torch please, it is dark")
        assertEquals(RecipeId.TORCH_ON, kw.pick!!.recipe)
        val miss = ladder.run("set an alarm at 6")
        assertEquals(Rung.KEYWORDS, miss.rung)
        assertEquals(listOf(Ladder.Outcome.NO_ANSWER, Ladder.Outcome.ANSWERED), miss.attempts.map { it.outcome })
        val hit = ladder.run("i need some light")
        assertEquals(Rung.EMBEDDING, hit.rung)
        // An embedder that fails gives no answer, never a guess.
        val broken = EmbeddingPicker(object : Embedder { override val name = "x"; override fun embed(text: String): FloatArray? = null }, examples)
        assertNull(broken.pick("i need some light")); assertFalse(broken.ready)
    }

    @Test fun aRungStillLoadingGivesNoAnswer() {
        val rung = LoadingEmbedRung()
        val ladder = Ladder(listOf(rung, KeywordPicker()))
        assertNull(rung.pick("i need some light"))
        assertEquals(Rung.KEYWORDS, ladder.run("turn on the torch").rung)
        rung.picker = picker().also { it.prepare() }
        assertEquals(Rung.EMBEDDING, ladder.run("i need some light").rung)
    }

    @Test fun examplesAreEmbeddedOnce() {
        val e = TrigramEmbedder()
        val p = EmbeddingPicker(e, examples, 0.6, 0.05)
        assertEquals(9, p.prepare()); assertEquals(9, e.calls)
        p.pick("i need some light"); p.pick("i need some light")
        assertEquals(11, e.calls)
        assertTrue(p.scores(e.embed("wifi nahi chal raha")!!).first().first == RecipeId.WIFI_OFF)
    }

    @Test fun vectors() {
        assertEquals(1.0, Vectors.cosine(floatArrayOf(1f, 2f), floatArrayOf(2f, 4f)), 1e-9)
        assertEquals(0.0, Vectors.cosine(floatArrayOf(1f, 0f), floatArrayOf(0f, 1f)), 1e-9)
        assertEquals(0.0, Vectors.cosine(floatArrayOf(1f), floatArrayOf(1f, 1f)))
        val pooled = Vectors.meanPool(arrayOf(floatArrayOf(1f, 0f), floatArrayOf(3f, 0f), floatArrayOf(0f, 100f)), longArrayOf(1, 1, 0))
        assertEquals(1f, pooled[0], 1e-6f); assertEquals(0f, pooled[1], 1e-6f)
    }

    @Test fun everyRecipeHasExamplesInThreeScripts() {
        fun script(s: String) = when {
            s.any { it.code in 0x0C00..0x0C7F } -> "te"
            s.any { it.code in 0x0900..0x097F } -> "hi"
            else -> "latin"
        }
        for (id in RecipeId.entries) {
            val ps = EmbedExamples.ALL[id]
            assertNotNull(ps, "$id has no examples")
            assertEquals(setOf("te", "hi", "latin"), ps.map(::script).toSet(), "$id")
        }
    }
}

class WordPieceTest {
    private val vocab = WordPiece.readVocab(sequenceOf("[PAD]", "[UNK]", "[CLS]", "[SEP]", "un", "##aff", "##able", "torch", "jala", "##o",
        ",", "!", "टॉर्च", "జలా", "నా", "##కు"))

    @Test fun piecesLongestFirst() {
        val w = WordPiece(vocab, lowercase = true)
        assertEquals(listOf("un", "##aff", "##able"), w.pieces("unaffable"))
        assertEquals(listOf("[UNK]"), w.pieces("zzz"))
        val e = w.encode("Unaffable, torch jalao!")
        assertEquals(listOf("un", "##aff", "##able", ",", "torch", "jala", "##o", "!"), e.pieces)
        assertEquals(2L, e.ids.first()); assertEquals(3L, e.ids.last()); assertEquals(e.ids.size, e.mask.size)
    }

    @Test fun indicTextKeepsItsVowelSigns() {
        val w = WordPiece(vocab, lowercase = false)
        assertEquals(listOf("टॉर्च"), w.basic("टॉर्च"))
        assertEquals(listOf("నా", "##కు"), w.pieces("నాకు"))
        assertEquals(listOf("टॉर्च", "।"), w.basic("टॉर्च।"))
    }

    @Test fun casedOrUncasedAndLength() {
        assertTrue(WordPiece.looksUncased(vocab))
        assertFalse(WordPiece.looksUncased(vocab + ("Torch" to 99)))
        val short = WordPiece(vocab, lowercase = true, maxLen = 4)
        assertEquals(4, short.encode("torch torch torch torch").ids.size)
    }
}
