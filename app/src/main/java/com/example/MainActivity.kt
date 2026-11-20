package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.ThemePreferencesRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.authStateFlow
import com.example.ui.auth.AuthScreen
import com.example.ui.screens.GuestAppShell
import com.example.ui.screens.MainAppNavHost
import com.example.ui.theme.WallpaperPreset
import com.example.ui.theme.WesalTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            WesalRootApp()
        }
    }
}

@Composable
fun WesalRootApp() {
    val context = LocalContext.current
    val themePreferencesRepository = remember(context) {
        ThemePreferencesRepository(context.applicationContext)
    }
    val wallpaperPreset by themePreferencesRepository.wallpaperPresetFlow.collectAsStateWithLifecycle(
        initialValue = WallpaperPreset.AURORA_LAVENDER
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        WesalTheme(wallpaperPreset = wallpaperPreset) {
            AppAuthGate(themePreferencesRepository = themePreferencesRepository)
        }
    }
}

@Composable
private fun AppAuthGate(
    themePreferencesRepository: ThemePreferencesRepository,
) {
    val context = LocalContext.current
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    var isGuestMode by rememberSaveable { mutableStateOf(false) }

    if (user == null) {
        if (isGuestMode) {
            GuestAppShell(
                themePreferencesRepository = themePreferencesRepository,
                onExitGuest = { isGuestMode = false },
                onGoogleSignInSuccess = { isGuestMode = false },
            )
        } else {
            AuthScreen(
                onAuthSuccess = { isGuestMode = false },
                onGuestSignIn = { isGuestMode = true },
            )
        }
    } else {
        LaunchedEffect(user.uid) {
            isGuestMode = false
        }
        val uid = user.uid
        key(uid) {
            val databaseId = remember(context) {
                context.applicationContext.getString(R.string.firestore_database_id)
            }
            val authRepo = remember(databaseId) {
                AuthRepository(FirebaseFirestore.getInstance(databaseId))
            }

            LaunchedEffect(uid) {
                withContext(Dispatchers.IO) {
                    authRepo.ensureUserProfileSynced(user)
                }
            }

            MainAppNavHost(
                currentUserId = uid,
                themePreferencesRepository = themePreferencesRepository,
            )
        }
    }
}
