package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.ui.components.AuroraGlassBackground
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GlassSkeletonList
import com.example.ui.components.TopBarOverflowAction
import com.example.ui.components.WesalActionIconButton
import com.example.ui.components.WesalAvatar
import com.example.ui.components.WesalSectionTopBar
import com.example.ui.theme.LocalWesalColors
import com.example.ui.viewmodel.HomeViewModel

@Composable
fun ContactsScreen(
    viewModel: HomeViewModel,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenContactInfo: (String) -> Unit,
    onOpenNewGroup: () -> Unit = {},
    onOpenChannels: () -> Unit = {},
) {
    val glass = LocalWesalColors.current
    val directoryState by viewModel.directoryUsers.collectAsStateWithLifecycle()
    val profile by viewModel.currentUserProfile.collectAsStateWithLifecycle()

    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    BackHandler(onBack = {
        if (searchExpanded) {
            searchQuery = ""
            searchExpanded = false
        } else {
            onBack()
        }
    })

    val blockedIds = profile?.blockedUserIds?.toSet() ?: emptySet()

    AuroraGlassBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
        ) {
            WesalSectionTopBar(
                title = "جهات الاتصال",
                onBack = onBack,
                searchEnabled = true,
                isSearchExpanded = searchExpanded,
                onSearchExpandedChange = { searchExpanded = it },
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                searchPlaceholder = "ابحث بالاسم أو @المعرّف…",
                searchTestTag = "contacts_search_input",
                actions = {
                    WesalActionIconButton(
                        icon = Icons.Rounded.GroupAdd,
                        contentDescription = "مجموعة جديدة",
                        onClick = onOpenNewGroup,
                        modifier = Modifier.testTag("contacts_new_group_button"),
                    )
                },
                overflowActions = listOf(
                    TopBarOverflowAction("مجموعة جديدة", Icons.Rounded.GroupAdd, onClick = onOpenNewGroup),
                    TopBarOverflowAction("استكشاف القنوات", Icons.Rounded.Campaign, onClick = onOpenChannels),
                    TopBarOverflowAction("الرسائل المحفوظة", Icons.Rounded.Bookmark) {
                        viewModel.openSavedMessages(onOpenChat)
                    },
                ),
            )

            when (val state = directoryState) {
                is UiState.Loading -> {
                    GlassSkeletonList(count = 6, modifier = Modifier.weight(1f))
                }
                is UiState.Error -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Person,
                            title = "تعذر تحميل جهات الاتصال",
                            subtitle = state.message,
                            isError = true,
                        )
                    }
                }
                is UiState.Success -> {
                    val q = searchQuery.trim()
                    val contacts = remember(state.data, blockedIds, q) {
                        state.data.filter { user ->
                            user.uid !in blockedIds && (
                                q.isEmpty() ||
                                    user.displayName.contains(q, ignoreCase = true) ||
                                    (user.username?.contains(q, ignoreCase = true) == true) ||
                                    user.about.contains(q, ignoreCase = true)
                                )
                        }
                    }

                    if (contacts.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            EmptyStatePanel(
                                icon = Icons.Rounded.Person,
                                title = if (q.isEmpty()) "لا توجد جهات اتصال بعد" else "لا توجد نتائج مطابقة",
                                subtitle = if (q.isEmpty()) {
                                    "سيظهر المستخدمون الآخرون هنا فور تسجيل دخولهم إلى وصال."
                                } else {
                                    "جرّب البحث باسم مختلف أو @المعرّف."
                                },
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(contacts, key = { it.uid }) { peer ->
                                FrostedGlassSurface(
                                    shape = RoundedCornerShape(22.dp),
                                    containerColor = glass.glassHigh,
                                    elevation = 3.dp,
                                    onClick = { viewModel.startDirectChat(peer, onOpenChat) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("contact_item_${peer.uid}"),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        WesalAvatar(
                                            name = peer.displayName,
                                            colorIndex = peer.avatarColorIndex.toInt(),
                                            size = 48.dp,
                                            online = peer.online && peer.showOnlineStatus,
                                            photoBase64 = peer.visiblePhotoBase64(),
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable { onOpenContactInfo(peer.uid) },
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = peer.displayName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val subtitle = when {
                                                !peer.username.isNullOrBlank() -> "@${peer.username} • ${peer.about.ifBlank { "متاح على وصال" }}"
                                                else -> peer.about.ifBlank { "متاح على وصال" }
                                            }
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        IconButton(
                                            onClick = { onOpenContactInfo(peer.uid) },
                                            modifier = Modifier.size(48.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PersonOutline,
                                                contentDescription = "عرض الملف الشخصي",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(22.dp),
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
