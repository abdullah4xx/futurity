package com.example.data.crypto

import android.content.Context
import android.content.SharedPreferences

class KeyVault(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("futureme_vault", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_AUTH_TOKEN = "auth_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USERNAME = "username"
        private const val KEY_DISPLAY_NAME = "display_name"
    }

    @Volatile
    private var inMemoryMek: ByteArray? = null

    fun saveSession(token: String, userId: String, username: String, displayName: String) {
        prefs.edit()
            .putString(KEY_AUTH_TOKEN, token)
            .putString(KEY_USER_ID, userId)
            .putString(KEY_USERNAME, username)
            .putString(KEY_DISPLAY_NAME, displayName)
            .apply()
    }

    fun getToken(): String? = prefs.getString(KEY_AUTH_TOKEN, null)
    fun getUserId(): String? = prefs.getString(KEY_USER_ID, null)
    fun getUsername(): String? = prefs.getString(KEY_USERNAME, null)
    fun getDisplayName(): String? = prefs.getString(KEY_DISPLAY_NAME, null)

    fun setMek(mek: ByteArray) {
        inMemoryMek = mek.clone()
    }

    fun getMek(): ByteArray? = inMemoryMek?.clone()

    fun clear() {
        inMemoryMek = null
        prefs.edit().clear().apply()
    }
}
