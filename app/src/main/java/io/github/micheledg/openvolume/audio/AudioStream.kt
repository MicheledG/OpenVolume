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

    /**
     * The percentage to show for [volume]. The call volume has a minimum above zero at which
     * it is still audible, so it counts from zero and never reads 0 %.
     */
    fun percentOf(volume: StreamVolume): Int = when {
        this != Call -> volume.percent
        volume.max <= 0 -> 0
        else -> Math.round(volume.index * 100f / volume.max)
    }
}

/** The streams to offer: the call volume comes first, and only during a call. */
fun streamsFor(inCall: Boolean): List<AudioStream> = if (inCall) {
    listOf(AudioStream.Call) + AudioStream.entries.filter { it != AudioStream.Call }
} else {
    AudioStream.entries.filter { it != AudioStream.Call }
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

/** Tile subtitle: "40% · Pixel speaker", or just the percentage when the output is unknown. */
fun tileSubtitle(percent: Int, output: String?): String =
    if (output.isNullOrBlank()) "$percent%" else "$percent% · $output"
