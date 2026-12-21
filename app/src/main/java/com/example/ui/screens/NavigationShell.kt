package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalAppStrings
import com.example.ui.components.FmBrandMark
import com.example.ui.state.AppRoute
import com.example.ui.theme.FmColors
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmRadius
import com.example.ui.theme.FmSpacing

private data class NavDestination(
    val route: AppRoute,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val testTag: String
)

/**
 * Adaptive matte-black navigation shell:
 * Bottom bar on phones (< 720dp) and vertical side NavigationRail on tablets/wide windows.
 */
@Composable
fun FutureMeNavShell(
    currentRoute: AppRoute,
    onSelectRoute: (AppRoute) -> Unit,
    content: @Composable (Modifier) -> Unit
) {
    val strings = LocalAppStrings.current
    val items = listOf(
        NavDestination(AppRoute.Home, strings.navHome, FmIcons.Home, FmIcons.HomeFilled, "nav_home"),
        NavDestination(AppRoute.Messages(), strings.navMessages, FmIcons.Messages, FmIcons.MessagesFilled, "nav_messages"),
        NavDestination(AppRoute.Timeline, strings.navTimeline, FmIcons.Timeline, FmIcons.TimelineFilled, "nav_timeline"),
        NavDestination(AppRoute.Statistics, strings.navStats, FmIcons.Statistics, FmIcons.StatisticsFilled, "nav_stats"),
        NavDestination(AppRoute.Settings, strings.navSettings, FmIcons.Settings, FmIcons.SettingsFilled, "nav_settings")
    )

    fun isSelected(dest: AppRoute): Boolean = when {
        dest is AppRoute.Home && currentRoute is AppRoute.Home -> true
        dest is AppRoute.Messages && currentRoute is AppRoute.Messages -> true
        dest is AppRoute.Timeline && currentRoute is AppRoute.Timeline -> true
        dest is AppRoute.Statistics && currentRoute is AppRoute.Statistics -> true
        dest is AppRoute.Settings && currentRoute is AppRoute.Settings -> true
        else -> false
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(FmColors.BackgroundPrimary)
    ) {
        val useRail = maxWidth >= 720.dp

        if (useRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .width(92.dp)
                        .fillMaxHeight()
                        .background(FmColors.BackgroundSecondary)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(vertical = FmSpacing.Lg, horizontal = FmSpacing.Xs),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
                ) {
                    FmBrandMark(size = 32.dp)
                    Spacer(Modifier.height(FmSpacing.Md))
                    items.forEach { dest ->
                        val selected = isSelected(dest.route)
                        NavRailItem(
                            destination = dest,
                            selected = selected,
                            onClick = { onSelectRoute(dest.route) }
                        )
                    }
                }
                VerticalDivider(thickness = 1.dp, color = FmColors.Divider)
                content(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.statusBars)
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                content(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                )
                HorizontalDivider(thickness = 1.dp, color = FmColors.Divider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(FmColors.BackgroundSecondary)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = FmSpacing.Xs, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEach { dest ->
                        val selected = isSelected(dest.route)
                        BottomNavItem(
                            destination = dest,
                            selected = selected,
                            onClick = { onSelectRoute(dest.route) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    destination: NavDestination,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor = if (selected) FmColors.GoldPrimary else FmColors.TextMuted
    Column(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(FmRadius.Input))
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp)
            .testTag(destination.testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) destination.selectedIcon else destination.icon,
            contentDescription = destination.label,
            tint = contentColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = destination.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) FmColors.GoldLight else FmColors.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun NavRailItem(
    destination: NavDestination,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(RoundedCornerShape(FmRadius.Input))
            .background(if (selected) FmColors.GoldContainer else FmColors.BackgroundSecondary)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag(destination.testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) destination.selectedIcon else destination.icon,
            contentDescription = destination.label,
            tint = if (selected) FmColors.GoldPrimary else FmColors.TextMuted,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = destination.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) FmColors.GoldLight else FmColors.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
