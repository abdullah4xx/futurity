package com.example.ui.adaptive

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalReducedMotion
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmMotion
import com.example.ui.theme.LocalFmPalette

/**
 * Window shape for the tablet work. Everything here is opt-in: the phone path keeps the
 * existing full-bleed composition untouched, and only screens that read [FmWindow.isTablet]
 * branch into the wide layout.
 */
data class FmWindow(
    val widthDp: Int,
    val heightDp: Int
) {
    val shortestDp: Int get() = if (widthDp < heightDp) widthDp else heightDp
    val isTablet: Boolean get() = shortestDp >= 600
    val isLandscape: Boolean get() = widthDp > heightDp
    val isExpanded: Boolean get() = widthDp >= 1000
}

@Composable
fun rememberFmWindow(): FmWindow {
    val configuration = LocalConfiguration.current
    val width = configuration.screenWidthDp
    val height = configuration.screenHeightDp
    return remember(width, height) { FmWindow(widthDp = width, heightDp = height) }
}

/** Reserved width of the tablet navigation rail. Content is padded by this when the rail is shown. */
val FmTabletRailWidth: Dp = 92.dp

enum class FmTabletDestination { WRITE, VAULT, SETTINGS }

@Composable
fun fmTabletDestinationLabel(destination: FmTabletDestination): String {
    val isArabic = LocalAppLanguage.current == com.example.core.localization.AppLanguage.AR
    return when (destination) {
        FmTabletDestination.WRITE -> if (isArabic) "اكتب" else "Write"
        FmTabletDestination.VAULT -> if (isArabic) "الخزنة" else "Vault"
        FmTabletDestination.SETTINGS -> if (isArabic) "الإعدادات" else "Settings"
    }
}

/**
 * Persistent navigation rail for tablets: a quiet vertical strip of glass with a single gold
 * hairline on its trailing edge, one gold item per destination, and a soft halo on the active one.
 */
@Composable
fun FmTabletRail(
    current: FmTabletDestination,
    onSelect: (FmTabletDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFmPalette.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val railBrush = remember(palette.surfacePrimary, palette.backgroundSecondary) {
        Brush.horizontalGradient(
            colors = listOf(
                palette.surfacePrimary.copy(alpha = 0.92f),
                palette.backgroundSecondary.copy(alpha = 0.78f)
            )
        )
    }
    val edgeBrush = remember(palette.accentPrimary) {
        Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                palette.accentPrimary.copy(alpha = 0.45f),
                palette.accentPrimary.copy(alpha = 0.12f),
                Color.Transparent
            )
        )
    }

    Box(
        modifier = modifier
            .width(FmTabletRailWidth)
            .fillMaxHeight()
            .background(railBrush)
            .testTag("tablet_rail")
    ) {
        // The one hairline that separates navigation from the canvas.
        Box(
            modifier = Modifier
                .align(if (isRtl) Alignment.CenterStart else Alignment.CenterEnd)
                .width(1.dp)
                .fillMaxHeight()
                .background(edgeBrush)
        )

        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FmTabletRailCrest()

            Spacer(Modifier.height(28.dp))

            FmTabletDestination.entries.forEach { destination ->
                FmTabletRailItem(
                    destination = destination,
                    selected = destination == current,
                    onClick = { onSelect(destination) }
                )
                Spacer(Modifier.height(10.dp))
            }

            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .width(22.dp)
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, palette.accentPrimary.copy(alpha = 0.4f), Color.Transparent)
                        )
                    )
            )
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun FmTabletRailCrest() {
    val palette = LocalFmPalette.current
    Box(
        modifier = Modifier.size(44.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.accentPrimary.copy(alpha = 0.20f),
                            Color.Transparent
                        )
                    )
                )
        )
        Icon(
            imageVector = FmIcons.GoldenRain,
            contentDescription = null,
            tint = palette.accentLight,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun FmTabletRailItem(
    destination: FmTabletDestination,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalFmPalette.current
    val reducedMotion = LocalReducedMotion.current
    val duration = if (reducedMotion) 0 else FmMotion.NormalMs
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val label = fmTabletDestinationLabel(destination)
    val icon: ImageVector = when (destination) {
        FmTabletDestination.WRITE -> FmIcons.Edit
        FmTabletDestination.VAULT -> FmIcons.Lock
        FmTabletDestination.SETTINGS -> FmIcons.Settings
    }
    val itemShape = remember { RoundedCornerShape(18.dp) }

    val background by animateColorAsState(
        targetValue = if (selected) palette.accentContainer.copy(alpha = 0.55f) else Color.Transparent,
        animationSpec = tween(duration),
        label = "rail_item_bg_$destination"
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) palette.accentLight else palette.textSecondary.copy(alpha = 0.86f),
        animationSpec = tween(duration),
        label = "rail_item_icon_$destination"
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) palette.accentLight else palette.textMuted,
        animationSpec = tween(duration),
        label = "rail_item_label_$destination"
    )
    val glow by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(duration),
        label = "rail_item_glow_$destination"
    )

    val interaction = remember { MutableInteractionSource() }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .padding(horizontal = 10.dp)
            .fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(itemShape)
                .background(background)
                .border(
                    width = 1.dp,
                    color = if (selected) palette.accentPrimary.copy(alpha = 0.42f) else Color.Transparent,
                    shape = itemShape
                )
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick
                )
                .testTag("rail_${destination.name.lowercase()}"),
            contentAlignment = Alignment.Center
        ) {
            if (glow > 0.01f) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    palette.accentPrimary.copy(alpha = 0.22f * glow),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                lineHeight = 13.sp,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                letterSpacing = if (LocalAppLanguage.current == com.example.core.localization.AppLanguage.AR) 0.sp else 0.3.sp,
                textAlign = TextAlign.Center
            ),
            color = labelColor,
            maxLines = 1
        )
        if (selected) {
            Spacer(Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .width(18.dp)
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                palette.accentPrimary.copy(alpha = 0.9f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
        if (isRtl) {
            // keeps the visual rhythm identical in both directions
            Spacer(Modifier.height(0.dp))
        }
    }
}

/** A wide glass panel: the shared surface behind tablet content columns. */
@Composable
fun FmTabletPane(
    modifier: Modifier = Modifier,
    corner: Dp = 26.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalFmPalette.current
    val shape = remember(corner) { RoundedCornerShape(corner) }
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        palette.surfaceElevated.copy(alpha = 0.55f),
                        palette.surfacePrimary.copy(alpha = 0.72f)
                    )
                )
            )
            .border(1.dp, palette.accentPrimary.copy(alpha = 0.18f), shape)
            .padding(horizontal = 22.dp, vertical = 20.dp),
        content = content
    )
}

/** A quiet index row used by the tablet settings index and other left-hand lists. */
@Composable
fun FmTabletIndexRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: Int = 0,
    testTag: String? = null
) {
    val palette = LocalFmPalette.current
    val reducedMotion = LocalReducedMotion.current
    val duration = if (reducedMotion) 0 else FmMotion.FastMs
    val shape = remember { RoundedCornerShape(14.dp) }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val background by animateColorAsState(
        targetValue = if (selected) palette.accentContainer.copy(alpha = 0.42f) else Color.Transparent,
        animationSpec = tween(duration),
        label = "index_row_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) palette.accentLight else palette.textSecondary.copy(alpha = 0.9f),
        animationSpec = tween(duration),
        label = "index_row_fg"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(background)
            .border(
                width = 1.dp,
                color = if (selected) palette.accentPrimary.copy(alpha = 0.30f) else Color.Transparent,
                shape = shape
            )
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
            ),
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        if (badge > 0) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.accentPrimary.copy(alpha = 0.18f))
                    .padding(horizontal = 7.dp, vertical = 1.dp)
            ) {
                Text(
                    text = badge.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = palette.accentLight
                )
            }
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(18.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, palette.accentPrimary.copy(alpha = 0.9f), Color.Transparent)
                        )
                    )
            )
        } else if (isRtl) {
            Spacer(Modifier.width(2.dp))
        }
    }
}
