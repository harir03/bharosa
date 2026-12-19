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
 * The embeddings rung with a stand-in for e5: a bag-of-words vector, so
 * sentences that share words are near. Made-up words keep the keyword
 * matcher out of the way where a test needs it to find nothing.
 */
class EmbeddingPickerTest {
    private var calls = 0
    private val fake: (String) -> FloatArray? = { s ->
        calls++
        require(s.startsWith(E5.PREFIX)) { "e5 needs its prefix: $s" }
        val v = FloatArray(997)
        for (w in s.removePrefix(E5.PREFIX).lowercase().split(' ').filter { it.isNotBlank() }) v[Math.floorMod(w.hashCode(), 997)] += 1f
        Vectors.normalize(v)
    }
    private val examples = mapOf(
        RecipeId.TORCH_ON to listOf("zorp blick", "blick zorp vant"),
        RecipeId.VOLUME_UP to listOf("quux frob"),
        RecipeId.SET_ALARM to listOf("glorb wakey"),
    )

    private fun picker(embed: (String) -> FloatArray? = fake, min: Float = 0.7f, margin: Float = 0.05f) =
        EmbeddingPicker(embed, examples, min, margin).also { assertTrue(it.prepare()) }

    @Test fun noAnswerUntilPrepared() {
        val p = EmbeddingPicker(fake, examples, 0.7f, 0.05f)
        assertFalse(p.ready)
        assertNull(p.pick("zorp blick"))
        assertTrue(p.lastNote.contains("not loaded"))
    }

    @Test fun prepareFailsWhenTheModelGivesNoVector() {
        assertFalse(EmbeddingPicker({ null }, examples).prepare())
    }

    @Test fun picksTheNearestExample() {
        val p = picker()
        val pick = assertNotNull(p.pick("zorp blick please"))
        assertEquals(RecipeId.TORCH_ON, pick.recipe)
        assertEquals(Rung.EMBEDDING, pick.rung)
        assertTrue(pick.why.any { it.contains("keywords found nothing") }, pick.why.toString())
    }

    @Test fun lowScoreIsNoAnswer() {
        val p = picker(min = 0.95f)
        assertNull(p.pick("zorp blick please"))
        assertTrue(p.lastNote.contains("unsure"), p.lastNote)
    }

    @Test fun twoRecipesTooCloseIsNoAnswer() {
        val p = picker()
        assertNull(p.pick("zorp quux"))   // half torch, half volume
        assertTrue(p.lastNote.contains("torn") || p.lastNote.contains("unsure"), p.lastNote)
    }

    @Test fun aDontLeavesItToTheKeywords() {
        val p = picker(min = 0.1f)
        assertNull(p.pick("don't turn on the torch zorp blick"))
        assertTrue(p.lastNote.contains("don't"), p.lastNote)
    }

    @Test fun keywordsDecideWhenTheyDisagree() {
        val p = picker(min = 0.1f, margin = 0f)
        assertNull(p.pick("quux frob turn on the torch"))
        assertTrue(p.lastNote.contains("keywords decide"), p.lastNote)
    }

    @Test fun agreeingKeywordsKeepTheirSlotsAndTheRungIsEmbedding() {
        val p = picker(min = 0.1f, margin = 0f)
        val pick = assertNotNull(p.pick("glorb wakey alarm at 7 am"))
        assertEquals(RecipeId.SET_ALARM, pick.recipe)
        assertEquals(Rung.EMBEDDING, pick.rung)
        assertEquals("7", pick.slots["hour"])
        assertTrue(pick.why.any { it.contains("keywords agree") }, pick.why.toString())
    }

    @Test fun slotsAreReadWhenTheKeywordsFoundNothing() {
        val p = picker(min = 0.5f, margin = 0f)
        val pick = assertNotNull(p.pick("glorb wakey 6 am"))
        assertEquals(RecipeId.SET_ALARM, pick.recipe)
        assertEquals("6", pick.slots["hour"])
    }

    @Test fun ladderFallsThroughToKeywordsWhenEmbeddingsAreMissing() {
        val ladder = Ladder(listOf(KeywordPicker(), EmbeddingPicker({ null }, examples)))
        val r = ladder.run("turn on the torch")
        assertEquals(Rung.KEYWORDS, r.rung)
        assertEquals(listOf(Rung.EMBEDDING, Rung.KEYWORDS), r.attempts.map { it.rung })
        assertEquals(Ladder.Outcome.NO_ANSWER, r.attempts[0].outcome)
    }

    @Test fun ladderTakesTheEmbeddingBeforeKeywordsAndBigButtons() {
        val ladder = Ladder(listOf(KeywordPicker(), picker()))
        val r = ladder.run("zorp blick please")
        assertEquals(RecipeId.TORCH_ON, r.pick?.recipe)
        assertEquals(Rung.EMBEDDING, r.rung)
    }

    @Test fun examplesCoverEveryRecipeInEnglishAndHindi() {
        for (id in RecipeId.values()) {
            val list = E5Examples.ALL[id].orEmpty()
            val hindi = list.count { s -> s.any { it in '\u0900'..'\u097F' } }
            assertTrue(hindi >= 3, "$id has $hindi Hindi examples")
            assertTrue(list.size - hindi >= 3, "$id has ${list.size - hindi} Roman-script examples")
        }
    }
}
