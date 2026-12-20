package app.bharosa.trusted

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import app.bharosa.core.check.MediaKind
import app.bharosa.core.check.RecordingCheck
import app.bharosa.core.trusted.AskFiles
import java.io.File
import java.io.RandomAccessFile

/**
 * A voice note, call recording or video shared to Bharosa (Hari, 20 Dec). Read
 * once, off the main thread: copied into Bharosa's private cache (up to
 * RecordingCheck.MAX_SEND_BYTES) so it can be attached for a trusted person
 * later, its first and last half megabyte searched for AI labels, and any words
 * that came with it scam-checked (core RecordingCheck). The copy goes after half
 * an hour (AskFileProvider.cleanup). Only another app's content:// address is
 * ever opened (core SharedUri; the callers check it). Phone-only, untested.
 */
object SharedMedia {
    class Read(
        val kind: MediaKind,
        val mime: String,
        val result: RecordingCheck.Result,
        /** The copy to attach, or null (too big, not a recording, unreadable). */
        val file: File?,
        val atMillis: Long = System.currentTimeMillis(),
    )

    /** Null when the address can't be opened at all. Blocking: call off the main thread. */
    fun read(ctx: Context, uri: Uri, mime: String, kind: MediaKind, caption: String?): Read? {
        val r = ctx.contentResolver
        val declared = try {
            r.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else -1L } ?: -1L
        } catch (_: RuntimeException) { -1L }
        val tooBig = declared > RecordingCheck.MAX_SEND_BYTES
        val head = java.io.ByteArrayOutputStream()
        var copy: File? = if (tooBig) null else AskFileProvider.newFile(ctx, AskFiles.Kind.RECORDING, mime)
        var total = 0L
        var whole = false
        try {
            val input = r.openInputStream(uri) ?: run { copy?.delete(); return null }
            input.use { ins ->
                val out = copy?.outputStream()
                try {
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = ins.read(buf)
                        if (n < 0) { whole = true; break }
                        if (head.size() < RecordingCheck.SCAN_BYTES) head.write(buf, 0, minOf(n, RecordingCheck.SCAN_BYTES - head.size()))
                        total += n
                        if (out != null) {
                            if (total > RecordingCheck.MAX_SEND_BYTES) { out.close(); copy?.delete(); copy = null; break }
                            out.write(buf, 0, n)
                        } else if (head.size() >= RecordingCheck.SCAN_BYTES) break   // too big: the start is enough for labels
                    }
                } finally { try { out?.close() } catch (_: Exception) { } }
            }
        } catch (_: Exception) {
            copy?.delete()
            return null
        }
        val size = if (whole) total else maxOf(declared, if (copy == null && !tooBig) RecordingCheck.MAX_SEND_BYTES + 1 else -1L)
        val tail = copy?.let { tail(it) } ?: ByteArray(0)
        val f = copy
        val result = RecordingCheck.check(kind, caption, head.toByteArray(), tail, size, readWhole = whole && f != null)
        // Only a whole recording within the limit is kept to attach; anything else goes now.
        val keep = f?.takeIf { result.attachable } ?: run { f?.delete(); null }
        return Read(kind, mime, result, keep)
    }

    private fun tail(f: File): ByteArray = try {
        RandomAccessFile(f, "r").use { raf ->
            val len = raf.length()
            if (len <= RecordingCheck.SCAN_BYTES) ByteArray(0)
            else ByteArray(RecordingCheck.SCAN_BYTES).also { raf.seek(len - it.size); raf.readFully(it) }
        }
    } catch (_: Exception) { ByteArray(0) }
}
