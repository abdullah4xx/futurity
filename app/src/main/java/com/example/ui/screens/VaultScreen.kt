package com.example.ui.screens

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RadialGradient
import android.graphics.Shader
import android.media.MediaPlayer
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.audio.FoilScratchSoundPlayer
import com.example.core.localization.AppLanguage
import com.example.core.localization.AppStrings
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.core.util.DateUtils
import com.example.core.util.DeleteAuthHelper
import com.example.data.model.CapsuleMessage
import com.example.data.model.MessageType
import com.example.ui.components.FmAtmosphericBackdrop
import com.example.ui.components.FmShinyGoldBackIcon
import com.example.ui.components.FmShinyGoldVaultIcon
import com.example.ui.adaptive.FmTabletDestination
import com.example.ui.adaptive.FmTabletRail
import com.example.ui.adaptive.FmTabletRailWidth
import com.example.ui.components.VaultFeatureTourOverlay
import com.example.ui.components.VaultTourPreferences
import com.example.ui.components.VaultTourTargets
import com.example.ui.components.formatVoiceDuration
import com.example.ui.theme.ArefRuqaaFamily
import com.example.ui.theme.CaveatFamily
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmMotion
import com.example.ui.theme.IbmPlexArabicFamily
import com.example.ui.theme.InterFamily
import com.example.ui.theme.LocalFmPalette
import com.example.ui.theme.LocalUseSystemFont
import com.example.ui.theme.appDisplayFontFamily
import com.example.ui.theme.appSupportingFontFamily
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.media.MediaDataSource
import com.example.data.model.DeliveryStatus
import java.util.Random
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Hidden Sealed Vault screen:
 * - Every message whose deliveryAtMillis is still in the future stays COMPLETELY hidden.
 * - Shows a refined metallic sealed envelope card with a live ticking countdown timer.
 * - Once deliveryAtMillis arrives, the card unlocks and can be tapped to reveal text or play voice.
 */
@Composable
fun VaultScreen(
    messages: List<CapsuleMessage>,
    onBack: () -> Unit,
    onDeleteMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    archivedIds: Set<String> = emptySet(),
    onArchiveMessage: (String) -> Unit = {},
    openVoice: suspend (String) -> ByteArray? = { null },
    onRefreshVault: suspend () -> Unit = {},
    tablet: Boolean = false,
    onNavigateHome: () -> Unit = {},
    onNavigateSettings: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val palette = LocalFmPalette.current
    val isArabic = language == AppLanguage.AR
    val useSystemFont = LocalUseSystemFont.current
    val supportingFamily = appSupportingFontFamily(language, useSystemFont)

    val context = LocalContext.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showingArchived by rememberSaveable { mutableStateOf(false) }
    var sessionRevealedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingFallbackDeleteId by remember { mutableStateOf<String?>(null) }
    var pendingLegacyAuthId by remember { mutableStateOf<String?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var dissolvingIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var activePlayingId by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var voiceSource by remember { mutableStateOf<MemoryVoiceSource?>(null) }
    var playbackProgress by remember { mutableFloatStateOf(0f) }
    var playbackPositionMs by remember { mutableLongStateOf(0L) }
    var playbackDurationMs by remember { mutableLongStateOf(0L) }
    val voiceScope = rememberCoroutineScope()
    var voiceJob by remember { mutableStateOf<Job?>(null) }
    val scratchSoundPlayer = remember { FoilScratchSoundPlayer() }
    var rootOffset by remember { mutableStateOf(Offset.Zero) }
    var vaultTourTargets by remember { mutableStateOf(VaultTourTargets()) }
    var showVaultTour by remember { mutableStateOf(false) }
    var vaultTourStep by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        if (!VaultTourPreferences.hasSeen(context)) {
            delay(460L)
            if (!VaultTourPreferences.hasSeen(context)) {
                vaultTourStep = 0
                showVaultTour = true
            }
        }
    }

    LaunchedEffect(activePlayingId, mediaPlayer) {
        val currentId = activePlayingId ?: return@LaunchedEffect
        val player = mediaPlayer ?: return@LaunchedEffect
        while (activePlayingId == currentId && mediaPlayer === player) {
            runCatching {
                val dur = player.duration.toLong().coerceAtLeast(0L)
                val pos = player.currentPosition.toLong().coerceIn(0L, dur.coerceAtLeast(1L))
                if (dur > 0L) {
                    playbackDurationMs = dur
                    playbackPositionMs = pos
                    playbackProgress = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                }
            }
            delay(45L)
        }
    }

    fun releaseVoice() {
        mediaPlayer?.release()
        mediaPlayer = null
        voiceSource?.close()
        voiceSource = null
        activePlayingId = null
        playbackProgress = 0f
        playbackPositionMs = 0L
        playbackDurationMs = 0L
    }

    fun performDelete(idToDelete: String) {
        voiceJob?.cancel()
        if (activePlayingId == idToDelete) releaseVoice()
        // Trigger Telegram-style stardust dissolve before permanently removing the record
        dissolvingIds = dissolvingIds + idToDelete
    }

    fun finishDissolveDelete(idToDelete: String) {
        dissolvingIds = dissolvingIds - idToDelete
        onDeleteMessage(idToDelete)
    }

    val legacyCredentialLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val idToDelete = pendingLegacyAuthId
        pendingLegacyAuthId = null
        if (result.resultCode == Activity.RESULT_OK && idToDelete != null) {
            performDelete(idToDelete)
        } else {
            statusNotice = strings.vaultDeleteAuthFailed
        }
    }

    fun requestVerifiedDelete(idToDelete: String) {
        DeleteAuthHelper.authenticateForDelete(
            context = context,
            title = strings.vaultDeleteAuthTitle,
            subtitle = strings.vaultDeleteAuthSubtitle,
            onSuccess = {
                performDelete(idToDelete)
            },
            onCancelled = {
                statusNotice = strings.vaultDeleteAuthFailed
            },
            onRequestLegacyCredentialIntent = { intent ->
                pendingLegacyAuthId = idToDelete
                legacyCredentialLauncher.launch(intent)
            },
            onUnavailable = {
                pendingFallbackDeleteId = idToDelete
            }
        )
    }

    LaunchedEffect(statusNotice) {
        if (statusNotice != null) {
            delay(2_400L)
            statusNotice = null
        }
    }

    // Update every second so progress tracks exact elapsed duration and unlocks right on time
    var lastAutoRefreshAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        lastAutoRefreshAt = System.currentTimeMillis()
        onRefreshVault()
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            nowMillis = System.currentTimeMillis()
        }
    }
    val hasDuePendingUnlock = remember(messages, nowMillis) {
        messages.any { it.status != DeliveryStatus.DELIVERED && nowMillis >= it.deliveryAtMillis }
    }
    LaunchedEffect(hasDuePendingUnlock, nowMillis / 4_000L) {
        if (hasDuePendingUnlock && nowMillis - lastAutoRefreshAt >= 4_000L) {
            lastAutoRefreshAt = nowMillis
            onRefreshVault()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            voiceJob?.cancel()
            releaseVoice()
            scratchSoundPlayer.release()
        }
    }

    fun togglePlayVoice(msg: CapsuleMessage) {
        if (msg.status != DeliveryStatus.DELIVERED) return
        voiceJob?.cancel()
        val stop = activePlayingId == msg.id
        releaseVoice()
        if (stop) return
        voiceJob = voiceScope.launch {
            val bytes = openVoice(msg.id)
            if (bytes == null) {
                statusNotice = strings.vaultVoicePlayError
                return@launch
            }
            val source = MemoryVoiceSource(bytes)
            var player: MediaPlayer? = null
            try {
                val newPlayer = MediaPlayer().also { player = it }
                voiceSource = source
                mediaPlayer = newPlayer
                activePlayingId = msg.id
                newPlayer.setDataSource(source)
                newPlayer.setOnCompletionListener { if (mediaPlayer === it) releaseVoice() }
                newPlayer.setOnErrorListener { broken, _, _ ->
                    if (mediaPlayer === broken) releaseVoice()
                    statusNotice = strings.vaultVoicePlayError
                    true
                }
                newPlayer.setOnPreparedListener {
                    if (mediaPlayer === it) {
                        playbackDurationMs = it.duration.toLong().coerceAtLeast(0L)
                        playbackPositionMs = 0L
                        playbackProgress = 0f
                        it.start()
                    }
                }
                newPlayer.prepareAsync()
            } catch (_: Exception) {
                if (mediaPlayer === player) releaseVoice() else source.close()
                statusNotice = strings.vaultVoicePlayError
            }
        }
    }

    fun seekVoice(messageId: String, fraction: Float) {
        if (activePlayingId != messageId) return
        val player = mediaPlayer ?: return
        runCatching {
            val dur = player.duration.coerceAtLeast(0)
            if (dur > 0) {
                val clamped = fraction.coerceIn(0f, 1f)
                val targetMs = (dur * clamped).roundToInt()
                player.seekTo(targetMs)
                playbackDurationMs = dur.toLong()
                playbackPositionMs = targetMs.toLong()
                playbackProgress = clamped
            }
        }
    }

    BackHandler {
        if (showingArchived) {
            showingArchived = false
        } else {
            onBack()
        }
    }

    val sortedMessages = remember(messages) {
        messages.sortedBy { it.deliveryAtMillis }
    }
    val vaultMessages = remember(sortedMessages, archivedIds, sessionRevealedIds) {
        sortedMessages.filter { it.id !in archivedIds || it.id in sessionRevealedIds }
    }
    val archivedMessages = remember(sortedMessages, archivedIds) {
        sortedMessages
            .filter { it.id in archivedIds }
            .sortedByDescending { it.deliveryAtMillis }
    }
    val displayedMessages = if (showingArchived) archivedMessages else vaultMessages
    val lockedCount = remember(vaultMessages) {
        vaultMessages.count { it.status != DeliveryStatus.DELIVERED }
    }
    val archivedCount = archivedMessages.size

    FmAtmosphericBackdrop(strongLightBeam = false) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords -> rootOffset = coords.positionInRoot() }
        ) {
        if (tablet) {
            FmTabletRail(
                current = FmTabletDestination.VAULT,
                onSelect = { destination ->
                    when (destination) {
                        FmTabletDestination.WRITE -> onNavigateHome()
                        FmTabletDestination.SETTINGS -> onNavigateSettings()
                        FmTabletDestination.VAULT -> Unit
                    }
                },
                modifier = Modifier.align(Alignment.CenterStart)
            )
        }
        Box(
            modifier = modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("vault_screen")
        ) {
            if (tablet) {
                var selectedTabletId by rememberSaveable { mutableStateOf<String?>(null) }
                val selectedTabletMessage = displayedMessages.firstOrNull { it.id == selectedTabletId }
                    ?: displayedMessages.firstOrNull()
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = FmTabletRailWidth)
                        .testTag("vault_tablet_split")
                ) {
                    Column(
                        modifier = Modifier
                            .width(356.dp)
                            .fillMaxHeight()
                            .padding(start = 24.dp, top = 24.dp, bottom = 12.dp, end = 10.dp)
                    ) {
                        Text(
                            text = if (showingArchived) {
                                if (isArabic) "المؤرشف" else "Archived"
                            } else {
                                strings.vaultTitle
                            },
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = supportingFamily,
                                fontWeight = FontWeight.Normal
                            ),
                            color = palette.textPrimary,
                            modifier = Modifier.testTag("vault_tablet_title")
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (showingArchived) {
                                if (isArabic) "$archivedCount رسائل سبق فتحها" else "$archivedCount opened messages"
                            } else {
                                strings.vaultSubtitleCount(lockedCount)
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = supportingFamily),
                            color = palette.textSecondary.copy(alpha = 0.8f)
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TabletVaultFilterPill(
                                label = if (isArabic) "الخزنة" else "Vault",
                                selected = !showingArchived,
                                onClick = { showingArchived = false },
                                testTag = "vault_tablet_filter_vault"
                            )
                            TabletVaultFilterPill(
                                label = if (isArabic) "المؤرشف ($archivedCount)" else "Archived ($archivedCount)",
                                selected = showingArchived,
                                onClick = { showingArchived = true },
                                testTag = "vault_tablet_filter_archived"
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            palette.accentPrimary.copy(alpha = 0.45f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        Spacer(Modifier.height(12.dp))
                        if (displayedMessages.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (showingArchived) {
                                        if (isArabic) "الأرشيف فارغ" else "Archive is empty"
                                    } else {
                                        strings.vaultEmptyTitle
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = supportingFamily),
                                    color = palette.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(displayedMessages, key = { _, item -> item.id }) { _, msg ->
                                    TabletVaultRow(
                                        message = msg,
                                        isLocked = msg.status != DeliveryStatus.DELIVERED,
                                        selected = msg.id == selectedTabletMessage?.id,
                                        isArabic = isArabic,
                                        supportingFamily = supportingFamily,
                                        onClick = { selectedTabletId = msg.id }
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .padding(vertical = 24.dp)
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        palette.accentPrimary.copy(alpha = 0.30f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 28.dp, vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val detail = selectedTabletMessage
                        if (detail == null) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                FmShinyGoldVaultIcon(iconSize = 42.dp, contentDescription = null)
                                Text(
                                    text = if (isArabic) "اختر كبسولة من القائمة لتفتحها هنا" else "Pick a capsule on the left to open it here",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = supportingFamily),
                                    color = palette.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 540.dp)
                                    .fillMaxWidth()
                            ) {
                                TelegramDissolveContainer(
                                    seed = detail.id.hashCode(),
                                    isDissolving = detail.id in dissolvingIds,
                                    onDissolveFinished = { finishDissolveDelete(detail.id) }
                                ) {
                                    SealedEnvelopeCard(
                                        message = detail,
                                        isLocked = detail.status != DeliveryStatus.DELIVERED,
                                        isArchivedView = showingArchived,
                                        nowMillis = nowMillis,
                                        isArabic = isArabic,
                                        strings = strings,
                                        isPlaying = activePlayingId == detail.id,
                                        playbackProgress = if (activePlayingId == detail.id) playbackProgress else 0f,
                                        playbackPositionMs = if (activePlayingId == detail.id) playbackPositionMs else 0L,
                                        playbackDurationMs = if (activePlayingId == detail.id) playbackDurationMs else 0L,
                                        rootOffset = rootOffset,
                                        onRevealed = {
                                            scratchSoundPlayer.playRevealPeel()
                                            sessionRevealedIds = sessionRevealedIds + detail.id
                                            onArchiveMessage(detail.id)
                                        },
                                        onScratchTap = { scratchSoundPlayer.playTapNick() },
                                        onScratchMotion = { dpPerSec -> scratchSoundPlayer.updateScratchVelocity(dpPerSec) },
                                        onScratchStop = { scratchSoundPlayer.pause() },
                                        onTogglePlayVoice = { togglePlayVoice(detail) },
                                        onSeekVoice = { frac -> seekVoice(detail.id, frac) },
                                        onQuickDeleteTap = { statusNotice = strings.vaultHoldToDeleteHint },
                                        onRequestVerifiedDelete = { requestVerifiedDelete(detail.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                // Header row aligned with SettingsScreen style + Archived pill button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val backInteraction = remember { MutableInteractionSource() }
                    val backPressed by backInteraction.collectIsPressedAsState()
                    IconButton(
                        onClick = {
                            if (showingArchived) showingArchived = false else onBack()
                        },
                        interactionSource = backInteraction,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("vault_back_button")
                    ) {
                        FmShinyGoldBackIcon(
                            iconSize = 21.dp,
                            pressed = backPressed,
                            contentDescription = strings.back
                        )
                    }

                    Spacer(Modifier.width(6.dp))

                    Text(
                        text = if (showingArchived) {
                            if (isArabic) "المؤرشف" else "Archived"
                        } else {
                            strings.vaultTitle
                        },
                        color = Color.White,
                        style = TextStyle(
                            fontFamily = appDisplayFontFamily(language, useSystemFont),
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
                            .weight(1f)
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
                    )

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .onGloballyPositioned { coords ->
                                val r = coords.boundsInRoot().translate(-rootOffset)
                                if (r != vaultTourTargets.archivedButton) {
                                    vaultTourTargets = vaultTourTargets.copy(archivedButton = r)
                                }
                            }
                            .clip(RoundedCornerShape(999.dp))
                            .then(
                                if (showingArchived) {
                                    Modifier
                                        .background(palette.accentContainer)
                                        .border(
                                            width = 1.dp,
                                            color = palette.accentPrimary,
                                            shape = RoundedCornerShape(999.dp)
                                        )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable {
                                sessionRevealedIds = emptySet()
                                showingArchived = !showingArchived
                            }
                            .testTag("vault_archived_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_vault_archived),
                            contentDescription = if (isArabic) "المؤرشف" else "Archived",
                            contentScale = ContentScale.Fit,
                            colorFilter = ColorFilter.tint(
                                if (showingArchived) palette.accentLight else palette.accentPrimary
                            ),
                            modifier = Modifier.size(21.dp)
                        )
                        if (archivedCount > 0) {
                            Text(
                                text = archivedCount.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = supportingFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.onAccent,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 5.dp, end = 4.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(palette.accentPrimary)
                                    .padding(horizontal = 5.dp, vertical = 0.5.dp)
                            )
                        }
                    }
                }

                // Subtle count subtitle
                Text(
                    text = if (showingArchived) {
                        if (isArabic) {
                            if (archivedCount == 0) "لا توجد رسائل مقروءة في الأرشيف"
                            else "$archivedCount رسائل سبق فتحها"
                        } else {
                            if (archivedCount == 0) "No viewed messages archived yet"
                            else "$archivedCount opened messages"
                        }
                    } else {
                        strings.vaultSubtitleCount(lockedCount)
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = supportingFamily,
                        fontSize = 13.sp,
                        letterSpacing = if (isArabic) 0.sp else 0.3.sp
                    ),
                    color = palette.textSecondary.copy(alpha = 0.78f),
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp)
                )

                if (displayedMessages.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FmShinyGoldVaultIcon(
                                iconSize = 46.dp,
                                contentDescription = null
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (showingArchived) {
                                    if (isArabic) "الأرشيف فارغ" else "Archive is empty"
                                } else {
                                    strings.vaultEmptyTitle
                                },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = supportingFamily,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = palette.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = if (showingArchived) {
                                    if (isArabic) {
                                        "عندما يحين موعد أي رسالة وتخربش غلافها وتقرأها ستنتقل هنا تلقائياً."
                                    } else {
                                        "Messages you scratch and read in the vault will move here automatically."
                                    }
                                } else {
                                    strings.vaultEmptyBody
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = supportingFamily,
                                    fontSize = 13.5.sp,
                                    lineHeight = 20.sp
                                ),
                                color = palette.textSecondary.copy(alpha = 0.76f),
                                textAlign = TextAlign.Center
                            )
                            if (!showingArchived && archivedCount > 0) {
                                Spacer(Modifier.height(6.dp))
                                TextButton(
                                    onClick = { showingArchived = true },
                                    modifier = Modifier.testTag("vault_empty_open_archived")
                                ) {
                                    Text(
                                        text = if (isArabic) "عرض المؤرشف ($archivedCount)" else "View Archived ($archivedCount)",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = supportingFamily),
                                        color = palette.accentLight
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(displayedMessages, key = { _, item -> item.id }) { idx, msg ->
                            val isLocked = msg.status != DeliveryStatus.DELIVERED
                            val isDissolving = msg.id in dissolvingIds
                            Box(
                                modifier = if (idx == 0) {
                                    Modifier.onGloballyPositioned { coords ->
                                        val r = coords.boundsInRoot().translate(-rootOffset)
                                        if (r != vaultTourTargets.firstCard) {
                                            vaultTourTargets = vaultTourTargets.copy(firstCard = r)
                                        }
                                    }
                                } else {
                                    Modifier
                                }
                            ) {
                            TelegramDissolveContainer(
                                seed = msg.id.hashCode(),
                                isDissolving = isDissolving,
                                onDissolveFinished = { finishDissolveDelete(msg.id) }
                            ) {
                                SealedEnvelopeCard(
                                    message = msg,
                                    isLocked = isLocked,
                                    isArchivedView = showingArchived,
                                    nowMillis = nowMillis,
                                    isArabic = isArabic,
                                    strings = strings,
                                    isPlaying = activePlayingId == msg.id,
                                    playbackProgress = if (activePlayingId == msg.id) playbackProgress else 0f,
                                    playbackPositionMs = if (activePlayingId == msg.id) playbackPositionMs else 0L,
                                    playbackDurationMs = if (activePlayingId == msg.id) playbackDurationMs else 0L,
                                    rootOffset = rootOffset,
                                    onRevealed = {
                                        scratchSoundPlayer.playRevealPeel()
                                        sessionRevealedIds = sessionRevealedIds + msg.id
                                        onArchiveMessage(msg.id)
                                    },
                                    onScratchTap = {
                                        scratchSoundPlayer.playTapNick()
                                    },
                                    onScratchMotion = { dpPerSec ->
                                        scratchSoundPlayer.updateScratchVelocity(dpPerSec)
                                    },
                                    onScratchStop = {
                                        scratchSoundPlayer.pause()
                                    },
                                    onTogglePlayVoice = { if (!isDissolving) togglePlayVoice(msg) },
                                    onSeekVoice = { frac -> if (!isDissolving) seekVoice(msg.id, frac) },
                                    onQuickDeleteTap = { if (!isDissolving) statusNotice = strings.vaultHoldToDeleteHint },
                                    onRequestVerifiedDelete = { if (!isDissolving) requestVerifiedDelete(msg.id) }
                                )
                            }
                            }
                        }
                    }
                }
            }
            }

            // Subtle floating hint for quick tap or cancelled verification
            AnimatedVisibility(
                visible = statusNotice != null,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(260)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 26.dp, start = 24.dp, end = 24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.surfaceElevated.copy(alpha = 0.96f))
                        .border(
                            width = 1.dp,
                            color = palette.error.copy(alpha = 0.42f),
                            shape = RoundedCornerShape(999.dp)
                        )
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                        .testTag("vault_status_notice")
                ) {
                    Text(
                        text = statusNotice.orEmpty(),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = supportingFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        VaultFeatureTourOverlay(
            visible = showVaultTour,
            currentStep = vaultTourStep,
            targets = vaultTourTargets,
            onStepChange = { vaultTourStep = it },
            onFinish = {
                VaultTourPreferences.markSeen(context)
                showVaultTour = false
            }
        )
        }
    }

    // Fallback confirmation only when device has no fingerprint or screen lock configured
    pendingFallbackDeleteId?.let { idToDelete ->
        AlertDialog(
            onDismissRequest = { pendingFallbackDeleteId = null },
            containerColor = palette.surfaceElevated,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = {
                Text(
                    text = strings.vaultDeleteTitle,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = strings.vaultDeleteAuthUnavailableBody,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = supportingFamily
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        performDelete(idToDelete)
                        pendingFallbackDeleteId = null
                    }
                ) {
                    Text(strings.vaultConfirmDeleteAction, color = palette.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingFallbackDeleteId = null }) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        )
    }
}

private data class DissolveParticle(
    val normX: Float,
    val normY: Float,
    val driftX: Float,
    val driftY: Float,
    val radiusDp: Float,
    val colorMix: Float,
    val phase: Float
)

/**
 * Telegram-style stardust disintegration wrapper:
 * - Sweeps a smooth wipe across the card starting from the trash side.
 * - Releases 160 shimmering golden & crimson dust sparkles drifting gently upward.
 * - Smoothly collapses the row height so lower cards glide upward into place.
 */
@Composable
private fun TelegramDissolveContainer(
    seed: Int,
    isDissolving: Boolean,
    onDissolveFinished: () -> Unit,
    content: @Composable () -> Unit
) {
    val palette = LocalFmPalette.current
    val reducedMotion = LocalReducedMotion.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val dissolveAnim = remember(seed) { Animatable(0f) }
    var lastCardHeightPx by remember { mutableStateOf(0f) }

    val particles = remember(seed, isRtl) {
        val rng = Random(seed.toLong())
        val dirSign = if (isRtl) -1f else 1f
        List(420) {
            val isMicro = rng.nextFloat() < 0.58f
            DissolveParticle(
                normX = rng.nextFloat(),
                normY = rng.nextFloat(),
                driftX = dirSign * (10f + rng.nextFloat() * 58f),
                driftY = -(12f + rng.nextFloat() * 56f),
                radiusDp = if (isMicro) 0.65f + rng.nextFloat() * 0.85f else 1.25f + rng.nextFloat() * 1.15f,
                colorMix = rng.nextFloat(),
                phase = rng.nextFloat() * (2f * PI).toFloat()
            )
        }
    }

    LaunchedEffect(isDissolving) {
        if (isDissolving) {
            dissolveAnim.snapTo(0f)
            dissolveAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = if (reducedMotion) 180 else 1550,
                    easing = LinearEasing
                )
            )
            onDissolveFinished()
        }
    }

    val t = dissolveAnim.value
    val wipeT = (t * 1.16f).coerceIn(0f, 1.16f)
    val collapseRaw = ((t - 0.68f) / 0.32f).coerceIn(0f, 1f)
    val collapse = FastOutSlowInEasing.transform(collapseRaw)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                if (!isDissolving) {
                    lastCardHeightPx = placeable.height.toFloat()
                }
                val h = if (isDissolving) {
                    (placeable.height * (1f - collapse)).roundToInt().coerceAtLeast(0)
                } else {
                    placeable.height
                }
                layout(placeable.width, h) {
                    placeable.placeRelative(0, 0)
                }
            }
            .graphicsLayer { clip = false }
    ) {
        // Card body wiped progressively away from the trash side
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    if (isDissolving) {
                        val s = 1f - 0.04f * t
                        scaleX = s
                        scaleY = s
                        alpha = if (reducedMotion) (1f - t).coerceIn(0f, 1f) else (1f - t * 0.32f).coerceIn(0f, 1f)
                    }
                }
                .drawWithContent {
                    if (!isDissolving || reducedMotion) {
                        drawContent()
                    } else {
                        val cutFrac = wipeT.coerceIn(0f, 1f)
                        if (isRtl) {
                            clipRect(left = size.width * cutFrac, right = size.width) {
                                this@drawWithContent.drawContent()
                            }
                        } else {
                            clipRect(left = 0f, right = size.width * (1f - cutFrac)) {
                                this@drawWithContent.drawContent()
                            }
                        }
                    }
                }
        ) {
            content()
        }

        // Dense drifting golden & crimson stardust plume peeling straight off the wipe edge
        if (isDissolving && !reducedMotion && t > 0.01f) {
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { clip = false }
            ) {
                val w = size.width
                val h = if (lastCardHeightPx > 0f) lastCardHeightPx else size.height
                if (w <= 0f || h <= 0f) return@Canvas

                particles.forEach { p ->
                    val distFromTrash = if (isRtl) p.normX else (1f - p.normX)
                    val localLife = (wipeT - distFromTrash) / 0.78f
                    if (localLife <= 0f || localLife >= 1f) return@forEach

                    val eased = 1f - (1f - localLife) * (1f - localLife)
                    val sway = sin(localLife * 5.2f + p.phase) * 6.dp.toPx()
                    val px = p.normX * w + p.driftX.dp.toPx() * eased + sway
                    val py = p.normY * h + p.driftY.dp.toPx() * eased

                    val twinkle = 0.68f + 0.32f * sin(localLife * 10f + p.phase)
                    val pAlpha = ((1f - localLife) * twinkle).coerceIn(0f, 1f)
                    val r = (p.radiusDp.dp.toPx() * (1f - localLife * 0.48f)).coerceAtLeast(0.5.dp.toPx())

                    val color = when {
                        p.colorMix < 0.44f -> palette.accentLight
                        p.colorMix < 0.78f -> palette.accentPrimary
                        else -> palette.error
                    }

                    if (p.radiusDp > 1.35f) {
                        drawCircle(
                            color = color.copy(alpha = pAlpha * 0.24f),
                            radius = r * 2.0f,
                            center = Offset(px, py)
                        )
                    }
                    drawCircle(
                        color = color.copy(alpha = pAlpha),
                        radius = r,
                        center = Offset(px, py)
                    )
                }
            }
        }
    }
}

@Composable
private fun SealedEnvelopeCard(
    message: CapsuleMessage,
    isLocked: Boolean,
    isArchivedView: Boolean,
    nowMillis: Long,
    isArabic: Boolean,
    strings: AppStrings,
    isPlaying: Boolean,
    playbackProgress: Float = 0f,
    playbackPositionMs: Long = 0L,
    playbackDurationMs: Long = 0L,
    rootOffset: Offset,
    onRevealed: () -> Unit,
    onScratchTap: () -> Unit = {},
    onScratchMotion: (Float) -> Unit = {},
    onScratchStop: () -> Unit = {},
    onTogglePlayVoice: () -> Unit,
    onSeekVoice: (Float) -> Unit = {},
    onQuickDeleteTap: () -> Unit,
    onRequestVerifiedDelete: () -> Unit
) {
    val palette = LocalFmPalette.current
    val language = LocalAppLanguage.current
    val useSystemFont = LocalUseSystemFont.current
    val supportingFamily = appSupportingFontFamily(language, useSystemFont)
    val reducedMotion = LocalReducedMotion.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var foilRevealed by rememberSaveable(message.id, isLocked, isArchivedView) {
        mutableStateOf(isArchivedView)
    }

    val holdDeleteProgress = remember(message.id) { Animatable(0f) }
    val danger = holdDeleteProgress.value

    // Shared calm continuous wave phase so gold resting wave and red delete curve stay seamlessly synced
    val wavePhaseState = if (!reducedMotion) {
        rememberInfiniteTransition(label = "card_wave_phase_${message.id}").animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "shared_wave_phase"
        )
    } else {
        null
    }
    val wavePhase = wavePhaseState?.value ?: 0f

    // Exact measured coordinates relative to the card's outer Box for pixel-perfect curving into the trash icon
    var cardRootPos by remember { mutableStateOf(Offset.Zero) }
    var cardSize by remember { mutableStateOf(Size.Zero) }
    var trashCenterInCard by remember { mutableStateOf(Offset.Zero) }
    var barLeftInCard by remember { mutableStateOf(0f) }
    var barRightInCard by remember { mutableStateOf(0f) }
    var barMidYInCard by remember { mutableStateOf(0f) }
    var headerBottomInCard by remember { mutableStateOf(0f) }

    val progress = remember(nowMillis, message.createdAtMillis, message.deliveryAtMillis) {
        if (nowMillis >= message.deliveryAtMillis || message.deliveryAtMillis <= message.createdAtMillis) {
            1f
        } else {
            val totalSpan = (message.deliveryAtMillis - message.createdAtMillis).toDouble()
            val elapsed = (nowMillis - message.createdAtMillis).coerceAtLeast(0L).toDouble()
            (elapsed / totalSpan).coerceIn(0.0, 1.0).toFloat()
        }
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 900, easing = LinearEasing),
        label = "card_real_progress"
    )

    val baseBorderColor = if (isLocked) {
        palette.accentBorder.copy(alpha = 0.42f)
    } else {
        palette.accentPrimary.copy(alpha = 0.55f)
    }
    val borderColor = lerp(baseBorderColor, palette.error.copy(alpha = 0.92f), danger)

    val dropT = ((danger - 0.84f) / 0.16f).coerceIn(0f, 1f)

    @Composable
    fun DeleteCornerButton(modifier: Modifier = Modifier) {
        Box(
            modifier = modifier
                .size(48.dp)
                .onGloballyPositioned { coords ->
                    val pos = coords.boundsInRoot().translate(-rootOffset).let { Offset(it.left, it.top) } - cardRootPos
                    trashCenterInCard = Offset(
                        x = pos.x + coords.size.width / 2f,
                        y = pos.y + coords.size.height / 2f
                    )
                }
                .clip(RoundedCornerShape(999.dp))
                .background(palette.error.copy(alpha = 0.16f * danger))
                .pointerInput(message.id) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        var completed = false
                        val fillJob: Job = scope.launch {
                            holdDeleteProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(
                                    durationMillis = 1800,
                                    easing = LinearEasing
                                )
                            )
                            completed = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onRequestVerifiedDelete()
                            delay(260L)
                            holdDeleteProgress.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(durationMillis = 300)
                            )
                        }

                        waitForUpOrCancellation()
                        if (!completed) {
                            fillJob.cancel()
                            val wasQuickTap = holdDeleteProgress.value < 0.22f
                            if (wasQuickTap) {
                                onQuickDeleteTap()
                            }
                            scope.launch {
                                holdDeleteProgress.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(durationMillis = 260)
                                )
                            }
                        }
                    }
                }
                .testTag("vault_delete_button_${message.id}"),
            contentAlignment = Alignment.Center
        ) {
            val trashTint = lerp(palette.textMuted.copy(alpha = 0.72f), palette.error, danger)
            val trashCatchPulse = sin(dropT * PI).toFloat()
            val trashScale = 1f + 0.16f * danger + 0.18f * trashCatchPulse
            Image(
                painter = painterResource(id = R.drawable.ic_vault_trash),
                contentDescription = "${strings.delete} — ${strings.vaultHoldToDeleteHint}",
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(trashTint),
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer {
                        scaleX = trashScale
                        scaleY = trashScale
                    }
            )
        }
    }

    val cardBody: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coords ->
                    cardRootPos = coords.boundsInRoot().translate(-rootOffset).let { Offset(it.left, it.top) }
                    cardSize = Size(coords.size.width.toFloat(), coords.size.height.toFloat())
                }
                .clip(RoundedCornerShape(18.dp))
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            palette.surfaceElevated.copy(alpha = if (isLocked) 0.86f else 0.96f),
                            palette.surfacePrimary.copy(alpha = 0.94f)
                        )
                    )
                )
                .background(palette.error.copy(alpha = 0.08f * danger))
                .border(
                    width = if (isLocked) 1.dp + (0.3f * danger).dp else 1.1.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(18.dp)
                )
                .testTag("vault_card_${message.id}")
        ) {
            if (isLocked) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 15.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coords ->
                                val localTop = coords.boundsInRoot().translate(-rootOffset).top - cardRootPos.y
                                headerBottomInCard = localTop + coords.size.height.toFloat()
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 6.dp)
                        ) {
                            if (message.type == MessageType.VOICE) {
                                SealedGoldenWaveformPlaceholder(
                                    seed = message.id.hashCode(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(22.dp)
                                        .testTag("vault_voice_wave_${message.id}")
                                )
                            } else {
                                CrispGoldenRedactedLines(
                                    seed = message.id.hashCode(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("vault_blurred_text_${message.id}")
                                )
                            }
                        }
                        DeleteCornerButton()
                    }

                    Spacer(Modifier.height(6.dp))

                    // Google M3 Expressive wavy progress track — stays wavy in both normal and delete states
                    WavyEnvelopeProgressBar(
                        progress = animatedProgress,
                        wavePhase = wavePhase,
                        hideLeadingIcon = danger > 0.005f,
                        dangerProgress = danger,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                            .onGloballyPositioned { coords ->
                                val pos = coords.boundsInRoot().translate(-rootOffset).let { Offset(it.left, it.top) } - cardRootPos
                                barLeftInCard = pos.x
                                barRightInCard = pos.x + coords.size.width.toFloat()
                                barMidYInCard = pos.y + coords.size.height / 2f
                            }
                            .testTag("vault_wavy_progress_${message.id}")
                    )

                    Spacer(Modifier.height(5.dp))

                    // Clean dates only — sent date & opening date
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.vaultSentOnLabel(DateUtils.formatDate(message.createdAtMillis, strings)),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = supportingFamily,
                                fontSize = 11.sp
                            ),
                            color = palette.textSecondary.copy(alpha = 0.72f)
                        )
                        Text(
                            text = strings.vaultOpensOnLabel(
                                "${DateUtils.formatDate(message.deliveryAtMillis, strings)} • ${DateUtils.formatTime(message.deliveryAtMillis)}"
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = supportingFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = palette.accentLight
                        )
                    }
                }
            } else {
                // Delivered / Archived view: clean message ONLY, zero header text clutter
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 108.dp)
                        .padding(
                            start = 18.dp,
                            end = if (isArchivedView) 50.dp else 18.dp,
                            top = 18.dp,
                            bottom = 18.dp
                        ),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (message.type == MessageType.VOICE) {
                        VaultWaveformVoicePlayer(
                            seed = message.id.hashCode(),
                            isPlaying = isPlaying,
                            progress = playbackProgress,
                            positionMs = playbackPositionMs,
                            durationMs = playbackDurationMs,
                            enabled = foilRevealed || isArchivedView,
                            playLabel = strings.voicePlay,
                            pauseLabel = strings.voicePause,
                            onTogglePlay = onTogglePlayVoice,
                            onSeek = onSeekVoice,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vault_voice_play_${message.id}")
                        )
                    } else {
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = appDisplayFontFamily(language, useSystemFont),
                                fontSize = if (isArabic) 20.sp else 22.sp,
                                lineHeight = if (isArabic) 32.sp else 28.sp
                            ),
                            color = palette.textPrimary,
                            modifier = Modifier.testTag("vault_revealed_text_${message.id}")
                        )
                    }
                }

                if (isArchivedView) {
                    DeleteCornerButton(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                    )
                }
            }

            // Full-card overlay rendering the wavy red track bending smoothly up into the trash icon
            // and carrying the dart icon right inside the trash bin.
            if (danger > 0.005f && cardSize.width > 0f && trashCenterInCard != Offset.Zero) {
                val hPadPx = with(density) { 15.dp.toPx() }
                val effectiveLeft = if (isLocked && barRightInCard > barLeftInCard) barLeftInCard else hPadPx
                val effectiveRight = if (isLocked && barRightInCard > barLeftInCard) barRightInCard else (cardSize.width - hPadPx)
                val effectiveMidY = if (isLocked && barMidYInCard > 0f) {
                    barMidYInCard
                } else {
                    (trashCenterInCard.y + with(density) { 12.dp.toPx() })
                        .coerceAtMost(cardSize.height - with(density) { 10.dp.toPx() })
                }

                DeleteCurveIntoTrashOverlay(
                    dangerProgress = danger,
                    realProgress = if (isLocked) animatedProgress else 0f,
                    wavePhase = wavePhase,
                    isRtl = isRtl,
                    barLeft = effectiveLeft,
                    barRight = effectiveRight,
                    barMidY = effectiveMidY,
                    trashCenter = trashCenterInCard,
                    modifier = Modifier.matchParentSize()
                )
            }
        }
    }

    if (!isLocked && !isArchivedView) {
        GoldFoilScratchBox(
            messageId = message.id,
            resetKey = 0,
            revealed = foilRevealed,
            isArabic = isArabic,
            cornerRadius = 18.dp,
            onRevealed = {
                foilRevealed = true
                onRevealed()
            },
            onScratchTap = onScratchTap,
            onScratchMotion = onScratchMotion,
            onScratchStop = onScratchStop
        ) {
            cardBody()
        }
    } else {
        cardBody()
    }
}

/**
 * Overlay rendered while the user holds down the delete button:
 * 1. Keeps the exact sinusoidal wavy bar shape and sweeps vivid crimson red across it.
 * 2. Smoothly curves the wavy red path upward via a quadratic bezier right into the trash icon center.
 * 3. Carries the dart icon (`ic_settings_back`) along the curve tangent and shrinks it into the bin.
 */
@Composable
private fun DeleteCurveIntoTrashOverlay(
    dangerProgress: Float,
    realProgress: Float,
    wavePhase: Float,
    isRtl: Boolean,
    barLeft: Float,
    barRight: Float,
    barMidY: Float,
    trashCenter: Offset,
    modifier: Modifier = Modifier
) {
    val palette = LocalFmPalette.current
    val density = LocalDensity.current
    val danger = dangerProgress.coerceIn(0f, 1f)

    val strokePx = with(density) { 2.8.dp.toPx() }
    val glowPx = with(density) { 6.8.dp.toPx() }
    val ampPx = with(density) { 2.4.dp.toPx() }
    val wavelengthPx = with(density) { 26.dp.toPx() }
    val badgeSize = 20.dp
    val badgeSizePx = with(density) { badgeSize.toPx() }
    val bendRadiusPx = with(density) { 34.dp.toPx() }

    val startX = if (isRtl) barRight - strokePx else barLeft + strokePx
    val bendStartX = if (isRtl) {
        (trashCenter.x + bendRadiusPx).coerceAtMost(startX - with(density) { 12.dp.toPx() })
    } else {
        (trashCenter.x - bendRadiusPx).coerceAtLeast(startX + with(density) { 12.dp.toPx() })
    }

    val p0 = Offset(bendStartX, barMidY)
    val p1 = Offset(trashCenter.x, barMidY)
    val p2 = Offset(trashCenter.x, trashCenter.y)

    val trackT = (danger / 0.56f).coerceIn(0f, 1f)
    val arcT = ((danger - 0.56f) / 0.30f).coerceIn(0f, 1f)
    val dropT = ((danger - 0.84f) / 0.16f).coerceIn(0f, 1f)

    val waveHeadX = startX + (bendStartX - startX) * trackT
    val usableSpanPx = ((barRight - barLeft) - badgeSizePx).coerceAtLeast(1f)
    val realIconCenterX = if (isRtl) {
        barRight - badgeSizePx / 2f - usableSpanPx * realProgress
    } else {
        barLeft + badgeSizePx / 2f + usableSpanPx * realProgress
    }

    val hasPassedRealIcon = if (isRtl) waveHeadX <= realIconCenterX else waveHeadX >= realIconCenterX

    // Compute exact flying dart position & tangent angle in degrees
    val dartPos: Offset
    val dartAngleDeg: Float
    if (arcT > 0f) {
        val u = arcT
        val inv = 1f - u
        val bx = inv * inv * p0.x + 2f * inv * u * p1.x + u * u * p2.x
        val by = inv * inv * p0.y + 2f * inv * u * p1.y + u * u * p2.y
        val dx = 2f * inv * (p1.x - p0.x) + 2f * u * (p2.x - p1.x)
        val dy = 2f * inv * (p1.y - p0.y) + 2f * u * (p2.y - p1.y)
        dartPos = Offset(bx, by)
        dartAngleDeg = (atan2(dy.toDouble(), dx.toDouble()) * (180.0 / PI)).toFloat()
    } else {
        val activeX = if (hasPassedRealIcon) waveHeadX else realIconCenterX
        val dist = kotlin.math.abs(activeX - startX)
        val waveY = if (hasPassedRealIcon) {
            barMidY + ampPx * sin((dist / wavelengthPx) * (2f * PI).toFloat() - wavePhase)
        } else {
            barMidY
        }
        dartPos = Offset(activeX, waveY)
        dartAngleDeg = if (isRtl) 180f else 0f
    }

    val dartScale = (1f - 0.82f * dropT).coerceIn(0.18f, 1f)
    val dartAlpha = (1f - dropT).coerceIn(0f, 1f)

    Box(modifier = modifier, contentAlignment = AbsoluteAlignment.TopLeft) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val path = Path()
            val stepPx = 2.dp.toPx()
            val horizSpan = kotlin.math.abs(waveHeadX - startX)
            val horizSteps = (horizSpan / stepPx).toInt().coerceAtLeast(1)

            // 1. Wavy horizontal red segment preserving the exact Google M3 sinusoidal silhouette
            for (i in 0..horizSteps) {
                val t = i.toFloat() / horizSteps.toFloat()
                val x = startX + (waveHeadX - startX) * t
                val dist = kotlin.math.abs(x - startX)
                val y = barMidY + ampPx * sin((dist / wavelengthPx) * (2f * PI).toFloat() - wavePhase)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }

            // 2. Smooth curved wavy arc bending upward straight into the trash bin center
            if (arcT > 0f) {
                val baseDist = kotlin.math.abs(bendStartX - startX)
                val arcSteps = (26f * arcT).toInt().coerceAtLeast(4)
                var accumDist = baseDist
                var prevPt = p0
                for (i in 1..arcSteps) {
                    val u = (i.toFloat() / arcSteps.toFloat()) * arcT
                    val inv = 1f - u
                    val bx = inv * inv * p0.x + 2f * inv * u * p1.x + u * u * p2.x
                    val by = inv * inv * p0.y + 2f * inv * u * p1.y + u * u * p2.y
                    val pt = Offset(bx, by)
                    val segDx = pt.x - prevPt.x
                    val segDy = pt.y - prevPt.y
                    accumDist += sqrt(segDx * segDx + segDy * segDy)
                    prevPt = pt

                    // Tangent & perpendicular normal so the wave continues smoothly around the bend
                    val tx = 2f * inv * (p1.x - p0.x) + 2f * u * (p2.x - p1.x)
                    val ty = 2f * inv * (p1.y - p0.y) + 2f * u * (p2.y - p1.y)
                    val tLen = sqrt(tx * tx + ty * ty).coerceAtLeast(0.001f)
                    val nx = -ty / tLen
                    val ny = tx / tLen
                    val envFade = (1f - u * 0.80f).coerceIn(0.18f, 1f)
                    val offsetMag = ampPx * envFade * sin((accumDist / wavelengthPx) * (2f * PI).toFloat() - wavePhase)

                    path.lineTo(bx + nx * offsetMag, by + ny * offsetMag)
                }
            }

            drawPath(
                path = path,
                color = palette.error.copy(alpha = 0.24f),
                style = Stroke(width = glowPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                color = palette.error,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Flying dart icon riding the wave tip, rotating upward along the curve, and dropping inside the bin
        Box(
            modifier = Modifier
                .absoluteOffset {
                    IntOffset(
                        x = (dartPos.x - badgeSizePx / 2f).roundToInt(),
                        y = (dartPos.y - badgeSizePx / 2f).roundToInt()
                    )
                }
                .size(badgeSize)
                .graphicsLayer {
                    rotationZ = dartAngleDeg
                    scaleX = dartScale
                    scaleY = dartScale
                    alpha = dartAlpha
                },
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_settings_back),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(lerp(palette.accentLight, palette.error, (danger * 1.4f).coerceIn(0f, 1f))),
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

/**
 * Google Material 3 Expressive wavy linear progress bar with the user's dart icon
 * riding at the real elapsed edge of the wave (supports both LTR and RTL seamlessly).
 * Keeps the delicate wavy silhouette visible along the entire bar even at 0%.
 */
@Composable
private fun WavyEnvelopeProgressBar(
    progress: Float,
    wavePhase: Float,
    hideLeadingIcon: Boolean = false,
    dangerProgress: Float = 0f,
    modifier: Modifier = Modifier
) {
    val palette = LocalFmPalette.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val realProgress = progress.coerceIn(0f, 1f)
    val danger = dangerProgress.coerceIn(0f, 1f)
    val badgeSize = 20.dp

    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val totalWidthPx = with(density) { maxWidth.toPx() }
        val badgeSizePx = with(density) { badgeSize.toPx() }
        val usableSpanPx = (totalWidthPx - badgeSizePx).coerceAtLeast(1f)
        val iconStartPx = usableSpanPx * realProgress

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val midY = size.height / 2f
            val strokePx = 2.6.dp.toPx()
            val ampPx = 2.4.dp.toPx()
            val wavelengthPx = 26.dp.toPx()
            val gapPx = 6.dp.toPx()
            val step = 2.dp.toPx()

            val tipX = if (isRtl) {
                w - badgeSizePx / 2f - iconStartPx
            } else {
                badgeSizePx / 2f + iconStartPx
            }
            val waveOriginX = if (isRtl) w - strokePx else strokePx

            // Fade out the resting bar cleanly before the red delete wave bends upward so no thread lingers underneath
            val remFade = (1f - (danger / 0.36f)).coerceIn(0f, 1f)
            val activeFade = (1f - (danger / 0.50f)).coerceIn(0f, 1f)

            // 1. Subtle wavy remaining track ahead of the dart icon so the wave is always unmistakable
            if (remFade > 0.01f) {
                val remStartX = if (isRtl) strokePx else (tipX + badgeSizePx / 2f + gapPx).coerceAtMost(w - strokePx)
                val remEndX = if (isRtl) (tipX - badgeSizePx / 2f - gapPx).coerceAtLeast(strokePx) else (w - strokePx)
                val remSpan = remEndX - remStartX
                if (remSpan > 4.dp.toPx()) {
                    val remPath = Path()
                    val remSteps = (remSpan / step).toInt().coerceAtLeast(4)
                    for (i in 0..remSteps) {
                        val t = i.toFloat() / remSteps.toFloat()
                        val x = remStartX + remSpan * t
                        val dist = kotlin.math.abs(x - waveOriginX)
                        val y = midY + (ampPx * 0.72f) * sin((dist / wavelengthPx) * (2f * PI).toFloat() - wavePhase)
                        if (i == 0) remPath.moveTo(x, y) else remPath.lineTo(x, y)
                    }
                    drawPath(
                        path = remPath,
                        color = palette.accentPrimary.copy(alpha = 0.24f * remFade),
                        style = Stroke(
                            width = 2.1.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }

            // 2. Active bright gold wavy path behind the dart icon for real elapsed duration only
            if (activeFade > 0.01f) {
                val waveEndX = if (isRtl) {
                    (tipX + badgeSizePx / 2f + 2.dp.toPx()).coerceAtMost(w)
                } else {
                    (tipX - badgeSizePx / 2f - 2.dp.toPx()).coerceAtLeast(0f)
                }
                val activeSpan = if (isRtl) (waveOriginX - waveEndX) else (waveEndX - waveOriginX)

                if (activeSpan > 2.dp.toPx()) {
                    val path = Path()
                    val steps = (activeSpan / step).toInt().coerceAtLeast(4)
                    for (i in 0..steps) {
                        val t = i.toFloat() / steps.toFloat()
                        val x = waveOriginX + (waveEndX - waveOriginX) * t
                        val dist = kotlin.math.abs(x - waveOriginX)
                        val y = midY + ampPx * sin((dist / wavelengthPx) * (2f * PI).toFloat() - wavePhase)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }

                    val waveBrush = Brush.horizontalGradient(
                        colors = listOf(
                            palette.accentMuted.copy(alpha = activeFade),
                            palette.accentPrimary.copy(alpha = activeFade),
                            palette.accentLight.copy(alpha = activeFade)
                        ),
                        startX = waveOriginX,
                        endX = waveEndX
                    )

                    drawPath(
                        path = path,
                        brush = waveBrush,
                        style = Stroke(
                            width = strokePx,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }
        }

        // Bare horizontal dart send icon (ic_settings_back) riding at the real elapsed edge
        if (!hideLeadingIcon) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(x = iconStartPx.roundToInt(), y = 0) }
                    .size(badgeSize),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_settings_back),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(palette.accentLight),
                    modifier = Modifier
                        .size(17.dp)
                        .graphicsLayer {
                            if (isRtl) {
                                scaleX = -1f
                            }
                        }
                )
            }
        }
    }
}

/**
 * Crisp, sharp metallic gold redacted word-bars representing a hidden letter
 * without muddy blur or leaking any real content.
 */
@Composable
private fun CrispGoldenRedactedLines(
    seed: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalFmPalette.current
    val reducedMotion = LocalReducedMotion.current

    val shimmerState = if (!reducedMotion) {
        rememberInfiniteTransition(label = "vault_text_foil_shimmer").animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "foil_x"
        )
    } else {
        null
    }

    val row1 = remember(seed) {
        if (seed and 1 == 0) listOf(0.28f, 0.36f, 0.18f) else listOf(0.22f, 0.42f, 0.20f)
    }
    val row2 = remember(seed) {
        if (seed and 2 == 0) listOf(0.32f, 0.24f) else listOf(0.20f, 0.38f)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        listOf(row1, row2).forEachIndexed { rowIdx, fractions ->
            val rowAlpha = if (rowIdx == 0) 0.90f else 0.62f
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                fractions.forEachIndexed { segIdx, frac ->
                    val sweep = shimmerState?.value ?: 0.5f
                    val center = (rowIdx * 0.22f + segIdx * 0.30f + 0.18f)
                    val shine = (1f - kotlin.math.abs(sweep - center) * 2.2f).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .weight(frac)
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        palette.accentMuted.copy(alpha = (0.34f + 0.24f * shine) * rowAlpha),
                                        palette.accentLight.copy(alpha = (0.58f + 0.36f * shine) * rowAlpha),
                                        palette.accentPrimary.copy(alpha = (0.38f + 0.24f * shine) * rowAlpha)
                                    )
                                )
                            )
                    )
                }
                Spacer(Modifier.weight((1f - fractions.sum()).coerceAtLeast(0.05f)))
            }
        }
    }
}

/**
 * Sleek WhatsApp/Telegram-inspired golden waveform audio player for unlocked & archived
 * voice notes, featuring a circular gold play/pause button, interactive seekable waveform
 * bars with live playback progress, and a crisp tabular timer.
 */
@Composable
private fun VaultWaveformVoicePlayer(
    seed: Int,
    isPlaying: Boolean,
    progress: Float,
    positionMs: Long,
    durationMs: Long,
    enabled: Boolean,
    playLabel: String,
    pauseLabel: String,
    onTogglePlay: () -> Unit,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFmPalette.current
    val reducedMotion = LocalReducedMotion.current
    val language = LocalAppLanguage.current
    val useSystemFont = LocalUseSystemFont.current
    val supportingFamily = appSupportingFontFamily(language, useSystemFont)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val waveBars = remember(seed) {
        val rng = Random(seed.toLong() + 9173L)
        List(44) { idx ->
            val env = sin((idx.toFloat() / 43f) * PI).toFloat().coerceIn(0.25f, 1f)
            val syllable = 0.45f + 0.55f * kotlin.math.abs(sin(idx * 0.58f + rng.nextFloat() * 0.9f))
            (0.18f + syllable * env * (0.55f + rng.nextFloat() * 0.45f)).coerceIn(0.18f, 1f)
        }
    }

    val livePulse = if (isPlaying && !reducedMotion) {
        rememberInfiniteTransition(label = "vault_player_pulse").animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "vault_player_phase"
        ).value
    } else {
        0f
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.accentContainer.copy(alpha = 0.58f))
            .border(
                width = 1.dp,
                color = if (isPlaying) palette.accentPrimary.copy(alpha = 0.65f) else palette.accentPrimary.copy(alpha = 0.28f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(enabled = enabled && !isPlaying) { onTogglePlay() }
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        // Circular gold Play / Pause button (48dp touch target)
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(enabled = enabled) { onTogglePlay() },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(palette.accentLight, palette.accentPrimary)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) FmIcons.Pause else FmIcons.Play,
                    contentDescription = if (isPlaying) pauseLabel else playLabel,
                    tint = palette.onAccent,
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        // Interactive waveform scrubber
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(34.dp)
                .pointerInput(enabled, isRtl, isPlaying) {
                    if (!enabled || !isPlaying) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val rawFrac = (down.position.x / w).coerceIn(0f, 1f)
                        onSeek(if (isRtl) 1f - rawFrac else rawFrac)
                        while (true) {
                            val event = awaitPointerEvent()
                            val ch = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                            if (ch == null || !ch.pressed) break
                            ch.consume()
                            val dragFrac = (ch.position.x / w).coerceIn(0f, 1f)
                            onSeek(if (isRtl) 1f - dragFrac else dragFrac)
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val count = waveBars.size
            val gap = 2.dp.toPx()
            val barW = ((w - gap * (count - 1)) / count).coerceAtLeast(2.dp.toPx())
            val pitch = barW + gap
            val cy = h / 2f
            val clampedProg = progress.coerceIn(0f, 1f)

            for (i in 0 until count) {
                val norm = i.toFloat() / (count - 1).coerceAtLeast(1).toFloat()
                val logicalPos = if (isRtl) 1f - norm else norm
                val isPlayed = isPlaying && logicalPos <= clampedProg
                val isNearHead = isPlaying && kotlin.math.abs(logicalPos - clampedProg) < 0.06f

                val baseAmp = waveBars[i]
                val jitter = if (isPlaying) {
                    val waveMod = sin(livePulse + i * 0.65f) * (if (isNearHead) 0.14f else 0.05f)
                    (baseAmp + waveMod).coerceIn(0.18f, 1f)
                } else {
                    baseAmp
                }
                val barH = (h * jitter).coerceAtLeast(3.dp.toPx())
                val x = i * pitch

                val barColor = when {
                    isNearHead -> Color.White.copy(alpha = 0.94f)
                    isPlayed -> palette.accentLight
                    isPlaying -> palette.accentPrimary.copy(alpha = 0.34f)
                    else -> palette.accentPrimary.copy(alpha = 0.48f + 0.36f * baseAmp)
                }

                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, cy - barH / 2f),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }
        }

        // Crisp live position or duration label
        if (durationMs > 0L) {
            Text(
                text = formatVoiceDuration(if (isPlaying) positionMs else durationMs),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = supportingFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.accentLight,
                maxLines = 1,
                modifier = Modifier.padding(end = 4.dp)
            )
        }
    }
}

/**
 * Animated golden audio waveform matching the live recording pill style
 * (`FmMiniGoldWaveform`) so locked voice cards look alive without exposing playback.
 */
@Composable
private fun SealedGoldenWaveformPlaceholder(
    seed: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalFmPalette.current
    val reducedMotion = LocalReducedMotion.current

    val phaseState = if (!reducedMotion) {
        rememberInfiniteTransition(label = "vault_voice_live_wave").animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "voice_live_phase"
        )
    } else {
        null
    }

    val phaseOffset = remember(seed) { ((seed and 0xFF) / 255f) * (2f * PI).toFloat() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val barWidth = 2.8.dp.toPx()
        val gap = 3.2.dp.toPx()
        val pitch = barWidth + gap
        val barCount = ((w + gap) / pitch).toInt().coerceAtLeast(12)
        val totalUsedWidth = barCount * barWidth + (barCount - 1) * gap
        val startX = (w - totalUsedWidth) / 2f
        val cy = h / 2f
        val phase = phaseState?.value ?: 0f

        val baseColor = palette.accentPrimary
        val peakColor = palette.accentLight

        for (i in 0 until barCount) {
            val normX = i.toFloat() / (barCount - 1).coerceAtLeast(1).toFloat()
            val envelope = sin(normX * PI).toFloat().coerceIn(0.26f, 1f)

            // Smooth, calm breathing motion using C1-continuous sine waves (no sharp bounces)
            val w1 = (sin(i * 0.50f - phase + phaseOffset) * 0.5f + 0.5f)
            val w2 = (sin(i * 0.28f + phase - phaseOffset * 0.5f) * 0.5f + 0.5f)
            val w3 = (sin(i * 0.92f - phase * 2f + phaseOffset * 0.25f) * 0.5f + 0.5f)
            val raw = ((w1 * 0.56f + w2 * 0.30f + w3 * 0.14f) * envelope).coerceIn(0.08f, 1f)

            val level = (0.20f + raw * 0.74f).coerceIn(0.20f, 0.94f)
            val barH = (h * level).coerceAtLeast(3.dp.toPx())
            val x = startX + i * pitch
            val barColor = androidx.compose.ui.graphics.lerp(
                baseColor.copy(alpha = 0.45f + 0.45f * level),
                peakColor,
                ((raw - 0.30f) / 0.48f).coerceIn(0f, 1f)
            )

            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, cy - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

private class MemoryVoiceSource(private var bytes: ByteArray?) : MediaDataSource() {
    @Synchronized override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        val data = bytes ?: return -1
        if (position < 0 || position >= data.size) return -1
        val count = minOf(size, data.size - position.toInt())
        data.copyInto(buffer, offset, position.toInt(), position.toInt() + count)
        return count
    }
    @Synchronized override fun getSize(): Long = bytes?.size?.toLong() ?: 0L
    @Synchronized override fun close() { bytes?.fill(0); bytes = null }
}

private data class ScratchGoldFlake(
    val id: Long,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val sizePx: Float,
    val rotationDeg: Float,
    val spinDegPerSec: Float,
    val life: Float,
    val tone: Int, // 0 = specular, 1 = champagne, 2 = deep bronze curl
    val isRibbon: Boolean
)

private class ScratchFoilBuffers(
    val width: Int,
    val height: Int,
    val maskScale: Float,
    val foilPlateBitmap: Bitmap,
    val holeBitmap: Bitmap,
    val scuffBitmap: Bitmap
) {
    val holeCanvas = android.graphics.Canvas(holeBitmap)
    val scuffCanvas = android.graphics.Canvas(scuffBitmap)
    val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    val bristlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
        strokeJoin = Paint.Join.MITER
    }
    val scuffPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }

    fun recycle() {
        runCatching {
            if (!foilPlateBitmap.isRecycled) foilPlateBitmap.recycle()
            if (!holeBitmap.isRecycled) holeBitmap.recycle()
            if (!scuffBitmap.isRecycled) scuffBitmap.recycle()
        }
    }
}

private fun createScratchFoilBuffers(
    messageId: String,
    widthPx: Int,
    heightPx: Int,
    burnishedGold: Color,
    satinGold: Color,
    champagneGold: Color,
    specularHighlight: Color,
    deepBronze: Color
): ScratchFoilBuffers {
    val maskScale = (620f / widthPx.toFloat()).coerceAtMost(1f)
    val bw = (widthPx * maskScale).roundToInt().coerceIn(140, 620)
    val bh = (heightPx * maskScale).roundToInt().coerceIn(70, 480)

    val plate = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
    val hole = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
    val scuff = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)

    val c = android.graphics.Canvas(plate)
    val rng = Random(messageId.hashCode().toLong() + 7919L)
    val wf = bw.toFloat()
    val hf = bh.toFloat()

    // 1. Multi-stop satin metallic gradient base
    val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, wf * 0.92f, hf * 1.15f,
            intArrayOf(
                burnishedGold.toArgb(),
                satinGold.toArgb(),
                champagneGold.toArgb(),
                specularHighlight.toArgb(),
                champagneGold.toArgb(),
                satinGold.toArgb(),
                burnishedGold.toArgb()
            ),
            floatArrayOf(0f, 0.16f, 0.34f, 0.50f, 0.68f, 0.85f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    c.drawRect(0f, 0f, wf, hf, basePaint)

    // 2. Soft hammered metallic radial pools for organic metal-leaf depth
    val poolPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val minDim = minOf(wf, hf)
    for (i in 0 until 24) {
        val cx = rng.nextFloat() * wf
        val cy = rng.nextFloat() * hf
        val rad = (minDim * (0.20f + rng.nextFloat() * 0.42f)).coerceAtLeast(16f)
        val poolColor = if (i % 2 == 0) {
            specularHighlight.copy(alpha = 0.16f + rng.nextFloat() * 0.10f).toArgb()
        } else {
            deepBronze.copy(alpha = 0.14f + rng.nextFloat() * 0.10f).toArgb()
        }
        poolPaint.shader = RadialGradient(
            cx, cy, rad,
            intArrayOf(poolColor, android.graphics.Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, rad, poolPaint)
    }

    // 3. 1,050 ultra-fine brushed metallic grain striations (~14 degree slant)
    val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }
    val specArgb = specularHighlight.toArgb()
    val bronzeArgb = deepBronze.toArgb()
    for (i in 0 until 1050) {
        val gx = rng.nextFloat() * wf
        val gy = rng.nextFloat() * hf
        val len = (10f + rng.nextFloat() * 38f) * maskScale
        val dx = len * 0.96f
        val dy = len * 0.25f + (rng.nextFloat() - 0.5f) * 3f
        grainPaint.strokeWidth = (0.5f + rng.nextFloat() * 0.9f) * maskScale
        val isBright = (i and 1) == 0
        val baseC = if (isBright) specArgb else bronzeArgb
        val alpha = if (isBright) (14 + rng.nextInt(26)) else (10 + rng.nextInt(22))
        grainPaint.color = (baseC and 0x00FFFFFF) or (alpha shl 24)
        c.drawLine(gx, gy, gx + dx, gy + dy, grainPaint)
    }

    // 4. Organic crinkled gold-leaf fold veins with light/shadow bevels
    val foldShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = (1.1f * maskScale).coerceAtLeast(0.7f)
        color = deepBronze.copy(alpha = 0.20f).toArgb()
    }
    val foldLightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = (0.85f * maskScale).coerceAtLeast(0.6f)
        color = specularHighlight.copy(alpha = 0.28f).toArgb()
    }
    val foldPath = AndroidPath()
    val lightFoldPath = AndroidPath()
    val bevel = (1.0f * maskScale).coerceAtLeast(0.7f)
    for (i in 0 until 32) {
        val x0 = rng.nextFloat() * wf
        val y0 = rng.nextFloat() * hf
        val dx = (rng.nextFloat() - 0.5f) * wf * 0.38f
        val dy = (rng.nextFloat() - 0.5f) * hf * 0.65f
        val cx = x0 + dx * 0.5f + (rng.nextFloat() - 0.5f) * 26f * maskScale
        val cy = y0 + dy * 0.5f + (rng.nextFloat() - 0.5f) * 20f * maskScale

        foldPath.reset()
        foldPath.moveTo(x0, y0)
        foldPath.quadTo(cx, cy, x0 + dx, y0 + dy)
        c.drawPath(foldPath, foldShadowPaint)

        lightFoldPath.reset()
        lightFoldPath.moveTo(x0 + bevel, y0 + bevel)
        lightFoldPath.quadTo(cx + bevel, cy + bevel, x0 + dx + bevel, y0 + dy + bevel)
        c.drawPath(lightFoldPath, foldLightPaint)
    }

    // 5. Micro-grain gold dust speckles
    val speckPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    for (i in 0 until 650) {
        val sx = rng.nextFloat() * wf
        val sy = rng.nextFloat() * hf
        val r = (0.4f + rng.nextFloat() * 0.9f) * maskScale
        speckPaint.color = if (i % 3 == 0) {
            deepBronze.copy(alpha = 0.16f + rng.nextFloat() * 0.12f).toArgb()
        } else {
            specularHighlight.copy(alpha = 0.18f + rng.nextFloat() * 0.16f).toArgb()
        }
        c.drawCircle(sx, sy, r, speckPaint)
    }

    return ScratchFoilBuffers(
        width = bw,
        height = bh,
        maskScale = maskScale,
        foilPlateBitmap = plate,
        holeBitmap = hole,
        scuffBitmap = scuff
    )
}

/**
 * Tactile bitmap-backed 24k hammered & brushed gold-leaf scratch plate.
 * Dragging tears serrated polygons, directional bristle grooves, and chipped foil edges
 * into a persistent offscreen mask with a 3D curled metallic lip, bronze scuffing,
 * falling gold shavings, and motion-reactive sound.
 */
@Composable
private fun GoldFoilScratchBox(
    messageId: String,
    resetKey: Int,
    revealed: Boolean,
    isArabic: Boolean,
    cornerRadius: androidx.compose.ui.unit.Dp = 18.dp,
    onRevealed: () -> Unit,
    onScratchTap: () -> Unit = {},
    onScratchMotion: (Float) -> Unit = {},
    onScratchStop: () -> Unit = {},
    content: @Composable () -> Unit
) {
    val palette = LocalFmPalette.current
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    val language = LocalAppLanguage.current
    val useSystemFont = LocalUseSystemFont.current
    val supportingFamily = appSupportingFontFamily(language, useSystemFont)
    val density = LocalDensity.current

    val deepBronze = remember(palette.accentMuted) { lerp(palette.accentMuted, Color.Black, 0.44f) }
    val burnishedGold = remember(palette.accentMuted, palette.accentPrimary) {
        lerp(palette.accentMuted, palette.accentPrimary, 0.48f)
    }
    val satinGold = palette.accentPrimary
    val champagneGold = remember(palette.accentPrimary, palette.accentLight) {
        lerp(palette.accentPrimary, palette.accentLight, 0.62f)
    }
    val specularHighlight = remember(palette.accentLight) {
        lerp(palette.accentLight, Color.White, 0.48f)
    }
    val stampedInk = remember(palette.onAccent) {
        lerp(palette.onAccent, Color.Black, 0.34f).copy(alpha = 0.80f)
    }

    var activeTip by remember(messageId, resetKey) { mutableStateOf<Offset?>(null) }
    val flakes = remember(messageId, resetKey) { mutableStateListOf<ScratchGoldFlake>() }
    var nextFlakeId by remember(messageId, resetKey) { mutableLongStateOf(0L) }
    val scratchRng = remember(messageId, resetKey) { Random(messageId.hashCode().toLong() + resetKey * 31L) }

    var boxSize by remember { mutableStateOf(Size.Zero) }
    var maskVersion by remember(messageId, resetKey) { mutableIntStateOf(0) }
    var totalDragDistance by remember(messageId, resetKey) { mutableIntStateOf(0) }
    var sampleTick by remember(messageId, resetKey) { mutableIntStateOf(0) }

    val targetW = boxSize.width.roundToInt()
    val targetH = boxSize.height.roundToInt()
    val buffers = remember(
        messageId,
        resetKey,
        targetW / 16,
        targetH / 16,
        burnishedGold,
        satinGold,
        champagneGold,
        specularHighlight,
        deepBronze
    ) {
        if (targetW >= 40 && targetH >= 24) {
            createScratchFoilBuffers(
                messageId = messageId,
                widthPx = targetW,
                heightPx = targetH,
                burnishedGold = burnishedGold,
                satinGold = satinGold,
                champagneGold = champagneGold,
                specularHighlight = specularHighlight,
                deepBronze = deepBronze
            )
        } else {
            null
        }
    }

    DisposableEffect(buffers) {
        onDispose { buffers?.recycle() }
    }

    val foilAlpha by animateFloatAsState(
        targetValue = if (revealed) 0f else 1f,
        animationSpec = tween(durationMillis = if (reducedMotion) 120 else 440, easing = FastOutSlowInEasing),
        label = "gold_foil_alpha"
    )

    val foilShimmer = if (!reducedMotion && !revealed) {
        rememberInfiniteTransition(label = "foil_luster_$messageId").animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "foil_luster_pos"
        ).value
    } else {
        0.42f
    }

    // Animate falling gold shavings & foil curls with realistic gravity and flutter
    LaunchedEffect(flakes.isNotEmpty(), reducedMotion) {
        if (reducedMotion || flakes.isEmpty()) return@LaunchedEffect
        var lastMs = 0L
        while (flakes.isNotEmpty()) {
            withFrameMillis { nowMs ->
                val dt = if (lastMs == 0L) 0.016f else ((nowMs - lastMs) / 1000f).coerceIn(0.001f, 0.05f)
                lastMs = nowMs
                for (i in flakes.indices.reversed()) {
                    val f = flakes[i]
                    val nextLife = f.life - dt * (if (f.isRibbon) 1.55f else 1.95f)
                    if (nextLife <= 0f) {
                        flakes.removeAt(i)
                    } else {
                        val flutter = sin(f.rotationDeg * 0.08f) * 26f
                        flakes[i] = f.copy(
                            x = f.x + (f.vx + flutter) * dt,
                            y = f.y + f.vy * dt,
                            vx = f.vx * 0.96f,
                            vy = f.vy + 290f * dt,
                            rotationDeg = f.rotationDeg + f.spinDegPerSec * dt,
                            life = nextLife
                        )
                    }
                }
            }
        }
    }

    fun spawnFlakes(pos: Offset, count: Int = 5, burstSpread: Float = 18f) {
        if (reducedMotion) return
        repeat(count) {
            if (flakes.size >= 76) flakes.removeAt(0)
            nextFlakeId += 1L
            val isRibbon = scratchRng.nextFloat() < 0.34f
            flakes.add(
                ScratchGoldFlake(
                    id = nextFlakeId,
                    x = pos.x + (scratchRng.nextFloat() - 0.5f) * burstSpread,
                    y = pos.y + (scratchRng.nextFloat() - 0.5f) * burstSpread,
                    vx = (scratchRng.nextFloat() - 0.5f) * 145f,
                    vy = -40f - scratchRng.nextFloat() * 85f,
                    sizePx = if (isRibbon) (7f + scratchRng.nextFloat() * 7.5f) else (3.5f + scratchRng.nextFloat() * 5.5f),
                    rotationDeg = scratchRng.nextFloat() * 360f,
                    spinDegPerSec = (scratchRng.nextFloat() - 0.5f) * 520f,
                    life = 1f,
                    tone = scratchRng.nextInt(3),
                    isRibbon = isRibbon
                )
            )
        }
    }

    fun checkBitmapRevealThreshold(buf: ScratchFoilBuffers) {
        if (revealed || totalDragDistance < 220 || buf.holeBitmap.isRecycled) return
        val cols = 24
        val rows = 10
        var hit = 0
        val total = cols * rows
        for (r in 0 until rows) {
            val py = (((r + 0.5f) / rows) * buf.height).toInt().coerceIn(0, buf.height - 1)
            for (col in 0 until cols) {
                val px = (((col + 0.5f) / cols) * buf.width).toInt().coerceIn(0, buf.width - 1)
                val alpha = (buf.holeBitmap.getPixel(px, py) ushr 24) and 0xFF
                if (alpha > 128) hit++
            }
        }
        if (hit >= (total * 0.70f).toInt()) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            spawnFlakes(Offset(boxSize.width * 0.5f, boxSize.height * 0.5f), count = 28, burstSpread = boxSize.width * 0.6f)
            onRevealed()
        }
    }

    val pxScaleDensity = with(density) { 1.dp.toPx() }
    val stampPath = remember { AndroidPath() }

    fun stampTapNick(pt: Offset, buf: ScratchFoilBuffers) {
        if (buf.holeBitmap.isRecycled || buf.scuffBitmap.isRecycled) return
        val sc = buf.maskScale
        val bx = pt.x * sc
        val by = pt.y * sc
        val dpToBuf = pxScaleDensity * sc

        // Tiny rough pinhole/scuff nick on press — never clears the foil
        buf.scuffPaint.strokeWidth = (1.1f * dpToBuf).coerceAtLeast(0.8f)
        repeat(3) {
            val angle = scratchRng.nextFloat() * 2f * PI.toFloat()
            val len = (3.5f + scratchRng.nextFloat() * 4.5f) * dpToBuf
            buf.scuffCanvas.drawLine(bx, by, bx + cos(angle) * len, by + sin(angle) * len, buf.scuffPaint)
        }
        stampPath.reset()
        val corners = 6
        val rad = 2.6f * dpToBuf
        for (i in 0 until corners) {
            val a = (i.toFloat() / corners) * 2f * PI.toFloat()
            val r = rad * (0.55f + scratchRng.nextFloat() * 0.65f)
            val vx = bx + cos(a) * r
            val vy = by + sin(a) * r
            if (i == 0) stampPath.moveTo(vx, vy) else stampPath.lineTo(vx, vy)
        }
        stampPath.close()
        buf.holeCanvas.drawPath(stampPath, buf.holePaint)
        maskVersion++
    }

    fun stampScratchSegment(p0: Offset, p1: Offset, buf: ScratchFoilBuffers) {
        if (buf.holeBitmap.isRecycled || buf.scuffBitmap.isRecycled) return
        val sc = buf.maskScale
        val x0 = p0.x * sc
        val y0 = p0.y * sc
        val x1 = p1.x * sc
        val y1 = p1.y * sc
        val dx = x1 - x0
        val dy = y1 - y0
        val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
        val ux = dx / dist
        val uy = dy / dist
        val nx = -uy
        val ny = ux
        val dpToBuf = pxScaleDensity * sc

        val stepLen = (3.2f * dpToBuf).coerceAtLeast(2.2f)
        val steps = ceil(dist / stepLen).toInt().coerceIn(1, 32)

        for (s in 0..steps) {
            val t = s.toFloat() / steps.toFloat()
            val cx = x0 + dx * t
            val cy = y0 + dy * t

            // 1. Irregular serrated coin/nail polygon gouge
            stampPath.reset()
            val verts = 9
            val baseAngle = atan2(uy, ux)
            val rx = (7.2f + scratchRng.nextFloat() * 3.8f) * dpToBuf
            val ry = (5.0f + scratchRng.nextFloat() * 3.4f) * dpToBuf
            for (v in 0 until verts) {
                val localA = (v.toFloat() / verts) * 2f * PI.toFloat()
                val jitterR = 0.50f + scratchRng.nextFloat() * 0.78f
                val lx = cos(localA) * rx * jitterR
                val ly = sin(localA) * ry * jitterR
                val wx = cx + lx * cos(baseAngle) - ly * sin(baseAngle)
                val wy = cy + lx * sin(baseAngle) + ly * cos(baseAngle)
                if (v == 0) stampPath.moveTo(wx, wy) else stampPath.lineTo(wx, wy)
            }
            stampPath.close()
            buf.holeCanvas.drawPath(stampPath, buf.holePaint)

            // 2. Parallel directional bristle scratches aligned along finger motion
            repeat(6) {
                val lat = (scratchRng.nextFloat() - 0.5f) * 24f * dpToBuf
                val streakHalf = (5.0f + scratchRng.nextFloat() * 7.5f) * dpToBuf
                val sx = cx + nx * lat
                val sy = cy + ny * lat
                val splay = (scratchRng.nextFloat() - 0.5f) * 0.24f
                val bUx = ux - uy * splay
                val bUy = uy + ux * splay
                buf.bristlePaint.strokeWidth = (1.1f + scratchRng.nextFloat() * 2.1f) * dpToBuf
                buf.holeCanvas.drawLine(
                    sx - bUx * streakHalf,
                    sy - bUy * streakHalf,
                    sx + bUx * streakHalf,
                    sy + bUy * streakHalf,
                    buf.bristlePaint
                )
            }

            // 3. Chipped foil flecks scattered outside the tear perimeter
            repeat(2) {
                val side = if (scratchRng.nextBoolean()) 1f else -1f
                val edgeLat = side * (9.5f + scratchRng.nextFloat() * 7.5f) * dpToBuf
                val chipX = cx + nx * edgeLat + (scratchRng.nextFloat() - 0.5f) * 4f * dpToBuf
                val chipY = cy + ny * edgeLat + (scratchRng.nextFloat() - 0.5f) * 4f * dpToBuf
                val chipR = (1.3f + scratchRng.nextFloat() * 2.1f) * dpToBuf
                stampPath.reset()
                stampPath.moveTo(chipX, chipY - chipR)
                stampPath.lineTo(chipX + chipR * 1.1f, chipY + chipR * 0.3f)
                stampPath.lineTo(chipX - chipR * 0.7f, chipY + chipR)
                stampPath.close()
                buf.holeCanvas.drawPath(stampPath, buf.holePaint)
            }

            // 4. Wider scuffed bronze abrasion hairlines on surrounding gold leaf
            repeat(9) {
                val lat = (scratchRng.nextFloat() - 0.5f) * 34f * dpToBuf
                val scuffHalf = (5.5f + scratchRng.nextFloat() * 10f) * dpToBuf
                val sx = cx + nx * lat
                val sy = cy + ny * lat
                buf.scuffPaint.strokeWidth = (0.75f + scratchRng.nextFloat() * 1.05f) * dpToBuf
                buf.scuffCanvas.drawLine(
                    sx - ux * scuffHalf,
                    sy - uy * scuffHalf,
                    sx + ux * scuffHalf,
                    sy + uy * scuffHalf,
                    buf.scuffPaint
                )
            }
        }
        maskVersion++
        sampleTick++
        if (sampleTick % 4 == 0) {
            checkBitmapRevealThreshold(buf)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(cornerRadius))
            .onGloballyPositioned { coords ->
                boxSize = Size(coords.size.width.toFloat(), coords.size.height.toFloat())
            }
            .testTag("vault_scratch_card_$messageId")
    ) {
        content()

        if (foilAlpha > 0.01f) {
            val buf = buffers
            val shadowShiftPx = with(density) { 1.7.dp.roundToPx() }
            val lipShiftPx = with(density) { 1.2.dp.roundToPx() }

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                        alpha = foilAlpha
                    }
                    .drawWithContent {
                        // Draw gold foil plate, sheen, and embossed stamp
                        drawContent()

                        // Apply scuffed bronze abrasion, cast shadow, 3D torn metallic lip, and ragged cutouts
                        val activeBuf = buf ?: return@drawWithContent
                        if (activeBuf.holeBitmap.isRecycled || activeBuf.scuffBitmap.isRecycled) {
                            return@drawWithContent
                        }
                        @Suppress("UNUSED_VARIABLE")
                        val v = maskVersion
                        val dstSize = IntSize(
                            size.width.roundToInt().coerceAtLeast(1),
                            size.height.roundToInt().coerceAtLeast(1)
                        )
                        activeBuf.scuffBitmap.prepareToDraw()
                        activeBuf.holeBitmap.prepareToDraw()
                        val scuffImg = activeBuf.scuffBitmap.asImageBitmap()
                        val holeImg = activeBuf.holeBitmap.asImageBitmap()

                        // 1. Scuffed bronze abrasion marks surrounding the scratches
                        drawImage(
                            image = scuffImg,
                            dstSize = dstSize,
                            colorFilter = ColorFilter.tint(deepBronze.copy(alpha = 0.56f)),
                            blendMode = BlendMode.SrcAtop
                        )

                        // 2. Dark curled shadow underneath the torn foil edges
                        drawImage(
                            image = holeImg,
                            dstOffset = IntOffset(shadowShiftPx, shadowShiftPx),
                            dstSize = dstSize,
                            colorFilter = ColorFilter.tint(Color.Black.copy(alpha = 0.38f)),
                            blendMode = BlendMode.SrcAtop
                        )

                        // 3. Gleaming 3D torn 24k gold lip catching light along every serrated tooth
                        drawImage(
                            image = holeImg,
                            dstOffset = IntOffset(-lipShiftPx, -lipShiftPx),
                            dstSize = dstSize,
                            colorFilter = ColorFilter.tint(specularHighlight.copy(alpha = 0.94f)),
                            blendMode = BlendMode.SrcAtop
                        )
                        drawImage(
                            image = holeImg,
                            dstOffset = IntOffset(lipShiftPx, -lipShiftPx),
                            dstSize = dstSize,
                            colorFilter = ColorFilter.tint(champagneGold.copy(alpha = 0.85f)),
                            blendMode = BlendMode.SrcAtop
                        )

                        // 4. Punch out ragged holes & directional bristle gouges transparently
                        drawImage(
                            image = holeImg,
                            dstSize = dstSize,
                            blendMode = BlendMode.DstOut
                        )
                    }
                    .pointerInput(messageId, resetKey, revealed, buf) {
                        if (revealed) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            var prevPos = down.position
                            var prevMoveAtMs = SystemClock.uptimeMillis()
                            activeTip = down.position
                            var lastFlakePos = down.position
                            var hapticAccumPx = 0f
                            onScratchTap()
                            buf?.let { stampTapNick(down.position, it) }
                            spawnFlakes(down.position, count = 2, burstSpread = 10f)

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                                    if (change == null || !change.pressed) {
                                        break
                                    }
                                    change.consume()
                                    val pos = change.position
                                    val stepDist = (pos - prevPos).getDistance()
                                    if (stepDist >= 3.5f) {
                                        val nowMs = SystemClock.uptimeMillis()
                                        val dtSec = ((nowMs - prevMoveAtMs).coerceIn(5L, 60L)) / 1000f
                                        prevMoveAtMs = nowMs
                                        val dpPerSec = (stepDist / pxScaleDensity.coerceAtLeast(1f)) / dtSec
                                        totalDragDistance += stepDist.toInt()
                                        hapticAccumPx += stepDist
                                        if (hapticAccumPx >= 24f) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            hapticAccumPx = 0f
                                        }
                                        onScratchMotion(dpPerSec)
                                        buf?.let { stampScratchSegment(prevPos, pos, it) }
                                        prevPos = pos
                                        activeTip = pos
                                        if ((pos - lastFlakePos).getDistance() >= 11f) {
                                            spawnFlakes(pos, count = 5, burstSpread = 20f)
                                            lastFlakePos = pos
                                        }
                                    }
                                }
                            } finally {
                                onScratchStop()
                                buf?.let { checkBitmapRevealThreshold(it) }
                                activeTip = null
                            }
                        }
                    }
                    .clip(RoundedCornerShape(cornerRadius))
                    .background(burnishedGold)
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                specularHighlight.copy(alpha = 0.88f),
                                deepBronze.copy(alpha = 0.65f),
                                champagneGold.copy(alpha = 0.82f)
                            )
                        ),
                        shape = RoundedCornerShape(cornerRadius)
                    )
                    .testTag("vault_gold_foil_$messageId"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    // Draw pre-baked hyper-detailed brushed & crinkled 24k gold-leaf plate
                    buf?.let { activeBuf ->
                        if (!activeBuf.foilPlateBitmap.isRecycled) {
                            activeBuf.foilPlateBitmap.prepareToDraw()
                            drawImage(
                                image = activeBuf.foilPlateBitmap.asImageBitmap(),
                                dstSize = IntSize(
                                    size.width.roundToInt().coerceAtLeast(1),
                                    size.height.roundToInt().coerceAtLeast(1)
                                )
                            )
                        }
                    }

                    // Moving soft ambient metallic luster band
                    val sheenCenterX = foilShimmer * size.width
                    val sheenHalfWidth = size.width * 0.28f
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                specularHighlight.copy(alpha = 0.22f),
                                Color.White.copy(alpha = 0.16f),
                                specularHighlight.copy(alpha = 0.18f),
                                Color.Transparent
                            ),
                            start = Offset(sheenCenterX - sheenHalfWidth, 0f),
                            end = Offset(sheenCenterX + sheenHalfWidth, size.height)
                        )
                    )

                    // Heirloom inset engraved double frame + corner diamond studs
                    val insetOuter = 6.dp.toPx()
                    val cornerRad = (cornerRadius - 5.dp).coerceAtLeast(6.dp).toPx()
                    if (size.width > insetOuter * 4 && size.height > insetOuter * 4) {
                        drawRoundRect(
                            color = deepBronze.copy(alpha = 0.34f),
                            topLeft = Offset(insetOuter, insetOuter),
                            size = Size(size.width - insetOuter * 2f, size.height - insetOuter * 2f),
                            cornerRadius = CornerRadius(cornerRad, cornerRad),
                            style = Stroke(width = 0.75.dp.toPx())
                        )
                        val insetLight = insetOuter + 0.8.dp.toPx()
                        drawRoundRect(
                            color = specularHighlight.copy(alpha = 0.28f),
                            topLeft = Offset(insetLight, insetLight),
                            size = Size(size.width - insetLight * 2f, size.height - insetLight * 2f),
                            cornerRadius = CornerRadius(cornerRad, cornerRad),
                            style = Stroke(width = 0.55.dp.toPx())
                        )

                        val studOffset = 12.dp.toPx()
                        val studR = 2.1.dp.toPx()
                        val corners = listOf(
                            Offset(studOffset, studOffset),
                            Offset(size.width - studOffset, studOffset),
                            Offset(studOffset, size.height - studOffset),
                            Offset(size.width - studOffset, size.height - studOffset)
                        )
                        corners.forEach { c ->
                            val diamond = Path().apply {
                                moveTo(c.x, c.y - studR)
                                lineTo(c.x + studR, c.y)
                                lineTo(c.x, c.y + studR)
                                lineTo(c.x - studR, c.y)
                                close()
                            }
                            drawPath(path = diamond, color = deepBronze.copy(alpha = 0.38f))
                        }
                    }
                }

                // Embossed seal crest + debossed metallic caption
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(0.8.dp)
                                .background(deepBronze.copy(alpha = 0.36f))
                        )
                        Canvas(modifier = Modifier.size(18.dp)) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val outer = size.minDimension * 0.48f
                            val inner = size.minDimension * 0.14f
                            val star = Path().apply {
                                moveTo(cx, cy - outer)
                                lineTo(cx + inner, cy - inner)
                                lineTo(cx + outer, cy)
                                lineTo(cx + inner, cy + inner)
                                lineTo(cx, cy + outer)
                                lineTo(cx - inner, cy + inner)
                                lineTo(cx - outer, cy)
                                lineTo(cx - inner, cy - inner)
                                close()
                            }
                            drawPath(path = star, color = stampedInk)
                        }
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(0.8.dp)
                                .background(deepBronze.copy(alpha = 0.36f))
                        )
                    }

                    Box(contentAlignment = Alignment.Center) {
                        val labelText = if (isArabic) {
                            "اخربش الغلاف الذهبي لكشف الرسالة"
                        } else {
                            "Scratch the gold foil to reveal"
                        }
                        val labelStyle = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = supportingFamily,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = if (isArabic) 0.sp else 0.4.sp
                        )
                        Text(
                            text = labelText,
                            style = labelStyle,
                            color = specularHighlight.copy(alpha = 0.38f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.offset(x = 0.6.dp, y = 0.7.dp)
                        )
                        Text(
                            text = labelText,
                            style = labelStyle,
                            color = stampedInk,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Falling metallic gold shavings, curled ribbons & coin-edge glint
            if (flakes.isNotEmpty() || activeTip != null) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    activeTip?.let { tip ->
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.62f),
                                    specularHighlight.copy(alpha = 0.38f),
                                    Color.Transparent
                                ),
                                center = tip,
                                radius = 14.dp.toPx()
                            ),
                            radius = 14.dp.toPx(),
                            center = tip
                        )
                    }
                    flakes.forEach { f ->
                        val glint = 0.65f + 0.35f * kotlin.math.abs(cos(f.rotationDeg * 0.06f))
                        val baseColor = when (f.tone) {
                            0 -> specularHighlight
                            1 -> champagneGold
                            else -> burnishedGold
                        }
                        val flakeColor = baseColor.copy(alpha = (0.94f * f.life * glint).coerceIn(0f, 1f))
                        rotate(degrees = f.rotationDeg, pivot = Offset(f.x, f.y)) {
                            if (f.isRibbon) {
                                // Curled foil shaving strip
                                val curl = Path().apply {
                                    moveTo(f.x - f.sizePx * 0.6f, f.y - f.sizePx * 0.16f)
                                    quadraticTo(f.x, f.y - f.sizePx * 0.42f, f.x + f.sizePx * 0.6f, f.y + f.sizePx * 0.12f)
                                    lineTo(f.x + f.sizePx * 0.48f, f.y + f.sizePx * 0.34f)
                                    quadraticTo(f.x, f.y - f.sizePx * 0.12f, f.x - f.sizePx * 0.55f, f.y + f.sizePx * 0.08f)
                                    close()
                                }
                                drawPath(path = curl, color = flakeColor)
                            } else {
                                // Angular chipped foil fragment
                                val shard = Path().apply {
                                    moveTo(f.x - f.sizePx * 0.5f, f.y - f.sizePx * 0.25f)
                                    lineTo(f.x + f.sizePx * 0.48f, f.y - f.sizePx * 0.36f)
                                    lineTo(f.x + f.sizePx * 0.22f, f.y + f.sizePx * 0.42f)
                                    close()
                                }
                                drawPath(path = shard, color = flakeColor)
                            }
                        }
                    }
                }
            }
        }
    }
}



/**
 * Tablet list row: a quiet index line for one capsule, with the gold seal carrying its state.
 * The reading itself happens in the detail pane, so the row stays one line tall.
 */
@Composable
private fun TabletVaultRow(
    message: CapsuleMessage,
    isLocked: Boolean,
    selected: Boolean,
    isArabic: Boolean,
    supportingFamily: androidx.compose.ui.text.font.FontFamily,
    onClick: () -> Unit
) {
    val palette = LocalFmPalette.current
    val strings = LocalAppStrings.current
    val shape = remember { RoundedCornerShape(16.dp) }
    val background by animateColorAsState(
        targetValue = if (selected) palette.surfaceElevated.copy(alpha = 0.92f) else palette.surfacePrimary.copy(alpha = 0.30f),
        animationSpec = tween(FmMotion.FastMs),
        label = "vault_row_bg_${message.id}"
    )
    val isVoice = message.type == MessageType.VOICE
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background)
            .border(
                width = 1.dp,
                color = if (selected) palette.accentPrimary.copy(alpha = 0.45f) else palette.divider.copy(alpha = 0.35f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .testTag("vault_row_${message.id}")
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(palette.accentContainer.copy(alpha = if (isLocked) 0.55f else 0.20f))
                .border(1.dp, palette.accentPrimary.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isVoice) FmIcons.Waveform else FmIcons.Draft,
                contentDescription = null,
                tint = palette.accentLight,
                modifier = Modifier.size(16.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isLocked) {
                    if (isArabic) "كبسولة مقفولة" else "Sealed capsule"
                } else {
                    val raw = message.title.ifBlank { message.content }
                    if (raw.isBlank()) {
                        if (isArabic) "كبسولة صوتية" else "Voice capsule"
                    } else {
                        raw
                    }
                },
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = supportingFamily,
                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
                ),
                color = if (selected) palette.textPrimary else palette.textPrimary.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${DateUtils.formatDate(message.deliveryAtMillis, strings)} · ${DateUtils.formatTime(message.deliveryAtMillis)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = supportingFamily),
                color = palette.textMuted,
                maxLines = 1
            )
        }
        Icon(
            imageVector = if (isLocked) FmIcons.Lock else FmIcons.LockOpen,
            contentDescription = null,
            tint = if (isLocked) palette.accentPrimary.copy(alpha = 0.85f) else palette.textMuted,
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
private fun TabletVaultFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalFmPalette.current
    val shape = remember { RoundedCornerShape(999.dp) }
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) palette.accentContainer.copy(alpha = 0.55f) else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) palette.accentPrimary.copy(alpha = 0.55f) else palette.divider.copy(alpha = 0.45f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 13.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) palette.accentLight else palette.textSecondary
        )
    }
}
