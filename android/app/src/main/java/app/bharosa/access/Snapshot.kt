package app.bharosa.access

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.graphics.Rect
import android.os.PowerManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import app.bharosa.core.access.Box
import app.bharosa.core.access.Node
import app.bharosa.core.access.Screen
import app.bharosa.core.access.WindowKind
import app.bharosa.service

/** A Screen for the core tap rules, plus the live nodes so a Target index can be pressed. */
class Snap(val screen: Screen, val infos: List<AccessibilityNodeInfo>)

/**
 * Copies the active window into core's Screen (breadth first, at most
 * MAX_NODES). Locked phone and screen off come from KeyguardManager and
 * PowerManager, so Guard can refuse before any label is read.
 *
 * Phone-only, untested: node trees differ between Android builds (OriginOS
 * included). Compiles in :appcheck; the rules it feeds are tested in :core.
 */
object Snapshot {
    private const val MAX_NODES = 600

    fun take(svc: AccessibilityService): Snap? {
        val root = svc.rootInActiveWindow ?: return null
        val locked = svc.service<KeyguardManager>().isKeyguardLocked
        val on = svc.service<PowerManager>().isInteractive
        val active = try { svc.windows.firstOrNull { it.isActive } } catch (_: SecurityException) { null }
        val kind = when (active?.type) {
            AccessibilityWindowInfo.TYPE_APPLICATION -> WindowKind.APP
            AccessibilityWindowInfo.TYPE_SYSTEM -> WindowKind.SYSTEM
            else -> WindowKind.OTHER // unknown window: Guard refuses
        }
        val nodes = ArrayList<Node>()
        val infos = ArrayList<AccessibilityNodeInfo>()
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.add(root to -1)
        val r = Rect()
        while (queue.isNotEmpty() && nodes.size < MAX_NODES) {
            val (n, parent) = queue.removeFirst()
            n.getBoundsInScreen(r)
            val me = nodes.size
            nodes += Node(
                text = n.text?.toString() ?: "",
                desc = n.contentDescription?.toString() ?: "",
                viewId = n.viewIdResourceName ?: "",
                className = n.className?.toString() ?: "",
                clickable = n.isClickable,
                enabled = n.isEnabled,
                visible = n.isVisibleToUser,
                checkable = n.isCheckable,
                checked = n.isChecked,
                password = n.isPassword,
                inputType = n.inputType,
                editable = n.isEditable,
                box = Box(r.left, r.top, r.right, r.bottom),
                parent = parent,
                scrollable = n.isScrollable,
                hint = n.hintText?.toString() ?: "",
                selected = n.isSelected,
            )
            infos += n
            for (i in 0 until n.childCount) n.getChild(i)?.let { queue.add(it to me) }
        }
        val pkg = root.packageName?.toString() ?: ""
        return Snap(Screen(pkg, kind, locked, on, nodes), infos)
    }
}
