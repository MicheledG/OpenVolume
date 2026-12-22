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
}
