package app.bharosa.entry

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.bharosa.Entry
import app.bharosa.core.entry.EntryWords
import app.bharosa.core.entry.Shortcut

/**
 * Bharosa on the home screen: a big white mic that opens Bharosa listening,
 * and three shortcuts (calls not ringing, torch, is this a scam?). A
 * shortcut only hands Bharosa its sentence, so Bharosa still says what it
 * found and waits for a yes before changing anything. Words follow Bharosa's
 * language ([refresh] when it changes). Layout res/layout/widget_bharosa.xml,
 * looked up by name (the no-SDK build has no R class). Phone-only, untested.
 */
class BharosaWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val v = views(context) ?: return
        try { appWidgetManager.updateAppWidget(appWidgetIds, v) } catch (_: RuntimeException) { }
    }

    companion object {
        private val BUTTONS = listOf("widget_calls" to Shortcut.CALLS, "widget_torch" to Shortcut.TORCH, "widget_scam" to Shortcut.SCAM)

        private fun id(ctx: Context, name: String, type: String) = ctx.resources.getIdentifier(name, type, ctx.packageName)

        private fun open(ctx: Context, code: Int, i: Intent): PendingIntent =
            PendingIntent.getActivity(ctx, code, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        /** The widget's views in Bharosa's language, or null if the layout is missing. */
        fun views(ctx: Context): RemoteViews? {
            val layout = id(ctx, "widget_bharosa", "layout")
            if (layout == 0) return null
            val tag = Entry.lang(ctx).tag
            val v = RemoteViews(ctx.packageName, layout)
            val listen = open(ctx, 0, Entry.listen(ctx, Entry.FROM_WIDGET))
            val ask = EntryWords.ASK.get(tag)
            id(ctx, "widget_mic", "id").takeIf { it != 0 }?.let { v.setOnClickPendingIntent(it, listen) }
            id(ctx, "widget_mic_icon", "id").takeIf { it != 0 }?.let { v.setContentDescription(it, ask); v.setOnClickPendingIntent(it, listen) }
            id(ctx, "widget_ask", "id").takeIf { it != 0 }?.let { v.setTextViewText(it, ask) }
            BUTTONS.forEachIndexed { n, (name, s) ->
                val b = id(ctx, name, "id")
                if (b != 0) {
                    v.setTextViewText(b, s.label.get(tag))
                    v.setContentDescription(b, s.label.get(tag))
                    v.setOnClickPendingIntent(b, open(ctx, n + 1, Entry.task(ctx, s)))
                }
            }
            return v
        }

        /** Redraws every Bharosa widget (after the language changes). */
        fun refresh(ctx: Context) {
            try {
                val v = views(ctx) ?: return
                AppWidgetManager.getInstance(ctx).updateAppWidget(ComponentName(ctx, BharosaWidget::class.java), v)
            } catch (_: RuntimeException) { }
        }

        /** Asks the launcher to put the widget on the home screen (it shows its own confirm). False when it can't. */
        fun pin(ctx: Context): Boolean = try {
            val m = AppWidgetManager.getInstance(ctx)
            m.isRequestPinAppWidgetSupported && m.requestPinAppWidget(ComponentName(ctx, BharosaWidget::class.java), null, null)
        } catch (_: RuntimeException) { false }
    }
}
