package app.bharosa.core.entry

import app.bharosa.core.Matcher
import app.bharosa.core.RecipeId
import app.bharosa.core.check.ScamCheck
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShortcutTest {
    private fun recipe(s: String): RecipeId? = Matcher.read(s).matches.singleOrNull()?.recipe

    @Test fun widgetSentencesAreUnderstoodInEveryLanguage() {
        for (tag in listOf("en", "hi", "te")) {
            assertEquals(RecipeId.CALLS_SILENT, recipe(Shortcut.CALLS.sentence.get(tag)), "calls in $tag")
            assertEquals(RecipeId.TORCH_ON, recipe(Shortcut.TORCH.sentence.get(tag)), "torch in $tag")
            val scam = Shortcut.SCAM.sentence.get(tag)
            assertTrue(ScamCheck.isAsk(scam), "scam in $tag")
            assertTrue(Matcher.read(scam).matches.isEmpty(), "the scam question runs no recipe ($tag)")
        }
    }

    @Test fun onlyKnownIdsOpenAShortcut() {
        assertEquals(Shortcut.TORCH, Shortcut.from("torch"))
        assertNull(Shortcut.from("airplane"))
        assertNull(Shortcut.from(null))
    }

    @Test fun everyLineHasThreeLanguages() {
        val all = Shortcut.entries.flatMap { listOf(it.label, it.sentence) } +
            listOf(EntryWords.LISTENING, EntryWords.TAP_TO_SPEAK, EntryWords.NOT_HEARD, EntryWords.NO_MIC,
                EntryWords.NO_RECOGNIZER, EntryWords.OPEN, EntryWords.ASK, EntryWords.CLOSE, EntryWords.LOCKED, ScreenAi.LABEL_FOUND, ScreenAi.NO_LABEL)
        for (w in all) assertTrue(w.en.isNotBlank() && w.hi.isNotBlank() && w.te.isNotBlank(), w.en)
    }
}

class AssistScreenTest {
    private val TEXT = 0x1
    private val PASSWORD = 0x81
    private val NUMBER_PASSWORD = 0x12

    @Test fun readsVisibleLabelsOnly() {
        val nodes = listOf(
            AssistNode(className = "FrameLayout"),
            AssistNode(text = "Your KYC expires today, update now", parent = 0),
            AssistNode(text = "hidden offer", visibility = 8, parent = 0),
            AssistNode(className = "LinearLayout", visibility = 4, parent = 0),
            AssistNode(text = "child of a hidden view", parent = 3),
            AssistNode(text = "what I typed", className = "android.widget.EditText", inputType = TEXT, parent = 0),
            AssistNode(desc = "Call button", parent = 0),
        )
        val r = AssistScreen.read("com.whatsapp", nodes)
        assertFalse(r.privateScreen)
        assertEquals("Your KYC expires today, update now\nCall button", r.text)
        assertTrue(ScamCheck.check(r.text!!).verdict != ScamCheck.Verdict.NO_SIGNS, "KYC + urgent is flagged")
    }

    @Test fun passwordOrPinScreenIsNotRead() {
        val pw = AssistScreen.read("com.bank", listOf(AssistNode(text = "Enter password"), AssistNode(className = "EditText", inputType = PASSWORD)))
        assertTrue(pw.privateScreen); assertNull(pw.text)
        val pin = AssistScreen.read("x", listOf(AssistNode(text = "PIN"), AssistNode(inputType = NUMBER_PASSWORD)))
        assertTrue(pin.privateScreen)
    }

    @Test fun aHiddenPasswordBoxDoesNotBlockTheScreen() {
        val r = AssistScreen.read("x", listOf(AssistNode(text = "Hello"), AssistNode(inputType = PASSWORD, visibility = 8)))
        assertFalse(r.privateScreen); assertEquals("Hello", r.text)
    }

    @Test fun withheldScreenIsPrivate() {
        val r = AssistScreen.read("x", listOf(AssistNode(text = "Hello"), AssistNode(blocked = true)))
        assertTrue(r.privateScreen); assertNull(r.text)
    }

    @Test fun emptyScreenHasNoText() {
        val r = AssistScreen.read("x", emptyList())
        assertNull(r.text); assertFalse(r.privateScreen)
    }

    @Test fun longScreensKeepTheLastPart() {
        val nodes = (0 until 600).map { AssistNode(text = "line $it with some words") }
        val t = AssistScreen.read("x", nodes).text!!
        assertTrue(t.length <= ScamCheck.MAX_TEXT)
        assertTrue(t.endsWith("line 599 with some words"))
    }
}

class ScreenAiTest {
    @Test fun findsTheLabelsAppsPrint() {
        assertTrue(ScreenAi.labelled("Ravi\nMade with AI\nLike"))
        assertTrue(ScreenAi.labelled("AI info"))
        assertTrue(ScreenAi.labelled("This video is AI-generated"))
        assertTrue(ScreenAi.labelled("Altered or synthetic content"))
        assertTrue(ScreenAi.labelled("Imagined with AI"))
    }

    @Test fun ordinaryWordsAreNotLabels() {
        assertFalse(ScreenAi.labelled(null))
        assertFalse(ScreenAi.labelled("Said by Sai about the rain"))
        assertFalse(ScreenAi.labelled("Paid with UPI"))
        assertFalse(ScreenAi.labelled("AI is changing farming, says report"))
    }
}

class RecognizerPickTest {
    private val own = RecognizerPick.Service("app.bharosa", "app.bharosa.assist.BharosaRecognition")
    private val asi = RecognizerPick.Service("com.google.android.as", "x.OnDevice")
    private val gsa = RecognizerPick.Service("com.google.android.googlequicksearchbox", "y.Gsa")
    private val other = RecognizerPick.Service("com.vendor.voice", "z.V")

    @Test fun keepsTheDefaultWhenItIsNotBharosa() {
        assertEquals(other, RecognizerPick.pick(listOf(own, asi, other), "app.bharosa", other))
    }

    @Test fun skipsBharosaAndPrefersKnownRecognizers() {
        assertEquals(asi, RecognizerPick.pick(listOf(own, other, gsa, asi), "app.bharosa", own))
        assertEquals(gsa, RecognizerPick.pick(listOf(own, other, gsa), "app.bharosa", null))
        assertEquals(other, RecognizerPick.pick(listOf(own, other), "app.bharosa", own))
    }

    @Test fun nothingWhenOnlyBharosaIsThere() {
        assertNull(RecognizerPick.pick(listOf(own), "app.bharosa", own))
    }

    @Test fun aDefaultThatIsNotInstalledIsIgnored() {
        assertEquals(asi, RecognizerPick.pick(listOf(own, asi), "app.bharosa", other))
    }

    @Test fun parsesTheSettingsForm() {
        assertEquals(RecognizerPick.Service("com.google.android.tts", "com.google.android.tts.Rec"), RecognizerPick.parse("com.google.android.tts/.Rec"))
        assertEquals(gsa, RecognizerPick.parse("com.google.android.googlequicksearchbox/y.Gsa"))
        assertNull(RecognizerPick.parse(""))
        assertNull(RecognizerPick.parse("nopkg"))
        assertNull(RecognizerPick.parse("pkg/"))
    }
}

class ShotPromptTest {
    @Test fun cleansTheModelsWords() {
        assertEquals("Your account is blocked", ShotPrompt.clean("```text\nYour account is blocked\n```"))
        assertEquals("KYC now", ShotPrompt.clean("  KYC now "))
        assertNull(ShotPrompt.clean("   "))
        assertNull(ShotPrompt.clean(null))
        assertEquals(ScamCheck.MAX_TEXT, ShotPrompt.clean("a".repeat(ScamCheck.MAX_TEXT + 50))!!.length)
    }
}
