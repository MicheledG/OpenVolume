// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import androidx.annotation.DrawableRes
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.audio.Preset

/** A speaker with no, one or two waves, crossed out at zero. */
@DrawableRes
internal fun volumeIcon(percent: Int): Int = when {
    percent <= 0 -> R.drawable.ic_volume_off
    percent <= 33 -> R.drawable.ic_volume_quiet
    percent <= 66 -> R.drawable.ic_volume_normal
    else -> R.drawable.ic_volume
}

/** The icon of a preset, the same whatever levels were saved in it, except that a mute shows. */
@DrawableRes
internal fun Preset.tileIcon(mediaPercent: Int): Int = when (id) {
    "quiet" -> if (mediaPercent <= 0) R.drawable.ic_volume_off else R.drawable.ic_volume_quiet
    "normal" -> R.drawable.ic_volume_normal
    else -> R.drawable.ic_volume
}
