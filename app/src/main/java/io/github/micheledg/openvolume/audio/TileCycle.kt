// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.audio

/**
 * What the last tap on the tile did: the preset it applied and the volume indexes Android held
 * right after, or null while they are not known (see adr/0014-tile-tap-cycles-presets.md).
 * [device] is what it played on ([Output.deviceKey]): the same index means another volume elsewhere.
 */
data class TileApply(val preset: String, val left: Map<AudioStream, Int>? = null, val device: String? = null)

/** The indexes of the streams a preset sets. */
fun presetIndexes(volumes: Map<AudioStream, StreamVolume>): Map<AudioStream, Int> =
    PRESET_STREAMS.mapNotNull { s -> volumes[s]?.let { s to it.index } }.toMap()

/** The preset the phone is at; [preferred] wins when more than one matches. */
fun matchingPreset(
    presets: List<Preset>,
    volumes: Map<AudioStream, StreamVolume>,
    ringer: RingerMode? = null,
    preferred: String? = null,
): Preset? {
    val matching = presets.filter { it.matches(volumes, ringer) }
    return matching.firstOrNull { it.id == preferred } ?: matching.firstOrNull()
}

/**
 * The preset a tap on the tile applies. At a preset, it is the enabled one after it, in the order
 * of [presets], wrapping. The phone is at the last tapped preset while the volumes are still what
 * that tap left on the same [device], so a preset Android cannot hold exactly is not asked for forever. Away from every
 * preset (a volume was changed by hand, headphones were plugged in) a tap goes back to the last
 * tapped one, never on to a louder one. Null when none is enabled.
 */
fun nextPreset(
    presets: List<Preset>,
    enabled: Set<String>,
    volumes: Map<AudioStream, StreamVolume>,
    last: TileApply?,
    ringer: RingerMode? = null,
    device: String? = null,
): Preset? {
    val choices = presets.filter { it.id in enabled }
    val untouched = last != null && last.device == device && last.left == presetIndexes(volumes)
    val here = last?.preset.takeIf { untouched }
        ?: (matchingPreset(choices, volumes, ringer, last?.preset) ?: matchingPreset(presets, volumes, ringer))?.id
    if (here == null) choices.firstOrNull { it.id == last?.preset }?.let { return it }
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
    } && (!preset.silent || ringerMode() == RingerMode.Silent)
}
