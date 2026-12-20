package app.bharosa.access

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import app.bharosa.assist.Sheet
import app.bharosa.Lang
import app.bharosa.core.check.ScreenAsk
import app.bharosa.core.check.ScreenJudge
import app.bharosa.core.overlay.Btn
import app.bharosa.core.overlay.CheckViews
import app.bharosa.core.overlay.Face
import app.bharosa.core.overlay.HitAges
import app.bharosa.core.overlay.OverlayCards
import app.bharosa.core.overlay.Who
import app.bharosa.core.trusted.AskRecord
import app.bharosa.trusted.TrustedStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** The draft 4 overlay views on Android: fonts found, cards measured and drawn, buttons pressed by touch and by a screen reader. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OverlayViewsTest {
    private val app: Context get() = RuntimeEnvironment.getApplication()

    @Test fun the_bundled_fonts_are_found_by_name() {
        for (f in Face.entries) assertNotEquals(f.file, 0, app.resources.getIdentifier(f.file, "font", app.packageName))
        val p = PaperPaint(app)
        assertTrue(p.width("STOP", Face.MONO, 13f, 0.08f) > 0f)  // Robolectric measures roughly; the real widths are checked in core (AwtPaper)
    }

    private fun laidOut(v: View, widthPx: Int = 1080) {
        v.measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        v.layout(0, 0, v.measuredWidth, v.measuredHeight)
    }

    /** A deliberate tap: the card has been on the screen a moment (core HitAges). */
    private fun tap(v: View, x: Float, y: Float) {
        settle()
        tapNow(v, x, y)
    }

    private fun settle() = shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(HitAges.SETTLE_MS + 100))

    private fun tapNow(v: View, x: Float, y: Float) {
        val t = SystemClock.uptimeMillis()
        v.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0))
        v.dispatchTouchEvent(MotionEvent.obtain(t, t + 50, MotionEvent.ACTION_UP, x, y, 0))
    }

    @Test fun the_caption_box_measures_draws_and_presses_its_buttons() {
        val paper = PaperPaint(app)
        val d = app.resources.displayMetrics.density
        val pressed = mutableListOf<String>()
        val v = PaperCardView(app, paper, { w ->
            OverlayCards.caption(paper, w, "STEP 2 OF 4", "Tap this switch to turn on Bharosa.",
                listOf(Btn("again", "Again"), Btn("skip", "Skip"), Btn("stop", "Stop", Btn.Style.INK)))
        }) { pressed += it }
        laidOut(v, (336 * d).toInt())
        assertTrue(v.measuredHeight > (100 * d).toInt())
        v.draw(Canvas(Bitmap.createBitmap(v.measuredWidth, v.measuredHeight, Bitmap.Config.ARGB_8888)))
        val stop = v.card!!.hits.first { it.id == "stop" }
        tap(v, (stop.l + 5) * d, (stop.t + 5) * d)
        assertEquals(listOf("stop"), pressed)
        assertTrue(v.contentDescription.contains("Tap this switch"))
        // A screen reader finds each button by its label and can press it.
        val provider = v.accessibilityNodeProvider
        val host = provider.createAccessibilityNodeInfo(View.NO_ID)!!
        assertEquals(3, host.childCount)
        assertEquals("Again", provider.createAccessibilityNodeInfo(0)!!.text.toString())
        assertTrue(provider.performAction(1, AccessibilityNodeInfo.ACTION_CLICK, null))
        assertEquals(listOf("stop", "skip"), pressed)
    }

    @Test fun the_scam_sheet_draws_with_its_buttons() {
        val paper = PaperPaint(app)
        val text = "Dear customer, your SBI account will be blocked today. Share the OTP sent to you."
        val view = CheckViews.verdict(ScreenJudge.judge("com.whatsapp", ScreenAsk.SCAM, text, null, null, null), Who("Ravi", "son"), "en")
        val v = PaperCardView(app, paper, { w -> OverlayCards.sheet(paper, w, view, "Close") })
        laidOut(v)
        v.draw(Canvas(Bitmap.createBitmap(v.measuredWidth, v.measuredHeight, Bitmap.Config.ARGB_8888)))
        assertEquals(listOf(OverlayCards.ID_CLOSE, CheckViews.ASK, CheckViews.ELSE, CheckViews.BLOCK), v.card!!.hits.map { it.id })
    }

    @Test fun the_assistant_sheet_builds_in_every_language() {
        for (l in listOf(Lang.EN, Lang.HI, Lang.TE)) {
            val s = Sheet(app, l, {}, {}, {})
            s.listening(); s.heard("Is this a scam?"); s.idle()
            laidOut(s.root)
            assertTrue(s.root.measuredHeight > 0)
        }
    }

    /** Review 20 Dec: "Do it" appearing where "Speak" was is not pressed by a tap already on its way. */
    @Test fun a_button_that_just_appeared_under_the_finger_is_not_pressed() {
        val paper = PaperPaint(app)
        val d = app.resources.displayMetrics.density
        val pressed = mutableListOf<String>()
        val speak = listOf(Btn("speak", "Speak", Btn.Style.BLUE), Btn("skip", "Skip"), Btn("stop", "Stop", Btn.Style.INK))
        val doIt = listOf(Btn("do", "Do it", Btn.Style.BLUE), Btn("skip", "Skip"), Btn("stop", "Stop", Btn.Style.INK))
        val v = PaperCardView(app, paper, { w -> OverlayCards.caption(paper, w, "TASK", "Thinking", speak) }) { pressed += it }
        laidOut(v, (336 * d).toInt())
        settle()
        v.update { w -> OverlayCards.caption(paper, w, "TASK", "Tap Search. Press Do it.", doIt) }
        laidOut(v, (336 * d).toInt())
        val doHit = v.card!!.hits.first { it.id == "do" }
        val stopHit = v.card!!.hits.first { it.id == "stop" }
        tapNow(v, (doHit.l + 5) * d, (doHit.t + 5) * d)
        assertEquals(emptyList<String>(), pressed)               // Do it had only just taken Speak's place
        tapNow(v, (stopHit.l + 5) * d, (stopHit.t + 5) * d)
        assertEquals(listOf("stop"), pressed)                    // Stop did not move: pressed at once
        tap(v, (doHit.l + 5) * d, (doHit.t + 5) * d)
        assertEquals(listOf("stop", "do"), pressed)              // a moment later, Do it is a press
    }

    /** Review 20 Dec: nothing of Bharosa's shows over a locked phone or a dark screen. */
    @Test fun no_window_over_a_locked_phone_or_a_dark_screen() {
        val paper = PaperPaint(app)
        val v = PaperCardView(app, paper, { w -> OverlayCards.caption(paper, w, "BHAROSA", "Hello", emptyList()) })
        val win = OverWindow(app)
        assertTrue(win.show(v, 0, 0, touchable = true))
        win.hide()
        val kg = shadowOf(app.getSystemService(android.app.KeyguardManager::class.java))
        kg.setKeyguardLocked(true)
        assertFalse(win.show(v, 0, 0, touchable = true))
        assertFalse(win.shown)
        kg.setKeyguardLocked(false)
        val pm = shadowOf(app.getSystemService(android.os.PowerManager::class.java))
        pm.turnScreenOn(false)
        assertFalse(win.show(v, 0, 0, touchable = true))
        assertTrue(ScreenLock.lockedOrDark(app))
        pm.turnScreenOn(true)
        assertFalse(ScreenLock.lockedOrDark(app))
    }

    /** Review 20 Dec (lint NewApi): the window sizes must not call API 30 methods on Android 10. */
    @Test @Config(sdk = [29]) fun window_sizes_work_on_android_10() {
        val r = screenBounds(app)
        assertTrue(r.width() > 0 && r.height() > 0)
        val win = OverWindow(app)
        assertTrue(win.bottomInset() >= 0)
        assertTrue(win.topInset() >= 0)
        val paper = PaperPaint(app)
        val v = PaperCardView(app, paper, { w -> OverlayCards.caption(paper, w, "BHAROSA", "Hello", emptyList()) })
        assertTrue(win.show(v, 0, 0, touchable = false))
        win.hide()
    }

    @Test fun the_last_ask_is_kept_for_the_reply() {
        val store = TrustedStore(app)
        val r = AskRecord("Ravi", "SON", "+919876543210", "com.whatsapp", 123L, via = "com.whatsapp")
        store.saveAsk(r)
        assertEquals(r, store.lastAsk())
        assertNotNull(store.lastAsk())
    }
}
