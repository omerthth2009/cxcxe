package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.media.ChatMediaManager
import com.example.data.media.MediaAttachmentKind
import com.example.data.media.MediaCompressor
import com.example.data.media.MediaUploadProgress
import com.example.data.media.VoiceExportResult
import com.example.data.media.VoiceNoteManager
import com.example.data.model.CallType
import com.example.data.model.Chat
import com.example.data.model.ChatType
import com.example.data.model.DirectoryUser
import com.example.data.model.Message
import com.example.data.model.MessageType
import com.example.data.model.OutboxMessage
import com.example.data.model.OutboxStatus
import com.example.data.notifications.WesalNotificationHelper
import com.example.data.model.AvatarFramePreset
import com.example.data.model.PresenceStatus
import com.example.data.model.ProfileBadgePreset
import com.example.ui.components.WesalAvatar
import com.example.ui.components.WesalProfileBadgeIcon
import com.example.data.model.UiState
import com.example.ui.components.AnimatedTypingDots
import com.example.ui.components.ChatAuroraWallpaper
import com.example.ui.components.CreatePollBottomSheet
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FloatingGlassComposer
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.FullscreenVideoPlayerDialog
import com.example.ui.components.GlassDateSeparator
import com.example.ui.components.GlassMessageBubble
import com.example.ui.components.GlassRecordingBar
import com.example.ui.components.GlassSkeletonList
import com.example.ui.components.GlassVoicePreviewBar
import com.example.ui.components.GroupActivitiesBottomSheet
import com.example.ui.components.LocationDetailPreviewDialog
import com.example.ui.components.LocationSharePreviewDialog
import com.example.ui.components.MediaAttachmentPreviewBar
import com.example.ui.components.MessageContextOverlay
import com.example.ui.components.MiniVoicePlayerBanner
import com.example.ui.components.PendingLocationDraft
import com.example.ui.components.PinnedMessageGlassBar
import com.example.ui.components.TopBarOverflowAction
import com.example.ui.components.UnreadMessagesDivider
import com.example.ui.components.WesalConversationHeader
import com.example.ui.components.WesalLottieLoadingIndicator
import com.example.ui.components.WesalLottieStatusPill
import com.example.ui.components.WesalOverflowMenuButton
import com.example.ui.components.WesalRiveConnectivityIndicator
import com.example.ui.components.WesalSkyProvider
import com.example.ui.components.WesalSkySourceContainer
import com.example.ui.components.ZoomableFullscreenImageDialog
import com.example.ui.components.formatDateSeparator
import com.example.ui.components.formatLastSeen
import com.example.ui.theme.AppAccentPalette
import com.example.ui.theme.LocalWesalColors
import com.example.ui.theme.WallpaperPreset
import com.example.ui.theme.WesalDimens
import com.example.ui.theme.WesalTheme
import com.example.ui.viewmodel.ChatRoomViewModel
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatRoomScreen(
    viewModel: ChatRoomViewModel,
    focusMessageId: String = "",
    onBack: () -> Unit,
    onStartCall: (String) -> Unit,
    onOpenContactInfo: (String) -> Unit,
    onOpenGroupInfo: (String) -> Unit,
    sharedVoiceManager: VoiceNoteManager? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val glass = LocalWesalColors.current

    val chatState by viewModel.chatState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val groupActivitiesState by viewModel.groupActivitiesState.collectAsStateWithLifecycle()
    val isSendingMedia by viewModel.isSendingMedia.collectAsStateWithLifecycle()
    val isPreparingMedia by viewModel.isPreparingMedia.collectAsStateWithLifecycle()
    val stagedAttachments by viewModel.stagedAttachments.collectAsStateWithLifecycle()
    val uploadProgressMap by viewModel.uploadProgressMap.collectAsStateWithLifecycle()
    val replyingTo by viewModel.replyingTo.collectAsStateWithLifecycle()
    val editingMessage by viewModel.editingMessage.collectAsStateWithLifecycle()
    val selectedMessageIds by viewModel.selectedMessageIds.collectAsStateWithLifecycle()
    val allUserChats by viewModel.allUserChats.collectAsStateWithLifecycle()
    val directoryUsers by viewModel.directoryUsers.collectAsStateWithLifecycle()
    val directoryMap by viewModel.directoryMap.collectAsStateWithLifecycle()
    val visibleMessageLimit by viewModel.visibleMessageLimit.collectAsStateWithLifecycle()
    val hasMoreHistory by viewModel.hasMoreHistory.collectAsStateWithLifecycle()
    val isLoadingOlder by viewModel.isLoadingOlder.collectAsStateWithLifecycle()
    val initialDraft by viewModel.initialDraft.collectAsStateWithLifecycle()
    val bookmarkedMessageIds by viewModel.bookmarkedMessageIds.collectAsStateWithLifecycle()
    val profile by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val globalWallpaper by viewModel.globalWallpaperPreset.collectAsStateWithLifecycle()
    val globalAccent by viewModel.globalAccentPalette.collectAsStateWithLifecycle()
    val bubbleStyle by viewModel.bubbleStyle.collectAsStateWithLifecycle()
    val fontScale by viewModel.fontScale.collectAsStateWithLifecycle()
    val perChatWallpaper by viewModel.perChatWallpaper.collectAsStateWithLifecycle()
    val perChatAccent by viewModel.perChatAccent.collectAsStateWithLifecycle()
    val perChatNotifMode by viewModel.perChatNotifMode.collectAsStateWithLifecycle()
    val chatScheduledMessages by viewModel.chatScheduledMessages.collectAsStateWithLifecycle()
    val chatOutboxMessages by viewModel.chatOutboxMessages.collectAsStateWithLifecycle()
    val chatReminders by viewModel.chatReminders.collectAsStateWithLifecycle()
    val inChatFilter by viewModel.inChatFilter.collectAsStateWithLifecycle()
    val aiFeaturesOptIn by viewModel.aiFeaturesOptIn.collectAsStateWithLifecycle()
    val messageTranslations by viewModel.messageTranslations.collectAsStateWithLifecycle()
    val voiceTranscripts by viewModel.voiceTranscripts.collectAsStateWithLifecycle()
    val smartToolsState by viewModel.smartToolsState.collectAsStateWithLifecycle()
    val typingNames by viewModel.activeTypingNames.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val pendingMessagesCount = remember(messagesState) {
        (messagesState as? UiState.Success)?.data?.count { it.pendingSync } ?: 0
    }

    val haptics = LocalHapticFeedback.current
    val ownsVoiceManager = sharedVoiceManager == null
    val voiceManager = remember(context, sharedVoiceManager) {
        sharedVoiceManager ?: VoiceNoteManager(context.applicationContext)
    }
    val isRecording by voiceManager.isRecording.collectAsStateWithLifecycle()
    val isRecordingPaused by voiceManager.isPausedRecording.collectAsStateWithLifecycle()
    val recordingDurationMs by voiceManager.recordingDurationMs.collectAsStateWithLifecycle()
    val liveAmplitudes by voiceManager.liveAmplitudes.collectAsStateWithLifecycle()
    val previewRecording by voiceManager.previewRecording.collectAsStateWithLifecycle()
    val isPreviewPlaying by voiceManager.isPreviewPlaying.collectAsStateWithLifecycle()
    val previewProgress by voiceManager.previewProgress.collectAsStateWithLifecycle()
    val playbackState by voiceManager.playbackState.collectAsStateWithLifecycle()
    val isDictating by voiceManager.isTranscribing.collectAsStateWithLifecycle()
    val isSpeechSupported = remember(voiceManager) { voiceManager.isSpeechRecognitionSupported() }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel.chatId) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.clearTypingNow()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(viewModel.chatId) {
        WesalNotificationHelper.activeChatId = viewModel.chatId
        onDispose {
            if (WesalNotificationHelper.activeChatId == viewModel.chatId) {
                WesalNotificationHelper.activeChatId = null
            }
        }
    }

    DisposableEffect(ownsVoiceManager) {
        onDispose {
            viewModel.clearTypingNow()
            voiceManager.stopVoiceDictation()
            if (ownsVoiceManager) {
                voiceManager.release()
            }
        }
    }

    var savedCategoryFilter by remember(viewModel.chatId) { mutableStateOf("ALL") }

    var inputText by remember { mutableStateOf("") }
    var draftLoaded by remember(viewModel.chatId) { mutableStateOf(false) }
    var showEmojiDrawer by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showPollSheet by remember { mutableStateOf(false) }
    var showInChatSearch by remember { mutableStateOf(false) }
    var inChatQuery by remember { mutableStateOf("") }
    var overlayMessage by remember { mutableStateOf<Message?>(null) }
    var messagesToForward by remember { mutableStateOf<List<Message>?>(null) }
    var fullscreenImageMessage by remember { mutableStateOf<Message?>(null) }
    var fullscreenVideoMessage by remember { mutableStateOf<Message?>(null) }
    var highlightedMessageId by remember { mutableStateOf<String?>(null) }
    var groupCallPickerType by remember { mutableStateOf<CallType?>(null) }
    var threadRootMessage by remember { mutableStateOf<Message?>(null) }
    var editHistoryMessage by remember { mutableStateOf<Message?>(null) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var showScheduledQueueSheet by remember { mutableStateOf(false) }
    var showCustomizationSheet by remember { mutableStateOf(false) }
    var showGroupActivitiesSheet by remember { mutableStateOf(false) }
    var pendingLocationDraft by remember { mutableStateOf<PendingLocationDraft?>(null) }
    var viewedLocationMessage by remember { mutableStateOf<Triple<Double, Double, String>?>(null) }
    var isFetchingLocation by remember { mutableStateOf(false) }
    var ephemeralNextMedia by remember { mutableStateOf(false) }
    var reminderTargetMessage by remember { mutableStateOf<Message?>(null) }
    var showSmartToolsSheet by remember { mutableStateOf(false) }
    var lottieSuccessMessage by remember { mutableStateOf<String?>(null) }
    var wasSendingMedia by remember { mutableStateOf(false) }
    var sentFeedbackNonce by remember { mutableStateOf(0) }

    LaunchedEffect(isSendingMedia) {
        if (isSendingMedia) {
            wasSendingMedia = true
        } else if (wasSendingMedia) {
            wasSendingMedia = false
            lottieSuccessMessage = "تم إرسال الوسائط بنجاح"
        }
    }

    LaunchedEffect(lottieSuccessMessage) {
        if (lottieSuccessMessage != null) {
            delay(1700L)
            lottieSuccessMessage = null
        }
    }

    val listState = rememberLazyListState()
    val selectionMode = selectedMessageIds.isNotEmpty()

    BackHandler(enabled = showInChatSearch || selectionMode) {
        if (selectionMode) {
            viewModel.clearSelection()
        } else {
            showInChatSearch = false
            inChatQuery = ""
            viewModel.resetInChatFilter()
        }
    }

    LaunchedEffect(initialDraft) {
        val draft = initialDraft
        if (!draftLoaded && draft != null) {
            draftLoaded = true
            if (draft.isNotEmpty() && inputText.isEmpty() && editingMessage == null) {
                inputText = draft
            }
        }
    }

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
            viewModel.markMessagesDelivered(chat, msgs)
            viewModel.markMessagesAsRead(chat, msgs)
        }
    }

    val rawMessages = (messagesState as? UiState.Success)?.data ?: emptyList()
    var seenIncomingInitialized by remember(viewModel.chatId) { mutableStateOf(false) }
    var lastKnownIncomingTailId by remember(viewModel.chatId) { mutableStateOf<String?>(null) }
    LaunchedEffect(rawMessages.lastOrNull()?.id, messagesState is UiState.Success) {
        val tail = rawMessages.lastOrNull()
        if (!seenIncomingInitialized) {
            if (messagesState is UiState.Success) {
                seenIncomingInitialized = true
                lastKnownIncomingTailId = tail?.id
            }
        } else if (tail != null && tail.id != lastKnownIncomingTailId) {
            lastKnownIncomingTailId = tail.id
            if (tail.senderId != viewModel.currentUserId && !tail.deleted) {
                viewModel.playIncomingSoundCue()
            }
        }
    }
    val threadCountsByMessageId = remember(rawMessages) {
        rawMessages
            .filter { !it.deleted && !it.replyToId.isNullOrBlank() }
            .groupingBy { it.replyToId!! }
            .eachCount()
    }
    val windowedMessages = remember(rawMessages, visibleMessageLimit) {
        if (rawMessages.size <= visibleMessageLimit) rawMessages
        else rawMessages.takeLast(visibleMessageLimit)
    }
    val hasOlderMessages = (rawMessages.size > windowedMessages.size) || hasMoreHistory

    val displayedMessages = remember(windowedMessages, rawMessages, showInChatSearch, inChatQuery, inChatFilter, savedCategoryFilter) {
        val baseList = if (!showInChatSearch) {
            windowedMessages
        } else if (inChatQuery.isBlank() && !inChatFilter.isActive) {
            windowedMessages
        } else {
            val nowMs = System.currentTimeMillis()
            val cutoffMs = inChatFilter.daysWindow?.let { nowMs - it * 86_400_000L }
            rawMessages.filter { msg ->
                if (msg.deleted) return@filter false
                val qMatch = inChatQuery.isBlank() ||
                    msg.text.contains(inChatQuery, ignoreCase = true) ||
                    msg.senderName.contains(inChatQuery, ignoreCase = true) ||
                    (msg.fileName?.contains(inChatQuery, ignoreCase = true) == true) ||
                    (msg.pollQuestion?.contains(inChatQuery, ignoreCase = true) == true)
                val senderMatch = inChatFilter.senderUid == null || msg.senderId == inChatFilter.senderUid
                val typeMatch = inChatFilter.mediaType == null || msg.resolvedType() == inChatFilter.mediaType
                val impMatch = !inChatFilter.importantOnly || msg.important
                val dateMatch = cutoffMs == null || (msg.createdAt?.toDate()?.time ?: nowMs) >= cutoffMs
                qMatch && senderMatch && typeMatch && impMatch && dateMatch
            }
        }
        when (savedCategoryFilter) {
            "LINKS" -> baseList.filter { !it.deleted && (it.text.contains("http://", ignoreCase = true) || it.text.contains("https://", ignoreCase = true)) }
            "IMAGES" -> baseList.filter { !it.deleted && (it.resolvedType() == MessageType.IMAGE || it.resolvedType() == MessageType.VIDEO) }
            "AUDIO" -> baseList.filter { !it.deleted && it.resolvedType() == MessageType.AUDIO }
            "FILES" -> baseList.filter { !it.deleted && it.resolvedType() == MessageType.FILE }
            "IMPORTANT" -> baseList.filter { !it.deleted && it.important }
            else -> baseList
        }
    }

    var focusHandled by remember(focusMessageId) { mutableStateOf(focusMessageId.isBlank()) }
    LaunchedEffect(focusMessageId, rawMessages, displayedMessages.size) {
        if (focusMessageId.isNotBlank() && rawMessages.isNotEmpty() && !focusHandled) {
            viewModel.ensureMessageVisible(rawMessages, focusMessageId)
            val idx = displayedMessages.indexOfFirst { it.id == focusMessageId }
            if (idx >= 0) {
                focusHandled = true
                val offset = if (hasOlderMessages && !showInChatSearch) 1 else 0
                listState.animateScrollToItem(idx + offset)
                highlightedMessageId = focusMessageId
                delay(1800L)
                highlightedMessageId = null
            }
        }
    }

    var firstUnreadId by remember { mutableStateOf<String?>(null) }
    var lastTailId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(rawMessages.lastOrNull()?.id, rawMessages.size) {
        if (firstUnreadId == null && rawMessages.isNotEmpty()) {
            firstUnreadId = rawMessages.firstOrNull {
                it.senderId != viewModel.currentUserId && viewModel.currentUserId !in it.readBy
            }?.id
        }
        val tailId = displayedMessages.lastOrNull()?.id
        if (displayedMessages.isNotEmpty() && !showInChatSearch && focusHandled && tailId != lastTailId) {
            lastTailId = tailId
            val offset = if (hasOlderMessages) 1 else 0
            listState.animateScrollToItem(displayedMessages.lastIndex + offset)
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

    var pendingPickerKind by remember { mutableStateOf<MediaAttachmentKind?>(null) }

    val multiVisualMediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                viewModel.stagePickedMediaUris(uris, pendingPickerKind)
            }
            pendingPickerKind = null
        },
    )

    val multiMediaDocumentFallbackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                viewModel.stagePickedMediaUris(uris, pendingPickerKind)
            }
            pendingPickerKind = null
        },
    )

    fun launchGalleryMediaPicker(
        mediaType: ActivityResultContracts.PickVisualMedia.VisualMediaType,
        forcedKind: MediaAttachmentKind?,
        fallbackMimeFilter: Array<String>,
    ) {
        pendingPickerKind = forcedKind
        val pickerAvailable = runCatching {
            ActivityResultContracts.PickVisualMedia.isPhotoPickerAvailable(context)
        }.getOrDefault(true)
        if (pickerAvailable) {
            runCatching {
                multiVisualMediaPickerLauncher.launch(PickVisualMediaRequest(mediaType))
            }.onFailure {
                multiMediaDocumentFallbackLauncher.launch(fallbackMimeFilter)
            }
        } else {
            multiMediaDocumentFallbackLauncher.launch(fallbackMimeFilter)
        }
    }

    @SuppressLint("MissingPermission")
    fun fetchLocationForPreview() {
        if (isFetchingLocation) return
        scope.launch {
            isFetchingLocation = true
            try {
                val fused = LocationServices.getFusedLocationProviderClient(context)
                val loc = runCatching {
                    fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null).await()
                }.getOrNull() ?: runCatching {
                    fused.lastLocation.await()
                }.getOrNull()

                if (loc == null) {
                    snackbarHostState.showSnackbar("تعذر تحديد موقعك الحالي. تأكد من تفعيل خدمة الموقع (GPS)")
                } else {
                    val label = withContext(Dispatchers.IO) {
                        runCatching {
                            @Suppress("DEPRECATION")
                            val list = Geocoder(context, Locale("ar")).getFromLocation(loc.latitude, loc.longitude, 1)
                            val addr = list?.firstOrNull()
                            listOfNotNull(addr?.thoroughfare, addr?.locality, addr?.countryName)
                                .filter { it.isNotBlank() }
                                .joinToString("، ")
                        }.getOrNull().orEmpty()
                    }.ifBlank {
                        String.format(Locale.US, "%.5f, %.5f", loc.latitude, loc.longitude)
                    }
                    pendingLocationDraft = PendingLocationDraft(
                        lat = loc.latitude,
                        lng = loc.longitude,
                        label = label,
                        accuracyMeters = if (loc.hasAccuracy()) loc.accuracy else null,
                    )
                }
            } finally {
                isFetchingLocation = false
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { grants ->
            val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            if (granted) {
                fetchLocationForPreview()
            } else {
                scope.launch {
                    snackbarHostState.showSnackbar("يرجى منح صلاحية الموقع لمشاركة موقعك الحالي")
                }
            }
        },
    )

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                scope.launch {
                    ChatMediaManager.inspectAndStageFileUri(context, uri)
                        .onSuccess { staged -> viewModel.sendStagedFile(staged) }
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
    val title = chat?.displayTitle(viewModel.currentUserId, directoryMap) ?: "المحادثة"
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
    val peerDirUser = remember(peerId, directoryMap) {
        peerId?.let { id -> directoryMap[id] }
    }
    val isPeerBlocked = peerId != null && peerId in (profile?.blockedUserIds ?: emptyList())
    val typingSummary = remember(typingNames, isGroup) {
        Chat.formatTypingSummary(typingNames, isGroup)
    }

    val syncedThemeParts = chat?.resolvedThemePreset()?.split("|").orEmpty()
    val effectiveWallpaper = perChatWallpaper
        ?: syncedThemeParts.getOrNull(0)?.takeIf { it.isNotBlank() }?.let { WallpaperPreset.fromRaw(it) }
        ?: globalWallpaper
    val effectiveAccent = perChatAccent
        ?: syncedThemeParts.getOrNull(1)?.takeIf { it.isNotBlank() }?.let { AppAccentPalette.fromRaw(it) }
        ?: globalAccent

    val scrollToMessage: (String) -> Unit = { targetId ->
        viewModel.ensureMessageVisible(rawMessages, targetId)
        val idx = displayedMessages.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            scope.launch {
                val offset = if (hasOlderMessages && !showInChatSearch) 1 else 0
                listState.animateScrollToItem(idx + offset)
                highlightedMessageId = targetId
                delay(1400L)
                highlightedMessageId = null
            }
        }
    }

    WesalTheme(
        wallpaperPreset = effectiveWallpaper,
        accentPalette = effectiveAccent,
        bubbleStyle = bubbleStyle,
        fontScale = fontScale,
    ) {
        val themedGlass = LocalWesalColors.current
        WesalSkyProvider(modifier = Modifier.fillMaxSize()) {
            Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            val overflowMenuActions = buildList {
                add(
                    TopBarOverflowAction(
                        label = if (showInChatSearch) "إغلاق البحث" else "بحث متقدم في المحادثة",
                        icon = Icons.Rounded.Search,
                    ) {
                        showInChatSearch = !showInChatSearch
                        if (!showInChatSearch) {
                            inChatQuery = ""
                            viewModel.resetInChatFilter()
                        }
                    }
                )
                if (chat != null) {
                    add(
                        TopBarOverflowAction(
                            label = "تخصيص المظهر والاختفاء",
                            icon = Icons.Rounded.Palette,
                        ) {
                            showCustomizationSheet = true
                        }
                    )
                    add(
                        TopBarOverflowAction(
                            label = if (chatScheduledMessages.isEmpty()) "الرسائل المجدولة" else "المجدولة (${chatScheduledMessages.size})",
                            icon = Icons.Rounded.Schedule,
                        ) {
                            showScheduledQueueSheet = true
                        }
                    )
                    if (aiFeaturesOptIn) {
                        add(
                            TopBarOverflowAction(
                                label = "ملخص وردود ذكية",
                                icon = Icons.Rounded.AutoAwesome,
                            ) {
                                showSmartToolsSheet = true
                                viewModel.runSmartThreadTools(rawMessages)
                            }
                        )
                    }
                }
                if (chat != null && !isSavedMessages) {
                    if (isGroup) {
                        add(
                            TopBarOverflowAction(
                                label = "أنشطة ومهام المجموعة",
                                icon = Icons.Rounded.Event,
                            ) {
                                showGroupActivitiesSheet = true
                            }
                        )
                    }
                    add(
                        TopBarOverflowAction(
                            label = when {
                                isChannel -> "معلومات القناة"
                                isGroup -> "معلومات المجموعة"
                                else -> "عرض جهة الاتصال"
                            },
                            icon = Icons.Rounded.Info,
                        ) {
                            if (isGroupOrChannel) onOpenGroupInfo(chat.id)
                            else if (peerId != null) onOpenContactInfo(peerId)
                        }
                    )
                }
                if (chat != null) {
                    add(
                        TopBarOverflowAction(
                            label = if (isCurrentChatMuted) "تفعيل الإشعارات" else "كتم الإشعارات",
                            icon = if (isCurrentChatMuted) Icons.Rounded.NotificationsActive else Icons.AutoMirrored.Rounded.VolumeOff,
                        ) {
                            viewModel.toggleMuteCurrentChat()
                        }
                    )
                }
                if (!isGroupOrChannel && !isSavedMessages && peerId != null) {
                    add(
                        TopBarOverflowAction(
                            label = if (isPeerBlocked) "إلغاء حظر المستخدم" else "حظر المستخدم",
                            icon = Icons.Rounded.Block,
                            isDestructive = true,
                        ) {
                            viewModel.toggleBlockPeer(peerId)
                        }
                    )
                }
            }

            WesalConversationHeader(
                isSelectionMode = selectionMode,
                isSearchExpanded = showInChatSearch,
                searchQuery = inChatQuery,
                onSearchQueryChange = { inChatQuery = it },
                onCollapseSearch = { showInChatSearch = false },
                selectionContent = {
                    IconButton(onClick = { viewModel.clearSelection() }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق التحديد", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(23.dp))
                    }
                    Text(
                        text = "${selectedMessageIds.size} محدد",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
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
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
                    }
                    IconButton(
                        onClick = { messagesToForward = selectedMsgs },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Forward, contentDescription = "إعادة توجيه", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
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
                },
                normalContent = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "رجوع",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(23.dp),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = chat != null && !isSavedMessages) {
                                if (chat != null && !isSavedMessages) {
                                    if (isGroupOrChannel) onOpenGroupInfo(chat.id)
                                    else if (peerId != null) onOpenContactInfo(peerId)
                                }
                            }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isChannel) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Campaign,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        } else {
                            WesalAvatar(
                                name = title,
                                size = 44.dp,
                                online = !isGroup && !isSavedMessages && peerDirUser?.online == true && peerDirUser.showOnlineStatus,
                                isGroup = isGroup,
                                isSavedMessages = isSavedMessages,
                                photoUrl = if (!isGroup && !isSavedMessages) peerDirUser?.visiblePhotoUrl() else null,
                                photoBase64 = if (!isGroup && !isSavedMessages) peerDirUser?.visiblePhotoBase64() else null,
                                framePreset = if (!isGroup && !isSavedMessages) peerDirUser?.resolvedAvatarFrame() ?: AvatarFramePreset.CLASSIC else AvatarFramePreset.CLASSIC,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (!isGroup && !isChannel && !isSavedMessages && peerDirUser != null) {
                                    WesalProfileBadgeIcon(
                                        badge = peerDirUser.resolvedProfileBadge(),
                                        size = 18.dp,
                                    )
                                }
                            }
                            if (typingSummary.isNotEmpty() && !isChannel && !isSavedMessages) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    AnimatedTypingDots(color = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = typingSummary,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            } else {
                                val disappearSuffix = if (chat != null && chat.disappearAfterSeconds > 0L) " • ⏱ اختفاء تلقائي" else ""
                                val peerPres = peerDirUser?.visiblePresenceStatus()
                                val peerCustomText = peerDirUser?.visibleCustomStatusText().orEmpty()
                                val peerHandlePrefix = peerDirUser?.username?.takeIf { it.isNotBlank() }?.let { "@$it • " }.orEmpty()
                                val isPeerOnlineNow = !isGroupOrChannel && !isSavedMessages && peerDirUser?.online == true && peerDirUser.showOnlineStatus
                                val subtitle = when {
                                    chat == null -> ""
                                    isSavedMessages -> "مفكرتك السحابية الخاصة"
                                    isChannel -> "${chat.effectiveMemberCount()} مشترك • قناة"
                                    isGroup -> "${chat.participantIds.size} أعضاء"
                                    peerDirUser != null && peerDirUser.showOnlineStatus -> when {
                                        peerCustomText.isNotBlank() -> "$peerHandlePrefix${peerPres?.badgeEmoji ?: ""} $peerCustomText".trim()
                                        peerPres != null && peerPres != PresenceStatus.AVAILABLE ->
                                            "$peerHandlePrefix${peerPres.badgeEmoji} ${peerPres.labelAr} • ${formatLastSeen(peerDirUser.online, peerDirUser.lastSeenAt)}"
                                        else -> "$peerHandlePrefix${formatLastSeen(peerDirUser.online, peerDirUser.lastSeenAt)}"
                                    }
                                    peerHandlePrefix.isNotBlank() -> "${peerHandlePrefix.removeSuffix(" • ")} • متصل عبر وصال"
                                    else -> "متصل عبر وصال"
                                } + disappearSuffix
                                if (subtitle.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        if (isPeerOnlineNow) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(themedGlass.onlinePulse),
                                            )
                                        }
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isPeerOnlineNow) themedGlass.onlinePulse else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (isPeerOnlineNow) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                    ) {
                        if (false && chat != null && !isSavedMessages && !isChannel && (isGroup || !isPeerBlocked)) {
                            IconButton(
                                onClick = {
                                    if (isGroup) groupCallPickerType = CallType.VIDEO
                                    else viewModel.initiateCall(CallType.VIDEO, onStartCall)
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("start_video_call_button"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(themedGlass.surfaceTierInner.copy(alpha = 0.85f))
                                        .border(0.7.dp, themedGlass.glassBorderSubtle.copy(alpha = 0.45f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.Videocam,
                                        contentDescription = "مكالمة مرئية",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    if (isGroup) groupCallPickerType = CallType.AUDIO
                                    else viewModel.initiateCall(CallType.AUDIO, onStartCall)
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("start_audio_call_button"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(themedGlass.surfaceTierInner.copy(alpha = 0.85f))
                                        .border(0.7.dp, themedGlass.glassBorderSubtle.copy(alpha = 0.45f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.Call,
                                        contentDescription = "مكالمة صوتية",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        }

                        WesalOverflowMenuButton(
                            actions = overflowMenuActions,
                            buttonTestTag = "chat_overflow_button",
                        )
                    }
                },
                extraBannerContent = {
                    AnimatedVisibility(visible = !isOnline || pendingMessagesCount > 0) {
                        ChatConnectivityStatusBanner(
                            isOnline = isOnline,
                            pendingCount = pendingMessagesCount,
                        )
                    }
                    val pinnedId = chat?.pinnedMessageId
                    val pinnedPreview = chat?.pinnedMessagePreview
                    AnimatedVisibility(visible = isSavedMessages && !showInChatSearch) {
                        SavedMessagesFilterStrip(
                            selectedCategory = savedCategoryFilter,
                            onSelectCategory = { savedCategoryFilter = it },
                        )
                    }
                    AnimatedVisibility(visible = showInChatSearch) {
                        InChatAdvancedSearchFilterStrip(
                            filter = inChatFilter,
                            currentUserId = viewModel.currentUserId,
                            peerId = peerId,
                            peerName = peerDirUser?.displayName,
                            onUpdateFilter = viewModel::updateInChatFilter,
                            onReset = {
                                inChatQuery = ""
                                viewModel.resetInChatFilter()
                            },
                        )
                    }
                    AnimatedVisibility(visible = playbackState.playingMessageId != null) {
                        MiniVoicePlayerBanner(
                            playbackState = playbackState,
                            onTogglePlay = {
                                val msgId = playbackState.playingMessageId ?: return@MiniVoicePlayerBanner
                                val match = rawMessages.firstOrNull { it.id == msgId }
                                val b64 = match?.mediaBase64.orEmpty()
                                voiceManager.togglePlayback(
                                    messageId = msgId,
                                    base64 = b64,
                                    scope = scope,
                                    title = playbackState.title,
                                    chatId = viewModel.chatId,
                                    mediaUrl = match?.mediaUrl,
                                    storagePath = match?.storagePath,
                                )
                            },
                            onCycleSpeed = { voiceManager.cyclePlaybackSpeed() },
                            onStop = { voiceManager.stopPlayback() },
                        )
                    }
                    AnimatedVisibility(visible = !pinnedId.isNullOrBlank() && !pinnedPreview.isNullOrBlank()) {
                        if (!pinnedId.isNullOrBlank() && !pinnedPreview.isNullOrBlank()) {
                            PinnedMessageGlassBar(
                                preview = pinnedPreview,
                                onClick = { scrollToMessage(pinnedId) },
                                onUnpin = { viewModel.unpinMessage() },
                            )
                        }
                    }
                    val activeReminder = chatReminders.firstOrNull()
                    if (activeReminder != null) {
                        UnreadReminderBanner(
                            reminder = activeReminder,
                            onJumpClick = { scrollToMessage(activeReminder.messageId) },
                            onDismiss = { viewModel.dismissReminder(activeReminder.id) },
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .imePadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            WesalSkySourceContainer(modifier = Modifier.fillMaxSize()) {
                ChatAuroraWallpaper(preset = effectiveWallpaper)
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding()),
            ) {
                AnimatedVisibility(visible = isPreparingMedia || isSendingMedia) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        WesalLottieStatusPill(
                            label = if (isPreparingMedia) "جارٍ تجهيز الوسائط…" else "جارٍ إرسال الوسائط…",
                            isSuccess = false,
                            modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
                        )
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (val state = messagesState) {
                        is UiState.Loading -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                WesalLottieStatusPill(
                                    label = "جارٍ تحميل الرسائل…",
                                    isSuccess = false,
                                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                                )
                                GlassSkeletonList(
                                    count = 6,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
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
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    if (hasOlderMessages && !showInChatSearch) {
                                        item(key = "load_older_messages") {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(bottom = 6.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                FrostedGlassSurface(
                                                    shape = RoundedCornerShape(18.dp),
                                                    containerColor = glass.glassHigh,
                                                    elevation = 3.dp,
                                                    onClick = { if (!isLoadingOlder) viewModel.loadOlderMessages() },
                                                ) {
                                                    if (isLoadingOlder) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        ) {
                                                            WesalLottieLoadingIndicator(size = 20.dp)
                                                            Text(
                                                                text = "جارٍ تحميل رسائل أقدم…",
                                                                style = MaterialTheme.typography.labelLarge,
                                                                color = MaterialTheme.colorScheme.primary,
                                                            )
                                                        }
                                                    } else {
                                                        val hiddenLocalCount = (rawMessages.size - windowedMessages.size).coerceAtLeast(0)
                                                        Text(
                                                            text = if (hiddenLocalCount > 0) "تحميل رسائل أقدم ($hiddenLocalCount)" else "تحميل رسائل أقدم",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    itemsIndexed(
                                        items = displayedMessages,
                                        key = { _, msg -> msg.id },
                                        contentType = { _, msg -> msg.resolvedType() },
                                    ) { index, message ->
                                        val prev = displayedMessages.getOrNull(index - 1)
                                        val next = displayedMessages.getOrNull(index + 1)
                                        val showDateHeader = prev == null || !isSameDay(prev, message)
                                        val hasUnreadDivider = firstUnreadId == message.id && !showInChatSearch && displayedMessages.drop(index).any {
                                            it.senderId != viewModel.currentUserId && viewModel.currentUserId !in it.readBy
                                        }
                                        val nextStartsNewDay = next == null || !isSameDay(message, next)
                                        val nextHasUnreadDivider = next != null && firstUnreadId == next.id && !showInChatSearch
                                        val isFirstInCluster = prev == null || showDateHeader || hasUnreadDivider ||
                                            prev.senderId != message.senderId || prev.resolvedType() == MessageType.SYSTEM
                                        val isLastInCluster = next == null || nextStartsNewDay || nextHasUnreadDivider ||
                                            next.senderId != message.senderId || next.resolvedType() == MessageType.SYSTEM
                                        Column(
                                            modifier = Modifier.animateItem(
                                                fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                                placementSpec = spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = Spring.StiffnessMediumLow,
                                                ),
                                                fadeOutSpec = tween(140),
                                            ),
                                        ) {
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
                                            isFirstInCluster = isFirstInCluster,
                                            isLastInCluster = isLastInCluster,
                                            onToggleAudio = {
                                                val b64 = message.mediaBase64.orEmpty()
                                                if (!message.mediaUrl.isNullOrBlank() || !message.storagePath.isNullOrBlank() || b64.isNotBlank()) {
                                                    voiceManager.togglePlayback(
                                                        messageId = message.id,
                                                        base64 = b64,
                                                        scope = scope,
                                                        title = "رسالة صوتية من ${message.senderName}",
                                                        chatId = viewModel.chatId,
                                                        mediaUrl = message.mediaUrl,
                                                        storagePath = message.storagePath,
                                                    )
                                                }
                                            },
                                            onOpenImageMessage = { msg -> fullscreenImageMessage = msg },
                                            onOpenVideo = { msg -> fullscreenVideoMessage = msg },
                                            onOpenFile = {
                                                scope.launch {
                                                    ChatMediaManager.resolveAndBuildOpenFileIntent(context, message)
                                                        .onSuccess { intent ->
                                                            if (context !is android.app.Activity) {
                                                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                            }
                                                            runCatching { context.startActivity(intent) }
                                                                .onFailure {
                                                                    snackbarHostState.showSnackbar("لا يوجد تطبيق متاح لفتح هذا الملف")
                                                                }
                                                        }
                                                        .onFailure { err ->
                                                            snackbarHostState.showSnackbar(
                                                                err.localizedMessage ?: "تعذر فتح هذا الملف"
                                                            )
                                                        }
                                                }
                                            },
                                            onReplySwipe = {
                                                if (canPost) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    viewModel.setReplyTarget(message)
                                                }
                                            },
                                            onReplyPreviewClick = {
                                                message.replyToId?.let(scrollToMessage)
                                            },
                                            onReactionClick = { emoji ->
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                viewModel.toggleReaction(message, emoji)
                                            },
                                            onVotePoll = { msg, optIdx -> viewModel.votePoll(msg, optIdx) },
                                            onClosePoll = { msg -> viewModel.closePoll(msg.id) },
                                            onChannelPostSeen = { msg -> viewModel.trackChannelPostView(msg) },
                                            onLongClick = { overlayMessage = message },
                                            onSelectToggle = { viewModel.toggleMessageSelection(message.id) },
                                            replyCount = threadCountsByMessageId[message.id] ?: 0,
                                            onOpenThread = { threadRootMessage = message },
                                            onViewEditHistory = { editHistoryMessage = message },
                                            onSeekAudio = { frac -> voiceManager.seekToFraction(message.id, frac) },
                                            onCycleAudioSpeed = { voiceManager.cyclePlaybackSpeed() },
                                            onDownloadAudio = {
                                                val b64 = message.mediaBase64
                                                val remoteUrl = message.mediaUrl
                                                if (!remoteUrl.isNullOrBlank() || !message.storagePath.isNullOrBlank() || !b64.isNullOrBlank()) {
                                                    scope.launch {
                                                        voiceManager.exportVoiceNoteToDeviceAsync(
                                                            messageId = message.id,
                                                            mediaUrl = remoteUrl,
                                                            storagePath = message.storagePath,
                                                            base64 = b64,
                                                            fileNameHint = "wesal_${message.id}",
                                                        )
                                                            .onSuccess { res ->
                                                                when (res) {
                                                                    is VoiceExportResult.SavedToMusic -> {
                                                                        snackbarHostState.showSnackbar("تم حفظ الصوت في الموسيقى/Wesal (${res.fileName})")
                                                                    }
                                                                    is VoiceExportResult.ShareReady -> {
                                                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                                            type = "audio/mp4"
                                                                            putExtra(Intent.EXTRA_STREAM, res.uri)
                                                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                                        }
                                                                        val chooser = Intent.createChooser(shareIntent, "حفظ الرسالة الصوتية").apply {
                                                                            if (context !is android.app.Activity) {
                                                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                                            }
                                                                        }
                                                                        runCatching { context.startActivity(chooser) }
                                                                            .onFailure {
                                                                                snackbarHostState.showSnackbar("تعذر فتح شاشة المشاركة")
                                                                            }
                                                                    }
                                                                }
                                                            }
                                                            .onFailure { err ->
                                                                snackbarHostState.showSnackbar(err.localizedMessage ?: "تعذر حفظ الملف الصوتي")
                                                            }
                                                    }
                                                }
                                            },
                                            onRevealEphemeral = { msg -> viewModel.markEphemeralRevealed(msg) },
                                            onOpenLocation = { lat, lng, locLabel ->
                                                viewedLocationMessage = Triple(lat, lng, locLabel)
                                            },
                                            translationState = messageTranslations[message.id],
                                            onChangeTranslationLang = { lang ->
                                                viewModel.translateMessageForBubble(message.id, message.text, lang)
                                            },
                                            onCopyTranslation = { translated ->
                                                clipboard.setText(AnnotatedString(translated))
                                                scope.launch { snackbarHostState.showSnackbar("تم نسخ الترجمة") }
                                            },
                                            onDismissTranslation = {
                                                viewModel.dismissMessageTranslation(message.id)
                                            },
                                            voiceTranscriptState = voiceTranscripts[message.id],
                                            aiOptInEnabled = aiFeaturesOptIn,
                                            onTranscribeAudio = {
                                                viewModel.transcribeVoiceNote(message, voiceManager)
                                            },
                                        )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = listState.isScrollInProgress && floatingDateLabel.isNotBlank(),
                        enter = androidx.compose.animation.slideInVertically(
                            animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                            initialOffsetY = { -it / 2 },
                        ) + fadeIn(tween(150)),
                        exit = fadeOut(tween(140)),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp),
                    ) {
                        GlassDateSeparator(label = floatingDateLabel)
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showScrollToBottom,
                        enter = scaleIn(
                            initialScale = 0.78f,
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                        ) + fadeIn(tween(150)),
                        exit = scaleOut(targetScale = 0.8f, animationSpec = tween(120)) + fadeOut(tween(120)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(14.dp),
                    ) {
                        FrostedGlassSurface(
                            shape = CircleShape,
                            containerColor = glass.glassHigh,
                            elevation = 6.dp,
                            onClick = {
                                scope.launch {
                                    if (displayedMessages.isNotEmpty()) {
                                        listState.animateScrollToItem(displayedMessages.lastIndex)
                                    }
                                }
                            },
                            modifier = Modifier.size(48.dp),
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

                    androidx.compose.animation.AnimatedVisibility(
                        visible = lottieSuccessMessage != null,
                        enter = scaleIn(
                            initialScale = 0.85f,
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                        ) + fadeIn(tween(150)),
                        exit = scaleOut(targetScale = 0.85f, animationSpec = tween(140)) + fadeOut(tween(140)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp),
                    ) {
                        WesalLottieStatusPill(
                            label = lottieSuccessMessage.orEmpty(),
                            isSuccess = true,
                        )
                    }
                }

                AnimatedVisibility(
                    visible = typingSummary.isNotEmpty() && !isChannel && !isSavedMessages,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .testTag("chat_typing_indicator"),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 18.dp,
                                topEnd = 18.dp,
                                bottomEnd = 18.dp,
                                bottomStart = 6.dp,
                            ),
                            color = glass.glassHigh,
                            tonalElevation = 2.dp,
                            shadowElevation = 2.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AnimatedTypingDots(color = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = typingSummary,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = chatOutboxMessages.isNotEmpty()) {
                    OutboxQueueStrip(
                        items = chatOutboxMessages,
                        progressMap = uploadProgressMap,
                        isOnline = isOnline,
                        onRetry = { item -> viewModel.retryOutboxMessage(item) },
                        onCancel = { outboxId -> viewModel.cancelOutboxMessage(outboxId) },
                    )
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
                        isPaused = isRecordingPaused,
                        maxDurationMs = VoiceNoteManager.MAX_RECORDING_DURATION_MS,
                        onTogglePauseResume = {
                            if (isRecordingPaused) {
                                voiceManager.resumeRecording(scope)
                            } else {
                                voiceManager.pauseRecording()
                            }
                        },
                        onCancel = { voiceManager.cancelRecording() },
                        onPreview = {
                            voiceManager.finishRecordingForPreview().onFailure { err ->
                                scope.launch {
                                    snackbarHostState.showSnackbar(err.localizedMessage ?: "تعذر حفظ المعاينة")
                                }
                            }
                        },
                        onSend = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val useEphemeral = ephemeralNextMedia
                            ephemeralNextMedia = false
                            voiceManager.stopAndBuildRecording()
                                .onSuccess { rec ->
                                    val localPath = rec.localFilePath
                                    if (!localPath.isNullOrBlank()) {
                                        viewModel.sendVoiceFile(
                                            localFilePath = localPath,
                                            durationMs = rec.durationMs,
                                            waveform = rec.waveform,
                                            fileSizeBytes = rec.fileSizeBytes,
                                            ephemeral = useEphemeral,
                                        )
                                    } else {
                                        scope.launch {
                                            snackbarHostState.showSnackbar("تعذر العثور على ملف التسجيل الصوتي؛ يرجى إعادة التسجيل")
                                        }
                                    }
                                }
                                .onFailure { err ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(err.localizedMessage ?: "تعذر حفظ التسجيل")
                                    }
                                }
                        },
                    )
                } else if (previewRecording != null) {
                    val rec = previewRecording!!
                    GlassVoicePreviewBar(
                        recording = rec,
                        isPlaying = isPreviewPlaying,
                        progress = previewProgress,
                        onTogglePlay = { voiceManager.togglePreviewPlayback(scope) },
                        onDiscard = { voiceManager.discardPreview() },
                        onSend = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val useEphemeral = ephemeralNextMedia
                            ephemeralNextMedia = false
                            voiceManager.consumePreviewForSend()?.let { ready ->
                                val localPath = ready.localFilePath
                                if (!localPath.isNullOrBlank()) {
                                    viewModel.sendVoiceFile(
                                        localFilePath = localPath,
                                        durationMs = ready.durationMs,
                                        waveform = ready.waveform,
                                        fileSizeBytes = ready.fileSizeBytes,
                                        ephemeral = useEphemeral,
                                    )
                                } else {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("تعذر العثور على ملف التسجيل الصوتي؛ يرجى إعادة التسجيل")
                                    }
                                }
                            }
                        },
                    )
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        AnimatedVisibility(visible = stagedAttachments.isNotEmpty() || isPreparingMedia) {
                            MediaAttachmentPreviewBar(
                                attachments = stagedAttachments,
                                isPreparingMedia = isPreparingMedia,
                                ephemeralEnabled = ephemeralNextMedia,
                                onRemoveItem = viewModel::removeStagedAttachment,
                                onClearAll = {
                                    viewModel.clearStagedAttachments(deleteFiles = true)
                                    ephemeralNextMedia = false
                                },
                            )
                        }
                        FloatingGlassComposer(
                            text = inputText,
                            onTextChange = {
                                inputText = it
                                if (editingMessage == null) {
                                    viewModel.onComposerTextChanged(it)
                                    viewModel.saveDraft(it)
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
                                showEmojiDrawer = false
                                when {
                                    editingMessage != null -> {
                                        viewModel.commitEdit(toSend) { success ->
                                            if (success) inputText = ""
                                        }
                                    }
                                    stagedAttachments.isNotEmpty() -> {
                                        val useEphemeral = ephemeralNextMedia
                                        ephemeralNextMedia = false
                                        inputText = ""
                                        viewModel.sendStagedMediaAttachments(
                                            caption = toSend,
                                            ephemeral = useEphemeral,
                                        ) { }
                                    }
                                    else -> {
                                        if (toSend.isNotBlank()) {
                                            inputText = ""
                                            viewModel.sendText(toSend) { success ->
                                                if (success) {
                                                    sentFeedbackNonce++
                                                } else if (inputText.isEmpty()) {
                                                    inputText = toSend
                                                }
                                            }
                                        }
                                    }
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
                            onScheduleClick = { showScheduleDialog = true },
                            isSpeechSupported = isSpeechSupported,
                            isDictating = isDictating,
                            hasAttachments = stagedAttachments.isNotEmpty(),
                            isSending = isSendingMedia,
                            sentSuccessNonce = sentFeedbackNonce,
                            onToggleDictation = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!granted) {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else if (isDictating) {
                                    voiceManager.stopVoiceDictation()
                                } else {
                                    val baseText = inputText.trimEnd()
                                    voiceManager.startVoiceDictation(
                                        onPartialOrFinal = { spoken ->
                                            inputText = if (baseText.isEmpty()) spoken else "$baseText $spoken"
                                            viewModel.saveDraft(inputText)
                                        },
                                        onError = { errMsg ->
                                            scope.launch { snackbarHostState.showSnackbar(errMsg) }
                                        },
                                    )
                                }
                            },
                        )
                    }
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
                Text("خيارات المحادثة", style = MaterialTheme.typography.titleLarge)

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (ephemeralNextMedia) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else glass.glassLow,
                    modifier = Modifier.fillMaxWidth(),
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
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column {
                                Text(
                                    text = "مشاركة مؤقتة (عرض لمرة واحدة)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "تنطبق على الرسالة أو الوسائط التالية",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = ephemeralNextMedia,
                            onCheckedChange = { ephemeralNextMedia = it },
                            modifier = Modifier.testTag("ephemeral_media_switch"),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AttachmentGlassOption(
                        icon = Icons.Rounded.Image,
                        label = "صور من المعرض",
                        subtitle = if (ephemeralNextMedia) "عرض لمرة واحدة • حتى 30 MB" else "متعدد • حتى 30 MB للملف",
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = {
                            showAttachSheet = false
                            launchGalleryMediaPicker(
                                mediaType = ActivityResultContracts.PickVisualMedia.ImageOnly,
                                forcedKind = MediaAttachmentKind.IMAGE,
                                fallbackMimeFilter = arrayOf("image/*"),
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("attach_image_option"),
                    )
                    AttachmentGlassOption(
                        icon = Icons.Rounded.Videocam,
                        label = "فيديو من المعرض",
                        subtitle = if (ephemeralNextMedia) "عرض لمرة واحدة • حتى 30 MB" else "MP4 • حتى 30 MB للملف",
                        tint = MaterialTheme.colorScheme.tertiary,
                        onClick = {
                            showAttachSheet = false
                            launchGalleryMediaPicker(
                                mediaType = ActivityResultContracts.PickVisualMedia.VideoOnly,
                                forcedKind = MediaAttachmentKind.VIDEO,
                                fallbackMimeFilter = arrayOf("video/*"),
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("attach_video_option"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AttachmentGlassOption(
                        icon = Icons.Rounded.AutoAwesome,
                        label = "صور وفيديوهات معاً",
                        subtitle = "اختيار مرفقات متعددة",
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = {
                            showAttachSheet = false
                            launchGalleryMediaPicker(
                                mediaType = ActivityResultContracts.PickVisualMedia.ImageAndVideo,
                                forcedKind = null,
                                fallbackMimeFilter = arrayOf("image/*", "video/*"),
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("attach_mixed_media_option"),
                    )
                    AttachmentGlassOption(
                        icon = Icons.Rounded.Description,
                        label = "مستند أو ملف",
                        subtitle = "PDF أو ملفات نصية",
                        tint = MaterialTheme.colorScheme.secondary,
                        onClick = {
                            showAttachSheet = false
                            documentPickerLauncher.launch(arrayOf("*/*"))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("attach_document_option"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AttachmentGlassOption(
                        icon = Icons.Rounded.LocationOn,
                        label = "موقعي الحالي",
                        subtitle = "معاينة الخريطة قبل الإرسال",
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = {
                            showAttachSheet = false
                            val hasFine = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_FINE_LOCATION,
                            ) == PackageManager.PERMISSION_GRANTED
                            val hasCoarse = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasFine || hasCoarse) {
                                fetchLocationForPreview()
                            } else {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    )
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("attach_location_option"),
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
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (isFetchingLocation && pendingLocationDraft == null) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = glass.glassHigh,
            title = { Text("تحديد الموقع") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Text("جاري التقاط إحداثيات موقعك الحالي…")
                }
            },
            confirmButton = {},
        )
    }

    pendingLocationDraft?.let { draft ->
        LocationSharePreviewDialog(
            draft = draft,
            isRefreshing = isFetchingLocation,
            onRefreshLocation = { fetchLocationForPreview() },
            onConfirmSend = { lat, lng, label ->
                pendingLocationDraft = null
                viewModel.sendLocation(lat, lng, label)
            },
            onDismiss = { pendingLocationDraft = null },
        )
    }

    viewedLocationMessage?.let { (lat, lng, locLabel) ->
        LocationDetailPreviewDialog(
            lat = lat,
            lng = lng,
            label = locLabel,
            onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            onDismiss = { viewedLocationMessage = null },
        )
    }

    if (showGroupActivitiesSheet && chat != null) {
        GroupActivitiesBottomSheet(
            activitiesState = groupActivitiesState,
            currentUserId = viewModel.currentUserId,
            isAdmin = isAdminUser,
            onCreateActivity = viewModel::createGroupActivity,
            onRsvp = viewModel::rsvpGroupActivity,
            onToggleTask = viewModel::toggleGroupActivityTask,
            onDelete = viewModel::deleteGroupActivity,
            onDismiss = { showGroupActivitiesSheet = false },
        )
    }

    val chosenGroupCallType = groupCallPickerType
    if (chosenGroupCallType != null && chat != null) {
        val groupMembers = remember(chat.participantIds, directoryMap) {
            chat.participantIds
                .filter { it != viewModel.currentUserId }
                .mapNotNull { id -> directoryMap[id] ?: DirectoryUser(uid = id, displayName = "عضو") }
        }
        ModalBottomSheet(
            onDismissRequest = { groupCallPickerType = null },
            containerColor = glass.glassHigh,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (chosenGroupCallType == CallType.VIDEO) "مكالمة مرئية في المجموعة" else "مكالمة صوتية في المجموعة",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                if (groupMembers.isNotEmpty()) {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(WesalDimens.RadiusLg),
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        elevation = 0.dp,
                        onClick = {
                            groupCallPickerType = null
                            viewModel.initiateGroupCall(chosenGroupCallType, onStartCall)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("start_group_call_all_button"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "بدء مكالمة جماعية لكل الأعضاء (${chat.participantIds.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "مكالمة فورية جماعية صوتية/مرئية عبر WebRTC",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = if (chosenGroupCallType == CallType.VIDEO) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "أو اختر عضواً محدداً لمكالمة مباشرة:",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (groupMembers.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Call,
                        title = "لا يوجد أعضاء آخرون",
                        subtitle = "أضف أعضاء إلى المجموعة لتتمكن من الاتصال بهم",
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)) {
                        items(groupMembers, key = { it.uid }) { member ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        groupCallPickerType = null
                                        viewModel.initiateCallForPeer(member, chosenGroupCallType, onStartCall)
                                    }
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                WesalAvatar(
                                    name = member.displayName,
                                    colorIndex = member.avatarColorIndex.toInt(),
                                    size = 44.dp,
                                    online = member.online && member.showOnlineStatus,
                                    photoBase64 = member.visiblePhotoBase64(),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = member.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (!member.username.isNullOrBlank()) {
                                        Text(
                                            text = "@${member.username}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = if (chosenGroupCallType == CallType.VIDEO) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    val ctxMsg = overlayMessage
    if (ctxMsg != null) {
        MessageContextOverlay(
            message = ctxMsg,
            currentUserId = viewModel.currentUserId,
            isPinned = chat?.pinnedMessageId == ctxMsg.id,
            isBookmarked = ctxMsg.id in bookmarkedMessageIds,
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
            onBookmarkToggle = {
                viewModel.toggleBookmark(ctxMsg)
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
            onOpenThread = {
                threadRootMessage = ctxMsg
                overlayMessage = null
            },
            onToggleImportant = {
                viewModel.toggleImportant(ctxMsg)
                overlayMessage = null
            },
            onSetReminder = {
                reminderTargetMessage = ctxMsg
                overlayMessage = null
            },
            onViewEditHistory = {
                editHistoryMessage = ctxMsg
                overlayMessage = null
            },
            aiOptInEnabled = aiFeaturesOptIn,
            onTranslateMessage = {
                overlayMessage = null
                viewModel.translateMessageForBubble(ctxMsg.id, ctxMsg.text, "العربية")
            },
            onSummarizeMessage = {
                overlayMessage = null
                showSmartToolsSheet = true
                viewModel.summarizeSingleMessage(ctxMsg.text)
            },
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
            val filteredTargets = remember(allUserChats, forwardFilter, directoryMap) {
                allUserChats.filter {
                    forwardFilter.isBlank() || it.displayTitle(viewModel.currentUserId, directoryMap).contains(forwardFilter, ignoreCase = true)
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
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
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                    items(filteredTargets, key = { it.id }) { targetChat ->
                        val isSelf = targetChat.resolvedType() == ChatType.DIRECT && targetChat.participantIds.size <= 1
                        val targetPeerPhoto = targetChat.peerId(viewModel.currentUserId)?.let { directoryMap[it]?.visiblePhotoBase64() }
                        val targetTitle = targetChat.displayTitle(viewModel.currentUserId, directoryMap)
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
                                name = targetTitle,
                                size = 46.dp,
                                isGroup = targetChat.resolvedType() != ChatType.DIRECT,
                                isSavedMessages = isSelf,
                                photoBase64 = if (!isSelf && targetChat.resolvedType() == ChatType.DIRECT) targetPeerPhoto else null,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            val forwardPeerUsername = targetChat.peerId(viewModel.currentUserId)?.let { directoryMap[it]?.username }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = targetTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                if (!isSelf && targetChat.resolvedType() == ChatType.DIRECT && !forwardPeerUsername.isNullOrBlank()) {
                                    Text(
                                        text = "@$forwardPeerUsername",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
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
    if (vidMsg != null && vidMsg.hasRenderableMedia()) {
        FullscreenVideoPlayerDialog(
            videoBase64 = vidMsg.mediaBase64.orEmpty(),
            cacheKey = "msg_${vidMsg.effectiveMessageId()}",
            caption = vidMsg.text,
            videoUrl = vidMsg.mediaUrl,
            storagePath = vidMsg.storagePath,
            fileName = vidMsg.fileName,
            mimeType = vidMsg.mimeType,
            fileSizeBytes = vidMsg.fileSizeBytes,
            onDismiss = { fullscreenVideoMessage = null },
            onShowSnackbar = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
        )
    }

    val fullImgMsg = fullscreenImageMessage
    if (fullImgMsg != null) {
        ZoomableFullscreenImageDialog(
            message = fullImgMsg,
            onDismiss = { fullscreenImageMessage = null },
            onShowSnackbar = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
        )
    }

    val threadRoot = threadRootMessage
    if (threadRoot != null) {
        val threadReplies = remember(rawMessages, threadRoot.id) {
            viewModel.threadRepliesFor(rawMessages, threadRoot.id)
        }
        ReplyThreadBottomSheet(
            rootMessage = threadRoot,
            threadReplies = threadReplies,
            onSendThreadReply = { replyTxt ->
                viewModel.sendThreadReply(threadRoot, replyTxt)
            },
            onDismiss = { threadRootMessage = null },
        )
    }

    val historyMsg = editHistoryMessage
    if (historyMsg != null) {
        EditHistoryDialog(
            message = historyMsg,
            onDismiss = { editHistoryMessage = null },
        )
    }

    if (showScheduleDialog) {
        ScheduleMessageDialog(
            initialText = inputText,
            onSchedule = { scheduledText, triggerMs ->
                viewModel.scheduleTextMessage(scheduledText, triggerMs) { success ->
                    if (success) {
                        inputText = ""
                        showEmojiDrawer = false
                    }
                }
            },
            onDismiss = { showScheduleDialog = false },
        )
    }

    if (showScheduledQueueSheet) {
        ScheduledQueueSheet(
            scheduledMessages = chatScheduledMessages,
            onCancel = viewModel::cancelScheduledMessage,
            onSendNow = viewModel::sendScheduledNow,
            onDismiss = { showScheduledQueueSheet = false },
        )
    }

    if (showCustomizationSheet && chat != null) {
        ChatCustomizationAndDisappearSheet(
            chat = chat,
            currentWallpaper = perChatWallpaper,
            currentAccent = perChatAccent,
            currentNotifMode = perChatNotifMode,
            canEditDisappear = !isChannel || isAdminUser,
            onSelectWallpaper = { wp ->
                viewModel.setChatCustomization(wp, perChatAccent, syncToChat = !isChannel || isAdminUser)
            },
            onSelectAccent = { acc ->
                viewModel.setChatCustomization(perChatWallpaper, acc, syncToChat = !isChannel || isAdminUser)
            },
            onSelectNotifMode = viewModel::setChatNotifMode,
            onSelectDisappearSeconds = viewModel::setDisappearTimer,
            onDismiss = { showCustomizationSheet = false },
        )
    }

    val reminderMsg = reminderTargetMessage
    if (reminderMsg != null) {
        UnreadReminderSheet(
            onPickDelayMillis = { remindMs -> viewModel.addMessageReminder(reminderMsg, remindMs) },
            onDismiss = { reminderTargetMessage = null },
        )
    }

    if (showSmartToolsSheet) {
        ModalBottomSheet(
            onDismissRequest = {
                showSmartToolsSheet = false
                viewModel.clearSmartToolsState()
            },
            containerColor = glass.glassHigh,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = "الأدوات الذكية وتلخيص المحادثة",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }

                when (val sState = smartToolsState) {
                    is UiState.Loading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(vertical = 18.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                            Text("جارٍ تحليل المحتوى واستخلاص النقاط المهمة…")
                        }
                    }
                    is UiState.Error -> {
                        Text(
                            text = sState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(
                            onClick = { viewModel.runSmartThreadTools(rawMessages) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("إعادة المحاولة")
                        }
                    }
                    is UiState.Success -> {
                        val res = sState.data
                        if (res.summary.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = glass.glassLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "الملخص التنفيذي",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = res.summary,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                        if (res.keyPoints.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = glass.glassLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "أهم النقاط والتفاصيل المستخلصة",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    res.keyPoints.forEach { pt ->
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            Text("•", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                                            Text(pt, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                            }
                        }
                        if (res.topics.isNotEmpty()) {
                            Text(
                                text = "المحاور الرئيسية لتنظيم المحادثة:",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                res.topics.forEach { topic ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
                                    ) {
                                        Text(
                                            text = "# $topic",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                        }
                        if (res.smartReplies.isNotEmpty() && canPost && !isPeerBlocked) {
                            Text(
                                text = "ردود مقترحة (انقر للتعبئة):",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            res.smartReplies.forEachIndexed { idx, reply ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            inputText = reply
                                            viewModel.saveDraft(reply)
                                            showSmartToolsSheet = false
                                            viewModel.clearSmartToolsState()
                                        }
                                        .testTag("smart_reply_chip_$idx"),
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        Text(
                                            text = reply,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    null -> Unit
                }

                OutlinedButton(
                    onClick = {
                        showSmartToolsSheet = false
                        viewModel.clearSmartToolsState()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text("إغلاق")
                }
                Spacer(modifier = Modifier.height(10.dp))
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
    val glass = LocalWesalColors.current
    FrostedGlassSurface(
        shape = RoundedCornerShape(14.dp),
        containerColor = glass.surfaceTierInner,
        borderHighlight = false,
        onClick = onClick,
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ChatConnectivityStatusBanner(
    isOnline: Boolean,
    pendingCount: Int,
) {
    val containerColor = if (!isOnline) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val contentColor = if (!isOnline) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    val label = when {
        !isOnline && pendingCount > 0 ->
            "غير متصل • $pendingCount رسائل في انتظار المزامنة"
        !isOnline ->
            "غير متصل • يمكنك كتابة الرسائل وستُرسل تلقائياً عند عودة الاتصال"
        else ->
            "جارٍ مزامنة $pendingCount رسائل…"
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("chat_offline_banner"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WesalRiveConnectivityIndicator(
                isOnline = isOnline,
                isSyncing = pendingCount > 0,
                size = 24.dp,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun OutboxQueueStrip(
    items: List<OutboxMessage>,
    progressMap: Map<String, MediaUploadProgress>,
    isOnline: Boolean,
    onRetry: (OutboxMessage) -> Unit,
    onCancel: (String) -> Unit,
) {
    val glass = LocalWesalColors.current
    val first = items.firstOrNull() ?: return
    val status = first.resolvedStatus()
    val progress = progressMap[first.id]
    val hasFailure = items.any { it.resolvedStatus() == OutboxStatus.FAILED }
    val statusTint = if (hasFailure) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

    FrostedGlassSurface(
        shape = RoundedCornerShape(WesalDimens.RadiusLg),
        containerColor = glass.glassHigh,
        elevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("outbox_queue_strip"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = statusTint,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    val titleText = when {
                        progress != null -> {
                            val pct = (progress.fraction * 100f).toInt().coerceIn(1, 99)
                            "${progress.phaseLabel} ($pct%)"
                        }
                        !isOnline && status == OutboxStatus.QUEUED ->
                            if (items.size > 1) "بانتظار الشبكة (${items.size} رسائل)" else "بانتظار عودة الاتصال بالإنترنت"
                        items.size > 1 -> "${status.labelAr} (${items.size} رسائل)"
                        else -> status.labelAr
                    }
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.labelLarge,
                        color = statusTint,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitleText = when {
                        progress != null && progress.totalBytes > 0L -> {
                            "${ChatMediaManager.formatReadableSize(progress.bytesTransferred)} / ${ChatMediaManager.formatReadableSize(progress.totalBytes)} • ${first.previewText()}"
                        }
                        first.lastError.isNotBlank() -> first.lastError
                        else -> first.previewText()
                    }
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (progress == null) {
                    IconButton(
                        onClick = { onRetry(first) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("outbox_retry_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "إعادة الإرسال الآن",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                IconButton(
                    onClick = { onCancel(first.id) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("outbox_cancel_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "إلغاء الإرسال",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress.fraction.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .testTag("outbox_upload_progress_bar"),
                )
            }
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
