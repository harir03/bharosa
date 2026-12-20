package app.bharosa.access

import android.os.Bundle
import android.text.InputType
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Puts text into one field on screen, the way a person typing would: focus
 * it, replace what is selected (or everything, in an empty search box) and,
 * for a search box, press the keyboard's search key. Never a password or
 * PIN field, never the clipboard, and never a retry of an edit that may
 * have half-worked.
 */
internal object FieldWriter {
    /** Password, visible password, web password and number password fields. */
    fun sensitive(type: Int) = when (type and (InputType.TYPE_MASK_CLASS or InputType.TYPE_MASK_VARIATION)) {
        0x81, 0x91, 0xe1, 0x12 -> true
        else -> false
    }

    /** Writes [text] into [node]. [submit] presses the keyboard's action (search, go) after it. */
    fun write(node: AccessibilityNodeInfo, text: String, submit: Boolean): Boolean {
        if (text.isEmpty() || text.length > 500) return false
        if (!node.refresh() || !node.isEnabled || !node.isEditable || node.isPassword || sensitive(node.inputType)) return false
        if (!node.isFocused) node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        if (!node.isFocused) node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        val existing = if (node.isShowingHintText) "" else node.text?.toString().orEmpty()
        val start = minOf(node.textSelectionStart, node.textSelectionEnd)
        val end = maxOf(node.textSelectionStart, node.textSelectionEnd)
        // Replace the selection when there is one; an unknown selection replaces the whole box.
        val result = if (start in 0..existing.length && end in start..existing.length && end > start)
            existing.replaceRange(start, end, text) else text
        val ok = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, result)
        })
        if (!ok) return false
        node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, Bundle().apply {
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, result.length)
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, result.length)
        })
        // ACTION_IME_ENTER is API 30; on Android 10 (minSdk 29) the field is filled and the person presses search.
        if (submit && android.os.Build.VERSION.SDK_INT >= 30)
            node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
        return true
    }
}
