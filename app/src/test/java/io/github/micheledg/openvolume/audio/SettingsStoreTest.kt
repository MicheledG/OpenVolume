// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.audio

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.micheledg.openvolume.settings.PanelPosition
import io.github.micheledg.openvolume.settings.SettingsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class SettingsStoreTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun aPhoneStartsOnTheRightEdgeAndKeepsTheChoice() {
        val store = SettingsStore(context)
        assertEquals(PanelPosition.Right, store.position())
        store.setPosition(PanelPosition.Left)
        assertEquals(PanelPosition.Left, SettingsStore(context).position())
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp")
    fun aTabletStartsOnTheRightEdgeToo() {
        assertEquals(PanelPosition.Right, SettingsStore(context).position())
    }

    private fun prefs() = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val chosen = listOf(AudioStream.Ring, AudioStream.Media, AudioStream.Alarm, AudioStream.Notification)

    @Test
    fun theChosenOrderMirrorsWithTheEdge() {
        val store = SettingsStore(context)
        store.setStreamOrder(chosen)
        store.setPosition(PanelPosition.Right)
        assertEquals("the same edge again", chosen, store.streamOrder())
        store.setPosition(PanelPosition.Left)
        assertEquals(chosen.reversed(), store.streamOrder())
        store.setPosition(PanelPosition.Left)
        assertEquals(chosen.reversed(), store.streamOrder())
        store.setPosition(PanelPosition.Right)
        assertEquals(chosen, store.streamOrder())
    }

    @Test
    fun withoutAChosenOrderChangingEdgeStoresNone() {
        val store = SettingsStore(context)
        store.setPosition(PanelPosition.Left)
        store.setPosition(PanelPosition.Right)
        assertFalse(prefs().contains("streamOrder"))
        assertEquals(DEFAULT_STREAM_ORDER.reversed(), store.streamOrder())
    }

    /** An update from 0.8.0, which had a centre position. */
    @Test
    fun aStoredCentreReadsAsTheRightEdgeAndKeepsTheOrder() {
        prefs().edit().putString("position", "Center").putString("streamOrder", chosen.joinToString(",") { it.name }).commit()
        val store = SettingsStore(context)
        assertEquals(PanelPosition.Right, store.position())
        assertEquals(chosen, store.streamOrder())
        store.setPosition(PanelPosition.Right)
        assertEquals(chosen, store.streamOrder())
        store.setPosition(PanelPosition.Left)
        assertEquals(chosen.reversed(), store.streamOrder())
    }

    @Test
    fun theOrderTheTilePresetsAndTheLastTapAreKept() {
        val store = SettingsStore(context)
        // Media is next to the edge the panel is at.
        assertEquals(DEFAULT_STREAM_ORDER.reversed(), store.streamOrder())
        store.setPosition(PanelPosition.Left)
        assertEquals(DEFAULT_STREAM_ORDER, store.streamOrder())
        assertEquals(setOf("quiet", "normal", "loud"), store.tilePresets())
        assertNull(store.lastTileApply)

        store.setStreamOrder(DEFAULT_STREAM_ORDER.reversed())
        store.setTilePresets(emptySet())
        val apply = TileApply("loud", mapOf(AudioStream.Media to 25, AudioStream.Ring to 7, AudioStream.Notification to 0))
        store.lastTileApply = apply
        val again = SettingsStore(context)
        assertEquals(DEFAULT_STREAM_ORDER.reversed(), again.streamOrder())
        assertEquals(emptySet<String>(), again.tilePresets())
        assertEquals(apply, again.lastTileApply)

        store.setTilePresets(setOf("loud", "gone"))
        store.lastTileApply = TileApply("quiet")
        assertEquals(setOf("loud"), store.tilePresets())
        assertEquals(TileApply("quiet"), store.lastTileApply)
    }

    @Test
    fun theUnmuteLevelIsKeptPerStream() {
        val store = SettingsStore(context)
        assertNull(store.recall(AudioStream.Ring))
        store.remember(AudioStream.Ring, 60)
        assertEquals(60, SettingsStore(context).recall(AudioStream.Ring))
        assertNull(SettingsStore(context).recall(AudioStream.Media))
    }
}
