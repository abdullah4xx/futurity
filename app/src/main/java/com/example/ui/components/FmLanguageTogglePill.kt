package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppLanguage
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmRadius
import com.example.ui.theme.IbmPlexArabicFamily
import com.example.ui.theme.InterFamily
import com.example.ui.theme.LocalFmPalette
import com.example.ui.theme.LocalUseSystemFont

/**
 * Quiet-luxury AR / EN language toggle pill with a full 48dp touch target
 * and a refined hairline metallic inner capsule matching Futurity's chrome.
 */
@Composable
fun FmLanguageTogglePill(
    onLanguageChange: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "language_toggle_pill"
) {
    val language = LocalAppLanguage.current
    val isArabic = language == AppLanguage.AR
    val targetLanguage = if (isArabic) AppLanguage.EN else AppLanguage.AR
    val palette = LocalFmPalette.current
    val useSystemFont = LocalUseSystemFont.current
    val labelFamily = when {
        useSystemFont -> FontFamily.Default
        targetLanguage == AppLanguage.AR -> IbmPlexArabicFamily
        else -> InterFamily
    }

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 28.dp, color = palette.accentPrimary.copy(alpha = 0.20f)),
                role = Role.Button,
                onClick = { onLanguageChange(targetLanguage) }
            )
            .padding(horizontal = 4.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(FmRadius.Pill))
                .background(palette.surfaceElevated.copy(alpha = 0.78f))
                .border(
                    width = 1.dp,
                    color = palette.accentPrimary.copy(alpha = 0.48f),
                    shape = RoundedCornerShape(FmRadius.Pill)
                )
                .padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = FmIcons.Language,
                contentDescription = if (isArabic) "Switch to English" else "التبديل إلى العربية",
                tint = palette.accentLight,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (isArabic) "EN" else "عربي",
                style = TextStyle(
                    fontFamily = labelFamily,
                    fontSize = if (targetLanguage == AppLanguage.AR) 12.5.sp else 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = if (targetLanguage == AppLanguage.AR) 0.sp else 0.8.sp,
                    color = palette.textPrimary.copy(alpha = 0.92f)
                ),
                maxLines = 1
            )
        }
    }
}
