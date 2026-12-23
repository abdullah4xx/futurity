package com.example.core.util

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Hardware-backed encrypted credential store enabling one-tap biometric sign-in
 * without retyping username and password on subsequent logins.
 *
 * Stored separately from the active session store so signing out preserves the
 * saved fingerprint unlock until the user explicitly removes it.
 */
@Suppress("DEPRECATION") // Matches FuturitySession's AndroidX EncryptedSharedPreferences setup.
class BiometricCredentialStore(context: Context) {

    private val appContext = context.applicationContext

    private val prefs by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                appContext,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrNull()
    }

    fun getSavedUsername(): String? = runCatching {
        val store = prefs ?: return null
        val user = store.getString(KEY_USERNAME, null)?.trim().orEmpty()
        val pass = store.getString(KEY_PASSWORD, null).orEmpty()
        if (user.isNotEmpty() && pass.isNotEmpty()) user else null
    }.getOrNull()

    fun matches(username: String, password: String): Boolean {
        val cleanUser = username.trim()
        val stored = read() ?: return false
        return stored.first.equals(cleanUser, ignoreCase = true) && stored.second == password
    }

    fun save(username: String, password: String): Boolean {
        val cleanUser = username.trim()
        if (cleanUser.isEmpty() || password.isEmpty()) return false
        return runCatching {
            val store = prefs ?: return false
            store.edit()
                .putString(KEY_USERNAME, cleanUser)
                .putString(KEY_PASSWORD, password)
                .commit()
        }.getOrDefault(false)
    }

    fun read(): Pair<String, String>? = runCatching {
        val store = prefs ?: return null
        val user = store.getString(KEY_USERNAME, null)?.trim().orEmpty()
        val pass = store.getString(KEY_PASSWORD, null).orEmpty()
        if (user.isNotEmpty() && pass.isNotEmpty()) user to pass else null
    }.getOrNull()

    fun clear() {
        runCatching {
            prefs?.edit()?.clear()?.apply()
        }
    }

    private companion object {
        const val PREFS_NAME = "futurity_bio_creds"
        const val KEY_USERNAME = "bio_username"
        const val KEY_PASSWORD = "bio_password"
    }
}
