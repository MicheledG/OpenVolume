// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import android.content.Context
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.audio.DEFAULT_PRESETS

/**
 * Launcher shortcuts (touch and hold the app icon): the three presets and the output
 * switcher. Published once the dialog is on screen, off the main thread; they open the transparent activity.
 */
object Shortcuts {
    fun publish(context: Context) {
        // Published shortcuts keep their labels: publish again when the language changed.
        val labels = DEFAULT_PRESETS.map { context.getString(it.label) } + context.getString(R.string.shortcut_output)
        val published = ShortcutManagerCompat.getDynamicShortcuts(context).map { it.shortLabel.toString() }
        if (published.sorted() == labels.sorted()) return
        val presets = DEFAULT_PRESETS.mapIndexed { rank, preset ->
            ShortcutInfoCompat.Builder(context, "preset_${preset.id}")
                .setShortLabel(context.getString(preset.label))
                .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
                .setIntent(VolumeDialogActivity.presetIntent(context, preset.id))
                .setRank(rank)
                .build()
        }
        val output = ShortcutInfoCompat.Builder(context, "output")
            .setShortLabel(context.getString(R.string.shortcut_output))
            .setLongLabel(context.getString(R.string.output_switch_description))
            .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
            .setIntent(VolumeDialogActivity.intent(context, openOutputSwitcher = true))
            .setRank(DEFAULT_PRESETS.size)
            .build()
        runCatching { ShortcutManagerCompat.setDynamicShortcuts(context, presets + output) }
    }
}
