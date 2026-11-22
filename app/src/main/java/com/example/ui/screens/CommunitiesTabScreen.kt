package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.Chat
import com.example.data.model.ChatType
import com.example.data.model.DirectoryUser
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GlassGradientButton
import com.example.ui.components.GlassIconContainer
import com.example.ui.components.TopBarOverflowAction
import com.example.ui.components.WesalActionIconButton
import com.example.ui.components.WesalAvatar
import com.example.ui.components.WesalSectionTopBar
import com.example.ui.components.formatChatListTime
import com.example.ui.theme.LocalWesalColors
import com.example.ui.viewmodel.HomeViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunitiesTabScreen(
    viewModel: HomeViewModel,
    onOpenChat: (String) -> Unit,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp,
    createCommunityTrigger: Int = 0,
    joinInviteTrigger: Int = 0,
    toggleSearchTrigger: Int = 0,
    modifier: Modifier = Modifier,
) {
    val glass = LocalWesalColors.current
    val allChats by viewModel.allChats.collectAsStateWithLifecycle()
    val publicChannelsState by viewModel.publicChannels.collectAsStateWithLifecycle()
    val directoryState by viewModel.directoryUsers.collectAsStateWithLifecycle()

    var showSearch by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showCreateGroupSheet by remember { mutableStateOf(false) }
    var showChannelsExplorer by remember { mutableStateOf(false) }
    var showJoinInviteDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = showSearch) {
        showSearch = false
        query = ""
    }

    LaunchedEffect(createCommunityTrigger) {
        if (createCommunityTrigger > 0) showCreateGroupSheet = true
    }
    LaunchedEffect(joinInviteTrigger) {
        if (joinInviteTrigger > 0) showJoinInviteDialog = true
    }
    LaunchedEffect(toggleSearchTrigger) {
        if (toggleSearchTrigger > 0) {
            showSearch = !showSearch
            if (!showSearch) query = ""
        }
    }

    val cleanQuery = query.trim()
    val myGroups = remember(allChats, cleanQuery) {
        allChats.filter {
            it.resolvedType() == ChatType.GROUP &&
                (cleanQuery.isEmpty() || it.displayTitle(viewModel.currentUserId).contains(cleanQuery, ignoreCase = true))
        }
    }
    val myChannels = remember(allChats, cleanQuery) {
        allChats.filter {
            it.resolvedType() == ChatType.CHANNEL &&
                (cleanQuery.isEmpty() || it.displayTitle(viewModel.currentUserId).contains(cleanQuery, ignoreCase = true))
        }
    }
    val myChannelIds = remember(myChannels) { myChannels.map { it.id }.toSet() }
    val discoverChannels = remember(publicChannelsState, myChannelIds, cleanQuery) {
        val list = (publicChannelsState as? UiState.Success)?.data ?: emptyList()
        list.filter {
            it.id !in myChannelIds &&
                (cleanQuery.isEmpty() || it.title.contains(cleanQuery, ignoreCase = true))
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
    ) {
        WesalSectionTopBar(
            title = stringResource(id = R.string.tab_communities),
            searchEnabled = true,
            isSearchExpanded = showSearch,
            onSearchExpandedChange = { showSearch = it },
            searchQuery = query,
            onSearchQueryChange = { query = it },
            searchPlaceholder = "ابحث في المجموعات والقنوات…",
            searchTestTag = "communities_search_input",
            actions = {
                WesalActionIconButton(
                    icon = Icons.Rounded.GroupAdd,
                    contentDescription = "مجموعة جديدة",
                    onClick = { showCreateGroupSheet = true },
                    modifier = Modifier.testTag("communities_new_group_button"),
                )
            },
            overflowActions = listOf(
                TopBarOverflowAction("إنشاء مجموعة", Icons.Rounded.GroupAdd) { showCreateGroupSheet = true },
                TopBarOverflowAction("انضمام برمز دعوة", Icons.Rounded.QrCode2) { showJoinInviteDialog = true },
                TopBarOverflowAction("استكشاف القنوات", Icons.Rounded.Explore) { showChannelsExplorer = true },
            ),
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = bottomPadding + 92.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Hero Quick Actions
            item {
                FrostedGlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    containerColor = glass.glassHigh,
                    elevation = 7.dp,
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_profile_cover_luxury),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alpha = if (glass.isDark) 0.34f else 0.12f,
                            modifier = Modifier.matchParentSize(),
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Transparent,
                                            glass.glassHigh.copy(alpha = if (glass.isDark) 0.90f else 0.85f),
                                        )
                                    )
                                ),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "فضاء المجتمعات والقنوات",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                ) {
                                    Text(
                                        text = "${myGroups.size + myChannels.size} مساحة",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CommunityQuickButton(
                                    icon = Icons.Rounded.GroupAdd,
                                    label = "مجموعة جديدة",
                                    onClick = { showCreateGroupSheet = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("community_new_group_button"),
                                )
                                CommunityQuickButton(
                                    icon = Icons.Rounded.Explore,
                                    label = "استكشاف القنوات",
                                    onClick = { showChannelsExplorer = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("community_explore_channels_button"),
                                )
                            }
                            OutlinedButton(
                                onClick = { showJoinInviteDialog = true },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                            ) {
                                Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(19.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("الانضمام برمز دعوة", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // My Groups Section
            item {
                Text(
                    text = "مجموعاتي (${myGroups.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
            if (myGroups.isEmpty()) {
                item {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        containerColor = glass.glassMedium,
                        onClick = { showCreateGroupSheet = true },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            GlassIconContainer(icon = Icons.Rounded.Group, containerSize = 44.dp, iconSize = 22.dp, shape = CircleShape)
                            Column {
                                Text("لا توجد مجموعات بعد", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("انقر لإنشاء مجموعة مع أصدقائك أو فريقك", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            } else {
                items(myGroups, key = { "grp_${it.id}" }) { group ->
                    CommunityChatCard(
                        chat = group,
                        currentUserId = viewModel.currentUserId,
                        isChannel = false,
                        onClick = { onOpenChat(group.id) },
                    )
                }
            }

            // My Subscribed Channels
            item {
                Text(
                    text = "قنواتي (${myChannels.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
            if (myChannels.isEmpty()) {
                item {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        containerColor = glass.glassMedium,
                        onClick = { showChannelsExplorer = true },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            GlassIconContainer(
                                icon = Icons.Rounded.Campaign,
                                tint = MaterialTheme.colorScheme.secondary,
                                containerSize = 44.dp,
                                iconSize = 22.dp,
                                shape = CircleShape,
                            )
                            Column {
                                Text("لم تشترك في قنوات بعد", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("استكشف القنوات العامة أو أنشئ قناتك الإخبارية", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            } else {
                items(myChannels, key = { "ch_${it.id}" }) { ch ->
                    CommunityChatCard(
                        chat = ch,
                        currentUserId = viewModel.currentUserId,
                        isChannel = true,
                        onClick = { onOpenChat(ch.id) },
                    )
                }
            }

            // Discover Public Channels
            if (discoverChannels.isNotEmpty()) {
                item {
                    Text(
                        text = "قنوات مقترحة للانضمام",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
                items(discoverChannels, key = { "disc_${it.id}" }) { channel ->
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        containerColor = glass.glassHigh,
                        elevation = 3.dp,
                        onClick = { viewModel.subscribeToChannel(channel, onOpenChat) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            GlassIconContainer(
                                icon = Icons.Rounded.Campaign,
                                tint = MaterialTheme.colorScheme.secondary,
                                containerSize = 48.dp,
                                iconSize = 24.dp,
                                shape = CircleShape,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(channel.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${channel.effectiveMemberCount()} مشترك" + (channel.description?.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            TextButton(onClick = { viewModel.subscribeToChannel(channel, onOpenChat) }) {
                                Text("انضمام", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateGroupSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCreateGroupSheet = false },
            containerColor = glass.glassHigh,
        ) {
            var groupTitle by remember { mutableStateOf("") }
            val selectedPeers = remember { mutableStateListOf<DirectoryUser>() }
            val contacts = (directoryState as? UiState.Success)?.data ?: emptyList()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("إنشاء مجموعة جديدة", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = groupTitle,
                    onValueChange = { groupTitle = it.take(60) },
                    label = { Text("اسم المجموعة") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (contacts.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Group,
                        title = "لا توجد جهات اتصال بعد",
                        subtitle = "سيظهر أعضاء وصال هنا لإضافتهم إلى مجموعتك.",
                    )
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp)) {
                        items(contacts, key = { it.uid }) { peer ->
                            val checked = selectedPeers.any { it.uid == peer.uid }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (checked) selectedPeers.removeAll { it.uid == peer.uid }
                                        else selectedPeers.add(peer)
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                WesalAvatar(
                                    name = peer.displayName,
                                    colorIndex = peer.avatarColorIndex.toInt(),
                                    size = 42.dp,
                                    photoBase64 = peer.visiblePhotoBase64(),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(peer.displayName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { add ->
                                        if (add && !checked) selectedPeers.add(peer)
                                        else if (!add) selectedPeers.removeAll { it.uid == peer.uid }
                                    },
                                )
                            }
                            HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.2f))
                        }
                    }
                    GlassGradientButton(
                        text = "إنشاء المجموعة (${selectedPeers.size} أعضاء)",
                        icon = Icons.Rounded.CheckCircle,
                        enabled = groupTitle.isNotBlank() && selectedPeers.isNotEmpty(),
                        onClick = {
                            showCreateGroupSheet = false
                            viewModel.createGroupChat(
                                title = groupTitle,
                                peers = selectedPeers.toList(),
                                onChatReady = onOpenChat,
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (showJoinInviteDialog) {
        var inviteCode by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinInviteDialog = false },
            containerColor = glass.glassHigh,
            title = { Text("الانضمام برمز الدعوة") },
            text = {
                OutlinedTextField(
                    value = inviteCode,
                    onValueChange = { inviteCode = it.take(40) },
                    label = { Text("أدخل رمز الدعوة") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = inviteCode.isNotBlank(),
                    onClick = {
                        val code = inviteCode.trim()
                        showJoinInviteDialog = false
                        viewModel.joinByInviteCode(code, onOpenChat)
                    },
                ) { Text("انضمام") }
            },
            dismissButton = {
                TextButton(onClick = { showJoinInviteDialog = false }) { Text("إلغاء") }
            },
        )
    }

    if (showChannelsExplorer) {
        ChannelsExplorerSheet(
            publicChannelsState = publicChannelsState,
            currentUserId = viewModel.currentUserId,
            onDismiss = { showChannelsExplorer = false },
            onOpenChannel = onOpenChat,
            onSubscribeChannel = { channel -> viewModel.subscribeToChannel(channel, onOpenChat) },
            onJoinByInviteCode = { code -> viewModel.joinByInviteCode(code, onOpenChat) },
            onCreateChannel = { title, desc, handle, isPublic ->
                viewModel.createChannel(title, desc, handle, isPublic, onOpenChat)
            },
        )
    }
}

@Composable
private fun CommunityQuickButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalWesalColors.current
    FrostedGlassSurface(
        shape = RoundedCornerShape(18.dp),
        containerColor = glass.surfaceTierInner,
        elevation = 2.dp,
        onClick = onClick,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            GlassIconContainer(
                icon = icon,
                tint = MaterialTheme.colorScheme.primary,
                containerSize = 30.dp,
                iconSize = 17.dp,
                shape = RoundedCornerShape(10.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun CommunityChatCard(
    chat: Chat,
    currentUserId: String,
    isChannel: Boolean,
    onClick: () -> Unit,
) {
    val glass = LocalWesalColors.current
    val title = chat.displayTitle(currentUserId)
    FrostedGlassSurface(
        shape = RoundedCornerShape(22.dp),
        containerColor = glass.glassHigh,
        elevation = 3.dp,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isChannel) {
                GlassIconContainer(
                    icon = Icons.Rounded.Campaign,
                    tint = MaterialTheme.colorScheme.secondary,
                    containerSize = 50.dp,
                    iconSize = 25.dp,
                    shape = CircleShape,
                )
            } else {
                WesalAvatar(name = title, size = 50.dp, isGroup = true)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(
                        text = formatChatListTime(chat.lastMessageAt ?: chat.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = chat.lastMessageText.ifBlank {
                        if (isChannel) "${chat.effectiveMemberCount()} مشترك" else "${chat.participantIds.size} أعضاء"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
