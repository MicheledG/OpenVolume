// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.StreamVolume
import io.github.micheledg.openvolume.settings.PanelPosition
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** No name of a preset or a volume is cut: Italian, 360 dp, the largest font. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "it-rIT-w360dp-h1700dp-xxhdpi")
class NamesFitTest {
    @get:Rule
    val compose = createComposeRule()

    private fun largeFont(content: @Composable () -> Unit) = compose.setContent {
        val config = Configuration(LocalConfiguration.current).also { it.fontScale = 2f }
        CompositionLocalProvider(LocalConfiguration provides config, LocalDensity provides Density(LocalDensity.current.density, 2f)) {
            OpenVolumeTheme(dynamic = false) { Box(Modifier.width(360.dp)) { content() } }
        }
    }

    private fun assertWhole(vararg names: String) = names.forEach { name ->
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(name, useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        // Not hasVisualOverflow, which is also true for a whole line that does not wrap.
        val layout = layouts.single()
        val needed = layout.multiParagraph.maxIntrinsicWidth
        assertTrue("$name needs $needed of ${layout.layoutInput.constraints.maxWidth}", needed <= layout.layoutInput.constraints.maxWidth)
    }

    @Test
    fun inTheSettings() {
        largeFont { SettingsScreen(SettingsUi(PanelPosition.Right, false, false, false, "1"), object : SettingsActions {}) }
        assertWhole("Basso", "Normale", "Alto", "Media", "Suoneria", "Notifiche", "Sveglia")
    }

    @Test
    fun inThePanel() {
        val actions = object : PanelActions {
            override fun openOutputSwitcher() = Unit
            override fun openPolicyAccess() = Unit
            override fun dismiss() = Unit
        }
        largeFont { EdgeVolumePanel(PanelUi.of(AudioStream.Media, StreamVolume(5, 0, 15)), actions, expanded = true, onExpandedChange = {}) }
        assertWhole("Basso", "Normale", "Alto")
    }
}
