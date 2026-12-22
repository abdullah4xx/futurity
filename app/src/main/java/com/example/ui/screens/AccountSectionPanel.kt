package com.example.ui.screens

import android.accounts.AccountManager
import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalReducedMotion
import com.example.core.util.DeleteAuthHelper
import com.example.data.model.AppPreferences
import com.example.data.model.CapsuleMessage
import com.example.data.model.UserAccount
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
    onSaveCredentials: (username: String, password: String) -> Unit,
    onLinkAccount: (email: String, provider: String) -> Unit,
    onUnlinkAccount: () -> Unit,
    onVaultLockToggle: (Boolean) -> Unit,
    onWipeAccountAndData: () -> Unit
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
    val savedPassword = preferences.accountPassword

    val initials = remember(displayName) {
        displayName.trim()
            .split(' ')
            .filter { it.isNotBlank() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifBlank { "FM" }
    }

    val avatarBitmap by produceState<ImageBitmap?>(initialValue = null, preferences.profileAvatarPath) {
        value = withContext(Dispatchers.IO) {
            val path = preferences.profileAvatarPath
            if (path.isNotBlank() && File(path).exists()) {
                runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
            } else {
                null
            }
        }
    }

    var passwordVisible by remember { mutableStateOf(false) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showCredentialsDialog by remember { mutableStateOf(false) }
    var showPickerUnavailableDialog by remember { mutableStateOf(false) }
    var showWipeFallbackDialog by remember { mutableStateOf(false) }

    LaunchedEffect(feedbackBanner) {
        if (feedbackBanner != null) {
            delay(2400L)
            feedbackBanner = null
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val savedPath = persistAvatarThumbnail(context, uri)
                if (savedPath != null) {
                    onProfileAvatarPathChange(savedPath)
                    feedbackBanner = strings.accountSavedFeedback
                }
            }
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

    val legacyWipeAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onWipeAccountAndData()
            feedbackBanner = strings.accountWipedFeedback
        } else {
            feedbackBanner = strings.vaultDeleteAuthFailed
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
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                palette.accentPrimary.copy(alpha = 0.24f),
                                palette.surfaceElevated
                            )
                        )
                    )
                    .border(1.4.dp, brightCore.copy(alpha = 0.78f), CircleShape)
                    .clickable {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    .testTag("account_avatar_button"),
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
                Text(
                    text = "${messages.size} ${strings.accountStatsTotal}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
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
                .clickable { showCredentialsDialog = true }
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
                    savedPassword.isEmpty() -> strings.accountNotSetLabel
                    passwordVisible -> savedPassword
                    else -> "•".repeat(savedPassword.length.coerceIn(6, 12))
                }
                Text(
                    text = passwordDisplay,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Medium,
                        letterSpacing = if (!passwordVisible && savedPassword.isNotEmpty()) 2.sp else 0.sp
                    ),
                    color = if (savedPassword.isNotEmpty()) brightCore else palette.textSecondary.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (savedPassword.isNotEmpty()) {
                    IconButton(
                        onClick = { passwordVisible = !passwordVisible },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("account_password_visibility_toggle")
                    ) {
                        Icon(
                            imageVector = if (passwordVisible) FmIcons.VisibilityOff else FmIcons.Visibility,
                            contentDescription = strings.accountPasswordField,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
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
                    imageVector = FmIcons.ChevronRight,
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
                    onClick = { onVaultLockToggle(!preferences.vaultLockEnabled) }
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
                onCheckedChange = onVaultLockToggle,
                interactionSource = vaultLockInteraction
            )
        }

        Spacer(Modifier.height(FmSpacing.Md))

        // 6. Clean Hold-to-Delete Account pill
        HoldToWipeAccountButton(
            label = strings.accountHoldToDeleteSimple,
            dangerColor = dangerColor,
            reducedMotion = reducedMotion,
            onHoldCompleted = {
                DeleteAuthHelper.authenticateForDelete(
                    context = context,
                    title = strings.accountWipeAuthTitle,
                    subtitle = strings.accountWipeAuthSub,
                    onSuccess = {
                        onWipeAccountAndData()
                        feedbackBanner = strings.accountWipedFeedback
                    },
                    onCancelled = {
                        feedbackBanner = strings.vaultDeleteAuthFailed
                    },
                    onRequestLegacyCredentialIntent = { intent ->
                        legacyWipeAuthLauncher.launch(intent)
                    },
                    onUnavailable = {
                        showWipeFallbackDialog = true
                    }
                )
            }
        )

        Spacer(Modifier.height(FmSpacing.Lg))
    }

    // Dialog: Edit Display Name + Remove Photo
    if (showEditNameDialog) {
        var nameDraft by rememberSaveable { mutableStateOf(displayName) }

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

                    if (preferences.profileAvatarPath.isNotBlank()) {
                        TextButton(
                            onClick = {
                                runCatching { File(preferences.profileAvatarPath).delete() }
                                onProfileAvatarPathChange("")
                            }
                        ) {
                            Text(text = strings.accountRemovePhoto, color = dangerColor)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveProfile(nameDraft, username, preferences.profileBio)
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
        var userDraft by rememberSaveable { mutableStateOf(username) }
        var passDraft by rememberSaveable { mutableStateOf(savedPassword) }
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
                            value = userDraft,
                            onValueChange = { userDraft = it.replace(" ", "") },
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
                            label = { Text(strings.accountPasswordField) },
                            visualTransformation = if (showDraftPass) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(onClick = { showDraftPass = !showDraftPass }) {
                                    Icon(
                                        imageVector = if (showDraftPass) FmIcons.VisibilityOff else FmIcons.Visibility,
                                        contentDescription = strings.accountPasswordField,
                                        tint = palette.textSecondary
                                    )
                                }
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
                    onClick = {
                        onSaveCredentials(userDraft, passDraft)
                        feedbackBanner = strings.accountSavedFeedback
                        showCredentialsDialog = false
                    },
                    modifier = Modifier.testTag("credentials_save_button")
                ) {
                    Text(text = strings.save, color = brightCore)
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

    if (showWipeFallbackDialog) {
        AlertDialog(
            onDismissRequest = { showWipeFallbackDialog = false },
            containerColor = palette.surfaceElevated,
            icon = {
                Icon(
                    imageVector = FmIcons.Warning,
                    contentDescription = null,
                    tint = dangerColor
                )
            },
            title = {
                Text(
                    text = strings.accountWipeAuthTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = strings.accountWipeUnavailableBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showWipeFallbackDialog = false
                        onWipeAccountAndData()
                        feedbackBanner = strings.accountWipedFeedback
                    },
                    modifier = Modifier.testTag("account_wipe_fallback_confirm")
                ) {
                    Text(text = strings.vaultConfirmDeleteAction, color = dangerColor)
                }
            },
            dismissButton = {
                TextButton(onClick = { showWipeFallbackDialog = false }) {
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
    onHoldCompleted: () -> Unit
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
            .pointerInput(reducedMotion) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val fillJob = scope.launch {
                        holdProgress.snapTo(0f)
                        if (reducedMotion) {
                            holdProgress.snapTo(1f)
                        } else {
                            holdProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 1600, easing = LinearEasing)
                            )
                        }
                        onHoldCompleted()
                        holdProgress.snapTo(0f)
                    }
                    waitForUpOrCancellation()
                    if (fillJob.isActive) {
                        fillJob.cancel()
                        scope.launch { holdProgress.animateTo(0f, tween(200)) }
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

private suspend fun persistAvatarThumbnail(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        val rawStream = context.contentResolver.openInputStream(uri) ?: return@withContext null
        val decoded = rawStream.use { BitmapFactory.decodeStream(it) } ?: return@withContext null
        val maxDim = 512
        val scale = minOf(maxDim.toFloat() / decoded.width, maxDim.toFloat() / decoded.height, 1f)
        val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
        val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
        val resized = if (scale < 1f) Bitmap.createScaledBitmap(decoded, targetW, targetH, true) else decoded
        val outFile = File(context.filesDir, "profile_avatar.jpg")
        FileOutputStream(outFile).use { fos ->
            resized.compress(Bitmap.CompressFormat.JPEG, 88, fos)
        }
        if (resized !== decoded) resized.recycle()
        decoded.recycle()
        outFile.absolutePath
    }.getOrNull()
}
