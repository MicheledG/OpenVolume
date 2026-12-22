// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.StreamVolume
import io.github.micheledg.openvolume.settings.PanelPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class SettingsAndAccessibilityTest {
    @get:Rule
    val compose = createComposeRule()

    private var appSettingsOpened = 0

    private val actions = object : PanelActions {
        override fun openOutputSwitcher() = Unit
        override fun openPolicyAccess() = Unit
        override fun openSoundSettings() = Unit
        override fun dismiss() = Unit
        override fun openAppSettings() { appSettingsOpened++ }
    }

    private val media = PanelUi.of(AudioStream.Media, StreamVolume(0, 0, 15), activePreset = "quiet")

    private fun show(content: @Composable () -> Unit) = compose.setContent { OpenVolumeTheme(dynamic = false) { content() } }

    private fun assertTargetsAreLargeEnough() {
        val min = 48 * compose.density.density - 0.5f
        val nodes = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        assertTrue(nodes.isNotEmpty())
        nodes.forEach {
            val bounds = it.touchBoundsInRoot
            assertTrue("${it.config}: $bounds", bounds.width >= min && bounds.height >= min)
        }
    }

    @Test
    fun theCardOpensTheAppSettingsFromAVisibleButton() {
        show { VolumePanel(media, actions) }
        compose.onNodeWithContentDescription("OpenVolume settings").performClick()
        assertEquals(1, appSettingsOpened)
        assertTargetsAreLargeEnough()
    }

    @Test
    fun theExpandedPanelOpensTheAppSettingsFromAVisibleButton() {
        show { EdgeVolumePanel(media, actions, expanded = true, onExpandedChange = {}) }
        compose.onNodeWithContentDescription("OpenVolume settings").performClick()
        assertEquals(1, appSettingsOpened)
        assertTargetsAreLargeEnough()
    }

    @Test
    fun theCollapsedPanelHasLargeTargetsAndSaysItIsMuted() {
        show { EdgeVolumePanel(media, actions, expanded = false, onExpandedChange = {}) }
        compose.onNodeWithContentDescription("Unmute Media")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Muted"))
        assertTargetsAreLargeEnough()
    }

    @Test
    fun theActivePresetIsAnnouncedAsSelected() {
        show { VolumePanel(media, actions) }
        compose.onNodeWithText("Quiet").assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
        compose.onNodeWithText("Loud").assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, false))
    }

    @Test
    fun resetIsOffUntilAPresetChangedAndOffersUndo() {
        var undone = 0
        var changed = true
        show {
            SettingsScreen(
                SettingsUi(PanelPosition.Right, dndAllowed = false, presetsChanged = changed, canAddTile = true, version = "1"),
                object : SettingsActions {
                    override fun resetPresets(): () -> Unit = { undone++ }
                },
            )
        }
        compose.onNodeWithText("Reset presets").assertIsEnabled().performClick()
        compose.onNodeWithText("Undo").performClick()
        compose.waitForIdle()
        assertEquals(1, undone)
        assertTargetsAreLargeEnough()
    }

    @Test
    fun anUntouchedPhoneCannotResetAndAnOldOneOffersNoTile() {
        show { SettingsScreen(SettingsUi(PanelPosition.Right, true, false, false, "1"), object : SettingsActions {}) }
        compose.onNodeWithText("Reset presets").assertIsNotEnabled()
        compose.onNodeWithText("Allowed").assertExists()
        compose.onNodeWithText("Quick Settings tile").assertDoesNotExist()
    }

    @Test
    fun theEdgesArePhysicalAlsoRightToLeft() {
        val panel = IntSize(10, 10)
        val window = IntSize(100, 10)
        LayoutDirection.entries.forEach { direction ->
            assertEquals(IntOffset(90, 0), panelAlignment(PanelPosition.Right).align(panel, window, direction))
            assertEquals(IntOffset(0, 0), panelAlignment(PanelPosition.Left).align(panel, window, direction))
        }
    }
}
