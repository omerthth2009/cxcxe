package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.model.GroupActivity
import com.example.data.model.GroupActivityType
import com.example.data.model.RsvpResponse
import com.example.data.model.ScheduleTimeValidator
import com.example.data.model.ScheduleValidationResult
import com.example.data.model.UiState
import com.example.ui.screens.ScheduleDateTimePickersHost
import com.example.ui.theme.LocalWesalColors
import com.example.ui.theme.WesalDimens
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GroupActivitiesBottomSheet(
    activitiesState: UiState<List<GroupActivity>>,
    currentUserId: String,
    isAdmin: Boolean,
    onCreateActivity: (GroupActivityType, String, String, Long?) -> Unit,
    onRsvp: (GroupActivity, RsvpResponse) -> Unit,
    onToggleTask: (GroupActivity) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val glass = LocalWesalColors.current
    var selectedFilter by remember { mutableStateOf<GroupActivityType?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = glass.glassHigh,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = WesalDimens.MaxContentWidth)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "أنشطة ومهام المجموعة",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "تنسيق الفعاليات والإعلانات والمهام المشتركة",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("new_group_activity_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("جديد", fontWeight = FontWeight.Bold)
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                item {
                    val allSel = selectedFilter == null
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (allSel) MaterialTheme.colorScheme.primary else glass.glassLow,
                        border = BorderStroke(1.dp, if (allSel) MaterialTheme.colorScheme.primary else glass.glassBorderSubtle),
                        modifier = Modifier
                            .defaultMinSize(minHeight = WesalDimens.TouchMin)
                            .clip(RoundedCornerShape(WesalDimens.RadiusMd))
                            .clickable { selectedFilter = null },
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "الكل",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (allSel) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                items(GroupActivityType.entries) { type ->
                    val sel = selectedFilter == type
                    Surface(
                        shape = RoundedCornerShape(WesalDimens.RadiusMd),
                        color = if (sel) MaterialTheme.colorScheme.primary else glass.glassLow,
                        border = BorderStroke(0.8.dp, if (sel) MaterialTheme.colorScheme.primary else glass.glassBorderSubtle),
                        modifier = Modifier
                            .defaultMinSize(minHeight = WesalDimens.TouchMin)
                            .clip(RoundedCornerShape(WesalDimens.RadiusMd))
                            .clickable { selectedFilter = type },
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${type.badgeEmoji} ${type.labelAr}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            when (activitiesState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Event,
                        title = "تعذر تحميل الأنشطة",
                        subtitle = activitiesState.message,
                        isError = true,
                    )
                }
                is UiState.Success -> {
                    val filtered = remember(activitiesState.data, selectedFilter) {
                        val list = activitiesState.data
                        if (selectedFilter == null) list
                        else list.filter { it.resolvedType() == selectedFilter }
                    }
                    if (filtered.isEmpty()) {
                        EmptyStatePanel(
                            icon = Icons.Rounded.TaskAlt,
                            title = "لا توجد أنشطة بعد",
                            subtitle = "أنشئ فعالية أو مهمة أو إعلاناً يظهر لجميع أعضاء المجموعة.",
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 16.dp),
                        ) {
                            items(filtered, key = { it.id }) { activity ->
                                GroupActivityCard(
                                    activity = activity,
                                    currentUserId = currentUserId,
                                    canDelete = isAdmin || activity.creatorId == currentUserId,
                                    onRsvp = { resp -> onRsvp(activity, resp) },
                                    onToggleTask = { onToggleTask(activity) },
                                    onDelete = { onDelete(activity.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateGroupActivityDialog(
            onCreate = { type, title, desc, scheduledAt ->
                onCreateActivity(type, title, desc, scheduledAt)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupActivityCard(
    activity: GroupActivity,
    currentUserId: String,
    canDelete: Boolean,
    onRsvp: (RsvpResponse) -> Unit,
    onToggleTask: () -> Unit,
    onDelete: () -> Unit,
) {
    val glass = LocalWesalColors.current
    val actType = activity.resolvedType()
    val tint = when (actType) {
        GroupActivityType.EVENT -> MaterialTheme.colorScheme.primary
        GroupActivityType.ANNOUNCEMENT -> MaterialTheme.colorScheme.secondary
        GroupActivityType.TASK -> MaterialTheme.colorScheme.tertiary
    }
    val icon = when (actType) {
        GroupActivityType.EVENT -> Icons.Rounded.Event
        GroupActivityType.ANNOUNCEMENT -> Icons.Rounded.Campaign
        GroupActivityType.TASK -> Icons.Rounded.TaskAlt
    }

    FrostedGlassSurface(
        shape = RoundedCornerShape(WesalDimens.RadiusLg),
        containerColor = if (actType == GroupActivityType.ANNOUNCEMENT) {
            tint.copy(alpha = 0.08f)
        } else {
            glass.glassMedium
        },
        elevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = tint.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
                            Text(
                                text = actType.labelAr,
                                style = MaterialTheme.typography.labelMedium,
                                color = tint,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Text(
                        text = activity.creatorName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (canDelete) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "حذف النشاط",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            if (actType == GroupActivityType.TASK) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onToggleTask)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (activity.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (activity.completed) "مكتملة" else "تحديد كمكتملة",
                        tint = if (activity.completed) glass.onlinePulse else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activity.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textDecoration = if (activity.completed) TextDecoration.LineThrough else null,
                            color = if (activity.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                        if (!activity.description.isNullOrBlank()) {
                            Text(
                                text = activity.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (activity.completedBy.isNotEmpty()) {
                    Text(
                        text = if (activity.completed) "✓ أُنجزت المهمة" else "${activity.completedBy.size} مشاركاً تابع الإنجاز",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (activity.completed) glass.onlinePulse else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Text(
                    text = activity.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                if (!activity.description.isNullOrBlank()) {
                    Text(
                        text = activity.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            val sched = activity.scheduledAtMillis
            if (sched != null && sched > 0L) {
                val formattedDate = remember(sched) {
                    SimpleDateFormat("EEE d MMM • hh:mm a", Locale("ar")).format(Date(sched))
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.labelMedium,
                        color = tint,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            if (actType == GroupActivityType.EVENT) {
                val myChoice = activity.rsvps[currentUserId]
                val goingCount = activity.rsvps.values.count { it == RsvpResponse.GOING.name }
                val maybeCount = activity.rsvps.values.count { it == RsvpResponse.MAYBE.name }
                val declinedCount = activity.rsvps.values.count { it == RsvpResponse.DECLINED.name }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RsvpResponse.entries.forEach { resp ->
                        val selected = myChoice == resp.name
                        val count = when (resp) {
                            RsvpResponse.GOING -> goingCount
                            RsvpResponse.MAYBE -> maybeCount
                            RsvpResponse.DECLINED -> declinedCount
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else glass.glassLow,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else glass.glassBorderSubtle,
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = WesalDimens.TouchMin)
                                .clip(RoundedCornerShape(WesalDimens.RadiusMd))
                                .clickable { onRsvp(resp) },
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (count > 0) "${resp.labelAr} ($count)" else resp.labelAr,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateGroupActivityDialog(
    onCreate: (GroupActivityType, String, String, Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    val glass = LocalWesalColors.current
    var selectedType by remember { mutableStateOf(GroupActivityType.EVENT) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var scheduleOptionIndex by remember { mutableStateOf(0) }
    var useCustomEventTime by remember { mutableStateOf(false) }
    var customEventMillis by remember { mutableStateOf(System.currentTimeMillis() + 3_600_000L) }
    var eventTimeError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val previewFmt = remember { SimpleDateFormat("EEE d MMM • hh:mm a", Locale("ar")) }

    val scheduleOptions = remember {
        listOf(
            "اليوم (+3 ساعات)" to 3L * 3_600_000L,
            "غداً نفس الوقت" to 24L * 3_600_000L,
            "بعد أسبوع" to 7L * 86_400_000L,
            "بدون وقت محدد" to 0L,
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glass.glassHigh,
        title = { Text("إضافة نشاط للمجموعة") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GroupActivityType.entries.forEach { t ->
                        val sel = selectedType == t
                        Surface(
                            shape = RoundedCornerShape(WesalDimens.RadiusMd),
                            color = if (sel) MaterialTheme.colorScheme.primary else glass.glassLow,
                            modifier = Modifier
                                .defaultMinSize(minHeight = WesalDimens.TouchMin)
                                .clip(RoundedCornerShape(WesalDimens.RadiusMd))
                                .clickable { selectedType = t },
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${t.badgeEmoji} ${t.labelAr}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(100) },
                    label = { Text("العنوان") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("group_activity_title_input"),
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(400) },
                    label = { Text("التفاصيل (اختياري)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (selectedType == GroupActivityType.EVENT) {
                    Text(
                        text = "توقيت الفعالية",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        scheduleOptions.forEachIndexed { idx, (label, _) ->
                            val sel = !useCustomEventTime && scheduleOptionIndex == idx
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else glass.glassLow,
                                border = BorderStroke(
                                    1.dp,
                                    if (sel) MaterialTheme.colorScheme.primary else glass.glassBorderSubtle,
                                ),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = WesalDimens.TouchMin)
                                    .clip(RoundedCornerShape(WesalDimens.RadiusMd))
                                    .clickable {
                                        useCustomEventTime = false
                                        scheduleOptionIndex = idx
                                        eventTimeError = null
                                    },
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(WesalDimens.RadiusMd),
                            color = if (useCustomEventTime) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else glass.glassLow,
                            border = BorderStroke(
                                1.dp,
                                if (useCustomEventTime) MaterialTheme.colorScheme.primary else glass.glassBorderSubtle,
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = WesalDimens.TouchMin)
                                .clip(RoundedCornerShape(WesalDimens.RadiusMd))
                                .clickable {
                                    eventTimeError = null
                                    showDatePicker = true
                                }
                                .testTag("group_event_custom_datetime_button"),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (useCustomEventTime) previewFmt.format(Date(customEventMillis)) else "📅 تاريخ ووقت مخصص",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (useCustomEventTime) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (useCustomEventTime) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        }
                    }
                    if (!eventTimeError.isNullOrBlank()) {
                        Text(
                            text = eventTimeError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = {
                    val deltaMs = scheduleOptions.getOrNull(scheduleOptionIndex)?.second ?: 0L
                    val scheduledAt = if (selectedType == GroupActivityType.EVENT) {
                        if (useCustomEventTime) {
                            when (val check = ScheduleTimeValidator.validateFutureTime(customEventMillis)) {
                                is ScheduleValidationResult.Valid -> customEventMillis
                                is ScheduleValidationResult.Invalid -> {
                                    eventTimeError = check.message
                                    return@TextButton
                                }
                            }
                        } else if (deltaMs > 0L) {
                            System.currentTimeMillis() + deltaMs
                        } else null
                    } else null
                    onCreate(selectedType, title.trim(), description.trim(), scheduledAt)
                },
                modifier = Modifier.testTag("create_group_activity_confirm"),
            ) {
                Text("نشر")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )

    if (showDatePicker || showTimePicker) {
        ScheduleDateTimePickersHost(
            initialMillis = customEventMillis,
            showDatePicker = showDatePicker,
            showTimePicker = showTimePicker,
            onDatePicked = { dateUtcMillis ->
                val baseCal = Calendar.getInstance().apply { timeInMillis = customEventMillis }
                val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = dateUtcMillis }
                baseCal.set(
                    utcCal.get(Calendar.YEAR),
                    utcCal.get(Calendar.MONTH),
                    utcCal.get(Calendar.DAY_OF_MONTH),
                )
                customEventMillis = baseCal.timeInMillis
                showDatePicker = false
                showTimePicker = true
            },
            onTimePicked = { hour, minute ->
                val cal = Calendar.getInstance().apply {
                    timeInMillis = customEventMillis
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                customEventMillis = cal.timeInMillis
                useCustomEventTime = true
                showTimePicker = false
                when (val check = ScheduleTimeValidator.validateFutureTime(customEventMillis)) {
                    is ScheduleValidationResult.Valid -> eventTimeError = null
                    is ScheduleValidationResult.Invalid -> eventTimeError = check.message
                }
            },
            onDismissDate = { showDatePicker = false },
            onDismissTime = { showTimePicker = false },
        )
    }
}
