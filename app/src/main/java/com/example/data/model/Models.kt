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

data class AppPreferences(
    val language: AppLanguage = AppLanguage.EN,
    val themeStyle: AppThemeStyle = AppThemeStyle.BLACK_GOLD,
    val goldenRainEnabled: Boolean = true,
    val rainIntensity: RainIntensity = RainIntensity.BALANCED,
    val reducedMotion: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val upcomingRemindersEnabled: Boolean = true,
    val hasCompletedOnboarding: Boolean = false
)
