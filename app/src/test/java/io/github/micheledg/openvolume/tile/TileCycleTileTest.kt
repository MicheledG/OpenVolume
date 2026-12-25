// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.tile

import android.app.KeyguardManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.os.Looper
import android.os.VibrationEffect
import android.os.VibratorManager
import android.service.quicksettings.Tile
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.DEFAULT_PRESETS
import io.github.micheledg.openvolume.audio.PRESET_STREAMS
import io.github.micheledg.openvolume.audio.Preset
import io.github.micheledg.openvolume.audio.PresetStore
import io.github.micheledg.openvolume.audio.VolumeBackend
import io.github.micheledg.openvolume.audio.VolumeController
import io.github.micheledg.openvolume.audio.applyAndCheck
import io.github.micheledg.openvolume.audio.matches
import io.github.micheledg.openvolume.settings.SettingsStore
import io.github.micheledg.openvolume.ui.VolumeDialogActivity
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.runs
import io.mockk.slot
import io.mockk.spyk
import io.mockk.unmockkStatic
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit

/** A tap on the tile goes through the presets. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TileCycleTileTest {
    private lateinit var service: VolumeTileService
    private val tile = mockk<Tile>(relaxed = true)
    private lateinit var controller: VolumeController
    private lateinit var settings: SettingsStore
    private lateinit var audio: AudioManager

    @Before
    fun setUp() {
        val real = Robolectric.setupService(VolumeTileService::class.java)
        service = spyk(real)
        service.background = Executor { it.run() }
        every { service.qsTile } returns tile
        every { service.startActivityAndCollapse(any<PendingIntent>()) } just runs
        // Robolectric's shadow of TileService lacks these.
        every { service.startForeground(any(), any(), any()) } just runs
        every { service.stopForeground(any<Int>()) } just runs
        every { service.stopSelf() } just runs
        // Android delivers the start to the same service, which is bound already.
        every { service.startForegroundService(any()) } answers {
            service.onStartCommand(firstArg(), 0, 1)
            null
        }
        controller = VolumeController(real)
        settings = SettingsStore(real)
        audio = real.getSystemService(AudioManager::class.java)
        listOf(AudioStream.Media, AudioStream.Ring, AudioStream.Notification).forEach {
            audio.setStreamVolume(it.streamType, 0, 0)
        }
    }

    private fun matches(id: String): Boolean = DEFAULT_PRESETS.first { it.id == id }.matches(
        AudioStream.entries.associateWith(controller::volume),
    )

    @Test
    fun eachTapAppliesTheNextPresetAndLeavesTheShadeOpen() {
        listOf("quiet" to "Quiet", "normal" to "Normal", "loud" to "Loud", "quiet" to "Quiet").forEach { (id, name) ->
            val subtitle = slot<CharSequence>()
            every { tile.subtitle = capture(subtitle) } just runs
            service.onClick()
            assertTrue("$id applied", matches(id))
            assertEquals(id, settings.lastTileApply?.preset)
            assertTrue("${subtitle.captured}", subtitle.captured.startsWith(name))
        }
        verify(exactly = 0) { service.startActivityAndCollapse(any<PendingIntent>()) }
        verify { tile.activityLaunchForClick = null }
    }

    /** A small tile shows only its icon and its colour. */
    @Test
    fun theIconAloneTellsThePresets() {
        fun shown(): Pair<Int, Int> {
            val icon = slot<Icon>()
            val state = slot<Int>()
            every { tile.icon = capture(icon) } just runs
            every { tile.state = capture(state) } just runs
            service.updateTile()
            return icon.captured.resId to state.captured
        }
        val presets = List(3) { service.onClick(); shown() }
        assertEquals(
            listOf(R.drawable.ic_preset_quiet, R.drawable.ic_preset_normal, R.drawable.ic_preset_loud).map { it to Tile.STATE_ACTIVE },
            presets,
        )
        // Away from every preset the tile is dim, and a tap goes back to the last one.
        audio.setStreamVolume(AudioStream.Media.streamType, 1, 0)
        assertEquals(R.drawable.ic_volume_quiet to Tile.STATE_INACTIVE, shown())
        service.onClick()
        assertTrue(matches("loud"))
    }

    @Test
    fun theServiceIsInTheForegroundOnlyWhileTapsComeIn() {
        repeat(3) { service.onClick() }
        assertTrue(matches("loud"))
        verify(exactly = 0) { service.stopSelf() }
        shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.SECONDS)
        verify(exactly = 1) { service.startForeground(any(), any(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) }
        verify(exactly = 1) { service.stopForeground(Service.STOP_FOREGROUND_REMOVE) }
        // Started for as long as another tap may come, then gone.
        verify(exactly = 0) { service.stopSelf() }
        shadowOf(Looper.getMainLooper()).idleFor(VolumeTileService.SERIES_MS, TimeUnit.MILLISECONDS)
        verify(exactly = 1) { service.stopSelf() }
    }

    @Test
    fun closingQuickSettingsEndsTheService() {
        service.onStartListening()
        service.onClick()
        shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.SECONDS)
        verify(exactly = 0) { service.stopSelf() }
        service.onStopListening()
        verify(exactly = 1) { service.stopSelf() }
    }

    /** Quick Settings only looks for a waiting tap when a tile is updated. */
    @Test
    fun aTileLetGoAfterATapKeepsAskingForTheNextOne() {
        service.onClick()
        clearMocks(tile, answers = false)
        service.onUnbind(null)
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS)
        verify(atLeast = 5, atMost = 7) { tile.updateTile() }
        // Connected again: nothing more to ask.
        service.onRebind(null)
        clearMocks(tile, answers = false)
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS)
        verify(exactly = 0) { tile.updateTile() }
    }

    @Test
    fun aTileLetGoStopsAskingAfterAWhile() {
        service.onClick()
        service.onUnbind(null)
        shadowOf(Looper.getMainLooper()).idleFor(VolumeTileService.SERIES_MS + 500, TimeUnit.MILLISECONDS)
        clearMocks(tile, answers = false)
        shadowOf(Looper.getMainLooper()).idleFor(5, TimeUnit.SECONDS)
        verify(exactly = 0) { tile.updateTile() }
    }

    @Test
    fun aTileNobodyTappedAsksForNothing() {
        clearMocks(tile, answers = false)
        service.onUnbind(null)
        shadowOf(Looper.getMainLooper()).idleFor(5, TimeUnit.SECONDS)
        verify(exactly = 0) { tile.updateTile() }
    }

    /** An update that changes nothing would only cost the tile its connection. */
    @Test
    fun aTileThatLooksRightIsNotSentAgain() {
        var icon: Icon? = null
        var state = -1
        var label: CharSequence? = null
        var subtitle: CharSequence? = null
        var description: CharSequence? = null
        every { tile.icon = any() } answers { icon = firstArg() }
        every { tile.icon } answers { icon }
        every { tile.state = any() } answers { state = firstArg() }
        every { tile.state } answers { state }
        every { tile.label = any() } answers { label = firstArg() }
        every { tile.label } answers { label }
        every { tile.subtitle = any() } answers { subtitle = firstArg() }
        every { tile.subtitle } answers { subtitle }
        every { tile.contentDescription = any() } answers { description = firstArg() }
        every { tile.contentDescription } answers { description }
        every { tile.activityLaunchForClick } returns null
        repeat(3) { service.updateTile() }
        verify(exactly = 1) { tile.updateTile() }
        // Drawn at the tap, and not again once the volumes are there.
        service.onClick()
        verify(exactly = 2) { tile.updateTile() }
    }

    /** A tap that comes with the connection was waiting for it. */
    @Test
    fun tapsThatWaitedAreNoticed() {
        fun open(wait: Long) {
            service.onRebind(null)
            service.onStartListening()
            shadowOf(Looper.getMainLooper()).idleFor(wait, TimeUnit.MILLISECONDS)
            service.onClick()
            service.onStopListening()
        }
        open(10)
        assertEquals(false, settings.tileWaits)
        open(10)
        assertEquals(true, settings.tileWaits)
        repeat(2) { open(600) }
        assertEquals(false, settings.tileWaits)
    }

    /** Android starts the service a moment after it is asked to. */
    @Test
    fun tapsWhileTheServiceStartsAllCount() {
        every { service.startForegroundService(any()) } returns null
        repeat(5) { service.onClick() }
        verify(exactly = 1) { service.startForegroundService(any()) }
        assertEquals(null, settings.lastTileApply)
        service.onStartCommand(null, 0, 1)
        assertTrue(matches("normal"))
        assertEquals("normal", settings.lastTileApply?.preset)
    }

    @Test
    fun aChangeIsTriedAgain() {
        mockkStatic("io.github.micheledg.openvolume.audio.TileCycleKt")
        var calls = 0
        every { any<VolumeBackend>().applyAndCheck(any()) } answers { if (calls++ == 0) false else callOriginal() }
        service.onClick()
        unmockkStatic("io.github.micheledg.openvolume.audio.TileCycleKt")
        assertTrue(matches("quiet"))
        verify(exactly = 0) { service.startActivityAndCollapse(any<PendingIntent>()) }
    }

    /** A phone can take seconds to change the volumes. */
    @Test
    fun theTileAnswersBeforeAndroidDoes() {
        val waiting = ArrayDeque<Runnable>()
        service.background = Executor { waiting += it }
        val icon = slot<Icon>()
        every { tile.icon = capture(icon) } just runs
        service.onClick()
        assertEquals(R.drawable.ic_preset_quiet, icon.captured.resId)
        service.onClick()
        assertEquals(R.drawable.ic_preset_normal, icon.captured.resId)
        service.onClick()
        assertEquals(R.drawable.ic_preset_loud, icon.captured.resId)
        // One change is under way; the last preset asked for comes right after it, Normal never.
        assertEquals(1, waiting.size)
        waiting.removeFirst().run()
        assertEquals(R.drawable.ic_preset_loud, icon.captured.resId)
        assertTrue(matches("quiet"))
        assertEquals(1, waiting.size)
        waiting.removeFirst().run()
        assertTrue(matches("loud"))
        assertEquals("loud", settings.lastTileApply?.preset)
        assertEquals(0, waiting.size)
    }

    @Test
    fun aPresetAndroidRefusesDoesNotStayOnTheTile() {
        shadowOf(service.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(true)
        service.onClick()
        mockkStatic("io.github.micheledg.openvolume.audio.TileCycleKt")
        every { any<VolumeBackend>().applyAndCheck(any()) } returns false
        val icon = slot<Icon>()
        every { tile.icon = capture(icon) } just runs
        service.onClick()
        unmockkStatic("io.github.micheledg.openvolume.audio.TileCycleKt")
        assertEquals(R.drawable.ic_preset_quiet, icon.captured.resId)
    }

    @Test
    fun theTimesOfTheTapsAreKept() {
        service.onClick()
        val log = TapLog.read(service)
        assertTrue(log, "tap: quiet" in log && "quiet applied in" in log)
    }

    @Test
    fun everyChangeOfPresetIsFelt() {
        val vibrator = shadowOf(service.getSystemService(VibratorManager::class.java).defaultVibrator)
        assertEquals(false, vibrator.isVibrating)
        service.onClick()
        assertEquals(VibrationEffect.EFFECT_CLICK, vibrator.effectId)
    }

    /** Opening an activity there would ask to unlock the phone. */
    @Test
    fun overTheLockScreenNothingAsksToUnlock() {
        shadowOf(service.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(true)
        service.onClick()
        assertTrue(matches("quiet"))
        mockkStatic("io.github.micheledg.openvolume.audio.TileCycleKt")
        every { any<VolumeBackend>().applyAndCheck(any()) } returns false
        service.onClick()
        shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.SECONDS)
        unmockkStatic("io.github.micheledg.openvolume.audio.TileCycleKt")
        verify(exactly = 0) { service.startActivityAndCollapse(any<PendingIntent>()) }
        assertEquals("quiet", settings.lastTileApply?.preset)
        // The next tap tries the same preset.
        service.onClick()
        assertTrue(matches("normal"))
    }

    @Test
    fun aTapStillWorksWhenAndroidRefusesTheForegroundService() {
        every { service.startForegroundService(any()) } throws IllegalStateException("not allowed")
        service.onClick()
        assertTrue(matches("quiet"))
    }

    @Test
    fun resettingThePresetsDoesNotStopTheCycle() {
        val store = PresetStore(service)
        store.save(Preset("quiet", PRESET_STREAMS.associateWith { 40 }))
        service.onClick()
        store.resetAll()
        service.onClick()
        assertTrue(matches("normal"))
    }

    @Test
    fun onlyTheChosenPresetsTakePart() {
        settings.setTilePresets(setOf("normal"))
        service.onClick()
        service.onClick()
        assertTrue(matches("normal"))
        assertEquals("normal", settings.lastTileApply?.preset)
    }

    @Test
    fun withNoPresetATapOpensThePanel() {
        settings.setTilePresets(emptySet())
        val launch = slot<PendingIntent>()
        service.onClick()
        verify { service.startActivityAndCollapse(capture(launch)) }
        assertEquals(null, shadowOf(launch.captured).savedIntent.getStringExtra(VolumeDialogActivity.EXTRA_PRESET))
        assertTrue(AudioStream.entries.take(3).all { controller.volume(it).index == 0 })
        service.updateTile()
        verify { tile.activityLaunchForClick = match { it != null } }
    }

    /** Nothing in the app can change ring then, so closing the shade would not help. */
    @Test
    fun doNotDisturbWithoutAccessLeavesTheShadeOpen() {
        shadowOf(service.getSystemService(NotificationManager::class.java)).apply {
            setNotificationPolicyAccessGranted(true)
            service.getSystemService(NotificationManager::class.java)
                .setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            setNotificationPolicyAccessGranted(false)
        }
        val media = List(3) {
            service.onClick()
            assertEquals(0, controller.volume(AudioStream.Ring).index)
            controller.volume(AudioStream.Media).percent
        }
        assertEquals(media.sorted().distinct(), media)
        verify(exactly = 0) { service.startActivityAndCollapse(any<PendingIntent>()) }
        verify { tile.icon = match { it.resId == R.drawable.ic_preset_loud } }
        verify { tile.state = Tile.STATE_ACTIVE }
    }

    @Test
    fun aChangeAndroidRefusesIsLeftToTheActivity() {
        mockkStatic("io.github.micheledg.openvolume.audio.TileCycleKt")
        every { any<VolumeBackend>().applyAndCheck(any()) } returns false
        val launch = slot<PendingIntent>()
        service.onClick()
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS)
        unmockkStatic("io.github.micheledg.openvolume.audio.TileCycleKt")
        verify(exactly = 1) { service.startActivityAndCollapse(capture(launch)) }
        val intent = shadowOf(launch.captured).savedIntent
        assertEquals("quiet", intent.getStringExtra(VolumeDialogActivity.EXTRA_PRESET))
        assertEquals(VolumeDialogActivity::class.java.name, intent.component?.className)

        // The activity applies it in front and records what Android then held.
        Robolectric.buildActivity(VolumeDialogActivity::class.java, intent).setup()
        assertNotNull(settings.lastTileApply?.left)
        assertEquals("quiet", settings.lastTileApply?.preset)
    }
}
