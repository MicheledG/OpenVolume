// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.micheledg.openvolume.update

import android.content.pm.PackageInfo
import android.content.pm.Signature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UpdateCheckTest {
    private val base = "https://github.com/MicheledG/OpenVolume/releases/download"

    private val json = """
        [
          {"tag_name": "android-v0.9.0", "draft": true, "assets": []},
          {"tag_name": "android-v0.8.0", "prerelease": true, "assets": []},
          {"tag_name": "android-v0.6.10", "assets": [
             {"name": "OpenVolume-0.6.10.apk.sha256", "browser_download_url": "$base/android-v0.6.10/OpenVolume-0.6.10.apk.sha256"},
             {"name": "OpenVolume-0.6.10.apk", "browser_download_url": "$base/android-v0.6.10/OpenVolume-0.6.10.apk"}
          ]},
          {"tag_name": "android-v0.6.9", "assets": []},
          {"tag_name": "other-v1.0.0", "assets": []}
        ]
    """

    @Test
    fun picksTheNewestPublishedReleaseWithItsApkAndChecksum() {
        val latest = UpdateCheck.latest(UpdateCheck.parse(json))!!
        assertEquals("0.6.10", latest.version)
        assertEquals("$base/android-v0.6.10/OpenVolume-0.6.10.apk", latest.apkUrl)
        assertEquals("$base/android-v0.6.10/OpenVolume-0.6.10.apk.sha256", latest.checksumUrl)
    }

    @Test
    fun onlyTheNamedApkOverHttpsCounts() {
        val assets = listOf(
            UpdateCheck.Asset("other.apk", "https://x/other.apk"),
            UpdateCheck.Asset("OpenVolume-1.0.0.apk", "http://x/OpenVolume-1.0.0.apk"),
        )
        val latest = UpdateCheck.latest(listOf(UpdateCheck.Release("android-v1.0.0", assets = assets)))!!
        assertNull(latest.apkUrl)
        assertNull(latest.checksumUrl)
        assertNull(UpdateCheck.latest(listOf(UpdateCheck.Release("android-vX"))))
    }

    @Test
    fun comparesVersionsNumerically() {
        assertTrue(UpdateCheck.isNewer("0.6.10", "0.6.9"))
        assertTrue(UpdateCheck.isNewer("0.7", "0.6.1"))
        assertFalse(UpdateCheck.isNewer("0.6.1", "0.6.1"))
        assertFalse(UpdateCheck.isNewer("0.6.0", "0.6.1"))
        assertFalse(UpdateCheck.isNewer("0.7.0", "dev"))
    }

    @Test
    fun readsTheShaLine() {
        val hex = "d62edc7eae6551fa0fb6316f0569a44026947e9d95ae58fdfc9122af1cccda14"
        assertEquals(hex, UpdateCheck.checksum("$hex  OpenVolume-0.6.0.apk\n"))
        assertEquals(hex, UpdateCheck.checksum(hex.uppercase()))
        assertNull(UpdateCheck.checksum("not a checksum"))
        assertNull(UpdateCheck.checksum(""))
    }

    @Suppress("DEPRECATION")
    private fun info(name: String, vararg certificates: String) = PackageInfo().apply {
        packageName = name
        signatures = certificates.map { Signature(it) }.toTypedArray()
    }

    @Test
    fun onlyTheSamePackageWithTheSameSignerIsInstalled() {
        val installed = info("a.b", "0a")
        assertTrue(isSameApp(info("a.b", "0a"), installed))
        assertFalse(isSameApp(info("a.b", "0b"), installed))
        assertFalse(isSameApp(info("a.c", "0a"), installed))
        assertFalse(isSameApp(info("a.b"), installed))
        assertFalse(isSameApp(null, installed))
        // Unknown on both sides is not a match.
        assertFalse(isSameApp(info("a.b"), info("a.b")))
    }
}
