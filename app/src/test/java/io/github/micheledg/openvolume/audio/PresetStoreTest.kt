// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.audio

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PresetStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val store = PresetStore(context)
    private val buds = Output(OutputKind.Bluetooth, "Buds")
    private val car = Output(OutputKind.Bluetooth, "Car")

    @Test
    fun resettingPutsTheDefaultsBackAndCanBeUndone() {
        assertFalse(store.changed())
        val mine = Preset("quiet", PRESET_STREAMS.associateWith { 7 })
        store.save(mine)
        assertTrue(store.changed())

        val before = store.resetAll()
        assertEquals(DEFAULT_PRESETS, store.all())
        assertFalse(store.changed())

        store.restore(before)
        assertEquals(mine, store.all().first())
        assertEquals(DEFAULT_PRESETS.drop(1), store.all().drop(1))
    }

    @Test
    fun headphonesNeverGetTheSpeakersLoudness() {
        fun media(id: String) = store.all(buds).first { it.id == id }.levels[AudioStream.Media]
        assertEquals(listOf(20, 40, 70), DEFAULT_PRESETS.map { media(it.id) })
        // A level saved low on the speaker is not raised for them.
        store.save(Preset("quiet", PRESET_STREAMS.associateWith { 0 }))
        assertEquals(0, media("quiet"))
    }

    @Test
    fun aPresetSavedOnHeadphonesKeepsTheSpeakersMediaLevel() {
        store.save(Preset("loud", PRESET_STREAMS.associateWith { 90 }), buds)
        assertEquals(90, store.all(buds).last().levels[AudioStream.Media])
        assertEquals(mapOf(AudioStream.Media to 100, AudioStream.Ring to 90, AudioStream.Notification to 90), store.all().last().levels)
    }

    /** Full volume saved in the car must not reach the ears. */
    @Test
    fun eachDeviceKeepsItsOwnMediaLevel() {
        fun media(output: Output?) = store.all(output).last().levels[AudioStream.Media]
        store.save(Preset("loud", PRESET_STREAMS.associateWith { 100 }), car)
        assertEquals(100, media(car))
        assertEquals(70, media(buds))
        assertEquals(70, media(Output(OutputKind.Wired, null)))
        store.save(Preset("loud", PRESET_STREAMS.associateWith { 55 }), buds)
        assertEquals(listOf(100, 55, 100), listOf(car, buds, null).map(::media))
        assertTrue(store.changed())
        val before = store.resetAll()
        assertEquals(listOf(70, 70, 100), listOf(car, buds, null).map(::media))
        assertFalse(store.changed())
        store.restore(before)
        assertEquals(listOf(100, 55, 100), listOf(car, buds, null).map(::media))
        // The name itself stays out of the file.
        assertTrue(store.snapshot().keys.none { "Buds" in it || "Car" in it })
    }

    @Test
    fun theLevelOfAllHeadphonesFromBeforeStillCounts() {
        context.getSharedPreferences("presets", Context.MODE_PRIVATE).edit().putInt("loud.headphones", 60).commit()
        assertEquals(60, store.all(buds).last().levels[AudioStream.Media])
        store.save(Preset("loud", PRESET_STREAMS.associateWith { 50 }), buds)
        assertEquals(50, store.all(buds).last().levels[AudioStream.Media])
        assertEquals(60, store.all(car).last().levels[AudioStream.Media])
    }

    @Test
    fun aPresetRemembersSilent() {
        val silent = Preset("quiet", PRESET_STREAMS.associateWith { 0 }, silent = true)
        store.save(silent)
        assertEquals(silent, store.all().first())
        val before = store.resetAll()
        assertEquals(DEFAULT_PRESETS, store.all())
        store.restore(before)
        assertEquals(silent, store.all().first())
    }
}
