// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.audio

import android.media.AudioDeviceInfo
import io.github.micheledg.openvolume.settings.PanelPosition
import org.junit.Assert.assertEquals
import org.junit.Test

class StreamMappingTest {
    @Test
    fun everyStepRoundTripsThroughItsPercentage() {
        for ((min, max) in listOf(0 to 15, 0 to 25, 1 to 7, 0 to 7, 1 to 5, 0 to 100)) {
            for (index in min..max) {
                val volume = StreamVolume(index, min, max)
                assertEquals("index $index of $min..$max", index, volume.indexFor(volume.percent))
            }
        }
    }

    @Test
    fun theEndsMapToTheMinimumAndMaximumWhateverTheRange() {
        for ((min, max) in listOf(0 to 25, 1 to 7, 3 to 9)) {
            val volume = StreamVolume(min, min, max)
            assertEquals(min, volume.indexFor(0))
            assertEquals(max, volume.indexFor(100))
            assertEquals(0, volume.percent)
            assertEquals(100, volume.copy(index = max).percent)
        }
    }

    @Test
    fun percentagesOutsideTheRangeAreClamped() {
        val volume = StreamVolume(0, 1, 7)
        assertEquals(1, volume.indexFor(-30))
        assertEquals(7, volume.indexFor(250))
    }

    @Test
    fun aPercentageLandsOnTheNearestStep() {
        val volume = StreamVolume(0, 0, 25)
        assertEquals(13, volume.indexFor(50))
        assertEquals(5, volume.indexFor(20))
        assertEquals(15, volume.indexFor(60))
    }

    @Test
    fun outputKindsFollowTheDeviceType() {
        assertEquals(OutputKind.Phone, outputKindFor(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER))
        assertEquals(OutputKind.Wired, outputKindFor(AudioDeviceInfo.TYPE_WIRED_HEADPHONES))
        assertEquals(OutputKind.Wired, outputKindFor(AudioDeviceInfo.TYPE_WIRED_HEADSET))
        assertEquals(OutputKind.Bluetooth, outputKindFor(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP))
        assertEquals(OutputKind.Bluetooth, outputKindFor(AudioDeviceInfo.TYPE_BLE_HEADSET))
        assertEquals(OutputKind.Usb, outputKindFor(AudioDeviceInfo.TYPE_USB_HEADSET))
        assertEquals(OutputKind.Other, outputKindFor(AudioDeviceInfo.TYPE_HDMI))
    }

    @Test
    fun theDefaultPositionDependsOnTheScreenSize() {
        assertEquals(PanelPosition.Right, PanelPosition.defaultFor(411))
        assertEquals(PanelPosition.Right, PanelPosition.defaultFor(599))
        assertEquals(PanelPosition.Center, PanelPosition.defaultFor(600))
    }
}
