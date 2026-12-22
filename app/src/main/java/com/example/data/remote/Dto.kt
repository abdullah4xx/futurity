package com.example.data.remote

data class UserDto(
    val id: String,
    val username: String,
    val displayName: String,
    val createdAt: Long
)

data class SessionDto(
    val createdAt: Long,
    val expiresAt: Long,
    val platform: String
)

data class KeysDto(
    val version: Int,
    val envelope: String
)

data class LoginResponseDto(
    val user: UserDto,
    val token: String,
    val keys: KeysDto?,
    val session: SessionDto
)

data class ConfigDto(
    val privateBaseUrl: String,
    val minAppVersion: String
)

data class SettingsResponseDto(
    val settings: Map<String, Any?>,
    val version: Int,
    val updatedAt: Long?
)

data class SyncMessageDto(
    val id: String,
    val type: String,
    val status: String,
    val deliveryAt: Long,
    val deliveredAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    val rev: Int,
    val deleted: Boolean,
    val voiceBytes: Int?,
    val durationMs: Int?
)

data class SyncResponseDto(
    val serverTime: Long,
    val messages: List<SyncMessageDto>,
    val nextSince: Long,
    val hasMore: Boolean
)
