// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.settings

import android.content.Context
import android.content.SharedPreferences
import io.github.micheledg.openvolume.audio.AudioStream
import io.github.micheledg.openvolume.audio.DEFAULT_PRESETS
import io.github.micheledg.openvolume.audio.DEFAULT_STREAM_ORDER
import io.github.micheledg.openvolume.audio.MuteMemory
import io.github.micheledg.openvolume.audio.PRESET_STREAMS
import io.github.micheledg.openvolume.audio.TileApply
import io.github.micheledg.openvolume.audio.parseStreamOrder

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

    /**
     * The order of the volumes in the panel, without the call volume. Until one is chosen, media
     * is next to the edge the panel is at, where the collapsed panel shows it.
     */
    fun streamOrder(): List<AudioStream> = parseStreamOrder(
        prefs.getString(KEY_ORDER, null),
        if (position() == PanelPosition.Right) DEFAULT_STREAM_ORDER.reversed() else DEFAULT_STREAM_ORDER,
    )

    fun setStreamOrder(order: List<AudioStream>) {
        prefs.edit().putString(KEY_ORDER, order.joinToString(",") { it.name }).apply()
    }

    /** The presets a tap on the tile goes through; none means a tap opens the panel. */
    fun tilePresets(): Set<String> {
        val known = DEFAULT_PRESETS.map { it.id }.toSet()
        return prefs.getStringSet(KEY_TILE_PRESETS, null)?.intersect(known) ?: known
    }

    fun setTilePresets(presets: Set<String>) {
        prefs.edit().putStringSet(KEY_TILE_PRESETS, presets.toSet()).apply()
    }

    /** The look of the launcher shortcuts last published. */
    var shortcutsVersion: Int
        get() = prefs.getInt(KEY_SHORTCUTS, 0)
        set(version) = prefs.edit().putInt(KEY_SHORTCUTS, version).apply()

    var lastTileApply: TileApply?
        get() {
            val preset = prefs.getString(KEY_LAST_PRESET, null) ?: return null
            val indexes = prefs.getString(KEY_LAST_INDEXES, null)?.split(',')?.mapNotNull(String::toIntOrNull)
            return TileApply(preset, indexes?.takeIf { it.size == PRESET_STREAMS.size }?.let { PRESET_STREAMS.zip(it).toMap() })
        }
        set(apply) {
            prefs.edit()
                .putString(KEY_LAST_PRESET, apply?.preset)
                .putString(KEY_LAST_INDEXES, apply?.left?.let { left -> PRESET_STREAMS.joinToString(",") { "${left[it]}" } })
                .apply()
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
        const val KEY_SHORTCUTS = "shortcutsVersion"
        const val KEY_ORDER = "streamOrder"
        const val KEY_TILE_PRESETS = "tilePresets"
        const val KEY_LAST_PRESET = "lastTilePreset"
        const val KEY_LAST_INDEXES = "lastTileIndexes"
    }
}
