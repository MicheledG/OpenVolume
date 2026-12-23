// SPDX-License-Identifier: GPL-3.0-or-later
// Adapted from OpenBuds (https://github.com/MicheledG/OpenBuds, settings/UpdateInstaller.kt).
package io.github.micheledg.openvolume.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.IntentCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

private const val TAG = "OpenVolume"

/** GitHub asks for a User-Agent; it names the app and nothing about the phone or the version. */
private const val USER_AGENT = "OpenVolume"

/**
 * GitHub over HTTPS and Android's PackageInstaller. The APK goes to the app's cache, is
 * checked against the release's SHA-256, must carry this app's package name and signer, and
 * is installed with a session. The first install asks for one confirmation; later ones do not,
 * because OpenVolume is then the installer of record (Android 12+).
 */
class SystemUpdates(context: Context) : UpdateBackend {
    private val app = context.applicationContext

    override suspend fun releases(): Releases = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = open(UpdateCheck.RELEASES_API)
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            when (connection.responseCode) {
                200 -> Releases.Fetched(UpdateCheck.parse(connection.inputStream.bufferedReader().use { it.readText() }))
                403, 429 -> Releases.Error(Failure.RateLimited)
                else -> Releases.Error(Failure.Offline)
            }
        } catch (e: IOException) {
            Releases.Error(Failure.Offline)
        } catch (e: JSONException) {
            Releases.Error(Failure.Offline)
        } finally {
            connection?.disconnect()
        }
    }

    override fun canInstall(): Boolean = app.packageManager.canRequestPackageInstalls()

    override suspend fun install(latest: UpdateCheck.Latest, report: (UpdateState) -> Unit) {
        val apkUrl = latest.apkUrl
        val checksumUrl = latest.checksumUrl
        if (apkUrl == null || checksumUrl == null) return report(UpdateState.Failed(Failure.Unavailable))
        val dir = File(app.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val apk = File(dir, "OpenVolume-${latest.version}.apk")
        try {
            report(UpdateState.Downloading(null))
            val expected = withContext(Dispatchers.IO) { UpdateCheck.checksum(text(checksumUrl)) }
                ?: return report(UpdateState.Failed(Failure.Unavailable))
            withContext(Dispatchers.IO) { download(apkUrl, apk) { ensureActive(); report(UpdateState.Downloading(it)) } }
            report(UpdateState.Verifying)
            val failure = withContext(Dispatchers.IO) { verify(apk, expected) }
            if (failure != null) {
                Log.w(TAG, "update ${latest.version} refused: $failure")
                apk.delete()
                return report(UpdateState.Failed(failure))
            }
            report(UpdateState.Installing)
            withContext(Dispatchers.IO) { commit(apk) }
        } catch (e: IOException) {
            Log.w(TAG, "update ${latest.version} failed", e)
            apk.delete()
            report(UpdateState.Failed(Failure.Download))
        } catch (e: SecurityException) {
            Log.w(TAG, "update ${latest.version}: install refused", e)
            report(UpdateState.Failed(Failure.Install))
        }
    }

    /** Why [apk] must not be installed, or null. */
    private fun verify(apk: File, expected: String): Failure? {
        if (sha256(apk) != expected) return Failure.Checksum
        val pm = app.packageManager
        @Suppress("DEPRECATION")
        val flags = PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
        val archive = pm.getPackageArchiveInfo(apk.path, flags)
        val installed = pm.getPackageInfo(app.packageName, flags)
        return if (isSameApp(archive, installed)) null else Failure.Mismatch
    }

    private fun commit(apk: File) {
        val installer = app.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(app.packageName)
            setSize(apk.length())
            setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val status = PendingIntent.getBroadcast(
                app,
                id,
                Intent(app, InstallStatusReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            session.commit(status.intentSender)
        }
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        setRequestProperty("User-Agent", USER_AGENT)
    }

    private fun <T> get(url: String, read: (HttpURLConnection) -> T): T {
        val connection = open(url)
        return try {
            if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode} for $url")
            read(connection)
        } finally {
            connection.disconnect()
        }
    }

    private fun text(url: String): String = get(url) { c -> c.inputStream.bufferedReader().use { it.readText() } }

    private fun download(url: String, to: File, progress: (Int?) -> Unit) = get(url) { c ->
        val total = c.contentLengthLong.takeIf { it > 0 }
        var done = 0L
        var shown: Int? = null
        c.inputStream.use { input ->
            to.outputStream().use { out ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    done += n
                    val percent = total?.let { (done * 100 / it).toInt() }
                    if (percent != shown) progress(percent)
                    shown = percent
                }
            }
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        /** The system screen with the "Allow from this source" switch for this app. */
        fun permissionIntent(context: Context): Intent =
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
    }
}

/** Same package name and the same, known, signing certificates. */
internal fun isSameApp(archive: PackageInfo?, installed: PackageInfo): Boolean {
    if (archive == null || archive.packageName != installed.packageName) return false
    val signers = signers(installed)
    return signers.isNotEmpty() && signers(archive) == signers
}

private fun signers(info: PackageInfo): Set<String> {
    @Suppress("DEPRECATION")
    val certificates = info.signingInfo?.apkContentsSigners ?: info.signatures
    return certificates.orEmpty().map { it.toCharsString() }.toSet()
}

/** Android's answer to the install session: a confirmation to show, or why it did not happen. */
class InstallStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java) ?: return
                try {
                    context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (e: RuntimeException) {
                    Log.w(TAG, "could not show the install confirmation", e)
                    failure.value = Failure.Install
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Log.i(TAG, "update installed")
            else -> {
                Log.w(TAG, "update not installed: status $status ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
                failure.value = if (status == PackageInstaller.STATUS_FAILURE_ABORTED) Failure.Cancelled else Failure.Install
            }
        }
    }

    companion object {
        /** The last failure Android reported, until the screen has taken it. */
        val failure = MutableStateFlow<Failure?>(null)
    }
}
