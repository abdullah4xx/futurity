package com.example.core.notifications

import android.content.Context
import android.content.Intent
import com.example.MainActivity

/**
 * Where a tapped notification should land.
 *
 * The notification's tap intent carries the screen it belongs to, so a tap opens that screen
 * instead of the app's front door. The same intent is used whether the app was running or not:
 * MainActivity reads it in onCreate and in onNewIntent.
 */
object NotificationTarget {
    const val EXTRA_KIND = "futurity_notification_kind"
    const val EXTRA_CAPSULE_ID = "futurity_notification_capsule"

    /** Settings, with the Updates panel open. */
    const val UPDATES = "updates"

    /** The vault, with one capsule brought into view. */
    const val CAPSULE = "capsule"

    /** The vault, nothing in particular. */
    const val VAULT = "vault"

    fun intent(context: Context, kind: String, capsuleId: String? = null): Intent =
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_KIND, kind)
            if (!capsuleId.isNullOrBlank()) putExtra(EXTRA_CAPSULE_ID, capsuleId)
        }

    /**
     * The target an intent carries, or null when it is an ordinary launch. A notification posted
     * by an older build carries the vault flag instead of a kind, and still lands in the vault.
     */
    fun read(intent: Intent?): Target? {
        intent ?: return null
        val kind = intent.getStringExtra(EXTRA_KIND)
        if (kind.isNullOrBlank()) {
            return if (intent.getBooleanExtra(FuturityDeliveryNotifier.EXTRA_OPEN_VAULT, false)) {
                Target(VAULT, null)
            } else null
        }
        return Target(kind, intent.getStringExtra(EXTRA_CAPSULE_ID))
    }

    data class Target(val kind: String, val capsuleId: String?)
}
