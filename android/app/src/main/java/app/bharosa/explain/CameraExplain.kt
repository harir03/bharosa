package app.bharosa.explain

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import app.bharosa.core.access.pick
import app.bharosa.core.explain.CameraPrompt
import app.bharosa.core.fix.Tri
import app.bharosa.model.ModelEngine
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

/**
 * "Like Gemini: I point the camera, it sees it and says how it must be done."
 * The person takes one photo with the phone's own camera app; Gemma 4 E2B on
 * the phone says what the thing is and how to use it in at most 3 short steps
 * (core/explain/CameraPrompt), in their language. With Gemma on the phone the
 * photo stays on the phone; with no model file and the cloud AI on (the
 * default since 20 Dec, labelled, can be turned off), the downscaled photo goes
 * to the cloud AI (CloudEngine.askImage) over the internet.
 *
 * The photo goes into a MediaStore entry Bharosa owns (Pictures/Bharosa,
 * RELATIVE_PATH, Android 10+), so no FileProvider and no CAMERA permission:
 * the camera app takes the picture under its own permission, through
 * ACTION_IMAGE_CAPTURE with EXTRA_OUTPUT. The entry is deleted as soon as the
 * model has read it, and any older one left behind (Bharosa killed while the
 * camera was open) is swept on the next start.
 *
 * MainActivity use (see the builder's notes):
 *   blocker() first: words to say when the model cannot see on this phone;
 *   start() → startActivityForResult(intent, REQ_CAMERA_EXPLAIN);
 *   onActivityResult → onResult(resultCode == RESULT_OK) { words -> say(words) };
 *   save()/restore() around activity recreation (the camera can push Bharosa out of memory).
 *
 * Phone-only, untested: never run on a phone or emulator yet.
 */
class CameraExplain(private val ctx: Context, private val lang: () -> String) {
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private var photo: Uri? = null

    private fun w(t: Tri) = t.pick(lang())

    /** Null when a photo can be explained now; else the words to say instead (no model, or a model that cannot see). */
    fun blocker(): String? {
        val m = ModelEngine.current(ctx)
        return if (m == null || !m.ready || !m.sees) w(NEED_MODEL) else null
    }

    /** The camera intent, writing into a fresh Bharosa image entry; null when the entry cannot be made. */
    fun start(): Intent? {
        sweep()
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, PREFIX + System.currentTimeMillis() + ".jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, FOLDER)
        }
        val uri = try { ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) } catch (_: RuntimeException) { null } ?: return null
        photo = uri
        return Intent(MediaStore.ACTION_IMAGE_CAPTURE)
            .putExtra(MediaStore.EXTRA_OUTPUT, uri)
            .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    /** startActivityForResult threw (no camera app): drop the empty entry. */
    fun cancel() { photo?.let(::delete); photo = null }

    /**
     * The camera came back. [ok]: a photo was taken. [done] gets the words to
     * say, on the main thread: the model's answer, or why there is none. The
     * image entry is deleted either way.
     */
    fun onResult(ok: Boolean, done: (String) -> Unit) {
        val uri = photo
        photo = null
        if (uri == null) { done(w(NO_PHOTO)); return }
        if (!ok) { delete(uri); done(w(NO_PHOTO)); return }
        val m = ModelEngine.current(ctx)
        if (m == null || !m.ready || !m.sees) { delete(uri); done(w(NEED_MODEL)); return }
        val language = lang()
        worker.execute {
            val words = try {
                val jpeg = small(uri)
                if (jpeg == null) NO_PHOTO.pick(language)
                else CameraPrompt.clean(m.askImage(CameraPrompt.SYSTEM, CameraPrompt.user(language), jpeg, CameraPrompt.MAX_OUTPUT_TOKENS))
                    ?: NOT_SURE.pick(language)
            } catch (_: Throwable) {
                NOT_SURE.pick(language)
            } finally {
                delete(uri)
            }
            main.post { done(words) }
        }
    }

    fun save(out: Bundle) { photo?.let { out.putString(KEY, it.toString()) } }

    fun restore(state: Bundle?) { state?.getString(KEY)?.let { photo = Uri.parse(it) } }

    /** The photo as a JPEG at most [MAX_SIDE] px on its long side, turned upright. Null if unreadable. */
    private fun small(uri: Uri): ByteArray? {
        val cr = ctx.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
        val long = maxOf(bounds.outWidth, bounds.outHeight)
        if (long <= 0) return null
        var sample = 1
        while (long / (sample * 2) >= MAX_SIDE) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        var bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        val scale = MAX_SIDE.toFloat() / maxOf(bmp.width, bmp.height)
        val turn = try {
            cr.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
        } catch (_: Exception) { null }
        val degrees = when (turn) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (scale < 1f || degrees != 0f) {
            val mx = Matrix().apply { if (scale < 1f) postScale(scale, scale); if (degrees != 0f) postRotate(degrees) }
            val out = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, mx, true)
            if (out !== bmp) bmp.recycle()
            bmp = out
        }
        return ByteArrayOutputStream().use { b -> bmp.compress(Bitmap.CompressFormat.JPEG, 85, b); bmp.recycle(); b.toByteArray() }
    }

    private fun delete(uri: Uri) { try { ctx.contentResolver.delete(uri, null, null) } catch (_: RuntimeException) { } }

    /** Deletes Bharosa's own leftover photos in Pictures/Bharosa (Android 10+ shows an app only its own entries without a permission). */
    private fun sweep() {
        try {
            ctx.contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.Images.Media._ID),
                MediaStore.Images.Media.RELATIVE_PATH + " LIKE ? AND " + MediaStore.Images.Media.DISPLAY_NAME + " LIKE ?",
                arrayOf("$FOLDER%", "$PREFIX%"), null)?.use { c ->
                while (c.moveToNext()) delete(ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c.getLong(0)))
            }
        } catch (_: RuntimeException) { }
    }

    companion object {
        /** MainActivity's request code for the camera (others: 1, 2, 21, 22). */
        const val REQ_CAMERA_EXPLAIN = 31
        const val MAX_SIDE = 768
        private const val FOLDER = "Pictures/Bharosa/"
        private const val PREFIX = "bharosa-look-"
        private const val KEY = "app.bharosa.camera_photo"

        // Hindi and Telugu lines need a native check.
        val NEED_MODEL = Tri(
            "This needs the Gemma model on this phone, with its picture part. It isn't here yet, so I can't look at photos.",
            "इसके लिए इस फ़ोन पर Gemma मॉडल चाहिए, जो तस्वीर देख सके। वह अभी नहीं है, इसलिए मैं फ़ोटो नहीं देख सकता।",      // needs native check
            "దీనికి ఈ ఫోన్‌లో ఫోటో చూడగల Gemma మోడల్ కావాలి. అది ఇంకా లేదు, అందుకే ఫోటోలు చూడలేను.")                   // needs native check
        val NO_PHOTO = Tri(
            "No photo was taken. Press the camera button again when you're ready.",
            "कोई फ़ोटो नहीं ली गई। तैयार हों तो कैमरा बटन फिर दबाइए।",                                                       // needs native check
            "ఫోటో తీయలేదు. సిద్ధంగా ఉన్నప్పుడు కెమెరా బటన్ మళ్ళీ నొక్కండి.")                                                   // needs native check
        val NOT_SURE = Tri(
            "I couldn't make it out. Take the photo closer, in good light, and try again.",
            "मैं समझ नहीं पाया। पास से, अच्छी रोशनी में फ़ोटो लेकर फिर कोशिश कीजिए।",                                          // needs native check
            "నాకు అర్థం కాలేదు. దగ్గరగా, మంచి వెలుతురులో ఫోటో తీసి మళ్ళీ ప్రయత్నించండి.")                                    // needs native check
        val NO_CAMERA = Tri(
            "I couldn't open the camera on this phone.",
            "इस फ़ोन पर कैमरा नहीं खुला।",                                                                                       // needs native check
            "ఈ ఫోన్‌లో కెమెరా తెరవలేకపోయాను.")                                                                                    // needs native check
    }
}
