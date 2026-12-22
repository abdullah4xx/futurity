package com.example.core.update

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import com.example.core.localization.AppLanguage
import com.example.core.localization.stringsFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import kotlin.math.max

data class AppReleaseInfo(
    val versionCode: Int,
    val versionName: String,
    val downloadUrl: String,
    val releasePageUrl: String = "",
    val releaseNotesEn: String = "",
    val releaseNotesAr: String = "",
    val fileSizeBytes: Long = 0L,
    val expectedSha256: String? = null
) {
    fun localizedNotes(language: AppLanguage): String = when {
        language == AppLanguage.AR && releaseNotesAr.isNotBlank() -> releaseNotesAr
        releaseNotesEn.isNotBlank() -> releaseNotesEn
        else -> releaseNotesAr
    }
}

enum class UpdateErrorReason {
    NO_SERVER_URL,
    INVALID_URL,
    NETWORK_ERROR,
    INVALID_RESPONSE,
    DOWNLOAD_FAILED,
    CHECKSUM_MISMATCH
}

sealed class AppUpdateStatus {
    data object Idle : AppUpdateStatus()
    data object Checking : AppUpdateStatus()
    data class UpToDate(val checkedAtMillis: Long) : AppUpdateStatus()
    data class UpdateAvailable(
        val release: AppReleaseInfo,
        val checkedAtMillis: Long
    ) : AppUpdateStatus()

    data class Downloading(
        val release: AppReleaseInfo,
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val progress: Float?,
        val speedBytesPerSec: Long
    ) : AppUpdateStatus()

    data class Downloaded(
        val release: AppReleaseInfo,
        val localFilePath: String,
        val fileSizeBytes: Long,
        val verifiedSha256: Boolean?
    ) : AppUpdateStatus()

    data class Error(
        val reason: UpdateErrorReason,
        val detail: String? = null
    ) : AppUpdateStatus()
}

class AppUpdateManager(private val application: Application) {

    private val _status = MutableStateFlow<AppUpdateStatus>(AppUpdateStatus.Idle)
    val status: StateFlow<AppUpdateStatus> = _status.asStateFlow()

    val currentVersionName: String
        get() = BuildConfig.VERSION_NAME

    val currentVersionCode: Int
        get() = BuildConfig.VERSION_CODE

    private var downloadJob: Job? = null

    suspend fun checkForUpdates(
        serverUrl: String,
        serverPassword: String,
        language: AppLanguage,
        notificationsEnabled: Boolean
    ): Long? {
        val trimmedUrl = serverUrl.trim()
        if (trimmedUrl.isBlank()) {
            _status.value = AppUpdateStatus.Error(UpdateErrorReason.NO_SERVER_URL)
            return null
        }
        if (!trimmedUrl.startsWith("https://", ignoreCase = true) &&
            !trimmedUrl.startsWith("http://", ignoreCase = true)
        ) {
            _status.value = AppUpdateStatus.Error(UpdateErrorReason.INVALID_URL)
            return null
        }

        _status.value = AppUpdateStatus.Checking

        return try {
            val release = withContext(Dispatchers.IO) {
                fetchRemoteRelease(trimmedUrl, serverPassword)
            }
            val now = System.currentTimeMillis()
            if (release == null) {
                _status.value = AppUpdateStatus.Error(UpdateErrorReason.INVALID_RESPONSE)
                now
            } else if (isNewerRelease(release)) {
                _status.value = AppUpdateStatus.UpdateAvailable(release, now)
                if (notificationsEnabled) {
                    postUpdateAvailableNotification(release, language)
                }
                now
            } else {
                _status.value = AppUpdateStatus.UpToDate(now)
                now
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            _status.value = AppUpdateStatus.Error(
                reason = UpdateErrorReason.NETWORK_ERROR,
                detail = e.localizedMessage
            )
            null
        }
    }

    suspend fun downloadUpdate(
        release: AppReleaseInfo,
        serverUrl: String,
        serverPassword: String,
        language: AppLanguage,
        notificationsEnabled: Boolean
    ) {
        val targetUrl = release.downloadUrl.trim()
        if (targetUrl.isBlank() ||
            (!targetUrl.startsWith("https://", ignoreCase = true) &&
                !targetUrl.startsWith("http://", ignoreCase = true))
        ) {
            _status.value = AppUpdateStatus.Error(UpdateErrorReason.INVALID_URL)
            return
        }

        val updatesDir = File(application.filesDir, "updates").apply { mkdirs() }
        val safeVersion = release.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val partFile = File(updatesDir, "FutureMe-$safeVersion.pkg.part")
        val finalFile = File(updatesDir, "FutureMe-$safeVersion.pkg")
        if (partFile.exists()) partFile.delete()

        downloadJob = currentCoroutineContext()[Job]
        _status.value = AppUpdateStatus.Downloading(
            release = release,
            bytesDownloaded = 0L,
            totalBytes = release.fileSizeBytes,
            progress = if (release.fileSizeBytes > 0L) 0f else null,
            speedBytesPerSec = 0L
        )

        if (notificationsEnabled) {
            postDownloadProgressNotification(
                release = release,
                percent = if (release.fileSizeBytes > 0L) 0 else -1,
                language = language
            )
        }

        try {
            val result = withContext(Dispatchers.IO) {
                streamDownloadToFile(
                    downloadUrl = targetUrl,
                    serverUrl = serverUrl.trim(),
                    serverPassword = serverPassword,
                    partFile = partFile,
                    finalFile = finalFile,
                    fallbackTotalBytes = release.fileSizeBytes,
                    expectedSha256 = release.expectedSha256
                ) { downloaded, total, speed ->
                    val progress = if (total > 0L) {
                        (downloaded.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
                    } else null
                    _status.value = AppUpdateStatus.Downloading(
                        release = release,
                        bytesDownloaded = downloaded,
                        totalBytes = total,
                        progress = progress,
                        speedBytesPerSec = speed
                    )
                    if (notificationsEnabled) {
                        val pct = progress?.let { (it * 100).toInt().coerceIn(0, 100) } ?: -1
                        postDownloadProgressNotification(release, pct, language)
                    }
                }
            }

            if (result.verifiedSha256 == false) {
                finalFile.delete()
                cancelProgressNotification()
                _status.value = AppUpdateStatus.Error(UpdateErrorReason.CHECKSUM_MISMATCH)
                return
            }

            _status.value = AppUpdateStatus.Downloaded(
                release = release,
                localFilePath = finalFile.absolutePath,
                fileSizeBytes = result.totalBytesWritten,
                verifiedSha256 = result.verifiedSha256
            )
            if (notificationsEnabled) {
                postDownloadCompleteNotification(release, language)
            }
        } catch (ce: CancellationException) {
            partFile.delete()
            cancelProgressNotification()
            _status.value = AppUpdateStatus.UpdateAvailable(release, System.currentTimeMillis())
            throw ce
        } catch (e: Exception) {
            partFile.delete()
            cancelProgressNotification()
            _status.value = AppUpdateStatus.Error(
                reason = UpdateErrorReason.DOWNLOAD_FAILED,
                detail = e.localizedMessage
            )
        } finally {
            downloadJob = null
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        cancelProgressNotification()
    }

    fun openReleasePage(context: Context, release: AppReleaseInfo): Boolean {
        val target = release.releasePageUrl.ifBlank { release.downloadUrl }.trim()
        if (target.isBlank()) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun postUpdateAvailableNotification(release: AppReleaseInfo, language: AppLanguage) {
        if (!canPostNotifications()) return
        ensureChannel(language)
        val strings = stringsFor(language)
        val notif = NotificationCompat.Builder(application, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(strings.updateNotifAvailableTitle)
            .setContentText(strings.updateNotifAvailableBody(release.versionName))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(createLaunchPendingIntent())
            .build()
        notificationManager()?.notify(NOTIF_ID_AVAILABLE, notif)
    }

    private fun postDownloadProgressNotification(
        release: AppReleaseInfo,
        percent: Int,
        language: AppLanguage
    ) {
        if (!canPostNotifications()) return
        ensureChannel(language)
        val strings = stringsFor(language)
        val indeterminate = percent < 0
        val builder = NotificationCompat.Builder(application, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(strings.updateNotifDownloadingTitle(release.versionName))
            .setContentText(if (indeterminate) strings.updateCheckingShort else "$percent%")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, percent.coerceIn(0, 100), indeterminate)
            .setContentIntent(createLaunchPendingIntent())
        notificationManager()?.notify(NOTIF_ID_PROGRESS, builder.build())
    }

    private fun postDownloadCompleteNotification(release: AppReleaseInfo, language: AppLanguage) {
        cancelProgressNotification()
        if (!canPostNotifications()) return
        ensureChannel(language)
        val strings = stringsFor(language)
        val notif = NotificationCompat.Builder(application, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(strings.updateNotifReadyTitle)
            .setContentText(strings.updateNotifReadyBody(release.versionName))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(createLaunchPendingIntent())
            .build()
        notificationManager()?.notify(NOTIF_ID_AVAILABLE, notif)
    }

    private fun cancelProgressNotification() {
        notificationManager()?.cancel(NOTIF_ID_PROGRESS)
    }

    private fun canPostNotifications(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                application,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun ensureChannel(language: AppLanguage) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val strings = stringsFor(language)
            val manager = notificationManager() ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    strings.updateNotifChannelName,
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = strings.updateNotifChannelDesc
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun createLaunchPendingIntent(): PendingIntent {
        val intent = Intent(application, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(application, 0, intent, flags)
    }

    private fun notificationManager(): NotificationManager? =
        application.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    private fun isNewerRelease(release: AppReleaseInfo): Boolean {
        if (release.versionCode > currentVersionCode) return true
        return compareSemVer(release.versionName, currentVersionName) > 0
    }

    private fun fetchRemoteRelease(serverUrl: String, serverPassword: String): AppReleaseInfo? {
        val candidates = buildManifestCandidates(serverUrl)
        var lastException: Exception? = null
        for (candidate in candidates) {
            try {
                val body = httpGetString(candidate, serverPassword)
                val parsed = parseReleaseJson(body, serverUrl)
                if (parsed != null) return parsed
            } catch (e: Exception) {
                lastException = e
            }
        }
        if (lastException != null) throw lastException
        return null
    }

    private fun buildManifestCandidates(serverUrl: String): List<String> {
        val clean = serverUrl.trimEnd('/')
        return if (clean.endsWith(".json", ignoreCase = true) ||
            clean.contains("api.github.com", ignoreCase = true) ||
            clean.contains("/app-update", ignoreCase = true) ||
            clean.contains("/version", ignoreCase = true)
        ) {
            listOf(clean)
        } else {
            listOf(
                "$clean/app-update.json",
                "$clean/version.json",
                "$clean/api/app-update"
            )
        }
    }

    private fun httpGetString(urlString: String, serverPassword: String): String {
        val conn = openConnectionWithRedirects(urlString, urlString, serverPassword, accept = "application/json")
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private data class StreamDownloadResult(
        val totalBytesWritten: Long,
        val verifiedSha256: Boolean?
    )

    private suspend fun streamDownloadToFile(
        downloadUrl: String,
        serverUrl: String,
        serverPassword: String,
        partFile: File,
        finalFile: File,
        fallbackTotalBytes: Long,
        expectedSha256: String?,
        onProgress: (downloaded: Long, total: Long, speedBytesPerSec: Long) -> Unit
    ): StreamDownloadResult {
        val conn = openConnectionWithRedirects(downloadUrl, serverUrl, serverPassword, accept = "*/*")
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            val headerLength = conn.contentLengthLong
            val totalBytes = if (headerLength > 0L) headerLength else fallbackTotalBytes
            val digest = if (!expectedSha256.isNullOrBlank()) MessageDigest.getInstance("SHA-256") else null

            var downloaded = 0L
            var lastEmitTime = System.currentTimeMillis()
            var windowBytes = 0L
            var currentSpeed = 0L

            conn.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(8 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        digest?.update(buffer, 0, read)
                        downloaded += read
                        windowBytes += read

                        val now = System.currentTimeMillis()
                        val elapsedMs = now - lastEmitTime
                        if (elapsedMs >= 250L) {
                            currentSpeed = (windowBytes * 1000L) / max(1L, elapsedMs)
                            onProgress(downloaded, totalBytes, currentSpeed)
                            lastEmitTime = now
                            windowBytes = 0L
                        }
                    }
                    output.flush()
                }
            }

            if (finalFile.exists()) finalFile.delete()
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }

            val shaOk = digest?.let { md ->
                val actualHex = md.digest().joinToString("") { "%02x".format(it) }
                actualHex.equals(expectedSha256!!.trim(), ignoreCase = true)
            }

            val effectiveTotal = if (totalBytes > 0L) totalBytes else downloaded
            onProgress(downloaded, effectiveTotal, currentSpeed)
            return StreamDownloadResult(
                totalBytesWritten = downloaded,
                verifiedSha256 = shaOk
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun openConnectionWithRedirects(
        targetUrl: String,
        trustedServerUrl: String,
        serverPassword: String,
        accept: String
    ): HttpURLConnection {
        var currentUrl = targetUrl
        val trustedHost = runCatching { URI(trustedServerUrl).host }.getOrNull()
        repeat(4) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 20_000
                instanceFollowRedirects = false
                setRequestProperty("Accept", accept)
                val targetHost = runCatching { URI(currentUrl).host }.getOrNull()
                if (serverPassword.isNotBlank() && trustedHost != null && trustedHost == targetHost) {
                    setRequestProperty("Authorization", "Bearer $serverPassword")
                }
            }
            val status = conn.responseCode
            if (status == HttpURLConnection.HTTP_MOVED_TEMP ||
                status == HttpURLConnection.HTTP_MOVED_PERM ||
                status == HttpURLConnection.HTTP_SEE_OTHER ||
                status == 307 ||
                status == 308
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) throw IllegalStateException("Redirect missing Location")
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    companion object {
        private const val CHANNEL_ID = "futureme_updates"
        private const val NOTIF_ID_AVAILABLE = 4101
        private const val NOTIF_ID_PROGRESS = 4102

        internal fun parseReleaseJson(rawJson: String, baseServerUrl: String): AppReleaseInfo? {
            val obj = JSONObject(rawJson)

            // Format A: GitHub Releases API response
            if (obj.has("tag_name")) {
                val tag = obj.optString("tag_name", "").trim().removePrefix("v").removePrefix("V")
                if (tag.isBlank()) return null
                val assets = obj.optJSONArray("assets")
                var assetDownload = ""
                var assetSize = 0L
                if (assets != null && assets.length() > 0) {
                    var chosen = assets.getJSONObject(0)
                    for (i in 0 until assets.length()) {
                        val item = assets.getJSONObject(i)
                        val name = item.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            chosen = item
                            break
                        }
                    }
                    assetDownload = chosen.optString("browser_download_url", "")
                    assetSize = chosen.optLong("size", 0L)
                }
                val htmlUrl = obj.optString("html_url", "")
                val body = obj.optString("body", "")
                return AppReleaseInfo(
                    versionCode = obj.optInt("versionCode", 0),
                    versionName = tag,
                    downloadUrl = assetDownload.ifBlank { htmlUrl },
                    releasePageUrl = htmlUrl.ifBlank { assetDownload },
                    releaseNotesEn = body,
                    releaseNotesAr = body,
                    fileSizeBytes = assetSize
                )
            }

            // Format B: Standard FutureMe update manifest JSON
            val versionName = obj.optString("versionName", obj.optString("version", "")).trim()
            val versionCode = obj.optInt("versionCode", 0)
            if (versionName.isBlank() && versionCode <= 0) return null

            val rawDownload = obj.optString("downloadUrl", obj.optString("url", "")).trim()
            val resolvedDownload = resolveRelativeUrl(baseServerUrl, rawDownload)
            val rawPage = obj.optString("releasePageUrl", obj.optString("pageUrl", "")).trim()
            val resolvedPage = resolveRelativeUrl(baseServerUrl, rawPage.ifBlank { resolvedDownload })

            return AppReleaseInfo(
                versionCode = versionCode,
                versionName = versionName.ifBlank { versionCode.toString() },
                downloadUrl = resolvedDownload,
                releasePageUrl = resolvedPage,
                releaseNotesEn = obj.optString("releaseNotes", obj.optString("notes", "")),
                releaseNotesAr = obj.optString("releaseNotesAr", obj.optString("notesAr", "")),
                fileSizeBytes = obj.optLong("fileSizeBytes", obj.optLong("sizeBytes", 0L)),
                expectedSha256 = obj.optString("sha256", "").takeIf { it.isNotBlank() }
            )
        }

        private fun resolveRelativeUrl(baseUrl: String, pathOrUrl: String): String {
            if (pathOrUrl.isBlank()) return ""
            if (pathOrUrl.startsWith("http://", ignoreCase = true) ||
                pathOrUrl.startsWith("https://", ignoreCase = true)
            ) {
                return pathOrUrl
            }
            return runCatching { URL(URL(baseUrl), pathOrUrl).toString() }.getOrDefault(pathOrUrl)
        }

        internal fun compareSemVer(remote: String, current: String): Int {
            val rParts = remote.trim().removePrefix("v").removePrefix("V")
                .split('.', '-', '_').mapNotNull { it.toIntOrNull() }
            val cParts = current.trim().removePrefix("v").removePrefix("V")
                .split('.', '-', '_').mapNotNull { it.toIntOrNull() }
            val count = max(rParts.size, cParts.size)
            for (i in 0 until count) {
                val r = rParts.getOrElse(i) { 0 }
                val c = cParts.getOrElse(i) { 0 }
                if (r != c) return r.compareTo(c)
            }
            return 0
        }

        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 KB"
            val kb = bytes / 1024.0
            val mb = kb / 1024.0
            return when {
                mb >= 1.0 -> String.format("%.1f MB", mb)
                else -> "${kb.toInt().coerceAtLeast(1)} KB"
            }
        }
    }
}
