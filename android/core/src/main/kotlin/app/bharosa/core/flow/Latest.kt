package app.bharosa.core.flow

import java.util.concurrent.atomic.AtomicLong

/**
 * Keeps only the answer to the newest ask when asks run on their own threads
 * and may finish out of order (review O9: two "What I did today" refreshes,
 * the older finishing last, put the older list back on screen).
 *
 * Call [ask] when the work starts and keep its ticket; when the result
 * arrives, show it only if [isLatest] says that ticket is still the newest.
 */
class Latest {
    private val n = AtomicLong()

    /** A new ticket; every earlier ticket stops being the latest. */
    fun ask(): Long = n.incrementAndGet()

    fun isLatest(ticket: Long): Boolean = n.get() == ticket
}
