package app.bharosa.core.drive

import app.bharosa.core.access.Guard
import app.bharosa.core.access.Screen

/**
 * One screen of another app, written out as numbered lines for the model:
 * "3 • Search" is something Bharosa may tap, "- Chats" is only text. A
 * button that pays, sends, deletes, installs or signs in (Guard.risky) never
 * gets a number, so neither the model nor the person can make Bharosa tap
 * it: those last steps stay with the person. A password field or a screen
 * showing an OTP, PIN or card number marks the page private, and the whole
 * task stops there.
 *
 * Long numbers (7 digits or more: phone, account, order numbers) are
 * written as [number], so they never reach the model.
 */
class StepPage private constructor(
    val text: String,
    /** Number shown to the model → index of the clickable node in Screen.nodes. */
    val targets: Map<String, Int>,
    /** The search box, when the page has one. */
    val searchField: Int?,
    /** The first scrollable list. */
    val scroll: Int?,
    val private: Boolean,
) {
    companion object {
        const val MAX_NODES = 450
        const val MAX_CHARS = 5800
        const val MAX_LABEL = 95
        private val SEARCH_WORDS = listOf("search", "खोज", "सर्च", "వెతుకు", "సెర్చ్")

        fun clean(c: String): String = c.replace(Regex("[\\p{Cntrl}•]"), " ").replace(Regex("\\d{7,}"), "[number]").trim()

        private fun brief(s: String, n: Int) = if (s.length > n) s.substring(0, n) else s

        fun of(s: Screen): StepPage {
            val out = StringBuilder()
            val targets = LinkedHashMap<String, Int>()
            val numberOf = HashMap<Int, String>()
            var field: Int? = null
            var scroll: Int? = null
            var private = false
            for ((i, n) in s.nodes.withIndex()) {
                if (i >= MAX_NODES || out.length > MAX_CHARS) break
                if (n.password || (n.editable && Guard.sensitiveInput(n.inputType))) { private = true; break }
                if (!n.visible) continue
                var v = brief(clean(n.text) + " " + clean(n.desc), MAX_LABEL).trim()
                if (Guard.private(v)) { private = true; break }
                if (n.enabled && n.editable && field == null &&
                    SEARCH_WORDS.any { w -> v.lowercase().contains(w) || n.viewId.lowercase().contains(w) || n.hint.lowercase().contains(w) }) field = i
                if (n.scrollable && scroll == null) scroll = i
                if (v.isEmpty()) continue
                if (n.selected || (n.checkable && n.checked)) v += " [on]"
                var click: Int? = i
                var k = 0
                while (click != null && click >= 0 && !s.nodes[click].clickable && k < 3) { click = s.nodes[click].parent.takeIf { it >= 0 }; k++ }
                val c = click?.let { s.nodes.getOrNull(it) }
                if (c != null && c.clickable && c.enabled && c.visible && !Guard.risky(v) && !Guard.risky(c.label)) {
                    val id = numberOf.getOrPut(click!!) { (targets.size + 1).toString().also { targets[it] = click } }
                    out.append(id).append(" • ")
                } else out.append("- ")
                out.append(v).append('\n')
            }
            return StepPage(out.toString(), targets, field, scroll, private)
        }

        private val CLOCK = Regex("(?i)\\b[0-9]{1,2}:[0-9]{2}(:[0-9]{2})?\\s*(am|pm)?")

        /**
         * The page the person said yes on is still the page on screen. A
         * clock or a timer ticking does not count as a change; anything else does.
         */
        fun samePage(now: StepPage?, then: String): Boolean =
            now != null && !now.private && (now.text == then || now.text.replace(CLOCK, "#") == then.replace(CLOCK, "#"))
    }
}
