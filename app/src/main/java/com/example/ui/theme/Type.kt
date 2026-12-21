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

val CaveatFamily = FontFamily(
    Font(R.font.caveat, FontWeight.Normal)
)

val ArefRuqaaFamily = FontFamily(
    Font(R.font.aref_ruqaa, FontWeight.Normal)
)

/** Global calligraphic body style: Caveat for English, Aref Ruqaa for Arabic. */
fun editorialBodyStyle(language: AppLanguage): TextStyle = TextStyle(
    fontFamily = if (language == AppLanguage.AR) ArefRuqaaFamily else CaveatFamily,
    fontWeight = FontWeight.Normal,
    fontSize = if (language == AppLanguage.AR) 17.sp else 18.sp,
    lineHeight = if (language == AppLanguage.AR) 26.sp else 24.sp,
    letterSpacing = if (language == AppLanguage.AR) 0.sp else 0.15.sp
)

/**
 * Unified app-wide typography powered exclusively by Caveat (English) & Aref Ruqaa (Arabic)
 * across every Material 3 display, headline, title, body, and label role.
 */
fun futureMeTypography(language: AppLanguage): Typography {
    val activeFamily = if (language == AppLanguage.AR) ArefRuqaaFamily else CaveatFamily
    val isAr = language == AppLanguage.AR
    val ls = if (isAr) 0.sp else 0.15.sp

    return Typography(
        displayLarge = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (isAr) 38.sp else 44.sp,
            lineHeight = if (isAr) 54.sp else 52.sp,
            letterSpacing = ls
        ),
        displayMedium = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (isAr) 32.sp else 36.sp,
            lineHeight = if (isAr) 46.sp else 44.sp,
            letterSpacing = ls
        ),
        displaySmall = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (isAr) 28.sp else 32.sp,
            lineHeight = if (isAr) 40.sp else 38.sp,
            letterSpacing = ls
        ),
        headlineLarge = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (isAr) 26.sp else 30.sp,
            lineHeight = if (isAr) 38.sp else 36.sp,
            letterSpacing = ls
        ),
        headlineMedium = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (isAr) 23.sp else 27.sp,
            lineHeight = if (isAr) 34.sp else 33.sp,
            letterSpacing = ls
        ),
        headlineSmall = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (isAr) 21.sp else 24.sp,
            lineHeight = if (isAr) 30.sp else 30.sp,
            letterSpacing = ls
        ),
        titleLarge = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (isAr) 20.sp else 23.sp,
            lineHeight = if (isAr) 28.sp else 28.sp,
            letterSpacing = ls
        ),
        titleMedium = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (isAr) 17.sp else 19.sp,
            lineHeight = if (isAr) 25.sp else 24.sp,
            letterSpacing = ls
        ),
        titleSmall = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (isAr) 15.sp else 17.sp,
            lineHeight = if (isAr) 22.sp else 22.sp,
            letterSpacing = ls
        ),
        bodyLarge = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (isAr) 17.sp else 19.sp,
            lineHeight = if (isAr) 26.sp else 25.sp,
            letterSpacing = ls
        ),
        bodyMedium = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (isAr) 15.sp else 17.sp,
            lineHeight = if (isAr) 23.sp else 22.sp,
            letterSpacing = ls
        ),
        bodySmall = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (isAr) 13.sp else 15.sp,
            lineHeight = if (isAr) 20.sp else 19.sp,
            letterSpacing = ls
        ),
        labelLarge = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (isAr) 16.sp else 18.sp,
            lineHeight = if (isAr) 23.sp else 22.sp,
            letterSpacing = ls
        ),
        labelMedium = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (isAr) 14.sp else 16.sp,
            lineHeight = if (isAr) 20.sp else 20.sp,
            letterSpacing = ls
        ),
        labelSmall = TextStyle(
            fontFamily = activeFamily,
            fontWeight = FontWeight.Normal,
            fontSize = if (isAr) 12.sp else 14.sp,
            lineHeight = if (isAr) 18.sp else 17.sp,
            letterSpacing = ls
        )
    )
}
