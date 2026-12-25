// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.tile

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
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
import io.github.micheledg.openvolume.audio.RingerMode
import io.github.micheledg.openvolume.audio.StreamVolume
import io.github.micheledg.openvolume.audio.TileApply
import io.github.micheledg.openvolume.audio.VolumeController
import io.github.micheledg.openvolume.audio.applyAndCheck
import io.github.micheledg.openvolume.audio.deviceKey
import io.github.micheledg.openvolume.audio.matchingPreset
import io.github.micheledg.openvolume.audio.nextPreset
import io.github.micheledg.openvolume.audio.presetIndexes
import io.github.micheledg.openvolume.audio.tileSubtitle
import io.github.micheledg.openvolume.audio.without
import io.github.micheledg.openvolume.settings.SettingsStore
import io.github.micheledg.openvolume.ui.Haptics
import io.github.micheledg.openvolume.ui.Startup
import io.github.micheledg.openvolume.ui.displayName
import io.github.micheledg.openvolume.ui.label
import io.github.micheledg.openvolume.ui.VolumeDialogActivity
import io.github.micheledg.openvolume.ui.icon
import io.github.micheledg.openvolume.ui.volumeIcon
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * The Volume tile (see adr/0002-quick-settings-volume-dialog.md). Its subtitle shows the
 * preset in force, or the media volume, and the active output. A tap applies the next preset
 * with Quick Settings left open (see adr/0014-tile-tap-cycles-presets.md); with no preset
 * chosen for the tile it closes Quick Settings and opens the volume panel. It listens for
 * changes only between onStartListening and onStopListening.
 */
class VolumeTileService : TileService() {
    private val controller by lazy { VolumeController(this) }
    private val timed by lazy { TimedBackend(controller) }
    private val main = Handler(Looper.getMainLooper())
    private var listening: AutoCloseable? = null
    private var starting = false
    private var started = false
    private var foreground = false

    /** What Android held when it was last read. */
    private var state: State? = null

    /** The preset the taps ask for, from the tap until Android has it; the tile shows it meanwhile. */
    @Volatile
    private var target: Preset? = null
    private var applying = false

    /** Android can take seconds to answer a volume call, so those of a tap leave the main thread free. */
    @VisibleForTesting
    internal var background: Executor = worker

    /** When Quick Settings connected and this service was ready for a tap; 0 after the first one. */
    private var readyAt = 0L
    private var connected = true
    private var nudgeUntil = 0L

    /**
     * Quick Settings stays connected to three app tiles at a time. With more of them, a tile that
     * just changed is the first to be let go, and a tap on it waits, up to five seconds, until
     * Quick Settings next thinks about whom to connect to; it does so whenever a tile is updated,
     * and a tile with a tap waiting goes first. So for a moment after a tap, while disconnected,
     * this service keeps sending its tile: the next tap is answered at once instead of late (see
     * adr/0014-tile-tap-cycles-presets.md).
     */
    private fun nudge() {
        main.removeCallbacksAndMessages(NUDGE)
        if (connected || SystemClock.elapsedRealtime() > nudgeUntil) return
        qsTile?.updateTile()
        main.postDelayed({ nudge() }, NUDGE, NUDGE_MS)
    }

    // A burst of volume events (a drag) refreshes the tile once.
    private val refresh = Runnable {
        if (target != null) return@Runnable
        background.execute {
            val now = read()
            onMain {
                if (target == null) show(now)
            }
        }
    }

    private class State(
        val volumes: Map<AudioStream, StreamVolume>,
        val ringer: RingerMode,
        val output: Output?,
        val presets: List<Preset>,
    )

    override fun onBind(intent: Intent?): IBinder? {
        connected()
        return super.onBind(intent)
    }

    override fun onRebind(intent: Intent?) {
        connected()
        super.onRebind(intent)
    }

    /** Quick Settings let this tile go; it is closed, or it has other app tiles to serve. */
    override fun onUnbind(intent: Intent?): Boolean {
        super.onUnbind(intent)
        connected = false
        TapLog.add("disconnected")
        nudge()
        // For onRebind.
        return true
    }

    private fun connected() {
        connected = true
        // A tap that comes after a nudge did not wait.
        readyAt = if (SystemClock.elapsedRealtime() <= nudgeUntil) 0 else SystemClock.elapsedRealtime()
        TapLog.add("connected")
    }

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
        if (readyAt != 0L) readyAt = SystemClock.elapsedRealtime()
    }

    override fun onStopListening() {
        main.removeCallbacks(refresh)
        listening?.close()
        listening = null
        // Quick Settings closed: no other tap is coming.
        nudgeUntil = 0
        if (!foreground && !starting && target == null) stop()
        super.onStopListening()
    }

    override fun onDestroy() {
        main.removeCallbacks(refresh)
        main.removeCallbacksAndMessages(NUDGE)
        main.removeCallbacksAndMessages(LEAVE)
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
        noteWait()
        if (SettingsStore(this).tilePresets().isNotEmpty()) return cyclePreset()
        Startup.tapped()
        tryStartActivity(VolumeDialogActivity.intent(this))
    }

    /**
     * A tap that comes together with the connection was waiting for it; a finger is not that fast.
     * The settings say how to avoid it when it happens often.
     */
    private fun noteWait() {
        val ready = readyAt.takeIf { it != 0L } ?: return
        readyAt = 0
        val waited = SystemClock.elapsedRealtime() - ready < WAITED_MS
        if (waited) TapLog.add("the tap waited for the connection")
        SettingsStore(this).noteTap(waited)
    }

    /**
     * Moves on to the next preset with Quick Settings left open: the tile shows it at once and
     * the volumes follow. Every tap counts, from the preset the tile shows; when taps come faster
     * than Android changes the volumes, only the last preset asked for is applied.
     *
     * Android 17 ignores volume changes from an app with neither a visible activity nor a
     * foreground service, so from Android 16, which already reports them, the service is in the
     * foreground while taps come in, and a moment longer so that a series of taps starts it once.
     * The start is allowed because the tap is the user's.
     */
    private fun cyclePreset() {
        main.removeCallbacksAndMessages(LEAVE)
        nudgeUntil = SystemClock.elapsedRealtime() + SERIES_MS
        val now = state?.takeIf { listening != null || target != null } ?: read().also { state = it }
        val asked = target
        val device = now.output?.deviceKey
        val last = if (asked != null) TileApply(asked.id, presetIndexes(now.volumes), device) else SettingsStore(this).lastTileApply
        val next = nextPreset(now.presets, SettingsStore(this).tilePresets(), now.volumes, last, now.ringer, device) ?: return linger()
        TapLog.add("tap: ${next.id}")
        target = next
        render()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA || foreground) {
            Haptics.tap(this)
            return applyTarget()
        }
        if (starting) return
        starting = true
        try {
            startForegroundService(Intent(this, VolumeTileService::class.java))
        } catch (e: IllegalStateException) {
            starting = false
            Log.w("OpenVolume", "no foreground service: ${e.message}")
            applyTarget()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        starting = false
        started = true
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
            foreground = true
        } catch (e: IllegalStateException) {
            Log.w("OpenVolume", "not in the foreground: ${e.message}")
        }
        // Android drops a vibration from the background, so the first tap is felt from here.
        Haptics.tap(this)
        applyTarget()
        return START_NOT_STICKY
    }

    /**
     * Applies [target] on the worker. The audio service can learn a moment late that this one is
     * in the foreground, hence more than one attempt, and more over the lock screen, where there
     * is no other way (see [applied]).
     */
    private fun applyTarget() {
        val preset = target ?: return linger()
        if (applying) return
        applying = true
        val attempts = when {
            overLockScreen() -> LOCKED_ATTEMPTS
            foreground -> ATTEMPTS
            else -> 1
        }
        background.execute {
            val start = SystemClock.elapsedRealtime()
            var left = attempts
            var done = timed.applyAndCheck(preset)
            while (!done && --left > 0 && target === preset) {
                SystemClock.sleep(RETRY_MS)
                done = timed.applyAndCheck(preset)
            }
            val now = read()
            TapLog.add("${preset.id} ${if (done) "applied" else "refused"} in ${SystemClock.elapsedRealtime() - start} ms, ${attempts - left + 1} tries")
            onMain { applied(preset, done, now) }
        }
    }

    /**
     * When Android does not take the change at all, the transparent activity applies the preset,
     * which closes the shade. Not over the lock screen, where opening an activity asks to unlock
     * the phone: there the volumes stay as they are.
     */
    private fun applied(preset: Preset, done: Boolean, now: State) {
        applying = false
        state = now
        // Another tap came meanwhile.
        if (target !== preset) return applyTarget()
        target = null
        val settings = SettingsStore(this)
        if (done) {
            settings.lastTileApply = TileApply(preset.id, presetIndexes(now.volumes), now.output?.deviceKey)
        } else if (overLockScreen()) {
            Log.w("OpenVolume", "${preset.id} not taken in full while locked")
        } else {
            // The activity records what Android held once it has applied the preset.
            settings.lastTileApply = TileApply(preset.id)
            tryStartActivity(VolumeDialogActivity.presetIntent(this, preset.id))
        }
        render()
        linger()
    }

    private fun linger() {
        main.removeCallbacksAndMessages(LEAVE)
        main.postDelayed({ leave() }, LEAVE, LINGER_MS)
    }

    private fun onMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) action() else main.post(action)
    }

    private fun overLockScreen() = getSystemService(KeyguardManager::class.java).isKeyguardLocked

    /** Out of the foreground at once, but started until no other tap of the series is expected. */
    private fun leave() {
        foreground = false
        TapLog.save(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        val rest = nudgeUntil - SystemClock.elapsedRealtime()
        if (rest <= 0) stop() else main.postDelayed({ stop() }, LEAVE, rest)
    }

    private fun stop() {
        if (!started) return
        started = false
        main.removeCallbacksAndMessages(LEAVE)
        stopSelf()
    }

    private fun read(): State {
        val output = timed.output()
        val blocked = PRESET_STREAMS.filterTo(mutableSetOf(), timed::isDndBlocking)
        return State(
            volumes = PRESET_STREAMS.associateWith(timed::volume),
            ringer = timed.ringerMode(),
            output = output,
            presets = PresetStore(this).all(output).map { it.without(blocked) },
        )
    }

    /** Reads the volumes and shows them. */
    @VisibleForTesting
    internal fun updateTile() = show(read())

    private fun show(now: State) {
        state = now
        render()
    }

    /** Shows the preset asked for, or the state last read. */
    private fun render() {
        val tile = qsTile ?: return
        val now = state ?: return
        val settings = SettingsStore(this)
        val asked = target
        val percent = asked?.levels?.get(AudioStream.Media) ?: now.volumes.getValue(AudioStream.Media).percent
        val output = now.output?.displayName(this)
        val match = asked ?: matchingPreset(now.presets, now.volumes, now.ringer, settings.lastTileApply?.preset)
        val preset = match?.let { getString(it.label) }
        // A small tile shows nothing but its icon and colour, so these two tell where the phone
        // is: a preset by its own icon, lit; a level set by hand, dim.
        val cycles = settings.tilePresets().isNotEmpty()
        val lit = if (cycles) match != null else percent > 0
        val look = Look(
            label = getString(R.string.tile_label),
            subtitle = tileSubtitle(percent, output, preset),
            description = when {
                preset != null && output != null -> getString(R.string.tile_description_preset_output, preset, percent, output)
                preset != null -> getString(R.string.tile_description_preset, preset, percent)
                output != null -> getString(R.string.tile_description_output, percent, output)
                else -> getString(R.string.tile_description, percent)
            },
            state = if (lit) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE,
            icon = match?.icon ?: volumeIcon(percent),
            // A tile with a PendingIntent never calls onClick.
            launch = if (cycles || Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) null else activityPendingIntent(VolumeDialogActivity.intent(this)),
        )
        // Each update puts the tile last in line for a connection to Quick Settings (see nudge).
        if (look == tile.look()) return
        tile.label = look.label
        tile.subtitle = look.subtitle
        tile.contentDescription = look.description
        tile.state = look.state
        tile.icon = Icon.createWithResource(this, look.icon)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) tile.activityLaunchForClick = look.launch
        tile.updateTile()
    }

    /** What a tile shows and does. */
    private data class Look(
        val label: String,
        val subtitle: String,
        val description: String,
        val state: Int,
        val icon: Int,
        val launch: PendingIntent?,
    )

    /** What Quick Settings has now; null when this app did not draw it. */
    private fun Tile.look(): Look? {
        val icon = icon?.takeIf { it.type == Icon.TYPE_RESOURCE } ?: return null
        return Look(
            label = label?.toString() ?: return null,
            subtitle = subtitle?.toString() ?: return null,
            description = contentDescription?.toString() ?: return null,
            state = state,
            icon = icon.resId,
            // Before Android 14 a tap always comes to this service.
            launch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) activityLaunchForClick else null,
        )
    }

    companion object {
        /** One thread for every tile service of the process, so that changes stay in order. */
        private val worker: Executor by lazy {
            Executors.newSingleThreadExecutor { Thread(it, "openvolume-tile").apply { isDaemon = true } }
        }
        private const val SETTLE_MS = 400L
        private const val ATTEMPTS = 3
        private const val LOCKED_ATTEMPTS = 8
        private const val RETRY_MS = 80L
        private const val LINGER_MS = 1500L

        /** How long after a tap another one of the same series may come. */
        @VisibleForTesting
        internal const val SERIES_MS = 10_000L
        @VisibleForTesting
        internal const val NUDGE_MS = 200L
        private const val WAITED_MS = 150L
        private val LEAVE = Any()
        private val NUDGE = Any()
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
