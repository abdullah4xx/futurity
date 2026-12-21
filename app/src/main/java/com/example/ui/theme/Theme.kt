package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.core.localization.stringsFor

private val FutureMeDarkColorScheme = darkColorScheme(
    primary = FmColors.GoldPrimary,
    onPrimary = FmColors.OnGold,
    primaryContainer = FmColors.GoldContainer,
    onPrimaryContainer = FmColors.GoldLight,
    secondary = FmColors.GoldMuted,
    onSecondary = FmColors.TextPrimary,
    secondaryContainer = FmColors.SurfaceMuted,
    onSecondaryContainer = FmColors.TextPrimary,
    tertiary = FmColors.GoldLight,
    onTertiary = FmColors.OnGold,
    background = FmColors.BackgroundPrimary,
    onBackground = FmColors.TextPrimary,
    surface = FmColors.SurfacePrimary,
    onSurface = FmColors.TextPrimary,
    surfaceVariant = FmColors.SurfaceMuted,
    onSurfaceVariant = FmColors.TextSecondary,
    surfaceContainerLowest = FmColors.BackgroundPrimary,
    surfaceContainerLow = FmColors.BackgroundSecondary,
    surfaceContainer = FmColors.SurfacePrimary,
    surfaceContainerHigh = FmColors.SurfaceElevated,
    surfaceContainerHighest = FmColors.SurfaceMuted,
    outline = FmColors.GoldBorder,
    outlineVariant = FmColors.Divider,
    error = FmColors.Error,
    onError = FmColors.OnGold,
    errorContainer = FmColors.ErrorContainer,
    onErrorContainer = FmColors.Error,
    scrim = FmColors.Scrim
)

@Composable
fun FutureMeTheme(
    language: AppLanguage = AppLanguage.EN,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val typography = futureMeTypography(language)
    val strings = stringsFor(language)

    CompositionLocalProvider(
        LocalAppLanguage provides language,
        LocalAppStrings provides strings,
        LocalReducedMotion provides reducedMotion,
        LocalLayoutDirection provides layoutDirection
    ) {
        MaterialTheme(
            colorScheme = FutureMeDarkColorScheme,
            typography = typography,
            shapes = FmShapes,
            content = content
        )
    }
}
