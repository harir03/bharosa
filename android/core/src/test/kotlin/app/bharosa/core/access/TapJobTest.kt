package app.bharosa.core.access

import app.bharosa.core.fix.AppNotif
import app.bharosa.core.fix.AppNotifAction
import app.bharosa.core.fix.AppNotifState
import app.bharosa.core.fix.Filter
import app.bharosa.core.fix.Result
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A WhatsApp notification page as AOSP 14 draws it: a title, the main switch row, two channel rows. */
private fun page(
    on: Boolean = false,
    switchLabel: String = "All WhatsApp notifications",
    pkg: String = "com.android.settings",
    locked: Boolean = false,
    extra: List<Node> = emptyList(),
    box: Box = Box(0, 300, 1080, 420),
    enabled: Boolean = true,
): Screen {
    val nodes = mutableListOf(
        Node(className = "FrameLayout", box = Box(0, 0, 1080, 2400)),                               // 0 root
        Node(text = "WhatsApp", parent = 0, box = Box(40, 120, 600, 200)),                            // 1 title
        Node(clickable = true, enabled = enabled, parent = 0, box = box),                             // 2 row
        Node(text = switchLabel, parent = 2, box = Box(40, 320, 800, 400)),                           // 3 row text
        Node(className = "Switch", checkable = true, checked = on, parent = 2, box = Box(900, 320, 1040, 400)), // 4 switch
        Node(text = "Message notifications", clickable = true, parent = 0, box = Box(0, 500, 1080, 600)),
        Node(text = "Group notifications", clickable = true, parent = 0, box = Box(0, 600, 1080, 700)),
    )
    nodes += extra.map { it.copy(parent = 0) }
    return Screen(pkg, WindowKind.APP, locked, true, nodes)
}

private val labels = AppNotif.switchLabels("WhatsApp")
private val want = TapWant(mustShow = listOf("WhatsApp"), labels = labels)

class GuardTest {
    @Test fun locked_phone_is_refused() = assertEquals(Refusal.LOCKED, Guard.refuse(page(locked = true)))
    @Test fun permission_dialog_is_refused() = assertEquals(Refusal.BLOCKED_APP, Guard.refuse(page(pkg = "com.google.android.permissioncontroller")))
    @Test fun installer_is_refused() = assertEquals(Refusal.BLOCKED_APP, Guard.refuse(page(pkg = "com.android.packageinstaller")))
    @Test fun password_field_is_refused() = assertEquals(Refusal.PASSWORD_FIELD,
        Guard.refuse(page(extra = listOf(Node(editable = true, inputType = 0x81, box = Box(0, 800, 1080, 900))))))
    @Test fun otp_screen_is_refused() = assertEquals(Refusal.PRIVATE_SCREEN, Guard.refuse(page(extra = listOf(Node(text = "Enter the OTP sent to you")))))
    @Test fun upi_pin_hindi_is_refused() = assertEquals(Refusal.PRIVATE_SCREEN, Guard.refuse(page(extra = listOf(Node(text = "अपना यूपीआई पिन डालें")))))
    @Test fun plain_page_is_allowed() = assertNull(Guard.refuse(page()))

    @Test fun risky_words() {
        for (l in listOf("Pay ₹500", "Send", "Delete chat", "Install", "Sign in", "भुगतान करें", "పంపండి", "Uninstall"))
            assertTrue(Guard.risky(l), l)
        for (l in listOf("All WhatsApp notifications", "Allow notifications", "Show notifications", "Calls", "Sender name"))
            assertFalse(Guard.risky(l), l)
    }
}

class FinderTest {
    @Test fun finds_the_row_and_its_state() {
        val f = assertIs<Found.Hit>(Finder.find(page(), labels))
        assertEquals(2, f.target.click)
        assertEquals(false, f.target.checked)
    }

    @Test fun maker_wording_allow_notifications() {
        assertIs<Found.Hit>(Finder.find(page(switchLabel = "Allow notifications"), labels))
    }

    @Test fun unknown_label_is_not_guessed() =
        assertEquals(Found.Missed(Miss.NOT_FOUND), Finder.find(page(switchLabel = "Pop on screen"), labels))

    @Test fun two_rows_with_the_label_is_a_miss() {
        val s = page(extra = listOf(Node(text = "Allow notifications", clickable = true, box = Box(0, 900, 1080, 1000))),
            switchLabel = "Show notifications")
        assertEquals(Found.Missed(Miss.AMBIGUOUS), Finder.find(s, labels))
    }

    @Test fun greyed_out_switch_is_not_pressed() =
        assertEquals(Found.Missed(Miss.DISABLED), Finder.find(page(enabled = false), labels))

    @Test fun risky_label_is_never_pressed_even_if_asked() =
        assertEquals(Found.Missed(Miss.RISKY), Finder.find(page(switchLabel = "Send notifications"), listOf("Send notifications")))

    @Test fun same_screen_passes_when_nothing_moved() {
        val s = page()
        val t = (Finder.find(s, labels) as Found.Hit).target
        assertTrue(Finder.sameScreen(s, t, page(), labels))
    }

    @Test fun moved_switch_or_new_popup_fails_same_screen() {
        val s = page()
        val t = (Finder.find(s, labels) as Found.Hit).target
        assertFalse(Finder.sameScreen(s, t, page(box = Box(0, 340, 1080, 460)), labels))
        assertFalse(Finder.sameScreen(s, t, page(extra = listOf(Node(text = "Rate this app?"))), labels))
        assertFalse(Finder.sameScreen(s, t, page(pkg = "com.whatsapp"), labels))
    }
}

class TapJobTest {
    private fun run(job: TapJob, first: Screen, beforePress: Screen = first, after: Screen = page(on = true), accepted: Boolean = true): TapNext {
        val p = job.onScreen(first, 100)
        if (p !is TapNext.Point) return p
        val press = job.beforePress(beforePress)
        if (press !is TapNext.Press) return press
        val c = job.pressed(accepted)
        if (c !is TapNext.Check) return c
        return job.afterPress(after)
    }

    @Test fun happy_path_turns_it_on_and_reads_it_back() {
        val job = TapJob(want, 0)
        val end = assertIs<TapNext.End>(run(job, page()))
        assertEquals(TapEnd.TURNED, end.end)
        assertTrue(job.over)
    }

    @Test fun already_on_presses_nothing() {
        val end = assertIs<TapNext.End>(TapJob(want, 0).onScreen(page(on = true), 100))
        assertEquals(TapEnd.ALREADY, end.end)
    }

    @Test fun waits_on_other_pages_and_on_bharosa() {
        val job = TapJob(want, 0)
        assertEquals(TapNext.Wait, job.onScreen(page(pkg = Guard.OWN_PACKAGE), 50))
        val other = page(switchLabel = "Show notifications").copy(nodes = page(switchLabel = "Show notifications").nodes.map { if (it.text == "WhatsApp") it.copy(text = "Telegram") else it })
        assertEquals(TapNext.Wait, job.onScreen(other, 60))
        assertIs<TapNext.Point>(job.onScreen(page(), 70))
    }

    @Test fun times_out() {
        val job = TapJob(want, 0)
        assertEquals(TapEnd.TIMED_OUT, (job.tick(TapJob.LIMIT_MS + 1) as TapNext.End).end)
    }

    @Test fun lock_or_otp_stops_the_job() {
        assertEquals(TapEnd.REFUSED, (TapJob(want, 0).onScreen(page(locked = true), 1) as TapNext.End).end)
        assertEquals(TapEnd.REFUSED, (TapJob(want, 0).onScreen(page(extra = listOf(Node(text = "Your OTP is"))), 1) as TapNext.End).end)
    }

    @Test fun popup_between_point_and_press_cancels() {
        val end = assertIs<TapNext.End>(run(TapJob(want, 0), page(), beforePress = page(extra = listOf(Node(text = "Allow WhatsApp to …?")))))
        assertEquals(TapEnd.SCREEN_CHANGED, end.end)
    }

    @Test fun touch_stops_before_the_press() {
        val job = TapJob(want, 0)
        assertIs<TapNext.Point>(job.onScreen(page(), 1))
        assertEquals(TapEnd.TOUCHED, (job.touched() as TapNext.End).end)
        assertEquals(TapNext.Wait, job.beforePress(page()))
    }

    @Test fun refused_press_and_unchanged_switch_are_failures_not_retries() {
        assertEquals(TapEnd.PRESS_FAILED, (run(TapJob(want, 0), page(), accepted = false) as TapNext.End).end)
        val job = TapJob(want, 0)
        assertEquals(TapEnd.NOT_CHANGED, (run(job, page(), after = page(on = false)) as TapNext.End).end)
        assertEquals(TapNext.Wait, job.afterPress(page(on = true)))
    }

    @Test fun wrong_settings_package_never_acts() {
        val job = TapJob(want, 0)
        assertEquals(TapNext.Wait, job.onScreen(page(pkg = "com.example.fake"), 1))
    }
}

class AppNotifTapTest {
    private val s = AppNotifState("com.whatsapp", "WhatsApp", true, Filter.ALL, true, true)

    @Test fun question_says_bharosa_will_press_when_it_can() {
        assertTrue(AppNotif.decide(s, canTap = true).say.en.contains("press the switch for you"))
        assertTrue(AppNotif.decide(s).say.en.contains("open the notification page"))
    }

    @Test fun tap_end_drives_the_verdict() {
        val a = AppNotifAction.OpenAppNotificationPage("com.whatsapp")
        assertEquals(Result.PASS, AppNotif.verifyTap(a, s, TapEnd.TURNED).result)
        assertEquals(Result.PASS, AppNotif.verifyTap(a, s, TapEnd.ALREADY).result)
        assertEquals(Result.CANNOT_READ, AppNotif.verifyTap(a, s, TapEnd.SCREEN_CHANGED).result)
        assertEquals(Result.CANNOT_READ, AppNotif.verifyTap(a, s, null).result)
    }
}
