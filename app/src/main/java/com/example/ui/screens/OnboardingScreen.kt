package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.data.model.RainIntensity
import com.example.ui.components.FmAtmosphericBackdrop
import com.example.ui.components.FmLanguageTogglePill
import com.example.ui.components.FmPillArrowButton
import com.example.ui.components.FmReferenceIndicators
import com.example.ui.components.FmSunburstIcon
import com.example.ui.components.GoldenRainCascadeOverlay
import com.example.ui.theme.CaveatFamily
import com.example.ui.theme.FmMotion
import com.example.ui.theme.LocalFmPalette
import com.example.ui.theme.LocalUseSystemFont
import com.example.ui.theme.appDisplayFontFamily
import com.example.ui.theme.appSupportingFontFamily
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private data class OnboardingPage(
    val indexLabel: String,
    val eyebrow: String,
    val title: String,
    val body: String,
    val chips: List<String>
)

/**
 * Quiet-luxury Onboarding powered by four living, real-time 60fps Canvas scenes:
 * - Slide 1: Sculpted metallic gold paper plane soaring along a banking curve with comet wake
 * - Slide 2: Floating matte-obsidian envelope with breathing sunburst wax seal & watchmaker ticks
 * - Slide 3: Running watchmaker hourglass pouring sparkling golden sand with smooth 180° flips
 * - Slide 4: Atelier theme & cloud-sync constellation showcasing themes, Google Backup & settings
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(
    onFinishOnboarding: () -> Unit,
    modifier: Modifier = Modifier,
    goldenRainEnabled: Boolean = true,
    rainIntensity: RainIntensity = RainIntensity.BALANCED,
    onLanguageChange: ((AppLanguage) -> Unit)? = null
) {
    val palette = LocalFmPalette.current
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val isArabic = language == AppLanguage.AR
    val useSystemFont = LocalUseSystemFont.current
    val displayFamily = appDisplayFontFamily(language, useSystemFont)
    val supportingFamily = appSupportingFontFamily(language, useSystemFont)
    val scope = rememberCoroutineScope()

    val pages = remember(strings, isArabic) {
        listOf(
            OnboardingPage(
                indexLabel = "01",
                eyebrow = if (isArabic) "اللحظة والموعد" else "THE MOMENT",
                title = strings.onboard1Title,
                body = if (isArabic) {
                    "اكتب رسائلك أو سجّل صوتك بموجات ذهبية حية، وحدد موعد الفتح بدقة انطلاقاً من الوقت الحالي."
                } else {
                    "Write letters or record voice notes with live golden waveforms, and schedule opening times starting from now."
                },
                chips = if (isArabic) {
                    listOf("رسائل نصية", "موجات صوتية", "جدولة دقيقة")
                } else {
                    listOf("Letters", "Voice Waves", "Smart Schedule")
                }
            ),
            OnboardingPage(
                indexLabel = "02",
                eyebrow = if (isArabic) "الخزنة والأرشيف" else "VAULT & ARCHIVE",
                title = strings.onboard2Title,
                body = if (isArabic) {
                    "عند حلول الموعد اخربش الرقاقة الذهبية (٧٠٪) بصوت واقعي لتنكشف رسالتك أو مشغّل الصوت، وتُحفظ الرسائل المقروءة تلقائياً في المؤرشف."
                } else {
                    "At arrival time, scratch 70% of the 24k gold foil with realistic sound to reveal letters or waveform playback — opened items move straight to Archive."
                },
                chips = if (isArabic) {
                    listOf("خربشة الذهب ٧٠٪", "المؤرشف", "مشغّل موجات")
                } else {
                    listOf("70% Foil Scratch", "Auto Archive", "Wave Player")
                }
            ),
            OnboardingPage(
                indexLabel = "03",
                eyebrow = if (isArabic) "الحساب وحساب جوجل" else "ACCOUNT & GOOGLE BACKUP",
                title = strings.onboard3Title,
                body = if (isArabic) {
                    "احمِ خزنتك بقفل البصمة وإعدادات حسابك، مع نسخ احتياطي تلقائي عبر حساب جوجل (Google) لحفظ كل رسائلك وأرشيفك واستعادتها بأمان."
                } else {
                    "Protect your vault with biometric lock and private account stats, backed by encrypted Google Account Auto Backup for seamless restore."
                },
                chips = if (isArabic) {
                    listOf("الحساب", "نسخ جوجل الاحتياطي", "قفل البصمة")
                } else {
                    listOf("Account", "Google Backup", "Biometric Lock")
                }
            ),
            OnboardingPage(
                indexLabel = "04",
                eyebrow = if (isArabic) "المظهر وكامل الإعدادات" else "APPEARANCE & SETTINGS",
                title = if (isArabic) "مصمم\nعلى ذوقك." else "Tailored\nto Your Taste.",
                body = if (isArabic) {
                    "اختر بين 4 ثيمات (الأسود والأبيض مع الذهبي أو الفضي)، واضبط مطر الذهب والخطوط وتقليل الحركة واللغة وإشعارات الوصول والتوصيل والتحديثات."
                } else {
                    "Customize 4 luxury themes (Gold & Silver, Dark & Light), Golden Rain, fonts, Arabic/English, notifications, sync, connection, and updates."
                },
                chips = if (isArabic) {
                    listOf("4 ثيمات", "مطر الذهب", "كامل الإعدادات")
                } else {
                    listOf("4 Themes", "Golden Rain", "All Settings")
                }
            )
        )
    }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pages.size })
    val isLastPage = pagerState.currentPage == pages.lastIndex

    BackHandler(enabled = pagerState.currentPage > 0) {
        scope.launch {
            pagerState.animateScrollToPage(
                page = (pagerState.currentPage - 1).coerceAtLeast(0),
                animationSpec = FmMotion.smoothTween(FmMotion.SlowMs)
            )
        }
    }

    val titleBrush = remember(palette.titleGradient) {
        Brush.linearGradient(colors = palette.titleGradient)
    }
    val dividerBrush = remember(palette.accentPrimary, isArabic) {
        Brush.horizontalGradient(
            colors = if (isArabic) {
                listOf(Color.Transparent, palette.accentPrimary.copy(alpha = 0.78f))
            } else {
                listOf(palette.accentPrimary.copy(alpha = 0.78f), Color.Transparent)
            }
        )
    }
    val titleGlow = remember(palette.isLight, palette.accentPrimary) {
        if (palette.isLight) null else Shadow(
            color = palette.accentPrimary.copy(alpha = 0.28f),
            offset = Offset(0f, 4f),
            blurRadius = 26f
        )
    }

    FmAtmosphericBackdrop(
        modifier = modifier.testTag("onboarding_screen"),
        strongLightBeam = true
    ) {
        // Subtle drifting crystalline golden rain uniting Onboarding with HomeScreen
        GoldenRainCascadeOverlay(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.46f),
            enabled = goldenRainEnabled,
            maxHeightFraction = 0.96f,
            intensity = rainIntensity
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            // Minimal single-axis top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FmSunburstIcon(
                        size = 24.dp,
                        tint = palette.accentLight,
                        softGlow = true
                    )
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = palette.textPrimary)) { append("Futur") }
                            withStyle(SpanStyle(color = palette.accentPrimary)) { append("ity") }
                        },
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = if (useSystemFont) FontFamily.Default else CaveatFamily,
                            fontSize = 25.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = 0.2.sp
                        ),
                        maxLines = 1
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (onLanguageChange != null) {
                        FmLanguageTogglePill(
                            onLanguageChange = onLanguageChange,
                            testTag = "onboarding_language_toggle"
                        )
                    }

                    AnimatedVisibility(
                        visible = !isLastPage,
                        enter = fadeIn(FmMotion.smoothTween(FmMotion.FastMs)),
                        exit = fadeOut(FmMotion.smoothTween(FmMotion.FastMs))
                    ) {
                        TextButton(
                            onClick = onFinishOnboarding,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("onboarding_skip_button")
                        ) {
                            Text(
                                text = strings.skip,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = supportingFamily,
                                    fontSize = if (isArabic) 14.sp else 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = if (isArabic) 0.sp else 0.6.sp
                                ),
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }

            // Single authoritative swipeable HorizontalPager hosting living 60fps scenes + editorial copy
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIndex ->
                val page = pages[pageIndex]
                val pageOffset = (pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction
                val copyAlpha = (1f - pageOffset.absoluteValue * 1.45f).coerceIn(0f, 1f)
                val sceneAlpha = (1f - pageOffset.absoluteValue * 0.9f).coerceIn(0f, 1f)

                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Upper living cinematic stage (60fps real-time animation, zero borders or boxes)
                    Box(
                        modifier = Modifier
                            .weight(1.22f)
                            .fillMaxWidth()
                            .graphicsLayer {
                                alpha = sceneAlpha
                                translationX = pageOffset * -44f
                                val s = 0.92f + 0.08f * sceneAlpha
                                scaleX = s
                                scaleY = s
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        OnboardingLivingScene(
                            pageIndex = pageIndex,
                            isActive = pageIndex == pagerState.currentPage
                        )
                    }

                    // Asymmetric editorial copy resting directly on velvet canvas with staggered swipe depth
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.graphicsLayer {
                                alpha = copyAlpha
                                translationX = pageOffset * -14f
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(1.dp)
                                    .background(palette.accentPrimary.copy(alpha = 0.90f))
                            )
                            Text(
                                text = "${page.indexLabel}  ·  ${page.eyebrow}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = supportingFamily,
                                    fontSize = if (isArabic) 13.sp else 11.sp,
                                    lineHeight = if (isArabic) 19.sp else 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = if (isArabic) 0.sp else 2.2.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.textSecondary.copy(alpha = 0.90f)
                            )
                        }

                        Spacer(Modifier.height(if (isArabic) 10.dp else 6.dp))

                        Text(
                            text = page.title,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = displayFamily,
                                fontSize = if (isArabic) 38.sp else 48.sp,
                                lineHeight = if (isArabic) 52.sp else 50.sp,
                                fontWeight = FontWeight.Normal,
                                letterSpacing = if (isArabic) 0.sp else 0.25.sp,
                                brush = titleBrush,
                                shadow = titleGlow,
                                textAlign = TextAlign.Start
                            ),
                            textAlign = TextAlign.Start,
                            modifier = Modifier.graphicsLayer {
                                alpha = copyAlpha
                                translationX = pageOffset * -24f
                                translationY = pageOffset.absoluteValue * 16f
                            }
                        )

                        Spacer(Modifier.height(14.dp))

                        Box(
                            modifier = Modifier
                                .width(84.dp)
                                .height(1.dp)
                                .graphicsLayer {
                                    alpha = copyAlpha
                                    scaleX = (0.3f + 0.7f * copyAlpha).coerceIn(0f, 1f)
                                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (isArabic) 1f else 0f, 0.5f)
                                }
                                .background(dividerBrush)
                        )

                        Spacer(Modifier.height(12.dp))

                        Text(
                            text = page.body,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = supportingFamily,
                                fontSize = if (isArabic) 14.sp else 13.5.sp,
                                lineHeight = if (isArabic) 22.5.sp else 20.5.sp,
                                fontWeight = FontWeight.Normal,
                                letterSpacing = if (isArabic) 0.sp else 0.15.sp,
                                textAlign = TextAlign.Start
                            ),
                            color = palette.textSecondary.copy(alpha = 0.88f),
                            textAlign = TextAlign.Start,
                            modifier = Modifier
                                .fillMaxWidth(0.95f)
                                .graphicsLayer {
                                    alpha = copyAlpha
                                    translationX = pageOffset * -34f
                                    translationY = pageOffset.absoluteValue * 22f
                                }
                        )

                        if (page.chips.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.graphicsLayer {
                                    alpha = copyAlpha
                                    translationX = pageOffset * -38f
                                    translationY = pageOffset.absoluteValue * 24f
                                }
                            ) {
                                page.chips.forEach { chip ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(palette.accentContainer.copy(alpha = 0.70f))
                                            .border(
                                                width = 0.8.dp,
                                                color = palette.accentPrimary.copy(alpha = 0.44f),
                                                shape = RoundedCornerShape(999.dp)
                                            )
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = chip,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = supportingFamily,
                                                fontSize = if (isArabic) 11.5.sp else 11.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = palette.accentLight,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom indicator rail + signature flush-cap pill arrow CTA
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FmReferenceIndicators(
                        pageCount = pages.size,
                        currentPage = pagerState.currentPage
                    )
                    Text(
                        text = "0${pagerState.currentPage + 1} / 0${pages.size}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = supportingFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textMuted
                    )
                }

                FmPillArrowButton(
                    text = if (isLastPage) strings.getStarted else strings.next,
                    onClick = {
                        if (!isLastPage) {
                            scope.launch {
                                pagerState.animateScrollToPage(
                                    page = pagerState.currentPage + 1,
                                    animationSpec = FmMotion.smoothTween(FmMotion.SlowMs)
                                )
                            }
                        } else {
                            onFinishOnboarding()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "onboarding_next_button"
                )
            }
        }
    }
}
