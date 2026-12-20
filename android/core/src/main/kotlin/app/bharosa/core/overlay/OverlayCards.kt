package app.bharosa.core.overlay

/** A square button on a card: [id] comes back when it is pressed. */
data class Btn(val id: String, val label: String, val style: Style = Style.PLAIN, val icon: Icon? = null, val enabled: Boolean = true) {
    /** PLAIN: paper with an ink edge; INK: filled ink; BLUE: the main action; GREEN: yes; RED: a red outline (no). */
    enum class Style { PLAIN, INK, BLUE, GREEN, RED }
}

/** A person to ask, as the cards name them: "RAVI (SON)". */
data class Who(val name: String, val relation: String?) {
    val label: String get() = if (relation.isNullOrBlank()) name else "$name ($relation)"
    val first: String get() = name.trim().split(' ').firstOrNull().orEmpty().ifEmpty { name }
}

/** The tone of a verdict box: red scam, amber careful or likely AI, green nothing found, ink when it can't tell. */
enum class Tone(val color: Int) { RED(Paper.RED), AMBER(Paper.AMBER), GREEN(Paper.GREEN), INK(Paper.INK) }

/** What the check sheet shows (frames 05 to 09 of draft 4). */
sealed interface SheetView {
    /** 05: the words heard, a mono status ("READING THIS SCREEN"), and the mic: ink with a stop square while busy, blue when idle. */
    data class Reading(val heard: String?, val status: String, val busy: Boolean, val action: Btn? = null) : SheetView
    /** 06 and 07: a verdict box, one line under it, a main button and up to two more. */
    data class Verdict(val eyebrow: String, val headline: String, val tone: Tone, val reasons: List<String>,
                       val line: String?, val lineBold: Boolean, val main: Btn?, val more: List<Btn>, val note: String? = null) : SheetView
    /** 08: "Send Ravi this screen?" with what goes along, and Yes or No. */
    data class SendAsk(val eyebrow: String, val who: String, val headline: String, val what: String, val length: String?,
                       val lines: List<String>, val yes: Btn, val no: Btn) : SheetView
    /** 09: the trusted person's reply, a short verdict strip when it says scam or safe, Block and Call. */
    data class Reply(val status: String, val who: String, val words: String, val strip: String?, val stripTone: Tone?,
                     val buttons: List<Btn>) : SheetView
}

/**
 * The cards of draft 4, laid out in dp. Pure: [Measure] gives text widths.
 * Every card is paper with an ink edge, square, with a blue mono label and
 * square buttons; red for scam, amber for careful or likely AI, green when
 * nothing was found, blue only for the main action and the mic.
 */
object OverlayCards {
    /** The caption box's padding, and the gap kept round it. */
    const val PAD = 16f
    const val BUTTON_H = 48f
    const val SHEET_BUTTON_H = 58f
    const val TAG = 28f

    // ---- the caption box (01 setup pointer, 02 pointer in any app, 03 step task bar, 04 screen tour) ----

    /**
     * A caption box [w] wide: [label] in blue mono capitals, [text] in bold ink,
     * then [buttons] in one row of equal squares. Height follows the words.
     */
    fun caption(m: Measure, w: Float, label: String?, text: String, buttons: List<Btn> = emptyList()): Card {
        val k = Ink(m)
        var y = PAD
        if (!label.isNullOrBlank()) {
            k += Op.Text(PAD, y + k.baseline(12f, 16f), caps(label), Face.MONO, 12f, Paper.BLUE, 0.09f)
            y += 16f + 6f
        }
        y = k.para(text, PAD, y, w - 2 * PAD, Face.BODY_SEMI, 20f, Paper.INK, 26f, maxLines = 6)
        if (buttons.isNotEmpty()) {
            y += 14f
            val gap = 8f
            val bw = (w - 2 * PAD - gap * (buttons.size - 1)) / buttons.size
            buttons.forEachIndexed { i, b -> squareButton(k, b, PAD + i * (bw + gap), y, bw, BUTTON_H) }
            y += BUTTON_H
        }
        val h = y + PAD
        k.ops.add(0, Op.Box(0f, 0f, w, h, fill = Paper.PAPER, stroke = Paper.INK, width = 1.5f, shadow = true))
        return k.card(w, h, listOfNotNull(label, text).joinToString(". ") + buttons.joinToString("") { ". " + it.label })
    }

    /** A caption button: the label centred in mono capitals, an icon after it. */
    private fun squareButton(k: Ink, b: Btn, l: Float, t: Float, w: Float, h: Float) {
        val (fill, stroke, fg) = colours(b.style).let { (f, s, g) -> if (b.enabled) Triple(f, s, g) else Triple(f?.let { Paper.alpha(it, 90) }, Paper.alpha(s, 90), Paper.alpha(g, 140)) }
        k += Op.Box(l, t, l + w, t + h, fill = fill, stroke = stroke, width = 1.5f)
        val size = 13f; val sp = 0.08f
        val text = caps(b.label)
        val iw = if (b.icon != null) 11f + 8f else 0f
        val tw = k.width(text, Face.MONO, size, sp)
        // A label too long for the square: a smaller size, never cut.
        val s = if (tw + iw > w - 12f) size * (w - 12f - iw) / tw.coerceAtLeast(1f) else size
        val tw2 = k.width(text, Face.MONO, s, sp)
        val x = l + (w - tw2 - iw) / 2f
        k += Op.Text(x, t + k.baseline(s, h), text, Face.MONO, s, fg, sp)
        b.icon?.let { k.icon(it, x + tw2 + 8f + 5.5f, t + h / 2f, 11f, fg) }
        if (b.enabled) k.hits += Hit(b.id, l, t, l + w, t + h, b.label)
    }

    private fun colours(s: Btn.Style): Triple<Int?, Int, Int> = when (s) {
        Btn.Style.PLAIN -> Triple(Paper.PAPER, Paper.INK, Paper.INK)
        Btn.Style.INK -> Triple(Paper.INK, Paper.INK, Paper.PAPER)
        Btn.Style.BLUE -> Triple(Paper.BLUE, Paper.BLUE, Paper.WHITE)
        Btn.Style.GREEN -> Triple(Paper.GREEN, Paper.GREEN, Paper.WHITE)
        Btn.Style.RED -> Triple(null, Paper.RED, Paper.RED)
    }

    /** 04: the small blue square with the stop's number, put beside its dashed box. */
    fun tag(m: Measure, n: Int): Card {
        val k = Ink(m)
        k += Op.Box(0f, 0f, TAG, TAG, fill = Paper.BLUE)
        val s = n.toString()
        val tw = k.width(s, Face.MONO, 14f, 0f)
        k += Op.Text((TAG - tw) / 2f, k.baseline(14f, TAG), s, Face.MONO, 14f, Paper.WHITE)
        return k.card(TAG, TAG, s)
    }

    /** Where a tag goes for a box: just outside its top-right corner, else inside it when the screen edge is too near. */
    fun tagAt(l: Float, t: Float, r: Float, screenW: Float): Pair<Float, Float> =
        if (r + 6f + TAG <= screenW) (r + 6f) to t else (r - TAG - 4f).coerceAtLeast(l) to t + 4f

    // ---- marks for the previews (the overlay draws the same shapes, animated) ----

    /** The dashed blue box round a control, over a white halo, with blue "+" corners. */
    fun target(l: Float, t: Float, r: Float, b: Float): List<Op> {
        val out = mutableListOf<Op>(
            Op.Box(l, t, r, b, stroke = Paper.alpha(Paper.WHITE, 200), width = 4f, dashed = true),
            Op.Box(l, t, r, b, stroke = Paper.BLUE, width = 2f, dashed = true),
        )
        val arm = 6f
        for ((x, y) in listOf(l to t, r to b)) {
            out += Op.Line(x - arm, y, x + arm, y, Paper.BLUE, 2f); out += Op.Line(x, y - arm, x, y + arm, Paper.BLUE, 2f)
        }
        return out
    }

    /** The ink pointer with its tip at (x, y), [s] dp tall, as the overlay draws it. */
    fun cursor(x: Float, y: Float, s: Float = 30f): List<Op> {
        val p = POINTER.flatMap { (a, b) -> listOf(x + a * s, y + b * s) }
        val shade = POINTER.flatMap { (a, b) -> listOf(x + a * s + 1.5f, y + b * s + 3f) }
        return listOf(Op.Poly(shade, fill = Paper.alpha(Paper.INK, 80)), Op.Poly(p, fill = Paper.INK, stroke = Paper.WHITE, width = 1.8f))
    }

    /** The pointer's outline, tip at (0, 0), in units of its size (shared with app/access/Overlay). */
    val POINTER = listOf(0f to 0f, 0f to 0.86f, 0.23f to 0.66f, 0.37f to 0.98f, 0.51f to 0.92f, 0.38f to 0.61f, 0.66f to 0.61f)

    // ---- 10: the floating mic ----

    /** The floating mic [size] dp across: blue, a paper ring and a thin blue edge; five bars instead of the mic while listening. */
    fun mic(size: Float): List<Op> {
        val c = size / 2f
        val r = c - 7f
        val k = Ink(Measure { _, _, _, _ -> 0f })
        k += Op.Dot(c, c, r + 6.5f, stroke = Paper.alpha(Paper.BLUE, 102), width = 1.2f)
        k += Op.Dot(c, c, r + 5.5f, fill = Paper.PAPER)
        k += Op.Dot(c, c, r, fill = Paper.BLUE)
        micGlyph(k, c, c, r, Paper.WHITE)
        return k.ops
    }

    /** The white mic shape inside a disc of radius [r]. */
    fun micGlyph(k: Ink, cx: Float, cy: Float, r: Float, color: Int) {
        val w = r * 0.32f; val h = r * 0.62f
        k += Op.Box(cx - w / 2, cy - h * 0.75f, cx + w / 2, cy + h * 0.25f, fill = color)
        val arc = (0..12).flatMap { i ->
            val a = Math.PI * i / 12
            listOf(cx + (w * Math.cos(a)).toFloat(), cy + (h * 0.45f * Math.sin(a)).toFloat() - h * 0.05f)
        }
        k += Op.Poly(arc, stroke = color, width = r * 0.07f, closed = false)
        k += Op.Line(cx, cy + h * 0.4f, cx, cy + h * 0.7f, color, r * 0.07f)
    }

    /** The small caption box beside the floating mic. */
    fun micCaption(m: Measure, text: String): Card {
        val k = Ink(m)
        val tw = k.width(text, Face.BODY_SEMI, 15f)
        val w = tw + 24f; val h = 38f
        k += Op.Box(0f, 0f, w, h, fill = Paper.PAPER, stroke = Paper.INK, width = 1.2f, shadow = true)
        k += Op.Text(12f, k.baseline(15f, h), text, Face.BODY_SEMI, 15f, Paper.INK)
        return k.card(w, h, text)
    }

    // ---- 05 to 09: the check sheet over the app ----

    /**
     * The sheet [w] wide over the bottom of the app: paper with the dot grid,
     * an ink rule on top, a grab handle, the header (the blue check-square
     * logo, "BHAROSA", a small Close box), then [v]. [close]: the Close label.
     */
    fun sheet(m: Measure, w: Float, v: SheetView, close: String, bottomPad: Float = 0f): Card {
        val k = Ink(m)
        val x0 = 20f; val x1 = w - 20f
        // Header.
        val hy = 30f; val hh = 40f; val cy = hy + hh / 2f
        k += Op.Box(x0, cy - 9f, x0 + 18f, cy + 9f, fill = Paper.BLUE)
        k.icon(Icon.CHECK, x0 + 9f, cy + 0.5f, 9f, Paper.WHITE)
        k += Op.Text(x0 + 28f, cy + 6f, "BHAROSA", Face.DISPLAY_BOLD, 17f, Paper.INK, -0.01f)
        val cl = close
        val cw = k.width(cl, Face.MONO, 12f, 0.08f) + 20f
        k += Op.Box(x1 - cw, cy - 15f, x1, cy + 15f, stroke = Paper.RULE, width = 1.2f)
        k += Op.Text(x1 - cw + 10f, cy + 4.5f, cl, Face.MONO, 12f, Paper.MUTED, 0.08f)
        k.hits += Hit(ID_CLOSE, x1 - cw - 10f, cy - 24f, w, cy + 24f, close)
        k += Op.Line(x0, hy + hh + 4f, x1, hy + hh + 4f, Paper.RULE, 1f)
        var y = hy + hh + 4f
        val say = StringBuilder()
        when (v) {
            is SheetView.Reading -> {
                if (!v.heard.isNullOrBlank()) {
                    y += 20f
                    y = k.para("\u201C${v.heard}\u201D", x0, y, x1 - x0, Face.BODY_SEMI, 22f, Paper.INK, 28f, maxLines = 3)
                    say.append(v.heard).append(". ")
                }
                y += 12f
                k += Op.Box(x0, y + 4f, x0 + 9f, y + 13f, fill = Paper.BLUE)
                y = k.para(caps(v.status), x0 + 17f, y + 2f, x1 - x0 - 17f, Face.MONO, 12f, Paper.LABEL, 16f, 0.09f, maxLines = 3)
                say.append(v.status)
                y += 30f
                val r = 44f; val c = w / 2f; val my = y + r + 14f
                if (v.busy) {
                    k += Op.Dot(c, my, r + 24f, fill = Paper.alpha(Paper.INK, 15))
                    k += Op.Dot(c, my, r + 10f, fill = Paper.PAPER)
                    k += Op.Dot(c, my, r + 10.75f, stroke = Paper.INK, width = 1.5f)
                    k += Op.Dot(c, my, r, fill = Paper.INK)
                    k.icon(Icon.STOP, c, my, 26f, Paper.PAPER)
                } else {
                    k += Op.Dot(c, my, r + 8f, stroke = Paper.alpha(Paper.BLUE, 90), width = 1.5f)
                    k += Op.Dot(c, my, r, fill = Paper.BLUE)
                    micGlyph(k, c, my, r, Paper.WHITE)
                }
                k.hits += Hit(ID_MIC, c - r - 10f, my - r - 10f, c + r + 10f, my + r + 10f, v.status)
                y = my + r + 34f
                v.action?.let { sheetButton(k, it, x0, y, x1 - x0, SHEET_BUTTON_H); y += SHEET_BUTTON_H + 22f }
            }
            is SheetView.Verdict -> {
                y += 18f
                val pad = 16f
                val top = y
                val mark = k.ops.size
                val tone = v.tone.color
                var iy = top + pad
                k += Op.Text(x0 + pad, iy + k.baseline(11f, 14f), caps(v.eyebrow), Face.MONO, 11f, Paper.MUTED, 0.09f)
                iy += 14f + 6f
                iy = k.para(caps(v.headline), x0 + pad, iy, x1 - x0 - 2 * pad, Face.DISPLAY, 30f, tone, 30f, -0.02f, maxLines = 3)
                iy += 6f
                for (reason in v.reasons) {
                    k += Op.Dot(x0 + pad + 4f, iy + 11f, 2.5f, fill = Paper.INK)
                    iy = k.para(reason, x0 + pad + 16f, iy, x1 - x0 - 2 * pad - 16f, Face.BODY, 16f, Paper.INK, 22f, maxLines = 3)
                }
                val bottom = iy + pad - 4f
                k.ops.add(mark, Op.Box(x0, top, x1, bottom, fill = Paper.alpha(tone, 15), stroke = tone, width = 2f))
                y = bottom
                say.append(v.eyebrow).append(". ").append(v.headline).append(". ").append(v.reasons.joinToString(" "))
                if (!v.line.isNullOrBlank()) {
                    y += 14f
                    y = if (v.lineBold) k.para(v.line, x0, y, x1 - x0, Face.BODY_SEMI, 17f, Paper.INK, 23f)
                    else k.para(v.line, x0, y, x1 - x0, Face.BODY, 16f, Paper.MUTED, 22f)
                    say.append(" ").append(v.line)
                }
                if (!v.note.isNullOrBlank()) {
                    y += 8f
                    y = k.para(v.note, x0, y, x1 - x0, Face.BODY, 15f, Paper.MUTED, 21f, maxLines = 4)
                    say.append(" ").append(v.note)
                }
                v.main?.let { y += 14f; sheetButton(k, it, x0, y, x1 - x0, SHEET_BUTTON_H); y += SHEET_BUTTON_H }
                if (v.more.isNotEmpty()) {
                    y += 10f
                    val gap = 10f
                    val bw = (x1 - x0 - gap * (v.more.size - 1)) / v.more.size
                    v.more.forEachIndexed { i, b -> sheetButton(k, b, x0 + i * (bw + gap), y, bw, SHEET_BUTTON_H) }
                    y += SHEET_BUTTON_H
                }
                y += 22f
            }
            is SheetView.SendAsk -> {
                y += 22f
                val eb = caps(v.eyebrow) + " "
                val ebw = k.width(eb, Face.MONO, 12f, 0.09f)
                k += Op.Text(x0, y + 12f, eb, Face.MONO, 12f, Paper.LABEL, 0.09f)
                // A long name ("VENKATA SUBRAMANYAM (SON-IN-LAW)") goes on its own lines under "ASK", never off the sheet.
                if (ebw + k.width(caps(v.who), Face.MONO, 12f, 0.09f) <= x1 - x0) {
                    k += Op.Text(x0 + ebw, y + 12f, caps(v.who), Face.MONO, 12f, Paper.BLUE, 0.09f)
                    y += 16f + 8f
                } else y = k.para(caps(v.who), x0, y + 16f, x1 - x0, Face.MONO, 12f, Paper.BLUE, 16f, 0.09f, maxLines = 2) + 8f
                y = k.para(caps(v.headline), x0, y, x1 - x0, Face.DISPLAY, 34f, Paper.INK, 33f, -0.04f, maxLines = 3)
                y += 16f
                k += Op.Box(x0, y, x1, y + 52f, stroke = Paper.INK, width = 1.5f)
                k += Op.Dot(x0 + 20f, y + 26f, 6f, fill = Paper.RED)
                k += Op.Text(x0 + 36f, y + k.baseline(16f, 52f), v.what, Face.BODY, 16f, Paper.INK)
                v.length?.let { k += Op.Text(x1 - 14f - k.width(it, Face.MONO, 12f, 0.08f), y + k.baseline(12f, 52f), it, Face.MONO, 12f, Paper.MUTED, 0.08f) }
                y += 52f + 12f
                for (l in v.lines) y = k.para(l, x0, y, x1 - x0, Face.BODY, 15f, Paper.MUTED, 21f, maxLines = 4)
                y += 16f
                sheetButton(k, v.yes, x0, y, x1 - x0, 66f, 16f); y += 66f + 10f
                sheetButton(k, v.no, x0, y, x1 - x0, 66f, 16f); y += 66f + 22f
                say.append(v.eyebrow).append(" ").append(v.who).append(". ").append(v.headline).append(" ").append(v.what).append(". ").append(v.lines.joinToString(" "))
            }
            is SheetView.Reply -> {
                y += 18f
                k += Op.Box(x0, y + 4f, x0 + 9f, y + 13f, fill = Paper.BLUE)
                // The status and the name wrap (a long name, Hindi or Telugu), never run off the sheet.
                y = k.para(caps(v.status), x0 + 17f, y + 1f, x1 - x0 - 17f, Face.MONO, 12f, Paper.LABEL, 16f, 0.09f, maxLines = 2) + 15f
                val top = y
                y = k.para(caps(v.who), x0 + 16f, y, x1 - x0 - 16f, Face.MONO, 11f, Paper.BLUE, 14f, 0.09f, maxLines = 2) + 6f
                y = k.para("\u201C${v.words}\u201D", x0 + 16f, y, x1 - x0 - 16f, Face.BODY_SEMI, 18f, Paper.INK, 24f, maxLines = 5)
                k += Op.Line(x0 + 1.5f, top - 2f, x0 + 1.5f, y + 4f, Paper.BLUE, 3f)
                say.append(v.status).append(". ").append(v.who).append(": ").append(v.words)
                if (v.strip != null && v.stripTone != null) {
                    y += 16f
                    val st = y
                    val mark = k.ops.size
                    val c = v.stripTone.color
                    val sy = k.para(caps(v.strip), x0 + 14f, y + 10f, x1 - x0 - 28f, Face.DISPLAY, 24f, c, 26f, -0.02f, maxLines = 2)
                    k.ops.add(mark, Op.Box(x0, st, x1, sy + 10f, fill = Paper.alpha(c, 15), stroke = c, width = 1.5f))
                    y = sy + 10f
                    say.append(". ").append(v.strip)
                }
                for ((i, b) in v.buttons.withIndex()) { y += if (i == 0) 16f else 10f; sheetButton(k, b, x0, y, x1 - x0, SHEET_BUTTON_H); y += SHEET_BUTTON_H }
                y += 22f
            }
        }
        val h = y + bottomPad
        // The paper, its dot grid, the ink rule on top and the grab handle go under everything.
        k.ops.addAll(0, listOf(
            Op.Box(0f, 0f, w, h, fill = Paper.PAPER),
            Op.Grid(0f, 0f, w, h, 16f, 1f, Paper.DOTS),
            Op.Line(0f, 0.75f, w, 0.75f, Paper.INK, 1.5f),
            Op.Box(w / 2f - 22f, 10f, w / 2f + 22f, 14.5f, fill = Paper.alpha(Paper.INK, 64)),
        ))
        return k.card(w, h, say.toString())
    }

    /**
     * A sheet button: the label from the left in mono capitals, the icon in its own cell on the right.
     * The label is never cut: on a narrow button (a small phone, a long name) the icon cell goes first,
     * then the words get smaller (not below 10 dp), in at most two lines.
     */
    private fun sheetButton(k: Ink, b: Btn, l: Float, t: Float, w: Float, h: Float, size: Float = 14f) {
        val (fill, stroke, fg) = colours(b.style)
        val r = l + w
        k += Op.Box(l, t, r, t + h, fill = fill, stroke = stroke, width = 1.5f)
        val text = caps(b.label)
        fun lines(s: Float, room: Float) = k.wrap(text, Face.MONO, s, room, 0.08f)
        val words = text.split(' ').filter { it.isNotEmpty() }.joinToString(" ")
        // Fits: two lines at most, each inside the room, and no word broken in two.
        fun fits(s: Float, room: Float) = lines(s, room).let { ls -> ls.size <= 2 && ls.joinToString(" ") == words && ls.all { k.width(it, Face.MONO, s, 0.08f) <= room } }
        val icon = b.icon != null && fits(size, w - 18f - 56f - 8f)
        val cell = if (icon) 56f else 0f
        val max = w - 18f - cell - (if (icon) 8f else 18f)
        var s = size
        while (s > 10f && !fits(s, max)) s -= 0.5f
        if (icon) {
            val div = if (b.style == Btn.Style.PLAIN || b.style == Btn.Style.RED) fg else Paper.alpha(Paper.WHITE, 115)
            k += Op.Line(r - cell, t, r - cell, t + h, div, 1.2f)
            k.icon(b.icon!!, r - cell / 2f, t + h / 2f, 16f, fg)
        }
        val all = lines(s, max)
        val shown = if (all.size <= 2) all else listOf(all[0], all[1].trimEnd() + "…")
        val lh = s + 4f
        val top = t + (h - lh * shown.size) / 2f
        shown.forEachIndexed { i, line -> k += Op.Text(l + 18f, top + lh * i + k.baseline(s, lh), line, Face.MONO, s, fg, 0.08f) }
        k.hits += Hit(b.id, l, t, r, t + h, b.label)
    }

    const val ID_CLOSE = "close"
    const val ID_MIC = "mic"
}
