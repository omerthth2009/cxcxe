package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.media.MediaCompressor
import com.example.data.media.VoiceNoteManager
import com.example.data.model.CallType
import com.example.data.model.ChatType
import com.example.data.model.Message
import com.example.data.model.UiState
import com.example.ui.components.AnimatedTypingDots
import com.example.ui.components.ChatAuroraWallpaper
import com.example.ui.components.CreatePollBottomSheet
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FloatingGlassComposer
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.FullscreenVideoPlayerDialog
import com.example.ui.components.GlassDateSeparator
import com.example.ui.components.GlassIconContainer
import com.example.ui.components.GlassMessageBubble
import com.example.ui.components.GlassRecordingBar
import com.example.ui.components.GlassSkeletonList
import com.example.ui.components.MessageContextOverlay
import com.example.ui.components.PinnedMessageGlassBar
import com.example.ui.components.UnreadMessagesDivider
import com.example.ui.components.WesalAvatar
import com.example.ui.components.formatDateSeparator
import com.example.ui.components.formatLastSeen
import com.example.ui.theme.LocalWesalColors
import com.example.ui.viewmodel.ChatRoomViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRoomScreen(
    viewModel: ChatRoomViewModel,
    onBack: () -> Unit,
    onStartCall: (String) -> Unit,
    onOpenContactInfo: (String) -> Unit,
    onOpenGroupInfo: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val glass = LocalWesalColors.current

    val chatState by viewModel.chatState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val isSendingMedia by viewModel.isSendingMedia.collectAsStateWithLifecycle()
    val replyingTo by viewModel.replyingTo.collectAsStateWithLifecycle()
    val editingMessage by viewModel.editingMessage.collectAsStateWithLifecycle()
    val selectedMessageIds by viewModel.selectedMessageIds.collectAsStateWithLifecycle()
    val allUserChats by viewModel.allUserChats.collectAsStateWithLifecycle()
    val directoryUsers by viewModel.directoryUsers.collectAsStateWithLifecycle()
    val profile by viewModel.currentUserProfile.collectAsStateWithLifecycle()

    val voiceManager = remember(context) { VoiceNoteManager(context.applicationContext) }
    val isRecording by voiceManager.isRecording.collectAsStateWithLifecycle()
    val recordingDurationMs by voiceManager.recordingDurationMs.collectAsStateWithLifecycle()
    val liveAmplitudes by voiceManager.liveAmplitudes.collectAsStateWithLifecycle()
    val playbackState by voiceManager.playbackState.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        onDispose {
            viewModel.clearTypingNow()
            voiceManager.release()
        }
    }

    var inputText by remember { mutableStateOf("") }
    var showEmojiDrawer by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showPollSheet by remember { mutableStateOf(false) }
    var showInChatSearch by remember { mutableStateOf(false) }
    var inChatQuery by remember { mutableStateOf("") }
    var overlayMessage by remember { mutableStateOf<Message?>(null) }
    var messagesToForward by remember { mutableStateOf<List<Message>?>(null) }
    var fullscreenImageBase64 by remember { mutableStateOf<String?>(null) }
    var fullscreenVideoMessage by remember { mutableStateOf<Message?>(null) }
    var highlightedMessageId by remember { mutableStateOf<String?>(null) }
    var showTopOverflowMenu by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val selectionMode = selectedMessageIds.isNotEmpty()

    LaunchedEffect(editingMessage?.id) {
        editingMessage?.let {
            inputText = it.text
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(chatState, messagesState) {
        val chat = (chatState as? UiState.Success)?.data
        val msgs = (messagesState as? UiState.Success)?.data
        if (chat != null && msgs != null) {
            viewModel.markMessagesAsRead(chat, msgs)
        }
    }

    val rawMessages = (messagesState as? UiState.Success)?.data ?: emptyList()
    val displayedMessages = remember(rawMessages, showInChatSearch, inChatQuery) {
        if (!showInChatSearch || inChatQuery.isBlank()) rawMessages
        else rawMessages.filter {
            !it.deleted && (it.text.contains(inChatQuery, ignoreCase = true) ||
                (it.fileName?.contains(inChatQuery, ignoreCase = true) == true))
        }
    }

    var firstUnreadId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(rawMessages.size) {
        if (firstUnreadId == null && rawMessages.isNotEmpty()) {
            firstUnreadId = rawMessages.firstOrNull {
                it.senderId != viewModel.currentUserId && viewModel.currentUserId !in it.readBy
            }?.id
        }
        if (rawMessages.isNotEmpty() && !showInChatSearch) {
            listState.animateScrollToItem(rawMessages.lastIndex)
        }
    }

    val showScrollToBottom by remember(displayedMessages.size) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            displayedMessages.size > 4 && lastVisible < displayedMessages.lastIndex - 1
        }
    }

    val floatingDateLabel by remember(displayedMessages) {
        derivedStateOf {
            val firstIdx = listState.firstVisibleItemIndex
            displayedMessages.getOrNull(firstIdx)?.let { formatDateSeparator(it.createdAt) } ?: ""
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                scope.launch {
                    MediaCompressor.compressImageToBase64(context, uri)
                        .onSuccess { b64 -> viewModel.sendImage(b64) }
                        .onFailure { err ->
                            snackbarHostState.showSnackbar(err.localizedMessage ?: "تعذر إرسال الصورة")
                        }
                }
            }
        }
    )

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                scope.launch {
                    MediaCompressor.encodeVideoToBase64WithThumb(context, uri)
                        .onSuccess { vid ->
                            viewModel.sendVideo(vid.videoBase64, vid.thumbnailBase64, vid.durationMs)
                        }
                        .onFailure { err ->
                            snackbarHostState.showSnackbar(err.localizedMessage ?: "تعذر إرسال الفيديو")
                        }
                }
            }
        }
    )

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                scope.launch {
                    MediaCompressor.readFileToBase64(context, uri)
                        .onSuccess { doc ->
                            viewModel.sendFile(doc.base64, doc.fileName, doc.mimeType, doc.sizeBytes)
                        }
                        .onFailure { err ->
                            snackbarHostState.showSnackbar(err.localizedMessage ?: "تعذر إرفاق الملف")
                        }
                }
            }
        }
    )

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                voiceManager.startRecording(scope).onFailure { err ->
                    scope.launch {
                        snackbarHostState.showSnackbar(err.localizedMessage ?: "تعذر بدء التسجيل الصوتي")
                    }
                }
            } else {
                scope.launch {
                    snackbarHostState.showSnackbar("يرجى منح صلاحية الميكروفون لتسجيل الرسائل الصوتية")
                }
            }
        }
    )

    BackHandler {
        when {
            selectionMode -> viewModel.clearSelection()
            showInChatSearch -> {
                showInChatSearch = false
                inChatQuery = ""
            }
            showEmojiDrawer -> showEmojiDrawer = false
            else -> onBack()
        }
    }

    val chat = (chatState as? UiState.Success)?.data
    val title = chat?.displayTitle(viewModel.currentUserId) ?: "المحادثة"
    val chatType = chat?.resolvedType() ?: ChatType.DIRECT
    val isGroup = chatType == ChatType.GROUP
    val isChannel = chatType == ChatType.CHANNEL
    val isGroupOrChannel = isGroup || isChannel
    val isSavedMessages = chat != null && !isGroupOrChannel && chat.participantIds.size <= 1
    val canPost = chat?.canPost(viewModel.currentUserId) ?: true
    val canCreatePoll = chat?.canCreatePoll(viewModel.currentUserId) ?: true
    val isAdminUser = chat != null && viewModel.currentUserId in chat.adminIds
    val isCurrentChatMuted = viewModel.chatId in (profile?.mutedChatIds ?: emptyList())
    val peerId = chat?.peerId(viewModel.currentUserId)
    val peerDirUser = remember(peerId, directoryUsers) {
        peerId?.let { id -> directoryUsers.firstOrNull { it.uid == id } }
    }
    val isPeerBlocked = peerId != null && peerId in (profile?.blockedUserIds ?: emptyList())
    val typingNames = chat?.activeTypingNames(viewModel.currentUserId) ?: emptyList()

    val scrollToMessage: (String) -> Unit = { targetId ->
        val idx = displayedMessages.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            scope.launch {
                listState.animateScrollToItem(idx)
                highlightedMessageId = targetId
                delay(1400L)
                highlightedMessageId = null
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        topBar = {
            FrostedGlassSurface(
                shape = RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp),
                containerColor = glass.glassHigh,
                elevation = 8.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    if (selectionMode) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 64.dp)
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = { viewModel.clearSelection() }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "إلغاء التحديد", modifier = Modifier.size(24.dp))
                            }
                            Text(
                                text = "${selectedMessageIds.size} محدد",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            val selectedMsgs = rawMessages.filter { it.id in selectedMessageIds }
                            IconButton(
                                onClick = {
                                    val combined = selectedMsgs.filter { it.text.isNotBlank() && !it.deleted }
                                        .joinToString("\n") { it.text }
                                    if (combined.isNotBlank()) {
                                        clipboard.setText(AnnotatedString(combined))
                                        scope.launch { snackbarHostState.showSnackbar("تم نسخ المحدد") }
                                    }
                                    viewModel.clearSelection()
                                },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ", modifier = Modifier.size(22.dp))
                            }
                            IconButton(
                                onClick = { messagesToForward = selectedMsgs },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Forward, contentDescription = "إعادة توجيه", modifier = Modifier.size(22.dp))
                            }
                            if (selectedMsgs.any { it.senderId == viewModel.currentUserId && !it.deleted }) {
                                IconButton(
                                    onClick = { viewModel.deleteSelectedMessages(rawMessages) },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "حذف",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 66.dp)
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("chat_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "رجوع",
                                    modifier = Modifier.size(24.dp),
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        if (chat != null && !isSavedMessages) {
                                            if (isGroupOrChannel) onOpenGroupInfo(chat.id)
                                            else if (peerId != null) onOpenContactInfo(peerId)
                                        }
                                    }
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (isChannel) {
                                    GlassIconContainer(
                                        icon = Icons.Rounded.Campaign,
                                        containerSize = 46.dp,
                                        iconSize = 24.dp,
                                        shape = CircleShape,
                                    )
                                } else {
                                    WesalAvatar(
                                        name = title,
                                        size = 46.dp,
                                        online = !isGroup && !isSavedMessages && peerDirUser?.online == true && peerDirUser.showOnlineStatus,
                                        isGroup = isGroup,
                                        isSavedMessages = isSavedMessages,
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (typingNames.isNotEmpty() && !isChannel) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            AnimatedTypingDots(color = MaterialTheme.colorScheme.primary)
                                            Text(
                                                text = if (isGroup) "${typingNames.first()} يكتب…" else "يكتب الآن…",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    } else {
                                        val subtitle = when {
                                            chat == null -> ""
                                            isSavedMessages -> "مفكرتك السحابية الخاصة"
                                            isChannel -> "${chat.effectiveMemberCount()} مشترك • قناة"
                                            isGroup -> "${chat.participantIds.size} أعضاء • انقر للتفاصيل"
                                            peerDirUser != null && peerDirUser.showOnlineStatus -> formatLastSeen(peerDirUser.online, peerDirUser.lastSeenAt)
                                            else -> "متصل عبر وصال"
                                        }
                                        if (subtitle.isNotEmpty()) {
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (!isGroupOrChannel && peerDirUser?.online == true && peerDirUser.showOnlineStatus) glass.onlinePulse else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                if (!isGroupOrChannel && !isSavedMessages && chat != null) {
                                    IconButton(
                                        onClick = { viewModel.initiateCall(CallType.VIDEO, onStartCall) },
                                        modifier = Modifier
                                            .size(46.dp)
                                            .testTag("start_video_call_button"),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Videocam,
                                            contentDescription = "مكالمة مرئية",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(23.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.initiateCall(CallType.AUDIO, onStartCall) },
                                        modifier = Modifier
                                            .size(46.dp)
                                            .testTag("start_audio_call_button"),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Call,
                                            contentDescription = "مكالمة صوتية",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }

                                Box {
                                    IconButton(
                                        onClick = { showTopOverflowMenu = true },
                                        modifier = Modifier
                                            .size(46.dp)
                                            .testTag("chat_overflow_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = "المزيد من الخيارات",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(23.dp),
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showTopOverflowMenu,
                                        onDismissRequest = { showTopOverflowMenu = false },
                                        containerColor = glass.glassHigh,
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(if (showInChatSearch) "إغلاق البحث" else "بحث في المحادثة") },
                                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                            onClick = {
                                                showTopOverflowMenu = false
                                                showInChatSearch = !showInChatSearch
                                                if (!showInChatSearch) inChatQuery = ""
                                            },
                                        )
                                        if (chat != null && !isSavedMessages) {
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        when {
                                                            isChannel -> "معلومات القناة"
                                                            isGroup -> "معلومات المجموعة"
                                                            else -> "عرض جهة الاتصال"
                                                        }
                                                    )
                                                },
                                                leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                                                onClick = {
                                                    showTopOverflowMenu = false
                                                    if (isGroupOrChannel) onOpenGroupInfo(chat.id)
                                                    else if (peerId != null) onOpenContactInfo(peerId)
                                                },
                                            )
                                        }
                                        if (chat != null) {
                                            DropdownMenuItem(
                                                text = { Text(if (isCurrentChatMuted) "تفعيل الإشعارات" else "كتم الإشعارات") },
                                                leadingIcon = {
                                                    Icon(
                                                        if (isCurrentChatMuted) Icons.Rounded.NotificationsActive else Icons.AutoMirrored.Rounded.VolumeOff,
                                                        contentDescription = null,
                                                    )
                                                },
                                                onClick = {
                                                    showTopOverflowMenu = false
                                                    viewModel.toggleMuteCurrentChat()
                                                },
                                            )
                                        }
                                        if (!isGroupOrChannel && !isSavedMessages && peerId != null) {
                                            DropdownMenuItem(
                                                text = { Text(if (isPeerBlocked) "إلغاء حظر المستخدم" else "حظر المستخدم", color = MaterialTheme.colorScheme.error) },
                                                leadingIcon = { Icon(Icons.Rounded.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                                onClick = {
                                                    showTopOverflowMenu = false
                                                    viewModel.toggleBlockPeer(peerId)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Inline In-Chat Search Bar
                    AnimatedVisibility(
                        visible = showInChatSearch,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                            FrostedGlassSurface(
                                shape = RoundedCornerShape(18.dp),
                                containerColor = glass.glassLow,
                                elevation = 0.dp,
                            ) {
                                OutlinedTextField(
                                    value = inChatQuery,
                                    onValueChange = { inChatQuery = it },
                                    placeholder = { Text("ابحث داخل هذه المحادثة…") },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                    trailingIcon = {
                                        IconButton(onClick = {
                                            inChatQuery = ""
                                            showInChatSearch = false
                                        }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق البحث")
                                        }
                                    },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent,
                                        focusedBorderColor = Color.Transparent,
                                        unfocusedBorderColor = Color.Transparent,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    // Pinned message bar
                    val pinnedId = chat?.pinnedMessageId
                    val pinnedPreview = chat?.pinnedMessagePreview
                    AnimatedVisibility(visible = !pinnedId.isNullOrBlank() && !pinnedPreview.isNullOrBlank()) {
                        if (!pinnedId.isNullOrBlank() && !pinnedPreview.isNullOrBlank()) {
                            PinnedMessageGlassBar(
                                preview = pinnedPreview,
                                onClick = { scrollToMessage(pinnedId) },
                                onUnpin = { viewModel.unpinMessage() },
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .navigationBarsPadding(),
        ) {
            ChatAuroraWallpaper()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding()),
            ) {
                if (isSendingMedia) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (val state = messagesState) {
                        is UiState.Loading -> {
                            GlassSkeletonList(count = 6, modifier = Modifier.align(Alignment.TopCenter))
                        }
                        is UiState.Error -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                EmptyStatePanel(
                                    icon = Icons.AutoMirrored.Rounded.Send,
                                    title = "تعذر تحميل الرسائل",
                                    subtitle = state.message,
                                    isError = true,
                                )
                            }
                        }
                        is UiState.Success -> {
                            if (displayedMessages.isEmpty()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    EmptyStatePanel(
                                        icon = if (showInChatSearch) Icons.Rounded.Search else Icons.AutoMirrored.Rounded.Send,
                                        title = if (showInChatSearch) "لا توجد نتائج مطابقة" else stringResource(id = R.string.empty_messages_title),
                                        subtitle = if (showInChatSearch) "جرّب كلمات بحث أخرى داخل المحادثة" else stringResource(id = R.string.empty_messages_subtitle),
                                    )
                                }
                            } else {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    itemsIndexed(displayedMessages, key = { _, msg -> msg.id }) { index, message ->
                                        val prev = displayedMessages.getOrNull(index - 1)
                                        val showDateHeader = prev == null || !isSameDay(prev, message)
                                        if (showDateHeader) {
                                            GlassDateSeparator(label = formatDateSeparator(message.createdAt))
                                        }
                                        if (firstUnreadId == message.id && !showInChatSearch) {
                                            val unreadCount = displayedMessages.drop(index).count {
                                                it.senderId != viewModel.currentUserId && viewModel.currentUserId !in it.readBy
                                            }
                                            if (unreadCount > 0) {
                                                UnreadMessagesDivider(count = unreadCount)
                                            }
                                        }
                                        GlassMessageBubble(
                                            message = message,
                                            isMine = if (isChannel) false else message.senderId == viewModel.currentUserId,
                                            isGroupChat = isGroup,
                                            currentUserId = viewModel.currentUserId,
                                            selectionMode = selectionMode,
                                            isSelected = message.id in selectedMessageIds,
                                            isHighlighted = highlightedMessageId == message.id,
                                            playbackState = playbackState,
                                            isChannelChat = isChannel,
                                            isAdminUser = isAdminUser,
                                            onToggleAudio = {
                                                val b64 = message.mediaBase64
                                                if (!b64.isNullOrBlank()) {
                                                    voiceManager.togglePlayback(message.id, b64, scope)
                                                }
                                            },
                                            onOpenImage = { b64 -> fullscreenImageBase64 = b64 },
                                            onOpenVideo = { msg -> fullscreenVideoMessage = msg },
                                            onOpenFile = {
                                                val b64 = message.mediaBase64
                                                if (!b64.isNullOrBlank()) {
                                                    MediaCompressor.openBase64File(
                                                        context,
                                                        b64,
                                                        message.fileName ?: "file",
                                                        message.mimeType ?: "*/*",
                                                    ).onFailure {
                                                        scope.launch {
                                                            snackbarHostState.showSnackbar("لا يوجد تطبيق مناسب لفتح هذا الملف")
                                                        }
                                                    }
                                                }
                                            },
                                            onReplySwipe = { if (canPost) viewModel.setReplyTarget(message) },
                                            onReplyPreviewClick = {
                                                message.replyToId?.let(scrollToMessage)
                                            },
                                            onReactionClick = { emoji -> viewModel.toggleReaction(message, emoji) },
                                            onVotePoll = { msg, optIdx -> viewModel.votePoll(msg, optIdx) },
                                            onClosePoll = { msg -> viewModel.closePoll(msg.id) },
                                            onChannelPostSeen = { msg -> viewModel.trackChannelPostView(msg) },
                                            onLongClick = { overlayMessage = message },
                                            onSelectToggle = { viewModel.toggleMessageSelection(message.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = listState.isScrollInProgress && floatingDateLabel.isNotBlank(),
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp),
                    ) {
                        GlassDateSeparator(label = floatingDateLabel)
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showScrollToBottom,
                        enter = scaleIn() + fadeIn(),
                        exit = scaleOut() + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(14.dp),
                    ) {
                        FrostedGlassSurface(
                            shape = CircleShape,
                            containerColor = glass.glassHigh,
                            elevation = 8.dp,
                            onClick = {
                                scope.launch {
                                    if (displayedMessages.isNotEmpty()) {
                                        listState.animateScrollToItem(displayedMessages.lastIndex)
                                    }
                                }
                            },
                            modifier = Modifier.size(46.dp),
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "النزول للأسفل",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                    }
                }

                if (!canPost) {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        containerColor = glass.glassHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        if (isChannel) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { viewModel.toggleMuteCurrentChat() }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = if (isCurrentChatMuted) Icons.Rounded.NotificationsActive else Icons.AutoMirrored.Rounded.VolumeOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = if (isCurrentChatMuted) "تفعيل الإشعارات" else "كتم القناة",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { viewModel.leaveChatOrChannel(onBack) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(19.dp),
                                    )
                                    Text(
                                        text = "مغادرة القناة",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "الإرسال مقيد من قبل مشرفي المجموعة",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else if (isPeerBlocked && peerId != null) {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        containerColor = glass.glassHigh,
                        onClick = { viewModel.toggleBlockPeer(peerId) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "تم حظر جهة الاتصال هذه • انقر لإلغاء الحظر",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                } else if (isRecording) {
                    GlassRecordingBar(
                        durationMs = recordingDurationMs,
                        amplitudes = liveAmplitudes,
                        onCancel = { voiceManager.cancelRecording() },
                        onSend = {
                            voiceManager.stopAndBuildRecording()
                                .onSuccess { rec ->
                                    viewModel.sendVoice(rec.base64, rec.durationMs, rec.waveform)
                                }
                                .onFailure { err ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(err.localizedMessage ?: "تعذر حفظ التسجيل")
                                    }
                                }
                        },
                    )
                } else {
                    FloatingGlassComposer(
                        text = inputText,
                        onTextChange = {
                            inputText = it
                            if (editingMessage == null) {
                                viewModel.onComposerTextChanged(it)
                            }
                        },
                        replyingTo = replyingTo,
                        editingMessage = editingMessage,
                        onCancelReplyOrEdit = {
                            if (editingMessage != null) {
                                inputText = ""
                                viewModel.cancelEditing()
                            } else {
                                viewModel.setReplyTarget(null)
                            }
                        },
                        showEmojiDrawer = showEmojiDrawer,
                        onToggleEmojiDrawer = { showEmojiDrawer = !showEmojiDrawer },
                        onEmojiSelected = { emoji -> inputText += emoji },
                        onAttachClick = { showAttachSheet = true },
                        onSendOrSaveClick = {
                            val toSend = inputText
                            inputText = ""
                            showEmojiDrawer = false
                            if (editingMessage != null) {
                                viewModel.commitEdit(toSend)
                            } else {
                                viewModel.sendText(toSend)
                            }
                        },
                        onMicClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                voiceManager.startRecording(scope).onFailure { err ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(err.localizedMessage ?: "تعذر بدء التسجيل")
                                    }
                                }
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                    )
                }
            }
        }
    }

    if (showAttachSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAttachSheet = false },
            containerColor = glass.glassHigh,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("إرفاق وسائط أو عناصر تفاعلية", style = MaterialTheme.typography.titleLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AttachmentGlassOption(
                        icon = Icons.Rounded.Image,
                        label = "صورة",
                        subtitle = "ضغط تلقائي سريع",
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = {
                            showAttachSheet = false
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                    AttachmentGlassOption(
                        icon = Icons.Rounded.Videocam,
                        label = "فيديو قصير",
                        subtitle = "تشغيل ومعاينة فورية",
                        tint = MaterialTheme.colorScheme.tertiary,
                        onClick = {
                            showAttachSheet = false
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AttachmentGlassOption(
                        icon = Icons.Rounded.Description,
                        label = "مستند أو ملف",
                        subtitle = "PDF أو ملفات نصية",
                        tint = MaterialTheme.colorScheme.secondary,
                        onClick = {
                            showAttachSheet = false
                            documentPickerLauncher.launch(arrayOf("*/*"))
                        },
                        modifier = Modifier.weight(1f),
                    )
                    if (canCreatePoll) {
                        AttachmentGlassOption(
                            icon = Icons.Rounded.Poll,
                            label = "استطلاع رأي",
                            subtitle = "تصويت حي ومتعدد",
                            tint = glass.sentBubbleEnd,
                            onClick = {
                                showAttachSheet = false
                                showPollSheet = true
                            },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    val ctxMsg = overlayMessage
    if (ctxMsg != null) {
        MessageContextOverlay(
            message = ctxMsg,
            currentUserId = viewModel.currentUserId,
            isPinned = chat?.pinnedMessageId == ctxMsg.id,
            onReact = { emoji ->
                viewModel.toggleReaction(ctxMsg, emoji)
                overlayMessage = null
            },
            onReply = {
                viewModel.setReplyTarget(ctxMsg)
                overlayMessage = null
            },
            onCopy = {
                clipboard.setText(AnnotatedString(ctxMsg.text))
                overlayMessage = null
                scope.launch { snackbarHostState.showSnackbar("تم نسخ النص") }
            },
            onForward = {
                messagesToForward = listOf(ctxMsg)
                overlayMessage = null
            },
            onEdit = {
                viewModel.startEditing(ctxMsg)
                overlayMessage = null
            },
            onPinToggle = {
                if (chat?.pinnedMessageId == ctxMsg.id) viewModel.unpinMessage()
                else viewModel.pinMessage(ctxMsg)
                overlayMessage = null
            },
            onSelect = {
                viewModel.toggleMessageSelection(ctxMsg.id)
                overlayMessage = null
            },
            onDelete = {
                viewModel.deleteMessage(ctxMsg.id)
                overlayMessage = null
            },
            onDismiss = { overlayMessage = null },
        )
    }

    val forwardList = messagesToForward
    if (forwardList != null) {
        ModalBottomSheet(
            onDismissRequest = { messagesToForward = null },
            containerColor = glass.glassHigh,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            var forwardFilter by remember { mutableStateOf("") }
            val filteredTargets = remember(allUserChats, forwardFilter) {
                allUserChats.filter {
                    forwardFilter.isBlank() || it.displayTitle(viewModel.currentUserId).contains(forwardFilter, ignoreCase = true)
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Text("إعادة توجيه إلى…", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = forwardFilter,
                    onValueChange = { forwardFilter = it },
                    placeholder = { Text("ابحث عن محادثة…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.height(320.dp)) {
                    items(filteredTargets, key = { it.id }) { targetChat ->
                        val isSelf = targetChat.resolvedType() == ChatType.DIRECT && targetChat.participantIds.size <= 1
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    viewModel.forwardMessages(forwardList, targetChat)
                                    messagesToForward = null
                                }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            WesalAvatar(
                                name = targetChat.displayTitle(viewModel.currentUserId),
                                size = 46.dp,
                                isGroup = targetChat.resolvedType() != ChatType.DIRECT,
                                isSavedMessages = isSelf,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = targetChat.displayTitle(viewModel.currentUserId),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.2f))
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showPollSheet) {
        CreatePollBottomSheet(
            onDismiss = { showPollSheet = false },
            onCreatePoll = { question, options, anonymous, multiChoice ->
                viewModel.sendPoll(question, options, anonymous, multiChoice)
            },
        )
    }

    val vidMsg = fullscreenVideoMessage
    if (vidMsg != null && !vidMsg.mediaBase64.isNullOrBlank()) {
        FullscreenVideoPlayerDialog(
            videoBase64 = vidMsg.mediaBase64,
            cacheKey = "msg_${vidMsg.id}",
            caption = vidMsg.text,
            onDismiss = { fullscreenVideoMessage = null },
        )
    }

    val fullImg = fullscreenImageBase64
    if (fullImg != null) {
        val bitmap = remember(fullImg) { MediaCompressor.decodeBase64ToBitmap(fullImg) }
        Dialog(
            onDismissRequest = { fullscreenImageBase64 = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0F172A))
                    .systemBarsPadding()
                    .clickable { fullscreenImageBase64 = null },
                contentAlignment = Alignment.Center,
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "عرض الصورة",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                FrostedGlassSurface(
                    shape = CircleShape,
                    containerColor = Color.White.copy(alpha = 0.22f),
                    elevation = 0.dp,
                    onClick = { fullscreenImageBase64 = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .size(48.dp),
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachmentGlassOption(
    icon: ImageVector,
    label: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FrostedGlassSurface(
        shape = RoundedCornerShape(22.dp),
        containerColor = tint.copy(alpha = 0.08f),
        elevation = 2.dp,
        onClick = onClick,
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 18.dp),
        ) {
            GlassIconContainer(
                icon = icon,
                tint = tint,
                containerSize = 56.dp,
                iconSize = 28.dp,
                shape = CircleShape,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun isSameDay(a: Message, b: Message): Boolean {
    val da = a.createdAt?.toDate() ?: return true
    val db = b.createdAt?.toDate() ?: return true
    val ca = Calendar.getInstance().apply { time = da }
    val cb = Calendar.getInstance().apply { time = db }
    return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
        ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
}
