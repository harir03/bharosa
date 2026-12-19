package app.bharosa.core.explain

import app.bharosa.core.access.Box
import app.bharosa.core.access.Node
import app.bharosa.core.access.Screen
import app.bharosa.core.access.WindowKind
import app.bharosa.core.drive.StepPage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** An app page: rows of (label, clickable), each row a clickable box with a text child. */
private fun page(pkg: String, vararg rows: Pair<String, Boolean>, extra: List<Node> = emptyList(), locked: Boolean = false): Screen {
    val nodes = mutableListOf(Node(className = "FrameLayout", box = Box(0, 0, 1080, 2400)))
    rows.forEachIndexed { i, (label, click) ->
        val top = 200 + i * 120
        val row = nodes.size
        nodes += Node(clickable = click, parent = 0, box = Box(0, top, 1080, top + 110))
        nodes += Node(text = label, parent = row, box = Box(40, top + 10, 900, top + 100))
    }
    nodes += extra.map { it.copy(parent = 0) }
    return Screen(pkg, WindowKind.APP, locked, true, nodes)
}

private val WHATSAPP = page("com.whatsapp", "Chats" to true, "Updates" to true, "Calls" to true, "Ravi 9876543210" to true, "Send" to true, "Hello" to false)

class ExplainWordsTest {
    @Test fun recognisesTheAskInThreeLanguages() {
        for (t in listOf("What is this screen?", "explain this", "Explain the screen please", "what's on my screen",
                "ये क्या है?", "यह क्या है", "ye kya hai", "samjhao", "ఇది ఏమిటి?", "ఇదేంటి", "idi emiti", "vivarinchandi"))
            assertTrue(ExplainWords.wants(t), t)
    }

    @Test fun otherRequestsAreNotScreenAsks() {
        for (t in listOf("open YouTube", "turn on wifi", "what is the time", "call Ravi", "make the text bigger", ""))
            assertFalse(ExplainWords.wants(t), t)
    }

    @Test fun cameraAsksGoToTheCameraNotTheScreen() {
        for (t in listOf("look at this", "what is this thing?", "use the camera and tell me what this is", "कैमरे से देखो", "ఇది చూడు", "camera se batao ye kya hai")) {
            assertTrue(ExplainWords.wantsCamera(t), t)
            assertFalse(ExplainWords.wants(t), t)
        }
        assertFalse(ExplainWords.wantsCamera("open the camera"))
        assertFalse(ExplainWords.wantsCamera("look at this screen"))
        assertFalse(ExplainWords.wantsCamera("what is this screen"))
    }
}

class ExplainTourTest {
    @Test fun localTourNamesTheAppAndTheFirstSafeButtons() {
        val p = StepPage.of(WHATSAPP)
        val t = ExplainTour.local(WHATSAPP, p, ExplainTour.appName("com.whatsapp"), "en")
        assertEquals("This is WhatsApp. I'll show you its buttons one by one.", t.intro)
        assertEquals(listOf("This button says 'Chats'.", "This button says 'Updates'.", "This button says 'Calls'.", "This button says 'Ravi [number]'."),
            t.stops.map { it.say })
        assertFalse(t.fromModel)
        // Send is never numbered, so never toured; the phone number never reaches the words.
        assertTrue(t.stops.none { "Send" in it.say || "9876" in it.say })
        assertEquals(Box(0, 200, 1080, 310), t.stops[0].box)
    }

    @Test fun localTourStopsAtFiveAndSpeaksTheLanguage() {
        val s = page("x.unknown", *(1..8).map { "Item $it" to true }.toTypedArray())
        val t = ExplainTour.local(s, StepPage.of(s), null, "hi")
        assertEquals(ExplainTour.MAX_STOPS, t.stops.size)
        assertEquals("इस बटन पर लिखा है 'Item 1'।", t.stops[0].say)
        assertEquals(ExplainWords.SCREEN_INTRO.hi, t.intro)
    }

    @Test fun selectedButtonsSayTheyAreOn() {
        val nodes = listOf(Node(box = Box(0, 0, 1080, 2400)), Node(text = "Wi-Fi", clickable = true, checkable = true, checked = true, parent = 0, box = Box(0, 100, 1080, 200)))
        val s = Screen("com.android.settings", WindowKind.APP, false, true, nodes)
        val t = ExplainTour.local(s, StepPage.of(s), "Settings", "en")
        assertEquals("This button says 'Wi-Fi'. It is on now.", t.stops.single().say)
    }

    @Test fun modelReplyIsReadStrictly() {
        val p = StepPage.of(WHATSAPP)
        val reply = """```json
            {"stops":[{"target":"1","say":"Your chats with people."},{"target":"9","say":"Made up."},{"target":"1","say":"Again."},
              {"target":3,"say":"Calls you made and got."},{"target":"2","say":""},{"target":"4","say":"Ravi, call 9876543210"},
              {"target":"2","say":"Type your OTP here"}],
             "summary":"This is WhatsApp, for messages."}```"""
        val t = assertNotNull(ExplainTour.parse(reply, WHATSAPP, p))
        assertTrue(t.fromModel)
        assertEquals("This is WhatsApp, for messages.", t.intro)
        assertEquals(listOf("1", "3", "4"), t.stops.map { it.target })
        assertEquals("Ravi, call [number]", t.stops[2].say)
    }

    @Test fun modelReplyIsCutAtFiveAndBadRepliesAreNull() {
        val s = page("x", *(1..8).map { "Item $it" to true }.toTypedArray())
        val p = StepPage.of(s)
        val many = (1..8).joinToString(",", "{\"stops\":[", "],\"summary\":\"\"}") { "{\"target\":\"$it\",\"say\":\"Item $it opens.\"}" }
        assertEquals(5, ExplainTour.parse(many, s, p)!!.stops.size)
        assertNull(ExplainTour.parse(null, s, p))
        assertNull(ExplainTour.parse("I think it is a chat app", s, p))
        assertNull(ExplainTour.parse("{\"stops\":\"1\",\"summary\":\"x\"}", s, p))
        assertNull(ExplainTour.parse("{\"stops\":[{\"target\":\"42\",\"say\":\"no\"}],\"summary\":\"\"}", s, p))
    }

    @Test fun privatePagesAreNeverToured() {
        val otp = page("com.example", "Enter OTP" to false, "Verify" to true)
        assertTrue(StepPage.of(otp).private)
        assertEquals(ExplainWords.PRIVATE.en, ExplainTour.refusal(otp, "en"))
        assertTrue(ExplainTour.local(otp, StepPage.of(otp), null, "en").end)
        assertNull(ExplainTour.parse("{\"stops\":[{\"target\":\"1\",\"say\":\"Verify\"}],\"summary\":\"x\"}", otp, StepPage.of(otp)))
        val pw = page("com.example", "Name" to false, extra = listOf(Node(editable = true, password = true)))
        assertEquals(ExplainWords.PRIVATE.te, ExplainTour.refusal(pw, "te"))
    }

    @Test fun lockedOwnSystemAndMoneyScreensAreRefused() {
        assertEquals(ExplainWords.LOCKED.en, ExplainTour.refusal(page("com.whatsapp", "Chats" to true, locked = true), "en"))
        assertEquals(ExplainWords.NO_APP.en, ExplainTour.refusal(page("app.bharosa", "Speak" to true), "en"))
        assertEquals(ExplainWords.SYSTEM_SCREEN.en, ExplainTour.refusal(page("com.android.permissioncontroller", "Allow" to true), "en"))
        assertEquals(ExplainWords.MONEY_APP.hi, ExplainTour.refusal(page("com.phonepe.app", "History" to true), "hi"))
        assertEquals(ExplainWords.MONEY_APP.en, ExplainTour.refusal(page("in.some.app", "Home" to true), "en", phoneLabel = "My Bank"))
        assertNull(ExplainTour.refusal(WHATSAPP, "en"))
    }

    @Test fun aScreenWithNoButtonsSaysSo() {
        val s = page("x", "Just text" to false)
        val t = ExplainTour.local(s, StepPage.of(s), "X", "en")
        assertTrue(t.end)
        assertEquals(ExplainWords.NO_BUTTONS.en, t.intro)
    }

    @Test fun promptCarriesAppLanguageAndPage() {
        val u = ExplainTour.user("WhatsApp", StepPage.of(WHATSAPP), "te")
        assertTrue("App: WhatsApp" in u && "Telugu" in u && "1 • Chats" in u && "9876543210" !in u)
        assertTrue("\"stops\"" in ExplainTour.SCHEMA && "maxItems\":5" in ExplainTour.SCHEMA)
    }
}

class CameraPromptTest {
    @Test fun answerIsCleanedForSpeech() {
        val r = CameraPrompt.clean("**This is a TV remote.**\n\n1. Press the red button.\n2. Card 4111 1111 1111 1111 is private")
        assertEquals("This is a TV remote.\n1. Press the red button.\n2. Card [number] is private", r)
        assertNull(CameraPrompt.clean("  "))
        assertNull(CameraPrompt.clean(null))
        assertTrue("Hindi" in CameraPrompt.user("hi"))
    }
}
