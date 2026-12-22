// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.tile

import android.os.Handler
import android.os.Looper
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.VisibleForTesting
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.VolumeController
import io.github.micheledg.openvolume.audio.tileSubtitle
import io.github.micheledg.openvolume.settings.SettingsStore
import io.github.micheledg.openvolume.ui.Startup
import io.github.micheledg.openvolume.ui.displayName
import io.github.micheledg.openvolume.ui.VolumeDialogActivity

/**
 * The Volume tile (see adr/0002-quick-settings-volume-dialog.md). Its subtitle shows the
 * media volume and the active output; a tap closes Quick Settings and opens the volume panel. It listens for
 * changes only between onStartListening and onStopListening.
 */
class VolumeTileService : TileService() {
    private val controller by lazy { VolumeController(this) }
    private val main = Handler(Looper.getMainLooper())
    private var listening: AutoCloseable? = null

    // A burst of volume events (a drag) refreshes the tile once.
    private val refresh = Runnable { updateTile() }

    override fun onTileAdded() {
        super.onTileAdded()
        SettingsStore(this).tileAdded = true
        updateTile()
    }

    override fun onTileRemoved() {
        SettingsStore(this).tileAdded = false
        super.onTileRemoved()
    }

    override fun onStartListening() {
        super.onStartListening()
        // The tile shows the volume of this moment before anything else can go wrong, then
        // follows changes while Quick Settings is open, and once more after Android has
        // settled (adr/0008-real-volume-and-fresh-tile.md).
        updateTile()
        // Only an added tile listens: this also tells an install that was upgraded.
        SettingsStore(this).tileAdded = true
        listening?.close()
        listening = runCatching { controller.observe(::scheduleRefresh) }.getOrNull()
        main.postDelayed(refresh, SETTLE_MS)
        Startup.prewarm(this)
    }

    override fun onStopListening() {
        main.removeCallbacks(refresh)
        listening?.close()
        listening = null
        super.onStopListening()
    }

    override fun onDestroy() {
        main.removeCallbacks(refresh)
        listening?.close()
        listening = null
        super.onDestroy()
    }

    private fun scheduleRefresh() {
        main.removeCallbacks(refresh)
        main.postDelayed(refresh, 60)
    }

    // From Android 14 the tile carries the activity's PendingIntent (see updateTile) and Quick
    // Settings starts it without asking this service; this is the path before that.
    override fun onClick() {
        super.onClick()
        Startup.tapped()
        tryStartActivity(VolumeDialogActivity.intent(this))
    }

    @VisibleForTesting
    internal fun updateTile() {
        val tile = qsTile ?: return
        val volume = controller.volume(AudioStream.Media)
        tile.label = getString(R.string.tile_label)
        val output = controller.output()?.displayName(this)
        tile.subtitle = tileSubtitle(volume.percent, output)
        tile.contentDescription = if (output == null) {
            getString(R.string.tile_description, volume.percent)
        } else {
            getString(R.string.tile_description_output, volume.percent, output)
        }
        tile.state = if (volume.percent > 0) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.icon = Icon.createWithResource(this, if (volume.percent > 0) R.drawable.ic_volume else R.drawable.ic_volume_off)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            tile.activityLaunchForClick = activityPendingIntent(VolumeDialogActivity.intent(this))
        }
        tile.updateTile()
    }

    private companion object {
        const val SETTLE_MS = 400L
    }
}
