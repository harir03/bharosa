package app.bharosa.ui

import android.app.PendingIntent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * "Ask Bharosa" in Quick Settings: one tap opens Bharosa already listening,
 * the way a one-tap tile opens a voice helper. It only opens the app; the
 * request still waits for a yes before anything changes. Phone-only, untested.
 */
class AskTile : TileService() {
    override fun onStartListening() {
        qsTile?.apply { state = Tile.STATE_INACTIVE; label = "Ask Bharosa"; updateTile() }
    }

    override fun onClick() {
        val i = app.bharosa.Entry.listen(this, app.bharosa.Entry.FROM_TILE)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(i)
        }
    }
}
