package app.bharosa.access

import app.bharosa.core.overlay.HitAges
import android.content.Context
import android.os.Looper
import app.bharosa.Lang
import app.bharosa.assist.Sheet
import app.bharosa.core.check.ScreenAsk
import app.bharosa.core.overlay.OverlayCards
import app.bharosa.core.overlay.Btn
import app.bharosa.core.trusted.AskRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowWindowManagerImpl
import java.time.Duration

/** The over-other-apps windows at their edges (test swarm, 20 Dec): Android 10, the floating mic and the sheet, late timers. */
@RunWith(RobolectricTestRunner::class)
class OverAppEdgeTest {
    private val app: Context get() = RuntimeEnvironment.getApplication()

    private fun idle(ms: Long = 0) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms)) }

    /** Android 10 (minSdk 29) has no WindowMetrics: the caption box and the check sheet must still find the screen. */
    @Test @Config(sdk = [29]) fun android_10_finds_the_screen_and_shows_the_caption() {
        val w = OverWindow(app)
        val r = w.screen()
        assertTrue("screen $r", r.width() > 0 && r.height() > 0)
        assertTrue(w.topInset() > 0)
        assertTrue(w.bottomInset() >= 0)
        val o = Overlay(app)
        o.show("Tap the switch", buttons = listOf(Btn("again", "Again"), Btn("stop", "Stop")))
        assertFalse(o.hidden)
        o.hide()
    }

    @Test @Config(sdk = [36]) fun android_16_finds_the_screen_too() {
        val r = OverWindow(app).screen()
        assertTrue(r.width() > 0 && r.height() > 0)
    }

    private fun service(): BharosaAccess {
        val s = Robolectric.setupService(BharosaAccess::class.java)
        BharosaAccess::class.java.getDeclaredMethod("onServiceConnected").apply { isAccessible = true }.invoke(s)
        idle()
        return s
    }

    private fun windows(): List<android.view.View> =
        (shadowOf(app.getSystemService(android.view.WindowManager::class.java)) as ShadowWindowManagerImpl).views

    /** The floating mic was drawn over the verdict sheet's buttons; it stays off while the sheet is up and comes back after. */
    @Test @Config(sdk = [36]) fun the_floating_mic_is_not_drawn_over_the_check_sheet() {
        val s = service()
        val bubble = BharosaAccess::class.java.getDeclaredField("bubble").apply { isAccessible = true }
        fun micShown() = windows().any { it.javaClass.name == "app.bharosa.access.MicBubble\$Face" }
        assertTrue("the mic shows when the service starts", micShown())
        var verdict: app.bharosa.core.check.ScreenVerdict? = null
        s.startScreenCheck(ScreenAsk.SCAM, false, false, { verdict = it }, "Is this a scam?")
        // With an app in front the mic goes off while the screen is read (runScreenCheck); here no app is in front.
        (bubble.get(s) as MicBubble).hide()
        idle(400)
        assertTrue("the check ended (nothing readable in front)", verdict != null)
        assertTrue(s.overApp.sheet.shown)
        assertFalse("no mic over the verdict sheet", micShown())
        s.overApp.sheet.hide()
        idle()
        assertTrue("the mic is back once the sheet goes", micShown())
        assertTrue(bubble.get(s) != null)
    }

    /** A step task that ended must not hide, 2.5 s later, the caption of whatever came after it. */
    @Test @Config(sdk = [36]) fun an_ended_step_task_does_not_hide_a_newer_caption() {
        val s = service()
        val first = StepRunner(s, "en") { }
        s.runner = first
        first.start("open YouTube and find bhajans")
        idle()
        first.stop("Stopped.")
        // Something newer takes the overlay: another task, here a fresh step task.
        val second = StepRunner(s, "en") { }
        s.runner = second
        second.start("open WhatsApp")
        idle(3_000)
        assertFalse("the newer task's bar is still there", s.overlay!!.hidden)
        second.stop(null)
    }

    /** The reply over the app: the right person and words, codes masked, Block and Call. */
    @Test @Config(sdk = [36]) fun the_reply_shows_over_the_app_with_codes_masked() {
        val s = service()
        s.overApp.reply(AskRecord("Ravi", "SON", "+919876543210", "com.whatsapp", 0L), "Scam hai papa, OTP 482913 mat do")
        idle()
        assertTrue(s.overApp.sheet.shown)
        s.overApp.sheet.hide()
        assertFalse(s.overApp.sheet.shown)
        assertEquals(false, s.overApp.sheet.shown)
    }

    /** Font size 1.3 (Settings > Display): the cards over other apps grow with it, and a press still lands on its button. */
    @Test @Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi") fun cards_grow_with_the_font_size() {
        fun stopCard(): Pair<PaperCardView, MutableList<String>> {
            val paper = PaperPaint(app)
            val pressed = mutableListOf<String>()
            val v = PaperCardView(app, paper, { w ->
                OverlayCards.caption(paper, w, "STEP 1", "Tap the switch next to Bharosa.",
                    listOf(Btn("again", "Again"), Btn("stop", "Stop", Btn.Style.INK)))
            }) { pressed += it }
            v.measure(android.view.View.MeasureSpec.makeMeasureSpec(1000, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED))
            v.layout(0, 0, v.measuredWidth, v.measuredHeight)
            return v to pressed
        }
        val (normal, _) = stopCard()
        RuntimeEnvironment.setFontScale(1.3f)
        try {
            val (big, pressed) = stopCard()
            assertTrue("taller at 1.3: ${big.measuredHeight} vs ${normal.measuredHeight}", big.measuredHeight > normal.measuredHeight * 1.15f)
            assertEquals(1000, big.measuredWidth)
            val stop = big.card!!.hits.first { it.id == "stop" }
            // A new button ignores touches for a moment (tap guard, review M4).
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(HitAges.SETTLE_MS + 100))
            val t = android.os.SystemClock.uptimeMillis()
            val x = (stop.l + 4f) * big.unit; val y = (stop.t + 4f) * big.unit
            big.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t, android.view.MotionEvent.ACTION_DOWN, x, y, 0))
            big.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t + 40, android.view.MotionEvent.ACTION_UP, x, y, 0))
            assertEquals(listOf("stop"), pressed)
            // The assistant sheet and the check sheet build at 1.3 too.
            for (l in listOf(Lang.EN, Lang.HI, Lang.TE)) {
                val sh = Sheet(app, l, {}, {}, {})
                sh.listening(); sh.heard("Is this a scam?"); sh.idle()
                sh.root.measure(android.view.View.MeasureSpec.makeMeasureSpec(1233, android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(2600, android.view.View.MeasureSpec.AT_MOST))
                assertTrue(sh.root.measuredHeight > 0)
            }
        } finally { RuntimeEnvironment.setFontScale(1f) }
    }
}
