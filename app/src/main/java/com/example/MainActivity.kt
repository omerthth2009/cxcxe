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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.firestore.FirestoreProvider
import com.example.data.model.PrivateUser
import com.example.data.model.UsernamePolicy
import com.example.data.model.UsernameValidationResult
import com.example.data.notifications.WesalNotificationHelper
import com.example.data.preferences.ThemePreferencesRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.authStateFlow
import com.example.data.work.CloudBackupScheduler
import com.example.data.work.MessageOutboxScheduler
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.UsernameSetupScreen
import com.example.ui.components.AuroraGlassBackground
import com.example.ui.components.EmptyStatePanel
import com.example.ui.screens.GuestAppShell
import com.example.ui.screens.MainAppNavHost
import com.example.ui.theme.AppAccentPalette
import com.example.ui.theme.BubbleStylePreset
import com.example.ui.theme.WallpaperPreset
import com.example.ui.theme.WesalTheme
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
    val credentialManagerLazy = remember(context) { lazy { CredentialManager.create(context) } }
    val authState by produceState<FirebaseAuth?>(initialValue = null, context) {
        value = withContext(Dispatchers.IO) {
            configureAppCheck(context.applicationContext, (context as? Activity)?.intent)
            Firebase.auth
        }
    }
    val auth = authState
    if (auth == null) {
        AuroraGlassBackground {
            Box(modifier = Modifier.fillMaxSize())
        }
        return
    }
    val currentUser by remember(auth) {
        auth.authStateFlow()
    }.collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    val isGuestMode by themePreferencesRepository.guestModeActiveFlow.collectAsStateWithLifecycle(initialValue = false)
    val cachedSession by themePreferencesRepository.cachedSessionFlow.collectAsStateWithLifecycle(initialValue = null)
    var previousAuthUid by remember { mutableStateOf(auth.currentUser?.uid) }
    var suppressAutoSignIn by remember { mutableStateOf(false) }

    LaunchedEffect(user?.uid) {
        val currentUid = user?.uid
        if (currentUid == null && previousAuthUid != null) {
            suppressAutoSignIn = true
        } else if (currentUid != null) {
            suppressAutoSignIn = false
            themePreferencesRepository.setGuestModeActive(false)
        }
        previousAuthUid = currentUid
    }

    if (user == null) {
        if (isGuestMode) {
            GuestAppShell(
                themePreferencesRepository = themePreferencesRepository,
                onExitGuest = {
                    scope.launch { themePreferencesRepository.setGuestModeActive(false) }
                },
                onGoogleSignInSuccess = {
                    suppressAutoSignIn = false
                    scope.launch { themePreferencesRepository.setGuestModeActive(false) }
                },
            )
        } else {
            AuthScreen(
                allowAutoSignIn = !suppressAutoSignIn,
                cachedSessionHint = cachedSession,
                onAuthSuccess = {
                    suppressAutoSignIn = false
                    scope.launch { themePreferencesRepository.setGuestModeActive(false) }
                },
                onGuestSignIn = {
                    scope.launch { themePreferencesRepository.setGuestModeActive(true) }
                },
            )
        }
    } else {
        val uid = user.uid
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
                    val fs = FirestoreProvider.getInstance(databaseId)
                    fs to AuthRepository(fs, auth)
                }
            }
            val firestoreDb = firestoreAndRepo?.first
            val authRepo = firestoreAndRepo?.second

            if (firestoreDb == null || authRepo == null) {
                AuroraGlassBackground {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(38.dp))
                            Text(
                                text = "جارٍ تجهيز حسابك على وصال…",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                var syncCompleted by remember(uid) { mutableStateOf(false) }
                var syncError by remember(uid) { mutableStateOf<String?>(null) }
                var syncAttempt by remember(uid) { mutableIntStateOf(0) }

                val privateProfile by remember(uid, authRepo) {
                    authRepo.observePrivateProfile(uid).catch { emit(null) }
                }.collectAsStateWithLifecycle(initialValue = null)

                val fallbackProfile = remember(cachedSession, uid) {
                    cachedSession?.takeIf { it.uid == uid }?.toPrivateUserFallback()
                }
                val effectiveProfile = privateProfile ?: fallbackProfile

                LaunchedEffect(privateProfile) {
                    val live = privateProfile
                    if (live != null) {
                        themePreferencesRepository.saveCachedAuthSession(live)
                    }
                }

                LaunchedEffect(uid, syncAttempt, authRepo) {
                    syncError = null
                    val result = withContext(Dispatchers.IO) {
                        authRepo.ensureUserProfileSynced(user)
                    }
                    result.onSuccess {
                        withContext(Dispatchers.IO) {
                            authRepo.syncFcmToken()
                        }
                    }.onFailure { err ->
                        syncError = err.localizedMessage ?: "تعذر مزامنة بيانات حسابك"
                    }
                    syncCompleted = true
                }

                when {
                    effectiveProfile == null && !syncCompleted -> {
                        AuroraGlassBackground {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(38.dp))
                                    Text(
                                        text = "جارٍ تجهيز حسابك على وصال…",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    effectiveProfile == null && syncError != null -> {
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
                                        subtitle = syncError.orEmpty(),
                                        isError = true,
                                    )
                                    Button(onClick = {
                                        syncCompleted = false
                                        syncAttempt++
                                    }) {
                                        Text("إعادة المحاولة")
                                    }
                                    OutlinedButton(onClick = {
                                        scope.launch {
                                            CloudBackupScheduler.cancelAll(context.applicationContext)
                                            MessageOutboxScheduler.cancelAll(context.applicationContext)
                                            authRepo.signOut(credentialManagerLazy.value, themePreferencesRepository)
                                        }
                                    }) {
                                        Text("تسجيل الخروج")
                                    }
                                }
                            }
                        }
                    }
                    effectiveProfile == null -> {
                        AuroraGlassBackground {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(36.dp))
                            }
                        }
                    }
                    privateProfile == null && !effectiveProfile.hasClaimedUsername() && !syncCompleted -> {
                        AuroraGlassBackground {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(36.dp))
                            }
                        }
                    }
                    effectiveProfile.hasClaimedUsername() != true -> {
                        val existingUser = effectiveProfile
                        val candidate = existingUser.username
                            ?.takeIf { UsernamePolicy.validate(it) is UsernameValidationResult.Valid }
                            .orEmpty()
                        UsernameSetupScreen(
                            initialDisplayName = existingUser.displayName.ifBlank { user.displayName ?: "مستخدم وصال" },
                            initialAbout = existingUser.about.ifBlank { "متاح على وصال" },
                            initialUsername = candidate,
                            onCheckAvailability = { raw -> authRepo.checkUsernameAvailability(raw) },
                            onReserveProfile = { username, name, about ->
                                authRepo.reserveOrUpdateUsername(
                                    rawUsername = username,
                                    displayName = name,
                                    about = about,
                                )
                            },
                            onSignOut = {
                                scope.launch {
                                    CloudBackupScheduler.cancelAll(context.applicationContext)
                                    MessageOutboxScheduler.cancelAll(context.applicationContext)
                                    authRepo.signOut(credentialManagerLazy.value, themePreferencesRepository)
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
