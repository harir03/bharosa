package app.bharosa.core.overlay

/**
 * The paper look for what Bharosa draws over other apps (UI draft 4, 20 Dec),
 * as a plain list of shapes and words in dp. The same list is painted on an
 * Android Canvas over another app (app/access/PaperPaint) and on a picture in
 * a JVM test (the preview harness), so what the previews show is what the
 * phone draws. Pure: sizes come from a [Measure] the painter supplies.
 */
object Paper {
    // ARGB, as the app's paper theme (ui2/theme): paper, ink, muted, labels, rule, blue and the verdict colours.
    const val PAPER = 0xFFF1EFE9.toInt()
    const val INK = 0xFF121211.toInt()
    const val MUTED = 0xFF4D4A44.toInt()
    const val LABEL = 0xFF6B675F.toInt()
    const val RULE = 0x29121211         // ink at 16 %
    const val DOTS = 0x1A121211         // ink at 10 %, the dot grid
    const val BLUE = 0xFF1D55E0.toInt()
    const val GREEN = 0xFF1F7A3A.toInt()
    const val RED = 0xFFC4321F.toInt()
    const val AMBER = 0xFF8A5A00.toInt()
    const val WHITE = 0xFFFFFFFF.toInt()
    const val SCRIM = 0x61121211        // ink at 38 %, behind the sheet

    /** [c] with its alpha set to [a] (0..255). */
    fun alpha(c: Int, a: Int): Int = (c and 0x00FFFFFF) or (a.coerceIn(0, 255) shl 24)
}

/** The bundled fonts (app/src/compose/res/font, OFL-1.1); a painter falls back to the system's when one is missing. */
enum class Face(val file: String) {
    DISPLAY("inter_tight_extrabold"),
    DISPLAY_BOLD("inter_tight_bold"),
    BODY("inter_regular"),
    BODY_MEDIUM("inter_medium"),
    BODY_SEMI("inter_semibold"),
    MONO("jetbrains_mono_medium"),
}

/** How wide a run of text is, in dp, in [face] at [size] dp with [spacing] em of letter spacing. */
fun interface Measure {
    fun width(text: String, face: Face, size: Float, spacing: Float): Float
}

/** Small drawn icons (no font has all of them). */
enum class Icon { ARROW, CHECK, CROSS, BLOCK, PLAY, STOP }

sealed interface Op {
    /** A box; [fill] and/or [stroke] (null: none). [shadow] adds a soft drop shadow under it. */
    data class Box(val l: Float, val t: Float, val r: Float, val b: Float, val fill: Int? = null, val stroke: Int? = null,
                   val width: Float = 1.5f, val dashed: Boolean = false, val shadow: Boolean = false) : Op
    data class Line(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val color: Int, val width: Float) : Op
    data class Dot(val cx: Float, val cy: Float, val r: Float, val fill: Int? = null, val stroke: Int? = null, val width: Float = 1.5f) : Op
    /** A polygon (closed, filled) or a polyline (stroked). */
    data class Poly(val pts: List<Float>, val fill: Int? = null, val stroke: Int? = null, val width: Float = 2f, val closed: Boolean = true) : Op
    /** One line of words, its baseline at [y]. */
    data class Text(val x: Float, val y: Float, val text: String, val face: Face, val size: Float, val color: Int, val spacing: Float = 0f) : Op
    /** The faint dot grid of the paper. */
    data class Grid(val l: Float, val t: Float, val r: Float, val b: Float, val step: Float, val dot: Float, val color: Int) : Op
}

/** A pressable part of a card, by id, in dp. */
data class Hit(val id: String, val l: Float, val t: Float, val r: Float, val b: Float, val label: String = id) {
    fun has(x: Float, y: Float) = x in l..r && y in t..b
}

/** One drawn card: its shapes in order, its buttons and its size, all in dp. [say]: its words for a screen reader. */
data class Card(val ops: List<Op>, val hits: List<Hit>, val w: Float, val h: Float, val say: String = "") {
    fun hitAt(x: Float, y: Float): String? = hits.lastOrNull { it.has(x, y) }?.id
    /** This card moved by (dx, dy), to put several on one picture. */
    fun moved(dx: Float, dy: Float) = Card(ops.map { shift(it, dx, dy) }, hits.map { it.copy(l = it.l + dx, t = it.t + dy, r = it.r + dx, b = it.b + dy) }, w, h, say)

    private fun shift(o: Op, dx: Float, dy: Float): Op = when (o) {
        is Op.Box -> o.copy(l = o.l + dx, t = o.t + dy, r = o.r + dx, b = o.b + dy)
        is Op.Line -> o.copy(x1 = o.x1 + dx, y1 = o.y1 + dy, x2 = o.x2 + dx, y2 = o.y2 + dy)
        is Op.Dot -> o.copy(cx = o.cx + dx, cy = o.cy + dy)
        is Op.Poly -> o.copy(pts = o.pts.mapIndexed { i, v -> if (i % 2 == 0) v + dx else v + dy })
        is Op.Text -> o.copy(x = o.x + dx, y = o.y + dy)
        is Op.Grid -> o.copy(l = o.l + dx, t = o.t + dy, r = o.r + dx, b = o.b + dy)
    }
}

/** Collects ops and hits while a card is laid out. */
class Ink(val m: Measure) {
    val ops = ArrayList<Op>()
    val hits = ArrayList<Hit>()
    operator fun plusAssign(o: Op) { ops += o }

    fun width(text: String, face: Face, size: Float, spacing: Float = 0f) = m.width(text, face, size, spacing)

    /**
     * [text] broken into lines no wider than [max]. Newlines are kept. A word
     * longer than a whole line (a link in a reply) is broken between letters,
     * never inside one (a Telugu letter with its vowel sign, an emoji), so no
     * line runs off its card.
     */
    fun wrap(text: String, face: Face, size: Float, max: Float, spacing: Float = 0f): List<String> =
        text.split('\n').flatMap { para ->
            val out = mutableListOf<String>(); var line = ""
            for (whole in para.split(' ').filter { it.isNotEmpty() }) {
                for (word in pieces(whole, face, size, max, spacing)) {
                    val next = if (line.isEmpty()) word else "$line $word"
                    if (line.isEmpty() || width(next, face, size, spacing) <= max) line = next else { out += line; line = word }
                }
            }
            out + line
        }

    /** [word] as it is when it fits on a line, else cut into pieces that do (at least one letter each). */
    private fun pieces(word: String, face: Face, size: Float, max: Float, spacing: Float): List<String> {
        if (max <= 0f || width(word, face, size, spacing) <= max) return listOf(word)
        val out = mutableListOf<String>()
        var piece = ""
        for (g in letters(word)) {
            if (piece.isNotEmpty() && width(piece + g, face, size, spacing) > max) { out += piece; piece = "" }
            piece += g
        }
        if (piece.isNotEmpty()) out += piece
        return out
    }

    /** Writes wrapped [text] from (x, top); returns the y under the last line. */
    fun para(text: String, x: Float, top: Float, max: Float, face: Face, size: Float, color: Int, lineH: Float, spacing: Float = 0f, maxLines: Int = 8): Float {
        var lines = wrap(text, face, size, max, spacing)
        if (lines.size > maxLines) lines = lines.take(maxLines).let { it.dropLast(1) + (it.last().trimEnd('.', ',') + "…") }
        lines.forEachIndexed { i, l -> this += Op.Text(x, top + lineH * i + baseline(size, lineH), l, face, size, color, spacing) }
        return top + lineH * lines.size
    }

    /** The baseline in a line box of [lineH] for text of [size] (cap-centred, close to CSS). */
    fun baseline(size: Float, lineH: Float) = (lineH - size) / 2f + size * 0.82f

    /** A small icon centred at (cx, cy), [s] dp across. */
    fun icon(i: Icon, cx: Float, cy: Float, s: Float, color: Int) {
        val h = s / 2f
        when (i) {
            Icon.ARROW -> {
                this += Op.Line(cx - h, cy, cx + h, cy, color, 1.6f)
                this += Op.Poly(listOf(cx + h * 0.35f, cy - h * 0.55f, cx + h, cy, cx + h * 0.35f, cy + h * 0.55f), stroke = color, width = 1.6f, closed = false)
            }
            Icon.CHECK -> this += Op.Poly(listOf(cx - h, cy, cx - h * 0.3f, cy + h * 0.65f, cx + h, cy - h * 0.6f), stroke = color, width = 1.8f, closed = false)
            Icon.CROSS -> {
                this += Op.Line(cx - h * 0.75f, cy - h * 0.75f, cx + h * 0.75f, cy + h * 0.75f, color, 1.8f)
                this += Op.Line(cx + h * 0.75f, cy - h * 0.75f, cx - h * 0.75f, cy + h * 0.75f, color, 1.8f)
            }
            Icon.BLOCK -> {
                this += Op.Dot(cx, cy, h, stroke = color, width = 1.6f)
                this += Op.Line(cx - h * 0.62f, cy + h * 0.62f, cx + h * 0.62f, cy - h * 0.62f, color, 1.6f)
            }
            Icon.PLAY -> this += Op.Poly(listOf(cx - h * 0.6f, cy - h * 0.8f, cx + h * 0.8f, cy, cx - h * 0.6f, cy + h * 0.8f), fill = color)
            Icon.STOP -> this += Op.Box(cx - h * 0.7f, cy - h * 0.7f, cx + h * 0.7f, cy + h * 0.7f, fill = color)
        }
    }

    fun card(w: Float, h: Float, say: String) = Card(ops.toList(), hits.toList(), w, h, say)
}

/** [s] as the letters a reader sees (grapheme clusters): a vowel sign stays with its letter, an emoji stays whole. */
fun letters(s: String): List<String> {
    val it = java.text.BreakIterator.getCharacterInstance()
    it.setText(s)
    val out = ArrayList<String>()
    var start = it.first(); var end = it.next()
    while (end != java.text.BreakIterator.DONE) { out += s.substring(start, end); start = end; end = it.next() }
    return out
}
