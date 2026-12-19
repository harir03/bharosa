package app.bharosa.model

import android.content.Context
import android.system.Os
import app.bharosa.core.model.GemmaPrompt
import app.bharosa.core.model.ModelFile
import java.io.File

/**
 * The Gemma model built into a "full" APK. The build stores the .litertlm
 * file as lib/arm64-v8a/libgemma4e2b.so ([ModelFile.BUNDLED_LIB]); with
 * extractNativeLibs="true" the installer copies it out, once, as a plain file
 * in [android.content.pm.ApplicationInfo.nativeLibraryDir]. So it is there
 * from the first open, with no picker, no download and no copy code here.
 * Nothing loads it as a library: the engines only read it as a file.
 *
 * LiteRT-LM decides a file's format from its name when the name ends in a
 * known extension, and only otherwise from the bytes (runtime/util/
 * file_format_util.cc, v0.21.0), so [path] hands the engines a symlink named
 * gemma-4-E2B-it.litertlm that points at the extracted file. The link is
 * made again whenever the app was updated (each install has a new
 * nativeLibraryDir). If the link can't be made, the file's own path is used.
 *
 * Not run on a phone yet.
 */
object BundledModel {
    /** The extracted model file, or null in the normal and lite APKs (or a test build's small dummy). */
    fun file(ctx: Context): File? {
        val dir = ctx.applicationInfo.nativeLibraryDir ?: return null
        val f = File(dir, ModelFile.BUNDLED_LIB)
        return f.takeIf { it.isFile && ModelFile.source(it.length(), picked = false, pushed = false) == ModelFile.Source.BUNDLED }
    }

    fun present(ctx: Context): Boolean = file(ctx) != null

    /** A path ending in .litertlm that opens the built-in model, or null when there is none. */
    fun path(ctx: Context): String? {
        val f = file(ctx) ?: return null
        val link = File(File(ctx.noBackupFilesDir, "models"), GemmaPrompt.FILE)
        return try {
            link.parentFile?.mkdirs()
            val now = runCatching { Os.readlink(link.path) }.getOrNull()
            if (now != f.path) {
                link.delete()
                Os.symlink(f.path, link.path)
            }
            link.path
        } catch (_: Exception) {
            f.path
        }
    }
}
