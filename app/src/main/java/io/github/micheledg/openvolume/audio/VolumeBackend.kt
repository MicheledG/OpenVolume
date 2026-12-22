// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.audio

/** What the dialog needs from Android's audio system; [VolumeController] is the real one. */
interface VolumeBackend {
    /** The volume Android holds for [stream] right now. */
    fun volume(stream: AudioStream): StreamVolume

    /** Asks Android to set [stream] to [index]; read the result back with [volume]. */
    fun setVolume(stream: AudioStream, index: Int): SetResult

    /** The ringer mode Android holds right now. */
    fun ringerMode(): RingerMode

    /** Asks Android to change the ringer mode; read the result back with [ringerMode]. */
    fun setRingerMode(mode: RingerMode): SetResult

    val hasVibrator: Boolean

    /** True while a phone or internet call holds the audio. */
    fun inCall(): Boolean

    /** True while Do Not Disturb stops this app from changing [stream]. */
    fun isDndBlocking(stream: AudioStream): Boolean

    /** True on a device whose volume is fixed (some HDMI and line outputs): sliders do nothing. */
    val volumeFixed: Boolean

    /** The output media plays on, or null if it cannot be told. */
    fun output(): Output?
}
