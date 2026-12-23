package com.example.core.util

import android.content.Context
import com.example.core.localization.AppLanguage
import com.example.data.model.AppThemeStyle

/**
 * Lightweight synchronous preferences read on frame 1 of app launch so the animated
 * splash logo, window background, and initial language match the user's chosen theme
 * before the asynchronous repository finishes loading.
 */
object FuturityBootPrefs {
    private const val PREFS_NAME = "futurity_boot_prefs"
    private const val KEY_THEME_STYLE = "theme_style"
    private const val KEY_LANGUAGE = "language"

    fun loadThemeStyle(context: Context): AppThemeStyle? = runCatching {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_THEME_STYLE, null) ?: return null
        AppThemeStyle.entries.firstOrNull { it.name == raw }
    }.getOrNull()

    fun loadLanguage(context: Context): AppLanguage? = runCatching {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, null) ?: return null
        AppLanguage.entries.firstOrNull { it.name == raw }
    }.getOrNull()

    fun save(context: Context, themeStyle: AppThemeStyle, language: AppLanguage) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_THEME_STYLE, themeStyle.name)
                .putString(KEY_LANGUAGE, language.name)
                .apply()
        }
    }
}
