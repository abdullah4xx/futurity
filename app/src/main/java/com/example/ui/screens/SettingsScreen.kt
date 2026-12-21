package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.data.model.AppPreferences
import com.example.data.model.AppThemeStyle
import com.example.data.model.RainIntensity
import com.example.data.model.UserAccount
import com.example.ui.components.FmAtmosphericBackdrop
import com.example.ui.components.FmShinyGoldBackIcon
import com.example.ui.components.FmShinyGoldStarburstIcon
import com.example.ui.theme.ArefRuqaaFamily
import com.example.ui.theme.CaveatFamily
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmMotion
import com.example.ui.theme.FmSpacing
import com.example.ui.theme.LocalFmPalette
import com.example.ui.theme.fmPaletteFor
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class SettingsSection(val testKey: String) {
    ACCOUNT("account"),
    APPEARANCE("appearance"),
    ANIMATION("animation"),
    LANGUAGE("language"),
    NOTIFICATIONS("notifications"),
    CONNECTION("connection")
}

private data class SpeedDialSectionItem(
    val section: SettingsSection,
    val label: String,
    val summary: String,
    val icon: ImageVector,
    val arcInset: Dp
)

/**
 * Settings screen featuring:
 * - Precision-aligned single-axis header: golden back dart, Caveat / Aref Ruqaa title,
 *   and golden starburst constellation trigger.
 * - Box-free Liquid-Gold Constellation Arc Speed Dial: tapping the starburst launches a
 *   curved golden light-ribbon downward along a crescent arc, blooming orbital arc-ringed
 *   icon nodes and compact floating typography with tapering comet-tail underlines.
 * - Weightless open-canvas section controls without bulky rectangles or heavy borders.
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    preferences: AppPreferences = AppPreferences(),
    activeAccount: UserAccount? = null,
    onThemeStyleChange: (AppThemeStyle) -> Unit = {},
    onLanguageChange: (AppLanguage) -> Unit = {},
    onGoldenRainToggle: (Boolean) -> Unit = {},
    onRainIntensityChange: (RainIntensity) -> Unit = {},
    onReducedMotionToggle: (Boolean) -> Unit = {},
    onNotificationsToggle: (Boolean) -> Unit = {},
    onUpcomingRemindersToggle: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val reducedMotion = LocalReducedMotion.current
    val palette = LocalFmPalette.current
    val isArabic = language == AppLanguage.AR
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    var speedDialExpanded by rememberSaveable { mutableStateOf(false) }
    var selectedSection by rememberSaveable { mutableStateOf<SettingsSection?>(null) }

    BackHandler {
        if (speedDialExpanded) {
            speedDialExpanded = false
        } else {
            onBack()
        }
    }

    val appearanceSummary = remember(preferences.themeStyle, strings) {
        when (preferences.themeStyle) {
            AppThemeStyle.BLACK_GOLD -> strings.themeBlackGold
            AppThemeStyle.WHITE_GOLD -> strings.themeWhiteGold
            AppThemeStyle.SILVER_BLACK -> strings.themeSilverBlack
            AppThemeStyle.WHITE_SILVER -> strings.themeWhiteSilver
        }
    }

    val rainSummary = remember(preferences, strings) {
        val levelLabel = when (preferences.rainIntensity) {
            RainIntensity.SUBTLE -> strings.intensitySubtle
            RainIntensity.BALANCED -> strings.intensityBalanced
            RainIntensity.EXPRESSIVE -> strings.intensityExpressive
        }
        if (preferences.goldenRainEnabled) levelLabel else strings.reducedMotionLabel
    }

    // Gentle crescent arc offsets sweeping inward from the starburst with ample clearance for orbital wraps
    val sections = remember(strings, preferences, activeAccount, language, appearanceSummary, rainSummary) {
        listOf(
            SpeedDialSectionItem(
                section = SettingsSection.ACCOUNT,
                label = strings.sectionAccount,
                summary = activeAccount?.localizedName(language) ?: strings.localDemoBadge,
                icon = FmIcons.Person,
                arcInset = 10.dp
            ),
            SpeedDialSectionItem(
                section = SettingsSection.APPEARANCE,
                label = strings.sectionAppearance,
                summary = appearanceSummary,
                icon = FmIcons.Theme,
                arcInset = 30.dp
            ),
            SpeedDialSectionItem(
                section = SettingsSection.ANIMATION,
                label = strings.sectionAnimation,
                summary = rainSummary,
                icon = FmIcons.GoldenRain,
                arcInset = 44.dp
            ),
            SpeedDialSectionItem(
                section = SettingsSection.LANGUAGE,
                label = strings.sectionLanguage,
                summary = preferences.language.nativeName,
                icon = FmIcons.Language,
                arcInset = 40.dp
            ),
            SpeedDialSectionItem(
                section = SettingsSection.NOTIFICATIONS,
                label = strings.sectionNotifications,
                summary = if (preferences.notificationsEnabled) strings.done else strings.close,
                icon = FmIcons.Notifications,
                arcInset = 24.dp
            ),
            SpeedDialSectionItem(
                section = SettingsSection.CONNECTION,
                label = strings.sectionConnection,
                summary = strings.connectionOfflineValue,
                icon = FmIcons.Offline,
                arcInset = 8.dp
            )
        )
    }

    // Orchestrated constellation ribbon + staggered orbital bloom physics
    var renderMenu by remember { mutableStateOf(speedDialExpanded) }
    val scrimAlpha = remember { Animatable(if (speedDialExpanded) 1f else 0f) }
    val trailProgress = remember { Animatable(if (speedDialExpanded) 1f else 0f) }
    val itemProgress = remember(sections.size) {
        List(sections.size) { Animatable(if (speedDialExpanded) 1f else 0f) }
    }

    LaunchedEffect(speedDialExpanded, reducedMotion) {
        if (speedDialExpanded) {
            renderMenu = true
            if (reducedMotion) {
                scrimAlpha.snapTo(1f)
                trailProgress.snapTo(1f)
                itemProgress.forEach { it.snapTo(1f) }
            } else {
                coroutineScope {
                    launch { scrimAlpha.animateTo(1f, tween(240, easing = FmMotion.EaseOutElegant)) }
                    launch {
                        trailProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 480, easing = FmMotion.EaseOutElegant)
                        )
                    }
                    itemProgress.forEachIndexed { index, anim ->
                        launch {
                            delay(55L + index * 48L)
                            anim.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(
                                    dampingRatio = 0.58f,
                                    stiffness = 320f
                                )
                            )
                        }
                    }
                }
            }
        } else {
            if (reducedMotion) {
                scrimAlpha.snapTo(0f)
                trailProgress.snapTo(0f)
                itemProgress.forEach { it.snapTo(0f) }
                renderMenu = false
            } else {
                coroutineScope {
                    launch { scrimAlpha.animateTo(0f, tween(210, easing = FmMotion.EaseOutElegant)) }
                    launch { trailProgress.animateTo(0f, tween(220, easing = FmMotion.EaseOutElegant)) }
                    itemProgress.forEachIndexed { index, anim ->
                        launch {
                            val reverseIndex = itemProgress.lastIndex - index
                            delay(reverseIndex * 22L)
                            anim.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(durationMillis = 165, easing = FmMotion.EaseOutElegant)
                            )
                        }
                    }
                }
                renderMenu = false
            }
        }
    }

    val starburstRotation by animateFloatAsState(
        targetValue = if (speedDialExpanded) 180f else 0f,
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = 0.55f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "settings_starburst_spin"
    )

    val starburstGlow by animateFloatAsState(
        targetValue = if (speedDialExpanded) 1f else 0f,
        animationSpec = if (reducedMotion) tween(0) else tween(260, easing = FmMotion.EaseOutElegant),
        label = "settings_starburst_glow"
    )

    // Coordinates captured for pixel-exact cubic Bezier trail through every orbital icon center
    var menuCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val nodeCenters = remember { mutableStateListOf<Offset?>(null, null, null, null, null, null) }

    FmAtmosphericBackdrop(strongLightBeam = false) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("settings_screen")
        ) {
            // Open-canvas borderless settings detail panel (zero heavy boxes)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 82.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = FmSpacing.Sm),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedContent(
                    targetState = selectedSection,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            (fadeIn(tween(300, easing = FmMotion.EaseOutElegant)) +
                                slideInVertically(
                                    animationSpec = tween(320, easing = FmMotion.EaseOutElegant),
                                    initialOffsetY = { -it / 12 }
                                )) togetherWith
                                (fadeOut(tween(150)) +
                                    slideOutVertically(
                                        animationSpec = tween(150),
                                        targetOffsetY = { -it / 12 }
                                    ))
                        }
                    },
                    label = "settings_section_content"
                ) { section ->
                    if (section != null) {
                        OpenCanvasSectionPanel(
                            section = section,
                            preferences = preferences,
                            activeAccount = activeAccount,
                            onThemeStyleChange = onThemeStyleChange,
                            onLanguageChange = onLanguageChange,
                            onGoldenRainToggle = onGoldenRainToggle,
                            onRainIntensityChange = onRainIntensityChange,
                            onReducedMotionToggle = onReducedMotionToggle,
                            onNotificationsToggle = onNotificationsToggle,
                            onUpcomingRemindersToggle = onUpcomingRemindersToggle,
                            onClose = { selectedSection = null }
                        )
                    }
                }
            }

            // Atmospheric scrim behind the floating constellation
            if (renderMenu) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = scrimAlpha.value }
                        .background(palette.speedDialScrim)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { speedDialExpanded = false }
                        )
                        .testTag("settings_speed_dial_scrim")
                )
            }

            // Aligned Header + Curved Constellation Arc Speed Dial
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                // Single-axis aligned 48dp top header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val backInteraction = remember { MutableInteractionSource() }
                        val backPressed by backInteraction.collectIsPressedAsState()
                        IconButton(
                            onClick = {
                                if (speedDialExpanded) {
                                    speedDialExpanded = false
                                } else {
                                    onBack()
                                }
                            },
                            interactionSource = backInteraction,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("top_bar_back")
                        ) {
                            FmShinyGoldBackIcon(
                                iconSize = 21.dp,
                                pressed = backPressed,
                                contentDescription = strings.back
                            )
                        }

                        Spacer(Modifier.width(6.dp))

                        Text(
                            text = strings.settingsTitle,
                            color = Color.White,
                            style = TextStyle(
                                fontFamily = if (isArabic) ArefRuqaaFamily else CaveatFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = if (isArabic) 29.sp else 34.sp,
                                lineHeight = if (isArabic) 34.sp else 36.sp,
                                letterSpacing = if (isArabic) 0.sp else 0.2.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                                lineHeightStyle = LineHeightStyle(
                                    alignment = LineHeightStyle.Alignment.Center,
                                    trim = LineHeightStyle.Trim.Both
                                )
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .offset(y = if (isArabic) (-4).dp else (-3).dp)
                                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                .drawWithContent {
                                    drawContent()
                                    drawRect(
                                        brush = Brush.linearGradient(
                                            colors = palette.titleGradient,
                                            start = Offset(0f, 0f),
                                            end = Offset(size.width, size.height)
                                        ),
                                        blendMode = BlendMode.SrcIn
                                    )
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .testTag("settings_title_text")
                        )
                    }

                    val dialInteraction = remember { MutableInteractionSource() }
                    val dialPressed by dialInteraction.collectIsPressedAsState()
                    IconButton(
                        onClick = { speedDialExpanded = !speedDialExpanded },
                        interactionSource = dialInteraction,
                        modifier = Modifier
                            .size(48.dp)
                            .drawBehind {
                                if (starburstGlow > 0.01f) {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                palette.accentSpecular.copy(alpha = 0.28f * starburstGlow),
                                                palette.accentPrimary.copy(alpha = 0.10f * starburstGlow),
                                                Color.Transparent
                                            )
                                        ),
                                        radius = size.minDimension * 0.78f * starburstGlow
                                    )
                                }
                            }
                            .testTag("settings_speed_dial_button")
                    ) {
                        FmShinyGoldStarburstIcon(
                            iconSize = 25.dp,
                            pressed = dialPressed,
                            contentDescription = strings.settingsTitle,
                            modifier = Modifier.graphicsLayer { rotationZ = starburstRotation }
                        )
                    }
                }

                // Floating Constellation Arc Menu (zero boxes, zero squares)
                if (renderMenu) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 58.dp)
                            .onGloballyPositioned { menuCoords = it }
                            .testTag("settings_speed_dial_menu")
                    ) {
                        // Curved liquid-gold ribbon weaving smoothly AROUND each orbital icon node (never across it)
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val centers = nodeCenters.filterNotNull()
                            val tp = trailProgress.value.coerceIn(0f, 1f)
                            if (centers.size >= 2 && tp > 0.01f) {
                                val wrapR = 26.dp.toPx()
                                val outerDir = if (isRtl) -1f else 1f
                                // Angles & unit trig for +/-62 deg arc wraps around 0 deg (right) or 180 deg (left)
                                val cos62 = 0.4695f
                                val sin62 = 0.8829f
                                val tangentHandle = 11.dp.toPx()

                                val fullPath = Path().apply {
                                    val first = centers.first()
                                    val startX = if (isRtl) 24.dp.toPx() else size.width - 24.dp.toPx()
                                    moveTo(startX, -4.dp.toPx())

                                    var prevExitX = startX
                                    var prevExitY = -4.dp.toPx()
                                    var prevTx = 0f
                                    var prevTy = 1f

                                    centers.forEachIndexed { idx, c ->
                                        // Alternate wrapping outer vs inner around each icon for an organic serpentine wave
                                        val wrapRight = if (idx % 2 == 0) (outerDir > 0f) else (outerDir < 0f)
                                        val sideSign = if (wrapRight) 1f else -1f

                                        val entryX = c.x + sideSign * wrapR * cos62
                                        val entryY = c.y - wrapR * sin62
                                        val exitX = c.x + sideSign * wrapR * cos62
                                        val exitY = c.y + wrapR * sin62

                                        // Incoming tangent matches clockwise (+1) or counter-clockwise (-1) wrap direction
                                        val inTx = sideSign * sin62
                                        val inTy = cos62
                                        // Outgoing tangent leaves cleanly along the wrap exit
                                        val outTx = -sideSign * sin62
                                        val outTy = cos62

                                        cubicTo(
                                            prevExitX + prevTx * tangentHandle,
                                            prevExitY + prevTy * tangentHandle,
                                            entryX - inTx * tangentHandle,
                                            entryY - inTy * tangentHandle,
                                            entryX,
                                            entryY
                                        )

                                        val oval = androidx.compose.ui.geometry.Rect(
                                            left = c.x - wrapR,
                                            top = c.y - wrapR,
                                            right = c.x + wrapR,
                                            bottom = c.y + wrapR
                                        )
                                        if (wrapRight) {
                                            arcTo(
                                                rect = oval,
                                                startAngleDegrees = -62f,
                                                sweepAngleDegrees = 124f,
                                                forceMoveTo = false
                                            )
                                        } else {
                                            arcTo(
                                                rect = oval,
                                                startAngleDegrees = 242f,
                                                sweepAngleDegrees = -124f,
                                                forceMoveTo = false
                                            )
                                        }

                                        prevExitX = exitX
                                        prevExitY = exitY
                                        prevTx = outTx
                                        prevTy = outTy
                                    }

                                    // Delicate trailing tail beneath the final icon wrap
                                    val last = centers.last()
                                    cubicTo(
                                        prevExitX + prevTx * (tangentHandle * 0.8f),
                                        prevExitY + prevTy * (tangentHandle * 0.8f),
                                        last.x,
                                        prevExitY + 12.dp.toPx(),
                                        last.x,
                                        prevExitY + 18.dp.toPx()
                                    )
                                }

                                val measure = PathMeasure()
                                measure.setPath(fullPath, false)
                                val segment = Path()
                                val targetDist = measure.length * tp
                                measure.getSegment(0f, targetDist, segment, true)

                                val ribbonCore = if (palette.isLight) palette.accentLight else palette.accentSpecular
                                // Soft atmospheric trail glow
                                drawPath(
                                    path = segment,
                                    color = palette.accentPrimary.copy(alpha = 0.16f * tp),
                                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                                )
                                // Razor-fine luminous metallic ribbon
                                drawPath(
                                    path = segment,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            ribbonCore,
                                            palette.accentPrimary.copy(alpha = 0.88f),
                                            palette.accentMuted.copy(alpha = 0.36f)
                                        )
                                    ),
                                    style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                                )
                                // Traveling comet spark at the leading tip while drawing
                                if (tp in 0.02f..0.98f) {
                                    val tip = measure.getPosition(targetDist)
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                palette.accentSpecular,
                                                palette.accentPrimary.copy(alpha = 0.55f),
                                                Color.Transparent
                                            ),
                                            center = tip,
                                            radius = 12.dp.toPx()
                                        ),
                                        radius = 12.dp.toPx(),
                                        center = tip
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            sections.forEachIndexed { index, item ->
                                val itemSelected = selectedSection == item.section
                                ConstellationSpeedDialNode(
                                    item = item,
                                    index = index,
                                    isRtl = isRtl,
                                    progressProvider = { itemProgress[index].value },
                                    selected = itemSelected,
                                    onNodePositioned = { coords ->
                                        val parent = menuCoords
                                        if (parent != null && parent.isAttached && coords.isAttached) {
                                            val localCenter = parent.localPositionOf(
                                                coords,
                                                Offset(coords.size.width / 2f, coords.size.height / 2f)
                                            )
                                            nodeCenters[index] = localCenter
                                        }
                                    },
                                    onClick = {
                                        selectedSection = item.section
                                        speedDialExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConstellationSpeedDialNode(
    item: SpeedDialSectionItem,
    index: Int,
    isRtl: Boolean,
    progressProvider: () -> Float,
    selected: Boolean,
    onNodePositioned: (LayoutCoordinates) -> Unit,
    onClick: () -> Unit
) {
    val density = LocalDensity.current
    val palette = LocalFmPalette.current
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier
            .padding(end = item.arcInset)
            .testTag("speed_dial_item_${item.section.testKey}")
    ) {
        // Floating borderless typography + tapering metallic comet-tail underline (zero bulky box!)
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .graphicsLayer {
                    val p = progressProvider()
                    alpha = p.coerceIn(0f, 1f)
                    val horizontalSign = if (isRtl) -1f else 1f
                    translationX = (1f - p) * 28f * density.density * horizontalSign
                    translationY = -(1f - p) * (10f + index * 4f) * density.density
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                )
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .testTag("speed_dial_label_${item.section.testKey}")
        ) {
            Text(
                text = item.label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.15.sp
                ),
                color = if (selected) brightCore else palette.textPrimary,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(2.dp))

            Text(
                text = item.summary,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal
                ),
                color = if (selected) palette.accentPrimary else palette.textSecondary,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(5.dp))

            // Tapering metallic ray extending out from the icon node beneath the floating text
            Box(
                modifier = Modifier
                    .widthIn(min = 56.dp, max = 140.dp)
                    .fillMaxWidth(0.32f)
                    .height(if (selected) 1.6.dp else 1.dp)
                    .graphicsLayer {
                        val p = progressProvider().coerceIn(0f, 1f)
                        scaleX = p
                        transformOrigin = TransformOrigin(if (isRtl) 0f else 1f, 0.5f)
                    }
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = if (isRtl) {
                                listOf(
                                    brightCore.copy(alpha = if (selected) 0.95f else 0.72f),
                                    palette.accentPrimary.copy(alpha = 0.45f),
                                    Color.Transparent
                                )
                            } else {
                                listOf(
                                    Color.Transparent,
                                    palette.accentPrimary.copy(alpha = 0.45f),
                                    brightCore.copy(alpha = if (selected) 0.95f else 0.72f)
                                )
                            }
                        )
                    )
            )
        }

        // Open orbital arc-ringed icon node (48dp touch target, NO solid box or square)
        Box(
            modifier = Modifier
                .size(48.dp)
                .onGloballyPositioned(onNodePositioned)
                .graphicsLayer {
                    val p = progressProvider()
                    alpha = p.coerceIn(0f, 1f)
                    val s = 0.30f + 0.70f * p
                    scaleX = s
                    scaleY = s
                    translationY = -(1f - p) * (20f + index * 10f) * density.density
                }
                .drawBehind {
                    val orbitAngle = -32f
                    val radius = size.minDimension * 0.39f
                    val arcRectSize = Size(radius * 2f, radius * 2f)
                    val arcTopLeft = Offset(
                        (size.width - arcRectSize.width) / 2f,
                        (size.height - arcRectSize.height) / 2f
                    )

                    // Soft radial star glow behind the icon
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                brightCore.copy(alpha = if (selected) 0.30f else 0.14f),
                                palette.accentPrimary.copy(alpha = if (selected) 0.12f else 0.04f),
                                Color.Transparent
                            )
                        ),
                        radius = size.minDimension * 0.56f
                    )

                    // Crisp stationary split orbital arcs framing the icon
                    val arcBrush = Brush.sweepGradient(
                        colors = listOf(
                            brightCore,
                            palette.accentPrimary,
                            palette.accentMuted.copy(alpha = 0.25f),
                            brightCore
                        )
                    )
                    drawArc(
                        brush = arcBrush,
                        startAngle = orbitAngle,
                        sweepAngle = 115f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcRectSize,
                        style = Stroke(width = if (selected) 1.8.dp.toPx() else 1.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = arcBrush,
                        startAngle = orbitAngle + 180f,
                        sweepAngle = 115f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcRectSize,
                        style = Stroke(width = if (selected) 1.8.dp.toPx() else 1.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                )
                .testTag("speed_dial_fab_${item.section.testKey}"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.label,
                tint = if (selected) brightCore else palette.accentLight,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun OpenCanvasSectionPanel(
    section: SettingsSection,
    preferences: AppPreferences,
    activeAccount: UserAccount?,
    onThemeStyleChange: (AppThemeStyle) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onGoldenRainToggle: (Boolean) -> Unit,
    onRainIntensityChange: (RainIntensity) -> Unit,
    onReducedMotionToggle: (Boolean) -> Unit,
    onNotificationsToggle: (Boolean) -> Unit,
    onUpcomingRemindersToggle: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val palette = LocalFmPalette.current

    val title = when (section) {
        SettingsSection.ACCOUNT -> strings.sectionAccount
        SettingsSection.APPEARANCE -> strings.sectionAppearance
        SettingsSection.ANIMATION -> strings.sectionAnimation
        SettingsSection.LANGUAGE -> strings.sectionLanguage
        SettingsSection.NOTIFICATIONS -> strings.sectionNotifications
        SettingsSection.CONNECTION -> strings.sectionConnection
    }
    val icon = when (section) {
        SettingsSection.ACCOUNT -> FmIcons.Person
        SettingsSection.APPEARANCE -> FmIcons.Theme
        SettingsSection.ANIMATION -> FmIcons.GoldenRain
        SettingsSection.LANGUAGE -> FmIcons.Language
        SettingsSection.NOTIFICATIONS -> FmIcons.Notifications
        SettingsSection.CONNECTION -> FmIcons.Offline
    }

    // Weightless open-canvas layout with zero rectangular card frame eating the screen
    Column(
        modifier = Modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .testTag("settings_section_card_${section.testKey}"),
        verticalArrangement = Arrangement.spacedBy(FmSpacing.Md)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.accentLight,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.textPrimary
                )
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("settings_section_close")
            ) {
                Icon(
                    imageVector = FmIcons.Close,
                    contentDescription = strings.close,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Tapering hairline metallic divider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            palette.accentPrimary.copy(alpha = 0.72f),
                            Color.Transparent
                        )
                    )
                )
        )

        Spacer(Modifier.height(2.dp))

        when (section) {
            SettingsSection.ACCOUNT -> {
                val displayName = activeAccount?.localizedName(language) ?: strings.appName
                val relation = activeAccount?.localizedRelation(language) ?: strings.localDemoBadge
                OpenInfoRow(label = strings.memberDisplayName, value = displayName)
                OpenHairlineDivider()
                OpenInfoRow(label = strings.memberRelation, value = relation)
                if (activeAccount != null) {
                    OpenHairlineDivider()
                    OpenInfoRow(label = strings.usernameLabel, value = "@${activeAccount.username}")
                }
            }

            SettingsSection.APPEARANCE -> {
                val themeOptions = listOf(
                    Triple(AppThemeStyle.BLACK_GOLD, strings.themeBlackGold, strings.themeBlackGoldDesc),
                    Triple(AppThemeStyle.WHITE_GOLD, strings.themeWhiteGold, strings.themeWhiteGoldDesc),
                    Triple(AppThemeStyle.SILVER_BLACK, strings.themeSilverBlack, strings.themeSilverBlackDesc),
                    Triple(AppThemeStyle.WHITE_SILVER, strings.themeWhiteSilver, strings.themeWhiteSilverDesc)
                )
                themeOptions.forEachIndexed { idx, (style, label, desc) ->
                    val optionPalette = fmPaletteFor(style)
                    OpenThemeOptionRow(
                        label = label,
                        description = desc,
                        bgSwatch = optionPalette.previewBgSwatch,
                        accentSwatch = optionPalette.previewAccentSwatch,
                        selected = preferences.themeStyle == style,
                        onClick = { onThemeStyleChange(style) },
                        testTag = "theme_option_${style.testKey}"
                    )
                    if (idx < themeOptions.lastIndex) {
                        OpenHairlineDivider()
                    }
                }
            }

            SettingsSection.ANIMATION -> {
                OpenToggleRow(
                    label = strings.goldenRainLabel,
                    description = strings.goldenRainDesc,
                    checked = preferences.goldenRainEnabled,
                    onCheckedChange = onGoldenRainToggle,
                    testTag = "toggle_golden_rain"
                )
                OpenHairlineDivider()
                Text(
                    text = strings.animationIntensityLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
                ) {
                    listOf(
                        RainIntensity.SUBTLE to strings.intensitySubtle,
                        RainIntensity.BALANCED to strings.intensityBalanced,
                        RainIntensity.EXPRESSIVE to strings.intensityExpressive
                    ).forEach { (level, label) ->
                        OpenUnderlinedOption(
                            label = label,
                            selected = preferences.rainIntensity == level,
                            onClick = { onRainIntensityChange(level) },
                            modifier = Modifier.weight(1f),
                            testTag = "rain_intensity_${level.name.lowercase()}"
                        )
                    }
                }
                OpenHairlineDivider()
                OpenToggleRow(
                    label = strings.reducedMotionLabel,
                    description = strings.reducedMotionDesc,
                    checked = preferences.reducedMotion,
                    onCheckedChange = onReducedMotionToggle,
                    testTag = "toggle_reduced_motion"
                )
            }

            SettingsSection.LANGUAGE -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FmSpacing.Lg)
                ) {
                    listOf(AppLanguage.EN, AppLanguage.AR).forEach { lang ->
                        OpenUnderlinedOption(
                            label = lang.nativeName,
                            selected = preferences.language == lang,
                            onClick = { onLanguageChange(lang) },
                            fontFamilyOverride = if (lang == AppLanguage.AR) ArefRuqaaFamily else CaveatFamily,
                            modifier = Modifier.weight(1f),
                            testTag = "language_option_${lang.code}"
                        )
                    }
                }
            }

            SettingsSection.NOTIFICATIONS -> {
                OpenToggleRow(
                    label = strings.notificationsLabel,
                    description = strings.notificationsDesc,
                    checked = preferences.notificationsEnabled,
                    onCheckedChange = onNotificationsToggle,
                    testTag = "toggle_notifications"
                )
                OpenHairlineDivider()
                OpenToggleRow(
                    label = strings.upcomingAlertsLabel,
                    description = strings.upcomingAlertsDesc,
                    checked = preferences.upcomingRemindersEnabled,
                    onCheckedChange = onUpcomingRemindersToggle,
                    testTag = "toggle_upcoming_reminders"
                )
            }

            SettingsSection.CONNECTION -> {
                OpenInfoRow(label = strings.connectionLabel, value = strings.connectionOfflineValue)
                OpenHairlineDivider()
                OpenInfoRow(label = strings.syncStatusLabel, value = strings.syncPendingValue)
            }
        }
    }
}

@Composable
private fun OpenHairlineDivider() {
    val palette = LocalFmPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(palette.divider.copy(alpha = 0.55f))
    )
}

@Composable
private fun OpenInfoRow(label: String, value: String) {
    val palette = LocalFmPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = palette.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = palette.accentLight
        )
    }
}

@Composable
private fun OpenThemeOptionRow(
    label: String,
    description: String,
    bgSwatch: Color,
    accentSwatch: Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalFmPalette.current
    val lineScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = FmMotion.NormalMs, easing = FmMotion.EaseOutElegant),
        label = "theme_underline_scale"
    )
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 6.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FmSpacing.Md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Dual interlocking circular preview (canvas background + metallic accent)
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(28.dp)
                    .drawBehind {
                        val r = size.height * 0.42f
                        val cy = size.height / 2f
                        val c1x = r + 1.dp.toPx()
                        val c2x = size.width - r - 1.dp.toPx()
                        drawCircle(color = bgSwatch, radius = r, center = Offset(c1x, cy))
                        drawCircle(
                            color = accentSwatch,
                            radius = r,
                            center = Offset(c1x, cy),
                            style = Stroke(width = 1.2.dp.toPx())
                        )
                        drawCircle(
                            color = palette.backgroundPrimary,
                            radius = r + 1.4.dp.toPx(),
                            center = Offset(c2x, cy)
                        )
                        drawCircle(color = accentSwatch, radius = r, center = Offset(c2x, cy))
                        drawCircle(
                            color = if (selected) brightCore else palette.divider,
                            radius = r,
                            center = Offset(c2x, cy),
                            style = Stroke(width = if (selected) 1.4.dp.toPx() else 0.9.dp.toPx())
                        )
                    }
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    color = if (selected) brightCore else palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Minimal orbital indicator dot
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .drawBehind {
                        val r = size.minDimension * 0.40f
                        if (selected) {
                            drawCircle(
                                color = brightCore.copy(alpha = 0.25f),
                                radius = size.minDimension * 0.56f
                            )
                            drawCircle(
                                color = palette.accentPrimary,
                                radius = r,
                                style = Stroke(width = 1.4.dp.toPx())
                            )
                            drawCircle(
                                color = brightCore,
                                radius = r * 0.48f
                            )
                        } else {
                            drawCircle(
                                color = palette.divider,
                                radius = r,
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                    }
            )
        }

        Spacer(Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth(0.55f)
                .height(1.6.dp)
                .align(Alignment.CenterHorizontally)
                .graphicsLayer {
                    scaleX = lineScale
                    alpha = lineScale
                }
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            brightCore,
                            palette.accentPrimary,
                            Color.Transparent
                        )
                    )
                )
        )
    }
}

@Composable
private fun OpenToggleRow(
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val palette = LocalFmPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onCheckedChange(!checked) }
            )
            .padding(vertical = 4.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = FmSpacing.Md)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accentPrimary,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.surfaceMuted,
                uncheckedBorderColor = palette.divider
            )
        )
    }
}

@Composable
private fun OpenUnderlinedOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fontFamilyOverride: androidx.compose.ui.text.font.FontFamily? = null,
    testTag: String
) {
    val palette = LocalFmPalette.current
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular
    val lineScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = FmMotion.NormalMs, easing = FmMotion.EaseOutElegant),
        label = "option_underline_scale"
    )

    Column(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = FmSpacing.Xs)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = fontFamilyOverride ?: MaterialTheme.typography.titleMedium.fontFamily,
                fontSize = 21.sp,
                fontWeight = FontWeight.Normal
            ),
            color = if (selected) brightCore else palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .height(2.dp)
                .graphicsLayer {
                    scaleX = lineScale
                    alpha = lineScale
                }
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            brightCore,
                            palette.accentPrimary,
                            Color.Transparent
                        )
                    )
                )
        )
    }
}
