// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.ui.VolumeDialogActivity

/**
 * The home-screen widget (see adr/0005-home-screen-widget-and-shortcuts.md). It is static:
 * every button opens the transparent activity, which applies the action in the foreground
 * (Android 16 ignores volume changes from the background), so the widget never needs an
 * update, a job or a receiver of its own.
 */
class VolumeWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        manager.updateAppWidget(ids, views(context))
    }

    companion object {
        fun views(context: Context): RemoteViews = RemoteViews(context.packageName, R.layout.widget_volume).apply {
            setOnClickPendingIntent(R.id.widget_open, launch(context, 0, VolumeDialogActivity.intent(context)))
            setOnClickPendingIntent(R.id.widget_output, launch(context, 1, VolumeDialogActivity.intent(context, openOutputSwitcher = true)))
            listOf(R.id.widget_quiet to "quiet", R.id.widget_normal to "normal", R.id.widget_loud to "loud")
                .forEachIndexed { i, (view, preset) ->
                    setOnClickPendingIntent(view, launch(context, 2 + i, VolumeDialogActivity.presetIntent(context, preset)))
                }
        }

        private fun launch(context: Context, request: Int, intent: android.content.Intent): PendingIntent =
            PendingIntent.getActivity(context, request, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}
