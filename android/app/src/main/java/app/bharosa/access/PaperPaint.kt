package app.bharosa.access

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import app.bharosa.core.overlay.Card
import app.bharosa.core.overlay.Face
import app.bharosa.core.overlay.Measure
import app.bharosa.core.overlay.Op
import app.bharosa.service

/**
 * Paints core/overlay's cards (UI draft 4, the paper look over other apps)
 * on a Canvas, in dp, with the fonts bundled for the paper screens (Inter
 * Tight, Inter, JetBrains Mono; looked up by name so this code also builds
 * where those resources are absent, then the system's fonts stand in).
 * Hindi and Telugu fall back to the phone's own fonts for their scripts.
 */
class PaperPaint(ctx: Context) : Measure {
    private val faces: Map<Face, Typeface> = Face.entries.associateWith { f ->
        val id = try { ctx.resources.getIdentifier(f.file, "font", ctx.packageName) } catch (_: RuntimeException) { 0 }
        val bundled = if (id != 0) try { ctx.resources.getFont(id) } catch (_: RuntimeException) { null } else null
        bundled ?: when (f) {
            Face.MONO -> Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            Face.BODY -> Typeface.DEFAULT
            Face.BODY_MEDIUM -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
            else -> Typeface.DEFAULT_BOLD
        }
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val dash = DashPathEffect(floatArrayOf(6f, 4f), 0f)
    private val path = Path()

    private fun font(f: Face, size: Float, spacing: Float) { text.typeface = faces.getValue(f); text.textSize = size; text.letterSpacing = spacing }

    override fun width(text: String, face: Face, size: Float, spacing: Float): Float {
        font(face, size, spacing); return this.text.measureText(text)
    }

    /** Paints [ops]; the canvas is already scaled to dp. */
    fun draw(c: Canvas, ops: List<Op>) {
        for (o in ops) when (o) {
            is Op.Box -> {
                val r = RectF(o.l, o.t, o.r, o.b)
                o.fill?.let {
                    fill.color = it
                    if (o.shadow) fill.setShadowLayer(6f, 0f, 3f, 0x40000000) else fill.clearShadowLayer()
                    c.drawRect(r, fill); fill.clearShadowLayer()
                }
                o.stroke?.let { line.color = it; line.strokeWidth = o.width; line.pathEffect = if (o.dashed) dash else null; line.strokeCap = Paint.Cap.BUTT; c.drawRect(r, line) }
            }
            is Op.Line -> { line.color = o.color; line.strokeWidth = o.width; line.pathEffect = null; line.strokeCap = Paint.Cap.SQUARE; c.drawLine(o.x1, o.y1, o.x2, o.y2, line) }
            is Op.Dot -> {
                o.fill?.let { fill.color = it; c.drawCircle(o.cx, o.cy, o.r, fill) }
                o.stroke?.let { line.color = it; line.strokeWidth = o.width; line.pathEffect = null; c.drawCircle(o.cx, o.cy, o.r, line) }
            }
            is Op.Poly -> {
                path.reset(); path.moveTo(o.pts[0], o.pts[1])
                var i = 2
                while (i + 1 < o.pts.size) { path.lineTo(o.pts[i], o.pts[i + 1]); i += 2 }
                if (o.closed) path.close()
                o.fill?.let { fill.color = it; c.drawPath(path, fill) }
                o.stroke?.let {
                    line.color = it; line.strokeWidth = o.width; line.pathEffect = null
                    line.strokeCap = Paint.Cap.ROUND; line.strokeJoin = Paint.Join.ROUND; c.drawPath(path, line)
                }
            }
            is Op.Text -> { font(o.face, o.size, o.spacing); text.color = o.color; c.drawText(o.text, o.x, o.y, text) }
            is Op.Grid -> {
                fill.color = o.color
                var y = o.t + o.step / 2f
                while (y < o.b) { var x = o.l + o.step / 2f; while (x < o.r) { c.drawCircle(x, y, o.dot, fill); x += o.step }; y += o.step }
            }
        }
    }
}

/**
 * How much bigger the paper cards draw on this phone for its font size (core OverlayPlace.scale):
 * an elder with a larger font size gets larger cards over other apps too. 1 at the default size.
 */
fun paperScale(ctx: Context): Float {
    val m = ctx.resources.displayMetrics
    return app.bharosa.core.overlay.OverlayPlace.scale(ctx.resources.configuration.fontScale, m.widthPixels / m.density)
}

/**
 * One card as a view: built for its width by [build], painted by
 * [PaperPaint], a press on a button gives its id to [onHit]. A screen reader
 * reads the card's words and finds each button as its own item.
 */
@SuppressLint("ViewConstructor")
class PaperCardView(ctx: Context, private val paper: PaperPaint, private var build: (Float) -> Card, var onHit: (String) -> Unit = {}) : View(ctx) {
    /** Pixels per card unit: dp grown with the phone's font size ([paperScale]); [build] gets the width in these units. */
    val unit = ctx.resources.displayMetrics.density * paperScale(ctx)
    private val d = unit
    var card: Card? = null; private set
    private var down: String? = null
    private val pressed = Paint().apply { color = 0x26121211 }
    /** When each button came to its place on the screen: a touch on one that just appeared or moved is not a press (core HitAges). */
    private val ages = app.bharosa.core.overlay.HitAges()
    /** The window's place on the screen, px ([placed]). */
    private var originX = 0
    private var originY = 0

    init { isClickable = true; isFocusable = false }

    /** A new card (same width rules); it is laid out again. */
    fun update(b: (Float) -> Card) { build = b; card = null; requestLayout(); invalidate() }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val wPx = if (MeasureSpec.getMode(wSpec) == MeasureSpec.UNSPECIFIED) (360 * d).toInt() else MeasureSpec.getSize(wSpec)
        val c = build(wPx / d)
        card = c
        contentDescription = c.say
        setMeasuredDimension((c.w * d).toInt().coerceAtMost(wPx).coerceAtLeast(1), (c.h * d).toInt() + 1)
    }

    /** The window holding this view was put at ([x], [y]) px on the screen (OverWindow.show). */
    fun placed(x: Int, y: Int) { originX = x; originY = y; reAge() }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        reAge()
    }

    private fun reAge() {
        val k = card ?: return
        val loc = IntArray(2)
        try { getLocationInWindow(loc) } catch (_: RuntimeException) { }
        val ox = (originX + loc[0]) / d; val oy = (originY + loc[1]) / d
        ages.update(k.hits.map { it.copy(l = it.l + ox, t = it.t + oy, r = it.r + ox, b = it.b + oy) }, android.os.SystemClock.uptimeMillis())
    }

    override fun onDraw(c: Canvas) {
        val k = card ?: return
        c.save(); c.scale(d, d)
        paper.draw(c, k.ops)
        down?.let { id -> k.hits.firstOrNull { it.id == id }?.let { h -> c.drawRect(h.l, h.t, h.r, h.b, pressed) } }
        c.restore()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val k = card ?: return false
        val id = k.hitAt(e.x / d, e.y / d)
        when (e.actionMasked) {
            // A button that only just appeared or moved under the finger is not pressed by this touch (review 20 Dec).
            MotionEvent.ACTION_DOWN -> { down = id?.takeIf { ages.pressable(it, e.eventTime) }; invalidate(); return id != null || isClickable }
            MotionEvent.ACTION_MOVE -> if (id != down) { down = null; invalidate() }
            MotionEvent.ACTION_UP -> { val hit = down; down = null; invalidate(); if (hit != null && hit == id) press(hit) }
            MotionEvent.ACTION_CANCEL -> { down = null; invalidate() }
        }
        return true
    }

    private fun press(id: String) { playSoundEffect(android.view.SoundEffectConstants.CLICK); onHit(id) }

    // ---- each button as its own item for a screen reader ----

    override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider = object : AccessibilityNodeProvider() {
        override fun createAccessibilityNodeInfo(virtualViewId: Int): AccessibilityNodeInfo? {
            val k = card
            if (virtualViewId == HOST_VIEW_ID) {
                val info = AccessibilityNodeInfo.obtain(this@PaperCardView)
                onInitializeAccessibilityNodeInfo(info)
                k?.hits?.indices?.forEach { info.addChild(this@PaperCardView, it) }
                return info
            }
            val h = k?.hits?.getOrNull(virtualViewId) ?: return null
            val info = AccessibilityNodeInfo.obtain(this@PaperCardView, virtualViewId)
            info.setParent(this@PaperCardView)
            info.packageName = context.packageName
            info.className = "android.widget.Button"
            info.text = h.label
            info.isClickable = true; info.isEnabled = true; info.isVisibleToUser = true
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)
            val loc = IntArray(2); getLocationOnScreen(loc)
            @Suppress("DEPRECATION") info.setBoundsInParent(Rect((h.l * d).toInt(), (h.t * d).toInt(), (h.r * d).toInt(), (h.b * d).toInt()))
            info.setBoundsInScreen(Rect(loc[0] + (h.l * d).toInt(), loc[1] + (h.t * d).toInt(), loc[0] + (h.r * d).toInt(), loc[1] + (h.b * d).toInt()))
            return info
        }

        override fun performAction(virtualViewId: Int, action: Int, arguments: Bundle?): Boolean {
            if (virtualViewId == HOST_VIEW_ID) return performAccessibilityAction(action, arguments)
            val h = card?.hits?.getOrNull(virtualViewId) ?: return false
            if (action != AccessibilityNodeInfo.ACTION_CLICK) return false
            onHit(h.id)
            sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_CLICKED)
            return true
        }
    }
}

/**
 * A window over other apps for one Bharosa view (TYPE_ACCESSIBILITY_OVERLAY,
 * drawn by the accessibility service: no "display over other apps" needed).
 * Never focusable; [touchable] false lets every touch through to the app.
 */
class OverWindow(private val ctx: Context) {
    private val wm = ctx.service<WindowManager>()
    var view: View? = null; private set
    private var lp: WindowManager.LayoutParams? = null

    val shown get() = view != null

    /**
     * Shows [v] (or moves it) at [x], [y] px from the screen's top left; [w] and [h] are px or MATCH/WRAP.
     * Never over a locked phone or a dark screen (accessibility windows draw over the lock screen):
     * then nothing shows and it is false (review 20 Dec).
     */
    fun show(v: View, x: Int, y: Int, touchable: Boolean, w: Int = WindowManager.LayoutParams.WRAP_CONTENT, h: Int = WindowManager.LayoutParams.WRAP_CONTENT): Boolean {
        if (ScreenLock.lockedOrDark(ctx)) { hide(); return false }
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            (if (touchable) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        val p = WindowManager.LayoutParams(w, h, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, flags, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START; this.x = x; this.y = y
        }
        return try {
            if (view === v) wm.updateViewLayout(v, p) else { hide(); wm.addView(v, p); view = v }
            (v as? PaperCardView)?.placed(x, y)
            lp = p; true
        } catch (_: RuntimeException) { view = null; false }
    }

    fun hide() {
        view?.let { try { wm.removeView(it) } catch (_: RuntimeException) { } }
        view = null; lp = null
    }

    /** The screen's size in px. */
    fun screen(): Rect = screenBounds(ctx)

    companion object {
        /** The whole screen in px on every Android the app runs on (see screenBounds). */
        fun screenOf(@Suppress("UNUSED_PARAMETER") wm: WindowManager?, ctx: Context): Rect = screenBounds(ctx)
    }

    /** The navigation bar's height at the bottom, px (0 when unknown). */
    fun bottomInset(): Int = if (Build.VERSION.SDK_INT >= 30) try {
        wm.currentWindowMetrics.windowInsets.getInsets(android.view.WindowInsets.Type.navigationBars()).bottom
    } catch (_: RuntimeException) { 0 } else systemDimen("navigation_bar_height", 0)

    /** The status bar's height at the top, px (24 dp when unknown). */
    fun topInset(): Int = if (Build.VERSION.SDK_INT >= 30) try {
        wm.currentWindowMetrics.windowInsets.getInsets(android.view.WindowInsets.Type.statusBars()).top
    } catch (_: RuntimeException) { (24 * ctx.resources.displayMetrics.density).toInt() }
        else systemDimen("status_bar_height", (24 * ctx.resources.displayMetrics.density).toInt())

    /** Android 10: the system's own bar height (there is no WindowMetrics before API 30). */
    @SuppressLint("DiscouragedApi", "InternalInsetResource")
    private fun systemDimen(name: String, fallback: Int): Int = try {
        val id = ctx.resources.getIdentifier(name, "dimen", "android")
        if (id != 0) ctx.resources.getDimensionPixelSize(id) else fallback
    } catch (_: RuntimeException) { fallback }
}

/**
 * The whole screen in px. WindowManager's window metrics are API 30; on
 * Android 10 (minSdk 29) calling them is a NoSuchMethodError, an Error that
 * would take the accessibility service and the app down (review 20 Dec, lint
 * NewApi), so Android 10 reads the display's real size instead.
 */
internal fun screenBounds(ctx: Context): Rect {
    val wm = ctx.service<WindowManager>()
    if (Build.VERSION.SDK_INT >= 30) try { return wm.maximumWindowMetrics.bounds } catch (_: RuntimeException) { }
    return try {
        val p = android.graphics.Point()
        @Suppress("DEPRECATION") wm.defaultDisplay.getRealSize(p)
        Rect(0, 0, p.x, p.y)
    } catch (_: RuntimeException) {
        ctx.resources.displayMetrics.let { Rect(0, 0, it.widthPixels, it.heightPixels) }
    }
}

/**
 * The phone is locked or its screen is off. Bharosa's windows over other apps
 * are accessibility windows, which Android draws over the lock screen too, so
 * none is shown then, and the service takes them all down when the screen goes
 * off (BharosaAccess.screenOff). Review 20 Dec.
 */
object ScreenLock {
    fun lockedOrDark(ctx: Context): Boolean = try {
        val kg = ctx.getSystemService(android.app.KeyguardManager::class.java)
        val pm = ctx.getSystemService(android.os.PowerManager::class.java)
        kg?.isKeyguardLocked == true || pm?.isInteractive == false
    } catch (_: RuntimeException) { false }
}
