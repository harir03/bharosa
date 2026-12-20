package app.bharosa.core.overlay

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Review 20 Dec: a button that just appeared or moved under the finger is not pressed by that touch. */
class HitAgesTest {
    private val speak = Hit("speak", 12f, 100f, 140f, 156f, "Speak")
    private val doIt = Hit("do", 12f, 100f, 140f, 156f, "Do it")
    private val stop = Hit("stop", 300f, 100f, 400f, 156f, "Stop")

    @Test fun a_new_button_waits_a_moment_before_a_touch_counts() {
        val a = HitAges()
        a.update(listOf(speak, stop), 1_000)
        assertFalse(a.pressable("speak", 1_100))
        assertTrue(a.pressable("speak", 1_000 + HitAges.SETTLE_MS))
        assertFalse(a.pressable("nothing", 9_000))
    }

    @Test fun do_it_taking_speaks_place_is_not_pressed_by_a_tap_meant_for_speak() {
        val a = HitAges()
        a.update(listOf(speak, stop), 0)
        a.update(listOf(doIt, stop), 5_000)       // a step arrives: Do it where Speak was
        assertFalse(a.pressable("do", 5_050))
        assertTrue(a.pressable("do", 5_600))
        assertTrue(a.pressable("stop", 5_050))    // Stop did not move: it stays pressable
    }

    @Test fun new_words_around_a_button_keep_its_age_but_a_move_or_new_label_does_not() {
        val a = HitAges()
        a.update(listOf(stop), 0)
        a.update(listOf(stop), 4_000)             // the bar's words changed only
        assertTrue(a.pressable("stop", 4_010))
        a.update(listOf(stop.copy(t = 700f, b = 756f)), 6_000)   // the bar jumped to the other end
        assertFalse(a.pressable("stop", 6_010))
        a.update(listOf(stop.copy(t = 700f, b = 756f, label = "Yes, send")), 9_000)
        assertFalse(a.pressable("stop", 9_010))
        assertTrue(a.pressable("stop", 9_600))
    }

    @Test fun a_button_that_goes_and_comes_back_waits_again() {
        val a = HitAges()
        a.update(listOf(doIt), 0)
        a.update(emptyList(), 1_000)              // Do it off while Bharosa works
        a.update(listOf(doIt), 2_000)
        assertFalse(a.pressable("do", 2_100))
    }
}
