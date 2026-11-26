package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.media.ApkShareHelper
import com.example.data.media.MediaCompressor
import com.example.data.model.AvatarFramePreset
import com.example.data.model.EmailPolicy
import com.example.data.model.NotificationTonePreset
import com.example.data.model.PresenceStatus
import com.example.data.model.ProfileBadgePreset
import com.example.data.model.ProfileThemePreset
import com.example.data.model.UiState
import com.example.data.model.UsernameAvailability
import com.example.data.model.UsernamePolicy
import com.example.data.model.UsernameValidationResult
import com.example.data.repository.AuthRepository
import com.example.ui.auth.UsernameAvailabilityFeedback
import com.example.ui.components.AppearanceSettingsCard
import com.example.ui.components.AvatarFramePreviewCircle
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.FullscreenAvatarViewerDialog
import com.example.ui.components.GlassIconContainer
import com.example.ui.components.WesalAvatar
import com.example.ui.components.WesalProfileBadgeIcon
import com.example.ui.components.WesalSectionTopBar
import com.example.ui.theme.LocalWesalColors
import com.example.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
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
    onOpenQrIdentity: () -> Unit = {},
    onOpenQrScanner: () -> Unit = {},
    onOpenUserProfile: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val appName = stringResource(id = R.string.app_name)
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val glass = LocalWesalColors.current

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val usernameAvailability by viewModel.usernameAvailability.collectAsStateWithLifecycle()
    val wallpaperPreset by viewModel.wallpaperPreset.collectAsStateWithLifecycle()
    val accentPalette by viewModel.accentPalette.collectAsStateWithLifecycle()
    val bubbleStyle by viewModel.bubbleStyle.collectAsStateWithLifecycle()
    val fontScale by viewModel.fontScale.collectAsStateWithLifecycle()
    val aiFeaturesOptIn by viewModel.aiFeaturesOptIn.collectAsStateWithLifecycle()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val inAppSoundsEnabled by viewModel.inAppSoundsEnabled.collectAsStateWithLifecycle()
    val notificationTone by viewModel.notificationTone.collectAsStateWithLifecycle()

    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showAdvancedProfileDialog by remember { mutableStateOf(false) }
    var showFullscreenOwnAvatar by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var isSharingApk by remember { mutableStateOf(false) }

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
        // Centered Editorial Profile Hero Card with zero dead offset space, badge & frame
        FrostedGlassSurface(
            shape = RoundedCornerShape(26.dp),
            containerColor = glass.glassHigh,
            elevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            val heroTheme = remember(user?.profileTheme) { ProfileThemePreset.fromRaw(user?.profileTheme) }
            val heroBadge = remember(user?.profileBadge) { ProfileBadgePreset.fromRaw(user?.profileBadge) }
            val heroFrame = remember(user?.avatarFrame) { AvatarFramePreset.fromRaw(user?.avatarFrame) }
            val heroCoverBmp = remember(user?.profileCoverBase64) {
                MediaCompressor.decodeBase64ToBitmap(user?.profileCoverBase64)
            }
            val bannerHeight = if (heroCoverBmp != null) 118.dp else 94.dp
            val avatarSize = 86.dp

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(bannerHeight)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(heroTheme.startColorLong).copy(alpha = 0.88f),
                                        Color(heroTheme.endColorLong).copy(alpha = 0.72f),
                                    )
                                )
                            ),
                    ) {
                        if (heroCoverBmp != null) {
                            Image(
                                bitmap = heroCoverBmp.asImageBitmap(),
                                contentDescription = "غلاف الملف الشخصي",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Transparent,
                                            glass.glassHigh.copy(alpha = 0.52f),
                                        )
                                    )
                                ),
                        )
                        if (user != null) {
                            val pres = user.resolvedPresenceStatus()
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = glass.canvasBase.copy(alpha = 0.84f),
                                border = BorderStroke(0.8.dp, glass.glassBorderHighlight),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Text(
                                    text = buildString {
                                        append("${pres.badgeEmoji} ${pres.labelAr}")
                                        if (user.customStatusText.isNotBlank()) {
                                            append(" • ${user.customStatusText}")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = bannerHeight - (avatarSize / 2))
                            .border(3.dp, glass.glassHigh, CircleShape)
                            .clip(CircleShape)
                            .clickable { showFullscreenOwnAvatar = true },
                    ) {
                        val displayName = user?.displayName ?: "مستخدم وصال"
                        WesalAvatar(
                            name = displayName,
                            size = avatarSize,
                            online = true,
                            photoBase64 = user?.photoBase64,
                            photoUrl = user?.photoUrl,
                            framePreset = heroFrame,
                            frameGapColor = glass.glassHigh,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val displayName = user?.displayName ?: "مستخدم وصال"
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        WesalProfileBadgeIcon(
                            badge = heroBadge,
                            size = 21.dp,
                            badgeTestTag = "settings_hero_profile_badge",
                            onClick = { showAdvancedProfileDialog = true },
                        )
                    }
                    if (!user?.username.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(5.dp))
                        val handle = "@${user?.username}"
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.58f),
                            border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                            onClick = {
                                clipboard.setText(AnnotatedString(handle))
                                onShowMessage("تم نسخ المعرّف $handle")
                            },
                        ) {
                            Text(
                                text = handle,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = glass.surfaceTierInner,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = user?.about?.ifBlank { "متاح على وصال" } ?: "متاح على وصال",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                            if (!user?.email.isNullOrBlank()) {
                                Text(
                                    text = user?.email.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val myUsername = user?.username?.takeIf { it.isNotBlank() }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.68f),
                            onClick = {
                                viewModel.resetUsernameAvailability()
                                showEditProfileDialog = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("edit_profile_button"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "تعديل الملف الشخصي",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "تعديل الملف",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.68f),
                            onClick = { showAdvancedProfileDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("customize_profile_appearance_button"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "تخصيص الشارة والإطار",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "الإطار والشارة",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }

                        if (myUsername != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = glass.surfaceTierInner,
                                onClick = onOpenQrIdentity,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("settings_qr_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.QrCode2,
                                        contentDescription = "بطاقة QR الخاصة بي",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = glass.surfaceTierInner,
                                onClick = {
                                    val shareText = "ابحث عني في $appName: @$myUsername"
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    val chooser = Intent.createChooser(intent, "مشاركة معرّفك على $appName").apply {
                                        if (context !is android.app.Activity) {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    }
                                    runCatching { context.startActivity(chooser) }
                                        .onFailure { onShowMessage("لا يوجد تطبيق متاح للمشاركة") }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("settings_share_username_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = "مشاركة اسم المستخدم",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Custom Social Presence Card
        if (user != null) {
            var selectedPresence by remember(user.presenceStatus) { mutableStateOf(user.resolvedPresenceStatus()) }
            var customStatusInput by remember(user.customStatusText) { mutableStateOf(user.customStatusText) }
            FrostedGlassSurface(
                shape = RoundedCornerShape(24.dp),
                containerColor = glass.glassHigh,
                elevation = 5.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlassIconContainer(
                            icon = Icons.Rounded.Mood,
                            tint = MaterialTheme.colorScheme.primary,
                            containerSize = 40.dp,
                            iconSize = 21.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "الحالة الاجتماعية المخصصة",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${selectedPresence.badgeEmoji} ${selectedPresence.labelAr}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PresenceStatus.entries.forEach { st ->
                            val sel = selectedPresence == st
                            FilterChip(
                                selected = sel,
                                onClick = { selectedPresence = st },
                                label = {
                                    Text(
                                        text = "${st.badgeEmoji} ${st.labelAr}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                modifier = Modifier.testTag("presence_chip_${st.name}"),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = customStatusInput,
                            onValueChange = { customStatusInput = it.take(60) },
                            label = { Text("رسالة حالة قصيرة (حتى 60 حرفاً)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_status_input"),
                        )
                        Button(
                            onClick = {
                                viewModel.updatePresenceStatus(selectedPresence, customStatusInput)
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("save_presence_button"),
                        ) {
                            Text("تحديث")
                        }
                    }
                }
            }
        }

        SettingsSectionHeading("الهوية والمحتوى السريع")

        SettingsNavCard(
            icon = Icons.Rounded.AccountCircle,
            title = "الملف الشخصي",
            subtitle = "عرض وتحديث الصورة الشخصية والاسم والحالة عبر Firebase",
            onClick = onOpenUserProfile,
            modifier = Modifier.testTag("open_user_profile_screen_card"),
        )

        // Advanced Social Profile Appearance Shortcut
        SettingsNavCard(
            icon = Icons.Rounded.AutoAwesome,
            title = "تخصيص المظهر والشارة والإطار",
            subtitle = "شارة تلجرام بجانب الاسم، إطار الصورة، غلاف الملف، الثيم، والروابط",
            onClick = { showAdvancedProfileDialog = true },
        )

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
            elevation = 3.dp,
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
                HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f), modifier = Modifier.padding(horizontal = 16.dp))
                SettingsListRow(
                    icon = Icons.Rounded.QrCode2,
                    title = "بطاقة QR السريعة",
                    subtitle = "مشاركة رمزك الشخصي أو إضافة الأصدقاء بالكاميرا",
                    tint = MaterialTheme.colorScheme.secondary,
                    onClick = onOpenQrIdentity,
                )
                HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f), modifier = Modifier.padding(horizontal = 16.dp))
                SettingsListRow(
                    icon = Icons.Rounded.QrCodeScanner,
                    title = "مسح رمز QR لمستخدم",
                    subtitle = "افتح الكاميرا أو اختر صورة رمز للتواصل المباشر",
                    tint = MaterialTheme.colorScheme.tertiary,
                    onClick = onOpenQrScanner,
                )
            }
        }

        SettingsSectionHeading("الحساب والأمان والبيانات")

        // Telegram-style Categorized Settings Navigation Card
        FrostedGlassSurface(
            shape = RoundedCornerShape(24.dp),
            containerColor = glass.glassHigh,
            elevation = 3.dp,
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
                HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f), modifier = Modifier.padding(horizontal = 16.dp))
                SettingsListRow(
                    icon = Icons.Rounded.Share,
                    title = stringResource(id = R.string.share_app_apk_title),
                    subtitle = stringResource(id = R.string.share_app_apk_subtitle),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("settings_share_apk_row"),
                    onClick = {
                        if (!isSharingApk) {
                            isSharingApk = true
                            scope.launch {
                                ApkShareHelper.shareAppApk(context)
                                    .onFailure { err ->
                                        onShowMessage(err.localizedMessage ?: context.getString(R.string.share_app_apk_failed))
                                    }
                                isSharingApk = false
                            }
                        }
                    },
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

                HorizontalDivider(color = glass.glassBorderSubtle.copy(alpha = 0.25f))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "نغمة التنبيهات (معاينة فورية)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    NotificationTonePreset.entries.forEach { preset ->
                        val selected = notificationTone == preset
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.setNotificationTone(preset, context) },
                            label = {
                                Text(
                                    text = preset.labelAr,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            modifier = Modifier.testTag("tone_chip_${preset.name}"),
                        )
                    }
                }
            }
        }

        // Optional Gemini AI Tools Card (Strict Opt-In, disabled by default)
        FrostedGlassSurface(
            shape = RoundedCornerShape(24.dp),
            containerColor = glass.glassHigh,
            elevation = 5.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        GlassIconContainer(
                            icon = Icons.Rounded.AutoAwesome,
                            tint = MaterialTheme.colorScheme.secondary,
                            containerSize = 42.dp,
                            iconSize = 22.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "الأدوات الذكية الاختيارية (AI)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "ترجمة الرسائل وتلخيص المحادثات واقتراح ردود سريعة عند طلبك فقط",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = aiFeaturesOptIn,
                        onCheckedChange = viewModel::setAiFeaturesOptIn,
                        modifier = Modifier.testTag("settings_ai_opt_in_switch"),
                    )
                }
            }
        }

        AppearanceSettingsCard(
            wallpaperPreset = wallpaperPreset,
            accentPalette = accentPalette,
            bubbleStyle = bubbleStyle,
            fontScale = fontScale,
            onSelectWallpaper = viewModel::setWallpaperPreset,
            onSelectAccent = viewModel::setAccentPalette,
            onSelectBubbleStyle = viewModel::setBubbleStyle,
            onFontScaleChange = viewModel::setFontScale,
        )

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
        var nameInput by remember(user?.uid) { mutableStateOf(user?.displayName ?: "") }
        var usernameInput by remember(user?.uid) { mutableStateOf(user?.username.orEmpty()) }
        var emailInput by remember(user?.uid) { mutableStateOf(user?.email.orEmpty()) }
        var aboutInput by remember(user?.uid) { mutableStateOf(user?.about ?: "متاح على وصال") }
        var pendingPhotoBase64 by remember(user?.uid) { mutableStateOf<String?>(null) }
        var clearPhotoRequested by remember(user?.uid) { mutableStateOf(false) }
        var isSaving by remember { mutableStateOf(false) }
        var saveError by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(showEditProfileDialog) {
            viewModel.onUsernameDraftChanged(usernameInput)
        }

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

        val normalizedDraft = UsernamePolicy.normalizeKey(usernameInput)
        val currentNormalized = user?.normalizedUsername?.takeIf { it.isNotBlank() }
            ?: user?.username?.lowercase().orEmpty()
        val isLocalValid = UsernamePolicy.validate(usernameInput) is UsernameValidationResult.Valid
        val isUsernameReady = isLocalValid && (
            usernameAvailability is UsernameAvailability.Available ||
                usernameAvailability is UsernameAvailability.OwnCurrent ||
                (normalizedDraft.isNotEmpty() && normalizedDraft == currentNormalized)
            )
        val emailTrimmed = emailInput.trim()
        val emailValidationError = if (emailTrimmed.isNotEmpty()) EmailPolicy.validate(emailTrimmed) else null
        val canSave = nameInput.trim().isNotEmpty() && isUsernameReady && emailValidationError == null && !isSaving

        AlertDialog(
            onDismissRequest = {
                if (!isSaving) {
                    viewModel.resetUsernameAvailability()
                    showEditProfileDialog = false
                }
            },
            containerColor = glass.glassHigh,
            title = { Text("تعديل الملف الشخصي") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        WesalAvatar(
                            name = nameInput.ifBlank { "وصال" },
                            size = 64.dp,
                            photoBase64 = previewPhoto,
                            photoUrl = if (!clearPhotoRequested && pendingPhotoBase64 == null) user?.photoUrl else null,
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_name_input"),
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = usernameInput,
                            onValueChange = { raw ->
                                val cleaned = raw
                                    .removePrefix("@")
                                    .replace(" ", "")
                                    .take(UsernamePolicy.MAX_LENGTH)
                                usernameInput = cleaned
                                saveError = null
                                viewModel.onUsernameDraftChanged(cleaned)
                            },
                            label = { Text("اسم المستخدم (@username)") },
                            prefix = { Text("@") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Ascii,
                                imeAction = ImeAction.Next,
                            ),
                            isError = usernameAvailability is UsernameAvailability.Invalid ||
                                usernameAvailability is UsernameAvailability.Taken ||
                                usernameAvailability is UsernameAvailability.Error,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_profile_username_input"),
                        )
                    }
                    UsernameAvailabilityFeedback(
                        availability = usernameAvailability,
                        onRetry = { viewModel.onUsernameDraftChanged(usernameInput, forceRetry = true) },
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = emailInput,
                            onValueChange = { raw ->
                                emailInput = raw.replace(" ", "").take(EmailPolicy.MAX_LENGTH)
                                saveError = null
                            },
                            label = { Text("البريد الإلكتروني") },
                            placeholder = { Text("name@example.com") },
                            singleLine = true,
                            isError = emailValidationError != null,
                            supportingText = emailValidationError?.let { errText ->
                                { Text(errText, color = MaterialTheme.colorScheme.error) }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_profile_email_input"),
                        )
                    }
                    OutlinedTextField(
                        value = aboutInput,
                        onValueChange = { aboutInput = it.take(140) },
                        label = { Text("النبذة / الحالة") },
                        maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_about_input"),
                    )
                    if (!saveError.isNullOrBlank()) {
                        Text(
                            text = saveError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        isSaving = true
                        saveError = null
                        viewModel.updateProfile(
                            displayName = nameInput,
                            about = aboutInput,
                            username = usernameInput,
                            email = emailTrimmed.takeIf { it.isNotEmpty() },
                            photoBase64 = pendingPhotoBase64,
                            clearPhoto = clearPhotoRequested,
                            onError = { msg ->
                                saveError = msg
                                isSaving = false
                            },
                            onSaved = {
                                isSaving = false
                                viewModel.resetUsernameAvailability()
                                showEditProfileDialog = false
                            },
                        )
                    },
                    enabled = canSave,
                    modifier = Modifier.testTag("edit_profile_save_button"),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text("حفظ")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        if (!isSaving) {
                            viewModel.resetUsernameAvailability()
                            showEditProfileDialog = false
                        }
                    },
                    enabled = !isSaving,
                ) {
                    Text("إلغاء")
                }
            },
        )
    }

    if (showAdvancedProfileDialog && user != null) {
        var selectedTheme by remember(user.profileTheme) {
            mutableStateOf(ProfileThemePreset.fromRaw(user.profileTheme))
        }
        var selectedBadge by remember(user.profileBadge) {
            mutableStateOf(ProfileBadgePreset.fromRaw(user.profileBadge))
        }
        var selectedFrame by remember(user.avatarFrame) {
            mutableStateOf(AvatarFramePreset.fromRaw(user.avatarFrame))
        }
        var pendingCover by remember(user.uid) { mutableStateOf<String?>(null) }
        var clearCoverRequested by remember(user.uid) { mutableStateOf(false) }
        var link1 by remember(user.profileLinks) { mutableStateOf(user.profileLinks.getOrElse(0) { "" }) }
        var link2 by remember(user.profileLinks) { mutableStateOf(user.profileLinks.getOrElse(1) { "" }) }
        var link3 by remember(user.profileLinks) { mutableStateOf(user.profileLinks.getOrElse(2) { "" }) }
        var isSavingAdv by remember { mutableStateOf(false) }

        val coverPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
            onResult = { uri ->
                if (uri != null) {
                    scope.launch {
                        MediaCompressor.compressCoverToBase64(context, uri)
                            .onSuccess { b64 ->
                                pendingCover = b64
                                clearCoverRequested = false
                            }
                            .onFailure { err ->
                                onShowMessage(err.localizedMessage ?: "تعذر معالجة صورة الغلاف")
                            }
                    }
                }
            },
        )

        val previewCover = when {
            clearCoverRequested -> null
            pendingCover != null -> pendingCover
            else -> user.profileCoverBase64?.takeIf { it.isNotBlank() }
        }
        val previewBmp = remember(previewCover) { MediaCompressor.decodeBase64ToBitmap(previewCover) }

        AlertDialog(
            onDismissRequest = { if (!isSavingAdv) showAdvancedProfileDialog = false },
            containerColor = glass.glassHigh,
            title = { Text("تخصيص الشارة والإطار والملف") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Live Hero Preview Card (Cover + Framed Avatar + Name + Telegram Badge)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = glass.surfaceTierInner,
                        border = BorderStroke(0.8.dp, glass.glassBorderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(74.dp)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    Color(selectedTheme.startColorLong),
                                                    Color(selectedTheme.endColorLong),
                                                )
                                            )
                                        ),
                                ) {
                                    if (previewBmp != null) {
                                        Image(
                                            bitmap = previewBmp.asImageBitmap(),
                                            contentDescription = "معاينة الغلاف",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 42.dp)
                                        .border(2.5.dp, glass.surfaceTierInner, CircleShape)
                                        .clip(CircleShape),
                                ) {
                                    WesalAvatar(
                                        name = user.displayName.ifBlank { "وصال" },
                                        size = 62.dp,
                                        photoBase64 = user.photoBase64,
                                        photoUrl = user.photoUrl,
                                        framePreset = selectedFrame,
                                        frameGapColor = glass.surfaceTierInner,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 12.dp),
                            ) {
                                Text(
                                    text = user.displayName.ifBlank { "مستخدم وصال" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                WesalProfileBadgeIcon(badge = selectedBadge, size = 18.dp)
                            }
                            Text(
                                text = "${selectedBadge.labelAr} • ${selectedFrame.labelAr}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 10.dp),
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                coverPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("اختيار صورة غلاف")
                        }
                        if (!previewCover.isNullOrBlank()) {
                            TextButton(
                                onClick = {
                                    pendingCover = null
                                    clearCoverRequested = true
                                },
                            ) {
                                Text("إزالة الغلاف", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    Text("شارة بجانب الاسم (بأسلوب تلجرام)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ProfileBadgePreset.entries.forEach { badge ->
                            val sel = selectedBadge == badge
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (sel) MaterialTheme.colorScheme.primaryContainer else glass.glassLow,
                                border = BorderStroke(
                                    width = if (sel) 1.4.dp else 0.7.dp,
                                    color = if (sel) MaterialTheme.colorScheme.primary else glass.glassBorderSubtle.copy(alpha = 0.45f),
                                ),
                                onClick = { selectedBadge = badge },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .testTag("badge_preset_${badge.name}"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                ) {
                                    if (badge != ProfileBadgePreset.NONE) {
                                        WesalProfileBadgeIcon(badge = badge, size = 18.dp)
                                    }
                                    Text(
                                        text = badge.labelAr,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (sel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }

                    Text("إطار الصورة الشخصية", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AvatarFramePreset.entries.forEach { frame ->
                            val sel = selectedFrame == frame
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (sel) MaterialTheme.colorScheme.primaryContainer else glass.glassLow,
                                border = BorderStroke(
                                    width = if (sel) 1.4.dp else 0.7.dp,
                                    color = if (sel) MaterialTheme.colorScheme.primary else glass.glassBorderSubtle.copy(alpha = 0.45f),
                                ),
                                onClick = { selectedFrame = frame },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .testTag("frame_preset_${frame.name}"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                ) {
                                    AvatarFramePreviewCircle(frame = frame, size = 22.dp)
                                    Text(
                                        text = frame.labelAr,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (sel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }

                    Text("ثيم بطاقة الملف الشخصي", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ProfileThemePreset.entries.forEach { preset ->
                            val sel = selectedTheme == preset
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (sel) Color(preset.startColorLong) else glass.glassLow,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { selectedTheme = preset },
                            ) {
                                Text(
                                    text = preset.labelAr,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }

                    Text("روابط ملفك الشخصي (حتى 3 روابط)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = link1,
                                onValueChange = { link1 = it.take(180) },
                                label = { Text("الرابط 1 (https://...)") },
                                leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = link2,
                                onValueChange = { link2 = it.take(180) },
                                label = { Text("الرابط 2") },
                                leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = link3,
                                onValueChange = { link3 = it.take(180) },
                                label = { Text("الرابط 3") },
                                leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSavingAdv,
                    onClick = {
                        isSavingAdv = true
                        viewModel.updateAdvancedProfile(
                            profileTheme = selectedTheme.name,
                            profileCoverBase64 = pendingCover,
                            clearCover = clearCoverRequested,
                            profileLinks = listOf(link1, link2, link3),
                            profileBadge = selectedBadge.name,
                            avatarFrame = selectedFrame.name,
                            onError = { isSavingAdv = false },
                            onSaved = {
                                isSavingAdv = false
                                showAdvancedProfileDialog = false
                            },
                        )
                    },
                    modifier = Modifier.testTag("save_advanced_profile_button"),
                ) {
                    if (isSavingAdv) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Text("حفظ")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSavingAdv,
                    onClick = { showAdvancedProfileDialog = false },
                ) { Text("إلغاء") }
            },
        )
    }

    if (showFullscreenOwnAvatar && user != null) {
        FullscreenAvatarViewerDialog(
            displayName = user.displayName.ifBlank { "مستخدم وصال" },
            username = user.username,
            photoBase64 = user.photoBase64,
            photoUrl = user.photoUrl,
            badge = user.resolvedProfileBadge(),
            frame = user.resolvedAvatarFrame(),
            onDismiss = { showFullscreenOwnAvatar = false },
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
                        viewModel.signOut(credentialManager)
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
private fun SettingsSectionHeading(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun SettingsNavCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FrostedGlassSurface(
        shape = RoundedCornerShape(24.dp),
        containerColor = LocalWesalColors.current.glassHigh,
        elevation = 4.dp,
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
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
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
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
