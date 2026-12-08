// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.StreamVolume
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders the volume dialog on the JVM; CI uploads the images. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private object NoActions : PanelActions {
        override fun openOutputSwitcher() = Unit
        override fun openPolicyAccess() = Unit
        override fun openSoundSettings() = Unit
        override fun dismiss() = Unit
    }

    private fun shot(name: String, dark: Boolean, width: Int = 379, content: @Composable () -> Unit) {
        compose.setContent {
            OpenVolumeTheme(dark = dark, dynamic = false) {
                Box(Modifier.background(if (dark) Color(0xFF000000) else Color(0xFF808080)).padding(16.dp).width(width.dp)) { content() }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test
    fun mediaLight() = shot("dialog_media_light", dark = false) {
        VolumePanel(AudioStream.Media, StreamVolume(10, 0, 25), "Headphones", false, {}, {}, NoActions)
    }

    @Test
    fun mediaDark() = shot("dialog_media_dark", dark = true) {
        VolumePanel(AudioStream.Media, StreamVolume(18, 0, 25), "Phone speaker", false, {}, {}, NoActions)
    }

    @Test
    fun launcherOffersTheTile() = shot("dialog_launcher", dark = false) {
        VolumePanel(AudioStream.Alarm, StreamVolume(5, 1, 7), "Phone speaker", false, {}, {}, object : PanelActions by NoActions {
            override val addTile: (() -> Unit) = {}
        })
    }

    @Test
    @Config(sdk = [36], qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun landscapeUsesTwoColumns() = shot("dialog_landscape", dark = true, width = 700) {
        VolumePanel(AudioStream.Media, StreamVolume(9, 0, 25), "Headphones", false, {}, {}, NoActions, activePreset = "normal")
    }

    @Test
    fun ringBlockedByDnd() = shot("dialog_ring_dnd", dark = true) {
        VolumePanel(AudioStream.Ring, StreamVolume(5, 0, 7), "Phone speaker", true, {}, {}, NoActions)
    }
}
