package com.example.data.repository

import com.example.data.crypto.EnvelopeCrypto
import com.example.data.crypto.KeyVault
import com.example.data.mock.LocalMockDataStore
import com.example.data.model.AccountStatus
import com.example.data.model.UserAccount
import com.example.data.remote.ApiClient
import com.example.data.remote.ApiResult
import com.example.data.remote.PublicApi

class RemoteAuthRepository(
    private val apiClient: ApiClient,
    private val publicApi: PublicApi,
    private val keyVault: KeyVault,
    private val localFallback: LocalMockDataStore
) : AuthRepository {

    override fun getActiveAccount(): UserAccount? {
        val token = keyVault.getToken()
        val userId = keyVault.getUserId()
        val username = keyVault.getUsername()
        if (!token.isNullOrBlank() && !userId.isNullOrBlank() && !username.isNullOrBlank()) {
            val displayName = keyVault.getDisplayName() ?: username
            return UserAccount(
                id = userId,
                username = username,
                displayName = displayName,
                displayNameAr = displayName,
                relation = "Owner",
                relationAr = "المالك",
                status = AccountStatus.ACTIVE
            )
        }
        return localFallback.getActiveAccount()
    }

    override fun signIn(username: String, password: String): Result<UserAccount> {
        val cleanUser = username.trim()
        val remoteResult = publicApi.login(cleanUser, password)

        when (remoteResult) {
            is ApiResult.Success -> {
                val dto = remoteResult.data
                keyVault.saveSession(
                    token = dto.token,
                    userId = dto.user.id,
                    username = dto.user.username,
                    displayName = dto.user.displayName
                )

                // Unwrap or create encryption envelope
                try {
                    val envelopeJson = dto.keys?.envelope
                    if (!envelopeJson.isNullOrBlank()) {
                        val mek = EnvelopeCrypto.unwrapMek(
                            envelopeJson = envelopeJson,
                            password = password,
                            usernameLower = dto.user.username.lowercase()
                        )
                        keyVault.setMek(mek)
                    } else {
                        // Fresh account first sign in: create new MEK and store envelope
                        val newMek = EnvelopeCrypto.generateMek()
                        val newEnvelope = EnvelopeCrypto.wrapMek(
                            mek = newMek,
                            password = password,
                            usernameLower = dto.user.username.lowercase()
                        )
                        publicApi.putKeys(dto.token, password, newEnvelope)
                        keyVault.setMek(newMek)
                    }
                } catch (_: Exception) {
                    // Non-fatal on login; encryption key will be re-attempted on message access
                }

                val account = UserAccount(
                    id = dto.user.id,
                    username = dto.user.username,
                    displayName = dto.user.displayName,
                    displayNameAr = dto.user.displayName,
                    relation = "Owner",
                    relationAr = "المالك",
                    status = AccountStatus.ACTIVE
                )
                return Result.success(account)
            }

            is ApiResult.HttpError -> {
                // If remote rejected credentials, check local mock store (for offline/demo accounts)
                val localResult = localFallback.signIn(cleanUser, password)
                if (localResult.isSuccess) {
                    return localResult
                }
                return Result.failure(IllegalArgumentException(remoteResult.errorCode))
            }

            is ApiResult.NetworkError -> {
                // Offline or server unreachable: gracefully fall back to local store
                val localResult = localFallback.signIn(cleanUser, password)
                if (localResult.isSuccess) {
                    return localResult
                }
                return Result.failure(remoteResult.exception)
            }
        }
    }

    override fun signOut() {
        val token = keyVault.getToken()
        if (!token.isNullOrBlank()) {
            try {
                publicApi.logout(token, all = false)
            } catch (_: Exception) {
            }
        }
        keyVault.clear()
        localFallback.signOut()
    }

    override fun switchAccount(accountId: String): Result<UserAccount> {
        return localFallback.switchAccount(accountId)
    }
}
