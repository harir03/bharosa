package app.bharosa.access

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.os.PowerManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import app.bharosa.core.access.Guard
import app.bharosa.service

/**
 * Where the step runner may act at all, checked before every read and
 * every press: the phone unlocked and its screen on, the focused window on
 * the main display, an ordinary app window (or the notification shade and
 * quick settings), never the permission dialog or the package installer,
 * never Bharosa itself, and never with a password field focused.
 */
internal object WindowRules {
    private val PANEL_IDS = listOf("notification_stack_scroller", "qs_panel", "quick_settings_panel", "volume_panel_expand_view_contents")

    fun allowedNow(svc: AccessibilityService): Boolean {
        if (svc.service<KeyguardManager>().isKeyguardLocked || !svc.service<PowerManager>().isInteractive) return false
        val focused = try { svc.windows.firstOrNull { it.isFocused } } catch (_: SecurityException) { null } ?: return false
        if (focused.displayId != 0) return false
        val root = focused.root ?: return false
        val pkg = root.packageName?.toString() ?: return false
        if (pkg == svc.packageName || !allowed(focused.type, pkg, root)) return false
        val field = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        return field == null || !(field.isPassword || FieldWriter.sensitive(field.inputType))
    }

    fun allowed(type: Int, pkg: String, root: AccessibilityNodeInfo?): Boolean {
        if (type != AccessibilityWindowInfo.TYPE_APPLICATION && type != AccessibilityWindowInfo.TYPE_SYSTEM) return false
        return when (pkg) {
            "com.android.systemui" -> root?.isPanel() == true
            in Guard.BLOCKED_PACKAGES -> false
            else -> type == AccessibilityWindowInfo.TYPE_APPLICATION
        }
    }

    /** The shade, quick settings or the volume panel, found by their view ids near the top of the tree. */
    private fun AccessibilityNodeInfo.isPanel(): Boolean {
        if (PANEL_IDS.any { findAccessibilityNodeInfosByViewId("com.android.systemui:id/$it").isNotEmpty() }) return true
        val pending = ArrayDeque<AccessibilityNodeInfo>()
        pending.add(this)
        var remaining = 24
        while (pending.isNotEmpty()) {
            val node = pending.removeFirst()
            if (node.viewIdResourceName == "com.android.systemui:id/VolumePanel") return true
            for (i in 0 until minOf(node.childCount, remaining)) { remaining--; node.getChild(i)?.let(pending::addLast) }
        }
        return false
    }
}
