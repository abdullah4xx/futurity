package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.R
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontFamily
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.data.model.DeliveryStatus
import com.example.ui.theme.ArefRuqaaFamily
import com.example.ui.theme.CaveatFamily
import com.example.ui.theme.FmColors
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmMotion
import com.example.ui.theme.FmRadius
import com.example.ui.theme.FmSpacing
import com.example.ui.theme.LocalFmPalette
import com.example.ui.theme.LocalUseSystemFont
import com.example.ui.theme.appDisplayFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Signature 16-ray sharp sunburst emblem directly mirroring the top-right star in the reference image.
 */
@Composable
fun FmSunburstIcon(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    tint: Color = LocalFmPalette.current.accentLight,
    softGlow: Boolean = true
) {
    val palette = LocalFmPalette.current
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val outerLong = this.size.minDimension * 0.48f
        val outerShort = this.size.minDimension * 0.34f
        val innerR = this.size.minDimension * 0.16f

        if (softGlow) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tint.copy(alpha = 0.28f),
                        tint.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = this.size.minDimension * 0.50f
                ),
                center = Offset(cx, cy),
                radius = this.size.minDimension * 0.50f
            )
        }

        val rayCount = 18
        val step = (2.0 * PI) / rayCount
        val halfBase = step * 0.26
        val path = Path()
        for (i in 0 until rayCount) {
            val angle = i * step - PI / 2.0
            val tipR = if (i % 2 == 0) outerLong else outerShort
            val tipX = cx + (cos(angle) * tipR).toFloat()
            val tipY = cy + (sin(angle) * tipR).toFloat()
            val leftX = cx + (cos(angle - halfBase) * innerR).toFloat()
            val leftY = cy + (sin(angle - halfBase) * innerR).toFloat()
            val rightX = cx + (cos(angle + halfBase) * innerR).toFloat()
            val rightY = cy + (sin(angle + halfBase) * innerR).toFloat()
            path.moveTo(leftX, leftY)
            path.lineTo(tipX, tipY)
            path.lineTo(rightX, rightY)
            path.close()
        }
        drawPath(path = path, color = tint)
        drawCircle(color = palette.textPrimary.copy(alpha = 0.96f), radius = innerR * 1.15f, center = Offset(cx, cy))
    }
}

/**
 * Stacked 3-line editorial brand mark matching the exact top-left cadence of the reference
 * ("Your / Daily / Journal" -> "Your / Future / Me").
 */
@Composable
fun FmStackedBrandTitle(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 17.sp
) {
    val language = LocalAppLanguage.current
    val palette = LocalFmPalette.current
    val useSystemFont = LocalUseSystemFont.current
    val family = appDisplayFontFamily(language, useSystemFont)
    val lineHeight = if (language == AppLanguage.AR) (fontSize.value * 1.35f).sp else (fontSize.value * 1.12f).sp

    val text = buildAnnotatedString {
        if (language == AppLanguage.AR) {
            withStyle(SpanStyle(color = palette.textPrimary)) { append("رسائلك\n") }
            withStyle(SpanStyle(color = palette.textPrimary)) { append("الخاصة\n") }
            withStyle(SpanStyle(color = palette.accentPrimary)) { append("للمستقبل") }
        } else {
            withStyle(SpanStyle(color = palette.textPrimary)) { append("Your\n") }
            withStyle(SpanStyle(color = palette.textPrimary)) { append("Future\n") }
            withStyle(SpanStyle(color = palette.accentPrimary)) { append("Me") }
        }
    }
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge.copy(
            fontFamily = family,
            fontSize = fontSize,
            lineHeight = lineHeight,
            fontWeight = FontWeight.Normal,
            letterSpacing = if (useSystemFont || language == AppLanguage.AR) 0.sp else 0.15.sp
        ),
        modifier = modifier
    )
}

/**
 * Single-line inline FutureMe wordmark: "Future" in warm matte white, "Me" in accent tint.
 */
@Composable
fun FmWordmark(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 22.sp,
    letterSpacing: TextUnit = 0.2.sp
) {
    val palette = LocalFmPalette.current
    val useSystemFont = LocalUseSystemFont.current
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = palette.textPrimary)) { append("Future") }
            withStyle(SpanStyle(color = palette.accentPrimary)) { append("Me") }
        },
        style = MaterialTheme.typography.headlineMedium.copy(
            fontFamily = if (useSystemFont) FontFamily.Default else CaveatFamily,
            fontSize = fontSize,
            fontWeight = FontWeight.Normal,
            letterSpacing = letterSpacing
        ),
        maxLines = 1,
        modifier = modifier
    )
}

/**
 * Exact reference pagination indicators:
 * Left/start-aligned, active elongated muted pill bar + inactive tiny HOLLOW outlined circles.
 */
@Composable
fun FmReferenceIndicators(
    pageCount: Int,
    currentPage: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalFmPalette.current
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(pageCount) { index ->
            val selected = index == currentPage
            val width by animateDpAsState(
                targetValue = if (selected) 18.dp else 5.5.dp,
                animationSpec = FmMotion.smoothTween(FmMotion.NormalMs),
                label = "ref_ind_w"
            )
            val fillColor by animateColorAsState(
                targetValue = if (selected) palette.accentPrimary.copy(alpha = 0.85f) else Color.Transparent,
                animationSpec = FmMotion.smoothTween(FmMotion.NormalMs),
                label = "ref_ind_fill"
            )
            val strokeColor by animateColorAsState(
                targetValue = if (selected) palette.accentPrimary.copy(alpha = 0.85f) else palette.textMuted,
                animationSpec = FmMotion.smoothTween(FmMotion.NormalMs),
                label = "ref_ind_stroke"
            )
            Box(
                modifier = Modifier
                    .height(if (selected) 4.dp else 5.5.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(fillColor)
                    .border(width = 1.dp, color = strokeColor, shape = CircleShape)
            )
        }
    }
}

/**
 * Reference-exact bottom send pill rectangle with a subtle antique gold touch:
 * - Sleek 46dp matte obsidian capsule with crisp 1dp gold-tinted gradient outline
 * - Full-height 52dp flush circular arrow cap at the trailing end (exact +3dp crest top & bottom)
 *   joined mathematically at the exact circle-rail intersection with zero clipping or double borders
 * - Refined start-aligned 13.5sp sans-serif label and delicate 16dp centered arrow
 * - Fully mirrored for Arabic RTL layouts
 */
@Composable
fun FmPillArrowButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    testTag: String? = null
) {
    val reducedMotion = LocalReducedMotion.current
    val isRtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion && enabled && !loading) 0.986f else 1f,
        animationSpec = FmMotion.pressSpring(),
        label = "pill_scale"
    )
    val goldAlpha by animateFloatAsState(
        targetValue = when {
            !enabled -> 0.24f
            pressed -> 1f
            else -> 0.88f
        },
        animationSpec = FmMotion.smoothTween(FmMotion.FastMs),
        label = "pill_gold_alpha"
    )

    val palette = LocalFmPalette.current
    val pillDim = palette.pillBorderDim.copy(alpha = 0.68f * goldAlpha + 0.24f)
    val pillMid = palette.pillBorderMid.copy(alpha = 0.84f * goldAlpha + 0.12f)
    val pillBright = palette.pillBorderBright.copy(alpha = 0.86f * goldAlpha + 0.08f)
    val capHighlight = palette.accentLight.copy(alpha = 0.92f * goldAlpha)
    val capMid = palette.accentPrimary.copy(alpha = 0.78f * goldAlpha)
    val capShadow = palette.accentMuted.copy(alpha = 0.82f * goldAlpha)
    val disabledColor = palette.divider
    val trackFill = palette.pillTrackFill
    val capTopFill = palette.pillCapTopFill
    val capBotFill = palette.pillCapBotFill

    Box(
        modifier = modifier
            .scale(scale)
            .height(52.dp)
            .clip(RoundedCornerShape(FmRadius.Pill))
            .clickable(
                enabled = enabled && !loading,
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(
                    bounded = true,
                    color = palette.accentPrimary.copy(alpha = 0.18f)
                ),
                role = Role.Button,
                onClick = { if (!loading) onClick() }
            )
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(52.dp)) {
            val w = size.width
            val h = size.height
            val cy = h / 2f
            val strokePx = 1.dp.toPx()
            val inset = strokePx / 2f + 0.5.dp.toPx()

            // Exact reference geometry: sleek 46dp track + 52dp flush cap
            val capR = (h / 2f) - inset
            val trackR = (46.dp.toPx() / 2f) - (strokePx / 2f)
            val dxJoin = kotlin.math.sqrt((capR * capR - trackR * trackR).coerceAtLeast(0f))

            val capCx = if (isRtl) inset + capR else w - inset - capR
            val pillEndCx = if (isRtl) w - inset - trackR else inset + trackR
            val topY = cy - trackR
            val botY = cy + trackR

            // Horizontal gold gradient intensifying toward the circular arrow cap
            val trackBrush = if (!enabled) {
                Brush.horizontalGradient(listOf(disabledColor, disabledColor))
            } else if (isRtl) {
                Brush.horizontalGradient(0.0f to pillBright, 0.36f to pillMid, 1.0f to pillDim)
            } else {
                Brush.horizontalGradient(0.0f to pillDim, 0.64f to pillMid, 1.0f to pillBright)
            }

            // Fill + seamless open-ended rail path joining exactly at the circle edge
            val pillFillPath = Path()
            val pillStrokePath = Path()
            if (!isRtl) {
                val joinX = capCx - dxJoin
                pillFillPath.moveTo(joinX, topY)
                pillFillPath.lineTo(pillEndCx, topY)
                pillFillPath.arcTo(
                    rect = androidx.compose.ui.geometry.Rect(
                        left = pillEndCx - trackR,
                        top = topY,
                        right = pillEndCx + trackR,
                        bottom = botY
                    ),
                    startAngleDegrees = -90f,
                    sweepAngleDegrees = -180f,
                    forceMoveTo = false
                )
                pillFillPath.lineTo(capCx, botY)
                pillFillPath.lineTo(capCx, topY)
                pillFillPath.close()

                pillStrokePath.moveTo(joinX, topY)
                pillStrokePath.lineTo(pillEndCx, topY)
                pillStrokePath.arcTo(
                    rect = androidx.compose.ui.geometry.Rect(
                        left = pillEndCx - trackR,
                        top = topY,
                        right = pillEndCx + trackR,
                        bottom = botY
                    ),
                    startAngleDegrees = -90f,
                    sweepAngleDegrees = -180f,
                    forceMoveTo = false
                )
                pillStrokePath.lineTo(joinX, botY)
            } else {
                val joinX = capCx + dxJoin
                pillFillPath.moveTo(joinX, topY)
                pillFillPath.lineTo(pillEndCx, topY)
                pillFillPath.arcTo(
                    rect = androidx.compose.ui.geometry.Rect(
                        left = pillEndCx - trackR,
                        top = topY,
                        right = pillEndCx + trackR,
                        bottom = botY
                    ),
                    startAngleDegrees = -90f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = false
                )
                pillFillPath.lineTo(capCx, botY)
                pillFillPath.lineTo(capCx, topY)
                pillFillPath.close()

                pillStrokePath.moveTo(joinX, topY)
                pillStrokePath.lineTo(pillEndCx, topY)
                pillStrokePath.arcTo(
                    rect = androidx.compose.ui.geometry.Rect(
                        left = pillEndCx - trackR,
                        top = topY,
                        right = pillEndCx + trackR,
                        bottom = botY
                    ),
                    startAngleDegrees = -90f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = false
                )
                pillStrokePath.lineTo(joinX, botY)
            }

            drawPath(path = pillFillPath, color = trackFill)
            drawPath(
                path = pillStrokePath,
                brush = trackBrush,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Subtle ambient metallic whisper around the circular cap
            if (enabled) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.accentLight.copy(alpha = if (pressed) 0.14f else 0.065f),
                            Color.Transparent
                        ),
                        center = Offset(capCx, cy),
                        radius = capR + 4.dp.toPx()
                    ),
                    center = Offset(capCx, cy),
                    radius = capR + 4.dp.toPx()
                )
            }

            // Flush circular arrow cap fill
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = listOf(capTopFill, capBotFill),
                    startY = cy - capR,
                    endY = cy + capR
                ),
                center = Offset(capCx, cy),
                radius = capR
            )

            // Flush circular arrow cap crisp gold rim
            val capBorderBrush = if (!enabled) {
                Brush.linearGradient(listOf(disabledColor, disabledColor))
            } else {
                Brush.linearGradient(
                    colors = listOf(capHighlight, capMid, capShadow),
                    start = Offset(capCx - capR * 0.5f, cy - capR),
                    end = Offset(capCx + capR * 0.5f, cy + capR)
                )
            }
            drawCircle(
                brush = capBorderBrush,
                center = Offset(capCx, cy),
                radius = capR,
                style = Stroke(width = strokePx)
            )
        }

        // Start-aligned delicate label
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 64.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(15.dp),
                    strokeWidth = 1.5.dp,
                    color = palette.accentPrimary
                )
                Spacer(Modifier.width(FmSpacing.Sm))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.2.sp
                ),
                color = if (enabled) palette.textPrimary.copy(alpha = 0.90f) else palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Centered shiny metallic gold paper plane icon with animated particles inside the circular cap
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(52.dp)
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            FmShinyGoldSendPlane(
                iconSize = 21.dp,
                containerSize = 52.dp,
                enabled = enabled,
                pressed = pressed,
                mirrorForRtl = false
            )
        }
    }
}

/**
 * The line that names a capsule before it is written.
 *
 * It sits directly above the composer pill and borrows its language: the same matte obsidian fill,
 * the same thin gold edge, and a short gold stroke at the leading edge so the eye reads it as the
 * title of the bar under it. One line only; the title is a name, not a second letter.
 */
@Composable
fun FmCapsuleTitleField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    testTag: String = "capsule_title_field"
) {
    val palette = LocalFmPalette.current
    val language = LocalAppLanguage.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val isAr = language == AppLanguage.AR
    val focusManager = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }
    val borderAlpha by animateFloatAsState(
        targetValue = if (isFocused || value.isNotEmpty()) 0.62f else 0.34f,
        animationSpec = tween(durationMillis = 220),
        label = "capsule_title_border"
    )

    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        palette.surfaceElevated.copy(alpha = 0.82f),
                        palette.surfacePrimary.copy(alpha = 0.90f)
                    )
                )
            )
            .border(
                width = 1.dp,
                color = palette.accentPrimary.copy(alpha = borderAlpha),
                shape = RoundedCornerShape(16.dp)
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .width(2.5.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            palette.accentLight.copy(alpha = 0.95f),
                            palette.accentPrimary.copy(alpha = 0.55f)
                        )
                    )
                )
        )
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.labelLarge.copy(
                    fontSize = if (isAr) 15.sp else 16.sp,
                    lineHeight = if (isAr) 20.sp else 21.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = if (isAr) 0.sp else 0.15.sp,
                    color = palette.textPrimary.copy(alpha = 0.95f),
                    textAlign = if (isRtl) TextAlign.End else TextAlign.Start
                ),
                cursorBrush = SolidColor(palette.accentPrimary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focusManager.clearFocus() }),
                decorationBox = { innerTextField ->
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = if (isAr) 14.sp else 15.sp,
                                    lineHeight = if (isAr) 19.sp else 20.sp,
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = if (isAr) 0.sp else 0.2.sp,
                                    textAlign = if (isRtl) TextAlign.End else TextAlign.Start
                                ),
                                color = palette.textPrimary.copy(alpha = 0.48f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { isFocused = it.isFocused }
                    .testTag(testTag)
            )
        }
    }
}

/**
 * Editable version of the reference bottom send pill rectangle:
 * - Same exact 46dp matte obsidian capsule with thin 1dp gold-tinted gradient outline
 * - Same exact 52dp flush circular cap with the animated shiny gold paper plane icon
 * - Tapping anywhere on the capsule focuses the BasicTextField and opens the keyboard
 * - Smoothly expands up to 4 lines if the user writes a longer message while keeping the cap anchored bottom-end
 * - Fully mirrored for Arabic RTL layouts
 */
@Composable
fun FmPillInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSendClick: () -> Unit,
    modifier: Modifier = Modifier,
    inputTestTag: String? = null,
    sendTestTag: String? = null,
    onEmptyCapToggle: ((showMic: Boolean) -> Unit)? = null,
    voicePhase: VoiceCapturePhase = VoiceCapturePhase.IDLE,
    voiceElapsedMsProvider: () -> Long = { 0L },
    voiceAmplitudesProvider: () -> List<Float> = { emptyList() },
    voiceElapsedMs: Long = 0L,
    voiceAmplitudes: List<Float> = emptyList(),
    onVoiceHoldStart: () -> Boolean = { false },
    onVoiceLock: () -> Unit = {},
    onVoiceCancel: () -> Unit = {},
    onVoiceReleaseFinish: () -> Unit = {},
    onVoiceSendClick: () -> Unit = {},
    onVoiceDeleteClick: () -> Unit = {},
    onVoiceTogglePauseClick: () -> Unit = {}
) {
    val reducedMotion = LocalReducedMotion.current
    val isRtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    val strings = LocalAppStrings.current
    val palette = LocalFmPalette.current
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    var isFocused by remember { mutableStateOf(false) }
    var showMicWhenEmpty by rememberSaveable { mutableStateOf(false) }

    // Continuous finger tracking offsets (kept outside hit box so touch coords never jitter)
    var capPressed by remember { mutableStateOf(false) }
    var rawDragX by remember { mutableFloatStateOf(0f) }
    var rawDragY by remember { mutableFloatStateOf(0f) }

    val lockThresholdPx = with(density) { 82.dp.toPx() }
    val cancelThresholdPx = with(density) { 104.dp.toPx() }
    val maxLiftPx = with(density) { 82.dp.toPx() }
    val maxSlideXPx = with(density) { 48.dp.toPx() }

    val hasText = value.isNotBlank()
    val isRecordingAny = voicePhase != VoiceCapturePhase.IDLE
    val isRecordingLockedOrPaused = voicePhase == VoiceCapturePhase.LOCKED || voicePhase == VoiceCapturePhase.PAUSED
    // Show gold paper plane when user has text OR when recording is locked/paused (acts as Send)
    val showingMic = !hasText && !isRecordingLockedOrPaused && (showMicWhenEmpty || voicePhase == VoiceCapturePhase.HOLDING)

    val lockProgress = if (voicePhase == VoiceCapturePhase.HOLDING) {
        ((-rawDragY) / lockThresholdPx).coerceIn(0f, 1f)
    } else {
        0f
    }
    val cancelProgress = if (voicePhase == VoiceCapturePhase.HOLDING) {
        val dirDelta = if (isRtl) rawDragX else -rawDragX
        (dirDelta / cancelThresholdPx).coerceIn(0f, 1f)
    } else {
        0f
    }

    // Track brief locked confirmation snap synchronously so AnimatedVisibility never flickers for 1 frame
    var justLockedSnap by remember { mutableStateOf(false) }
    LaunchedEffect(voicePhase) {
        if (voicePhase == VoiceCapturePhase.LOCKED) {
            justLockedSnap = true
            delay(340L)
            justLockedSnap = false
        } else if (voicePhase != VoiceCapturePhase.HOLDING) {
            justLockedSnap = false
        }
    }

    // Single continuous Animatable pair for BOTH live 1:1 dragging and smooth spring return — zero mid-animation jumps
    val capAnimX = remember { Animatable(0f) }
    val capAnimY = remember { Animatable(0f) }

    LaunchedEffect(voicePhase) {
        if (voicePhase != VoiceCapturePhase.HOLDING) {
            // Seamlessly settle from exact current lifted position back down to resting dock (0f)
            val settleSpec = spring<Float>(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
            launch { capAnimX.animateTo(0f, animationSpec = settleSpec) }
            launch { capAnimY.animateTo(0f, animationSpec = settleSpec) }
        }
    }

    val detachedThresholdPx = with(density) { 8.dp.toPx() }
    val shouldSeparateCap = voicePhase == VoiceCapturePhase.HOLDING || (-capAnimY.value) > detachedThresholdPx
    val detachedGapFraction by animateFloatAsState(
        targetValue = if (shouldSeparateCap) 1f else 0f,
        animationSpec = tween(durationMillis = 160, easing = FmMotion.EaseOutElegant),
        label = "pill_detached_gap"
    )

    val sendScale by animateFloatAsState(
        targetValue = when {
            voicePhase == VoiceCapturePhase.HOLDING -> 1.08f
            capPressed && !reducedMotion -> 0.92f
            else -> 1f
        },
        animationSpec = FmMotion.pressSpring(),
        label = "pill_input_send_scale"
    )
    val goldAlpha by animateFloatAsState(
        targetValue = when {
            capPressed || isRecordingAny -> 1f
            isFocused || hasText || showingMic -> 0.98f
            else -> 0.84f
        },
        animationSpec = FmMotion.smoothTween(FmMotion.FastMs),
        label = "pill_input_gold_alpha"
    )

    // Keep latest state inside persistent pointerInput(Unit) so drag gesture never drops mid-hold
    val currentHasText by rememberUpdatedState(hasText)
    val currentShowMic by rememberUpdatedState(showMicWhenEmpty)
    val currentVoicePhase by rememberUpdatedState(voicePhase)
    val currentIsRtl by rememberUpdatedState(isRtl)
    val currentOnSendClick by rememberUpdatedState(onSendClick)
    val currentOnEmptyToggle by rememberUpdatedState(onEmptyCapToggle)
    val currentOnVoiceHoldStart by rememberUpdatedState(onVoiceHoldStart)
    val currentOnVoiceLock by rememberUpdatedState(onVoiceLock)
    val currentOnVoiceCancel by rememberUpdatedState(onVoiceCancel)
    val currentOnVoiceReleaseFinish by rememberUpdatedState(onVoiceReleaseFinish)
    val currentOnVoiceSendClick by rememberUpdatedState(onVoiceSendClick)

    val pillDim = palette.pillBorderDim.copy(alpha = 0.68f * goldAlpha + 0.24f)
    val pillMid = palette.pillBorderMid.copy(alpha = 0.84f * goldAlpha + 0.12f)
    val pillBright = palette.pillBorderBright.copy(alpha = 0.90f * goldAlpha + 0.08f)
    val capHighlight = palette.accentLight.copy(alpha = 0.95f * goldAlpha)
    val capMid = palette.accentPrimary.copy(alpha = 0.82f * goldAlpha)
    val capShadow = palette.accentMuted.copy(alpha = 0.82f * goldAlpha)
    val trackFill = palette.pillTrackFill
    val capTopFill = palette.pillCapTopFill
    val capBotFill = palette.pillCapBotFill

    Box(modifier = modifier.fillMaxWidth()) {
        // Floating WhatsApp-style Lock Capsule positioned with zero layout footprint (layout(0, 0))
        // so FmPillInputBar ALWAYS stays 52dp tall with zero layout jump when holding starts.
        // Stationary at 84.dp above bottom (32dp clearance above bar); rising mic cap travels up to 82dp right into it.
        FmVoiceLockCapsule(
            visible = voicePhase == VoiceCapturePhase.HOLDING || justLockedSnap,
            lockProgress = if (justLockedSnap) 1f else lockProgress,
            locked = justLockedSnap,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    layout(0, 0) {
                        val endMarginPx = 4.dp.roundToPx()
                        val bottomAnchorPx = 84.dp.roundToPx()
                        val targetX = if (isRtl) endMarginPx else -placeable.width - endMarginPx
                        placeable.place(
                            x = targetX,
                            y = -bottomAnchorPx - placeable.height
                        )
                    }
                }
        )

        // Strictly bounded bar container (52dp min height; expands only for multiline text)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("pill_bar_surface")
        ) {
            // Vector background & seamless pill track border
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                val strokePx = 1.dp.toPx()
                val inset = strokePx / 2f + 0.5.dp.toPx()

                val capR = (52.dp.toPx() / 2f) - inset
                val cy = h - 26.dp.toPx()
                val trackTopY = 3.dp.toPx()
                val trackBotY = h - 3.dp.toPx()
                val trackCornerR = (46.dp.toPx() / 2f) - (strokePx / 2f)

                val dyJoin = (capR * capR - (trackBotY - cy) * (trackBotY - cy)).coerceAtLeast(0f)
                val dxJoin = kotlin.math.sqrt(dyJoin)

                val capCx = if (isRtl) inset + capR else w - inset - capR
                val pillOuterX = if (isRtl) w - inset else inset
                val pillCornerLeft = if (isRtl) pillOuterX - trackCornerR * 2f else pillOuterX
                val pillCornerRight = if (isRtl) pillOuterX else pillOuterX + trackCornerR * 2f
                val joinX = if (isRtl) capCx + dxJoin else capCx - dxJoin

                val trackBrush = if (isRtl) {
                    Brush.horizontalGradient(0.0f to pillBright, 0.36f to pillMid, 1.0f to pillDim)
                } else {
                    Brush.horizontalGradient(0.0f to pillDim, 0.64f to pillMid, 1.0f to pillBright)
                }

                // During HOLDING, smoothly close the pill right edge to leave a 12dp breathing gap before the mic circle
                val isCapLifted = detachedGapFraction > 0.02f
                val detachedGapEnd = 64.dp.toPx()
                val currentEndSpan = capCx + (w - detachedGapEnd - capCx) * detachedGapFraction
                val currentStartSpanRtl = capCx + (detachedGapEnd - capCx) * detachedGapFraction
                val pillFillPath = Path().apply {
                    val left = if (isCapLifted) {
                        if (isRtl) currentStartSpanRtl else inset
                    } else if (isRtl) capCx else pillOuterX
                    val right = if (isCapLifted) {
                        if (isRtl) w - inset else currentEndSpan
                    } else if (isRtl) pillOuterX else capCx
                    addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            left = left,
                            top = trackTopY,
                            right = right,
                            bottom = trackBotY,
                            topLeftCornerRadius = androidx.compose.ui.geometry.CornerRadius(if (isCapLifted || !isRtl) trackCornerR else 0f),
                            bottomLeftCornerRadius = androidx.compose.ui.geometry.CornerRadius(if (isCapLifted || !isRtl) trackCornerR else 0f),
                            topRightCornerRadius = androidx.compose.ui.geometry.CornerRadius(if (isCapLifted || isRtl) trackCornerR else 0f),
                            bottomRightCornerRadius = androidx.compose.ui.geometry.CornerRadius(if (isCapLifted || isRtl) trackCornerR else 0f)
                        )
                    )
                }
                drawPath(path = pillFillPath, color = trackFill)

                val pillStrokePath = Path().apply {
                    if (isCapLifted) {
                        addRoundRect(
                            androidx.compose.ui.geometry.RoundRect(
                                left = if (isRtl) currentStartSpanRtl else inset,
                                top = trackTopY,
                                right = if (isRtl) w - inset else currentEndSpan,
                                bottom = trackBotY,
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(trackCornerR)
                            )
                        )
                    } else if (!isRtl) {
                    val topMeetX = if (h <= 53.dp.toPx()) joinX else capCx
                    moveTo(topMeetX, trackTopY)
                    lineTo(pillCornerLeft + trackCornerR, trackTopY)
                    arcTo(
                        rect = androidx.compose.ui.geometry.Rect(pillCornerLeft, trackTopY, pillCornerRight, trackTopY + trackCornerR * 2f),
                        startAngleDegrees = -90f,
                        sweepAngleDegrees = -90f,
                        forceMoveTo = false
                    )
                    lineTo(pillCornerLeft, trackBotY - trackCornerR)
                    arcTo(
                        rect = androidx.compose.ui.geometry.Rect(pillCornerLeft, trackBotY - trackCornerR * 2f, pillCornerRight, trackBotY),
                        startAngleDegrees = 180f,
                        sweepAngleDegrees = -90f,
                        forceMoveTo = false
                    )
                    lineTo(joinX, trackBotY)
                } else {
                    val topMeetX = if (h <= 53.dp.toPx()) joinX else capCx
                    moveTo(topMeetX, trackTopY)
                    lineTo(pillCornerRight - trackCornerR, trackTopY)
                    arcTo(
                        rect = androidx.compose.ui.geometry.Rect(pillCornerLeft, trackTopY, pillCornerRight, trackTopY + trackCornerR * 2f),
                        startAngleDegrees = -90f,
                        sweepAngleDegrees = 90f,
                        forceMoveTo = false
                    )
                    lineTo(pillCornerRight, trackBotY - trackCornerR)
                    arcTo(
                        rect = androidx.compose.ui.geometry.Rect(pillCornerLeft, trackBotY - trackCornerR * 2f, pillCornerRight, trackBotY),
                        startAngleDegrees = 0f,
                        sweepAngleDegrees = 90f,
                        forceMoveTo = false
                    )
                    lineTo(joinX, trackBotY)
                }
            }
            drawPath(
                path = pillStrokePath,
                brush = trackBrush,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Track interior: smoothly switches between editable text field and live voice recording bar
        if (isRecordingAny) {
            FmVoiceRecordTrackContent(
                phase = voicePhase,
                elapsedMsProvider = {
                    val provided = voiceElapsedMsProvider()
                    if (provided > 0L) provided else voiceElapsedMs
                },
                amplitudesProvider = {
                    val provided = voiceAmplitudesProvider()
                    if (provided.isNotEmpty()) provided else voiceAmplitudes
                },
                cancelProgress = cancelProgress,
                isRtl = isRtl,
                onDeleteClick = onVoiceDeleteClick,
                onTogglePauseClick = onVoiceTogglePauseClick,
                modifier = Modifier.align(Alignment.BottomStart)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .padding(end = 60.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { if (!(showingMic && value.isEmpty())) focusRequester.requestFocus() }
                    )
                    .padding(start = 22.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                val isAr = LocalAppLanguage.current == AppLanguage.AR
                val isInputLocked = showingMic && value.isEmpty()
                BasicTextField(
                    value = value,
                    onValueChange = { if (!isInputLocked) onValueChange(it) },
                    enabled = !isInputLocked,
                    readOnly = isInputLocked,
                    textStyle = MaterialTheme.typography.labelLarge.copy(
                        fontSize = if (isAr) 16.sp else 18.sp,
                        lineHeight = if (isAr) 22.sp else 22.sp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = if (isAr) 0.sp else 0.15.sp,
                        color = palette.textPrimary.copy(alpha = 0.94f)
                    ),
                    cursorBrush = SolidColor(palette.accentPrimary),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (hasText) {
                                showMicWhenEmpty = false
                                onSendClick()
                            }
                        }
                    ),
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (value.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = if (isAr) 15.sp else 17.sp,
                                        lineHeight = if (isAr) 21.sp else 21.sp,
                                        fontWeight = FontWeight.Normal,
                                        letterSpacing = if (isAr) 0.sp else 0.2.sp
                                    ),
                                    color = palette.textPrimary.copy(alpha = 0.56f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { isFocused = it.isFocused }
                        .then(if (inputTestTag != null) Modifier.testTag(inputTestTag) else Modifier)
                )
            }
        }

        // Fixed persistent 52dp touch receiver — never translates so pointer coordinates stay rock-solid
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(52.dp)
                .pointerInput(Unit) {
                    val touchSlopPx = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val downTimeMs = down.uptimeMillis
                        var lastUpTimeMs = downTimeMs
                        var totalMovePx = 0f

                        capPressed = true
                        rawDragX = 0f
                        rawDragY = 0f

                        var startedHold = false
                        var attemptedHold = false
                        var lockedInGesture = false
                        var cancelledInGesture = false
                        var streamCanceled = false

                        val canHoldMic = !currentHasText &&
                            currentShowMic &&
                            currentVoicePhase == VoiceCapturePhase.IDLE

                        val holdJob = if (canHoldMic) {
                            scope.launch {
                                delay(120L)
                                if (!startedHold && !attemptedHold && !lockedInGesture && !cancelledInGesture) {
                                    attemptedHold = true
                                    focusManager.clearFocus()
                                    val ok = currentOnVoiceHoldStart()
                                    if (ok) {
                                        startedHold = true
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                }
                            }
                        } else {
                            null
                        }

                        var pointerDown = true
                        while (pointerDown) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null) {
                                streamCanceled = true
                                pointerDown = false
                                break
                            }
                            if (!change.pressed) {
                                lastUpTimeMs = change.uptimeMillis
                                change.consume()
                                pointerDown = false
                                break
                            }
                            val delta = change.positionChange()
                            rawDragX += delta.x
                            rawDragY += delta.y
                            totalMovePx += kotlin.math.hypot(delta.x, delta.y)
                            change.consume()

                            // Instant hold trigger on quick upward swipe so fast slide-to-lock feels effortless
                            if (canHoldMic && !startedHold && !attemptedHold && !lockedInGesture && !cancelledInGesture && rawDragY < -14f) {
                                holdJob?.cancel()
                                attemptedHold = true
                                focusManager.clearFocus()
                                val ok = currentOnVoiceHoldStart()
                                if (ok) {
                                    startedHold = true
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            }

                            if (startedHold && !lockedInGesture && !cancelledInGesture) {
                                val lp = ((-rawDragY) / lockThresholdPx).coerceIn(0f, 1f)
                                val blend = (1f - lp * 2f).coerceIn(0f, 1f)
                                val clampedX = if (currentIsRtl) {
                                    rawDragX.coerceIn(0f, maxSlideXPx)
                                } else {
                                    rawDragX.coerceIn(-maxSlideXPx, 0f)
                                }
                                val targetX = clampedX * 0.45f * blend
                                val targetY = rawDragY.coerceIn(-maxLiftPx, 0f)
                                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                    capAnimX.snapTo(targetX)
                                    capAnimY.snapTo(targetY)
                                }

                                if (-rawDragY >= lockThresholdPx) {
                                    lockedInGesture = true
                                    justLockedSnap = true
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    currentOnVoiceLock()
                                } else {
                                    val cancelDist = if (currentIsRtl) rawDragX else -rawDragX
                                    if (cancelDist >= cancelThresholdPx) {
                                        cancelledInGesture = true
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        currentOnVoiceCancel()
                                    }
                                }
                            }
                        }

                        holdJob?.cancel()
                        capPressed = false
                        rawDragX = 0f
                        rawDragY = 0f

                        if (startedHold) {
                            if (!lockedInGesture && !cancelledInGesture) {
                                currentOnVoiceReleaseFinish()
                            }
                        } else if (!attemptedHold && !streamCanceled) {
                            val pressDurationMs = lastUpTimeMs - downTimeMs
                            val isCleanShortTap = pressDurationMs < 260L && totalMovePx < touchSlopPx.coerceAtLeast(18f)
                            if (isCleanShortTap) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                when {
                                    currentVoicePhase == VoiceCapturePhase.LOCKED ||
                                        currentVoicePhase == VoiceCapturePhase.PAUSED -> {
                                        showMicWhenEmpty = false
                                        currentOnVoiceSendClick()
                                    }
                                    currentHasText -> {
                                        showMicWhenEmpty = false
                                        currentOnSendClick()
                                    }
                                    else -> {
                                        val nextMic = !currentShowMic
                                        showMicWhenEmpty = nextMic
                                        // Always dismiss keyboard when entering mic mode so tapping never opens typing
                                        if (nextMic) focusManager.clearFocus()
                                        currentOnEmptyToggle?.invoke(nextMic)
                                    }
                                }
                            }
                        }
                    }
                }
                .then(if (sendTestTag != null) Modifier.testTag(sendTestTag) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            // Visual translated circular gold cap following the thumb 1:1 upward into the Lock capsule
            // Reads capAnimX/capAnimY strictly in graphicsLayer for uninterrupted smooth motion
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .graphicsLayer {
                        translationX = capAnimX.value
                        translationY = capAnimY.value
                        scaleX = sendScale
                        scaleY = sendScale
                    }
                    .testTag("gold_cap_visual"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(52.dp)) {
                    val strokePx = 1.dp.toPx()
                    val inset = strokePx / 2f + 0.5.dp.toPx()
                    val capR = (52.dp.toPx() / 2f) - inset
                    val cx = size.width / 2f
                    val cy = size.height / 2f

                    // Flush circular cap body
                    drawCircle(
                        brush = Brush.verticalGradient(
                            colors = listOf(capTopFill, capBotFill),
                            startY = cy - capR,
                            endY = cy + capR
                        ),
                        center = Offset(cx, cy),
                        radius = capR
                    )

                    // Flush circular cap gold rim
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(capHighlight, capMid, capShadow),
                            start = Offset(cx - capR * 0.5f, cy - capR),
                            end = Offset(cx + capR * 0.5f, cy + capR)
                        ),
                        center = Offset(cx, cy),
                        radius = capR,
                        style = Stroke(width = strokePx)
                    )
                }

                FmShinyGoldSendCapIcon(
                    showMic = showingMic,
                    containerSize = 52.dp,
                    enabled = true,
                    pressed = capPressed || hasText || showingMic || isRecordingAny,
                    mirrorForRtl = false,
                    contentDescription = if (showingMic) strings.recordVoice else strings.newMessage
                )
            }
        }
        } // end strictly bounded 52dp pill_bar_surface Box
    }
}

private data class PlaneParticle(
    val baseX: Float,
    val baseY: Float,
    val driftX: Float,
    val driftY: Float,
    val radiusDp: Float,
    val phaseOffset: Float,
    val isSparkle: Boolean
)

/**
 * Renders the user's attached paper plane send icon (R.drawable.ic_send_plane) masked with a
 * rich, sweeping metallic gold shimmer gradient, soft warm ambient glow, and tiny animated
 * drifting/twinkling gold particles strictly confined to the circular badge.
 */
@Composable
fun FmShinyGoldSendPlane(
    modifier: Modifier = Modifier,
    iconSize: Dp = 21.dp,
    containerSize: Dp = 52.dp,
    enabled: Boolean = true,
    pressed: Boolean = false,
    mirrorForRtl: Boolean = false
) {
    FmShinyGoldSendCapIcon(
        showMic = false,
        modifier = modifier,
        planeIconSize = iconSize,
        containerSize = containerSize,
        enabled = enabled,
        pressed = pressed,
        mirrorForRtl = mirrorForRtl,
        contentDescription = null
    )
}

/**
 * Shared shiny liquid metallic gold badge icon container powering both the paper-plane send icon
 * and the empty-state microphone icon with identical warm halo, animated drifting/twinkling gold
 * micro-particles, and sweeping specular liquid gold gradient mask.
 */
@Composable
fun FmShinyGoldSendCapIcon(
    showMic: Boolean,
    modifier: Modifier = Modifier,
    planeIconSize: Dp = 21.dp,
    micIconSize: Dp = 23.dp,
    containerSize: Dp = 52.dp,
    enabled: Boolean = true,
    pressed: Boolean = false,
    mirrorForRtl: Boolean = false,
    contentDescription: String? = null
) {
    val reducedMotion = LocalReducedMotion.current
    val particles = remember {
        listOf(
            // Trailing stardust drifting gently around the badge icon
            PlaneParticle(0.24f, 0.72f, -0.08f, 0.12f, 1.35f, 0.00f, true),
            PlaneParticle(0.32f, 0.64f, -0.10f, 0.09f, 1.00f, 0.18f, false),
            PlaneParticle(0.19f, 0.56f, -0.07f, 0.08f, 0.90f, 0.37f, false),
            PlaneParticle(0.40f, 0.78f, -0.09f, 0.10f, 1.05f, 0.52f, false),
            PlaneParticle(0.28f, 0.44f, -0.06f, -0.06f, 0.85f, 0.67f, false),
            // Delicate leading highlights shimmering near the upper rim & accents
            PlaneParticle(0.76f, 0.24f, 0.07f, -0.08f, 1.45f, 0.28f, true),
            PlaneParticle(0.68f, 0.34f, 0.05f, -0.07f, 0.90f, 0.81f, false),
            PlaneParticle(0.78f, 0.56f, 0.06f, -0.06f, 0.95f, 0.44f, false),
            PlaneParticle(0.56f, 0.18f, 0.04f, -0.07f, 0.80f, 0.12f, false),
            PlaneParticle(0.60f, 0.78f, -0.05f, 0.08f, 0.85f, 0.92f, false)
        )
    }

    val palette = LocalFmPalette.current
    val sweepColors = palette.metallicSweep
    val disabledColors = remember(palette.textMuted) { listOf(palette.textMuted, palette.textMuted) }

    val transition = if (!reducedMotion && enabled) {
        rememberInfiniteTransition(label = "gold_cap_fx")
    } else {
        null
    }
    val sweepState = transition?.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gold_cap_sweep"
    )
    val driftState = transition?.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gold_cap_particles"
    )

    Box(
        modifier = modifier.size(containerSize),
        contentAlignment = Alignment.Center
    ) {
        // Animated drifting/twinkling gold micro-particles inside the cap
        // Reads driftState exclusively in DrawScope so composition NEVER reruns per frame
        if (enabled) {
            Canvas(modifier = Modifier.size(containerSize)) {
                val particlePhase = driftState?.value ?: 0.25f
                val w = size.width
                val h = size.height

                val sparkleBase = palette.accentSpecular
                val dustBase = palette.accentLight
                val strokePx = 0.9.dp.toPx()

                for (i in particles.indices) {
                    val p = particles[i]
                    val life = (particlePhase + p.phaseOffset) % 1f
                    val lifeWave = sin(life * PI).toFloat().coerceIn(0f, 1f)
                    val alpha = lifeWave * (if (p.isSparkle) 0.92f else 0.72f)
                    val pxNorm = if (mirrorForRtl && !showMic) 1f - (p.baseX + p.driftX * life) else (p.baseX + p.driftX * life)
                    val pyNorm = p.baseY + p.driftY * life
                    val center = Offset(pxNorm * w, pyNorm * h)
                    val rPx = p.radiusDp.dp.toPx() * (0.65f + 0.45f * lifeWave)

                    if (p.isSparkle) {
                        val arm = rPx * 2.1f
                        val sparkleColor = sparkleBase.copy(alpha = alpha)
                        drawLine(sparkleColor, Offset(center.x - arm, center.y), Offset(center.x + arm, center.y), strokeWidth = strokePx, cap = StrokeCap.Round)
                        drawLine(sparkleColor, Offset(center.x, center.y - arm), Offset(center.x, center.y + arm), strokeWidth = strokePx, cap = StrokeCap.Round)
                        drawCircle(palette.accentSpecular.copy(alpha = alpha * 0.95f), radius = rPx * 0.55f, center = center)
                    } else {
                        drawCircle(
                            color = dustBase.copy(alpha = alpha),
                            radius = rPx,
                            center = center
                        )
                    }
                }
            }
        }

        // Smooth morph between the paper plane send silhouette and the bold microphone silhouette,
        // both masked with the exact same sweeping liquid metallic gold gradient
        AnimatedContent(
            targetState = showMic,
            contentAlignment = Alignment.Center,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    (fadeIn(tween(FmMotion.NormalMs, easing = FmMotion.EaseOutElegant)) +
                        scaleIn(initialScale = 0.68f, animationSpec = tween(FmMotion.NormalMs, easing = FmMotion.EaseOutElegant))) togetherWith
                        (fadeOut(tween(FmMotion.FastMs, easing = FmMotion.EaseOutElegant)) +
                            scaleOut(targetScale = 0.68f, animationSpec = tween(FmMotion.FastMs, easing = FmMotion.EaseOutElegant)))
                }
            },
            label = "gold_cap_icon_morph"
        ) { isMic ->
            val goldMaskModifier = Modifier
                .graphicsLayer {
                    scaleX = if (!isMic && mirrorForRtl) -1f else 1f
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    // Read sweepState exclusively in DrawScope so AnimatedContent never recomposes per frame
                    val shimmerProgress = sweepState?.value ?: 0.5f
                    val brush = if (!enabled) {
                        Brush.linearGradient(disabledColors)
                    } else {
                        val sw = size.width
                        val sh = size.height
                        val offset = shimmerProgress * (sw + sh)
                        Brush.linearGradient(
                            colors = sweepColors,
                            start = Offset(offset - sw * 0.95f, sh - offset * 0.55f),
                            end = Offset(offset + sw * 0.25f, -sh * 0.25f + offset * 0.2f)
                        )
                    }
                    drawRect(brush = brush, blendMode = BlendMode.SrcIn)
                }

            if (isMic) {
                Icon(
                    imageVector = FmIcons.MicFilled,
                    contentDescription = contentDescription,
                    tint = Color.Black,
                    modifier = Modifier
                        .size(micIconSize)
                        .testTag("gold_cap_mic_icon")
                        .then(goldMaskModifier)
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.ic_send_plane),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(planeIconSize)
                        .testTag("gold_cap_plane_icon")
                        .then(goldMaskModifier)
                )
            }
        }
    }
}

/**
 * Renders the user-provided starburst Settings emblem (R.drawable.ic_settings_starburst)
 * masked with the same sweeping liquid metallic gold gradient used on the bottom send/mic cap,
 * keeping all animation reads strictly inside DrawScope.
 */
@Composable
fun FmShinyGoldStarburstIcon(
    modifier: Modifier = Modifier,
    iconSize: Dp = 25.dp,
    pressed: Boolean = false,
    contentDescription: String? = null
) {
    FmShinyGoldDrawableIcon(
        drawableResId = R.drawable.ic_settings_starburst,
        iconSize = iconSize,
        pressed = pressed,
        mirrorHorizontally = false,
        contentDescription = contentDescription,
        testTag = "home_settings_starburst_icon",
        modifier = modifier
    )
}

/**
 * Renders the user-provided directional dart Back emblem (R.drawable.ic_settings_back)
 * masked in sweeping liquid metallic gold, automatically pointing back toward the edge
 * (mirrored leftward in LTR, rightward in RTL).
 */
@Composable
fun FmShinyGoldBackIcon(
    modifier: Modifier = Modifier,
    iconSize: Dp = 21.dp,
    pressed: Boolean = false,
    contentDescription: String? = null
) {
    val isRtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    FmShinyGoldDrawableIcon(
        drawableResId = R.drawable.ic_settings_back,
        iconSize = iconSize,
        pressed = pressed,
        mirrorHorizontally = !isRtl,
        contentDescription = contentDescription,
        testTag = "settings_back_gold_icon",
        modifier = modifier
    )
}

/**
 * Renders the user-provided solid envelope emblem (R.drawable.ic_vault_envelope)
 * masked in the same sweeping liquid metallic gold/silver shimmer as the settings starburst.
 */
@Composable
fun FmShinyGoldVaultIcon(
    modifier: Modifier = Modifier,
    iconSize: Dp = 25.dp,
    pressed: Boolean = false,
    contentDescription: String? = null
) {
    FmShinyGoldDrawableIcon(
        drawableResId = R.drawable.ic_vault_envelope,
        iconSize = iconSize,
        pressed = pressed,
        mirrorHorizontally = false,
        contentDescription = contentDescription,
        testTag = "home_vault_envelope_icon",
        modifier = modifier
    )
}

@Composable
private fun FmShinyGoldDrawableIcon(
    drawableResId: Int,
    iconSize: Dp,
    pressed: Boolean,
    mirrorHorizontally: Boolean,
    contentDescription: String?,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val palette = LocalFmPalette.current
    val sweepColors = palette.metallicSweep

    val sweepState = if (!reducedMotion) {
        rememberInfiniteTransition(label = "${testTag}_gold_fx").animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "${testTag}_gold_sweep"
        )
    } else {
        null
    }

    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.90f else 1f,
        animationSpec = FmMotion.pressSpring(),
        label = "${testTag}_scale"
    )

    Image(
        painter = painterResource(id = drawableResId),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(iconSize)
            .graphicsLayer {
                scaleX = if (mirrorHorizontally) -scale else scale
                scaleY = scale
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                val shimmerProgress = sweepState?.value ?: 0.5f
                val sw = size.width
                val sh = size.height
                val offset = shimmerProgress * (sw + sh)
                val brush = Brush.linearGradient(
                    colors = sweepColors,
                    start = Offset(offset - sw * 0.95f, sh - offset * 0.55f),
                    end = Offset(offset + sw * 0.25f, -sh * 0.25f + offset * 0.2f)
                )
                drawRect(brush = brush, blendMode = BlendMode.SrcIn)
            }
            .testTag(testTag)
    )
}

/** Kept as alias for secondary contexts so all branding feels cohesive. */
@Composable
fun FmBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    tint: Color = LocalFmPalette.current.accentPrimary
) {
    FmSunburstIcon(modifier = modifier, size = size, tint = tint, softGlow = false)
}

@Composable
fun FmPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null,
    testTag: String? = null
) {
    val reducedMotion = LocalReducedMotion.current
    val palette = LocalFmPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion && enabled && !loading) 0.985f else 1f,
        animationSpec = FmMotion.pressSpring(),
        label = "btn_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            !enabled -> palette.divider
            pressed -> palette.accentLight
            else -> palette.accentBorder
        },
        animationSpec = FmMotion.smoothTween(FmMotion.FastMs),
        label = "btn_border"
    )

    OutlinedButton(
        onClick = { if (!loading) onClick() },
        enabled = enabled && !loading,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(FmRadius.Pill),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (enabled) palette.accentContainer else Color.Transparent,
            contentColor = palette.textPrimary,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = palette.textMuted
        ),
        contentPadding = PaddingValues(horizontal = FmSpacing.Lg, vertical = FmSpacing.Sm),
        modifier = modifier
            .scale(scale)
            .heightIn(min = 50.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 1.5.dp,
                color = palette.accentPrimary
            )
            Spacer(Modifier.width(FmSpacing.Xs))
        } else if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (enabled) palette.accentPrimary else palette.textMuted,
                modifier = Modifier.size(17.dp)
            )
            Spacer(Modifier.width(FmSpacing.Xs))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Normal, letterSpacing = 0.2.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun FmSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    goldOutline: Boolean = false,
    leadingIcon: ImageVector? = null,
    testTag: String? = null
) {
    val reducedMotion = LocalReducedMotion.current
    val palette = LocalFmPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion && enabled) 0.985f else 1f,
        animationSpec = FmMotion.pressSpring(),
        label = "sec_btn_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            !enabled -> palette.divider
            goldOutline -> palette.accentBorder
            pressed -> palette.accentMuted
            else -> palette.divider
        },
        animationSpec = FmMotion.smoothTween(FmMotion.FastMs),
        label = "sec_btn_border"
    )

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(FmRadius.Pill),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.Transparent,
            contentColor = if (goldOutline) palette.accentLight else palette.textPrimary,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = palette.textMuted
        ),
        contentPadding = PaddingValues(horizontal = FmSpacing.Md, vertical = FmSpacing.Sm),
        modifier = modifier
            .scale(scale)
            .heightIn(min = 50.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (goldOutline) palette.accentPrimary else palette.textSecondary,
                modifier = Modifier.size(17.dp)
            )
            Spacer(Modifier.width(FmSpacing.Xs))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun FmTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    errorText: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 10,
    leadingIcon: ImageVector? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val palette = LocalFmPalette.current
    Column(modifier = modifier) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (errorText != null) palette.error else palette.textSecondary,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            isError = errorText != null,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
            placeholder = {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted
                )
            },
            leadingIcon = leadingIcon?.let {
                {
                    Icon(
                        imageVector = it,
                        contentDescription = null,
                        tint = palette.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            },
            trailingIcon = trailingContent,
            shape = RoundedCornerShape(FmRadius.Input),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = palette.surfacePrimary,
                unfocusedContainerColor = Color.Transparent,
                disabledContainerColor = palette.backgroundSecondary,
                errorContainerColor = Color.Transparent,
                focusedBorderColor = palette.accentBorder,
                unfocusedBorderColor = palette.divider,
                errorBorderColor = palette.error,
                cursorColor = palette.accentPrimary,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        )
        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = palette.error,
                modifier = Modifier.padding(top = 6.dp, start = 4.dp)
            )
        }
    }
}

@Composable
fun FmCard(
    modifier: Modifier = Modifier,
    goldBorder: Boolean = false,
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(FmSpacing.Md),
    content: @Composable () -> Unit
) {
    val palette = LocalFmPalette.current
    val bg = if (elevated) palette.surfacePrimary else palette.backgroundSecondary
    val border = BorderStroke(1.dp, if (goldBorder) palette.accentBorder else palette.divider)
    val shape = RoundedCornerShape(FmRadius.Card)

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = bg,
            border = border,
            modifier = modifier
        ) {
            Box(modifier = Modifier.padding(contentPadding)) {
                content()
            }
        }
    } else {
        Surface(
            shape = shape,
            color = bg,
            border = border,
            modifier = modifier
        ) {
            Box(modifier = Modifier.padding(contentPadding)) {
                content()
            }
        }
    }
}

@Composable
fun FmStatusPill(
    status: DeliveryStatus,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val palette = LocalFmPalette.current
    val (label, textColor, borderColor) = when (status) {
        DeliveryStatus.UPCOMING -> Triple(strings.statusUpcoming, palette.accentPrimary, palette.accentBorder.copy(alpha = 0.6f))
        DeliveryStatus.DELIVERED -> Triple(strings.statusDelivered, FmColors.Success, FmColors.Success.copy(alpha = 0.4f))
        DeliveryStatus.DRAFT -> Triple(strings.statusDraft, palette.textSecondary, palette.divider)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(FmRadius.Pill))
            .border(1.dp, borderColor, RoundedCornerShape(FmRadius.Pill))
            .padding(horizontal = 9.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
fun FmTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val palette = LocalFmPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = FmSpacing.Xs, vertical = FmSpacing.Xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("top_bar_back")
            ) {
                Icon(
                    imageVector = FmIcons.Back,
                    contentDescription = strings.back,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            Spacer(Modifier.width(FmSpacing.Sm))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            trailing()
        } else {
            Spacer(Modifier.width(FmSpacing.Sm))
        }
    }
}

@Composable
fun FmEmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val palette = LocalFmPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = FmSpacing.Xl, vertical = FmSpacing.Xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .border(1.dp, palette.divider, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.accentMuted,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(FmSpacing.Md))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = palette.textPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(FmSpacing.Xs))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(FmSpacing.Lg))
            FmPillArrowButton(
                text = actionLabel,
                onClick = onAction,
                modifier = Modifier.fillMaxWidth(0.84f),
                testTag = "empty_state_action"
            )
        }
    }
}

@Composable
fun FmConfirmDialog(
    title: String,
    body: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
    secondaryActionText: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    val palette = LocalFmPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated,
        shape = RoundedCornerShape(FmRadius.Dialog),
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = {
            Text(text = title, style = MaterialTheme.typography.headlineMedium)
        },
        text = {
            Column {
                Text(text = body, style = MaterialTheme.typography.bodyMedium)
                if (secondaryActionText != null && onSecondaryAction != null) {
                    Spacer(Modifier.height(FmSpacing.Md))
                    FmSecondaryButton(
                        text = secondaryActionText,
                        onClick = onSecondaryAction,
                        goldOutline = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("dialog_confirm")
            ) {
                Text(
                    text = confirmText,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = if (destructive) palette.error else palette.accentPrimary
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("dialog_dismiss")
            ) {
                Text(
                    text = dismissText,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary
                )
            }
        }
    )
}

@Composable
fun FmSectionDivider(modifier: Modifier = Modifier) {
    val palette = LocalFmPalette.current
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = palette.divider
    )
}

@Composable
fun FmNoticeBanner(
    text: String,
    icon: ImageVector = FmIcons.Offline,
    accentColor: Color = LocalFmPalette.current.accentMuted,
    modifier: Modifier = Modifier
) {
    val palette = LocalFmPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, palette.divider, RoundedCornerShape(FmRadius.Input))
            .padding(horizontal = FmSpacing.Sm, vertical = FmSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(FmSpacing.Xs))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )
    }
}

@Composable
fun FmFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val palette = LocalFmPalette.current
    val border by animateColorAsState(
        targetValue = if (selected) palette.accentBorder else palette.divider,
        animationSpec = FmMotion.smoothTween(FmMotion.FastMs),
        label = "chip_border"
    )
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(FmRadius.Pill))
            .clickable(role = Role.Tab, onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(FmRadius.Pill))
                .border(1.dp, border, RoundedCornerShape(FmRadius.Pill))
                .padding(horizontal = FmSpacing.Md, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) palette.accentPrimary else palette.textSecondary,
                maxLines = 1
            )
        }
    }
}

/**
 * Precision-crafted Material 3 Switch with a deeply carved-inward recessed channel,
 * smooth continuous inner shadow (zero banding), subtle bottom chamfer catchlight,
 * restrained metallic-tint active channel with a sculpted 3D pearl sphere thumb,
 * and fluid Material 3 ripple.
 */
@Composable
fun FmRecessedSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    testTag: String? = null
) {
    val palette = LocalFmPalette.current
    val reducedMotion = LocalReducedMotion.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val pressed by interactionSource.collectIsPressedAsState()

    val thumbFraction by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (reducedMotion) {
            tween(0)
        } else {
            spring(dampingRatio = 0.70f, stiffness = 460f)
        },
        label = "recessed_switch_pos"
    )

    val thumbDiameterDp by animateDpAsState(
        targetValue = when {
            pressed -> 26.dp
            checked -> 23.dp
            else -> 18.dp
        },
        animationSpec = if (reducedMotion) {
            tween(0)
        } else {
            spring(dampingRatio = 0.65f, stiffness = 500f)
        },
        label = "recessed_switch_thumb_size"
    )

    // Smooth Material 3 state wave on toggle
    val rippleWave = remember { Animatable(0f) }
    var isFirstCompose by remember { mutableStateOf(true) }
    LaunchedEffect(checked) {
        if (isFirstCompose) {
            isFirstCompose = false
        } else if (!reducedMotion) {
            rippleWave.snapTo(0f)
            rippleWave.animateTo(1f, tween(durationMillis = 320, easing = FmMotion.EaseOutElegant))
            rippleWave.snapTo(0f)
        }
    }

    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular

    // Restrained, deeply shaded recessed pocket colors (avoids overwhelming solid bright gold)
    val wellTop by animateColorAsState(
        targetValue = when {
            checked -> lerp(palette.accentDeep, Color.Black, if (palette.isLight) 0.22f else 0.70f)
            palette.isLight -> Color(0xFFB5AFA5)
            else -> Color(0xFF050608)
        },
        animationSpec = if (reducedMotion) tween(0) else tween(FmMotion.FastMs),
        label = "recessed_well_top"
    )
    val wellMid by animateColorAsState(
        targetValue = when {
            checked -> lerp(palette.accentDeep, palette.accentMuted, if (palette.isLight) 0.50f else 0.45f)
            palette.isLight -> Color(0xFFCBC5BA)
            else -> Color(0xFF14161B)
        },
        animationSpec = if (reducedMotion) tween(0) else tween(FmMotion.FastMs),
        label = "recessed_well_mid"
    )
    val wellBottom by animateColorAsState(
        targetValue = when {
            checked -> lerp(palette.accentMuted, palette.accentPrimary, if (palette.isLight) 0.55f else 0.58f)
            palette.isLight -> Color(0xFFE0DBD0)
            else -> Color(0xFF21242C)
        },
        animationSpec = if (reducedMotion) tween(0) else tween(FmMotion.FastMs),
        label = "recessed_well_bottom"
    )

    // Clean sculpted 3D pearl-ivory / brushed-pewter sphere (never loud yellow/gold-on-gold)
    val thumbHighlight by animateColorAsState(
        targetValue = when {
            checked -> Color(0xFFFFFFFF)
            palette.isLight -> Color(0xFFFFFFFF)
            else -> Color(0xFFEAE7DF)
        },
        animationSpec = if (reducedMotion) tween(0) else tween(FmMotion.FastMs),
        label = "recessed_thumb_highlight"
    )
    val thumbMidtone by animateColorAsState(
        targetValue = when {
            checked -> if (palette.isSilver) Color(0xFFE9EDF2) else Color(0xFFF3EDE0)
            palette.isLight -> Color(0xFFE5E0D5)
            else -> Color(0xFFB3AFA6)
        },
        animationSpec = if (reducedMotion) tween(0) else tween(FmMotion.FastMs),
        label = "recessed_thumb_mid"
    )
    val thumbShadowEdge by animateColorAsState(
        targetValue = when {
            checked -> lerp(palette.accentMuted, Color(0xFF8C8476), 0.55f)
            palette.isLight -> Color(0xFFB8B2A6)
            else -> Color(0xFF696760)
        },
        animationSpec = if (reducedMotion) tween(0) else tween(FmMotion.FastMs),
        label = "recessed_thumb_shadow"
    )

    val trackWidth = 54.dp
    val trackHeight = 32.dp
    val thumbCenterPadding = 16.dp
    val travelSpan = trackWidth - thumbCenterPadding * 2f
    val visualFraction = if (isRtl) 1f - thumbFraction else thumbFraction
    val thumbCenterOffsetFromStart = thumbCenterPadding + (travelSpan * visualFraction)
    val thumbOffsetFromBoxCenter = thumbCenterOffsetFromStart - (trackWidth / 2f)

    Box(
        modifier = modifier
            .size(width = 58.dp, height = 48.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f }
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
                onValueChange = onCheckedChange
            )
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(width = 58.dp, height = 36.dp)) {
            val padX = (size.width - trackWidth.toPx()) / 2f
            val padY = (size.height - trackHeight.toPx()) / 2f
            val w = trackWidth.toPx()
            val h = trackHeight.toPx()
            val cornerR = h / 2f

            // 1. Subtle machined exterior bevel around the recessed slot
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.Black.copy(alpha = if (palette.isLight) 0.18f else 0.78f),
                    0.5f to Color.Transparent,
                    1.0f to if (checked) {
                        palette.accentPrimary.copy(alpha = if (palette.isLight) 0.34f else 0.24f)
                    } else {
                        Color.White.copy(alpha = if (palette.isLight) 0.85f else 0.16f)
                    }
                ),
                topLeft = Offset(padX - 0.7.dp.toPx(), padY - 0.5.dp.toPx()),
                size = androidx.compose.ui.geometry.Size(w + 1.4.dp.toPx(), h + 1.4.dp.toPx()),
                cornerRadius = CornerRadius(cornerR + 0.8.dp.toPx(), cornerR + 0.8.dp.toPx()),
                style = Stroke(width = 1.2.dp.toPx())
            )

            val pillPath = Path().apply {
                addRoundRect(
                    RoundRect(
                        left = padX,
                        top = padY,
                        right = padX + w,
                        bottom = padY + h,
                        cornerRadius = CornerRadius(cornerR, cornerR)
                    )
                )
            }

            clipPath(pillPath) {
                // 2. Smooth concave cylinder bed gradient
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to wellTop,
                        0.46f to wellMid,
                        1.0f to wellBottom,
                        startY = padY,
                        endY = padY + h
                    ),
                    topLeft = Offset(padX, padY),
                    size = androidx.compose.ui.geometry.Size(w, h)
                )

                // 3. Continuous silky overhead inner shadow (no stepped bands)
                val shadowAlpha = if (palette.isLight) 0.32f else 0.78f
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = shadowAlpha),
                        0.22f to Color.Black.copy(alpha = shadowAlpha * 0.42f),
                        0.52f to Color.Black.copy(alpha = shadowAlpha * 0.08f),
                        0.76f to Color.Transparent,
                        startY = padY,
                        endY = padY + h
                    ),
                    topLeft = Offset(padX, padY),
                    size = androidx.compose.ui.geometry.Size(w, h)
                )

                // 4. Tight inner-lip overhang shadow hugging only the upper/side inner wall
                translate(left = padX + 0.4.dp.toPx(), top = padY + 1.0.dp.toPx()) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = if (palette.isLight) 0.28f else 0.72f),
                            0.42f to Color.Black.copy(alpha = if (palette.isLight) 0.08f else 0.22f),
                            0.72f to Color.Transparent
                        ),
                        size = androidx.compose.ui.geometry.Size(w, h),
                        cornerRadius = CornerRadius(cornerR, cornerR),
                        style = Stroke(width = 2.2.dp.toPx())
                    )
                }

                // 5. Delicate bottom inner catchlight on the lower curved lip
                translate(left = padX, top = padY - 0.3.dp.toPx()) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.76f to Color.Transparent,
                            1.0f to if (checked) {
                                palette.accentLight.copy(alpha = if (palette.isLight) 0.38f else 0.42f)
                            } else {
                                Color.White.copy(alpha = if (palette.isLight) 0.72f else 0.20f)
                            }
                        ),
                        size = androidx.compose.ui.geometry.Size(w, h),
                        cornerRadius = CornerRadius(cornerR, cornerR),
                        style = Stroke(width = 1.1.dp.toPx())
                    )
                }

                // 6. Cast drop shadow on the pocket floor directly beneath the raised sphere
                val thumbCx = padX + thumbCenterOffsetFromStart.toPx()
                val cy = padY + h / 2f
                val thumbR = (thumbDiameterDp / 2f).toPx()
                val castRadius = thumbR * 1.48f
                val castCenter = Offset(thumbCx + 0.7.dp.toPx(), cy + 2.4.dp.toPx())
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = if (palette.isLight) 0.34f else 0.78f),
                            Color.Black.copy(alpha = if (palette.isLight) 0.12f else 0.30f),
                            Color.Transparent
                        ),
                        center = castCenter,
                        radius = castRadius
                    ),
                    radius = castRadius,
                    center = castCenter
                )
            }

            // 7. Crisp inner cutout rim stroke
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.Black.copy(alpha = if (palette.isLight) 0.28f else 0.88f),
                    0.55f to if (checked) palette.accentBorder.copy(alpha = 0.46f) else palette.divider.copy(alpha = 0.48f),
                    1.0f to if (checked) palette.accentPrimary.copy(alpha = 0.42f) else palette.divider.copy(alpha = 0.32f)
                ),
                topLeft = Offset(padX, padY),
                size = androidx.compose.ui.geometry.Size(w, h),
                cornerRadius = CornerRadius(cornerR, cornerR),
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Moving 3D pearl sphere thumb + Material 3 radial ripple
        Box(
            modifier = Modifier
                .offset(x = thumbOffsetFromBoxCenter)
                .size(44.dp)
                .indication(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(
                        bounded = false,
                        radius = 22.dp,
                        color = if (checked) palette.accentPrimary else palette.textSecondary
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(44.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val rippleTint = if (checked) palette.accentPrimary else palette.textSecondary
                if (pressed) {
                    drawCircle(
                        color = rippleTint.copy(alpha = 0.18f),
                        radius = 21.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                }
                val p = rippleWave.value
                if (p > 0.01f && p < 0.99f) {
                    val r = 11.dp.toPx() + 11.dp.toPx() * p
                    drawCircle(
                        color = rippleTint.copy(alpha = 0.24f * (1f - p)),
                        radius = r,
                        center = Offset(cx, cy)
                    )
                }
            }

            // Sculpted 3D pearl sphere thumb
            Canvas(modifier = Modifier.size(thumbDiameterDp)) {
                val r = size.minDimension / 2f
                val lightCenter = Offset(size.width * 0.32f, size.height * 0.28f)

                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to thumbHighlight,
                        0.45f to thumbMidtone,
                        0.88f to thumbShadowEdge,
                        1.0f to lerp(thumbShadowEdge, Color.Black, if (palette.isLight) 0.12f else 0.30f),
                        center = lightCenter,
                        radius = r * 1.6f
                    ),
                    radius = r
                )

                drawCircle(
                    brush = Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = if (checked || palette.isLight) 0.88f else 0.56f),
                        0.50f to Color.Transparent,
                        0.84f to Color.Black.copy(alpha = if (palette.isLight) 0.14f else 0.26f),
                        1.0f to (if (checked) brightCore else Color.White).copy(alpha = 0.22f)
                    ),
                    radius = r - 0.5.dp.toPx(),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }
    }
}

/**
 * Flat matte-black button with fine gold borders and golden typography.
 */
@Composable
fun FmSculptedButton(
    text: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    prominent: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    testTag: String? = null
) {
    val palette = LocalFmPalette.current
    val reducedMotion = LocalReducedMotion.current
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.985f else 1f,
        animationSpec = if (reducedMotion) tween(0) else spring(dampingRatio = 0.8f, stiffness = 500f),
        label = "flat_gold_btn_scale"
    )

    val backgroundColor = if (palette.isLight) {
        if (prominent) Color(0xFFFAF7F0) else Color(0xFFF3EDE0)
    } else {
        if (prominent) Color(0xFF0A0805) else Color(0xFF14110B)
    }

    val borderColor = if (prominent) {
        palette.accentPrimary.copy(alpha = if (enabled) 0.85f else 0.4f)
    } else {
        palette.divider.copy(alpha = 0.7f)
    }

    val contentColor = if (prominent) {
        palette.accentLight
    } else {
        palette.textPrimary
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.5f
            }
            .clip(RoundedCornerShape(FmRadius.Pill))
            .background(backgroundColor)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(borderColor, borderColor.copy(alpha = 0.5f))
                ),
                shape = RoundedCornerShape(FmRadius.Pill)
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = palette.accentPrimary),
                role = Role.Button,
                onClick = onClick
            )
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = FmSpacing.Lg)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.2.sp
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Recessed Material 3 Expressive Wavy Progress Bar.
 * Sits inside a carved-inward metallic channel with continuous inner shadow and fills
 * genuinely from 0% to 100% with an animated sinusoidal liquid-accent ribbon wave.
 */
@Composable
fun FmWavyProgressBar(
    progress: Float?,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = LocalReducedMotion.current
) {
    val palette = LocalFmPalette.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular

    val animatedProgress by animateFloatAsState(
        targetValue = (progress ?: 0f).coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) tween(0) else tween(durationMillis = 220, easing = LinearEasing),
        label = "wavy_progress_fill"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "wavy_progress_motion")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavy_phase"
    )
    val indeterminatePos by infiniteTransition.animateFloat(
        initialValue = -0.28f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavy_indeterminate_pos"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp)
    ) {
        val trackH = 14.dp.toPx()
        val padY = (size.height - trackH) / 2f
        val padX = 2.dp.toPx()
        val w = (size.width - padX * 2f).coerceAtLeast(1f)
        val cornerR = trackH / 2f

        // 1. Exterior machined bezel
        drawRoundRect(
            brush = Brush.verticalGradient(
                0.0f to Color.Black.copy(alpha = if (palette.isLight) 0.16f else 0.72f),
                0.5f to Color.Transparent,
                1.0f to Color.White.copy(alpha = if (palette.isLight) 0.75f else 0.14f)
            ),
            topLeft = Offset(padX - 0.5.dp.toPx(), padY - 0.5.dp.toPx()),
            size = androidx.compose.ui.geometry.Size(w + 1.dp.toPx(), trackH + 1.dp.toPx()),
            cornerRadius = CornerRadius(cornerR + 0.5.dp.toPx(), cornerR + 0.5.dp.toPx()),
            style = Stroke(width = 1.dp.toPx())
        )

        val channelPath = Path().apply {
            addRoundRect(
                RoundRect(
                    left = padX,
                    top = padY,
                    right = padX + w,
                    bottom = padY + trackH,
                    cornerRadius = CornerRadius(cornerR, cornerR)
                )
            )
        }

        clipPath(channelPath) {
            // 2. Deeply recessed channel bed
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to if (palette.isLight) Color(0xFFB5AFA4) else Color(0xFF040507),
                    0.50f to if (palette.isLight) Color(0xFFCCC6BA) else Color(0xFF0E1015),
                    1.0f to if (palette.isLight) Color(0xFFE0DBD0) else Color(0xFF1A1D25),
                    startY = padY,
                    endY = padY + trackH
                ),
                topLeft = Offset(padX, padY),
                size = androidx.compose.ui.geometry.Size(w, trackH)
            )

            // Smooth overhead inner shadow
            val shadowAlpha = if (palette.isLight) 0.30f else 0.80f
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.Black.copy(alpha = shadowAlpha),
                    0.35f to Color.Black.copy(alpha = shadowAlpha * 0.28f),
                    0.75f to Color.Transparent,
                    startY = padY,
                    endY = padY + trackH
                ),
                topLeft = Offset(padX, padY),
                size = androidx.compose.ui.geometry.Size(w, trackH)
            )

            // Subtle unfilled baseline track
            val cy = padY + trackH / 2f
            drawLine(
                color = palette.divider.copy(alpha = 0.42f),
                start = Offset(padX + 6.dp.toPx(), cy),
                end = Offset(padX + w - 6.dp.toPx(), cy),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )

            // 3. Wavy liquid-accent progress ribbon proportional to real download ratio
            val activePhase = if (reducedMotion) 0f else wavePhase
            val innerMargin = 4.dp.toPx()
            val spanW = (w - innerMargin * 2f).coerceAtLeast(1f)

            val segStartFrac: Float
            val segEndFrac: Float
            val ampFactor: Float
            if (progress != null) {
                segStartFrac = 0f
                segEndFrac = animatedProgress
                ampFactor = when {
                    segEndFrac <= 0.01f -> 0f
                    segEndFrac >= 0.99f -> 0f
                    else -> ((segEndFrac / 0.06f).coerceIn(0f, 1f)) *
                        (((1f - segEndFrac) / 0.05f).coerceIn(0f, 1f))
                }
            } else {
                val startRaw = if (reducedMotion) 0.25f else indeterminatePos
                segStartFrac = startRaw.coerceIn(0f, 1f)
                segEndFrac = (startRaw + 0.34f).coerceIn(0f, 1f)
                ampFactor = if (reducedMotion) 0f else 1f
            }

            if (segEndFrac > segStartFrac + 0.004f) {
                val rawStartPx = spanW * segStartFrac
                val rawEndPx = spanW * segEndFrac
                val waveLenPx = 22.dp.toPx()
                val amplitudePx = 2.9.dp.toPx() * ampFactor
                val stepPx = 2.dp.toPx()

                fun xFor(d: Float): Float = if (isRtl) {
                    (padX + w - innerMargin) - d
                } else {
                    (padX + innerMargin) + d
                }

                fun yFor(d: Float): Float {
                    val theta = (d / waveLenPx) * (2.0 * PI).toFloat() - activePhase
                    return cy + sin(theta) * amplitudePx
                }

                val wavePath = Path()
                var d = rawStartPx
                wavePath.moveTo(xFor(d), yFor(d))
                while (d < rawEndPx) {
                    d = (d + stepPx).coerceAtMost(rawEndPx)
                    wavePath.lineTo(xFor(d), yFor(d))
                }

                // Soft glow around the active wavy stream
                drawPath(
                    path = wavePath,
                    color = palette.accentPrimary.copy(alpha = 0.28f),
                    style = Stroke(
                        width = 6.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // Main sculpted metallic wavy fill bar
                val gradStart = if (isRtl) Offset(padX + w, cy) else Offset(padX, cy)
                val gradEnd = if (isRtl) Offset(padX, cy) else Offset(padX + w, cy)
                drawPath(
                    path = wavePath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(palette.accentDeep, palette.accentPrimary, brightCore),
                        startX = gradStart.x,
                        endX = gradEnd.x
                    ),
                    style = Stroke(
                        width = 3.8.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // Fine specular highlight crest along the wave
                drawPath(
                    path = wavePath,
                    color = Color.White.copy(alpha = if (palette.isLight) 0.55f else 0.42f),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // Luminous droplet at advancing tip
                val tipCenter = Offset(xFor(rawEndPx), yFor(rawEndPx))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.90f),
                            brightCore.copy(alpha = 0.72f),
                            Color.Transparent
                        ),
                        center = tipCenter,
                        radius = 4.8.dp.toPx()
                    ),
                    radius = 4.8.dp.toPx(),
                    center = tipCenter
                )
            }

            // Bottom inner catchlight lip
            translate(left = padX, top = padY - 0.3.dp.toPx()) {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.72f to Color.Transparent,
                        1.0f to palette.accentLight.copy(alpha = if (palette.isLight) 0.36f else 0.28f)
                    ),
                    size = androidx.compose.ui.geometry.Size(w, trackH),
                    cornerRadius = CornerRadius(cornerR, cornerR),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }
    }
}



