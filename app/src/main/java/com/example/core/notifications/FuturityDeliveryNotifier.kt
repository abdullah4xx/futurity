package com.example.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.core.localization.AppLanguage
import com.example.core.util.FuturityBootPrefs
import com.example.data.model.CapsuleMessage
import com.example.data.model.DeliveryStatus
import com.example.data.remote.FuturityRuntime
import java.util.concurrent.TimeUnit

/**
 * Handles local Android notifications and background WorkManager due-time sync
 * so sealed capsules unlock and alert the user as soon as their deliveryAt arrives.
 */
object FuturityDeliveryNotifier {
    const val EXTRA_OPEN_VAULT = "futurity_open_vault"
    private const val CHANNEL_ID = "futurity_capsule_delivery"
    private const val PREFS_NAME = "futurity_delivery_notif_state"
    private const val KEY_NOTIFIED_IDS = "notified_message_ids"
    private const val UNIQUE_WORK_NAME = "futurity_next_capsule_due"
    private const val NOTIF_ID = 4401

    fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context.applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun seedSeenDelivered(context: Context, messages: List<CapsuleMessage>) {
        val deliveredIds = messages.filter { it.status == DeliveryStatus.DELIVERED }.map { it.id }
        if (deliveredIds.isEmpty()) return
        markIdsNotified(context, deliveredIds)
    }

    fun notifyNewlyDelivered(
        context: Context,
        messages: List<CapsuleMessage>,
        notificationsEnabled: Boolean,
        language: AppLanguage
    ) {
        if (!notificationsEnabled || !canPostNotifications(context)) return
        val seen = getNotifiedIds(context)
        val fresh = messages.filter { it.status == DeliveryStatus.DELIVERED && it.id !in seen }
        if (fresh.isEmpty()) return
        markIdsNotified(context, fresh.map { it.id })
        postDeliveryNotification(context.applicationContext, fresh.size, language, fresh.lastOrNull()?.id)
    }

    fun scheduleNextDueCheck(context: Context, messages: List<CapsuleMessage>) {
        val appContext = context.applicationContext
        val nextDue = messages
            .filter { it.status == DeliveryStatus.UPCOMING }
            .minByOrNull { it.deliveryAtMillis }

        val workManager = WorkManager.getInstance(appContext)
        if (nextDue == null) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }

        val now = System.currentTimeMillis()
        val delayMs = (nextDue.deliveryAtMillis - now + 1_500L).coerceAtLeast(1_500L)
        val request = OneTimeWorkRequestBuilder<FuturityDeliveryCheckWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        workManager.enqueueUniqueWork(
            UNIQUE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelScheduledCheck(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
    }

    /**
     * [capsuleId] is the capsule the tap should open. With more than one fresh capsule the newest
     * is opened and the rest are one scroll away in the vault.
     */
    internal fun postDeliveryNotification(
        context: Context,
        count: Int,
        language: AppLanguage,
        capsuleId: String? = null
    ) {
        if (!canPostNotifications(context)) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        ensureChannel(context, manager, language)

        val isAr = language == AppLanguage.AR
        val title = if (isAr) "حان موعد رسالة من ماضيك" else "A message from your past arrived"
        val body = if (isAr) {
            if (count <= 1) "افتح الخزنة واكشط الرقاقة الذهبية لقراءة الرسالة."
            else "لديك $count رسائل جاهزة في الخزنة — افتحها واكشط الرقاقة الذهبية."
        } else {
            if (count <= 1) "Open the Vault and scratch the gold foil to reveal it."
            else "You have $count capsules ready in the Vault — tap to reveal."
        }

        // Tapping it opens the vault on the capsule that arrived, not the vault's front door.
        val launchIntent = NotificationTarget.intent(
            context,
            if (capsuleId.isNullOrBlank()) NotificationTarget.VAULT else NotificationTarget.CAPSULE,
            capsuleId
        )
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIF_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify(NOTIF_ID, notification)
    }

    private fun ensureChannel(context: Context, manager: NotificationManager, language: AppLanguage) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            val isAr = language == AppLanguage.AR
            val channel = NotificationChannel(
                CHANNEL_ID,
                if (isAr) "موعد وصول الكبسولات" else "Capsule Delivery",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = if (isAr) {
                    "تنبيه عند حلول موعد فتح رسالة نصية أو صوتية في الخزنة"
                } else {
                    "Alerts when a scheduled capsule unlocks in your Vault"
                }
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun getNotifiedIds(context: Context): Set<String> {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_NOTIFIED_IDS, emptySet())
            ?: emptySet()
    }

    private fun markIdsNotified(context: Context, ids: List<String>) {
        if (ids.isEmpty()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val merged = (prefs.getStringSet(KEY_NOTIFIED_IDS, emptySet()) ?: emptySet()).toMutableSet()
        merged.addAll(ids)
        prefs.edit().putStringSet(KEY_NOTIFIED_IDS, merged).apply()
    }

    internal fun clearNotifiedCache(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}

class FuturityDeliveryCheckWorker(
    context: Context,
    parameters: WorkerParameters
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        val runtime = FuturityRuntime.get(applicationContext)
        val restored = runCatching { runtime.session.restore() }.getOrNull() ?: return Result.success()
        val (_, token) = runCatching { runtime.session.storedSession() }.getOrNull() ?: return Result.success()

        runCatching { runtime.sync(restored.id, token, full = true) }

        val rows = runtime.dao.visibleMessages(restored.id)
        val prefsJson = runtime.local.settings(restored.id)
        val prefs = runtime.local.appPrefs(prefsJson)
        val lang = FuturityBootPrefs.loadLanguage(applicationContext) ?: prefs.language

        val newlyDelivered = rows.filter { it.status == "delivered" }
        if (newlyDelivered.isNotEmpty() && prefs.notificationsEnabled) {
            val prefsStore = applicationContext.getSharedPreferences("futurity_delivery_notif_state", Context.MODE_PRIVATE)
            val seen = prefsStore.getStringSet("notified_message_ids", emptySet()) ?: emptySet()
            val fresh = newlyDelivered.filter { it.id !in seen }
            if (fresh.isNotEmpty()) {
                prefsStore.edit().putStringSet("notified_message_ids", (seen + fresh.map { it.id })).apply()
                FuturityDeliveryNotifier.postDeliveryNotification(applicationContext, fresh.size, lang, fresh.lastOrNull()?.id)
            }
        }

        // Reschedule for any still-upcoming capsules
        val nextUpcoming = rows
            .filter { it.status != "delivered" && it.status != "draft" }
            .minByOrNull { it.deliveryAt }
        if (nextUpcoming != null) {
            val delayMs = (nextUpcoming.deliveryAt - System.currentTimeMillis() + 1_500L).coerceAtLeast(30_000L)
            val nextReq = OneTimeWorkRequestBuilder<FuturityDeliveryCheckWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            WorkManager.getInstance(applicationContext).enqueueUniqueWork(
                "futurity_next_capsule_due",
                ExistingWorkPolicy.REPLACE,
                nextReq
            )
        }

        return Result.success()
    }
}
