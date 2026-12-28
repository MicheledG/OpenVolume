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

/** The edge the volume panel appears at (see adr/0007-volume-panel-position.md). */
enum class PanelPosition { Right, Left }

/**
 * The app's few settings, plain SharedPreferences read on demand. What the user chose is apart
 * from what only holds for this phone, such as whether the tile is there: the first follows to a
 * new phone (see adr/0017-settings-follow-to-a-new-phone.md).
 */
class SettingsStore(private val context: Context) : MuteMemory {
    private val prefs: SharedPreferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val state: SharedPreferences = context.getSharedPreferences("state", Context.MODE_PRIVATE)

    init {
        if (!state.contains(KEY_SPLIT)) split()
    }

    /** Up to 0.14 everything was in one file. */
    private fun split() {
        val chosen = setOf(KEY_POSITION, KEY_ORDER, KEY_TILE_PRESETS)
        val moving = prefs.all.filterKeys { it !in chosen }
        state.edit().apply {
            moving.forEach { (key, value) ->
                when (value) {
                    is Int -> putInt(key, value)
                    is Boolean -> putBoolean(key, value)
                    is String -> putString(key, value)
                }
            }
            putBoolean(KEY_SPLIT, true)
        }.commit()
        prefs.edit().apply { moving.keys.forEach(::remove) }.apply()
    }

    /**
     * The chosen edge; the right one, next to the volume keys, while none was chosen. A value
     * this version does not know, as the centre of 0.8.0, reads as none.
     */
    fun position(): PanelPosition =
        prefs.getString(KEY_POSITION, null)?.let { saved -> PanelPosition.entries.firstOrNull { it.name == saved } }
            ?: PanelPosition.Right

    /**
     * The panel mirrors when it changes edge, so a chosen order of the volumes mirrors with it:
     * what was next to the edge stays next to it (see adr/0015-order-of-the-volumes.md).
     */
    fun setPosition(position: PanelPosition) {
        val mirrored = if (position != position() && prefs.contains(KEY_ORDER)) streamOrder().reversed() else null
        prefs.edit().putString(KEY_POSITION, position.name).apply()
        mirrored?.let(::setStreamOrder)
    }

    /** Whether the tile that opens the panel is in Quick Settings, as far as its service has been told. */
    var panelTileAdded: Boolean
        get() = state.getBoolean(KEY_PANEL_TILE_ADDED, false)
        set(added) {
            if (added != panelTileAdded) state.edit().putBoolean(KEY_PANEL_TILE_ADDED, added).apply()
        }

    /** The same for the tile of the presets. */
    var tileAdded: Boolean
        get() = state.getBoolean(KEY_TILE_ADDED, false)
        set(added) {
            if (added != tileAdded) state.edit().putBoolean(KEY_TILE_ADDED, added).apply()
        }

    /**
     * The order of the volumes in the panel, without the call volume. Until one is chosen, media
     * is next to the edge the panel is at.
     */
    fun streamOrder(): List<AudioStream> = parseStreamOrder(
        prefs.getString(KEY_ORDER, null),
        if (position() == PanelPosition.Right) DEFAULT_STREAM_ORDER.reversed() else DEFAULT_STREAM_ORDER,
    )

    fun setStreamOrder(order: List<AudioStream>) {
        prefs.edit().putString(KEY_ORDER, order.joinToString(",") { it.name }).apply()
    }

    /**
     * The presets a tap on the tile goes through, one at least. Up to 0.15 none could be chosen, for
     * a tap that opened the panel; that is another tile now, so none reads as all.
     */
    fun tilePresets(): Set<String> {
        val known = DEFAULT_PRESETS.map { it.id }.toSet()
        return prefs.getStringSet(KEY_TILE_PRESETS, null)?.intersect(known)?.ifEmpty { null } ?: known
    }

    fun setTilePresets(presets: Set<String>) {
        prefs.edit().putStringSet(KEY_TILE_PRESETS, presets.toSet()).apply()
    }

    /**
     * Whether the first tap on the tile often waits for Quick Settings to connect to it, which
     * happens behind three other app tiles. It takes two late taps to say so and as many prompt
     * ones to take it back.
     */
    val tileWaits: Boolean get() = state.getInt(KEY_WAITS, 0) >= 2

    fun noteTap(waited: Boolean) {
        val before = state.getInt(KEY_WAITS, 0)
        val now = (before + if (waited) 1 else -1).coerceIn(0, 3)
        if (now != before) state.edit().putInt(KEY_WAITS, now).apply()
    }

    /** The look of the launcher shortcuts last published. */
    var shortcutsVersion: Int
        get() = state.getInt(KEY_SHORTCUTS, 0)
        set(version) = state.edit().putInt(KEY_SHORTCUTS, version).apply()

    var lastTileApply: TileApply?
        get() {
            val preset = state.getString(KEY_LAST_PRESET, null) ?: return null
            val indexes = state.getString(KEY_LAST_INDEXES, null)?.split(',')?.mapNotNull(String::toIntOrNull)
            return TileApply(preset, indexes?.takeIf { it.size == PRESET_STREAMS.size }?.let { PRESET_STREAMS.zip(it).toMap() }, state.getString(KEY_LAST_DEVICE, null))
        }
        set(apply) {
            state.edit()
                .putString(KEY_LAST_PRESET, apply?.preset)
                .putString(KEY_LAST_INDEXES, apply?.left?.let { left -> PRESET_STREAMS.joinToString(",") { "${left[it]}" } })
                .putString(KEY_LAST_DEVICE, apply?.device)
                .apply()
        }

    override fun recall(stream: AudioStream): Int? =
        state.getInt("$KEY_UNMUTE.${stream.name}", -1).takeIf { it > 0 }

    override fun remember(stream: AudioStream, percent: Int) {
        state.edit().putInt("$KEY_UNMUTE.${stream.name}", percent).apply()
    }

    override fun forget(stream: AudioStream) {
        state.edit().remove("$KEY_UNMUTE.${stream.name}").apply()
    }

    private companion object {
        const val KEY_SPLIT = "split"
        const val KEY_POSITION = "position"
        const val KEY_UNMUTE = "unmute"
        const val KEY_TILE_ADDED = "tileAdded"
        const val KEY_PANEL_TILE_ADDED = "panelTileAdded"
        const val KEY_SHORTCUTS = "shortcutsVersion"
        const val KEY_WAITS = "tileWaits"
        const val KEY_ORDER = "streamOrder"
        const val KEY_TILE_PRESETS = "tilePresets"
        const val KEY_LAST_PRESET = "lastTilePreset"
        const val KEY_LAST_INDEXES = "lastTileIndexes"
        const val KEY_LAST_DEVICE = "lastTileDevice"
    }
}
