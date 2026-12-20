package app.bharosa.core.entry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EntryActionsTest {
    // Same values as app/Entry.kt's FROM_* constants.
    private val froms = listOf("widget", "tile", "bubble", "assistant")

    @Test fun everyWayInHasItsOwnAction() {
        val all = froms.map(EntryActions::listen) + Shortcut.entries.map(EntryActions::task)
        assertEquals(all.size, all.toSet().size, "two ways in share an action: $all")
    }

    @Test fun widgetMicAndTileDiffer() {
        assertTrue(EntryActions.listen("widget") != EntryActions.listen("tile"))
    }

    @Test fun shortcutActionsKeepTheirOldNames() {
        // Pinned widgets hold PendingIntents with these actions; renaming them would leave stale taps.
        assertEquals("app.bharosa.TASK.torch", EntryActions.task(Shortcut.TORCH))
    }

    @Test fun noActionIsOneAndroidReadsAsSomethingElse() {
        val android = setOf("android.intent.action.SEND", "android.intent.action.ASSIST", "android.intent.action.VOICE_COMMAND", "android.intent.action.MAIN")
        for (a in froms.map(EntryActions::listen) + Shortcut.entries.map(EntryActions::task)) assertTrue(a !in android && a.startsWith("app.bharosa."))
    }
}
