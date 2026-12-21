// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeModelTest {
    /** Behaves like AudioManager: ranges per stream, and a ceiling Android may impose. */
    private class FakeBackend(var ceiling: Int = Int.MAX_VALUE, var ignore: Boolean = false) : VolumeBackend {
        val indexes = mutableMapOf(
            AudioStream.Media to 5, AudioStream.Ring to 3, AudioStream.Notification to 3, AudioStream.Alarm to 4,
        )
        val blocked = mutableSetOf<AudioStream>()
        override val volumeFixed = false

        override fun volume(stream: AudioStream) =
            StreamVolume(indexes.getValue(stream), if (stream == AudioStream.Alarm) 1 else 0, if (stream == AudioStream.Media) 25 else 7)

        override fun setVolume(stream: AudioStream, index: Int): SetResult {
            if (stream in blocked) return SetResult.NeedsPolicyAccess
            if (!ignore) indexes[stream] = volume(stream).clamp(index).coerceAtMost(ceiling)
            return SetResult.Done
        }

        override fun isDndBlocking(stream: AudioStream) = stream in blocked
        override fun output(): Output? = Output(OutputKind.Phone, null)
    }

    private class FakeMemory : MuteMemory {
        val saved = mutableMapOf<AudioStream, Int>()
        override fun recall(stream: AudioStream) = saved[stream]
        override fun remember(stream: AudioStream, percent: Int) { saved[stream] = percent }
    }

    private val backend = FakeBackend()
    private val memory = FakeMemory()
    private val model = VolumeModel(backend, memory)

    @Test
    fun theShownVolumeIsWhatAndroidHolds() {
        backend.ceiling = 12
        assertEquals(12, model.set(AudioStream.Media, 20))
        assertEquals(12, model.volume(AudioStream.Media).index)
    }

    @Test
    fun anIgnoredRequestChangesNothing() {
        backend.ignore = true
        assertEquals(5, model.set(AudioStream.Media, 20))
        assertEquals(5, model.volume(AudioStream.Media).index)
    }

    @Test
    fun anExternalChangeShowsAfterARefresh() {
        backend.indexes[AudioStream.Ring] = 6
        assertEquals(3, model.volume(AudioStream.Ring).index)
        model.refresh()
        assertEquals(6, model.volume(AudioStream.Ring).index)
    }

    @Test
    fun theVolumeKeysMoveTheSelectedStreamOneStepAndStopAtTheEnds() {
        model.selected = AudioStream.Ring
        model.step(+1)
        assertEquals(4, backend.indexes.getValue(AudioStream.Ring))
        assertEquals(5, backend.indexes.getValue(AudioStream.Media))
        repeat(20) { model.step(-1) }
        assertEquals(0, backend.indexes.getValue(AudioStream.Ring))
        model.selected = AudioStream.Alarm
        repeat(20) { model.step(-1) }
        assertEquals(1, backend.indexes.getValue(AudioStream.Alarm))
    }

    @Test
    fun muteGoesToTheMinimumAndUnmuteReturnsToTheSameLevel() {
        backend.indexes[AudioStream.Media] = 10
        model.refresh()
        model.toggleMute(AudioStream.Media)
        assertEquals(0, backend.indexes.getValue(AudioStream.Media))
        assertEquals(40, memory.saved[AudioStream.Media])
        model.toggleMute(AudioStream.Media)
        assertEquals(10, backend.indexes.getValue(AudioStream.Media))
    }

    @Test
    fun unmuteRemembersTheLevelAcrossDialogs() {
        backend.indexes[AudioStream.Media] = 15
        model.refresh()
        model.toggleMute(AudioStream.Media)
        val later = VolumeModel(backend, memory)
        later.toggleMute(AudioStream.Media)
        assertEquals(15, backend.indexes.getValue(AudioStream.Media))
    }

    @Test
    fun unmuteWithoutMemoryGoesToHalfAndAlwaysAboveTheMinimum() {
        backend.indexes[AudioStream.Media] = 0
        backend.indexes[AudioStream.Alarm] = 1
        model.refresh()
        model.toggleMute(AudioStream.Media)
        assertEquals(13, backend.indexes.getValue(AudioStream.Media))
        model.toggleMute(AudioStream.Alarm)
        assertTrue(backend.indexes.getValue(AudioStream.Alarm) > 1)
    }

    @Test
    fun doNotDisturbMarksTheStreamBlockedAndKeepsItsVolume() {
        backend.blocked += AudioStream.Ring
        model.refresh()
        assertTrue(AudioStream.Ring in model.blocked)
        model.set(AudioStream.Ring, 0)
        assertEquals(3, backend.indexes.getValue(AudioStream.Ring))
        assertFalse(AudioStream.Media in model.blocked)
    }

    @Test
    fun anInteractionIsSignalledForTheAutoDismiss() {
        model.set(AudioStream.Media, 7)
        assertTrue(model.activity.tryReceive().isSuccess)
    }
}
