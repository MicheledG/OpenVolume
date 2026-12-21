// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.mediarouter.app.SystemOutputSwitcherDialogController
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.audio.PresetStore
import io.github.micheledg.openvolume.audio.VolumeController
import io.github.micheledg.openvolume.audio.apply
import io.github.micheledg.openvolume.tile.VolumeTileService

/**
 * A transparent activity that shows the volume dialog. Opened from the launcher, by a
 * long-press on the tile (ACTION_QS_TILE_PREFERENCES), and by the tile when showDialog
 * is not possible (see adr/0002-quick-settings-volume-dialog.md, criteria 1–2). It also
 * opens the output switcher when the tile's dialog could not, because Android only
 * shows it for an app in the foreground.
 */
class VolumeDialogActivity : ComponentActivity() {
    private var dialog: VolumeDialog? = null
    private var pendingOutputSwitcher = false
    private var pendingPreset: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingOutputSwitcher = savedInstanceState == null && intent.getBooleanExtra(EXTRA_OPEN_OUTPUT_SWITCHER, false)
        pendingPreset = intent.getStringExtra(EXTRA_PRESET).takeIf { savedInstanceState == null }
        // A preset from the widget or a shortcut is applied without showing the dialog.
        if (pendingPreset == null) showDialog(offerAddTile = intent.action == Intent.ACTION_MAIN)
    }

    private fun showDialog(offerAddTile: Boolean) {
        dialog = VolumeDialog(this, onShown = ::onDialogShown) { d -> ActivityActions(d, offerAddTile) }.apply {
            setOnDismissListener { if (!isChangingConfigurations) finish() }
            show()
        }
    }

    /** The dialog has focus: report it, then publish the shortcuts off the main thread. */
    private fun onDialogShown() {
        reportFullyDrawn()
        Startup.shown()
        val app = applicationContext
        Thread { Shortcuts.publish(app) }.apply { isDaemon = true }.start()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // A second tap while the dialog is open (singleTask) only needs the switcher request.
        if (intent.getBooleanExtra(EXTRA_OPEN_OUTPUT_SWITCHER, false)) pendingOutputSwitcher = true
        intent.getStringExtra(EXTRA_PRESET)?.let { pendingPreset = it }
    }

    override fun onResume() {
        super.onResume()
        pendingPreset?.let { id ->
            pendingPreset = null
            applyPreset(id)
            if (dialog == null) finish()
            return
        }
        if (pendingOutputSwitcher) {
            pendingOutputSwitcher = false
            window.decorView.post { openOutputSwitcher() }
        }
    }

    override fun onStop() {
        super.onStop()
        // Out of sight means done: nothing stays registered in the background.
        if (!isChangingConfigurations) finish()
    }

    override fun onDestroy() {
        dialog?.setOnDismissListener(null)
        dialog?.dismiss()
        dialog = null
        super.onDestroy()
    }

    /** Applies a preset while this activity is in front, so Android accepts the change. */
    private fun applyPreset(id: String) {
        val preset = PresetStore(this).all().firstOrNull { it.id == id } ?: return
        val name = getString(preset.label)
        val result = VolumeController(this).apply(preset)
        val message = if (result.blocked.isEmpty()) getString(R.string.preset_applied, name) else getString(R.string.preset_applied_dnd, name)
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun openOutputSwitcher() {
        if (!SystemOutputSwitcherDialogController.showDialog(this)) {
            Toast.makeText(this, R.string.output_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private inner class ActivityActions(private val dialog: VolumeDialog, offerAddTile: Boolean) : PanelActions {
        override fun openOutputSwitcher() = this@VolumeDialogActivity.openOutputSwitcher()

        override fun openPolicyAccess() = leaveFor(VolumeController.policyAccessIntent())

        override fun openSoundSettings() = leaveFor(VolumeController.soundSettingsIntent())

        override fun dismiss() = dialog.dismiss()

        override fun openAppSettings() = leaveFor(SettingsActivity.intent(this@VolumeDialogActivity))

        override val addTile: (() -> Unit)? =
            if (offerAddTile && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) ::requestAddTile else null

        private fun leaveFor(intent: Intent) {
            runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            dialog.dismiss()
        }
    }

    private fun requestAddTile() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        getSystemService(StatusBarManager::class.java).requestAddTileService(
            ComponentName(this, VolumeTileService::class.java),
            getString(R.string.tile_label),
            Icon.createWithResource(this, R.drawable.ic_volume),
            mainExecutor,
        ) { result ->
            if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) {
                Toast.makeText(this, R.string.tile_already_added, Toast.LENGTH_SHORT).show()
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_OUTPUT_SWITCHER = "io.github.micheledg.openvolume.OPEN_OUTPUT_SWITCHER"
        const val EXTRA_PRESET = "io.github.micheledg.openvolume.PRESET"
        const val ACTION_APPLY_PRESET = "io.github.micheledg.openvolume.APPLY_PRESET"
        const val ACTION_OPEN_OUTPUT = "io.github.micheledg.openvolume.OPEN_OUTPUT"

        fun presetIntent(context: Context, preset: String): Intent =
            Intent(context, VolumeDialogActivity::class.java)
                .setAction("$ACTION_APPLY_PRESET.$preset")
                .putExtra(EXTRA_PRESET, preset)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

        fun intent(context: Context, openOutputSwitcher: Boolean = false): Intent =
            Intent(context, VolumeDialogActivity::class.java)
                .setAction(if (openOutputSwitcher) ACTION_OPEN_OUTPUT else Intent.ACTION_VIEW)
                .putExtra(EXTRA_OPEN_OUTPUT_SWITCHER, openOutputSwitcher)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}
