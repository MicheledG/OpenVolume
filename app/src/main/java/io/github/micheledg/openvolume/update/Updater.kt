// SPDX-License-Identifier: GPL-3.0-or-later
// Adapted from OpenBuds (https://github.com/MicheledG/OpenBuds, settings/Updates.kt).
package io.github.micheledg.openvolume.update

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Why a check or an install did not work. */
enum class Failure { Offline, RateLimited, Download, Checksum, Unavailable, Mismatch, Install, Cancelled }

/** What the version row shows. */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val version: String) : UpdateState

    /** [percent] is null while the size is unknown. */
    data class Downloading(val percent: Int?) : UpdateState
    data object Verifying : UpdateState

    /** Handed to Android; it may ask for one confirmation. */
    data object Installing : UpdateState

    /** Waiting for "Allow from this source" in the system screen. */
    data object NeedsPermission : UpdateState
    data class Failed(val reason: Failure) : UpdateState
}

sealed interface Releases {
    data class Fetched(val releases: List<UpdateCheck.Release>) : Releases
    data class Error(val reason: Failure) : Releases
}

/** The network and the system, behind the flow below. */
interface UpdateBackend {
    suspend fun releases(): Releases
    fun canInstall(): Boolean

    /** Downloads, verifies and hands [latest] to Android, reporting each state. */
    suspend fun install(latest: UpdateCheck.Latest, report: (UpdateState) -> Unit)
}

/**
 * The update check and install, each only on the owner's tap (see adr/0013-update-by-hand.md):
 * nothing runs by itself and nothing runs once the settings screen is gone.
 */
class Updater(
    context: Context,
    private val installed: String,
    private val backend: UpdateBackend,
    private val scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    private var latest: UpdateCheck.Latest? = null
    private var job: Job? = null

    fun check() = run {
        _state.value = UpdateState.Checking
        _state.value = when (val result = backend.releases()) {
            is Releases.Error -> UpdateState.Failed(result.reason)
            is Releases.Fetched -> {
                latest = UpdateCheck.latest(result.releases)?.takeIf { UpdateCheck.isNewer(it.version, installed) }
                latest?.let { UpdateState.Available(it.version) } ?: UpdateState.UpToDate
            }
        }
    }

    /**
     * Installs the version the last check found. Without Android's "install unknown apps"
     * permission it asks for it first and goes on when the owner is back ([resume]).
     */
    fun install() {
        val target = latest ?: return check()
        if (!backend.canInstall()) {
            remember(target)
            _state.value = UpdateState.NeedsPermission
            return
        }
        forget()
        run { backend.install(target) { _state.value = it } }
    }

    /** After a failure: the same step again. */
    fun retry() {
        val reason = (_state.value as? UpdateState.Failed)?.reason
        if (reason == Failure.Offline || reason == Failure.RateLimited) check() else install()
    }

    /**
     * Back on the screen: go on with the install the owner asked for, if the permission is
     * there now. Granting it can restart the app, so the request is kept for a few minutes.
     */
    fun resume() {
        val version = prefs.getString(KEY_VERSION, null) ?: return
        if (now() - prefs.getLong(KEY_ASKED, 0) !in 0..PERMISSION_WAIT_MS) return forget()
        val target = UpdateCheck.Latest(version, prefs.getString(KEY_APK, null), prefs.getString(KEY_CHECKSUM, null))
        if (!UpdateCheck.isNewer(version, installed)) return forget()
        latest = target
        if (backend.canInstall()) install() else _state.value = UpdateState.NeedsPermission
    }

    /** Android's answer to an install it did not finish. */
    fun installFailed(reason: Failure) {
        _state.value = UpdateState.Failed(reason)
    }

    private fun run(block: suspend () -> Unit) {
        if (job?.isActive == true) return
        job = scope.launch { block() }
    }

    private fun remember(target: UpdateCheck.Latest) {
        prefs.edit()
            .putString(KEY_VERSION, target.version)
            .putString(KEY_APK, target.apkUrl)
            .putString(KEY_CHECKSUM, target.checksumUrl)
            .putLong(KEY_ASKED, now())
            .apply()
    }

    private fun forget() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val KEY_VERSION = "version"
        const val KEY_APK = "apk"
        const val KEY_CHECKSUM = "checksum"
        const val KEY_ASKED = "asked"
        const val PERMISSION_WAIT_MS = 10 * 60 * 1000L
    }
}
