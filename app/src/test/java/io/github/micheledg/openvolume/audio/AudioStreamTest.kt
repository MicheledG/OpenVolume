// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.audio

import android.app.NotificationManager.INTERRUPTION_FILTER_ALARMS
import android.app.NotificationManager.INTERRUPTION_FILTER_ALL
import android.app.NotificationManager.INTERRUPTION_FILTER_NONE
import android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY
import android.app.NotificationManager.INTERRUPTION_FILTER_UNKNOWN
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioStreamTest {
    @Test
    fun percentCoversTheFullRange() {
        assertEquals(0, StreamVolume(0, 0, 25).percent)
        assertEquals(100, StreamVolume(25, 0, 25).percent)
        assertEquals(40, StreamVolume(10, 0, 25).percent)
        // Presets count from the minimum; what the panel says is percentOf.
        assertEquals(0, StreamVolume(1, 1, 7).percent)
        assertEquals(50, StreamVolume(4, 1, 7).percent)
    }

    @Test
    fun emptyOrOutOfRangeVolumesDoNotCrash() {
        assertEquals(0, StreamVolume(3, 5, 5).percent)
        assertEquals(100, StreamVolume(40, 0, 25).percent)
        assertEquals(0, StreamVolume(-2, 0, 25).percent)
        assertEquals(25, StreamVolume(0, 0, 25).clamp(99))
        assertEquals(1, StreamVolume(1, 1, 7).clamp(0))
    }

    @Test
    fun dndBlocksOnlyRingAndNotificationWithoutAccess() {
        for (filter in listOf(INTERRUPTION_FILTER_PRIORITY, INTERRUPTION_FILTER_ALARMS, INTERRUPTION_FILTER_NONE)) {
            assertTrue(dndBlocks(AudioStream.Ring, filter, policyAccessGranted = false))
            assertTrue(dndBlocks(AudioStream.Notification, filter, policyAccessGranted = false))
            assertFalse(dndBlocks(AudioStream.Media, filter, policyAccessGranted = false))
            assertFalse(dndBlocks(AudioStream.Alarm, filter, policyAccessGranted = false))
            assertFalse(dndBlocks(AudioStream.Ring, filter, policyAccessGranted = true))
        }
    }

    @Test
    fun noDndNoBlock() {
        assertFalse(dndBlocks(AudioStream.Ring, INTERRUPTION_FILTER_ALL, policyAccessGranted = false))
        assertFalse(dndBlocks(AudioStream.Ring, INTERRUPTION_FILTER_UNKNOWN, policyAccessGranted = false))
    }

    @Test
    fun subtitleNamesTheOutputWhenKnown() {
        assertEquals("40% · Headphones", tileSubtitle(40, "Headphones"))
        assertEquals("40%", tileSubtitle(40, null))
        assertEquals("0%", tileSubtitle(0, " "))
    }
}
