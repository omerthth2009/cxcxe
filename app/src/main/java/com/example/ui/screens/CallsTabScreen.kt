package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.AddIcCall
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AvatarFramePreset
import com.example.data.model.CallRecord
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.DirectoryUser
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GlassSkeletonList
import com.example.ui.components.TopBarOverflowAction
import com.example.ui.components.WesalAvatar
import com.example.ui.components.WesalFilterPill
import com.example.ui.components.WesalListDivider
import com.example.ui.components.WesalPanel
import com.example.ui.components.WesalProfileBadgeIcon
import com.example.ui.components.WesalSectionTopBar
import com.example.ui.components.WesalTextField
import com.example.ui.components.formatChatListTime
import com.example.ui.components.formatDurationSeconds
import com.example.ui.theme.WesalDimens
import com.example.ui.theme.WesalThemeTokens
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
    val tokens = WesalThemeTokens.colors
    val callsState by viewModel.filteredCallsState.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val contacts by viewModel.contacts.collectAsStateWithLifecycle()
    val directoryMap by viewModel.directoryMap.collectAsStateWithLifecycle()
    val callDefaultVideo by viewModel.callDefaultVideo.collectAsStateWithLifecycle()
    val callAlertsEnabled by viewModel.callAlertsEnabled.collectAsStateWithLifecycle()
    val callSpeakerDefault by viewModel.callSpeakerDefault.collectAsStateWithLifecycle()
    var showNewCallSheet by remember { mutableStateOf(false) }
    var showCallSettingsSheet by remember { mutableStateOf(false) }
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
            overflowActions = listOf(
                TopBarOverflowAction("مكالمة جديدة", Icons.Rounded.AddIcCall) {
                    showNewCallSheet = true
                },
                TopBarOverflowAction(
                    label = if (selectedFilter == CallFilter.MISSED) "عرض كل المكالمات" else "المكالمات الفائتة",
                    icon = Icons.AutoMirrored.Rounded.CallMissed,
                ) {
                    viewModel.selectFilter(if (selectedFilter == CallFilter.MISSED) CallFilter.ALL else CallFilter.MISSED)
                },
                TopBarOverflowAction("المكالمات الواردة", Icons.AutoMirrored.Rounded.CallReceived) {
                    viewModel.selectFilter(CallFilter.INCOMING)
                },
                TopBarOverflowAction("المكالمات الصادرة", Icons.AutoMirrored.Rounded.CallMade) {
                    viewModel.selectFilter(CallFilter.OUTGOING)
                },
                TopBarOverflowAction("إعدادات المكالمات", Icons.Rounded.Settings) {
                    showCallSettingsSheet = true
                },
            ),
        )

        val allLoadedCalls = (callsState as? UiState.Success)?.data.orEmpty()
        val missedCount = allLoadedCalls.count {
            val st = it.resolvedStatus()
            st == CallStatus.MISSED || st == CallStatus.DECLINED
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = WesalDimens.ScreenHorizontal, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val missedHighlight = selectedFilter == CallFilter.MISSED && missedCount > 0
            WesalPanel(
                shape = RoundedCornerShape(WesalDimens.RadiusMd),
                containerColor = if (missedHighlight) tokens.statusError.copy(alpha = 0.14f) else tokens.surfaceGrouped,
                borderColor = if (missedHighlight) tokens.statusError.copy(alpha = 0.35f) else tokens.borderHairline,
                onClick = {
                    viewModel.selectFilter(if (selectedFilter == CallFilter.MISSED) CallFilter.ALL else CallFilter.MISSED)
                },
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = WesalDimens.TouchMin)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.CallMissed,
                        contentDescription = null,
                        tint = if (missedCount > 0) tokens.statusError else tokens.inkSecondary,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        text = if (missedCount > 0) "$missedCount فائتة" else "${allLoadedCalls.size} مكالمة",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (missedCount > 0) tokens.statusError else tokens.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            WesalPanel(
                shape = RoundedCornerShape(WesalDimens.RadiusMd),
                containerColor = tokens.accentSoft,
                borderColor = tokens.accentInk.copy(alpha = 0.25f),
                onClick = { showNewCallSheet = true },
            ) {
                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = WesalDimens.TouchMin)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddIcCall,
                        contentDescription = null,
                        tint = tokens.onAccentSoft,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        text = "مكالمة جديدة",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = tokens.onAccentSoft,
                    )
                }
            }
        }

        if (contacts.isNotEmpty()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = WesalDimens.ScreenHorizontal, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(contacts.take(10), key = { "quick_${it.uid}" }) { peer ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .width(68.dp)
                            .clip(RoundedCornerShape(WesalDimens.RadiusLg))
                            .clickable {
                                val defaultType = if (callDefaultVideo) CallType.VIDEO else CallType.AUDIO
                                viewModel.startCallWithPeer(peer.uid, peer.displayName, defaultType, onStartCall)
                            }
                            .padding(vertical = 4.dp),
                    ) {
                        Box(modifier = Modifier.size(58.dp), contentAlignment = Alignment.Center) {
                            WesalAvatar(
                                name = peer.displayName,
                                colorIndex = peer.avatarColorIndex.toInt(),
                                size = 56.dp,
                                online = peer.online && peer.showOnlineStatus,
                                photoBase64 = peer.visiblePhotoBase64(),
                            )
                            Surface(
                                shape = CircleShape,
                                color = tokens.accentSolid,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(21.dp)
                                    .border(1.5.dp, tokens.canvasBase, CircleShape),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (callDefaultVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                        contentDescription = null,
                                        tint = tokens.onAccentSolid,
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = peer.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.inkPrimary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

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
            contentPadding = PaddingValues(horizontal = WesalDimens.ScreenHorizontal, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(filters) { (filter, label) ->
                WesalFilterPill(
                    label = label,
                    selected = selectedFilter == filter,
                    onClick = { viewModel.selectFilter(filter) },
                    modifier = Modifier.testTag("call_filter_${filter.name.lowercase()}"),
                )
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
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .widthIn(max = WesalDimens.MaxWideContentWidth)
                                .fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 0.dp,
                                end = 0.dp,
                                top = 4.dp,
                                bottom = bottomPadding + 92.dp,
                            ),
                        ) {
                            items(visibleCalls.size, key = { idx -> visibleCalls[idx].id }) { index ->
                                val call = visibleCalls[index]
                                Column {
                                    GlassCallLogCard(
                                        call = call,
                                        currentUserId = viewModel.currentUserId,
                                        directoryMap = directoryMap,
                                        onOpenContactInfo = onOpenContactInfo,
                                        onCallAgain = { peerId, peerName, type ->
                                            viewModel.startCallWithPeer(peerId, peerName, type, onStartCall)
                                        },
                                    )
                                    if (index < visibleCalls.lastIndex) {
                                        WesalListDivider(startIndent = 82.dp, endIndent = 16.dp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewCallSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNewCallSheet = false },
            containerColor = tokens.surfaceElevated,
        ) {
            var searchContact by remember { mutableStateOf("") }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WesalDimens.SheetPadding, vertical = 10.dp),
            ) {
                Text(
                    text = "بدء مكالمة جديدة",
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.inkPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (contacts.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Call,
                        title = "لا توجد جهات اتصال بعد",
                        subtitle = "أضف جهات اتصال عبر @username لبدء مكالمات صوتية أو مرئية.",
                    )
                } else {
                    WesalTextField(
                        value = searchContact,
                        onValueChange = { searchContact = it },
                        placeholder = stringResource(id = R.string.search_contacts_hint),
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = tokens.inkSecondary) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val qClean = searchContact.trim().removePrefix("@")
                    val filtered = contacts.filter {
                        qClean.isBlank() ||
                            it.displayName.contains(qClean, ignoreCase = true) ||
                            it.searchName.contains(qClean, ignoreCase = true) ||
                            (it.username?.contains(qClean, ignoreCase = true) == true) ||
                            (it.normalizedUsername?.contains(qClean, ignoreCase = true) == true) ||
                            (it.searchUsername?.contains(qClean, ignoreCase = true) == true)
                    }
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                        items(filtered, key = { it.uid }) { peer ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(WesalDimens.RadiusMd))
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
                                    size = WesalDimens.AvatarRow,
                                    online = peer.online && peer.showOnlineStatus,
                                    photoBase64 = peer.visiblePhotoBase64(),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = peer.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tokens.inkPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    val isPeerOnline = peer.online && peer.showOnlineStatus
                                    val handlePrefix = peer.username?.takeIf { it.isNotBlank() }?.let { "@$it • " }.orEmpty()
                                    Text(
                                        text = "$handlePrefix${if (isPeerOnline) "متصل الآن" else peer.about.ifBlank { "متاح على وصال" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isPeerOnline) tokens.statusSuccess else tokens.inkSecondary,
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
                                    modifier = Modifier.size(WesalDimens.TouchMin),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Call,
                                        contentDescription = "مكالمة صوتية",
                                        tint = tokens.accentInk,
                                        modifier = Modifier.size(21.dp),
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
                                    modifier = Modifier.size(WesalDimens.TouchMin),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Videocam,
                                        contentDescription = "مكالمة مرئية",
                                        tint = tokens.inkSecondary,
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                            }
                            WesalListDivider(startIndent = 0.dp, endIndent = 0.dp)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showCallSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCallSettingsSheet = false },
            containerColor = tokens.surfaceElevated,
            modifier = Modifier.testTag("call_settings_sheet"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WesalDimens.SheetPadding, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "إعدادات المكالمات",
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.inkPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                WesalListDivider(startIndent = 0.dp, endIndent = 0.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تفضيل مكالمات الفيديو في الاتصال السريع",
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.inkPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (callDefaultVideo) "مكالمة مرئية افتراضياً" else "مكالمة صوتية افتراضياً",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.inkSecondary,
                        )
                    }
                    Switch(
                        checked = callDefaultVideo,
                        onCheckedChange = viewModel::setCallDefaultVideo,
                        modifier = Modifier.testTag("call_setting_default_video_switch"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تنبيهات المكالمات الواردة",
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.inkPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "إظهار إشعار فوري عند رنين المكالمة",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.inkSecondary,
                        )
                    }
                    Switch(
                        checked = callAlertsEnabled,
                        onCheckedChange = viewModel::setCallAlertsEnabled,
                        modifier = Modifier.testTag("call_setting_alerts_switch"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "مكبر الصوت تلقائياً",
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.inkPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "تفعيل مكبر الصوت عند بدء المكالمات",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.inkSecondary,
                        )
                    }
                    Switch(
                        checked = callSpeakerDefault,
                        onCheckedChange = viewModel::setCallSpeakerDefault,
                        modifier = Modifier.testTag("call_setting_speaker_switch"),
                    )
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
    val tokens = WesalThemeTokens.colors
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
    val iconTint = if (isMissed) tokens.statusError else tokens.statusSuccess

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isGroup && peerId.isNotBlank()) {
                onOpenContactInfo(peerId)
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = WesalDimens.RowHorizontal, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WesalAvatar(
                name = peerName,
                colorIndex = peerDir?.avatarColorIndex?.toInt() ?: kotlin.math.abs(peerName.hashCode()),
                size = 50.dp,
                online = !isGroup && peerDir?.online == true && peerDir.showOnlineStatus,
                isGroup = isGroup,
                photoBase64 = if (isGroup) null else peerDir?.visiblePhotoBase64(),
                framePreset = if (isGroup) AvatarFramePreset.CLASSIC else peerDir?.resolvedAvatarFrame() ?: AvatarFramePreset.CLASSIC,
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = peerName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isMissed) tokens.statusError else tokens.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!isGroup && peerDir != null) {
                        WesalProfileBadgeIcon(
                            badge = peerDir.resolvedProfileBadge(),
                            size = 16.dp,
                        )
                    }
                }
                if (!isGroup && !peerDir?.username.isNullOrBlank()) {
                    Text(
                        text = "@${peerDir?.username}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.accentInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(WesalDimens.RadiusXs),
                        color = iconTint.copy(alpha = 0.14f),
                    ) {
                        Icon(
                            imageVector = directionIcon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier
                                .padding(3.dp)
                                .size(13.dp),
                        )
                    }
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
                        color = tokens.inkSecondary,
                    )
                }
            }
            if (!isGroup) {
                Box(
                    modifier = Modifier
                        .size(WesalDimens.TouchMin)
                        .clip(CircleShape)
                        .clickable { onCallAgain(peerId, peerName, call.resolvedCallType()) },
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = tokens.accentSoft,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (call.resolvedCallType() == CallType.VIDEO) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                contentDescription = "إعادة الاتصال",
                                tint = tokens.accentInk,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
