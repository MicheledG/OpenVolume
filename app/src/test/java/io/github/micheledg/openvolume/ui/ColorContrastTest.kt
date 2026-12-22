// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorContrastTest {
    private fun ratio(a: Color, b: Color): Float {
        val (high, low) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (high + 0.05f) / (low + 0.05f)
    }

    private val schemes: Map<String, ColorScheme> = mapOf("light" to Light, "dark" to Dark, "orange" to OrangeWallpaper)

    @Test
    fun textOnTintedContainersIsReadable() {
        schemes.forEach { (name, s) ->
            val container = tint(s.primary, CONTAINER_TINT, s.surfaceContainerHigh)
            val inSettings = tint(s.primary, CONTAINER_TINT, s.surfaceBright)
            listOf(
                s.onSurface to container,
                s.onSurfaceVariant to container,
                s.onSurface to inSettings,
                s.primary to s.surfaceContainerHigh,
                s.onPrimary to s.primary,
            ).forEach { (text, back) ->
                assertTrue("$name: $text on $back is ${ratio(text, back)}", ratio(text, back) >= 4.5f)
            }
        }
    }

    @Test
    fun theInactiveTrackStandsOutFromThePanel() {
        schemes.forEach { (name, s) ->
            val track = tint(s.primary, TRACK_TINT, s.surfaceContainerHigh)
            val ratio = ratio(track, s.surfaceContainerHigh)
            // The light palette is pale by nature; a dark panel needs more.
            val needed = if (s.surfaceContainerHigh.luminance() > 0.5f) 1.2f else 1.5f
            assertTrue("$name: $ratio", ratio >= needed)
        }
    }
}
