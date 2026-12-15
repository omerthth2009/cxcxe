package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.firestore.BoundedLruCache
import com.example.data.firestore.FirestoreProvider
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.firestore.observeSnapshotsOnBackground
import com.example.data.firestore.shareWhileSubscribedResult
import com.example.data.firestore.unwrapResultFlow
import com.example.data.media.ChatMediaManager
import com.example.data.media.MediaUploadProgress
import com.example.data.media.SupabaseStorageRepository
import com.example.data.model.Chat
import com.example.data.model.ChatType
import com.example.data.model.DirectoryUser
import com.example.data.model.GroupActivity
import com.example.data.model.GroupActivityType
import com.example.data.model.Message
import com.example.data.model.MessageType
import com.example.data.model.OutboxMessage
import com.example.data.model.OutboxStatus
import com.example.data.model.RsvpResponse
import com.example.data.model.ScheduledMessage
import com.example.data.model.UsernameLookupState
import com.example.data.model.UsernamePolicy
import com.example.data.model.UsernameValidationResult
import com.example.data.work.OutboxProcessingResult
import com.example.data.work.OutboxRetryClassifier
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException
import java.util.Date
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class MessagePage(
    val messages: List<Message>,
    val oldestCreatedAt: Timestamp?,
    val hasMore: Boolean,
)

open class ChatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val storageRepository: SupabaseStorageRepository = SupabaseStorageRepository.getInstance(),
) {
    constructor(context: Context) : this(
        FirestoreProvider.getInstance(context)
    )

    private val activeUploadJobs = ConcurrentHashMap<String, Job>()
    private val cancelledUploadIds: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val outboxDispatchMutexes = ConcurrentHashMap<String, Mutex>()
    private val _uploadProgressFlow = MutableStateFlow<Map<String, MediaUploadProgress>>(emptyMap())
    val uploadProgressFlow: StateFlow<Map<String, MediaUploadProgress>> = _uploadProgressFlow.asStateFlow()

    private val repoCacheScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var cachedSessionUid: String? = null
    private val cachedChatsById = BoundedLruCache<String, Chat>(maxEntries = 150)
    private val cachedMessagesByChatId = BoundedLruCache<String, List<Message>>(maxEntries = 30)
    private val cachedDirectoryByUid = BoundedLruCache<String, DirectoryUser>(maxEntries = 200)
    private val sharedDirectoryFlows = BoundedLruCache<String, SharedFlow<DirectoryUser?>>(maxEntries = 150)
    private val sharedUserChatsFlows = ConcurrentHashMap<String, SharedFlow<Result<List<Chat>>>>()
    private val sharedChatFlows = BoundedLruCache<String, SharedFlow<Result<Chat?>>>(maxEntries = 40)
    private val sharedScheduledMessagesFlows = ConcurrentHashMap<String, SharedFlow<Result<List<ScheduledMessage>>>>()
    private val sharedPendingOutboxFlows = ConcurrentHashMap<String, SharedFlow<Result<List<OutboxMessage>>>>()

    private fun ensureCacheScopeForUid(uid: String) {
        if (uid.isBlank()) return
        if (cachedSessionUid != uid) {
            synchronized(this) {
                if (cachedSessionUid != uid) {
                    clearSessionCaches()
                    cachedSessionUid = uid
                }
            }
        }
    }

    fun clearSessionCaches() {
        cachedSessionUid = null
        cachedChatsById.clear()
        cachedMessagesByChatId.clear()
        cachedDirectoryByUid.clear()
        sharedDirectoryFlows.clear()
        sharedUserChatsFlows.clear()
        sharedChatFlows.clear()
        sharedScheduledMessagesFlows.clear()
        sharedPendingOutboxFlows.clear()
        repoCacheScope.coroutineContext.cancelChildren()
    }

    fun getCachedChat(chatId: String): Chat? {
        val currentUid = auth.currentUser?.uid ?: return null
        if (cachedSessionUid != currentUid || chatId.isBlank()) return null
        return cachedChatsById[chatId]
    }

    fun getCachedMessages(chatId: String): List<Message> {
        val currentUid = auth.currentUser?.uid ?: return emptyList()
        if (cachedSessionUid != currentUid || chatId.isBlank()) return emptyList()
        return cachedMessagesByChatId[chatId].orEmpty()
    }

    @Volatile
    private var maxKnownServerTimeMs: Long = 0L

    @Volatile
    private var serverClockOffsetMs: Long = 0L
    private val serverClockLock = Any()

    private fun recordServerTime(timestamp: Timestamp?) {
        val ms = timestamp?.toDate()?.time ?: return
        val localNow = System.currentTimeMillis()
        synchronized(serverClockLock) {
            if (ms > maxKnownServerTimeMs) {
                maxKnownServerTimeMs = ms
            }
            val delta = ms - localNow
            if (kotlin.math.abs(delta) in 1_000L..600_000L) {
                serverClockOffsetMs = delta
            } else if (kotlin.math.abs(delta) < 1_000L) {
                serverClockOffsetMs = 0L
            }
        }
    }

    fun estimatedServerNowMillis(): Long = System.currentTimeMillis() + serverClockOffsetMs

    private suspend fun awaitTaskOfflineAware(
        task: Task<*>,
        isOnline: Boolean,
        waitOnlineMs: Long = 3_500L,
        waitOfflineMs: Long = 250L,
    ) {
        val completed = withTimeoutOrNull(if (isOnline) waitOnlineMs else waitOfflineMs) {
            task.await()
            true
        }
        if (completed == null && task.isComplete && !task.isSuccessful) {
            throw (task.exception ?: IllegalStateException("تعذر حفظ التعديلات"))
        }
    }

    internal open fun resolveAuthUid(): String? = auth.currentUser?.uid

    private fun requireUserId(): String =
        resolveAuthUid() ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً.")

    /**
     * Observes directory profiles strictly for explicitly known peer UIDs (accepted contacts,
     * chat/call participants, contact request peers, or blocked UIDs). Uses individual document
     * listeners (`allow get`), never bulk collection queries (`allow list`).
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeDirectoryUsersByIds(
        uidsFlow: Flow<Set<String>>,
        currentUid: String,
    ): Flow<Map<String, DirectoryUser>> {
        if (currentUid.isBlank()) return flowOf(emptyMap())
        return uidsFlow
            .map { ids -> ids.filter { it.isNotBlank() && it != currentUid }.distinct().take(60) }
            .distinctUntilChanged()
            .flatMapLatest { cleanIds ->
                if (cleanIds.isEmpty()) {
                    flowOf(emptyMap())
                } else {
                    val perUserFlows = cleanIds.map { peerUid ->
                        observeDirectoryUser(peerUid)
                            .map { user -> peerUid to user }
                            .catch { emit(peerUid to null) }
                    }
                    combine(perUserFlows) { pairs ->
                        buildMap {
                            pairs.forEach { (uid, user) ->
                                if (user != null) put(uid, user)
                            }
                        }
                    }
                }
            }
            .catch { emit(emptyMap()) }
    }

    fun observeDirectoryUsersByIdsList(
        uidsFlow: Flow<Set<String>>,
        currentUid: String,
    ): Flow<List<DirectoryUser>> = observeDirectoryUsersByIds(uidsFlow, currentUid)
        .map { map -> map.values.sortedBy { it.displayName } }

    fun observeDirectoryUser(targetUid: String): Flow<DirectoryUser?> = flow {
        val uid = requireUserId()
        if (targetUid.isBlank()) {
            emit(null)
            return@flow
        }
        ensureCacheScopeForUid(uid)
        cachedDirectoryByUid[targetUid]?.let { cached ->
            emit(cached)
        }
        val path = "directory/$targetUid"
        val flowKey = "$uid:$targetUid"
        val shared = sharedDirectoryFlows.getOrPut(flowKey) {
            db.collection("directory").document(targetUid)
                .observeSnapshotsOnBackground { snapshot ->
                    snapshot.toObject(
                        DirectoryUser::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .onEach { user ->
                    if (cachedSessionUid == uid) {
                        if (user != null) {
                            cachedDirectoryByUid[targetUid] = user
                        } else {
                            cachedDirectoryByUid.remove(targetUid)
                        }
                    }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.GET, path)
                    }
                    emit(cachedDirectoryByUid[targetUid])
                }
                .shareIn(
                    scope = repoCacheScope,
                    started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 10_000L, replayExpirationMillis = 10_000L),
                    replay = 1,
                )
        }
        emitAll(shared)
    }.distinctUntilChanged()

    suspend fun getDirectoryUsersByIds(uids: List<String>): Map<String, DirectoryUser> {
        val cleanIds = uids.filter { it.isNotBlank() }.distinct().take(60)
        if (cleanIds.isEmpty()) return emptyMap()
        val result = LinkedHashMap<String, DirectoryUser>(cleanIds.size)
        cleanIds.chunked(10).forEach { batch ->
            val resolved = coroutineScope {
                batch.map { targetUid ->
                    async {
                        runCatching {
                            val snap = FirestoreProvider.getDocumentWithCacheFallback(
                                db.collection("directory").document(targetUid),
                                timeoutMs = 1_800L,
                            )
                            val user = snap?.toObject(
                                DirectoryUser::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                            )
                            if (user != null) targetUid to user else null
                        }.getOrNull()
                    }
                }.awaitAll()
            }
            resolved.forEach { entry ->
                if (entry != null) result[entry.first] = entry.second
            }
        }
        return result
    }

    suspend fun findUserByUsername(rawQuery: String): UsernameLookupState {
        val validation = UsernamePolicy.validate(rawQuery)
        if (validation is UsernameValidationResult.Invalid) {
            return UsernameLookupState.InvalidFormat(validation.message)
        }
        val valid = validation as UsernameValidationResult.Valid
        return try {
            requireUserId()
            val mappingSnap = db.collection("usernames").document(valid.normalizedUsername).get(Source.SERVER).await()
            if (!mappingSnap.exists()) {
                return UsernameLookupState.NotFound(valid.normalizedUsername)
            }
            val targetUid = mappingSnap.getString("uid")?.takeIf { it.isNotBlank() }
                ?: return UsernameLookupState.NotFound(valid.normalizedUsername)

            val dirSnap = db.collection("directory").document(targetUid).get().await()
            val dirUser = dirSnap.toObject(
                DirectoryUser::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: DirectoryUser(
                uid = targetUid,
                displayName = "@${mappingSnap.getString("username") ?: valid.username}",
                username = mappingSnap.getString("username") ?: valid.username,
                normalizedUsername = valid.normalizedUsername,
                discoverable = false,
            )

            UsernameLookupState.Found(user = dirUser, normalizedQuery = valid.normalizedUsername)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "usernames/${valid.normalizedUsername}")
            UsernameLookupState.Error(
                message = "تعذر البحث عن المستخدم. تحقق من اتصالك بالإنترنت ثم حاول مجدداً.",
                lastQuery = valid.normalizedUsername,
            )
        }
    }

    /**
     * Strict search privacy: never scans or enumerates `/directory` by prefix.
     * Resolves a user ONLY on an exact, valid `@username` match via `/usernames/{key}`.
     */
    suspend fun searchDirectoryUsersByPrefix(rawQuery: String, limit: Long = 15L): List<DirectoryUser> {
        val result = findUserByUsername(rawQuery)
        return listOfNotNull((result as? UsernameLookupState.Found)?.user)
    }

    /**
     * Strict search privacy: resolves ONLY exact valid usernames through `/usernames/{cleanKey}`
     * followed by exact `directory/{targetUid}` document get. Never performs prefix queries or
     * returns suggested/unrelated stranger profiles.
     */
    suspend fun searchUsersByUsernameQuery(rawQuery: String): UsernameLookupState {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return UsernameLookupState.Idle
        return findUserByUsername(trimmed)
    }

    open fun observeUserChats(uid: String): Flow<List<Chat>> {
        if (uid.isBlank()) return flowOf(emptyList())
        ensureCacheScopeForUid(uid)
        val shared = sharedUserChatsFlows.computeIfAbsent(uid) {
            db.collection("chats")
                .whereArrayContains("participantIds", uid)
                .observeSnapshotsOnBackground(MetadataChanges.INCLUDE) { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(
                            Chat::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.copy(pendingSync = doc.metadata.hasPendingWrites())
                    }.sortedByDescending { it.lastMessageAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .onEach { chats ->
                    if (cachedSessionUid == uid) {
                        chats.forEach { cachedChatsById[it.id] = it }
                    }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.LIST, "chats")
                    }
                    throw error
                }
                .shareWhileSubscribedResult(
                    scope = repoCacheScope,
                    onErrorEvict = { sharedUserChatsFlows.remove(uid) },
                )
        }
        return shared.unwrapResultFlow()
    }

    fun observePublicChannels(uid: String): Flow<List<Chat>> {
        if (uid.isBlank()) return flowOf(emptyList())
        return db.collection("chats")
            .whereEqualTo("type", "CHANNEL")
            .whereEqualTo("publicChannel", true)
            .observeSnapshotsOnBackground { snapshot ->
                snapshot.toObjects(
                    Chat::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.effectiveMemberCount() }
            }
            .catch { error ->
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, "chats/channels")
                }
                throw error
            }
    }

    open fun observeChat(chatId: String, uid: String): Flow<Chat?> {
        if (chatId.isBlank() || uid.isBlank()) return flowOf(null)
        ensureCacheScopeForUid(uid)
        val flowKey = "$uid:$chatId"
        val shared = sharedChatFlows.getOrPut(flowKey) {
            db.collection("chats").document(chatId)
                .observeSnapshotsOnBackground(MetadataChanges.INCLUDE) { snapshot ->
                    snapshot.toObject(Chat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(pendingSync = snapshot.metadata.hasPendingWrites())
                        ?.also {
                            if (!snapshot.metadata.hasPendingWrites() && !snapshot.metadata.isFromCache) {
                                recordServerTime(it.updatedAt ?: it.lastMessageAt)
                            }
                            if (cachedSessionUid == uid) {
                                cachedChatsById[it.id] = it
                            }
                        }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.GET, "chats/$chatId")
                    }
                    throw error
                }
                .shareWhileSubscribedResult(
                    scope = repoCacheScope,
                    onErrorEvict = { sharedChatFlows.remove(flowKey) },
                )
        }
        return shared.unwrapResultFlow()
    }

    open suspend fun getChatById(chatId: String): Chat? {
        if (chatId.isBlank()) return null
        return try {
            val uid = requireUserId()
            ensureCacheScopeForUid(uid)
            val snap = FirestoreProvider.getDocumentWithCacheFallback(
                db.collection("chats").document(chatId),
                timeoutMs = 2_000L,
            ) ?: return cachedChatsById[chatId]
            snap.toObject(Chat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.copy(pendingSync = snap.metadata.hasPendingWrites())
                ?.also {
                    if (!snap.metadata.hasPendingWrites() && !snap.metadata.isFromCache) {
                        recordServerTime(it.updatedAt ?: it.lastMessageAt)
                    }
                    if (cachedSessionUid == uid) {
                        cachedChatsById[it.id] = it
                    }
                }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "chats/$chatId")
            null
        }
    }

    open fun observeMessages(
        chatId: String,
        uid: String,
        pageSize: Long = 50L,
        filterByParticipant: Boolean = false,
    ): Flow<List<Message>> {
        if (chatId.isBlank() || uid.isBlank()) return kotlinx.coroutines.flow.flowOf(emptyList())
        ensureCacheScopeForUid(uid)
        val baseCollection = db.collection("chats").document(chatId).collection("messages")
        val query = if (filterByParticipant) {
            baseCollection.whereArrayContains("participantIds", uid)
        } else {
            baseCollection
        }
        return query
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limitToLast(pageSize)
            .observeSnapshotsOnBackground(MetadataChanges.INCLUDE) { snapshot ->
                val nowMillis = System.currentTimeMillis()
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        Message::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.copy(pendingSync = doc.metadata.hasPendingWrites())
                }
                    .also { list ->
                        if (!snapshot.metadata.hasPendingWrites() && !snapshot.metadata.isFromCache) {
                            list.lastOrNull()?.createdAt?.let(::recordServerTime)
                        }
                    }
                    .filter { !it.isExpired(nowMillis) }
                    .also { filtered ->
                        if (cachedSessionUid == uid && !filterByParticipant) {
                            cachedMessagesByChatId[chatId] = filtered.takeLast(50)
                        }
                    }
            }
            .catch { error ->
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, "chats/$chatId/messages")
                }
                throw error
            }
    }

    suspend fun fetchOlderMessages(
        chatId: String,
        beforeTimestamp: Timestamp,
        pageSize: Int = 50,
        filterByParticipant: Boolean = false,
    ): Result<MessagePage> {
        if (chatId.isBlank()) {
            return Result.success(MessagePage(emptyList(), null, false))
        }
        return try {
            val uid = requireUserId()
            val baseCollection = db.collection("chats").document(chatId).collection("messages")
            val query = if (filterByParticipant) {
                baseCollection.whereArrayContains("participantIds", uid)
            } else {
                baseCollection
            }
            val snap = FirestoreProvider.getQueryWithCacheFallback(
                query
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .whereLessThan("createdAt", beforeTimestamp)
                    .limit((pageSize + 1).toLong()),
                timeoutMs = 2_200L,
            ) ?: return Result.failure(IllegalStateException("تعذر تحميل الرسائل الأقدم في وضع عدم الاتصال"))
            val nowMillis = System.currentTimeMillis()
            val raw = snap.documents.mapNotNull { doc ->
                doc.toObject(Message::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.copy(pendingSync = doc.metadata.hasPendingWrites())
            }
            val hasMore = raw.size > pageSize
            val pageItems = raw.take(pageSize)
                .filter { !it.isExpired(nowMillis) }
                .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            Result.success(
                MessagePage(
                    messages = pageItems,
                    oldestCreatedAt = pageItems.firstOrNull()?.createdAt,
                    hasMore = hasMore,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "chats/$chatId/messages")
            Result.failure(e)
        }
    }

    suspend fun searchGlobalMessages(chats: List<Chat>, query: String): List<Pair<Chat, Message>> {
        val clean = query.trim().lowercase()
        if (clean.isEmpty()) return emptyList()
        val uid = auth.currentUser?.uid ?: return emptyList()
        val nowMillis = System.currentTimeMillis()
        val results = mutableListOf<Pair<Chat, Message>>()
        chats.take(25).chunked(6).forEach { batch ->
            val batchHits = coroutineScope {
                batch.map { chat ->
                    async {
                        runCatching {
                            val targetQuery = db.collection("chats")
                                .document(chat.id)
                                .collection("messages")
                            val snap = FirestoreProvider.getQueryWithCacheFallback(
                                targetQuery
                                    .orderBy("createdAt", Query.Direction.ASCENDING)
                                    .limitToLast(120L),
                                timeoutMs = 1_500L,
                            )
                            val msgs = snap?.documents?.mapNotNull { doc ->
                                doc.toObject(Message::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                    ?.copy(pendingSync = doc.metadata.hasPendingWrites())
                            }.orEmpty()
                            msgs.filter { msg ->
                                !msg.deleted && !msg.isExpired(nowMillis) && (
                                    msg.text.lowercase().contains(clean) ||
                                        msg.senderName.lowercase().contains(clean) ||
                                        msg.fileName?.lowercase()?.contains(clean) == true ||
                                        msg.pollQuestion?.lowercase()?.contains(clean) == true
                                    )
                            }.map { chat to it }
                        }.getOrDefault(emptyList())
                    }
                }.awaitAll()
            }
            batchHits.forEach { results.addAll(it) }
        }
        return results.sortedByDescending { it.second.createdAt?.toDate()?.time ?: 0L }
    }

    suspend fun getOrCreateDirectChat(
        currentUserName: String,
        peer: DirectoryUser,
        isOnline: Boolean = true,
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val participantIds = listOf(uid, peer.uid).distinct().sorted()
        val chatId = UsernamePolicy.directChatId(uid, peer.uid)
        val path = "chats/$chatId"

        return try {
            val docRef = db.collection("chats").document(chatId)
            val names = mutableMapOf(
                uid to currentUserName.ifBlank { "أنا" }.take(60),
                peer.uid to peer.displayName.ifBlank { "مستخدم وصال" }.take(60),
            )
            val unread = participantIds.associateWith { 0L }
            val payload = mapOf(
                "type" to "DIRECT",
                "title" to "",
                "description" to "",
                "participantIds" to participantIds,
                "participantNames" to names,
                "adminIds" to participantIds,
                "lastMessageText" to "",
                "lastMessageType" to "TEXT",
                "lastMessageSenderId" to uid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to unread,
                "pinnedMessageId" to "",
                "pinnedMessagePreview" to "",
                "typingUsers" to emptyMap<String, Any>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (isOnline) {
                db.runTransaction { transaction ->
                    val existing = transaction.get(docRef)
                    if (!existing.exists()) {
                        transaction.set(docRef, payload)
                    }
                    null
                }.await()
            } else {
                val existing = FirestoreProvider.getDocumentWithCacheFallback(docRef, timeoutMs = 1_500L)
                if (existing == null || !existing.exists()) {
                    awaitTaskOfflineAware(docRef.set(payload), isOnline = false)
                }
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun ensureDirectChatCommittedIfNeeded(chat: Chat) {
        if (chat.resolvedType() != ChatType.DIRECT || chat.id.isBlank()) return
        val docRef = db.collection("chats").document(chat.id)
        val uid = auth.currentUser?.uid ?: return
        val participants = chat.participantIds.ifEmpty { listOf(uid) }.distinct().sorted()
        val unread = participants.associateWith { chat.unreadCounts[it] ?: 0L }
        val payload = mapOf(
            "type" to "DIRECT",
            "title" to "",
            "description" to "",
            "participantIds" to participants,
            "participantNames" to chat.participantNames,
            "adminIds" to (chat.adminIds.ifEmpty { participants }),
            "lastMessageText" to "",
            "lastMessageType" to "TEXT",
            "lastMessageSenderId" to uid,
            "lastMessageAt" to FieldValue.serverTimestamp(),
            "unreadCounts" to unread,
            "pinnedMessageId" to "",
            "pinnedMessagePreview" to "",
            "typingUsers" to emptyMap<String, Any>(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        try {
            db.runTransaction { transaction ->
                val snap = transaction.get(docRef)
                if (!snap.exists()) {
                    transaction.set(docRef, payload)
                }
                null
            }.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("ChatRepository", "ensureDirectChatCommittedIfNeeded failed for ${chat.id}: ${e.localizedMessage}")
        }
    }

    suspend fun createGroupChat(
        currentUserName: String,
        groupTitle: String,
        selectedPeers: List<DirectoryUser>,
        description: String = "",
    ): Result<String> {
        val cleanTitle = groupTitle.trim().take(80)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال اسم للمجموعة"))
        }
        if (selectedPeers.isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى اختيار عضو واحد على الأقل"))
        }
        return try {
            val uid = requireUserId()
            val participantIds = (listOf(uid) + selectedPeers.map { it.uid }).distinct().take(200)
            val names = mutableMapOf(uid to currentUserName.ifBlank { "أنا" }.take(60))
            selectedPeers.forEach { peer ->
                names[peer.uid] = peer.displayName.ifBlank { "مستخدم وصال" }.take(60)
            }
            val unread = participantIds.associateWith { 0L }
            val inviteCode = "GRP_${UUID.randomUUID().toString().replace("-", "").take(10).uppercase()}"
            val docRef = db.collection("chats").document()
            val payload = mapOf(
                "type" to "GROUP",
                "title" to cleanTitle,
                "description" to description.trim().take(240),
                "participantIds" to participantIds,
                "participantNames" to names,
                "adminIds" to listOf(uid),
                "publicChannel" to false,
                "inviteCode" to inviteCode,
                "memberPermissions" to mapOf(
                    "sendMessages" to true,
                    "createPolls" to true,
                    "addMembers" to false,
                ),
                "subscriberCount" to participantIds.size.toLong(),
                "lastMessageText" to "تم إنشاء المجموعة",
                "lastMessageType" to "SYSTEM",
                "lastMessageSenderId" to uid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to unread,
                "pinnedMessageId" to "",
                "pinnedMessagePreview" to "",
                "typingUsers" to emptyMap<String, Any>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val batch = db.batch()
            batch.set(docRef, payload)
            batch.set(
                db.collection("invites").document(inviteCode),
                buildInviteIndexPayload(inviteCode, docRef.id, cleanTitle, "GROUP", uid)
            )
            batch.commit().await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chats")
            Result.failure(e)
        }
    }

    suspend fun createChannel(
        currentUserName: String,
        title: String,
        description: String,
        handle: String,
        publicChannel: Boolean,
    ): Result<String> {
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال اسم للقناة"))
        }
        return try {
            val uid = requireUserId()
            val cleanHandle = handle.trim().lowercase().replace(Regex("[^a-z0-9_]"), "").take(38)
                .ifBlank { "chan_${UUID.randomUUID().toString().take(6)}" }
            val inviteCode = "CHN_${UUID.randomUUID().toString().replace("-", "").take(10).uppercase()}"
            val docRef = db.collection("chats").document()
            val payload = mapOf(
                "type" to "CHANNEL",
                "title" to cleanTitle,
                "description" to description.trim().take(240),
                "participantIds" to listOf(uid),
                "participantNames" to mapOf(uid to currentUserName.ifBlank { "مشرف القناة" }.take(60)),
                "adminIds" to listOf(uid),
                "publicChannel" to publicChannel,
                "channelHandle" to cleanHandle,
                "inviteCode" to inviteCode,
                "subscriberCount" to 1L,
                "lastMessageText" to if (publicChannel) "قناة عامة جديدة على وصال" else "قناة خاصة جديدة على وصال",
                "lastMessageType" to "SYSTEM",
                "lastMessageSenderId" to uid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to mapOf(uid to 0L),
                "pinnedMessageId" to "",
                "pinnedMessagePreview" to "",
                "typingUsers" to emptyMap<String, Any>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val batch = db.batch()
            batch.set(docRef, payload)
            batch.set(
                db.collection("invites").document(inviteCode),
                buildInviteIndexPayload(inviteCode, docRef.id, cleanTitle, "CHANNEL", uid)
            )
            batch.commit().await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chats")
            Result.failure(e)
        }
    }

    private fun buildInviteIndexPayload(
        inviteCode: String,
        chatId: String,
        title: String,
        chatType: String,
        uid: String,
    ): Map<String, Any> = mapOf(
        "chatId" to chatId,
        "chatTitle" to title.take(80),
        "chatType" to chatType,
        "createdBy" to uid,
        "revoked" to false,
        "createdAt" to FieldValue.serverTimestamp(),
    )

    suspend fun subscribeToChannel(chat: Chat, userName: String): Result<String> {
        return try {
            val uid = requireUserId()
            if (uid in chat.participantIds) return Result.success(chat.id)
            if (chat.resolvedType() != ChatType.CHANNEL || !chat.publicChannel) {
                return Result.failure(IllegalStateException("الاشتراك المباشر متاح للقنوات العامة فقط"))
            }
            val safeName = userName.ifBlank { "مشترك" }.take(60)
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "participantIds" to FieldValue.arrayUnion(uid),
                    "participantNames.$uid" to safeName,
                    "unreadCounts.$uid" to 0L,
                    "subscriberCount" to (chat.participantIds.size + 1).coerceAtMost(200).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(chat.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/${chat.id}")
            Result.failure(e)
        }
    }

    suspend fun joinByInviteCode(rawCode: String, userName: String): Result<String> {
        val code = rawCode.trim().substringAfterLast("/").uppercase()
        if (!code.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
            return Result.failure(IllegalArgumentException("رمز الدعوة غير صالح"))
        }
        return try {
            val uid = requireUserId()
            val inviteSnap = db.collection("invites").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("لم يتم العثور على رابط الدعوة أو انتهت صلاحيته"))
            }
            if (inviteSnap.getBoolean("revoked") == true) {
                return Result.failure(IllegalArgumentException("تم إلغاء رابط الدعوة هذا"))
            }
            val expiresAt = inviteSnap.getTimestamp("expiresAt")
            if (expiresAt != null && expiresAt.toDate().time <= System.currentTimeMillis()) {
                return Result.failure(IllegalArgumentException("انتهت صلاحية رابط الدعوة"))
            }
            val maxUses = inviteSnap.getLong("maxUses")
            val chatId = inviteSnap.getString("chatId") ?: return Result.failure(IllegalStateException("دعوة غير صالحة"))
            val chatRef = db.collection("chats").document(chatId)
            val chatSnap = chatRef.get().await()
            val chat = chatSnap.toObject(Chat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("المحادثة غير موجودة"))
            if (uid in chat.participantIds) return Result.success(chatId)
            if (chat.inviteCode != code) {
                return Result.failure(IllegalArgumentException("رمز الدعوة لم يعد سارياً لهذه المحادثة"))
            }
            if (maxUses != null && chat.participantIds.size >= maxUses) {
                return Result.failure(IllegalStateException("بلغ رابط الدعوة الحد الأقصى للاستخدام"))
            }
            val safeName = userName.ifBlank { "عضو جديد" }.take(60)
            val nextSize = (chat.participantIds.size + 1).coerceAtMost(200).toLong()
            val redemptionRef = chatRef.collection("inviteRedemptions").document(uid)
            val batch = db.batch()
            batch.set(
                redemptionRef,
                mapOf(
                    "uid" to uid,
                    "inviteCode" to code,
                    "redeemedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                chatRef,
                mapOf(
                    "participantIds" to FieldValue.arrayUnion(uid),
                    "participantNames.$uid" to safeName,
                    "unreadCounts.$uid" to 0L,
                    "subscriberCount" to nextSize,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "invites/$code")
            Result.failure(e)
        }
    }

    suspend fun leaveChatOrChannel(chat: Chat): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (chat.participantIds.size <= 1) {
                return Result.failure(IllegalArgumentException("أنت العضو الوحيد في هذه المحادثة"))
            }
            val nextIds = chat.participantIds.filterNot { it == uid }
            val nextAdmins = chat.adminIds.filterNot { it == uid }.ifEmpty { listOf(nextIds.first()) }
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "participantIds" to nextIds,
                    "participantNames.$uid" to FieldValue.delete(),
                    "adminIds" to nextAdmins,
                    "unreadCounts.$uid" to FieldValue.delete(),
                    "subscriberCount" to nextIds.size.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/${chat.id}")
            Result.failure(e)
        }
    }

    suspend fun regenerateInviteCode(chat: Chat): Result<String> {
        return try {
            val uid = requireUserId()
            val oldCode = chat.inviteCode?.takeIf { it.isNotBlank() }
            val newCode = "${if (chat.resolvedType() == ChatType.CHANNEL) "CHN" else "GRP"}_${UUID.randomUUID().toString().replace("-", "").take(10).uppercase()}"
            val oldInviteExists = if (oldCode != null) {
                runCatching { db.collection("invites").document(oldCode).get().await().exists() }.getOrDefault(false)
            } else {
                false
            }
            val batch = db.batch()
            batch.update(
                db.collection("chats").document(chat.id),
                mapOf(
                    "inviteCode" to newCode,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (oldCode != null && oldInviteExists) {
                batch.update(
                    db.collection("invites").document(oldCode),
                    mapOf("revoked" to true)
                )
            }
            batch.set(
                db.collection("invites").document(newCode),
                buildInviteIndexPayload(newCode, chat.id, chat.title, chat.type, uid)
            )
            batch.commit().await()
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/${chat.id}")
            Result.failure(e)
        }
    }

    open suspend fun sendMessage(
        chat: Chat,
        senderName: String,
        type: MessageType,
        text: String,
        mediaBase64: String? = null,
        mediaUrl: String? = null,
        storagePath: String? = null,
        uploadStatus: String? = null,
        deliveryStatus: String? = null,
        thumbnailBase64: String? = null,
        thumbnailUrl: String? = null,
        thumbnailStoragePath: String? = null,
        width: Long? = null,
        height: Long? = null,
        fileName: String? = null,
        mimeType: String? = null,
        fileSizeBytes: Long? = null,
        durationMs: Long? = null,
        waveform: List<Long>? = null,
        replyToId: String? = null,
        replyPreview: String? = null,
        forwardedFrom: String? = null,
        pollQuestion: String? = null,
        pollOptions: List<String>? = null,
        pollAnonymous: Boolean? = null,
        pollMultiChoice: Boolean? = null,
        important: Boolean = false,
        ephemeral: Boolean = false,
        locationLat: Double? = null,
        locationLng: Double? = null,
        locationLabel: String? = null,
        expiresAt: Timestamp? = null,
        messageId: String? = null,
        isOnline: Boolean = true,
        requireServerCommit: Boolean = false,
    ): Result<Unit> {
        val cleanText = text.trim().take(4000)
        if (type == MessageType.TEXT && cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("الرسالة فارغة"))
        }
        if (type == MessageType.LOCATION && (locationLat == null || locationLng == null)) {
            return Result.failure(IllegalArgumentException("تعذر تحديد إحداثيات الموقع"))
        }
        if (type == MessageType.AUDIO && !mediaBase64.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("يُمنع حفظ البصمة الصوتية داخل Firestore؛ يجب رفعها إلى التخزين السحابي"))
        }
        if (mediaBase64 != null && mediaBase64.length > 600_000) {
            return Result.failure(IllegalArgumentException("حجم المرفق يتجاوز الحد المسموح"))
        }
        if (fileSizeBytes != null && fileSizeBytes > ChatMediaManager.MAX_CHAT_MEDIA_BYTES) {
            return Result.failure(
                IllegalArgumentException(
                    "حجم الملف (${ChatMediaManager.formatReadableSize(fileSizeBytes)}) يتجاوز الحد الأقصى المسموح به وهو 30 MB"
                )
            )
        }
        val chatId = chat.id
        if (chatId.isBlank()) {
            return Result.failure(IllegalArgumentException("معرف المحادثة غير صالح"))
        }

        return try {
            val uid = requireUserId()
            if (!chat.canPost(uid)) {
                return Result.failure(IllegalStateException("النشر متاح للمشرفين فقط"))
            }
            val baseNowMs = maxOf(System.currentTimeMillis(), maxKnownServerTimeMs)
            val effectiveExpiresAt = expiresAt ?: if (chat.disappearAfterSeconds > 0L) {
                Timestamp(Date(baseNowMs + (chat.disappearAfterSeconds * 1000L).coerceAtLeast(60_000L)))
            } else {
                null
            }
            val chatRef = db.collection("chats").document(chatId)
            val messageRef = if (!messageId.isNullOrBlank()) {
                chatRef.collection("messages").document(messageId)
            } else {
                chatRef.collection("messages").document()
            }
            val messagePayload = mapOf(
                "messageId" to messageRef.id,
                "chatId" to chatId,
                "senderId" to uid,
                "senderName" to senderName.ifBlank { "مستخدم وصال" }.take(60),
                "participantIds" to chat.participantIds,
                "type" to type.name,
                "text" to cleanText,
                "mediaBase64" to mediaBase64?.takeIf { it.isNotBlank() },
                "mediaUrl" to mediaUrl?.takeIf { it.isNotBlank() }?.take(1000),
                "storagePath" to storagePath?.takeIf { it.isNotBlank() }?.take(300),
                "uploadStatus" to uploadStatus?.takeIf { it.isNotBlank() }?.take(32),
                "deliveryStatus" to (deliveryStatus?.takeIf { it.isNotBlank() } ?: "SENT"),
                "thumbnailBase64" to thumbnailBase64?.takeIf { it.isNotBlank() },
                "thumbnailUrl" to thumbnailUrl?.takeIf { it.isNotBlank() }?.take(1000),
                "thumbnailStoragePath" to thumbnailStoragePath?.takeIf { it.isNotBlank() }?.take(300),
                "width" to width?.coerceIn(0L, 20_000L),
                "height" to height?.coerceIn(0L, 20_000L),
                "fileName" to fileName?.take(160),
                "mimeType" to mimeType?.take(100),
                "fileSizeBytes" to fileSizeBytes?.coerceIn(0L, ChatMediaManager.MAX_CHAT_MEDIA_BYTES),
                "durationMs" to durationMs?.let {
                    if (type == MessageType.AUDIO) it.coerceIn(0L, 120_000L) else it.coerceIn(0L, 3_600_000L)
                },
                "waveform" to waveform?.take(64),
                "replyToId" to replyToId?.take(128),
                "replyPreview" to replyPreview?.take(160),
                "forwardedFrom" to forwardedFrom?.take(60),
                "reactions" to emptyMap<String, String>(),
                "pollQuestion" to pollQuestion?.trim()?.take(240),
                "pollOptions" to pollOptions?.map { it.trim().take(80) }?.filter { it.isNotEmpty() }?.take(10),
                "pollVotes" to if (type == MessageType.POLL) emptyMap<String, String>() else null,
                "pollAnonymous" to pollAnonymous,
                "pollMultiChoice" to pollMultiChoice,
                "pollClosed" to if (type == MessageType.POLL) false else null,
                "viewedBy" to if (chat.resolvedType() == ChatType.CHANNEL) listOf(uid) else null,
                "viewCount" to if (chat.resolvedType() == ChatType.CHANNEL) 1L else null,
                "important" to important,
                "ephemeral" to ephemeral,
                "revealedBy" to if (ephemeral) emptyList<String>() else null,
                "locationLat" to locationLat?.coerceIn(-90.0, 90.0),
                "locationLng" to locationLng?.coerceIn(-180.0, 180.0),
                "locationLabel" to locationLabel?.trim()?.take(160),
                "editHistory" to emptyList<String>(),
                "expiresAt" to effectiveExpiresAt,
                "edited" to false,
                "deliveredTo" to listOf(uid),
                "readBy" to listOf(uid),
                "deleted" to false,
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            val previewText = when (type) {
                MessageType.TEXT -> cleanText.take(280)
                MessageType.IMAGE -> if (ephemeral) "✨ صورة للعرض لمرة واحدة" else if (cleanText.isNotEmpty()) "📷 $cleanText".take(280) else "📷 صورة"
                MessageType.VIDEO -> if (ephemeral) "✨ فيديو للعرض لمرة واحدة" else if (cleanText.isNotEmpty()) "🎬 $cleanText".take(280) else "🎬 فيديو"
                MessageType.AUDIO -> if (ephemeral) "✨ رسالة صوتية مؤقتة" else "🎤 رسالة صوتية"
                MessageType.FILE -> "📎 ${fileName ?: "ملف"}".take(280)
                MessageType.POLL -> "📊 استطلاع: ${pollQuestion?.take(200) ?: cleanText}".take(280)
                MessageType.LOCATION -> "📍 ${locationLabel?.take(200) ?: "موقع مشارَك"}".take(280)
                MessageType.SYSTEM -> cleanText.take(280)
            }

            val chatUpdates = mutableMapOf<String, Any>(
                "lastMessageText" to previewText,
                "lastMessageType" to type.name,
                "lastMessageSenderId" to uid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            chat.participantIds.forEach { memberId ->
                if (memberId == uid) {
                    chatUpdates["unreadCounts.$memberId"] = 0L
                } else {
                    chatUpdates["unreadCounts.$memberId"] = FieldValue.increment(1L)
                }
            }

            if (isOnline && chat.resolvedType() == ChatType.DIRECT && chat.pendingSync) {
                ensureDirectChatCommittedIfNeeded(chat)
            }
            suspend fun commitMessageWrite() {
                if (requireServerCommit) {
                    commitIdempotentMessageTransaction(
                        messageRef = messageRef,
                        chatRef = chatRef,
                        messagePayload = messagePayload,
                        chatUpdates = chatUpdates,
                    )
                } else {
                    val batch = db.batch()
                    batch.set(messageRef, messagePayload)
                    batch.update(chatRef, chatUpdates)
                    awaitTaskOfflineAware(batch.commit(), isOnline = isOnline)
                }
            }
            try {
                commitMessageWrite()
            } catch (e: Exception) {
                val fsCode = generateSequence<Throwable>(e) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                    ?.code
                if (
                    isOnline &&
                    chat.resolvedType() == ChatType.DIRECT &&
                    (fsCode == FirebaseFirestoreException.Code.NOT_FOUND ||
                        fsCode == FirebaseFirestoreException.Code.PERMISSION_DENIED)
                ) {
                    ensureDirectChatCommittedIfNeeded(chat)
                    if (requireServerCommit) {
                        commitIdempotentMessageTransaction(
                            messageRef = messageRef,
                            chatRef = chatRef,
                            messagePayload = messagePayload,
                            chatUpdates = chatUpdates,
                        )
                    } else {
                        val retryBatch = db.batch()
                        retryBatch.set(messageRef, messagePayload)
                        retryBatch.update(chatRef, chatUpdates)
                        awaitTaskOfflineAware(retryBatch.commit(), isOnline = true)
                    }
                } else {
                    throw e
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chats/$chatId/messages")
            Result.failure(e)
        }
    }

    /**
     * Atomically writes the message document and updates chat metadata/unreadCounts only if
     * [messageRef] does not already exist on the server, preventing double unreadCount increments
     * on network timeouts or outbox retries.
     */
    internal open suspend fun commitIdempotentMessageTransaction(
        messageRef: com.google.firebase.firestore.DocumentReference,
        chatRef: com.google.firebase.firestore.DocumentReference,
        messagePayload: Map<String, Any?>,
        chatUpdates: Map<String, Any>,
    ): Boolean {
        val committed = withTimeoutOrNull(15_000L) {
            db.runTransaction { transaction ->
                if (transaction.get(messageRef).exists()) {
                    false
                } else {
                    transaction.set(messageRef, messagePayload)
                    transaction.update(chatRef, chatUpdates)
                    true
                }
            }.await()
        }
        return committed ?: throw IOException("انتهت مهلة تأكيد الإرسال من الخادم")
    }

    suspend fun votePoll(
        chatId: String,
        message: Message,
        optionIndex: Int,
        isOnline: Boolean = true,
    ): Result<Unit> {
        if (message.pollClosed || message.deleted) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            val currentVotes = message.pollVotes.toMutableMap()
            val selected = message.voterIndicesFor(uid).toMutableSet()
            if (message.pollMultiChoice) {
                if (!selected.add(optionIndex)) selected.remove(optionIndex)
            } else {
                if (optionIndex in selected) selected.clear() else {
                    selected.clear()
                    selected.add(optionIndex)
                }
            }
            val fieldPath = "pollVotes.$uid"
            val fieldValue: Any = if (selected.isEmpty()) {
                FieldValue.delete()
            } else {
                selected.sorted().joinToString(",").take(32)
            }
            awaitTaskOfflineAware(
                db.collection("chats").document(chatId)
                    .collection("messages").document(message.id)
                    .update(fieldPath, fieldValue),
                isOnline = isOnline,
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun closePoll(chatId: String, messageId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update("pollClosed", true)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun trackChannelPostView(chatId: String, message: Message): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (uid in message.viewedBy || message.id.isBlank()) return Result.success(Unit)
        return try {
            db.collection("chats").document(chatId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "viewedBy" to FieldValue.arrayUnion(uid),
                        "viewCount" to FieldValue.increment(1L),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    suspend fun forwardMessage(
        targetChat: Chat,
        senderName: String,
        original: Message,
    ): Result<Unit> {
        val sanitizedFileSizeBytes = when {
            (original.fileSizeBytes ?: 0L) > 0L -> original.fileSizeBytes
            !original.mediaUrl.isNullOrBlank() && original.resolvedType() in setOf(
                MessageType.IMAGE,
                MessageType.VIDEO,
                MessageType.AUDIO,
                MessageType.FILE,
            ) -> 1L
            else -> original.fileSizeBytes
        }
        val sanitizedDurationMs = if (original.resolvedType() == MessageType.AUDIO) {
            original.durationMs?.coerceIn(0L, 120_000L)
        } else {
            original.durationMs
        }
        return sendMessage(
            chat = targetChat,
            senderName = senderName,
            type = original.resolvedType(),
            text = original.text,
            mediaBase64 = if (original.resolvedType() == MessageType.AUDIO) null else original.mediaBase64,
            mediaUrl = original.mediaUrl,
            storagePath = original.storagePath,
            uploadStatus = original.uploadStatus,
            deliveryStatus = "SENT",
            thumbnailBase64 = original.thumbnailBase64,
            thumbnailUrl = original.thumbnailUrl,
            thumbnailStoragePath = original.thumbnailStoragePath,
            width = original.width,
            height = original.height,
            fileName = original.fileName,
            mimeType = original.mimeType,
            fileSizeBytes = sanitizedFileSizeBytes,
            durationMs = sanitizedDurationMs,
            waveform = original.waveform,
            forwardedFrom = original.senderName.ifBlank { "مستخدم وصال" }.take(60),
            pollQuestion = original.pollQuestion,
            pollOptions = original.pollOptions,
            pollAnonymous = original.pollAnonymous,
            pollMultiChoice = original.pollMultiChoice,
            locationLat = original.locationLat,
            locationLng = original.locationLng,
            locationLabel = original.locationLabel,
        )
    }

    suspend fun markEphemeralRevealed(chatId: String, message: Message): Result<Unit> {
        if (!message.ephemeral || message.id.isBlank()) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            if (uid in message.revealedBy) return Result.success(Unit)
            db.collection("chats").document(chatId)
                .collection("messages").document(message.id)
                .update("revealedBy", FieldValue.arrayUnion(uid))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(
        chatId: String,
        messageId: String,
        currentReactions: Map<String, String>,
        emoji: String,
        isOnline: Boolean = true,
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val fieldValue: Any = if (currentReactions[uid] == emoji) {
                FieldValue.delete()
            } else {
                emoji.take(16)
            }
            awaitTaskOfflineAware(
                db.collection("chats").document(chatId)
                    .collection("messages").document(messageId)
                    .update("reactions.$uid", fieldValue),
                isOnline = isOnline,
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun editTextMessage(
        chatId: String,
        messageId: String,
        newText: String,
        previousText: String = "",
        existingHistory: List<String> = emptyList(),
        isOnline: Boolean = true,
    ): Result<Unit> {
        val cleanText = newText.trim().take(4000)
        if (cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("لا يمكن حفظ رسالة فارغة"))
        }
        return try {
            requireUserId()
            val cleanPrev = previousText.trim().take(350)
            val nextHistory = if (cleanPrev.isNotEmpty() && cleanPrev != cleanText) {
                (existingHistory + cleanPrev).takeLast(10)
            } else {
                existingHistory.takeLast(10)
            }
            awaitTaskOfflineAware(
                db.collection("chats").document(chatId)
                    .collection("messages").document(messageId)
                    .update(
                        mapOf(
                            "text" to cleanText,
                            "edited" to true,
                            "editedAt" to FieldValue.serverTimestamp(),
                            "editHistory" to nextHistory,
                        )
                    ),
                isOnline = isOnline,
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun toggleMessageImportant(
        chatId: String,
        message: Message,
        isOnline: Boolean = true,
    ): Result<Boolean> {
        return try {
            requireUserId()
            val next = !message.important
            awaitTaskOfflineAware(
                db.collection("chats").document(chatId)
                    .collection("messages").document(message.id)
                    .update("important", next),
                isOnline = isOnline,
            )
            Result.success(next)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun updateChatCustomization(
        chatId: String,
        disappearAfterSeconds: Long? = null,
        themePreset: String? = null,
    ): Result<Unit> {
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (disappearAfterSeconds != null) {
                updates["disappearAfterSeconds"] = disappearAfterSeconds.coerceIn(0L, 2_592_000L)
            }
            if (themePreset != null) {
                updates["themePreset"] = themePreset.take(40)
            }
            db.collection("chats").document(chatId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun pinMessage(
        chatId: String,
        messageId: String,
        preview: String,
        isOnline: Boolean = true,
    ): Result<Unit> {
        return try {
            requireUserId()
            awaitTaskOfflineAware(
                db.collection("chats").document(chatId)
                    .update(
                        mapOf(
                            "pinnedMessageId" to messageId.take(128),
                            "pinnedMessagePreview" to preview.take(160),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ),
                isOnline = isOnline,
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun unpinMessage(
        chatId: String,
        isOnline: Boolean = true,
    ): Result<Unit> {
        return try {
            requireUserId()
            awaitTaskOfflineAware(
                db.collection("chats").document(chatId)
                    .update(
                        mapOf(
                            "pinnedMessageId" to "",
                            "pinnedMessagePreview" to "",
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ),
                isOnline = isOnline,
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun setTypingStatus(chatId: String, isTyping: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (chatId.isBlank()) return Result.success(Unit)
        return try {
            val value: Any = if (isTyping) FieldValue.serverTimestamp() else FieldValue.delete()
            withTimeoutOrNull(1_200L) {
                db.collection("chats").document(chatId)
                    .update("typingUsers.$uid", value)
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    suspend fun updateGroupDetails(
        chatId: String,
        title: String,
        description: String,
    ): Result<Unit> {
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("الاسم لا يمكن أن يكون فارغاً"))
        }
        return try {
            requireUserId()
            db.collection("chats").document(chatId).update(
                mapOf(
                    "title" to cleanTitle,
                    "description" to description.trim().take(240),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun updateGroupPermissions(
        chatId: String,
        sendMessages: Boolean,
        createPolls: Boolean,
        addMembers: Boolean,
    ): Result<Unit> {
        return try {
            requireUserId()
            db.collection("chats").document(chatId).update(
                mapOf(
                    "memberPermissions" to mapOf(
                        "sendMessages" to sendMessages,
                        "createPolls" to createPolls,
                        "addMembers" to addMembers,
                    ),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun toggleMemberAdmin(chat: Chat, memberId: String): Result<Boolean> {
        return try {
            val uid = requireUserId()
            val isCurrentlyAdmin = memberId in chat.adminIds
            val nextAdmins = if (isCurrentlyAdmin) {
                chat.adminIds.filterNot { it == memberId }.ifEmpty { listOf(uid) }
            } else {
                (chat.adminIds + memberId).distinct().take(30)
            }
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "adminIds" to nextAdmins,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(!isCurrentlyAdmin)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/${chat.id}")
            Result.failure(e)
        }
    }

    suspend fun addGroupMember(chat: Chat, peer: DirectoryUser): Result<Unit> {
        if (peer.uid in chat.participantIds) return Result.success(Unit)
        if (chat.participantIds.size >= 200) {
            return Result.failure(IllegalArgumentException("وصلت للحد الأقصى للأعضاء"))
        }
        return try {
            requireUserId()
            val nextIds = (chat.participantIds + peer.uid).distinct().take(200)
            val nextNames = chat.participantNames.toMutableMap().apply {
                put(peer.uid, peer.displayName.ifBlank { "مستخدم وصال" }.take(60))
            }
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "participantIds" to nextIds,
                    "participantNames" to nextNames,
                    "subscriberCount" to nextIds.size.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/${chat.id}")
            Result.failure(e)
        }
    }

    suspend fun removeGroupMember(chat: Chat, memberId: String): Result<Unit> {
        if (chat.participantIds.size <= 1) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            if (memberId == uid) {
                return Result.failure(IllegalArgumentException("لا يمكن إزالة نفسك هنا"))
            }
            val nextIds = chat.participantIds.filterNot { it == memberId }
            val nextNames = chat.participantNames.toMutableMap().apply { remove(memberId) }
            val nextAdmins = chat.adminIds.filterNot { it == memberId }.ifEmpty { listOf(uid) }
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "participantIds" to nextIds,
                    "participantNames" to nextNames,
                    "adminIds" to nextAdmins,
                    "subscriberCount" to nextIds.size.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/${chat.id}")
            Result.failure(e)
        }
    }

    open suspend fun markChatAsRead(
        chat: Chat,
        unreadMessages: List<Message>,
        sendReadReceipts: Boolean = true,
    ): Result<Unit> {
        val chatId = chat.id
        if (chatId.isBlank()) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            if (uid !in chat.participantIds) {
                return Result.success(Unit)
            }
            if (chat.unreadCountFor(uid) > 0) {
                withTimeoutOrNull(1_200L) {
                    db.collection("chats").document(chatId).update(
                        mapOf(
                            "unreadCounts.$uid" to 0L,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            if (sendReadReceipts) {
                val toMark = unreadMessages
                    .filter { uid !in it.readBy && it.id.isNotBlank() }
                    .take(30)
                if (toMark.isNotEmpty()) {
                    val col = db.collection("chats").document(chatId).collection("messages")
                    val batch = db.batch()
                    toMark.forEach { msg ->
                        batch.update(
                            col.document(msg.id),
                            mapOf(
                                "deliveredTo" to FieldValue.arrayUnion(uid),
                                "readBy" to FieldValue.arrayUnion(uid),
                            )
                        )
                    }
                    withTimeoutOrNull(1_200L) {
                        batch.commit().await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!FirestoreProvider.isOfflineOrTransient(e)) {
                handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId")
            }
            Result.failure(e)
        }
    }

    open suspend fun markMessagesDelivered(
        chatId: String,
        messages: List<Message>,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (chatId.isBlank()) return Result.success(Unit)
        val pending = messages.filter { msg ->
            msg.id.isNotBlank() &&
                !msg.deleted &&
                msg.senderId != uid &&
                uid !in msg.deliveredTo &&
                (msg.participantIds.isEmpty() || uid in msg.participantIds)
        }.take(25)
        if (pending.isEmpty()) return Result.success(Unit)
        return try {
            val batch = db.batch()
            val col = db.collection("chats").document(chatId).collection("messages")
            pending.forEach { msg ->
                batch.update(col.document(msg.id), "deliveredTo", FieldValue.arrayUnion(uid))
            }
            withTimeoutOrNull(1_200L) {
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    suspend fun softDeleteMessage(
        chatId: String,
        messageId: String,
        isOnline: Boolean = true,
    ): Result<Unit> {
        return try {
            requireUserId()
            val msgRef = db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
            val msgSnap = runCatching {
                FirestoreProvider.getDocumentWithCacheFallback(msgRef, timeoutMs = 1_200L)
            }.getOrNull()
            val existingPath = msgSnap?.getString("storagePath")
            val existingThumbPath = msgSnap?.getString("thumbnailStoragePath")
            if (isOnline && !existingPath.isNullOrBlank()) {
                runCatching { withTimeoutOrNull(2_000L) { storageRepository.deleteObject(existingPath) } }
            }
            if (isOnline && !existingThumbPath.isNullOrBlank()) {
                runCatching { withTimeoutOrNull(2_000L) { storageRepository.deleteObject(existingThumbPath) } }
            }
            awaitTaskOfflineAware(
                msgRef.update(
                    mapOf(
                        "deleted" to true,
                        "text" to "",
                        "mediaBase64" to "",
                        "mediaUrl" to "",
                        "storagePath" to "",
                        "thumbnailBase64" to "",
                        "thumbnailUrl" to "",
                        "thumbnailStoragePath" to "",
                    )
                ),
                isOnline = isOnline,
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
            Result.failure(e)
        }
    }

    fun observeScheduledMessages(uid: String): Flow<List<ScheduledMessage>> = flow {
        val activeUid = auth.currentUser?.uid ?: uid
        if (activeUid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        ensureCacheScopeForUid(activeUid)
        val path = "users/$activeUid/scheduledMessages"
        val shared = sharedScheduledMessagesFlows.computeIfAbsent(activeUid) {
            db.collection("users").document(activeUid).collection("scheduledMessages")
                .observeSnapshotsOnBackground { snapshot ->
                    snapshot.toObjects(
                        ScheduledMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.scheduledForMillis }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
                .shareWhileSubscribedResult(
                    scope = repoCacheScope,
                    onErrorEvict = { sharedScheduledMessagesFlows.remove(activeUid) },
                )
        }
        emitAll(shared.unwrapResultFlow())
    }

    suspend fun scheduleMessage(
        chat: Chat,
        chatTitle: String,
        text: String,
        scheduledForMillis: Long,
        replyToId: String? = null,
        replyPreview: String? = null,
    ): Result<String> {
        val cleanText = text.trim().take(4000)
        if (cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("لا يمكن جدولة رسالة فارغة"))
        }
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("scheduledMessages").document()
            val payload = mapOf(
                "chatId" to chat.id,
                "chatTitle" to chatTitle.ifBlank { "محادثة" }.take(80),
                "text" to cleanText,
                "type" to "TEXT",
                "scheduledForMillis" to scheduledForMillis,
                "status" to "PENDING",
                "replyToId" to replyToId?.take(128),
                "replyPreview" to replyPreview?.take(160),
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/scheduledMessages")
            Result.failure(e)
        }
    }

    suspend fun updateScheduledStatus(scheduledId: String, status: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid)
                .collection("scheduledMessages").document(scheduledId)
                .update("status", status)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$scheduledId")
            Result.failure(e)
        }
    }

    suspend fun deleteScheduledMessage(scheduledId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid)
                .collection("scheduledMessages").document(scheduledId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/scheduledMessages/$scheduledId")
            Result.failure(e)
        }
    }

    suspend fun dispatchDueScheduledMessages(chats: List<Chat>, senderName: String): Int {
        val uid = auth.currentUser?.uid ?: return 0
        val now = System.currentTimeMillis()
        val pending = runCatching {
            db.collection("users").document(uid).collection("scheduledMessages")
                .whereEqualTo("status", "PENDING")
                .get()
                .await()
                .toObjects(ScheduledMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.getOrNull() ?: return 0

        val chatMap = chats.associateBy { it.id }.toMutableMap()
        var dispatched = 0
        pending.filter { it.scheduledForMillis <= now }.forEach { item ->
            val targetChat = chatMap[item.chatId] ?: getChatById(item.chatId)?.also {
                chatMap[it.id] = it
            } ?: return@forEach
            sendMessage(
                chat = targetChat,
                senderName = senderName,
                type = MessageType.TEXT,
                text = item.text,
                replyToId = item.replyToId,
                replyPreview = item.replyPreview,
            ).onSuccess {
                updateScheduledStatus(item.id, "SENT")
                dispatched++
            }
        }
        return dispatched
    }

    fun observeGroupActivities(chatId: String, uid: String): Flow<List<GroupActivity>> = flow {
        val activeUid = auth.currentUser?.uid ?: uid
        if (chatId.isBlank() || activeUid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "chats/$chatId/activities"
        emitAll(
            db.collection("chats").document(chatId).collection("activities")
                .whereArrayContains("participantIds", activeUid)
                .observeSnapshotsOnBackground { snapshot ->
                    snapshot.toObjects(
                        GroupActivity::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createGroupActivity(
        chat: Chat,
        creatorName: String,
        type: GroupActivityType,
        title: String,
        description: String,
        scheduledAtMillis: Long = 0L,
    ): Result<String> {
        val cleanTitle = title.trim().take(100)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال عنوان للنشاط"))
        }
        return try {
            val uid = requireUserId()
            val docRef = db.collection("chats").document(chat.id).collection("activities").document()
            val payload = mapOf(
                "chatId" to chat.id,
                "creatorId" to uid,
                "creatorName" to creatorName.ifBlank { "عضو" }.take(60),
                "participantIds" to chat.participantIds.take(200),
                "type" to type.name,
                "title" to cleanTitle,
                "description" to description.trim().take(400),
                "scheduledAtMillis" to scheduledAtMillis.coerceAtLeast(0L),
                "rsvps" to if (type == GroupActivityType.EVENT) mapOf(uid to RsvpResponse.GOING.name) else emptyMap(),
                "completedBy" to emptyList<String>(),
                "completed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chats/${chat.id}/activities")
            Result.failure(e)
        }
    }

    suspend fun rsvpGroupActivity(
        chatId: String,
        activity: GroupActivity,
        response: RsvpResponse,
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val nextRsvps = activity.rsvps.toMutableMap()
            nextRsvps[uid] = response.name
            db.collection("chats").document(chatId)
                .collection("activities").document(activity.id)
                .update("rsvps", nextRsvps)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/activities/${activity.id}")
            Result.failure(e)
        }
    }

    suspend fun toggleGroupActivityTask(
        chatId: String,
        activity: GroupActivity,
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val nextCompleted = !activity.completed
            val nextCompletedBy = if (nextCompleted) {
                (activity.completedBy + uid).distinct().take(200)
            } else {
                activity.completedBy.filterNot { it == uid }
            }
            db.collection("chats").document(chatId)
                .collection("activities").document(activity.id)
                .update(
                    mapOf(
                        "completed" to nextCompleted,
                        "completedBy" to nextCompletedBy,
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/activities/${activity.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteGroupActivity(chatId: String, activityId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("chats").document(chatId)
                .collection("activities").document(activityId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "chats/$chatId/activities/$activityId")
            Result.failure(e)
        }
    }

    // --- Persistent Outbox Queue (Firestore-backed + WorkManager Retries) ---

    open fun observeChatOutboxMessages(chatId: String, uid: String): Flow<List<OutboxMessage>> = flow {
        val activeUid = auth.currentUser?.uid ?: uid
        val path = "users/$activeUid/outboxMessages"
        emitAll(
            db.collection("users").document(activeUid).collection("outboxMessages")
                .whereEqualTo("chatId", chatId)
                .observeSnapshotsOnBackground(MetadataChanges.INCLUDE) { snapshot ->
                    snapshot.toObjects(
                        OutboxMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .filter { it.resolvedStatus() != OutboxStatus.SENT }
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    open fun observePendingOutboxMessages(uid: String): Flow<List<OutboxMessage>> = flow {
        val activeUid = auth.currentUser?.uid ?: uid
        if (activeUid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        ensureCacheScopeForUid(activeUid)
        val path = "users/$activeUid/outboxMessages"
        val shared = sharedPendingOutboxFlows.computeIfAbsent(activeUid) {
            db.collection("users").document(activeUid).collection("outboxMessages")
                .whereIn("status", listOf(OutboxStatus.QUEUED.name, OutboxStatus.SENDING.name))
                .observeSnapshotsOnBackground { snapshot ->
                    snapshot.toObjects(
                        OutboxMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    if (auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
                .shareWhileSubscribedResult(
                    scope = repoCacheScope,
                    onErrorEvict = { sharedPendingOutboxFlows.remove(activeUid) },
                )
        }
        emitAll(shared.unwrapResultFlow())
    }

    private fun buildOutboxFirestorePayload(
        chatId: String,
        chatTitle: String,
        type: MessageType,
        text: String,
        mediaBase64: String? = null,
        mediaUrl: String? = null,
        storagePath: String? = null,
        localFilePath: String? = null,
        thumbnailBase64: String? = null,
        thumbnailUrl: String? = null,
        thumbnailStoragePath: String? = null,
        localThumbnailPath: String? = null,
        width: Long? = null,
        height: Long? = null,
        fileName: String? = null,
        mimeType: String? = null,
        fileSizeBytes: Long? = null,
        durationMs: Long? = null,
        waveform: List<Long>? = null,
        replyToId: String? = null,
        replyPreview: String? = null,
        forwardedFrom: String? = null,
        pollQuestion: String? = null,
        pollOptions: List<String>? = null,
        pollAnonymous: Boolean? = null,
        pollMultiChoice: Boolean? = null,
        important: Boolean = false,
        ephemeral: Boolean = false,
        locationLat: Double? = null,
        locationLng: Double? = null,
        locationLabel: String? = null,
        expiresAtMillis: Long? = null,
        status: OutboxStatus = OutboxStatus.QUEUED,
        retryCount: Long = 0L,
        maxRetries: Long = OutboxMessage.DEFAULT_MAX_RETRIES,
        lastError: String = "",
        nextRetryAtMillis: Long = 0L,
    ): Map<String, Any> {
        val cleanText = text.trim().take(4000)
        val cleanTitle = chatTitle.ifBlank { "محادثة وصال" }.take(80)
        val cleanPollOptions = pollOptions?.map { it.trim().take(80) }?.filter { it.isNotEmpty() }?.take(10)
        val boundedSize = fileSizeBytes?.coerceIn(0L, ChatMediaManager.MAX_CHAT_MEDIA_BYTES)
        val boundedDurationMs = durationMs?.let {
            if (type == MessageType.AUDIO) it.coerceIn(0L, 120_000L) else it.coerceIn(0L, 3_600_000L)
        }
        return mapOf(
            "chatId" to chatId,
            "chatTitle" to cleanTitle,
            "type" to type.name,
            "text" to cleanText,
            "mediaBase64" to mediaBase64?.takeIf { it.isNotBlank() },
            "mediaUrl" to mediaUrl?.takeIf { it.isNotBlank() },
            "storagePath" to storagePath?.takeIf { it.isNotBlank() },
            "localFilePath" to localFilePath?.takeIf { it.isNotBlank() },
            "thumbnailBase64" to thumbnailBase64?.takeIf { it.isNotBlank() },
            "thumbnailUrl" to thumbnailUrl?.takeIf { it.isNotBlank() }?.take(1000),
            "thumbnailStoragePath" to thumbnailStoragePath?.takeIf { it.isNotBlank() }?.take(300),
            "localThumbnailPath" to localThumbnailPath?.takeIf { it.isNotBlank() }?.take(500),
            "width" to width?.coerceIn(0L, 20_000L),
            "height" to height?.coerceIn(0L, 20_000L),
            "fileName" to fileName?.take(160),
            "mimeType" to mimeType?.take(100),
            "fileSizeBytes" to boundedSize,
            "durationMs" to boundedDurationMs,
            "waveform" to waveform?.take(64),
            "replyToId" to replyToId?.take(128),
            "replyPreview" to replyPreview?.take(160),
            "forwardedFrom" to forwardedFrom?.take(60),
            "pollQuestion" to pollQuestion?.trim()?.take(240),
            "pollOptions" to cleanPollOptions,
            "pollAnonymous" to pollAnonymous,
            "pollMultiChoice" to pollMultiChoice,
            "important" to important,
            "ephemeral" to ephemeral,
            "locationLat" to locationLat?.coerceIn(-90.0, 90.0),
            "locationLng" to locationLng?.coerceIn(-180.0, 180.0),
            "locationLabel" to locationLabel?.trim()?.take(160),
            "expiresAtMillis" to expiresAtMillis?.coerceAtLeast(0L),
            "status" to status.name,
            "retryCount" to retryCount.coerceIn(0L, 50L),
            "maxRetries" to maxRetries.coerceIn(1L, 50L),
            "lastError" to lastError.take(300),
            "nextRetryAtMillis" to nextRetryAtMillis.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }.mapValues { it.value!! }
    }

    open suspend fun enqueueOutboxMessage(
        chatId: String,
        chatTitle: String,
        type: MessageType,
        text: String,
        mediaBase64: String? = null,
        mediaUrl: String? = null,
        storagePath: String? = null,
        localFilePath: String? = null,
        thumbnailBase64: String? = null,
        thumbnailUrl: String? = null,
        thumbnailStoragePath: String? = null,
        localThumbnailPath: String? = null,
        width: Long? = null,
        height: Long? = null,
        fileName: String? = null,
        mimeType: String? = null,
        fileSizeBytes: Long? = null,
        durationMs: Long? = null,
        waveform: List<Long>? = null,
        replyToId: String? = null,
        replyPreview: String? = null,
        forwardedFrom: String? = null,
        pollQuestion: String? = null,
        pollOptions: List<String>? = null,
        pollAnonymous: Boolean? = null,
        pollMultiChoice: Boolean? = null,
        important: Boolean = false,
        ephemeral: Boolean = false,
        locationLat: Double? = null,
        locationLng: Double? = null,
        locationLabel: String? = null,
        expiresAtMillis: Long? = null,
        outboxIdOverride: String? = null,
    ): Result<OutboxMessage> {
        val cleanText = text.trim().take(4000)
        if (type == MessageType.TEXT && cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("الرسالة فارغة"))
        }
        if (type == MessageType.LOCATION && (locationLat == null || locationLng == null)) {
            return Result.failure(IllegalArgumentException("تعذر تحديد إحداثيات الموقع"))
        }
        if (type == MessageType.AUDIO && !mediaBase64.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("يُمنع حفظ البصمة الصوتية داخل Firestore؛ يجب رفعها إلى التخزين السحابي"))
        }
        if (type == MessageType.AUDIO && localFilePath.isNullOrBlank() && mediaUrl.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("ملف الرسالة الصوتية غير متاح؛ يرجى إعادة التسجيل"))
        }
        if (mediaBase64 != null && mediaBase64.length > 600_000) {
            return Result.failure(IllegalArgumentException("حجم المرفق يتجاوز الحد المسموح"))
        }
        if (fileSizeBytes != null && fileSizeBytes > ChatMediaManager.MAX_CHAT_MEDIA_BYTES) {
            return Result.failure(
                IllegalArgumentException(
                    "حجم الملف (${ChatMediaManager.formatReadableSize(fileSizeBytes)}) يتجاوز الحد الأقصى المسموح به وهو 30 MB"
                )
            )
        }
        if (chatId.isBlank()) {
            return Result.failure(IllegalArgumentException("معرف المحادثة غير صالح"))
        }

        return try {
            val uid = requireUserId()
            val outboxId = outboxIdOverride?.takeIf { it.isNotBlank() }
                ?: "out_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val docRef = db.collection("users").document(uid).collection("outboxMessages").document(outboxId)
            val cleanTitle = chatTitle.ifBlank { "محادثة وصال" }.take(80)
            val cleanPollOptions = pollOptions?.map { it.trim().take(80) }?.filter { it.isNotEmpty() }?.take(10)
            val boundedSize = fileSizeBytes?.coerceIn(0L, ChatMediaManager.MAX_CHAT_MEDIA_BYTES)
            val boundedDurationMs = durationMs?.let {
                if (type == MessageType.AUDIO) it.coerceIn(0L, 120_000L) else it.coerceIn(0L, 3_600_000L)
            }
            val payload = buildOutboxFirestorePayload(
                chatId = chatId,
                chatTitle = cleanTitle,
                type = type,
                text = cleanText,
                mediaBase64 = mediaBase64,
                mediaUrl = mediaUrl,
                storagePath = storagePath,
                localFilePath = localFilePath,
                thumbnailBase64 = thumbnailBase64,
                thumbnailUrl = thumbnailUrl,
                thumbnailStoragePath = thumbnailStoragePath,
                localThumbnailPath = localThumbnailPath,
                width = width,
                height = height,
                fileName = fileName,
                mimeType = mimeType,
                fileSizeBytes = boundedSize,
                durationMs = boundedDurationMs,
                waveform = waveform,
                replyToId = replyToId,
                replyPreview = replyPreview,
                forwardedFrom = forwardedFrom,
                pollQuestion = pollQuestion,
                pollOptions = cleanPollOptions,
                pollAnonymous = pollAnonymous,
                pollMultiChoice = pollMultiChoice,
                important = important,
                ephemeral = ephemeral,
                locationLat = locationLat,
                locationLng = locationLng,
                locationLabel = locationLabel,
                expiresAtMillis = expiresAtMillis,
            )

            val hasMediaFiles = !localFilePath.isNullOrBlank() || !localThumbnailPath.isNullOrBlank()
            withTimeoutOrNull(if (hasMediaFiles) 1_500L else 400L) {
                docRef.set(payload).await()
            }

            Result.success(
                OutboxMessage(
                    id = outboxId,
                    chatId = chatId,
                    chatTitle = cleanTitle,
                    type = type.name,
                    text = cleanText,
                    mediaBase64 = mediaBase64?.takeIf { it.isNotBlank() },
                    mediaUrl = mediaUrl?.takeIf { it.isNotBlank() },
                    storagePath = storagePath?.takeIf { it.isNotBlank() },
                    localFilePath = localFilePath?.takeIf { it.isNotBlank() },
                    thumbnailBase64 = thumbnailBase64?.takeIf { it.isNotBlank() },
                    thumbnailUrl = thumbnailUrl?.takeIf { it.isNotBlank() }?.take(1000),
                    thumbnailStoragePath = thumbnailStoragePath?.takeIf { it.isNotBlank() }?.take(300),
                    localThumbnailPath = localThumbnailPath?.takeIf { it.isNotBlank() }?.take(500),
                    width = width?.coerceIn(0L, 20_000L),
                    height = height?.coerceIn(0L, 20_000L),
                    fileName = fileName?.take(160),
                    mimeType = mimeType?.take(100),
                    fileSizeBytes = boundedSize,
                    durationMs = boundedDurationMs,
                    waveform = waveform?.take(64),
                    replyToId = replyToId?.take(128),
                    replyPreview = replyPreview?.take(160),
                    forwardedFrom = forwardedFrom?.take(60),
                    pollQuestion = pollQuestion?.trim()?.take(240),
                    pollOptions = cleanPollOptions,
                    pollAnonymous = pollAnonymous,
                    pollMultiChoice = pollMultiChoice,
                    important = important,
                    ephemeral = ephemeral,
                    locationLat = locationLat?.coerceIn(-90.0, 90.0),
                    locationLng = locationLng?.coerceIn(-180.0, 180.0),
                    locationLabel = locationLabel?.trim()?.take(160),
                    expiresAtMillis = expiresAtMillis?.coerceAtLeast(0L),
                    status = OutboxStatus.QUEUED.name,
                    retryCount = 0L,
                    maxRetries = OutboxMessage.DEFAULT_MAX_RETRIES,
                    lastError = "",
                    nextRetryAtMillis = 0L,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/outboxMessages")
            Result.failure(e)
        }
    }

    open suspend fun retryOutboxMessageNow(outboxId: String): Result<Unit> {
        cancelledUploadIds.remove(outboxId)
        return try {
            val uid = requireUserId()
            withTimeoutOrNull(800L) {
                db.collection("users").document(uid)
                    .collection("outboxMessages").document(outboxId)
                    .update(
                        mapOf(
                            "status" to OutboxStatus.QUEUED.name,
                            "retryCount" to 0L,
                            "lastError" to "",
                            "nextRetryAtMillis" to 0L,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/outboxMessages/$outboxId")
            Result.failure(e)
        }
    }

    open suspend fun cancelActiveUpload(item: OutboxMessage): Result<Unit> {
        cancelledUploadIds.add(item.id)
        storageRepository.cancelTransfer(item.id)
        val activeJob = activeUploadJobs.remove(item.id)
        activeJob?.cancel()
        // Wait briefly for in-flight dispatch cancellation cleanup to delete any uncommitted
        // Storage blob while the outboxMessages document still exists for media-gate authz.
        withTimeoutOrNull(1_500L) { activeJob?.join() }
        _uploadProgressFlow.update { it - item.id }
        ChatMediaManager.cleanupStagedFiles(item.localFilePath, item.localThumbnailPath)
        withContext(NonCancellable) {
            if (!item.storagePath.isNullOrBlank()) {
                runCatching { storageRepository.deleteObject(item.storagePath) }
            }
            if (!item.thumbnailStoragePath.isNullOrBlank()) {
                runCatching { storageRepository.deleteObject(item.thumbnailStoragePath) }
            }
        }
        return deleteOutboxMessage(item.id)
    }

    open suspend fun deleteOutboxMessage(outboxId: String): Result<Unit> {
        cancelledUploadIds.add(outboxId)
        storageRepository.cancelTransfer(outboxId)
        activeUploadJobs.remove(outboxId)?.cancel()
        _uploadProgressFlow.update { it - outboxId }
        return try {
            val uid = requireUserId()
            withTimeoutOrNull(800L) {
                db.collection("users").document(uid)
                    .collection("outboxMessages").document(outboxId)
                    .delete()
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/outboxMessages/$outboxId")
            Result.failure(e)
        }
    }

    open suspend fun dispatchSingleOutboxItem(
        item: OutboxMessage,
        cachedChat: Chat?,
        senderName: String,
    ): Result<Unit> {
        if (item.id in cancelledUploadIds) {
            return Result.failure(CancellationException("تم إلغاء الإرسال من قبل المستخدم"))
        }
        val uid = resolveAuthUid()
            ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً."))
        val itemMutex = outboxDispatchMutexes.computeIfAbsent(item.id) { Mutex() }
        return try {
            itemMutex.withLock {
                dispatchSingleOutboxItemLocked(item, cachedChat, senderName, uid)
            }
        } finally {
            if (!itemMutex.isLocked) {
                outboxDispatchMutexes.remove(item.id, itemMutex)
            }
        }
    }

    internal open suspend fun checkMessageDeliveredOnServer(
        chatId: String,
        messageId: String,
    ): Result<Boolean>? = withTimeoutOrNull(2_500L) {
        runCatching {
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .get(Source.SERVER)
                .await()
                .exists()
        }
    }

    private suspend fun dispatchSingleOutboxItemLocked(
        item: OutboxMessage,
        cachedChat: Chat?,
        senderName: String,
        uid: String,
    ): Result<Unit> {
        if (item.id in cancelledUploadIds) {
            return Result.failure(CancellationException("تم إلغاء الإرسال من قبل المستخدم"))
        }
        val outboxRef = db.collection("users").document(uid).collection("outboxMessages").document(item.id)

        val targetChat = cachedChat ?: try {
            val snap = db.collection("chats").document(item.chatId).get().await()
            if (!snap.exists()) {
                val err = IllegalStateException("المحادثة غير موجودة")
                markOutboxFailed(outboxRef, item.retryCount + 1, OutboxRetryClassifier.formatArabicFailureReason(err))
                return Result.failure(err)
            }
            snap.toObject(Chat::class.java)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            recordRetryAttempt(outboxRef, item, e)
            return Result.failure(e)
        } ?: return Result.failure(IllegalStateException("تعذر قراءة بيانات المحادثة"))

        val serverCheckResult = checkMessageDeliveredOnServer(targetChat.id, item.id)
        val alreadyDelivered = serverCheckResult?.getOrNull() == true
        if (alreadyDelivered) {
            ChatMediaManager.cleanupStagedFiles(item.localFilePath, item.localThumbnailPath)
            _uploadProgressFlow.update { it - item.id }
            withTimeoutOrNull(800L) { runCatching { outboxRef.delete().await() } }
            return Result.success(Unit)
        }
        val serverCheckError = serverCheckResult?.exceptionOrNull()
        if (serverCheckError != null && !OutboxRetryClassifier.isRetryableFailure(serverCheckError)) {
            recordRetryAttempt(outboxRef, item, serverCheckError)
            return Result.failure(serverCheckError)
        }

        // Ensure newly created direct chats exist on Firestore server before running message batch
        ensureDirectChatCommittedIfNeeded(targetChat)
        val localPath = item.localFilePath?.takeIf { it.isNotBlank() }
        val localThumbPath = item.localThumbnailPath?.takeIf { it.isNotBlank() }
        if (!localPath.isNullOrBlank() || !localThumbPath.isNullOrBlank()) {
            // Ensure only this outbox authorization record exists on Firestore server before
            // media-gate verifies it, without stalling on unrelated pending Firestore writes.
            var outboxVisibleOnServer = withTimeoutOrNull(2_000L) {
                runCatching { outboxRef.get(Source.SERVER).await().exists() }.getOrDefault(false)
            } ?: false
            if (!outboxVisibleOnServer) {
                val outboxCreatePayload = buildOutboxFirestorePayload(
                    chatId = item.chatId,
                    chatTitle = item.chatTitle,
                    type = item.resolvedType(),
                    text = item.text,
                    mediaBase64 = item.mediaBase64,
                    mediaUrl = item.mediaUrl,
                    storagePath = item.storagePath,
                    localFilePath = item.localFilePath,
                    thumbnailBase64 = item.thumbnailBase64,
                    thumbnailUrl = item.thumbnailUrl,
                    thumbnailStoragePath = item.thumbnailStoragePath,
                    localThumbnailPath = item.localThumbnailPath,
                    width = item.width,
                    height = item.height,
                    fileName = item.fileName,
                    mimeType = item.mimeType,
                    fileSizeBytes = item.fileSizeBytes,
                    durationMs = item.durationMs,
                    waveform = item.waveform,
                    replyToId = item.replyToId,
                    replyPreview = item.replyPreview,
                    forwardedFrom = item.forwardedFrom,
                    pollQuestion = item.pollQuestion,
                    pollOptions = item.pollOptions,
                    pollAnonymous = item.pollAnonymous,
                    pollMultiChoice = item.pollMultiChoice,
                    important = item.important,
                    ephemeral = item.ephemeral,
                    locationLat = item.locationLat,
                    locationLng = item.locationLng,
                    locationLabel = item.locationLabel,
                    expiresAtMillis = item.expiresAtMillis,
                    status = item.resolvedStatus(),
                    retryCount = item.retryCount,
                    maxRetries = item.maxRetries,
                    lastError = item.lastError,
                    nextRetryAtMillis = item.nextRetryAtMillis,
                )
                withTimeoutOrNull(3_000L) {
                    runCatching { outboxRef.set(outboxCreatePayload).await() }
                }
                outboxVisibleOnServer = withTimeoutOrNull(2_000L) {
                    runCatching { outboxRef.get(Source.SERVER).await().exists() }.getOrDefault(false)
                } ?: false
            }
            if (!outboxVisibleOnServer) {
                Log.w("ChatRepository", "Outbox item ${item.id} not yet confirmed on server before media-gate handshake")
            }
        }

        var resolvedMediaBase64 = item.mediaBase64?.takeIf { it.isNotBlank() }
        var resolvedMediaUrl = item.mediaUrl?.takeIf { it.isNotBlank() }
        var resolvedStoragePath = item.storagePath?.takeIf { it.isNotBlank() }
        var resolvedThumbUrl = item.thumbnailUrl?.takeIf { it.isNotBlank() }
        var resolvedThumbStoragePath = item.thumbnailStoragePath?.takeIf { it.isNotBlank() }
        var resolvedUploadStatus = if (resolvedMediaUrl != null) "UPLOADED" else null
        var authoritativeFileSize = item.fileSizeBytes
        val msgType = item.resolvedType()

        if (msgType == MessageType.AUDIO && resolvedMediaUrl == null) {
            if (localPath == null) {
                val missingErr = IllegalStateException("ملف الصوت المؤقت غير موجود، يرجى إعادة التسجيل")
                markOutboxFailed(outboxRef, item.retryCount + 1, missingErr.message ?: "تعذر رفع الصوت")
                return Result.failure(missingErr)
            }
            val localFile = File(localPath)
            if (!localFile.exists() || localFile.length() <= 0L) {
                val missingErr = IllegalStateException("ملف الصوت المؤقت غير موجود، يرجى إعادة التسجيل")
                markOutboxFailed(outboxRef, item.retryCount + 1, missingErr.message ?: "تعذر رفع الصوت")
                return Result.failure(missingErr)
            }
            val actualBytes = localFile.length()
            authoritativeFileSize = actualBytes
            if (actualBytes > 10L * 1024L * 1024L) {
                val sizeErr = IllegalArgumentException("حجم الرسالة الصوتية يتجاوز الحد الأقصى المسموح به (10 MB)")
                markOutboxFailed(outboxRef, item.retryCount + 1, sizeErr.message ?: "تجاوز حد الحجم")
                return Result.failure(sizeErr)
            }
            if ((item.durationMs ?: 0L) > 120_000L) {
                val durationErr = IllegalArgumentException("الحد الأقصى لمدة الرسالة الصوتية دقيقتان (02:00)")
                markOutboxFailed(outboxRef, item.retryCount + 1, durationErr.message ?: "تجاوز المدة القصوى")
                return Result.failure(durationErr)
            }
            try {
                val path = resolvedStoragePath ?: "voice_messages/${targetChat.id}/${item.id}.m4a"
                val mime = item.mimeType?.takeIf { it.isNotBlank() } ?: "audio/mp4"
                _uploadProgressFlow.update {
                    it + (item.id to MediaUploadProgress.handshake(item.id, actualBytes, "جارٍ تجهيز رفع البصمة الصوتية…"))
                }
                activeUploadJobs[item.id] = kotlin.coroutines.coroutineContext.job
                val uploadResult = try {
                    storageRepository.uploadFile(
                        storagePath = path,
                        file = localFile,
                        contentType = mime,
                        durationMs = item.durationMs?.takeIf { it > 0L },
                        operationId = item.id,
                        chatId = targetChat.id,
                        messageId = item.id,
                        onPhaseChange = { phase ->
                            when (phase) {
                                com.example.data.media.UploadPhase.HANDSHAKE -> _uploadProgressFlow.update {
                                    it + (item.id to MediaUploadProgress.handshake(item.id, actualBytes, "جارٍ تجهيز رفع البصمة الصوتية…"))
                                }
                                com.example.data.media.UploadPhase.FINALIZING -> _uploadProgressFlow.update {
                                    it + (item.id to MediaUploadProgress.finalizing(item.id, actualBytes, "جارٍ تأكيد إرسال الصوت…"))
                                }
                                else -> Unit
                            }
                        },
                        onProgress = { uploaded, total ->
                            val safeTotal = total.takeIf { it > 0L } ?: actualBytes
                            _uploadProgressFlow.update {
                                it + (item.id to MediaUploadProgress.uploading(item.id, uploaded, safeTotal, "جارٍ رفع البصمة الصوتية…"))
                            }
                        },
                    ).getOrThrow()
                } finally {
                    activeUploadJobs.remove(item.id)
                }
                if (item.id in cancelledUploadIds) {
                    withContext(NonCancellable) {
                        runCatching { storageRepository.deleteObject(uploadResult.storagePath) }
                    }
                    throw CancellationException("تم إلغاء رفع البصمة الصوتية")
                }
                resolvedMediaUrl = uploadResult.mediaUrl
                resolvedStoragePath = uploadResult.storagePath
                resolvedMediaBase64 = null
                resolvedUploadStatus = "UPLOADED"
                withTimeoutOrNull(800L) {
                    runCatching {
                        outboxRef.update(
                            mapOf(
                                "mediaUrl" to resolvedMediaUrl,
                                "storagePath" to resolvedStoragePath,
                                "fileSizeBytes" to authoritativeFileSize,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    }
                }
            } catch (e: CancellationException) {
                _uploadProgressFlow.update { it - item.id }
                if (item.id !in cancelledUploadIds) {
                    withContext(NonCancellable) {
                        resetOutboxToQueuedAfterCancel(outboxRef)
                    }
                }
                throw e
            } catch (e: Exception) {
                _uploadProgressFlow.update { it - item.id }
                recordRetryAttempt(outboxRef, item, e)
                return Result.failure(e)
            }
        } else if (msgType == MessageType.FILE && resolvedMediaUrl == null && resolvedMediaBase64 == null && localPath != null) {
            val localFile = File(localPath)
            if (!localFile.exists() || localFile.length() <= 0L) {
                val missingErr = IllegalStateException("المستند غير متاح محلياً، يرجى إعادة الاختيار")
                markOutboxFailed(outboxRef, item.retryCount + 1, missingErr.message ?: "المستند غير موجود")
                return Result.failure(missingErr)
            }
            val actualBytes = localFile.length()
            authoritativeFileSize = actualBytes
            if (actualBytes > ChatMediaManager.MAX_CHAT_MEDIA_BYTES) {
                val limitErr = IllegalArgumentException(
                    "حجم الملف (${ChatMediaManager.formatReadableSize(actualBytes)}) يتجاوز الحد الأقصى المسموح به وهو 30 MB"
                )
                markOutboxFailed(outboxRef, item.retryCount + 1, limitErr.message ?: "تجاوز الحد الأقصى 30 MB")
                return Result.failure(limitErr)
            }
            val safeName = ChatMediaManager.sanitizeStorageFileName(item.fileName, item.id, "bin")
            val docPath = resolvedStoragePath ?: "chats/${targetChat.id}/$uid/${item.id}_$safeName"
            val resolvedMime = item.mimeType?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
            try {
                _uploadProgressFlow.update {
                    it + (item.id to MediaUploadProgress.handshake(item.id, actualBytes, "جارٍ تجهيز رفع المستند…"))
                }
                activeUploadJobs[item.id] = kotlin.coroutines.coroutineContext.job
                val uploadResult = try {
                    storageRepository.uploadFile(
                        storagePath = docPath,
                        file = localFile,
                        contentType = resolvedMime,
                        operationId = item.id,
                        chatId = targetChat.id,
                        messageId = item.id,
                        onPhaseChange = { phase ->
                            when (phase) {
                                com.example.data.media.UploadPhase.HANDSHAKE -> _uploadProgressFlow.update {
                                    it + (item.id to MediaUploadProgress.handshake(item.id, actualBytes, "جارٍ تجهيز رفع المستند…"))
                                }
                                com.example.data.media.UploadPhase.FINALIZING -> _uploadProgressFlow.update {
                                    it + (item.id to MediaUploadProgress.finalizing(item.id, actualBytes))
                                }
                                else -> Unit
                            }
                        },
                        onProgress = { uploaded, total ->
                            val safeTotal = total.takeIf { it > 0L } ?: actualBytes
                            _uploadProgressFlow.update {
                                it + (item.id to MediaUploadProgress.uploading(item.id, uploaded, safeTotal, "جارٍ رفع المستند…"))
                            }
                        },
                    ).getOrThrow()
                } finally {
                    activeUploadJobs.remove(item.id)
                }
                if (item.id in cancelledUploadIds) {
                    withContext(NonCancellable) {
                        runCatching { storageRepository.deleteObject(uploadResult.storagePath) }
                    }
                    throw CancellationException("تم إلغاء رفع الملف")
                }
                resolvedMediaUrl = uploadResult.mediaUrl
                resolvedStoragePath = uploadResult.storagePath
                resolvedUploadStatus = "UPLOADED"
                withTimeoutOrNull(800L) {
                    runCatching {
                        outboxRef.update(
                            mapOf(
                                "mediaUrl" to resolvedMediaUrl,
                                "storagePath" to resolvedStoragePath,
                                "fileSizeBytes" to authoritativeFileSize,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    }
                }
            } catch (e: CancellationException) {
                _uploadProgressFlow.update { it - item.id }
                if (item.id !in cancelledUploadIds) {
                    withContext(NonCancellable) {
                        resetOutboxToQueuedAfterCancel(outboxRef)
                    }
                }
                throw e
            } catch (e: Exception) {
                _uploadProgressFlow.update { it - item.id }
                recordRetryAttempt(outboxRef, item, e)
                return Result.failure(e)
            }
        } else if ((msgType == MessageType.IMAGE || msgType == MessageType.VIDEO) && resolvedMediaUrl == null && resolvedMediaBase64 == null && localPath != null) {
            val localFile = File(localPath)
            if (!localFile.exists() || localFile.length() <= 0L) {
                val missingErr = IllegalStateException("ملف الوسائط غير متاح محلياً، يرجى إعادة الاختيار")
                markOutboxFailed(outboxRef, item.retryCount + 1, missingErr.message ?: "ملف الوسائط غير موجود")
                return Result.failure(missingErr)
            }
            val actualBytes = localFile.length()
            authoritativeFileSize = actualBytes
            if (actualBytes > ChatMediaManager.MAX_CHAT_MEDIA_BYTES) {
                val limitErr = IllegalArgumentException(
                    "حجم الملف (${ChatMediaManager.formatReadableSize(actualBytes)}) يتجاوز الحد الأقصى المسموح به وهو 30 MB"
                )
                markOutboxFailed(outboxRef, item.retryCount + 1, limitErr.message ?: "تجاوز الحد الأقصى 30 MB")
                return Result.failure(limitErr)
            }

            val ext = ChatMediaManager.extensionForMime(
                item.mimeType,
                if (msgType == MessageType.VIDEO) com.example.data.media.MediaAttachmentKind.VIDEO
                else com.example.data.media.MediaAttachmentKind.IMAGE,
            )
            val safeFileName = ChatMediaManager.sanitizeStorageFileName(item.fileName, item.id, ext)
            val baseName = safeFileName.substringBeforeLast('.').ifBlank { item.id }
            val mediaPath = resolvedStoragePath ?: "chat_media/${targetChat.id}/${item.id}/$safeFileName"
            val thumbPath = resolvedThumbStoragePath ?: "chat_media/${targetChat.id}/${item.id}/thumb_${baseName}.jpg"

            try {
                // 1) Upload compact JPEG thumbnail first (if present and not yet uploaded)
                if (resolvedThumbUrl == null && localThumbPath != null) {
                    val thumbFile = File(localThumbPath)
                    if (thumbFile.exists() && thumbFile.length() in 1L..ChatMediaManager.MAX_CHAT_MEDIA_BYTES) {
                        _uploadProgressFlow.update {
                            it + (item.id to MediaUploadProgress.handshake(item.id, actualBytes, "جارٍ تجهيز المعاينة…"))
                        }
                        activeUploadJobs[item.id] = kotlin.coroutines.coroutineContext.job
                        val thumbUpload = try {
                            storageRepository.uploadFile(
                                storagePath = thumbPath,
                                file = thumbFile,
                                contentType = "image/jpeg",
                                operationId = item.id,
                                chatId = targetChat.id,
                                messageId = item.id,
                            ).getOrThrow()
                        } finally {
                            activeUploadJobs.remove(item.id)
                        }
                        if (item.id in cancelledUploadIds) {
                            withContext(NonCancellable) {
                                runCatching { storageRepository.deleteObject(thumbUpload.storagePath) }
                            }
                            throw CancellationException("تم إلغاء رفع المرفق")
                        }
                        resolvedThumbUrl = thumbUpload.mediaUrl
                        resolvedThumbStoragePath = thumbUpload.storagePath
                        withTimeoutOrNull(800L) {
                            runCatching {
                                outboxRef.update(
                                    mapOf(
                                        "thumbnailUrl" to resolvedThumbUrl,
                                        "thumbnailStoragePath" to resolvedThumbStoragePath,
                                        "updatedAt" to FieldValue.serverTimestamp(),
                                    )
                                ).await()
                            }
                        }
                    }
                }

                if (item.id in cancelledUploadIds) {
                    throw CancellationException("تم إلغاء رفع المرفق")
                }

                // 2) Upload main media file with truthful phase + byte progress callbacks
                val resolvedMime = item.mimeType?.takeIf { it.isNotBlank() }
                    ?: if (msgType == MessageType.VIDEO) "video/mp4" else "image/jpeg"

                _uploadProgressFlow.update {
                    it + (item.id to MediaUploadProgress.handshake(item.id, actualBytes, "جارٍ بدء رفع الوسائط…"))
                }
                activeUploadJobs[item.id] = kotlin.coroutines.coroutineContext.job
                val mediaUpload = try {
                    storageRepository.uploadFile(
                        storagePath = mediaPath,
                        file = localFile,
                        contentType = resolvedMime,
                        operationId = item.id,
                        chatId = targetChat.id,
                        messageId = item.id,
                        onPhaseChange = { phase ->
                            when (phase) {
                                com.example.data.media.UploadPhase.HANDSHAKE -> _uploadProgressFlow.update {
                                    it + (item.id to MediaUploadProgress.handshake(item.id, actualBytes, "جارٍ تجهيز رابط الرفع…"))
                                }
                                com.example.data.media.UploadPhase.FINALIZING -> _uploadProgressFlow.update {
                                    it + (item.id to MediaUploadProgress.finalizing(item.id, actualBytes))
                                }
                                else -> Unit
                            }
                        },
                        onProgress = { uploaded, total ->
                            val safeTotal = total.takeIf { it > 0L } ?: actualBytes
                            _uploadProgressFlow.update {
                                it + (item.id to MediaUploadProgress.uploading(item.id, uploaded, safeTotal, "جارٍ رفع الوسائط…"))
                            }
                        },
                    ).getOrThrow()
                } finally {
                    activeUploadJobs.remove(item.id)
                }

                if (item.id in cancelledUploadIds) {
                    withContext(NonCancellable) {
                        runCatching { storageRepository.deleteObject(mediaUpload.storagePath) }
                        if (!resolvedThumbStoragePath.isNullOrBlank()) {
                            runCatching { storageRepository.deleteObject(resolvedThumbStoragePath) }
                        }
                    }
                    throw CancellationException("تم إلغاء رفع المرفق")
                }

                if (mediaUpload.fileSizeBytes <= 0L || mediaUpload.mediaUrl.isBlank()) {
                    throw IllegalStateException("تعذر التحقق من اكتمال رفع الملف إلى التخزين السحابي")
                }

                _uploadProgressFlow.update {
                    it + (item.id to MediaUploadProgress.finalizing(item.id, actualBytes))
                }
                resolvedMediaUrl = mediaUpload.mediaUrl
                resolvedStoragePath = mediaUpload.storagePath
                resolvedUploadStatus = "UPLOADED"

                // Save uploaded URLs on outbox item so retry after transient Firestore failure never re-uploads to Storage
                withTimeoutOrNull(800L) {
                    runCatching {
                        outboxRef.update(
                            mapOf(
                                "mediaUrl" to resolvedMediaUrl,
                                "storagePath" to resolvedStoragePath,
                                "thumbnailUrl" to (resolvedThumbUrl ?: ""),
                                "thumbnailStoragePath" to (resolvedThumbStoragePath ?: ""),
                                "fileSizeBytes" to authoritativeFileSize,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    }
                }
            } catch (e: CancellationException) {
                _uploadProgressFlow.update { it - item.id }
                if (item.id !in cancelledUploadIds) {
                    withContext(NonCancellable) {
                        resetOutboxToQueuedAfterCancel(outboxRef)
                    }
                }
                throw e
            } catch (e: Exception) {
                _uploadProgressFlow.update { it - item.id }
                recordRetryAttempt(outboxRef, item, e)
                return Result.failure(e)
            }
        }

        val sendResult = try {
            sendMessage(
                chat = targetChat,
                senderName = senderName,
                type = msgType,
                text = item.text,
                mediaBase64 = if (msgType == MessageType.AUDIO) null else resolvedMediaBase64,
                mediaUrl = resolvedMediaUrl,
                storagePath = resolvedStoragePath,
                uploadStatus = resolvedUploadStatus,
                deliveryStatus = "SENT",
                thumbnailBase64 = item.thumbnailBase64,
                thumbnailUrl = resolvedThumbUrl,
                thumbnailStoragePath = resolvedThumbStoragePath,
                width = item.width,
                height = item.height,
                fileName = item.fileName,
                mimeType = item.mimeType,
                fileSizeBytes = authoritativeFileSize,
                durationMs = item.durationMs,
                waveform = item.waveform,
                replyToId = item.replyToId,
                replyPreview = item.replyPreview,
                forwardedFrom = item.forwardedFrom,
                pollQuestion = item.pollQuestion,
                pollOptions = item.pollOptions,
                pollAnonymous = item.pollAnonymous,
                pollMultiChoice = item.pollMultiChoice,
                important = item.important,
                ephemeral = item.ephemeral,
                locationLat = item.locationLat,
                locationLng = item.locationLng,
                locationLabel = item.locationLabel,
                expiresAt = item.expiresAtMillis?.takeIf { it > 0L }?.let { Timestamp(Date(it)) },
                messageId = item.id,
                requireServerCommit = true,
            )
        } catch (e: CancellationException) {
            _uploadProgressFlow.update { it - item.id }
            if (item.id !in cancelledUploadIds) {
                withContext(NonCancellable) {
                    resetOutboxToQueuedAfterCancel(outboxRef)
                }
            }
            throw e
        }

        return sendResult.fold(
            onSuccess = {
                _uploadProgressFlow.update { it - item.id }
                if (localPath != null) {
                    val f = File(localPath)
                    if ((msgType == MessageType.IMAGE || msgType == MessageType.VIDEO) && f.exists()) {
                        val ext = ChatMediaManager.extensionForMime(
                            item.mimeType,
                            if (msgType == MessageType.VIDEO) com.example.data.media.MediaAttachmentKind.VIDEO
                            else com.example.data.media.MediaAttachmentKind.IMAGE,
                        )
                        val parentCacheRoot = f.parentFile?.parentFile
                        if (parentCacheRoot != null && f.parentFile?.name == "staged_media") {
                            runCatching {
                                val cacheDir = File(parentCacheRoot, "media_cache").apply { mkdirs() }
                                val dest = File(cacheDir, "msg_${item.id}.$ext")
                                f.copyTo(dest, overwrite = true)
                            }
                        }
                    } else if (msgType == MessageType.AUDIO && f.exists()) {
                        val parentCacheRoot = f.parentFile?.parentFile
                        if (parentCacheRoot != null && f.parentFile?.name in setOf("voice_recordings", "staged_media")) {
                            runCatching {
                                val cacheDir = File(parentCacheRoot, "voice_cache").apply { mkdirs() }
                                val safeKey = item.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                                val dest = File(cacheDir, "$safeKey.m4a")
                                f.copyTo(dest, overwrite = true)
                            }
                        }
                    }
                }
                ChatMediaManager.cleanupStagedFiles(localPath, localThumbPath)
                withTimeoutOrNull(800L) { runCatching { outboxRef.delete().await() } }
                Result.success(Unit)
            },
            onFailure = { err ->
                _uploadProgressFlow.update { it - item.id }
                recordRetryAttempt(outboxRef, item, err)
                Result.failure(err)
            },
        )
    }

    private suspend fun resetOutboxToQueuedAfterCancel(outboxRef: com.google.firebase.firestore.DocumentReference) {
        withTimeoutOrNull(800L) {
            runCatching {
                outboxRef.update(
                    mapOf(
                        "status" to OutboxStatus.QUEUED.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
        }
    }

    open suspend fun processPendingOutbox(
        senderName: String,
        targetOutboxId: String? = null,
    ): OutboxProcessingResult {
        val uid = auth.currentUser?.uid ?: return OutboxProcessingResult()
        val now = System.currentTimeMillis()
        val snap = FirestoreProvider.getQueryWithCacheFallback(
            db.collection("users").document(uid)
                .collection("outboxMessages")
                .whereIn("status", listOf(OutboxStatus.QUEUED.name, OutboxStatus.SENDING.name)),
            timeoutMs = 2_000L,
        ) ?: return OutboxProcessingResult()
        val pendingItems = snap
            .toObjects(OutboxMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.createdAt ?: Timestamp(0, 0) }

        if (pendingItems.isEmpty()) return OutboxProcessingResult()

        val prioritized = if (!targetOutboxId.isNullOrBlank()) {
            val target = pendingItems.filter { it.id == targetOutboxId }
            val rest = pendingItems.filterNot { it.id == targetOutboxId }
            target + rest
        } else {
            pendingItems
        }

        val chatCache = mutableMapOf<String, Chat>()
        var delivered = 0
        var rescheduled = 0
        var failed = 0
        var immediateRetry = false
        var earliestNext: Long? = null

        for (item in prioritized) {
            if (!item.hasRemainingRetries()) {
                val outboxRef = db.collection("users").document(uid).collection("outboxMessages").document(item.id)
                markOutboxFailed(outboxRef, item.retryCount, item.lastError.ifBlank { "تم استنفاد محاولات إعادة الإرسال" })
                failed++
                continue
            }

            if (item.nextRetryAtMillis > now && item.id != targetOutboxId) {
                rescheduled++
                earliestNext = listOfNotNull(earliestNext, item.nextRetryAtMillis).minOrNull()
                continue
            }

            val outboxRef = db.collection("users").document(uid).collection("outboxMessages").document(item.id)
            withTimeoutOrNull(600L) {
                runCatching {
                    outboxRef.update(
                        mapOf(
                            "status" to OutboxStatus.SENDING.name,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }

            val cachedChat = chatCache[item.chatId] ?: getChatById(item.chatId)?.also { chatCache[it.id] = it }
            val result = dispatchSingleOutboxItem(item, cachedChat, senderName)
            if (result.isSuccess) {
                delivered++
            } else {
                val err = result.exceptionOrNull() ?: IllegalStateException("خطأ غير معروف")
                val nextCount = item.retryCount + 1
                if (!OutboxRetryClassifier.isRetryableFailure(err) || nextCount >= item.maxRetries) {
                    failed++
                } else {
                    rescheduled++
                    val backoffMs = OutboxMessage.computeBackoffDelayMillis(item.retryCount.toInt())
                    val nextAt = System.currentTimeMillis() + backoffMs
                    earliestNext = listOfNotNull(earliestNext, nextAt).minOrNull()
                    if (item.retryCount == 0L) {
                        immediateRetry = true
                    }
                }
            }
        }

        return OutboxProcessingResult(
            deliveredCount = delivered,
            rescheduledCount = rescheduled,
            permanentlyFailedCount = failed,
            immediateRetryRecommended = immediateRetry,
            earliestNextRetryAtMillis = earliestNext,
        )
    }

    private suspend fun markOutboxFailed(
        outboxRef: com.google.firebase.firestore.DocumentReference,
        retryCount: Long,
        reason: String,
    ) {
        withTimeoutOrNull(800L) {
            runCatching {
                outboxRef.update(
                    mapOf(
                        "status" to OutboxStatus.FAILED.name,
                        "retryCount" to retryCount.coerceAtMost(50L),
                        "lastError" to reason.take(300),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
        }
    }

    private suspend fun recordRetryAttempt(
        outboxRef: com.google.firebase.firestore.DocumentReference,
        item: OutboxMessage,
        error: Throwable,
    ) {
        val nextCount = item.retryCount + 1
        val reason = OutboxRetryClassifier.formatArabicFailureReason(error).take(300)
        if (!OutboxRetryClassifier.isRetryableFailure(error) || nextCount >= item.maxRetries) {
            markOutboxFailed(outboxRef, nextCount, reason)
            return
        }
        val backoffMs = OutboxMessage.computeBackoffDelayMillis(item.retryCount.toInt())
        val nextRetryAt = System.currentTimeMillis() + backoffMs
        withTimeoutOrNull(800L) {
            runCatching {
                outboxRef.update(
                    mapOf(
                        "status" to OutboxStatus.QUEUED.name,
                        "retryCount" to nextCount.coerceAtMost(50L),
                        "lastError" to reason,
                        "nextRetryAtMillis" to nextRetryAt,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
        }
    }
}

