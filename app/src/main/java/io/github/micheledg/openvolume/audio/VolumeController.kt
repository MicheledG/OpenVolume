// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.audio

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaRouter
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat

/** Outcome of a volume change. */
enum class SetResult { Done, NeedsPolicyAccess }

/**
 * Reads and sets stream volumes, and reports changes while someone listens. Holds no
 * background state: [observe] registers its receivers only until the returned handle is
 * closed (see adr/0002-quick-settings-volume-dialog.md, criterion 9).
 */
class VolumeController(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)

    fun volume(stream: AudioStream): StreamVolume = StreamVolume(
        index = audio.getStreamVolume(stream.streamType),
        min = audio.getStreamMinVolume(stream.streamType),
        max = audio.getStreamMaxVolume(stream.streamType),
    )

    fun isDndBlocking(stream: AudioStream): Boolean =
        dndBlocks(stream, notifications.currentInterruptionFilter, notifications.isNotificationPolicyAccessGranted)

    /** Sets [stream] to [index] without showing the system volume panel. */
    fun setVolume(stream: AudioStream, index: Int): SetResult {
        if (isDndBlocking(stream)) return SetResult.NeedsPolicyAccess
        return try {
            audio.setStreamVolume(stream.streamType, volume(stream).clamp(index), 0)
            SetResult.Done
        } catch (_: SecurityException) {
            // Android refuses ringer-mode changes during Do Not Disturb without policy access.
            SetResult.NeedsPolicyAccess
        }
    }

    /** Name of the route media plays on ("Phone", a headset's name), or null if unknown. */
    fun activeOutputName(): String? = runCatching {
        context.getSystemService(MediaRouter::class.java)
            .getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_AUDIO)
            .getName(context)
            ?.toString()
    }.getOrNull()

    /**
     * Calls [onChange] on the main thread when a volume, the output device, or the Do Not
     * Disturb state changes. Close the returned handle to stop listening.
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
        return AutoCloseable {
            audio.unregisterAudioDeviceCallback(devices)
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    companion object {
        // Sent by AudioService on every volume change; not in the public SDK constants,
        // but a plain system broadcast that needs no permission.
        const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"
        const val STREAM_MUTE_CHANGED_ACTION = "android.media.STREAM_MUTE_CHANGED_ACTION"

        fun policyAccessIntent(): Intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        fun soundSettingsIntent(): Intent = Intent(Settings.ACTION_SOUND_SETTINGS)
    }
}
