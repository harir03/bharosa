package app.bharosa.core.access

/** The switch Bharosa would press, found by its label (never by a fixed position). */
data class Target(
    /** The node that takes ACTION_CLICK: the label itself or a clickable parent (up to 3 up). */
    val click: Int,
    val label: String,
    val box: Box,
    /** On or off right now; null when the row shows no readable state. */
    val checked: Boolean?,
    val pkg: String,
)

enum class Miss(val readout: String) {
    NOT_FOUND("no switch with that label"),
    AMBIGUOUS("more than one switch with that label"),
    RISKY("its label pays, sends, deletes or signs in"),
    DISABLED("the switch is greyed out"),
    NO_BOX("the switch has no place on screen"),
}

sealed class Found {
    data class Hit(val target: Target) : Found()
    data class Refused(val why: Refusal) : Found()
    data class Missed(val why: Miss) : Found()
}

object Finder {
    private const val MAX_CLIMB = 3

    private val ZERO_WIDTH = Regex("[\\u200B-\\u200F\\u2060\\uFEFF\\u00AD]")
    /** Punctuation that makers add or drop ("Do not disturb." / "Do Not Disturb", "Wi‑Fi" / "Wi-Fi"); letters, marks and digits stay. */
    private val PUNCT = Regex("[\\p{P}\\p{S}&&[^&+]]")

    /**
     * Lower case, one space, Unicode NFKC, no zero-width joiners (Telugu and
     * Hindi labels often differ only in those), no punctuation, "&" as "and".
     */
    internal fun norm(s: String): String {
        val n = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFKC)
        return n.lowercase().replace(ZERO_WIDTH, "").replace("&", " and ").replace(PUNCT, " ").replace(Regex("\\s+"), " ").trim()
    }

    /** Exact label, or the label starting with the wanted words ("Show notifications" in "Show notifications On"). */
    fun labelMatches(label: String, wanted: List<String>): Boolean {
        val l = norm(label)
        if (l.isEmpty()) return false
        return wanted.any { w -> val n = norm(w); n.isNotEmpty() && (l == n || l.startsWith("$n ")) }
    }

    /** The whole label and nothing more: a dialog's "Allow" button, never the "Allow Do Not Disturb" row. */
    fun wholeMatches(label: String, wanted: List<String>): Boolean {
        val l = norm(label)
        return l.isNotEmpty() && wanted.any { norm(it) == l }
    }

    private val STOP = setOf("the", "a", "an", "for", "of", "to", "on", "in", "and", "app", "apps")

    private fun words(s: String) = norm(s).split(' ').filter { it.isNotEmpty() && it !in STOP }.toSet()

    /** Edits to turn [a] into [b], stopping early past [max]. */
    internal fun distance(a: String, b: String, max: Int): Int {
        if (kotlin.math.abs(a.length - b.length) > max) return max + 1
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1); cur[0] = i
            var best = cur[0]
            for (j in 1..b.length) {
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
                best = minOf(best, cur[j])
            }
            if (best > max) return max + 1
            prev = cur
        }
        return prev[b.length]
    }

    /**
     * The guide's second try, only when no label matched exactly: makers word
     * the same switch differently ("Allow notifications" / "Allow notifications
     * from WhatsApp" / "Notifications allowed"), and our Hindi, Telugu and
     * OriginOS labels are guesses. Three ways, each on its own:
     * - every word of the wanted label is in the row's label, in any order
     *   (wanted needs 2+ words, or one word of 6+ letters, and the row at most
     *   4 extra words, so "On" never matches a long sentence);
     * - one or two letters off ("Do not disturbe", a font's ligature), for
     *   labels of 6+ letters (2 off only from 12+);
     * - the row's label sits inside a short wanted label ("Notifications" for
     *   wanted "App notifications"), only when it has 2+ words or 8+ letters.
     * The guide only points, never presses, so it may use these; the tap job never does.
     */
    fun looseMatches(label: String, wanted: List<String>): Boolean {
        val l = norm(label)
        if (l.isEmpty()) return false
        val lw = words(label)
        return wanted.any { w ->
            val n = norm(w)
            val ww = words(w)
            if (n.isEmpty() || ww.isEmpty()) return@any false
            val bigEnough = ww.size >= 2 || n.length >= 6
            val allWords = bigEnough && lw.containsAll(ww) && lw.size - ww.size <= 4
            val max = if (n.length >= 12) 2 else if (n.length >= 6) 1 else 0
            val typo = max > 0 && distance(l, n, max) <= max
            val inside = (lw.size >= 2 || l.length >= 8) && n.contains(l) && n.length - l.length <= 12
            allWords || typo || inside
        }
    }

    /** Clickable node for i: itself or a parent up to 3 levels up. */
    fun clickable(s: Screen, i: Int): Int? {
        var k = i
        repeat(MAX_CLIMB + 1) {
            val n = s.nodes.getOrNull(k) ?: return null
            if (n.clickable) return k
            k = n.parent
            if (k < 0) return null
        }
        return null
    }

    /** On/off of the row: the clickable node, or the first checkable node under it. */
    fun state(s: Screen, click: Int): Boolean? {
        val c = s.nodes[click]
        if (c.checkable) return c.checked
        return s.subtree(click).map { s.nodes[it] }.firstOrNull { it.checkable }?.checked
    }

    /**
     * The guard first, then the label. Two different rows with the label is a
     * miss (never guess); the same row reached twice (text and its switch) is one.
     */
    fun find(s: Screen, wanted: List<String>, allowed: List<String> = emptyList(), loose: Boolean = false,
             pointInPermissionDialog: Boolean = false, whole: Boolean = false): Found {
        Guard.refuse(s, pointInPermissionDialog)?.let { return Found.Refused(it) }
        val exact = s.nodes.indices.filter { s.nodes[it].visible && (if (whole) wholeMatches(s.nodes[it].label, wanted) else labelMatches(s.nodes[it].label, wanted)) }
        val hits = if (exact.isNotEmpty() || !loose || whole) exact
            else s.nodes.indices.filter { s.nodes[it].visible && !s.nodes[it].editable && looseMatches(s.nodes[it].label, wanted) }
        if (hits.isEmpty()) return Found.Missed(Miss.NOT_FOUND)
        val rows = hits.mapNotNull { h -> clickable(s, h)?.let { h to it } }.distinctBy { it.second }
        if (rows.isEmpty()) return Found.Missed(Miss.NOT_FOUND)
        if (rows.size > 1) return Found.Missed(Miss.AMBIGUOUS)
        val (hit, click) = rows.single()
        val node = s.nodes[click]
        val label = s.nodes[hit].label
        val rowLabel = (label + " " + node.label).trim()
        if (Guard.risky(rowLabel) && allowed.none { labelMatches(label, listOf(it)) }) return Found.Missed(Miss.RISKY)
        if (!node.enabled) return Found.Missed(Miss.DISABLED)
        if (node.box.empty) return Found.Missed(Miss.NO_BOX)
        return Found.Hit(Target(click, label, node.box, state(s, click), s.pkg))
    }

    /**
     * The same-page check, for one switch: just before the click,
     * the same app, the same label in the same place, and the same set of
     * labels on screen. Anything else means a pop-up or a new page came in
     * while the elder answered, so the tap is cancelled.
     */
    fun sameScreen(before: Screen, target: Target, now: Screen, wanted: List<String>, allowed: List<String> = emptyList()): Boolean {
        if (now.pkg != before.pkg || now.window != before.window) return false
        val again = find(now, wanted, allowed) as? Found.Hit ?: return false
        if (again.target.box != target.box || again.target.label != target.label) return false
        return labels(before) == labels(now)
    }

    /** Visible labels, ignoring on/off words that change when the switch itself is drawn again. */
    private fun labels(s: Screen): Set<String> =
        s.nodes.filter { it.visible && it.label.isNotBlank() && !it.checkable }.map { norm(it.label) }.toSet()
}
