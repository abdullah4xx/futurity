package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.sin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.core.util.DeleteAuthHelper
import com.example.data.model.RainIntensity
import com.example.ui.components.FmAtmosphericBackdrop
import com.example.ui.components.FmLanguageTogglePill
import com.example.ui.components.FmPasswordEyeIconButton
import com.example.ui.components.FmSunburstIcon
import com.example.ui.components.GoldenRainCascadeOverlay
import com.example.ui.theme.CaveatFamily
import com.example.ui.theme.FmIcons
import androidx.compose.ui.text.style.TextDirection
import com.example.core.util.JoinLink
import com.example.ui.theme.FmMotion
import com.example.ui.theme.FmRadius
import com.example.ui.theme.LocalFmPalette
import com.example.ui.theme.LocalUseSystemFont
import com.example.ui.theme.appDisplayFontFamily
import com.example.ui.theme.appSupportingFontFamily

/**
 * Quiet-luxury Sign-In screen aligned seamlessly with FuturitySplash, Onboarding, and Home:
 * - Atmospheric obsidian/ivory backdrop with optional crystalline Golden Rain
 * - Living breathing sunburst crest with rotating watchmaker orbit ring
 * - Calligraphic metallic title & hairline divider
 * - Bespoke matte capsule inputs with animated gold focus glow
 * - Signature integrated pill submit bar with flush circular web-signup cap
 */
@Composable
fun AuthScreen(
    onLoginSuccess: (username: String, password: String) -> Unit,
    onBack: () -> Unit,
    isLoading: Boolean = false,
    externalError: String? = null,
    modifier: Modifier = Modifier,
    goldenRainEnabled: Boolean = true,
    rainIntensity: RainIntensity = RainIntensity.BALANCED,
    savedBiometricUsername: String? = null,
    pendingBiometricEnrollmentUsername: String? = null,
    onCompleteBiometricEnrollment: ((Boolean) -> Unit)? = null,
    onBiometricSignIn: (() -> Unit)? = null,
    onClearBiometricCredentials: (() -> Unit)? = null,
    onLanguageChange: ((AppLanguage) -> Unit)? = null,
    pendingInviteCode: String? = null,
    tablet: Boolean = false
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val isArabic = language == AppLanguage.AR
    val palette = LocalFmPalette.current
    val reducedMotion = LocalReducedMotion.current
    val useSystemFont = LocalUseSystemFont.current
    val displayFamily = appDisplayFontFamily(language, useSystemFont)
    val supportingFamily = appSupportingFontFamily(language, useSystemFont)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val focusManager = LocalFocusManager.current
    val passwordFocusRequester = remember { FocusRequester() }

    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    // A tapped invite link arrives with its code; the sign-up page is opened with
    // the code already in it, so the person never types it.
    val appliedInvite = JoinLink.normalized(pendingInviteCode)
    val signupUrl = JoinLink.signupUrl(appliedInvite)

    val openSignupUrl: () -> Unit = {
        try {
            uriHandler.openUri(signupUrl)
        } catch (_: Exception) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(signupUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Exception) {}
        }
    }

    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }
    var redirectingToWeb by remember { mutableStateOf(false) }
    val redirectProgress = remember { Animatable(0f) }

    LaunchedEffect(redirectingToWeb, reducedMotion) {
        if (!redirectingToWeb) {
            redirectProgress.snapTo(0f)
            return@LaunchedEffect
        }
        redirectProgress.snapTo(0f)
        val durationMs = if (reducedMotion) 850 else 1550
        redirectProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = FmMotion.EaseOutElegant)
        )
        openSignupUrl()
        delay(280L)
        redirectingToWeb = false
        redirectProgress.snapTo(0f)
    }

    val startWebSignupRedirect: () -> Unit = {
        if (!redirectingToWeb) {
            focusManager.clearFocus()
            redirectingToWeb = true
        }
    }

    val submit: () -> Unit = {
        if (!isLoading) {
            focusManager.clearFocus()
            val cleanUsername = username.trim()
            when {
                cleanUsername.isEmpty() -> {
                    localError = if (isArabic) "يرجى إدخال اسم المستخدم" else "Please enter your username"
                }
                password.isEmpty() -> {
                    localError = if (isArabic) "يرجى إدخال كلمة المرور" else "Please enter your password"
                }
                else -> {
                    localError = null
                    onLoginSuccess(cleanUsername, password)
                }
            }
        }
    }

    val displayedError = localError ?: when (externalError) {
        "EMPTY" -> if (isArabic) "يرجى إدخال جميع البيانات المطلوبة" else "Please enter all required fields"
        "INVALID" -> if (isArabic) "اسم المستخدم أو كلمة المرور غير صحيحة" else "Invalid username or password"
        else -> externalError
    }

    // Staggered quiet entrance choreography
    val reveal = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            reveal.snapTo(1f)
        } else {
            reveal.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 720, easing = FmMotion.EaseOutElegant)
            )
        }
    }

    // Subtle continuous life for the crest orbit & breath
    val infiniteTransition = rememberInfiniteTransition(label = "auth_crest_motion")
    val orbitAngle by if (reducedMotion) {
        remember { mutableStateOf(0f) }
    } else {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 28000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "auth_orbit_angle"
        )
    }
    val crestBreath by if (reducedMotion) {
        remember { mutableStateOf(1f) }
    } else {
        infiniteTransition.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.04f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = FmMotion.EaseOutElegant),
                repeatMode = RepeatMode.Reverse
            ),
            label = "auth_crest_breath"
        )
    }

    val titleBrush = remember(palette.titleGradient) {
        Brush.linearGradient(colors = palette.titleGradient)
    }
    val dividerBrush = remember(palette.accentPrimary, palette.accentLight) {
        Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                palette.accentPrimary.copy(alpha = 0.80f),
                palette.accentLight.copy(alpha = 0.95f),
                palette.accentPrimary.copy(alpha = 0.80f),
                Color.Transparent
            )
        )
    }
    val titleGlow = remember(palette.isLight, palette.accentPrimary) {
        if (palette.isLight) null else Shadow(
            color = palette.accentPrimary.copy(alpha = 0.28f),
            offset = Offset(0f, 3f),
            blurRadius = 24f
        )
    }

    val stageProgress: (Float, Float) -> Float = { start, end ->
        ((reveal.value - start) / (end - start)).coerceIn(0f, 1f)
    }

    FmAtmosphericBackdrop(
        modifier = modifier
            .testTag("auth_screen")
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { focusManager.clearFocus() }
            ),
        strongLightBeam = true
    ) {
        // Upper atmospheric golden rain connecting seamlessly with Onboarding & Home
        GoldenRainCascadeOverlay(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.38f),
            enabled = goldenRainEnabled,
            maxHeightFraction = 0.95f,
            intensity = rainIntensity
        )

        if (tablet) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .widthIn(max = 460.dp)
                    .padding(start = 84.dp, end = 24.dp)
                    .testTag("auth_tablet_brand"),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start
            ) {
                FmSunburstIcon(size = 54.dp, tint = palette.accentPrimary, softGlow = true)
                Spacer(Modifier.height(26.dp))
                Text(
                    text = if (isArabic) "رسائل تُقفل بالذهب حتى موعدها" else "Letters sealed in gold until their moment",
                    style = TextStyle(
                        fontFamily = displayFamily,
                        fontSize = if (isArabic) 40.sp else 42.sp,
                        lineHeight = if (isArabic) 58.sp else 52.sp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = if (isArabic) 0.sp else 0.2.sp
                    ),
                    color = palette.textPrimary,
                    modifier = Modifier.widthIn(max = 420.dp)
                )
                Spacer(Modifier.height(18.dp))
                Box(
                    modifier = Modifier
                        .width(96.dp)
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(palette.accentPrimary.copy(alpha = 0.85f), Color.Transparent)
                            )
                        )
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    text = strings.tagline,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = supportingFamily,
                        fontSize = 14.sp,
                        lineHeight = 22.sp
                    ),
                    color = palette.textSecondary.copy(alpha = 0.78f),
                    modifier = Modifier.widthIn(max = 380.dp)
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 556.dp)
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                palette.accentPrimary.copy(alpha = 0.26f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .align(if (tablet) Alignment.CenterEnd else Alignment.TopCenter)
                .padding(end = if (tablet) 48.dp else 0.dp)
                .widthIn(max = 480.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Minimal single-axis top bar matching OnboardingScreen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("auth_back_button")
                ) {
                    Icon(
                        imageVector = FmIcons.Back,
                        contentDescription = strings.back,
                        tint = palette.accentLight,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onLanguageChange != null) {
                        FmLanguageTogglePill(
                            onLanguageChange = onLanguageChange,
                            testTag = "auth_language_toggle"
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FmSunburstIcon(
                            size = 20.dp,
                            tint = palette.accentPrimary,
                            softGlow = false
                        )
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = palette.textPrimary)) { append("Futur") }
                                withStyle(SpanStyle(color = palette.accentPrimary)) { append("ity") }
                            },
                            style = TextStyle(
                                fontFamily = if (useSystemFont) FontFamily.Default else CaveatFamily,
                                fontSize = 23.sp,
                                fontWeight = FontWeight.Normal,
                                letterSpacing = 0.3.sp
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Living sunburst crest with subtle watchmaker orbit ring
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .graphicsLayer {
                        val p = stageProgress(0.0f, 0.55f)
                        alpha = p
                        val s = 0.86f + 0.14f * p
                        scaleX = s
                        scaleY = s
                    }
                    .drawBehind {
                        val bloomAlpha = (if (palette.isLight) 0.14f else 0.17f) * crestBreath
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    palette.accentLight.copy(alpha = bloomAlpha),
                                    palette.accentPrimary.copy(alpha = bloomAlpha * 0.38f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = size.minDimension * 0.72f
                            ),
                            center = center,
                            radius = size.minDimension * 0.72f
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val ringR = size.minDimension * 0.41f
                    val outerR = size.minDimension * 0.47f

                    // Outer whisper halo
                    drawCircle(
                        color = palette.accentPrimary.copy(alpha = 0.14f),
                        radius = outerR * (0.98f + 0.02f * crestBreath),
                        center = Offset(cx, cy),
                        style = Stroke(width = 0.75.dp.toPx())
                    )

                    // Slowly turning watchmaker arc
                    rotate(degrees = orbitAngle, pivot = Offset(cx, cy)) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                0.0f to Color.Transparent,
                                0.35f to palette.accentPrimary.copy(alpha = 0.16f),
                                0.72f to palette.accentLight.copy(alpha = 0.52f),
                                1.0f to Color.Transparent,
                                center = Offset(cx, cy)
                            ),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(cx - ringR, cy - ringR),
                            size = androidx.compose.ui.geometry.Size(ringR * 2f, ringR * 2f),
                            style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
                        )
                        // Cardinal ticks
                        for (i in 0 until 4) {
                            val angle = i * (Math.PI / 2.0)
                            val cosA = Math.cos(angle).toFloat()
                            val sinA = Math.sin(angle).toFloat()
                            drawLine(
                                color = palette.accentLight.copy(alpha = 0.55f),
                                start = Offset(cx + cosA * (ringR + 3.dp.toPx()), cy + sinA * (ringR + 3.dp.toPx())),
                                end = Offset(cx + cosA * (ringR + 6.5.dp.toPx()), cy + sinA * (ringR + 6.5.dp.toPx())),
                                strokeWidth = 1.1.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }

                FmSunburstIcon(
                    size = 46.dp,
                    tint = palette.accentLight,
                    softGlow = true,
                    modifier = Modifier.graphicsLayer {
                        scaleX = crestBreath
                        scaleY = crestBreath
                    }
                )
            }

            Spacer(Modifier.height(14.dp))

            // Eyebrow label
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.graphicsLayer {
                    val p = stageProgress(0.14f, 0.62f)
                    alpha = p
                    translationY = (1f - p) * 10.dp.toPx()
                }
            ) {
                Box(
                    modifier = Modifier
                        .width(20.dp)
                        .height(1.dp)
                        .background(palette.accentPrimary.copy(alpha = 0.68f))
                )
                Text(
                    text = if (isArabic) "تسجيل الدخول" else "SIGN IN",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = supportingFamily,
                        fontSize = if (isArabic) 12.5.sp else 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = if (isArabic) 0.sp else 2.6.sp
                    ),
                    color = palette.textSecondary.copy(alpha = 0.88f)
                )
                Box(
                    modifier = Modifier
                        .width(20.dp)
                        .height(1.dp)
                        .background(palette.accentPrimary.copy(alpha = 0.68f))
                )
            }

            Spacer(Modifier.height(if (isArabic) 8.dp else 4.dp))

            // Calligraphic metallic display headline (timeless for both first-time & returning visitors)
            Text(
                text = if (isArabic) "خزنتك الخاصة" else "Your private vault",
                style = MaterialTheme.typography.displayMedium.copy(
                    fontFamily = displayFamily,
                    fontSize = if (isArabic) 38.sp else 44.sp,
                    lineHeight = if (isArabic) 50.sp else 48.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = if (isArabic) 0.sp else 0.3.sp,
                    brush = titleBrush,
                    shadow = titleGlow,
                    textAlign = TextAlign.Center
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    val p = stageProgress(0.18f, 0.72f)
                    alpha = p
                    translationY = (1f - p) * 14.dp.toPx()
                }
            )

            Spacer(Modifier.height(10.dp))

            // Center-expanding hairline divider
            Box(
                modifier = Modifier
                    .width(88.dp)
                    .height(1.dp)
                    .graphicsLayer {
                        val p = stageProgress(0.28f, 0.78f)
                        alpha = p
                        scaleX = p
                        transformOrigin = TransformOrigin.Center
                    }
                    .background(dividerBrush)
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = if (isArabic) "أدخل بياناتك لفتح رسائلك المحفوظة للمستقبل" else "Sign in to open your letters sealed for tomorrow",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = supportingFamily,
                    fontSize = if (isArabic) 14.sp else 13.5.sp,
                    lineHeight = if (isArabic) 22.sp else 20.sp,
                    fontWeight = FontWeight.Normal
                ),
                color = palette.textSecondary.copy(alpha = 0.88f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .graphicsLayer {
                        val p = stageProgress(0.32f, 0.82f)
                        alpha = p
                        translationY = (1f - p) * 10.dp.toPx()
                    }
            )

            Spacer(Modifier.height(28.dp))

            // Bespoke quiet-luxury input capsules
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = stageProgress(0.40f, 0.90f)
                        alpha = p
                        translationY = (1f - p) * 16.dp.toPx()
                    },
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                FmAuthCapsuleField(
                    value = username,
                    onValueChange = {
                        username = it
                        localError = null
                    },
                    placeholder = if (isArabic) "اسم المستخدم" else "Username",
                    leadingIcon = FmIcons.Person,
                    supportingFamily = supportingFamily,
                    isArabic = isArabic,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { passwordFocusRequester.requestFocus() }
                    ),
                    inputTestTag = "auth_username_input"
                )

                FmAuthCapsuleField(
                    value = password,
                    onValueChange = {
                        password = it
                        localError = null
                    },
                    placeholder = if (isArabic) "كلمة المرور" else "Password",
                    leadingIcon = FmIcons.Lock,
                    supportingFamily = supportingFamily,
                    isArabic = isArabic,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { submit() }
                    ),
                    focusRequester = passwordFocusRequester,
                    trailingContent = {
                        FmPasswordEyeIconButton(
                            visible = passwordVisible,
                            onToggle = { passwordVisible = !passwordVisible },
                            contentDescription = if (passwordVisible) {
                                if (isArabic) "إخفاء كلمة المرور" else "Hide password"
                            } else {
                                if (isArabic) "إظهار كلمة المرور" else "Show password"
                            },
                            tint = palette.textSecondary.copy(alpha = 0.85f),
                            iconSize = 21.dp,
                            modifier = Modifier.testTag("auth_password_visibility_toggle")
                        )
                    },
                    inputTestTag = "auth_password_input"
                )
            }

            // Animated quiet error banner
            AnimatedVisibility(
                visible = displayedError != null,
                enter = fadeIn(tween(200)) + expandVertically(),
                exit = fadeOut(tween(160)) + shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.errorContainer.copy(alpha = 0.92f))
                        .border(
                            width = 1.dp,
                            color = palette.error.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = FmIcons.Warning,
                        contentDescription = null,
                        tint = palette.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = displayedError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = supportingFamily,
                            fontSize = if (isArabic) 13.sp else 12.5.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = palette.error
                    )
                }
            }

            if (appliedInvite != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surfaceElevated.copy(alpha = 0.72f))
                        .border(
                            width = 1.dp,
                            color = palette.accentPrimary.copy(alpha = 0.42f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("auth_invite_applied_card"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = FmIcons.Check,
                        contentDescription = null,
                        tint = palette.accentPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.inviteLinkAppliedTitle,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = supportingFamily,
                                fontSize = if (isArabic) 13.sp else 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = palette.textPrimary
                        )
                        Text(
                            text = JoinLink.display(appliedInvite),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 14.sp,
                                letterSpacing = 1.sp,
                                textDirection = TextDirection.Ltr
                            ),
                            color = palette.accentSpecular,
                            modifier = Modifier.testTag("auth_invite_applied_code")
                        )
                        Text(
                            text = strings.inviteLinkAppliedBody,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = supportingFamily,
                                fontSize = if (isArabic) 12.sp else 11.5.sp,
                                lineHeight = 16.sp
                            ),
                            color = palette.textMuted
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            // Signature integrated pill submit bar + flush circular web-signup cap
            val btnInteractionSource = remember { MutableInteractionSource() }
            val circleInteractionSource = remember { MutableInteractionSource() }
            val btnPressed by btnInteractionSource.collectIsPressedAsState()
            val circlePressed by circleInteractionSource.collectIsPressedAsState()

            val btnScale by animateFloatAsState(
                targetValue = if (btnPressed && !isLoading && !reducedMotion) 0.985f else 1f,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
                label = "auth_btn_scale"
            )
            val circleScale by animateFloatAsState(
                targetValue = if (circlePressed && !reducedMotion) 0.92f else 1f,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
                label = "auth_circle_scale"
            )

            val trackBorderBrush = remember(palette.pillBorderDim, palette.pillBorderMid, palette.pillBorderBright, isRtl) {
                if (isRtl) {
                    Brush.horizontalGradient(
                        0.0f to palette.pillBorderBright,
                        0.40f to palette.pillBorderMid,
                        1.0f to palette.pillBorderDim
                    )
                } else {
                    Brush.horizontalGradient(
                        0.0f to palette.pillBorderDim,
                        0.60f to palette.pillBorderMid,
                        1.0f to palette.pillBorderBright
                    )
                }
            }
            val capBorderBrush = remember(palette.accentLight, palette.accentPrimary, palette.accentMuted) {
                Brush.linearGradient(
                    colors = listOf(
                        palette.accentLight.copy(alpha = 0.94f),
                        palette.accentPrimary.copy(alpha = 0.82f),
                        palette.accentMuted.copy(alpha = 0.86f)
                    )
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .graphicsLayer {
                        val p = stageProgress(0.50f, 0.96f)
                        alpha = p
                        translationY = (1f - p) * 14.dp.toPx()
                    }
                    .clip(RoundedCornerShape(FmRadius.Pill))
                    .background(palette.pillTrackFill)
                    .border(
                        width = 1.dp,
                        brush = trackBorderBrush,
                        shape = RoundedCornerShape(FmRadius.Pill)
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Primary Sign-In action area
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = btnScale
                            scaleY = btnScale
                        }
                        .clip(RoundedCornerShape(FmRadius.Pill))
                        .clickable(
                            interactionSource = btnInteractionSource,
                            indication = ripple(color = palette.accentPrimary.copy(alpha = 0.20f)),
                            enabled = !isLoading,
                            role = Role.Button,
                            onClick = submit
                        )
                        .testTag("auth_submit_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 20.dp)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 1.6.dp,
                                color = palette.accentLight
                            )
                        } else {
                            Icon(
                                imageVector = FmIcons.Check,
                                contentDescription = null,
                                tint = palette.accentPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = if (isLoading) {
                                if (isArabic) "جاري التحقق..." else "Verifying..."
                            } else {
                                if (isArabic) "دخول إلى الخزنة" else "Enter Vault"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = supportingFamily,
                                fontSize = if (isArabic) 15.sp else 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = if (isArabic) 0.sp else 0.6.sp
                            ),
                            color = palette.textPrimary.copy(alpha = 0.94f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Flush circular end-cap that launches a flying message to the website before redirecting
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .graphicsLayer {
                            scaleX = circleScale
                            scaleY = circleScale
                        }
                        .drawBehind {
                            if (redirectingToWeb) {
                                val p = redirectProgress.value
                                val pulse = (1f - p).coerceIn(0f, 1f)
                                drawCircle(
                                    color = palette.accentLight.copy(alpha = 0.42f * pulse),
                                    radius = size.minDimension * (0.52f + 0.24f * p),
                                    style = Stroke(width = 1.4.dp.toPx())
                                )
                            }
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                colors = if (redirectingToWeb) {
                                    listOf(palette.accentContainer, palette.pillCapBotFill)
                                } else {
                                    listOf(palette.pillCapTopFill, palette.pillCapBotFill)
                                }
                            )
                        )
                        .border(
                            width = if (redirectingToWeb) 1.5.dp else 1.1.dp,
                            brush = capBorderBrush,
                            shape = CircleShape
                        )
                        .clickable(
                            interactionSource = circleInteractionSource,
                            indication = ripple(color = palette.accentLight.copy(alpha = 0.24f)),
                            role = Role.Button,
                            enabled = !redirectingToWeb,
                            onClick = startWebSignupRedirect
                        )
                        .testTag("auth_signup_circle_button"),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = redirectingToWeb,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(tween(200), initialScale = 0.72f)) togetherWith
                                (fadeOut(tween(140)) + scaleOut(tween(160), targetScale = 0.72f))
                        },
                        label = "auth_circle_icon"
                    ) { dispatching ->
                        Icon(
                            imageVector = if (dispatching) FmIcons.Send else FmIcons.PersonAdd,
                            contentDescription = if (isArabic) "إنشاء حساب على الموقع" else "Create account on website",
                            tint = if (dispatching) palette.accentSpecular else palette.accentLight,
                            modifier = Modifier.size(if (dispatching) 20.dp else 21.dp)
                        )
                    }
                }
            }

            // Creative message bubble emerging straight out of the circular cap before opening the website
            AnimatedVisibility(
                visible = redirectingToWeb,
                enter = fadeIn(tween(220)) + expandVertically(
                    expandFrom = Alignment.Top,
                    animationSpec = tween(260, easing = FmMotion.EaseOutElegant)
                ),
                exit = fadeOut(tween(180)) + shrinkVertically(
                    shrinkTowards = Alignment.Top,
                    animationSpec = tween(200, easing = FmMotion.EaseOutElegant)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                FmWebRedirectDispatchBubble(
                    progress = redirectProgress.value,
                    isArabic = isArabic,
                    isRtl = isRtl,
                    supportingFamily = supportingFamily,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            // Saved Biometric (Fingerprint) quick sign-in — auto-enrolls after first verified login
            // and auto-prompts once when returning to AuthScreen with saved credentials.
            var legacyBioAction by remember { mutableStateOf("SIGN_IN") }
            val legacyBioLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) { result ->
                if (legacyBioAction == "ENROLL") {
                    onCompleteBiometricEnrollment?.invoke(result.resultCode == Activity.RESULT_OK)
                } else if (result.resultCode == Activity.RESULT_OK) {
                    onBiometricSignIn?.invoke()
                }
            }

            // Step 1: After first verified backend login, ask user to scan fingerprint to bind & save
            LaunchedEffect(pendingBiometricEnrollmentUsername) {
                val targetUser = pendingBiometricEnrollmentUsername ?: return@LaunchedEffect
                focusManager.clearFocus()
                delay(180L)
                legacyBioAction = "ENROLL"
                DeleteAuthHelper.authenticateForDelete(
                    context = context,
                    title = if (isArabic) "حفظ الدخول بالبصمة" else "Save Fingerprint Login",
                    subtitle = if (isArabic) {
                        "ضع بصمتك لربط حساب @$targetUser والدخول تلقائياً لاحقاً"
                    } else {
                        "Verify once to sign in to @$targetUser with your fingerprint"
                    },
                    onSuccess = { onCompleteBiometricEnrollment?.invoke(true) },
                    onCancelled = { onCompleteBiometricEnrollment?.invoke(false) },
                    onRequestLegacyCredentialIntent = { intent ->
                        legacyBioLauncher.launch(intent)
                    },
                    onUnavailable = { onCompleteBiometricEnrollment?.invoke(false) }
                )
            }

            // Step 2: On subsequent opens, automatically recognize saved credentials & open fingerprint prompt
            var autoPromptedBio by rememberSaveable(savedBiometricUsername) { mutableStateOf(false) }
            LaunchedEffect(savedBiometricUsername, pendingBiometricEnrollmentUsername, externalError) {
                val user = savedBiometricUsername
                if (user != null &&
                    pendingBiometricEnrollmentUsername == null &&
                    externalError == null &&
                    onBiometricSignIn != null &&
                    !autoPromptedBio &&
                    !isLoading
                ) {
                    autoPromptedBio = true
                    delay(480L)
                    legacyBioAction = "SIGN_IN"
                    DeleteAuthHelper.authenticateForDelete(
                        context = context,
                        title = if (isArabic) "الدخول بالبصمة" else "Sign in with Fingerprint",
                        subtitle = if (isArabic) {
                            "تحقق لفتح حساب @$user"
                        } else {
                            "Verify to unlock @$user"
                        },
                        onSuccess = { onBiometricSignIn() },
                        onCancelled = {},
                        onRequestLegacyCredentialIntent = { intent ->
                            legacyBioLauncher.launch(intent)
                        },
                        onUnavailable = {}
                    )
                }
            }

            if (savedBiometricUsername != null && onBiometricSignIn != null) {
                Spacer(Modifier.height(18.dp))

                val bioInteractionSource = remember { MutableInteractionSource() }
                val bioPressed by bioInteractionSource.collectIsPressedAsState()
                val bioScale by animateFloatAsState(
                    targetValue = if (bioPressed && !isLoading && !reducedMotion) 0.985f else 1f,
                    animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
                    label = "auth_bio_scale"
                )

                val triggerBiometricLogin: () -> Unit = {
                    if (!isLoading) {
                        focusManager.clearFocus()
                        localError = null
                        legacyBioAction = "SIGN_IN"
                        DeleteAuthHelper.authenticateForDelete(
                            context = context,
                            title = if (isArabic) "الدخول بالبصمة" else "Sign in with Fingerprint",
                            subtitle = if (isArabic) {
                                "تحقق لفتح حساب @$savedBiometricUsername"
                            } else {
                                "Verify to unlock @$savedBiometricUsername"
                            },
                            onSuccess = { onBiometricSignIn() },
                            onCancelled = {},
                            onRequestLegacyCredentialIntent = { intent ->
                                legacyBioLauncher.launch(intent)
                            },
                            onUnavailable = {
                                localError = if (isArabic) {
                                    "البصمة أو قفل الشاشة غير مفعّل على هذا الجهاز"
                                } else {
                                    "Biometrics or screen lock isn't set up on this device"
                                }
                            }
                        )
                    }
                }

                // Subtle centered separator echoing quiet-luxury cadence
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(0.8.dp)
                            .background(palette.divider.copy(alpha = 0.72f))
                    )
                    Text(
                        text = if (isArabic) "أو" else "OR",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = supportingFamily,
                            fontSize = 11.sp,
                            letterSpacing = if (isArabic) 0.sp else 1.8.sp
                        ),
                        color = palette.textMuted
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(0.8.dp)
                            .background(palette.divider.copy(alpha = 0.72f))
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .graphicsLayer {
                            val p = stageProgress(0.58f, 1.0f)
                            alpha = p
                            scaleX = bioScale
                            scaleY = bioScale
                            translationY = (1f - p) * 10.dp.toPx()
                        }
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.surfacePrimary.copy(alpha = 0.86f))
                        .border(
                            width = 1.dp,
                            color = palette.accentPrimary.copy(alpha = 0.42f),
                            shape = RoundedCornerShape(18.dp)
                        )
                        .clickable(
                            interactionSource = bioInteractionSource,
                            indication = ripple(color = palette.accentPrimary.copy(alpha = 0.16f)),
                            enabled = !isLoading,
                            role = Role.Button,
                            onClick = triggerBiometricLogin
                        )
                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                        .testTag("auth_biometric_button"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(palette.accentContainer)
                            .border(
                                width = 1.dp,
                                color = palette.accentPrimary.copy(alpha = 0.52f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = FmIcons.Fingerprint,
                            contentDescription = null,
                            tint = palette.accentLight,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) "الدخول بالبصمة" else "Sign in with Fingerprint",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = supportingFamily,
                                fontSize = if (isArabic) 14.sp else 13.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = palette.textPrimary.copy(alpha = 0.94f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "@$savedBiometricUsername",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = supportingFamily,
                                fontSize = 12.sp
                            ),
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (onClearBiometricCredentials != null) {
                        IconButton(
                            onClick = onClearBiometricCredentials,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("auth_biometric_clear_button")
                        ) {
                            Icon(
                                imageVector = FmIcons.Close,
                                contentDescription = if (isArabic) "إزالة بيانات البصمة المحفوظة" else "Remove saved fingerprint login",
                                tint = palette.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .graphicsLayer {
                            val p = stageProgress(0.62f, 1.0f)
                            alpha = p
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = FmIcons.Fingerprint,
                        contentDescription = null,
                        tint = palette.accentPrimary.copy(alpha = 0.72f),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isArabic) {
                            "بعد أول دخول ستُحفظ بياناتك تلقائياً للبصمة"
                        } else {
                            "Credentials save automatically for fingerprint sign-in"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = supportingFamily,
                            fontSize = if (isArabic) 12.5.sp else 11.5.sp
                        ),
                        color = palette.textMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun FmWebRedirectDispatchBubble(
    progress: Float,
    isArabic: Boolean,
    isRtl: Boolean,
    supportingFamily: FontFamily,
    modifier: Modifier = Modifier
) {
    val palette = LocalFmPalette.current
    val bubbleShape = RoundedCornerShape(18.dp)
    val bubbleBorder = remember(palette.accentLight, palette.accentPrimary, palette.pillBorderDim) {
        Brush.linearGradient(
            colors = listOf(
                palette.accentLight.copy(alpha = 0.72f),
                palette.accentPrimary.copy(alpha = 0.45f),
                palette.pillBorderDim.copy(alpha = 0.65f)
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("auth_web_redirect_bubble"),
        horizontalAlignment = Alignment.End
    ) {
        // Crisp upward pointer triangle anchored directly beneath the 52dp circular end-cap
        Canvas(
            modifier = Modifier
                .padding(end = 18.dp)
                .width(16.dp)
                .height(9.dp)
        ) {
            val w = size.width
            val h = size.height
            val triFill = Path().apply {
                moveTo(0f, h + 1f)
                lineTo(w / 2f, 0f)
                lineTo(w, h + 1f)
                close()
            }
            val triEdges = Path().apply {
                moveTo(0f, h)
                lineTo(w / 2f, 0f)
                lineTo(w, h)
            }
            drawPath(path = triFill, color = palette.surfaceElevated.copy(alpha = 0.96f))
            drawPath(
                path = triEdges,
                color = palette.accentLight.copy(alpha = 0.68f),
                style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(bubbleShape)
                .background(palette.surfaceElevated.copy(alpha = 0.96f))
                .border(width = 1.dp, brush = bubbleBorder, shape = bubbleShape)
        ) {
            // Mini flying paper-plane animation travelling right into a spinning wireframe browser globe
            // Mini flying paper-plane surfing a wavy golden ribbon straight into the spinning browser globe
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .padding(horizontal = 18.dp, vertical = 6.dp)
            ) {
                val w = size.width
                val h = size.height
                val p = progress.coerceIn(0f, 1f)
                val globeR = 13.dp.toPx()

                val drawFlight = {
                    val x0 = 8.dp.toPx()
                    val x2 = w - globeR - 5.dp.toPx()
                    val yCenter = h * 0.50f
                    val waveCycles = 2.35f
                    val waveAmp = h * 0.30f

                    fun waveX(u: Float): Float = x0 + (x2 - x0) * u
                    fun waveY(u: Float): Float {
                        val env = sin(u * PI.toFloat()).coerceAtLeast(0f)
                        val wave = sin(u * waveCycles * 2f * PI.toFloat())
                        return yCenter + wave * waveAmp * (0.30f + 0.70f * env)
                    }

                    val x2Pos = x2
                    val y2 = yCenter
                    val totalSteps = 56

                    // Subtle full dotted wavy route guide
                    val fullPath = Path().apply {
                        moveTo(waveX(0f), waveY(0f))
                        for (s in 1..totalSteps) {
                            val u = s.toFloat() / totalSteps
                            lineTo(waveX(u), waveY(u))
                        }
                    }
                    drawPath(
                        path = fullPath,
                        color = palette.accentPrimary.copy(alpha = 0.24f),
                        style = Stroke(
                            width = 1.3.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        )
                    )

                    // Origin anchor dot
                    drawCircle(
                        color = palette.accentPrimary.copy(alpha = 0.65f),
                        radius = 2.7.dp.toPx(),
                        center = Offset(waveX(0f), waveY(0f))
                    )

                    // Live glowing wavy golden ribbon trailing right behind the paper plane
                    if (p > 0.01f) {
                        val activeSteps = (totalSteps * p).toInt().coerceAtLeast(8)
                        val trailPath = Path().apply {
                            moveTo(waveX(0f), waveY(0f))
                            for (s in 1..activeSteps) {
                                val u = (s.toFloat() / activeSteps) * p
                                lineTo(waveX(u), waveY(u))
                            }
                        }
                        drawPath(
                            path = trailPath,
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    palette.accentDeep.copy(alpha = 0.35f),
                                    palette.accentPrimary,
                                    palette.accentLight,
                                    palette.accentSpecular
                                ),
                                startX = x0,
                                endX = waveX(p).coerceAtLeast(x0 + 1f)
                            ),
                            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    // Destination spinning wireframe Browser Globe (كرة التصفح)
                    val globeGlow = 0.16f + 0.28f * p
                    val arrivalBurst = ((p - 0.72f) / 0.28f).coerceIn(0f, 1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                palette.accentLight.copy(alpha = globeGlow),
                                palette.accentPrimary.copy(alpha = globeGlow * 0.32f),
                                Color.Transparent
                            ),
                            center = Offset(x2, y2),
                            radius = globeR * (1.75f + 0.35f * arrivalBurst)
                        ),
                        center = Offset(x2, y2),
                        radius = globeR * (1.75f + 0.35f * arrivalBurst)
                    )

                    // Arrival ripple wave expanding around globe when the message lands
                    if (arrivalBurst > 0.01f) {
                        drawCircle(
                            color = palette.accentSpecular.copy(alpha = (1f - arrivalBurst) * 0.72f),
                            radius = globeR * (1.02f + 0.58f * arrivalBurst),
                            center = Offset(x2, y2),
                            style = Stroke(width = 1.3.dp.toPx())
                        )
                    }

                    // Inner sphere body
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                palette.accentContainer.copy(alpha = 0.92f),
                                palette.pillCapBotFill.copy(alpha = 0.95f)
                            ),
                            center = Offset(x2 - globeR * 0.25f, y2 - globeR * 0.28f),
                            radius = globeR * 1.4f
                        ),
                        radius = globeR,
                        center = Offset(x2, y2)
                    )

                    val wireColor = palette.accentLight.copy(alpha = 0.68f + 0.30f * p)
                    val innerWireColor = palette.accentPrimary.copy(alpha = 0.52f + 0.30f * p)

                    // Rotating meridian ellipses creating a live 3D spinning globe illusion
                    val spin = p * PI.toFloat() * 1.6f
                    val m1HalfW = (kotlin.math.abs(Math.cos(spin.toDouble())).toFloat() * globeR).coerceAtLeast(1.dp.toPx())
                    val m2HalfW = (kotlin.math.abs(Math.cos((spin + PI / 2.0))).toFloat() * globeR).coerceAtLeast(1.dp.toPx())
                    drawOval(
                        color = innerWireColor,
                        topLeft = Offset(x2 - m1HalfW, y2 - globeR),
                        size = androidx.compose.ui.geometry.Size(m1HalfW * 2f, globeR * 2f),
                        style = Stroke(width = 0.95.dp.toPx())
                    )
                    drawOval(
                        color = innerWireColor.copy(alpha = innerWireColor.alpha * 0.62f),
                        topLeft = Offset(x2 - m2HalfW, y2 - globeR),
                        size = androidx.compose.ui.geometry.Size(m2HalfW * 2f, globeR * 2f),
                        style = Stroke(width = 0.85.dp.toPx())
                    )

                    // Equator + upper/lower latitude lines
                    val latOffsetY = globeR * 0.48f
                    val latHalfW = kotlin.math.sqrt((globeR * globeR - latOffsetY * latOffsetY).coerceAtLeast(0f))
                    drawLine(
                        color = wireColor.copy(alpha = 0.72f),
                        start = Offset(x2 - globeR, y2),
                        end = Offset(x2 + globeR, y2),
                        strokeWidth = 0.95.dp.toPx()
                    )
                    drawLine(
                        color = innerWireColor.copy(alpha = 0.62f),
                        start = Offset(x2 - latHalfW, y2 - latOffsetY),
                        end = Offset(x2 + latHalfW, y2 - latOffsetY),
                        strokeWidth = 0.8.dp.toPx()
                    )
                    drawLine(
                        color = innerWireColor.copy(alpha = 0.62f),
                        start = Offset(x2 - latHalfW, y2 + latOffsetY),
                        end = Offset(x2 + latHalfW, y2 + latOffsetY),
                        strokeWidth = 0.8.dp.toPx()
                    )

                    // Crisp outer globe rim
                    drawCircle(
                        color = wireColor,
                        radius = globeR,
                        center = Offset(x2, y2),
                        style = Stroke(width = 1.25.dp.toPx())
                    )

                    // Paper plane position & exact wave tangent angle so it pitches smoothly over crests and troughs
                    val px = waveX(p)
                    val py = waveY(p)
                    val u0 = (p - 0.012f).coerceIn(0f, 1f)
                    val u1 = (p + 0.012f).coerceIn(0f, 1f)
                    val dx = waveX(u1) - waveX(u0)
                    val dy = waveY(u1) - waveY(u0)
                    val angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                    val planeScale = 1f - 0.36f * arrivalBurst
                    val planeLen = 11.dp.toPx() * planeScale

                    rotate(degrees = angleDeg, pivot = Offset(px, py)) {
                        val upperWing = Path().apply {
                            moveTo(px + planeLen, py)
                            lineTo(px - planeLen * 0.78f, py - planeLen * 0.56f)
                            lineTo(px - planeLen * 0.34f, py)
                            close()
                        }
                        val lowerWing = Path().apply {
                            moveTo(px + planeLen, py)
                            lineTo(px - planeLen * 0.34f, py)
                            lineTo(px - planeLen * 0.78f, py + planeLen * 0.52f)
                            close()
                        }
                        drawPath(path = upperWing, color = palette.accentSpecular)
                        drawPath(path = lowerWing, color = palette.accentPrimary)
                        drawPath(
                            path = upperWing,
                            color = palette.accentDeep.copy(alpha = 0.35f),
                            style = Stroke(width = 0.6.dp.toPx(), join = StrokeJoin.Round)
                        )
                    }
                }

                if (isRtl) {
                    scale(scaleX = -1f, scaleY = 1f, pivot = Offset(w / 2f, h / 2f)) {
                        drawFlight()
                    }
                } else {
                    drawFlight()
                }
            }

            Text(
                text = if (isArabic) {
                    "جاري إرسالك إلى الموقع لإنشاء حساب جديد…"
                } else {
                    "Taking you to the website to create your account…"
                },
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = supportingFamily,
                    fontSize = if (isArabic) 13.sp else 12.5.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = palette.textPrimary.copy(alpha = 0.92f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
            )
        }
    }
}

@Composable
private fun FmAuthCapsuleField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    supportingFamily: FontFamily,
    isArabic: Boolean,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    inputTestTag: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val palette = LocalFmPalette.current
    var isFocused by remember { mutableStateOf(false) }

    val borderColor by animateColorAsState(
        targetValue = if (isFocused) palette.accentPrimary.copy(alpha = 0.88f) else palette.pillBorderDim.copy(alpha = 0.65f),
        animationSpec = tween(durationMillis = FmMotion.FastMs, easing = FmMotion.EaseOutElegant),
        label = "auth_field_border"
    )
    val iconColor by animateColorAsState(
        targetValue = if (isFocused || value.isNotEmpty()) palette.accentLight else palette.textMuted,
        animationSpec = tween(durationMillis = FmMotion.FastMs, easing = FmMotion.EaseOutElegant),
        label = "auth_field_icon"
    )
    val fieldBg by animateColorAsState(
        targetValue = if (isFocused) palette.surfaceElevated.copy(alpha = 0.92f) else palette.pillTrackFill,
        animationSpec = tween(durationMillis = FmMotion.FastMs, easing = FmMotion.EaseOutElegant),
        label = "auth_field_bg"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(fieldBg)
            .border(
                width = if (isFocused) 1.2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(18.dp)
            )
            .padding(start = 16.dp, end = if (trailingContent != null) 4.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = leadingIcon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(20.dp)
        )

        Spacer(Modifier.width(12.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                cursorBrush = SolidColor(palette.accentPrimary),
                textStyle = TextStyle(
                    fontFamily = supportingFamily,
                    fontSize = if (isArabic) 15.sp else 14.5.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Normal,
                    color = palette.textPrimary
                ),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = TextStyle(
                                    fontFamily = supportingFamily,
                                    fontSize = if (isArabic) 14.5.sp else 14.sp,
                                    color = palette.textMuted.copy(alpha = 0.85f)
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                    .onFocusChanged { isFocused = it.isFocused }
                    .testTag(inputTestTag)
            )
        }

        if (trailingContent != null) {
            trailingContent()
        }
    }
}
