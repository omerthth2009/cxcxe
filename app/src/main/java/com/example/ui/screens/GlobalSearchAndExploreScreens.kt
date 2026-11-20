package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Chat
import com.example.data.model.ChatType
import com.example.data.model.CustomFolder
import com.example.data.model.DirectoryUser
import com.example.data.model.UiState
import com.example.ui.components.AuroraGlassBackground
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GlassGradientButton
import com.example.ui.components.GlassIconContainer
import com.example.ui.components.WesalAvatar
import com.example.ui.components.formatChatListTime
import com.example.ui.theme.LocalWesalColors
import com.example.ui.viewmodel.GlobalSearchViewModel
import com.example.ui.viewmodel.SearchCategoryFilter
import com.example.ui.viewmodel.SearchTimeFilter
import java.util.UUID

@Composable
fun GlobalSearchScreen(
    viewModel: GlobalSearchViewModel,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
    onStartDirectChat: (DirectoryUser) -> Unit,
    onSubscribeChannel: (Chat) -> Unit,
) {
    val glass = LocalWesalColors.current
    val query by viewModel.query.collectAsStateWithLifecycle()
    val category by viewModel.category.collectAsStateWithLifecycle()
    val timeFilter by viewModel.timeFilter.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()

    BackHandler(onBack = onBack)

    AuroraGlassBackground {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = Color.Transparent,
            topBar = {
                FrostedGlassSurface(
                    shape = RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp),
                    containerColor = glass.glassHigh,
                    elevation = 8.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(bottom = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 64.dp)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع", modifier = Modifier.size(24.dp))
                            }
                            FrostedGlassSurface(
                                shape = RoundedCornerShape(22.dp),
                                containerColor = glass.glassLow,
                                elevation = 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                        if (query.isEmpty()) {
                                            Text(
                                                text = "ابحث عن رسائل، قنوات، أو @معرّف…",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        BasicTextField(
                                            value = query,
                                            onValueChange = viewModel::updateQuery,
                                            singleLine = true,
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                    if (query.isNotEmpty()) {
                                        IconButton(onClick = { viewModel.updateQuery("") }, modifier = Modifier.size(36.dp)) {
                                            Icon(Icons.Rounded.Close, contentDescription = "مسح", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(SearchCategoryFilter.entries) { cat ->
                                val selected = category == cat
                                FrostedGlassSurface(
                                    shape = RoundedCornerShape(18.dp),
                                    containerColor = if (selected) MaterialTheme.colorScheme.primary else glass.glassMedium,
                                    elevation = if (selected) 4.dp else 0.dp,
                                    onClick = { viewModel.selectCategory(cat) },
                                ) {
                                    Text(
                                        text = cat.labelAr,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(SearchTimeFilter.entries) { tf ->
                                val selected = timeFilter == tf
                                FrostedGlassSurface(
                                    shape = RoundedCornerShape(14.dp),
                                    containerColor = if (selected) MaterialTheme.colorScheme.secondary.copy(alpha = 0.20f) else glass.glassLow,
                                    elevation = 0.dp,
                                    onClick = { viewModel.selectTimeFilter(tf) },
                                ) {
                                    Text(
                                        text = tf.labelAr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }

                        if (results.isSearchingMessages) {
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val showChats = category == SearchCategoryFilter.ALL || category == SearchCategoryFilter.CHATS
                val showChannels = category == SearchCategoryFilter.ALL || category == SearchCategoryFilter.CHANNELS
                val showContacts = category == SearchCategoryFilter.ALL || category == SearchCategoryFilter.CONTACTS
                val showMessages = category in setOf(
                    SearchCategoryFilter.ALL,
                    SearchCategoryFilter.MESSAGES,
                    SearchCategoryFilter.MEDIA,
                    SearchCategoryFilter.FILES,
                    SearchCategoryFilter.LINKS,
                )

                if (showChats && results.matchingChats.isNotEmpty()) {
                    item {
                        SectionLabel("الدردشات والمجموعات (${results.matchingChats.size})")
                    }
                    items(results.matchingChats, key = { "gs_chat_${it.id}" }) { chat ->
                        FrostedGlassSurface(
                            shape = RoundedCornerShape(20.dp),
                            containerColor = glass.glassHigh,
                            elevation = 3.dp,
                            onClick = { onOpenChat(chat.id) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                WesalAvatar(
                                    name = chat.displayTitle(viewModel.currentUserId),
                                    size = 46.dp,
                                    isGroup = chat.resolvedType() != ChatType.DIRECT,
                                    isSavedMessages = chat.peerId(viewModel.currentUserId) == null && chat.resolvedType() == ChatType.DIRECT,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = chat.displayTitle(viewModel.currentUserId),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = chat.lastMessageText.ifBlank { "محادثة على وصال" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = formatChatListTime(chat.lastMessageAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                if (showChannels && results.matchingChannels.isNotEmpty()) {
                    item {
                        SectionLabel("القنوات العامة (${results.matchingChannels.size})")
                    }
                    items(results.matchingChannels, key = { "gs_chan_${it.id}" }) { channel ->
                        val isMember = viewModel.currentUserId in channel.participantIds
                        FrostedGlassSurface(
                            shape = RoundedCornerShape(20.dp),
                            containerColor = glass.glassHigh,
                            elevation = 3.dp,
                            onClick = {
                                if (isMember) onOpenChat(channel.id) else onSubscribeChannel(channel)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                GlassIconContainer(
                                    icon = Icons.Rounded.Campaign,
                                    containerSize = 46.dp,
                                    iconSize = 24.dp,
                                    shape = CircleShape,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(channel.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "@${channel.channelHandle ?: "channel"} • ${channel.effectiveMemberCount()} مشترك",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Text(
                                    text = if (isMember) "فتح" else "اشتراك",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                if (showContacts && results.matchingContacts.isNotEmpty()) {
                    item {
                        SectionLabel("الأشخاص (${results.matchingContacts.size})")
                    }
                    items(results.matchingContacts, key = { "gs_user_${it.uid}" }) { person ->
                        FrostedGlassSurface(
                            shape = RoundedCornerShape(20.dp),
                            containerColor = glass.glassMedium,
                            elevation = 2.dp,
                            onClick = { onStartDirectChat(person) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                WesalAvatar(
                                    name = person.displayName,
                                    colorIndex = person.avatarColorIndex.toInt(),
                                    size = 44.dp,
                                    online = person.online && person.showOnlineStatus,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(person.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    val sub = if (!person.username.isNullOrBlank()) "@${person.username} • ${person.about}" else person.about
                                    Text(
                                        text = sub.ifBlank { "مستخدم على وصال" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                if (showMessages && results.matchingMessages.isNotEmpty()) {
                    item {
                        SectionLabel("الرسائل المطابقة (${results.matchingMessages.size})")
                    }
                    items(results.matchingMessages, key = { (c, m) -> "gs_msg_${c.id}_${m.id}" }) { (chat, msg) ->
                        FrostedGlassSurface(
                            shape = RoundedCornerShape(20.dp),
                            containerColor = glass.glassHigh,
                            elevation = 3.dp,
                            onClick = { onOpenChat(chat.id) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = chat.displayTitle(viewModel.currentUserId),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = formatChatListTime(msg.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = "${msg.senderName}: ${msg.text.ifBlank { msg.fileName ?: msg.pollQuestion ?: "مرفق" }}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                val isAllEmpty = results.matchingChats.isEmpty() &&
                    results.matchingChannels.isEmpty() &&
                    results.matchingContacts.isEmpty() &&
                    results.matchingMessages.isEmpty()
                if (isAllEmpty && !results.isSearchingMessages) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Search,
                            title = if (query.isBlank()) "ابدأ بالبحث الشامل" else "لا توجد نتائج مطابقة",
                            subtitle = if (query.isBlank()) "اكتب اسم محادثة، @معرّف قناة، اسم مستخدم، أو أي كلمة داخل الرسائل" else "جرّب تغيير عبارة البحث أو إزالة الفلاتر الزمنية",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelsExplorerSheet(
    publicChannelsState: UiState<List<Chat>>,
    currentUserId: String,
    onDismiss: () -> Unit,
    onOpenChannel: (String) -> Unit,
    onSubscribeChannel: (Chat) -> Unit,
    onJoinByInviteCode: (String) -> Unit,
    onCreateChannel: (title: String, description: String, handle: String, publicChannel: Boolean) -> Unit,
) {
    val glass = LocalWesalColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var createMode by remember { mutableStateOf(false) }
    var inviteCode by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var handle by remember { mutableStateOf("") }
    var isPublic by remember { mutableStateOf(true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = glass.glassHigh,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlassIconContainer(icon = Icons.Rounded.Campaign, containerSize = 42.dp, iconSize = 22.dp)
                    Text(
                        text = if (createMode) "إنشاء قناة جديدة" else "استكشاف القنوات والانضمام",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                TextButton(onClick = { createMode = !createMode }) {
                    Text(if (createMode) "استعراض القنوات" else "قناة جديدة")
                }
            }

            if (createMode) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("اسم القناة") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it.take(36) },
                    label = { Text("معرّف القناة (بالإنجليزية مثلاً tech_news)") },
                    prefix = { Text("@") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(240) },
                    label = { Text("وصف القناة") },
                    maxLines = 3,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                FrostedGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    containerColor = glass.glassMedium,
                    elevation = 1.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("قناة عامة قابلة للاكتشاف", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("تظهر لجميع المستخدمين في دليل القنوات", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Switch(checked = isPublic, onCheckedChange = { isPublic = it })
                    }
                }
                GlassGradientButton(
                    text = "إنشاء القناة الآن",
                    icon = Icons.Rounded.Campaign,
                    enabled = title.isNotBlank(),
                    onClick = {
                        onCreateChannel(title, description, handle, isPublic)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                // Invite code join box
                FrostedGlassSurface(
                    shape = RoundedCornerShape(20.dp),
                    containerColor = glass.glassMedium,
                    elevation = 2.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("الانضمام عبر رمز دعوة مجموعة أو قناة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = inviteCode,
                                onValueChange = { inviteCode = it.take(40) },
                                placeholder = { Text("أدخل الرمز مثل CHN_...") },
                                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f),
                            )
                            GlassGradientButton(
                                text = "انضمام",
                                enabled = inviteCode.isNotBlank(),
                                onClick = {
                                    onJoinByInviteCode(inviteCode.trim())
                                    onDismiss()
                                },
                            )
                        }
                    }
                }

                Text("القنوات العامة المميزة", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)

                when (publicChannelsState) {
                    is UiState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    is UiState.Error -> Text(publicChannelsState.message, color = MaterialTheme.colorScheme.error)
                    is UiState.Success -> {
                        if (publicChannelsState.data.isEmpty()) {
                            EmptyStatePanel(
                                icon = Icons.Rounded.Campaign,
                                title = "لا توجد قنوات عامة بعد",
                                subtitle = "كن أول من ينشئ قناة عامة لمشاركة الأخبار والمحتوى على وصال!",
                                actionLabel = "إنشاء قناة جديدة",
                                actionIcon = Icons.Rounded.Add,
                                onActionClick = { createMode = true },
                            )
                        } else {
                            publicChannelsState.data.forEach { channel ->
                                val isSubscribed = currentUserId in channel.participantIds
                                FrostedGlassSurface(
                                    shape = RoundedCornerShape(18.dp),
                                    containerColor = glass.glassMedium,
                                    elevation = 2.dp,
                                    onClick = {
                                        if (isSubscribed) onOpenChannel(channel.id) else onSubscribeChannel(channel)
                                        onDismiss()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        GlassIconContainer(
                                            icon = Icons.Rounded.Campaign,
                                            containerSize = 46.dp,
                                            iconSize = 23.dp,
                                            shape = CircleShape,
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(channel.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = "@${channel.channelHandle ?: "wesal"} • ${channel.effectiveMemberCount()} مشترك",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            if (!channel.description.isNullOrBlank()) {
                                                Text(
                                                    text = channel.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    if (isSubscribed) MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
                                                    else MaterialTheme.colorScheme.primary
                                                )
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                        ) {
                                            Text(
                                                text = if (isSubscribed) "مشترك" else "اشتراك",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (isSubscribed) MaterialTheme.colorScheme.primary else Color.White,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomFoldersManagerSheet(
    folders: List<CustomFolder>,
    allChats: List<Chat>,
    currentUserId: String,
    onSaveFolders: (List<CustomFolder>) -> Unit,
    onDismiss: () -> Unit,
) {
    val glass = LocalWesalColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val workingFolders = remember(folders) { mutableStateListOf<CustomFolder>().apply { addAll(folders) } }
    var creatingNew by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    val selectedChatIds = remember { mutableStateListOf<String>() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = glass.glassHigh,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlassIconContainer(icon = Icons.Rounded.Folder, containerSize = 42.dp, iconSize = 22.dp)
                    Text("مجلدات الدردشة المخصصة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { creatingNew = !creatingNew }) {
                    Text(if (creatingNew) "عرض المجلدات" else "+ مجلد جديد")
                }
            }

            if (creatingNew) {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it.take(30) },
                    label = { Text("اسم المجلد (مثلاً: العمل، العائلة)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("اختر المحادثات المضمنة (${selectedChatIds.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                allChats.forEach { chat ->
                    val checked = chat.id in selectedChatIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                if (checked) selectedChatIds.remove(chat.id) else selectedChatIds.add(chat.id)
                            }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { if (it) selectedChatIds.add(chat.id) else selectedChatIds.remove(chat.id) },
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(chat.displayTitle(currentUserId), style = MaterialTheme.typography.titleSmall)
                    }
                    HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.2f))
                }
                GlassGradientButton(
                    text = "إضافة المجلد",
                    icon = Icons.Rounded.Check,
                    enabled = newFolderName.isNotBlank(),
                    onClick = {
                        workingFolders.add(
                            CustomFolder(
                                id = "fld_${UUID.randomUUID().toString().take(8)}",
                                name = newFolderName.trim(),
                                chatIds = selectedChatIds.toList(),
                            )
                        )
                        newFolderName = ""
                        selectedChatIds.clear()
                        creatingNew = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                if (workingFolders.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Folder,
                        title = "لا توجد مجلدات مخصصة",
                        subtitle = "أنشئ مجلدات مثل العمل أو الدراسة لتنظيم محادثاتك كما في تيليجرام",
                        actionLabel = "إنشاء أول مجلد",
                        actionIcon = Icons.Rounded.Add,
                        onActionClick = { creatingNew = true },
                    )
                } else {
                    workingFolders.forEachIndexed { idx, folder ->
                        FrostedGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            containerColor = glass.glassMedium,
                            elevation = 2.dp,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                GlassIconContainer(icon = Icons.Rounded.Folder, containerSize = 40.dp, iconSize = 20.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(folder.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${folder.chatIds.size} محادثات", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { workingFolders.removeAt(idx) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "حذف المجلد", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                GlassGradientButton(
                    text = "حفظ المجلدات",
                    icon = Icons.Rounded.Check,
                    onClick = {
                        onSaveFolders(workingFolders.toList())
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
