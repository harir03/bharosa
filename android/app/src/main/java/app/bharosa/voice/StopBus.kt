package app.bharosa.voice

import android.os.Handler
import android.os.Looper
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Stop anywhere (built 20 Dec on Hari's ask): one app-wide switch. Whatever
 * is running registers how to stop itself (the screen's speech, mic and yes
 * question, a task in another app, the guide, the screen tour, reading aloud,
 * messages read aloud), and [stop] stops all of them at once, on the main
 * thread. The spoken "stop" (core/voice/StopWords) and any Stop button call it.
 *
 * Stopping never changes anything on the phone; a change already made stays
 * and Undo still puts it back.
 *
 * Phone-only, untested.
 */
object StopBus {
    private class Entry(val name: String, val stop: (String) -> Unit)

    private val entries = CopyOnWriteArrayList<Entry>()
    private val main = Handler(Looper.getMainLooper())

    /** Adds a stopper; returns the call that removes it again (in onDestroy). */
    fun register(name: String, stop: (source: String) -> Unit): () -> Unit {
        val e = Entry(name, stop)
        entries += e
        return { entries.remove(e) }
    }

    /** Stops everything. [source]: "voice", "button", "mic" (for the log). Returns the names stopped. */
    fun stop(source: String): List<String> {
        if (Looper.myLooper() != Looper.getMainLooper()) { main.post { stop(source) }; return emptyList() }
        val names = mutableListOf<String>()
        for (e in entries) {
            try { e.stop(source); names += e.name } catch (_: RuntimeException) { }
        }
        return names
    }
}
