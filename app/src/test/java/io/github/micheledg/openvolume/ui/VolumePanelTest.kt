// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.click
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

    /** [accept] decides what Android holds after a request: the default follows it like AudioManager. */
    private fun panel(start: Int, edge: Boolean = false, accept: (Int) -> Int = { it }) {
        compose.setContent {
            var index by remember { mutableStateOf(start) }
            val events = object : PanelEvents {
                override fun onVolumeChange(stream: AudioStream, index2: Int): Int {
                    applied += index2
                    index = accept(index2)
                    return index
                }
            }
            val ui = PanelUi.of(AudioStream.Media, StreamVolume(index, 0, 15))
            OpenVolumeTheme(dynamic = false) {
                if (edge) EdgeVolumePanel(ui, NoActions, expanded = false, onExpandedChange = {}, events = events)
                else VolumePanel(ui, NoActions, events = events)
            }
        }
    }

    private fun stateOfSlider(expected: String) =
        compose.onNodeWithContentDescription("Media volume").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, expected))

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

    @Test
    fun tappingTheTrackSetsThatStep() {
        panel(start = 0)
        compose.onNodeWithContentDescription("Media volume").performTouchInput { click(percentOffset(0.75f, 0.5f)) }
        compose.waitForIdle()
        assertTrue("no volume set: $applied", applied.isNotEmpty())
        assertTrue("tap at 75 %: ${applied.last()}", applied.last() in 10..12)
    }

    @Test
    fun theVerticalSliderDragsUpToTheMaximum() {
        panel(start = 3, edge = true)
        compose.onNodeWithContentDescription("Media volume").performTouchInput { swipeUp(startY = height * 0.9f, endY = 0f) }
        compose.waitForIdle()
        assertEquals("applied $applied", 15, applied.last())
        stateOfSlider("100 percent")
    }

    @Test
    fun theSliderShowsTheVolumeAndroidKeptWhenItIgnoresTheRequest() {
        panel(start = 5, accept = { 5 })
        compose.onNodeWithContentDescription("Media volume").performTouchInput { swipeRight(startX = centerX, endX = right) }
        compose.waitForIdle()
        assertTrue(applied.isNotEmpty())
        stateOfSlider("33 percent")
    }

    @Test
    fun theSliderAnnouncesThePercentage() {
        panel(start = 15)
        stateOfSlider("100 percent")
    }

    @Test
    fun muteButtonAsksForAToggle() {
        var toggled = 0
        compose.setContent {
            OpenVolumeTheme(dynamic = false) {
                VolumePanel(
                    PanelUi.of(AudioStream.Media, StreamVolume(4, 0, 15)), NoActions,
                    events = object : PanelEvents { override fun onToggleMute(stream: AudioStream) { toggled++ } },
                )
            }
        }
        compose.onNodeWithContentDescription("Mute").performClick()
        assertEquals(1, toggled)
    }
}
