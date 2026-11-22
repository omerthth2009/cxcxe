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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppNotificationType
import com.example.data.model.DirectoryUser
import com.example.data.model.UiState
import com.example.ui.components.AuroraGlassBackground
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GlassIconContainer
import com.example.ui.components.GlassSkeletonList
import com.example.ui.components.WesalAvatar
import com.example.ui.components.WesalSubScreenTopBar
import com.example.ui.components.formatChatListTime
import com.example.ui.theme.LocalWesalColors
import com.example.ui.viewmodel.BookmarksAndNotificationsViewModel

@Composable
fun StarredMessagesScreen(
    viewModel: BookmarksAndNotificationsViewModel,
    onBack: () -> Unit,
    onOpenMessage: (chatId: String, messageId: String) -> Unit,
) {
    val glass = LocalWesalColors.current
    val bookmarksState by viewModel.bookmarksState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { snackbarHostState.showSnackbar(it) }
    }

    BackHandler(onBack = onBack)

    AuroraGlassBackground {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            topBar = {
                WesalSubScreenTopBar(
                    title = "الرسائل المميزة بنجمة",
                    subtitle = "رسائلك المهمة المحفوظة للوصول السريع",
                    onBack = onBack,
                    backTestTag = "bookmarks_back_button",
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
                    .navigationBarsPadding(),
            ) {
                when (val state = bookmarksState) {
                    is UiState.Loading -> GlassSkeletonList(count = 5)
                    is UiState.Error -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Star,
                            title = "تعذر تحميل المفضلة",
                            subtitle = state.message,
                            isError = true,
                        )
                    }
                    is UiState.Success -> {
                        if (state.data.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                                EmptyStatePanel(
                                    icon = Icons.Rounded.Star,
                                    title = "لا توجد رسائل مميزة بنجمة",
                                    subtitle = "اضغط مطولاً على أي رسالة داخل المحادثات ثم اختر «تمييز بنجمة» لحفظها هنا.",
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(state.data, key = { it.id }) { bm ->
                                    FrostedGlassSurface(
                                        shape = RoundedCornerShape(22.dp),
                                        containerColor = glass.glassHigh,
                                        elevation = 4.dp,
                                        onClick = { onOpenMessage(bm.chatId, bm.messageId) },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            GlassIconContainer(
                                                icon = Icons.Rounded.Star,
                                                tint = Color(0xFFF59E0B),
                                                containerSize = 44.dp,
                                                iconSize = 22.dp,
                                                shape = CircleShape,
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = bm.chatTitle.ifBlank { bm.senderName },
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    Text(
                                                        text = formatChatListTime(bm.createdAt),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                Text(
                                                    text = "${bm.senderName}: ${bm.previewText}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            IconButton(
                                                onClick = { viewModel.removeBookmark(bm.id) },
                                                modifier = Modifier.size(44.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = "إزالة من المفضلة",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(20.dp),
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
    }
}

@Composable
fun NotificationsCenterScreen(
    viewModel: BookmarksAndNotificationsViewModel,
    directoryMap: Map<String, DirectoryUser>,
    onBack: () -> Unit,
    onOpenChat: (chatId: String, messageId: String) -> Unit,
    onOpenContact: (peerId: String) -> Unit,
) {
    val glass = LocalWesalColors.current
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { snackbarHostState.showSnackbar(it) }
    }

    BackHandler(onBack = onBack)

    AuroraGlassBackground {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            topBar = {
                WesalSubScreenTopBar(
                    title = "مركز الإشعارات",
                    onBack = onBack,
                    backTestTag = "notifications_back_button",
                    actions = {
                        TextButton(onClick = { viewModel.markAllNotificationsRead() }) {
                            Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("قراءة الكل", fontWeight = FontWeight.Bold)
                        }
                    },
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
                    .navigationBarsPadding(),
            ) {
                when (val state = notificationsState) {
                    is UiState.Loading -> GlassSkeletonList(count = 5)
                    is UiState.Error -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Notifications,
                            title = "تعذر تحميل الإشعارات",
                            subtitle = state.message,
                            isError = true,
                        )
                    }
                    is UiState.Success -> {
                        if (state.data.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                                EmptyStatePanel(
                                    icon = Icons.Rounded.Notifications,
                                    title = "لا توجد إشعارات جديدة",
                                    subtitle = "ستظهر هنا تنبيهات الرسائل غير المقروءة والمكالمات الفائتة وقصص أصدقائك.",
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(state.data, key = { it.id }) { notif ->
                                    val peerDir = notif.peerId.takeIf { it.isNotBlank() }?.let { directoryMap[it] }
                                    val notifType = AppNotificationType.fromRaw(notif.type)
                                    val badgeIcon = when (notifType) {
                                        AppNotificationType.CALL -> Icons.Rounded.Call
                                        AppNotificationType.STORY -> Icons.Rounded.AutoAwesome
                                        else -> Icons.Rounded.ChatBubble
                                    }
                                    val tint = when (notifType) {
                                        AppNotificationType.CALL -> glass.missedCallRed
                                        AppNotificationType.STORY -> MaterialTheme.colorScheme.secondary
                                        else -> MaterialTheme.colorScheme.primary
                                    }

                                    FrostedGlassSurface(
                                        shape = RoundedCornerShape(22.dp),
                                        containerColor = if (notif.read) glass.glassMedium else glass.glassHigh,
                                        elevation = if (notif.read) 2.dp else 5.dp,
                                        onClick = {
                                            viewModel.markNotificationRead(notif)
                                            when {
                                                notif.chatId.isNotBlank() -> onOpenChat(notif.chatId, notif.messageId)
                                                notif.peerId.isNotBlank() -> onOpenContact(notif.peerId)
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            if (peerDir != null) {
                                                WesalAvatar(
                                                    name = peerDir.displayName,
                                                    colorIndex = peerDir.avatarColorIndex.toInt(),
                                                    size = 46.dp,
                                                    online = peerDir.online && peerDir.showOnlineStatus,
                                                    photoBase64 = peerDir.visiblePhotoBase64(),
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .clickable {
                                                            viewModel.markNotificationRead(notif)
                                                            onOpenContact(peerDir.uid)
                                                        },
                                                )
                                            } else {
                                                GlassIconContainer(
                                                    icon = badgeIcon,
                                                    tint = tint,
                                                    containerSize = 46.dp,
                                                    iconSize = 22.dp,
                                                    shape = CircleShape,
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = notif.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = if (notif.read) FontWeight.SemiBold else FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    if (!notif.read) {
                                                        Box(
                                                            modifier = Modifier
                                                                .padding(horizontal = 6.dp)
                                                                .size(9.dp)
                                                                .clip(CircleShape)
                                                                .background(MaterialTheme.colorScheme.primary),
                                                        )
                                                    }
                                                    Text(
                                                        text = formatChatListTime(notif.createdAt),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                Text(
                                                    text = notif.body,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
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
        }
    }
}
