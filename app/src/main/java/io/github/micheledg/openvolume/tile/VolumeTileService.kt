// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.tile

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.Looper
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import androidx.annotation.VisibleForTesting
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.Output
import io.github.micheledg.openvolume.audio.PRESET_STREAMS
import io.github.micheledg.openvolume.audio.Preset
import io.github.micheledg.openvolume.audio.PresetStore
import io.github.micheledg.openvolume.audio.TileApply
import io.github.micheledg.openvolume.audio.VolumeController
import io.github.micheledg.openvolume.audio.applyAndCheck
import io.github.micheledg.openvolume.audio.isHeadphones
import io.github.micheledg.openvolume.audio.matchingPreset
import io.github.micheledg.openvolume.audio.nextPreset
import io.github.micheledg.openvolume.audio.presetIndexes
import io.github.micheledg.openvolume.audio.tileSubtitle
import io.github.micheledg.openvolume.audio.without
import io.github.micheledg.openvolume.settings.SettingsStore
import io.github.micheledg.openvolume.ui.Startup
import io.github.micheledg.openvolume.ui.displayName
import io.github.micheledg.openvolume.ui.label
import io.github.micheledg.openvolume.ui.VolumeDialogActivity
import io.github.micheledg.openvolume.ui.icon
import io.github.micheledg.openvolume.ui.volumeIcon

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
    private var applying = false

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
        if (SettingsStore(this).tilePresets().isNotEmpty()) return cyclePreset()
        Startup.tapped()
        tryStartActivity(VolumeDialogActivity.intent(this))
    }

    /**
     * Applies the next preset with Quick Settings left open. Android 17 ignores volume changes
     * from an app with neither a visible activity nor a foreground service, so from Android 16,
     * which already reports them, the service is in the foreground for the moment it takes. The
     * start is allowed because the tap is the user's.
     */
    private fun cyclePreset() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return applyNext(attempts = 1)
        try {
            startForegroundService(Intent(this, VolumeTileService::class.java))
        } catch (e: IllegalStateException) {
            Log.w("OpenVolume", "no foreground service: ${e.message}")
            applyNext(attempts = 1)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, getString(R.string.tile_label), NotificationManager.IMPORTANCE_MIN),
            )
            val notification = Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_volume).build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIFICATION, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION, notification)
            }
        } catch (e: IllegalStateException) {
            Log.w("OpenVolume", "not in the foreground: ${e.message}")
        }
        applyNext(ATTEMPTS)
        return START_NOT_STICKY
    }

    /**
     * Everything runs on the main thread, so quick taps are handled one after the other; a tap
     * that comes while another waits for its next attempt is dropped.
     */
    private fun applyNext(attempts: Int) {
        if (applying) return
        val preset = nextPreset(
            presets(controller.output()),
            SettingsStore(this).tilePresets(),
            presetVolumes(),
            SettingsStore(this).lastTileApply,
            controller.ringerMode(),
        ) ?: return finishApply()
        applying = true
        attempt(preset, attempts)
    }

    /**
     * The audio service can learn a moment late that this one is in the foreground, hence more
     * than one attempt. When Android does not take the change at all, the transparent activity applies the preset, which closes the shade.
     */
    private fun attempt(preset: Preset, left: Int) {
        val settings = SettingsStore(this)
        if (controller.applyAndCheck(preset)) {
            settings.lastTileApply = TileApply(preset.id, presetIndexes(presetVolumes()))
        } else if (left > 1) {
            main.postDelayed({ attempt(preset, left - 1) }, RETRY_MS)
            return
        } else {
            // The activity records what Android held once it has applied the preset.
            settings.lastTileApply = TileApply(preset.id)
            tryStartActivity(VolumeDialogActivity.presetIntent(this, preset.id))
        }
        finishApply()
        updateTile()
    }

    private fun finishApply() {
        applying = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun presets(output: Output?) = PRESET_STREAMS.filterTo(mutableSetOf(), controller::isDndBlocking).let { blocked ->
        PresetStore(this).all(output.isHeadphones).map { it.without(blocked) }
    }

    private fun presetVolumes() = PRESET_STREAMS.associateWith(controller::volume)

    @VisibleForTesting
    internal fun updateTile() {
        val tile = qsTile ?: return
        val settings = SettingsStore(this)
        val volume = controller.volume(AudioStream.Media)
        tile.label = getString(R.string.tile_label)
        val playingOn = controller.output()
        val output = playingOn?.displayName(this)
        val match = matchingPreset(presets(playingOn), presetVolumes(), controller.ringerMode(), settings.lastTileApply?.preset)
        val preset = match?.let { getString(it.label) }
        tile.subtitle = tileSubtitle(volume.percent, output, preset)
        tile.contentDescription = when {
            preset != null && output != null -> getString(R.string.tile_description_preset_output, preset, volume.percent, output)
            preset != null -> getString(R.string.tile_description_preset, preset, volume.percent)
            output != null -> getString(R.string.tile_description_output, volume.percent, output)
            else -> getString(R.string.tile_description, volume.percent)
        }
        // A small tile shows nothing but its icon and colour, so these two tell where the phone
        // is: a preset by its own icon, lit; a level set by hand, dim.
        val cycles = settings.tilePresets().isNotEmpty()
        val lit = if (cycles) match != null else volume.percent > 0
        tile.state = if (lit) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.icon = Icon.createWithResource(this, match?.icon ?: volumeIcon(volume.percent))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // A tile with a PendingIntent never calls onClick.
            tile.activityLaunchForClick =
                if (!cycles) activityPendingIntent(VolumeDialogActivity.intent(this)) else null
        }
        tile.updateTile()
    }

    companion object {
        private const val SETTLE_MS = 400L
        private const val ATTEMPTS = 3
        private const val RETRY_MS = 80L
        private const val CHANNEL = "tile"
        private const val NOTIFICATION = 1

        /**
         * Asks Quick Settings to let the tile update after a setting changed. Android honours it
         * for some tiles only; the others update when Quick Settings next opens.
         */
        fun requestUpdate(context: Context) {
            runCatching { TileService.requestListeningState(context, ComponentName(context, VolumeTileService::class.java)) }
        }
    }
}
