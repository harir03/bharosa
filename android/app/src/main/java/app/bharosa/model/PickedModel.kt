package app.bharosa.model

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import app.bharosa.core.model.GemmaPrompt
import app.bharosa.core.model.ModelFile
import java.io.File

/**
 * The Gemma model file on this phone. Bharosa has no INTERNET permission, so
 * the person downloads the .litertlm file in their browser ([browserIntent],
 * the model's Hugging Face page) and picks it with the system file picker
 * ([pickIntent], ACTION_OPEN_DOCUMENT: no storage permission). The grant is
 * kept across restarts (takePersistableUriPermission) and the engines read
 * the file through a file descriptor, so the multi-GB file is never copied.
 * The older way still works: a file pushed with adb to [pushed].
 */
class PickedModel(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("model", Context.MODE_PRIVATE)

    /** adb push gemma-4-E2B-it.litertlm /sdcard/Android/data/app.bharosa/files/models/ */
    val pushed: File get() = File(ctx.getExternalFilesDir(null), "models/" + GemmaPrompt.FILE)

    val uri: Uri? get() = prefs.getString("uri", null)?.let(Uri::parse)
    val name: String? get() = prefs.getString("name", null)
    /** Something to load: a picked file or an adb-pushed one. */
    val there: Boolean get() = uri != null || pushed.isFile

    fun browserIntent(): Intent = Intent(Intent.ACTION_VIEW, Uri.parse(ModelFile.PAGE)).addCategory(Intent.CATEGORY_BROWSABLE)

    fun pickIntent(): Intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        .addCategory(Intent.CATEGORY_OPENABLE)
        .setType("*/*")   // .litertlm has no MIME type of its own
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)

    /** The picker's answer: checks the name and size, keeps the grant and remembers the file. */
    fun accept(picked: Uri): ModelFile.Verdict {
        var name: String? = null; var size: Long? = null
        runCatching {
            ctx.contentResolver.query(picked, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    name = c.getString(0)
                    if (!c.isNull(1)) size = c.getLong(1)
                }
            }
        }
        val verdict = ModelFile.check(name, size)
        if (verdict != ModelFile.Verdict.OK) return verdict
        val old = uri
        runCatching { ctx.contentResolver.takePersistableUriPermission(picked, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        if (old != null && old != picked) runCatching { ctx.contentResolver.releasePersistableUriPermission(old, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        prefs.edit().putString("uri", picked.toString()).putString("name", name).remove("skip").remove("trying").apply()
        return verdict
    }

    /**
     * Crash guard for the native engine: a backend that took the whole app
     * down while starting (a native crash can't be caught) is written down
     * before it is tried and skipped on the next start, so Bharosa does not
     * crash on every open. Picking the file again clears the list.
     */
    fun skipped(): Set<String> {
        val crashed = prefs.getString("trying", null)
        val skip = prefs.getStringSet("skip", emptySet()).orEmpty()
        if (crashed == null) return skip
        val now = skip + crashed
        prefs.edit().putStringSet("skip", now).remove("trying").commit()
        return now
    }
    fun trying(key: String?) { prefs.edit().apply { if (key == null) remove("trying") else putString("trying", key) }.commit() }

    /** A new read-only descriptor of the picked file, or null (no pick, or the grant is gone). The caller closes or detaches it. */
    fun open(): ParcelFileDescriptor? {
        val u = uri ?: return null
        return runCatching { ctx.contentResolver.openFileDescriptor(u, "r") }.getOrNull()
    }
}
