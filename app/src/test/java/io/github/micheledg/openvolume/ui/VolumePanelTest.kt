// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.click
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.DEFAULT_PRESETS
import io.github.micheledg.openvolume.audio.Preset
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
        override fun dismiss() = Unit
    }

    private val applied = mutableListOf<Int>()

    /** [accept] decides what Android holds after a request: the default follows it like AudioManager. */
    private fun panel(start: Int, accept: (Int) -> Int = { it }) {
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
                EdgeVolumePanel(ui, NoActions, events = events)
            }
        }
    }

    private fun stateOfSlider(expected: String) =
        compose.onNodeWithContentDescription("Media volume").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, expected))

    @Test
    fun draggingSetsEveryStepOnTheWay() {
        panel(start = 5)
        compose.onNodeWithContentDescription("Media volume").performTouchInput { swipeUp(startY = centerY, endY = top) }
        compose.waitForIdle()
        assertTrue("no volume set: $applied", applied.isNotEmpty())
        assertEquals(15, applied.last())
        assertEquals(applied, applied.sorted().distinct())
    }

    @Test
    fun draggingDownReachesZero() {
        panel(start = 5)
        compose.onNodeWithContentDescription("Media volume").performTouchInput { swipeDown(startY = centerY, endY = bottom) }
        compose.waitForIdle()
        assertEquals(0, applied.last())
    }

    @Test
    fun tappingTheTrackSetsThatStep() {
        panel(start = 0)
        compose.onNodeWithContentDescription("Media volume").performTouchInput { click(percentOffset(0.5f, 0.25f)) }
        compose.waitForIdle()
        assertTrue("no volume set: $applied", applied.isNotEmpty())
        assertTrue("tap at 75 %: ${applied.last()}", applied.last() in 10..12)
    }

    @Test
    fun aDragToTheTopReachesTheMaximum() {
        panel(start = 3)
        compose.onNodeWithContentDescription("Media volume").performTouchInput { swipeUp(startY = height * 0.9f, endY = 0f) }
        compose.waitForIdle()
        assertEquals("applied $applied", 15, applied.last())
        stateOfSlider("100 percent")
    }
    @Test
    fun theSliderShowsTheVolumeAndroidKeptWhenItIgnoresTheRequest() {
        panel(start = 5, accept = { 5 })
        compose.onNodeWithContentDescription("Media volume").performTouchInput { swipeUp(startY = centerY, endY = top) }
        compose.waitForIdle()
        assertTrue(applied.isNotEmpty())
        stateOfSlider("33 percent")
    }

    @Test
    fun aFlickOfTwoEventsEndsWhereTheFingerLeft() {
        panel(start = 5)
        compose.onNodeWithContentDescription("Media volume").performTouchInput {
            down(percentOffset(0.5f, 0.9f))
            moveTo(percentOffset(0.5f, 0.5f))
            moveTo(percentOffset(0.5f, 0f))
            up()
        }
        stateOfSlider("100 percent")
    }

    /** It swipes the panel away, which must not change a volume. */
    @Test
    fun aFingerThatLeavesTheSliderSidewaysSetsNothing() {
        panel(start = 5)
        compose.onNodeWithContentDescription("Media volume").performTouchInput {
            down(percentOffset(0.5f, 0.1f))
            repeat(10) { moveBy(Offset(20.dp.toPx(), 1f)) }
            up()
        }
        compose.waitForIdle()
        assertEquals(emptyList<Int>(), applied)
    }

    @Test
    fun anEditedPresetOffersToSave() {
        val saved = mutableListOf<String>()
        compose.setContent {
            EdgeVolumePanel(
                PanelUi.of(AudioStream.Media, StreamVolume(5, 0, 25)).copy(editedPreset = DEFAULT_PRESETS[1]), NoActions,
                events = object : PanelEvents { override fun onSavePreset(preset: Preset) { saved += preset.id } },
            )
        }
        compose.onNodeWithText("Save to Normal").performClick()
        assertEquals(listOf("normal"), saved)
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
                EdgeVolumePanel(
                    PanelUi.of(AudioStream.Media, StreamVolume(4, 0, 15)), NoActions,
                    events = object : PanelEvents { override fun onToggleMute(stream: AudioStream) { toggled++ } },
                )
            }
        }
        compose.onNodeWithContentDescription("Mute Media").performClick()
        assertEquals(1, toggled)
    }
}
