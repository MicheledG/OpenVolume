// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TileCycleTest {
    private val presets = DEFAULT_PRESETS
    private val all = presets.map { it.id }.toSet()

    /** Volumes on a 0–10 range, so a preset's percentage divided by ten is its step. */
    private fun at(media: Int, ring: Int = media, notification: Int = ring) = mapOf(
        AudioStream.Media to StreamVolume(media, 0, 10),
        AudioStream.Ring to StreamVolume(ring, 0, 10),
        AudioStream.Notification to StreamVolume(notification, 0, 10),
    )

    private val quiet = at(2)
    private val normal = at(5, 6)
    private val loud = at(10)
    private val none = at(7)

    private fun next(volumes: Map<AudioStream, StreamVolume>, enabled: Set<String> = all, last: TileApply? = null) =
        nextPreset(presets, enabled, volumes, last)?.id

    private fun applied(id: String, left: Map<AudioStream, StreamVolume>) = TileApply(id, presetIndexes(left))

    @Test
    fun goesThroughThePresetsInOrderAndWraps() {
        assertEquals("normal", next(quiet))
        assertEquals("loud", next(normal))
        assertEquals("quiet", next(loud))
    }

    /** Step 5 is Normal on the speaker, and louder than Normal in these ears. */
    @Test
    fun theSameStepOnAnotherDeviceGoesBackAndNotOnToALouderPreset() {
        val inEars = presets.map { it.copy(levels = it.levels + (AudioStream.Media to mapOf("quiet" to 20, "normal" to 40, "loud" to 70).getValue(it.id))) }
        val last = applied("normal", normal)
        assertEquals("normal", nextPreset(inEars, all, normal, last, device = "Bluetooth-1")!!.id)
        assertEquals("loud", nextPreset(inEars, all, normal, last.copy(device = "Bluetooth-1"), device = "Bluetooth-1")!!.id)
    }

    @Test
    fun skipsPresetsThatDoNotTakePart() {
        assertEquals("loud", next(quiet, setOf("quiet", "loud")))
        assertEquals("quiet", next(loud, setOf("quiet", "loud")))
    }

    @Test
    fun startsAtTheFirstWhenNothingMatchesAndNothingWasTapped() {
        assertEquals("quiet", next(none))
        assertEquals("normal", next(none, setOf("loud", "normal")))
    }

    @Test
    fun goesBackToTheLastTappedWhenAVolumeWasChangedByHand() {
        assertEquals("normal", next(none, last = applied("normal", normal)))
        assertEquals("loud", next(none, last = applied("loud", loud)))
        // The last one tapped was since taken off the tile.
        assertEquals("quiet", next(none, setOf("quiet", "loud"), TileApply("normal")))
    }

    @Test
    fun aPresetThatIsOffTheTileStillTellsWhereToGoOn() {
        assertEquals("loud", next(normal, setOf("quiet", "loud")))
    }

    @Test
    fun silentAndVibrateAreDifferentPresets() {
        val vibrate = Preset("quiet", PRESET_STREAMS.associateWith { 0 })
        val silent = Preset("normal", vibrate.levels, silent = true)
        assertEquals("quiet", matchingPreset(listOf(vibrate, silent), at(0), RingerMode.Vibrate)?.id)
        assertEquals("normal", matchingPreset(listOf(vibrate, silent), at(0), RingerMode.Silent)?.id)
    }

    @Test
    fun volumesChangedByHandWinOverTheLastTapped() {
        assertEquals("loud", next(normal, last = applied("loud", loud)))
    }

    @Test
    fun neverAsksForeverForAPresetAndroidCannotHold() {
        // Vibrate keeps notifications at zero: after "normal" nothing matches.
        val held = at(5, 6, 0)
        assertEquals("loud", next(held, last = applied("normal", held)))
        // Nothing moved at all: the volumes still read as the preset before.
        assertEquals("loud", next(quiet, last = applied("normal", quiet)))
    }

    @Test
    fun presetsSavedWithTheSameLevelsStillAlternate() {
        val same = listOf(presets[0], Preset("normal", presets[0].levels), presets[2])
        var last: TileApply? = null
        val tapped = List(4) {
            nextPreset(same, all, quiet, last)!!.id.also { id -> last = applied(id, quiet) }
        }
        assertEquals(listOf("normal", "loud", "quiet", "normal"), tapped)
    }

    @Test
    fun oneEnabledPresetIsAppliedByEveryTap() {
        assertEquals("loud", next(quiet, setOf("loud")))
        assertEquals("loud", next(loud, setOf("loud"), applied("loud", loud)))
    }

    @Test
    fun noneEnabledGivesNothing() = assertNull(next(quiet, emptySet()))

    @Test
    fun theOrderIsReadWhateverWasSaved() {
        assertEquals(DEFAULT_STREAM_ORDER, parseStreamOrder(null))
        assertEquals(DEFAULT_STREAM_ORDER, parseStreamOrder(""))
        assertEquals(
            listOf(AudioStream.Alarm, AudioStream.Media, AudioStream.Ring, AudioStream.Notification),
            parseStreamOrder("Alarm,Call,Gone,Alarm"),
        )
        assertEquals(DEFAULT_STREAM_ORDER.reversed(), parseStreamOrder("Alarm,Notification,Ring,Media"))
    }

    @Test
    fun theCallVolumeIsAtOneEndWhateverTheOrder() {
        val order = DEFAULT_STREAM_ORDER.reversed()
        assertEquals(order, streamsFor(inCall = false, order))
        assertEquals(listOf(AudioStream.Call) + order, streamsFor(inCall = true, order))
        assertEquals(order + AudioStream.Call, streamsFor(inCall = true, order, callLast = true))
    }

    @Test
    fun theSubtitleNamesThePreset() {
        assertEquals("Quiet · Phone", tileSubtitle(20, "Phone", "Quiet"))
        assertEquals("Quiet", tileSubtitle(20, null, "Quiet"))
        assertEquals("20% · Phone", tileSubtitle(20, "Phone"))
    }
}
