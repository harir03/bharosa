package app.bharosa.core.access

/**
 * The marks drawn over another app (boxes, arrows, caption bubbles): the
 * latest caption stays until cleared, an older caption expires a moment
 * after a newer one arrives (so the eye follows the new one), a caption that
 * overlaps a new one goes at once, and strokes (boxes, arrows) stay until
 * cleared. Pure; app/access/Overlay draws what [items] holds.
 */
class InkMarks<T>(
    private val supersededMs: Long = DEFAULT_SUPERSEDED_MS,
    private val maxCaptions: Int = DEFAULT_MAX_CAPTIONS,
    private val maxMarks: Int = DEFAULT_MAX_MARKS,
) {
    private fun Box.intersects(o: Box) = left < o.right && o.left < right && top < o.bottom && o.top < bottom

    private data class Entry<T>(val value: T, val box: Box?, var expiresAt: Long)

    private val entries = ArrayDeque<Entry<T>>()

    val size get() = entries.size

    fun items(): List<T> = entries.map { it.value }

    fun clear(): Boolean {
        if (entries.isEmpty()) return false
        entries.clear()
        return true
    }

    /** Drops expired marks; true when something went (redraw). */
    fun prune(now: Long): Boolean = entries.removeAll { it.expiresAt <= now }

    /** When the next mark expires, or null when none will by itself. */
    fun nextExpiry(): Long? = entries.minOfOrNull { it.expiresAt }?.takeIf { it != Long.MAX_VALUE }

    fun addStroke(value: T, now: Long) {
        prune(now)
        trimTotal()
        entries.addLast(Entry(value, null, Long.MAX_VALUE))
    }

    /** A caption at [box] (its place on screen). */
    fun addCaption(value: T, box: Box, now: Long) {
        prune(now)
        entries.removeAll { it.box != null && it.box.intersects(box) }
        val limit = now + supersededMs
        for (entry in entries) {
            if (entry.box != null && entry.expiresAt > limit) entry.expiresAt = limit
        }
        while (entries.count { it.box != null } >= maxCaptions) {
            val oldest = entries.indexOfFirst { it.box != null }
            if (oldest >= 0) entries.removeAt(oldest) else break
        }
        trimTotal()
        entries.addLast(Entry(value, box, Long.MAX_VALUE))
    }

    private fun trimTotal() {
        while (entries.size >= maxMarks) entries.removeFirst()
    }

    companion object {
        const val DEFAULT_SUPERSEDED_MS = 2_500L
        const val DEFAULT_MAX_CAPTIONS = 2
        const val DEFAULT_MAX_MARKS = 64
    }
}
