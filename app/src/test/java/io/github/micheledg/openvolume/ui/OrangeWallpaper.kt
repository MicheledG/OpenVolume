// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

/**
 * A dynamic dark scheme as an orange wallpaper gives it: the secondary colours are navy on a
 * brown panel, so nothing may rely on them to be seen.
 */
internal val OrangeWallpaper = darkColorScheme(
    primary = Color(0xFFFFCA94), onPrimary = Color(0xFF4B2800),
    primaryContainer = Color(0xFFFFB868), onPrimaryContainer = Color(0xFF2C1600),
    secondaryContainer = Color(0xFF1E2433), onSecondaryContainer = Color(0xFF9AA3B8),
    background = Color(0xFF1A0F00), surface = Color(0xFF1A0F00),
    onSurface = Color(0xFFFFEEDB), onSurfaceVariant = Color(0xFFDCC3A6),
    surfaceBright = Color(0xFF423010), surfaceContainer = Color(0xFF251500),
    surfaceContainerHigh = Color(0xFF2E1B00), surfaceContainerHighest = Color(0xFF372304),
)
