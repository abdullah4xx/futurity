package com.example.data.remote

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.core.localization.AppLanguage
import com.example.data.model.AppPreferences
import com.example.data.model.AppThemeStyle
import com.example.data.model.RainIntensity
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.io.File

internal class FuturityLocalState(context: Context, private val api: FuturityApi) {
    private val store = PreferenceDataStoreFactory.create {
        File(context.noBackupFilesDir, "futurity.preferences_pb")
    }

    suspend fun privateBase(): String {
        val key = stringPreferencesKey("private_base")
        store.data.first()[key]?.let { return api.trustedPrivateBase(it) }
        return refreshPrivateBase()
    }

    suspend fun refreshPrivateBase(): String {
        val key = stringPreferencesKey("private_base")
        val url = try { api.trustedPrivateBase(api.json(FuturityApi.PUBLIC_BASE, "/config").getString("privateBaseUrl")) }
        catch (failure: java.io.IOException) { return store.data.first()[key]?.let(api::trustedPrivateBase) ?: throw failure }
        store.edit { it[key] = url }
        return url
    }

    suspend fun cursor(owner: String): Long = store.data.first()[longPreferencesKey("cursor_$owner")] ?: 0L
    suspend fun cursor(owner: String, since: Long) { store.edit { it[longPreferencesKey("cursor_$owner")] = since } }
    suspend fun settings(owner: String?): JSONObject = JSONObject(store.data.first()[settingsKey(owner)] ?: "{}")
    suspend fun settings(owner: String?, value: JSONObject) { store.edit { it[settingsKey(owner)] = value.toString() } }

    suspend fun clear(owner: String) {
        store.edit {
            it.remove(longPreferencesKey("cursor_$owner")); it.remove(settingsKey(owner))
        }
    }

    private fun settingsKey(owner: String?) = stringPreferencesKey("settings_${owner ?: "device"}")

    // Only non-sensitive display preferences are in the remote settings object.
    fun remotePrefs(pref: AppPreferences): JSONObject = JSONObject().apply {
        put("language", if (pref.language == AppLanguage.AR) "ar" else "en")
        put("theme", pref.themeStyle.testKey)
        put("goldenRainEnabled", pref.goldenRainEnabled)
        put("rainIntensity", pref.rainIntensity.name)
        put("reducedMotion", pref.reducedMotion)
        put("useSystemFont", pref.useSystemFont)
        put("notificationsEnabled", pref.notificationsEnabled)
        put("upcomingRemindersEnabled", pref.upcomingRemindersEnabled)
        put("updateNotificationsEnabled", pref.updateNotificationsEnabled)
    }

    fun devicePrefs(pref: AppPreferences): JSONObject = remotePrefs(pref)
        .put("hasCompletedOnboarding", pref.hasCompletedOnboarding)
        .put("profileName", pref.profileName)
        .put("profileBio", pref.profileBio)
        .put("profileAvatarPath", pref.profileAvatarPath)
        .put("vaultLockEnabled", pref.vaultLockEnabled)

    fun appPrefs(value: JSONObject, defaults: AppPreferences = AppPreferences()): AppPreferences = defaults.copy(
        language = value.optString("language").let { when (it) { "ar" -> AppLanguage.AR; "en" -> AppLanguage.EN; else -> defaults.language } },
        themeStyle = AppThemeStyle.entries.firstOrNull { it.testKey == value.optString("theme") } ?: defaults.themeStyle,
        goldenRainEnabled = value.optBoolean("goldenRainEnabled", defaults.goldenRainEnabled),
        rainIntensity = RainIntensity.entries.firstOrNull { it.name == value.optString("rainIntensity") } ?: defaults.rainIntensity,
        reducedMotion = value.optBoolean("reducedMotion", defaults.reducedMotion),
        useSystemFont = value.optBoolean("useSystemFont", defaults.useSystemFont),
        notificationsEnabled = value.optBoolean("notificationsEnabled", defaults.notificationsEnabled),
        upcomingRemindersEnabled = value.optBoolean("upcomingRemindersEnabled", defaults.upcomingRemindersEnabled),
        updateNotificationsEnabled = value.optBoolean("updateNotificationsEnabled", defaults.updateNotificationsEnabled),
        hasCompletedOnboarding = value.optBoolean("hasCompletedOnboarding", defaults.hasCompletedOnboarding),
        profileName = value.optString("profileName", defaults.profileName),
        profileBio = value.optString("profileBio", defaults.profileBio),
        profileAvatarPath = value.optString("profileAvatarPath", defaults.profileAvatarPath),
        vaultLockEnabled = value.optBoolean("vaultLockEnabled", defaults.vaultLockEnabled),
        accountPassword = "", serverPassword = "",
    )
}
