package com.example.data.model

import com.example.core.localization.AppLanguage

enum class AccountStatus {
    ACTIVE,
    INACTIVE
}

enum class MessageType {
    TEXT,
    VOICE
}

enum class DeliveryStatus {
    UPCOMING,
    DELIVERED,
    DRAFT
}

enum class RainIntensity(val particleFactor: Float) {
    SUBTLE(0.55f),
    BALANCED(1.0f),
    EXPRESSIVE(1.55f)
}

enum class AppThemeStyle(val testKey: String) {
    BLACK_GOLD("black_gold"),
    WHITE_GOLD("white_gold"),
    SILVER_BLACK("silver_black"),
    WHITE_SILVER("white_silver")
}

enum class StatsRange(val days: Int?) {
    ALL_TIME(null),
    YEAR(365),
    QUARTER(90)
}

enum class MessageSort {
    SOONEST,
    LATEST
}

data class UserAccount(
    val id: String,
    val username: String,
    val displayName: String,
    val displayNameAr: String,
    val relation: String,
    val relationAr: String,
    val status: AccountStatus = AccountStatus.ACTIVE,
    /** Frontend demo credential only — backend auth will replace this entirely. */
    val demoPassword: String = "futureme"
) {
    fun localizedName(language: AppLanguage): String =
        if (language == AppLanguage.AR && displayNameAr.isNotBlank()) displayNameAr else displayName

    fun localizedRelation(language: AppLanguage): String =
        if (language == AppLanguage.AR && relationAr.isNotBlank()) relationAr else relation
}

data class InviteCodeItem(
    val id: String,
    /** The plaintext code. Only a code that was just created carries it: the server prints a code once. */
    val code: String = "",
    /** What the server keeps for the list, e.g. FM-7K3Q-****. It cannot be redeemed and cannot be copied. */
    val hint: String = "",
    val note: String = "",
    val maxUses: Int = 1,
    val uses: Int = 0,
    val usedBy: String? = null,
    val usedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val expiresAt: Long? = null,
    val revokedAt: Long? = null
) {
    val isRevoked: Boolean get() = revokedAt != null
    val isUsed: Boolean get() = uses >= maxUses
    val isExpired: Boolean get() = expiresAt != null && System.currentTimeMillis() > expiresAt
    val isAvailable: Boolean get() = !isRevoked && !isUsed && !isExpired

    /** The row shows the plaintext when there is one, the masked hint otherwise. */
    val displayCode: String get() = code.ifBlank { hint }

    /** Only a code this device just created can be copied or shared. */
    val canReveal: Boolean get() = code.isNotBlank()
}

data class VoiceRecordingMeta(
    val recordingId: String,
    val durationSeconds: Int,
    val localFilePath: String? = null,
    val isSimulated: Boolean = true,
    val waveformPeaks: List<Float> = emptyList()
)

data class CapsuleMessage(
    val id: String,
    val ownerId: String,
    val title: String,
    val content: String,
    val type: MessageType,
    val createdAtMillis: Long,
    val deliveryAtMillis: Long,
    val status: DeliveryStatus,
    val recipientId: String? = null,
    val recipientName: String? = null,
    val isMemory: Boolean = false,
    val voiceMeta: VoiceRecordingMeta? = null
)

data class MemoryEntry(
    val id: String,
    val ownerId: String,
    val title: String,
    val content: String,
    val dateMillis: Long
)

data class CapsuleStatistics(
    val totalMessages: Int,
    val voiceRecordings: Int,
    val memories: Int,
    val upcomingCount: Int,
    val deliveredCount: Int,
    val draftCount: Int,
    val monthlyActivity: List<MonthlyActivityPoint>
)

data class MonthlyActivityPoint(
    val monthIndex: Int,
    val count: Int
)

enum class DeliveryChannel(val testKey: String) {
    EMAIL("email"),
    WHATSAPP("whatsapp"),
    TELEGRAM("telegram")
}

enum class BackupFrequency(val testKey: String) {
    OFF("off"),
    DAILY("daily"),
    WEEKLY("weekly"),
    MONTHLY("monthly")
}

data class AppPreferences(
    val language: AppLanguage = AppLanguage.EN,
    val themeStyle: AppThemeStyle = AppThemeStyle.BLACK_GOLD,
    val goldenRainEnabled: Boolean = true,
    val rainIntensity: RainIntensity = RainIntensity.BALANCED,
    val reducedMotion: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val upcomingRemindersEnabled: Boolean = true,
    val hasCompletedOnboarding: Boolean = false,
    // Contact & future delivery channel preferences (frontend ready for backend integration)
    val contactEmail: String = "",
    val whatsappPhone: String = "",
    val telegramHandle: String = "",
    val primaryDeliveryChannel: DeliveryChannel = DeliveryChannel.EMAIL,
    val enableBackupChannelFallback: Boolean = true,
    // Account cloud backup preferences (WhatsApp Drive-style frontend state)
    val backupAccountEmail: String = "",
    val backupFrequency: BackupFrequency = BackupFrequency.WEEKLY,
    val backupIncludeVoice: Boolean = true,
    val backupWifiOnly: Boolean = true,
    val backupEncrypted: Boolean = true,
    val lastBackupAtMillis: Long = 0L,
    // Single-user Profile & Account Security preferences (frontend ready for backend)
    val profileName: String = "",
    val profileUsername: String = "",
    val profileBio: String = "",
    val profileAvatarPath: String = "",
    val profileAvatarDataUrl: String = "",
    val linkedAccountEmail: String = "",
    val linkedAuthProvider: String = "",
    val vaultLockEnabled: Boolean = false,
    val accountPassword: String = "",
    // Custom backend connection settings (frontend ready for user's backend)
    val serverUrl: String = "",
    val serverPassword: String = "",
    // App update preferences
    val updateNotificationsEnabled: Boolean = true,
    val lastUpdateCheckAtMillis: Long = 0L,
    // Typography preference (false = app signature fonts, true = device default system font)
    val useSystemFont: Boolean = false
)

data class BackendHealth(
    val reachable: Boolean,
    val publicUrl: String,
    val latencyMs: Long = 0L,
    val privateBaseUrl: String = "",
    val minAppVersion: String = "",
    val errorCode: String? = null
)

/**
 * The one answer to "is this device connected?", shared by every screen that asks.
 *
 * It is built from two facts the app can check for itself: whether a session is stored, and
 * whether the server answers. A screen that renders its own guess (a blank preference, a stale
 * flag) is how Settings came to say "Not connected" while the connection page said "Connected".
 */
data class ConnectionState(
    val signedIn: Boolean = false,
    val reachable: Boolean = false,
    val latencyMs: Long = 0L,
    val publicUrl: String = "",
    val privateBaseUrl: String = "",
    val checking: Boolean = false,
    val checkedAt: Long = 0L,
    val errorCode: String? = null
) {
    /** Signed in and the server answers: the app can do anything a signed-in person can do. */
    val connected: Boolean get() = signedIn && reachable
}

data class TelegramLinkStatus(
    val linked: Boolean,
    val tgUsername: String = "",
    val linkedAt: Long = 0L
)

data class TelegramLinkCode(
    val code: String,
    val deepLink: String,
    val expiresAt: Long
)


/** Why a voice capsule could not be handed to the player, so the card can say something true. */
enum class VoiceOpenState { READY, PENDING, MISSING, FAILED }

data class VoiceOpenResult(val state: VoiceOpenState, val bytes: ByteArray? = null)
