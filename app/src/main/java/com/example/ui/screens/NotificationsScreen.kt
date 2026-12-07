package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminNotification
import com.example.data.model.NotificationType
import com.example.i18n.AppStrings
import com.example.ui.components.AnnouncementDialog
import com.example.ui.theme.AirtelRed
import com.example.ui.theme.AirtelRedSoft
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.StatusActiveGreenBg
import com.example.ui.theme.StatusDutyBlue
import com.example.ui.theme.StatusDutyBlueBg
import com.example.ui.theme.StatusWarningAmber
import com.example.ui.theme.StatusWarningAmberBg
import com.example.util.TimeUtils

@Composable
fun NotificationsScreen(
    notifications: List<AdminNotification>,
    strings: AppStrings,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onSendAnnouncement: (String, String) -> Unit
) {
    var filterType by remember { mutableStateOf<NotificationType?>(null) }
    var showAnnouncementDialog by remember { mutableStateOf(false) }

    val filtered = remember(notifications, filterType) {
        notifications.filter { filterType == null || it.parsedType == filterType }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { showAnnouncementDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = AirtelRed),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(50.dp)
                        .testTag("alerts_new_announcement_button")
                ) {
                    Icon(Icons.Default.Campaign, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.newAnnouncement)
                }

                OutlinedButton(
                    onClick = onMarkAllRead,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("mark_all_read_button")
                ) {
                    Icon(Icons.Default.DoneAll, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.markAllRead)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filterType == null,
                        onClick = { filterType = null },
                        label = { Text("All (${notifications.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AirtelRed,
                            selectedLabelColor = PureWhite
                        )
                    )
                }
                items(NotificationType.entries) { type ->
                    FilterChip(
                        selected = filterType == type,
                        onClick = { filterType = if (filterType == type) null else type },
                        label = { Text(type.name.replace('_', ' ')) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AirtelRed,
                            selectedLabelColor = PureWhite
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.Notifications, contentDescription = null, tint = AirtelRed, modifier = Modifier.size(40.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(strings.noDataAvailable, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        NotificationCard(
                            notification = item,
                            onClick = { if (!item.readFlag) onMarkRead(item.id) }
                        )
                    }
                }
            }
        }
    }

    if (showAnnouncementDialog) {
        AnnouncementDialog(
            strings = strings,
            onDismiss = { showAnnouncementDialog = false },
            onSend = { title, body ->
                onSendAnnouncement(title, body)
                showAnnouncementDialog = false
            }
        )
    }
}

@Composable
private fun NotificationCard(
    notification: AdminNotification,
    onClick: () -> Unit
) {
    val (icon, fg, bg) = when (notification.parsedType) {
        NotificationType.ACCOUNT_ACTIVATED -> Triple(Icons.Default.VerifiedUser, StatusActiveGreen, StatusActiveGreenBg)
        NotificationType.DUTY_START -> Triple(Icons.Default.PlayCircle, StatusDutyBlue, StatusDutyBlueBg)
        NotificationType.DUTY_END -> Triple(Icons.Default.StopCircle, AirtelRed, AirtelRedSoft)
        NotificationType.LONG_STAY_ALERT -> Triple(Icons.Default.Warning, StatusWarningAmber, StatusWarningAmberBg)
        NotificationType.GPS_UNAVAILABLE -> Triple(Icons.Default.GpsOff, AirtelRed, AirtelRedSoft)
        NotificationType.ANNOUNCEMENT -> Triple(Icons.Default.Campaign, StatusDutyBlue, StatusDutyBlueBg)
    }

    val createdMs = notification.createdAt?.toDate()?.time ?: 0L

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (notification.readFlag) PureWhite else ColorTokens.UnreadTint
        ),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (notification.readFlag) 1.dp else 1.5.dp,
                color = if (notification.readFlag) MaterialTheme.colorScheme.outlineVariant else fg.copy(alpha = 0.5f),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = notification.type, tint = fg, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = notification.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (!notification.readFlag) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(AirtelRed)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = notification.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!notification.address.isNullOrBlank() || notification.stayDurationSec != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!notification.address.isNullOrBlank()) {
                            Surface(color = bg, shape = RoundedCornerShape(50.dp)) {
                                Text(
                                    text = notification.address,
                                    color = fg,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        notification.stayDurationSec?.let { sec ->
                            Surface(color = StatusWarningAmberBg, shape = RoundedCornerShape(50.dp)) {
                                Text(
                                    text = TimeUtils.formatDurationSeconds(sec),
                                    color = StatusWarningAmber,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = TimeUtils.formatDateTime(createdMs),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private object ColorTokens {
    val UnreadTint = androidx.compose.ui.graphics.Color(0xFFFFF8F8)
}
