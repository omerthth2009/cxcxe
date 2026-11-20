package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.media.MediaCompressor
import com.example.data.model.UiState
import com.example.data.repository.AuthRepository
import com.example.ui.components.ChatAuroraWallpaper
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GlassIconContainer
import com.example.ui.components.WesalAvatar
import com.example.ui.components.WesalSectionTopBar
import com.example.ui.theme.LocalWesalColors
import com.example.ui.theme.WallpaperPreset
import com.example.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.launch

@Composable
fun SettingsTabScreen(
    viewModel: SettingsViewModel,
    authRepository: AuthRepository,
    onOpenChat: (String) -> Unit,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp,
    onShowMessage: (String) -> Unit,
    onOpenAccountBackup: () -> Unit = {},
    onOpenPrivacySecurity: () -> Unit = {},
    onOpenStorageData: () -> Unit = {},
    onOpenAboutLanguage: () -> Unit = {},
    onOpenBookmarks: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val glass = LocalWesalColors.current

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val wallpaperPreset by viewModel.wallpaperPreset.collectAsStateWithLifecycle()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val inAppSoundsEnabled by viewModel.inAppSoundsEnabled.collectAsStateWithLifecycle()

    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            onShowMessage(msg)
        }
    }

    val user = (profileState as? UiState.Success)?.data

    Column(modifier = modifier.fillMaxSize()) {
        WesalSectionTopBar(
            title = stringResource(id = R.string.tab_settings),
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = bottomPadding + 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
        // Profile Hero Card
        FrostedGlassSurface(
            shape = RoundedCornerShape(26.dp),
            containerColor = glass.glassHigh,
            elevation = 8.dp,
            onClick = { showEditProfileDialog = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val displayName = user?.displayName ?: "مستخدم وصال"
                WesalAvatar(
                    name = displayName,
                    size = 72.dp,
                    online = true,
                    photoBase64 = user?.photoBase64,
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    if (!user?.username.isNullOrBlank()) {
                        Text(
                            text = "@${user?.username}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = user?.about?.ifBlank { "متاح على وصال" } ?: "متاح على وصال",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!user?.email.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = user?.email.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                IconButton(
                    onClick = { showEditProfileDialog = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("edit_profile_button"),
                ) {
                    GlassIconContainer(
                        icon = Icons.Rounded.Edit,
                        contentDescription = "تعديل الملف الشخصي",
                        containerSize = 42.dp,
                        iconSize = 20.dp,
                    )
                }
            }
        }

        // Saved Messages, Bookmarks & Notifications Shortcuts
        SettingsNavCard(
            icon = Icons.Rounded.Bookmark,
            title = "الرسائل المحفوظة",
            subtitle = "ملاحظاتك وصورك وملفاتك الشخصية",
            onClick = { viewModel.openSavedMessages(onOpenChat) },
        )

        FrostedGlassSurface(
            shape = RoundedCornerShape(24.dp),
            containerColor = glass.glassHigh,
            elevation = 5.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                SettingsListRow(
                    icon = Icons.Rounded.Star,
                    title = "الرسائل المميزة بنجمة",
                    subtitle = "وصول سريع إلى رسائلك المفضلة عبر جميع المحادثات",
                    tint = Color(0xFFF59E0B),
                    onClick = onOpenBookmarks,
                )
                HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f), modifier = Modifier.padding(horizontal = 16.dp))
                SettingsListRow(
                    icon = Icons.Rounded.Notifications,
                    title = "مركز الإشعارات",
                    subtitle = "تنبيهات الرسائل والمكالمات الفائتة والقصص الجديدة",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onOpenNotifications,
                )
            }
        }

        // Telegram-style Categorized Settings Navigation Card
        FrostedGlassSurface(
            shape = RoundedCornerShape(24.dp),
            containerColor = glass.glassHigh,
            elevation = 5.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                SettingsListRow(
                    icon = Icons.Rounded.CloudUpload,
                    title = "الحساب والنسخ الاحتياطي",
                    subtitle = "مزامنة Google والنسخ الاحتياطي عبر Firestore",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onOpenAccountBackup,
                )
                HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f), modifier = Modifier.padding(horizontal = 16.dp))
                SettingsListRow(
                    icon = Icons.Rounded.Security,
                    title = "الخصوصية والأمان والجلسات",
                    subtitle = "آخر ظهور، مؤشرات القراءة، الحظر، والأجهزة المتصلة",
                    tint = MaterialTheme.colorScheme.secondary,
                    onClick = onOpenPrivacySecurity,
                )
                HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f), modifier = Modifier.padding(horizontal = 16.dp))
                SettingsListRow(
                    icon = Icons.Rounded.Storage,
                    title = "التخزين والبيانات",
                    subtitle = "إدارة ذاكرة التخزين المؤقت وضغط الوسائط",
                    tint = MaterialTheme.colorScheme.tertiary,
                    onClick = onOpenStorageData,
                )
                HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f), modifier = Modifier.padding(horizontal = 16.dp))
                SettingsListRow(
                    icon = Icons.Rounded.Info,
                    title = "حول التطبيق واللغة",
                    subtitle = "وصال الإصدار 2.0 • العربية (RTL)",
                    tint = glass.sentBubbleEnd,
                    onClick = onOpenAboutLanguage,
                )
            }
        }

        // Notifications Preferences Card (DataStore persisted)
        FrostedGlassSurface(
            shape = RoundedCornerShape(24.dp),
            containerColor = glass.glassHigh,
            elevation = 5.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlassIconContainer(
                        icon = Icons.Rounded.NotificationsActive,
                        containerSize = 42.dp,
                        iconSize = 22.dp,
                    )
                    Text(
                        text = "الإشعارات والتنبيهات",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تفعيل الإشعارات",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "إشعارات الرسائل والمكالمات الواردة",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = notificationsEnabled,
                        onCheckedChange = viewModel::setNotificationsEnabled,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "أصوات التطبيق",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "نغمة إرسال واستلام الرسائل داخل المحادثات",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = inAppSoundsEnabled,
                        onCheckedChange = viewModel::setInAppSoundsEnabled,
                    )
                }
            }
        }

        // Chat Wallpaper Presets with Live Glass Chat Preview
        FrostedGlassSurface(
            shape = RoundedCornerShape(24.dp),
            containerColor = glass.glassHigh,
            elevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlassIconContainer(
                        icon = Icons.Rounded.Palette,
                        containerSize = 42.dp,
                        iconSize = 22.dp,
                    )
                    Text(
                        text = "خلفية الدردشة الزجاجية",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(108.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, glass.glassBorderSubtle, RoundedCornerShape(20.dp)),
                ) {
                    ChatAuroraWallpaper(preset = wallpaperPreset)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Start)
                                .clip(RoundedCornerShape(16.dp, 16.dp, 16.dp, 6.dp))
                                .background(glass.receivedBubble)
                                .border(1.dp, glass.glassBorderHighlight, RoundedCornerShape(16.dp, 16.dp, 16.dp, 6.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "أهلاً! التصميم الزجاجي هادئ ومريح ✨",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.End)
                                .clip(RoundedCornerShape(16.dp, 16.dp, 6.dp, 16.dp))
                                .background(
                                    Brush.linearGradient(listOf(glass.sentBubbleStart, glass.sentBubbleEnd))
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "معاينة فورية للخلفية المختارة",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                            )
                        }
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    items(WallpaperPreset.entries) { preset ->
                        val selected = wallpaperPreset == preset
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { viewModel.setWallpaperPreset(preset) }
                                .padding(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(
                                        Brush.linearGradient(listOf(preset.primaryTint, preset.secondaryTint))
                                    )
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else glass.glassBorderSubtle,
                                        shape = RoundedCornerShape(18.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "محدد",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = preset.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }

        // Sign Out Button
        Button(
            onClick = { showSignOutConfirm = true },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                contentColor = MaterialTheme.colorScheme.error,
            ),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("sign_out_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Logout,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(id = R.string.sign_out),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
        }
    }

    if (showEditProfileDialog) {
        var nameInput by remember(user) { mutableStateOf(user?.displayName ?: "") }
        var usernameInput by remember(user) { mutableStateOf(user?.username.orEmpty()) }
        var aboutInput by remember(user) { mutableStateOf(user?.about ?: "متاح على وصال") }
        var pendingPhotoBase64 by remember(user) { mutableStateOf<String?>(null) }
        var clearPhotoRequested by remember(user) { mutableStateOf(false) }

        val avatarPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
            onResult = { uri ->
                if (uri != null) {
                    scope.launch {
                        MediaCompressor.compressAvatarToBase64(context, uri)
                            .onSuccess { b64 ->
                                pendingPhotoBase64 = b64
                                clearPhotoRequested = false
                            }
                            .onFailure { err ->
                                onShowMessage(err.localizedMessage ?: "تعذر معالجة الصورة")
                            }
                    }
                }
            },
        )

        val previewPhoto = when {
            clearPhotoRequested -> null
            pendingPhotoBase64 != null -> pendingPhotoBase64
            else -> user?.photoBase64
        }

        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            containerColor = glass.glassHigh,
            title = { Text("تعديل الملف الشخصي") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        WesalAvatar(
                            name = nameInput.ifBlank { "وصال" },
                            size = 64.dp,
                            photoBase64 = previewPhoto,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = {
                                    avatarPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            ) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("اختيار صورة شخصية")
                            }
                            if (!previewPhoto.isNullOrBlank()) {
                                TextButton(
                                    onClick = {
                                        pendingPhotoBase64 = null
                                        clearPhotoRequested = true
                                    },
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("إزالة الصورة", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it.take(60) },
                        label = { Text("الاسم الظاهر") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = { usernameInput = it.take(30) },
                        label = { Text("اسم المستخدم (@username)") },
                        prefix = { Text("@") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = aboutInput,
                        onValueChange = { aboutInput = it.take(140) },
                        label = { Text("النبذة / الحالة") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateProfile(
                            displayName = nameInput,
                            about = aboutInput,
                            username = usernameInput,
                            photoBase64 = pendingPhotoBase64,
                            clearPhoto = clearPhotoRequested,
                        ) {
                            showEditProfileDialog = false
                        }
                    },
                    enabled = nameInput.isNotBlank(),
                ) {
                    Text("حفظ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) {
                    Text("إلغاء")
                }
            },
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            containerColor = glass.glassHigh,
            title = { Text("تسجيل الخروج") },
            text = { Text("هل تريد بالتأكيد تسجيل الخروج من حسابك؟ ستبقى محادثاتك محفوظة عند تسجيل الدخول مجدداً.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirm = false
                        scope.launch {
                            authRepository.signOut(credentialManager)
                        }
                    },
                ) {
                    Text("خروج", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text("إلغاء")
                }
            },
        )
    }
    }
}

@Composable
private fun SettingsNavCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    FrostedGlassSurface(
        shape = RoundedCornerShape(24.dp),
        containerColor = LocalWesalColors.current.glassHigh,
        elevation = 4.dp,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        SettingsListRow(
            icon = icon,
            title = title,
            subtitle = subtitle,
            tint = MaterialTheme.colorScheme.primary,
            onClick = null,
        )
    }
}

@Composable
private fun SettingsListRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassIconContainer(
            icon = icon,
            tint = tint,
            containerSize = 44.dp,
            iconSize = 22.dp,
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
    }
}
