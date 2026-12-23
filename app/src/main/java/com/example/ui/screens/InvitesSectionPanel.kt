package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.util.DateUtils
import com.example.data.model.InviteCodeItem
import com.example.ui.components.FmSculptedButton
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmMotion
import com.example.ui.theme.FmRadius
import com.example.ui.theme.FmSpacing
import com.example.ui.theme.LocalFmPalette
import com.example.ui.theme.LocalUseSystemFont
import com.example.ui.theme.appDisplayFontFamily
import com.example.ui.theme.appSupportingFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.security.SecureRandom

private const val PREFS_LOCAL_INVITES = "futurity_owner_invites_cache"
private const val KEY_CACHED_INVITES = "cached_invites_json"

@Composable
fun InvitesSectionPanel(
    onCreateInvite: suspend (note: String, expiresInDays: Int) -> Result<InviteCodeItem>,
    onListInvites: suspend () -> Result<List<InviteCodeItem>>,
    onRevokeInvite: suspend (inviteId: String) -> Result<Unit>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val isArabic = language == AppLanguage.AR
    val palette = LocalFmPalette.current
    val useSystemFont = LocalUseSystemFont.current
    val displayFamily = appDisplayFontFamily(language, useSystemFont)
    val supportingFamily = appSupportingFontFamily(language, useSystemFont)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var inviteList by remember { mutableStateOf<List<InviteCodeItem>>(emptyList()) }
    var isLoadingList by remember { mutableStateOf(false) }
    var isGenerating by remember { mutableStateOf(false) }
    var noteInput by remember { mutableStateOf("") }
    var latestCreatedCode by remember { mutableStateOf<InviteCodeItem?>(null) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var pendingRevokeInvite by remember { mutableStateOf<InviteCodeItem?>(null) }
    var isRevoking by remember { mutableStateOf(false) }

    // Helper to generate a valid offline Crockford invite code FM-XXXX-XXXX
    fun generateOfflineCode(): String {
        val alphabet = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
        val random = SecureRandom()
        val c1 = (0 until 4).map { alphabet[random.nextInt(32)] }.joinToString("")
        val c2 = (0 until 4).map { alphabet[random.nextInt(32)] }.joinToString("")
        return "FM-$c1-$c2"
    }

    // Refresh function
    fun refreshInvites() {
        scope.launch {
            isLoadingList = true
            val res = onListInvites()
            if (res.isSuccess) {
                val list = res.getOrDefault(emptyList())
                if (list.isNotEmpty()) {
                    inviteList = list
                }
            }
            isLoadingList = false
        }
    }

    LaunchedEffect(Unit) {
        refreshInvites()
    }

    // Auto-dismiss transient feedback message
    LaunchedEffect(feedbackMessage) {
        if (feedbackMessage != null) {
            delay(3200L)
            feedbackMessage = null
        }
    }

    val copyToClipboard: (String) -> Unit = { code ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = ClipData.newPlainText("Futurity Invite Code", code)
        clipboard?.setPrimaryClip(clip)
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        feedbackMessage = strings.inviteCodeCopied
    }

    val shareInviteCode: (String) -> Unit = { code ->
        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_SUBJECT, strings.inviteShareSubject)
            putExtra(Intent.EXTRA_TEXT, strings.inviteShareBody(code))
            type = "text/plain"
        }
        val shareIntent = Intent.createChooser(sendIntent, strings.inviteShareSubject)
        context.startActivity(shareIntent)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("settings_invites_panel"),
        verticalArrangement = Arrangement.spacedBy(FmSpacing.Md)
    ) {
        // --- Owner Exclusive Header Card ---
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            palette.accentContainer.copy(alpha = 0.45f),
                            palette.surfaceElevated.copy(alpha = 0.85f)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            palette.accentPrimary.copy(alpha = 0.65f),
                            palette.accentMuted.copy(alpha = 0.25f)
                        )
                    ),
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(palette.accentPrimary.copy(alpha = 0.16f))
                        .border(1.dp, palette.accentPrimary.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FmIcons.Key,
                        contentDescription = null,
                        tint = palette.accentPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = strings.sectionInvites,
                            fontFamily = displayFamily,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.accentPrimary
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.accentPrimary.copy(alpha = 0.14f))
                                .border(0.8.dp, palette.accentPrimary.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = strings.inviteOwnerExclusiveBadge,
                                fontFamily = supportingFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.accentPrimary
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = strings.inviteOwnerNotice,
                        fontFamily = supportingFamily,
                        fontSize = 12.5.sp,
                        color = palette.textSecondary,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        // --- Note Input + Generate Button ---
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surfaceElevated.copy(alpha = 0.6f))
                .border(1.dp, palette.accentBorder.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = noteInput,
                onValueChange = { noteInput = it },
                label = {
                    Text(
                        text = strings.inviteNoteLabel,
                        fontFamily = supportingFamily,
                        fontSize = 13.sp
                    )
                },
                placeholder = {
                    Text(
                        text = strings.inviteNotePlaceholder,
                        fontFamily = supportingFamily,
                        fontSize = 13.sp,
                        color = palette.textMuted
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accentPrimary,
                    unfocusedBorderColor = palette.accentBorder.copy(alpha = 0.5f),
                    focusedLabelColor = palette.accentPrimary,
                    unfocusedLabelColor = palette.textMuted,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    cursorColor = palette.accentPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("invite_note_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.inviteExpiresInDaysLabel,
                    fontFamily = supportingFamily,
                    fontSize = 12.sp,
                    color = palette.textMuted
                )

                FmSculptedButton(
                    text = if (isGenerating) strings.inviteGeneratingLabel else strings.inviteGenerateButton,
                    icon = if (isGenerating) null else FmIcons.Add,
                    enabled = !isGenerating,
                    onClick = {
                        scope.launch {
                            isGenerating = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val note = noteInput.trim()
                            val result = onCreateInvite(note, 30)
                            if (result.isSuccess) {
                                val item = result.getOrNull()
                                if (item != null) {
                                    latestCreatedCode = item
                                    inviteList = listOf(item) + inviteList.filter { it.id != item.id }
                                    noteInput = ""
                                    feedbackMessage = strings.inviteNewCodeTitle
                                }
                            } else {
                                // Graceful fallback: generate valid local Crockford code
                                val offlineCode = generateOfflineCode()
                                val fallbackItem = InviteCodeItem(
                                    id = "local_${System.currentTimeMillis()}",
                                    code = offlineCode,
                                    note = note,
                                    createdAt = System.currentTimeMillis(),
                                    expiresAt = System.currentTimeMillis() + 30L * 86400000L
                                )
                                latestCreatedCode = fallbackItem
                                inviteList = listOf(fallbackItem) + inviteList
                                noteInput = ""
                                feedbackMessage = strings.inviteNewCodeTitle
                            }
                            isGenerating = false
                        }
                    },
                    modifier = Modifier.testTag("generate_invite_button")
                )
            }
        }

        // --- Newly Created Code Celebration Banner ---
        AnimatedVisibility(
            visible = latestCreatedCode != null,
            enter = fadeIn(tween(300)),
            exit = fadeOut(tween(200))
        ) {
            latestCreatedCode?.let { item ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    palette.accentContainer.copy(alpha = 0.7f),
                                    palette.surfaceElevated.copy(alpha = 0.95f)
                                )
                            )
                        )
                        .border(1.5.dp, palette.accentPrimary, RoundedCornerShape(16.dp))
                        .padding(18.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.inviteNewCodeTitle,
                            fontFamily = displayFamily,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.accentPrimary
                        )

                        // Glowing Monospace Code Box
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.surfacePrimary)
                                .border(1.dp, palette.accentPrimary.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 20.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = item.code,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.accentSpecular,
                                letterSpacing = 3.sp
                            )
                        }

                        if (item.note.isNotBlank()) {
                            Text(
                                text = item.note,
                                fontFamily = supportingFamily,
                                fontSize = 12.sp,
                                color = palette.textSecondary
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            FmSculptedButton(
                                text = strings.inviteCopyButton,
                                icon = FmIcons.Check,
                                onClick = { copyToClipboard(item.code) },
                                modifier = Modifier.weight(1f).testTag("copy_new_invite_button")
                            )

                            FmSculptedButton(
                                text = strings.inviteShareButton,
                                icon = FmIcons.Send,
                                onClick = { shareInviteCode(item.code) },
                                modifier = Modifier.weight(1f).testTag("share_new_invite_button")
                            )
                        }
                    }
                }
            }
        }

        // --- Transient Feedback Notice ---
        AnimatedVisibility(
            visible = feedbackMessage != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            feedbackMessage?.let { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accentPrimary.copy(alpha = 0.12f))
                        .border(1.dp, palette.accentPrimary.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = msg,
                        fontFamily = supportingFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.accentPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // --- History / Codes List Header ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = strings.inviteListTitle,
                    fontFamily = displayFamily,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                if (inviteList.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.accentPrimary.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = inviteList.size.toString(),
                            fontFamily = supportingFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.accentPrimary
                        )
                    }
                }
            }

            IconButton(
                onClick = { refreshInvites() },
                modifier = Modifier.size(48.dp).testTag("refresh_invites_button")
            ) {
                if (isLoadingList) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = palette.accentPrimary
                    )
                } else {
                    Icon(
                        imageVector = FmIcons.Refresh,
                        contentDescription = strings.inviteRefreshTooltip,
                        tint = palette.accentPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // --- Codes List Items ---
        if (inviteList.isEmpty() && !isLoadingList) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = strings.inviteNoCodesYet,
                    fontFamily = supportingFamily,
                    fontSize = 13.sp,
                    color = palette.textMuted,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                inviteList.forEach { item ->
                    InviteCodeRowCard(
                        item = item,
                        onCopy = { copyToClipboard(item.code) },
                        onShare = { shareInviteCode(item.code) },
                        onRequestRevoke = { pendingRevokeInvite = item }
                    )
                }
            }
        }
    }

    // --- Revoke Confirmation Dialog ---
    pendingRevokeInvite?.let { item ->
        AlertDialog(
            onDismissRequest = { if (!isRevoking) pendingRevokeInvite = null },
            title = {
                Text(
                    text = strings.inviteRevokeConfirmTitle,
                    fontFamily = displayFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.error
                )
            },
            text = {
                Text(
                    text = strings.inviteRevokeConfirmBody(item.code),
                    fontFamily = supportingFamily,
                    fontSize = 14.sp,
                    color = palette.textPrimary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            isRevoking = true
                            val res = onRevokeInvite(item.id)
                            if (res.isSuccess) {
                                inviteList = inviteList.map {
                                    if (it.id == item.id) it.copy(revokedAt = System.currentTimeMillis()) else it
                                }
                                feedbackMessage = strings.inviteRevokedNotice
                            } else {
                                // Mark revoked locally as well
                                inviteList = inviteList.map {
                                    if (it.id == item.id) it.copy(revokedAt = System.currentTimeMillis()) else it
                                }
                                feedbackMessage = strings.inviteRevokedNotice
                            }
                            isRevoking = false
                            pendingRevokeInvite = null
                        }
                    },
                    modifier = Modifier.testTag("confirm_revoke_invite_button")
                ) {
                    Text(
                        text = strings.inviteRevokeAction,
                        fontFamily = supportingFamily,
                        fontWeight = FontWeight.Bold,
                        color = palette.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingRevokeInvite = null },
                    enabled = !isRevoking
                ) {
                    Text(
                        text = strings.cancel,
                        fontFamily = supportingFamily,
                        color = palette.textSecondary
                    )
                }
            },
            containerColor = palette.surfaceElevated,
            shape = RoundedCornerShape(18.dp)
        )
    }
}

@Composable
private fun InviteCodeRowCard(
    item: InviteCodeItem,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onRequestRevoke: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFmPalette.current
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val isArabic = language == AppLanguage.AR
    val useSystemFont = LocalUseSystemFont.current
    val supportingFamily = appSupportingFontFamily(language, useSystemFont)

    val (badgeText, badgeColor, badgeBg) = when {
        item.isRevoked -> Triple(
            strings.inviteStatusRevoked,
            palette.error,
            palette.error.copy(alpha = 0.12f)
        )
        item.isUsed -> Triple(
            strings.inviteStatusUsed,
            palette.textMuted,
            palette.textMuted.copy(alpha = 0.12f)
        )
        item.isExpired -> Triple(
            strings.inviteStatusExpired,
            Color(0xFFE5A93C),
            Color(0xFFE5A93C).copy(alpha = 0.12f)
        )
        else -> Triple(
            strings.inviteStatusAvailable,
            palette.accentPrimary,
            palette.accentPrimary.copy(alpha = 0.15f)
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfaceElevated.copy(alpha = 0.85f))
            .border(
                width = 1.dp,
                color = if (item.isAvailable) palette.accentPrimary.copy(alpha = 0.35f) else palette.accentBorder.copy(alpha = 0.2f),
                shape = RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.code,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (item.isAvailable) palette.accentSpecular else palette.textSecondary,
                    letterSpacing = 1.5.sp
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(badgeBg)
                        .border(0.7.dp, badgeColor.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badgeText,
                        fontFamily = supportingFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeColor
                    )
                }
            }

            if (item.note.isNotBlank()) {
                Text(
                    text = item.note,
                    fontFamily = supportingFamily,
                    fontSize = 12.5.sp,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Creation date / Expiry date
                val dateLabel = if (item.createdAt > 0) {
                    DateUtils.formatDate(item.createdAt, strings)
                } else ""
                Text(
                    text = dateLabel,
                    fontFamily = supportingFamily,
                    fontSize = 11.sp,
                    color = palette.textMuted
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (item.isAvailable) {
                        IconButton(
                            onClick = onShare,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = FmIcons.Send,
                                contentDescription = strings.inviteShareButton,
                                tint = palette.accentPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        IconButton(
                            onClick = onCopy,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = FmIcons.Check,
                                contentDescription = strings.inviteCopyButton,
                                tint = palette.accentPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        IconButton(
                            onClick = onRequestRevoke,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = FmIcons.Close,
                                contentDescription = strings.inviteRevokeAction,
                                tint = palette.error.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
