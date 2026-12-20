package app.bharosa.core.overlay

import app.bharosa.core.access.CursorPath
import app.bharosa.core.access.pick
import app.bharosa.core.check.ScreenAsk
import app.bharosa.core.check.ScreenJudge
import app.bharosa.core.trusted.Relation
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The over-other-apps cards pushed to their edges (test swarm, 20 Dec):
 * long names and words, three languages, small and big screens, a control
 * against an edge. Every word must stay inside its card.
 */
class OverlayEdgeTest {
    private val awt = AwtPaper(File("../app/src/compose/res/font").takeIf { it.isDirectory })
    private val langs = listOf("en", "hi", "te")

    /** Every line of words lies inside the card's width (0.5 dp for rounding). */
    private fun wordsInside(c: Card, what: String) {
        for (o in c.ops.filterIsInstance<Op.Text>()) {
            val r = o.x + awt.width(o.text, o.face, o.size, o.spacing)
            assertTrue(o.x >= -0.5f && r <= c.w + 0.5f, "$what: '${o.text}' runs from ${o.x} to $r on a card ${c.w} wide")
        }
    }

    private val longWho = Who("Venkata Subramanyam Reddy", "Son-in-law")

    @Test fun long_names_stay_inside_the_send_ask_and_the_reply_on_a_small_phone() {
        for (lang in langs) for (w in listOf(300f, 320f, 360f)) {
            val who = Who(longWho.name, Relation.SON.say.get(lang))
            wordsInside(OverlayCards.sheet(awt, w, CheckViews.sendAsk(who, "Is this a scam?", true, lang), "Close"), "send ask $lang $w")
            wordsInside(OverlayCards.sheet(awt, w, CheckViews.reply(who, "11:59 PM", "It's a scam, block it", lang), "Close"), "reply $lang $w")
        }
    }

    @Test fun a_link_or_a_long_word_in_a_reply_is_broken_not_run_off_the_card() {
        val url = "https://bit.ly/sbi-kyc-update-now-" + "x".repeat(40)
        for (lang in langs) {
            val c = OverlayCards.sheet(awt, 320f, CheckViews.reply(Who("Ravi", null), "4:12 PM", "Don't open $url it's fake", lang), "Close")
            wordsInside(c, "reply with a link ($lang)")
        }
        // The caption box too (a goal said with a long word).
        wordsInside(OverlayCards.caption(awt, 296f, "STEP 1", "Tap " + "Supercalifragilisticexpialidocious".repeat(3)), "caption")
    }

    @Test fun empty_and_very_long_words_heard_keep_the_sheet_inside_its_width() {
        for (lang in langs) {
            wordsInside(OverlayCards.sheet(awt, 320f, CheckViews.reading("", lang), "Close"), "empty heard")
            wordsInside(OverlayCards.sheet(awt, 320f, CheckViews.reading("is this a scam ".repeat(30), lang), "Close"), "long heard")
            val v = CheckViews.verdict(ScreenJudge.judge("com.whatsapp", ScreenAsk.SCAM, "Share the OTP. Your account is blocked. Pay now.", null, null, null), longWho, lang)
            wordsInside(OverlayCards.sheet(awt, 300f, v, OverlayWords.CLOSE.pick(lang)), "verdict $lang")
        }
    }

    @Test fun every_card_word_fits_in_three_languages_on_small_and_big_screens() {
        for (lang in langs) for (w in listOf(296f, 336f, 440f)) {
            val buttons = listOf(Btn("again", OverlayWords.AGAIN.pick(lang)), Btn("skip", OverlayWords.SKIP.pick(lang)), Btn("stop", OverlayWords.STOP.pick(lang), Btn.Style.INK))
            val c = OverlayCards.caption(awt, w, OverlayWords.STEP_OF.pick(lang).format(2, 4), OverlayWords.HOW_TO_BLOCK.pick(lang), buttons)
            wordsInside(c, "caption $lang $w")
            assertEquals(listOf("again", "skip", "stop"), c.hits.map { it.id })
        }
    }

    @Test fun the_caption_stays_on_screen_and_off_its_control_near_every_edge() {
        val W = 360; val H = 640
        val card = OverlayCards.caption(awt, OverlayPlace.captionWidth(W.toFloat(), 12f, 440f), "STEP 1 OF 2",
            "Tap the switch next to Bharosa so that it turns blue, then come back here.", listOf(Btn("a", "Again"), Btn("b", "Skip"), Btn("c", "Stop")))
        val spots = listOf(
            CursorPath.Area(0f, 30f, 60f, 80f), CursorPath.Area(300f, 30f, 360f, 80f),          // top corners
            CursorPath.Area(0f, 580f, 60f, 640f), CursorPath.Area(300f, 580f, 360f, 640f),      // bottom corners
            CursorPath.Area(150f, 300f, 210f, 350f),                                            // the middle
        )
        for (t in spots) {
            val p = OverlayPlace.caption(t, 46f, card.w, card.h, W, H, 14f, 40f)
            val a = CursorPath.Area(p.x, p.y, p.x + card.w, p.y + card.h)
            assertTrue(a.left >= 0f && a.right <= W && a.top >= 40f && a.bottom <= H, "caption off screen for $t: $a")
            assertFalse(a.overlaps(t), "caption over the control $t: $a")
        }
    }

    @Test fun the_task_bar_goes_to_the_top_for_a_low_control_and_stays_under_the_status_bar() {
        val H = 640
        val low = CursorPath.Area(0f, 560f, 100f, 620f)
        val high = CursorPath.Area(0f, 40f, 100f, 90f)
        assertEquals(32f, OverlayPlace.bar(low, 150f, H, 32f, 24f, 12f))
        assertEquals(H - 24f - 12f - 150f, OverlayPlace.bar(high, 150f, H, 32f, 24f, 12f))
        assertEquals(H - 24f - 12f - 150f, OverlayPlace.bar(null, 150f, H, 32f, 24f, 12f))
    }

    @Test fun task_labels_never_split_a_letter() {
        // An emoji or a Telugu letter with its vowel sign at the cut stays whole.
        val emoji = "🙏".repeat(20)
        val l = CheckViews.taskLabel(emoji, 1, "en")
        assertFalse(l.any { Character.isSurrogate(it) } && l.zipWithNext().any { (a, b) -> Character.isHighSurrogate(a) && !Character.isLowSurrogate(b) })
        assertFalse(Character.isHighSurrogate(l.substringBefore(" ·").trimEnd('…').last()))
        val te = "యూట్యూబ్ తెరిచి భజనలు వెతుకు దయచేసి ఇప్పుడే"
        val t = CheckViews.taskLabel(te, 2, "te")
        val cut = t.substringBefore(" ·").removeSuffix("…")
        assertTrue(te.startsWith(cut))
        // A blank goal: only the step.
        assertEquals("Step 1", CheckViews.taskLabel("   ", 1, "en"))
        assertEquals("चरण 3", CheckViews.taskLabel("", 3, "hi"))
    }

    /** Every button's label stays inside its button (and clear of its icon cell). */
    private fun labelsInside(c: Card, what: String) {
        for (h in c.hits) {
            if (h.id == OverlayCards.ID_CLOSE || h.id == OverlayCards.ID_MIC) continue
            // The whole label is there, never cut short.
            val shown = c.ops.filterIsInstance<Op.Text>().filter { it.x >= h.l && it.x <= h.r && it.y >= h.t && it.y <= h.b }.joinToString("") { it.text }
            assertEquals(caps(h.label).replace(" ", ""), shown.replace(" ", ""), "$what: ${h.id}")
        }
        for (h in c.hits) for (o in c.ops.filterIsInstance<Op.Text>()) {
            if (o.x < h.l || o.x > h.r || o.y < h.t || o.y > h.b) continue
            val r = o.x + awt.width(o.text, o.face, o.size, o.spacing)
            val icon = c.ops.any { it is Op.Line && it.x1 == it.x2 && it.x1 > h.l && it.x1 < h.r && it.y1 == h.t && it.y2 == h.b }
            val limit = if (icon) h.r - 56f else h.r
            assertTrue(r <= limit + 0.5f, "$what: '${o.text}' in ${h.id} ends at $r, the button's room ends at $limit")
        }
    }

    @Test fun sheet_button_labels_fit_on_small_phones_in_three_languages() {
        val v = ScreenJudge.judge("com.whatsapp", ScreenAsk.SCAM, "Share the OTP. Your account is blocked. Pay now.", null, null, null)
        for (lang in langs) for (w in listOf(280f, 300f, 320f, 360f, 412f)) {
            val close = OverlayWords.CLOSE.pick(lang)
            labelsInside(OverlayCards.sheet(awt, w, CheckViews.verdict(v, longWho, lang), close), "verdict $lang $w")
            labelsInside(OverlayCards.sheet(awt, w, CheckViews.sendAsk(longWho, "Is this a scam?", true, lang), close), "send $lang $w")
            labelsInside(OverlayCards.sheet(awt, w, CheckViews.reply(longWho, "4:12 PM", "Scam hai", lang), close), "reply $lang $w")
            val buttons = listOf(Btn("again", OverlayWords.AGAIN.pick(lang)), Btn("skip", OverlayWords.SKIP.pick(lang)), Btn("stop", OverlayWords.STOP.pick(lang)))
            labelsInside(OverlayCards.caption(awt, w - 24f, "x", "y", buttons), "caption $lang $w")
        }
    }

    @Test fun cards_grow_with_the_font_size_but_are_never_laid_out_too_narrow() {
        assertEquals(1f, OverlayPlace.scale(1f, 360f))
        assertEquals(1f, OverlayPlace.scale(0.85f, 360f))                 // a smaller font size never shrinks them
        assertEquals(1.3f, OverlayPlace.scale(1.3f, 412f), 0.001f)
        assertEquals(1.2f, OverlayPlace.scale(1.3f, 360f), 0.001f)       // 360 / 300: as big as still fits
        assertEquals(1f, OverlayPlace.scale(2f, 280f))                    // a tiny screen: never below 1
        assertEquals(1f, OverlayPlace.scale(Float.NaN, 360f))
        // At 1.3 on a 412 dp phone the sheet is laid out 317 dp wide: every word and label still fits.
        val w = 412f / OverlayPlace.scale(1.3f, 412f)
        for (lang in langs) {
            val v = ScreenJudge.judge("com.whatsapp", ScreenAsk.SCAM, "Share the OTP. Your account is blocked.", null, null, null)
            val c = OverlayCards.sheet(awt, w, CheckViews.verdict(v, Who("Ravi", "son"), lang), OverlayWords.CLOSE.pick(lang))
            wordsInside(c, "verdict at 1.3 ($lang)"); labelsInside(c, "verdict at 1.3 ($lang)")
        }
    }
}

