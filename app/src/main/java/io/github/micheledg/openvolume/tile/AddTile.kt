// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.tile

import android.app.Activity
import android.app.StatusBarManager
import android.content.ComponentName
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.TileService
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.settings.SettingsStore

/** The two tiles of the app (see adr/0018-two-tiles.md). */
enum class OwnTile(val service: Class<out TileService>, @param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    /** Opens the volume panel. */
    Panel(PanelTileService::class.java, R.string.tile_label, R.drawable.ic_volume),

    /** Goes through the presets. */
    Presets(VolumeTileService::class.java, R.string.tile_presets_label, R.drawable.ic_preset_normal),
}

/** Asks Android to add [tile] to Quick Settings. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
fun Activity.requestAddTile(tile: OwnTile, onAdded: () -> Unit = {}) {
    getSystemService(StatusBarManager::class.java).requestAddTileService(
        ComponentName(this, tile.service),
        getString(tile.label),
        Icon.createWithResource(this, tile.icon),
        mainExecutor,
    ) { result ->
        if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
            Toast.makeText(this, getString(R.string.tile_already_added, getString(tile.label)), Toast.LENGTH_SHORT).show()
        }
        if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
            result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED
        ) {
            SettingsStore(this).let {
                when (tile) {
                    OwnTile.Panel -> it.panelTileAdded = true
                    OwnTile.Presets -> it.tileAdded = true
                }
            }
            onAdded()
        }
    }
}
