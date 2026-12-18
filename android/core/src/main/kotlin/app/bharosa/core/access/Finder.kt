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

    private fun norm(s: String) = s.lowercase().replace(Regex("\\s+"), " ").trim()

    /** Exact label, or the label starting with the wanted words ("Show notifications" in "Show notifications On"). */
    fun labelMatches(label: String, wanted: List<String>): Boolean {
        val l = norm(label)
        if (l.isEmpty()) return false
        return wanted.any { w -> val n = norm(w); n.isNotEmpty() && (l == n || l.startsWith("$n ") || l.startsWith("$n,")) }
    }

    /** Clickable node for i: itself or a parent up to 3 levels up (reference app B's Frame.add climbs the same way). */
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
    fun find(s: Screen, wanted: List<String>, allowed: List<String> = emptyList()): Found {
        Guard.refuse(s)?.let { return Found.Refused(it) }
        val hits = s.nodes.indices.filter { s.nodes[it].visible && labelMatches(s.nodes[it].label, wanted) }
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
     * reference app B's sameDecisionPage, for one switch: just before the click,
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
