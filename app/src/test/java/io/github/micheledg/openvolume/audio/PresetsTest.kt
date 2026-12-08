// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.audio

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class PresetsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val audio = context.getSystemService(AudioManager::class.java)
    private val controller = VolumeController(context)

    @Test
    fun percentMapsToTheNearestStepOfAnyRange() {
        assertEquals(0, StreamVolume(0, 0, 25).indexFor(0))
        assertEquals(25, StreamVolume(0, 0, 25).indexFor(100))
        assertEquals(5, StreamVolume(0, 0, 25).indexFor(20))
        assertEquals(4, StreamVolume(0, 1, 7).indexFor(50))
        assertEquals(7, StreamVolume(0, 1, 7).indexFor(150))
    }

    @Test
    fun presetsNeverTouchTheAlarm() {
        DEFAULT_PRESETS.forEach { assertFalse(AudioStream.Alarm in it.levels) }
        val volumes = mapOf(AudioStream.Media to StreamVolume(5, 0, 25), AudioStream.Alarm to StreamVolume(7, 1, 7))
        assertFalse(AudioStream.Alarm in presetFromCurrent("quiet", volumes).levels)
    }

    @Test
    fun appliesAndRecognisesAPreset() {
        val loud = DEFAULT_PRESETS.first { it.id == "loud" }
        assertEquals(PresetResult(emptyList()), controller.apply(loud))
        assertEquals(audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC), audio.getStreamVolume(AudioManager.STREAM_MUSIC))
        val now = PRESET_STREAMS.associateWith { controller.volume(it) }
        assertTrue(loud.matches(now))
        assertFalse(DEFAULT_PRESETS.first { it.id == "quiet" }.matches(now))
    }

    @Test
    fun doNotDisturbBlocksRingAndNotificationButNotMedia() {
        val notifications = context.getSystemService(NotificationManager::class.java)
        shadowOf(notifications).setNotificationPolicyAccessGranted(true)
        notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        shadowOf(notifications).setNotificationPolicyAccessGranted(false)

        val result = controller.apply(DEFAULT_PRESETS.first { it.id == "quiet" })
        assertEquals(listOf(AudioStream.Ring, AudioStream.Notification), result.blocked)
        assertEquals(controller.volume(AudioStream.Media).indexFor(20), audio.getStreamVolume(AudioManager.STREAM_MUSIC))
    }

    @Test
    fun savedPresetsOverrideTheDefaultAndReset() {
        val store = PresetStore(context)
        store.save(Preset("normal", mapOf(AudioStream.Media to 35)))
        assertEquals(mapOf(AudioStream.Media to 35), store.all().first { it.id == "normal" }.levels)
        assertEquals(DEFAULT_PRESETS.first { it.id == "quiet" }, store.all().first { it.id == "quiet" })
        store.reset("normal")
        assertEquals(DEFAULT_PRESETS, store.all())
    }
}
