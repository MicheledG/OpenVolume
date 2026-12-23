// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.audio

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
    private val store = PresetStore(ApplicationProvider.getApplicationContext())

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
        fun media(id: String) = store.all(headphones = true).first { it.id == id }.levels[AudioStream.Media]
        assertEquals(listOf(20, 40, 70), DEFAULT_PRESETS.map { media(it.id) })
        // A level saved low on the speaker is not raised for them.
        store.save(Preset("quiet", PRESET_STREAMS.associateWith { 0 }))
        assertEquals(0, media("quiet"))
    }

    @Test
    fun aPresetSavedOnHeadphonesKeepsTheSpeakersMediaLevel() {
        store.save(Preset("loud", PRESET_STREAMS.associateWith { 90 }), headphones = true)
        assertEquals(90, store.all(headphones = true).last().levels[AudioStream.Media])
        assertEquals(mapOf(AudioStream.Media to 100, AudioStream.Ring to 90, AudioStream.Notification to 90), store.all().last().levels)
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
