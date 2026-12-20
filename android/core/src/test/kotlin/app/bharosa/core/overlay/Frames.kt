package app.bharosa.core.overlay

import app.bharosa.core.access.CursorPath
import app.bharosa.core.access.pick
import app.bharosa.core.check.ImageOpinion
import app.bharosa.core.check.AiGuess
import app.bharosa.core.check.ScreenAsk
import app.bharosa.core.check.ScreenJudge

/**
 * The ten frames of UI draft 4, built from the real cards over grey
 * stand-ins for other apps, in dp on a 360 x 760 phone. Used by the layout
 * tests and the preview PNGs. Test-only.
 */
class Frames(private val m: Measure, private val lang: String = "en") {
    data class Frame(val name: String, val ops: List<Op>, val cards: Map<String, Card>, val target: CursorPath.Area? = null)

    val W = 360f
    val H = 760f
    private val sb = 24f
    private val wi = W.toInt(); private val hi = H.toInt()

    private fun t(x: Float, y: Float, s: String, size: Float = 15f, c: Int = 0xFF111111.toInt(), f: Face = Face.BODY) = Op.Text(x, y, s, f, size, c)

    private fun base(dark: Boolean = false): MutableList<Op> = mutableListOf(
        Op.Box(0f, 0f, W, H, fill = if (dark) 0xFF161616.toInt() else Paper.WHITE),
        t(20f, 17f, "9:41", 12f, if (dark) Paper.WHITE else Paper.MUTED, Face.MONO),
        t(W - 40f, 17f, "5G", 12f, if (dark) Paper.WHITE else Paper.MUTED, Face.MONO),
    )

    private fun bar(o: MutableList<Op>, title: String, sub: String, dark: Boolean = false) {
        o += Op.Dot(36f, sb + 30f, 16f, fill = if (dark) 0xFF3A3A3A.toInt() else 0xFFCFD3D8.toInt())
        o += t(62f, sb + 28f, title, 17f, if (dark) Paper.WHITE else 0xFF111111.toInt(), Face.BODY_SEMI)
        o += t(62f, sb + 44f, sub, 12f, 0xFF777777.toInt())
        o += Op.Line(0f, sb + 60f, W, sb + 60f, if (dark) 0xFF2A2A2A.toInt() else 0xFFE5E5E5.toInt(), 1f)
    }

    /** A chat bubble; returns its box. */
    private fun bubble(o: MutableList<Op>, top: Float, text: String, me: Boolean = false, w: Float = 250f): CursorPath.Area {
        val k = Ink(m)
        val lines = k.wrap(text, Face.BODY, 15f, w - 24f)
        val h = lines.size * 20f + 18f
        val l = if (me) W - 14f - w else 14f
        o += Op.Box(l, top, l + w, top + h, fill = if (me) 0xFFE3ECFF.toInt() else 0xFFF0F0F0.toInt())
        lines.forEachIndexed { i, s -> o += t(l + 12f, top + 23f + 20f * i, s) }
        return CursorPath.Area(l, top, l + w, top + h)
    }

    private val scamText = listOf("Dear customer, your SBI account will be blocked today. Update KYC now.",
        "Click: sbi-kyc-update.in/verify and share the OTP sent to you.", "Pay ₹10 to keep your account active.")

    private fun scamChat(o: MutableList<Op>) {
        bar(o, "+91 98XXX 41207", "Not in your contacts")
        var y = sb + 76f
        for (s in scamText) y = bubble(o, y, s).bottom + 10f
    }

    private fun capW() = OverlayPlace.captionWidth(W, 12f, 440f)

    private fun placed(c: Card, target: CursorPath.Area?): Card {
        val p = OverlayPlace.caption(target, 30f, c.w, c.h, wi, hi, 14f, sb + 16f)
        return c.moved(p.x, p.y)
    }

    private fun btn(id: String, w: app.bharosa.core.fix.Tri, s: Btn.Style = Btn.Style.PLAIN, i: Icon? = null) =
        Btn(id, w.pick(lang), s, i)

    private fun guideButtons() = listOf(btn("again", OverlayWords.AGAIN), btn("skip", OverlayWords.SKIP), btn("stop", OverlayWords.STOP, Btn.Style.INK))

    private fun pad(a: CursorPath.Area, p: Float = 6f) = CursorPath.Area(a.left - p, a.top - p, a.right + p, a.bottom + p)

    private fun marks(target: CursorPath.Area, cursor: Boolean = true): List<Op> =
        OverlayCards.target(target.left, target.top, target.right, target.bottom) +
            (if (cursor) OverlayCards.cursor((target.left + target.right) / 2f, (target.top + target.bottom) / 2f) else emptyList())

    private fun verdictSheet(v: SheetView): Card {
        val c = OverlayCards.sheet(m, W, v, OverlayWords.CLOSE.pick(lang))
        return c.moved(0f, H - c.h)
    }

    private val who = Who("Ravi", app.bharosa.core.trusted.Relation.SON.say.get(lang))

    fun all(): List<Frame> = listOf(f01(), f02(), f03(), f04(), f05(), f06(), f07(), f08(), f09(), f10())

    fun f01(): Frame {
        val o = base()
        o += t(16f, sb + 40f, "Accessibility", 22f, 0xFF111111.toInt())
        var y = sb + 62f
        var sw: CursorPath.Area? = null
        for ((name, s) in listOf("TalkBack" to "Off", "Select to Speak" to "Off", "Bharosa" to "Off", "Magnification" to "Off")) {
            o += t(20f, y + 26f, name, 17f); o += t(20f, y + 45f, s, 13f, 0xFF666666.toInt())
            if (name == "Bharosa") {
                o += Op.Box(W - 68f, y + 22f, W - 24f, y + 46f, fill = 0xFFBBBBBB.toInt()); o += Op.Dot(W - 56f, y + 34f, 10f, fill = Paper.WHITE)
                sw = CursorPath.Area(W - 68f, y + 22f, W - 24f, y + 46f)
            }
            o += Op.Line(0f, y + 64f, W, y + 64f, 0xFFEEEEEE.toInt(), 1f)
            y += 64f
        }
        val target = pad(sw!!)
        val cap = placed(OverlayCards.caption(m, capW(), OverlayWords.STEP_OF.pick(lang).format(2, 4), "Tap this switch to turn on Bharosa.", guideButtons()), target)
        return Frame("01_setup_pointer", o + marks(target), mapOf("caption" to cap), target)
    }

    fun f02(): Frame {
        val o = base()
        bar(o, "Ravi", "online")
        var y = sb + 76f
        y = bubble(o, y, "Did you reach home?").bottom + 10f
        y = bubble(o, y, "Yes beta", me = true, w = 150f).bottom + 10f
        bubble(o, y, "Send me the photo of the bill")
        o += Op.Box(14f, H - 62f, W - 80f, H - 22f, fill = 0xFFF0F0F0.toInt())
        val clip = CursorPath.Area(W - 72f, H - 56f, W - 48f, H - 28f)
        o += Op.Box(clip.left + 4f, clip.top + 2f, clip.right - 4f, clip.bottom - 2f, stroke = 0xFF555555.toInt(), width = 1.5f)
        o += Op.Dot(W - 28f, H - 42f, 16f, fill = 0xFFCCCCCC.toInt())
        val target = pad(clip)
        val cap = placed(OverlayCards.caption(m, capW(), OverlayWords.STEP_OF.pick(lang).format(1, 3), "Tap the clip to pick a photo.", guideButtons()), target)
        return Frame("02_pointer_any_app", o + marks(target), mapOf("caption" to cap), target)
    }

    fun f03(): Frame {
        val o = base()
        o += Op.Box(16f, sb + 18f, 76f, sb + 34f, fill = 0xFFE02020.toInt())
        val field = CursorPath.Area(16f, sb + 52f, W - 16f, sb + 90f)
        o += Op.Box(field.left, field.top, field.right, field.bottom, stroke = 0xFFCCCCCC.toInt(), width = 1f)
        o += t(field.left + 12f, field.top + 24f, "Search", 15f, 0xFF888888.toInt())
        var y = sb + 104f
        repeat(4) { o += Op.Box(16f, y, W - 16f, y + 110f, fill = 0xFFEEEEEE.toInt()); y += 124f }
        val target = pad(field, 4f)
        val label = CheckViews.taskLabel("open YouTube and find bhajans", 2, lang, 3)
        val c = OverlayCards.caption(m, capW(), label, "Next I'll type \u201Cbhajan\u201D in Search.",
            listOf(btn("do", OverlayWords.DO_IT, Btn.Style.BLUE, Icon.CHECK), btn("skip", OverlayWords.SKIP), btn("stop", OverlayWords.STOP, Btn.Style.INK)))
        val top = OverlayPlace.bar(target, c.h, hi, sb + 16f, 0f, 12f)
        val tip = CursorPath.Pt(field.right - 70f, (field.top + field.bottom) / 2f)
        return Frame("03_step_task_bar", o + OverlayCards.target(target.left, target.top, target.right, target.bottom) + OverlayCards.cursor(tip.x, tip.y),
            mapOf("caption" to c.moved((W - c.w) / 2f, top)), target)
    }

    fun f04(): Frame {
        val o = base()
        bar(o, "Electricity Board", "Business account")
        val head = CursorPath.Area(6f, sb + 4f, W - 52f, sb + 58f)
        val b1 = bubble(o, sb + 76f, "Your bill of ₹1,240 is due on 24 Dec.")
        bubble(o, b1.bottom + 10f, "Pay at the counter or in the app.")
        val boxes = listOf(head, pad(b1, 5f))
        val ops = o.toMutableList()
        val cards = mutableMapOf<String, Card>()
        boxes.forEachIndexed { i, b ->
            ops += Op.Box(b.left, b.top, b.right, b.bottom, stroke = Paper.alpha(Paper.WHITE, 200), width = 4f, dashed = true)
            ops += Op.Box(b.left, b.top, b.right, b.bottom, stroke = Paper.BLUE, width = 1.5f, dashed = true)
            val (x, y) = OverlayCards.tagAt(b.left, b.top, b.right, W)
            cards["tag${i + 1}"] = OverlayCards.tag(m, i + 1).moved(x, y)
        }
        val c = OverlayCards.caption(m, capW(), OverlayWords.N_OF.pick(lang).format(2, 3),
            "A message from the Electricity Board. Your bill is ₹1,240, due on 24 December.",
            listOf(btn("again", OverlayWords.AGAIN), Btn("next", OverlayWords.NEXT.pick(lang), Btn.Style.INK, Icon.ARROW)))
        cards["caption"] = c.moved((W - c.w) / 2f, H - 16f - c.h)
        return Frame("04_screen_tour", ops, cards, boxes[1])
    }

    private fun dimmed(f: (MutableList<Op>) -> Unit, dark: Boolean = false): MutableList<Op> {
        val o = base(dark); f(o); o += Op.Box(0f, sb, W, H, fill = Paper.SCRIM); return o
    }

    private fun scamVerdict() = ScreenJudge.judge("com.whatsapp", ScreenAsk.SCAM, scamText.joinToString(" "), null, null, null)

    fun f05() = Frame("05_check_sheet", dimmed(::scamChat), mapOf("sheet" to verdictSheet(CheckViews.reading("Is this a scam?", lang))))
    fun f06() = Frame("06_scam_result", dimmed(::scamChat), mapOf("sheet" to verdictSheet(CheckViews.verdict(scamVerdict(), who, lang))))

    fun f07(): Frame {
        val o = dimmed({ o ->
            bar(o, "Family group", "forwarded many times", dark = true)
            o += Op.Box(20f, sb + 80f, W - 20f, sb + 330f, fill = 0xFF4A4F57.toInt())
            o += Op.Box(20f, sb + 230f, W - 20f, sb + 330f, fill = 0xFF6B6255.toInt())
        }, dark = true)
        val v = ScreenJudge.judge("com.whatsapp", ScreenAsk.AI_IMAGE, null, null, ImageOpinion(null, AiGuess.LIKELY_AI), "Gemma")
        return Frame("07_ai_or_not", o, mapOf("sheet" to verdictSheet(CheckViews.verdict(v, who, lang))))
    }

    fun f08() = Frame("08_send_ask", dimmed(::scamChat), mapOf("sheet" to verdictSheet(CheckViews.sendAsk(who, "Is this a scam?", picture = true, lang = lang))))
    fun f09() = Frame("09_reply", dimmed(::scamChat), mapOf("sheet" to verdictSheet(
        CheckViews.reply(who, "4:12 PM", "It's a scam, Papa. Don't reply, block the number. I'll call you.", lang))))

    fun f10(): Frame {
        val o = base(); scamChat(o)
        val size = 64f
        val mx = W - size - 4f; val my = H * 0.55f + 60f
        val mic = OverlayCards.mic(size).map { Card(listOf(it), emptyList(), 0f, 0f).moved(mx, my).ops.single() }
        val cap = OverlayCards.micCaption(m, OverlayWords.ASK_ME.pick(lang))
        return Frame("10_floating_mic", o + mic, mapOf("caption" to cap.moved(mx - cap.w - 8f, my + (size - cap.h) / 2f)))
    }
}
