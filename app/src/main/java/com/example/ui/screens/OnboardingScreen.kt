package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.data.model.RainIntensity
import com.example.ui.components.FmBrandMark
import com.example.ui.components.FmPrimaryButton
import com.example.ui.components.GoldenRainMode
import com.example.ui.components.GoldenRainOverlay
import com.example.ui.theme.FmColors
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmMotion
import com.example.ui.theme.FmRadius
import com.example.ui.theme.FmSpacing
import kotlinx.coroutines.launch

private data class OnboardingPageData(
    val title: String,
    val body: String,
    val icon: ImageVector,
    val showEditorialArt: Boolean
)

@Composable
fun OnboardingScreen(
    goldenRainEnabled: Boolean,
    intensity: RainIntensity,
    onLanguageChange: (AppLanguage) -> Unit,
    onComplete: () -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val scope = rememberCoroutineScope()

    val pages = listOf(
        OnboardingPageData(strings.onboard1Title, strings.onboard1Body, FmIcons.Edit, true),
        OnboardingPageData(strings.onboard2Title, strings.onboard2Body, FmIcons.Schedule, false),
        OnboardingPageData(strings.onboard3Title, strings.onboard3Body, FmIcons.Lock, false)
    )
    val pagerState = rememberPagerState(pageCount = { pages.size })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FmColors.BackgroundPrimary)
    ) {
        // Subtle editorial hourglass artwork behind first page, dissolving into pure matte black
        Image(
            painter = painterResource(id = R.drawable.img_capsule_hourglass),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (pagerState.currentPage == 0) 0.55f else 0.18f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to FmColors.BackgroundPrimary.copy(alpha = 0.72f),
                        0.45f to FmColors.BackgroundPrimary.copy(alpha = 0.35f),
                        0.75f to FmColors.BackgroundPrimary.copy(alpha = 0.88f),
                        1f to FmColors.BackgroundPrimary
                    )
                )
        )

        GoldenRainOverlay(
            modifier = Modifier.fillMaxSize(),
            mode = GoldenRainMode.AMBIENT,
            enabled = goldenRainEnabled,
            intensity = intensity
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = FmSpacing.ScreenHorizontal, vertical = FmSpacing.Md),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: brand mark + language toggle + skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FmBrandMark(size = 30.dp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(FmRadius.Pill))
                            .clickable {
                                val nextLang = if (language == AppLanguage.EN) AppLanguage.AR else AppLanguage.EN
                                onLanguageChange(nextLang)
                            }
                            .padding(horizontal = 12.dp)
                            .testTag("onboarding_lang_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (language == AppLanguage.EN) "العربية" else "EN",
                            style = MaterialTheme.typography.labelMedium,
                            color = FmColors.GoldLight
                        )
                    }
                    if (pagerState.currentPage < pages.lastIndex) {
                        TextButton(
                            onClick = onComplete,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("onboarding_skip")
                        ) {
                            Text(
                                text = strings.skip,
                                style = MaterialTheme.typography.labelLarge,
                                color = FmColors.TextSecondary
                            )
                        }
                    }
                }
            }

            // Pager content
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIndex ->
                val page = pages[pageIndex]
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 520.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(FmColors.GoldContainer)
                            .border(1.dp, FmColors.GoldBorder.copy(alpha = 0.6f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = page.icon,
                            contentDescription = null,
                            tint = FmColors.GoldPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(Modifier.height(FmSpacing.Lg))
                    Text(
                        text = page.title,
                        style = MaterialTheme.typography.displayMedium,
                        color = FmColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(FmSpacing.Md))
                    Text(
                        text = page.body,
                        style = MaterialTheme.typography.bodyLarge,
                        color = FmColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = FmSpacing.Sm)
                    )
                    Spacer(Modifier.height(FmSpacing.Xxl))
                }
            }

            // Pagination indicators
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(pages.size) { index ->
                    val selected = pagerState.currentPage == index
                    val width by animateDpAsState(
                        targetValue = if (selected) 26.dp else 7.dp,
                        animationSpec = FmMotion.smoothTween(FmMotion.NormalMs),
                        label = "dot_w"
                    )
                    val color by animateColorAsState(
                        targetValue = if (selected) FmColors.GoldPrimary else FmColors.Divider,
                        animationSpec = FmMotion.smoothTween(FmMotion.NormalMs),
                        label = "dot_c"
                    )
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(color)
                    )
                }
            }

            Spacer(Modifier.height(FmSpacing.Xl))

            // Controls row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (pagerState.currentPage > 0) {
                    TextButton(
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                            }
                        },
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("onboarding_prev")
                    ) {
                        Text(
                            text = strings.previous,
                            style = MaterialTheme.typography.labelLarge,
                            color = FmColors.TextSecondary
                        )
                    }
                }
                FmPrimaryButton(
                    text = if (pagerState.currentPage == pages.lastIndex) strings.getStarted else strings.next,
                    onClick = {
                        if (pagerState.currentPage == pages.lastIndex) {
                            onComplete()
                        } else {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "onboarding_next"
                )
            }
            Spacer(Modifier.height(FmSpacing.Sm))
        }
    }
}
