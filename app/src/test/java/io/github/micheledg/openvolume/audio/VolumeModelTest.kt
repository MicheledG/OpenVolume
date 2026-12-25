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
            AudioStream.Call to 4,
        )
        var mode = RingerMode.Ring
        var vibrator = true
        var call = false
        /** Android's rule: entering or leaving silent needs notification policy access. */
        var policyAccess = true
        val blocked = mutableSetOf<AudioStream>()
        override val volumeFixed = false

        override fun volume(stream: AudioStream) =
            StreamVolume(
                indexes.getValue(stream),
                if (stream == AudioStream.Alarm || stream == AudioStream.Call) 1 else 0,
                if (stream == AudioStream.Media) 25 else 7,
            )

        override fun setVolume(stream: AudioStream, index: Int): SetResult {
            if (stream in blocked) return SetResult.NeedsPolicyAccess
            if (!ignore) indexes[stream] = volume(stream).clamp(index).coerceAtMost(ceiling)
            return SetResult.Done
        }

        override fun ringerMode() = mode

        // Like Android: leaving ring takes the ring volume to zero.
        override fun setRingerMode(mode: RingerMode): SetResult {
            if (!policyAccess && (mode == RingerMode.Silent || this.mode == RingerMode.Silent)) return SetResult.NeedsPolicyAccess
            this.mode = mode
            if (mode != RingerMode.Ring) indexes[AudioStream.Ring] = 0
            return SetResult.Done
        }

        override val hasVibrator get() = vibrator
        override fun inCall() = call
        override fun isDndBlocking(stream: AudioStream) = stream in blocked
        override fun output(): Output? = Output(OutputKind.Phone, null)
    }

    private class FakeMemory : MuteMemory {
        val saved = mutableMapOf<AudioStream, Int>()
        override fun recall(stream: AudioStream) = saved[stream]
        override fun remember(stream: AudioStream, percent: Int) { saved[stream] = percent }
        override fun forget(stream: AudioStream) { saved.remove(stream) }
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
        model.refresh()
        model.toggleMute(AudioStream.Media)
        assertEquals(13, backend.indexes.getValue(AudioStream.Media))
        // One percent of a short range still has to be heard.
        backend.indexes[AudioStream.Notification] = 0
        memory.saved[AudioStream.Notification] = 1
        model.refresh()
        model.toggleMute(AudioStream.Notification)
        assertEquals(1, backend.indexes.getValue(AudioStream.Notification))
    }

    /** Its minimum still sounds, so a tap must neither lower it nor call it muted. */
    @Test
    fun anAlarmThatIsNeverSilentCannotBeMuted() {
        model.toggleMute(AudioStream.Alarm)
        assertEquals(4, backend.indexes.getValue(AudioStream.Alarm))
        assertEquals(14, AudioStream.Alarm.percentOf(StreamVolume(1, 1, 7)))
        assertFalse(AudioStream.Alarm.canMute(StreamVolume(1, 1, 7)))
        assertTrue(AudioStream.Alarm.canMute(StreamVolume(0, 0, 7)))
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

    @Test
    fun theRingIconGoesThroughVibrateAndSilentBackToTheSameLevel() {
        backend.indexes[AudioStream.Ring] = 5
        model.refresh()
        model.toggleMute(AudioStream.Ring)
        assertEquals(RingerMode.Vibrate, model.ringer)
        model.toggleMute(AudioStream.Ring)
        assertEquals(RingerMode.Silent, model.ringer)
        model.toggleMute(AudioStream.Ring)
        assertEquals(RingerMode.Ring, model.ringer)
        assertEquals(5, model.volume(AudioStream.Ring).index)
    }

    @Test
    fun theRingLevelIsRememberedAcrossDialogs() {
        backend.indexes[AudioStream.Ring] = 6
        model.refresh()
        model.cycleRinger()
        val later = VolumeModel(backend, memory)
        later.cycleRinger()
        later.cycleRinger()
        assertEquals(6, later.volume(AudioStream.Ring).index)
    }

    @Test
    fun aLevelSetOutsideThePanelReplacesTheRememberedOne() {
        backend.indexes[AudioStream.Ring] = 7
        model.refresh()
        model.cycleRinger()
        backend.mode = RingerMode.Ring
        backend.indexes[AudioStream.Ring] = 2
        model.refresh()
        assertEquals(null, memory.saved[AudioStream.Ring])
    }

    @Test
    fun aPhoneWithoutVibratorSkipsVibrate() {
        backend.vibrator = false
        model.cycleRinger()
        assertEquals(RingerMode.Silent, model.ringer)
        model.cycleRinger()
        assertEquals(RingerMode.Ring, model.ringer)
    }

    @Test
    fun refusedSilentSaysSoAndTheNextTapRings() {
        backend.policyAccess = false
        model.cycleRinger()
        model.cycleRinger()
        assertEquals(RingerMode.Vibrate, model.ringer)
        assertTrue(model.silentRefused)
        model.cycleRinger()
        assertEquals(RingerMode.Ring, model.ringer)
        assertFalse(model.silentRefused)
        assertEquals(3, model.volume(AudioStream.Ring).index)
    }

    @Test
    fun aSilentPresetRefusedSaysSoWithoutDisablingTheRing() {
        backend.policyAccess = false
        val silent = Preset("quiet", PRESET_STREAMS.associateWith { 0 }, silent = true)
        assertTrue(model.applyPreset(silent))
        assertTrue(model.silentRefused)
        assertFalse(AudioStream.Ring in model.blocked)
    }

    @Test
    fun doNotDisturbWithoutAccessKeepsTheRingerMode() {
        backend.blocked += AudioStream.Ring
        model.cycleRinger()
        assertEquals(RingerMode.Ring, backend.mode)
        assertTrue(AudioStream.Ring in model.blocked)
    }

    @Test
    fun theCallVolumeIsOfferedOnlyDuringACall() {
        assertFalse(AudioStream.Call in model.streams)
        assertEquals(AudioStream.Media, model.selected)
        backend.call = true
        val during = VolumeModel(backend, memory)
        assertEquals(AudioStream.Call, during.streams.first())
        assertEquals(AudioStream.Call, during.selected)
    }

    @Test
    fun aCallThatStartsWhileOpenTakesOverAndLeavesWhenItEnds() {
        model.selected = AudioStream.Alarm
        backend.call = true
        model.refresh()
        assertEquals(AudioStream.Call, model.selected)
        model.selected = AudioStream.Ring
        model.refresh()
        assertEquals("the user's choice stays during the call", AudioStream.Ring, model.selected)
        model.selected = AudioStream.Call
        backend.call = false
        model.refresh()
        assertEquals(AudioStream.Media, model.selected)
        assertFalse(AudioStream.Call in model.streams)
    }

    @Test
    fun theCallVolumeStopsAtItsMinimumAndCannotBeMuted() {
        backend.call = true
        model.refresh()
        model.toggleMute(AudioStream.Call)
        assertEquals(4, backend.indexes.getValue(AudioStream.Call))
        repeat(20) { model.step(-1) }
        assertEquals(1, backend.indexes.getValue(AudioStream.Call))
        assertEquals(14, AudioStream.Call.percentOf(model.volume(AudioStream.Call)))
    }
}
