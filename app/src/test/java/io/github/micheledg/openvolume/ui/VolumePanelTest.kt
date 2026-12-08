// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.StreamVolume
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VolumePanelTest {
    @get:Rule
    val compose = createComposeRule()

    private object NoActions : PanelActions {
        override fun openOutputSwitcher() = Unit
        override fun openPolicyAccess() = Unit
        override fun openSoundSettings() = Unit
        override fun dismiss() = Unit
    }

    private val applied = mutableListOf<Int>()

    private fun panel(start: Int) {
        compose.setContent {
            // Behaves like AudioManager: the system value follows what was set.
            var index by remember { mutableStateOf(start) }
            OpenVolumeTheme(dynamic = false) {
                VolumePanel(AudioStream.Media, StreamVolume(index, 0, 15), null, false, {}, { applied += it; index = it }, NoActions)
            }
        }
    }

    @Test
    fun draggingSetsEveryStepOnTheWay() {
        panel(start = 5)
        compose.onNodeWithContentDescription("Media volume").performTouchInput { swipeRight(startX = centerX, endX = right) }
        compose.waitForIdle()
        assertTrue("no volume set: $applied", applied.isNotEmpty())
        assertEquals(15, applied.last())
        assertEquals(applied, applied.sorted().distinct())
    }

    @Test
    fun draggingDownReachesZero() {
        panel(start = 5)
        compose.onNodeWithContentDescription("Media volume").performTouchInput { swipeLeft(startX = centerX, endX = left) }
        compose.waitForIdle()
        assertEquals(0, applied.last())
    }
}
