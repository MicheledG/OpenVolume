// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.audio

/**
 * What the last tap on the tile did: the preset it applied and the volume indexes Android held
 * right after, or null while they are not known (see adr/0014-tile-tap-cycles-presets.md).
 */
data class TileApply(val preset: String, val left: Map<AudioStream, Int>? = null)

/** The indexes of the streams a preset sets. */
fun presetIndexes(volumes: Map<AudioStream, StreamVolume>): Map<AudioStream, Int> =
    PRESET_STREAMS.mapNotNull { s -> volumes[s]?.let { s to it.index } }.toMap()

/** The preset the volumes are at; [preferred] wins when more than one matches. */
fun matchingPreset(presets: List<Preset>, volumes: Map<AudioStream, StreamVolume>, preferred: String? = null): Preset? {
    val matching = presets.filter { it.matches(volumes) }
    return matching.firstOrNull { it.id == preferred } ?: matching.firstOrNull()
}

/**
 * The preset a tap on the tile applies: the enabled one after where the phone is now, in the
 * order of [presets], wrapping. "Where it is now" is the last tapped preset while the volumes
 * are still what that tap left, so a preset Android cannot hold exactly is not asked for
 * forever; else the preset the volumes match; else the last tapped one. Null when none is enabled.
 */
fun nextPreset(presets: List<Preset>, enabled: Set<String>, volumes: Map<AudioStream, StreamVolume>, last: TileApply?): Preset? {
    val choices = presets.filter { it.id in enabled }
    val untouched = last != null && last.left == presetIndexes(volumes)
    val here = last?.preset.takeIf { untouched }
        ?: matchingPreset(choices, volumes, last?.preset)?.id
        ?: last?.preset
    val position = presets.indexOfFirst { it.id == here }
    // With no position, position + 1 is the start of the list.
    val after = presets.drop(position + 1) + presets.take(position + 1)
    return after.firstOrNull { it.id in enabled }
}

/**
 * Applies [preset] and reads the volumes back. False when a stream that had to move did not:
 * Android ignores changes from an app it does not see in front, and Do Not Disturb refuses
 * ring and notification without policy access.
 */
fun VolumeBackend.applyAndCheck(preset: Preset): Boolean {
    val before = preset.levels.keys.associateWith { volume(it) }
    apply(preset)
    return preset.levels.all { (stream, percent) ->
        val old = before.getValue(stream)
        old.index == old.indexFor(percent) || volume(stream).index != old.index
    }
}
