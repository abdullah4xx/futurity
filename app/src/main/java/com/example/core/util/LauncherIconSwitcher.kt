package com.example.core.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.example.data.model.AppThemeStyle

/**
 * Switches the Android launcher icon alias so the home-screen Futurity logo matches
 * the palette chosen inside Settings. Only mutates components when a change is needed
 * to avoid unnecessary launcher refreshes.
 */
object LauncherIconSwitcher {
    private val aliasByTheme = mapOf(
        AppThemeStyle.BLACK_GOLD to "com.example.LauncherBlackGold",
        AppThemeStyle.WHITE_GOLD to "com.example.LauncherWhiteGold",
        AppThemeStyle.SILVER_BLACK to "com.example.LauncherSilverBlack",
        AppThemeStyle.WHITE_SILVER to "com.example.LauncherWhiteSilver"
    )

    fun apply(context: Context, themeStyle: AppThemeStyle) {
        val appContext = context.applicationContext
        val pm = appContext.packageManager
        val targetClass = aliasByTheme[themeStyle] ?: return
        val packageName = appContext.packageName

        runCatching {
            aliasByTheme.forEach { (_, className) ->
                val component = ComponentName(packageName, className)
                val desiredState = if (className == targetClass) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                }
                val currentState = pm.getComponentEnabledSetting(component)
                val effectivelyEnabled = currentState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                    (currentState == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT &&
                        className == aliasByTheme[AppThemeStyle.BLACK_GOLD])
                val shouldEnable = desiredState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED

                if (effectivelyEnabled != shouldEnable) {
                    pm.setComponentEnabledSetting(
                        component,
                        desiredState,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
        }
    }
}
