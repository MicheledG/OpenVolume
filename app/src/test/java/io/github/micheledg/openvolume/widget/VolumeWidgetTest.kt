// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.widget

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.micheledg.openvolume.R
import io.github.micheledg.openvolume.ui.VolumeDialogActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class VolumeWidgetTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun inflate(): View {
        val parent = FrameLayout(context)
        val view = VolumeWidget.views(context).apply(context, parent)
        parent.addView(view, ViewGroup.LayoutParams(1050, 220))
        parent.measure(View.MeasureSpec.makeMeasureSpec(1050, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(220, View.MeasureSpec.EXACTLY))
        parent.layout(0, 0, 1050, 220)
        return parent
    }

    @Test
    fun rendersAndEveryButtonOpensTheActivity() {
        val root = inflate()
        val bitmap = android.graphics.Bitmap.createBitmap(1050, 220, android.graphics.Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(bitmap).apply { drawColor(0xFF6B7280.toInt()); root.draw(this) }
        bitmap.captureRoboImage("build/outputs/roborazzi/widget.png")
        val expected = mapOf(
            R.id.widget_quiet to "quiet",
            R.id.widget_normal to "normal",
            R.id.widget_loud to "loud",
        )
        expected.forEach { (id, preset) ->
            root.findViewById<View>(id).performClick()
            val started = shadowOf(org.robolectric.RuntimeEnvironment.getApplication()).nextStartedActivity
            assertNotNull("button for $preset opened nothing", started)
            assertEquals(VolumeDialogActivity::class.java.name, started.component?.className)
            assertEquals(preset, started.getStringExtra(VolumeDialogActivity.EXTRA_PRESET))
        }
        root.findViewById<View>(R.id.widget_output).performClick()
        val output = shadowOf(org.robolectric.RuntimeEnvironment.getApplication()).nextStartedActivity
        assertEquals(true, output.getBooleanExtra(VolumeDialogActivity.EXTRA_OPEN_OUTPUT_SWITCHER, false))
        root.findViewById<View>(R.id.widget_open).performClick()
        val open = shadowOf(org.robolectric.RuntimeEnvironment.getApplication()).nextStartedActivity
        assertEquals(null, open.getStringExtra(VolumeDialogActivity.EXTRA_PRESET))
    }

    /** The widget at its smallest (250 dp) and at four cells, with the launcher's font size. */
    private fun shot(name: String, widthDp: Int, fontScale: Float) {
        val config = android.content.res.Configuration(context.resources.configuration).apply { this.fontScale = fontScale }
        val scaled = context.createConfigurationContext(config)
        val density = scaled.resources.displayMetrics.density
        val width = (widthDp * density).toInt()
        val height = (72 * density).toInt()
        val parent = FrameLayout(scaled)
        val view = VolumeWidget.views(scaled).apply(scaled, parent)
        parent.addView(view, ViewGroup.LayoutParams(width, height))
        parent.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        parent.layout(0, 0, width, height)
        val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(bitmap).apply { drawColor(0xFF6B7280.toInt()); parent.draw(this) }
        bitmap.captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private fun widths(prefix: String) {
        for (width in listOf(250, 379)) {
            shot("${prefix}_${width}dp", width, 1f)
            shot("${prefix}_${width}dp_font20", width, 2f)
        }
    }

    @Test
    fun englishWidgetSizes() = widths("widget_en")

    @Test
    @Config(sdk = [36], qualifiers = "it-rIT-w411dp-h891dp-xxhdpi")
    fun italianWidgetSizes() = widths("widget_it")

    @Test
    @Config(sdk = [36], qualifiers = "it-rIT-w411dp-h891dp-night-xxhdpi")
    fun italianDarkWidgetSizes() = widths("widget_it_dark")
}
