// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.ui

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StartupTest {
    /** One class that fails to load would silently leave out those after it. */
    @Test
    fun everyClassToWarmLoads() = Startup.warmClasses()
}
