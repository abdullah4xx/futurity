package com.example.core.update

import android.app.Application
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.core.localization.AppLanguage
import com.example.core.util.FuturityBootPrefs
import java.util.concurrent.TimeUnit

/**
 * Looks for a newer release in the background every few hours, downloads it and posts one
 * notification per version, so the update is already waiting when the app is next opened.
 *
 * It stays quiet: nothing is posted when there is no newer release, and a failed check is not
 * news. The Settings toggle decides whether it speaks at all.
 */
class AppUpdateWorker(app: Context, params: WorkerParameters) : CoroutineWorker(app, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        if (!UpdateNotificationPrefs.enabled(context)) return Result.success()
        val language = FuturityBootPrefs.loadLanguage(context) ?: AppLanguage.AR
        return runCatching {
            val application = context as Application
            val manager = AppUpdateManager(application)
            manager.checkForUpdates(language, notificationsEnabled = true)
            val status = manager.status.value
            if (status is AppUpdateStatus.UpdateAvailable) {
                manager.downloadUpdate(status.release, language, notificationsEnabled = true)
            }
            Result.success()
        }.getOrElse { Result.retry() }
    }

    companion object {
        private const val NAME = "futurity_update_check"

        fun schedule(context: Context) {
            runCatching {
                val request = PeriodicWorkRequestBuilder<AppUpdateWorker>(6, TimeUnit.HOURS)
                    .setConstraints(
                        Constraints.Builder()
                            .setRequiredNetworkType(NetworkType.CONNECTED)
                            .build()
                    )
                    .build()
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
            }
        }
    }
}

/** The one setting the background check needs without a ViewModel: whether it may notify. */
object UpdateNotificationPrefs {
    private const val PREFS = "futurity_update_prefs"
    private const val KEY_ENABLED = "notifications_enabled"
    private const val KEY_LAST_CHECK = "last_check_millis"

    fun enabled(context: Context): Boolean = runCatching {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, true)
    }.getOrDefault(true)

    fun set(context: Context, enabled: Boolean) {
        runCatching {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_ENABLED, enabled).apply()
        }
    }

    fun lastCheckMillis(context: Context): Long = runCatching {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_CHECK, 0L)
    }.getOrDefault(0L)

    fun setLastCheckMillis(context: Context, millis: Long) {
        runCatching {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putLong(KEY_LAST_CHECK, millis).apply()
        }
    }
}
