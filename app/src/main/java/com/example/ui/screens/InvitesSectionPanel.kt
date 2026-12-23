package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.AppStrings
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.util.JoinLink
import com.example.data.model.InviteCodeItem
import com.example.data.remote.ApiFailure
import com.example.ui.components.FmSculptedButton
import com.example.ui.theme.FmIcons
import com.example.ui.theme.LocalFmPalette
import com.example.ui.theme.LocalUseSystemFont
import com.example.ui.theme.appSupportingFontFamily
import kotlinx.coroutines.launch

/**
 * The owner's invite codes: one line of context, one button, one plain list.
 *
 * Three rules the server imposes, and this panel follows:
 *  - a code's plaintext is returned once, by the create call. Only that one is
 *    copyable; every row the list returns carries the masked hint and nothing else;
 *  - nothing is ever invented. A failed create shows the failure and offers a retry;
 *  - a refresh replaces the list with exactly what the server returned, empty included.
 */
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
    val palette = LocalFmPalette.current
    val supportingFamily = appSupportingFontFamily(language, LocalUseSystemFont.current)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var codes by remember { mutableStateOf<List<InviteCodeItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var isCreating by remember { mutableStateOf(false) }
    var justCreated by remember { mutableStateOf<InviteCodeItem?>(null) }
    var createError by remember { mutableStateOf<String?>(null) }
    var listError by remember { mutableStateOf<String?>(null) }
    var revokeError by remember { mutableStateOf<String?>(null) }
    var pendingRevoke by remember { mutableStateOf<InviteCodeItem?>(null) }
    var isRevoking by remember { mutableStateOf(false) }

    suspend fun load() {
        isLoading = true
        val result = onListInvites()
        // The list is replaced by what the server returned, empty included.
        if (result.isSuccess) {
            codes = result.getOrDefault(emptyList())
            listError = null
        } else {
            listError = describe(result.exceptionOrNull(), strings)
        }
        isLoading = false
    }

    suspend fun create() {
        isCreating = true
        createError = null
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val result = onCreateInvite("", 30)
        if (result.isSuccess) {
            justCreated = result.getOrNull()
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            load()
        } else {
            // Never a made-up code: the panel shows the failure and offers a retry.
            createError = describe(result.exceptionOrNull(), strings)
        }
        isCreating = false
    }

    LaunchedEffect(Unit) { load() }

    val copy: (String) -> Unit = { code ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Futurity invite code", code))
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    // The share action sends the link, not the bare code: the link carries the
    // code, so the person who opens it never types one. A code that is not on
    // this screen in plaintext cannot be turned into a link, which is why only
    // the code just created offers this.
    val share: (String) -> Unit = { code ->
        val send = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_SUBJECT, strings.inviteShareSubject)
            putExtra(Intent.EXTRA_TEXT, strings.inviteShareBody(JoinLink.joinUrl(code)))
            type = "text/plain"
        }
        context.startActivity(Intent.createChooser(send, strings.inviteShareSubject))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_invites_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // The notice sits on its own line, above the button, on purpose: the
        // button fills the width it is given, so sharing a row with it leaves a
        // weighted Text with nothing and it wraps one character per line.
        Text(
            text = strings.inviteOwnerNotice,
            fontFamily = supportingFamily,
            fontSize = 12.5.sp,
            color = palette.textMuted,
            modifier = Modifier.fillMaxWidth()
        )
        FmSculptedButton(
            text = if (isCreating) strings.inviteCreatingLabel else strings.inviteCreateButton,
            icon = if (isCreating) null else FmIcons.Add,
            enabled = !isCreating,
            onClick = { scope.launch { create() } },
            testTag = "create_invite_button"
        )

        justCreated?.let { item ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceElevated.copy(alpha = 0.7f))
                    .border(1.dp, palette.accentPrimary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = item.code,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                        color = palette.accentSpecular,
                        style = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr)
                    )
                    Text(
                        text = strings.inviteShareLinkLabel,
                        fontFamily = supportingFamily,
                        fontSize = 10.5.sp,
                        color = palette.textMuted
                    )
                    Text(
                        text = JoinLink.joinUrl(item.code),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = palette.textSecondary,
                        style = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
                        modifier = Modifier.testTag("new_invite_link")
                    )
                    Text(
                        text = strings.inviteCreatedHint,
                        fontFamily = supportingFamily,
                        fontSize = 11.5.sp,
                        color = palette.textMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FmSculptedButton(
                            text = strings.inviteCopyButton,
                            icon = FmIcons.Check,
                            onClick = { copy(item.code) },
                            modifier = Modifier.weight(1f),
                            testTag = "copy_new_invite_button"
                        )
                        FmSculptedButton(
                            text = strings.inviteShareButton,
                            icon = FmIcons.Send,
                            onClick = { share(item.code) },
                            modifier = Modifier.weight(1f),
                            testTag = "share_new_invite_button"
                        )
                    }
                }
            }
        }

        createError?.let { message ->
            ErrorLine(
                message = message,
                retryLabel = strings.inviteRetry,
                onRetry = { scope.launch { create() } },
                testTag = "invite_create_error"
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Title and the "codes last 30 days" caption stack, so neither can be
            // squeezed to a single character by the refresh button beside them.
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.inviteListTitle,
                    fontFamily = supportingFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textSecondary
                )
                Text(
                    text = strings.inviteExpiresInDaysLabel,
                    fontFamily = supportingFamily,
                    fontSize = 11.5.sp,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = { scope.launch { load() } },
                modifier = Modifier.size(40.dp).testTag("refresh_invites_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = palette.accentPrimary
                    )
                } else {
                    Icon(
                        imageVector = FmIcons.Refresh,
                        contentDescription = strings.inviteRefreshTooltip,
                        tint = palette.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        listError?.let { message ->
            ErrorLine(
                message = message,
                retryLabel = strings.inviteRetry,
                onRetry = { scope.launch { load() } },
                testTag = "invite_list_error"
            )
        }

        if (codes.isEmpty()) {
            Text(
                text = strings.inviteNoCodesYet,
                fontFamily = supportingFamily,
                fontSize = 12.5.sp,
                color = palette.textMuted
            )
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
                codes.forEachIndexed { index, item ->
                    if (index > 0) {
                        Spacer(
                            Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(palette.accentBorder.copy(alpha = 0.25f))
                        )
                    }
                    InviteCodeRow(
                        item = item,
                        onRequestRevoke = { pendingRevoke = item },
                        onCopy = copy,
                        onShare = share,
                        strings = strings,
                        supportingFamily = supportingFamily
                    )
                }
            }
        }

        revokeError?.let { message ->
            ErrorLine(
                message = message,
                retryLabel = null,
                onRetry = {},
                testTag = "invite_revoke_error"
            )
        }
    }

    pendingRevoke?.let { item ->
        AlertDialog(
            onDismissRequest = { if (!isRevoking) pendingRevoke = null },
            title = {
                Text(
                    text = strings.inviteRevokeConfirmTitle,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = strings.inviteRevokeConfirmBody(item.displayCode),
                    fontFamily = supportingFamily,
                    fontSize = 13.5.sp,
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            isRevoking = true
                            revokeError = null
                            val result = onRevokeInvite(item.id)
                            if (result.isSuccess) {
                                // The row now shows what the server confirmed.
                                codes = codes.map {
                                    if (it.id == item.id) it.copy(revokedAt = System.currentTimeMillis()) else it
                                }
                            } else {
                                revokeError = describe(result.exceptionOrNull(), strings)
                            }
                            isRevoking = false
                            pendingRevoke = null
                        }
                    },
                    enabled = !isRevoking,
                    modifier = Modifier.testTag("confirm_revoke_invite_button")
                ) {
                    Text(
                        text = strings.inviteRevokeAction,
                        fontWeight = FontWeight.Bold,
                        color = palette.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRevoke = null }, enabled = !isRevoking) {
                    Text(text = strings.cancel, color = palette.textSecondary)
                }
            },
            containerColor = palette.surfaceElevated,
            shape = RoundedCornerShape(18.dp)
        )
    }
}

@Composable
private fun InviteCodeRow(
    item: InviteCodeItem,
    onRequestRevoke: () -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    strings: AppStrings,
    supportingFamily: FontFamily
) {
    val palette = LocalFmPalette.current
    val (status, statusColor) = when {
        item.isRevoked -> strings.inviteStatusRevoked to palette.error
        item.isUsed -> strings.inviteStatusUsed to palette.textMuted
        item.isExpired -> strings.inviteStatusExpired to palette.textMuted
        else -> strings.inviteStatusAvailable to palette.accentPrimary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
            .testTag("invite_row_${item.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = item.displayCode,
            fontFamily = FontFamily.Monospace,
            fontSize = 14.sp,
            letterSpacing = 1.sp,
            color = if (item.isAvailable) palette.textPrimary else palette.textSecondary,
            maxLines = 1,
            softWrap = false,
            // A code is Latin: in an Arabic screen the paragraph direction would
            // otherwise put the mask in front of it and it would read backwards.
            style = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr)
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = status,
            fontFamily = supportingFamily,
            fontSize = 11.5.sp,
            color = statusColor,
            maxLines = 1,
            softWrap = false
        )
        if (item.isAvailable) {
            // A code whose plaintext is on screen can be copied and shared as a
            // link. The list only ever carries the masked hint, so this stays
            // absent for every code that was created on another day.
            if (item.canReveal) {
                IconButton(
                    onClick = { onCopy(item.code) },
                    modifier = Modifier.size(36.dp).testTag("copy_invite_${item.id}")
                ) {
                    Icon(
                        imageVector = FmIcons.Check,
                        contentDescription = strings.inviteCopyButton,
                        tint = palette.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = { onShare(item.code) },
                    modifier = Modifier.size(36.dp).testTag("share_invite_${item.id}")
                ) {
                    Icon(
                        imageVector = FmIcons.Send,
                        contentDescription = strings.inviteShareButton,
                        tint = palette.accentPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            IconButton(
                onClick = onRequestRevoke,
                modifier = Modifier.size(36.dp).testTag("revoke_invite_${item.id}")
            ) {
                Icon(
                    imageVector = FmIcons.Close,
                    contentDescription = strings.inviteRevokeAction,
                    tint = palette.error.copy(alpha = 0.75f),
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            Spacer(Modifier.width(36.dp))
        }
    }
}

@Composable
private fun ErrorLine(
    message: String,
    retryLabel: String?,
    onRetry: () -> Unit,
    testTag: String
) {
    val palette = LocalFmPalette.current
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val supportingFamily = appSupportingFontFamily(language, LocalUseSystemFont.current)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.error.copy(alpha = 0.1f))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = message,
            fontFamily = supportingFamily,
            fontSize = 12.sp,
            color = palette.error,
            modifier = Modifier.weight(1f)
        )
        if (retryLabel != null) {
            TextButton(onClick = onRetry, modifier = Modifier.testTag("${testTag}_retry")) {
                Text(text = retryLabel, fontSize = 12.sp, color = palette.error, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** One line saying why a call failed. Never a generic "something went wrong". */
private fun describe(failure: Throwable?, strings: AppStrings): String {
    val code = (failure as? ApiFailure)?.code
    return when (code) {
        null -> strings.inviteErrorOffline
        "admin_unauthorized" -> strings.inviteErrorNotOwner
        "too_many_attempts" -> strings.inviteErrorTooMany
        "not_found" -> strings.inviteErrorNotFound
        else -> strings.inviteErrorServer(code)
    }
}
