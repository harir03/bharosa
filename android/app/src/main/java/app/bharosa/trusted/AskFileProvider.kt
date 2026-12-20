package app.bharosa.trusted

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import app.bharosa.core.trusted.AskFiles
import java.io.File
import java.io.FileNotFoundException

/**
 * Hands one file from Bharosa's private cache (cache/ask: a shared recording or a
 * screenshot, core AskFiles) to the app the person sends it with, read-only.
 * Not exported: an app can open a file only with the one-time read grant
 * Bharosa adds to its Share intent (grantUriPermissions). Only names AskFiles
 * made are served, from that one folder; nothing can be written, listed or
 * deleted through it. Files go after 15 or 30 minutes ([cleanup]).
 * Phone-only, untested.
 */
class AskFileProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    private fun file(uri: Uri): File? {
        val ctx = context ?: return null
        val segs = uri.pathSegments
        if (segs.size != 1) return null
        val name = segs[0]
        if (!AskFiles.valid(name)) return null
        val f = File(dir(ctx), name)
        return f.takeIf { it.isFile && it.parentFile?.canonicalPath == dir(ctx).canonicalPath }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw SecurityException("read only")
        val f = file(uri) ?: throw FileNotFoundException(uri.lastPathSegment)
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String? = uri.lastPathSegment?.takeIf { AskFiles.valid(it) }?.let { AskFiles.mimeOf(it) }

    /** Name and size only (WhatsApp and the share menu ask for them). */
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? {
        val f = file(uri) ?: return null
        val cols = (projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE))
            .filter { it == OpenableColumns.DISPLAY_NAME || it == OpenableColumns.SIZE }.toTypedArray()
        return MatrixCursor(cols, 1).apply { addRow(cols.map { if (it == OpenableColumns.SIZE) f.length() else f.name }) }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        /** The provider's authority in the manifest (written out there: the no-SDK APK has no placeholders). */
        const val AUTHORITY = "app.bharosa.askfiles"
        @Suppress("UNUSED_PARAMETER") fun authority(ctx: Context) = AUTHORITY

        fun dir(ctx: Context): File = File(ctx.cacheDir, AskFiles.DIR)

        fun uri(ctx: Context, f: File): Uri = Uri.Builder().scheme("content").authority(authority(ctx)).appendPath(f.name).build()

        /** A new, empty file of [kind] in the folder (the caller writes it). [cleanup] runs first. */
        fun newFile(ctx: Context, kind: AskFiles.Kind, mime: String?): File {
            cleanup(ctx)
            val d = dir(ctx).apply { mkdirs() }
            return File(d, AskFiles.name(kind, System.currentTimeMillis(), mime, java.security.SecureRandom().nextLong()))
        }

        /** Deletes files past their time (core AskFiles.expired) and anything else in the folder. Called on each new file and when Bharosa comes back. */
        fun cleanup(ctx: Context) {
            val now = System.currentTimeMillis()
            try {
                dir(ctx).listFiles()?.forEach { f -> if (AskFiles.expired(f.name, f.lastModified(), now)) f.delete() }
            } catch (_: RuntimeException) { }
        }
    }
}
