package app.bharosa.core.voice

/**
 * Telugu text rewritten letter for letter in Devanagari, so the bundled Hindi voice model can read
 * Telugu lines aloud when the APK has no Telugu voice model. The two Unicode blocks follow the same
 * order (U+0C00 and U+0900), so most letters move by a fixed offset; the few that differ are mapped
 * by hand. Short e/o become the long Devanagari vowels, which is how the Hindi reader says them.
 * Text in other scripts passes through unchanged.
 */
object TeluguScript {
    private const val TE_START = 0x0C00
    private const val TE_END = 0x0C7F
    private const val OFFSET = 0x0C00 - 0x0900

    private val special: Map<Int, String> = mapOf(
        0x0C0E to "\u090F", // ఎ short e -> ए
        0x0C12 to "\u0913", // ఒ short o -> ओ
        0x0C46 to "\u0947", // ె -> े
        0x0C4A to "\u094B", // ొ -> ो
        0x0C31 to "\u0930", // ఱ -> र
        0x0C34 to "\u0933", // ఴ -> ळ
        0x0C58 to "\u091A", // ౘ -> च
        0x0C59 to "\u091C", // ౙ -> ज
        0x0C5A to "\u0930", // ౚ -> र
        0x0C55 to "",       // length mark
        0x0C56 to "",       // ai length mark (handled with ె below)
        0x0C04 to "\u0901", // combining candrabindu above
    )

    fun hasTelugu(text: String): Boolean = text.any { it.code in TE_START..TE_END }

    fun toDevanagari(text: String): String {
        if (!hasTelugu(text)) return text
        val sb = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val c = text[i].code
            when {
                c !in TE_START..TE_END -> sb.append(text[i])
                // ె + ౖ (U+0C56) is the decomposed form of ై.
                c == 0x0C46 && i + 1 < text.length && text[i + 1].code == 0x0C56 -> { sb.append('\u0948'); i++ }
                c in 0x0C66..0x0C6F -> sb.append('0' + (c - 0x0C66))
                special.containsKey(c) -> sb.append(special.getValue(c))
                else -> sb.append((c - OFFSET).toChar())
            }
            i++
        }
        return sb.toString()
    }
}
