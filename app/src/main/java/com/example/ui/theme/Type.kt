package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.localization.AppLanguage

val LoraFamily = FontFamily(
    Font(R.font.lora, FontWeight.Normal),
    Font(R.font.lora, FontWeight.Medium),
    Font(R.font.lora, FontWeight.SemiBold),
    Font(R.font.lora, FontWeight.Bold)
)

val CormorantGaramondFamily = FontFamily(
    Font(R.font.cormorant_garamond, FontWeight.Normal),
    Font(R.font.cormorant_garamond, FontWeight.Medium),
    Font(R.font.cormorant_garamond, FontWeight.SemiBold),
    Font(R.font.cormorant_garamond, FontWeight.Bold)
)

val InterFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

val IbmPlexArabicFamily = FontFamily(
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.SemiBold),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Bold)
)

/** Editorial serif body style used for quiet subtitles and journal prose matching the reference. */
fun editorialBodyStyle(language: AppLanguage): TextStyle = TextStyle(
    fontFamily = if (language == AppLanguage.AR) IbmPlexArabicFamily else LoraFamily,
    fontWeight = FontWeight.Normal,
    fontSize = if (language == AppLanguage.AR) 15.sp else 13.5.sp,
    lineHeight = if (language == AppLanguage.AR) 25.sp else 21.sp,
    letterSpacing = if (language == AppLanguage.AR) 0.sp else 0.1.sp
)

/**
 * Reference-driven typography system:
 * - English Display / Headlines: Lora editorial serif (crisp high x-height, timeless proportions)
 * - English Controls / Buttons / Metadata: Inter clean sans-serif
 * - Arabic: IBM Plex Sans Arabic across all roles for flawless shaping and harmony
 */
fun futureMeTypography(language: AppLanguage): Typography {
    val displayFamily = if (language == AppLanguage.AR) IbmPlexArabicFamily else LoraFamily
    val uiFamily = if (language == AppLanguage.AR) IbmPlexArabicFamily else InterFamily
    val headlineScale = if (language == AppLanguage.AR) 0.86f else 1.0f

    return Typography(
        displayLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (40 * headlineScale).sp,
            lineHeight = (48 * headlineScale).sp,
            letterSpacing = if (language == AppLanguage.AR) 0.sp else (-0.3).sp
        ),
        displayMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (32 * headlineScale).sp,
            lineHeight = (40 * headlineScale).sp,
            letterSpacing = if (language == AppLanguage.AR) 0.sp else (-0.2).sp
        ),
        headlineLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (26 * headlineScale).sp,
            lineHeight = (33 * headlineScale).sp,
            letterSpacing = 0.sp
        ),
        headlineMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (21 * headlineScale).sp,
            lineHeight = (27 * headlineScale).sp,
            letterSpacing = 0.sp
        ),
        titleLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 18.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.sp
        ),
        titleMedium = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 15.sp,
            lineHeight = 21.sp,
            letterSpacing = 0.05.sp
        ),
        titleSmall = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            letterSpacing = 0.1.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 15.5.sp,
            lineHeight = 24.sp,
            letterSpacing = if (language == AppLanguage.AR) 0.sp else 0.08.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 21.sp,
            letterSpacing = if (language == AppLanguage.AR) 0.sp else 0.1.sp
        ),
        bodySmall = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            letterSpacing = if (language == AppLanguage.AR) 0.sp else 0.15.sp
        ),
        labelLarge = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = if (language == AppLanguage.AR) 0.sp else 0.2.sp
        ),
        labelMedium = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = if (language == AppLanguage.AR) 0.sp else 0.25.sp
        ),
        labelSmall = TextStyle(
            fontFamily = uiFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            letterSpacing = if (language == AppLanguage.AR) 0.sp else 0.4.sp
        )
    )
}
