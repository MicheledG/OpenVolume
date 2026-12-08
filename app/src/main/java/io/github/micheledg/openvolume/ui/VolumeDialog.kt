// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.ComponentDialog
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import io.github.micheledg.openvolume.audio.VolumeController

/**
 * The volume dialog window. The Quick Settings tile shows it over the shade with
 * TileService.showDialog; the activity host shows it over its own transparent window.
 * [actionsFor] builds the host's actions once the dialog exists, so they can dismiss it.
 */
class VolumeDialog(
    context: Context,
    actionsFor: (VolumeDialog) -> PanelActions,
) : ComponentDialog(context, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar) {

    private val actions = actionsFor(this)
    private val controller = VolumeController(context)

    init {
        setContentView(ComposeView(context).apply { setContent { DialogContent() } })
        window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.CENTER)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0.32f)
            // A 16 dp gutter on phones, at most 420 dp wide on large screens.
            val density = context.resources.displayMetrics.density
            val screen = context.resources.displayMetrics.widthPixels
            val width = minOf(screen - (32 * density).toInt(), (420 * density).toInt())
            setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        setCanceledOnTouchOutside(true)
    }

    @Composable
    private fun DialogContent() {
        OpenVolumeTheme { VolumeDialogContent(controller = controller, actions = actions) }
    }
}
