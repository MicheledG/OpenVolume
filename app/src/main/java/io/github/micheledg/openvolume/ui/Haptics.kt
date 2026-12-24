// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager

/**
 * The feedback of the tile, which has no view of its own to give it. Sent as touch feedback, so
 * the phone's own setting for it applies (see adr/0014-tile-tap-cycles-presets.md).
 */
internal object Haptics {
    fun tap(context: Context) = play(context, VibrationEffect.EFFECT_CLICK)

    fun longPress(context: Context) = play(context, VibrationEffect.EFFECT_HEAVY_CLICK)

    private fun play(context: Context, effect: Int) {
        val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return
        if (!vibrator.hasVibrator()) return
        val vibration = VibrationEffect.createPredefined(effect)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator.vibrate(vibration, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
        } else {
            vibrator.vibrate(vibration)
        }
    }
}
