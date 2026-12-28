// SPDX-License-Identifier: GPL-3.0-or-later AND MIT
// Test pattern adapted from AudioOutputSwitcher (https://github.com/weslley75/AudioOutputSwitcher),
// AudioOutputTileServiceTest.kt, Copyright (c) 2025 WA Systems, MIT License (see NOTICE).
package io.github.micheledg.openvolume.tile

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.github.micheledg.openvolume.settings.SettingsStore
import io.github.micheledg.openvolume.ui.SettingsActivity
import io.github.micheledg.openvolume.ui.VolumeDialogActivity
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.spyk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class TileLaunchTest {
    private lateinit var service: PanelTileService

    @Before
    fun setUp() {
        service = Robolectric.setupService(PanelTileService::class.java)
    }

    @Test
    @Config(sdk = [34, 36])
    fun usesAPendingIntentOnAndroid14AndLater() {
        val spy = spyk(service)
        every { spy.startActivityAndCollapse(any<PendingIntent>()) } just runs
        assertTrue(spy.tryStartActivity(VolumeDialogActivity.intent(spy)))
        verify { spy.startActivityAndCollapse(any<PendingIntent>()) }
        @Suppress("DEPRECATION")
        verify(exactly = 0) { spy.startActivityAndCollapse(any<Intent>()) }
    }

    @Test
    @Config(sdk = [31, 33])
    fun usesTheIntentBeforeAndroid14() {
        val spy = spyk(service)
        @Suppress("DEPRECATION")
        every { spy.startActivityAndCollapse(any<Intent>()) } just runs
        assertTrue(spy.tryStartActivity(VolumeDialogActivity.intent(spy)))
        @Suppress("DEPRECATION")
        verify { spy.startActivityAndCollapse(any<Intent>()) }
    }

    @Test
    @Config(sdk = [36])
    fun reportsFailureInsteadOfThrowing() {
        val spy = spyk(service)
        every { spy.startActivityAndCollapse(any<PendingIntent>()) } throws IllegalStateException("not allowed")
        assertFalse(spy.tryStartActivity(VolumeDialogActivity.intent(spy)))
    }

    @Test
    @Config(sdk = [34, 35, 36])
    fun theTileCarriesTheActivityFromAndroid14() {
        val tile = mockk<Tile>(relaxed = true)
        val spy = spyk(service)
        every { spy.qsTile } returns tile
        spy.onStartListening()
        val launch = slot<PendingIntent>()
        verify {
            tile.activityLaunchForClick = capture(launch)
            tile.updateTile()
        }
        val saved = shadowOf(launch.captured)
        assertTrue(saved.isActivityIntent)
        assertTrue(saved.isImmutable)
        assertEquals(VolumeDialogActivity::class.java.name, saved.savedIntent.component?.className)
        assertEquals(Intent.ACTION_VIEW, saved.savedIntent.action)
    }

    @Test
    @Config(sdk = [31, 33, 34, 36])
    fun aClickThatReachesTheServiceOpensTheActivity() {
        val spy = spyk(service)
        // The PendingIntent overload does not exist before Android 14.
        val pending = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        if (pending) every { spy.startActivityAndCollapse(any<PendingIntent>()) } just runs
        @Suppress("DEPRECATION")
        every { spy.startActivityAndCollapse(any<Intent>()) } just runs
        spy.onClick()
        if (pending) {
            verify { spy.startActivityAndCollapse(any<PendingIntent>()) }
        } else {
            @Suppress("DEPRECATION")
            verify { spy.startActivityAndCollapse(any<Intent>()) }
        }
    }

    @Test
    @Config(sdk = [36])
    fun requestsThatAskForDifferentThingsAreDifferentPendingIntents() {
        val open = service.activityPendingIntent(VolumeDialogActivity.intent(service))
        val output = service.activityPendingIntent(VolumeDialogActivity.intent(service, openOutputSwitcher = true))
        val quiet = service.activityPendingIntent(VolumeDialogActivity.presetIntent(service, "quiet"))
        assertEquals(3, setOf(open, output, quiet).size)
    }

    @Test
    @Config(sdk = [33, 36])
    fun theTileRemembersWhetherItIsAdded() {
        val settings = SettingsStore(service)
        assertFalse(settings.panelTileAdded)
        service.onTileAdded()
        assertTrue(settings.panelTileAdded)
        service.onTileRemoved()
        assertFalse(settings.panelTileAdded)
        // An install upgraded with the tile already there only ever hears this.
        service.onStartListening()
        assertTrue(settings.panelTileAdded)
        service.onStopListening()
        // The other tile is told apart.
        assertFalse(settings.tileAdded)
    }

    /** Active: Quick Settings shows it without a connection, which the tile of the presets needs. */
    @Test
    @Config(sdk = [36])
    fun onlyThePanelTileIsActiveAndBothOpenTheSettingsOnALongPress() {
        val packages = service.packageManager
        fun active(type: Class<*>) = packages.getServiceInfo(ComponentName(service, type), PackageManager.GET_META_DATA)
            .metaData.getBoolean(TileService.META_DATA_ACTIVE_TILE)
        assertTrue(active(PanelTileService::class.java))
        assertFalse(active(VolumeTileService::class.java))
        val longPress = Intent(TileService.ACTION_QS_TILE_PREFERENCES).setPackage(service.packageName)
        assertEquals(
            listOf(SettingsActivity::class.java.name),
            packages.queryIntentActivities(longPress, 0).map { it.activityInfo.name },
        )
    }
}
