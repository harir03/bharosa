package app.bharosa.core.qa

import app.bharosa.core.Confirm
import app.bharosa.core.Ladder
import app.bharosa.core.RecipeId
import app.bharosa.core.Stage
import app.bharosa.core.fix.DoAsk
import app.bharosa.core.flow.Ending
import app.bharosa.core.flow.Flow
import app.bharosa.core.flow.Reply
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Review round 3 (REVIEW_candidate-1c.md) B8, B9 and B10 at the flow, with the
 * real matcher (Ladder.keywordsOnly) and the real Risk rule (QaPort). Whatever
 * the matcher makes of a sentence, nothing changes on the phone without a yes:
 * a missed word can only cost a question, never an action.
 * // needs native check
 */
class NoActionWithoutYesTest {

    private fun hear(s: String): QaPort {
        val port = QaPort()
        Flow(port, Ladder.keywordsOnly()).heard(s)
        return port
    }

    /** Every reviewer B8 probe: no fix before a yes; a "no" to the question changes nothing. */
    @Test fun b8ProbesNeverActWithoutAYes() {
        val probes = listOf(
            "volume is too loud", "volume too high", "volume bahut zyada hai", "volume jyada hai", "volume ekkuva undi",
            "వాల్యూమ్ ఎక్కువ ఉంది", "volume is high", "volume kam", "वॉल्यूम कम", "volume thoda kam", "volume kam please",
            "volume kum karo", "volume kam karne ko bolo", "volume less", "less volume", "make the volume less", "volume minimum",
            "set volume to low", "volume low karo", "volume zero karo", "volume takkuva cheyyi", "వాల్యూమ్ తక్కువ చేయి",
            "volume taggiyyi", "volume taggistava",
            "torch veyakandi", "టార్చ్ వేయకండి", "torch on cheyyakandi", "టార్చ్ ఆన్ చేయకండి", "torch pettakandi",
            "volume penchakandi", "volume penchaku", "map teravakandi", "hospital ki teesukellakandi",
            "torch no", "not the torch", "nahi torch", "torch na", "don't torch", "torch isn't needed", "not louder",
            "volume badhana nahi hai", "skip the torch", "forget the torch", "leave the torch", "torch chhodo", "torch chhod do",
            "turn on the torch no wait", "turn on the torch wait no", "turn on the torch no no", "turn on the torch no dont",
            "turn on the torch actually no", "torch on oh no", "torch on cancel", "torch on kar do ruko", "volume up no wait",
            "take me to the hospital no wait", "turn on the torch no",
            "turn on the torch later", "torch later", "torch baad mein", "torch tarvata", "టార్చ్ తర్వాత",
            "turn on the torch in 5 minutes", "turn the volume up later", "volume baad mein badhana",
            "don't turn on the torch or the volume", "don't touch the torch or volume", "don't increase the volume or turn on the torch",
            "volume aur torch dono mat", "torch aur volume mat badhao", "not the torch and not the volume", "torch and volume, neither",
            "torch jalao aur volume badhao, nahi nahi dono mat",
            "torch bandh karo", "torch of karo", "shut the torch", "close the torch", "torch hatao", "torch aarpu",
            "close the map", "map band karo",
        )
        for (s in probes) {
            val port = hear(s)
            assertFalse(port.fixed, "\"$s\" fixed with no yes: ${port.calls}")
            // Each part that asks gets a "no"; a compound request asks its next part after that.
            var guard = 0
            while (port.pendingAsk != null && guard++ < 5) port.answer(Reply.Spoken("no"))
            assertFalse(port.fixed, "\"$s\" fixed after a no: ${port.calls}")
            assertEquals(1, port.summaries.size, "\"$s\"")
        }
    }

    /** The question names the result, and only a yes runs it. */
    @Test fun b8DoRequestsAskAQuestionThatNamesTheResult() {
        val cases = mapOf(
            "turn on the torch" to (RecipeId.TORCH_ON to "Shall I turn the torch on?"),
            "volume up" to (RecipeId.VOLUME_UP to "Shall I turn the ring, media and call volume up to loud?"),
            "take me to the hospital" to (RecipeId.NAVIGATE to "Shall I open the way to the nearest hospital in Maps?"),
        )
        for ((s, want) in cases) {
            val port = hear(s)
            assertFalse(port.fixed, s)
            assertNotNull(port.pendingAsk, s)
            assertTrue(port.said.any { it.startsWith(want.second) }, "\"$s\" said ${port.said}")
            port.answer(Reply.Spoken("haan"))
            assertTrue(port.calls.contains("fix ${want.first}"), "\"$s\": ${port.calls}")
            assertEquals(Ending.DONE, port.summaries.single().ending, s)
        }
        // Hindi and Telugu questions are spoken in their language.
        val hi = QaPort("hi-IN"); Flow(hi, Ladder.keywordsOnly()).heard("torch jalao")
        assertTrue(hi.said.contains(DoAsk.TORCH.hi), "${hi.said}")
        val en = QaPort("en-IN"); Flow(en, Ladder.keywordsOnly()).heard("turn on the torch")
        assertTrue(en.said.contains(DoAsk.TORCH.en), "${en.said}")
    }

    /** A tapped big button for a Do asks too. */
    @Test fun b8TappedDoAsks() {
        for (id in listOf(RecipeId.TORCH_ON, RecipeId.VOLUME_UP, RecipeId.NAVIGATE)) {
            val port = QaPort()
            Flow(port) { null }.tapped(id)
            assertFalse(port.fixed, "$id")
            port.answer(Reply.Tapped(Confirm.Answer.NO))
            assertFalse(port.fixed, "$id")
            assertEquals(Ending.DECLINED, port.summaries.single().ending)
        }
    }

    /** B9: "no internet" and "no ring" reach their Fix question, not "Okay, I won't change anything". */
    @Test fun b9NoInternetAndNoRingReachTheirFix() {
        for ((s, id) in mapOf("no internet" to RecipeId.DATA_SAVER, "no ring" to RecipeId.CALLS_SILENT,
            "no messages" to RecipeId.APP_NOTIFICATIONS)) {
            val port = hear(s)
            assertTrue(port.calls.contains("detect $id"), "\"$s\": ${port.calls}")
            assertNotNull(port.pendingAsk, s)
            assertFalse(port.said.any { it.startsWith("Okay, I won't") }, "\"$s\" said ${port.said}")
        }
        val torch = hear("no torch")
        assertFalse(torch.calls.any { it.startsWith("detect") })
        assertEquals(Ending.DECLINED, torch.summaries.single().ending)
    }

    /** B10: the reviewer's answers to "Shall I fix …?" that ran the fix now change nothing. */
    @Test fun b10AnswersThatAreNotAYesChangeNothing() {
        for (a in listOf("ok forget it", "sare vadileyandi", "haan kyun", "haan ji boliye", "avunu ledu", "haan hello",
            "ok skip", "theek hai chhod do", "haan jaane do", "yes why", "haan bolo", "हाँ जी बोलिए", "haan?", "yes?")) {
            val port = hear("no internet")
            port.answer(Reply.Spoken(a))
            assertFalse(port.fixed, "\"$a\" fixed")
            val e = port.summaries.single().ending
            assertTrue(e == Ending.DECLINED || e == Ending.UNCLEAR, "\"$a\" ended $e")
            assertTrue(port.steps.any { it.stage == Stage.ANSWER && !it.text.startsWith("YES") }, "\"$a\"")
        }
    }
}
