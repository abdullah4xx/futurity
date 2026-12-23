package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.data.model.AppThemeStyle

/**
 * FutureMe centralized default matte-black and restrained antique gold color tokens.
 */
object FmColors {
    val BackgroundPrimary = Color(0xFF000000)
    val BackgroundSecondary = Color(0xFF080808)
    val SurfacePrimary = Color(0xFF101010)
    val SurfaceElevated = Color(0xFF161616)
    val SurfaceMuted = Color(0xFF1C1C1C)

    val GoldPrimary = Color(0xFFD6AF62)
    val GoldLight = Color(0xFFE8C77D)
    val GoldMuted = Color(0xFF987744)
    val GoldBorder = Color(0xFFA8894F)
    val GoldContainer = Color(0xFF14110B)

    val TextPrimary = Color(0xFFF2F0EA)
    val TextSecondary = Color(0xFFA5A39D)
    val TextMuted = Color(0xFF6D6B67)
    val OnGold = Color(0xFF0A0805)

    val Error = Color(0xFFD16B6B)
    val ErrorContainer = Color(0xFF1A0F0F)
    val Success = Color(0xFFA8B98C)
    val SuccessContainer = Color(0xFF11150E)
    val Divider = Color(0xFF242424)
    val Scrim = Color(0xC8000000)
}

@Immutable
data class FmPalette(
    val style: AppThemeStyle,
    val isLight: Boolean,
    val isSilver: Boolean,
    val backgroundPrimary: Color,
    val backgroundSecondary: Color,
    val backdropTop: Color,
    val backdropMid: Color,
    val backdropBottom: Color,
    val grainTint: Color,
    val surfacePrimary: Color,
    val surfaceElevated: Color,
    val surfaceMuted: Color,
    val accentPrimary: Color,
    val accentLight: Color,
    val accentMuted: Color,
    val accentBorder: Color,
    val accentContainer: Color,
    val accentSpecular: Color,
    val accentDeep: Color,
    val metallicSweep: List<Color>,
    val titleGradient: List<Color>,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val onAccent: Color,
    val error: Color,
    val errorContainer: Color,
    val divider: Color,
    val scrim: Color,
    val speedDialScrim: Color,
    val pillTrackFill: Color,
    val pillCapTopFill: Color,
    val pillCapBotFill: Color,
    val pillBorderDim: Color,
    val pillBorderMid: Color,
    val pillBorderBright: Color,
    val lockFillTop: Color,
    val lockFillTopLocked: Color,
    val lockFillBot: Color,
    val rainShades: List<Color>,
    val previewBgSwatch: Color,
    val previewAccentSwatch: Color
)

val BlackGoldPalette = FmPalette(
    style = AppThemeStyle.BLACK_GOLD,
    isLight = false,
    isSilver = false,
    backgroundPrimary = Color(0xFF000000),
    backgroundSecondary = Color(0xFF080808),
    backdropTop = Color(0xFF0A0A09),
    backdropMid = Color(0xFF050505),
    backdropBottom = Color(0xFF020202),
    grainTint = Color(0xFFF2F0EA).copy(alpha = 0.024f),
    surfacePrimary = Color(0xFF101010),
    surfaceElevated = Color(0xFF161616),
    surfaceMuted = Color(0xFF1C1C1C),
    accentPrimary = Color(0xFFD6AF62),
    accentLight = Color(0xFFE8C77D),
    accentMuted = Color(0xFF987744),
    accentBorder = Color(0xFFA8894F),
    accentContainer = Color(0xFF14110B),
    accentSpecular = Color(0xFFFFF1C2),
    accentDeep = Color(0xFF9A732E),
    metallicSweep = listOf(
        Color(0xFF9C762F),
        Color(0xFFD9B262),
        Color(0xFFFFF1C2),
        Color(0xFFE7C574),
        Color(0xFF9A732E)
    ),
    titleGradient = listOf(
        Color(0xFFFFF2C6),
        Color(0xFFE7C574),
        Color(0xFFC49945)
    ),
    textPrimary = Color(0xFFF2F0EA),
    textSecondary = Color(0xFFA5A39D),
    textMuted = Color(0xFF6D6B67),
    onAccent = Color(0xFF0A0805),
    error = Color(0xFFD16B6B),
    errorContainer = Color(0xFF1A0F0F),
    divider = Color(0xFF242424),
    scrim = Color(0xC8000000),
    speedDialScrim = Color.Black.copy(alpha = 0.84f),
    pillTrackFill = Color(0xFF0C0B0A).copy(alpha = 0.90f),
    pillCapTopFill = Color(0xFF1A1713).copy(alpha = 0.97f),
    pillCapBotFill = Color(0xFF0D0C0A).copy(alpha = 0.99f),
    pillBorderDim = Color(0xFF604F31),
    pillBorderMid = Color(0xFF927848),
    pillBorderBright = Color(0xFFDAB96D),
    lockFillTop = Color(0xFF231E15).copy(alpha = 0.98f),
    lockFillTopLocked = Color(0xFF2D2518).copy(alpha = 0.98f),
    lockFillBot = Color(0xFF0E0D0B).copy(alpha = 0.98f),
    rainShades = listOf(
        Color(0xFF9C7B32),
        Color(0xFFC9A44C),
        Color(0xFFE5C46D),
        Color(0xFFFFF0BD)
    ),
    previewBgSwatch = Color(0xFF080808),
    previewAccentSwatch = Color(0xFFD6AF62)
)

val WhiteGoldPalette = FmPalette(
    style = AppThemeStyle.WHITE_GOLD,
    isLight = true,
    isSilver = false,
    backgroundPrimary = Color(0xFFFAF7F0),
    backgroundSecondary = Color(0xFFF3EDE0),
    backdropTop = Color(0xFFFDFBF7),
    backdropMid = Color(0xFFF7F2E7),
    backdropBottom = Color(0xFFEFE8D8),
    grainTint = Color(0xFF6B5A3E).copy(alpha = 0.022f),
    surfacePrimary = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF4EFE3),
    surfaceMuted = Color(0xFFEAE2D1),
    accentPrimary = Color(0xFFB58833),
    accentLight = Color(0xFF8A631B),
    accentMuted = Color(0xFF9A7A42),
    accentBorder = Color(0xFFC69E4E),
    accentContainer = Color(0xFFF7EEDB),
    accentSpecular = Color(0xFFFFEBA6),
    accentDeep = Color(0xFF7B5718),
    metallicSweep = listOf(
        Color(0xFF7D5919),
        Color(0xFFB88A34),
        Color(0xFFFFE89E),
        Color(0xFFC6983F),
        Color(0xFF7B5718)
    ),
    titleGradient = listOf(
        Color(0xFF7E5A1A),
        Color(0xFFB58833),
        Color(0xFFD4A850)
    ),
    textPrimary = Color(0xFF1C1914),
    textSecondary = Color(0xFF5D564A),
    textMuted = Color(0xFF8F8677),
    onAccent = Color(0xFFFFFFFF),
    error = Color(0xFFB84747),
    errorContainer = Color(0xFFFCECEC),
    divider = Color(0xFFE0D7C5),
    scrim = Color(0xB8FAF7F0),
    speedDialScrim = Color(0xFFF8F4EA).copy(alpha = 0.90f),
    pillTrackFill = Color(0xFFFFFDFA).copy(alpha = 0.95f),
    pillCapTopFill = Color(0xFFFBF5E8).copy(alpha = 0.99f),
    pillCapBotFill = Color(0xFFF2E9D6).copy(alpha = 0.99f),
    pillBorderDim = Color(0xFFD4C5A3),
    pillBorderMid = Color(0xFFC5A25C),
    pillBorderBright = Color(0xFFA87D28),
    lockFillTop = Color(0xFFF9F3E6).copy(alpha = 0.98f),
    lockFillTopLocked = Color(0xFFF4E8CE).copy(alpha = 0.98f),
    lockFillBot = Color(0xFFEFE6D4).copy(alpha = 0.98f),
    rainShades = listOf(
        Color(0xFF8F6A23),
        Color(0xFFB58833),
        Color(0xFFD1A64D),
        Color(0xFFE5C46D)
    ),
    previewBgSwatch = Color(0xFFFAF7F0),
    previewAccentSwatch = Color(0xFFC89B3C)
)

val SilverBlackPalette = FmPalette(
    style = AppThemeStyle.SILVER_BLACK,
    isLight = false,
    isSilver = true,
    backgroundPrimary = Color(0xFF000000),
    backgroundSecondary = Color(0xFF08090B),
    backdropTop = Color(0xFF0A0B0D),
    backdropMid = Color(0xFF050507),
    backdropBottom = Color(0xFF020203),
    grainTint = Color(0xFFE8EDF3).copy(alpha = 0.024f),
    surfacePrimary = Color(0xFF101114),
    surfaceElevated = Color(0xFF16181C),
    surfaceMuted = Color(0xFF1E2127),
    accentPrimary = Color(0xFFC8CFD8),
    accentLight = Color(0xFFE6ECF2),
    accentMuted = Color(0xFF7E8693),
    accentBorder = Color(0xFF939BA8),
    accentContainer = Color(0xFF15181D),
    accentSpecular = Color(0xFFFFFFFF),
    accentDeep = Color(0xFF666E7A),
    metallicSweep = listOf(
        Color(0xFF69707B),
        Color(0xFFB9C1CC),
        Color(0xFFFFFFFF),
        Color(0xFFD1D8E0),
        Color(0xFF626973)
    ),
    titleGradient = listOf(
        Color(0xFFFFFFFF),
        Color(0xFFD5DCE4),
        Color(0xFF98A1AE)
    ),
    textPrimary = Color(0xFFF2F4F8),
    textSecondary = Color(0xFF9FA6B3),
    textMuted = Color(0xFF666D78),
    onAccent = Color(0xFF08090B),
    error = Color(0xFFD16B6B),
    errorContainer = Color(0xFF1A0F0F),
    divider = Color(0xFF252830),
    scrim = Color(0xC8000000),
    speedDialScrim = Color.Black.copy(alpha = 0.84f),
    pillTrackFill = Color(0xFF0B0C0E).copy(alpha = 0.90f),
    pillCapTopFill = Color(0xFF181A1F).copy(alpha = 0.97f),
    pillCapBotFill = Color(0xFF0C0D10).copy(alpha = 0.99f),
    pillBorderDim = Color(0xFF474D57),
    pillBorderMid = Color(0xFF7C8491),
    pillBorderBright = Color(0xFFD6DDE6),
    lockFillTop = Color(0xFF1A1D22).copy(alpha = 0.98f),
    lockFillTopLocked = Color(0xFF252930).copy(alpha = 0.98f),
    lockFillBot = Color(0xFF0D0E11).copy(alpha = 0.98f),
    rainShades = listOf(
        Color(0xFF747C88),
        Color(0xFFA6AEB9),
        Color(0xFFD3DAE3),
        Color(0xFFFFFFFF)
    ),
    previewBgSwatch = Color(0xFF08090B),
    previewAccentSwatch = Color(0xFFD0D7E0)
)

val WhiteSilverPalette = FmPalette(
    style = AppThemeStyle.WHITE_SILVER,
    isLight = true,
    isSilver = true,
    backgroundPrimary = Color(0xFFF7F8FA),
    backgroundSecondary = Color(0xFFEEF1F5),
    backdropTop = Color(0xFFFCFDFF),
    backdropMid = Color(0xFFF4F6F9),
    backdropBottom = Color(0xFFEBEFF5),
    grainTint = Color(0xFF4D5562).copy(alpha = 0.020f),
    surfacePrimary = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF0F2F6),
    surfaceMuted = Color(0xFFE4E8EE),
    accentPrimary = Color(0xFF6E7785),
    accentLight = Color(0xFF4B5360),
    accentMuted = Color(0xFF8C95A2),
    accentBorder = Color(0xFF9EA6B2),
    accentContainer = Color(0xFFEBEEF3),
    accentSpecular = Color(0xFFF5F8FC),
    accentDeep = Color(0xFF474F5B),
    metallicSweep = listOf(
        Color(0xFF4B535F),
        Color(0xFF8A93A1),
        Color(0xFFF2F5FA),
        Color(0xFFA1AAB8),
        Color(0xFF4B535F)
    ),
    titleGradient = listOf(
        Color(0xFF444C58),
        Color(0xFF737C8A),
        Color(0xFF9BA4B2)
    ),
    textPrimary = Color(0xFF16191E),
    textSecondary = Color(0xFF525965),
    textMuted = Color(0xFF868E9B),
    onAccent = Color(0xFFFFFFFF),
    error = Color(0xFFB84747),
    errorContainer = Color(0xFFFCECEC),
    divider = Color(0xFFD8DEE7),
    scrim = Color(0xB8F7F8FA),
    speedDialScrim = Color(0xFFF4F6FA).copy(alpha = 0.90f),
    pillTrackFill = Color(0xFFFFFFFF).copy(alpha = 0.95f),
    pillCapTopFill = Color(0xFFF4F6F9).copy(alpha = 0.99f),
    pillCapBotFill = Color(0xFFE7EBF1).copy(alpha = 0.99f),
    pillBorderDim = Color(0xFFC5CCD6),
    pillBorderMid = Color(0xFF969FAD),
    pillBorderBright = Color(0xFF5D6673),
    lockFillTop = Color(0xFFF2F4F8).copy(alpha = 0.98f),
    lockFillTopLocked = Color(0xFFE5E9F0).copy(alpha = 0.98f),
    lockFillBot = Color(0xFFE9ECF2).copy(alpha = 0.98f),
    rainShades = listOf(
        Color(0xFF5E6774),
        Color(0xFF838C9A),
        Color(0xFFA9B2BF),
        Color(0xFFD1D7E0)
    ),
    previewBgSwatch = Color(0xFFF7F8FA),
    previewAccentSwatch = Color(0xFF9AA3B0)
)

fun fmPaletteFor(style: AppThemeStyle): FmPalette = when (style) {
    AppThemeStyle.BLACK_GOLD -> BlackGoldPalette
    AppThemeStyle.WHITE_GOLD -> WhiteGoldPalette
    AppThemeStyle.SILVER_BLACK -> SilverBlackPalette
    AppThemeStyle.WHITE_SILVER -> WhiteSilverPalette
}
