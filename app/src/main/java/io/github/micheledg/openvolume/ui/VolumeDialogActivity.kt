// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.service.quicksettings.TileService
import android.view.ViewTreeObserver
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.mediarouter.app.SystemOutputSwitcherDialogController
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.audio.PRESET_STREAMS
import io.github.micheledg.openvolume.audio.PresetStore
import io.github.micheledg.openvolume.audio.TileApply
import io.github.micheledg.openvolume.audio.VolumeController
import io.github.micheledg.openvolume.audio.apply
import io.github.micheledg.openvolume.audio.deviceKey
import io.github.micheledg.openvolume.audio.presetIndexes
import io.github.micheledg.openvolume.settings.SettingsStore
import io.github.micheledg.openvolume.tile.requestAddVolumeTile

/**
 * A transparent activity that shows the volume dialog. Opened from the launcher, by a tap on
 * the tile and by a long-press on it (ACTION_QS_TILE_PREFERENCES), which opens the edge panel
 * expanded (see adr/0002-quick-settings-volume-dialog.md, criteria 1–2). The widget also opens
 * it for a preset and for the output switcher.
 */
class VolumeDialogActivity : ComponentActivity() {
    private var dialog: VolumeDialog? = null
    private var pendingOutputSwitcher = false
    private var pendingLongPress = false
    private var pendingPreset: String? = null

    /** Creates the dialog once the empty window has drawn; null when nothing is waiting. */
    private var pendingDialog: Runnable? = null
    private val expanded = mutableStateOf(false)
    private var tileAdded by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingOutputSwitcher = savedInstanceState?.getBoolean(STATE_OUTPUT_SWITCHER)
            ?: intent.getBooleanExtra(EXTRA_OPEN_OUTPUT_SWITCHER, false)
        tileAdded = SettingsStore(this).tileAdded
        val offerAddTile = intent.action == Intent.ACTION_MAIN
        // A long-press on the tile asks for the whole panel, and so does the app's icon: the way
        // to the settings and to the tile's button is there.
        expanded.value = savedInstanceState?.getBoolean(STATE_EXPANDED)
            ?: (intent.isTileLongPress() || offerAddTile)
        pendingPreset = intent.getStringExtra(EXTRA_PRESET).takeIf { savedInstanceState == null }
        // A preset from the widget or a shortcut is applied without showing the dialog.
        if (pendingPreset == null) showAfterFirstFrame(offerAddTile)
        pendingLongPress = savedInstanceState == null && intent.isTileLongPress()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_EXPANDED, expanded.value)
        outState.putBoolean(STATE_OUTPUT_SWITCHER, pendingOutputSwitcher)
    }

    /**
     * Quick Settings stays open until this window has drawn, so the empty window draws first and
     * the panel is built after it (see adr/0009-dialog-opens-at-once.md). The delayed post covers
     * a window that never draws.
     */
    private fun showAfterFirstFrame(offerAddTile: Boolean) {
        val decor = window.decorView
        val create = Runnable {
            if (pendingDialog == null) return@Runnable
            cancelPendingDialog()
            if (!isFinishing && !isDestroyed) showDialog(offerAddTile)
        }
        pendingDialog = create
        decor.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                decor.viewTreeObserver.removeOnPreDrawListener(this)
                if (decor.isHardwareAccelerated) {
                    decor.viewTreeObserver.registerFrameCommitCallback { decor.post(create) }
                } else {
                    decor.post(create)
                }
                return true
            }
        })
        decor.postDelayed(create, FIRST_FRAME_FALLBACK_MS)
    }

    private fun cancelPendingDialog() {
        pendingDialog?.let { window.decorView.removeCallbacks(it) }
        pendingDialog = null
    }

    private fun showDialog(offerAddTile: Boolean) {
        dialog = VolumeDialog(this, onShown = ::onDialogShown, expanded = expanded) { d -> ActivityActions(d, offerAddTile) }.apply {
            setOnDismissListener { if (!isChangingConfigurations) finish() }
            show()
        }
        if (pendingOutputSwitcher && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) openPendingOutputSwitcher()
    }

    private fun openPendingOutputSwitcher() {
        pendingOutputSwitcher = false
        window.decorView.post { openOutputSwitcher() }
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
        intent.getStringExtra(EXTRA_PRESET)?.let {
            setIntent(intent)
            pendingPreset = it
        }
        if (intent.isTileLongPress()) {
            expanded.value = true
            pendingLongPress = true
        }
    }

    override fun onResume() {
        super.onResume()
        tileAdded = SettingsStore(this).tileAdded
        if (pendingLongPress) {
            pendingLongPress = false
            Haptics.longPress(this)
        }
        pendingPreset?.let { id ->
            pendingPreset = null
            applyPreset(id)
            if (dialog == null && pendingDialog == null) finish()
            return
        }
        // With no dialog yet, showDialog opens the switcher.
        if (pendingOutputSwitcher && dialog != null) openPendingOutputSwitcher()
    }

    override fun onStop() {
        super.onStop()
        // Out of sight means done: nothing stays registered in the background.
        if (!isChangingConfigurations) finish()
    }

    override fun onDestroy() {
        cancelPendingDialog()
        dialog?.setOnDismissListener(null)
        dialog?.dismiss()
        dialog = null
        super.onDestroy()
    }

    /** Applies a preset while this activity is in front, so Android accepts the change. */
    private fun applyPreset(id: String) {
        val controller = VolumeController(this)
        val output = controller.output()
        val preset = PresetStore(this).all(output).firstOrNull { it.id == id } ?: return
        val name = getString(preset.label)
        val result = controller.apply(preset)
        // Whoever asked, the tile goes on from here.
        SettingsStore(this).lastTileApply = TileApply(id, presetIndexes(PRESET_STREAMS.associateWith(controller::volume)), output?.deviceKey)
        val message = if (result.blocked.isEmpty()) getString(R.string.preset_applied, name) else getString(R.string.preset_applied_dnd, name)
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun openOutputSwitcher() {
        if (!SystemOutputSwitcherDialogController.showDialog(this)) {
            Toast.makeText(this, R.string.output_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private inner class ActivityActions(private val dialog: VolumeDialog, private val offerAddTile: Boolean) : PanelActions {
        override fun openOutputSwitcher() = this@VolumeDialogActivity.openOutputSwitcher()

        override fun openPolicyAccess() = leaveFor(VolumeController.policyAccessIntent(this@VolumeDialogActivity))

        override fun dismiss() = dialog.dismiss()

        override fun openAppSettings() = leaveFor(SettingsActivity.intent(this@VolumeDialogActivity))

        // Read on every composition: the button goes once the tile is there.
        override val addTile: (() -> Unit)?
            get() = if (offerAddTile && canAddTile() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                { requestAddVolumeTile(onAdded = { tileAdded = true }) }
            } else {
                null
            }

        private fun leaveFor(intent: Intent) {
            runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            dialog.dismiss()
        }
    }

    private fun canAddTile() = !tileAdded && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    private fun Intent.isTileLongPress() = action == TileService.ACTION_QS_TILE_PREFERENCES

    companion object {
        private const val STATE_EXPANDED = "expanded"
        private const val STATE_OUTPUT_SWITCHER = "outputSwitcher"
        private const val FIRST_FRAME_FALLBACK_MS = 250L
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
