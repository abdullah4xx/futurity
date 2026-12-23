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
    fun fetch(userAgent: String, installedVersionCode: Int): AppReleaseInfo? {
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
            return parse(body, installedVersionCode)
        } finally {
            conn.disconnect()
        }
    }

    /**
     * How many versionCode steps the app will skip before it insists on the full APK.
     *
     * One step is the normal case: the release right after the installed one, whose migrations
     * are the ones this build was written to follow. More than one step means a release in
     * between was never installed, and a data migration it carried could be skipped, so the app
     * takes the full APK instead of the small one. Conservative on purpose: the cost of the full
     * APK is a few megabytes, the cost of skipping a migration is his letters.
     */
    const val MAX_UPDATE_STEPS = 1

    /**
     * Turns a releases/latest body into the release the app offers.
     *
     * The version is the tag without its leading v. Which APK it offers depends on the jump:
     * the small arm64 update asset for the next release, the full universal one when the app
     * would be skipping releases or when the release declares a data migration. A release that
     * lacks the chosen asset falls back to whatever it does carry, so an older release still
     * updates.
     */
    fun parse(rawJson: String, installedVersionCode: Int = 0): AppReleaseInfo? {
        val obj = JSONObject(rawJson)
        val tag = obj.optString("tag_name", "").trim().removePrefix("v").removePrefix("V")
        if (tag.isBlank()) return null

        val htmlUrl = obj.optString("html_url", "")
        val body = obj.optString("body", "")
        // The release workflow writes "Version <name> (versionCode <n>)" into every release, which
        // is where the available versionCode comes from: the GitHub API has no such field.
        val availableCode = Regex("versionCode\\s+(\\d+)").find(body)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val declaresMigration = Regex("(?im)^\\s*data migration:\\s*yes").containsMatchIn(body)
        val steps = if (availableCode > 0 && installedVersionCode > 0) {
            availableCode - installedVersionCode
        } else {
            // Nothing to compare against: treat it as a jump and hand over the full APK.
            Int.MAX_VALUE
        }
        val wantsFull = declaresMigration || steps > MAX_UPDATE_STEPS

        var download = ""
        var size = 0L
        val assets = obj.optJSONArray("assets")
        if (assets != null && assets.length() > 0) {
            var update: JSONObject? = null
            var fixed: JSONObject? = null
            var versioned: JSONObject? = null
            var firstApk: JSONObject? = null
            val versionedName = "Futurity-$tag.apk"
            for (i in 0 until assets.length()) {
                val item = assets.getJSONObject(i)
                val name = item.optString("name", "")
                if (name.equals(UPDATE_ASSET_NAME, ignoreCase = true)) update = item
                if (name.equals(FIXED_ASSET_NAME, ignoreCase = true)) fixed = item
                if (name.equals(versionedName, ignoreCase = true)) versioned = item
                if (firstApk == null && name.endsWith(".apk", ignoreCase = true)) firstApk = item
            }
            // A large jump takes the full APK: the version-stamped universal asset, which is the
            // same file as the fixed name but pinned to this release. The small update asset is
            // for the release that follows the installed one.
            val full = versioned ?: fixed
            when {
                wantsFull && full != null -> {
                    download = full.optString("browser_download_url", "").ifBlank { FIXED_ASSET_URL }
                    size = full.optLong("size", 0L)
                }
                update != null -> {
                    download = UPDATE_ASSET_URL
                    size = update.optLong("size", 0L)
                }
                full != null -> {
                    download = full.optString("browser_download_url", "").ifBlank { FIXED_ASSET_URL }
                    size = full.optLong("size", 0L)
                }
                firstApk != null -> {
                    download = firstApk.optString("browser_download_url", "")
                    size = firstApk.optLong("size", 0L)
                }
            }
        }
        if (download.isBlank()) download = FIXED_ASSET_URL

        val notes = splitNotes(body)
        return AppReleaseInfo(
            versionCode = availableCode,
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
        // "Data migration: yes|no" is the updater's contract with the release, not something to
        // read in the app.
        val readable = body.lineSequence()
            .filterNot { it.trim().lowercase().startsWith("data migration:") }
            .joinToString("\n")
            .trim()
        if (readable.isBlank()) return "" to ""
        val marker = Regex("(?im)^\\s*#{0,3}\\s*(arabic|العربية)\\s*$")
        val match = marker.find(readable) ?: return readable to ""
        val english = readable.substring(0, match.range.first).trim()
        val arabic = readable.substring(match.range.last + 1).trim()
        if (arabic.isBlank()) return english to ""
        return english to arabic
    }
}
