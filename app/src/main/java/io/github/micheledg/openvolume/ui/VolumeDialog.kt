// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.ComponentDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import io.github.micheledg.openvolume.audio.PresetStore
import io.github.micheledg.openvolume.audio.VolumeController
import io.github.micheledg.openvolume.audio.VolumeModel
import io.github.micheledg.openvolume.settings.PanelPosition
import io.github.micheledg.openvolume.settings.SettingsStore

/**
 * The volume panel window, shown by the activity host over its own transparent window.
 * [actionsFor] builds the host's actions once the dialog exists, so they can dismiss it.
 * [onShown] runs once, when the window first has focus (the panel starts to enter then).
 */
class VolumeDialog(
    context: Context,
    private val onShown: () -> Unit = {},
    /** Whether the edge panel is expanded; the host keeps it across recreation. */
    private val expanded: MutableState<Boolean> = mutableStateOf(false),
    actionsFor: (VolumeDialog) -> PanelActions,
) : ComponentDialog(context, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar) {

    private val actions = actionsFor(this)
    private val controller = VolumeController(context)
    private val settings = SettingsStore(context)
    private val model = VolumeModel(controller, settings, settings.streamOrder(), callLast = settings.position() == PanelPosition.Right)
    private val store = PresetStore(context)
    private val position = settings.position()
    private val focused = mutableStateOf(false)

    init {
        setContentView(ComposeView(context).apply { setContent { DialogContent() } })
        window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val metrics = context.resources.displayMetrics
            val density = metrics.density
            if (position == PanelPosition.Center) {
                setGravity(Gravity.CENTER)
                addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                setDimAmount(0.32f)
                // A 16 dp gutter on phones; at most 420 dp wide in portrait, 720 dp in landscape,
                // where the content switches to two columns.
                val cap = if (metrics.widthPixels > metrics.heightPixels) 720 else 420
                val width = minOf(metrics.widthPixels - (32 * density).toInt(), (cap * density).toInt())
                setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
            } else {
                // The window spans the width so the panel can slide in from the edge inside it;
                // the panel is aligned to that edge by the content. No dim: the app stays visible.
                setGravity(Gravity.CENTER_VERTICAL)
                clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
        }
        setCanceledOnTouchOutside(true)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !focused.value) {
            focused.value = true
            onShown()
        }
    }

    // The volume keys move the stream the panel shows, one step at a time, and Android's own
    // volume panel stays away because the key is consumed here.
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_VOLUME_UP -> { model.step(+1); true }
        KeyEvent.KEYCODE_VOLUME_DOWN -> { model.step(-1); true }
        KeyEvent.KEYCODE_VOLUME_MUTE -> { model.toggleMute(model.selected); true }
        else -> super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE -> true
        else -> super.onKeyUp(keyCode, event)
    }

    @Composable
    private fun DialogContent() {
        OpenVolumeTheme { VolumeDialogContent(model, controller, store, position, actions, focused, expanded) }
    }
}
