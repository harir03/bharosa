package app.bharosa.ui

import android.os.Build
import android.view.View
import android.view.WindowInsets
import android.widget.FrameLayout

/**
 * Apps that target Android 15+ are drawn edge to edge, and on Android 16
 * (targetSdk 36) the opt-out attribute is ignored, so the status bar, the
 * navigation bar and the keyboard would cover Bharosa's top line, its Yes/No
 * buttons and the typing box. This wraps a screen in a frame that pads
 * itself by those insets. Android 10 (API 29) reads the old system-window insets.
 * Phone-only, untested.
 */
object EdgeToEdge {
    fun wrap(content: View): View = FrameLayout(content.context).apply {
        addView(content, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        setOnApplyWindowInsetsListener { v, insets ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                v.setPadding(b.left, b.top, b.right, b.bottom)
            } else {
                @Suppress("DEPRECATION")
                v.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
            }
            insets
        }
    }
}
