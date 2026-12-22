package com.example.data.repository

import android.content.Context
import com.example.data.crypto.KeyVault
import com.example.data.mock.LocalMockDataStore
import com.example.data.mock.SharedPrefsKeyValueStore
import com.example.data.model.AppPreferences
import com.example.data.model.CapsuleMessage
import com.example.data.model.CapsuleStatistics
import com.example.data.model.StatsRange
import com.example.data.model.UserAccount
import com.example.data.remote.ApiClient
import com.example.data.remote.PublicApi

class RepositoryContainer(
    context: Context,
    private val localFallback: LocalMockDataStore = LocalMockDataStore(SharedPrefsKeyValueStore(context))
) : AuthRepository, FamilyRepository, MessageRepository, PreferencesRepository {

    private val apiClient = ApiClient()
    private val publicApi = PublicApi(apiClient)
    private val keyVault = KeyVault(context)

    private val authRepo = RemoteAuthRepository(
        apiClient = apiClient,
        publicApi = publicApi,
        keyVault = keyVault,
        localFallback = localFallback
    )

    init {
        val prefs = localFallback.loadPreferences()
        if (prefs.serverUrl.isNotBlank()) {
            apiClient.updateBaseUrls(prefs.serverUrl, null)
        }
    }

    // --- AuthRepository ---
    override fun getActiveAccount(): UserAccount? = authRepo.getActiveAccount()
    override fun signIn(username: String, password: String): Result<UserAccount> = authRepo.signIn(username, password)
    override fun signOut() = authRepo.signOut()
    override fun switchAccount(accountId: String): Result<UserAccount> = authRepo.switchAccount(accountId)

    // --- FamilyRepository ---
    override fun getMembers(): List<UserAccount> = localFallback.getMembers()
    override fun addMember(
        displayName: String,
        username: String,
        relation: String,
        demoPassword: String
    ): Result<UserAccount> = localFallback.addMember(displayName, username, relation, demoPassword)

    override fun updateMember(accountId: String, displayName: String, relation: String): Result<UserAccount> =
        localFallback.updateMember(accountId, displayName, relation)

    override fun setMemberActive(accountId: String, active: Boolean): Result<UserAccount> =
        localFallback.setMemberActive(accountId, active)

    // --- MessageRepository ---
    override fun getMessagesForOwner(ownerId: String): List<CapsuleMessage> =
        localFallback.getMessagesForOwner(ownerId)

    override fun saveMessage(message: CapsuleMessage): CapsuleMessage =
        localFallback.saveMessage(message)

    override fun deleteMessage(ownerId: String, messageId: String): Boolean =
        localFallback.deleteMessage(ownerId, messageId)

    override fun clearMessagesForOwner(ownerId: String) =
        localFallback.clearMessagesForOwner(ownerId)

    override fun computeStatistics(ownerId: String, range: StatsRange, nowMillis: Long): CapsuleStatistics =
        localFallback.computeStatistics(ownerId, range, nowMillis)

    // --- PreferencesRepository ---
    override fun loadPreferences(): AppPreferences = localFallback.loadPreferences()

    override fun savePreferences(preferences: AppPreferences) {
        if (preferences.serverUrl.isNotBlank()) {
            apiClient.updateBaseUrls(preferences.serverUrl, null)
        }
        localFallback.savePreferences(preferences)
    }
}
