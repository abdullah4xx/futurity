package com.example.ui.screens

import android.accounts.AccountManager
import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.core.util.DeleteAuthHelper
import com.example.data.model.AppPreferences
import com.example.data.model.CapsuleMessage
import com.example.data.model.UserAccount
import com.example.ui.components.FmPasswordEyeIconButton
import com.example.ui.components.FmRecessedSwitch
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmRadius
import com.example.ui.theme.FmSpacing
import com.example.ui.theme.LocalFmPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Clean, minimal open-canvas Account panel (zero clutter or bulky boxes):
 * 1. Compact Profile Header (Avatar picker + Name + Capsule count + Edit button)
 * 2. Direct Username & Password rows (with eye toggle + tap-to-edit credentials)
 * 3. Compact Google Account Link / Sign Out row
 * 4. Compact Biometric Vault Lock toggle
 * 5. Minimal Hold-to-Delete Account pill with biometric/device verification
 */
@Composable
fun AccountSectionPanel(
    preferences: AppPreferences,
    activeAccount: UserAccount?,
    messages: List<CapsuleMessage>,
    onSaveProfile: (displayName: String, username: String, bio: String) -> Unit,
    onProfileAvatarPathChange: (String) -> Unit,
    onSaveCredentials: suspend (current: String, newPassword: String) -> Boolean,
    onLinkAccount: (email: String, provider: String) -> Unit,
    onUnlinkAccount: () -> Unit,
    onVaultLockToggle: (Boolean) -> Unit,
    onWipeAccountAndData: () -> Unit,
    onProfileAvatarSync: (suspend (localPath: String, dataUrl: String) -> Boolean) = { _, _ -> false },
    isAvatarSyncing: Boolean = false,
    pendingSyncCount: Int = 0,
    onRetryPendingSync: (suspend () -> Int) = { 0 },
    onSignOutAllDevices: () -> Unit = {},
    onDeleteAccount: (suspend (password: String) -> Result<Unit>) = { Result.failure(IllegalStateException("UNSUPPORTED")) },
    onOpenWebVault: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val palette = LocalFmPalette.current
    val reducedMotion = LocalReducedMotion.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val brightCore = if (palette.isLight) palette.accentLight else palette.accentSpecular
    val dangerColor = MaterialTheme.colorScheme.error

    val displayName = preferences.profileName.ifBlank {
        activeAccount?.localizedName(language) ?: strings.accountDefaultName
    }
    val username = preferences.profileUsername.ifBlank {
        activeAccount?.username ?: ""
    }
    val savedPassword = ""

    val initials = remember(displayName) {
        displayName.trim()
            .split(' ')
            .filter { it.isNotBlank() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifBlank { "FM" }
    }

    val isArabic = language == AppLanguage.AR
    val hasAvatar = preferences.profileAvatarPath.isNotBlank() || preferences.profileAvatarDataUrl.isNotBlank()

    val avatarBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        preferences.profileAvatarPath,
        preferences.profileAvatarDataUrl
    ) {
        value = withContext(Dispatchers.IO) {
            val path = preferences.profileAvatarPath
            val fromFile = if (path.isNotBlank() && File(path).exists()) {
                runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
            } else {
                null
            }
            if (fromFile != null) return@withContext fromFile
            decodeAvatarDataUrl(preferences.profileAvatarDataUrl)?.asImageBitmap()
        }
    }

    var passwordVisible by remember { mutableStateOf(false) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showCredentialsDialog by remember { mutableStateOf(false) }
    var showPickerUnavailableDialog by remember { mutableStateOf(false) }
    var showVaultLockUnavailableDialog by remember { mutableStateOf(false) }
    var showSignOutAllDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var deletePassDraft by remember { mutableStateOf("") }
    var deleteInFlight by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    var retryingSync by remember { mutableStateOf(false) }
    var pendingVaultLockTarget by remember { mutableStateOf<Boolean?>(null) }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val legacyVaultLockLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val desired = pendingVaultLockTarget
        pendingVaultLockTarget = null
        if (result.resultCode == Activity.RESULT_OK && desired != null) {
            onVaultLockToggle(desired)
            feedbackBanner = if (desired) {
                if (isArabic) "تم تفعيل قفل الخزنة بالبصمة" else "Vault biometric lock enabled"
            } else {
                if (isArabic) "تم إيقاف قفل الخزنة" else "Vault biometric lock disabled"
            }
        }
    }

    val requestVaultLockChange: (Boolean) -> Unit = { desired ->
        DeleteAuthHelper.authenticateForDelete(
            context = context,
            title = if (desired) {
                if (isArabic) "تفعيل قفل الخزنة بالبصمة" else "Enable Vault Lock"
            } else {
                if (isArabic) "إيقاف قفل الخزنة بالبصمة" else "Disable Vault Lock"
            },
            subtitle = if (desired) {
                if (isArabic) "أكّد هويتك لحماية خزنتك بالبصمة" else "Verify identity to protect your vault"
            } else {
                if (isArabic) "أكّد هويتك لإيقاف قفل الخزنة" else "Verify identity to disable vault lock"
            },
            onSuccess = {
                onVaultLockToggle(desired)
                feedbackBanner = if (desired) {
                    if (isArabic) "تم تفعيل قفل الخزنة بالبصمة" else "Vault biometric lock enabled"
                } else {
                    if (isArabic) "تم إيقاف قفل الخزنة" else "Vault biometric lock disabled"
                }
            },
            onCancelled = {},
            onRequestLegacyCredentialIntent = { intent ->
                pendingVaultLockTarget = desired
                runCatching { legacyVaultLockLauncher.launch(intent) }
                    .onFailure {
                        pendingVaultLockTarget = null
                        showVaultLockUnavailableDialog = true
                    }
            },
            onUnavailable = {
                showVaultLockUnavailableDialog = true
            }
        )
    }

    LaunchedEffect(feedbackBanner) {
        if (feedbackBanner != null) {
            delay(2800L)
            feedbackBanner = null
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val payload = persistAvatarPayload(context, uri)
                if (payload != null) {
                    val synced = onProfileAvatarSync(payload.localPath, payload.dataUrl)
                    feedbackBanner = if (synced) {
                        if (isArabic) "تم رفع الصورة ومزامنتها مع الموقع" else "Photo uploaded & synced to web"
                    } else {
                        if (isArabic) "تم الحفظ محلياً — ستتم المزامنة لاحقاً" else "Saved on device — sync pending"
                    }
                } else {
                    feedbackBanner = if (isArabic) "تعذر قراءة الصورة" else "Could not read image"
                }
            }
        }
    }

    val launchAvatarPicker = {
        runCatching {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }.onFailure {
            showPickerUnavailableDialog = true
        }
    }

    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val email = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            if (!email.isNullOrBlank()) {
                onLinkAccount(email, "google")
                feedbackBanner = strings.accountSavedFeedback
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("account_panel"),
        verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
    ) {
        // 1. Minimal Identity Row (Avatar + Name + Capsule count + Edit)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FmSpacing.Md)
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clickable(enabled = !isAvatarSyncing) { launchAvatarPicker() }
                    .testTag("account_avatar_button"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    palette.accentPrimary.copy(alpha = 0.24f),
                                    palette.surfaceElevated
                                )
                            )
                        )
                        .border(1.4.dp, brightCore.copy(alpha = 0.78f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = avatarBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp
                            ),
                            color = brightCore
                        )
                    }
                    if (isAvatarSyncing) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(palette.backgroundPrimary.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = brightCore,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(21.dp)
                        .clip(CircleShape)
                        .background(palette.surfaceElevated)
                        .border(1.dp, brightCore.copy(alpha = 0.82f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FmIcons.PhotoCamera,
                        contentDescription = if (hasAvatar) {
                            if (isArabic) "تغيير الصورة" else "Change photo"
                        } else {
                            if (isArabic) "إضافة صورة" else "Add photo"
                        },
                        tint = brightCore,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (preferences.profileBio.isNotBlank()) {
                    Text(
                        text = preferences.profileBio,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${messages.size} ${strings.accountStatsTotal}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
            }

            IconButton(
                onClick = { showEditNameDialog = true },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("account_edit_profile_button")
            ) {
                Icon(
                    imageVector = FmIcons.Edit,
                    contentDescription = strings.accountEditProfile,
                    tint = palette.accentLight,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = feedbackBanner != null,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(220))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = FmIcons.Check,
                    contentDescription = null,
                    tint = brightCore,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = feedbackBanner.orEmpty(),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = brightCore
                )
            }
        }

        AccountHairlineDivider()

        // 2. Direct Username Row (tap to edit Username & Password together)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(FmRadius.Input))
                .clickable(enabled = activeAccount != null) { showCredentialsDialog = true }
                .padding(vertical = 4.dp)
                .testTag("account_username_row"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
            ) {
                Icon(
                    imageVector = FmIcons.Person,
                    contentDescription = null,
                    tint = palette.accentLight,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = strings.accountUsernameField,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.textSecondary
                )
            }
            Text(
                text = if (username.isNotBlank()) "@$username" else strings.accountNotSetLabel,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = if (username.isNotBlank()) brightCore else palette.textSecondary.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        AccountHairlineDivider()

        // 3. Direct Password Row (eye toggle + tap to edit)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(FmRadius.Input))
                .clickable { showCredentialsDialog = true }
                .padding(vertical = 2.dp)
                .testTag("account_password_row"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
            ) {
                Icon(
                    imageVector = FmIcons.Key,
                    contentDescription = null,
                    tint = palette.accentLight,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = strings.accountPasswordField,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.textSecondary
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val passwordDisplay = when {
                    activeAccount != null -> "••••••••"
                    savedPassword.isEmpty() -> strings.accountNotSetLabel
                    passwordVisible -> savedPassword
                    else -> "•".repeat(savedPassword.length.coerceIn(6, 12))
                }
                Text(
                    text = passwordDisplay,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Medium,
                        letterSpacing = if (activeAccount != null || (!passwordVisible && savedPassword.isNotEmpty())) 2.sp else 0.sp
                    ),
                    color = if (activeAccount != null || savedPassword.isNotEmpty()) brightCore else palette.textSecondary.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (savedPassword.isNotEmpty()) {
                    FmPasswordEyeIconButton(
                        visible = passwordVisible,
                        onToggle = { passwordVisible = !passwordVisible },
                        contentDescription = strings.accountPasswordField,
                        tint = palette.textSecondary,
                        iconSize = 19.dp,
                        modifier = Modifier.testTag("account_password_visibility_toggle")
                    )
                }
            }
        }

        AccountHairlineDivider()

        // 4. Google Account Connection (Single compact row)
        if (preferences.linkedAccountEmail.isBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(FmRadius.Input))
                    .clickable {
                        try {
                            val intent = AccountManager.newChooseAccountIntent(
                                null,
                                null,
                                arrayOf("com.google"),
                                null,
                                null,
                                null,
                                null
                            )
                            googleSignInLauncher.launch(intent)
                        } catch (_: Exception) {
                            showPickerUnavailableDialog = true
                        }
                    }
                    .padding(vertical = 4.dp)
                    .testTag("account_google_signin_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
                ) {
                    Icon(
                        imageVector = FmIcons.AlternateEmail,
                        contentDescription = null,
                        tint = palette.accentLight,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = strings.accountSignInGoogle,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                }
                Icon(
                    imageVector = if (isRtl) FmIcons.ChevronLeft else FmIcons.ChevronRight,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
                ) {
                    Icon(
                        imageVector = FmIcons.AlternateEmail,
                        contentDescription = null,
                        tint = brightCore,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = preferences.linkedAccountEmail,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = brightCore,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onUnlinkAccount,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("account_sign_out_button")
                ) {
                    Icon(
                        imageVector = FmIcons.Logout,
                        contentDescription = strings.accountSignOutButton,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        AccountHairlineDivider()

        // 5. Vault Biometric Lock (clean 1-line switch row)
        val vaultLockInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(
                    interactionSource = vaultLockInteraction,
                    indication = ripple(
                        bounded = true,
                        color = palette.accentPrimary.copy(alpha = 0.20f)
                    ),
                    onClick = { requestVaultLockChange(!preferences.vaultLockEnabled) }
                )
                .padding(vertical = 2.dp)
                .testTag("toggle_account_vault_lock"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
            ) {
                Icon(
                    imageVector = FmIcons.Fingerprint,
                    contentDescription = null,
                    tint = palette.accentLight,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = strings.accountVaultLockLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
            }
            FmRecessedSwitch(
                checked = preferences.vaultLockEnabled,
                onCheckedChange = requestVaultLockChange,
                interactionSource = vaultLockInteraction
            )
        }

        AccountHairlineDivider()

        // 5b. Open Web Vault / Worker link
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(onClick = onOpenWebVault)
                .padding(vertical = 2.dp)
                .testTag("account_open_web_row"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
            ) {
                Icon(
                    imageVector = FmIcons.Language,
                    contentDescription = null,
                    tint = palette.accentLight,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = if (isArabic) "فتح موقع الخزنة على الويب" else "Open Web Vault",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "futurity.abdullah684u.workers.dev",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = if (isRtl) FmIcons.ChevronLeft else FmIcons.ChevronRight,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }

        // 5c. Pending / unsent capsule sync recovery banner
        if (pendingSyncCount > 0) {
            AccountHairlineDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(FmRadius.Input))
                    .background(palette.accentContainer.copy(alpha = 0.7f))
                    .border(1.dp, palette.accentBorder.copy(alpha = 0.4f), RoundedCornerShape(FmRadius.Input))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("account_pending_sync_banner"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) "$pendingSyncCount رسائل بانتظار الرفع" else "$pendingSyncCount capsules awaiting sync",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                    Text(
                        text = if (isArabic) "محفوظة بأمان على الجهاز" else "Saved safely on device",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                TextButton(
                    enabled = !retryingSync,
                    onClick = {
                        retryingSync = true
                        scope.launch {
                            val count = onRetryPendingSync()
                            retryingSync = false
                            feedbackBanner = if (isArabic) "تمت إعادة جدولة $count عملية رفع" else "Re-queued $count pending uploads"
                        }
                    },
                    modifier = Modifier.testTag("account_retry_sync_button")
                ) {
                    Text(
                        text = if (retryingSync) (if (isArabic) "جاري..." else "...") else (if (isArabic) "إعادة المحاولة" else "Retry"),
                        color = brightCore
                    )
                }
            }
        }

        AccountHairlineDivider()

        // 5d. Sign out from all devices
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .clickable { showSignOutAllDialog = true }
                .padding(vertical = 2.dp)
                .testTag("account_signout_all_row"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
            ) {
                Icon(
                    imageVector = FmIcons.Logout,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (isArabic) "تسجيل الخروج من كل الأجهزة" else "Sign out all devices",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
            }
        }

        Spacer(Modifier.height(FmSpacing.Md))

        // 6. Working Hold-to-Delete Account pill (hold -> password confirmation -> POST /auth/delete)
        HoldToWipeAccountButton(
            label = strings.accountHoldToDeleteSimple,
            dangerColor = dangerColor,
            reducedMotion = reducedMotion,
            onHoldComplete = {
                deletePassDraft = ""
                deleteError = null
                showDeleteAccountDialog = true
            }
        )

        Spacer(Modifier.height(FmSpacing.Lg))
    }

    // Dialog: Edit Display Name + Bio + Remove Photo
    if (showEditNameDialog) {
        var nameDraft by rememberSaveable { mutableStateOf(displayName) }
        var bioDraft by rememberSaveable { mutableStateOf(preferences.profileBio) }

        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = palette.surfaceElevated,
            title = {
                Text(
                    text = strings.accountEditProfile,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)) {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        singleLine = true,
                        label = { Text(strings.accountNameField) },
                        shape = RoundedCornerShape(FmRadius.Input),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accentPrimary,
                            unfocusedBorderColor = palette.divider,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            cursorColor = palette.accentPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_name_input")
                    )

                    OutlinedTextField(
                        value = bioDraft,
                        onValueChange = { if (it.length <= 200) bioDraft = it },
                        minLines = 2,
                        maxLines = 3,
                        label = { Text(if (isArabic) "نبذة قصيرة (اختياري)" else "Bio (optional)") },
                        shape = RoundedCornerShape(FmRadius.Input),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accentPrimary,
                            unfocusedBorderColor = palette.divider,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            cursorColor = palette.accentPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_bio_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                showEditNameDialog = false
                                launchAvatarPicker()
                            },
                            modifier = Modifier.testTag("edit_profile_change_photo_button")
                        ) {
                            Text(
                                text = if (hasAvatar) {
                                    if (isArabic) "تغيير الصورة" else "Change photo"
                                } else {
                                    if (isArabic) "إضافة صورة" else "Add photo"
                                },
                                color = brightCore
                            )
                        }
                        if (hasAvatar) {
                            TextButton(
                                onClick = {
                                    val oldPath = preferences.profileAvatarPath
                                    showEditNameDialog = false
                                    scope.launch {
                                        if (oldPath.isNotBlank()) {
                                            runCatching { File(oldPath).delete() }
                                        }
                                        val synced = onProfileAvatarSync("", "")
                                        feedbackBanner = if (synced) {
                                            if (isArabic) "تم حذف الصورة من التطبيق والموقع" else "Photo removed & synced"
                                        } else {
                                            if (isArabic) "تم حذف الصورة محلياً" else "Photo removed locally"
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("edit_profile_remove_photo_button")
                            ) {
                                Text(text = strings.accountRemovePhoto, color = dangerColor)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveProfile(nameDraft.trim().take(80), username, bioDraft.trim().take(200))
                        feedbackBanner = strings.accountSavedFeedback
                        showEditNameDialog = false
                    },
                    modifier = Modifier.testTag("edit_profile_save_button")
                ) {
                    Text(text = strings.save, color = brightCore)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text(text = strings.close, color = palette.textSecondary)
                }
            }
        )
    }

    // Dialog: Edit Username & Password together
    if (showCredentialsDialog) {
        var currentDraft by remember { mutableStateOf<String?>(null) }
        var passDraft by remember { mutableStateOf("") }
        var inFlight by remember { mutableStateOf(false) }
        var showDraftPass by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showCredentialsDialog = false },
            containerColor = palette.surfaceElevated,
            title = {
                Text(
                    text = strings.accountCredentialsTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = username,
                            onValueChange = {},
                            readOnly = true,
                            singleLine = true,
                            label = { Text(strings.accountUsernameField) },
                            prefix = { Text("@", color = brightCore) },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(FmRadius.Input),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.accentPrimary,
                                unfocusedBorderColor = palette.divider,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary,
                                cursorColor = palette.accentPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("credentials_username_input")
                        )

                        OutlinedTextField(
                            value = passDraft,
                            onValueChange = { passDraft = it },
                            singleLine = true,
                            label = { Text(if (currentDraft == null) strings.accountCurrentPassword else strings.accountNewPassword) },
                            visualTransformation = if (showDraftPass) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                FmPasswordEyeIconButton(
                                    visible = showDraftPass,
                                    onToggle = { showDraftPass = !showDraftPass },
                                    contentDescription = strings.accountPasswordField,
                                    tint = palette.textSecondary,
                                    iconSize = 20.dp,
                                    modifier = Modifier.testTag("credentials_password_visibility_toggle")
                                )
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            shape = RoundedCornerShape(FmRadius.Input),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.accentPrimary,
                                unfocusedBorderColor = palette.divider,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary,
                                cursorColor = palette.accentPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("credentials_password_input")
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !inFlight && passDraft.isNotEmpty(),
                    onClick = {
                        val current = currentDraft
                        if (current == null) {
                            currentDraft = passDraft
                            passDraft = ""
                            showDraftPass = false
                        } else {
                            val newPassword = passDraft
                            passDraft = ""
                            currentDraft = null
                            inFlight = true
                            scope.launch {
                                val changed = onSaveCredentials(current, newPassword)
                                inFlight = false
                                feedbackBanner = if (changed) strings.accountPasswordUpdated else strings.loginErrorInvalid
                                if (changed) showCredentialsDialog = false
                            }
                        }
                    },
                    modifier = Modifier.testTag("credentials_save_button")
                ) {
                    Text(text = if (currentDraft == null) strings.next else strings.save, color = brightCore)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCredentialsDialog = false }) {
                    Text(text = strings.close, color = palette.textSecondary)
                }
            }
        )
    }

    if (showPickerUnavailableDialog) {
        AlertDialog(
            onDismissRequest = { showPickerUnavailableDialog = false },
            containerColor = palette.surfaceElevated,
            title = {
                Text(
                    text = strings.backupGooglePickerUnavailableTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = strings.backupGooglePickerUnavailableBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showPickerUnavailableDialog = false }) {
                    Text(text = strings.done, color = brightCore)
                }
            }
        )
    }

    if (showVaultLockUnavailableDialog) {
        AlertDialog(
            onDismissRequest = { showVaultLockUnavailableDialog = false },
            containerColor = palette.surfaceElevated,
            title = {
                Text(
                    text = if (isArabic) "البصمة أو قفل الشاشة غير متاح" else "Biometric or Screen Lock Unavailable",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = if (isArabic) {
                        "فعّل بصمة الإصبع أو رمز/نمط قفل الشاشة من إعدادات الهاتف أولاً حتى تعمل ميزة قفل الخزنة."
                    } else {
                        "Please enable a fingerprint or screen lock PIN/pattern in your device settings first to use Vault Lock."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showVaultLockUnavailableDialog = false }) {
                    Text(text = strings.done, color = brightCore)
                }
            }
        )
    }
    if (showSignOutAllDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutAllDialog = false },
            containerColor = palette.surfaceElevated,
            title = {
                Text(
                    text = if (isArabic) "تسجيل الخروج من كل الأجهزة؟" else "Sign out everywhere?",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = if (isArabic) {
                        "سيتم إنهاء جلستك على هذا الهاتف وعلى موقع الويب وجميع الأجهزة الأخرى. رسائلك تبقى مشفرة وآمنة."
                    } else {
                        "This closes your session on this phone, the web vault, and all other devices. Your capsules stay safe."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutAllDialog = false
                        onSignOutAllDevices()
                    },
                    modifier = Modifier.testTag("confirm_signout_all_button")
                ) {
                    Text(text = if (isArabic) "خروج من الكل" else "Sign out all", color = dangerColor)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutAllDialog = false }) {
                    Text(text = strings.close, color = palette.textSecondary)
                }
            }
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { if (!deleteInFlight) showDeleteAccountDialog = false },
            containerColor = palette.surfaceElevated,
            title = {
                Text(
                    text = if (isArabic) "تأكيد حذف الحساب نهائياً" else "Confirm Permanent Account Deletion",
                    style = MaterialTheme.typography.titleLarge,
                    color = dangerColor
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isArabic) {
                            "هذا الإجراء يحذف حسابك وإعداداتك وجلساتك من السيرفر ولا يمكن التراجع عنه. أدخل كلمة المرور للتأكيد."
                        } else {
                            "This permanently deletes your account, settings, and sessions from the server. Enter your password to confirm."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                    var showDeletePass by remember { mutableStateOf(false) }
                    OutlinedTextField(
                        value = deletePassDraft,
                        onValueChange = {
                            deletePassDraft = it
                            deleteError = null
                        },
                        singleLine = true,
                        label = { Text(if (isArabic) "كلمة المرور" else "Password") },
                        visualTransformation = if (showDeletePass) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            FmPasswordEyeIconButton(
                                visible = showDeletePass,
                                onToggle = { showDeletePass = !showDeletePass },
                                contentDescription = strings.accountPasswordField,
                                tint = palette.textSecondary,
                                iconSize = 20.dp,
                                modifier = Modifier.testTag("delete_account_password_visibility_toggle")
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = dangerColor,
                            unfocusedBorderColor = palette.divider,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_account_password_input")
                    )
                    if (!deleteError.isNullOrBlank()) {
                        Text(
                            text = deleteError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = dangerColor
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !deleteInFlight && deletePassDraft.isNotEmpty(),
                    onClick = {
                        deleteInFlight = true
                        deleteError = null
                        scope.launch {
                            val res = onDeleteAccount(deletePassDraft)
                            deleteInFlight = false
                            if (res.isSuccess) {
                                showDeleteAccountDialog = false
                                deletePassDraft = ""
                            } else {
                                deleteError = if (isArabic) "كلمة المرور غير صحيحة أو تعذر الحذف" else "Incorrect password or could not delete account"
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    Text(
                        text = if (deleteInFlight) (if (isArabic) "جاري الحذف..." else "Deleting...") else (if (isArabic) "حذف نهائي" else "Delete"),
                        color = dangerColor
                    )
                }
            },
            dismissButton = {
                TextButton(enabled = !deleteInFlight, onClick = { showDeleteAccountDialog = false }) {
                    Text(text = strings.close, color = palette.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun HoldToWipeAccountButton(
    label: String,
    dangerColor: Color,
    reducedMotion: Boolean,
    onHoldComplete: () -> Unit
) {
    val holdProgress = remember { Animatable(0f) }
    val palette = LocalFmPalette.current
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(FmRadius.Pill))
            .background(dangerColor.copy(alpha = 0.11f))
            .border(1.dp, dangerColor.copy(alpha = 0.55f), RoundedCornerShape(FmRadius.Pill))
            .pointerInput(reducedMotion, onHoldComplete) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val job = scope.launch {
                        holdProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = if (reducedMotion) 400 else 1500,
                                easing = LinearEasing
                            )
                        )
                        onHoldComplete()
                        holdProgress.snapTo(0f)
                    }
                    waitForUpOrCancellation()
                    if (job.isActive) {
                        job.cancel()
                        scope.launch {
                            holdProgress.animateTo(0f, tween(180))
                        }
                    }
                }
            }
            .testTag("account_hold_wipe_button"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth(holdProgress.value.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(dangerColor.copy(alpha = 0.85f))
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = FmSpacing.Md)
        ) {
            Icon(
                imageVector = FmIcons.Delete,
                contentDescription = null,
                tint = if (holdProgress.value > 0.45f) Color.White else dangerColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = if (holdProgress.value > 0.45f) Color.White else palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AccountHairlineDivider() {
    val palette = LocalFmPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(palette.divider.copy(alpha = 0.50f))
    )
}

private data class SavedAvatarPayload(
    val localPath: String,
    val dataUrl: String
)

private fun decodeAvatarDataUrl(dataUrl: String): Bitmap? {
    val clean = dataUrl.trim()
    val comma = clean.indexOf(',')
    if (clean.isEmpty() || comma <= 0 || !clean.startsWith("data:image/")) return null
    return runCatching {
        val bytes = Base64.decode(clean.substring(comma + 1), Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
}

private suspend fun persistAvatarPayload(context: Context, uri: Uri): SavedAvatarPayload? =
    withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            var sample = 1
            val maxSourceDim = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxSourceDim / (sample * 2) >= 512) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            // Clean centered 1:1 crop so circular avatars never stretch or distort.
            val cropSide = minOf(decoded.width, decoded.height).coerceAtLeast(1)
            val cropX = ((decoded.width - cropSide) / 2).coerceAtLeast(0)
            val cropY = ((decoded.height - cropSide) / 2).coerceAtLeast(0)
            val squared = if (decoded.width != decoded.height) {
                Bitmap.createBitmap(decoded, cropX, cropY, cropSide, cropSide)
            } else {
                decoded
            }

            // 1. Crisp local cache (up to 512x512).
            val localSize = minOf(cropSide, 512).coerceAtLeast(1)
            val localBitmap = if (squared.width != localSize) {
                Bitmap.createScaledBitmap(squared, localSize, localSize, true)
            } else {
                squared
            }
            val outFile = File(context.filesDir, "profile_avatar.jpg")
            FileOutputStream(outFile).use { fos ->
                localBitmap.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }

            // 2. Compact base64 data URL strictly capped under the /settings 8 KB JSON ceiling
            // so uploads succeed on the live backend and sync straight to the website.
            val maxDataUrlLength = 6000
            var bestDataUrl = ""
            val steps = listOf(
                160 to 78,
                144 to 70,
                128 to 64,
                112 to 58,
                96 to 52,
                88 to 46,
                80 to 40,
                64 to 34,
                56 to 28
            )
            val baos = ByteArrayOutputStream()
            for ((dim, quality) in steps) {
                val targetDim = minOf(dim, localBitmap.width).coerceAtLeast(1)
                val scaled = if (localBitmap.width != targetDim) {
                    Bitmap.createScaledBitmap(localBitmap, targetDim, targetDim, true)
                } else {
                    localBitmap
                }
                baos.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                if (scaled !== localBitmap) scaled.recycle()
                val candidate = "data:image/jpeg;base64," +
                    Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                bestDataUrl = candidate
                if (candidate.length <= maxDataUrlLength) break
            }

            if (localBitmap !== squared) localBitmap.recycle()
            if (squared !== decoded) squared.recycle()
            decoded.recycle()

            if (bestDataUrl.length > maxDataUrlLength) {
                SavedAvatarPayload(outFile.absolutePath, "")
            } else {
                SavedAvatarPayload(outFile.absolutePath, bestDataUrl)
            }
        }.getOrNull()
    }
