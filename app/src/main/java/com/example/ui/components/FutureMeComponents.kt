package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.data.model.DeliveryStatus
import com.example.ui.theme.FmColors
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmMotion
import com.example.ui.theme.FmRadius
import com.example.ui.theme.FmSpacing

/** Minimalist geometric FutureMe monogram: refined hourglass sealed with a gold spark. */
@Composable
fun FmBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    tint: Color = FmColors.GoldPrimary
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.048f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val padX = w * 0.22f
        val padY = h * 0.14f

        // Top & bottom cap lines
        drawLine(tint, Offset(padX, padY), Offset(w - padX, padY), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(tint, Offset(padX, h - padY), Offset(w - padX, h - padY), strokeWidth = stroke.width, cap = StrokeCap.Round)

        // Hourglass silhouette
        val path = Path().apply {
            moveTo(padX + w * 0.04f, padY)
            cubicTo(padX + w * 0.04f, h * 0.36f, w * 0.48f, h * 0.46f, w * 0.5f, h * 0.5f)
            cubicTo(w * 0.52f, h * 0.54f, w - padX - w * 0.04f, h * 0.64f, w - padX - w * 0.04f, h - padY)
        }
        val pathMirror = Path().apply {
            moveTo(w - padX - w * 0.04f, padY)
            cubicTo(w - padX - w * 0.04f, h * 0.36f, w * 0.52f, h * 0.46f, w * 0.5f, h * 0.5f)
            cubicTo(w * 0.48f, h * 0.54f, padX + w * 0.04f, h * 0.64f, padX + w * 0.04f, h - padY)
        }
        drawPath(path, tint, style = stroke)
        drawPath(pathMirror, tint, style = stroke)

        // Center gold spark
        drawCircle(FmColors.GoldLight, radius = w * 0.045f, center = Offset(w * 0.5f, h * 0.5f))
        // Subtle settled sand dot
        drawCircle(tint.copy(alpha = 0.7f), radius = w * 0.025f, center = Offset(w * 0.5f, h * 0.76f))
    }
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
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion && enabled && !loading) 0.98f else 1f,
        animationSpec = FmMotion.pressSpring(),
        label = "btn_scale"
    )

    Button(
        onClick = { if (!loading) onClick() },
        enabled = enabled && !loading,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(FmRadius.Button),
        colors = ButtonDefaults.buttonColors(
            containerColor = FmColors.GoldPrimary,
            contentColor = FmColors.OnGold,
            disabledContainerColor = FmColors.SurfaceMuted,
            disabledContentColor = FmColors.TextMuted
        ),
        contentPadding = PaddingValues(horizontal = FmSpacing.Lg, vertical = FmSpacing.Sm),
        modifier = modifier
            .scale(scale)
            .heightIn(min = 52.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = FmColors.OnGold
            )
            Spacer(Modifier.width(FmSpacing.Xs))
        } else if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(FmSpacing.Xs))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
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
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion && enabled) 0.98f else 1f,
        animationSpec = FmMotion.pressSpring(),
        label = "sec_btn_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            !enabled -> FmColors.Divider
            goldOutline -> FmColors.GoldBorder
            pressed -> FmColors.GoldMuted
            else -> FmColors.Divider
        },
        animationSpec = FmMotion.smoothTween(FmMotion.FastMs),
        label = "sec_btn_border"
    )

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(FmRadius.Button),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = FmColors.SurfacePrimary,
            contentColor = if (goldOutline) FmColors.GoldLight else FmColors.TextPrimary,
            disabledContainerColor = FmColors.BackgroundSecondary,
            disabledContentColor = FmColors.TextMuted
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
                tint = if (goldOutline) FmColors.GoldPrimary else FmColors.TextSecondary,
                modifier = Modifier.size(18.dp)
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
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (errorText != null) FmColors.Error else FmColors.TextSecondary,
            modifier = Modifier.padding(bottom = 6.dp)
        )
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
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = FmColors.TextPrimary),
            placeholder = {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = FmColors.TextMuted
                )
            },
            leadingIcon = leadingIcon?.let {
                {
                    Icon(
                        imageVector = it,
                        contentDescription = null,
                        tint = FmColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            },
            trailingIcon = trailingContent,
            shape = RoundedCornerShape(FmRadius.Input),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = FmColors.SurfacePrimary,
                unfocusedContainerColor = FmColors.SurfacePrimary,
                disabledContainerColor = FmColors.BackgroundSecondary,
                errorContainerColor = FmColors.SurfacePrimary,
                focusedBorderColor = FmColors.GoldBorder,
                unfocusedBorderColor = FmColors.Divider,
                errorBorderColor = FmColors.Error,
                cursorColor = FmColors.GoldPrimary,
                focusedTextColor = FmColors.TextPrimary,
                unfocusedTextColor = FmColors.TextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        )
        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = FmColors.Error,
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
    val bg = if (elevated) FmColors.SurfaceElevated else FmColors.SurfacePrimary
    val border = BorderStroke(1.dp, if (goldBorder) FmColors.GoldBorder else FmColors.Divider)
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
    val (label, textColor, bgColor, borderColor) = when (status) {
        DeliveryStatus.UPCOMING -> Quad(strings.statusUpcoming, FmColors.GoldLight, FmColors.GoldContainer, FmColors.GoldBorder.copy(alpha = 0.5f))
        DeliveryStatus.DELIVERED -> Quad(strings.statusDelivered, FmColors.Success, FmColors.SuccessContainer, FmColors.Success.copy(alpha = 0.35f))
        DeliveryStatus.DRAFT -> Quad(strings.statusDraft, FmColors.TextSecondary, FmColors.SurfaceMuted, FmColors.Divider)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(FmRadius.Pill))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(FmRadius.Pill))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            maxLines = 1
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun FmTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val strings = LocalAppStrings.current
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
                    tint = FmColors.TextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        } else {
            Spacer(Modifier.width(FmSpacing.Sm))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = FmColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = FmColors.TextSecondary,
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
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = FmSpacing.Xl, vertical = FmSpacing.Xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(FmColors.SurfacePrimary)
                .border(1.dp, FmColors.Divider, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = FmColors.GoldMuted,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.height(FmSpacing.Md))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = FmColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(FmSpacing.Xs))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = FmColors.TextSecondary,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(FmSpacing.Lg))
            FmPrimaryButton(
                text = actionLabel,
                onClick = onAction,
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
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FmColors.SurfaceElevated,
        shape = RoundedCornerShape(FmRadius.Dialog),
        titleContentColor = FmColors.TextPrimary,
        textContentColor = FmColors.TextSecondary,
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
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (destructive) FmColors.Error else FmColors.GoldPrimary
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
                    color = FmColors.TextSecondary
                )
            }
        }
    )
}

@Composable
fun FmSectionDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = FmColors.Divider
    )
}

@Composable
fun FmNoticeBanner(
    text: String,
    icon: ImageVector = FmIcons.Offline,
    accentColor: Color = FmColors.GoldMuted,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FmRadius.Input))
            .background(FmColors.BackgroundSecondary)
            .border(1.dp, FmColors.Divider, RoundedCornerShape(FmRadius.Input))
            .padding(horizontal = FmSpacing.Sm, vertical = FmSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(FmSpacing.Xs))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = FmColors.TextSecondary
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
    val bg by animateColorAsState(
        targetValue = if (selected) FmColors.GoldContainer else FmColors.SurfacePrimary,
        animationSpec = FmMotion.smoothTween(FmMotion.FastMs),
        label = "chip_bg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) FmColors.GoldBorder else FmColors.Divider,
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
                .background(bg)
                .border(1.dp, border, RoundedCornerShape(FmRadius.Pill))
                .padding(horizontal = FmSpacing.Md, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) FmColors.GoldLight else FmColors.TextSecondary,
                maxLines = 1
            )
        }
    }
}
