// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.Output
import io.github.micheledg.openvolume.audio.OutputKind
import io.github.micheledg.openvolume.audio.RingerMode
import io.github.micheledg.openvolume.audio.StreamVolume
import io.github.micheledg.openvolume.settings.PanelPosition
import io.github.micheledg.openvolume.update.Failure
import io.github.micheledg.openvolume.update.UpdateState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders the volume panels on the JVM; CI uploads the images. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private object NoActions : PanelActions {
        override fun openOutputSwitcher() = Unit
        override fun openPolicyAccess() = Unit
        override fun dismiss() = Unit
    }

    private val speaker = Output(OutputKind.Phone, null)
    private val media = PanelUi.of(AudioStream.Media, StreamVolume(10, 0, 25), speaker, activePreset = null)

    private fun shot(name: String, dark: Boolean, fontScale: Float = 1f, width: Int = 379, height: Int = 0, content: @Composable () -> Unit) {
        compose.setContent {
            val density = LocalDensity.current
            val config = Configuration(LocalConfiguration.current).also { it.fontScale = fontScale }
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale),
                LocalConfiguration provides config,
            ) {
                OpenVolumeTheme(dark = dark, dynamic = false) {
                    val frame = Modifier.background(if (dark) Color(0xFF000000) else Color(0xFF808080)).width(width.dp)
                    Box(if (height > 0) frame.height(height.dp) else frame.padding(16.dp)) { content() }
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    /** A frame of the screen's width with the panel at its edge. */
    private fun edge(
        name: String,
        dark: Boolean = false,
        right: Boolean = true,
        expanded: Boolean = true,
        fontScale: Float = 1f,
        ui: PanelUi = media,
        width: Int = 411,
        height: Int = if (!expanded) 520 else if (fontScale > 1.3f) 891 else 720,
        actions: PanelActions = NoActions,
    ) = shot(name, dark, fontScale, width = width, height = height) {
        Box(Modifier.fillMaxSize(), contentAlignment = if (right) Alignment.CenterEnd else Alignment.CenterStart) {
            EdgeVolumePanel(
                ui, actions, expanded, {}, Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                position = if (right) PanelPosition.Right else PanelPosition.Left,
            )
        }
    }

    private val offersTile = object : PanelActions by NoActions {
        override val addTile: (() -> Unit) = {}
    }
    private val wired = PanelUi.of(AudioStream.Media, StreamVolume(9, 0, 25), Output(OutputKind.Wired, "Headphones"), activePreset = "normal")
    private val ringBlocked = PanelUi.of(AudioStream.Ring, StreamVolume(5, 0, 7), speaker, blocked = true)
    private val ringVibrate = PanelUi.of(AudioStream.Ring, StreamVolume(0, 0, 7), speaker).copy(ringer = RingerMode.Vibrate)
    private val silentRefused = ringVibrate.copy(silentRefused = true)
    private val inCall = PanelUi.of(AudioStream.Call, StreamVolume(3, 1, 5), Output(OutputKind.Bluetooth, "Headphones"))

    @Test fun rightCollapsedLight() = edge("panel_right_collapsed_light", expanded = false)
    @Test fun rightCollapsedDark() = edge("panel_right_collapsed_dark", dark = true, expanded = false)
    @Test fun rightCollapsedFont13() = edge("panel_right_collapsed_font13", expanded = false, fontScale = 1.3f)
    @Test fun rightCollapsedFont20() = edge("panel_right_collapsed_font20", expanded = false, fontScale = 2f)
    @Test fun rightCollapsedVibrate() = edge("panel_right_collapsed_vibrate", dark = true, expanded = false, ui = ringVibrate)
    @Test fun rightCollapsedCall() = edge("panel_right_collapsed_call", expanded = false, ui = inCall)
    @Test fun rightExpandedLight() = edge("panel_right_expanded_light", height = 620)
    @Test fun rightExpandedDark() = edge("panel_right_expanded_dark", dark = true)
    @Test fun rightExpandedFont13() = edge("panel_right_expanded_font13", fontScale = 1.3f)
    @Test fun rightExpandedFont20() = edge("panel_right_expanded_font20", fontScale = 2f)
    @Test fun rightExpandedDarkFont20() = edge("panel_right_expanded_dark_font20", dark = true, fontScale = 2f)
    @Test fun leftCollapsedLight() = edge("panel_left_collapsed_light", right = false, expanded = false)
    @Test fun leftCollapsedDark() = edge("panel_left_collapsed_dark", dark = true, right = false, expanded = false)
    @Test fun leftCollapsedFont13() = edge("panel_left_collapsed_font13", right = false, expanded = false, fontScale = 1.3f)
    @Test fun leftExpandedLight() = edge("panel_left_expanded_light", right = false)
    @Test fun leftExpandedDark() = edge("panel_left_expanded_dark", dark = true, right = false)

    @Test fun launcherOffersTheTile() = edge("panel_launcher", actions = offersTile)
    @Test fun launcherFont20() = edge("panel_launcher_font20", fontScale = 2f, actions = offersTile)
    @Test fun ringBlockedByDnd() = edge("panel_dnd", dark = true, ui = ringBlocked, height = 620)
    @Test fun ringBlockedByDndLight() = edge("panel_dnd_light", ui = ringBlocked)
    @Test fun ringBlockedFont20() = edge("panel_dnd_font20", fontScale = 2f, ui = ringBlocked)
    @Test fun silentRefusedPanel() = edge("panel_silent_refused", ui = silentRefused)
    @Test fun expandedCall() = edge("panel_right_expanded_call", ui = inCall)
    @Test fun expandedCallDark() = edge("panel_right_expanded_call_dark_silent", dark = true, ui = inCall.copy(ringer = RingerMode.Silent))

    @Test
    @Config(sdk = [36], qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun rightExpandedLandscape() = edge("panel_right_expanded_landscape", dark = true, width = 891, height = 411, ui = wired)

    @Test
    @Config(sdk = [36], qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun landscapeWithEverything() =
        edge("panel_landscape_dnd_tile", width = 891, height = 411, ui = ringBlocked, actions = offersTile)

    @Test
    @Config(sdk = [36], qualifiers = "it-rIT-w640dp-h360dp-land-xxhdpi")
    fun smallLandscapeFont20() =
        edge("it_panel_landscape_small_font20", right = false, width = 640, height = 360, fontScale = 2f, ui = ringBlocked)

    @Test
    @Config(sdk = [36], qualifiers = "it-rIT-w360dp-h640dp-xxhdpi")
    fun narrowWithEverything() = edge("it_panel_360_dnd_tile", width = 360, height = 640, ui = ringBlocked, actions = offersTile)

    @Test
    @Config(sdk = [36], qualifiers = "it-rIT-w360dp-h640dp-xxhdpi")
    fun narrowCallFont13() = edge("it_panel_360_call_font13", width = 360, height = 640, fontScale = 1.3f, ui = inCall)

    @Test
    @Config(sdk = [36], qualifiers = "w800dp-h1280dp-xhdpi")
    fun tablet() = edge("panel_tablet", width = 800, height = 1280, ui = wired)

    @Test
    @Config(sdk = [36], qualifiers = "w800dp-h1280dp-xhdpi")
    fun tabletCollapsed() = edge("panel_tablet_collapsed", dark = true, expanded = false, width = 800, height = 1280)

    @Test
    @Config(sdk = [36], qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun tabletSettings() = shot("settings_tablet", dark = false, width = 1280, height = 800) {
        SettingsScreen(SettingsUi(PanelPosition.Right, true, true, false, "0.9.0"), object : SettingsActions {})
    }

    private fun settings(name: String, dark: Boolean, fontScale: Float = 1f, ui: SettingsUi = SettingsUi(PanelPosition.Right, false, true, true, "0.9.0")) =
        shot(name, dark, fontScale, width = 411, height = 891) { SettingsScreen(ui, object : SettingsActions {}) }

    @Test fun settingsLight() = settings("settings_light", dark = false)
    @Test fun settingsDark() = settings("settings_dark", dark = true)
    @Test fun settingsFont13() = settings("settings_font13", dark = false, fontScale = 1.3f)
    @Test fun settingsFont20() = settings("settings_font20", dark = false, fontScale = 2f)
    @Test fun settingsDarkFont20() = settings("settings_dark_font20", dark = true, fontScale = 2f)
    @Test fun settingsOldAndroid() = settings("settings_untouched_old", dark = false, ui = SettingsUi(PanelPosition.Left, true, false, false, "0.9.0", tilePresets = setOf("normal")))

    @Test @Config(sdk = [36], qualifiers = IT) fun itSilentRefused() = edge("it_panel_silent_refused_dark", dark = true, ui = silentRefused)
    @Test @Config(sdk = [36], qualifiers = IT) fun itSilentRefusedFont20() = edge("it_panel_silent_refused_font20", fontScale = 2f, ui = silentRefused)
    @Test @Config(sdk = [36], qualifiers = IT) fun itCall() = edge("it_panel_call", dark = true, ui = inCall)
    @Test @Config(sdk = [36], qualifiers = IT) fun itCollapsed() = edge("it_panel_right_collapsed", expanded = false)
    @Test @Config(sdk = [36], qualifiers = IT) fun itCollapsedFont20() = edge("it_panel_right_collapsed_font20", expanded = false, fontScale = 2f)
    @Test @Config(sdk = [36], qualifiers = IT) fun itExpanded() = edge("it_panel_right_expanded")
    @Test @Config(sdk = [36], qualifiers = IT) fun itExpandedDarkFont20() = edge("it_panel_right_expanded_dark_font20", dark = true, fontScale = 2f)
    @Test @Config(sdk = [36], qualifiers = IT) fun itSettings() = settings("it_settings", dark = false)
    @Test @Config(sdk = [36], qualifiers = IT) fun itSettingsDark() = settings("it_settings_dark", dark = true)
    @Test @Config(sdk = [36], qualifiers = IT) fun itSettingsFont20() = settings("it_settings_font20", dark = false, fontScale = 2f)

    // An orange wallpaper's dynamic colours.
    private fun orange(name: String, width: Int = 411, height: Int = 620, content: @Composable () -> Unit) =
        shot(name, dark = true, width = width, height = height) { MaterialTheme(colorScheme = OrangeWallpaper) { content() } }

    private fun orangeEdge(name: String, expanded: Boolean) = orange(name) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
            EdgeVolumePanel(media, NoActions, expanded, {}, Modifier.padding(horizontal = 12.dp))
        }
    }

    @Test fun orangeCompact() = orangeEdge("orange_panel_compact", expanded = false)
    @Test fun orangeExpanded() = orangeEdge("orange_panel_expanded", expanded = true)
    @Test fun orangeSettings() = orange("orange_settings", height = 891) {
        SettingsScreen(SettingsUi(PanelPosition.Right, false, true, true, "0.9.0"), object : SettingsActions {})
    }
    @Test fun orangeDnd() = orange("orange_panel_dnd_tile", height = 720) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
            EdgeVolumePanel(ringBlocked, offersTile, true, {}, Modifier.padding(horizontal = 12.dp))
        }
    }

    private fun saved(message: String = "Saved to Quiet") = SnackbarHostState().also { state ->
        CoroutineScope(Dispatchers.Main).launch {
            state.showSnackbar(message, "Undo", duration = SnackbarDuration.Indefinite)
        }
    }

    @Test fun presetSaved() = shot("panel_right_expanded_saved", dark = false, width = 411, height = 620) {
        val state = remember { saved() }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
            EdgeVolumePanel(media, NoActions, true, {}, Modifier.padding(horizontal = 12.dp), snackbar = state)
        }
    }

    @Test fun presetSavedOnHeadphonesLargeFont() = shot("it_panel_360_saved_font20", dark = false, width = 360, height = 720, fontScale = 2f) {
        val state = remember { saved("Salvato in Normale, media per Cuffie del soggiorno WH-1000XM5") }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
            EdgeVolumePanel(media, NoActions, true, {}, Modifier.padding(horizontal = 12.dp), snackbar = state)
        }
    }

    private fun version(name: String, state: UpdateState, dark: Boolean = false, fontScale: Float = 1f) =
        settings(name, dark, fontScale, SettingsUi(PanelPosition.Right, false, true, false, "0.5.0", state))

    @Test fun updateAvailable() = version("settings_update_available", UpdateState.Available("0.6.0"))
    @Test fun updateDownloading() = version("settings_update_downloading", UpdateState.Downloading(40), dark = true)
    @Test fun updateFailedFont20() = version("settings_update_failed_font20", UpdateState.Failed(Failure.Unavailable), fontScale = 2f)
    @Test @Config(sdk = [36], qualifiers = IT) fun itUpdatePermission() = version("it_settings_update_permission", UpdateState.NeedsPermission)
    @Test @Config(sdk = [36], qualifiers = IT) fun itUpdateFont20() =
        version("it_settings_update_font20", UpdateState.Failed(Failure.Mismatch), dark = true, fontScale = 2f)

    // Every stream that can be muted, muted: each shows its own crossed-out icon.
    private val allMuted = media.copy(
        volumes = AudioStream.entries.associateWith { StreamVolume(0, 0, 7) },
        ringer = RingerMode.Silent,
    )
    private val reordered = media.copy(streams = listOf(AudioStream.Alarm, AudioStream.Notification, AudioStream.Ring, AudioStream.Media))

    private fun expanded(name: String, ui: PanelUi, dark: Boolean, fontScale: Float = 1f) =
        edge(name, dark, fontScale = fontScale, ui = ui)

    @Test fun mutedLight() = expanded("panel_muted_light", allMuted, dark = false)
    @Test fun mutedDark() = expanded("panel_muted_dark", allMuted, dark = true)
    @Test fun mutedFont20() = expanded("panel_muted_font20", allMuted, dark = false, fontScale = 2f)
    @Test fun reorderedPanel() = expanded("panel_reordered", reordered, dark = false)

    // The whole settings screen, on a window tall enough to hold it.
    private fun tall(name: String, dark: Boolean, fontScale: Float = 1f, width: Int = 411) = shot(name, dark, fontScale, width = width, height = 1700) {
        SettingsScreen(SettingsUi(PanelPosition.Right, false, true, true, "0.9.0"), object : SettingsActions {})
    }

    @Test @Config(sdk = [36], qualifiers = TALL) fun allSettingsLight() = tall("settings_all_light", dark = false)
    @Test @Config(sdk = [36], qualifiers = TALL) fun allSettingsDark() = tall("settings_all_dark", dark = true)
    @Test @Config(sdk = [36], qualifiers = TALL) fun allSettingsFont13() = tall("settings_all_font13", dark = false, fontScale = 1.3f)
    @Test @Config(sdk = [36], qualifiers = TALL) fun allSettingsFont20() = tall("settings_all_font20", dark = false, fontScale = 2f)
    @Test @Config(sdk = [36], qualifiers = "it-rIT-$TALL") fun itAllSettings() = tall("it_settings_all", dark = false)
    @Test @Config(sdk = [36], qualifiers = "it-rIT-$TALL") fun itAllSettingsFont13() = tall("it_settings_all_font13", dark = true, fontScale = 1.3f)
    @Test @Config(sdk = [36], qualifiers = "it-rIT-$TALL") fun itAllSettingsFont20() = tall("it_settings_all_font20", dark = true, fontScale = 2f)
    @Test @Config(sdk = [36], qualifiers = "it-rIT-w360dp-h1700dp-xxhdpi") fun itAllSettingsNarrow() = tall("it_settings_all_360", dark = false, width = 360)
    @Test @Config(sdk = [36], qualifiers = "it-rIT-w360dp-h1700dp-xxhdpi") fun itAllSettingsNarrowFont20() =
        tall("it_settings_all_360_font20", dark = false, fontScale = 2f, width = 360)

    // With the tile there, the row that chooses what a tap does.
    private fun tile(name: String, dark: Boolean, fontScale: Float = 1f, width: Int = 411) = shot(name, dark, fontScale, width = width, height = 1700) {
        SettingsScreen(
            SettingsUi(PanelPosition.Left, false, true, false, "0.9.0", tilePresets = setOf("quiet", "normal"), tileWaits = true),
            object : SettingsActions {},
        )
    }

    @Test @Config(sdk = [36], qualifiers = TALL) fun tileSettingsLight() = tile("settings_tile_light", dark = false)
    @Test @Config(sdk = [36], qualifiers = TALL) fun tileSettingsDark() = tile("settings_tile_dark", dark = true)
    @Test @Config(sdk = [36], qualifiers = TALL) fun tileSettingsFont13() = tile("settings_tile_font13", dark = false, fontScale = 1.3f)
    @Test @Config(sdk = [36], qualifiers = "it-rIT-w360dp-h1700dp-xxhdpi") fun itTileSettings() = tile("it_settings_tile_360", dark = false, width = 360)
    @Test @Config(sdk = [36], qualifiers = "it-rIT-w360dp-h1700dp-xxhdpi") fun itTileSettingsFont20() =
        tile("it_settings_tile_360_font20", dark = false, fontScale = 2f, width = 360)

    private companion object {
        const val TALL = "w411dp-h1700dp-xxhdpi"
        const val IT = "it-rIT-w411dp-h891dp-xxhdpi"
    }
}
