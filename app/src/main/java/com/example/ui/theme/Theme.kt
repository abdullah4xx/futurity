package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.core.localization.stringsFor
import com.example.data.model.AppThemeStyle

val LocalFmPalette = staticCompositionLocalOf { BlackGoldPalette }
val LocalUseSystemFont = staticCompositionLocalOf { false }

private fun FmPalette.toMaterialColorScheme(): ColorScheme = if (isLight) {
    lightColorScheme(
        primary = accentPrimary,
        onPrimary = onAccent,
        primaryContainer = accentContainer,
        onPrimaryContainer = accentLight,
        secondary = accentMuted,
        onSecondary = textPrimary,
        secondaryContainer = surfaceMuted,
        onSecondaryContainer = textPrimary,
        tertiary = accentLight,
        onTertiary = onAccent,
        background = backgroundPrimary,
        onBackground = textPrimary,
        surface = surfacePrimary,
        onSurface = textPrimary,
        surfaceVariant = surfaceMuted,
        onSurfaceVariant = textSecondary,
        surfaceContainerLowest = backgroundPrimary,
        surfaceContainerLow = backgroundSecondary,
        surfaceContainer = surfacePrimary,
        surfaceContainerHigh = surfaceElevated,
        surfaceContainerHighest = surfaceMuted,
        outline = accentBorder,
        outlineVariant = divider,
        error = error,
        onError = onAccent,
        errorContainer = errorContainer,
        onErrorContainer = error,
        scrim = scrim
    )
} else {
    darkColorScheme(
        primary = accentPrimary,
        onPrimary = onAccent,
        primaryContainer = accentContainer,
        onPrimaryContainer = accentLight,
        secondary = accentMuted,
        onSecondary = textPrimary,
        secondaryContainer = surfaceMuted,
        onSecondaryContainer = textPrimary,
        tertiary = accentLight,
        onTertiary = onAccent,
        background = backgroundPrimary,
        onBackground = textPrimary,
        surface = surfacePrimary,
        onSurface = textPrimary,
        surfaceVariant = surfaceMuted,
        onSurfaceVariant = textSecondary,
        surfaceContainerLowest = backgroundPrimary,
        surfaceContainerLow = backgroundSecondary,
        surfaceContainer = surfacePrimary,
        surfaceContainerHigh = surfaceElevated,
        surfaceContainerHighest = surfaceMuted,
        outline = accentBorder,
        outlineVariant = divider,
        error = error,
        onError = onAccent,
        errorContainer = errorContainer,
        onErrorContainer = error,
        scrim = scrim
    )
}

@Composable
fun FutureMeTheme(
    language: AppLanguage = AppLanguage.EN,
    reducedMotion: Boolean = false,
    themeStyle: AppThemeStyle = AppThemeStyle.BLACK_GOLD,
    useSystemFont: Boolean = false,
    content: @Composable () -> Unit
) {
    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val typography = futureMeTypography(language, useSystemFont)
    val strings = stringsFor(language)
    val palette = fmPaletteFor(themeStyle)

    CompositionLocalProvider(
        LocalAppLanguage provides language,
        LocalAppStrings provides strings,
        LocalReducedMotion provides reducedMotion,
        LocalFmPalette provides palette,
        LocalUseSystemFont provides useSystemFont,
        LocalLayoutDirection provides layoutDirection
    ) {
        MaterialTheme(
            colorScheme = palette.toMaterialColorScheme(),
            typography = typography,
            shapes = FmShapes,
            content = content
        )
    }
}
