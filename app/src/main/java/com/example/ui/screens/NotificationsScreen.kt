package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.NotificationEntity
import com.example.data.local.NotificationGroup
import com.example.data.local.NotificationPolicy
import com.example.data.local.NotificationSeverity
import com.example.data.local.NotificationType
import com.example.ui.MainViewModel
import com.example.ui.theme.LocalAppColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenTarget: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }

    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val c = LocalAppColors.current

    // Snapshot unread IDs on arrival so the user can still see the small unread dot during this view,
    // while immediately marking visible unread notifications as read in DB so the red badge clears.
    var highlightedUnreadIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    LaunchedEffect(notifications) {
        val unreadIds = notifications.filter { !it.read }.map { it.id }
        if (unreadIds.isNotEmpty()) {
            highlightedUnreadIds = highlightedUnreadIds + unreadIds
            viewModel.markNotificationsRead(unreadIds)
        }
    }

    val nowMillis = remember(notifications) { System.currentTimeMillis() }
    val grouped = remember(notifications, nowMillis) {
        val buckets = linkedMapOf<NotificationGroup, MutableList<NotificationEntity>>(
            NotificationGroup.TODAY to mutableListOf(),
            NotificationGroup.YESTERDAY to mutableListOf(),
            NotificationGroup.EARLIER to mutableListOf(),
        )
        notifications.forEach { item ->
            val group = NotificationPolicy.groupFor(item.createdAt, nowMillis)
            buckets[group]?.add(item)
        }
        buckets.filterValues { it.isNotEmpty() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(c.background)
            .navigationBarsPadding()
            .testTag("notifications_screen"),
    ) {
        // Pinned Top Bar: Back arrow | Title "Notifications" | "Mark all as read"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("notifications_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = c.onBackground,
                )
            }
            Text(
                text = "Notifications",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = c.onBackground,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(
                onClick = {
                    highlightedUnreadIds = emptySet()
                    viewModel.markAllNotificationsRead()
                },
                enabled = notifications.isNotEmpty(),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("notifications_mark_all_read"),
            ) {
                Text(
                    text = "Mark all as read",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (notifications.isNotEmpty()) c.primary else c.mutedText,
                )
            }
        }
        HorizontalDivider(color = c.outline, thickness = 1.dp)

        if (notifications.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(32.dp)
                    .testTag("notifications_empty_state"),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsNone,
                        contentDescription = "No notifications",
                        tint = c.mutedText,
                        modifier = Modifier.size(48.dp),
                    )
                    Text(
                        text = "No notifications",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = c.mutedText,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("notifications_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                grouped.forEach { (group, groupItems) ->
                    item(key = "header_${group.name}") {
                        Text(
                            text = group.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = c.mutedText,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp, start = 2.dp),
                        )
                    }
                    items(groupItems, key = { it.id }) { item ->
                        val isUnreadDotVisible = !item.read || item.id in highlightedUnreadIds
                        SwipeableNotificationCard(
                            item = item,
                            timeLabel = NotificationPolicy.formatNotificationTime(item.createdAt, nowMillis),
                            showUnreadDot = isUnreadDotVisible,
                            onClick = {
                                highlightedUnreadIds = highlightedUnreadIds - item.id
                                onOpenTarget(item.targetRoute)
                            },
                            onDelete = {
                                highlightedUnreadIds = highlightedUnreadIds - item.id
                                viewModel.deleteNotification(item)
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableNotificationCard(
    item: NotificationEntity,
    timeLabel: String,
    showUnreadDot: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = LocalAppColors.current
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart || value == SwipeToDismissBoxValue.StartToEnd) {
                onDelete()
                true
            } else {
                false
            }
        },
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("notification_swipe_${item.id}"),
        backgroundContent = {
            val align = if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) {
                Alignment.CenterStart
            } else {
                Alignment.CenterEnd
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.danger)
                    .padding(horizontal = 20.dp),
                contentAlignment = align,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Delete notification",
                    tint = c.onDanger,
                    modifier = Modifier.size(22.dp),
                )
            }
        },
        content = {
            NotificationCard(
                item = item,
                timeLabel = timeLabel,
                showUnreadDot = showUnreadDot,
                onClick = onClick,
            )
        },
    )
}

@Composable
private fun NotificationCard(
    item: NotificationEntity,
    timeLabel: String,
    showUnreadDot: Boolean,
    onClick: () -> Unit,
) {
    val c = LocalAppColors.current
    val iconSpec = notificationVisualSpec(item, c.success, c.warning, c.danger)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = c.surface,
        border = BorderStroke(1.dp, c.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("notification_card_${item.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(iconSpec.tint.copy(alpha = if (c.isDark) 0.18f else 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = iconSpec.icon,
                    contentDescription = item.title,
                    tint = iconSpec.tint,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = c.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (showUnreadDot) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(c.danger)
                                    .testTag("notification_unread_dot_${item.id}"),
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.mutedText,
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                Text(
                    text = item.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private data class NotificationVisualSpec(
    val icon: ImageVector,
    val tint: Color,
)

private fun notificationVisualSpec(
    item: NotificationEntity,
    successColor: Color,
    warningColor: Color,
    dangerColor: Color,
): NotificationVisualSpec {
    return when (item.type) {
        NotificationType.BACKUP_SUCCESS -> NotificationVisualSpec(Icons.Rounded.CheckCircle, successColor)
        NotificationType.BACKUP_FAILED -> NotificationVisualSpec(Icons.Rounded.ErrorOutline, dangerColor)
        NotificationType.NO_RECENT_BACKUP -> NotificationVisualSpec(Icons.Rounded.CloudOff, warningColor)
        NotificationType.CUSTOMER_REMINDER -> NotificationVisualSpec(Icons.Rounded.NotificationsActive, warningColor)
        NotificationType.STOCK_WARNING -> NotificationVisualSpec(Icons.Rounded.WarningAmber, warningColor)
        else -> {
            val tint = when (item.severity) {
                NotificationSeverity.SUCCESS -> successColor
                NotificationSeverity.ERROR -> dangerColor
                else -> warningColor
            }
            NotificationVisualSpec(Icons.Rounded.NotificationsActive, tint)
        }
    }
}
