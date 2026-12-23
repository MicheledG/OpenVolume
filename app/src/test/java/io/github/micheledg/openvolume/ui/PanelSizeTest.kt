// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import android.content.res.Configuration
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.StreamVolume
import io.github.micheledg.openvolume.settings.PanelPosition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A message over the panel must not change the panel's size. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class PanelSizeTest(private val position: PanelPosition, private val expanded: Boolean, private val fontScale: Float) {
    @get:Rule
    val compose = createComposeRule()

    private object NoActions : PanelActions {
        override fun openOutputSwitcher() = Unit
        override fun openPolicyAccess() = Unit
        override fun dismiss() = Unit
    }

    @Test
    fun theMessageDoesNotResizeThePanel() {
        val snackbar = SnackbarHostState()
        val ui = PanelUi.of(AudioStream.Media, StreamVolume(10, 0, 25))
        compose.setContent {
            val config = Configuration(LocalConfiguration.current).also { it.fontScale = fontScale }
            CompositionLocalProvider(LocalConfiguration provides config, LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                OpenVolumeTheme(dynamic = false) {
                    val tag = Modifier.testTag("panel")
                    if (position == PanelPosition.Center) {
                        VolumePanel(ui, NoActions, tag, snackbar = snackbar)
                    } else {
                        EdgeVolumePanel(ui, NoActions, expanded, {}, tag, snackbar = snackbar, position = position)
                    }
                }
            }
        }
        val before = compose.onNodeWithTag("panel").fetchSemanticsNode().size
        CoroutineScope(Dispatchers.Main).launch {
            snackbar.showSnackbar("Saved to Quiet", "Undo", duration = SnackbarDuration.Indefinite)
        }
        compose.waitForIdle()
        // The narrow panel has no presets to save and drops the message at once.
        if (position == PanelPosition.Center || expanded) compose.onNodeWithText("Saved to Quiet").assertExists()
        assertEquals(before, compose.onNodeWithTag("panel").fetchSemanticsNode().size)
    }

    companion object {
        @JvmStatic
        @Parameters(name = "{0} expanded={1} font={2}")
        fun cases(): List<Array<Any>> = listOf(1f, 1.3f, 2f).flatMap { font ->
            listOf(
                arrayOf<Any>(PanelPosition.Center, false, font),
                arrayOf<Any>(PanelPosition.Right, false, font),
                arrayOf<Any>(PanelPosition.Right, true, font),
                arrayOf<Any>(PanelPosition.Left, false, font),
                arrayOf<Any>(PanelPosition.Left, true, font),
            )
        }
    }
}
