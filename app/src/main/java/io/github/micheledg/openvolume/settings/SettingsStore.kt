// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.settings

import android.content.Context
import android.content.SharedPreferences
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.MuteMemory

/** Where the volume panel appears (see adr/0007-volume-panel-position.md). */
enum class PanelPosition {
    Right, Left, Center;

    val isEdge: Boolean get() = this != Center

    companion object {
        /** Phones get the edge panel next to the volume keys; tablets the card. */
        fun defaultFor(smallestWidthDp: Int): PanelPosition = if (smallestWidthDp < 600) Right else Center
    }
}

/** The app's few settings, plain SharedPreferences read on demand. */
class SettingsStore(private val context: Context) : MuteMemory {
    private val prefs: SharedPreferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** The chosen position, or the default for this screen while none was chosen. */
    fun position(): PanelPosition =
        prefs.getString(KEY_POSITION, null)?.let { saved -> PanelPosition.entries.firstOrNull { it.name == saved } }
            ?: PanelPosition.defaultFor(context.resources.configuration.smallestScreenWidthDp)

    fun setPosition(position: PanelPosition) {
        prefs.edit().putString(KEY_POSITION, position.name).apply()
    }

    /** Whether the Volume tile is in Quick Settings, as far as its service has been told. */
    var tileAdded: Boolean
        get() = prefs.getBoolean(KEY_TILE_ADDED, false)
        set(added) {
            if (added != tileAdded) prefs.edit().putBoolean(KEY_TILE_ADDED, added).apply()
        }

    override fun recall(stream: AudioStream): Int? =
        prefs.getInt("$KEY_UNMUTE.${stream.name}", -1).takeIf { it > 0 }

    override fun remember(stream: AudioStream, percent: Int) {
        prefs.edit().putInt("$KEY_UNMUTE.${stream.name}", percent).apply()
    }

    override fun forget(stream: AudioStream) {
        prefs.edit().remove("$KEY_UNMUTE.${stream.name}").apply()
    }

    private companion object {
        const val KEY_POSITION = "position"
        const val KEY_UNMUTE = "unmute"
        const val KEY_TILE_ADDED = "tileAdded"
    }
}
