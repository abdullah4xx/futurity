package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalAppStrings
import com.example.core.util.DateUtils
import com.example.data.model.CapsuleMessage
import com.example.data.model.DeliveryStatus
import com.example.data.model.MessageSort
import com.example.data.model.MessageType
import com.example.ui.components.FmCard
import com.example.ui.components.FmConfirmDialog
import com.example.ui.components.FmEmptyState
import com.example.ui.components.FmFilterChip
import com.example.ui.components.FmStatusPill
import com.example.ui.theme.FmColors
import com.example.ui.theme.FmIcons
import com.example.ui.theme.FmRadius
import com.example.ui.theme.FmSpacing

@Composable
fun MessagesLibraryScreen(
    messages: List<CapsuleMessage>,
    searchQuery: String,
    statusFilter: DeliveryStatus?,
    typeFilter: MessageType?,
    sort: MessageSort,
    onSearchChange: (String) -> Unit,
    onStatusFilterChange: (DeliveryStatus?) -> Unit,
    onTypeFilterChange: (MessageType?) -> Unit,
    onSortChange: (MessageSort) -> Unit,
    onClearFilters: () -> Unit,
    onOpenMessage: (CapsuleMessage) -> Unit,
    onEditMessage: (CapsuleMessage) -> Unit,
    onDeleteMessage: (CapsuleMessage) -> Unit,
    onCreateMessage: () -> Unit
) {
    val strings = LocalAppStrings.current
    var pendingDelete by remember { mutableStateOf<CapsuleMessage?>(null) }

    val filtered = remember(messages, searchQuery, statusFilter, typeFilter, sort) {
        val q = searchQuery.trim().lowercase()
        val list = messages.filter { msg ->
            val matchesStatus = statusFilter == null || msg.status == statusFilter
            val matchesType = typeFilter == null || msg.type == typeFilter
            val matchesQuery = q.isEmpty() ||
                msg.title.lowercase().contains(q) ||
                (msg.status != DeliveryStatus.UPCOMING && msg.content.lowercase().contains(q)) ||
                (msg.recipientName?.lowercase()?.contains(q) == true)
            matchesStatus && matchesType && matchesQuery
        }
        when (sort) {
            MessageSort.SOONEST -> list.sortedBy { it.deliveryAtMillis }
            MessageSort.LATEST -> list.sortedByDescending { it.deliveryAtMillis }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FmColors.BackgroundPrimary),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(top = FmSpacing.Md)
        ) {
            // Title header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FmSpacing.ScreenHorizontal),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.libraryTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    color = FmColors.TextPrimary
                )
                IconButton(
                    onClick = onCreateMessage,
                    modifier = Modifier.testTag("library_add_button")
                ) {
                    Icon(
                        imageVector = FmIcons.Add,
                        contentDescription = strings.newMessage,
                        tint = FmColors.GoldPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(Modifier.height(FmSpacing.Sm))

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                singleLine = true,
                placeholder = {
                    Text(
                        text = strings.searchPlaceholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = FmColors.TextMuted
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = FmIcons.Search,
                        contentDescription = null,
                        tint = FmColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = { onSearchChange("") },
                            modifier = Modifier.testTag("library_clear_search")
                        ) {
                            Icon(
                                imageVector = FmIcons.Close,
                                contentDescription = strings.clear,
                                tint = FmColors.TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else null,
                shape = RoundedCornerShape(FmRadius.Input),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = FmColors.SurfacePrimary,
                    unfocusedContainerColor = FmColors.SurfacePrimary,
                    focusedBorderColor = FmColors.GoldBorder,
                    unfocusedBorderColor = FmColors.Divider,
                    cursorColor = FmColors.GoldPrimary,
                    focusedTextColor = FmColors.TextPrimary,
                    unfocusedTextColor = FmColors.TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FmSpacing.ScreenHorizontal)
                    .testTag("library_search_input")
            )

            Spacer(Modifier.height(FmSpacing.Xs))

            // Category status tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = FmSpacing.ScreenHorizontal),
                horizontalArrangement = Arrangement.spacedBy(FmSpacing.Xs)
            ) {
                FmFilterChip(
                    label = strings.tabAll,
                    selected = statusFilter == null,
                    onClick = { onStatusFilterChange(null) },
                    testTag = "tab_all"
                )
                FmFilterChip(
                    label = strings.tabUpcoming,
                    selected = statusFilter == DeliveryStatus.UPCOMING,
                    onClick = { onStatusFilterChange(DeliveryStatus.UPCOMING) },
                    testTag = "tab_upcoming"
                )
                FmFilterChip(
                    label = strings.tabDelivered,
                    selected = statusFilter == DeliveryStatus.DELIVERED,
                    onClick = { onStatusFilterChange(DeliveryStatus.DELIVERED) },
                    testTag = "tab_delivered"
                )
                FmFilterChip(
                    label = strings.tabDrafts,
                    selected = statusFilter == DeliveryStatus.DRAFT,
                    onClick = { onStatusFilterChange(DeliveryStatus.DRAFT) },
                    testTag = "tab_drafts"
                )
            }

            // Type filters + sort toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FmSpacing.ScreenHorizontal),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FmFilterChip(
                        label = strings.filterText,
                        selected = typeFilter == MessageType.TEXT,
                        onClick = {
                            onTypeFilterChange(if (typeFilter == MessageType.TEXT) null else MessageType.TEXT)
                        },
                        testTag = "filter_text"
                    )
                    FmFilterChip(
                        label = strings.filterVoice,
                        selected = typeFilter == MessageType.VOICE,
                        onClick = {
                            onTypeFilterChange(if (typeFilter == MessageType.VOICE) null else MessageType.VOICE)
                        },
                        testTag = "filter_voice"
                    )
                }
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(FmRadius.Small))
                        .clickable {
                            onSortChange(if (sort == MessageSort.SOONEST) MessageSort.LATEST else MessageSort.SOONEST)
                        }
                        .padding(horizontal = 8.dp)
                        .testTag("library_sort_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (sort == MessageSort.SOONEST) strings.sortSoonest else strings.sortLatest,
                        style = MaterialTheme.typography.labelSmall,
                        color = FmColors.GoldMuted
                    )
                }
            }

            Spacer(Modifier.height(FmSpacing.Xs))

            if (filtered.isEmpty()) {
                val (emptyTitle, emptyBody) = when {
                    searchQuery.isNotBlank() || typeFilter != null -> strings.emptySearchTitle to strings.emptySearchBody
                    statusFilter == DeliveryStatus.UPCOMING -> strings.emptyUpcomingTitle to strings.emptyUpcomingBody
                    statusFilter == DeliveryStatus.DELIVERED -> strings.emptyDeliveredTitle to strings.emptyDeliveredBody
                    statusFilter == DeliveryStatus.DRAFT -> strings.emptyDraftsTitle to strings.emptyDraftsBody
                    else -> strings.homeEmptyTitle to strings.homeEmptyBody
                }
                FmEmptyState(
                    icon = if (searchQuery.isNotBlank()) FmIcons.Search else FmIcons.Messages,
                    title = emptyTitle,
                    body = emptyBody,
                    actionLabel = if (searchQuery.isNotBlank() || typeFilter != null) strings.clear else strings.newMessage,
                    onAction = if (searchQuery.isNotBlank() || typeFilter != null) onClearFilters else onCreateMessage
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        start = FmSpacing.ScreenHorizontal,
                        end = FmSpacing.ScreenHorizontal,
                        top = FmSpacing.Xs,
                        bottom = FmSpacing.Xl
                    ),
                    verticalArrangement = Arrangement.spacedBy(FmSpacing.Sm)
                ) {
                    items(filtered, key = { it.id }) { msg ->
                        LibraryMessageCard(
                            message = msg,
                            onOpen = { onOpenMessage(msg) },
                            onEdit = { onEditMessage(msg) },
                            onDelete = { pendingDelete = msg }
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { msg ->
        FmConfirmDialog(
            title = strings.deleteMessageTitle,
            body = strings.deleteMessageBody,
            confirmText = strings.delete,
            dismissText = strings.cancel,
            destructive = true,
            onConfirm = {
                onDeleteMessage(msg)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun LibraryMessageCard(
    message: CapsuleMessage,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalAppStrings.current
    var menuExpanded by remember { mutableStateOf(false) }
    val isLocked = message.status == DeliveryStatus.UPCOMING

    FmCard(
        onClick = onOpen,
        contentPadding = PaddingValues(start = FmSpacing.Md, top = FmSpacing.Sm, bottom = FmSpacing.Md, end = 4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("message_card_${message.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (isLocked) FmColors.GoldContainer else FmColors.SurfaceMuted)
                        .border(1.dp, if (isLocked) FmColors.GoldBorder.copy(alpha = 0.5f) else FmColors.Divider, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            message.type == MessageType.VOICE -> FmIcons.Mic
                            isLocked -> FmIcons.Lock
                            message.status == DeliveryStatus.DRAFT -> FmIcons.Draft
                            else -> FmIcons.Delivered
                        },
                        contentDescription = null,
                        tint = if (isLocked) FmColors.GoldPrimary else FmColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(FmSpacing.Sm))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = message.title.ifBlank { strings.personalNote },
                        style = MaterialTheme.typography.titleMedium,
                        color = FmColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = DateUtils.formatDate(message.deliveryAtMillis, strings),
                        style = MaterialTheme.typography.labelSmall,
                        color = FmColors.TextMuted
                    )
                }
                FmStatusPill(status = message.status)
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = FmIcons.More,
                            contentDescription = strings.edit,
                            tint = FmColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = FmColors.SurfaceElevated
                    ) {
                        if (message.status == DeliveryStatus.DRAFT && message.type == MessageType.TEXT) {
                            DropdownMenuItem(
                                text = { Text(strings.edit, color = FmColors.TextPrimary) },
                                onClick = {
                                    menuExpanded = false
                                    onEdit()
                                },
                                leadingIcon = { Icon(FmIcons.Edit, contentDescription = null, tint = FmColors.GoldPrimary) }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(strings.delete, color = FmColors.Error) },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            },
                            leadingIcon = { Icon(FmIcons.Delete, contentDescription = null, tint = FmColors.Error) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(FmSpacing.Xs))
            Text(
                text = when {
                    isLocked -> strings.sealedUntil(DateUtils.formatDate(message.deliveryAtMillis, strings))
                    message.type == MessageType.VOICE -> strings.voiceDuration(
                        DateUtils.formatDuration(message.voiceMeta?.durationSeconds ?: 0)
                    )
                    else -> message.content.ifBlank { "…" }
                },
                style = MaterialTheme.typography.bodySmall,
                color = FmColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = FmSpacing.Sm)
            )
        }
    }
}
