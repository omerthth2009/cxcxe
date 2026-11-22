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
        MessageType.IMAGE to "صور",
        MessageType.VIDEO to "فيديو",
        MessageType.AUDIO to "صوتيات",
        MessageType.FILE to "ملفات",
        MessageType.POLL to "استطلاعات",
    )
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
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
                    shape = RoundedCornerShape(14.dp),
                    color = glass.missedCallRed.copy(alpha = 0.14f),
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onReset),
                ) {
                    Text(
                        text = "مسح",
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.missedCallRed,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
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
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else glass.glassHigh,
        border = if (selected) null else BorderStroke(1.dp, glass.glassBorderSubtle),
        modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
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
        "حان وقت التذكير ⏰"
    } else {
        val fmt = java.text.SimpleDateFormat("d MMM • hh:mm a", java.util.Locale("ar"))
        "تذكير مجدول • ${fmt.format(java.util.Date(reminder.remindAtMillis))}"
    }
    FrostedGlassSurface(
        shape = RoundedCornerShape(16.dp),
        containerColor = glass.glassHigh,
        elevation = 4.dp,
        onClick = onJumpClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIconContainer(
                icon = Icons.Rounded.Alarm,
                tint = if (isDue) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                containerSize = 32.dp,
                iconSize = 17.dp,
                shape = CircleShape,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDue) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                )
                Text(reminder.previewText, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "إغلاق التذكير", modifier = Modifier.size(18.dp))
            }
        }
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
        "IMAGES" to "صور",
        "AUDIO" to "صوتيات",
        "FILES" to "ملفات",
        "IMPORTANT" to "مهمة ★",
    )
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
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
