package app.bharosa.core.access

/**
 * A flat copy of what the accessibility service sees on screen, so the tap
 * rules can be tested on a plain JVM. The app turns AccessibilityNodeInfo
 * into this (app/access/Snapshot.kt); nothing here touches Android.
 *
 * Patterns borrowed (not code) from the reference apps in docs/REFERENCES.md:
 * reference app B's Pilot.java (read back, confirm, same-screen check,
 * risky and private word lists) and reference app A's AgentWindows.kt (never act on
 * a locked phone, in permission dialogs or in password fields).
 */
data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val empty get() = right <= left || bottom <= top
    val centerX get() = (left + right) / 2
    val centerY get() = (top + bottom) / 2
}

data class Node(
    val text: String = "",
    val desc: String = "",
    val viewId: String = "",
    val className: String = "",
    val clickable: Boolean = false,
    val enabled: Boolean = true,
    val visible: Boolean = true,
    val checkable: Boolean = false,
    val checked: Boolean = false,
    val password: Boolean = false,
    /** android.text.InputType of an editable field, 0 otherwise. */
    val inputType: Int = 0,
    val editable: Boolean = false,
    val box: Box = Box(0, 0, 0, 0),
    /** Index of the parent in Screen.nodes, -1 for the root. */
    val parent: Int = -1,
) {
    /** What a person would hear or read for this node. */
    val label: String get() = listOf(text, desc).filter { it.isNotBlank() }.joinToString(" ").trim()
}

enum class WindowKind { APP, SYSTEM, OTHER }

data class Screen(
    val pkg: String,
    val window: WindowKind,
    val locked: Boolean,
    val screenOn: Boolean,
    val nodes: List<Node>,
) {
    fun parentOf(i: Int): Int = nodes.getOrNull(i)?.parent ?: -1

    /** Indexes of i's children (scan; screens are a few hundred nodes at most). */
    fun childrenOf(i: Int): List<Int> = nodes.indices.filter { nodes[it].parent == i }

    /** i and everything under it. */
    fun subtree(i: Int): List<Int> {
        val out = mutableListOf(i)
        var k = 0
        while (k < out.size) { out += childrenOf(out[k]); k++ }
        return out
    }
}
