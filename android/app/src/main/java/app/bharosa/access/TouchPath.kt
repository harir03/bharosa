package app.bharosa.access

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.accessibilityservice.GestureDescription.StrokeDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper

/**
 * Touches the screen through the accessibility service, for a control that
 * has no click action of its own (some lists, games, web pages). Bharosa
 * clicks nodes first and uses this only as the fallback, so a touch lands
 * where the node is drawn on screen now. Main thread only.
 *
 * Needs android:canPerformGestures="true" in res/xml/bharosa_access.xml.
 */
internal class TouchPath(private val svc: AccessibilityService, private val screen: Rect) {
    private val main = Handler(Looper.getMainLooper())

    private fun at(x: Float, y: Float) = Path().apply { moveTo(x, y) }

    /** A short tap at (x, y); a long press when [longPress]. False at once when the point is off screen. */
    fun tap(x: Float, y: Float, longPress: Boolean = false, done: (Boolean) -> Unit) {
        if (!screen.contains(x.toInt(), y.toInt())) return done(false)
        dispatch(StrokeDescription(at(x, y), 0, if (longPress) 600 else 45), done)
    }

    /** A straight drag from one point to another, for scrolling a list that has no scroll action. */
    fun drag(fromX: Float, fromY: Float, toX: Float, toY: Float, done: (Boolean) -> Unit) {
        if (!screen.contains(fromX.toInt(), fromY.toInt()) || !screen.contains(toX.toInt(), toY.toInt())) return done(false)
        val path = at(fromX, fromY).apply { lineTo(toX, toY) }
        dispatch(StrokeDescription(path, 0, 300), done)
    }

    /** Swipe the middle of the screen upward: shows more of a list. */
    fun scrollDown(done: (Boolean) -> Unit) {
        val x = screen.exactCenterX()
        drag(x, screen.top + screen.height() * 0.7f, x, screen.top + screen.height() * 0.3f, done)
    }

    private fun dispatch(stroke: StrokeDescription, done: (Boolean) -> Unit) {
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val callback = object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(description: GestureDescription) = done(true)
            override fun onCancelled(description: GestureDescription) = done(false)
        }
        val accepted = try { svc.dispatchGesture(gesture, callback, main) } catch (_: RuntimeException) { false }
        if (!accepted) done(false)
    }
}
