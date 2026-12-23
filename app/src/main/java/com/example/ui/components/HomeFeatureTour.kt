package com.example.ui.components

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalReducedMotion
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmMotion
import com.example.ui.theme.FmRadius
import com.example.ui.theme.LocalFmPalette
import com.example.ui.theme.LocalUseSystemFont
import com.example.ui.theme.appDisplayFontFamily
import com.example.ui.theme.appSupportingFontFamily

/**
 * Tiny SharedPreferences tracker ensuring the Home spotlight tour only ever runs
 * once after the user's first sign-in on a fresh install.
 */
object HomeTourPreferences {
    private const val PREFS_NAME = "futurity_ui_tours"
    private const val KEY_HOME_TOUR_SEEN = "home_tour_completed_v2"

    fun hasSeen(context: Context): Boolean = runCatching {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_HOME_TOUR_SEEN, false)
    }.getOrDefault(false)

    fun markSeen(context: Context) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_HOME_TOUR_SEEN, true)
                .apply()
        }
    }
}

data class HomeTourTargets(
    val vault: Rect = Rect.Zero,
    val settings: Rect = Rect.Zero,
    val messageBar: Rect = Rect.Zero,
    val actionCap: Rect = Rect.Zero
)

private data class HomeTourStep(
    val indexLabel: String,
    val eyebrow: String,
    val title: String,
    val body: String,
    val chips: List<String>,
    val icon: ImageVector,
    val placeBelowTarget: Boolean,
    val isCircle: Boolean
)

/**
 * Quiet-luxury interactive spotlight walkthrough for the Home screen:
 * - Soft translucent scrim with a smoothly morphing gold-rimmed cutout around each real control
 * - Gentle breathing radar pulse hugging the active element
 * - Editorial frosted card paired seamlessly with Futurity typography & active theme palette
 */
@Composable
fun HomeFeatureTourOverlay(
    visible: Boolean,
    currentStep: Int,
    targets: HomeTourTargets,
    onStepChange: (Int) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFmPalette.current
    val language = LocalAppLanguage.current
    val isArabic = language == AppLanguage.AR
    val reducedMotion = LocalReducedMotion.current
    val useSystemFont = LocalUseSystemFont.current
    val displayFamily = appDisplayFontFamily(language, useSystemFont)
    val supportingFamily = appSupportingFontFamily(language, useSystemFont)
    val density = LocalDensity.current

    val steps = remember(isArabic) {
        listOf(
            HomeTourStep(
                indexLabel = "01",
                eyebrow = if (isArabic) "الخزنة والأرشيف" else "VAULT & ARCHIVE",
                title = if (isArabic) "الخزنة والمؤرشف" else "Vault & Archive",
                body = if (isArabic) {
                    "هنا تحفظ رسائلك المختومة بعدّادها الزمني. وعند حلول الموعد اخربش الرقاقة الذهبية (٧٠٪) لكشف رسالتك أو تشغيل تسجيلك بموجاته التفاعلية، ثم تُنقل الرسائل المقروءة تلقائياً إلى زر المؤرشف."
                } else {
                    "Sealed letters wait here with live countdowns. At delivery time, scratch 70% of the gold foil to reveal text or interactive voice waveforms, then opened capsules move to Archive."
                },
                chips = if (isArabic) {
                    listOf("خربشة الذهب ٧٠٪", "المؤرشف", "موجات الصوت")
                } else {
                    listOf("70% Gold Scratch", "Auto Archive", "Voice Wave")
                },
                icon = FmIcons.Archive,
                placeBelowTarget = true,
                isCircle = true
            ),
            HomeTourStep(
                indexLabel = "02",
                eyebrow = if (isArabic) "المظهر والثيمات" else "APPEARANCE",
                title = if (isArabic) "المظهر بطابعك" else "Themes & Style",
                body = if (isArabic) {
                    "من أيقونة الإعدادات اختر من 4 ثيمات فاخرة (الأسود الذهبي، الأسود الفضي، الأبيض الذهبي، الأبيض الفضي)، وتحكم في مطر الذهب، ونوع الخط، وتقليل الحركة، وتبديل اللغة العربية والإنجليزية."
                } else {
                    "Switch between 4 luxury themes (Obsidian Gold/Silver & Ivory Gold/Silver), tune Golden Rain, customize fonts and reduced motion, and switch Arabic or English."
                },
                chips = if (isArabic) {
                    listOf("4 ثيمات", "مطر الذهب", "الخط واللغة")
                } else {
                    listOf("4 Themes", "Golden Rain", "Fonts & Language")
                },
                icon = FmIcons.Theme,
                placeBelowTarget = true,
                isCircle = true
            ),
            HomeTourStep(
                indexLabel = "03",
                eyebrow = if (isArabic) "الحساب والنسخ الاحتياطي" else "ACCOUNT & GOOGLE BACKUP",
                title = if (isArabic) "الحساب ونسخ جوجل" else "Account & Google Backup",
                body = if (isArabic) {
                    "أدر حسابك الشخصي وإحصائياتك وقفل الخزنة بالبصمة، وفعّل النسخ الاحتياطي التلقائي لحساب جوجل (Google) لحفظ رسائلك وأرشيفك وإعداداتك واستعادتها بأمان على أي جهاز."
                } else {
                    "Manage your account stats and biometric Vault Lock, and rely on encrypted Google Account Backup to keep your capsules, archive, and preferences safely synced."
                },
                chips = if (isArabic) {
                    listOf("حسابك", "حساب جوجل الاحتياطي", "قفل البصمة")
                } else {
                    listOf("Account", "Google Backup", "Biometric Lock")
                },
                icon = FmIcons.CloudUpload,
                placeBelowTarget = true,
                isCircle = true
            ),
            HomeTourStep(
                indexLabel = "04",
                eyebrow = if (isArabic) "كامل الإعدادات" else "ALL SETTINGS",
                title = if (isArabic) "كل إعداداتك هنا" else "Complete Controls",
                body = if (isArabic) {
                    "تحكم في كل أقسام التطبيق من مكان واحد: إشعارات وصول الرسائل، التوصيل والمزامنة التلقائية، خادم الاتصال والعمل دون إنترنت، وفحص التحديثات وفتح الخزنة على الويب."
                } else {
                    "Configure everything in one place: capsule arrival notifications, auto-sync & delivery timing, server & offline connection, app updates, and Web Vault access."
                },
                chips = if (isArabic) {
                    listOf("الإشعارات", "التوصيل والاتصال", "التحديثات")
                } else {
                    listOf("Notifications", "Sync & Server", "Updates")
                },
                icon = FmIcons.Settings,
                placeBelowTarget = true,
                isCircle = true
            ),
            HomeTourStep(
                indexLabel = "05",
                eyebrow = if (isArabic) "الرسالة والموعد" else "WRITE & SCHEDULE",
                title = if (isArabic) "اكتب وحدد الموعد" else "Write to Tomorrow",
                body = if (isArabic) {
                    "دوّن رسالتك لنفسك لاحقاً، وعند الإرسال يبدأ الموعد من الوقت الحالي لتضيف الدقائق أو الساعات أو الأيام بضغطة واحدة أو تكتب التاريخ يدوياً."
                } else {
                    "Write anything for your future self; scheduling starts at your current time with cumulative quick-add chips or exact manual date and time entry."
                },
                chips = if (isArabic) {
                    listOf("الوقت الحالي", "إضافة سريعة", "تحديد يدوي")
                } else {
                    listOf("Live Time", "Quick Chips", "Manual Entry")
                },
                icon = FmIcons.Edit,
                placeBelowTarget = false,
                isCircle = false
            ),
            HomeTourStep(
                indexLabel = "06",
                eyebrow = if (isArabic) "إرسال أو صوت" else "SEND OR VOICE",
                title = if (isArabic) "كلماتك أو صوتك" else "Send or Speak",
                body = if (isArabic) {
                    "اضغط للتبديل بين الطائرة الورقية والميكروفون، أو اضغط مطوّلاً لتسجيل رسالة صوتية بموجات ذهبية حية مع إمكانية الإيقاف المؤقت والمعاينة قبل الختم."
                } else {
                    "Tap to switch between the paper plane and microphone, or press and hold to record a voice capsule with live golden waveforms and pause/preview controls."
                },
                chips = if (isArabic) {
                    listOf("موجات حية", "قفل السحب", "معاينة صوتية")
                } else {
                    listOf("Live Wave", "Slide Lock", "Wave Preview")
                },
                icon = FmIcons.Mic,
                placeBelowTarget = false,
                isCircle = true
            )
        )
    }

    val safeStep = currentStep.coerceIn(0, steps.lastIndex)
    val step = steps[safeStep]
    val isLastStep = safeStep == steps.lastIndex

    val rawTarget = when (safeStep) {
        0 -> targets.vault
        1, 2, 3 -> targets.settings
        4 -> targets.messageBar
        else -> targets.actionCap
    }

    BackHandler(enabled = visible) {
        if (safeStep > 0) onStepChange(safeStep - 1) else onFinish()
    }

    AnimatedVisibility(
        visible = visible && rawTarget != Rect.Zero,
        enter = fadeIn(tween(durationMillis = if (reducedMotion) 0 else 320, easing = FmMotion.EaseOutElegant)),
        exit = fadeOut(tween(durationMillis = if (reducedMotion) 0 else 240, easing = FmMotion.EaseOutElegant)),
        modifier = modifier
            .fillMaxSize()
            .testTag("home_feature_tour_overlay")
    ) {
        val padPx = with(density) { (if (step.isCircle) 8.dp else 7.dp).toPx() }
        val targetLeft = rawTarget.left - padPx
        val targetTop = rawTarget.top - padPx
        val targetRight = rawTarget.right + padPx
        val targetBottom = rawTarget.bottom + padPx
        val targetRadius = if (step.isCircle) {
            maxOf(targetRight - targetLeft, targetBottom - targetTop) / 2f
        } else {
            with(density) { 28.dp.toPx() }
        }

        val morphSpec = tween<Float>(
            durationMillis = if (reducedMotion) 0 else 440,
            easing = FmMotion.EaseOutElegant
        )
        val animLeft by animateFloatAsState(targetLeft, morphSpec, label = "tour_left")
        val animTop by animateFloatAsState(targetTop, morphSpec, label = "tour_top")
        val animRight by animateFloatAsState(targetRight, morphSpec, label = "tour_right")
        val animBottom by animateFloatAsState(targetBottom, morphSpec, label = "tour_bottom")
        val animRadius by animateFloatAsState(targetRadius, morphSpec, label = "tour_radius")

        val infinite = rememberInfiniteTransition(label = "tour_pulse")
        val pulse by if (reducedMotion) {
            remember { mutableStateOf(0f) }
        } else {
            infinite.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1900, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "tour_pulse_frac"
            )
        }

        val scrimColor = if (palette.isLight) {
            palette.textPrimary.copy(alpha = 0.56f)
        } else {
            Color.Black.copy(alpha = 0.74f)
        }

        val titleBrush = remember(palette.titleGradient) {
            Brush.linearGradient(colors = palette.titleGradient)
        }
        val titleGlow = remember(palette.isLight, palette.accentPrimary) {
            if (palette.isLight) null else Shadow(
                color = palette.accentPrimary.copy(alpha = 0.25f),
                offset = Offset(0f, 2f),
                blurRadius = 18f
            )
        }
        val cardBorder = remember(palette.accentLight, palette.accentPrimary, palette.pillBorderDim) {
            Brush.linearGradient(
                colors = listOf(
                    palette.accentLight.copy(alpha = 0.76f),
                    palette.accentPrimary.copy(alpha = 0.44f),
                    palette.pillBorderDim.copy(alpha = 0.65f)
                )
            )
        }

        val advance: () -> Unit = {
            if (isLastStep) onFinish() else onStepChange(safeStep + 1)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = advance
                )
        ) {
            // Smooth dimming veil with live morphing spotlight cutout & golden pulse halo
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            ) {
                drawRect(color = scrimColor)

                val holeW = (animRight - animLeft).coerceAtLeast(1f)
                val holeH = (animBottom - animTop).coerceAtLeast(1f)
                val cr = CornerRadius(animRadius, animRadius)

                // Clear luminous window revealing the real control beneath
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = Offset(animLeft, animTop),
                    size = Size(holeW, holeH),
                    cornerRadius = cr,
                    blendMode = BlendMode.Clear
                )

                // Expanding breathing golden radar pulse hugging the active element
                if (!reducedMotion) {
                    val spread = pulse * 14.dp.toPx()
                    val pulseAlpha = (1f - pulse) * 0.56f
                    drawRoundRect(
                        color = palette.accentLight.copy(alpha = pulseAlpha),
                        topLeft = Offset(animLeft - spread, animTop - spread),
                        size = Size(holeW + spread * 2f, holeH + spread * 2f),
                        cornerRadius = CornerRadius(animRadius + spread, animRadius + spread),
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                }

                // Crisp stationary gold bevel ring framing the spotlight
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            palette.accentSpecular.copy(alpha = 0.90f),
                            palette.accentPrimary.copy(alpha = 0.85f),
                            palette.accentLight.copy(alpha = 0.78f)
                        ),
                        start = Offset(animLeft, animTop),
                        end = Offset(animRight, animBottom)
                    ),
                    topLeft = Offset(animLeft, animTop),
                    size = Size(holeW, holeH),
                    cornerRadius = cr,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }

            // Editorial Frosted Guide Card placed smartly away from the active element
            Box(
                modifier = Modifier
                    .align(if (step.placeBelowTarget) Alignment.TopCenter else Alignment.BottomCenter)
                    .then(
                        if (step.placeBelowTarget) {
                            Modifier
                                .statusBarsPadding()
                                .padding(top = 86.dp, start = 20.dp, end = 20.dp)
                        } else {
                            Modifier
                                .navigationBarsPadding()
                                .padding(bottom = 104.dp, start = 20.dp, end = 20.dp)
                        }
                    )
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = safeStep,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            val dir = if (targetState > initialState) 1 else -1
                            (fadeIn(tween(240, easing = FmMotion.EaseOutElegant)) +
                                slideInVertically(tween(260, easing = FmMotion.EaseOutElegant)) { it / 8 * dir }) togetherWith
                                (fadeOut(tween(170, easing = FmMotion.EaseOutElegant)) +
                                    slideOutVertically(tween(180, easing = FmMotion.EaseOutElegant)) { -it / 10 * dir })
                        }
                    },
                    label = "tour_card_step"
                ) { activeIdx ->
                    val active = steps[activeIdx]
                    val cardShape = RoundedCornerShape(22.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(palette.surfaceElevated.copy(alpha = 0.96f))
                            .border(width = 1.dp, brush = cardBorder, shape = cardShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = advance
                            )
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                    ) {
                        // Top meta row: eyebrow + quiet Skip action
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(palette.accentContainer)
                                        .border(1.dp, palette.accentPrimary.copy(alpha = 0.45f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = active.icon,
                                        contentDescription = null,
                                        tint = palette.accentLight,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Text(
                                    text = "${active.indexLabel} / 0${steps.size}  ·  ${active.eyebrow}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = supportingFamily,
                                        fontSize = if (isArabic) 12.sp else 10.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        letterSpacing = if (isArabic) 0.sp else 1.8.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = palette.textSecondary
                                )
                            }

                            TextButton(
                                onClick = onFinish,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("home_tour_skip_button")
                            ) {
                                Text(
                                    text = if (isArabic) "تخطّي" else "Skip",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = supportingFamily,
                                        fontSize = if (isArabic) 13.sp else 12.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = palette.textMuted
                                )
                            }
                        }

                        Spacer(Modifier.height(4.dp))

                        Text(
                            text = active.title,
                            style = TextStyle(
                                fontFamily = displayFamily,
                                fontSize = if (isArabic) 28.sp else 32.sp,
                                lineHeight = if (isArabic) 38.sp else 36.sp,
                                fontWeight = FontWeight.Normal,
                                brush = titleBrush,
                                shadow = titleGlow,
                                textAlign = TextAlign.Start
                            )
                        )

                        Spacer(Modifier.height(6.dp))

                        Text(
                            text = active.body,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = supportingFamily,
                                fontSize = if (isArabic) 13.5.sp else 13.sp,
                                lineHeight = if (isArabic) 21.sp else 19.5.sp
                            ),
                            color = palette.textSecondary.copy(alpha = 0.94f)
                        )

                        if (active.chips.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                active.chips.forEach { chip ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(palette.accentContainer.copy(alpha = 0.72f))
                                            .border(
                                                width = 0.8.dp,
                                                color = palette.accentPrimary.copy(alpha = 0.45f),
                                                shape = RoundedCornerShape(999.dp)
                                            )
                                            .padding(horizontal = 9.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = chip,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = supportingFamily,
                                                fontSize = if (isArabic) 11.sp else 10.5.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = palette.accentLight,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.8.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            palette.accentPrimary.copy(alpha = 0.40f),
                                            palette.divider.copy(alpha = 0.65f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )

                        Spacer(Modifier.height(12.dp))

                        // Bottom controls: signature progress dots + sleek Next / Got-it pill
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FmReferenceIndicators(
                                pageCount = steps.size,
                                currentPage = activeIdx
                            )

                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(FmRadius.Pill))
                                    .background(palette.accentContainer)
                                    .border(
                                        width = 1.dp,
                                        color = palette.accentPrimary.copy(alpha = 0.78f),
                                        shape = RoundedCornerShape(FmRadius.Pill)
                                    )
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = ripple(color = palette.accentPrimary.copy(alpha = 0.22f)),
                                        role = Role.Button,
                                        onClick = advance
                                    )
                                    .padding(horizontal = 20.dp, vertical = 10.dp)
                                    .testTag("home_tour_next_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (activeIdx == steps.lastIndex) {
                                            if (isArabic) "ابدأ الآن" else "Start"
                                        } else {
                                            if (isArabic) "التالي" else "Next"
                                        },
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = supportingFamily,
                                            fontSize = if (isArabic) 13.5.sp else 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = if (isArabic) 0.sp else 0.4.sp
                                        ),
                                        color = palette.accentLight
                                    )
                                    Icon(
                                        imageVector = if (activeIdx == steps.lastIndex) FmIcons.Check else FmIcons.Forward,
                                        contentDescription = null,
                                        tint = palette.accentPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
