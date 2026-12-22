package com.example.data.mock

import android.content.Context
import com.example.core.localization.AppLanguage
import com.example.data.model.AccountStatus
import com.example.data.model.AppPreferences
import com.example.data.model.AppThemeStyle
import com.example.data.model.BackupFrequency
import com.example.data.model.CapsuleMessage
import com.example.data.model.CapsuleStatistics
import com.example.data.model.DeliveryChannel
import com.example.data.model.DeliveryStatus
import com.example.data.model.MessageType
import com.example.data.model.MonthlyActivityPoint
import com.example.data.model.RainIntensity
import com.example.data.model.StatsRange
import com.example.data.model.UserAccount
import com.example.data.model.VoiceRecordingMeta
import com.example.data.repository.AuthRepository
import com.example.data.repository.FamilyRepository
import com.example.data.repository.LocalKeyValueStore
import com.example.data.repository.MessageRepository
import com.example.data.repository.PreferencesRepository
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

class SharedPrefsKeyValueStore(context: Context) : LocalKeyValueStore {
    private val prefs = context.getSharedPreferences("futureme_local_demo", Context.MODE_PRIVATE)
    override fun getString(key: String): String? = prefs.getString(key, null)
    override fun putString(key: String, value: String?) {
        prefs.edit().apply {
            if (value == null) remove(key) else putString(key, value)
        }.apply()
    }
}

class InMemoryKeyValueStore : LocalKeyValueStore {
    private val map = mutableMapOf<String, String>()
    override fun getString(key: String): String? = map[key]
    override fun putString(key: String, value: String?) {
        if (value == null) map.remove(key) else map[key] = value
    }
}

/**
 * Local mock implementation of all FutureMe frontend repositories with lightweight JSON persistence.
 * Completely independent from backend services and strictly isolates data by ownerId.
 */
class LocalMockDataStore(
    private val store: LocalKeyValueStore,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : AuthRepository, FamilyRepository, MessageRepository, PreferencesRepository {

    private var accounts: MutableList<UserAccount> = loadAccounts()
    private var messages: MutableList<CapsuleMessage> = loadMessages()
    private var activeAccountId: String? = store.getString(KEY_ACTIVE_USER)
    private var prefs: AppPreferences = loadPreferences()

    // --- AuthRepository ---
    override fun getActiveAccount(): UserAccount? =
        accounts.firstOrNull { it.id == activeAccountId && it.status == AccountStatus.ACTIVE }

    override fun signIn(username: String, password: String): Result<UserAccount> {
        val cleanUser = username.trim().lowercase()
        val match = accounts.firstOrNull { it.username.lowercase() == cleanUser }
            ?: return Result.failure(IllegalArgumentException("INVALID_CREDENTIALS"))
        if (match.status != AccountStatus.ACTIVE) {
            return Result.failure(IllegalStateException("ACCOUNT_INACTIVE"))
        }
        if (match.demoPassword != password) {
            return Result.failure(IllegalArgumentException("INVALID_CREDENTIALS"))
        }
        activeAccountId = match.id
        store.putString(KEY_ACTIVE_USER, match.id)
        return Result.success(match)
    }

    override fun signOut() {
        activeAccountId = null
        store.putString(KEY_ACTIVE_USER, null)
    }

    override fun switchAccount(accountId: String): Result<UserAccount> {
        val match = accounts.firstOrNull { it.id == accountId && it.status == AccountStatus.ACTIVE }
            ?: return Result.failure(IllegalArgumentException("ACCOUNT_UNAVAILABLE"))
        activeAccountId = match.id
        store.putString(KEY_ACTIVE_USER, match.id)
        return Result.success(match)
    }

    // --- FamilyRepository ---
    override fun getMembers(): List<UserAccount> = accounts.toList()

    override fun addMember(
        displayName: String,
        username: String,
        relation: String,
        demoPassword: String
    ): Result<UserAccount> {
        val cleanUsername = username.trim().lowercase()
        val cleanName = displayName.trim()
        if (cleanName.isBlank() || cleanUsername.isBlank()) {
            return Result.failure(IllegalArgumentException("MISSING_FIELDS"))
        }
        if (accounts.any { it.username.lowercase() == cleanUsername }) {
            return Result.failure(IllegalStateException("DUPLICATE_USERNAME"))
        }
        val member = UserAccount(
            id = "usr_${UUID.randomUUID().toString().take(8)}",
            username = cleanUsername,
            displayName = cleanName,
            displayNameAr = cleanName,
            relation = relation.trim().ifBlank { "Family Member" },
            relationAr = relation.trim().ifBlank { "فرد من العائلة" },
            status = AccountStatus.ACTIVE,
            demoPassword = demoPassword.ifBlank { "futureme" }
        )
        accounts.add(member)
        persistAccounts()
        return Result.success(member)
    }

    override fun updateMember(accountId: String, displayName: String, relation: String): Result<UserAccount> {
        val idx = accounts.indexOfFirst { it.id == accountId }
        if (idx == -1) return Result.failure(IllegalArgumentException("NOT_FOUND"))
        val updated = accounts[idx].copy(
            displayName = displayName.trim().ifBlank { accounts[idx].displayName },
            displayNameAr = displayName.trim().ifBlank { accounts[idx].displayNameAr },
            relation = relation.trim().ifBlank { accounts[idx].relation },
            relationAr = relation.trim().ifBlank { accounts[idx].relationAr }
        )
        accounts[idx] = updated
        persistAccounts()
        return Result.success(updated)
    }

    override fun setMemberActive(accountId: String, active: Boolean): Result<UserAccount> {
        val idx = accounts.indexOfFirst { it.id == accountId }
        if (idx == -1) return Result.failure(IllegalArgumentException("NOT_FOUND"))
        val updated = accounts[idx].copy(status = if (active) AccountStatus.ACTIVE else AccountStatus.INACTIVE)
        accounts[idx] = updated
        persistAccounts()
        return Result.success(updated)
    }

    // --- MessageRepository ---
    override fun getMessagesForOwner(ownerId: String): List<CapsuleMessage> =
        messages.filter { it.ownerId == ownerId }.sortedByDescending { it.createdAtMillis }

    override fun saveMessage(message: CapsuleMessage): CapsuleMessage {
        val idx = messages.indexOfFirst { it.id == message.id && it.ownerId == message.ownerId }
        if (idx >= 0) {
            messages[idx] = message
        } else {
            messages.add(0, message)
        }
        persistMessages()
        return message
    }

    override fun deleteMessage(ownerId: String, messageId: String): Boolean {
        val removed = messages.removeAll { it.id == messageId && it.ownerId == ownerId }
        if (removed) persistMessages()
        return removed
    }

    override fun clearMessagesForOwner(ownerId: String) {
        if (messages.removeAll { it.ownerId == ownerId }) {
            persistMessages()
        }
    }

    override fun computeStatistics(
        ownerId: String,
        range: StatsRange,
        nowMillis: Long
    ): CapsuleStatistics {
        val cutoff = range.days?.let { nowMillis - it * 24L * 60L * 60L * 1000L } ?: Long.MIN_VALUE
        val scoped = messages.filter { it.ownerId == ownerId && it.createdAtMillis >= cutoff }
        val cal = Calendar.getInstance()
        val monthCounts = IntArray(12)
        scoped.forEach { msg ->
            cal.timeInMillis = msg.createdAtMillis
            val m = cal.get(Calendar.MONTH).coerceIn(0, 11)
            monthCounts[m] += 1
        }
        // Build last 6 months ending at current month
        val currentMonth = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.MONTH)
        val activity = (5 downTo 0).map { offset ->
            val idx = (currentMonth - offset + 12) % 12
            MonthlyActivityPoint(monthIndex = idx, count = monthCounts[idx])
        }
        return CapsuleStatistics(
            totalMessages = scoped.size,
            voiceRecordings = scoped.count { it.type == MessageType.VOICE },
            memories = scoped.count { it.isMemory },
            upcomingCount = scoped.count { it.status == DeliveryStatus.UPCOMING },
            deliveredCount = scoped.count { it.status == DeliveryStatus.DELIVERED },
            draftCount = scoped.count { it.status == DeliveryStatus.DRAFT },
            monthlyActivity = activity
        )
    }

    // --- PreferencesRepository ---
    override fun loadPreferences(): AppPreferences {
        val raw = store.getString(KEY_PREFS) ?: return AppPreferences()
        return runCatching {
            val obj = JSONObject(raw)
            AppPreferences(
                language = if (obj.optString("language") == "ar") AppLanguage.AR else AppLanguage.EN,
                themeStyle = runCatching {
                    AppThemeStyle.valueOf(obj.optString("themeStyle", AppThemeStyle.BLACK_GOLD.name))
                }.getOrDefault(AppThemeStyle.BLACK_GOLD),
                goldenRainEnabled = obj.optBoolean("goldenRainEnabled", true),
                rainIntensity = runCatching {
                    RainIntensity.valueOf(obj.optString("rainIntensity", "BALANCED"))
                }.getOrDefault(RainIntensity.BALANCED),
                reducedMotion = obj.optBoolean("reducedMotion", false),
                notificationsEnabled = obj.optBoolean("notificationsEnabled", true),
                upcomingRemindersEnabled = obj.optBoolean("upcomingRemindersEnabled", true),
                hasCompletedOnboarding = obj.optBoolean("hasCompletedOnboarding", false),
                contactEmail = obj.optString("contactEmail", ""),
                whatsappPhone = obj.optString("whatsappPhone", ""),
                telegramHandle = obj.optString("telegramHandle", ""),
                primaryDeliveryChannel = runCatching {
                    DeliveryChannel.valueOf(obj.optString("primaryDeliveryChannel", DeliveryChannel.EMAIL.name))
                }.getOrDefault(DeliveryChannel.EMAIL),
                enableBackupChannelFallback = obj.optBoolean("enableBackupChannelFallback", true),
                backupAccountEmail = obj.optString("backupAccountEmail", ""),
                backupFrequency = runCatching {
                    BackupFrequency.valueOf(obj.optString("backupFrequency", BackupFrequency.WEEKLY.name))
                }.getOrDefault(BackupFrequency.WEEKLY),
                backupIncludeVoice = obj.optBoolean("backupIncludeVoice", true),
                backupWifiOnly = obj.optBoolean("backupWifiOnly", true),
                backupEncrypted = obj.optBoolean("backupEncrypted", true),
                lastBackupAtMillis = obj.optLong("lastBackupAtMillis", 0L),
                profileName = obj.optString("profileName", ""),
                profileUsername = obj.optString("profileUsername", ""),
                profileBio = obj.optString("profileBio", ""),
                profileAvatarPath = obj.optString("profileAvatarPath", ""),
                linkedAccountEmail = obj.optString("linkedAccountEmail", ""),
                linkedAuthProvider = obj.optString("linkedAuthProvider", ""),
                vaultLockEnabled = obj.optBoolean("vaultLockEnabled", false),
                accountPassword = obj.optString("accountPassword", ""),
                serverUrl = obj.optString("serverUrl", ""),
                serverPassword = obj.optString("serverPassword", ""),
                updateNotificationsEnabled = obj.optBoolean("updateNotificationsEnabled", true),
                lastUpdateCheckAtMillis = obj.optLong("lastUpdateCheckAtMillis", 0L),
                useSystemFont = obj.optBoolean("useSystemFont", false)
            )
        }.getOrDefault(AppPreferences())
    }

    override fun savePreferences(preferences: AppPreferences) {
        prefs = preferences
        val obj = JSONObject().apply {
            put("language", preferences.language.code)
            put("themeStyle", preferences.themeStyle.name)
            put("goldenRainEnabled", preferences.goldenRainEnabled)
            put("rainIntensity", preferences.rainIntensity.name)
            put("reducedMotion", preferences.reducedMotion)
            put("notificationsEnabled", preferences.notificationsEnabled)
            put("upcomingRemindersEnabled", preferences.upcomingRemindersEnabled)
            put("hasCompletedOnboarding", preferences.hasCompletedOnboarding)
            put("contactEmail", preferences.contactEmail)
            put("whatsappPhone", preferences.whatsappPhone)
            put("telegramHandle", preferences.telegramHandle)
            put("primaryDeliveryChannel", preferences.primaryDeliveryChannel.name)
            put("enableBackupChannelFallback", preferences.enableBackupChannelFallback)
            put("backupAccountEmail", preferences.backupAccountEmail)
            put("backupFrequency", preferences.backupFrequency.name)
            put("backupIncludeVoice", preferences.backupIncludeVoice)
            put("backupWifiOnly", preferences.backupWifiOnly)
            put("backupEncrypted", preferences.backupEncrypted)
            put("lastBackupAtMillis", preferences.lastBackupAtMillis)
            put("profileName", preferences.profileName)
            put("profileUsername", preferences.profileUsername)
            put("profileBio", preferences.profileBio)
            put("profileAvatarPath", preferences.profileAvatarPath)
            put("linkedAccountEmail", preferences.linkedAccountEmail)
            put("linkedAuthProvider", preferences.linkedAuthProvider)
            put("vaultLockEnabled", preferences.vaultLockEnabled)
            put("accountPassword", preferences.accountPassword)
            put("serverUrl", preferences.serverUrl)
            put("serverPassword", preferences.serverPassword)
            put("updateNotificationsEnabled", preferences.updateNotificationsEnabled)
            put("lastUpdateCheckAtMillis", preferences.lastUpdateCheckAtMillis)
            put("useSystemFont", preferences.useSystemFont)
        }
        store.putString(KEY_PREFS, obj.toString())
    }

    // --- Persistence helpers ---
    private fun loadAccounts(): MutableList<UserAccount> {
        val raw = store.getString(KEY_ACCOUNTS) ?: return MockSeedData.defaultAccounts().toMutableList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        UserAccount(
                            id = o.getString("id"),
                            username = o.getString("username"),
                            displayName = o.getString("displayName"),
                            displayNameAr = o.optString("displayNameAr", o.getString("displayName")),
                            relation = o.optString("relation", "Family Member"),
                            relationAr = o.optString("relationAr", "فرد من العائلة"),
                            status = runCatching {
                                AccountStatus.valueOf(o.optString("status", "ACTIVE"))
                            }.getOrDefault(AccountStatus.ACTIVE),
                            demoPassword = o.optString("demoPassword", "futureme")
                        )
                    )
                }
            }.ifEmpty { MockSeedData.defaultAccounts() }.toMutableList()
        }.getOrDefault(MockSeedData.defaultAccounts().toMutableList())
    }

    private fun persistAccounts() {
        val arr = JSONArray()
        accounts.forEach { a ->
            arr.put(JSONObject().apply {
                put("id", a.id)
                put("username", a.username)
                put("displayName", a.displayName)
                put("displayNameAr", a.displayNameAr)
                put("relation", a.relation)
                put("relationAr", a.relationAr)
                put("status", a.status.name)
                put("demoPassword", a.demoPassword)
            })
        }
        store.putString(KEY_ACCOUNTS, arr.toString())
    }

    private fun loadMessages(): MutableList<CapsuleMessage> {
        val raw = store.getString(KEY_MESSAGES) ?: return MockSeedData.defaultMessages(clock()).toMutableList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val voiceObj = o.optJSONObject("voiceMeta")
                    val voiceMeta = voiceObj?.let { v ->
                        val peaksArr = v.optJSONArray("waveformPeaks")
                        val peaks = if (peaksArr != null) {
                            List(peaksArr.length()) { idx -> peaksArr.optDouble(idx, 0.3).toFloat() }
                        } else emptyList()
                        VoiceRecordingMeta(
                            recordingId = v.getString("recordingId"),
                            durationSeconds = v.getInt("durationSeconds"),
                            localFilePath = v.optString("localFilePath").takeIf { it.isNotBlank() },
                            isSimulated = v.optBoolean("isSimulated", true),
                            waveformPeaks = peaks
                        )
                    }
                    add(
                        CapsuleMessage(
                            id = o.getString("id"),
                            ownerId = o.getString("ownerId"),
                            title = o.optString("title", ""),
                            content = o.optString("content", ""),
                            type = runCatching {
                                MessageType.valueOf(o.optString("type", "TEXT"))
                            }.getOrDefault(MessageType.TEXT),
                            createdAtMillis = o.getLong("createdAtMillis"),
                            deliveryAtMillis = o.getLong("deliveryAtMillis"),
                            status = runCatching {
                                DeliveryStatus.valueOf(o.optString("status", "UPCOMING"))
                            }.getOrDefault(DeliveryStatus.UPCOMING),
                            recipientId = o.optString("recipientId").takeIf { it.isNotBlank() },
                            recipientName = o.optString("recipientName").takeIf { it.isNotBlank() },
                            isMemory = o.optBoolean("isMemory", false),
                            voiceMeta = voiceMeta
                        )
                    )
                }
            }.toMutableList()
        }.getOrDefault(MockSeedData.defaultMessages(clock()).toMutableList())
    }

    private fun persistMessages() {
        val arr = JSONArray()
        messages.forEach { m ->
            arr.put(JSONObject().apply {
                put("id", m.id)
                put("ownerId", m.ownerId)
                put("title", m.title)
                put("content", m.content)
                put("type", m.type.name)
                put("createdAtMillis", m.createdAtMillis)
                put("deliveryAtMillis", m.deliveryAtMillis)
                put("status", m.status.name)
                put("recipientId", m.recipientId ?: "")
                put("recipientName", m.recipientName ?: "")
                put("isMemory", m.isMemory)
                m.voiceMeta?.let { v ->
                    put("voiceMeta", JSONObject().apply {
                        put("recordingId", v.recordingId)
                        put("durationSeconds", v.durationSeconds)
                        put("localFilePath", v.localFilePath ?: "")
                        put("isSimulated", v.isSimulated)
                        put("waveformPeaks", JSONArray(v.waveformPeaks))
                    })
                }
            })
        }
        store.putString(KEY_MESSAGES, arr.toString())
    }

    companion object {
        private const val KEY_ACTIVE_USER = "active_user_id"
        private const val KEY_ACCOUNTS = "accounts_json"
        private const val KEY_MESSAGES = "messages_json"
        private const val KEY_PREFS = "preferences_json"
    }
}
