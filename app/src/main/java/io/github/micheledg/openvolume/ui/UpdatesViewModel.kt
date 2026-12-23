// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.micheledg.openvolume.update.SystemUpdates
import io.github.micheledg.openvolume.update.Updater

/** Keeps a download going across rotation; it ends with the settings screen. */
class UpdatesViewModel(app: Application) : AndroidViewModel(app) {
    val updater = Updater(
        app,
        app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty(),
        SystemUpdates(app),
        viewModelScope,
    )
}
