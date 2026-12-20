package app.bharosa

import app.bharosa.core.entry.Shortcut
import app.bharosa.ui2.app.EntryIntents
import app.bharosa.ui2.app.EntryRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Review O7: the widget's mic and the tile's PendingIntents must not be one PendingIntent. */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [35])
class EntryListenActionTest {
    private val ctx get() = RuntimeEnvironment.getApplication()

    @Test fun widgetMicAndTileAreNotEqualByFilterEquals() {
        val widget = Entry.listen(ctx, Entry.FROM_WIDGET)
        val tile = Entry.listen(ctx, Entry.FROM_TILE)
        assertFalse(widget.filterEquals(tile))
        assertFalse(widget.filterEquals(Entry.task(ctx, Shortcut.TORCH)))
    }

    @Test fun theActionDoesNotChangeWhatTheScreenReads() {
        assertEquals(EntryRequest.Listen(Entry.FROM_WIDGET), EntryIntents.parse(Entry.listen(ctx, Entry.FROM_WIDGET)))
        assertEquals(EntryRequest.Listen(Entry.FROM_TILE), EntryIntents.parse(Entry.listen(ctx, Entry.FROM_TILE)))
        assertEquals(EntryRequest.Task(Shortcut.SCAM, Entry.FROM_WIDGET), EntryIntents.parse(Entry.task(ctx, Shortcut.SCAM)))
    }
}
