package app.bharosa.core.flow

/**
 * The typed request box (review should-fix 8). A hardware Enter key, which is
 * what typing through scrcpy on stage sends, reaches the editor-action
 * listener twice, once on key down and once on key up; the second call used
 * to send "" and cancel the request just made. A soft keyboard's Go button
 * comes with no key event.
 */
object TypedInput {
    enum class Key { DOWN, UP }

    /**
     * True when this editor action should send the box. [key] is null for a
     * soft keyboard action (then [imeGo] decides), else the Enter key's phase:
     * only key down sends.
     */
    fun sends(imeGo: Boolean, key: Key?): Boolean = if (key == null) imeGo else key == Key.DOWN

    /** The text to send, or null for a blank box: a blank Go must not cancel a pending yes. */
    fun text(raw: String): String? = raw.trim().takeIf { it.isNotEmpty() }
}
