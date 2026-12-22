// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.audio

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class VolumeControllerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val audio = context.getSystemService(AudioManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private lateinit var controller: VolumeController

    @Before
    fun setUp() {
        controller = VolumeController(context)
    }

    @Test
    fun setsTheVolumeWithoutShowingTheSystemPanel() {
        assertEquals(SetResult.Done, controller.setVolume(AudioStream.Media, 5))
        assertEquals(5, audio.getStreamVolume(AudioManager.STREAM_MUSIC))
        assertEquals(5, controller.volume(AudioStream.Media).index)
    }

    @Test
    fun clampsToTheStreamRange() {
        controller.setVolume(AudioStream.Media, 999)
        assertEquals(audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC), audio.getStreamVolume(AudioManager.STREAM_MUSIC))
    }

    @Test
    fun asksForPolicyAccessDuringDndInsteadOfChangingRing() {
        audio.setStreamVolume(AudioManager.STREAM_RING, 3, 0)
        shadowOf(notifications).setNotificationPolicyAccessGranted(true)
        notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        shadowOf(notifications).setNotificationPolicyAccessGranted(false)

        assertEquals(SetResult.NeedsPolicyAccess, controller.setVolume(AudioStream.Ring, 0))
        assertEquals(3, audio.getStreamVolume(AudioManager.STREAM_RING))
        // Media is not affected by Do Not Disturb.
        assertEquals(SetResult.Done, controller.setVolume(AudioStream.Media, 2))
    }

    @Test
    fun changesRingDuringDndOnceAccessIsGranted() {
        shadowOf(notifications).setNotificationPolicyAccessGranted(true)
        notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        shadowOf(notifications).setNotificationPolicyAccessGranted(true)
        assertEquals(SetResult.Done, controller.setVolume(AudioStream.Ring, 2))
        assertEquals(2, audio.getStreamVolume(AudioManager.STREAM_RING))
    }

    @Test
    fun readsAndSetsTheRingerMode() {
        assertEquals(RingerMode.Ring, controller.ringerMode())
        assertEquals(SetResult.Done, controller.setRingerMode(RingerMode.Vibrate))
        assertEquals(AudioManager.RINGER_MODE_VIBRATE, audio.ringerMode)
        assertEquals(RingerMode.Vibrate, controller.ringerMode())
    }

    @Test
    fun aCallIsEitherOfTheTwoCallModes() {
        assertEquals(false, controller.inCall())
        for (mode in listOf(AudioManager.MODE_IN_CALL, AudioManager.MODE_IN_COMMUNICATION)) {
            audio.mode = mode
            assertEquals(true, controller.inCall())
        }
        audio.mode = AudioManager.MODE_RINGTONE
        assertEquals(false, controller.inCall())
    }
}
