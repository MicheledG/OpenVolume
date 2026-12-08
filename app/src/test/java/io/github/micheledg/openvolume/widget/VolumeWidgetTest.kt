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
}
