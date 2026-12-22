package com.example.data.repository

import com.example.data.model.AppPreferences
import com.example.data.model.CapsuleMessage
import com.example.data.model.CapsuleStatistics
import com.example.data.model.StatsRange
import com.example.data.model.UserAccount

/**
 * Clean frontend repository contracts.
 * Backend agent can implement these interfaces against real APIs without modifying UI screens.
 */
interface AuthRepository {
    fun getActiveAccount(): UserAccount?
    fun signIn(username: String, password: String): Result<UserAccount>
    fun signOut()
    fun switchAccount(accountId: String): Result<UserAccount>
}

interface FamilyRepository {
    fun getMembers(): List<UserAccount>
    fun addMember(
        displayName: String,
        username: String,
        relation: String,
        demoPassword: String
    ): Result<UserAccount>
    fun updateMember(accountId: String, displayName: String, relation: String): Result<UserAccount>
    fun setMemberActive(accountId: String, active: Boolean): Result<UserAccount>
}

interface MessageRepository {
    fun getMessagesForOwner(ownerId: String): List<CapsuleMessage>
    fun saveMessage(message: CapsuleMessage): CapsuleMessage
    fun deleteMessage(ownerId: String, messageId: String): Boolean
    fun clearMessagesForOwner(ownerId: String)
    fun computeStatistics(ownerId: String, range: StatsRange, nowMillis: Long): CapsuleStatistics
}

interface PreferencesRepository {
    fun loadPreferences(): AppPreferences
    fun savePreferences(preferences: AppPreferences)
}

/** Simple storage abstraction so local persistence works cleanly on Android and in JVM tests. */
interface LocalKeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String?)
}
