package com.example

import android.app.Application
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.core.notifications.FuturityDeliveryNotifier
import com.example.core.notifications.NotificationTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A tapped notification has to land on the screen it belongs to, warm or cold. The intent the
 * notification carries is the whole contract, so it is what these tests check.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotificationTargetTest {

    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun `an update notification carries the updates screen`() {
        val intent = NotificationTarget.intent(app, NotificationTarget.UPDATES)

        assertEquals(NotificationTarget.UPDATES, intent.getStringExtra(NotificationTarget.EXTRA_KIND))
        assertEquals(NotificationTarget.UPDATES, NotificationTarget.read(intent)?.kind)
        assertNull(NotificationTarget.read(intent)?.capsuleId)
        // One task, already-open app reused: the tap never stacks a second Futurity.
        assertEquals(
            Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP,
            intent.flags and (Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        )
    }

    @Test
    fun `a capsule notification carries the capsule it is about`() {
        val intent = NotificationTarget.intent(app, NotificationTarget.CAPSULE, "msg-42")

        val target = NotificationTarget.read(intent)
        assertEquals(NotificationTarget.CAPSULE, target?.kind)
        assertEquals("msg-42", target?.capsuleId)
    }

    @Test
    fun `a notification posted by an older build still opens the vault`() {
        val legacy = Intent(app, MainActivity::class.java)
            .putExtra(FuturityDeliveryNotifier.EXTRA_OPEN_VAULT, true)

        assertEquals(NotificationTarget.VAULT, NotificationTarget.read(legacy)?.kind)
    }

    @Test
    fun `an ordinary launch carries no target`() {
        assertNull(NotificationTarget.read(Intent(app, MainActivity::class.java)))
        assertNull(NotificationTarget.read(null))
    }
}
