package com.example

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.data.auth.AuthBackendGateway
import com.example.data.auth.AuthSessionState
import com.example.data.auth.AuthenticatedAccount
import com.example.data.auth.AuthenticationManager
import com.example.data.auth.FirestoreProfileGateway
import com.example.data.auth.GoogleCredentialResult
import com.example.data.auth.GoogleCredentialSource
import com.example.data.auth.GoogleSignInOutcome
import com.example.data.auth.SessionPreferencesStore
import com.example.data.auth.SignInMode
import com.example.data.model.CachedAuthSession
import com.example.data.model.PrivateUser
import com.example.data.model.UsernameAvailability
import com.example.data.model.UsernamePolicy
import com.example.data.model.UsernameValidationResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.StringReader
import java.io.StringWriter
import java.util.Properties
import java.util.UUID

class AuthenticationManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class DataStoreSessionStore(
        private val dataStore: DataStore<Preferences>,
    ) : SessionPreferencesStore {
        private val cachedSessionJsonKey = stringPreferencesKey("cached_auth_session_json")
        private val guestModeActiveKey = booleanPreferencesKey("guest_mode_active")
        private val autoSignInSuppressedKey = booleanPreferencesKey("auth_suppress_auto_signin")
        private val deviceSessionIdKey = stringPreferencesKey("device_session_id")

        override val cachedSessionFlow: Flow<CachedAuthSession?> = dataStore.data.map { prefs ->
            decodeCachedSession(prefs[cachedSessionJsonKey].orEmpty())
        }

        override val guestModeActiveFlow: Flow<Boolean> = dataStore.data.map { prefs ->
            prefs[guestModeActiveKey] ?: false
        }

        override val autoSignInSuppressedFlow: Flow<Boolean> = dataStore.data.map { prefs ->
            prefs[autoSignInSuppressedKey] ?: false
        }

        override suspend fun saveCachedAuthSession(
            user: PrivateUser,
            signedInAtMillis: Long?,
            providerId: String,
        ) {
            if (user.uid.isBlank()) return
            val now = 1_750_000_000_000L
            dataStore.edit { prefs ->
                val prev = decodeCachedSession(prefs[cachedSessionJsonKey].orEmpty())
                    ?.takeIf { it.uid == user.uid }
                val resolvedSignedInAt = signedInAtMillis
                    ?: prev?.lastSignedInAtMillis?.takeIf { it > 0L }
                    ?: now
                val props = Properties().apply {
                    setProperty("uid", user.uid)
                    setProperty("displayName", user.displayName)
                    setProperty("username", user.username ?: "")
                    setProperty("normalizedUsername", user.normalizedUsername ?: "")
                    setProperty("about", user.about)
                    setProperty("email", user.email ?: "")
                    setProperty("photoUrl", user.photoUrl ?: "")
                    setProperty("profileBadge", user.profileBadge)
                    setProperty("avatarFrame", user.avatarFrame)
                    setProperty("profileTheme", user.profileTheme)
                    setProperty("hasClaimedUsername", user.hasClaimedUsername().toString())
                    setProperty("providerId", providerId)
                    setProperty("lastSignedInAtMillis", resolvedSignedInAt.toString())
                    setProperty("lastProfileSyncAtMillis", now.toString())
                }
                val writer = StringWriter()
                props.store(writer, null)
                prefs[cachedSessionJsonKey] = writer.toString()
                prefs[guestModeActiveKey] = false
                prefs[autoSignInSuppressedKey] = false
            }
        }

        override suspend fun clearCachedAuthSession() {
            dataStore.edit { it.remove(cachedSessionJsonKey) }
        }

        override suspend fun setGuestModeActive(active: Boolean) {
            dataStore.edit { it[guestModeActiveKey] = active }
        }

        override suspend fun setAutoSignInSuppressed(suppressed: Boolean) {
            dataStore.edit { it[autoSignInSuppressedKey] = suppressed }
        }

        override suspend fun getOrCreateDeviceSessionId(): String {
            val existing = dataStore.data.first()[deviceSessionIdKey]
            if (!existing.isNullOrBlank()) return existing
            val id = "sess_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            dataStore.edit { it[deviceSessionIdKey] = id }
            return id
        }

        private fun decodeCachedSession(raw: String): CachedAuthSession? {
            if (raw.isBlank()) return null
            return runCatching {
                val props = Properties().apply { load(StringReader(raw)) }
                val uid = props.getProperty("uid", "").takeIf { it.isNotBlank() } ?: return@runCatching null
                CachedAuthSession(
                    uid = uid,
                    displayName = props.getProperty("displayName", ""),
                    username = props.getProperty("username", ""),
                    normalizedUsername = props.getProperty("normalizedUsername", ""),
                    about = props.getProperty("about", ""),
                    email = props.getProperty("email", ""),
                    photoUrl = props.getProperty("photoUrl", ""),
                    profileBadge = props.getProperty("profileBadge", "NONE"),
                    avatarFrame = props.getProperty("avatarFrame", "CLASSIC"),
                    profileTheme = props.getProperty("profileTheme", "DEFAULT"),
                    hasClaimedUsername = props.getProperty("hasClaimedUsername", "false").toBooleanStrictOrNull() ?: false,
                    providerId = props.getProperty("providerId", "google.com"),
                    lastSignedInAtMillis = props.getProperty("lastSignedInAtMillis", "0").toLongOrNull() ?: 0L,
                    lastProfileSyncAtMillis = props.getProperty("lastProfileSyncAtMillis", "0").toLongOrNull() ?: 0L,
                )
            }.getOrNull()
        }
    }

    private class FakeAuthBackendGateway(
        initialAccount: AuthenticatedAccount? = null,
    ) : AuthBackendGateway {
        val accountFlow = MutableStateFlow(initialAccount)
        var exchangeImpl: (String) -> Result<AuthenticatedAccount> = { token ->
            Result.success(
                AuthenticatedAccount(
                    uid = "uid_google_$token",
                    displayName = "أحمد العراقي",
                    email = "ahmed@gmail.com",
                    photoUrl = "https://example.com/avatar.png",
                )
            )
        }
        var signOutCount = 0

        override val currentAccount: AuthenticatedAccount?
            get() = accountFlow.value

        override fun observeAuthAccount(): Flow<AuthenticatedAccount?> = accountFlow

        override suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthenticatedAccount> {
            val res = exchangeImpl(idToken)
            res.onSuccess { accountFlow.value = it }
            return res
        }

        override suspend fun signOutFirebase() {
            signOutCount++
            accountFlow.value = null
        }
    }

    private class FakeGoogleCredentialSource : GoogleCredentialSource {
        var nextSilentResult: GoogleCredentialResult = GoogleCredentialResult.NoCredential
        var nextInteractiveResult: GoogleCredentialResult = GoogleCredentialResult.Cancelled
        val requestedModes = mutableListOf<SignInMode>()
        var clearCredentialCalls = 0

        override suspend fun requestGoogleIdToken(
            activityContext: Context?,
            mode: SignInMode,
            webClientId: String,
        ): GoogleCredentialResult {
            requestedModes.add(mode)
            return when (mode) {
                SignInMode.SILENT -> nextSilentResult
                SignInMode.INTERACTIVE -> nextInteractiveResult
            }
        }

        override suspend fun clearCredentialState(context: Context?) {
            clearCredentialCalls++
        }
    }

    private class FakeFirestoreProfileGateway : FirestoreProfileGateway {
        val profilesByUid = mutableMapOf<String, MutableStateFlow<PrivateUser?>>()
        val usernamesIndex = mutableMapOf<String, String>() // normalized -> uid
        val linkedAccounts = mutableListOf<String>()
        val registeredSessions = mutableListOf<String>()
        var fcmSyncCount = 0
        var preparedSignOutUids = mutableListOf<String>()
        var nextLinkFailure: Throwable? = null

        private fun profileFlow(uid: String): MutableStateFlow<PrivateUser?> =
            profilesByUid.getOrPut(uid) { MutableStateFlow(null) }

        override fun observePrivateProfile(uid: String): Flow<PrivateUser?> = profileFlow(uid)

        override suspend fun linkGoogleAccountToProfile(account: AuthenticatedAccount): Result<Unit> {
            nextLinkFailure?.let {
                nextLinkFailure = null
                return Result.failure(it)
            }
            linkedAccounts.add(account.uid)
            val flow = profileFlow(account.uid)
            if (flow.value == null) {
                flow.value = PrivateUser(
                    id = account.uid,
                    uid = account.uid,
                    displayName = account.displayName ?: "مستخدم وصال",
                    email = account.email,
                    photoUrl = account.photoUrl,
                    about = "متاح على وصال",
                )
            }
            return Result.success(Unit)
        }

        override suspend fun checkUsernameAvailability(rawUsername: String): UsernameAvailability {
            val res = UsernamePolicy.validate(rawUsername)
            if (res is UsernameValidationResult.Invalid) {
                return UsernameAvailability.Invalid(res.message)
            }
            val valid = res as UsernameValidationResult.Valid
            val owner = usernamesIndex[valid.normalizedUsername]
            return if (owner == null) {
                UsernameAvailability.Available(valid.username, valid.normalizedUsername)
            } else {
                UsernameAvailability.Taken(valid.normalizedUsername)
            }
        }

        override suspend fun reserveOrUpdateUsername(
            rawUsername: String,
            displayName: String?,
            about: String?,
        ): Result<String> {
            val res = UsernamePolicy.validate(rawUsername)
            if (res is UsernameValidationResult.Invalid) {
                return Result.failure(IllegalArgumentException(res.message))
            }
            val valid = res as UsernameValidationResult.Valid
            val activeUid = profilesByUid.entries.firstOrNull { it.value.value != null }?.key
                ?: return Result.failure(IllegalStateException("لا توجد جلسة نشطة"))
            val existingOwner = usernamesIndex[valid.normalizedUsername]
            if (existingOwner != null && existingOwner != activeUid) {
                return Result.failure(IllegalStateException("اسم المستخدم محجوز"))
            }
            usernamesIndex[valid.normalizedUsername] = activeUid
            val flow = profileFlow(activeUid)
            flow.value = flow.value?.copy(
                displayName = displayName?.trim()?.takeIf { it.isNotEmpty() } ?: flow.value!!.displayName,
                about = about?.trim() ?: flow.value!!.about,
                username = valid.username,
                normalizedUsername = valid.normalizedUsername,
            )
            return Result.success(valid.username)
        }

        override suspend fun registerDeviceSession(sessionId: String): Result<Unit> {
            registeredSessions.add(sessionId)
            return Result.success(Unit)
        }

        override suspend fun syncFcmToken() {
            fcmSyncCount++
        }

        override suspend fun prepareForSignOut(uid: String) {
            preparedSignOutUids.add(uid)
        }
    }

    private suspend fun awaitState(
        manager: AuthenticationManager,
        predicate: (AuthSessionState) -> Boolean,
    ): AuthSessionState = withTimeout(5_000L) {
        manager.authState.first(predicate)
    }

    private fun createDataStore(name: String, scope: CoroutineScope): DataStore<Preferences> {
        val file = File(tempFolder.root, "$name.preferences_pb")
        return PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { file },
        )
    }

    @Test
    fun `google sign in links unique firestore profile, requires username once, and persists session in DataStore`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val dataStore = createDataStore("auth_flow_1", scope)
            val sessionStore = DataStoreSessionStore(dataStore)
            val authGateway = FakeAuthBackendGateway()
            val credSource = FakeGoogleCredentialSource().apply {
                nextInteractiveResult = GoogleCredentialResult.Token("tok_1")
            }
            val profileGateway = FakeFirestoreProfileGateway()

            val manager = AuthenticationManager(
                authGateway = authGateway,
                credentialSource = credSource,
                profileGateway = profileGateway,
                sessionStore = sessionStore,
                ioDispatcher = Dispatchers.IO,
                managerScope = scope,
                clockMillis = { 1_750_000_123_000L },
            )

            val initial = awaitState(manager) { it is AuthSessionState.SignedOut } as AuthSessionState.SignedOut
            assertNull(initial.cachedSessionHint)
            assertFalse(initial.autoSignInSuppressed)

            val outcome = manager.performInteractiveSignIn(null, "web-client-id")
            assertTrue(outcome is GoogleSignInOutcome.Success)
            val uid = (outcome as GoogleSignInOutcome.Success).account.uid
            assertEquals("uid_google_tok_1", uid)
            assertEquals(listOf(uid), profileGateway.linkedAccounts)
            assertEquals(1, profileGateway.registeredSessions.size)
            assertEquals(1, profileGateway.fcmSyncCount)

            val needsUsernameState = awaitState(manager) {
                it is AuthSessionState.Authenticated && it.needsUsernameSetup
            } as AuthSessionState.Authenticated
            assertTrue(needsUsernameState.isProfileLinked)
            assertTrue(needsUsernameState.needsUsernameSetup)

            val claimResult = manager.claimUsername("@Ahmed_Iraq", displayName = "أحمد", about = "متواجد")
            assertTrue("claimUsername failed: ${claimResult.exceptionOrNull()}", claimResult.isSuccess)

            val readyState = awaitState(manager) {
                it is AuthSessionState.Authenticated && !it.needsUsernameSetup && it.effectiveProfile?.hasClaimedUsername() == true
            } as AuthSessionState.Authenticated
            assertEquals("ahmed_iraq", readyState.effectiveProfile?.normalizedUsername)

            val persisted = withTimeout(5_000L) {
                sessionStore.cachedSessionFlow.first { it?.hasClaimedUsername == true }
            }
            assertNotNull(persisted)
            assertEquals(uid, persisted?.uid)
            assertEquals("Ahmed_Iraq", persisted?.username)
            assertEquals("ahmed_iraq", persisted?.normalizedUsername)
            assertEquals(1_750_000_123_000L, persisted?.lastSignedInAtMillis)
            assertEquals("google.com", persisted?.providerId)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `explicit signOut clears DataStore session and suppresses silent re-login across restarts`() = runBlocking {
        val dataStoreFile = File(tempFolder.root, "auth_signout_persist.preferences_pb")
        val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val ds1 = PreferenceDataStoreFactory.create(scope = scope1, produceFile = { dataStoreFile })
            val store1 = DataStoreSessionStore(ds1)
            val existingAccount = AuthenticatedAccount(
                uid = "uid_existing_1",
                displayName = "سارة",
                email = "sara@gmail.com",
            )
            val auth1 = FakeAuthBackendGateway(existingAccount)
            val cred1 = FakeGoogleCredentialSource()
            val profiles1 = FakeFirestoreProfileGateway().apply {
                profilesByUid["uid_existing_1"] = MutableStateFlow(
                    PrivateUser(
                        id = "uid_existing_1",
                        uid = "uid_existing_1",
                        displayName = "سارة",
                        username = "sara_iq",
                        normalizedUsername = "sara_iq",
                    )
                )
            }

            val manager1 = AuthenticationManager(
                authGateway = auth1,
                credentialSource = cred1,
                profileGateway = profiles1,
                sessionStore = store1,
                ioDispatcher = Dispatchers.IO,
                managerScope = scope1,
            )

            awaitState(manager1) {
                it is AuthSessionState.Authenticated && it.effectiveProfile?.normalizedUsername == "sara_iq"
            }
            assertNotNull(withTimeout(5_000L) { store1.cachedSessionFlow.first { it != null } })

            var hookCalled = false
            manager1.performSignOut(null) { hookCalled = true }
            assertTrue(hookCalled)
            assertEquals(listOf("uid_existing_1"), profiles1.preparedSignOutUids)
            assertEquals(1, cred1.clearCredentialCalls)
            assertEquals(1, auth1.signOutCount)
            assertNull(store1.cachedSessionFlow.first())
            assertTrue(store1.autoSignInSuppressedFlow.first())

            // Simulate app process restart reading the exact same DataStore file
            scope1.coroutineContext[Job]?.cancelAndJoin()
            val ds2 = PreferenceDataStoreFactory.create(scope = scope2, produceFile = { dataStoreFile })
            val store2 = DataStoreSessionStore(ds2)
            val auth2 = FakeAuthBackendGateway(initialAccount = null)
            val cred2 = FakeGoogleCredentialSource().apply {
                nextSilentResult = GoogleCredentialResult.Token("should_not_be_used")
            }
            val manager2 = AuthenticationManager(
                authGateway = auth2,
                credentialSource = cred2,
                profileGateway = FakeFirestoreProfileGateway(),
                sessionStore = store2,
                ioDispatcher = Dispatchers.IO,
                managerScope = scope2,
            )

            val signedOutState = awaitState(manager2) { it is AuthSessionState.SignedOut } as AuthSessionState.SignedOut
            assertTrue(signedOutState.autoSignInSuppressed)

            val silentOutcome = manager2.performSilentSignIn(null, "web-client-id")
            assertEquals(GoogleSignInOutcome.NoCredentialAvailable, silentOutcome)
            assertTrue(cred2.requestedModes.isEmpty())
        } finally {
            scope1.cancel()
            scope2.cancel()
        }
    }

    @Test
    fun `cancellation resets loading without error and offline sync failure recovers on retryProfileLink`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val sessionStore = DataStoreSessionStore(createDataStore("auth_retry", scope))
            val authGateway = FakeAuthBackendGateway()
            val credSource = FakeGoogleCredentialSource().apply {
                nextInteractiveResult = GoogleCredentialResult.Cancelled
            }
            val profileGateway = FakeFirestoreProfileGateway()

            val manager = AuthenticationManager(
                authGateway = authGateway,
                credentialSource = credSource,
                profileGateway = profileGateway,
                sessionStore = sessionStore,
                ioDispatcher = Dispatchers.IO,
                managerScope = scope,
            )

            awaitState(manager) { it is AuthSessionState.SignedOut }

            val cancelOutcome = manager.performInteractiveSignIn(null, "web-client-id")
            assertEquals(GoogleSignInOutcome.Cancelled, cancelOutcome)
            val afterCancel = awaitState(manager) {
                it is AuthSessionState.SignedOut && !it.isSigningIn
            } as AuthSessionState.SignedOut
            assertNull(afterCancel.errorMessage)

            // Next attempt succeeds Google Sign-In, fails initial Firestore profile link, then recovers on retry
            credSource.nextInteractiveResult = GoogleCredentialResult.Token("retry_tok")
            profileGateway.nextLinkFailure = IllegalStateException("شبكة غير مستقرة")

            val signInOutcome = manager.performInteractiveSignIn(null, "web-client-id")
            assertTrue(signInOutcome is GoogleSignInOutcome.Success)

            val errorState = awaitState(manager) {
                it is AuthSessionState.Authenticated && it.syncError != null
            } as AuthSessionState.Authenticated
            assertFalse(errorState.isProfileLinked)
            assertEquals("شبكة غير مستقرة", errorState.syncError)

            val retryResult = manager.retryProfileLink()
            assertTrue(retryResult.isSuccess)
            val recovered = awaitState(manager) {
                it is AuthSessionState.Authenticated && it.isProfileLinked && it.syncError == null
            } as AuthSessionState.Authenticated
            assertEquals("uid_google_retry_tok", recovered.account.uid)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `silent sign in restores authorized Google account and links profile`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val sessionStore = DataStoreSessionStore(createDataStore("auth_silent", scope))
            val authGateway = FakeAuthBackendGateway()
            val credSource = FakeGoogleCredentialSource().apply {
                nextSilentResult = GoogleCredentialResult.Token("silent_tok")
            }
            val profileGateway = FakeFirestoreProfileGateway().apply {
                profilesByUid["uid_google_silent_tok"] = MutableStateFlow(
                    PrivateUser(
                        id = "uid_google_silent_tok",
                        uid = "uid_google_silent_tok",
                        displayName = "زيد",
                        username = "zaid_iq",
                        normalizedUsername = "zaid_iq",
                    )
                )
            }

            val manager = AuthenticationManager(
                authGateway = authGateway,
                credentialSource = credSource,
                profileGateway = profileGateway,
                sessionStore = sessionStore,
                ioDispatcher = Dispatchers.IO,
                managerScope = scope,
                clockMillis = { 1_750_000_999_000L },
            )

            awaitState(manager) { it is AuthSessionState.SignedOut }

            val outcome = manager.performSilentSignIn(null, "web-client-id")
            assertTrue(outcome is GoogleSignInOutcome.Success)
            assertEquals(listOf(SignInMode.SILENT), credSource.requestedModes)

            val ready = awaitState(manager) {
                it is AuthSessionState.Authenticated && it.isProfileLinked && !it.needsUsernameSetup
            } as AuthSessionState.Authenticated
            assertEquals("zaid_iq", ready.effectiveProfile?.normalizedUsername)

            val persisted = withTimeout(5_000L) {
                sessionStore.cachedSessionFlow.first { it?.uid == "uid_google_silent_tok" }
            }
            assertEquals("zaid_iq", persisted?.normalizedUsername)
            assertEquals(1_750_000_999_000L, persisted?.lastSignedInAtMillis)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `offline profile link failure preserves cached DataStore user without forcing username setup`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val sessionStore = DataStoreSessionStore(createDataStore("auth_offline_fallback", scope))
            sessionStore.saveCachedAuthSession(
                user = PrivateUser(
                    id = "uid_offline_1",
                    uid = "uid_offline_1",
                    displayName = "نور",
                    username = "noor_baghdad",
                    normalizedUsername = "noor_baghdad",
                    email = "noor@gmail.com",
                ),
                signedInAtMillis = 1_750_000_500_000L,
            )

            val authGateway = FakeAuthBackendGateway(
                AuthenticatedAccount(
                    uid = "uid_offline_1",
                    displayName = "نور",
                    email = "noor@gmail.com",
                )
            )
            val profileGateway = FakeFirestoreProfileGateway().apply {
                nextLinkFailure = IllegalStateException("لا يوجد اتصال بالإنترنت")
            }

            val manager = AuthenticationManager(
                authGateway = authGateway,
                credentialSource = FakeGoogleCredentialSource(),
                profileGateway = profileGateway,
                sessionStore = sessionStore,
                ioDispatcher = Dispatchers.IO,
                managerScope = scope,
            )

            val state = awaitState(manager) {
                it is AuthSessionState.Authenticated && it.syncError != null
            } as AuthSessionState.Authenticated

            assertNull(state.profile)
            assertNotNull(state.cachedFallback)
            assertEquals("noor_baghdad", state.effectiveProfile?.normalizedUsername)
            assertFalse(state.needsUsernameSetup)
            assertEquals("لا يوجد اتصال بالإنترنت", state.syncError)
        } finally {
            scope.cancel()
        }
    }
}
