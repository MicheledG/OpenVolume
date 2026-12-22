// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.audio

import android.content.Context
import android.content.SharedPreferences

/**
 * A named set of volumes, in percent of each stream's range, so a preset means the same on
 * any phone and any output (see adr/0004-volume-presets.md). Alarm is never part of a
 * preset: a preset must not silence the alarm by accident.
 */
data class Preset(val id: String, val levels: Map<AudioStream, Int>) {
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

/** True when every stream of [preset] is at the preset's step. */
fun Preset.matches(volumes: Map<AudioStream, StreamVolume>): Boolean =
    levels.all { (stream, percent) -> volumes[stream]?.let { it.index == it.indexFor(percent) } ?: false }

/** A preset holding the current volumes of the preset streams. */
fun presetFromCurrent(id: String, volumes: Map<AudioStream, StreamVolume>): Preset =
    Preset(id, PRESET_STREAMS.mapNotNull { s -> volumes[s]?.let { s to it.percent } }.toMap())

/** Outcome of applying a preset: the streams Do Not Disturb kept unchanged. */
data class PresetResult(val blocked: List<AudioStream>)

fun VolumeBackend.apply(preset: Preset): PresetResult {
    val blocked = preset.levels.mapNotNull { (stream, percent) ->
        val target = volume(stream).indexFor(percent)
        if (setVolume(stream, target) == SetResult.NeedsPolicyAccess) stream else null
    }
    return PresetResult(blocked)
}

/** User-saved presets, overriding the defaults by id. Plain SharedPreferences, read on demand. */
class PresetStore(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("presets", Context.MODE_PRIVATE)

    fun all(): List<Preset> = DEFAULT_PRESETS.map { default ->
        val saved = PRESET_STREAMS.mapNotNull { s ->
            val key = "${default.id}.${s.name}"
            if (prefs.contains(key)) s to prefs.getInt(key, 0) else null
        }.toMap()
        if (saved.isEmpty()) default else Preset(default.id, saved)
    }

    fun save(preset: Preset) {
        prefs.edit().apply {
            PRESET_STREAMS.forEach { remove("${preset.id}.${it.name}") }
            preset.levels.forEach { (s, p) -> putInt("${preset.id}.${s.name}", p) }
        }.apply()
    }

    /** True when at least one preset differs from its default. */
    fun changed(): Boolean = all() != DEFAULT_PRESETS

    /** Puts every preset back to its default; returns what they were, for [restore]. */
    fun resetAll(): List<Preset> = all().also { DEFAULT_PRESETS.forEach { reset(it.id) } }

    fun restore(presets: List<Preset>) {
        presets.filterNot { it in DEFAULT_PRESETS }.forEach(::save)
    }

    fun reset(id: String) {
        prefs.edit().apply { PRESET_STREAMS.forEach { remove("$id.${it.name}") } }.apply()
    }
}
