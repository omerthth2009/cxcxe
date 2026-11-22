package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.ChatType
import com.example.data.model.DirectoryUser
import com.example.data.model.UiState
import com.example.data.model.UsernameLookupState
import com.example.data.model.UsernamePolicy
import com.example.data.model.UsernameValidationResult
import com.example.ui.components.AuroraGlassBackground
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GlassIconContainer
import com.example.ui.components.GlassSkeletonList
import com.example.ui.components.TopBarOverflowAction
import com.example.ui.components.WesalActionIconButton
import com.example.ui.components.WesalAvatar
import com.example.ui.components.WesalSectionTopBar
import com.example.ui.theme.LocalWesalColors
import com.example.ui.viewmodel.HomeViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ContactsScreen(
    viewModel: HomeViewModel,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenContactInfo: (String) -> Unit,
    onOpenNewGroup: () -> Unit = {},
    onOpenChannels: () -> Unit = {},
    onOpenQrIdentity: () -> Unit = {},
    onOpenQrScanner: () -> Unit = {},
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val glass = LocalWesalColors.current
    val appName = stringResource(id = R.string.app_name)

    val directoryState by viewModel.directoryUsers.collectAsStateWithLifecycle()
    val directoryMap by viewModel.directoryMap.collectAsStateWithLifecycle()
    val allChats by viewModel.allChats.collectAsStateWithLifecycle()
    val profile by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val savedContacts by viewModel.savedContacts.collectAsStateWithLifecycle()
    val recentDiscovered by viewModel.recentDiscoveredUsers.collectAsStateWithLifecycle()
    val usernameLookupState by viewModel.usernameLookupState.collectAsStateWithLifecycle()

    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var exactUsernameQuery by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(exactUsernameQuery) {
        val cleaned = UsernamePolicy.normalizeInput(exactUsernameQuery)
        if (cleaned.isEmpty()) {
            if (!searchExpanded || !UsernamePolicy.looksLikeUsernameQuery(searchQuery)) {
                viewModel.clearUsernameLookup()
            }
            return@LaunchedEffect
        }
        if (UsernamePolicy.validate(cleaned) is UsernameValidationResult.Valid) {
            delay(350L)
            viewModel.lookupUserByUsername(cleaned)
        }
    }

    LaunchedEffect(searchExpanded, searchQuery) {
        if (exactUsernameQuery.isNotBlank()) return@LaunchedEffect
        val q = searchQuery.trim()
        if (!searchExpanded || q.isEmpty() || !UsernamePolicy.looksLikeUsernameQuery(q)) {
            viewModel.clearUsernameLookup()
        } else {
            delay(350L)
            viewModel.lookupUserByUsername(q)
        }
    }

    BackHandler(onBack = {
        if (searchExpanded) {
            searchQuery = ""
            searchExpanded = false
        } else {
            onBack()
        }
    })

    val blockedIds = profile?.blockedUserIds?.toSet() ?: emptySet()
    val savedIds = profile?.savedContactIds?.toSet() ?: emptySet()

    val recentConversationPeers = remember(allChats, directoryMap, blockedIds) {
        allChats
            .asSequence()
            .filter { it.resolvedType() == ChatType.DIRECT }
            .mapNotNull { chat ->
                val peerId = chat.peerId(viewModel.currentUserId) ?: return@mapNotNull null
                if (peerId in blockedIds) return@mapNotNull null
                directoryMap[peerId] ?: DirectoryUser(
                    uid = peerId,
                    displayName = chat.participantNames[peerId]?.takeIf { it.isNotBlank() } ?: "مستخدم وصال",
                )
            }
            .distinctBy { it.uid }
            .take(10)
            .toList()
    }

    fun shareMyUsername(username: String) {
        val shareText = "ابحث عني في $appName: @$username"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة معرّفك على $appName"))
    }

    AuroraGlassBackground {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())
                    .navigationBarsPadding(),
            ) {
                WesalSectionTopBar(
                    title = "الأشخاص وجهات الاتصال",
                    onBack = onBack,
                    searchEnabled = true,
                    isSearchExpanded = searchExpanded,
                    onSearchExpandedChange = { searchExpanded = it },
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    searchPlaceholder = "تصفية بالاسم أو @المعرّف…",
                    searchTestTag = "contacts_search_input",
                    actions = {
                        WesalActionIconButton(
                            icon = Icons.Rounded.QrCodeScanner,
                            contentDescription = "مسح رمز QR",
                            onClick = onOpenQrScanner,
                            modifier = Modifier.testTag("contacts_qr_scanner_button"),
                        )
                        WesalActionIconButton(
                            icon = Icons.Rounded.GroupAdd,
                            contentDescription = "مجموعة جديدة",
                            onClick = onOpenNewGroup,
                            modifier = Modifier.testTag("contacts_new_group_button"),
                        )
                    },
                    overflowActions = listOf(
                        TopBarOverflowAction("بطاقتي QR", Icons.Rounded.QrCode2, onClick = onOpenQrIdentity),
                        TopBarOverflowAction("مسح رمز QR", Icons.Rounded.QrCodeScanner, onClick = onOpenQrScanner),
                        TopBarOverflowAction("مجموعة جديدة", Icons.Rounded.GroupAdd, onClick = onOpenNewGroup),
                        TopBarOverflowAction("استكشاف القنوات", Icons.Rounded.Campaign, onClick = onOpenChannels),
                        TopBarOverflowAction("الرسائل المحفوظة", Icons.Rounded.Bookmark) {
                            viewModel.openSavedMessages(onOpenChat)
                        },
                    ),
                )

                val q = searchQuery.trim().removePrefix("@").trim()
                val filterUser: (DirectoryUser) -> Boolean = { user ->
                    user.uid !in blockedIds && (
                        q.isEmpty() ||
                            user.displayName.contains(q, ignoreCase = true) ||
                            user.searchName.contains(q, ignoreCase = true) ||
                            (user.username?.contains(q, ignoreCase = true) == true) ||
                            (user.normalizedUsername?.contains(q, ignoreCase = true) == true) ||
                            (user.searchUsername?.contains(q, ignoreCase = true) == true) ||
                            user.about.contains(q, ignoreCase = true)
                        )
                }

                val discoverableUsers = ((directoryState as? UiState.Success)?.data ?: emptyList())
                    .filter(filterUser)
                val filteredSaved = savedContacts.filter(filterUser)
                val filteredRecentChats = recentConversationPeers.filter(filterUser)
                val filteredDiscovered = recentDiscovered.filter(filterUser)

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 1. My Username Card + Native Share
                    val myUsername = profile?.username?.takeIf { it.isNotBlank() }
                    if (myUsername != null) {
                        item(key = "my_username_share_card") {
                            FrostedGlassSurface(
                                shape = RoundedCornerShape(24.dp),
                                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.11f),
                                elevation = 4.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("share_my_username_card"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    GlassIconContainer(
                                        icon = Icons.Rounded.AlternateEmail,
                                        containerSize = 46.dp,
                                        iconSize = 23.dp,
                                        shape = CircleShape,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "معرّفك الخاص",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = "@$myUsername",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    IconButton(
                                        onClick = onOpenQrIdentity,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .testTag("contacts_my_qr_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.QrCode2,
                                            contentDescription = "عرض رمز QR",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString("@$myUsername"))
                                            scope.launch {
                                                snackbarHostState.showSnackbar("تم نسخ @$myUsername")
                                            }
                                        },
                                        modifier = Modifier
                                            .size(44.dp)
                                            .testTag("copy_my_username_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "نسخ المعرّف",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = { shareMyUsername(myUsername) },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.testTag("share_my_username_button"),
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("مشاركة")
                                    }
                                }
                            }
                        }
                    }

                    // 2. Find People by Exact @username Card
                    item(key = "find_by_username_card") {
                        FrostedGlassSurface(
                            shape = RoundedCornerShape(24.dp),
                            containerColor = glass.glassHigh,
                            elevation = 6.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = "البحث عن أشخاص عبر @username",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    text = "أدخل معرّف أي مستخدم (مثل @ahmed_iraq) للتواصل معه مباشرة دون الحاجة لرقم هاتف.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        OutlinedTextField(
                                            value = exactUsernameQuery,
                                            onValueChange = { raw ->
                                                exactUsernameQuery = raw
                                                    .removePrefix("@")
                                                    .replace(" ", "")
                                                    .take(UsernamePolicy.MAX_LENGTH)
                                            },
                                            placeholder = { Text("ahmed_iraq") },
                                            prefix = {
                                                Text(
                                                    text = "@",
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            },
                                            trailingIcon = {
                                                if (exactUsernameQuery.isNotEmpty()) {
                                                    IconButton(
                                                        onClick = {
                                                            exactUsernameQuery = ""
                                                            viewModel.clearUsernameLookup()
                                                        },
                                                    ) {
                                                        Icon(Icons.Rounded.Close, contentDescription = "مسح")
                                                    }
                                                }
                                            },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Ascii,
                                                imeAction = ImeAction.Search,
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onSearch = {
                                                    viewModel.lookupUserByUsername(exactUsernameQuery, forceRetry = true)
                                                }
                                            ),
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("find_username_input"),
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            viewModel.lookupUserByUsername(exactUsernameQuery, forceRetry = true)
                                        },
                                        enabled = exactUsernameQuery.isNotBlank(),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .height(54.dp)
                                            .testTag("find_username_submit_button"),
                                    ) {
                                        Text("بحث")
                                    }
                                }

                                UsernameLookupResultPanel(
                                    state = usernameLookupState,
                                    currentUserId = viewModel.currentUserId,
                                    savedIds = savedIds,
                                    onOpenProfile = { peer -> onOpenContactInfo(peer.uid) },
                                    onStartChat = { peer -> viewModel.startDirectChat(peer, onOpenChat) },
                                    onToggleSave = { peer -> viewModel.toggleSavedContact(peer.uid) },
                                    onRetry = {
                                        viewModel.lookupUserByUsername(exactUsernameQuery, forceRetry = true)
                                    },
                                )
                            }
                        }
                    }

                    // 3. Saved Contacts
                    if (filteredSaved.isNotEmpty()) {
                        item(key = "header_saved_contacts") {
                            ContactsSectionHeader("جهات الاتصال المحفوظة (${filteredSaved.size})")
                        }
                        items(filteredSaved, key = { "saved_${it.uid}" }) { peer ->
                            ContactPersonRowCard(
                                peer = peer,
                                isSaved = true,
                                onStartChat = { viewModel.startDirectChat(peer, onOpenChat) },
                                onOpenProfile = { onOpenContactInfo(peer.uid) },
                                onToggleSave = { viewModel.toggleSavedContact(peer.uid) },
                            )
                        }
                    }

                    // 4. Recent Conversations
                    if (filteredRecentChats.isNotEmpty()) {
                        item(key = "header_recent_chats") {
                            ContactsSectionHeader("المحادثات الأخيرة (${filteredRecentChats.size})")
                        }
                        items(filteredRecentChats, key = { "recent_chat_${it.uid}" }) { peer ->
                            ContactPersonRowCard(
                                peer = peer,
                                isSaved = peer.uid in savedIds,
                                onStartChat = { viewModel.startDirectChat(peer, onOpenChat) },
                                onOpenProfile = { onOpenContactInfo(peer.uid) },
                                onToggleSave = { viewModel.toggleSavedContact(peer.uid) },
                            )
                        }
                    }

                    // 5. Recently Discovered via @username
                    if (filteredDiscovered.isNotEmpty()) {
                        item(key = "header_recent_discovered") {
                            ContactsSectionHeader("المكتشفون مؤخراً (${filteredDiscovered.size})")
                        }
                        items(filteredDiscovered, key = { "discovered_${it.uid}" }) { peer ->
                            ContactPersonRowCard(
                                peer = peer,
                                isSaved = peer.uid in savedIds,
                                onStartChat = { viewModel.startDirectChat(peer, onOpenChat) },
                                onOpenProfile = { onOpenContactInfo(peer.uid) },
                                onToggleSave = { viewModel.toggleSavedContact(peer.uid) },
                            )
                        }
                    }

                    // 6. All Discoverable Users
                    item(key = "header_discoverable") {
                        ContactsSectionHeader("أشخاص على وصال")
                    }

                    when (val state = directoryState) {
                        is UiState.Loading -> {
                            item(key = "directory_loading") {
                                GlassSkeletonList(count = 4)
                            }
                        }
                        is UiState.Error -> {
                            item(key = "directory_error") {
                                EmptyStatePanel(
                                    icon = Icons.Rounded.Person,
                                    title = "تعذر تحميل قائمة المستخدمين",
                                    subtitle = state.message,
                                    isError = true,
                                )
                            }
                        }
                        is UiState.Success -> {
                            if (discoverableUsers.isEmpty()) {
                                item(key = "directory_empty") {
                                    EmptyStatePanel(
                                        icon = Icons.Rounded.Person,
                                        title = if (q.isEmpty()) "لا يوجد مستخدمون ظاهرون حالياً" else "لا توجد نتائج مطابقة",
                                        subtitle = if (q.isEmpty()) {
                                            "استخدم البحث بـ @username بالأعلى للعثور على أي مستخدم فوراً."
                                        } else {
                                            "جرّب البحث بالمعرّف الدقيق @username في صندوق البحث بالأعلى."
                                        },
                                    )
                                }
                            } else {
                                items(discoverableUsers, key = { "dir_${it.uid}" }) { peer ->
                                    ContactPersonRowCard(
                                        peer = peer,
                                        isSaved = peer.uid in savedIds,
                                        onStartChat = { viewModel.startDirectChat(peer, onOpenChat) },
                                        onOpenProfile = { onOpenContactInfo(peer.uid) },
                                        onToggleSave = { viewModel.toggleSavedContact(peer.uid) },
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

@Composable
private fun ContactsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
    )
}

@Composable
fun UsernameLookupResultPanel(
    state: UsernameLookupState,
    currentUserId: String,
    savedIds: Set<String> = emptySet(),
    onOpenProfile: (DirectoryUser) -> Unit,
    onStartChat: (DirectoryUser) -> Unit,
    onToggleSave: ((DirectoryUser) -> Unit)? = null,
    onRetry: () -> Unit,
) {
    val glass = LocalWesalColors.current
    when (state) {
        is UsernameLookupState.Idle -> Unit
        is UsernameLookupState.Searching -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .testTag("username_lookup_loading"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.2.dp)
                Text(
                    text = "جارٍ البحث عن @${state.normalizedQuery}…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        is UsernameLookupState.InvalidFormat -> {
            Surface(
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.08f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("username_lookup_invalid"),
            ) {
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }
        }
        is UsernameLookupState.NotFound -> {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("username_lookup_not_found"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PersonOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "لم يتم العثور على مستخدم بالمعرّف @${state.normalizedQuery}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        is UsernameLookupState.Error -> {
            Surface(
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.10f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("username_lookup_error"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    TextButton(onClick = onRetry) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("إعادة")
                    }
                }
            }
        }
        is UsernameLookupState.Found -> {
            val peer = state.user
            val isSelf = peer.uid == currentUserId
            val isSaved = peer.uid in savedIds
            FrostedGlassSurface(
                shape = RoundedCornerShape(18.dp),
                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                elevation = 2.dp,
                onClick = { if (!isSelf) onOpenProfile(peer) else onStartChat(peer) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("username_lookup_result_card"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        WesalAvatar(
                            name = peer.displayName,
                            colorIndex = peer.avatarColorIndex.toInt(),
                            size = 50.dp,
                            online = peer.online && peer.showOnlineStatus,
                            photoBase64 = peer.visiblePhotoBase64(),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = peer.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (isSelf) {
                                    Text(
                                        text = "(أنت)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            if (!peer.username.isNullOrBlank()) {
                                Text(
                                    text = "@${peer.username}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = peer.about.ifBlank { "متاح على وصال" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { onStartChat(peer) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("username_lookup_message_button"),
                        ) {
                            Icon(Icons.Rounded.ChatBubble, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isSelf) "الرسائل المحفوظة" else "مراسلة")
                        }
                        if (!isSelf) {
                            OutlinedButton(
                                onClick = { onOpenProfile(peer) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("username_lookup_profile_button"),
                            ) {
                                Icon(Icons.Rounded.PersonOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("الملف الشخصي")
                            }
                            if (onToggleSave != null) {
                                IconButton(
                                    onClick = { onToggleSave(peer) },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("username_lookup_save_button"),
                                ) {
                                    Icon(
                                        imageVector = if (isSaved) Icons.Rounded.PersonRemove else Icons.Rounded.PersonAddAlt1,
                                        contentDescription = if (isSaved) "إزالة من المحفوظة" else "حفظ جهة الاتصال",
                                        tint = if (isSaved) glass.onlinePulse else MaterialTheme.colorScheme.primary,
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

@Composable
private fun ContactPersonRowCard(
    peer: DirectoryUser,
    isSaved: Boolean,
    onStartChat: () -> Unit,
    onOpenProfile: () -> Unit,
    onToggleSave: () -> Unit,
) {
    val glass = LocalWesalColors.current
    FrostedGlassSurface(
        shape = RoundedCornerShape(22.dp),
        containerColor = glass.glassHigh,
        elevation = 3.dp,
        onClick = onStartChat,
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
                    .clickable(onClick = onOpenProfile),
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
                onClick = onToggleSave,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = if (isSaved) Icons.Rounded.PersonRemove else Icons.Rounded.PersonAddAlt1,
                    contentDescription = if (isSaved) "إزالة من المحفوظة" else "إضافة إلى جهات الاتصال",
                    tint = if (isSaved) glass.onlinePulse else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(21.dp),
                )
            }
            IconButton(
                onClick = onOpenProfile,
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
