package app.bharosa.assist

import android.app.assist.AssistStructure
import android.graphics.Bitmap
import app.bharosa.core.entry.AssistNode
import app.bharosa.core.entry.AssistScreen
import app.bharosa.core.entry.ScreenRead
import java.io.ByteArrayOutputStream

/**
 * Copies what Android hands the assistant into plain data: the view tree of
 * the app behind the sheet ([read], rules in core/entry/AssistScreen) and a
 * small JPEG of its screenshot ([jpeg]). Both stay in memory on the phone.
 * Phone-only, untested.
 */
object AssistRead {
    /** Longest side of the kept screenshot, in pixels. */
    private const val SHOT_PX = 768

    /** The app's words, or null when the screen is Bharosa's own or empty. */
    fun read(s: AssistStructure, ownPkg: String): ScreenRead? {
        val pkg = s.activityComponent?.packageName.orEmpty()
        if (pkg.isEmpty() || pkg == ownPkg) return null
        val nodes = ArrayList<AssistNode>()
        for (w in 0 until s.windowNodeCount) {
            val root = s.getWindowNodeAt(w)?.rootViewNode ?: continue
            add(root, -1, nodes)
        }
        if (nodes.isEmpty()) return null
        return AssistScreen.read(pkg, nodes)
    }

    private fun add(v: AssistStructure.ViewNode, parent: Int, out: MutableList<AssistNode>) {
        if (out.size >= AssistScreen.MAX_NODES) return
        val me = out.size
        out += AssistNode(
            text = v.text?.toString().orEmpty(),
            desc = v.contentDescription?.toString().orEmpty(),
            className = v.className.orEmpty(),
            inputType = v.inputType,
            visibility = v.visibility,
            parent = parent,
            blocked = v.isAssistBlocked,
        )
        for (i in 0 until v.childCount) add(v.getChildAt(i) ?: continue, me, out)
    }

    /** The screenshot made small and compressed; null on any failure. Off the main thread. */
    fun jpeg(b: Bitmap): ByteArray? = try {
        val scale = minOf(1f, SHOT_PX.toFloat() / maxOf(b.width, b.height))
        val small = if (scale < 1f) Bitmap.createScaledBitmap(b, (b.width * scale).toInt().coerceAtLeast(1), (b.height * scale).toInt().coerceAtLeast(1), true) else b
        ByteArrayOutputStream().use { out ->
            small.compress(Bitmap.CompressFormat.JPEG, 80, out)
            if (small !== b) small.recycle()
            out.toByteArray()
        }
    } catch (_: RuntimeException) { null }
}
