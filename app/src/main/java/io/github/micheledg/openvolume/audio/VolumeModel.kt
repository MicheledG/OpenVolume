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
    fun forget(stream: AudioStream)
}

/**
 * What the dialog shows: the volumes Android holds, always read back from [backend] after a
 * change, so a slider never shows a value Android did not accept (see
 * adr/0008-real-volume-and-fresh-tile.md).
 */
class VolumeModel(
    private val backend: VolumeBackend,
    private val memory: MuteMemory,
    private val order: List<AudioStream> = DEFAULT_STREAM_ORDER,
    private val callLast: Boolean = false,
) {
    var inCall by mutableStateOf(backend.inCall())
        private set

    /** The streams on offer; the call volume is one only during a call. */
    val streams: List<AudioStream> get() = streamsFor(inCall, order, callLast)
    var selected by mutableStateOf(if (inCall) AudioStream.Call else AudioStream.Media)
    var volumes by mutableStateOf(readVolumes())
        private set
    var ringer by mutableStateOf(backend.ringerMode())
        private set

    /** Android refused silent: the next tap on the ring icon goes back to ringing instead. */
    var silentRefused by mutableStateOf(false)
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
        val call = backend.inCall()
        if (call != inCall) {
            inCall = call
            // A call that starts takes over the panel; when it ends, its stream goes away.
            if (call) selected = AudioStream.Call else if (selected == AudioStream.Call) selected = AudioStream.Media
        }
        volumes = readVolumes()
        blocked = readBlocked()
        val mode = backend.ringerMode()
        if (mode != ringer) silentRefused = false
        ringer = mode
        // A phone that rings at an audible level makes a level saved earlier obsolete.
        val ring = volume(AudioStream.Ring)
        if (mode == RingerMode.Ring && ring.index > ring.min && memory.recall(AudioStream.Ring) != null) {
            memory.forget(AudioStream.Ring)
        }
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

    /** Applies [preset]; true when Do Not Disturb kept a stream or the ringer mode as it was. */
    fun applyPreset(preset: Preset): Boolean {
        val result = backend.apply(preset)
        refresh()
        // With Do Not Disturb off, only silent can be refused: that is a ringer mode out of
        // reach, not a volume.
        val (dnd, other) = result.blocked.partition { backend.isDndBlocking(it) }
        blocked = blocked + dnd
        if (preset.silent && AudioStream.Ring in other) silentRefused = true
        touch()
        return result.blocked.isNotEmpty()
    }

    /** Moves the selected stream by [steps] (the volume keys). */
    fun step(steps: Int) {
        val now = volume(selected)
        set(selected, now.clamp(now.index + steps))
    }

    /**
     * The ring icon: ring, then vibrate, then silent, then ring again at the level it had
     * (see adr/0011-ringer-mode-from-the-ring-icon.md).
     */
    fun cycleRinger() {
        refresh()
        if (AudioStream.Ring in blocked) return touch()
        val current = ringer
        val next = if (current == RingerMode.Vibrate && silentRefused) RingerMode.Ring else current.next(backend.hasVibrator)
        val ring = volume(AudioStream.Ring)
        val saved = memory.recall(AudioStream.Ring)
        val leaving = if (current == RingerMode.Ring && ring.index > ring.min) ring.percent.coerceAtLeast(1) else null
        val result = backend.setRingerMode(next)
        if (result == SetResult.Done) {
            if (next == RingerMode.Ring) {
                val now = backend.volume(AudioStream.Ring)
                val percent = saved ?: DEFAULT_UNMUTE_PERCENT.takeIf { now.index <= now.min }
                if (percent != null) backend.setVolume(AudioStream.Ring, now.indexFor(percent).coerceAtLeast(now.min + 1))
            }
        }
        refresh()
        // Saved after the read-back, which may still see the phone ringing at this level.
        if (result == SetResult.Done && leaving != null) memory.remember(AudioStream.Ring, leaving)
        silentRefused = result == SetResult.NeedsPolicyAccess && next == RingerMode.Silent
        touch()
    }

    /**
     * Mutes at the stream's minimum, remembering the level; unmutes to that level. The ring
     * icon cycles the ringer mode instead, and a volume still heard at its minimum cannot be muted.
     */
    fun toggleMute(stream: AudioStream) {
        if (stream == AudioStream.Ring) return cycleRinger()
        val now = volume(stream)
        if (!stream.canMute(now)) return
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
