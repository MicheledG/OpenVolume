// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import android.content.Context
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.audio.DEFAULT_PRESETS
import io.github.micheledg.openvolume.settings.SettingsStore

/**
 * Launcher shortcuts (touch and hold the app icon): the three presets and the output
 * switcher. Published once the dialog is on screen, off the main thread; they open the transparent activity.
 */
object Shortcuts {
    // Raised when the icons change, so that an updated app publishes them again.
    private const val VERSION = 1
    private val SHORTCUT_ICONS = mapOf(
        "quiet" to R.drawable.shortcut_quiet,
        "normal" to R.drawable.shortcut_normal,
        "loud" to R.drawable.shortcut_loud,
    )

    fun publish(context: Context) {
        // Published shortcuts keep their labels: publish again when the language changed.
        val labels = DEFAULT_PRESETS.map { context.getString(it.label) } + context.getString(R.string.shortcut_output)
        val published = ShortcutManagerCompat.getDynamicShortcuts(context).map { it.shortLabel.toString() }
        val settings = SettingsStore(context)
        if (published.sorted() == labels.sorted() && settings.shortcutsVersion == VERSION) return
        val presets = DEFAULT_PRESETS.mapIndexed { rank, preset ->
            ShortcutInfoCompat.Builder(context, "preset_${preset.id}")
                .setShortLabel(context.getString(preset.label))
                .setIcon(IconCompat.createWithResource(context, SHORTCUT_ICONS.getValue(preset.id)))
                .setIntent(VolumeDialogActivity.presetIntent(context, preset.id))
                .setRank(rank)
                .build()
        }
        val output = ShortcutInfoCompat.Builder(context, "output")
            .setShortLabel(context.getString(R.string.shortcut_output))
            .setLongLabel(context.getString(R.string.output_switch_description))
            .setIcon(IconCompat.createWithResource(context, R.drawable.shortcut_output))
            .setIntent(VolumeDialogActivity.intent(context, openOutputSwitcher = true))
            .setRank(DEFAULT_PRESETS.size)
            .build()
        runCatching { ShortcutManagerCompat.setDynamicShortcuts(context, presets + output) }
            .onSuccess { settings.shortcutsVersion = VERSION }
    }
}
