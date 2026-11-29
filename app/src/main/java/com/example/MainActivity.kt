package com.example

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ai.configureAppCheck
import com.example.data.auth.AuthSessionState
import com.example.data.auth.AuthenticationManager
import com.example.data.firestore.FirestoreProvider
import com.example.data.model.UsernamePolicy
import com.example.data.model.UsernameValidationResult
import com.example.data.notifications.WesalNotificationHelper
import com.example.data.preferences.ThemePreferencesRepository
import com.example.data.repository.AuthRepository
import com.example.data.work.CloudBackupScheduler
import com.example.data.work.MessageOutboxScheduler
import com.example.data.work.ScheduledMessageScheduler
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.UsernameSetupScreen
import com.example.ui.components.AuroraGlassBackground
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.WesalLottieLoadingIndicator
import com.example.ui.components.WesalPrimaryButton
import com.example.ui.components.WesalSecondaryButton
import com.example.ui.screens.GuestAppShell
import com.example.ui.screens.MainAppNavHost
import com.example.ui.theme.AppAccentPalette
import com.example.ui.theme.BubbleStylePreset
import com.example.ui.theme.WallpaperPreset
import com.example.ui.theme.WesalDimens
import com.example.ui.theme.WesalTheme
import com.example.ui.theme.WesalThemeTokens
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class LaunchNotificationTarget(
    val chatId: String = "",
    val messageId: String = "",
    val callId: String = "",
    val qrUsername: String = "",
    val requestNonce: Int = 0,
)

class MainActivity : ComponentActivity() {
    private var launchTargetState by mutableStateOf(LaunchNotificationTarget())
    private var isInPipModeState by mutableStateOf(false)
    private var videoCallPipEligible: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        extractLaunchTarget(intent, nonce = 1)?.let { launchTargetState = it }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            val target = launchTargetState
            WesalRootApp(
                launchChatId = target.chatId,
                launchMessageId = target.messageId,
                launchCallId = target.callId,
                launchQrUsername = target.qrUsername,
                launchRequestNonce = target.requestNonce,
                isInPipMode = isInPipModeState,
                onSetVideoCallPipEligible = { eligible -> videoCallPipEligible = eligible },
                onRequestEnterPip = { enterVideoPipMode() },
                onConsumeLaunchTarget = {
                    launchTargetState = LaunchNotificationTarget(requestNonce = launchTargetState.requestNonce)
                },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractLaunchTarget(intent, nonce = launchTargetState.requestNonce + 1)?.let {
            launchTargetState = it
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (videoCallPipEligible) {
            enterVideoPipMode()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode)
        isInPipModeState = isInPictureInPictureMode
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
    }

    private fun enterVideoPipMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(9, 16))
                    .build()
                enterPictureInPictureMode(params)
            }
        }
    }

    private fun extractLaunchTarget(intent: Intent?, nonce: Int): LaunchNotificationTarget? {
        if (intent == null) return null
        val chatId = intent.getStringExtra(WesalNotificationHelper.EXTRA_CHAT_ID).orEmpty()
        val messageId = intent.getStringExtra(WesalNotificationHelper.EXTRA_MESSAGE_ID).orEmpty()
        val callId = intent.getStringExtra(WesalNotificationHelper.EXTRA_CALL_ID).orEmpty()
        val dataUri = intent.data?.toString().orEmpty()
        val qrUsername = if (dataUri.startsWith("wesal://u/", ignoreCase = true)) {
            UsernamePolicy.normalizeKey(dataUri.substringAfter("wesal://u/").substringBefore("?"))
        } else ""
        if (chatId.isBlank() && callId.isBlank() && qrUsername.isBlank()) return null
        return LaunchNotificationTarget(
            chatId = chatId,
            messageId = messageId,
            callId = callId,
            qrUsername = qrUsername,
            requestNonce = nonce,
        )
    }
}

@Composable
fun WesalRootApp(
    launchChatId: String = "",
    launchMessageId: String = "",
    launchCallId: String = "",
    launchQrUsername: String = "",
    launchRequestNonce: Int = 0,
    isInPipMode: Boolean = false,
    onSetVideoCallPipEligible: (Boolean) -> Unit = {},
    onRequestEnterPip: () -> Unit = {},
    onConsumeLaunchTarget: () -> Unit = {},
) {
    val context = LocalContext.current
    val themePreferencesRepository = remember(context) {
        ThemePreferencesRepository(context.applicationContext)
    }
    val wallpaperPreset by themePreferencesRepository.wallpaperPresetFlow.collectAsStateWithLifecycle(
        initialValue = WallpaperPreset.OBSIDIAN_EMERALD
    )
    val accentPalette by themePreferencesRepository.accentPaletteFlow.collectAsStateWithLifecycle(
        initialValue = AppAccentPalette.SOFT_DARK_GLASS
    )
    val bubbleStyle by themePreferencesRepository.bubbleStyleFlow.collectAsStateWithLifecycle(
        initialValue = BubbleStylePreset.GLASS_PILL
    )
    val fontScale by themePreferencesRepository.fontScaleFlow.collectAsStateWithLifecycle(
        initialValue = 1f
    )

    val activity = context as? ComponentActivity
    var lastAppliedDark by remember { mutableStateOf(true) }
    LaunchedEffect(accentPalette.isDark, activity) {
        if (accentPalette.isDark != lastAppliedDark) {
            lastAppliedDark = accentPalette.isDark
            activity?.window?.let { win ->
                val controller = WindowCompat.getInsetsController(win, win.decorView)
                controller.isAppearanceLightStatusBars = !accentPalette.isDark
                controller.isAppearanceLightNavigationBars = !accentPalette.isDark
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        WesalTheme(
            wallpaperPreset = wallpaperPreset,
            accentPalette = accentPalette,
            bubbleStyle = bubbleStyle,
            fontScale = fontScale,
        ) {
            AppAuthGate(
                themePreferencesRepository = themePreferencesRepository,
                launchChatId = launchChatId,
                launchMessageId = launchMessageId,
                launchCallId = launchCallId,
                launchQrUsername = launchQrUsername,
                launchRequestNonce = launchRequestNonce,
                isInPipMode = isInPipMode,
                onSetVideoCallPipEligible = onSetVideoCallPipEligible,
                onRequestEnterPip = onRequestEnterPip,
                onConsumeLaunchTarget = onConsumeLaunchTarget,
            )
        }
    }
}

@Composable
private fun AppAuthGate(
    themePreferencesRepository: ThemePreferencesRepository,
    launchChatId: String = "",
    launchMessageId: String = "",
    launchCallId: String = "",
    launchQrUsername: String = "",
    launchRequestNonce: Int = 0,
    isInPipMode: Boolean = false,
    onSetVideoCallPipEligible: (Boolean) -> Unit = {},
    onRequestEnterPip: () -> Unit = {},
    onConsumeLaunchTarget: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val authManagerState by produceState<AuthenticationManager?>(initialValue = null, context) {
        value = withContext(Dispatchers.IO) {
            configureAppCheck(context.applicationContext, (context as? Activity)?.intent)
            AuthenticationManager.getInstance(context.applicationContext)
        }
    }
    val authManager = authManagerState
    if (authManager == null) {
        AuroraGlassBackground {
            Box(modifier = Modifier.fillMaxSize())
        }
        return
    }

    val sessionState by authManager.authState.collectAsStateWithLifecycle()

    when (val state = sessionState) {
        AuthSessionState.Initializing -> {
            AuroraGlassBackground {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    WesalLottieLoadingIndicator(size = 84.dp)
                }
            }
        }

        is AuthSessionState.SignedOut -> {
            LaunchedEffect(authManager) {
                withContext(Dispatchers.IO) {
                    authManager.ensurePersistenceIsolatedForUid(null)
                }
            }
            if (state.isGuestMode) {
                GuestAppShell(
                    themePreferencesRepository = themePreferencesRepository,
                    onExitGuest = {
                        scope.launch { authManager.exitGuestMode() }
                    },
                    onGoogleSignInSuccess = {
                        scope.launch { authManager.exitGuestMode() }
                    },
                )
            } else {
                AuthScreen(
                    allowAutoSignIn = !state.autoSignInSuppressed,
                    cachedSessionHint = state.cachedSessionHint,
                    authManager = authManager,
                    onAuthSuccess = {
                        scope.launch { authManager.exitGuestMode() }
                    },
                    onGuestSignIn = {
                        scope.launch { authManager.enterGuestMode() }
                    },
                )
            }
        }

        is AuthSessionState.Authenticated -> {
            val uid = state.account.uid
            key(uid) {
                val databaseId = remember(context) {
                    context.applicationContext.getString(R.string.firestore_database_id)
                }
                val firestoreAndRepo by produceState<Pair<FirebaseFirestore, AuthRepository>?>(
                    initialValue = null,
                    uid,
                    databaseId,
                ) {
                    value = withContext(Dispatchers.IO) {
                        authManager.ensurePersistenceIsolatedForUid(uid)
                        val fs = FirestoreProvider.getReadyInstance(databaseId)
                        fs to AuthRepository(fs, Firebase.auth)
                    }
                }
                val firestoreDb = firestoreAndRepo?.first
                val authRepo = firestoreAndRepo?.second
                val effectiveProfile = state.effectiveProfile

                when {
                    firestoreDb == null || authRepo == null -> {
                        val tokens = WesalThemeTokens.colors
                        AuroraGlassBackground {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(WesalDimens.GroupGap),
                                ) {
                                    WesalLottieLoadingIndicator(size = 80.dp)
                                    Text(
                                        text = "جارٍ تجهيز حسابك على وصال…",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tokens.inkSecondary,
                                    )
                                }
                            }
                        }
                    }

                    effectiveProfile == null && state.isSyncingProfile -> {
                        val tokens = WesalThemeTokens.colors
                        AuroraGlassBackground {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(WesalDimens.GroupGap),
                                ) {
                                    WesalLottieLoadingIndicator(size = 80.dp)
                                    Text(
                                        text = "جارٍ تجهيز حسابك على وصال…",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tokens.inkSecondary,
                                    )
                                }
                            }
                        }
                    }

                    effectiveProfile == null && state.syncError != null -> {
                        AuroraGlassBackground {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    EmptyStatePanel(
                                        icon = Icons.Rounded.CloudOff,
                                        title = "تعذر تحميل ملفك الشخصي",
                                        subtitle = state.syncError.orEmpty(),
                                        isError = true,
                                    )
                                    WesalPrimaryButton(
                                        text = "إعادة المحاولة",
                                        onClick = { scope.launch { authManager.retryProfileLink() } },
                                    )
                                    WesalSecondaryButton(
                                        text = "تسجيل الخروج",
                                        onClick = {
                                            scope.launch {
                                                authManager.signOut(context) {
                                                    CloudBackupScheduler.cancelAll(context.applicationContext)
                                                    MessageOutboxScheduler.cancelAll(context.applicationContext)
                                                    ScheduledMessageScheduler.cancelAll(context.applicationContext)
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }

                    effectiveProfile == null -> {
                        AuroraGlassBackground {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                WesalLottieLoadingIndicator(size = 80.dp)
                            }
                        }
                    }

                    state.needsUsernameSetup -> {
                        val candidate = effectiveProfile.username
                            ?.takeIf { UsernamePolicy.validate(it) is UsernameValidationResult.Valid }
                            .orEmpty()
                        UsernameSetupScreen(
                            initialDisplayName = effectiveProfile.displayName.ifBlank {
                                state.account.displayName ?: "مستخدم وصال"
                            },
                            initialAbout = effectiveProfile.about.ifBlank { "متاح على وصال" },
                            initialUsername = candidate,
                            onCheckAvailability = { raw -> authManager.checkUsernameAvailability(raw) },
                            onReserveProfile = { username, name, about ->
                                authManager.claimUsername(
                                    rawUsername = username,
                                    displayName = name,
                                    about = about,
                                )
                            },
                            onSignOut = {
                                scope.launch {
                                    authManager.signOut(context) {
                                        CloudBackupScheduler.cancelAll(context.applicationContext)
                                        MessageOutboxScheduler.cancelAll(context.applicationContext)
                                        ScheduledMessageScheduler.cancelAll(context.applicationContext)
                                    }
                                }
                            },
                        )
                    }

                    else -> {
                        MainAppNavHost(
                            currentUserId = uid,
                            themePreferencesRepository = themePreferencesRepository,
                            preloadedDb = firestoreDb,
                            preloadedAuthRepo = authRepo,
                            launchChatId = launchChatId,
                            launchMessageId = launchMessageId,
                            launchCallId = launchCallId,
                            launchQrUsername = launchQrUsername,
                            launchRequestNonce = launchRequestNonce,
                            isInPipMode = isInPipMode,
                            onSetVideoCallPipEligible = onSetVideoCallPipEligible,
                            onRequestEnterPip = onRequestEnterPip,
                            onConsumeLaunchTarget = onConsumeLaunchTarget,
                        )
                    }
                }
            }
        }
    }
}
