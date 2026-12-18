package app.bharosa.core.access

import app.bharosa.core.fix.AppBattery
import app.bharosa.core.fix.AppBatteryState
import app.bharosa.core.fix.AppNotif
import app.bharosa.core.fix.AppNotifState
import app.bharosa.core.fix.Filter
import app.bharosa.core.fix.NetPage
import app.bharosa.core.fix.Network
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A Settings page: a title and rows, each row clickable with a text and, when given, a switch or radio. */
private fun screen(title: String, vararg rows: Pair<String, Boolean?>, pkg: String = "com.android.settings",
                   locked: Boolean = false, extra: List<Node> = emptyList()): Screen {
    val nodes = mutableListOf(
        Node(className = "FrameLayout", box = Box(0, 0, 1080, 2400)),
        Node(text = title, parent = 0, box = Box(40, 120, 900, 200)),
    )
    rows.forEachIndexed { i, (label, checked) ->
        val top = 300 + i * 150
        val row = nodes.size
        nodes += Node(clickable = true, parent = 0, box = Box(0, top, 1080, top + 140))
        nodes += Node(text = label, parent = row, box = Box(40, top + 20, 800, top + 120))
        if (checked != null) nodes += Node(className = "Switch", checkable = true, checked = checked, parent = row, box = Box(900, top + 20, 1040, top + 120))
    }
    nodes += extra.map { it.copy(parent = 0) }
    return Screen(pkg, WindowKind.APP, locked, true, nodes)
}

private val battery = AppBattery.guideWant(AppBatteryState("com.whatsapp", "WhatsApp", true, false))

class GuideJobTest {
    @Test fun points_at_each_step_and_speaks_it_once() {
        val g = GuideJob(battery, 0)
        val info = screen("WhatsApp", "Notifications" to null, "App battery usage" to null, "Storage" to null)
        val a = assertIs<GuideNext.Show>(g.onScreen(info, 100))
        assertEquals(0, a.step); assertEquals("App battery usage", a.target?.label); assertTrue(a.speak)
        // The same page drawn again: same step, ring stays, not spoken twice.
        val again = assertIs<GuideNext.Show>(g.onScreen(info, 200))
        assertEquals(0, again.step); assertTrue(!again.speak); assertNotNull(again.target)
        val usage = screen("App battery usage", "Allow background usage" to false)
        val b = assertIs<GuideNext.Show>(g.onScreen(usage, 300))
        assertEquals(1, b.step); assertTrue(b.speak)
        val options = screen("Allow background usage", "Optimized" to true, "Unrestricted" to false)
        val c = assertIs<GuideNext.Show>(g.onScreen(options, 400))
        assertEquals(2, c.step); assertEquals("Unrestricted", c.target?.label)
        val end = assertIs<GuideNext.End>(g.onScreen(screen("Allow background usage", "Optimized" to false, "Unrestricted" to true), 500))
        assertEquals(GuideEnd.DONE, end.end); assertTrue(g.over)
    }

    @Test fun older_android_shows_the_options_at_once_and_the_later_step_wins() {
        val g = GuideJob(battery, 0)
        val page = screen("WhatsApp", "App battery usage" to null, "Unrestricted" to false, "Optimized" to true)
        val s = assertIs<GuideNext.Show>(g.onScreen(page, 10))
        assertEquals(2, s.step); assertEquals("Unrestricted", s.target?.label)
    }

    @Test fun waits_for_the_right_app_page_first() {
        val g = GuideJob(battery, 0)
        assertEquals(GuideNext.Wait, g.onScreen(screen("Telegram", "App battery usage" to null), 10))
        assertEquals(GuideNext.Wait, g.onScreen(screen("WhatsApp", "App battery usage" to null, pkg = "com.whatsapp"), 20))
        assertEquals(-1, g.step)
    }

    @Test fun a_page_in_between_keeps_the_words_and_drops_the_ring() {
        val g = GuideJob(battery, 0)
        g.onScreen(screen("WhatsApp", "App battery usage" to null), 10)
        val s = assertIs<GuideNext.Show>(g.onScreen(screen("Loading"), 20))
        assertEquals(0, s.step); assertNull(s.target); assertTrue(!s.speak)
    }

    @Test fun a_switch_already_right_moves_on_to_the_next_step() {
        val g = GuideJob(battery, 0)
        g.onScreen(screen("WhatsApp", "App battery usage" to null), 10)
        val s = assertIs<GuideNext.Show>(g.onScreen(screen("App battery usage", "Allow background usage" to null), 20))
        assertEquals(1, s.step)
        val data = Network.guideWant(NetPage.DATA_SAVER)!!
        val d = GuideJob(data, 0)
        assertEquals(GuideEnd.DONE, assertIs<GuideNext.End>(d.onScreen(screen("Data Saver", "Use Data Saver" to false), 10)).end)
    }

    @Test fun stops_on_a_private_screen_a_lock_and_back_in_bharosa() {
        assertEquals(GuideEnd.REFUSED, assertIs<GuideNext.End>(GuideJob(battery, 0)
            .onScreen(screen("WhatsApp", "App battery usage" to null, extra = listOf(Node(text = "Enter OTP"))), 10)).end)
        assertEquals(GuideEnd.REFUSED, assertIs<GuideNext.End>(GuideJob(battery, 0)
            .onScreen(screen("WhatsApp", "App battery usage" to null, locked = true), 10)).end)
        assertEquals(GuideEnd.LEFT, assertIs<GuideNext.End>(GuideJob(battery, 0)
            .onScreen(screen("Bharosa", pkg = Guard.OWN_PACKAGE), 10)).end)
    }

    @Test fun never_points_at_a_risky_or_doubled_label() {
        val risky = GuideWant(listOf(GuideStep(listOf("Delete data"), AppBattery.GUIDE)), done = AppBattery.GUIDE)
        val s = assertIs<GuideNext.Show>(GuideJob(risky, 0).onScreen(screen("Storage", "Delete data" to null), 10))
        assertNull(s.target)
        val two = screen("WhatsApp", "Unrestricted" to false, "Unrestricted" to false)
        val t = assertIs<GuideNext.Show>(GuideJob(battery, 0).onScreen(two, 10))
        assertNull(t.target)
    }

    @Test fun times_out_and_cancels() {
        val g = GuideJob(battery, 0, limitMs = 1_000)
        assertEquals(GuideNext.Wait, g.tick(500))
        assertEquals(GuideEnd.TIMED_OUT, assertIs<GuideNext.End>(g.tick(1_500)).end)
        val c = GuideJob(battery, 0)
        assertEquals(GuideEnd.CANCELLED, assertIs<GuideNext.End>(c.cancel()).end)
        assertEquals(GuideNext.Wait, c.cancel())
    }

    @Test fun notification_guide_finishes_when_the_switch_is_on() {
        val s = AppNotifState("com.whatsapp", "WhatsApp", true, Filter.ALL, true, true)
        val g = GuideJob(AppNotif.guideWant(s), 0)
        val off = assertIs<GuideNext.Show>(g.onScreen(screen("WhatsApp", "All WhatsApp notifications" to false), 10))
        assertEquals("All WhatsApp notifications", off.target?.label)
        assertEquals(GuideEnd.DONE, assertIs<GuideNext.End>(g.onScreen(screen("WhatsApp", "All WhatsApp notifications" to true), 20)).end)
    }

    @Test fun internet_panel_has_no_guide_and_words_pick_the_language() {
        assertNull(Network.guideWant(NetPage.INTERNET))
        assertNotNull(Network.guideWant(NetPage.AIRPLANE))
        val t = AppBattery.GUIDE
        assertEquals(t.hi, t.pick("hi-IN")); assertEquals(t.te, t.pick("te")); assertEquals(t.en, t.pick("fr"))
    }
}
