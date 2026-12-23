package com.example.core.update

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Where Futurity updates come from: this repo's own GitHub Releases.
 *
 * The release workflow publishes the signed APK twice on every release, once as
 * Futurity-<version>.apk and once under the fixed name Futurity-latest.apk. The fixed name is
 * what the app downloads, so the download URL never changes from one release to the next.
 */
object GitHubReleaseSource {
    const val OWNER = "abdullah4xx"
    const val REPO = "futurity"
    const val LATEST_API = "https://api.github.com/repos/$OWNER/$REPO/releases/latest"
    /** The website's download: the universal APK, the same name on every release. */
    const val FIXED_ASSET_NAME = "Futurity-latest.apk"
    const val FIXED_ASSET_URL =
        "https://github.com/$OWNER/$REPO/releases/latest/download/$FIXED_ASSET_NAME"

    /**
     * What the app updates itself with: the arm64 build, which is the phone's own CPU and a much
     * smaller file than the universal one. A release that lacks it falls back to the universal APK.
     */
    const val UPDATE_ASSET_NAME = "Futurity-update.apk"
    const val UPDATE_ASSET_URL =
        "https://github.com/$OWNER/$REPO/releases/latest/download/$UPDATE_ASSET_NAME"

    /** Reads releases/latest. Returns null when the repo has no release yet. */
    fun fetch(userAgent: String): AppReleaseInfo? {
        val conn = URL(LATEST_API).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", userAgent)
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) return null
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return parse(body)
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Turns a releases/latest body into the release the app offers.
     *
     * The version is the tag without its leading v. The APK is the fixed-name asset when the
     * release carries it, otherwise the first APK asset, so an older release still updates.
     */
    fun parse(rawJson: String): AppReleaseInfo? {
        val obj = JSONObject(rawJson)
        val tag = obj.optString("tag_name", "").trim().removePrefix("v").removePrefix("V")
        if (tag.isBlank()) return null

        val htmlUrl = obj.optString("html_url", "")
        var download = ""
        var size = 0L
        val assets = obj.optJSONArray("assets")
        if (assets != null && assets.length() > 0) {
            var update: JSONObject? = null
            var fixed: JSONObject? = null
            var firstApk: JSONObject? = null
            for (i in 0 until assets.length()) {
                val item = assets.getJSONObject(i)
                val name = item.optString("name", "")
                if (name.equals(UPDATE_ASSET_NAME, ignoreCase = true)) update = item
                if (name.equals(FIXED_ASSET_NAME, ignoreCase = true)) fixed = item
                if (firstApk == null && name.endsWith(".apk", ignoreCase = true)) firstApk = item
            }
            // The fixed names are the whole point: the same URL on every release. The update asset
            // is the arm64 build and wins, because it is the smaller download on his phone; a
            // release without it still updates from the universal APK.
            when {
                update != null -> {
                    download = UPDATE_ASSET_URL
                    size = update.optLong("size", 0L)
                }
                fixed != null -> {
                    download = FIXED_ASSET_URL
                    size = fixed.optLong("size", 0L)
                }
                firstApk != null -> {
                    download = firstApk.optString("browser_download_url", "")
                    size = firstApk.optLong("size", 0L)
                }
            }
        }
        if (download.isBlank()) download = FIXED_ASSET_URL

        val notes = splitNotes(obj.optString("body", ""))
        return AppReleaseInfo(
            versionCode = 0,
            versionName = tag,
            downloadUrl = download,
            releasePageUrl = htmlUrl.ifBlank { download },
            releaseNotesEn = notes.first,
            releaseNotesAr = notes.second,
            fileSizeBytes = size
        )
    }

    /**
     * Release notes are written in English and then Arabic under a "## Arabic" heading. The app
     * shows the half that matches its language, and the whole text when there is only one.
     */
    internal fun splitNotes(body: String): Pair<String, String> {
        if (body.isBlank()) return "" to ""
        val marker = Regex("(?im)^\\s*#{0,3}\\s*(arabic|العربية)\\s*$")
        val match = marker.find(body) ?: return body.trim() to ""
        val english = body.substring(0, match.range.first).trim()
        val arabic = body.substring(match.range.last + 1).trim()
        if (arabic.isBlank()) return english to ""
        return english to arabic
    }
}
