// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.tile

import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.mediarouter.app.SystemOutputSwitcherDialogController
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.VolumeController
import io.github.micheledg.openvolume.audio.tileSubtitle
import io.github.micheledg.openvolume.ui.PanelActions
import io.github.micheledg.openvolume.ui.VolumeDialog
import io.github.micheledg.openvolume.ui.VolumeDialogActivity

/**
 * The Volume tile (see adr/0002-quick-settings-volume-dialog.md). Its subtitle shows the
 * media volume and the active output; a tap opens the volume dialog. It listens for
 * changes only between onStartListening and onStopListening.
 */
class VolumeTileService : TileService() {
    private val controller by lazy { VolumeController(this) }
    private var listening: AutoCloseable? = null

    override fun onStartListening() {
        super.onStartListening()
        listening?.close()
        listening = controller.observe(::updateTile)
        updateTile()
    }

    override fun onStopListening() {
        listening?.close()
        listening = null
        super.onStopListening()
    }

    override fun onDestroy() {
        listening?.close()
        listening = null
        super.onDestroy()
    }

    override fun onClick() {
        super.onClick()
        if (!useShadeDialog() || !showVolumeDialog()) tryStartActivity(VolumeDialogActivity.intent(this))
    }

    /**
     * From Android 16, audio hardening ignores volume changes from an app that is not in
     * the foreground, and a dialog shown over the shade does not count as one: there the
     * dialog opens in the activity instead (see adr/0002-quick-settings-volume-dialog.md).
     */
    @VisibleForTesting
    internal fun useShadeDialog(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA

    /** Shows the dialog over the shade; false when Android refuses it. */
    @VisibleForTesting
    internal fun showVolumeDialog(): Boolean = try {
        showDialog(VolumeDialog(this) { dialog -> TileActions(dialog) })
        true
    } catch (e: RuntimeException) {
        Log.w("OpenVolume", "showDialog failed, opening the activity: ${e.message}")
        false
    }

    @VisibleForTesting
    internal fun updateTile() {
        val tile = qsTile ?: return
        val volume = controller.volume(AudioStream.Media)
        tile.label = getString(R.string.tile_label)
        tile.subtitle = tileSubtitle(volume.percent, controller.activeOutputName())
        tile.state = if (volume.percent > 0) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.icon = Icon.createWithResource(this, if (volume.percent > 0) R.drawable.ic_volume else R.drawable.ic_volume_off)
        tile.updateTile()
    }

    private inner class TileActions(private val dialog: VolumeDialog) : PanelActions {
        override fun openOutputSwitcher() {
            // Android shows the switcher only for a foreground app; when the tile's
            // dialog does not count as one, the activity opens it instead.
            if (!SystemOutputSwitcherDialogController.showDialog(this@VolumeTileService)) {
                leaveFor(VolumeDialogActivity.intent(this@VolumeTileService, openOutputSwitcher = true))
            }
        }

        override fun openPolicyAccess() = leaveFor(VolumeController.policyAccessIntent())

        override fun openSoundSettings() = leaveFor(VolumeController.soundSettingsIntent())

        override fun dismiss() = dialog.dismiss()

        private fun leaveFor(intent: Intent) {
            dialog.dismiss()
            if (isLocked) unlockAndRun { tryStartActivity(intent) } else tryStartActivity(intent)
        }
    }
}
