// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.CompositionLocalProvider
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.audio.DEFAULT_STREAM_ORDER
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.RingerMode
import io.github.micheledg.openvolume.audio.StreamVolume
import io.github.micheledg.openvolume.settings.PanelPosition
import io.github.micheledg.openvolume.settings.SettingsStore
import io.github.micheledg.openvolume.tile.OwnTile
import io.github.micheledg.openvolume.update.Failure
import io.github.micheledg.openvolume.update.UpdateState
import org.robolectric.Robolectric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class SettingsAndAccessibilityTest {
    @get:Rule
    val compose = createComposeRule()

    private var appSettingsOpened = 0
    private var accessAsked = 0
    private var dismissed = 0
    private var switcherOpened = 0

    private val actions = object : PanelActions {
        override fun openOutputSwitcher() { switcherOpened++ }
        override fun openPolicyAccess() { accessAsked++ }
        override fun dismiss() { dismissed++ }
        override fun openAppSettings() { appSettingsOpened++ }
    }

    private val media = PanelUi.of(AudioStream.Media, StreamVolume(0, 0, 15), activePreset = "quiet")

    private fun show(content: @Composable () -> Unit) = compose.setContent { OpenVolumeTheme(dynamic = false) { content() } }

    @Composable
    private fun panel(ui: PanelUi) = EdgeVolumePanel(ui, actions)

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
    fun thePanelOpensTheAppSettingsFromAVisibleButton() {
        show { EdgeVolumePanel(media, actions) }
        compose.onNodeWithContentDescription("OpenVolume settings").performClick()
        assertEquals(1, appSettingsOpened)
        assertTargetsAreLargeEnough()
    }

    @Test
    fun thePanelHasLargeTargetsAndSaysItIsMuted() {
        show { EdgeVolumePanel(media, actions) }
        compose.onNodeWithContentDescription("Unmute Media")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Muted"))
        assertTargetsAreLargeEnough()
    }

    @Test
    fun theActivePresetIsAnnouncedAsSelected() {
        show { panel(media) }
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
        compose.onNodeWithText("Reset presets").performScrollTo().assertIsEnabled().performClick()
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
        compose.onNodeWithText("Volume tile").assertDoesNotExist()
        compose.onNodeWithText("Add").assertDoesNotExist()
    }

    @Test
    fun theTileRowIsEitherAddingItOrChoosingWhatATapDoes() {
        var canAdd by mutableStateOf(true)
        show { SettingsScreen(SettingsUi(PanelPosition.Right, false, false, canAdd, "1"), object : SettingsActions {}) }
        compose.onNodeWithText("Presets tile").assertExists()
        compose.onNodeWithText("Quiet").assertDoesNotExist()
        canAdd = false
        compose.onNodeWithText("Presets tile").assertExists()
        compose.onNodeWithText("Quiet").assertExists()
    }

    @Test
    fun eachTileIsAddedFromItsOwnRow() {
        val added = mutableListOf<OwnTile>()
        show {
            SettingsScreen(
                SettingsUi(PanelPosition.Right, false, false, true, "1", canAddPanelTile = true),
                object : SettingsActions { override fun addTile(tile: OwnTile) { added += tile } },
            )
        }
        compose.onNodeWithText("Volume tile").performScrollTo().performClick()
        compose.onNodeWithText("Presets tile").performScrollTo().performClick()
        assertEquals(listOf(OwnTile.Panel, OwnTile.Presets), added)
        assertTargetsAreLargeEnough()
    }

    // Real text widths: without native graphics a label is a few pixels wide.
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun tryEndsWhereAddEnds() {
        show { SettingsScreen(SettingsUi(PanelPosition.Right, false, false, true, "1"), object : SettingsActions {}) }
        val tryRight = compose.onNodeWithText("Try", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.right
        val addRight = compose.onNodeWithText("Add", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.right
        assertEquals(addRight, tryRight, 1f)
        assertTargetsAreLargeEnough()
    }

    @Test
    fun thePositionIsAChoiceOfOne() {
        var chosen: PanelPosition? = null
        show {
            SettingsScreen(
                SettingsUi(PanelPosition.Right, false, false, false, "1"),
                object : SettingsActions { override fun setPosition(position: PanelPosition) { chosen = position } },
            )
        }
        compose.onNodeWithText("Right").assertIsOn()
        compose.onNodeWithText("Left").assertIsOff().assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)).performClick()
        assertEquals(PanelPosition.Left, chosen)
    }

    @Test
    fun theSettingsScreenOffersTheTileOnlyWhileItIsNotThere() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = SettingsStore(context)
        store.tileAdded = true
        store.panelTileAdded = true
        Robolectric.buildActivity(SettingsActivity::class.java).use { activity ->
            activity.setup()
            compose.onNodeWithText("Add").assertDoesNotExist()
            // Removed from Quick Settings while the screen was away.
            store.panelTileAdded = false
            activity.pause().resume()
            compose.waitForIdle()
            compose.onNodeWithText("Volume tile").assertExists()
            compose.onNodeWithText("Quiet").assertExists()
        }
    }

    @Test
    fun theVersionRowChecksInstallsAndRetries() {
        var state by mutableStateOf<UpdateState>(UpdateState.Idle)
        val asked = mutableListOf<String>()
        show {
            SettingsScreen(
                SettingsUi(PanelPosition.Right, false, false, false, "0.5.0", state),
                object : SettingsActions {
                    override fun checkForUpdates() { asked += "check" }
                    override fun installUpdate() { asked += "install" }
                    override fun retryUpdate() { asked += "retry" }
                    override fun allowInstalls() { asked += "allow" }
                },
            )
        }
        fun tap(label: String) = compose.onNodeWithText(label).performScrollTo().performClick()
        tap("Check for updates")
        assertTargetsAreLargeEnough()
        state = UpdateState.Available("0.6.0")
        tap("Update to 0.6.0")
        state = UpdateState.NeedsPermission
        tap("Allow")
        state = UpdateState.Failed(Failure.Download)
        compose.onNodeWithText("Could not download the update").assertExists()
        tap("Retry")
        state = UpdateState.Downloading(40)
        compose.onNodeWithText("Downloading… 40%").assertExists()
        compose.onNodeWithText("Retry").assertDoesNotExist()
        assertEquals(listOf("check", "install", "allow", "retry"), asked)
    }

    @Test
    fun theWholeOutputRowOpensTheSwitcher() {
        show { panel(media) }
        compose.onNodeWithText("Playing on").performClick()
        assertEquals(1, switcherOpened)
        compose.onNodeWithText("Switch").assertDoesNotExist()
        compose.onNodeWithText("Sound settings").assertDoesNotExist()
    }

    @Test
    fun theSettingsScreenOpensTheSoundSettings() {
        var opened = 0
        show {
            SettingsScreen(
                SettingsUi(PanelPosition.Right, false, false, true, "1"),
                object : SettingsActions { override fun openSoundSettings() { opened++ } },
            )
        }
        compose.onNodeWithText("Sound settings").performScrollTo().performClick()
        assertEquals(1, opened)
        assertTargetsAreLargeEnough()
    }

    @Test
    fun theRingButtonSaysTheRingerMode() {
        val ring = PanelUi.of(AudioStream.Ring, StreamVolume(0, 0, 7)).copy(ringer = RingerMode.Vibrate)
        show { EdgeVolumePanel(ring, actions) }
        compose.onNodeWithContentDescription("Ringer mode")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Vibrate"))
        assertTargetsAreLargeEnough()
    }

    @Test
    fun theCallVolumeComesWithoutAMuteButton() {
        val call = PanelUi.of(AudioStream.Call, StreamVolume(3, 1, 5))
        show { EdgeVolumePanel(call, actions) }
        // No number on screen; TalkBack still reads the level.
        compose.onNodeWithText("60", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Call volume")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "60 percent"))
        compose.onNodeWithContentDescription("Mute Call").assertDoesNotExist()
        assertTargetsAreLargeEnough()
    }

    @Test
    fun thePanelShowsNoLevelNumber() {
        show { panel(PanelUi.of(AudioStream.Media, StreamVolume(6, 0, 15))) }
        compose.onNodeWithText("40", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Media volume")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "40 percent"))
    }

    @Test
    fun theChevronClosesThePanel() {
        show { panel(media) }
        compose.onNodeWithContentDescription("Close").performClick()
        assertEquals(1, dismissed)
    }

    /** The ring slider is out of reach, so it cannot be selected: the notice must not wait for that. */
    @Test
    fun thePanelSaysWhySlidersAreOffAndAsksForAccess() {
        val blocked = media.copy(blocked = setOf(AudioStream.Ring, AudioStream.Notification))
        show { panel(blocked) }
        compose.onNodeWithContentDescription("Ring volume").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Media volume").assertIsEnabled()
        compose.onNodeWithText("Allow").performClick()
        assertEquals(1, accessAsked)
    }

    @Test
    fun aRefusedSilentAsksForAccess() {
        show { panel(media.copy(silentRefused = true)) }
        compose.onNodeWithText("Silent needs Do Not Disturb access.").assertExists()
    }

    @Test
    fun thePanelOffersTheTileOnlyWhereTheHostCan() {
        var added = 0
        var offer by mutableStateOf(true)
        show {
            val host = object : PanelActions by actions {
                override val addTile: (() -> Unit)? get() = if (offer) ({ added++ }) else null
            }
            EdgeVolumePanel(media, host)
        }
        compose.onNodeWithText("Add to Quick Settings").performClick()
        assertEquals(1, added)
        assertTargetsAreLargeEnough()
        offer = false
        compose.onNodeWithText("Add to Quick Settings").assertDoesNotExist()
    }

    @Test
    fun thePanelShowsFiveStreamsDuringACall() {
        show { EdgeVolumePanel(PanelUi.of(AudioStream.Call, StreamVolume(3, 1, 5)), actions) }
        listOf("Call volume", "Media volume", "Ring volume", "Notification volume", "Alarm volume").forEach {
            compose.onNodeWithContentDescription(it).assertExists()
        }
        assertTargetsAreLargeEnough()
    }

    private fun settingsWith(actions: SettingsActions, ui: () -> SettingsUi) = show { SettingsScreen(ui(), actions) }

    @Test
    fun thePresetsOfTheTileAreChosenOneByOne() {
        var chosen by mutableStateOf(setOf("quiet", "normal", "loud"))
        settingsWith(object : SettingsActions {
            override fun setTilePresets(presets: Set<String>) { chosen = presets }
        }) { SettingsUi(PanelPosition.Right, false, false, false, "1", tilePresets = chosen) }
        compose.onNodeWithText("Quiet").performScrollTo().assertIsOn().performClick()
        assertEquals(setOf("normal", "loud"), chosen)
        compose.onNodeWithText("Quiet").assertIsOff()
        compose.onNodeWithText("Normal").performClick()
        compose.onNodeWithText("Loud").performClick()
        // The last one stays: the tile has nothing to do without.
        assertEquals(setOf("loud"), chosen)
        compose.onNodeWithText("Loud").assertIsOn()
    }

    private var order by mutableStateOf(DEFAULT_STREAM_ORDER)

    private fun orderSettings() = settingsWith(object : SettingsActions {
        override fun setStreamOrder(order: List<AudioStream>) { this@SettingsAndAccessibilityTest.order = order }
    }) { SettingsUi(PanelPosition.Right, false, false, false, "1", streamOrder = order) }

    private fun move(name: String, action: String) {
        val node = compose.onNodeWithText(name).fetchSemanticsNode()
        compose.runOnUiThread { node.config[SemanticsActions.CustomActions].first { it.label == action }.action() }
        compose.waitForIdle()
    }

    private fun actionsOf(name: String) =
        compose.onNodeWithText(name).fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label }

    @Test
    fun theOrderCanBeChangedWithoutDragging() {
        orderSettings()
        assertEquals(listOf("Move right"), actionsOf("Media"))
        assertEquals(listOf("Move left"), actionsOf("Alarm"))
        compose.onNodeWithText("Media").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "1 of 4"))
        move("Media", "Move right")
        assertEquals(listOf(AudioStream.Ring, AudioStream.Media, AudioStream.Notification, AudioStream.Alarm), order)
        move("Alarm", "Move left")
        assertEquals(listOf(AudioStream.Ring, AudioStream.Media, AudioStream.Alarm, AudioStream.Notification), order)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun draggingSidewaysMovesAVolume() {
        orderSettings()
        // Media from the first column to the last.
        compose.onNodeWithTag(STREAM_ORDER_TAG, useUnmergedTree = true).performScrollTo().performTouchInput {
            swipe(Offset(width * 0.125f, centerY), Offset(width * 0.875f, centerY), durationMillis = 400)
        }
        compose.waitForIdle()
        assertEquals("after the first drag", listOf(AudioStream.Ring, AudioStream.Notification, AudioStream.Alarm, AudioStream.Media), order)
        // And back by one.
        compose.onNodeWithTag(STREAM_ORDER_TAG, useUnmergedTree = true).performTouchInput {
            swipe(Offset(width * 0.875f, centerY), Offset(width * 0.625f, centerY), durationMillis = 400)
        }
        compose.waitForIdle()
        assertEquals(listOf(AudioStream.Ring, AudioStream.Notification, AudioStream.Media, AudioStream.Alarm), order)
    }

    /** In large text the volumes are a list, dragged by its handles. */
    @Test
    fun inLargeTextAVolumeMovesUpAndDown() {
        compose.setContent {
            val config = Configuration(LocalConfiguration.current).also { it.fontScale = 2f }
            CompositionLocalProvider(LocalConfiguration provides config, LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                OpenVolumeTheme(dynamic = false) {
                    SettingsScreen(
                        SettingsUi(PanelPosition.Right, false, false, false, "1", streamOrder = order),
                        object : SettingsActions {
                            override fun setStreamOrder(order: List<AudioStream>) { this@SettingsAndAccessibilityTest.order = order }
                        },
                    )
                }
            }
        }
        fun drag(x: Float, from: Float, to: Float) {
            compose.onNodeWithTag(STREAM_ORDER_TAG, useUnmergedTree = true).performTouchInput {
                swipe(Offset(width * x, height * from), Offset(width * x, height * to), durationMillis = 400)
            }
            compose.waitForIdle()
        }
        drag(0.95f, 0.125f, 0.625f)
        assertEquals(listOf(AudioStream.Ring, AudioStream.Notification, AudioStream.Media, AudioStream.Alarm), order)
        assertEquals(listOf("Move up", "Move down"), actionsOf("Media"))
        // Anywhere else the screen scrolls.
        drag(0.3f, 0.625f, 0.125f)
        assertEquals(listOf(AudioStream.Ring, AudioStream.Notification, AudioStream.Media, AudioStream.Alarm), order)
    }

    /** Behind three other app tiles the first tap waits; only then is there something to say. */
    @Test
    fun aLateTileIsExplained() {
        var late by mutableStateOf(false)
        show { SettingsScreen(SettingsUi(PanelPosition.Right, false, false, false, "1", tileWaits = late), object : SettingsActions {}) }
        compose.onNodeWithText("The Presets tile answers late").assertDoesNotExist()
        late = true
        compose.onNodeWithText("The Presets tile answers late").performScrollTo().assertExists()
    }

    /** At its minimum an alarm still sounds on most phones. */
    @Test
    fun anAlarmThatStillSoundsIsNotShownAsMuted() {
        var min by mutableStateOf(1)
        show { panel(media.copy(volumes = media.volumes + (AudioStream.Alarm to StreamVolume(min, min, 7)))) }
        compose.onNodeWithContentDescription("Unmute Alarm").assertDoesNotExist()
        compose.onNodeWithContentDescription("Mute Alarm").assertDoesNotExist()
        min = 0
        compose.onNodeWithContentDescription("Unmute Alarm").assertExists()
    }

    @Test
    fun thePanelFollowsTheChosenOrder() {
        val streams = DEFAULT_STREAM_ORDER.reversed()
        show { EdgeVolumePanel(media.copy(streams = streams), actions) }
        val lefts = listOf("Alarm volume", "Notification volume", "Ring volume", "Media volume")
            .map { compose.onNodeWithContentDescription(it).fetchSemanticsNode().boundsInRoot.left }
        assertEquals(lefts.sorted(), lefts)
    }

    @Test
    fun eachMutedStreamHasItsOwnIcon() {
        assertEquals(R.drawable.ic_volume_off, AudioStream.Media.mutedIcon)
        assertEquals(R.drawable.ic_notifications_off, AudioStream.Notification.mutedIcon)
        assertEquals(R.drawable.ic_alarm_off, AudioStream.Alarm.mutedIcon)
        assertEquals(AudioStream.Ring.icon, AudioStream.Ring.mutedIcon)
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
