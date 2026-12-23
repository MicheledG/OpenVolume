// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.tile

import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.VisibleForTesting
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.PRESET_STREAMS
import io.github.micheledg.openvolume.audio.PresetStore
import io.github.micheledg.openvolume.audio.TileApply
import io.github.micheledg.openvolume.audio.VolumeController
import io.github.micheledg.openvolume.audio.applyAndCheck
import io.github.micheledg.openvolume.audio.matchingPreset
import io.github.micheledg.openvolume.audio.nextPreset
import io.github.micheledg.openvolume.audio.presetIndexes
import io.github.micheledg.openvolume.audio.tileSubtitle
import io.github.micheledg.openvolume.settings.SettingsStore
import io.github.micheledg.openvolume.ui.Startup
import io.github.micheledg.openvolume.ui.displayName
import io.github.micheledg.openvolume.ui.label
import io.github.micheledg.openvolume.ui.VolumeDialogActivity

/**
 * The Volume tile (see adr/0002-quick-settings-volume-dialog.md). Its subtitle shows the
 * preset in force, or the media volume, and the active output. A tap applies the next preset
 * with Quick Settings left open (see adr/0014-tile-tap-cycles-presets.md); with no preset
 * chosen for the tile it closes Quick Settings and opens the volume panel. It listens for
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

    // With presets on the tile the tap comes here. Without them, from Android 14 the tile carries
    // the activity's PendingIntent (see updateTile) and Quick Settings starts it without asking
    // this service; this is the path before that.
    override fun onClick() {
        super.onClick()
        if (cyclePreset()) return
        Startup.tapped()
        tryStartActivity(VolumeDialogActivity.intent(this))
    }

    /**
     * Applies the next preset from here, so Quick Settings stays open. Where Android does not
     * take the change from a service, the transparent activity applies it, which closes the
     * shade. Everything runs on the main thread, so quick taps are handled one after the other.
     * False when no preset is chosen for the tile.
     */
    private fun cyclePreset(): Boolean {
        val settings = SettingsStore(this)
        val preset = nextPreset(
            PresetStore(this).all(),
            settings.tilePresets(),
            PRESET_STREAMS.associateWith(controller::volume),
            settings.lastTileApply,
        ) ?: return false
        if (controller.applyAndCheck(preset)) {
            settings.lastTileApply = TileApply(preset.id, presetIndexes(PRESET_STREAMS.associateWith(controller::volume)))
        } else {
            // The activity records what Android held once it has applied the preset.
            settings.lastTileApply = TileApply(preset.id)
            tryStartActivity(VolumeDialogActivity.tilePresetIntent(this, preset.id))
        }
        updateTile()
        return true
    }

    @VisibleForTesting
    internal fun updateTile() {
        val tile = qsTile ?: return
        val settings = SettingsStore(this)
        val volume = controller.volume(AudioStream.Media)
        tile.label = getString(R.string.tile_label)
        val output = controller.output()?.displayName(this)
        val preset = matchingPreset(
            PresetStore(this).all(),
            PRESET_STREAMS.associateWith(controller::volume),
            settings.lastTileApply?.preset,
        )?.let { getString(it.label) }
        tile.subtitle = tileSubtitle(volume.percent, output, preset)
        tile.contentDescription = when {
            preset != null && output != null -> getString(R.string.tile_description_preset_output, preset, volume.percent, output)
            preset != null -> getString(R.string.tile_description_preset, preset, volume.percent)
            output != null -> getString(R.string.tile_description_output, volume.percent, output)
            else -> getString(R.string.tile_description, volume.percent)
        }
        tile.state = if (volume.percent > 0) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.icon = Icon.createWithResource(this, if (volume.percent > 0) R.drawable.ic_volume else R.drawable.ic_volume_off)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // A tile with a PendingIntent never calls onClick.
            tile.activityLaunchForClick =
                if (settings.tilePresets().isEmpty()) activityPendingIntent(VolumeDialogActivity.intent(this)) else null
        }
        tile.updateTile()
    }

    companion object {
        private const val SETTLE_MS = 400L

        /**
         * Asks Quick Settings to let the tile update after a setting changed. Android honours it
         * for some tiles only; the others update when Quick Settings next opens.
         */
        fun requestUpdate(context: Context) {
            runCatching { TileService.requestListeningState(context, ComponentName(context, VolumeTileService::class.java)) }
        }
    }
}
