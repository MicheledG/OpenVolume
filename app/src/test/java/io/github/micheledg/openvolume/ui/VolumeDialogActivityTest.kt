// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import android.content.Intent
import android.os.Looper
import android.service.quicksettings.TileService
import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.settings.PanelPosition
import io.github.micheledg.openvolume.settings.SettingsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowToast
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class VolumeDialogActivityTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val tap = VolumeDialogActivity.intent(context)
    private val longPress = Intent(context, VolumeDialogActivity::class.java).setAction(TileService.ACTION_QS_TILE_PREFERENCES)

    @Before
    fun setUp() {
        SettingsStore(context).setPosition(PanelPosition.Right)
        ShadowDialog.reset()
    }

    private fun controller(intent: Intent) = Robolectric.buildActivity(VolumeDialogActivity::class.java, intent)

    private fun settle() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        compose.waitForIdle()
    }

    private fun assertExpanded(expanded: Boolean) {
        val presets = compose.onNodeWithText("Quiet")
        if (expanded) presets.assertExists() else presets.assertDoesNotExist()
    }

    @Test
    fun theDialogWaitsForTheFirstFrameOfTheWindow() {
        val activity = controller(tap).create()
        assertNull(ShadowDialog.getLatestDialog())
        activity.start().resume().visible()
        assertNull(ShadowDialog.getLatestDialog())
        settle()
        assertTrue(ShadowDialog.getLatestDialog().isShowing)
    }

    @Test
    fun leavingBeforeTheFirstFrameShowsNothing() {
        controller(tap).create().destroy()
        settle()
        assertNull(ShadowDialog.getLatestDialog())
    }

    @Test
    fun aTapOpensTheCompactPanel() {
        controller(tap).setup()
        settle()
        compose.onNodeWithContentDescription("All volumes").assertExists()
        assertExpanded(false)
    }

    private val launch = Intent(context, VolumeDialogActivity::class.java).setAction(Intent.ACTION_MAIN)

    @Test
    fun aLaunchOffersTheTileAndWaitsForTheAnswer() {
        controller(launch).setup()
        settle()
        compose.onNodeWithText("Add to Quick Settings").assertExists()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(30))
        compose.mainClock.advanceTimeBy(30_000)
        compose.waitForIdle()
        assertTrue(ShadowDialog.getLatestDialog().isShowing)
    }

    @Test
    fun aLaunchWithTheTileThereIsTheWholePanel() {
        SettingsStore(context).tileAdded = true
        controller(launch).setup()
        settle()
        assertExpanded(true)
        compose.onNodeWithText("Add to Quick Settings").assertDoesNotExist()
    }

    @Test
    fun aLongPressOnTheTileOpensThePanelExpanded() {
        controller(longPress).setup()
        settle()
        assertExpanded(true)
    }

    @Test
    fun aLongPressExpandsThePanelThatIsAlreadyOpen() {
        val activity = controller(tap).setup()
        settle()
        activity.newIntent(longPress)
        settle()
        assertExpanded(true)
    }

    @Test
    fun aPresetPickedInThePanelIsTheTilesLast() {
        controller(longPress).setup()
        settle()
        compose.onNodeWithText("Loud").performClick()
        compose.waitForIdle()
        assertEquals("loud", SettingsStore(context).lastTileApply?.preset)
    }

    /** Otherwise the next tap on the tile would go on from the undone preset, to a louder one. */
    @Test
    fun undoingASaveAlsoTakesBackTheTilesLast() {
        val settings = SettingsStore(context)
        controller(longPress).setup()
        settle()
        compose.onNodeWithText("Quiet").performClick()
        compose.waitForIdle()
        val before = settings.lastTileApply
        compose.onNodeWithText("Normal").performSemanticsAction(SemanticsActions.OnLongClick)
        compose.waitForIdle()
        assertEquals("normal", settings.lastTileApply?.preset)
        compose.onNodeWithText("Undo").performClick()
        compose.waitForIdle()
        assertEquals("quiet", before?.preset)
        assertEquals(before, settings.lastTileApply)
    }

    private fun waitWithoutTouching() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(20))
        compose.mainClock.advanceTimeBy(20_000)
        compose.waitForIdle()
    }

    @Test
    fun thePanelClosesByItselfButNotUnderAScreenReader() {
        controller(longPress).setup()
        settle()
        waitWithoutTouching()
        assertFalse(ShadowDialog.getLatestDialog().isShowing)

        shadowOf(context.getSystemService(AccessibilityManager::class.java)).setTouchExplorationEnabled(true)
        controller(longPress).setup()
        settle()
        waitWithoutTouching()
        assertTrue(ShadowDialog.getLatestDialog().isShowing)
    }

    @Test
    fun theExpandedPanelSurvivesRecreation() {
        val activity = controller(longPress).setup()
        settle()
        activity.recreate()
        settle()
        assertExpanded(true)
    }

    @Test
    fun aPresetIsStillAppliedWithoutADialog() {
        val activity = controller(VolumeDialogActivity.presetIntent(context, "quiet")).setup()
        settle()
        assertNull(ShadowDialog.getLatestDialog())
        assertTrue(activity.get().isFinishing)
        // The tile goes on from here.
        assertEquals("quiet", SettingsStore(context).lastTileApply?.preset)
    }

    @Test
    fun theOutputSwitcherIsAskedForOnceTheDialogExists() {
        controller(VolumeDialogActivity.intent(context, openOutputSwitcher = true)).setup()
        assertNull(ShadowToast.getLatestToast())
        settle()
        // There is no system switcher here, so the request ends in the message that says so.
        assertEquals(context.getString(R.string.output_unavailable), ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun recreationBeforeTheFirstFrameStillShowsTheDialog() {
        val activity = controller(tap).create().start().resume().visible()
        activity.recreate()
        settle()
        assertEquals(1, ShadowDialog.getShownDialogs().count { it.isShowing })
    }
}
