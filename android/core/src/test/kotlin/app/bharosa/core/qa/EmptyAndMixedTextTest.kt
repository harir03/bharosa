package app.bharosa.core.qa

import app.bharosa.core.Confirm
import app.bharosa.core.Ladder
import app.bharosa.core.Matcher
import app.bharosa.core.RecipeId
import app.bharosa.core.Rung
import app.bharosa.core.flow.Ending
import app.bharosa.core.flow.Flow
import app.bharosa.core.flow.MatcherPicker
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Tester: empty, whitespace-only and punctuation-only input, and sentences that mix scripts. */
class EmptyAndMixedTextTest {

    private val blanks = listOf("", " ", "   ", "\t", "\n", " \n\t ", "...", "?!", "।", "॥", ",,,", "\u200C\u200D")

    @Test fun blankTextMatchesNothing() {
        for (s in blanks) {
            assertNull(Matcher.match(s), "match(${s.codePoints().toArray().toList()})")
            assertEquals(emptyList(), Matcher.matchAll(s), "matchAll(${s.codePoints().toArray().toList()})")
            assertEquals(Confirm.Answer.UNCLEAR, Confirm.read(s))
        }
        assertEquals(emptyList(), Matcher.clauses(""))
        assertEquals(emptyList(), Matcher.clauses("  ,  ,  "))
    }

    @Test fun blankTextFallsToTheBigButtons() {
        val ladder = Ladder.keywordsOnly()
        for (s in blanks) {
            val r = ladder.run(s, all = true)
            assertTrue(r.picks.isEmpty(), "picks for blank")
            assertEquals(Rung.BUTTONS, r.rung)
        }
    }

    @Test fun blankHeardEndsNotHeardAndNeverDetects() {
        for (s in listOf(null, "", "   ", "\n\t")) {
            val port = QaPort()
            Flow(port, MatcherPicker::pick).heard(s, "typed")
            assertEquals(Ending.NOT_HEARD, port.summaries.single().ending, "heard($s)")
            assertEquals(1, port.buttonsShown)
            assertTrue(port.calls.none { it.startsWith("detect") || it.startsWith("fix") }, port.calls.toString())
        }
    }

    @Test fun punctuationOnlyHeardEndsWithTheButtonsAndNoFix() {
        for (s in listOf("...", "।", "\u200C")) {
            val port = QaPort()
            Flow(port, MatcherPicker::pick).heard(s, "typed")
            val e = port.summaries.single().ending
            assertTrue(e == Ending.NO_MATCH || e == Ending.NOT_HEARD, "$s -> $e")
            assertEquals(1, port.buttonsShown)
            assertFalse(port.fixed)
        }
    }

    @Test fun mixedScriptsInOneSentence() {
        val cases = listOf(
            "phone ki घंटी नहीं बज रही" to RecipeId.CALLS_SILENT,
            "WhatsApp మెసేజులు రావట్లేదు" to RecipeId.APP_NOTIFICATIONS,
            "व्हाट्सएप messages nahi aa rahe" to RecipeId.APP_NOTIFICATIONS,
            "screen చీకటిగా ఉంది" to RecipeId.SCREEN_DIM,
            "torch వెయ్యి" to RecipeId.TORCH_ON,
            "टॉर्च on karo" to RecipeId.TORCH_ON,
            "ఉదయం 6 కి alarm pettu" to RecipeId.SET_ALARM,
            "volume पूरा बढ़ा दो" to RecipeId.VOLUME_UP,
            "हॉस्पिटल ki daari chupinchu" to RecipeId.NAVIGATE,
            "అక్షరాలు too small" to RecipeId.TEXT_TOO_SMALL,
            "इंटरनेट not working" to RecipeId.DATA_SAVER,
        )
        for ((s, want) in cases) assertEquals(want, Matcher.match(s)?.recipe, s)
    }

    @Test fun mixedScriptSlots() {
        assertEquals("com.whatsapp", Matcher.match("WhatsApp మెసేజులు రావట్లేదు")!!.slots["package"])
        val a = Matcher.match("ఉదయం 6 కి alarm pettu")!!
        assertEquals("6", a.slots["hour"])
        // a Devanagari digit inside a Telugu sentence
        val b = Matcher.match("రాత్రి ८ గంటలకు అలారం పెట్టు")!!
        assertEquals(RecipeId.SET_ALARM, b.recipe); assertEquals("20", b.slots["hour"])
        // English medicine word, Hindi time words
        val c = Matcher.match("रात 8 बजे BP tablet yaad dilana")!!
        assertEquals(RecipeId.SET_ALARM, c.recipe); assertEquals("20", c.slots["hour"]); assertEquals("bp tablet", c.slots["label"])
    }

    @Test fun upperCaseAndExtraSpacesDoNotMatter() {
        assertEquals(Matcher.match("set an alarm for 7:30 pm")?.slots, Matcher.match("  SET   AN ALARM FOR 7:30 PM!!  ")?.slots)
        assertEquals(RecipeId.TORCH_ON, Matcher.match("TURN ON THE TORCH")?.recipe)
    }

    @Test fun veryLongInputIsHandledQuickly() {
        val long = "hello ".repeat(2000) + "turn on the torch"
        val t0 = System.nanoTime()
        assertEquals(RecipeId.TORCH_ON, Matcher.match(long)?.recipe)
        val ms = (System.nanoTime() - t0) / 1e6
        assertTrue(ms < 2000, "match on 12k chars took $ms ms")
    }
}
