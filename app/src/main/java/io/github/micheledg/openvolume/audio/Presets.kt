// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.audio

import android.content.Context
import android.content.SharedPreferences

/**
 * A named set of volumes, in percent of each stream's range, so a preset means the same on
 * any phone and any output (see adr/0004-volume-presets.md). Alarm is never part of a
 * preset: a preset must not silence the alarm by accident.
 */
data class Preset(
    val id: String,
    val levels: Map<AudioStream, Int>,
    /** Ring at zero means silent rather than vibrate. */
    val silent: Boolean = false,
) {
    init {
        require(AudioStream.Alarm !in levels) { "presets never change the alarm" }
    }
}

val PRESET_STREAMS = listOf(AudioStream.Media, AudioStream.Ring, AudioStream.Notification)

val DEFAULT_PRESETS = listOf(
    Preset("quiet", PRESET_STREAMS.associateWith { 20 }),
    Preset("normal", mapOf(AudioStream.Media to 50, AudioStream.Ring to 60, AudioStream.Notification to 60)),
    Preset("loud", PRESET_STREAMS.associateWith { 100 }),
)

/** The index of [percent] in this stream's range, rounded to the nearest step. */
fun StreamVolume.indexFor(percent: Int): Int =
    min + Math.round(percent.coerceIn(0, 100) * (max - min) / 100f)

/**
 * True when every stream of the preset is at the preset's step. With ring at zero, silent and
 * vibrate are different places to be; [ringer] tells them apart when it is known.
 */
fun Preset.matches(volumes: Map<AudioStream, StreamVolume>, ringer: RingerMode? = null): Boolean =
    levels.all { (stream, percent) -> volumes[stream]?.let { it.index == it.indexFor(percent) } ?: false } &&
        (ringer == null || !ringsNot(volumes) || silent == (ringer == RingerMode.Silent))

private fun Preset.ringsNot(volumes: Map<AudioStream, StreamVolume>): Boolean {
    val ring = volumes[AudioStream.Ring] ?: return false
    return levels[AudioStream.Ring]?.let { ring.indexFor(it) == ring.min } ?: false
}

/**
 * What is left of the preset while Do Not Disturb keeps [blocked] out of reach: nothing in the
 * app can change those, so they neither fail a change nor tell where the phone is.
 */
fun Preset.without(blocked: Set<AudioStream>): Preset =
    if (levels.keys.none { it in blocked }) this else copy(levels = levels - blocked, silent = silent && AudioStream.Ring !in blocked)

/** A preset holding the current volumes of the preset streams. */
fun presetFromCurrent(id: String, volumes: Map<AudioStream, StreamVolume>, ringer: RingerMode = RingerMode.Ring): Preset =
    Preset(id, PRESET_STREAMS.mapNotNull { s -> volumes[s]?.let { s to it.percent } }.toMap(), ringer == RingerMode.Silent)

/** Outcome of applying a preset: the streams Do Not Disturb kept unchanged. */
data class PresetResult(val blocked: List<AudioStream>)

fun VolumeBackend.apply(preset: Preset): PresetResult {
    val blocked = preset.levels.mapNotNull { (stream, percent) ->
        val target = volume(stream).indexFor(percent)
        if (setVolume(stream, target) == SetResult.NeedsPolicyAccess) stream else null
    }
    // Ring at zero is vibrate for Android, unless the phone was silent already.
    val ring = volume(AudioStream.Ring)
    val zero = preset.levels[AudioStream.Ring]?.let { ring.indexFor(it) == ring.min } ?: false
    val wanted = when {
        !zero || AudioStream.Ring in blocked || preset.silent == (ringerMode() == RingerMode.Silent) -> null
        preset.silent -> RingerMode.Silent
        else -> RingerMode.Vibrate.takeIf { hasVibrator }
    }
    val refused = wanted != null && setRingerMode(wanted) == SetResult.NeedsPolicyAccess
    return PresetResult(if (refused) blocked + AudioStream.Ring else blocked)
}

/**
 * Media levels on headphones, where full volume in the ears is not what a tap on Loud may do
 * (see adr/0016-presets-on-headphones.md).
 */
private val HEADPHONE_MEDIA = mapOf("quiet" to 20, "normal" to 40, "loud" to 70)

/**
 * User-saved presets, overriding the defaults by id. The media level is kept apart for each
 * device that plays in the ears. Plain SharedPreferences, read on demand.
 */
class PresetStore(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("presets", Context.MODE_PRIVATE)

    /** The presets for the phone's speaker, or for the headphones, or the car, that [output] is. */
    fun all(output: Output? = null): List<Preset> = DEFAULT_PRESETS.map { default ->
        val saved = PRESET_STREAMS.mapNotNull { s ->
            val key = "${default.id}.${s.name}"
            if (prefs.contains(key)) s to prefs.getInt(key, 0) else null
        }.toMap()
        val preset = if (saved.isEmpty()) default else Preset(default.id, saved, prefs.getBoolean("${default.id}.$SILENT", false))
        val device = output?.deviceKey ?: return@map preset
        // Up to 0.14 all headphones shared one level: it stands for those without their own.
        preset.onHeadphones(level("${default.id}.$HEADPHONES.$device") ?: level("${default.id}.$HEADPHONES"))
    }

    private fun level(key: String): Int? = prefs.getInt(key, -1).takeIf { it >= 0 }

    private fun Preset.onHeadphones(saved: Int?): Preset {
        val speaker = levels[AudioStream.Media] ?: return this
        return copy(levels = levels + (AudioStream.Media to (saved ?: minOf(speaker, HEADPHONE_MEDIA.getValue(id)))))
    }

    /** Saves [preset]; on headphones its media level is theirs alone and the speaker's stays as it was. */
    fun save(preset: Preset, output: Output? = null) {
        val device = output?.deviceKey
        val speaker = all().first { it.id == preset.id }.levels[AudioStream.Media]
        prefs.edit().apply {
            PRESET_STREAMS.forEach { remove("${preset.id}.${it.name}") }
            preset.levels.forEach { (s, p) -> putInt("${preset.id}.${s.name}", p) }
            if (device != null) {
                preset.levels[AudioStream.Media]?.let { putInt("${preset.id}.$HEADPHONES.$device", it) }
                speaker?.let { putInt("${preset.id}.${AudioStream.Media.name}", it) }
            }
            putBoolean("${preset.id}.$SILENT", preset.silent)
        }.apply()
    }

    /** True when at least one preset differs from its default. */
    fun changed(): Boolean = all() != DEFAULT_PRESETS || prefs.all.keys.any { ".$HEADPHONES" in it }

    /** Everything saved, for [restore]. */
    fun snapshot(): Map<String, Any?> = prefs.all.toMap()

    /** Puts every preset back to its default; returns what they were, for [restore]. */
    fun resetAll(): Map<String, Any?> = snapshot().also { prefs.edit().clear().apply() }

    fun restore(snapshot: Map<String, Any?>) {
        prefs.edit().clear().apply {
            snapshot.forEach { (key, value) ->
                when (value) {
                    is Int -> putInt(key, value)
                    is Boolean -> putBoolean(key, value)
                }
            }
        }.apply()
    }

    fun reset(id: String) {
        prefs.edit().apply { prefs.all.keys.filter { it.startsWith("$id.") }.forEach(::remove) }.apply()
    }

    private companion object {
        const val HEADPHONES = "headphones"
        const val SILENT = "silent"
    }
}
