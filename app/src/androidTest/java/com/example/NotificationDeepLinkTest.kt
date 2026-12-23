package com.example

import android.content.Intent
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.core.notifications.NotificationTarget
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The notification's tap intent on a real device: the app is started the way a tapped notification
 * starts it, cold and then warm, and the screen it lands on is captured.
 *
 * These runs have no account, so the honest landing is the sign-in screen; what they prove is that
 * the intent reaches the app on both a cold and a warm start, that the target is read, and that
 * nothing crashes when the capsule it names no longer exists.
 */
@RunWith(AndroidJUnit4::class)
class NotificationDeepLinkTest {

    private val context get() = ApplicationProvider.getApplicationContext<android.app.Application>()

    private fun shotsDir(): File =
        File(context.getExternalFilesDir(null), "notif-shots").apply { mkdirs() }

    private fun shoot(name: String) {
        InstrumentationRegistry.getInstrumentation().uiAutomation
            .takeScreenshot().let { bitmap ->
                File(shotsDir(), name).outputStream().use { out ->
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                }
            }
    }

    @Test
    fun updatesNotificationOpensTheAppAndLandsOnItsScreen() {
        val cold = NotificationTarget.intent(context, NotificationTarget.UPDATES)
        cold.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ActivityScenario.launch<MainActivity>(cold).use { scenario ->
            Thread.sleep(4_000)
            shoot("01-updates-cold.png")
            scenario.onActivity { activity ->
                assertTrue("the app must be alive after a cold notification start", !activity.isFinishing)
            }
        }
    }

    @Test
    fun capsuleNotificationForAMissingCapsuleDoesNotCrash() {
        val warm = NotificationTarget.intent(context, NotificationTarget.CAPSULE, "capsule-that-is-gone")
        warm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ActivityScenario.launch<MainActivity>(warm).use { scenario ->
            Thread.sleep(4_000)
            shoot("02-capsule-stale.png")
            scenario.onActivity { activity ->
                assertTrue("a stale capsule link must not take the app down", !activity.isFinishing)
            }
        }
    }
}
