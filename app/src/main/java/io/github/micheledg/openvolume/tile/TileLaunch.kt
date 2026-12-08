// SPDX-License-Identifier: GPL-3.0-or-later AND MIT
// Adapted from AudioOutputSwitcher (https://github.com/weslley75/AudioOutputSwitcher),
// TileServiceExt.kt, Copyright (c) 2025 WA Systems, MIT License (full notice in NOTICE).
package io.github.micheledg.openvolume.tile

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import android.util.Log

/**
 * Starts [intent] and collapses Quick Settings: through a PendingIntent on Android 14 and
 * later (the Intent overload throws there for apps targeting 34+), the Intent before.
 * Returns false instead of throwing when the activity cannot be started.
 */
@SuppressLint("StartActivityAndCollapseDeprecated")
internal fun TileService.tryStartActivity(intent: Intent): Boolean = try {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        startActivityAndCollapse(
            PendingIntent.getActivity(
                this, intent.action.hashCode(), intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        )
    } else {
        @Suppress("DEPRECATION")
        startActivityAndCollapse(intent)
    }
    true
} catch (e: Exception) {
    Log.w("OpenVolume", "could not open ${intent.action ?: intent.component}: ${e.message}")
    false
}
