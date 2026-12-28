// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import android.content.Intent
import android.media.AudioManager
import android.os.Looper
import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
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
    fun aTapOpensTheWholePanel() {
        controller(tap).setup()
        settle()
        compose.onNodeWithText("Quiet").assertExists()
        // Offered only from the app's icon.
        compose.onNodeWithText("Add to Quick Settings").assertDoesNotExist()
    }

    /** Swipes the panel by [dp], to the right when positive, starting on the media slider. */
    private fun swipePanel(dp: Int, millisPerStep: Long = 16, down: Int = 0) {
        // The panel waits up to 400 ms on this clock to come in; before that a finger finds nothing.
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithContentDescription("Media volume").performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset((dp / 10).dp.toPx(), (down / 10).dp.toPx()), millisPerStep) }
            // Held still, so that only the distance counts.
            if (millisPerStep > 50) repeat(3) { moveBy(Offset.Zero, 100) }
            up()
        }
        compose.waitForIdle()
        settle()
    }

    private fun isShowing() = ShadowDialog.getLatestDialog().isShowing

    @Test
    fun aSwipeTowardsItsEdgeTakesThePanelAwayAndChangesNoVolume() {
        val audio = context.getSystemService(AudioManager::class.java)
        val before = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        controller(tap).setup()
        settle()
        swipePanel(-200)
        assertTrue("away from the edge", isShowing())
        swipePanel(30, millisPerStep = 100)
        assertTrue("a little and slowly", isShowing())
        swipePanel(200)
        assertFalse(isShowing())
        assertEquals(before, audio.getStreamVolume(AudioManager.STREAM_MUSIC))
    }

    /** Past 30 degrees the slider under the finger would take a fast swipe for its own. */
    @Test
    fun aSlantedSwipeTakesThePanelAwayAndChangesNoVolume() {
        val audio = context.getSystemService(AudioManager::class.java)
        val before = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        controller(tap).setup()
        settle()
        swipePanel(250, down = 190)
        assertEquals(before, audio.getStreamVolume(AudioManager.STREAM_MUSIC))
        assertFalse(isShowing())
    }

    @Test
    fun onTheLeftEdgeTheSwipeGoesLeft() {
        SettingsStore(context).setPosition(PanelPosition.Left)
        controller(tap).setup()
        settle()
        swipePanel(200)
        assertTrue(isShowing())
        swipePanel(-200)
        assertFalse(isShowing())
    }

    @Test
    fun theChevronTakesThePanelAway() {
        controller(tap).setup()
        settle()
        compose.onNodeWithContentDescription("Close").performClick()
        compose.waitForIdle()
        settle()
        assertFalse(isShowing())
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
        SettingsStore(context).panelTileAdded = true
        controller(launch).setup()
        settle()
        compose.onNodeWithText("Quiet").assertExists()
        compose.onNodeWithText("Add to Quick Settings").assertDoesNotExist()
    }

    @Test
    fun aPresetPickedInThePanelIsTheTilesLast() {
        controller(tap).setup()
        settle()
        compose.onNodeWithText("Loud").performClick()
        compose.waitForIdle()
        assertEquals("loud", SettingsStore(context).lastTileApply?.preset)
    }

    /** Otherwise the next tap on the tile would go on from the undone preset, to a louder one. */
    @Test
    fun undoingASaveAlsoTakesBackTheTilesLast() {
        val settings = SettingsStore(context)
        controller(tap).setup()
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
        controller(tap).setup()
        settle()
        waitWithoutTouching()
        assertFalse(ShadowDialog.getLatestDialog().isShowing)

        shadowOf(context.getSystemService(AccessibilityManager::class.java)).setTouchExplorationEnabled(true)
        controller(tap).setup()
        settle()
        waitWithoutTouching()
        assertTrue(ShadowDialog.getLatestDialog().isShowing)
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
