package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.data.model.AccountStatus
import com.example.data.model.UserAccount
import com.example.ui.components.FmCard
import com.example.ui.components.FmConfirmDialog
import com.example.ui.components.FmNoticeBanner
import com.example.ui.components.FmPrimaryButton
import com.example.ui.components.FmSecondaryButton
import com.example.ui.components.FmSectionDivider
import com.example.ui.components.FmTextField
import com.example.ui.components.FmTopBar
import com.example.ui.theme.FmColors
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmRadius
import com.example.ui.theme.FmSpacing

@Composable
fun FamilyScreen(
    activeAccount: UserAccount?,
    members: List<UserAccount>,
    onBack: () -> Unit,
    onSwitchAccount: (UserAccount) -> Unit,
    onAddMember: (displayName: String, username: String, relation: String, password: String) -> Result<UserAccount>,
    onUpdateMember: (id: String, displayName: String, relation: String) -> Result<UserAccount>,
    onSetActive: (id: String, active: Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current

    var showAddDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<UserAccount?>(null) }
    var pendingDeactivate by remember { mutableStateOf<UserAccount?>(null) }

    BackHandler(enabled = true) { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FmColors.BackgroundPrimary)
            .safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FmTopBar(
            title = strings.familyTitle,
            onBack = onBack,
            trailing = {
                IconButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("family_add_button")
                ) {
                    Icon(FmIcons.PersonAdd, contentDescription = strings.addMember, tint = FmColors.GoldPrimary, modifier = Modifier.size(22.dp))
                }
            }
        )
        FmSectionDivider()

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(FmSpacing.ScreenHorizontal, FmSpacing.Md, FmSpacing.ScreenHorizontal, FmSpacing.Xxl),
            verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
        ) {
            item {
                Text(
                    text = strings.familySubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = FmColors.TextSecondary
                )
                Spacer(Modifier.height(FmSpacing.Xs))
            }

            items(members, key = { it.id }) { member ->
                val isCurrent = member.id == activeAccount?.id
                val isActive = member.status == AccountStatus.ACTIVE
                FmCard(
                    goldBorder = isCurrent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(if (isCurrent) FmColors.GoldContainer else FmColors.SurfaceMuted)
                                    .border(1.dp, if (isCurrent) FmColors.GoldBorder else FmColors.Divider, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = member.localizedName(language).take(1).uppercase(),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (isCurrent) FmColors.GoldLight else FmColors.TextSecondary
                                )
                            }
                            Spacer(Modifier.width(FmSpacing.Sm))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = member.localizedName(language),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = FmColors.TextPrimary
                                )
                                Text(
                                    text = "@${member.username} · ${member.localizedRelation(language)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = FmColors.TextSecondary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(FmRadius.Pill))
                                    .background(if (isActive) FmColors.GoldContainer else FmColors.SurfaceMuted)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (isCurrent) strings.activeMemberBadge else if (isActive) strings.activeMemberBadge else strings.inactiveMemberBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isActive) FmColors.GoldLight else FmColors.TextMuted
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(FmSpacing.Xs)
                        ) {
                            if (!isCurrent && isActive) {
                                FmPrimaryButton(
                                    text = strings.switchAccount,
                                    onClick = { onSwitchAccount(member) },
                                    leadingIcon = FmIcons.SwitchAccount,
                                    modifier = Modifier.weight(1.3f),
                                    testTag = "switch_to_${member.username}"
                                )
                            }
                            FmSecondaryButton(
                                text = strings.edit,
                                onClick = { editingMember = member },
                                modifier = Modifier.weight(1f)
                            )
                            if (!isCurrent) {
                                FmSecondaryButton(
                                    text = if (isActive) strings.deactivateMember else strings.reactivateMember,
                                    onClick = {
                                        if (isActive) pendingDeactivate = member
                                        else onSetActive(member.id, true)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(FmSpacing.Xs))
                FmNoticeBanner(text = strings.familyPrivacyNote, icon = FmIcons.Lock)
            }
        }
    }

    if (showAddDialog) {
        MemberFormDialog(
            title = strings.addMember,
            initialName = "",
            initialUsername = "",
            initialRelation = "",
            includeCredentials = true,
            onDismiss = { showAddDialog = false },
            onSubmit = { name, username, relation, password ->
                onAddMember(name, username, relation, password).map { Unit }
            }
        )
    }

    editingMember?.let { member ->
        MemberFormDialog(
            title = strings.editMember,
            initialName = member.displayName,
            initialUsername = member.username,
            initialRelation = member.relation,
            includeCredentials = false,
            onDismiss = { editingMember = null },
            onSubmit = { name, _, relation, _ ->
                onUpdateMember(member.id, name, relation).map { Unit }
            }
        )
    }

    pendingDeactivate?.let { member ->
        FmConfirmDialog(
            title = strings.deactivateTitle(member.localizedName(language)),
            body = strings.deactivateBody,
            confirmText = strings.deactivateMember,
            dismissText = strings.cancel,
            destructive = true,
            onConfirm = {
                onSetActive(member.id, false)
                pendingDeactivate = null
            },
            onDismiss = { pendingDeactivate = null }
        )
    }
}

@Composable
private fun MemberFormDialog(
    title: String,
    initialName: String,
    initialUsername: String,
    initialRelation: String,
    includeCredentials: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (name: String, username: String, relation: String, password: String) -> Result<Unit>
) {
    val strings = LocalAppStrings.current
    var name by remember { mutableStateOf(initialName) }
    var username by remember { mutableStateOf(initialUsername) }
    var relation by remember { mutableStateOf(initialRelation) }
    var password by remember { mutableStateOf("futureme") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FmColors.SurfaceElevated,
        shape = RoundedCornerShape(FmRadius.Dialog),
        title = { Text(title, style = MaterialTheme.typography.headlineMedium, color = FmColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)) {
                FmTextField(value = name, onValueChange = { name = it; error = null }, label = strings.memberDisplayName)
                if (includeCredentials) {
                    FmTextField(value = username, onValueChange = { username = it; error = null }, label = strings.memberUsername)
                    FmTextField(value = password, onValueChange = { password = it }, label = strings.memberPassword)
                }
                FmTextField(value = relation, onValueChange = { relation = it }, label = strings.memberRelation)
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = FmColors.Error)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val res = onSubmit(name, username, relation, password)
                    res.fold(
                        onSuccess = { onDismiss() },
                        onFailure = { ex ->
                            error = if (ex.message == "DUPLICATE_USERNAME") strings.memberErrorDuplicate
                            else strings.memberErrorFields
                        }
                    )
                }
            ) {
                Text(strings.save, color = FmColors.GoldPrimary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel, color = FmColors.TextSecondary)
            }
        }
    )
}
