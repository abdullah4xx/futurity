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
    fun `real http check and streaming download tracks bytes and sha256`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val manager = AppUpdateManager(app)

        val payloadBytes = ByteArray(32 * 1024) { (it % 127).toByte() }
        val expectedSha = MessageDigest.getInstance("SHA-256")
            .digest(payloadBytes)
            .joinToString("") { "%02x".format(it) }

        val server = ServerSocket(0)
        val port = server.localPort
        val serverThread = thread(start = true) {
            repeat(2) {
                server.accept().use { socket ->
                    val reader = socket.getInputStream().bufferedReader()
                    val requestLine = reader.readLine() ?: ""
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                    }
                    val out = socket.getOutputStream()
                    if (requestLine.contains("/app-update.json")) {
                        val body = """
                            {
                              "versionCode": 99,
                              "versionName": "9.9.0",
                              "downloadUrl": "http://127.0.0.1:$port/FutureMe-9.9.0.apk",
                              "fileSizeBytes": ${payloadBytes.size},
                              "sha256": "$expectedSha"
                            }
                        """.trimIndent().toByteArray(Charsets.UTF_8)
                        val headers = ("HTTP/1.1 200 OK\r\n" +
                            "Content-Type: application/json\r\n" +
                            "Content-Length: ${body.size}\r\n" +
                            "Connection: close\r\n\r\n").toByteArray(Charsets.UTF_8)
                        out.write(headers)
                        out.write(body)
                    } else {
                        val headers = ("HTTP/1.1 200 OK\r\n" +
                            "Content-Type: application/octet-stream\r\n" +
                            "Content-Length: ${payloadBytes.size}\r\n" +
                            "Connection: close\r\n\r\n").toByteArray(Charsets.UTF_8)
                        val full = ByteArrayOutputStream().apply {
                            write(headers)
                            write(payloadBytes)
                        }.toByteArray()
                        out.write(full)
                    }
                    out.flush()
                }
            }
        }

        try {
            manager.checkForUpdates(
                serverUrl = "http://127.0.0.1:$port",
                serverPassword = "secret",
                language = AppLanguage.AR,
                notificationsEnabled = false
            )
            val available = manager.status.value as? AppUpdateStatus.UpdateAvailable
            assertNotNull(available)
            assertEquals("9.9.0", available!!.release.versionName)

            manager.downloadUpdate(
                release = available.release,
                serverUrl = "http://127.0.0.1:$port",
                serverPassword = "secret",
                language = AppLanguage.AR,
                notificationsEnabled = false
            )
            val downloaded = manager.status.value as? AppUpdateStatus.Downloaded
            assertNotNull(downloaded)
            assertEquals(payloadBytes.size.toLong(), downloaded!!.fileSizeBytes)
            assertEquals(true, downloaded.verifiedSha256)
        } finally {
            server.close()
            serverThread.join(2000)
        }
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
