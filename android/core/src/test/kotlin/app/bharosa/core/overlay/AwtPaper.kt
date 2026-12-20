package app.bharosa.core.overlay

import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.font.FontRenderContext
import java.awt.font.TextAttribute
import java.awt.font.TextLayout
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.io.File

/**
 * Paints the overlay cards on a Java picture, for the preview PNGs and for
 * layout tests: the same ops the phone paints (app/access/PaperPaint), with
 * the same bundled fonts (app/src/compose/res/font). Test-only.
 */
class AwtPaper(fontDir: File?) : Measure {
    private val frc = FontRenderContext(null, true, true)
    private val fonts: Map<app.bharosa.core.overlay.Face, Font> = app.bharosa.core.overlay.Face.entries.associateWith { f ->
        val file = fontDir?.let { File(it, f.file + ".ttf") }
        if (file != null && file.isFile) Font.createFont(Font.TRUETYPE_FONT, file)
        else Font(if (f == app.bharosa.core.overlay.Face.MONO) Font.MONOSPACED else Font.SANS_SERIF, if (f == app.bharosa.core.overlay.Face.BODY) Font.PLAIN else Font.BOLD, 12)
    }
    /** The phone falls back to its own fonts for Hindi and Telugu; the previews use Noto when the machine has it. */
    private val indic: Map<Char.() -> Boolean, Font> = listOfNotNull(
        indicFont("NotoSansDevanagari.ttf")?.let<Font, Pair<Char.() -> Boolean, Font>> { f -> { c: Char -> c in '\u0900'..'\u097F' } to f },
        indicFont("NotoSansTelugu.ttf")?.let<Font, Pair<Char.() -> Boolean, Font>> { f -> { c: Char -> c in '\u0C00'..'\u0C7F' } to f },
    ).toMap()

    private fun indicFont(name: String): Font? = listOf(System.getProperty("user.home") + "/.local/share/fonts", "/usr/share/fonts/truetype/noto")
        .map { File(it, name) }.firstOrNull { it.isFile }?.let { Font.createFont(Font.TRUETYPE_FONT, it) }

    private fun styled(text: String, f: app.bharosa.core.overlay.Face, size: Float, spacing: Float): java.text.AttributedString {
        val base = font(f, size, spacing)
        val a = java.text.AttributedString(text)
        a.addAttribute(TextAttribute.FONT, base)
        var i = 0
        while (i < text.length) {
            val pick = indic.entries.firstOrNull { it.key(text[i]) }
            if (pick == null) { i++; continue }
            var j = i
            // Joiners, marks and spaces inside an Indic run stay with it.
            while (j < text.length && (pick.key(text[j]) || text[j] == ' ' && j + 1 < text.length && pick.key(text[j + 1]) || text[j] == '\u200C' || text[j] == '\u200D')) j++
            val w = if (f == app.bharosa.core.overlay.Face.BODY) TextAttribute.WEIGHT_REGULAR else TextAttribute.WEIGHT_BOLD
            a.addAttribute(TextAttribute.FONT, pick.value.deriveFont(mapOf(TextAttribute.SIZE to size, TextAttribute.WEIGHT to w)), i, j)
            i = j
        }
        return a
    }

    val bundled: Boolean = fontDir != null && app.bharosa.core.overlay.Face.entries.all { File(fontDir, it.file + ".ttf").isFile }

    private fun font(f: app.bharosa.core.overlay.Face, size: Float, spacing: Float): Font =
        fonts.getValue(f).deriveFont(size).let { if (spacing != 0f) it.deriveFont(mapOf(TextAttribute.TRACKING to spacing)) else it }

    override fun width(text: String, face: app.bharosa.core.overlay.Face, size: Float, spacing: Float): Float =
        if (text.isEmpty()) 0f else TextLayout(styled(text, face, size, spacing).iterator, frc).advance

    private fun col(c: Int) = Color(c, true)

    fun paint(g: Graphics2D, ops: List<Op>) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        for (o in ops) when (o) {
            is Op.Box -> {
                val r = Rectangle2D.Float(o.l, o.t, o.r - o.l, o.b - o.t)
                if (o.shadow) for (i in 1..6) {
                    g.color = Color(0, 0, 0, 10)
                    g.fill(Rectangle2D.Float(o.l - i + 1f, o.t + i * 0.8f, o.r - o.l + 2 * i - 2f, o.b - o.t + i * 0.6f))
                }
                o.fill?.let { g.color = col(it); g.fill(r) }
                o.stroke?.let {
                    g.color = col(it)
                    g.stroke = if (o.dashed) BasicStroke(o.width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, floatArrayOf(6f, 4f), 0f) else BasicStroke(o.width)
                    g.draw(r)
                }
            }
            is Op.Line -> { g.color = col(o.color); g.stroke = BasicStroke(o.width, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER); g.draw(Line2D.Float(o.x1, o.y1, o.x2, o.y2)) }
            is Op.Dot -> {
                val e = Ellipse2D.Float(o.cx - o.r, o.cy - o.r, 2 * o.r, 2 * o.r)
                o.fill?.let { g.color = col(it); g.fill(e) }
                o.stroke?.let { g.color = col(it); g.stroke = BasicStroke(o.width); g.draw(e) }
            }
            is Op.Poly -> {
                val p = Path2D.Float()
                p.moveTo(o.pts[0], o.pts[1])
                var i = 2
                while (i + 1 < o.pts.size) { p.lineTo(o.pts[i], o.pts[i + 1]); i += 2 }
                if (o.closed) p.closePath()
                o.fill?.let { g.color = col(it); g.fill(p) }
                o.stroke?.let { g.color = col(it); g.stroke = BasicStroke(o.width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND); g.draw(p) }
            }
            is Op.Text -> { g.color = col(o.color); if (o.text.isNotEmpty()) TextLayout(styled(o.text, o.face, o.size, o.spacing).iterator, g.fontRenderContext).draw(g, o.x, o.y) }
            is Op.Grid -> {
                g.color = col(o.color)
                var y = o.t + o.step / 2f
                while (y < o.b) { var x = o.l + o.step / 2f; while (x < o.r) { g.fill(Ellipse2D.Float(x - o.dot, y - o.dot, 2 * o.dot, 2 * o.dot)); x += o.step }; y += o.step }
            }
        }
    }
}
