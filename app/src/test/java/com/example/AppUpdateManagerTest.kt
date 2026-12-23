package com.example

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.core.localization.AppLanguage
import com.example.core.localization.ArabicStrings
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.core.update.AppReleaseInfo
import com.example.core.update.AppUpdateManager
import com.example.core.update.AppUpdateStatus
import com.example.core.update.GitHubReleaseSource
import com.example.core.update.UpdateErrorReason
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.FutureMeTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.net.ServerSocket
import java.security.MessageDigest
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppUpdateManagerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `parses standard and github release json and compares semantic versions`() {
        val standardJson = """
            {
              "versionCode": 4,
              "versionName": "1.2.0",
              "downloadUrl": "/releases/futureme-1.2.0.apk",
              "releaseNotes": "Faster vault reveal",
              "releaseNotesAr": "فتح أسرع للخزنة",
              "fileSizeBytes": 2048000
            }
        """.trimIndent()
        val parsed = AppUpdateManager.parseReleaseJson(standardJson, "https://updates.example.com")
        assertNotNull(parsed)
        assertEquals(4, parsed!!.versionCode)
        assertEquals("1.2.0", parsed.versionName)
        assertEquals("https://updates.example.com/releases/futureme-1.2.0.apk", parsed.downloadUrl)
        assertEquals("فتح أسرع للخزنة", parsed.localizedNotes(AppLanguage.AR))

        val githubJson = """
            {
              "tag_name": "v2.0.1",
              "html_url": "https://github.com/org/app/releases/tag/v2.0.1",
              "body": "Major release",
              "assets": [
                {
                  "name": "FutureMe-v2.0.1.apk",
                  "browser_download_url": "https://github.com/org/app/releases/download/v2.0.1/FutureMe-v2.0.1.apk",
                  "size": 5242880
                }
              ]
            }
        """.trimIndent()
        val ghParsed = AppUpdateManager.parseReleaseJson(githubJson, "https://api.github.com/repos/org/app/releases/latest")
        assertNotNull(ghParsed)
        assertEquals("2.0.1", ghParsed!!.versionName)
        assertEquals(5242880L, ghParsed.fileSizeBytes)

        assertTrue(AppUpdateManager.compareSemVer("1.2.0", "1.0") > 0)
        assertTrue(AppUpdateManager.compareSemVer("1.10.0", "1.2.0") > 0)
        assertEquals(0, AppUpdateManager.compareSemVer("1.0.0", "1.0"))
    }

    @Test
    fun `reads the fixed latest apk and refuses a package signed with another key`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()

        val releaseJson = """
            {
              "tag_name": "v9.9.0",
              "html_url": "https://github.com/abdullah4xx/futurity/releases/tag/v9.9.0",
              "body": "What changed:\n- Updates check themselves.\n\n## Arabic\nما تغير:\n- التحديثات بقت تفحص لوحدها.\n\nPackage: com.futurity.app. Version 9.9.0 (versionCode 10).",
              "assets": [
                { "name": "Futurity-9.9.0.apk", "browser_download_url": "https://github.com/abdullah4xx/futurity/releases/download/v9.9.0/Futurity-9.9.0.apk", "size": 1000 },
                { "name": "Futurity-latest.apk", "browser_download_url": "https://github.com/abdullah4xx/futurity/releases/download/v9.9.0/Futurity-latest.apk", "size": 5242880 }
              ]
            }
        """.trimIndent()

        val release = GitHubReleaseSource.parse(releaseJson, installedVersionCode = 20)
        assertNotNull(release)
        assertEquals("9.9.0", release!!.versionName)
        // The full APK is the version-stamped universal asset, which is the same file as the
        // fixed name pinned to this release.
        assertEquals(
            "https://github.com/abdullah4xx/futurity/releases/download/v9.9.0/Futurity-9.9.0.apk",
            release.downloadUrl
        )
        assertEquals(1000L, release.fileSizeBytes)
        assertTrue(release.releaseNotesEn.contains("What changed"))
        assertTrue(release.localizedNotes(AppLanguage.AR).contains("التحديثات"))
        assertTrue(AppUpdateManager.compareSemVer("9.9.0", "1.3.0") > 0)

        // A release that carries the small arm64 build updates from that, not the universal APK.
        val withUpdate = releaseJson.replace(
            "\"name\": \"Futurity-9.9.0.apk\"",
            "\"name\": \"Futurity-9.9.0.apk\""
        ).replace(
            "\"name\": \"Futurity-latest.apk\", \"browser_download_url\": \"https://github.com/abdullah4xx/futurity/releases/download/v9.9.0/Futurity-latest.apk\", \"size\": 5242880",
            "\"name\": \"Futurity-latest.apk\", \"browser_download_url\": \"https://github.com/abdullah4xx/futurity/releases/download/v9.9.0/Futurity-latest.apk\", \"size\": 5242880 },\n                { \"name\": \"Futurity-update.apk\", \"browser_download_url\": \"https://github.com/abdullah4xx/futurity/releases/download/v9.9.0/Futurity-update.apk\", \"size\": 3145728"
        )
        val small = GitHubReleaseSource.parse(withUpdate, installedVersionCode = 9)
        assertNotNull(small)
        assertEquals(GitHubReleaseSource.UPDATE_ASSET_URL, small!!.downloadUrl)
        assertEquals(3145728L, small.fileSizeBytes)

        // Whatever comes back, an APK that is not signed with this app's key is never offered.
        val payload = ByteArray(16 * 1024) { (it % 127).toByte() }
        val server = ServerSocket(0)
        val port = server.localPort
        val serverThread = thread(start = true) {
            server.accept().use { socket ->
                val reader = socket.getInputStream().bufferedReader()
                reader.readLine()
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                }
                val out = socket.getOutputStream()
                out.write(
                    ("HTTP/1.1 200 OK\r\nContent-Type: application/octet-stream\r\n" +
                        "Content-Length: " + payload.size + "\r\nConnection: close\r\n\r\n")
                        .toByteArray(Charsets.UTF_8)
                )
                out.write(payload)
                out.flush()
            }
        }

        val manager = AppUpdateManager(app)
        try {
            manager.downloadUpdate(
                release = release.copy(downloadUrl = "http://127.0.0.1:" + port + "/Futurity-latest.apk"),
                language = AppLanguage.AR,
                notificationsEnabled = false
            )
            val error = manager.status.value as? AppUpdateStatus.Error
            assertNotNull(error)
            assertEquals(UpdateErrorReason.SIGNATURE_MISMATCH, error!!.reason)
        } finally {
            server.close()
            serverThread.join(2000)
        }
    }

    @Test
    fun `one step takes the small APK, a large jump takes the full one`() {
        val body = """
            {
              "tag_name": "v9.9.0",
              "body": "What changed:\n- Something.\n\nData migration: no\n\nPackage: com.futurity.app. Version 9.9.0 (versionCode 99).",
              "assets": [
                { "name": "Futurity-9.9.0.apk", "browser_download_url": "https://github.com/abdullah4xx/futurity/releases/download/v9.9.0/Futurity-9.9.0.apk", "size": 4630558 },
                { "name": "Futurity-latest.apk", "browser_download_url": "https://github.com/abdullah4xx/futurity/releases/download/v9.9.0/Futurity-latest.apk", "size": 4630558 },
                { "name": "Futurity-update.apk", "browser_download_url": "https://github.com/abdullah4xx/futurity/releases/download/v9.9.0/Futurity-update.apk", "size": 4532622 }
              ]
            }
        """.trimIndent()

        // The release right after the installed one: the small arm64 APK is enough.
        val next = GitHubReleaseSource.parse(body, installedVersionCode = 98)
        assertNotNull(next)
        assertEquals(99, next!!.versionCode)
        assertEquals(GitHubReleaseSource.UPDATE_ASSET_URL, next.downloadUrl)
        assertEquals(4532622L, next.fileSizeBytes)
        // The marker is the updater's, not something to read in the app.
        assertTrue(!next.releaseNotesEn.contains("Data migration"))

        // Two releases skipped: the full APK, so nothing a skipped version carried is bypassed.
        val jump = GitHubReleaseSource.parse(body, installedVersionCode = 97)
        assertEquals(
            "https://github.com/abdullah4xx/futurity/releases/download/v9.9.0/Futurity-9.9.0.apk",
            jump!!.downloadUrl
        )
        assertEquals(4630558L, jump.fileSizeBytes)

        // A release that declares a migration always gets the full APK, even one step away.
        val migrating = GitHubReleaseSource.parse(
            body.replace("Data migration: no", "Data migration: yes"),
            installedVersionCode = 98
        )
        assertEquals(4630558L, migrating!!.fileSizeBytes)

        // Nothing to compare against: assume a jump.
        assertEquals(4630558L, GitHubReleaseSource.parse(body, installedVersionCode = 0)!!.fileSizeBytes)
    }

    @Test
    fun `a package for a version already reached is deleted, a newer one is kept`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dir = java.io.File(app.filesDir, "updates").apply { mkdirs() }
        val spent = java.io.File(dir, "FutureMe-1.0.0.pkg").apply { writeBytes(ByteArray(16)) }
        val partial = java.io.File(dir, "FutureMe-9.0.0.pkg.part").apply { writeBytes(ByteArray(8)) }
        val waiting = java.io.File(dir, "FutureMe-99.0.0.pkg").apply { writeBytes(ByteArray(16)) }

        val removed = AppUpdateManager(app).cleanUpSpentPackages()

        assertTrue(removed >= 2)
        assertTrue(!spent.exists())
        assertTrue(!partial.exists())
        assertTrue(waiting.exists())
    }

    @Test
    fun `updates panel shows app version, availability notice, and real progress bar`() {
        val release = AppReleaseInfo(
            versionCode = 2,
            versionName = "1.1.0",
            downloadUrl = "https://example.com/app.apk",
            releaseNotesAr = "تحسينات في الأداء",
            fileSizeBytes = 4_000_000L
        )
        composeTestRule.setContent {
            FutureMeTheme(language = AppLanguage.AR, reducedMotion = true) {
                CompositionLocalProvider(
                    LocalAppLanguage provides AppLanguage.AR,
                    LocalAppStrings provides ArabicStrings,
                    LocalReducedMotion provides true
                ) {
                    SettingsScreen(
                        onBack = {},
                        currentVersionName = "1.0",
                        currentVersionCode = 1,
                        updateStatus = AppUpdateStatus.Downloading(
                            release = release,
                            bytesDownloaded = 2_000_000L,
                            totalBytes = 4_000_000L,
                            progress = 0.50f,
                            speedBytesPerSec = 512_000L
                        )
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("speed_dial_label_updates").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("updates_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("updates_current_version").assertIsDisplayed()
        composeTestRule.onNodeWithTag("updates_available_notice").assertIsDisplayed()
        composeTestRule.onNodeWithTag("updates_progress_bar").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("updates_progress_stats").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("updates_action_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("toggle_update_notifications").performScrollTo().assertIsDisplayed()
    }
}
