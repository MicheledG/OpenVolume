// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.update

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UpdaterTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var clock = 1_000_000L

    private class Fake(var result: Releases, var allowed: Boolean = true) : UpdateBackend {
        var checks = 0
        val installs = mutableListOf<String>()
        var outcome: UpdateState = UpdateState.Installing

        override suspend fun releases(): Releases {
            checks++
            return result
        }

        override fun canInstall() = allowed

        override suspend fun install(latest: UpdateCheck.Latest, report: (UpdateState) -> Unit) {
            installs += latest.version
            report(outcome)
        }
    }

    private fun release(version: String) = Releases.Fetched(listOf(UpdateCheck.Release("android-v$version")))

    private fun updater(backend: Fake, installed: String = "0.5.0") =
        Updater(context, installed, backend, CoroutineScope(Dispatchers.Unconfined), { clock })

    @Test
    fun nothingHappensUntilTheOwnerAsks() {
        val backend = Fake(release("0.6.0"))
        val updater = updater(backend)
        updater.resume()
        assertEquals(0, backend.checks)
        assertEquals(emptyList<String>(), backend.installs)
        assertEquals(UpdateState.Idle, updater.state.value)
    }

    @Test
    fun aCheckFindsANewerVersionOrSaysUpToDate() {
        val newer = updater(Fake(release("0.6.0")))
        newer.check()
        assertEquals(UpdateState.Available("0.6.0"), newer.state.value)
        val same = updater(Fake(release("0.5.0")))
        same.check()
        assertEquals(UpdateState.UpToDate, same.state.value)
    }

    @Test
    fun aFailedCheckIsRetriedWithACheck() {
        val backend = Fake(Releases.Error(Failure.Offline))
        val updater = updater(backend)
        updater.check()
        assertEquals(UpdateState.Failed(Failure.Offline), updater.state.value)
        backend.result = release("0.6.0")
        updater.retry()
        assertEquals(UpdateState.Available("0.6.0"), updater.state.value)
    }

    @Test
    fun aFailedInstallIsRetriedWithAnInstall() {
        val backend = Fake(release("0.6.0")).apply { outcome = UpdateState.Failed(Failure.Download) }
        val updater = updater(backend)
        updater.check()
        updater.install()
        assertEquals(UpdateState.Failed(Failure.Download), updater.state.value)
        updater.retry()
        assertEquals(listOf("0.6.0", "0.6.0"), backend.installs)
        assertEquals(1, backend.checks)
    }

    @Test
    fun theInstallWaitsForThePermissionAlsoAcrossARestart() {
        val backend = Fake(release("0.6.0"), allowed = false)
        val first = updater(backend)
        first.check()
        first.install()
        assertEquals(UpdateState.NeedsPermission, first.state.value)
        // Android restarted the app when the switch was turned on.
        backend.allowed = true
        val second = updater(backend)
        second.resume()
        assertEquals(listOf("0.6.0"), backend.installs)
        // Once: the request is spent.
        updater(backend).resume()
        assertEquals(1, backend.installs.size)
    }

    @Test
    fun anOldRequestIsForgotten() {
        val backend = Fake(release("0.6.0"), allowed = false)
        val first = updater(backend)
        first.check()
        first.install()
        backend.allowed = true
        clock += 11 * 60 * 1000
        updater(backend).resume()
        assertEquals(emptyList<String>(), backend.installs)
    }
}
