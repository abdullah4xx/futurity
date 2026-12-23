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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.unit.Dp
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

private const val TOUR_PREFS_NAME = "futurity_ui_tours"

private fun readTourFlag(context: Context, key: String): Boolean = runCatching {
    context.applicationContext
        .getSharedPreferences(TOUR_PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(key, false)
}.getOrDefault(false)

private fun writeTourFlag(context: Context, key: String, seen: Boolean = true) {
    runCatching {
        context.applicationContext
            .getSharedPreferences(TOUR_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(key, seen)
            .apply()
    }
}

object HomeTourPreferences {
    private const val KEY = "home_tour_completed_v3"
    fun hasSeen(context: Context): Boolean = readTourFlag(context, KEY)
    fun markSeen(context: Context) = writeTourFlag(context, KEY, true)
}

object SettingsTourPreferences {
    private const val KEY = "settings_tour_completed_v1"
    fun hasSeen(context: Context): Boolean = readTourFlag(context, KEY)
    fun markSeen(context: Context) = writeTourFlag(context, KEY, true)
}

object VaultTourPreferences {
    private const val KEY = "vault_tour_completed_v1"
    fun hasSeen(context: Context): Boolean = readTourFlag(context, KEY)
    fun markSeen(context: Context) = writeTourFlag(context, KEY, true)
}

data class HomeTourTargets(
    val vault: Rect = Rect.Zero,
    val settings: Rect = Rect.Zero,
    val messageBar: Rect = Rect.Zero,
    val actionCap: Rect = Rect.Zero
)

data class VaultTourTargets(
    val archivedButton: Rect = Rect.Zero,
    val firstCard: Rect = Rect.Zero
)

data class SpotlightTourStep(
    val key: String,
    val eyebrow: String,
    val title: String,
    val body: String,
    val chips: List<String>,
    val icon: ImageVector,
    val targetRect: Rect,
    val isCircle: Boolean = false,
    val cornerRadiusDp: Dp = 22.dp,
    val paddingDp: Dp = 8.dp,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

@Composable
fun HomeFeatureTourOverlay(
    visible: Boolean,
    currentStep: Int,
    targets: HomeTourTargets,
    onStepChange: (Int) -> Unit,
    onFinish: () -> Unit,
    onOpenSettingsTour: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isArabic = LocalAppLanguage.current == AppLanguage.AR

    val steps = remember(isArabic, targets, onOpenSettingsTour) {
        listOf(
            SpotlightTourStep(
                key = "home_vault",
                eyebrow = if (isArabic) "الخزنة والأرشيف" else "VAULT & ARCHIVE",
                title = if (isArabic) "الخزنة والمؤرشف" else "Vault & Archive",
                body = if (isArabic) {
                    "هنا تحفظ رسائلك المختومة بعدّادها الزمني. وعند وصولها اخربش ٧٠٪ من الرقاقة الذهبية لكشف النص أو تشغيل الموجات الصوتية، وتنتقل الرسائل المقروءة تلقائياً إلى المؤرشف."
                } else {
                    "Sealed letters wait here with live countdowns. Scratch 70% of the gold foil on arrival to reveal text or voice waveforms, then opened letters move to Archive."
                },
                chips = if (isArabic) listOf("خربشة الذهب ٧٠٪", "المؤرشف", "موجات الصوت")
                else listOf("70% Gold Scratch", "Auto Archive", "Voice Wave"),
                icon = FmIcons.Archive,
                targetRect = targets.vault,
                isCircle = true
            ),
            SpotlightTourStep(
                key = "home_settings",
                eyebrow = if (isArabic) "المظهر وكل الإعدادات" else "THEMES & ALL SETTINGS",
                title = if (isArabic) "المظهر والحساب وجوجل" else "Themes, Account & Backup",
                body = if (isArabic) {
                    "من هنا تدخل إلى الثيمات الأربعة ومطر الذهب، وحسابك الشخصي وقفل البصمة، والنسخ الاحتياطي التلقائي لحساب جوجل، والإشعارات، والتحديثات، وخزنة الويب."
                } else {
                    "Open Settings for 4 luxury themes, Golden Rain, your account & biometric lock, encrypted Google Backup, notifications, updates, and Web Vault."
                },
                chips = if (isArabic) listOf("4 ثيمات", "حساب جوجل", "كل الإعدادات")
                else listOf("4 Themes", "Google Backup", "All Controls"),
                icon = FmIcons.Settings,
                targetRect = targets.settings,
                isCircle = true,
                actionLabel = if (onOpenSettingsTour != null) {
                    if (isArabic) "افتح جولة الإعدادات" else "Tour Settings"
                } else null,
                onAction = onOpenSettingsTour
            ),
            SpotlightTourStep(
                key = "home_compose",
                eyebrow = if (isArabic) "الرسالة والموعد" else "WRITE & SCHEDULE",
                title = if (isArabic) "اكتب وحدد الموعد" else "Write to Tomorrow",
                body = if (isArabic) {
                    "دوّن رسالتك لنفسك لاحقاً، وعند الإرسال يبدأ الموعد من الوقت الحالي لتضيف الدقائق أو الساعات أو الأيام بضغطة واحدة أو تكتب التاريخ يدوياً."
                } else {
                    "Write anything for your future self; scheduling starts at your current time with cumulative quick-add chips or exact manual date entry."
                },
                chips = if (isArabic) listOf("الوقت الحالي", "إضافة سريعة", "تحديد يدوي")
                else listOf("Live Time", "Quick Chips", "Manual Entry"),
                icon = FmIcons.Edit,
                targetRect = targets.messageBar,
                isCircle = false,
                cornerRadiusDp = 28.dp
            ),
            SpotlightTourStep(
                key = "home_voice",
                eyebrow = if (isArabic) "إرسال أو صوت" else "SEND OR VOICE",
                title = if (isArabic) "كلماتك أو صوتك" else "Send or Speak",
                body = if (isArabic) {
                    "اضغط للتبديل بين الإرسال والميكروفون، أو اضغط مطوّلاً لتسجيل رسالة صوتية بموجات ذهبية حية مع الإيقاف المؤقت والمعاينة قبل الختم."
                } else {
                    "Tap to switch between send and microphone, or press and hold to record a voice capsule with live golden waveforms and pause/preview controls."
                },
                chips = if (isArabic) listOf("موجات حية", "قفل السحب", "معاينة صوتية")
                else listOf("Live Wave", "Slide Lock", "Wave Preview"),
                icon = FmIcons.Mic,
                targetRect = targets.actionCap,
                isCircle = true
            )
        )
    }

    FmSpotlightTourOverlay(
        visible = visible,
        currentStep = currentStep,
        steps = steps,
        onStepChange = onStepChange,
        onFinish = onFinish,
        bottomAnchorPadding = 100.dp,
        topAnchorPadding = 76.dp,
        testTagPrefix = "home_tour",
        modifier = modifier
    )
}

@Composable
fun VaultFeatureTourOverlay(
    visible: Boolean,
    currentStep: Int,
    targets: VaultTourTargets,
    onStepChange: (Int) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isArabic = LocalAppLanguage.current == AppLanguage.AR

    val steps = remember(isArabic, targets) {
        buildList {
            if (targets.archivedButton != Rect.Zero) {
                add(
                    SpotlightTourStep(
                        key = "vault_archived",
                        eyebrow = if (isArabic) "الأرشيف" else "ARCHIVE",
                        title = if (isArabic) "زر المؤرشف" else "Archived Messages",
                        body = if (isArabic) {
                            "هذه أيقونة المؤرشف وبجانبها عدد رسائلك المقروءة. كل رسالة يحين موعدها وتخربش غلافها الذهبي وتفتحها تنتقل تلقائياً إلى هنا."
                        } else {
                            "Your icon-only Archive button shows how many opened capsules you have. Every message you scratch open automatically moves here."
                        },
                        chips = if (isArabic) listOf("أيقونة فقط", "عداد مباشر", "نقل تلقائي")
                        else listOf("Icon Only", "Live Badge", "Auto Move"),
                        icon = FmIcons.Archive,
                        targetRect = targets.archivedButton,
                        isCircle = true,
                        paddingDp = 8.dp
                    )
                )
            }
            if (targets.firstCard != Rect.Zero) {
                add(
                    SpotlightTourStep(
                        key = "vault_card",
                        eyebrow = if (isArabic) "الكبسولة والخربشة" else "GOLD FOIL & VOICE",
                        title = if (isArabic) "خربشة ٧٠٪ والموجات" else "70% Scratch & Waveforms",
                        body = if (isArabic) {
                            "عند انتهاء العدّاد اخربش الرقاقة الذهبية بصوتها التفاعلي حتى ٧٠٪ فتُكشف الرسالة فوراً، وإذا كانت صوتية يظهر مشغّل الموجات التفاعلي."
                        } else {
                            "Once unlocked, scratch 70% of the realistic gold foil to reveal the full letter instantly, or play & scrub interactive golden voice waveforms."
                        },
                        chips = if (isArabic) listOf("٧٠٪ كشف فوري", "صوت واقعي", "موجات تفاعلية")
                        else listOf("70% Instant Reveal", "Realistic Sound", "Wave Scrubber"),
                        icon = FmIcons.Lock,
                        targetRect = targets.firstCard,
                        isCircle = false,
                        cornerRadiusDp = 24.dp,
                        paddingDp = 6.dp
                    )
                )
            }
        }
    }

    FmSpotlightTourOverlay(
        visible = visible && steps.isNotEmpty(),
        currentStep = currentStep,
        steps = steps,
        onStepChange = onStepChange,
        onFinish = onFinish,
        bottomAnchorPadding = 24.dp,
        topAnchorPadding = 74.dp,
        testTagPrefix = "vault_tour",
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FmSpotlightTourOverlay(
    visible: Boolean,
    currentStep: Int,
    steps: List<SpotlightTourStep>,
    onStepChange: (Int) -> Unit,
    onFinish: () -> Unit,
    bottomAnchorPadding: Dp = 24.dp,
    topAnchorPadding: Dp = 74.dp,
    testTagPrefix: String = "tour",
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

    val validSteps = steps
    if (validSteps.isEmpty()) return

    val safeStep = currentStep.coerceIn(0, validSteps.lastIndex)
    val step = validSteps[safeStep]
    val rawTarget = step.targetRect
    val isLastStep = safeStep == validSteps.lastIndex

    BackHandler(enabled = visible) {
        if (safeStep > 0) onStepChange(safeStep - 1) else onFinish()
    }

    AnimatedVisibility(
        visible = visible && rawTarget != Rect.Zero,
        enter = fadeIn(tween(durationMillis = if (reducedMotion) 0 else 300, easing = FmMotion.EaseOutElegant)),
        exit = fadeOut(tween(durationMillis = if (reducedMotion) 0 else 220, easing = FmMotion.EaseOutElegant)),
        modifier = modifier
            .fillMaxSize()
            .testTag("${testTagPrefix}_overlay")
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            val viewportHeightPx = with(density) { maxHeight.toPx() }

            val padPx = with(density) { step.paddingDp.toPx() }
            val targetLeft = rawTarget.left - padPx
            val targetTop = rawTarget.top - padPx
            val targetRight = rawTarget.right + padPx
            val targetBottom = rawTarget.bottom + padPx
            val targetRadius = if (step.isCircle) {
                maxOf(targetRight - targetLeft, targetBottom - targetTop) / 2f
            } else {
                with(density) { step.cornerRadiusDp.toPx() }
            }

            val morphSpec = tween<Float>(
                durationMillis = if (reducedMotion) 0 else 420,
                easing = FmMotion.EaseOutElegant
            )
            val animLeft by animateFloatAsState(targetLeft, morphSpec, label = "${testTagPrefix}_left")
            val animTop by animateFloatAsState(targetTop, morphSpec, label = "${testTagPrefix}_top")
            val animRight by animateFloatAsState(targetRight, morphSpec, label = "${testTagPrefix}_right")
            val animBottom by animateFloatAsState(targetBottom, morphSpec, label = "${testTagPrefix}_bottom")
            val animRadius by animateFloatAsState(targetRadius, morphSpec, label = "${testTagPrefix}_radius")

            val infinite = rememberInfiniteTransition(label = "${testTagPrefix}_pulse")
            val pulse by if (reducedMotion) {
                remember { mutableFloatStateOf(0f) }
            } else {
                infinite.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1900, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "${testTagPrefix}_pulse_frac"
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

            // Place guide card opposite the active target so it NEVER obscures what is pointed at
            val placeAtTop = rawTarget.center.y > viewportHeightPx * 0.46f

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = advance
                    )
            ) {
                // Dimming veil with live morphing cutout + breathing radar halo
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                ) {
                    drawRect(color = scrimColor)

                    val holeW = (animRight - animLeft).coerceAtLeast(1f)
                    val holeH = (animBottom - animTop).coerceAtLeast(1f)
                    val cr = CornerRadius(animRadius, animRadius)

                    drawRoundRect(
                        color = Color.Transparent,
                        topLeft = Offset(animLeft, animTop),
                        size = Size(holeW, holeH),
                        cornerRadius = cr,
                        blendMode = BlendMode.Clear
                    )

                    if (!reducedMotion) {
                        val spread = pulse * 13.dp.toPx()
                        val pulseAlpha = (1f - pulse) * 0.56f
                        drawRoundRect(
                            color = palette.accentLight.copy(alpha = pulseAlpha),
                            topLeft = Offset(animLeft - spread, animTop - spread),
                            size = Size(holeW + spread * 2f, holeH + spread * 2f),
                            cornerRadius = CornerRadius(animRadius + spread, animRadius + spread),
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                    }

                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                palette.accentSpecular.copy(alpha = 0.92f),
                                palette.accentPrimary.copy(alpha = 0.88f),
                                palette.accentLight.copy(alpha = 0.80f)
                            ),
                            start = Offset(animLeft, animTop),
                            end = Offset(animRight, animBottom)
                        ),
                        topLeft = Offset(animLeft, animTop),
                        size = Size(holeW, holeH),
                        cornerRadius = cr,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }

                Box(
                    modifier = Modifier
                        .align(if (placeAtTop) Alignment.TopCenter else Alignment.BottomCenter)
                        .then(
                            if (placeAtTop) {
                                Modifier
                                    .statusBarsPadding()
                                    .padding(top = topAnchorPadding, start = 18.dp, end = 18.dp)
                            } else {
                                Modifier
                                    .navigationBarsPadding()
                                    .padding(bottom = bottomAnchorPadding, start = 18.dp, end = 18.dp)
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
                        label = "${testTagPrefix}_card_step"
                    ) { activeIdx ->
                        val active = validSteps[activeIdx.coerceIn(0, validSteps.lastIndex)]
                        val cardShape = RoundedCornerShape(22.dp)
                        val indexFormatted = (activeIdx + 1).toString().padStart(2, '0')
                        val totalFormatted = validSteps.size.toString().padStart(2, '0')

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
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                        ) {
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
                                        text = "$indexFormatted / $totalFormatted  ·  ${active.eyebrow}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = supportingFamily,
                                            fontSize = if (isArabic) 12.sp else 10.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            letterSpacing = if (isArabic) 0.sp else 1.5.sp,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = palette.textSecondary
                                    )
                                }

                                TextButton(
                                    onClick = onFinish,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("${testTagPrefix}_skip_button")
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

                            Spacer(Modifier.height(2.dp))

                            Text(
                                text = active.title,
                                style = TextStyle(
                                    fontFamily = displayFamily,
                                    fontSize = if (isArabic) 26.sp else 30.sp,
                                    lineHeight = if (isArabic) 34.sp else 34.sp,
                                    fontWeight = FontWeight.Normal,
                                    brush = titleBrush,
                                    shadow = titleGlow,
                                    textAlign = TextAlign.Start
                                )
                            )

                            Spacer(Modifier.height(5.dp))

                            Text(
                                text = active.body,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = supportingFamily,
                                    fontSize = if (isArabic) 13.5.sp else 13.sp,
                                    lineHeight = if (isArabic) 20.5.sp else 19.sp
                                ),
                                color = palette.textSecondary.copy(alpha = 0.94f)
                            )

                            if (active.chips.isNotEmpty()) {
                                Spacer(Modifier.height(9.dp))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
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

                            Spacer(Modifier.height(10.dp))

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

                            Spacer(Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FmReferenceIndicators(
                                    pageCount = validSteps.size,
                                    currentPage = activeIdx
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val actionLbl = active.actionLabel
                                    val actionCb = active.onAction
                                    if (actionLbl != null && actionCb != null) {
                                        Box(
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(FmRadius.Pill))
                                                .border(
                                                    width = 1.dp,
                                                    color = palette.accentPrimary.copy(alpha = 0.55f),
                                                    shape = RoundedCornerShape(FmRadius.Pill)
                                                )
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = ripple(color = palette.accentPrimary.copy(alpha = 0.18f)),
                                                    role = Role.Button,
                                                    onClick = actionCb
                                                )
                                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                                .testTag("${testTagPrefix}_action_button"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = actionLbl,
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontFamily = supportingFamily,
                                                    fontSize = if (isArabic) 12.5.sp else 12.sp,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                color = palette.accentLight
                                            )
                                        }
                                    }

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
                                            .testTag("${testTagPrefix}_next_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = if (activeIdx == validSteps.lastIndex) {
                                                    if (isArabic) "تم" else "Done"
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
                                                imageVector = if (activeIdx == validSteps.lastIndex) FmIcons.Check else FmIcons.Forward,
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
    }
}
