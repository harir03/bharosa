package app.bharosa.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LadderTest {
    private class Fixed(override val rung: Rung, val answer: RecipeId?) : Picker {
        var calls = 0
        override fun pick(text: String): Pick? {
            calls++
            return answer?.let { Pick(it, emptyMap(), rung, 1.0) }
        }
    }
    private class Crashing(override val rung: Rung) : Picker {
        override fun pick(text: String): Pick? = throw IllegalStateException("model crashed")
    }

    @Test fun keywordRungAnswers() {
        val p = Ladder.keywordsOnly().pick("turn on the torch")!!
        assertEquals(RecipeId.TORCH_ON, p.rung.let { p.recipe })
        assertEquals(Rung.KEYWORDS, p.rung)
        assertEquals(listOf("heard \"torch\""), p.why)
    }

    @Test fun noAnswerMeansBigButtons() {
        val r = Ladder.keywordsOnly().run("hello how are you")
        assertNull(r.pick)
        assertEquals(Rung.BUTTONS, r.rung)
        assertEquals(listOf(Ladder.Outcome.NO_ANSWER), r.attempts.map { it.outcome })
    }

    @Test fun firstRungThatAnswersWinsInLadderOrder() {
        val model = Fixed(Rung.MODEL, RecipeId.VOLUME_UP)
        // given out of order on purpose: the ladder still asks the model first
        val ladder = Ladder(listOf(KeywordPicker(), model))
        val r = ladder.run("turn on the torch")
        assertEquals(RecipeId.VOLUME_UP, r.pick!!.recipe)
        assertEquals(Rung.MODEL, r.rung)
        assertEquals(1, r.attempts.size)
    }

    @Test fun modelWithNoAnswerFallsToKeywords() {
        val r = Ladder(listOf(Fixed(Rung.MODEL, null), KeywordPicker())).run("turn on the torch")
        assertEquals(Rung.KEYWORDS, r.rung)
        assertEquals(listOf(Ladder.Outcome.NO_ANSWER, Ladder.Outcome.ANSWERED), r.attempts.map { it.outcome })
    }

    @Test fun hotPhoneSkipsTheModel() {
        val model = Fixed(Rung.MODEL, RecipeId.VOLUME_UP)
        val r = Ladder(listOf(model, KeywordPicker())).run("turn on the torch", hot = true)
        assertEquals(0, model.calls)
        assertEquals(RecipeId.TORCH_ON, r.pick!!.recipe)
        assertEquals(Ladder.Outcome.SKIPPED_HOT, r.attempts[0].outcome)
        assertEquals(Rung.MODEL, r.attempts[0].rung)
    }

    @Test fun hotDoesNotSkipEmbeddingByDefault() {
        val emb = Fixed(Rung.EMBEDDING, RecipeId.DATA_SAVER)
        val r = Ladder(listOf(emb, KeywordPicker())).run("turn on the torch", hot = true)
        assertEquals(Rung.EMBEDDING, r.rung)
    }

    @Test fun crashingRungFallsThrough() {
        val r = Ladder(listOf(Crashing(Rung.MODEL), KeywordPicker())).run("turn on the torch")
        assertEquals(RecipeId.TORCH_ON, r.pick!!.recipe)
        assertEquals(Ladder.Outcome.FAILED, r.attempts[0].outcome)
        assertEquals("IllegalStateException", r.attempts[0].note)
    }

    @Test fun pickAllGivesTheCompound() {
        val picks = Ladder.keywordsOnly()
            .pickAll("Remind me to take my BP tablet at 8 every night and add my eye doctor on Friday")
        assertEquals(listOf(RecipeId.SET_ALARM, RecipeId.CALENDAR_ADD), picks.map { it.recipe })
        assertEquals(setOf(Rung.KEYWORDS), picks.map { it.rung }.toSet())
    }

    @Test fun singlePickerGetsClausesForCompound() {
        // a picker that only knows the Picker contract still gets both requests
        val kw = KeywordPicker()
        val plain = object : Picker {
            override val rung = Rung.EMBEDDING
            override fun pick(text: String) = kw.pick(text)?.copy(rung = Rung.EMBEDDING)
        }
        val picks = Ladder(listOf(plain)).pickAll("set an alarm at 6 and turn on the torch")
        assertEquals(listOf(RecipeId.SET_ALARM, RecipeId.TORCH_ON), picks.map { it.recipe })
    }
}

class ConfirmStaysStrictTest {
    @Test fun noStillWinsOverYesInMixedAnswers() {
        for (s in listOf("yes no", "haan nahi", "అవును వద్దు", "ok wait", "sare aagu", "हाँ मत करो")) {
            assertEquals(Confirm.Answer.NO, Confirm.read(s), s)
        }
    }
}
