// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.audio

import android.media.AudioManager
import android.app.NotificationManager

/**
 * The streams the dialog controls, in chip order. Media is the default. [Call] is shown,
 * first, only during a call (see adr/0012-call-volume-during-calls.md).
 */
enum class AudioStream(val streamType: Int) {
    Media(AudioManager.STREAM_MUSIC),
    Ring(AudioManager.STREAM_RING),
    Notification(AudioManager.STREAM_NOTIFICATION),
    Alarm(AudioManager.STREAM_ALARM),
    Call(AudioManager.STREAM_VOICE_CALL);

    /**
     * Ring and notification changes can change the ringer mode, which Android only allows
     * during Do Not Disturb to apps with notification policy access
     * (see adr/0002-quick-settings-volume-dialog.md, criterion 8).
     */
    val touchesRingerMode: Boolean get() = this == Ring || this == Notification

    /** The percentage to show for [volume]: one that never goes silent never reads 0 %. */
    fun percentOf(volume: StreamVolume): Int =
        if (canMute(volume)) volume.percent else Math.round(volume.index * 100f / volume.max)

    /**
     * Whether the least of [volume] is silence. A call, and on most phones the alarm, are still
     * heard at their minimum: showing them as muted would be wrong.
     */
    fun canMute(volume: StreamVolume): Boolean = volume.max <= 0 || this != Call && (this == Ring || volume.min <= 0)
}

/** The streams the user can put in order, in the default order. */
val DEFAULT_STREAM_ORDER: List<AudioStream> = AudioStream.entries.filter { it != AudioStream.Call }

/**
 * The order saved as comma-separated names (see adr/0015-order-of-the-volumes.md). Unknown
 * names, repeats and the call volume are dropped; streams not named follow in the default order.
 */
fun parseStreamOrder(saved: String?, default: List<AudioStream> = DEFAULT_STREAM_ORDER): List<AudioStream> {
    val named = saved.orEmpty().split(',').mapNotNull { name -> DEFAULT_STREAM_ORDER.firstOrNull { it.name == name } }
    return (named + default).distinct()
}

/**
 * The streams to offer, in [order]; the call volume, only during a call, comes first, or last
 * when the panel is at the right edge, so that it is where the thumb is.
 */
fun streamsFor(inCall: Boolean, order: List<AudioStream> = DEFAULT_STREAM_ORDER, callLast: Boolean = false): List<AudioStream> = when {
    !inCall -> order
    callLast -> order + AudioStream.Call
    else -> listOf(AudioStream.Call) + order
}

/** What the phone does with a call: rings, only vibrates, or neither. */
enum class RingerMode {
    Ring, Vibrate, Silent;

    /** The mode a tap on the ring icon asks for; a phone without a vibrator skips [Vibrate]. */
    fun next(hasVibrator: Boolean): RingerMode = when (this) {
        Ring -> if (hasVibrator) Vibrate else Silent
        Vibrate -> Silent
        Silent -> Ring
    }
}

/** One stream's volume: an index between [min] and [max], as AudioManager reports it. */
data class StreamVolume(val index: Int, val min: Int, val max: Int) {
    /** 0–100, rounded; a stream whose range is empty reads as 0. */
    val percent: Int
        get() = if (max <= min) 0 else ((index - min).coerceIn(0, max - min) * 100f / (max - min)).let { Math.round(it) }

    fun clamp(value: Int): Int = value.coerceIn(min, max)
}

/**
 * Whether Do Not Disturb blocks changing [stream]: DND is on (any interruption filter
 * other than ALL) and the app lacks notification policy access.
 */
fun dndBlocks(stream: AudioStream, interruptionFilter: Int, policyAccessGranted: Boolean): Boolean =
    stream.touchesRingerMode &&
        !policyAccessGranted &&
        interruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL &&
        interruptionFilter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN

/**
 * Tile subtitle: "Quiet · Pixel speaker" when the volumes are a preset's, else "40% · Pixel
 * speaker"; without the output when it is unknown.
 */
fun tileSubtitle(percent: Int, output: String?, preset: String? = null): String {
    val level = preset ?: "$percent%"
    return if (output.isNullOrBlank()) level else "$level · $output"
}
