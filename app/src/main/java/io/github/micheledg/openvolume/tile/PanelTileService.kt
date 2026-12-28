// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.tile

import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.github.micheledg.openvolume.settings.SettingsStore
import io.github.micheledg.openvolume.ui.Startup
import io.github.micheledg.openvolume.ui.VolumeDialogActivity

/**
 * The tile that opens the volume panel (see adr/0018-two-tiles.md). It never changes, so it is an
 * active tile (see the manifest): Quick Settings does not connect to it to show it, and it takes
 * none of the three connections the tile of the presets needs. From Android 14 it carries the
 * activity's PendingIntent, which Quick Settings starts by itself.
 */
class PanelTileService : TileService() {
    override fun onTileAdded() {
        super.onTileAdded()
        SettingsStore(this).panelTileAdded = true
        show()
    }

    override fun onTileRemoved() {
        SettingsStore(this).panelTileAdded = false
        super.onTileRemoved()
    }

    override fun onStartListening() {
        super.onStartListening()
        SettingsStore(this).panelTileAdded = true
        // Quick Settings loses the PendingIntent when the phone restarts; the first tap comes to
        // onClick then, and leaves it here for the next ones.
        show()
    }

    override fun onClick() {
        super.onClick()
        Startup.tapped()
        tryStartActivity(VolumeDialogActivity.intent(this))
    }

    private fun show() {
        val tile = qsTile ?: return
        tile.label = getString(OwnTile.Panel.label)
        tile.icon = Icon.createWithResource(this, OwnTile.Panel.icon)
        // It opens something and is never on.
        tile.state = Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            tile.activityLaunchForClick = activityPendingIntent(VolumeDialogActivity.intent(this))
        }
        tile.updateTile()
    }
}
