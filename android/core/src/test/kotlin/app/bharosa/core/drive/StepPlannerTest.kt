package app.bharosa.core.drive

import app.bharosa.core.access.Box
import app.bharosa.core.access.Node
import app.bharosa.core.access.Screen
import app.bharosa.core.access.WindowKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** An app page: rows of (label, clickable), plus extra nodes. */
private fun page(pkg: String, vararg rows: Pair<String, Boolean>, extra: List<Node> = emptyList()): Screen {
    val nodes = mutableListOf(Node(className = "FrameLayout", box = Box(0, 0, 1080, 2400)))
    rows.forEachIndexed { i, (label, click) ->
        val top = 200 + i * 120
        val row = nodes.size
        nodes += Node(clickable = click, parent = 0, box = Box(0, top, 1080, top + 110))
        nodes += Node(text = label, parent = row, box = Box(40, top + 10, 900, top + 100))
    }
    nodes += extra.map { it.copy(parent = 0) }
    return Screen(pkg, WindowKind.APP, false, true, nodes)
}

class StepPageTest {
    @Test fun numbersOnlySafeButtonsAndHidesLongNumbers() {
        val p = StepPage.of(page("com.whatsapp", "Chats" to true, "Ravi 9876543210" to true, "Send" to true, "Hello" to false))
        val lines = p.text.lines().filter { it.isNotBlank() }
        assertEquals(listOf("1 • Chats", "2 • Ravi [number]", "- Send", "- Hello"), lines)
        assertEquals(2, p.targets.size)
        assertFalse(p.private)
    }

    @Test fun aPasswordOrOtpMakesThePagePrivate() {
        assertTrue(StepPage.of(page("x", "Enter OTP" to false)).private)
        assertTrue(StepPage.of(page("x", "Name" to false, extra = listOf(Node(editable = true, password = true)))).private)
    }

    @Test fun findsTheSearchBoxAndAList() {
        val p = StepPage.of(page("com.google.android.youtube", "Home" to true,
            extra = listOf(Node(editable = true, hint = "Search YouTube"), Node(scrollable = true))))
        assertNotNull(p.searchField); assertNotNull(p.scroll)
    }

    @Test fun aTickingClockIsTheSamePage() {
        val a = StepPage.of(page("x", "10:41 AM" to false, "Alarm" to true))
        val b = StepPage.of(page("x", "10:42 AM" to false, "Alarm" to true))
        assertTrue(StepPage.samePage(b, a.text))
        assertFalse(StepPage.samePage(StepPage.of(page("x", "Timer" to true)), a.text))
        assertFalse(StepPage.samePage(null, a.text))
    }
}

class StepPlannerTest {
    private val yt = page("com.google.android.youtube", "Home" to true, "Search" to true, "Shorts" to true)

    @Test fun localRouteOpensSearchesAndTapsSearchWithNoModel() {
        val pl = StepPlanner("open YouTube and search bhajans", 0)
        val open = assertNotNull(pl.local(null))
        assertEquals(Proposal("open", "YouTube", "Opening YouTube"), open)
        assertIs<StepNext.Open>(pl.decide(open, "", null))
        // The search box is behind a button: tap Search first.
        val p1 = StepPage.of(yt)
        val tap = assertNotNull(pl.local(p1))
        assertEquals("tap", tap.action); assertEquals("2", tap.target)
        val c = assertIs<StepNext.Confirm>(pl.decide(tap, p1.text, p1))
        assertEquals("Tap 'Search'?", c.describe.en)
        val p2 = StepPage.of(page("com.google.android.youtube", extra = listOf(Node(editable = true, hint = "Search YouTube"))))
        val type = assertNotNull(pl.local(p2))
        assertEquals(Proposal("search", "bhajans"), type)
        assertIs<StepNext.Confirm>(pl.decide(type, p2.text, p2))
        assertNull(pl.local(p2))
    }

    @Test fun localRouteUnderstandsHindiAndTelugu() {
        assertEquals("WhatsApp", StepPlanner("व्हाट्सएप खोलो", 0).local(null)?.target)
        assertEquals("YouTube", StepPlanner("యూట్యూబ్ తెరువు", 0).local(null)?.target)
        assertEquals("YouTube", StepPlanner("youtube kholo", 0).local(null)?.target)
        assertNull(StepPlanner("my phone is slow", 0).local(null))
    }

    @Test fun aChangedPageBetweenProposalAndYesPauses() {
        val pl = StepPlanner("open YouTube", 0)
        pl.decide(Proposal("open", "YouTube"), "", null)
        val before = StepPage.of(yt)
        val after = StepPage.of(page("com.google.android.youtube", "Ad" to true))
        assertIs<StepNext.Pause>(pl.decide(Proposal("tap", "1"), before.text, after))
    }

    @Test fun neverConfirmsANumberThatIsNotOnThePage() {
        val pl = StepPlanner("x", 0)
        pl.decide(Proposal("open", "YouTube"), "", null)
        val p = StepPage.of(yt)
        assertIs<StepNext.Pause>(pl.decide(Proposal("tap", "9"), p.text, p))
    }

    @Test fun theSameStepTwiceOnTheSamePageStops() {
        val pl = StepPlanner("x", 0)
        pl.decide(Proposal("open", "YouTube"), "", null)
        val p = StepPage.of(yt)
        assertIs<StepNext.Confirm>(pl.decide(Proposal("tap", "1"), p.text, p))
        assertIs<StepNext.Pause>(pl.decide(Proposal("tap", "1"), p.text, p))
    }

    @Test fun payAppsAreOnlyOpenedAndUnknownAppsPause() {
        val pl = StepPlanner("open phonepe", 0)
        val o = assertIs<StepNext.Open>(pl.decide(Proposal("open", "PhonePe"), "", null))
        assertTrue(o.app.handOver)
        assertTrue(pl.handOver(o.app).handedOver)
        assertIs<StepNext.Pause>(StepPlanner("x", 0).decide(Proposal("open", "NoSuchApp"), "", null))
    }

    @Test fun limitsAndAnswers() {
        val pl = StepPlanner("x", 0)
        assertFalse(pl.overLimit(1000))
        assertTrue(pl.overLimit(StepPlanner.LIMIT_MS + 1))
        repeat(StepPlanner.MAX_STEPS) { pl.countModelStep() }
        assertTrue(pl.overLimit(0))
        assertIs<StepNext.Ask>(StepPlanner("x", 0).decide(Proposal("ask", say = "Which Ravi?"), "", null))
    }

    @Test fun modelRepliesAreParsedStrictly() {
        assertEquals(Proposal("tap", "3", "x"), Proposal.parse("""{"action":"tap","target":3,"say":"x"}"""))
        assertEquals(Proposal("done", "", "ok"), Proposal.parse("""sure {"action":"DONE","say":"ok"}"""))
        assertNull(Proposal.parse("""{"action":"pay","target":"1"}"""))
        assertNull(Proposal.parse("no json"))
        assertNull(Proposal.parse(null))
    }

    @Test fun stopAndDoItWords() {
        assertTrue(StepWords.isStop("stop")); assertTrue(StepWords.isStop("ఆపు")); assertTrue(StepWords.isStop("bas karo bas"))
        assertFalse(StepWords.isStop("bus stand route"))
        assertTrue(StepWords.isDoIt("Do it")); assertTrue(StepWords.isDoIt("హాయ్").not()); assertTrue(StepWords.isDoIt("हाँ"))
    }

    @Test fun promptCarriesTaskAppAndPage() {
        val u = StepPrompt.user("open YouTube", "YouTube", listOf("bharosa: open YouTube"), "1 • Home")
        assertTrue(u.contains("Task: open YouTube") && u.contains("App open: YouTube") && u.endsWith("1 • Home"))
        assertTrue(StepPrompt.SCHEMA.contains("\"handover\""))
    }
}
