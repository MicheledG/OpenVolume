// SPDX-License-Identifier: GPL-3.0-or-later AND MIT
// Test pattern adapted from AudioOutputSwitcher (https://github.com/weslley75/AudioOutputSwitcher),
// AudioOutputTileServiceTest.kt, Copyright (c) 2025 WA Systems, MIT License (see NOTICE).
package io.github.micheledg.openvolume.tile

import android.app.PendingIntent
import android.content.Intent
import io.github.micheledg.openvolume.ui.VolumeDialogActivity
import io.mockk.every
import io.mockk.just
import io.mockk.runs
import io.mockk.spyk
import io.mockk.verify
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class TileLaunchTest {
    private lateinit var service: VolumeTileService

    @Before
    fun setUp() {
        service = Robolectric.setupService(VolumeTileService::class.java)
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
    @Config(sdk = [36])
    fun opensTheActivityOnAndroid16BecauseOfAudioHardening() {
        val spy = spyk(service)
        every { spy.startActivityAndCollapse(any<PendingIntent>()) } just runs
        spy.onClick()
        verify(exactly = 0) { spy.showVolumeDialog() }
        verify { spy.startActivityAndCollapse(any<PendingIntent>()) }
    }

    @Test
    @Config(sdk = [35])
    fun opensTheActivityWhenTheDialogCannotBeShown() {
        val spy = spyk(service)
        every { spy.showVolumeDialog() } returns false
        every { spy.startActivityAndCollapse(any<PendingIntent>()) } just runs
        spy.onClick()
        verify { spy.startActivityAndCollapse(any<PendingIntent>()) }
    }

    @Test
    @Config(sdk = [34, 35])
    fun showsTheDialogOverTheShadeBeforeAndroid16() {
        val spy = spyk(service)
        every { spy.showVolumeDialog() } returns true
        spy.onClick()
        verify(exactly = 0) { spy.startActivityAndCollapse(any<PendingIntent>()) }
    }
}
