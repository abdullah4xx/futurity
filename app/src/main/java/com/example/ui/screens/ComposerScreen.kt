package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.util.DateUtils
import com.example.data.model.AccountStatus
import com.example.data.model.CapsuleMessage
import com.example.data.model.RainIntensity
import com.example.data.model.UserAccount
import com.example.ui.components.FmCard
import com.example.ui.components.FmConfirmDialog
import com.example.ui.components.FmDateTimePickerDialog
import com.example.ui.components.FmPrimaryButton
import com.example.ui.components.FmSecondaryButton
import com.example.ui.components.FmSectionDivider
import com.example.ui.components.FmTextField
import com.example.ui.components.FmTopBar
import com.example.ui.components.GoldenRainMode
import com.example.ui.components.GoldenRainOverlay
import com.example.ui.theme.FmColors
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmRadius
import com.example.ui.theme.FmSpacing

@Composable
fun ComposerScreen(
    existingMessage: CapsuleMessage?,
    activeAccount: UserAccount?,
    familyMembers: List<UserAccount>,
    defaultDateMillis: Long,
    goldenRainEnabled: Boolean,
    intensity: RainIntensity,
    onSave: (title: String, content: String, deliveryAtMillis: Long, recipientId: String?, recipientName: String?, asDraft: Boolean) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current

    var title by rememberSaveable(existingMessage?.id) { mutableStateOf(existingMessage?.title ?: "") }
    var content by rememberSaveable(existingMessage?.id) { mutableStateOf(existingMessage?.content ?: "") }
    var deliveryAtMillis by rememberSaveable(existingMessage?.id) {
        mutableLongStateOf(
            existingMessage?.deliveryAtMillis?.takeIf { it > System.currentTimeMillis() } ?: defaultDateMillis
        )
    }
    var recipientId by rememberSaveable(existingMessage?.id) {
        mutableStateOf(existingMessage?.recipientId ?: activeAccount?.id)
    }

    var contentError by remember { mutableStateOf<String?>(null) }
    var dateError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showRecipientDialog by remember { mutableStateOf(false) }
    var showPreviewDialog by remember { mutableStateOf(false) }
    var showUnsavedDialog by remember { mutableStateOf(false) }
    var savedSuccessDate by remember { mutableStateOf<String?>(null) }

    val hasUnsavedChanges = title != (existingMessage?.title ?: "") || content != (existingMessage?.content ?: "")
    val activeRecipients = remember(familyMembers) {
        familyMembers.filter { it.status == AccountStatus.ACTIVE }
    }
    val selectedRecipient = activeRecipients.firstOrNull { it.id == recipientId }
    val recipientLabel = when {
        selectedRecipient == null || selectedRecipient.id == activeAccount?.id -> strings.recipientSelf
        else -> selectedRecipient.localizedName(language)
    }

    val handleExit: () -> Unit = {
        if (savedSuccessDate != null) {
            onBack()
        } else if (hasUnsavedChanges && (title.isNotBlank() || content.isNotBlank())) {
            showUnsavedDialog = true
        } else {
            onBack()
        }
    }

    BackHandler(enabled = true) { handleExit() }

    if (savedSuccessDate != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(FmColors.BackgroundPrimary),
            contentAlignment = Alignment.Center
        ) {
            GoldenRainOverlay(
                modifier = Modifier.fillMaxSize(),
                mode = GoldenRainMode.SAVE,
                enabled = goldenRainEnabled,
                intensity = intensity,
                burstKey = 1
            )
            Column(
                modifier = Modifier
                    .padding(horizontal = FmSpacing.Xl)
                    .widthIn(max = 420.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(FmColors.GoldContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FmIcons.Check,
                        contentDescription = null,
                        tint = FmColors.GoldPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(Modifier.height(FmSpacing.Lg))
                Text(
                    text = strings.savedSuccessTitle,
                    style = MaterialTheme.typography.displayMedium,
                    color = FmColors.TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(FmSpacing.Sm))
                Text(
                    text = strings.savedSuccessBody(savedSuccessDate!!),
                    style = MaterialTheme.typography.bodyLarge,
                    color = FmColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(FmSpacing.Xl))
                FmPrimaryButton(
                    text = strings.returnHome,
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "composer_return_home"
                )
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FmColors.BackgroundPrimary)
            .safeDrawingPadding()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FmTopBar(
            title = if (existingMessage != null) strings.composerEditTitle else strings.composerNewTitle,
            onBack = handleExit,
            trailing = {
                TextButton(
                    onClick = { showPreviewDialog = true },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("composer_preview_button")
                ) {
                    Text(
                        text = strings.preview,
                        style = MaterialTheme.typography.labelLarge,
                        color = FmColors.GoldPrimary
                    )
                }
            }
        )
        FmSectionDivider()

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = FmSpacing.ScreenHorizontal, vertical = FmSpacing.Md),
            verticalArrangement = Arrangement.spacedBy(FmSpacing.Md)
        ) {
            FmTextField(
                value = title,
                onValueChange = { if (it.length <= 80) title = it },
                label = strings.messageTitleLabel,
                placeholder = strings.messageTitlePlaceholder,
                testTag = "composer_title_input"
            )

            FmTextField(
                value = content,
                onValueChange = {
                    content = it
                    contentError = null
                },
                label = strings.messageContentLabel,
                placeholder = strings.messageContentPlaceholder,
                errorText = contentError,
                singleLine = false,
                minLines = 7,
                maxLines = 18,
                testTag = "composer_content_input"
            )

            Text(
                text = strings.charCount(content.length),
                style = MaterialTheme.typography.labelSmall,
                color = FmColors.TextMuted,
                modifier = Modifier.align(Alignment.End)
            )

            // Delivery date selector
            FmCard(
                onClick = { showDatePicker = true },
                goldBorder = dateError != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("composer_date_selector")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = FmIcons.Calendar,
                        contentDescription = null,
                        tint = FmColors.GoldPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(FmSpacing.Sm))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.deliveryDateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = FmColors.TextMuted
                        )
                        Text(
                            text = "${DateUtils.formatDate(deliveryAtMillis, strings)} · ${DateUtils.formatTime(deliveryAtMillis)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = FmColors.TextPrimary
                        )
                    }
                    Icon(
                        imageVector = FmIcons.ChevronRight,
                        contentDescription = null,
                        tint = FmColors.TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            if (dateError != null) {
                Text(
                    text = dateError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = FmColors.Error
                )
            }

            // Recipient selector
            FmCard(
                onClick = { showRecipientDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("composer_recipient_selector")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = FmIcons.Person,
                        contentDescription = null,
                        tint = FmColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(FmSpacing.Sm))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.recipientLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = FmColors.TextMuted
                        )
                        Text(
                            text = recipientLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = FmColors.TextPrimary
                        )
                    }
                    Icon(
                        imageVector = FmIcons.ChevronRight,
                        contentDescription = null,
                        tint = FmColors.TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.height(FmSpacing.Sm))
        }

        // Action bar
        FmSectionDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .background(FmColors.BackgroundSecondary)
                .padding(horizontal = FmSpacing.ScreenHorizontal, vertical = FmSpacing.Sm),
            horizontalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
        ) {
            FmSecondaryButton(
                text = strings.saveDraftButton,
                onClick = {
                    val recName = selectedRecipient?.takeIf { it.id != activeAccount?.id }?.displayName
                    onSave(title, content, deliveryAtMillis, recipientId, recName, true)
                    onBack()
                },
                modifier = Modifier.weight(1f),
                testTag = "composer_save_draft_button"
            )
            FmPrimaryButton(
                text = strings.scheduleButton,
                onClick = {
                    if (content.isBlank()) {
                        contentError = strings.composerErrorContent
                        return@FmPrimaryButton
                    }
                    if (deliveryAtMillis <= System.currentTimeMillis()) {
                        dateError = strings.composerErrorDate
                        return@FmPrimaryButton
                    }
                    val recName = selectedRecipient?.takeIf { it.id != activeAccount?.id }?.displayName
                    onSave(title, content, deliveryAtMillis, recipientId, recName, false)
                    savedSuccessDate = DateUtils.formatDate(deliveryAtMillis, strings)
                },
                leadingIcon = FmIcons.Send,
                modifier = Modifier.weight(1.2f),
                testTag = "composer_schedule_button"
            )
        }
    }

    if (showDatePicker) {
        FmDateTimePickerDialog(
            initialMillis = deliveryAtMillis,
            onDismiss = { showDatePicker = false },
            onConfirm = { picked ->
                deliveryAtMillis = picked
                dateError = null
                showDatePicker = false
            }
        )
    }

    if (showRecipientDialog) {
        AlertDialog(
            onDismissRequest = { showRecipientDialog = false },
            containerColor = FmColors.SurfaceElevated,
            shape = RoundedCornerShape(FmRadius.Dialog),
            title = { Text(strings.recipientLabel, style = MaterialTheme.typography.headlineMedium, color = FmColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(FmSpacing.Xs)) {
                    activeRecipients.forEach { member ->
                        val isSelf = member.id == activeAccount?.id
                        val label = if (isSelf) strings.recipientSelf else member.localizedName(language)
                        val selected = member.id == recipientId
                        Surface(
                            onClick = {
                                recipientId = member.id
                                showRecipientDialog = false
                            },
                            shape = RoundedCornerShape(FmRadius.Input),
                            color = if (selected) FmColors.GoldContainer else FmColors.SurfacePrimary,
                            border = BorderStroke(1.dp, if (selected) FmColors.GoldBorder else FmColors.Divider),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = FmSpacing.Md, vertical = FmSpacing.Sm),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (selected) FmColors.GoldLight else FmColors.TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Icon(FmIcons.Check, contentDescription = null, tint = FmColors.GoldPrimary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRecipientDialog = false }) {
                    Text(strings.close, color = FmColors.TextSecondary)
                }
            }
        )
    }

    if (showPreviewDialog) {
        AlertDialog(
            onDismissRequest = { showPreviewDialog = false },
            containerColor = FmColors.SurfaceElevated,
            shape = RoundedCornerShape(FmRadius.Dialog),
            title = {
                Text(
                    text = title.ifBlank { strings.personalNote },
                    style = MaterialTheme.typography.headlineMedium,
                    color = FmColors.TextPrimary
                )
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = "${DateUtils.formatDate(deliveryAtMillis, strings)} · $recipientLabel",
                        style = MaterialTheme.typography.labelMedium,
                        color = FmColors.GoldPrimary
                    )
                    Spacer(Modifier.height(FmSpacing.Md))
                    Text(
                        text = content.ifBlank { "…" },
                        style = MaterialTheme.typography.bodyLarge,
                        color = FmColors.TextPrimary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showPreviewDialog = false }) {
                    Text(strings.close, color = FmColors.GoldPrimary)
                }
            }
        )
    }

    if (showUnsavedDialog) {
        FmConfirmDialog(
            title = strings.unsavedTitle,
            body = strings.unsavedBody,
            confirmText = strings.discard,
            dismissText = strings.keepEditing,
            destructive = true,
            secondaryActionText = strings.saveAsDraft,
            onSecondaryAction = {
                showUnsavedDialog = false
                val recName = selectedRecipient?.takeIf { it.id != activeAccount?.id }?.displayName
                onSave(title, content, deliveryAtMillis, recipientId, recName, true)
                onBack()
            },
            onConfirm = {
                showUnsavedDialog = false
                onBack()
            },
            onDismiss = { showUnsavedDialog = false }
        )
    }
}
