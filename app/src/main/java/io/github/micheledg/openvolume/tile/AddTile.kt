// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.tile

import android.app.Activity
import android.app.StatusBarManager
import android.content.ComponentName
import android.graphics.drawable.Icon
import android.os.Build
import android.widget.Toast
import androidx.annotation.RequiresApi
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.settings.SettingsStore

/** Asks Android to add the Volume tile to Quick Settings. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
fun Activity.requestAddVolumeTile(onAdded: () -> Unit = {}) {
    getSystemService(StatusBarManager::class.java).requestAddTileService(
        ComponentName(this, VolumeTileService::class.java),
        getString(R.string.tile_label),
        Icon.createWithResource(this, R.drawable.ic_volume),
        mainExecutor,
    ) { result ->
        if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
            Toast.makeText(this, R.string.tile_already_added, Toast.LENGTH_SHORT).show()
        }
        if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
            result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED
        ) {
            SettingsStore(this).tileAdded = true
            onAdded()
        }
    }
}
