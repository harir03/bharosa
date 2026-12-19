package app.bharosa.core.qa

import app.bharosa.core.flow.Ending
import app.bharosa.core.flow.Flow
import app.bharosa.core.flow.Reply
import app.bharosa.core.flow.TypedInput
import app.bharosa.core.flow.TypedInput.Key
import app.bharosa.core.KeywordPicker
import app.bharosa.core.Ladder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Tester round 3: the typed box (review should-fix 8). */
class Round3TypedInputTest {

    @Test fun everyKeyAndImeCombination() {
        assertTrue(TypedInput.sends(imeGo = true, key = null))
        assertFalse(TypedInput.sends(imeGo = false, key = null))
        assertTrue(TypedInput.sends(imeGo = false, key = Key.DOWN))
        assertTrue(TypedInput.sends(imeGo = true, key = Key.DOWN))
        assertFalse(TypedInput.sends(imeGo = true, key = Key.UP))
        assertFalse(TypedInput.sends(imeGo = false, key = Key.UP))
    }

    @Test fun whitespaceOfAnyKindIsBlank() {
        for (raw in listOf("", " ", "\n", "\t \r\n", "\u00A0", "\u2003 \u00A0")) assertNull(TypedInput.text(raw), raw.map { it.code }.toString())
    }

    @Test fun textIsTrimmedButKeptWhole() {
        assertEquals("torch on", TypedInput.text("  torch on \n"))
        assertEquals("నా ఫోన్ మోగట్లేదు", TypedInput.text("\nనా ఫోన్ మోగట్లేదు "))
    }

    /** Hardware Enter down then up, while a yes is pending: one request, and the pending yes is untouched by the key-up. */
    @Test fun keyDownUpWhileAYesIsPendingSendsOnce() {
        val port = QaPort()
        val flow = Flow(port, Ladder(listOf(KeywordPicker())))
        flow.heard("the letters are too small, I cannot read")
        val box = "set an alarm at 7"
        var sent = 0
        for (k in listOf(Key.DOWN, Key.UP)) if (TypedInput.sends(false, k)) TypedInput.text(box)?.let { sent++; flow.heard(it, "typed") }
        assertEquals(1, sent)
        assertEquals(Ending.CANCELLED, port.summaries.single().ending)
        port.answer(Reply.Spoken("yes"))
        assertTrue("fix SET_ALARM" in port.calls)
        assertFalse("fix TEXT_TOO_SMALL" in port.calls)
    }

    /** A blank Go while a yes is pending sends nothing, so the question stays open. */
    @Test fun blankGoKeepsThePendingYes() {
        val port = QaPort()
        val flow = Flow(port, Ladder(listOf(KeywordPicker())))
        flow.heard("the letters are too small, I cannot read")
        if (TypedInput.sends(true, null)) TypedInput.text("   ")?.let { flow.heard(it, "typed") }
        assertTrue(flow.busy)
        port.answer(Reply.Spoken("yes"))
        assertTrue("fix TEXT_TOO_SMALL" in port.calls)
    }
}
