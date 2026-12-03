package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.auth.AuthenticationManager
import com.example.data.auth.GoogleSignInOutcome
import com.example.data.backup.BackupPayloadCodec
import com.example.data.media.ApkShareHelper
import com.example.data.media.MediaCompressor
import com.example.data.media.VoiceNoteManager
import com.example.data.media.WesalSoundPlayer
import com.example.data.model.AuthorStatusGroup
import com.example.data.model.Chat
import com.example.data.model.ChatType
import com.example.data.model.Message
import com.example.data.model.MessageType
import com.example.data.model.NotificationTonePreset
import com.example.data.model.StatusBackgroundPreset
import com.example.data.model.StatusItem
import com.example.data.model.StatusType
import com.example.data.preferences.ThemePreferencesRepository
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.components.AuroraGlassBackground
import com.example.ui.components.ChatAuroraWallpaper
import com.example.ui.components.DockTabItem
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FloatingGlassBottomDock
import com.example.ui.components.FloatingGlassComposer
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GlassDateSeparator
import com.example.ui.components.GlassGradientButton
import com.example.ui.components.GlassMessageBubble
import com.example.ui.components.GlassRecordingBar
import com.example.ui.components.MessageContextOverlay
import com.example.ui.components.PinnedMessageGlassBar
import com.example.ui.components.SegmentedStatusRing
import com.example.ui.components.TopBarOverflowAction
import com.example.ui.components.WesalActionIconButton
import com.example.ui.components.WesalAvatar
import com.example.ui.components.WesalConversationHeader
import com.example.ui.components.WesalOverflowMenuButton
import com.example.ui.components.WesalSectionTopBar
import com.example.ui.components.formatChatListTime
import com.example.ui.components.formatDurationMillis
import com.example.ui.theme.LocalWesalColors
import com.example.ui.theme.WallpaperPreset
import com.example.ui.theme.WesalDimens
import com.google.firebase.Timestamp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

private const val GUEST_UID = "local_guest"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GuestAppShell(
    themePreferencesRepository: ThemePreferencesRepository,
    onExitGuest: () -> Unit,
    onGoogleSignInSuccess: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val credentialManagerLazy = remember(context) { lazy { CredentialManager.create(context) } }
    val snackbarHostState = remember { SnackbarHostState() }
    val shareFailedFallback = stringResource(id = R.string.share_app_apk_failed)
    val glass = LocalWesalColors.current
    val wallpaperPreset by themePreferencesRepository.wallpaperPresetFlow.collectAsStateWithLifecycle(
        initialValue = WallpaperPreset.OBSIDIAN_EMERALD
    )
    val notificationsEnabled by themePreferencesRepository.notificationsEnabledFlow.collectAsStateWithLifecycle(
        initialValue = true
    )
    val inAppSoundsEnabled by themePreferencesRepository.inAppSoundsEnabledFlow.collectAsStateWithLifecycle(
        initialValue = true
    )
    val notificationTone by themePreferencesRepository.notificationToneFlow.collectAsStateWithLifecycle(
        initialValue = NotificationTonePreset.SYSTEM_DEFAULT
    )

    val guestName = "ضيف وصال"
    val guestAbout = "وضع محلي بدون حساب"

    val localChats = remember {
        mutableStateListOf(
            Chat(
                id = "guest_saved",
                type = ChatType.DIRECT.name,
                title = "الرسائل المحفوظة",
                participantIds = listOf(GUEST_UID),
                participantNames = mapOf(GUEST_UID to "الرسائل المحفوظة"),
                lastMessageText = "مساحتك المحلية للملاحظات والصور والتفاعلات",
                lastMessageType = MessageType.TEXT.name,
                lastMessageSenderId = GUEST_UID,
                lastMessageAt = Timestamp.now(),
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now(),
            )
        )
    }
    val localMessages = remember {
        mutableStateListOf(
            Message(
                id = "welcome_1",
                chatId = "guest_saved",
                senderId = GUEST_UID,
                senderName = "وصال",
                participantIds = listOf(GUEST_UID),
                type = MessageType.TEXT.name,
                text = "مرحباً بك في وصال! جرّب السحب للرد، الضغط المطول للتفاعل والتعديل والتثبيت، أو إرسال الصور والملفات والرسائل الصوتية.",
                readBy = listOf(GUEST_UID),
                createdAt = Timestamp.now(),
            )
        )
    }
    val localStatuses = remember { mutableStateListOf<StatusItem>() }
    val localVideoDurations = remember { mutableStateMapOf<String, Long>() }
    var guestStateHydrated by remember { mutableStateOf(false) }

    LaunchedEffect(themePreferencesRepository) {
        val rawSaved = themePreferencesRepository.guestStateFlow.first()
        if (rawSaved.isNotBlank()) {
            val decoded = BackupPayloadCodec.decodeGuestState(rawSaved)
            if (decoded.chats.isNotEmpty()) {
                localChats.clear()
                localChats.addAll(decoded.chats)
            }
            if (decoded.messages.isNotEmpty()) {
                localMessages.clear()
                localMessages.addAll(decoded.messages)
            }
            if (decoded.statuses.isNotEmpty()) {
                localStatuses.clear()
                localStatuses.addAll(decoded.statuses)
            }
        }
        guestStateHydrated = true
    }

    LaunchedEffect(guestStateHydrated, themePreferencesRepository) {
        if (!guestStateHydrated) return@LaunchedEffect
        snapshotFlow {
            Triple(localChats.toList(), localMessages.toList(), localStatuses.toList())
        }.collectLatest { (chats, msgs, statuses) ->
            delay(150L)
            themePreferencesRepository.saveGuestState(
                BackupPayloadCodec.encodeGuestState(chats, msgs, statuses)
            )
        }
    }

    var activeChatId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var guestChatSearch by remember { mutableStateOf("") }
    var isGuestChatSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var showNewLocalChatDialog by remember { mutableStateOf(false) }
    var showTextStatusDialog by remember { mutableStateOf(false) }
    var showMediaStoryChooser by remember { mutableStateOf(false) }
    var storyPendingDelete by remember { mutableStateOf<StatusItem?>(null) }
    var viewingGuestStory by remember { mutableStateOf(false) }

    val authManager = remember(context) {
        runCatching { AuthenticationManager.getInstance(context.applicationContext) }.getOrNull()
    }
    val triggerGoogleUpgrade: () -> Unit = {
        val manager = authManager
        if (manager == null) {
            onExitGuest()
        } else {
            scope.launch {
                when (val outcome = manager.signInWithGoogle(context)) {
                    is GoogleSignInOutcome.Success -> onGoogleSignInSuccess()
                    GoogleSignInOutcome.Cancelled -> Unit
                    GoogleSignInOutcome.NoCredentialAvailable -> {
                        snackbarHostState.showSnackbar("لم يتم العثور على حساب Google جاهز على هذا الجهاز")
                    }
                    is GoogleSignInOutcome.Failure -> {
                        snackbarHostState.showSnackbar(outcome.message)
                    }
                }
            }
        }
    }

    val currentChat = localChats.firstOrNull { it.id == activeChatId }
    if (currentChat != null) {
        GuestChatRoom(
            chat = currentChat,
            messages = localMessages.filter { it.chatId == currentChat.id },
            guestName = guestName,
            onBack = { activeChatId = null },
            onSendMessage = { newMsg ->
                localMessages.add(newMsg)
                val idx = localChats.indexOfFirst { it.id == currentChat.id }
                if (idx >= 0) {
                    val preview = when (newMsg.resolvedType()) {
                        MessageType.IMAGE -> "📷 صورة"
                        MessageType.AUDIO -> "🎤 رسالة صوتية"
                        MessageType.FILE -> "📎 ${newMsg.fileName ?: "ملف"}"
                        else -> newMsg.text
                    }
                    localChats[idx] = localChats[idx].copy(
                        lastMessageText = preview,
                        lastMessageType = newMsg.type,
                        lastMessageAt = Timestamp.now(),
                    )
                }
            },
            onReact = { msg, emoji ->
                val idx = localMessages.indexOfFirst { it.id == msg.id }
                if (idx >= 0) {
                    val next = localMessages[idx].reactions.toMutableMap()
                    if (next[GUEST_UID] == emoji) next.remove(GUEST_UID) else next[GUEST_UID] = emoji
                    localMessages[idx] = localMessages[idx].copy(reactions = next)
                }
            },
            onEdit = { msgId, newText ->
                val idx = localMessages.indexOfFirst { it.id == msgId }
                if (idx >= 0) {
                    localMessages[idx] = localMessages[idx].copy(text = newText, edited = true)
                }
            },
            onPinToggle = { msg ->
                val idx = localChats.indexOfFirst { it.id == currentChat.id }
                if (idx >= 0) {
                    val currentlyPinned = localChats[idx].pinnedMessageId == msg.id
                    localChats[idx] = localChats[idx].copy(
                        pinnedMessageId = if (currentlyPinned) "" else msg.id,
                        pinnedMessagePreview = if (currentlyPinned) "" else msg.text.ifBlank { "رسالة مثبتة" },
                    )
                }
            },
            onUnpin = {
                val idx = localChats.indexOfFirst { it.id == currentChat.id }
                if (idx >= 0) {
                    localChats[idx] = localChats[idx].copy(pinnedMessageId = "", pinnedMessagePreview = "")
                }
            },
            onDeleteMessage = { msgId ->
                val idx = localMessages.indexOfFirst { it.id == msgId }
                if (idx >= 0) {
                    localMessages[idx] = localMessages[idx].copy(deleted = true, text = "", mediaBase64 = null)
                }
            },
        )
        return
    }

    val tabs = remember {
        listOf(
            Triple(R.string.tab_chats, Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
            Triple(R.string.tab_status, Icons.Rounded.DonutLarge, Icons.Outlined.DonutLarge),
            Triple(R.string.tab_communities, Icons.Rounded.Groups, Icons.Outlined.Groups),
            Triple(R.string.tab_settings, Icons.Rounded.Settings, Icons.Outlined.Settings),
        )
    }

    val mediaStatusPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                scope.launch {
                    val mime = context.contentResolver.getType(uri).orEmpty()
                    if (mime.startsWith("video/")) {
                        MediaCompressor.encodeVideoToBase64WithThumb(context, uri).onSuccess { encoded ->
                            val newId = UUID.randomUUID().toString()
                            localVideoDurations[newId] = encoded.durationMs
                            localStatuses.add(
                                StatusItem(
                                    id = newId,
                                    authorId = GUEST_UID,
                                    authorName = guestName,
                                    type = StatusType.VIDEO.name,
                                    caption = null,
                                    mediaBase64 = encoded.videoBase64,
                                    thumbnailBase64 = encoded.thumbnailBase64,
                                    createdAt = Timestamp.now(),
                                )
                            )
                            snackbarHostState.showSnackbar("تمت إضافة قصة فيديو محلية")
                        }.onFailure { err ->
                            snackbarHostState.showSnackbar(err.localizedMessage ?: "تعذر معالجة الفيديو")
                        }
                    } else {
                        MediaCompressor.compressImageToBase64(context, uri).onSuccess { b64 ->
                            localStatuses.add(
                                StatusItem(
                                    id = UUID.randomUUID().toString(),
                                    authorId = GUEST_UID,
                                    authorName = guestName,
                                    type = StatusType.IMAGE.name,
                                    caption = null,
                                    mediaBase64 = b64,
                                    createdAt = Timestamp.now(),
                                )
                            )
                            snackbarHostState.showSnackbar("تمت إضافة قصة مصورة محلية")
                        }
                    }
                }
            }
        }
    )

    AuroraGlassBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp
            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    Row(modifier = Modifier.fillMaxHeight()) {
                        NavigationRail(containerColor = glass.canvasSecondary) {
                            Spacer(modifier = Modifier.weight(0.1f))
                            tabs.forEachIndexed { idx, (titleRes, sel, unsel) ->
                                val selected = selectedTab == idx
                                val tag = when (idx) {
                                    0 -> "tab_chats"
                                    1 -> "tab_status"
                                    2 -> "tab_communities"
                                    else -> "tab_settings"
                                }
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { selectedTab = idx },
                                    icon = { Icon(if (selected) sel else unsel, contentDescription = stringResource(titleRes), modifier = Modifier.size(24.dp)) },
                                    label = { Text(stringResource(titleRes)) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    ),
                                    modifier = Modifier.testTag(tag),
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(0.8.dp)
                                .background(glass.glassBorderSubtle.copy(alpha = 0.4f)),
                        )
                    }
                }

                val dockItems = tabs.mapIndexed { idx, (titleRes, sel, unsel) ->
                    val tag = when (idx) {
                        0 -> "tab_chats"
                        1 -> "tab_status"
                        2 -> "tab_communities"
                        else -> "tab_settings"
                    }
                    DockTabItem(stringResource(titleRes), sel, unsel, 0, tag)
                }

                Scaffold(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        if (!useRail) {
                            FloatingGlassBottomDock(
                                items = dockItems,
                                selectedIndex = selectedTab.coerceIn(0, dockItems.lastIndex),
                                onSelect = { selectedTab = it },
                            )
                        }
                    },
                    floatingActionButton = {
                        AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = {
                                (scaleIn(
                                    initialScale = 0.86f,
                                    animationSpec = spring(
                                        dampingRatio = 0.78f,
                                        stiffness = Spring.StiffnessMedium,
                                    ),
                                ) + fadeIn(tween(160))) togetherWith (scaleOut(
                                    targetScale = 0.88f,
                                    animationSpec = tween(120),
                                ) + fadeOut(tween(120)))
                            },
                            label = "guestFab",
                        ) { tab ->
                            when (tab) {
                                0, 1, 2 -> {
                                    val fabIcon = when (tab) {
                                        0 -> Icons.Rounded.AddComment
                                        1 -> Icons.Rounded.Edit
                                        else -> Icons.Rounded.GroupAdd
                                    }
                                    val fabDesc = when (tab) {
                                        0 -> "مفكرة جديدة"
                                        1 -> "إضافة حالة نصية"
                                        else -> "مجموعة محلية جديدة"
                                    }
                                    FloatingActionButton(
                                        onClick = {
                                            if (tab == 1) showTextStatusDialog = true
                                            else showNewLocalChatDialog = true
                                        },
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        shape = RoundedCornerShape(16.dp),
                                    ) {
                                        Icon(fabIcon, contentDescription = fabDesc, modifier = Modifier.size(24.dp))
                                    }
                                }
                                else -> Spacer(modifier = Modifier.size(0.dp))
                            }
                        }
                    },
                ) { innerPadding ->
                    val bottomPad = innerPadding.calculateBottomPadding()

                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            val direction = if (targetState > initialState) 1 else -1
                            (slideInHorizontally(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                                initialOffsetX = { fullWidth -> (fullWidth / 14) * direction },
                            ) + fadeIn(tween(180))) togetherWith (slideOutHorizontally(
                                animationSpec = tween(140),
                                targetOffsetX = { fullWidth -> -(fullWidth / 18) * direction },
                            ) + fadeOut(tween(140)))
                        },
                        label = "guestTabSwitch",
                    ) { activeTab ->
                    when (activeTab) {
                        0 -> {
                            val filteredLocal = remember(localChats.toList(), guestChatSearch) {
                                val q = guestChatSearch.trim()
                                if (q.isEmpty()) localChats.toList()
                                else localChats.filter {
                                    it.title.contains(q, ignoreCase = true) ||
                                        it.lastMessageText.contains(q, ignoreCase = true)
                                }
                            }
                            Column(
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                WesalSectionTopBar(
                                    title = stringResource(R.string.app_name),
                                    isBrandTitle = true,
                                    titleBadge = "الوضع المحلي",
                                    searchEnabled = true,
                                    isSearchExpanded = isGuestChatSearchExpanded,
                                    onSearchExpandedChange = { isGuestChatSearchExpanded = it },
                                    searchQuery = guestChatSearch,
                                    onSearchQueryChange = { guestChatSearch = it },
                                    searchPlaceholder = stringResource(R.string.search_chats_hint),
                                    searchTestTag = "guest_chats_search_input",
                                    overflowActions = listOf(
                                        TopBarOverflowAction("مفكرة محلية جديدة", Icons.Rounded.AddComment) {
                                            showNewLocalChatDialog = true
                                        },
                                        TopBarOverflowAction(stringResource(R.string.share_app_apk_short), Icons.Rounded.Share) {
                                            scope.launch {
                                                ApkShareHelper.shareAppApk(context).onFailure { err ->
                                                snackbarHostState.showSnackbar(
                                                    err.localizedMessage ?: shareFailedFallback
                                                )
                                                }
                                            }
                                        },
                                        TopBarOverflowAction("تسجيل الدخول بحساب Google", Icons.Rounded.Lock, onClick = triggerGoogleUpgrade),
                                    ),
                                )
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FrostedGlassSurface(
                                        shape = RoundedCornerShape(WesalDimens.RadiusLg),
                                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                        elevation = 0.dp,
                                        modifier = Modifier
                                            .widthIn(max = 720.dp)
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 6.dp)
                                            .testTag("guest_local_mode_banner"),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Text(
                                                text = "أنت في الوضع المحلي بدون سحابة؛ لن تصلك رسائل الآخرين ولن يعمل البحث عبر @username.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f),
                                            )
                                            TextButton(
                                                onClick = triggerGoogleUpgrade,
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = WesalDimens.TouchMin)
                                                    .testTag("guest_upgrade_google_button"),
                                            ) {
                                                Text(
                                                    text = "تسجيل Google",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))

                                if (filteredLocal.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .padding(bottom = bottomPad),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        EmptyStatePanel(
                                            icon = Icons.Rounded.AddComment,
                                            title = "لا توجد ملاحظات مطابقة",
                                            subtitle = "أنشئ مفكرة محلية جديدة أو غيّر عبارة البحث",
                                            actionLabel = "مفكرة جديدة",
                                            actionIcon = Icons.Rounded.AddComment,
                                            onActionClick = { showNewLocalChatDialog = true },
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier.weight(1f).fillMaxWidth(),
                                        contentAlignment = Alignment.TopCenter,
                                    ) {
                                        LazyColumn(
                                            modifier = Modifier
                                                .widthIn(max = 720.dp)
                                                .fillMaxSize(),
                                            contentPadding = PaddingValues(
                                                start = 16.dp,
                                                end = 16.dp,
                                                top = 4.dp,
                                                bottom = bottomPad + 88.dp,
                                            ),
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            items(filteredLocal, key = { it.id }) { chat ->
                                                val isSaved = chat.id == "guest_saved"
                                                FrostedGlassSurface(
                                                    shape = RoundedCornerShape(WesalDimens.RadiusLg),
                                                    containerColor = glass.glassHigh,
                                                    elevation = 0.dp,
                                                    onClick = { activeChatId = chat.id },
                                                    modifier = Modifier.fillMaxWidth(),
                                                ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 14.dp, vertical = 13.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    WesalAvatar(
                                                        name = chat.title,
                                                        size = 54.dp,
                                                        isGroup = chat.resolvedType() == ChatType.GROUP,
                                                        isSavedMessages = isSaved,
                                                    )
                                                    Spacer(modifier = Modifier.width(14.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                        ) {
                                                            Text(chat.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                            Text(
                                                                formatChatListTime(chat.lastMessageAt),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                        Text(
                                                            chat.lastMessageText,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    }
                                }
                            }
                        }

                        1 -> Column(modifier = Modifier.fillMaxSize()) {
                            WesalSectionTopBar(
                                title = stringResource(R.string.tab_status),
                                titleBadge = "محلي",
                                actions = {
                                    WesalActionIconButton(
                                        icon = Icons.Rounded.AddCircleOutline,
                                        contentDescription = "إضافة حالة نصية",
                                        onClick = { showTextStatusDialog = true },
                                    )
                                },
                                overflowActions = listOf(
                                    TopBarOverflowAction("تسجيل الدخول بحساب Google", Icons.Rounded.Lock, onClick = triggerGoogleUpgrade),
                                ),
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                            LazyColumn(
                                modifier = Modifier
                                    .widthIn(max = 720.dp)
                                    .fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 12.dp,
                                    bottom = bottomPad + 92.dp,
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                            item {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    contentPadding = PaddingValues(horizontal = 4.dp),
                                ) {
                                    item(key = "guest_my_status_ring") {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.clickable {
                                                if (localStatuses.isNotEmpty()) viewingGuestStory = true
                                                else showTextStatusDialog = true
                                            },
                                        ) {
                                            Box(modifier = Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                                                if (localStatuses.isNotEmpty()) {
                                                    SegmentedStatusRing(segmentCount = localStatuses.size, hasUnseen = true, size = 66.dp) {
                                                        WesalAvatar(name = guestName, size = 56.dp)
                                                    }
                                                } else {
                                                    WesalAvatar(name = guestName, size = 58.dp)
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .size(24.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primary)
                                                        .border(2.dp, glass.canvasBase, CircleShape)
                                                        .clickable { showTextStatusDialog = true },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(Icons.Rounded.Add, contentDescription = "إضافة حالة نصية", tint = Color.White, modifier = Modifier.size(15.dp))
                                                }
                                            }
                                            Text("حالتي", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }

                            item {
                                FrostedGlassSurface(
                                    shape = RoundedCornerShape(WesalDimens.RadiusLg),
                                    containerColor = glass.glassHigh,
                                    elevation = 0.dp,
                                    onClick = { showTextStatusDialog = true },
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier.size(40.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Edit,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("نشر حالة نصية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text("شارك أفكارك بخلفيات متدرجة محلياً أو سجّل بحساب Google للمزامنة", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }

                            if (localStatuses.isEmpty()) {
                                item {
                                    EmptyStatePanel(
                                        icon = Icons.Rounded.Edit,
                                        title = stringResource(R.string.empty_status_title),
                                        subtitle = "أنشئ حالة نصية محلية أو سجّل الدخول بحساب Google لمشاركة الحالات مع جهات اتصالك.",
                                        actionLabel = "إضافة حالة نصية",
                                        actionIcon = Icons.Rounded.Edit,
                                        onActionClick = { showTextStatusDialog = true },
                                    )
                                }
                            } else {
                                items(localStatuses, key = { it.id }) { status ->
                                    var menuExpanded by remember { mutableStateOf(false) }
                                    FrostedGlassSurface(
                                        shape = RoundedCornerShape(WesalDimens.RadiusLg),
                                        containerColor = glass.glassMedium,
                                        elevation = 0.dp,
                                        onClick = { viewingGuestStory = true },
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                    modifier = Modifier.size(40.dp),
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = when (status.resolvedType()) {
                                                                StatusType.TEXT -> Icons.Rounded.TextFields
                                                                StatusType.VIDEO -> Icons.Rounded.Videocam
                                                                StatusType.IMAGE -> Icons.Rounded.Image
                                                            },
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            modifier = Modifier.size(20.dp),
                                                        )
                                                    }
                                                }
                                                Column {
                                                    val durMs = localVideoDurations[status.id]
                                                    Text(
                                                        text = when (status.resolvedType()) {
                                                            StatusType.TEXT -> "حالة نصية محلية"
                                                            StatusType.VIDEO -> if (durMs != null) "قصة فيديو محلية • ${formatDurationMillis(durMs)}" else "قصة فيديو محلية"
                                                            StatusType.IMAGE -> "قصة مصورة محلية"
                                                        },
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    val cap = status.caption
                                                    if (!cap.isNullOrBlank()) {
                                                        Text(
                                                            text = cap,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                            }
                                            Box {
                                                IconButton(
                                                    onClick = { menuExpanded = true },
                                                    modifier = Modifier.size(48.dp),
                                                ) {
                                                    Icon(Icons.Rounded.MoreVert, contentDescription = "خيارات القصة")
                                                }
                                                DropdownMenu(
                                                    expanded = menuExpanded,
                                                    onDismissRequest = { menuExpanded = false },
                                                    containerColor = glass.glassHigh,
                                                ) {
                                                    DropdownMenuItem(
                                                        text = { Text("عرض القصة") },
                                                        leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                                                        onClick = {
                                                            menuExpanded = false
                                                            viewingGuestStory = true
                                                        },
                                                    )
                                                    DropdownMenuItem(
                                                        text = { Text("حذف القصة", color = glass.missedCallRed) },
                                                        onClick = {
                                                            menuExpanded = false
                                                            storyPendingDelete = status
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        }
                        }

                        2 -> {
                            val localGroups = localChats.filter { it.resolvedType() == ChatType.GROUP }
                            Column(modifier = Modifier.fillMaxSize()) {
                                WesalSectionTopBar(
                                    title = stringResource(R.string.tab_communities),
                                    actions = {
                                        WesalActionIconButton(
                                            icon = Icons.Rounded.GroupAdd,
                                            contentDescription = "مجموعة محلية جديدة",
                                            onClick = { showNewLocalChatDialog = true },
                                        )
                                    },
                                    overflowActions = listOf(
                                        TopBarOverflowAction("تسجيل الدخول بحساب Google", Icons.Rounded.Lock, onClick = triggerGoogleUpgrade),
                                    ),
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.TopCenter,
                                ) {
                                LazyColumn(
                                    modifier = Modifier
                                        .widthIn(max = 720.dp)
                                        .fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 12.dp,
                                        bottom = bottomPad + 88.dp,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                if (localGroups.isNotEmpty()) {
                                    items(localGroups, key = { it.id }) { grp ->
                                        FrostedGlassSurface(
                                            shape = RoundedCornerShape(WesalDimens.RadiusLg),
                                            containerColor = glass.glassHigh,
                                            elevation = 0.dp,
                                            onClick = { activeChatId = grp.id },
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                WesalAvatar(name = grp.title, isGroup = true, size = 48.dp)
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(grp.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                    Text(grp.lastMessageText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                        }
                                    }
                                }
                                item {
                                    EmptyStatePanel(
                                        icon = Icons.Rounded.Groups,
                                        title = "المجتمعات والقنوات",
                                        subtitle = "سجّل الدخول بحساب Google للانضمام إلى المجموعات العامة والقنوات المباشرة.",
                                        actionLabel = stringResource(R.string.sign_in_with_google),
                                        actionIcon = Icons.Rounded.Lock,
                                        onActionClick = triggerGoogleUpgrade,
                                    )
                                }
                            }
                            }
                            }
                        }

                        // Tab 3 (Calls) temporarily paused; slot 3 routes to Settings.
                        -1 -> Column(modifier = Modifier.fillMaxSize()) {
                            WesalSectionTopBar(title = stringResource(R.string.tab_calls))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(bottom = bottomPad),
                                contentAlignment = Alignment.Center,
                            ) {
                                EmptyStatePanel(
                                    icon = Icons.Rounded.Call,
                                    title = stringResource(R.string.empty_calls_title),
                                    subtitle = "تتطلب المكالمات الصوتية والمرئية المباشرة تسجيل الدخول بحساب Google.",
                                    actionLabel = stringResource(R.string.sign_in_with_google),
                                    actionIcon = Icons.Rounded.Lock,
                                    onActionClick = triggerGoogleUpgrade,
                                )
                            }
                        }

                        3 -> Column(modifier = Modifier.fillMaxSize()) {
                            WesalSectionTopBar(
                                title = stringResource(R.string.tab_settings),
                                onBack = { selectedTab = 0 },
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                            Column(
                                modifier = Modifier
                                    .widthIn(max = 720.dp)
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 12.dp,
                                        bottom = bottomPad + 24.dp,
                                    ),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                            FrostedGlassSurface(
                                shape = RoundedCornerShape(WesalDimens.RadiusLg),
                                containerColor = glass.glassHigh,
                                elevation = 0.dp,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    WesalAvatar(name = guestName, size = 60.dp)
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(guestName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                        Text(guestAbout, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }

                            // Notifications preferences card
                            FrostedGlassSurface(
                                shape = RoundedCornerShape(WesalDimens.RadiusLg),
                                containerColor = glass.glassHigh,
                                elevation = 0.dp,
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.NotificationsActive,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(21.dp),
                                        )
                                        Text("الإشعارات والتنبيهات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    }
                                    HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.35f), thickness = WesalDimens.DividerThickness)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text("تفعيل الإشعارات", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Switch(
                                            checked = notificationsEnabled,
                                            onCheckedChange = { enabled ->
                                                scope.launch { themePreferencesRepository.setNotificationsEnabled(enabled) }
                                            },
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("الاهتزاز اللمسي داخل المحادثات", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                "نبضة لمسية خفيفة عند الإرسال والتفاعل بدون أصوات",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Switch(
                                            checked = inAppSoundsEnabled,
                                            onCheckedChange = { enabled ->
                                                if (enabled) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                scope.launch { themePreferencesRepository.setInAppSoundsEnabled(enabled) }
                                            },
                                        )
                                    }
                                    HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.35f), thickness = WesalDimens.DividerThickness)
                                    Text("صوت إشعارات النظام", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        NotificationTonePreset.entries.forEach { preset ->
                                            val sel = notificationTone == preset
                                            FilterChip(
                                                selected = sel,
                                                onClick = {
                                                    if (preset != NotificationTonePreset.SILENT) {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                    scope.launch {
                                                        themePreferencesRepository.setNotificationTone(preset)
                                                    }
                                                },
                                                label = {
                                                    Text(
                                                        text = preset.labelAr,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                                                    )
                                                },
                                                shape = RoundedCornerShape(WesalDimens.RadiusSm),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                ),
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = WesalDimens.TouchMin)
                                                    .testTag("guest_tone_chip_${preset.name}"),
                                            )
                                        }
                                    }
                                }
                            }

                            // Wallpaper preset card with live mini preview
                            FrostedGlassSurface(
                                shape = RoundedCornerShape(WesalDimens.RadiusLg),
                                containerColor = glass.glassHigh,
                                elevation = 0.dp,
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Palette,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(21.dp),
                                        )
                                        Text("خلفية المحادثة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(98.dp)
                                            .clip(RoundedCornerShape(WesalDimens.RadiusMd))
                                            .border(0.8.dp, glass.glassBorderSubtle, RoundedCornerShape(WesalDimens.RadiusMd)),
                                    ) {
                                        ChatAuroraWallpaper(
                                            preset = wallpaperPreset,
                                            modifier = Modifier.matchParentSize(),
                                        )
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.Start)
                                                    .clip(RoundedCornerShape(WesalDimens.RadiusMd))
                                                    .background(glass.receivedBubble)
                                                    .border(0.8.dp, glass.glassBorderHighlight, RoundedCornerShape(WesalDimens.RadiusMd))
                                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                            ) {
                                                Text("معاينة خلفية المحادثة", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.End)
                                                    .clip(RoundedCornerShape(WesalDimens.RadiusMd))
                                                    .background(MaterialTheme.colorScheme.primary)
                                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                            ) {
                                                Text("تصميم هادئ ومتناغم", style = MaterialTheme.typography.bodySmall, color = Color.White)
                                            }
                                        }
                                    }

                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        items(WallpaperPreset.entries) { preset ->
                                            val sel = wallpaperPreset == preset
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(WesalDimens.RadiusMd))
                                                    .clickable {
                                                        scope.launch { themePreferencesRepository.setWallpaperPreset(preset) }
                                                    }
                                                    .padding(4.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(56.dp)
                                                        .clip(RoundedCornerShape(WesalDimens.RadiusMd))
                                                        .background(Brush.linearGradient(listOf(preset.primaryTint, preset.secondaryTint)))
                                                        .border(if (sel) 2.5.dp else 0.8.dp, if (sel) MaterialTheme.colorScheme.primary else glass.glassBorderSubtle, RoundedCornerShape(WesalDimens.RadiusMd)),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    if (sel) Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                }
                                                Text(preset.displayName, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }

                            FrostedGlassSurface(
                                shape = RoundedCornerShape(WesalDimens.RadiusLg),
                                containerColor = glass.glassHigh,
                                elevation = 0.dp,
                                onClick = {
                                    scope.launch {
                                        ApkShareHelper.shareAppApk(context).onFailure { err ->
                                            snackbarHostState.showSnackbar(
                                                err.localizedMessage ?: shareFailedFallback
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("guest_share_apk_button"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(id = R.string.share_app_apk_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = stringResource(id = R.string.share_app_apk_subtitle),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            GlassGradientButton(
                                text = "الربط والمزامنة بحساب Google",
                                icon = Icons.Rounded.Lock,
                                onClick = triggerGoogleUpgrade,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            OutlinedButton(
                                onClick = onExitGuest,
                                shape = RoundedCornerShape(WesalDimens.RadiusLg),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = WesalDimens.ButtonHeightLg),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("العودة إلى شاشة الدخول", style = MaterialTheme.typography.labelLarge)
                            }
                            }
                            }
                        }
                    }
                    }
                }
            }
        }
    }

    if (showNewLocalChatDialog) {
        var titleInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewLocalChatDialog = false },
            containerColor = glass.glassHigh,
            title = { Text("محادثة / مفكرة محلية جديدة") },
            text = {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it.take(60) },
                    label = { Text("العنوان") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = UUID.randomUUID().toString()
                        localChats.add(
                            0,
                            Chat(
                                id = id,
                                type = ChatType.GROUP.name,
                                title = titleInput.trim(),
                                participantIds = listOf(GUEST_UID),
                                lastMessageText = "تم الإنشاء محلياً",
                                lastMessageAt = Timestamp.now(),
                                createdAt = Timestamp.now(),
                            )
                        )
                        showNewLocalChatDialog = false
                        activeChatId = id
                    },
                    enabled = titleInput.isNotBlank(),
                ) { Text("إنشاء") }
            },
            dismissButton = {
                TextButton(onClick = { showNewLocalChatDialog = false }) { Text("إلغاء") }
            },
        )
    }

    if (showTextStatusDialog) {
        var textInput by remember { mutableStateOf("") }
        var selectedPreset by remember { mutableStateOf(StatusBackgroundPreset.OBSIDIAN) }
        AlertDialog(
            onDismissRequest = { showTextStatusDialog = false },
            containerColor = glass.glassHigh,
            title = { Text("حالة نصية محلية جديدة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Brush.linearGradient(statusPresetGradientColors(selectedPreset)))
                            .padding(14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = textInput.ifBlank { "معاينة نص الحالة" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { if (it.length <= 280) textInput = it },
                        label = { Text("اكتب نص الحالة") },
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(StatusBackgroundPreset.entries) { preset ->
                            val isSelected = selectedPreset == preset
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(statusPresetGradientColors(preset)))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.3f),
                                        shape = CircleShape,
                                    )
                                    .clickable { selectedPreset = preset },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val clean = textInput.trim()
                        if (clean.isNotEmpty()) {
                            localStatuses.add(
                                StatusItem(
                                    id = UUID.randomUUID().toString(),
                                    authorId = GUEST_UID,
                                    authorName = guestName,
                                    type = StatusType.TEXT.name,
                                    caption = clean,
                                    backgroundPreset = selectedPreset.id,
                                    createdAt = Timestamp.now(),
                                )
                            )
                            showTextStatusDialog = false
                            scope.launch { snackbarHostState.showSnackbar("تمت إضافة حالة نصية محلية") }
                        }
                    },
                    enabled = textInput.isNotBlank(),
                ) { Text("نشر") }
            },
            dismissButton = {
                TextButton(onClick = { showTextStatusDialog = false }) { Text("إلغاء") }
            },
        )
    }

    if (false && showMediaStoryChooser) {
        ModalBottomSheet(
            onDismissRequest = { showMediaStoryChooser = false },
            containerColor = glass.glassHigh,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("إضافة قصة محلية", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "اختر صورة أو مقطع فيديو لقصتك اليومية",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(WesalDimens.RadiusLg),
                        containerColor = glass.glassMedium,
                        elevation = 0.dp,
                        onClick = {
                            showMediaStoryChooser = false
                            mediaStatusPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                            Text("صورة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                    }

                    FrostedGlassSurface(
                        shape = RoundedCornerShape(WesalDimens.RadiusLg),
                        containerColor = glass.glassMedium,
                        elevation = 0.dp,
                        onClick = {
                            showMediaStoryChooser = false
                            mediaStatusPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Videocam, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(28.dp))
                            Text("فيديو", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    val pendingDelete = storyPendingDelete
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { storyPendingDelete = null },
            containerColor = glass.glassHigh,
            title = { Text("حذف القصة؟") },
            text = { Text("سيتم حذف هذه القصة المحلية نهائياً.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        localStatuses.remove(pendingDelete)
                        storyPendingDelete = null
                    },
                ) {
                    Text("حذف", color = glass.missedCallRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { storyPendingDelete = null }) { Text("إلغاء") }
            },
        )
    }

    if (viewingGuestStory && localStatuses.isNotEmpty()) {
        StatusStoryViewerDialog(
            group = AuthorStatusGroup(
                authorId = GUEST_UID,
                authorName = guestName,
                authorColorIndex = 0,
                statuses = localStatuses.toList(),
                hasUnseen = true,
            ),
            currentUserId = GUEST_UID,
            onMarkViewed = {},
            onDelete = { id ->
                localStatuses.removeAll { it.id == id }
                if (localStatuses.isEmpty()) viewingGuestStory = false
            },
            onDismiss = { viewingGuestStory = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GuestChatRoom(
    chat: Chat,
    messages: List<Message>,
    guestName: String,
    onBack: () -> Unit,
    onSendMessage: (Message) -> Unit,
    onReact: (Message, String) -> Unit,
    onEdit: (String, String) -> Unit,
    onPinToggle: (Message) -> Unit,
    onUnpin: () -> Unit,
    onDeleteMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val glass = LocalWesalColors.current
    val voiceManager = remember(context) { VoiceNoteManager(context.applicationContext) }
    val isRecording by voiceManager.isRecording.collectAsStateWithLifecycle()
    val recordingDurationMs by voiceManager.recordingDurationMs.collectAsStateWithLifecycle()
    val liveAmplitudes by voiceManager.liveAmplitudes.collectAsStateWithLifecycle()
    val playbackState by voiceManager.playbackState.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        onDispose { voiceManager.release() }
    }

    var inputText by remember { mutableStateOf("") }
    var showEmojiDrawer by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var inChatQuery by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<Message?>(null) }
    var editingMessage by remember { mutableStateOf<Message?>(null) }
    var overlayMessage by remember { mutableStateOf<Message?>(null) }
    var fullscreenImageBase64 by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    val displayMessages = remember(messages, inChatQuery, showSearchBar) {
        val q = inChatQuery.trim()
        if (!showSearchBar || q.isEmpty()) messages
        else messages.filter { it.text.contains(q, ignoreCase = true) || (it.fileName?.contains(q, ignoreCase = true) == true) }
    }

    LaunchedEffect(displayMessages.size) {
        if (displayMessages.isNotEmpty() && !showSearchBar) {
            listState.animateScrollToItem(displayMessages.lastIndex)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                MediaCompressor.compressImageToBase64(context, uri).onSuccess { b64 ->
                    onSendMessage(
                        Message(
                            id = UUID.randomUUID().toString(),
                            chatId = chat.id,
                            senderId = GUEST_UID,
                            senderName = guestName,
                            type = MessageType.IMAGE.name,
                            mediaBase64 = b64,
                            readBy = listOf(GUEST_UID),
                            createdAt = Timestamp.now(),
                        )
                    )
                }
            }
        }
    }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                MediaCompressor.readFileToBase64(context, uri).onSuccess { doc ->
                    onSendMessage(
                        Message(
                            id = UUID.randomUUID().toString(),
                            chatId = chat.id,
                            senderId = GUEST_UID,
                            senderName = guestName,
                            type = MessageType.FILE.name,
                            mediaBase64 = doc.base64,
                            fileName = doc.fileName,
                            mimeType = doc.mimeType,
                            fileSizeBytes = doc.sizeBytes,
                            readBy = listOf(GUEST_UID),
                            createdAt = Timestamp.now(),
                        )
                    )
                }.onFailure { err ->
                    snackbarHostState.showSnackbar(err.localizedMessage ?: "تعذر إرفاق الملف")
                }
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) voiceManager.startRecording(scope)
    }

    BackHandler(onBack = onBack)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            WesalConversationHeader(
                isSelectionMode = false,
                isSearchExpanded = showSearchBar,
                searchQuery = inChatQuery,
                onSearchQueryChange = { inChatQuery = it },
                onCollapseSearch = { showSearchBar = false },
                selectionContent = {},
                normalContent = {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع", modifier = Modifier.size(23.dp))
                    }
                    WesalAvatar(
                        name = chat.title,
                        size = 42.dp,
                        isSavedMessages = chat.id == "guest_saved",
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(chat.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("مساحة محلية تفاعلية", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    WesalOverflowMenuButton(
                        actions = listOf(
                            TopBarOverflowAction(
                                label = if (showSearchBar) "إغلاق البحث" else "بحث في المحادثة",
                                icon = Icons.Rounded.Search,
                            ) {
                                showSearchBar = !showSearchBar
                                if (!showSearchBar) inChatQuery = ""
                            },
                        ),
                    )
                },
                extraBannerContent = {
                    AnimatedVisibility(visible = !chat.pinnedMessagePreview.isNullOrBlank()) {
                        PinnedMessageGlassBar(
                            preview = chat.pinnedMessagePreview.orEmpty(),
                            onClick = {
                                val targetIdx = displayMessages.indexOfFirst { it.id == chat.pinnedMessageId }
                                if (targetIdx >= 0) {
                                    scope.launch { listState.animateScrollToItem(targetIdx) }
                                }
                            },
                            onUnpin = onUnpin,
                        )
                    }
                },
            )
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
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item(key = "guest_date_today", contentType = "date_header") { GlassDateSeparator(label = "اليوم") }
                    items(
                        items = displayMessages,
                        key = { it.id },
                        contentType = { it.resolvedType() },
                    ) { msg ->
                        GlassMessageBubble(
                            message = msg,
                            isMine = true,
                            isGroupChat = false,
                            currentUserId = GUEST_UID,
                            selectionMode = false,
                            isSelected = false,
                            isHighlighted = false,
                            playbackState = playbackState,
                            onToggleAudio = {
                                msg.mediaBase64?.let { voiceManager.togglePlayback(msg.id, it, scope) }
                            },
                            onOpenImage = { fullscreenImageBase64 = it },
                            onOpenFile = {
                                msg.mediaBase64?.let {
                                    MediaCompressor.openBase64File(context, it, msg.fileName ?: "file", msg.mimeType ?: "*/*")
                                }
                            },
                            onReplySwipe = {
                                editingMessage = null
                                replyingTo = msg
                            },
                            onReplyPreviewClick = {},
                            onReactionClick = { emoji -> onReact(msg, emoji) },
                            onLongClick = { overlayMessage = msg },
                            onSelectToggle = {},
                        )
                    }
                }

                if (isRecording) {
                    GlassRecordingBar(
                        durationMs = recordingDurationMs,
                        amplitudes = liveAmplitudes,
                        onCancel = { voiceManager.cancelRecording() },
                        onSend = {
                            voiceManager.stopAndBuildRecording().onSuccess { rec ->
                                onSendMessage(
                                    Message(
                                        id = UUID.randomUUID().toString(),
                                        chatId = chat.id,
                                        senderId = GUEST_UID,
                                        senderName = guestName,
                                        type = MessageType.AUDIO.name,
                                        mediaBase64 = rec.base64,
                                        durationMs = rec.durationMs,
                                        waveform = rec.waveform,
                                        readBy = listOf(GUEST_UID),
                                        createdAt = Timestamp.now(),
                                    )
                                )
                            }
                        },
                    )
                } else {
                    FloatingGlassComposer(
                        text = inputText,
                        onTextChange = { inputText = it },
                        replyingTo = replyingTo,
                        editingMessage = editingMessage,
                        onCancelReplyOrEdit = {
                            if (editingMessage != null) {
                                inputText = ""
                                editingMessage = null
                            } else {
                                replyingTo = null
                            }
                        },
                        showEmojiDrawer = showEmojiDrawer,
                        onToggleEmojiDrawer = { showEmojiDrawer = !showEmojiDrawer },
                        onEmojiSelected = { inputText += it },
                        onAttachClick = { showAttachSheet = true },
                        onSendOrSaveClick = {
                            val clean = inputText.trim()
                            if (clean.isNotEmpty()) {
                                val ed = editingMessage
                                if (ed != null) {
                                    onEdit(ed.id, clean)
                                    editingMessage = null
                                } else {
                                    onSendMessage(
                                        Message(
                                            id = UUID.randomUUID().toString(),
                                            chatId = chat.id,
                                            senderId = GUEST_UID,
                                            senderName = guestName,
                                            type = MessageType.TEXT.name,
                                            text = clean,
                                            replyToId = replyingTo?.id,
                                            replyPreview = replyingTo?.text?.take(100),
                                            readBy = listOf(GUEST_UID),
                                            createdAt = Timestamp.now(),
                                        )
                                    )
                                    replyingTo = null
                                }
                                inputText = ""
                                showEmojiDrawer = false
                            }
                        },
                        onMicClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (granted) voiceManager.startRecording(scope) else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        showAttachButton = false,
                    )
                }
            }
        }
    }

    if (false && showAttachSheet) {
        ModalBottomSheet(onDismissRequest = { showAttachSheet = false }, containerColor = glass.glassHigh) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("إرفاق وسائط محلية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(WesalDimens.RadiusLg),
                        containerColor = glass.glassMedium,
                        elevation = 0.dp,
                        onClick = {
                            showAttachSheet = false
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                            Text("صورة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    FrostedGlassSurface(
                        shape = RoundedCornerShape(WesalDimens.RadiusLg),
                        containerColor = glass.glassMedium,
                        elevation = 0.dp,
                        onClick = {
                            showAttachSheet = false
                            docPicker.launch(arrayOf("*/*"))
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Description, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(28.dp))
                            Text("مستند / ملف", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    val ctxMsg = overlayMessage
    if (ctxMsg != null) {
        MessageContextOverlay(
            message = ctxMsg,
            currentUserId = GUEST_UID,
            isPinned = chat.pinnedMessageId == ctxMsg.id,
            onReact = { emoji ->
                onReact(ctxMsg, emoji)
                overlayMessage = null
            },
            onReply = {
                editingMessage = null
                replyingTo = ctxMsg
                overlayMessage = null
            },
            onCopy = {
                clipboard.setText(AnnotatedString(ctxMsg.text))
                overlayMessage = null
                scope.launch { snackbarHostState.showSnackbar("تم نسخ النص") }
            },
            onForward = {
                overlayMessage = null
                scope.launch { snackbarHostState.showSnackbar("سجّل بحساب Google لإعادة التوجيه لمحادثات أخرى") }
            },
            onEdit = {
                replyingTo = null
                editingMessage = ctxMsg
                inputText = ctxMsg.text
                overlayMessage = null
            },
            onPinToggle = {
                onPinToggle(ctxMsg)
                overlayMessage = null
            },
            onSelect = { overlayMessage = null },
            onDelete = {
                onDeleteMessage(ctxMsg.id)
                overlayMessage = null
            },
            onDismiss = { overlayMessage = null },
        )
    }

    val fullImg = fullscreenImageBase64
    if (fullImg != null) {
        val bmp by produceState(
            initialValue = MediaCompressor.getCachedBitmap(fullImg),
            fullImg,
        ) {
            value = MediaCompressor.decodeBase64ToBitmapAsync(fullImg)
        }
        Dialog(onDismissRequest = { fullscreenImageBase64 = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            CompositionLocalProvider(
                com.example.ui.components.LocalWesalSky provides null,
                com.example.ui.components.LocalWesalInsideSkySource provides false,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0F172A))
                        .clickable { fullscreenImageBase64 = null },
                    contentAlignment = Alignment.Center,
                ) {
                    val readyBmp = bmp
                    if (readyBmp != null) {
                        Image(bitmap = readyBmp.asImageBitmap(), contentDescription = "عرض الصورة", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                    }
                    IconButton(
                        onClick = { fullscreenImageBase64 = null },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(16.dp)
                            .size(WesalDimens.TouchMin),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White)
                    }
                }
            }
        }
    }
}
