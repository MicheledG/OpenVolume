// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import android.content.Context
import android.os.SystemClock
import android.util.Log
import io.github.micheledg.openvolume.audio.PresetStore
import io.github.micheledg.openvolume.settings.SettingsStore
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Keeps the dialog's first frame free of work that can wait (see
 * adr/0009-dialog-opens-at-once.md): while Quick Settings is visible the tile warms the process
 * once, on a thread that ends by itself, and a tap is timed so the delay can be read in logcat.
 */
object Startup {
    private val warmed = AtomicBoolean(false)

    @Volatile
    private var tappedAt = 0L

    /** Reads the preference files and loads the hot UI classes; once per process. */
    fun prewarm(context: Context) {
        if (!warmed.compareAndSet(false, true)) return
        val app = context.applicationContext
        Thread {
            runCatching {
                SettingsStore(app).position()
                PresetStore(app).all()
                for (name in HOT_CLASSES) Class.forName(name)
            }
        }.apply { isDaemon = true; name = "openvolume-prewarm" }.start()
    }

    fun tapped() {
        tappedAt = SystemClock.elapsedRealtime()
    }

    /** Logs the time from the tile tap to the dialog having focus (a tap from elsewhere logs nothing). */
    fun shown() {
        val start = tappedAt.takeIf { it != 0L } ?: return
        tappedAt = 0L
        Log.i("OpenVolume", "tile tap to dialog: ${SystemClock.elapsedRealtime() - start} ms")
    }

    private val HOT_CLASSES = listOf(
        "androidx.compose.ui.platform.ComposeView",
        "androidx.compose.material3.MaterialTheme",
        "androidx.compose.material3.SliderKt",
        "androidx.compose.material3.SliderState",
        "androidx.compose.material3.SnackbarHostKt",
        "androidx.compose.material3.ButtonGroupDefaults",
        "io.github.micheledg.openvolume.ui.VolumeDialog",
        "io.github.micheledg.openvolume.ui.VolumeDialogContentKt",
        "io.github.micheledg.openvolume.ui.EdgePanelKt",
        "io.github.micheledg.openvolume.ui.VolumePanelKt",
        "io.github.micheledg.openvolume.ui.PanelPartsKt",
    )
}
