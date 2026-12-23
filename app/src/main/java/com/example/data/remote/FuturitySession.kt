package com.example.data.remote

import android.content.Context
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.core.crypto.FuturityCipher
import com.example.data.model.UserAccount
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.util.Locale

@Suppress("DEPRECATION") // The app plan explicitly uses AndroidX's encrypted preferences.
internal class FuturitySession(private val context: Context, internal val api: FuturityApi) {
    private val mutex = Mutex()
    private val securePrefs by lazy {
        val masterKey = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(context, "futurity_secure", masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
    }
    private var mek: ByteArray? = null
    private val _account = MutableStateFlow<UserAccount?>(null)
    val account: StateFlow<UserAccount?> = _account

    suspend fun storedSession(): Pair<String, String>? = withContext(Dispatchers.IO) {
        val owner = securePrefs.getString("owner", null) ?: return@withContext null
        val token = securePrefs.getString("token", null) ?: return@withContext null
        owner to token
    }

    suspend fun signIn(username: String, password: String): Result<UserAccount> = capture {
        mutex.withLock {
            val login = api.json(FuturityApi.PUBLIC_BASE, "/auth/login", "POST", body = JSONObject()
                .put("username", username.trim().lowercase(Locale.ROOT)).put("password", password).put("platform", "app"))
            val identity = login.account()
            val token = login.getString("token")
            val chars = password.toCharArray()
            var newlyOpened: ByteArray? = null
            try {
                var envelope = login.envelope()
                if (envelope == null) envelope = api.json(FuturityApi.PUBLIC_BASE, "/auth/me", token = token).envelope()
                if (envelope != null) {
                    val existing = envelope
                    newlyOpened = withContext(Dispatchers.Default) { FuturityCipher.unwrap(chars, identity.username, existing) }
                } else {
                    val generated = FuturityCipher.randomBytes(32)
                    newlyOpened = generated
                    val wrapped = withContext(Dispatchers.Default) { FuturityCipher.envelope(chars, identity.username, generated) }
                    api.json(FuturityApi.PUBLIC_BASE, "/auth/keys", "PUT", token,
                        JSONObject().put("current", password).put("keyEnvelope", wrapped))
                }
                withContext(Dispatchers.IO) {
                    val identityJson = JSONObject().put("user", login.getJSONObject("user")).toString()
                    val wrappedKey = Base64.encodeToString(newlyOpened, Base64.NO_WRAP)
                    val saved = securePrefs.edit()
                        .putString("owner", identity.id)
                        .putString("token", token)
                        .putString("identity", identityJson)
                        .putString("mek", wrappedKey)
                        .commit()
                    if (!saved) throw IOException("Could not save device session")
                }
                mek?.fill(0)
                mek = newlyOpened
                newlyOpened = null
                _account.value = identity
                identity
            } finally {
                newlyOpened?.fill(0)
                chars.fill('\u0000')
            }
        }
    }

    /**
     * Restores a signed-in device without the password: the identity and the device-wrapped message key
     * are kept in the encrypted store, so a cold start opens the app instead of asking to sign in again.
     */
    suspend fun restore(): UserAccount? = withContext(Dispatchers.IO) {
        val owner = securePrefs.getString("owner", null) ?: return@withContext null
        val token = securePrefs.getString("token", null) ?: return@withContext null
        val identity = securePrefs.getString("identity", null) ?: return@withContext null
        val wrapped = securePrefs.getString("mek", null) ?: return@withContext null
        if (token.isBlank()) return@withContext null
        val bytes = try { Base64.decode(wrapped, Base64.NO_WRAP) } catch (_: IllegalArgumentException) { null }
            ?: return@withContext null
        if (bytes.size != 32) { bytes.fill(0); return@withContext null }
        val account = try { JSONObject(identity).account() } catch (_: Exception) { null }
        if (account == null || account.id != owner) { bytes.fill(0); return@withContext null }
        mutex.withLock {
            mek?.fill(0)
            mek = bytes
            _account.value = account
        }
        account
    }

    suspend fun validateStoredSession() {
        val (_, token) = storedSession() ?: return
        try { api.json(FuturityApi.PUBLIC_BASE, "/auth/me", token = token) }
        catch (failure: ApiFailure) {
            if (failure.status == 401) clear(token) else throw failure
        }
        // No device-wrapped key: the existing session does not unlock a cold start.
    }

    suspend fun <T> withKey(owner: String, block: suspend (ByteArray) -> T): T {
        val copy = mutex.withLock {
            check(_account.value?.id == owner)
            checkNotNull(mek).copyOf()
        }
        return try { block(copy) } finally { copy.fill(0) }
    }

    suspend fun changePassword(current: String, newPassword: String): Result<Unit> = capture {
        mutex.withLock {
            val account = checkNotNull(_account.value)
            val (owner, token) = checkNotNull(storedSession())
            check(account.id == owner)
            val oldChars = current.toCharArray()
            val newChars = newPassword.toCharArray()
            try {
                val oldEnvelope = checkNotNull(api.json(FuturityApi.PUBLIC_BASE, "/auth/keys", token = token).envelope())
                val wrapped = withContext(Dispatchers.Default) {
                    val key = FuturityCipher.unwrap(oldChars, account.username, oldEnvelope)
                    try { FuturityCipher.envelope(newChars, account.username, key) } finally { key.fill(0) }
                }
                api.json(FuturityApi.PUBLIC_BASE, "/auth/password", "POST", token,
                    JSONObject().put("current", current).put("new", newPassword).put("keyEnvelope", wrapped))
            } finally {
                oldChars.fill('\u0000'); newChars.fill('\u0000')
            }
        }
    }

    suspend fun signOut(allDevices: Boolean = false) {
        val token = storedSession()?.second
        try {
            if (token != null) {
                val body = if (allDevices) JSONObject().put("all", true) else JSONObject()
                api.json(FuturityApi.PUBLIC_BASE, "/auth/logout", "POST", token, body)
            }
        } finally { clear(token) }
    }

    suspend fun deleteAccount(password: String): Result<Unit> = capture {
        mutex.withLock {
            val (_, token) = checkNotNull(storedSession())
            api.json(
                FuturityApi.PUBLIC_BASE,
                "/auth/delete",
                "POST",
                token,
                JSONObject().put("password", password)
            )
            mek?.fill(0)
            mek = null
            _account.value = null
            withContext(Dispatchers.IO) { securePrefs.edit().clear().commit() }
        }
    }

    suspend fun clear(expectedToken: String?) = mutex.withLock {
        val stored = storedSession()?.second
        if (stored != expectedToken) return@withLock
        mek?.fill(0)
        mek = null
        _account.value = null
        withContext(Dispatchers.IO) { securePrefs.edit().clear().commit() }
    }

    private fun JSONObject.account(): UserAccount = getJSONObject("user").let { user ->
        val username = user.getString("username")
        UserAccount(user.getString("id"), username, user.optString("displayName").ifBlank { username }, "", "", "", demoPassword = "")
    }

    private fun JSONObject.envelope(): JSONObject? =
        if (has("keys")) optJSONObject("keys")?.optJSONObject("envelope")
        else optJSONObject("envelope")

    private suspend inline fun <T> capture(operation: () -> T): Result<T> = try {
        Result.success(operation())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        Result.failure(failure)
    }
}
