// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.audio

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.database.ContentObserver
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaRouter
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibratorManager
import android.provider.Settings
import androidx.core.content.ContextCompat

/** Outcome of a volume change. */
enum class SetResult { Done, NeedsPolicyAccess }

/**
 * Reads and sets stream volumes, and reports changes while someone listens. Holds no
 * background state: [observe] registers its receivers only until the returned handle is
 * closed (see adr/0002-quick-settings-volume-dialog.md, criterion 9).
 */
class VolumeController(private val context: Context) : VolumeBackend {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)

    override fun volume(stream: AudioStream): StreamVolume = StreamVolume(
        index = audio.getStreamVolume(stream.streamType),
        min = audio.getStreamMinVolume(stream.streamType),
        max = audio.getStreamMaxVolume(stream.streamType),
    )

    override val volumeFixed: Boolean get() = audio.isVolumeFixed

    override fun isDndBlocking(stream: AudioStream): Boolean =
        dndBlocks(stream, notifications.currentInterruptionFilter, notifications.isNotificationPolicyAccessGranted)

    override fun ringerMode(): RingerMode = when (audio.ringerMode) {
        AudioManager.RINGER_MODE_SILENT -> RingerMode.Silent
        AudioManager.RINGER_MODE_VIBRATE -> RingerMode.Vibrate
        else -> RingerMode.Ring
    }

    /**
     * Android refuses to enter or leave silent without notification policy access, because
     * that switches Do Not Disturb (see adr/0011-ringer-mode-from-the-ring-icon.md).
     */
    override fun setRingerMode(mode: RingerMode): SetResult = try {
        audio.ringerMode = when (mode) {
            RingerMode.Ring -> AudioManager.RINGER_MODE_NORMAL
            RingerMode.Vibrate -> AudioManager.RINGER_MODE_VIBRATE
            RingerMode.Silent -> AudioManager.RINGER_MODE_SILENT
        }
        SetResult.Done
    } catch (_: SecurityException) {
        SetResult.NeedsPolicyAccess
    }

    override val hasVibrator: Boolean
        get() = context.getSystemService(VibratorManager::class.java)?.defaultVibrator?.hasVibrator() == true

    override fun inCall(): Boolean = audio.mode.let {
        it == AudioManager.MODE_IN_CALL || it == AudioManager.MODE_IN_COMMUNICATION
    }

    /**
     * Sets [stream] to [index] without showing the system volume panel. Ring and
     * notification carry the ringer-mode flag, as Android's own panel does, so that raising
     * them leaves silent or vibrate and lowering ring to its minimum goes to vibrate.
     */
    override fun setVolume(stream: AudioStream, index: Int): SetResult {
        if (isDndBlocking(stream)) return SetResult.NeedsPolicyAccess
        val flags = if (stream.touchesRingerMode) AudioManager.FLAG_ALLOW_RINGER_MODES else 0
        return try {
            audio.setStreamVolume(stream.streamType, volume(stream).clamp(index), flags)
            SetResult.Done
        } catch (_: SecurityException) {
            // Android refuses ringer-mode changes during Do Not Disturb without policy access.
            SetResult.NeedsPolicyAccess
        }
    }

    /**
     * The output media plays on. From Android 13 it comes from the audio routing (cheap, and
     * it tells a speaker from headphones); before, from the selected [MediaRouter] route and what is plugged in.
     */
    override fun output(): Output? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            audio.getAudioDevicesForAttributes(attributes).firstOrNull()?.let { device ->
                outputOf(device.type, device.productName?.toString())
            }
        } else {
            val route = context.getSystemService(MediaRouter::class.java)
                .getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_AUDIO)
            val kind = outputKindForRoute(route.deviceType)
            outputForRoute(
                Output(kind, route.getName(context)?.toString()?.takeIf { kind != OutputKind.Phone }),
                audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { outputOf(it.type, it.productName?.toString()) },
            )
        }
    }.getOrNull()

    /**
     * Calls [onChange] on the main thread when a volume, the output device, the ringer mode,
     * the audio mode (a call) or the Do Not Disturb state changes. Close the returned handle to stop listening.
     */
    fun observe(onChange: () -> Unit): AutoCloseable {
        val main = Handler(Looper.getMainLooper())
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = onChange()
        }
        val filter = IntentFilter().apply {
            addAction(VOLUME_CHANGED_ACTION)
            addAction(STREAM_MUTE_CHANGED_ACTION)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(NotificationManager.ACTION_NOTIFICATION_POLICY_ACCESS_GRANTED_CHANGED)
        }
        // System broadcasts reach a not-exported receiver.
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        val devices = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>?) = onChange()
            override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>?) = onChange()
        }
        audio.registerAudioDeviceCallback(devices, main)
        // The volume settings are rows of Settings.System; a change made by any app, or by
        // Android itself (the ring volume following the notification volume, say), shows here
        // even when the broadcast above is late or not sent.
        val settings = object : ContentObserver(main) {
            override fun onChange(selfChange: Boolean) = onChange()
        }
        context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, settings)
        val mode = AudioManager.OnModeChangedListener { onChange() }
        audio.addOnModeChangedListener(ContextCompat.getMainExecutor(context), mode)
        return AutoCloseable {
            audio.removeOnModeChangedListener(mode)
            context.contentResolver.unregisterContentObserver(settings)
            audio.unregisterAudioDeviceCallback(devices)
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    companion object {
        // Sent by AudioService on every volume change; not in the public SDK constants,
        // but a plain system broadcast that needs no permission.
        const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"
        const val STREAM_MUTE_CHANGED_ACTION = "android.media.STREAM_MUTE_CHANGED_ACTION"

        /** This app's own switch where the phone has a page for it (not a public constant), else the list of apps. */
        fun policyAccessIntent(context: Context): Intent {
            val own = Intent("android.settings.NOTIFICATION_POLICY_ACCESS_DETAIL_SETTINGS", Uri.fromParts("package", context.packageName, null))
            return if (own.resolveActivity(context.packageManager) != null) own else Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        }

        fun soundSettingsIntent(): Intent = Intent(Settings.ACTION_SOUND_SETTINGS)
    }
}
