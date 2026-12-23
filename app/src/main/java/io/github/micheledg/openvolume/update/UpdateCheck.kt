// SPDX-License-Identifier: GPL-3.0-or-later
// Adapted from OpenBuds (https://github.com/MicheledG/OpenBuds, model/UpdateCheck.kt).
package io.github.micheledg.openvolume.update

import org.json.JSONArray

/**
 * Which release is the newest, from the project's GitHub releases. Releases are tagged
 * android-vX.Y.Z; drafts and prereleases are ignored. Pure: the caller fetches the JSON.
 * See adr/0013-update-by-hand.md.
 */
object UpdateCheck {
    const val RELEASES_API = "https://api.github.com/repos/MicheledG/OpenVolume/releases?per_page=30"
    private const val TAG_PREFIX = "android-v"

    data class Asset(val name: String, val url: String)

    data class Release(
        val tag: String,
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        val assets: List<Asset> = emptyList(),
    )

    /** The newest release. Without the APK or its ".sha256" asset it cannot be installed. */
    data class Latest(val version: String, val apkUrl: String?, val checksumUrl: String?)

    fun parse(json: String): List<Release> {
        val array = JSONArray(json)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            val assets = o.optJSONArray("assets")
            Release(
                tag = o.optString("tag_name"),
                draft = o.optBoolean("draft"),
                prerelease = o.optBoolean("prerelease"),
                assets = (0 until (assets?.length() ?: 0)).map { j ->
                    val a = assets!!.getJSONObject(j)
                    Asset(a.optString("name"), a.optString("browser_download_url"))
                },
            )
        }
    }

    /** The version in a release tag ("android-v0.6.1" → "0.6.1"), or null. */
    fun version(tag: String): String? =
        tag.takeIf { it.startsWith(TAG_PREFIX) }?.removePrefix(TAG_PREFIX)?.takeIf { components(it) != null }

    fun latest(releases: List<Release>): Latest? {
        val release = releases
            .filter { !it.draft && !it.prerelease && version(it.tag) != null }
            .maxWithOrNull { a, b -> compare(version(a.tag)!!, version(b.tag)!!) } ?: return null
        val version = version(release.tag)!!
        fun url(name: String) = release.assets.firstOrNull { it.name == name && it.url.startsWith("https://") }?.url
        val apk = "OpenVolume-$version.apk"
        return Latest(version, url(apk), url("$apk.sha256"))
    }

    /** The SHA-256 in a `sha256sum` line ("<64 hex>  name"), lower case, or null. */
    fun checksum(text: String): String? {
        val token = text.trim().split(Regex("\\s+")).firstOrNull()?.lowercase() ?: return null
        return token.takeIf { it.length == 64 && it.all { c -> c in '0'..'9' || c in 'a'..'f' } }
    }

    /** Whether [candidate] is newer than [current], numerically per component. */
    fun isNewer(candidate: String, current: String): Boolean =
        components(candidate) != null && components(current) != null && compare(candidate, current) > 0

    private fun compare(a: String, b: String): Int {
        val x = components(a) ?: return 0
        val y = components(b) ?: return 0
        for (i in 0 until maxOf(x.size, y.size)) {
            val c = (x.getOrNull(i) ?: 0).compareTo(y.getOrNull(i) ?: 0)
            if (c != 0) return c
        }
        return 0
    }

    private fun components(version: String): List<Int>? {
        val parts = version.split(".").map { it.toIntOrNull() }
        return if (parts.any { it == null }) null else parts.map { it!! }
    }
}
