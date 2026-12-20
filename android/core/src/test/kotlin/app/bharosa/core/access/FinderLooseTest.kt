package app.bharosa.core.access

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The guide's looser label match (20 Dec): maker wording, punctuation, joiners, a letter off. */
class FinderLooseTest {
    /** A Settings page: a root, then one clickable row per label with its text as a child. */
    private fun page(vararg labels: String, pkg: String = "com.android.settings"): Screen {
        val nodes = mutableListOf(Node(className = "android.widget.FrameLayout", box = Box(0, 0, 1080, 2400)))
        labels.forEachIndexed { i, l ->
            val top = 200 + i * 120
            nodes += Node(clickable = true, box = Box(0, top, 1080, top + 100), parent = 0)
            nodes += Node(text = l, box = Box(40, top + 10, 800, top + 90), parent = nodes.size - 1)
        }
        return Screen(pkg, WindowKind.APP, false, true, nodes)
    }

    private fun hitLabel(s: Screen, wanted: List<String>, loose: Boolean): String? =
        (Finder.find(s, wanted, loose = loose) as? Found.Hit)?.target?.label

    @Test fun exactMatchNowIgnoresPunctuationCaseAndJoiners() {
        assertTrue(Finder.labelMatches("Do Not Disturb.", listOf("do not disturb")))
        assertTrue(Finder.labelMatches("Wi\u2011Fi", listOf("Wi-Fi")))
        assertTrue(Finder.labelMatches("నోటిఫికేషన్\u200Cలు", listOf("నోటిఫికేషన్లు")))
        assertTrue(Finder.labelMatches("Show notifications, On", listOf("Show notifications")))
        assertFalse(Finder.labelMatches("Notifications history", listOf("Notifications off")))
    }

    @Test fun theGuideFindsMakerWordingTheTapJobDoesNot() {
        val s = page("Battery", "Allow notifications from WhatsApp", "Storage")
        assertEquals(null, hitLabel(s, listOf("Notifications from WhatsApp allowed"), loose = false))
        assertEquals("Allow notifications from WhatsApp", hitLabel(s, listOf("Notifications from WhatsApp allowed".replace(" allowed", "")), loose = true))
        assertEquals("Allow notifications from WhatsApp", hitLabel(s, listOf("Allow notifications"), loose = true))
        val reordered = page("Notifications allowed", "Sounds")
        assertEquals(null, hitLabel(reordered, listOf("Allowed notifications"), loose = false))
        assertEquals("Notifications allowed", hitLabel(reordered, listOf("Allowed notifications"), loose = true))
        val typo = page("Do not disturbe", "Sounds")
        assertEquals("Do not disturbe", hitLabel(typo, listOf("Do not disturb"), loose = true))
        val shorter = page("Notifications", "Battery")
        assertEquals("Notifications", hitLabel(shorter, listOf("App notifications"), loose = true))
    }

    @Test fun looseNeverGuessesBetweenTwoRowsOrOnTinyWords() {
        val two = page("Allow notifications from WhatsApp", "Allow notifications on lock screen")
        assertEquals(Found.Missed(Miss.AMBIGUOUS), Finder.find(two, listOf("Allow notifications"), loose = true))
        val tiny = page("On", "Off", "Turn on the torch when the phone rings")
        assertEquals(null, hitLabel(tiny, listOf("Torch"), loose = true), "one short word never matches a long sentence")
        assertFalse(Finder.looseMatches("Battery", listOf("Data")))
        assertFalse(Finder.looseMatches("Mobile data", listOf("Mobile network")))
    }

    @Test fun looseStillRefusesRiskyRowsAndPrivateScreens() {
        val pay = page("Pay now with UPI", "Settings")
        assertEquals(Found.Missed(Miss.RISKY), Finder.find(pay, listOf("Pay now"), loose = true))
        assertTrue(Finder.distance("disturb", "disturbe", 1) == 1)
        assertTrue(Finder.distance("abcdef", "uvwxyz", 1) > 1)
    }
}
