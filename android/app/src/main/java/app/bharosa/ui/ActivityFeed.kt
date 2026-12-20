package app.bharosa.ui

import android.os.Handler
import android.os.Looper
import app.bharosa.Lang
import app.bharosa.Recipes
import app.bharosa.core.RecipeId
import app.bharosa.core.flow.ActivityLog
import app.bharosa.core.flow.Latest
import app.bharosa.core.flow.Words
import java.io.File
import java.io.RandomAccessFile
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * "What I did today" for a screen to show (core [ActivityLog]): today's
 * entries from files/steps.jsonl, each with its words in the chosen language,
 * and Undo through the flow's own undo (the same as the Undo button, so a
 * change more than 30 minutes old still asks a yes first).
 *
 * Phone-only, untested.
 */
class ActivityFeed(
    private val file: File,
    /** Flow.canUndo. */
    private val canUndo: () -> Boolean,
    /** Flow.undo("list"). */
    private val undo: () -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    /** Review O9: each load runs on its own thread; only the newest one's rows reach the screen. */
    private val latest = Latest()

    /** One row for a screen. */
    data class Row(val entry: ActivityLog.Entry, val line: String, val approval: String, val canUndo: Boolean, val canOpen: Boolean)

    /**
     * Reads the log off the main thread and calls [then] on it with today's rows, newest first.
     * A load that finishes after a newer one was asked for is dropped (core [Latest]).
     */
    fun load(lang: Lang, then: (List<Row>) -> Unit) {
        val ticket = latest.ask()
        Thread {
            val rows = try { rows(lang, System.currentTimeMillis()) } catch (_: Exception) { emptyList() }
            main.post { if (latest.isLatest(ticket)) then(rows) }
        }.start()
    }

    /** Today's rows (reads the file: call off the main thread). */
    fun rows(lang: Lang, now: Long, zone: ZoneId = ZoneId.systemDefault()): List<Row> {
        val entries = ActivityLog.today(ActivityLog.parse(tail().asSequence()), now, zone)
        val clock = DateTimeFormatter.ofPattern("h:mm a", Locale.forLanguageTag(lang.tag))
        val newestUndo = entries.firstOrNull { it.undoOpen(now) }
        return entries.map { e ->
            val time = clock.format(Instant.ofEpochMilli(e.atMillis).atZone(zone))
            Row(e, ActivityLog.say(e, label(e), time).get(lang.tag), ActivityLog.approvalWords(e.approval).get(lang.tag),
                canUndo = e === newestUndo || (newestUndo != null && e.undoOpen(now) && e.heard == newestUndo.heard),
                canOpen = e.kind == ActivityLog.Kind.OPENED && e.recipe != null)
        }
    }

    /** Undo for a row: only while its window is open and the flow still holds that change. False when it can't. */
    fun undo(row: Row, now: Long = System.currentTimeMillis()): Boolean {
        if (!row.canUndo || !row.entry.undoOpen(now) || !canUndo()) return false
        undo()
        return true
    }

    /** The recipe of an "opened a page" row, to run again (it asks a yes before opening the page). */
    fun openTarget(row: Row): RecipeId? = row.entry.recipe?.takeIf { row.canOpen }?.let { runCatching { RecipeId.valueOf(it) }.getOrNull() }

    private fun label(e: ActivityLog.Entry): Words? {
        val id = e.recipe?.let { runCatching { RecipeId.valueOf(it) }.getOrNull() } ?: return null
        return Recipes.labels[id]?.let { Words(it.en, it.hi, it.te) }
    }

    /** The last [MAX_BYTES] of the log, whole lines only: today's lines are at the end. */
    private fun tail(): List<String> {
        if (!file.isFile) return emptyList()
        RandomAccessFile(file, "r").use { f ->
            val len = f.length()
            val start = (len - MAX_BYTES).coerceAtLeast(0)
            f.seek(start)
            val buf = ByteArray((len - start).toInt())
            f.readFully(buf)
            val lines = String(buf, Charsets.UTF_8).split('\n')
            return if (start > 0) lines.drop(1) else lines
        }
    }

    private companion object { const val MAX_BYTES = 2L * 1024 * 1024 }
}
