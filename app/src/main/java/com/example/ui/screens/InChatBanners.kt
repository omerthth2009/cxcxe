package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.InChatSearchFilter
import com.example.data.model.MessageReminder
import com.example.data.model.MessageType
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GlassIconContainer
import com.example.ui.theme.LocalWesalColors

@Composable
fun InChatAdvancedSearchFilterStrip(
    filter: InChatSearchFilter,
    currentUserId: String,
    peerId: String?,
    peerName: String?,
    onUpdateFilter: ((InChatSearchFilter) -> InChatSearchFilter) -> Unit,
    onReset: () -> Unit,
) {
    val glass = LocalWesalColors.current
    val mediaChips = listOf(
        null to "الكل",
        MessageType.AUDIO to "صوتيات",
        MessageType.POLL to "استطلاعات",
    )
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            FilterPillChip(
                label = "مهمة ★",
                selected = filter.importantOnly,
                onClick = { onUpdateFilter { it.copy(importantOnly = !it.importantOnly) } },
            )
        }
        item {
            val senderLabel = when (filter.senderUid) {
                currentUserId -> "مرسل: أنا"
                null -> "المرسل: الكل"
                else -> "مرسل: ${peerName?.take(12) ?: "الطرف"}"
            }
            FilterPillChip(
                label = senderLabel,
                selected = filter.senderUid != null,
                onClick = {
                    val next = when (filter.senderUid) {
                        null -> currentUserId
                        currentUserId -> peerId
                        else -> null
                    }
                    onUpdateFilter { it.copy(senderUid = next) }
                },
            )
        }
        item {
            val dateLabel = when (filter.daysWindow) {
                1 -> "اليوم"
                7 -> "7 أيام"
                else -> "كل التواريخ"
            }
            FilterPillChip(
                label = dateLabel,
                selected = filter.daysWindow != null,
                onClick = {
                    val next = when (filter.daysWindow) {
                        null -> 1
                        1 -> 7
                        else -> null
                    }
                    onUpdateFilter { it.copy(daysWindow = next) }
                },
            )
        }
        items(mediaChips) { (type, label) ->
            FilterPillChip(
                label = label,
                selected = filter.mediaType == type && type != null,
                onClick = { onUpdateFilter { it.copy(mediaType = if (it.mediaType == type) null else type) } },
            )
        }
        if (filter.isActive) {
            item {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = glass.missedCallRed.copy(alpha = 0.14f),
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onReset),
                ) {
                    Text(
                        text = "مسح",
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.missedCallRed,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val glass = LocalWesalColors.current
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else glass.surfaceTierInner,
        border = if (selected) null else BorderStroke(0.8.dp, glass.glassBorderSubtle),
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
fun UnreadReminderBanner(
    reminder: MessageReminder,
    onJumpClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val glass = LocalWesalColors.current
    val isDue = reminder.remindAtMillis <= System.currentTimeMillis()
    val statusLabel = if (isDue) {
        "حان وقت التذكير"
    } else {
        val fmt = java.text.SimpleDateFormat("d MMM • hh:mm a", java.util.Locale("ar"))
        "تذكير مجدول • ${fmt.format(java.util.Date(reminder.remindAtMillis))}"
    }
    val tint = if (isDue) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(glass.canvasSecondary)
            .clickable(onClick = onJumpClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Alarm,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = reminder.previewText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "إغلاق التذكير", modifier = Modifier.size(18.dp))
            }
        }
        androidx.compose.material3.HorizontalDivider(
            thickness = 0.6.dp,
            color = glass.glassBorderSubtle,
        )
    }
}

@Composable
fun SavedMessagesFilterStrip(
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
) {
    val categories = listOf(
        "ALL" to "الكل",
        "LINKS" to "روابط",
        "AUDIO" to "صوتيات",
        "IMPORTANT" to "مهمة ★",
    )
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(categories) { (key, label) ->
            FilterPillChip(
                label = label,
                selected = selectedCategory == key,
                onClick = { onSelectCategory(key) },
            )
        }
    }
}
