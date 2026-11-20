package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ChatType {
    DIRECT,
    GROUP,
    CHANNEL;

    companion object {
        fun fromRaw(raw: String?): ChatType =
            entries.firstOrNull { it.name == raw } ?: DIRECT
    }
}

enum class MessageType {
    TEXT,
    IMAGE,
    VIDEO,
    AUDIO,
    FILE,
    POLL,
    SYSTEM;

    companion object {
        fun fromRaw(raw: String?): MessageType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class StatusType {
    IMAGE,
    VIDEO;

    companion object {
        fun fromRaw(raw: String?): StatusType =
            entries.firstOrNull { it.name == raw } ?: IMAGE
    }
}

enum class StoryPrivacy(val labelAr: String, val descriptionAr: String) {
    EVERYONE("الجميع", "يمكن لأي مستخدم في وصال مشاهدة القصة"),
    CONTACTS("جهات الاتصال", "تظهر القصة للمستخدمين في قائمة جهات اتصالك فقط"),
    EXCLUDE("الكل باستثناء…", "إخفاء القصة عن أشخاص محددين"),
    CUSTOM("مخصص", "تحديد من يمكنه مشاهدة القصة فقط");

    companion object {
        fun fromRaw(raw: String?): StoryPrivacy =
            entries.firstOrNull { it.name == raw } ?: EVERYONE
    }
}

enum class VisibilityLevel(val labelAr: String) {
    EVERYONE("الجميع"),
    CONTACTS("جهات الاتصال"),
    NOBODY("لا أحد");

    companion object {
        fun fromRaw(raw: String?): VisibilityLevel =
            entries.firstOrNull { it.name == raw } ?: EVERYONE
    }
}

enum class CallType {
    AUDIO,
    VIDEO;

    companion object {
        fun fromRaw(raw: String?): CallType =
            entries.firstOrNull { it.name == raw } ?: AUDIO
    }
}

enum class CallStatus {
    RINGING,
    ACTIVE,
    ENDED,
    MISSED,
    DECLINED;

    companion object {
        fun fromRaw(raw: String?): CallStatus =
            entries.firstOrNull { it.name == raw } ?: ENDED
    }
}

data class CustomFolder(
    val id: String,
    val name: String,
    val iconKey: String = "FOLDER",
    val chatIds: List<String> = emptyList(),
) {
    fun encode(): String =
        "${id.replace("|", "")}||${name.replace("|", "")}||$iconKey||${chatIds.joinToString(",")}"

    companion object {
        fun decode(raw: String): CustomFolder? {
            val parts = raw.split("||")
            if (parts.size < 2) return null
            val id = parts[0].trim().takeIf { it.isNotEmpty() } ?: return null
            val name = parts[1].trim().takeIf { it.isNotEmpty() } ?: return null
            val iconKey = parts.getOrNull(2)?.ifBlank { "FOLDER" } ?: "FOLDER"
            val chatIds = parts.getOrNull(3)
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?: emptyList()
            return CustomFolder(id = id, name = name, iconKey = iconKey, chatIds = chatIds)
        }
    }
}

@Keep
@IgnoreExtraProperties
data class PrivateUser(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val username: String? = null,
    val email: String? = null,
    val about: String = "",
    val photoUrl: String? = null,
    val photoBase64: String? = null,
    val pinnedChatIds: List<String> = emptyList(),
    val archivedChatIds: List<String> = emptyList(),
    val mutedChatIds: List<String> = emptyList(),
    val blockedUserIds: List<String> = emptyList(),
    val mutedStoryAuthorIds: List<String> = emptyList(),
    val customFolders: List<String> = emptyList(),
    val lastSeenPrivacy: String = "EVERYONE",
    val profilePhotoPrivacy: String = "EVERYONE",
    val storyPrivacyDefault: String = "EVERYONE",
    val storyExcludedIds: List<String> = emptyList(),
    val readReceiptsEnabled: Boolean = true,
    val wallpaperPreset: String = "AURORA_LAVENDER",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun decodedFolders(): List<CustomFolder> = customFolders.mapNotNull { CustomFolder.decode(it) }
    fun resolvedLastSeenPrivacy(): VisibilityLevel = VisibilityLevel.fromRaw(lastSeenPrivacy)
    fun resolvedPhotoPrivacy(): VisibilityLevel = VisibilityLevel.fromRaw(profilePhotoPrivacy)
    fun resolvedStoryPrivacy(): StoryPrivacy = StoryPrivacy.fromRaw(storyPrivacyDefault)
}

@Keep
@IgnoreExtraProperties
data class BackupRecord(
    @DocumentId val id: String = "",
    val accountEmail: String? = null,
    val displayName: String = "",
    val chatCount: Long = 0L,
    val messageCount: Long = 0L,
    val storyCount: Long = 0L,
    val folderCount: Long = 0L,
    val wallpaperPreset: String = "AURORA_LAVENDER",
    val snapshotSummary: String = "",
    val status: String = "COMPLETED",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SessionRecord(
    @DocumentId val id: String = "",
    val deviceName: String = "",
    val platform: String = "",
    val appVersion: String = "",
    val currentSession: Boolean = false,
    val revoked: Boolean = false,
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DirectoryUser(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val searchName: String = "",
    val username: String? = null,
    val searchUsername: String? = null,
    val about: String = "",
    val avatarColorIndex: Long = 0L,
    val photoUrl: String? = null,
    val photoBase64: String? = null,
    val online: Boolean = false,
    val discoverable: Boolean = true,
    val showOnlineStatus: Boolean = true,
    val showPhoto: Boolean = true,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun visiblePhotoBase64(): String? = if (showPhoto) photoBase64?.takeIf { it.isNotBlank() } else null
}

@Keep
@IgnoreExtraProperties
data class Chat(
    @DocumentId val id: String = "",
    val type: String = "DIRECT",
    val title: String = "",
    val description: String? = null,
    val participantIds: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val adminIds: List<String> = emptyList(),
    val publicChannel: Boolean = false,
    val channelHandle: String? = null,
    val inviteCode: String? = null,
    val memberPermissions: Map<String, Boolean> = emptyMap(),
    val subscriberCount: Long = 0L,
    val lastMessageText: String = "",
    val lastMessageType: String = "TEXT",
    val lastMessageSenderId: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val unreadCounts: Map<String, Long> = emptyMap(),
    val pinnedMessageId: String? = null,
    val pinnedMessagePreview: String? = null,
    val typingUsers: Map<String, Timestamp> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun resolvedType(): ChatType = ChatType.fromRaw(type)

    fun resolvedLastMessageType(): MessageType = MessageType.fromRaw(lastMessageType)

    fun displayTitle(
        currentUserId: String,
        directoryMap: Map<String, DirectoryUser> = emptyMap(),
    ): String {
        when (resolvedType()) {
            ChatType.GROUP -> return title.ifBlank { "مجموعة" }
            ChatType.CHANNEL -> return title.ifBlank { "قناة" }
            ChatType.DIRECT -> {
                val otherId = participantIds.firstOrNull { it != currentUserId }
                return if (otherId != null) {
                    directoryMap[otherId]?.displayName?.takeIf { it.isNotBlank() }
                        ?: participantNames[otherId]?.takeIf { it.isNotBlank() }
                        ?: "مستخدم وصال"
                } else {
                    "الرسائل المحفوظة"
                }
            }
        }
    }

    fun peerId(currentUserId: String): String? =
        if (resolvedType() == ChatType.DIRECT) participantIds.firstOrNull { it != currentUserId } else null

    fun unreadCountFor(uid: String): Int =
        (unreadCounts[uid] as? Number)?.toInt() ?: 0

    fun canPost(uid: String): Boolean {
        return when (resolvedType()) {
            ChatType.CHANNEL -> uid in adminIds
            ChatType.GROUP -> if (uid in adminIds) true else memberPermissions["sendMessages"] ?: true
            ChatType.DIRECT -> true
        }
    }

    fun canCreatePoll(uid: String): Boolean {
        return when (resolvedType()) {
            ChatType.CHANNEL -> uid in adminIds
            ChatType.GROUP -> if (uid in adminIds) true else memberPermissions["createPolls"] ?: true
            ChatType.DIRECT -> true
        }
    }

    fun effectiveMemberCount(): Int =
        maxOf(participantIds.size, subscriberCount.toInt())

    fun activeTypingNames(
        currentUserId: String,
        nowMillis: Long = System.currentTimeMillis(),
        directoryMap: Map<String, DirectoryUser> = emptyMap(),
    ): List<String> {
        return typingUsers.entries
            .filter { (uid, ts) ->
                uid != currentUserId && (nowMillis - ts.toDate().time) in -5_000L..6_500L
            }
            .map { (uid, _) ->
                directoryMap[uid]?.displayName?.takeIf { it.isNotBlank() }
                    ?: participantNames[uid]?.takeIf { it.isNotBlank() }
                    ?: "مستخدم"
            }
    }
}

@Keep
@IgnoreExtraProperties
data class Message(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val participantIds: List<String> = emptyList(),
    val type: String = "TEXT",
    val text: String = "",
    val mediaBase64: String? = null,
    val thumbnailBase64: String? = null,
    val fileName: String? = null,
    val mimeType: String? = null,
    val fileSizeBytes: Long? = null,
    val durationMs: Long? = null,
    val waveform: List<Long>? = null,
    val replyToId: String? = null,
    val replyPreview: String? = null,
    val forwardedFrom: String? = null,
    val reactions: Map<String, String> = emptyMap(),
    val pollQuestion: String? = null,
    val pollOptions: List<String> = emptyList(),
    val pollVotes: Map<String, String> = emptyMap(),
    val pollAnonymous: Boolean = false,
    val pollMultiChoice: Boolean = false,
    val pollClosed: Boolean = false,
    val viewedBy: List<String> = emptyList(),
    val viewCount: Long = 0L,
    val edited: Boolean = false,
    val editedAt: Timestamp? = null,
    val readBy: List<String> = emptyList(),
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun resolvedType(): MessageType = MessageType.fromRaw(type)

    fun groupedReactions(): List<Pair<String, Int>> {
        if (reactions.isEmpty()) return emptyList()
        return reactions.values
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }
    }

    fun voterIndicesFor(uid: String): Set<Int> {
        val raw = pollVotes[uid] ?: return emptySet()
        return raw.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
    }

    fun votersForOption(optionIndex: Int): List<String> {
        return pollVotes.entries
            .filter { (_, raw) ->
                raw.split(",").any { it.trim().toIntOrNull() == optionIndex }
            }
            .map { it.key }
    }

    fun totalPollVoters(): Int = pollVotes.count { it.value.isNotBlank() }

    fun effectiveViewCount(): Int = maxOf(viewCount.toInt(), viewedBy.size)
}

@Keep
@IgnoreExtraProperties
data class StatusItem(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorColorIndex: Long = 0L,
    val type: String = "IMAGE",
    val caption: String? = null,
    val mediaBase64: String? = null,
    val thumbnailBase64: String? = null,
    val privacyMode: String = "EVERYONE",
    val allowedViewerIds: List<String> = emptyList(),
    val excludedViewerIds: List<String> = emptyList(),
    val reactions: Map<String, String> = emptyMap(),
    val viewerIds: List<String> = emptyList(),
    val active: Boolean = true,
    val archived: Boolean = false,
    val editedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    val expiresAt: Timestamp? = null,
) {
    fun resolvedType(): StatusType = StatusType.fromRaw(type)
    fun resolvedPrivacy(): StoryPrivacy = StoryPrivacy.fromRaw(privacyMode)

    fun isVisibleTo(viewerUid: String, contactIds: Set<String>): Boolean {
        if (authorId == viewerUid) return true
        if (!active || archived) return false
        return when (resolvedPrivacy()) {
            StoryPrivacy.EVERYONE -> true
            StoryPrivacy.CONTACTS -> authorId in contactIds
            StoryPrivacy.EXCLUDE -> viewerUid !in excludedViewerIds
            StoryPrivacy.CUSTOM -> viewerUid in allowedViewerIds
        }
    }
}

data class AuthorStatusGroup(
    val authorId: String,
    val authorName: String,
    val authorColorIndex: Int,
    val statuses: List<StatusItem>,
    val hasUnseen: Boolean,
    val isMuted: Boolean = false,
    val authorPhotoBase64: String? = null,
)

@Keep
@IgnoreExtraProperties
data class CallRecord(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val calleeId: String = "",
    val calleeName: String = "",
    val participantIds: List<String> = emptyList(),
    val callType: String = "AUDIO",
    val status: String = "RINGING",
    val durationSeconds: Long = 0L,
    val offerSdp: String? = null,
    val answerSdp: String? = null,
    val callerVideoEnabled: Boolean = true,
    val calleeVideoEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun resolvedCallType(): CallType = CallType.fromRaw(callType)
    fun resolvedStatus(): CallStatus = CallStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class IceCandidateSignal(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val participantIds: List<String> = emptyList(),
    val sdpMid: String = "",
    val sdpMLineIndex: Int = 0,
    val candidate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BookmarkedMessage(
    @DocumentId val id: String = "",
    val messageId: String = "",
    val chatId: String = "",
    val chatTitle: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val type: String = "TEXT",
    val previewText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun resolvedType(): MessageType = MessageType.fromRaw(type)
}

enum class AppNotificationType(val labelAr: String) {
    MESSAGE("رسالة"),
    CALL("مكالمة"),
    STORY("قصة"),
    GROUP_INVITE("دعوة"),
    SYSTEM("النظام");

    companion object {
        fun fromRaw(raw: String?): AppNotificationType =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val type: String = "SYSTEM",
    val title: String = "",
    val body: String = "",
    val chatId: String = "",
    val messageId: String = "",
    val peerId: String = "",
    val statusId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    val timestampMillis: Long = 0L,
) {
    fun resolvedType(): AppNotificationType = AppNotificationType.fromRaw(type)
    fun effectiveTimeMillis(): Long = createdAt?.toDate()?.time ?: timestampMillis
}

