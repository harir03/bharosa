package app.bharosa.core.overlay

import app.bharosa.core.access.CursorPath
import app.bharosa.core.check.AiGuess
import app.bharosa.core.check.ImageOpinion
import app.bharosa.core.check.ScreenAsk
import app.bharosa.core.check.ScreenBlock
import app.bharosa.core.check.ScreenJudge
import java.io.File
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OverlayCardsTest {
    private val fonts = File("../app/src/compose/res/font").takeIf { it.isDirectory }
    private val awt = AwtPaper(fonts)
    private val who = Who("Ravi", "son")

    private fun overlaps(a: CursorPath.Area, c: Card): Boolean {
        val x = c.ops.first() as Op.Box
        return a.left < x.r && x.l < a.right && a.top < x.b && x.t < a.bottom
    }

    @Test fun the_caption_never_covers_its_control_and_stays_on_screen() {
        for (lang in listOf("en", "hi", "te")) {
            val f = Frames(awt, lang)
            for (fr in listOf(f.f01(), f.f02(), f.f03(), f.f04())) {
                val cap = fr.cards.getValue("caption")
                val box = cap.ops.first() as Op.Box
                assertFalse(overlaps(fr.target!!, cap), "${fr.name} ($lang): caption over its control")
                assertTrue(box.t >= 24f && box.b <= f.H && box.l >= 0f && box.r <= f.W, "${fr.name} ($lang): caption off screen")
            }
        }
    }

    @Test fun setup_caption_goes_below_the_switch_and_any_app_caption_above_a_low_control() {
        val f = Frames(awt)
        val one = f.f01(); val two = f.f02()
        assertTrue((one.cards.getValue("caption").ops.first() as Op.Box).t > one.target!!.bottom)
        assertTrue((two.cards.getValue("caption").ops.first() as Op.Box).b < two.target!!.top)
    }

    @Test fun buttons_are_big_enough_to_press_and_inside_their_card() {
        for (fr in Frames(awt).all()) for ((name, c) in fr.cards) {
            for (h in c.hits) {
                assertTrue(h.b - h.t >= 44f || name.startsWith("tag"), "${fr.name}/$name ${h.id} is ${h.b - h.t} dp tall")
                val box = c.ops.first() as Op.Box
                assertTrue(h.r <= box.r + 0.5f && h.b <= box.b + 0.5f, "${fr.name}/$name ${h.id} outside its card")
            }
        }
    }

    @Test fun the_guide_caption_has_again_skip_stop_with_stop_filled_ink() {
        val c = Frames(awt).f01().cards.getValue("caption")
        assertEquals(listOf("again", "skip", "stop"), c.hits.map { it.id })
        val stop = c.hits.last()
        assertTrue(c.ops.any { it is Op.Box && it.fill == Paper.INK && it.l == stop.l && it.t == stop.t })
        assertTrue(c.ops.any { it is Op.Text && it.text == "STEP 2 OF 4" && it.color == Paper.BLUE })
    }

    @Test fun a_scam_is_red_with_three_buttons_and_the_dont_pay_line() {
        val text = "Dear customer, your SBI account will be blocked today. Update KYC now. Share the OTP sent to you. Pay ₹10 to keep your account active."
        val v = CheckViews.verdict(ScreenJudge.judge("com.whatsapp", ScreenAsk.SCAM, text, null, null, null), who, "en")
        assertEquals(Tone.RED, v.tone)
        assertEquals("Looks like a scam", v.headline)
        assertTrue(v.reasons.size in 1..3)
        assertEquals(OverlayWords.DONT_PAY.en, v.line); assertTrue(v.lineBold)
        assertEquals("Ask Ravi (son)", v.main!!.label); assertEquals(Btn.Style.BLUE, v.main!!.style)
        assertEquals(listOf(CheckViews.ELSE, CheckViews.BLOCK), v.more.map { it.id })
        val card = OverlayCards.sheet(awt, 360f, v, "Close")
        assertTrue(card.ops.any { it is Op.Text && it.text == "LOOKS LIKE A SCAM" && it.color == Paper.RED })
        assertEquals(listOf(OverlayCards.ID_CLOSE, CheckViews.ASK, CheckViews.ELSE, CheckViews.BLOCK), card.hits.map { it.id })
    }

    @Test fun ai_or_not_is_amber_green_or_ink_and_never_says_safe() {
        fun view(o: ImageOpinion?) = CheckViews.verdict(ScreenJudge.judge("x", ScreenAsk.AI_IMAGE, null, null, o, "Gemma"), who, "en")
        assertEquals(Tone.AMBER, view(ImageOpinion(null, AiGuess.LIKELY_AI)).tone)
        assertEquals("Likely made by AI", view(ImageOpinion(null, AiGuess.LIKELY_AI)).headline)
        assertEquals(Tone.GREEN, view(ImageOpinion(null, AiGuess.NO_SIGNS)).tone)
        assertEquals(Tone.INK, view(ImageOpinion(null, AiGuess.UNSURE)).tone)
        val v = view(ImageOpinion(null, AiGuess.LIKELY_AI))
        assertEquals(listOf(CheckViews.READ), v.more.map { it.id })
        for (w in OverlayWords::class.java.declaredFields) assertFalse(w.name == "SAFE")
    }

    @Test fun a_screen_that_could_not_be_read_offers_no_ask() {
        val v = CheckViews.verdict(ScreenJudge.blocked("x", ScreenAsk.SCAM, ScreenBlock.PRIVATE_SCREEN), who, "en")
        assertEquals(Tone.INK, v.tone); assertNull(v.main)
        assertEquals(listOf(CheckViews.READ), v.more.map { it.id })
    }

    @Test fun nobody_saved_asks_someone_you_trust() {
        assertEquals("Ask someone you trust", CheckViews.askButton(null, "en").label)
        assertEquals("Ravi से पूछो", CheckViews.askButton(Who("Ravi", null), "hi").label)
    }

    @Test fun the_send_ask_says_what_goes_and_that_codes_are_hidden() {
        val s = CheckViews.sendAsk(who, "Is this a scam?", picture = true, lang = "en")
        assertEquals("Send Ravi this screen?", s.headline)
        assertEquals("Screen picture", s.what)
        assertTrue(s.lines.first().contains("Codes and numbers are hidden"))
        assertTrue(s.lines.any { it.contains("You press Send") })
        assertEquals(Btn.Style.GREEN, s.yes.style); assertEquals(Btn.Style.RED, s.no.style)
        assertEquals("Words on the screen", CheckViews.sendAsk(who, null, picture = false, lang = "en").what)
    }

    @Test fun the_reply_strip_and_buttons_follow_what_it_says() {
        val scam = CheckViews.reply(who, "4:12 PM", "It's a scam, Papa. Block the number.", "en")
        assertEquals("Ravi says: scam", scam.strip); assertEquals(Tone.RED, scam.stripTone)
        assertEquals(listOf(CheckViews.BLOCK_NUMBER, CheckViews.CALL), scam.buttons.map { it.id })
        assertEquals("Sent to Ravi · 4:12 PM", scam.status)
        val safe = CheckViews.reply(who, "4:12 PM", "Not a scam, it's the bank.", "en")
        assertEquals(Tone.GREEN, safe.stripTone); assertEquals(listOf(CheckViews.CALL), safe.buttons.map { it.id })
        assertNull(CheckViews.reply(who, "4:12 PM", "Wait, I'll check", "en").strip)
    }

    @Test fun task_label() {
        assertEquals("find bhajans · Step 2 of 3", CheckViews.taskLabel("open YouTube and find bhajans", 2, "en", 3))
        assertEquals("open WhatsApp · Step 1", CheckViews.taskLabel("open WhatsApp", 1, "en"))
        assertTrue(CheckViews.taskLabel("x".repeat(60), 1, "en").startsWith("x".repeat(23) + "…"))
    }

    @Test fun every_new_line_exists_in_three_languages() {
        for (f in OverlayWords::class.java.declaredFields) {
            f.isAccessible = true
            val t = f.get(OverlayWords) as? app.bharosa.core.fix.Tri ?: continue
            assertTrue(t.en.isNotBlank() && t.hi.isNotBlank() && t.te.isNotBlank(), f.name)
            assertTrue(t.hi.any { it in '\u0900'..'\u097F' }, "${f.name} hi")
            assertTrue(t.te.any { it in '\u0C00'..'\u0C7F' }, "${f.name} te")
        }
    }

    @Test fun the_mic_and_its_caption() {
        val ops = OverlayCards.mic(64f)
        assertTrue(ops.any { it is Op.Dot && it.fill == Paper.BLUE })
        assertTrue(ops.any { it is Op.Dot && it.fill == Paper.PAPER })
        assertEquals("Ask me about this", OverlayCards.micCaption(awt, "Ask me about this").say)
    }

    /**
     * The preview PNGs (draft 4's ten frames as the code draws them): written
     * only when BHAROSA_PREVIEW_DIR names a folder, with the bundled fonts.
     */
    @Test fun previews() {
        val dir = System.getenv("BHAROSA_PREVIEW_DIR")?.let(::File) ?: return
        assertTrue(awt.bundled, "fonts not found at $fonts")
        dir.mkdirs()
        val scale = 2f
        for (lang in listOf("en", "hi", "te")) {
            val f = Frames(awt, lang)
            val frames = f.all()
            for (fr in frames) {
                if (lang != "en" && fr.name !in setOf("01_setup_pointer", "06_scam_result", "08_send_ask")) continue
                val img = BufferedImage((f.W * scale).toInt(), (f.H * scale).toInt(), BufferedImage.TYPE_INT_ARGB)
                val g = img.createGraphics(); g.scale(scale.toDouble(), scale.toDouble())
                awt.paint(g, fr.ops)
                for (c in fr.cards.values) awt.paint(g, c.ops)
                g.dispose()
                ImageIO.write(img, "png", File(dir, "${fr.name}${if (lang == "en") "" else "_$lang"}.png"))
            }
            if (lang == "en") {
                // All ten on one sheet, as the draft lays them out (5 x 2).
                val cell = 380f
                val img = BufferedImage((cell * 5 * 1.2f).toInt(), (800 * 2 * 1.2f).toInt(), BufferedImage.TYPE_INT_ARGB)
                val g = img.createGraphics(); g.scale(1.2, 1.2)
                g.color = java.awt.Color(0xE6E3DB); g.fillRect(0, 0, (cell * 5).toInt(), 1600)
                frames.forEachIndexed { i, fr ->
                    val gg = g.create() as java.awt.Graphics2D
                    gg.translate((10 + (i % 5) * cell).toDouble(), (20 + (i / 5) * 790).toDouble())
                    gg.clip = java.awt.Rectangle(0, 0, f.W.toInt(), f.H.toInt())
                    awt.paint(gg, fr.ops); for (c in fr.cards.values) awt.paint(gg, c.ops)
                    gg.dispose()
                }
                g.dispose()
                ImageIO.write(img, "png", File(dir, "all_frames.png"))
            }
        }
        assertNotNull(dir.listFiles()?.firstOrNull())
    }
}
