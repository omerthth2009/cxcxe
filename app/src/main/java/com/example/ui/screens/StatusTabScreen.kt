package com.example.ui.screens

import android.content.Intent
import android.widget.VideoView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.media.MediaCompressor
import com.example.data.model.AuthorStatusGroup
import com.example.data.model.Chat
import com.example.data.model.DirectoryUser
import com.example.data.model.StatusBackgroundPreset
import com.example.data.model.StatusItem
import com.example.data.model.StatusType
import com.example.data.model.StoryPrivacy
import com.example.data.model.UiState
import com.example.ui.components.GlassGradientButton
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.FullscreenVideoPlayerDialog
import com.example.ui.components.GlassSkeletonList
import com.example.ui.components.QuickReactionEmojis
import com.example.ui.components.SegmentedStatusRing
import com.example.ui.components.SupabaseStorageAsyncImage
import com.example.ui.components.TopBarOverflowAction
import com.example.ui.components.WesalAvatar
import com.example.ui.components.WesalSectionTopBar
import com.example.ui.components.formatChatListTime
import com.example.ui.components.formatTimeShort
import com.example.ui.components.wesalPressScale
import com.example.ui.components.wesalSkySource
import com.example.ui.theme.CharcoalCanvasBase
import com.example.ui.theme.LocalWesalColors
import com.example.ui.theme.WesalDimens
import com.example.ui.viewmodel.StatusViewModel
import com.google.firebase.Timestamp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private enum class UpdatesFilter(val label: String) {
    ALL("الكل"),
    UNSEEN("غير مشاهدة"),
    VIEWED("مشاهدة"),
    MUTED("مكتومة"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusTabScreen(
    viewModel: StatusViewModel,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp,
    addPhotoTrigger: Int,
    onShowMessage: (String) -> Unit,
    onOpenArchive: () -> Unit = {},
    onOpenPrivacySecurity: () -> Unit = {},
    onOpenChat: (String) -> Unit = {},
    onOpenContactInfo: (String) -> Unit = {},
    followedChannels: List<Chat> = emptyList(),
    onOpenCommunities: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val glass = LocalWesalColors.current

    val statusesState by viewModel.statusesState.collectAsStateWithLifecycle()
    val profile by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val directoryMap by viewModel.directoryMap.collectAsStateWithLifecycle()

    var showCreatePickerSheet by remember { mutableStateOf(false) }
    var showTextStatusComposer by remember { mutableStateOf(false) }
    var studioEntry by remember { mutableStateOf<StoryStudioEntry?>(null) }
    var activeViewerGroupIndex by remember { mutableStateOf<Int?>(null) }
    var activeViewerPool by remember { mutableStateOf<List<AuthorStatusGroup>>(emptyList()) }
    var showMyStoriesManageSheet by remember { mutableStateOf(false) }
    var showMutedSection by remember { mutableStateOf(false) }
    var selectedUpdatesFilter by remember { mutableStateOf(UpdatesFilter.ALL) }
    var fullscreenVideoStory by remember { mutableStateOf<StatusItem?>(null) }
    var deleteConfirmStatus by remember { mutableStateOf<StatusItem?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            onShowMessage(msg)
        }
    }

    LaunchedEffect(addPhotoTrigger) {
        if (addPhotoTrigger > 0) {
            showCreatePickerSheet = true
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        WesalSectionTopBar(
            title = stringResource(id = R.string.tab_status),
            overflowActions = listOf(
                TopBarOverflowAction("إنشاء حالة نصية", Icons.Rounded.TextFields) {
                    showTextStatusComposer = true
                },
                TopBarOverflowAction("خصوصية الحالة", Icons.Rounded.Security, onClick = onOpenPrivacySecurity),
                TopBarOverflowAction("التحديثات المشاهَدة", Icons.Rounded.Visibility) {
                    selectedUpdatesFilter = UpdatesFilter.VIEWED
                },
                TopBarOverflowAction("التحديثات المكتومة", Icons.AutoMirrored.Rounded.VolumeOff) {
                    selectedUpdatesFilter = UpdatesFilter.MUTED
                    showMutedSection = true
                },
                TopBarOverflowAction("أرشيف الحالات", Icons.Rounded.Archive, onClick = onOpenArchive),
            ),
        )

        LazyRow(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .testTag("updates_filter_row"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(UpdatesFilter.entries) { filter ->
                val selected = selectedUpdatesFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = {
                        selectedUpdatesFilter = filter
                        if (filter == UpdatesFilter.MUTED) showMutedSection = true
                    },
                    label = {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier.testTag("updates_filter_${filter.name.lowercase()}"),
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
        when (val state = statusesState) {
            is UiState.Loading -> GlassSkeletonList(count = 4)
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = bottomPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.CameraAlt,
                        title = "تعذر تحميل التحديثات",
                        subtitle = state.message,
                        isError = true,
                    )
                }
            }
            is UiState.Success -> {
                val myGroup = state.data.firstOrNull { it.authorId == viewModel.currentUserId }
                val others = state.data.filter { it.authorId != viewModel.currentUserId }
                val activeOthers = others.filter { !it.isMuted }
                val mutedOthers = others.filter { it.isMuted }
                val unseenOthers = activeOthers.filter { it.hasUnseen }
                val seenOthers = activeOthers.filter { !it.hasUnseen }
                val orderedOthers = when (selectedUpdatesFilter) {
                    UpdatesFilter.ALL -> unseenOthers + seenOthers
                    UpdatesFilter.UNSEEN -> unseenOthers
                    UpdatesFilter.VIEWED -> seenOthers
                    UpdatesFilter.MUTED -> mutedOthers
                }

                LaunchedEffect(state.data, selectedUpdatesFilter) {
                    val idx = activeViewerGroupIndex
                    if (idx != null) {
                        val currentGroup = activeViewerPool.getOrNull(idx)
                        if (currentGroup != null) {
                            val updatedPool = if (currentGroup.authorId == viewModel.currentUserId) {
                                listOfNotNull(myGroup)
                            } else {
                                orderedOthers
                            }
                            val nextIdx = updatedPool.indexOfFirst { it.authorId == currentGroup.authorId }
                            if (nextIdx >= 0) {
                                activeViewerPool = updatedPool
                                activeViewerGroupIndex = nextIdx
                            } else {
                                activeViewerGroupIndex = null
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxHeight()
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                        .wesalSkySource(),
                    contentPadding = PaddingValues(
                        start = 0.dp,
                        end = 0.dp,
                        top = 6.dp,
                        bottom = bottomPadding + 92.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Section header: الحالة
                    item {
                        Text(
                            text = "الحالة",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 18.dp),
                        )
                    }

                    // WhatsApp 2026 Horizontal Circular Avatar Stories Strip (NO rectangular cards!)
                    item {
                        val myName = profile?.displayName ?: "حالتي"
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            // 1. My Status Circular Avatar with integrated + badge
                            item(key = "my_status_avatar") {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .width(76.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            if (myGroup != null) {
                                                activeViewerPool = listOf(myGroup)
                                                activeViewerGroupIndex = 0
                                            } else {
                                                showCreatePickerSheet = true
                                            }
                                        }
                                        .padding(vertical = 4.dp)
                                        .testTag("my_status_ring"),
                                ) {
                                    Box(modifier = Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                                        if (myGroup != null) {
                                            SegmentedStatusRing(
                                                segmentCount = myGroup.statuses.size,
                                                hasUnseen = true,
                                                size = 68.dp,
                                            ) {
                                                WesalAvatar(name = myName, size = 56.dp, photoBase64 = profile?.photoBase64)
                                            }
                                        } else {
                                            WesalAvatar(name = myName, size = 60.dp, photoBase64 = profile?.photoBase64)
                                        }

                                        // Integrated "+" add badge
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary)
                                                .border(2.dp, glass.canvasBase, CircleShape)
                                                .clickable { showCreatePickerSheet = true },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = "إضافة حالة",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                    }

                                    Text(
                                        text = "حالتي",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            // 2. Unseen Recent Updates (Emerald Ring) & Viewed Updates (Muted Ring)
                            itemsIndexed(orderedOthers, key = { _, g -> "ring_${g.authorId}" }) { idx, group ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .width(76.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            activeViewerPool = orderedOthers
                                            activeViewerGroupIndex = idx
                                        }
                                        .padding(vertical = 4.dp)
                                        .testTag("story_ring_${group.authorId}"),
                                ) {
                                    SegmentedStatusRing(
                                        segmentCount = group.statuses.size,
                                        hasUnseen = group.hasUnseen,
                                        size = 68.dp,
                                    ) {
                                        WesalAvatar(
                                            name = group.authorName,
                                            colorIndex = group.authorColorIndex,
                                            size = 56.dp,
                                            photoBase64 = group.authorPhotoBase64,
                                        )
                                    }
                                    Text(
                                        text = group.authorName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (group.hasUnseen) FontWeight.Bold else FontWeight.Medium,
                                        color = if (group.hasUnseen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    // Active My Status Summary Row or Inviting "Share Your Moment" Card
                    if (myGroup != null) {
                        item {
                            FrostedGlassSurface(
                                shape = RoundedCornerShape(WesalDimens.RadiusLg),
                                containerColor = glass.glassHigh,
                                elevation = 0.dp,
                                onClick = {
                                    activeViewerPool = listOf(myGroup)
                                    activeViewerGroupIndex = 0
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .testTag("my_status_manage_row"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SegmentedStatusRing(
                                        segmentCount = myGroup.statuses.size,
                                        hasUnseen = true,
                                        size = 48.dp,
                                    ) {
                                        WesalAvatar(name = profile?.displayName ?: "حالتي", size = 38.dp, photoBase64 = profile?.photoBase64)
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "حالاتي النشطة (${myGroup.statuses.size})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "انقر للمشاهدة أو افتح القائمة لإدارة القصص",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(
                                        onClick = { showMyStoriesManageSheet = true },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("my_status_overflow_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = "إدارة حالاتي",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    } else if (selectedUpdatesFilter == UpdatesFilter.ALL) {
                        item(key = "share_moment_banner") {
                            Surface(
                                shape = RoundedCornerShape(WesalDimens.RadiusLg),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "شارك لحظتك اليوم",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "شارك صورة أو فيديو أو حالة نصية تختفي تلقائياً بعد ٢٤ ساعة",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        onClick = { showCreatePickerSheet = true },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("share_text_moment_button"),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = "إضافة حالة",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Visual Story Preview Cards Deck
                    if (orderedOthers.isNotEmpty() && (selectedUpdatesFilter == UpdatesFilter.ALL || selectedUpdatesFilter == UpdatesFilter.UNSEEN)) {
                        item(key = "visual_story_preview_deck") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = if (selectedUpdatesFilter == UpdatesFilter.UNSEEN) "تحديثات غير مشاهدة" else "أحدث الحالات",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                )
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    itemsIndexed(orderedOthers, key = { _, g -> "card_${g.authorId}" }) { idx, group ->
                                        VisualStoryPreviewCard(
                                            group = group,
                                            onClick = {
                                                activeViewerPool = orderedOthers
                                                activeViewerGroupIndex = idx
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Status Feed Details / Empty Hint when no updates match the active filter
                    val showFilterEmpty = when (selectedUpdatesFilter) {
                        UpdatesFilter.ALL -> unseenOthers.isEmpty() && seenOthers.isEmpty() && mutedOthers.isEmpty() && myGroup == null
                        UpdatesFilter.UNSEEN -> unseenOthers.isEmpty()
                        UpdatesFilter.VIEWED -> seenOthers.isEmpty()
                        UpdatesFilter.MUTED -> mutedOthers.isEmpty()
                    }
                    if (showFilterEmpty) {
                        item {
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                EmptyStatePanel(
                                    icon = Icons.Rounded.TextFields,
                                    title = when (selectedUpdatesFilter) {
                                        UpdatesFilter.ALL -> stringResource(id = R.string.empty_status_title)
                                        UpdatesFilter.UNSEEN -> "لا توجد تحديثات غير مشاهدة"
                                        UpdatesFilter.VIEWED -> "لا توجد تحديثات مشاهدة"
                                        UpdatesFilter.MUTED -> "لا توجد تحديثات مكتومة"
                                    },
                                    subtitle = if (selectedUpdatesFilter == UpdatesFilter.ALL) {
                                        "شارك حالتك النصية مع جهات اتصالك وتابع تحديثاتهم الفورية"
                                    } else {
                                        "جرّب التبديل إلى تبويب الكل أو أضف حالة جديدة"
                                    },
                                    actionLabel = if (selectedUpdatesFilter == UpdatesFilter.ALL) "إضافة حالة" else null,
                                    actionIcon = Icons.Rounded.Add,
                                    onActionClick = { showCreatePickerSheet = true },
                                )
                            }
                        }
                    }

                    // Viewed Updates Section when VIEWED filter is selected
                    if (selectedUpdatesFilter == UpdatesFilter.VIEWED && seenOthers.isNotEmpty()) {
                        itemsIndexed(seenOthers, key = { _, g -> "viewed_${g.authorId}" }) { idx, group ->
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                GlassStatusGroupRow(
                                    group = group,
                                    onClick = {
                                        activeViewerPool = seenOthers
                                        activeViewerGroupIndex = idx
                                    },
                                )
                            }
                        }
                    }

                    // Collapsible Muted Updates Section
                    if (mutedOthers.isNotEmpty() && (selectedUpdatesFilter == UpdatesFilter.ALL || selectedUpdatesFilter == UpdatesFilter.MUTED)) {
                        item {
                            FrostedGlassSurface(
                                shape = RoundedCornerShape(16.dp),
                                containerColor = glass.glassMedium,
                                onClick = { showMutedSection = !showMutedSection },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "التحديثات المكتومة (${mutedOthers.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    val mutedArrowRotation by animateFloatAsState(
                                        targetValue = if (showMutedSection) 180f else 0f,
                                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                                        label = "mutedArrowRot",
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.graphicsLayer { rotationZ = mutedArrowRotation },
                                    )
                                }
                            }
                        }
                        if (showMutedSection || selectedUpdatesFilter == UpdatesFilter.MUTED) {
                            itemsIndexed(mutedOthers, key = { _, g -> "muted_${g.authorId}" }) { idx, group ->
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    GlassStatusGroupRow(
                                        group = group,
                                        onClick = {
                                            activeViewerPool = mutedOthers
                                            activeViewerGroupIndex = idx
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // Channels Updates Section (WhatsApp 2026 Updates Tab)
                    item {
                        HorizontalDivider(
                            color = glass.glassBorderSubtle.copy(alpha = 0.25f),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "القنوات",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            TextButton(onClick = onOpenCommunities) {
                                Text("استكشاف", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (followedChannels.isEmpty()) {
                        item {
                            FrostedGlassSurface(
                                shape = RoundedCornerShape(WesalDimens.RadiusLg),
                                containerColor = glass.glassMedium,
                                elevation = 0.dp,
                                onClick = onOpenCommunities,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = WesalDimens.TouchMin)
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        modifier = Modifier.size(46.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Campaign,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("تابع القنوات والمجتمعات", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            "تصفّح أحدث المنشورات من القنوات العامة في تبويب المجتمعات",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        item(key = "followed_channels_group") {
                            FrostedGlassSurface(
                                shape = RoundedCornerShape(WesalDimens.RadiusLg),
                                containerColor = glass.glassHigh,
                                elevation = 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                            ) {
                                Column {
                                    followedChannels.forEachIndexed { cIdx, channel ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = WesalDimens.TouchMin)
                                                .clickable { onOpenChat(channel.id) }
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                modifier = Modifier.size(46.dp),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Campaign,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.size(22.dp),
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = channel.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = channel.lastMessageText.ifBlank { "${channel.effectiveMemberCount()} مشترك" },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = formatChatListTime(channel.lastMessageAt ?: channel.createdAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        if (cIdx < followedChannels.lastIndex) {
                                            HorizontalDivider(
                                                thickness = WesalDimens.DividerThickness,
                                                color = glass.glassBorderSubtle.copy(alpha = 0.45f),
                                                modifier = Modifier.padding(start = 72.dp, end = 14.dp),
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
    }

    if (showTextStatusComposer) {
        var statusText by remember { mutableStateOf("") }
        var selectedPreset by remember { mutableStateOf(StatusBackgroundPreset.OBSIDIAN) }
        var selectedPrivacy by remember { mutableStateOf(StoryPrivacy.CONTACTS) }
        val isPublishing by viewModel.isUploadingStory.collectAsStateWithLifecycle()

        ModalBottomSheet(
            onDismissRequest = { if (!isPublishing) showTextStatusComposer = false },
            containerColor = glass.glassHigh,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "إنشاء حالة نصية",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.linearGradient(statusPresetGradientColors(selectedPreset)))
                            .padding(18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = statusText.ifBlank { "اكتب ما تفكر به ليظهر لجهات اتصالك…" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (statusText.isBlank()) Color.White.copy(alpha = 0.65f) else Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                OutlinedTextField(
                    value = statusText,
                    onValueChange = { statusText = it.take(300) },
                    label = { Text("نص الحالة") },
                    placeholder = { Text("اكتب حالتك هنا (حتى ٣٠٠ حرف)…") },
                    maxLines = 4,
                    supportingText = { Text("${statusText.length} / 300") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("text_status_input"),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(StatusBackgroundPreset.entries) { preset ->
                        val active = selectedPreset == preset
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(statusPresetGradientColors(preset)))
                                .border(
                                    width = if (active) 2.5.dp else 1.dp,
                                    color = if (active) Color.White else glass.glassBorderSubtle,
                                    shape = CircleShape,
                                )
                                .clickable { selectedPreset = preset },
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(StoryPrivacy.CONTACTS, StoryPrivacy.EVERYONE)) { mode ->
                        FilterChip(
                            selected = selectedPrivacy == mode,
                            onClick = { selectedPrivacy = mode },
                            label = { Text(mode.labelAr) },
                        )
                    }
                }
                GlassGradientButton(
                    text = if (isPublishing) "جارٍ النشر…" else "نشر الحالة",
                    icon = Icons.AutoMirrored.Rounded.Send,
                    enabled = statusText.isNotBlank() && !isPublishing,
                    onClick = {
                        viewModel.postTextStatus(
                            text = statusText,
                            backgroundPreset = selectedPreset.id,
                            privacyMode = selectedPrivacy,
                            onDone = { showTextStatusComposer = false },
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("publish_text_status_button"),
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    // Bottom Sheet: WhatsApp-style Text, Photo, & Video Story Creation Options
    if (showCreatePickerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCreatePickerSheet = false },
            containerColor = glass.glassHigh,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "إضافة تحديث جديد",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "اكتب حالة نصية، أو التقط صورة أو مقطع فيديو، أو اختر من معرض جهازك.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                CreationOptionRow(
                    icon = Icons.Rounded.TextFields,
                    title = "حالة نصية",
                    subtitle = "كتابة نص بخلفية متدرجة وألوان مخصصة",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = {
                        showCreatePickerSheet = false
                        showTextStatusComposer = true
                    },
                    modifier = Modifier.testTag("create_text_story_option"),
                )
                CreationOptionRow(
                    icon = Icons.Rounded.CameraAlt,
                    title = "التقاط صورة",
                    subtitle = "فتح الكاميرا مع دعم الفلاش والقص والتعليق",
                    onClick = {
                        showCreatePickerSheet = false
                        studioEntry = StoryStudioEntry.CAMERA_PHOTO
                    },
                    modifier = Modifier.testTag("create_photo_story_option"),
                )
                CreationOptionRow(
                    icon = Icons.Rounded.Videocam,
                    title = "تسجيل فيديو",
                    subtitle = "تسجيل مقطع فيديو مباشر وقص المدة المثالية",
                    tint = MaterialTheme.colorScheme.secondary,
                    onClick = {
                        showCreatePickerSheet = false
                        studioEntry = StoryStudioEntry.CAMERA_VIDEO
                    },
                    modifier = Modifier.testTag("create_video_story_option"),
                )
                CreationOptionRow(
                    icon = Icons.Rounded.PhotoLibrary,
                    title = "اختيار صورة أو فيديو من المعرض",
                    subtitle = "استيراد سريع عبر منتقي الوسائط",
                    tint = MaterialTheme.colorScheme.tertiary,
                    onClick = {
                        showCreatePickerSheet = false
                        studioEntry = StoryStudioEntry.GALLERY
                    },
                    modifier = Modifier.testTag("create_gallery_story_option"),
                )
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    // My Status Management Sheet (3-dot menu per story, ZERO inline trash icon!)
    if (showMyStoriesManageSheet) {
        val myGroup = (statusesState as? UiState.Success)?.data?.firstOrNull { it.authorId == viewModel.currentUserId }
        ModalBottomSheet(
            onDismissRequest = { showMyStoriesManageSheet = false },
            containerColor = glass.glassHigh,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("إدارة حالاتي", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    TextButton(onClick = {
                        showMyStoriesManageSheet = false
                        showCreatePickerSheet = true
                    }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("إضافة جديدة")
                    }
                }

                if (myGroup == null || myGroup.statuses.isEmpty()) {
                    Text("لا توجد حالات نشطة حالياً.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    myGroup.statuses.forEach { st ->
                        var menuOpen by remember(st.id) { mutableStateOf(false) }
                        FrostedGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            containerColor = glass.glassMedium,
                            onClick = {
                                showMyStoriesManageSheet = false
                                activeViewerPool = listOf(myGroup)
                                activeViewerGroupIndex = 0
                            },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (st.resolvedType() == StatusType.TEXT) {
                                                Brush.linearGradient(statusPresetGradientColors(StatusBackgroundPreset.fromId(st.backgroundPreset)))
                                            } else {
                                                Brush.linearGradient(
                                                    listOf(
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                                    )
                                                )
                                            }
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (st.resolvedType() == StatusType.TEXT) {
                                        Icon(Icons.Rounded.TextFields, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                                    } else if (st.resolvedType() == StatusType.IMAGE && (!st.mediaUrl.isNullOrBlank() || !st.storagePath.isNullOrBlank())) {
                                        SupabaseStorageAsyncImage(
                                            mediaUrl = st.mediaUrl,
                                            storagePath = st.storagePath,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        val thumbB64 = if (st.resolvedType() == StatusType.VIDEO) st.thumbnailBase64 else st.mediaBase64
                                        val bmp = remember(thumbB64) { MediaCompressor.decodeBase64ToBitmap(thumbB64) }
                                        if (bmp != null) {
                                            Image(bmp.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        }
                                    }
                                    if (st.resolvedType() == StatusType.VIDEO) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = st.caption?.ifBlank { null } ?: when (st.resolvedType()) {
                                            StatusType.TEXT -> "حالة نصية"
                                            StatusType.VIDEO -> "قصة فيديو"
                                            StatusType.IMAGE -> "قصة صورة"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${formatTimeShort(st.createdAt)} • ${(st.viewerIds.size - 1).coerceAtLeast(0)} مشاهدة",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                Box {
                                    IconButton(
                                        onClick = { menuOpen = true },
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Icon(Icons.Rounded.MoreVert, contentDescription = "خيارات")
                                    }
                                    DropdownMenu(
                                        expanded = menuOpen,
                                        onDismissRequest = { menuOpen = false },
                                        containerColor = glass.glassHigh,
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("عرض القصة") },
                                            leadingIcon = { Icon(Icons.Rounded.Visibility, contentDescription = null) },
                                            onClick = {
                                                menuOpen = false
                                                showMyStoriesManageSheet = false
                                                activeViewerPool = listOf(myGroup)
                                                activeViewerGroupIndex = 0
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("مشاركة") },
                                            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                            onClick = {
                                                menuOpen = false
                                                if (st.resolvedType() == StatusType.TEXT) {
                                                    shareTextStatus(context, st.caption.orEmpty())
                                                } else {
                                                    scope.launch {
                                                        MediaCompressor.shareStatusMediaAsync(context, st)
                                                            .onFailure { onShowMessage("تعذرت مشاركة القصة") }
                                                    }
                                                }
                                            },
                                        )
                                        if (st.resolvedType() != StatusType.TEXT) {
                                            DropdownMenuItem(
                                                text = { Text("حفظ في الجهاز") },
                                                leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                                                onClick = {
                                                    menuOpen = false
                                                    scope.launch {
                                                        MediaCompressor.saveStatusMediaToDevice(context, st)
                                                            .onSuccess(onShowMessage)
                                                            .onFailure { onShowMessage("تعذر الحفظ في الجهاز") }
                                                    }
                                                },
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text("أرشفة") },
                                            leadingIcon = { Icon(Icons.Rounded.Archive, contentDescription = null) },
                                            onClick = {
                                                menuOpen = false
                                                viewModel.updateStoryMetadata(
                                                    statusId = st.id,
                                                    caption = st.caption.orEmpty(),
                                                    privacyMode = st.resolvedPrivacy(),
                                                    allowedViewerIds = st.allowedViewerIds,
                                                    excludedViewerIds = st.excludedViewerIds,
                                                    archived = true,
                                                )
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("حذف", color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                            onClick = {
                                                menuOpen = false
                                                deleteConfirmStatus = st
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    val confirmDel = deleteConfirmStatus
    if (confirmDel != null) {
        AlertDialog(
            onDismissRequest = { deleteConfirmStatus = null },
            containerColor = glass.glassHigh,
            title = { Text("حذف الحالة؟") },
            text = { Text("سيتم حذف هذه القصة ولا يمكن التراجع عن ذلك.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteStatus(confirmDel.id)
                        deleteConfirmStatus = null
                    },
                ) { Text("حذف", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmStatus = null }) { Text("إلغاء") }
            },
        )
    }

    val activeEntry = studioEntry
    if (activeEntry != null) {
        StoryStudioDialog(
            viewModel = viewModel,
            initialEntry = activeEntry,
            onDismiss = { studioEntry = null },
            onShowMessage = onShowMessage,
        )
    }

    val viewerIdx = activeViewerGroupIndex
    if (viewerIdx != null && activeViewerPool.isNotEmpty()) {
        val viewingGroup = activeViewerPool.getOrNull(viewerIdx)
        if (viewingGroup != null) {
            StatusStoryViewerDialog(
                group = viewingGroup,
                currentUserId = viewModel.currentUserId,
                onMarkViewed = viewModel::markViewed,
                onDelete = { statusId ->
                    viewModel.deleteStatus(statusId)
                    activeViewerGroupIndex = null
                },
                onDismiss = { activeViewerGroupIndex = null },
                onNextAuthor = if (viewerIdx < activeViewerPool.lastIndex) {
                    { activeViewerGroupIndex = viewerIdx + 1 }
                } else null,
                onPreviousAuthor = if (viewerIdx > 0) {
                    { activeViewerGroupIndex = viewerIdx - 1 }
                } else null,
                onToggleReaction = { st, emoji -> viewModel.toggleStoryReaction(st, emoji) },
                onReplyToStory = { st, replyText ->
                    val preview = st.caption?.ifBlank { null } ?: "قصة"
                    viewModel.replyToStory(st.authorId, st.authorName, preview, replyText) { chatId ->
                        activeViewerGroupIndex = null
                        onOpenChat(chatId)
                    }
                },
                onArchiveStory = { st ->
                    viewModel.updateStoryMetadata(
                        statusId = st.id,
                        caption = st.caption.orEmpty(),
                        privacyMode = st.resolvedPrivacy(),
                        allowedViewerIds = st.allowedViewerIds,
                        excludedViewerIds = st.excludedViewerIds,
                        archived = true,
                    ) {
                        activeViewerGroupIndex = null
                    }
                },
                onUpdateStoryCaptionAndPrivacy = { st, newCaption, newPrivacy ->
                    viewModel.updateStoryMetadata(
                        statusId = st.id,
                        caption = newCaption,
                        privacyMode = newPrivacy,
                        allowedViewerIds = st.allowedViewerIds,
                        excludedViewerIds = st.excludedViewerIds,
                        archived = st.archived,
                    )
                },
                onToggleMuteAuthor = { authorId ->
                    viewModel.toggleMuteStoryAuthor(authorId)
                    activeViewerGroupIndex = null
                },
                onOpenVideo = { st -> fullscreenVideoStory = st },
                onShowMessage = onShowMessage,
                onOpenAuthorProfile = onOpenContactInfo,
                directoryMap = directoryMap,
            )
        }
    }

    val vidStory = fullscreenVideoStory
    if (vidStory != null && (!vidStory.mediaUrl.isNullOrBlank() || !vidStory.storagePath.isNullOrBlank() || !vidStory.mediaBase64.isNullOrBlank())) {
        FullscreenVideoPlayerDialog(
            videoBase64 = vidStory.mediaBase64.orEmpty(),
            videoUrl = vidStory.mediaUrl,
            storagePath = vidStory.storagePath,
            cacheKey = "story_${vidStory.id}",
            caption = vidStory.caption.orEmpty(),
            onDismiss = { fullscreenVideoStory = null },
        )
    }
    }
}

@Composable
private fun CreationOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FrostedGlassSurface(
        shape = RoundedCornerShape(WesalDimens.RadiusLg),
        containerColor = LocalWesalColors.current.glassMedium,
        elevation = 0.dp,
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = WesalDimens.TouchMin)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = tint.copy(alpha = 0.14f),
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun VisualStoryPreviewCard(
    group: AuthorStatusGroup,
    onClick: () -> Unit,
) {
    val glass = LocalWesalColors.current
    val latest = group.statuses.lastOrNull()
    val isTextStatus = latest?.resolvedType() == StatusType.TEXT
    val isVideo = latest?.resolvedType() == StatusType.VIDEO
    val thumbBase64 = if (isVideo) latest?.thumbnailBase64 else latest?.mediaBase64
    val decodedThumb by produceState<android.graphics.Bitmap?>(initialValue = null, thumbBase64) {
        value = if (!thumbBase64.isNullOrBlank()) {
            MediaCompressor.decodeBase64ToBitmapAsync(thumbBase64)
        } else null
    }

    val cardInteraction = remember(group.authorId) { MutableInteractionSource() }
    val borderBrush = if (group.hasUnseen) {
        Brush.linearGradient(
            colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
        )
    } else {
        Brush.linearGradient(colors = listOf(glass.glassBorderSubtle, glass.glassBorderSubtle))
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = glass.glassHigh,
        tonalElevation = 2.dp,
        shadowElevation = if (group.hasUnseen) 5.dp else 2.5.dp,
        interactionSource = cardInteraction,
        onClick = onClick,
        modifier = Modifier
            .width(136.dp)
            .height(192.dp)
            .wesalPressScale(cardInteraction, pressedScale = 0.962f)
            .border(
                width = if (group.hasUnseen) 1.75.dp else 0.8.dp,
                brush = borderBrush,
                shape = RoundedCornerShape(22.dp),
            ),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isTextStatus) {
                val gradientColors = statusPresetGradientColors(StatusBackgroundPreset.fromId(latest?.backgroundPreset))
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(gradientColors))
                        .padding(horizontal = 12.dp, vertical = 34.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = latest?.caption.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else if (!isVideo && (!latest?.mediaUrl.isNullOrBlank() || !latest?.storagePath.isNullOrBlank())) {
                SupabaseStorageAsyncImage(
                    mediaUrl = latest?.mediaUrl,
                    storagePath = latest?.storagePath,
                    contentDescription = group.authorName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (decodedThumb != null) {
                Image(
                    bitmap = decodedThumb!!.asImageBitmap(),
                    contentDescription = group.authorName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    glass.sentBubbleStart.copy(alpha = 0.8f),
                                    glass.sentBubbleEnd.copy(alpha = 0.9f),
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.75f),
                        modifier = Modifier.size(34.dp),
                    )
                }
            }

            // Smooth readability scrim
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.34f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.72f),
                            )
                        )
                    ),
            )

            // Top row: count pill + video play badge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SegmentedStatusRing(
                    segmentCount = group.statuses.size,
                    hasUnseen = group.hasUnseen,
                    size = 34.dp,
                ) {
                    WesalAvatar(
                        name = group.authorName,
                        colorIndex = group.authorColorIndex,
                        size = 27.dp,
                        photoBase64 = group.authorPhotoBase64,
                    )
                }
                if (isVideo) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier.size(26.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            // Bottom author name + time/caption
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(10.dp),
            ) {
                Text(
                    text = group.authorName,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = latest?.caption?.takeIf { it.isNotBlank() } ?: formatTimeShort(latest?.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun GlassStatusGroupRow(
    group: AuthorStatusGroup,
    onClick: () -> Unit,
) {
    val latest = group.statuses.lastOrNull()
    FrostedGlassSurface(
        shape = RoundedCornerShape(WesalDimens.RadiusLg),
        containerColor = LocalWesalColors.current.glassHigh,
        elevation = 0.dp,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = WesalDimens.TouchMin)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SegmentedStatusRing(
                segmentCount = group.statuses.size,
                hasUnseen = group.hasUnseen,
                size = 54.dp,
            ) {
                WesalAvatar(
                    name = group.authorName,
                    colorIndex = group.authorColorIndex,
                    size = 44.dp,
                    photoBase64 = group.authorPhotoBase64,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.authorName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${formatTimeShort(latest?.createdAt)} • ${group.statuses.size} تحديث",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = when (latest?.resolvedType()) {
                    StatusType.TEXT -> Icons.Rounded.TextFields
                    StatusType.VIDEO -> Icons.Rounded.Videocam
                    else -> Icons.Rounded.CameraAlt
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusStoryViewerDialog(
    group: AuthorStatusGroup,
    currentUserId: String,
    onMarkViewed: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
    onNextAuthor: (() -> Unit)? = null,
    onPreviousAuthor: (() -> Unit)? = null,
    onToggleReaction: (StatusItem, String) -> Unit = { _, _ -> },
    onReplyToStory: (StatusItem, String) -> Unit = { _, _ -> },
    onArchiveStory: (StatusItem) -> Unit = {},
    onUpdateStoryCaptionAndPrivacy: (StatusItem, String, StoryPrivacy) -> Unit = { _, _, _ -> },
    onToggleMuteAuthor: (String) -> Unit = {},
    onOpenVideo: (StatusItem) -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onOpenAuthorProfile: (String) -> Unit = {},
    directoryMap: Map<String, DirectoryUser> = emptyMap(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layoutDirection = LocalLayoutDirection.current

    var currentIndex by remember(group.authorId) { mutableIntStateOf(0) }
    val statuses = group.statuses.filter {
        it.resolvedType() in setOf(StatusType.TEXT, StatusType.IMAGE, StatusType.VIDEO)
    }
    val currentStatus = statuses.getOrNull(currentIndex)

    var segmentProgress by remember(currentStatus?.id) { mutableFloatStateOf(0f) }
    var isHolding by remember { mutableStateOf(false) }
    var replyText by remember { mutableStateOf("") }
    var showViewersSheet by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var containerWidthPx by remember { mutableIntStateOf(1) }
    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    val paused = isHolding || replyText.isNotEmpty() || showViewersSheet || showEditDialog || showMenu || showDeleteConfirm

    LaunchedEffect(currentStatus?.id) {
        if (currentStatus != null && currentUserId !in currentStatus.viewerIds) {
            onMarkViewed(currentStatus.id)
        }
    }

    LaunchedEffect(currentStatus?.id, paused) {
        if (currentStatus == null) return@LaunchedEffect
        val totalMs = if (currentStatus.resolvedType() == StatusType.VIDEO) 10_000L else 6_000L
        val stepMs = 50L
        while (segmentProgress < 1f) {
            delay(stepMs)
            if (!paused) {
                segmentProgress = (segmentProgress + stepMs.toFloat() / totalMs.toFloat()).coerceAtMost(1f)
            }
        }
        if (currentIndex < statuses.lastIndex) {
            currentIndex++
        } else if (onNextAuthor != null) {
            onNextAuthor()
        } else {
            onDismiss()
        }
    }

    if (currentStatus == null) {
        onDismiss()
        return
    }

    val isMine = currentStatus.authorId == currentUserId

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CharcoalCanvasBase)
                .systemBarsPadding()
                .imePadding()
                .onSizeChanged { containerWidthPx = it.width.coerceAtLeast(1) }
                .pointerInput(currentIndex, statuses.size, layoutDirection) {
                    detectTapGestures(
                        onPress = {
                            isHolding = true
                            tryAwaitRelease()
                            isHolding = false
                        },
                        onTap = { offset ->
                            val tappedLeft = offset.x < containerWidthPx * 0.45f
                            val goNext = if (layoutDirection == LayoutDirection.Rtl) tappedLeft else !tappedLeft
                            if (goNext) {
                                if (currentIndex < statuses.lastIndex) currentIndex++
                                else onNextAuthor?.invoke() ?: onDismiss()
                            } else {
                                if (currentIndex > 0) currentIndex--
                                else onPreviousAuthor?.invoke() ?: onDismiss()
                            }
                        },
                    )
                }
                .pointerInput(group.authorId) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccumulator = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragAccumulator += dragAmount },
                        onDragEnd = {
                            val threshold = 110f
                            val swipedNext = if (layoutDirection == LayoutDirection.Rtl) {
                                dragAccumulator > threshold
                            } else {
                                dragAccumulator < -threshold
                            }
                            val swipedPrev = if (layoutDirection == LayoutDirection.Rtl) {
                                dragAccumulator < -threshold
                            } else {
                                dragAccumulator > threshold
                            }
                            when {
                                swipedNext -> onNextAuthor?.invoke() ?: onDismiss()
                                swipedPrev -> onPreviousAuthor?.invoke()
                            }
                            dragAccumulator = 0f
                        },
                    )
                },
        ) {
            AnimatedContent(
                targetState = currentStatus.id,
                transitionSpec = {
                    ContentTransform(
                        targetContentEnter = fadeIn(tween(260)) + scaleIn(initialScale = 0.96f, animationSpec = tween(260)),
                        initialContentExit = fadeOut(tween(180)) + scaleOut(targetScale = 1.02f, animationSpec = tween(180)),
                    )
                },
                label = "StoryMediaStage",
            ) { _ ->
                when (currentStatus.resolvedType()) {
                    StatusType.TEXT -> {
                        val gradientColors = statusPresetGradientColors(StatusBackgroundPreset.fromId(currentStatus.backgroundPreset))
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Brush.linearGradient(gradientColors))
                                .padding(horizontal = 32.dp, vertical = 96.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = currentStatus.caption.orEmpty(),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                lineHeight = 36.sp,
                            )
                        }
                    }
                    StatusType.IMAGE -> {
                        if (!currentStatus.mediaUrl.isNullOrBlank() || !currentStatus.storagePath.isNullOrBlank()) {
                            SupabaseStorageAsyncImage(
                                mediaUrl = currentStatus.mediaUrl,
                                storagePath = currentStatus.storagePath,
                                contentDescription = "صورة القصة",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            val bmp = remember(currentStatus.mediaBase64) {
                                MediaCompressor.decodeBase64ToBitmap(currentStatus.mediaBase64)
                            }
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "صورة القصة",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                    StatusType.VIDEO -> {
                        var tempVideoFile by remember(currentStatus.id) { mutableStateOf<File?>(null) }
                        var isLoadingVideo by remember(currentStatus.id) { mutableStateOf(false) }
                        var videoLoadError by remember(currentStatus.id) { mutableStateOf<String?>(null) }
                        var videoRetryCounter by remember(currentStatus.id) { mutableIntStateOf(0) }
                        LaunchedEffect(
                            currentStatus.id,
                            currentStatus.mediaUrl,
                            currentStatus.storagePath,
                            currentStatus.mediaBase64,
                            videoRetryCounter,
                        ) {
                            val url = currentStatus.mediaUrl
                            val path = currentStatus.storagePath
                            val b64 = currentStatus.mediaBase64
                            isLoadingVideo = true
                            videoLoadError = null
                            val resolved = when {
                                !url.isNullOrBlank() || !path.isNullOrBlank() -> MediaCompressor.downloadRemoteMediaToCacheFile(
                                    context = context,
                                    mediaUrl = url,
                                    storagePath = path,
                                    cacheKey = "story_${currentStatus.id}",
                                    extension = "mp4",
                                )
                                !b64.isNullOrBlank() -> MediaCompressor.writeBase64VideoToTempFile(
                                    context = context,
                                    base64 = b64,
                                    cacheKey = "story_${currentStatus.id}",
                                )
                                else -> null
                            }
                            tempVideoFile = resolved
                            isLoadingVideo = false
                            if (resolved == null) {
                                videoLoadError = "تعذر تحميل فيديو القصة"
                            }
                        }

                        val thumb = remember(currentStatus.thumbnailBase64) {
                            MediaCompressor.decodeBase64ToBitmap(currentStatus.thumbnailBase64)
                        }
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            val vFile = tempVideoFile
                            if (vFile != null && vFile.exists()) {
                                AndroidView(
                                    factory = { ctx ->
                                        VideoView(ctx).apply {
                                            setVideoPath(vFile.absolutePath)
                                            setOnPreparedListener { mp ->
                                                mp.isLooping = true
                                                start()
                                            }
                                        }
                                    },
                                    update = { vv ->
                                        if (paused && vv.isPlaying) vv.pause()
                                        else if (!paused && !vv.isPlaying) vv.start()
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = "فيديو القصة",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                if (isLoadingVideo) {
                                    CircularProgressIndicator(color = Color.White)
                                } else if (videoLoadError != null) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier
                                            .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                                            .padding(horizontal = 20.dp, vertical = 14.dp),
                                    ) {
                                        Text(
                                            text = videoLoadError ?: "تعذر تحميل فيديو القصة",
                                            color = Color.White,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                        OutlinedButton(
                                            onClick = { videoRetryCounter++ },
                                            modifier = Modifier.testTag("story_video_retry_button"),
                                        ) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.White)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("إعادة المحاولة", color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Top Segmented Progress & Author Header with 3-dot Menu
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    statuses.forEachIndexed { idx, _ ->
                        val p = when {
                            idx < currentIndex -> 1f
                            idx == currentIndex -> segmentProgress
                            else -> 0f
                        }
                        LinearProgressIndicator(
                            progress = { p },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = Color.White.copy(alpha = 0.35f),
                            modifier = Modifier
                                .weight(1f)
                                .height(3.5.dp)
                                .clip(RoundedCornerShape(2.dp)),
                        )
                    }
                }

                FrostedGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    containerColor = Color.Black.copy(alpha = 0.40f),
                    elevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .then(
                                    if (!isMine) Modifier.clickable {
                                        onDismiss()
                                        onOpenAuthorProfile(group.authorId)
                                    } else Modifier
                                )
                                .padding(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            WesalAvatar(
                                name = group.authorName,
                                colorIndex = group.authorColorIndex,
                                size = 42.dp,
                                photoBase64 = group.authorPhotoBase64 ?: directoryMap[group.authorId]?.visiblePhotoBase64(),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = group.authorName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${formatTimeShort(currentStatus.createdAt)} • ${formatRemainingTime(currentStatus.expiresAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f),
                                )
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier.size(WesalDimens.TouchMin),
                            ) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "خيارات القصة", tint = Color.White)
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("مشاركة") },
                                    leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        if (currentStatus.resolvedType() == StatusType.TEXT) {
                                            shareTextStatus(context, currentStatus.caption.orEmpty())
                                        } else {
                                            scope.launch {
                                                MediaCompressor.shareStatusMediaAsync(context, currentStatus)
                                                    .onFailure { onShowMessage("تعذرت مشاركة القصة") }
                                            }
                                        }
                                    },
                                )
                                if (currentStatus.resolvedType() != StatusType.TEXT) {
                                    DropdownMenuItem(
                                        text = { Text("حفظ في الجهاز") },
                                        leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                                        onClick = {
                                            showMenu = false
                                            scope.launch {
                                                MediaCompressor.saveStatusMediaToDevice(context, currentStatus)
                                                    .onSuccess(onShowMessage)
                                                    .onFailure { onShowMessage("تعذر الحفظ في الجهاز") }
                                            }
                                        },
                                    )
                                }
                                if (currentStatus.resolvedType() == StatusType.VIDEO) {
                                    DropdownMenuItem(
                                        text = { Text("فتح المشغّل الكامل") },
                                        leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                                        onClick = {
                                            showMenu = false
                                            onOpenVideo(currentStatus)
                                        },
                                    )
                                }
                                if (isMine) {
                                    DropdownMenuItem(
                                        text = { Text("تعديل الوصف والخصوصية") },
                                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                        onClick = {
                                            showMenu = false
                                            showEditDialog = true
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("أرشفة") },
                                        leadingIcon = { Icon(Icons.Rounded.Archive, contentDescription = null) },
                                        onClick = {
                                            showMenu = false
                                            onArchiveStory(currentStatus)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("حذف", color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                        onClick = {
                                            showMenu = false
                                            showDeleteConfirm = true
                                        },
                                    )
                                } else {
                                    DropdownMenuItem(
                                        text = { Text(if (group.isMuted) "إلغاء كتم التحديثات" else "كتم تحديثات ${group.authorName}") },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.VolumeOff, contentDescription = null) },
                                        onClick = {
                                            showMenu = false
                                            onToggleMuteAuthor(currentStatus.authorId)
                                        },
                                    )
                                }
                            }
                        }

                        IconButton(onClick = onDismiss, modifier = Modifier.size(WesalDimens.TouchMin)) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White)
                        }
                    }
                }
            }

            // Bottom Caption + Viewers / Reply & Reactions
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val cap = currentStatus.caption
                if (currentStatus.resolvedType() != StatusType.TEXT && !cap.isNullOrBlank()) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(
                            text = cap,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }

                if (isMine) {
                    Surface(
                        color = Color.White.copy(alpha = 0.24f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { showViewersSheet = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Visibility,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "${(currentStatus.viewerIds.size - 1).coerceAtLeast(0)} مشاهدة • ${currentStatus.reactions.size} تفاعل",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                            )
                        }
                    }
                } else {
                    val myEmoji = currentStatus.reactions[currentUserId]
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(QuickReactionEmojis) { emoji ->
                            val active = myEmoji == emoji
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(if (active) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.22f))
                                    .clickable { onToggleReaction(currentStatus, emoji) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(emoji, fontSize = 19.sp)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = replyText,
                            onValueChange = { replyText = it.take(300) },
                            placeholder = { Text("رد على قصة ${group.authorName}…", color = Color.White.copy(alpha = 0.7f)) },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color.White,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.45f),
                                focusedContainerColor = Color.Black.copy(alpha = 0.35f),
                                unfocusedContainerColor = Color.Black.copy(alpha = 0.28f),
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            enabled = replyText.isNotBlank(),
                            onClick = {
                                val r = replyText
                                replyText = ""
                                onReplyToStory(currentStatus, r)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "إرسال الرد", tint = Color.White)
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = LocalWesalColors.current.glassHigh,
            title = { Text("حذف الحالة؟") },
            text = { Text("سيتم حذف هذه القصة نهائياً.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(currentStatus.id)
                    },
                ) { Text("حذف", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("إلغاء") }
            },
        )
    }

    if (showViewersSheet) {
        val viewerList = currentStatus.viewerIds.filter { it != currentUserId }
        val totalViews = viewerList.size
        val totalReactions = currentStatus.reactions.size
        val engagementPercent = if (totalViews > 0) ((totalReactions * 100) / totalViews).coerceAtMost(100) else 0
        val reactionCounts = remember(currentStatus.reactions) {
            currentStatus.reactions.values.groupingBy { it }.eachCount()
                .entries.sortedByDescending { it.value }
        }
        val glass = LocalWesalColors.current

        ModalBottomSheet(
            onDismissRequest = { showViewersSheet = false },
            containerColor = glass.glassHigh,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "تحليلات القصة",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = glass.surfaceTierInner,
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, glass.glassBorderSubtle, RoundedCornerShape(16.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("$totalViews", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text("المشاهدات", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = glass.surfaceTierInner,
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, glass.glassBorderSubtle, RoundedCornerShape(16.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("$totalReactions", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                            Text("التفاعلات", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = glass.surfaceTierInner,
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, glass.glassBorderSubtle, RoundedCornerShape(16.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("$engagementPercent%", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                            Text("نسبة التفاعل", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                if (reactionCounts.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(reactionCounts) { (emoji, count) ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = glass.surfaceTierInner,
                            ) {
                                Text(
                                    text = "$emoji $count",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }

                Text("المشاهدون (${viewerList.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (viewerList.isEmpty()) {
                    Text(
                        text = "لم يشاهد أحد هذه القصة بعد.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 10.dp),
                    )
                } else {
                    viewerList.forEach { uid ->
                        val dir = directoryMap[uid]
                        val reaction = currentStatus.reactions[uid]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showViewersSheet = false
                                    onDismiss()
                                    onOpenAuthorProfile(uid)
                                }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            WesalAvatar(
                                name = dir?.displayName ?: "مستخدم وصال",
                                colorIndex = dir?.avatarColorIndex?.toInt() ?: 0,
                                size = 40.dp,
                                photoBase64 = dir?.visiblePhotoBase64(),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(dir?.displayName ?: uid.take(10), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            if (!reaction.isNullOrBlank()) {
                                Text(reaction, fontSize = 20.sp)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (showEditDialog) {
        var capInput by remember(currentStatus.id) { mutableStateOf(currentStatus.caption.orEmpty()) }
        var privInput by remember(currentStatus.id) { mutableStateOf(currentStatus.resolvedPrivacy()) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = LocalWesalColors.current.glassHigh,
            title = { Text("تعديل القصة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = capInput,
                        onValueChange = { capInput = it.take(240) },
                        label = { Text("التعليق") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    StoryPrivacy.entries.forEach { mode ->
                        val sel = privInput == mode
                        FrostedGlassSurface(
                            shape = RoundedCornerShape(12.dp),
                            containerColor = if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else LocalWesalColors.current.glassLow,
                            onClick = { privInput = mode },
                        ) {
                            Text(
                                text = mode.labelAr,
                                color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateStoryCaptionAndPrivacy(currentStatus, capInput.trim(), privInput)
                        showEditDialog = false
                    },
                ) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("إلغاء") }
            },
        )
    }
}

private fun formatRemainingTime(expiresAt: Timestamp?): String {
    if (expiresAt == null) return "24 ساعة"
    val diffMs = expiresAt.toDate().time - System.currentTimeMillis()
    if (diffMs <= 0L) return "منتهية"
    val hours = (diffMs / (60 * 60 * 1000L)).toInt()
    val mins = ((diffMs % (60 * 60 * 1000L)) / (60 * 1000L)).toInt()
    return if (hours >= 1) "متبقي ${hours}س" else "متبقي ${mins.coerceAtLeast(1)}د"
}

internal fun statusPresetGradientColors(preset: StatusBackgroundPreset): List<Color> = when (preset) {
    StatusBackgroundPreset.EMERALD -> listOf(Color(0xFF065F46), Color(0xFF10B981))
    StatusBackgroundPreset.ROYAL_BLUE -> listOf(Color(0xFF1E3A8A), Color(0xFF3B82F6))
    StatusBackgroundPreset.AMETHYST -> listOf(Color(0xFF581C87), Color(0xFFA855F7))
    StatusBackgroundPreset.SUNSET -> listOf(Color(0xFF9A3412), Color(0xFFF59E0B))
    StatusBackgroundPreset.OBSIDIAN -> listOf(Color(0xFF0F172A), Color(0xFF334155))
}

internal fun shareTextStatus(context: android.content.Context, text: String) {
    val clean = text.trim()
    if (clean.isBlank()) return
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, clean)
    }
    runCatching {
        context.startActivity(Intent.createChooser(sendIntent, "مشاركة الحالة").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
