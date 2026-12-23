package com.example.data.remote

import android.app.backup.BackupManager
import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.core.localization.AppLanguage
import com.example.data.model.AppPreferences
import com.example.data.model.AppThemeStyle
import com.example.data.model.RainIntensity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

internal class FuturityLocalState(context: Context, private val api: FuturityApi) {
    private val appContext = context.applicationContext
    private val manifestLock = Mutex()
    private val store = PreferenceDataStoreFactory.create {
        val target = File(appContext.filesDir, "datastore/futurity.preferences_pb").apply {
            parentFile?.mkdirs()
        }
        val legacy = File(appContext.noBackupFilesDir, "futurity.preferences_pb")
        if (legacy.exists() && (!target.exists() || target.length() == 0L)) {
            runCatching {
                legacy.copyTo(target, overwrite = true)
                legacy.delete()
            }
        }
        target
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

    suspend fun archivedIds(owner: String): Set<String> {
        val raw = store.data.first()[archivedKey(owner)] ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    arr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                }
            }
        }.getOrDefault(emptySet())
    }

    suspend fun archivedIds(owner: String, ids: Set<String>) {
        val arr = JSONArray().apply { ids.sorted().forEach { put(it) } }
        store.edit { it[archivedKey(owner)] = arr.toString() }
    }

    suspend fun clear(owner: String) {
        store.edit {
            it.remove(longPreferencesKey("cursor_$owner"))
            it.remove(settingsKey(owner))
            it.remove(archivedKey(owner))
        }
    }

    private fun settingsKey(owner: String?) = stringPreferencesKey("settings_${owner ?: "device"}")
    private fun archivedKey(owner: String) = stringPreferencesKey("archived_ids_$owner")

    private fun backupManifestFile(): File = File(appContext.filesDir, BACKUP_MANIFEST_FILE)

    suspend fun readBackupManifest(): JSONObject? = manifestLock.withLock {
        withContext(Dispatchers.IO) {
            val file = backupManifestFile()
            if (!file.exists() || file.length() == 0L) return@withContext null
            runCatching { JSONObject(file.readText(Charsets.UTF_8)) }.getOrNull()
        }
    }

    suspend fun writeBackupManifest(
        owner: String?,
        pref: AppPreferences,
        messages: List<MessageRow>,
        archivedIds: Set<String> = emptySet()
    ) = manifestLock.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                val file = backupManifestFile()
                val root = if (file.exists() && file.length() > 0L) {
                    runCatching { JSONObject(file.readText(Charsets.UTF_8)) }.getOrNull() ?: JSONObject()
                } else {
                    JSONObject()
                }
                root.put("version", 1)
                root.put("updatedAtMillis", System.currentTimeMillis())
                root.put("deviceSettings", devicePrefs(pref))

                if (!owner.isNullOrBlank()) {
                    val owners = root.optJSONObject("owners") ?: JSONObject()
                    val locations = JSONArray()
                    val drafts = JSONArray()
                    messages.filter { it.status != "deleted" && it.localState != "delete_pending" }
                        .forEach { row ->
                            if (row.status == "draft") {
                                drafts.put(JSONObject().apply {
                                    put("id", row.id)
                                    put("type", row.type)
                                    put("createdAt", row.createdAt)
                                    put("deliveryAt", row.deliveryAt)
                                    put("updatedAt", row.updatedAt)
                                    put("draftTitle", row.draftTitle.orEmpty())
                                    put("draftBody", row.draftBody.orEmpty())
                                })
                            } else {
                                locations.put(JSONObject().apply {
                                    put("id", row.id)
                                    put("type", row.type)
                                    put("status", row.status)
                                    put("createdAt", row.createdAt)
                                    put("deliveryAt", row.deliveryAt)
                                    if (row.deliveredAt != null) put("deliveredAt", row.deliveredAt)
                                    put("updatedAt", row.updatedAt)
                                    put("rev", row.rev)
                                    if (!row.repoPath.isNullOrBlank()) put("repoPath", row.repoPath)
                                })
                            }
                        }
                    val archivedArr = JSONArray().apply { archivedIds.sorted().forEach { put(it) } }
                    owners.put(owner, JSONObject().apply {
                        put("settings", devicePrefs(pref))
                        put("messageLocations", locations)
                        put("drafts", drafts)
                        put("archivedIds", archivedArr)
                    })
                    root.put("owners", owners)
                }

                val tmp = File(file.parentFile, "${file.name}.tmp")
                tmp.writeText(root.toString(), Charsets.UTF_8)
                if (!tmp.renameTo(file)) {
                    file.writeText(root.toString(), Charsets.UTF_8)
                    tmp.delete()
                }
                BackupManager.dataChanged(appContext.packageName)
            }
        }
    }

    suspend fun clearBackupOwner(owner: String) = manifestLock.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                val file = backupManifestFile()
                if (!file.exists()) return@runCatching
                val root = runCatching { JSONObject(file.readText(Charsets.UTF_8)) }.getOrNull() ?: return@runCatching
                val owners = root.optJSONObject("owners") ?: return@runCatching
                if (owners.has(owner)) {
                    owners.remove(owner)
                    root.put("owners", owners)
                    root.put("updatedAtMillis", System.currentTimeMillis())
                    file.writeText(root.toString(), Charsets.UTF_8)
                    BackupManager.dataChanged(appContext.packageName)
                }
            }
        }
    }

    // Only non-sensitive display/profile preferences are in the remote settings object.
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
        put("profileName", pref.profileName.trim().take(MAX_PROFILE_NAME_LENGTH))
        put("profileBio", pref.profileBio.trim().take(MAX_PROFILE_BIO_LENGTH))
        put("profileAvatar", sanitizeAvatarDataUrl(pref.profileAvatarDataUrl))
    }

    fun devicePrefs(pref: AppPreferences): JSONObject = remotePrefs(pref)
        .put("hasCompletedOnboarding", pref.hasCompletedOnboarding)
        .put("profileAvatarPath", pref.profileAvatarPath)
        .put("vaultLockEnabled", pref.vaultLockEnabled)
        .put("linkedAccountEmail", pref.linkedAccountEmail)
        .put("linkedAuthProvider", pref.linkedAuthProvider)
        .put("backupAccountEmail", pref.backupAccountEmail)
        .put("backupFrequency", pref.backupFrequency.name)
        .put("lastBackupAtMillis", pref.lastBackupAtMillis)
        .put("serverUrl", pref.serverUrl)
        .put("contactEmail", pref.contactEmail)
        .put("whatsappPhone", pref.whatsappPhone)
        .put("telegramHandle", pref.telegramHandle)
        .put("primaryDeliveryChannel", pref.primaryDeliveryChannel.name)
        .put("enableBackupChannelFallback", pref.enableBackupChannelFallback)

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
        profileName = value.optString("profileName", defaults.profileName).trim().take(MAX_PROFILE_NAME_LENGTH),
        profileBio = value.optString("profileBio", defaults.profileBio).trim().take(MAX_PROFILE_BIO_LENGTH),
        profileAvatarPath = value.optString("profileAvatarPath", defaults.profileAvatarPath),
        profileAvatarDataUrl = if (value.has("profileAvatar")) {
            sanitizeAvatarDataUrl(value.optString("profileAvatar", ""))
        } else {
            sanitizeAvatarDataUrl(defaults.profileAvatarDataUrl)
        },
        vaultLockEnabled = value.optBoolean("vaultLockEnabled", defaults.vaultLockEnabled),
        linkedAccountEmail = value.optString("linkedAccountEmail", defaults.linkedAccountEmail),
        linkedAuthProvider = value.optString("linkedAuthProvider", defaults.linkedAuthProvider),
        backupAccountEmail = value.optString("backupAccountEmail", defaults.backupAccountEmail),
        backupFrequency = com.example.data.model.BackupFrequency.entries
            .firstOrNull { it.name == value.optString("backupFrequency") } ?: defaults.backupFrequency,
        lastBackupAtMillis = value.optLong("lastBackupAtMillis", defaults.lastBackupAtMillis),
        serverUrl = value.optString("serverUrl", defaults.serverUrl),
        contactEmail = value.optString("contactEmail", defaults.contactEmail),
        whatsappPhone = value.optString("whatsappPhone", defaults.whatsappPhone),
        telegramHandle = value.optString("telegramHandle", defaults.telegramHandle),
        primaryDeliveryChannel = com.example.data.model.DeliveryChannel.entries
            .firstOrNull { it.name == value.optString("primaryDeliveryChannel") } ?: defaults.primaryDeliveryChannel,
        enableBackupChannelFallback = value.optBoolean("enableBackupChannelFallback", defaults.enableBackupChannelFallback),
        accountPassword = "", serverPassword = "",
    )

    companion object {
        const val MAX_REMOTE_SETTINGS_BYTES = 8192
        private const val BACKUP_MANIFEST_FILE = "futurity_backup_manifest.json"
        private const val MAX_PROFILE_NAME_LENGTH = 80
        private const val MAX_PROFILE_BIO_LENGTH = 200
        private const val MAX_AVATAR_DATA_URL_LENGTH = 6400
        private val AVATAR_DATA_URL_REGEX =
            Regex("^data:image/(jpeg|jpg|png|webp);base64,[A-Za-z0-9+/=]+$")

        fun sanitizeAvatarDataUrl(raw: String?): String {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty() || trimmed.length > MAX_AVATAR_DATA_URL_LENGTH) return ""
            return if (AVATAR_DATA_URL_REGEX.matches(trimmed)) trimmed else ""
        }

        fun fitsRemoteBudget(obj: JSONObject): Boolean =
            obj.toString().toByteArray(Charsets.UTF_8).size <= MAX_REMOTE_SETTINGS_BYTES
    }
}
