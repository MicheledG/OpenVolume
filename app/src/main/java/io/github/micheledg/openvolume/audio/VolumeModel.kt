// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.audio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.channels.Channel

/** Where a mute remembers the level to come back to, also after the dialog closed. */
interface MuteMemory {
    /** The percentage (1–100) saved for [stream], or null. */
    fun recall(stream: AudioStream): Int?
    fun remember(stream: AudioStream, percent: Int)
}

/**
 * What the dialog shows: the volumes Android holds, always read back from [backend] after a
 * change, so a slider never shows a value Android did not accept (see
 * adr/0008-real-volume-and-fresh-tile.md).
 */
class VolumeModel(private val backend: VolumeBackend, private val memory: MuteMemory) {
    var selected by mutableStateOf(AudioStream.Media)
    var volumes by mutableStateOf(readVolumes())
        private set
    var blocked by mutableStateOf(readBlocked())
        private set
    var output by mutableStateOf<Output?>(null)
        private set
    val volumeFixed: Boolean get() = backend.volumeFixed

    /** Signalled by every user interaction; the edge panels close when it stays quiet. */
    val activity = Channel<Unit>(Channel.CONFLATED)

    fun touch() {
        activity.trySend(Unit)
    }

    fun volume(stream: AudioStream): StreamVolume = volumes.getValue(stream)

    /** Re-reads every stream; call it when Android reports a change. */
    fun refresh() {
        volumes = readVolumes()
        blocked = readBlocked()
    }

    fun refreshOutput() {
        output = backend.output()
    }

    /**
     * Sets [stream] to [index], then reads Android's answer back. Returns the index Android
     * holds now, which differs from [index] when it clamped or ignored the request.
     */
    fun set(stream: AudioStream, index: Int): Int {
        val result = backend.setVolume(stream, index)
        refresh()
        if (result == SetResult.NeedsPolicyAccess) blocked = blocked + stream
        touch()
        return volume(stream).index
    }

    /** Moves the selected stream by [steps] (the volume keys). */
    fun step(steps: Int) {
        val now = volume(selected)
        set(selected, now.clamp(now.index + steps))
    }

    /** Mutes at the stream's minimum, remembering the level; unmutes to that level. */
    fun toggleMute(stream: AudioStream) {
        val now = volume(stream)
        if (now.index > now.min) {
            memory.remember(stream, now.percent.coerceAtLeast(1))
            set(stream, now.min)
        } else {
            val target = now.indexFor(memory.recall(stream) ?: DEFAULT_UNMUTE_PERCENT)
            set(stream, target.coerceAtLeast(now.min + 1).coerceAtMost(now.max))
        }
    }

    private fun readVolumes(): Map<AudioStream, StreamVolume> =
        AudioStream.entries.associateWith { backend.volume(it) }

    private fun readBlocked(): Set<AudioStream> = AudioStream.entries.filterTo(mutableSetOf()) { backend.isDndBlocking(it) }

    companion object {
        const val DEFAULT_UNMUTE_PERCENT = 50
    }
}
