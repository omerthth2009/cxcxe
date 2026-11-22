package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.AddIcCall
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.CallRecord
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.DirectoryUser
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GlassIconContainer
import com.example.ui.components.GlassSkeletonList
import com.example.ui.components.TopBarOverflowAction
import com.example.ui.components.WesalActionIconButton
import com.example.ui.components.WesalAvatar
import com.example.ui.components.WesalSectionTopBar
import com.example.ui.components.formatChatListTime
import com.example.ui.components.formatDurationSeconds
import com.example.ui.theme.LocalWesalColors
import com.example.ui.viewmodel.CallFilter
import com.example.ui.viewmodel.CallsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallsTabScreen(
    viewModel: CallsViewModel,
    onStartCall: (String) -> Unit,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp,
    newCallTrigger: Int,
    onShowMessage: (String) -> Unit,
    toggleSearchTrigger: Int = 0,
    onOpenContactInfo: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val callsState by viewModel.filteredCallsState.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val directoryMap by viewModel.directoryMap.collectAsStateWithLifecycle()
    val glass = LocalWesalColors.current
    var showNewCallSheet by remember { mutableStateOf(false) }
    var showCallSearch by remember { mutableStateOf(false) }
    var callSearchQuery by remember { mutableStateOf("") }

    BackHandler(enabled = showCallSearch) {
        showCallSearch = false
        callSearchQuery = ""
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            onShowMessage(msg)
        }
    }

    LaunchedEffect(newCallTrigger) {
        if (newCallTrigger > 0) {
            showNewCallSheet = true
        }
    }
    LaunchedEffect(toggleSearchTrigger) {
        if (toggleSearchTrigger > 0) {
            showCallSearch = !showCallSearch
            if (!showCallSearch) callSearchQuery = ""
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
    ) {
        WesalSectionTopBar(
            title = stringResource(id = R.string.tab_calls),
            searchEnabled = true,
            isSearchExpanded = showCallSearch,
            onSearchExpandedChange = { showCallSearch = it },
            searchQuery = callSearchQuery,
            onSearchQueryChange = { callSearchQuery = it },
            searchPlaceholder = "ابحث في سجل المكالمات…",
            searchTestTag = "calls_search_input",
            actions = {
                WesalActionIconButton(
                    icon = Icons.Rounded.AddIcCall,
                    contentDescription = "مكالمة جديدة",
                    onClick = { showNewCallSheet = true },
                    modifier = Modifier.testTag("calls_new_call_button"),
                )
            },
            overflowActions = listOf(
                TopBarOverflowAction("مكالمة جديدة", Icons.Rounded.AddIcCall) {
                    showNewCallSheet = true
                },
                TopBarOverflowAction(
                    label = if (selectedFilter == CallFilter.MISSED) "عرض كل المكالمات" else "المكالمات الفائتة فقط",
                    icon = Icons.AutoMirrored.Rounded.CallMissed,
                ) {
                    viewModel.selectFilter(if (selectedFilter == CallFilter.MISSED) CallFilter.ALL else CallFilter.MISSED)
                },
            ),
        )
        // Quick-Dial Contacts Strip
        if (contacts.isNotEmpty()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(contacts.take(10), key = { "quick_${it.uid}" }) { peer ->
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        containerColor = glass.glassHigh,
                        elevation = 3.dp,
                        onClick = {
                            viewModel.startCallWithPeer(peer.uid, peer.displayName, CallType.AUDIO, onStartCall)
                        },
                        modifier = Modifier.width(86.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            WesalAvatar(
                                name = peer.displayName,
                                colorIndex = peer.avatarColorIndex.toInt(),
                                size = 48.dp,
                                online = peer.online && peer.showOnlineStatus,
                                photoBase64 = peer.visiblePhotoBase64(),
                            )
                            Text(
                                text = peer.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // All 6 Call Filter Pills
        val filters = listOf(
            CallFilter.ALL to "الكل",
            CallFilter.MISSED to "فائتة",
            CallFilter.INCOMING to "واردة",
            CallFilter.OUTGOING to "صادرة",
            CallFilter.AUDIO to "صوتية",
            CallFilter.VIDEO to "مرئية",
        )
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("calls_filter_row"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(filters) { (filter, label) ->
                val selected = selectedFilter == filter
                Box(
                    modifier = Modifier
                        .then(
                            if (selected) {
                                Modifier.shadow(
                                    elevation = 8.dp,
                                    shape = RoundedCornerShape(20.dp),
                                    ambientColor = glass.emeraldGlow.copy(alpha = 0.4f),
                                    spotColor = glass.emeraldGlow.copy(alpha = 0.4f),
                                )
                            } else Modifier
                        )
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (selected) Brush.linearGradient(listOf(glass.sentBubbleStart, glass.sentBubbleEnd))
                            else Brush.linearGradient(listOf(glass.surfaceTierInner, glass.glassMedium))
                        )
                        .border(
                            width = 1.dp,
                            color = if (selected) Color.White.copy(alpha = 0.28f) else glass.glassBorderSubtle,
                            shape = RoundedCornerShape(20.dp),
                        )
                        .clickable { viewModel.selectFilter(filter) }
                        .testTag("call_filter_${filter.name.lowercase()}"),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        when (val state = callsState) {
            is UiState.Loading -> {
                GlassSkeletonList(count = 5, modifier = Modifier.weight(1f))
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(bottom = bottomPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Call,
                        title = "تعذر تحميل سجل المكالمات",
                        subtitle = state.message,
                        isError = true,
                    )
                }
            }
            is UiState.Success -> {
                val q = callSearchQuery.trim()
                val visibleCalls = remember(state.data, q) {
                    if (q.isEmpty()) state.data
                    else state.data.filter {
                        it.callerName.contains(q, ignoreCase = true) ||
                            it.calleeName.contains(q, ignoreCase = true) ||
                            it.chatTitle.contains(q, ignoreCase = true)
                    }
                }
                if (visibleCalls.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(bottom = bottomPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Call,
                            title = if (q.isNotEmpty()) "لا توجد مكالمات مطابقة" else if (selectedFilter == CallFilter.ALL) stringResource(id = R.string.empty_calls_title) else "لا توجد مكالمات ضمن هذا التصنيف",
                            subtitle = stringResource(id = R.string.empty_calls_subtitle),
                            actionLabel = "بدء مكالمة جديدة",
                            actionIcon = Icons.Rounded.AddIcCall,
                            onActionClick = { showNewCallSheet = true },
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(
                            start = 14.dp,
                            end = 14.dp,
                            top = 6.dp,
                            bottom = bottomPadding + 88.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(visibleCalls, key = { it.id }) { call ->
                            GlassCallLogCard(
                                call = call,
                                currentUserId = viewModel.currentUserId,
                                directoryMap = directoryMap,
                                onOpenContactInfo = onOpenContactInfo,
                                onCallAgain = { peerId, peerName, type ->
                                    viewModel.startCallWithPeer(peerId, peerName, type, onStartCall)
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewCallSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNewCallSheet = false },
            containerColor = glass.glassHigh,
        ) {
            var searchContact by remember { mutableStateOf("") }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "بدء مكالمة جديدة",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (contacts.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Call,
                        title = "لا توجد جهات اتصال بعد",
                        subtitle = "سيظهر المستخدمون المسجلون في وصال هنا لبدء مكالمات صوتية أو مرئية.",
                    )
                } else {
                    OutlinedTextField(
                        value = searchContact,
                        onValueChange = { searchContact = it },
                        placeholder = { Text(stringResource(id = R.string.search_contacts_hint)) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val filtered = contacts.filter {
                        searchContact.isBlank() || it.displayName.contains(searchContact, ignoreCase = true)
                    }
                    LazyColumn(modifier = Modifier.height(320.dp)) {
                        items(filtered, key = { it.uid }) { peer ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        showNewCallSheet = false
                                        onOpenContactInfo(peer.uid)
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                WesalAvatar(
                                    name = peer.displayName,
                                    colorIndex = peer.avatarColorIndex.toInt(),
                                    size = 48.dp,
                                    online = peer.online && peer.showOnlineStatus,
                                    photoBase64 = peer.visiblePhotoBase64(),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = peer.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    val isPeerOnline = peer.online && peer.showOnlineStatus
                                    Text(
                                        text = if (isPeerOnline) "متصل الآن" else peer.about.ifBlank { "متاح على وصال" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isPeerOnline) glass.onlinePulse else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        showNewCallSheet = false
                                        viewModel.startCallWithPeer(
                                            peer.uid,
                                            peer.displayName,
                                            CallType.AUDIO,
                                            onStartCall,
                                        )
                                    },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    GlassIconContainer(
                                        icon = Icons.Rounded.Call,
                                        contentDescription = "مكالمة صوتية",
                                        containerSize = 40.dp,
                                        iconSize = 20.dp,
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                IconButton(
                                    onClick = {
                                        showNewCallSheet = false
                                        viewModel.startCallWithPeer(
                                            peer.uid,
                                            peer.displayName,
                                            CallType.VIDEO,
                                            onStartCall,
                                        )
                                    },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    GlassIconContainer(
                                        icon = Icons.Rounded.Videocam,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        contentDescription = "مكالمة مرئية",
                                        containerSize = 40.dp,
                                        iconSize = 20.dp,
                                    )
                                }
                            }
                            HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.2f))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun GlassCallLogCard(
    call: CallRecord,
    currentUserId: String,
    directoryMap: Map<String, DirectoryUser>,
    onOpenContactInfo: (String) -> Unit,
    onCallAgain: (String, String, CallType) -> Unit,
) {
    val glass = LocalWesalColors.current
    val isOutgoing = call.callerId == currentUserId
    val isGroup = call.groupCall
    val peerId = if (isGroup) "" else if (isOutgoing) call.calleeId else call.callerId
    val peerDir = if (isGroup) null else directoryMap[peerId]
    val rawPeerName = when {
        isGroup -> call.chatTitle.ifBlank { call.calleeName }.ifBlank { "مكالمة جماعية" }
        isOutgoing -> call.calleeName
        else -> call.callerName
    }
    val peerName = peerDir?.displayName?.takeIf { it.isNotBlank() } ?: rawPeerName
    val status = call.resolvedStatus()
    val isMissed = status == CallStatus.MISSED || status == CallStatus.DECLINED

    val directionIcon = when {
        isMissed && !isOutgoing -> Icons.AutoMirrored.Rounded.CallMissed
        isOutgoing -> Icons.AutoMirrored.Rounded.CallMade
        else -> Icons.AutoMirrored.Rounded.CallReceived
    }
    val iconTint = if (isMissed) glass.missedCallRed else glass.onlinePulse

    FrostedGlassSurface(
        shape = RoundedCornerShape(24.dp),
        containerColor = glass.glassHigh,
        elevation = 5.dp,
        onClick = {
            if (!isGroup && peerId.isNotBlank()) onOpenContactInfo(peerId)
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WesalAvatar(
                name = peerName,
                colorIndex = peerDir?.avatarColorIndex?.toInt() ?: kotlin.math.abs(peerName.hashCode()),
                size = 52.dp,
                online = !isGroup && peerDir?.online == true && peerDir.showOnlineStatus,
                isGroup = isGroup,
                photoBase64 = if (isGroup) null else peerDir?.visiblePhotoBase64(),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = peerName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isMissed) glass.missedCallRed else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = directionIcon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(17.dp),
                    )
                    val statusLabel = buildString {
                        if (isGroup) {
                            append("جماعية • ")
                        }
                        append(formatChatListTime(call.createdAt))
                        if (call.durationSeconds > 0L) {
                            append(" • ")
                            append(formatDurationSeconds(call.durationSeconds))
                        } else if (isMissed) {
                            append(" • فائتة")
                        }
                    }
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (!isGroup) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onCallAgain(peerId, peerName, call.resolvedCallType()) },
                    contentAlignment = Alignment.Center,
                ) {
                    GlassIconContainer(
                        icon = if (call.resolvedCallType() == CallType.VIDEO) Icons.Rounded.Videocam else Icons.Rounded.Call,
                        contentDescription = "إعادة الاتصال",
                        containerSize = 44.dp,
                        iconSize = 22.dp,
                        shape = CircleShape,
                    )
                }
            }
        }
    }
}
