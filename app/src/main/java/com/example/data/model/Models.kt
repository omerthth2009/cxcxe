package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface UsernameValidationResult {
    data class Valid(
        val username: String,
        val normalizedUsername: String,
    ) : UsernameValidationResult

    data class Invalid(val message: String) : UsernameValidationResult
}

sealed interface UsernameAvailability {
    data object Idle : UsernameAvailability
    data class Checking(val username: String) : UsernameAvailability
    data class Invalid(val message: String) : UsernameAvailability
    data class OwnCurrent(val username: String, val normalizedUsername: String) : UsernameAvailability
    data class Available(val username: String, val normalizedUsername: String) : UsernameAvailability
    data class Taken(val normalizedUsername: String) : UsernameAvailability
    data class Error(val message: String) : UsernameAvailability
}

sealed interface UsernameLookupState {
    data object Idle : UsernameLookupState
    data class Searching(val normalizedQuery: String) : UsernameLookupState
    data class Found(
        val user: DirectoryUser,
        val normalizedQuery: String,
        val suggestions: List<DirectoryUser> = emptyList(),
    ) : UsernameLookupState
    data class Suggestions(
        val users: List<DirectoryUser>,
        val normalizedQuery: String,
    ) : UsernameLookupState
    data class NotFound(val normalizedQuery: String) : UsernameLookupState
    data class InvalidFormat(val message: String) : UsernameLookupState
    data class Error(val message: String, val lastQuery: String) : UsernameLookupState
}

object UsernamePolicy {
    const val MIN_LENGTH = 3
    const val MAX_LENGTH = 30
    private val ALLOWED_CHARS_REGEX = Regex("^[a-zA-Z0-9_]+$")
    private val HAS_LETTER_REGEX = Regex(".*[a-zA-Z].*")
    val RESERVED_USERNAMES = setOf(
        "admin",
        "administrator",
        "root",
        "system",
        "support",
        "help",
        "wesal",
        "wesalapp",
        "official",
        "staff",
        "moderator",
        "mod",
        "security",
        "info",
        "contact",
        "privacy",
        "terms",
        "null",
        "undefined",
        "api",
        "app",
        "bot",
        "owner",
        "team",
        "service",
        "noreply",
        "anonymous",
        "guest",
        "status",
        "statuses",
        "settings",
    )

    fun normalizeInput(raw: String): String =
        raw.trim().removePrefix("@").trim()

    fun normalizeKey(raw: String): String =
        normalizeInput(raw).lowercase()

    fun isReserved(normalized: String): Boolean =
        normalized.lowercase() in RESERVED_USERNAMES

    fun validate(raw: String): UsernameValidationResult {
        val clean = normalizeInput(raw)
        if (clean.isEmpty()) {
            return UsernameValidationResult.Invalid("يرجى إدخال اسم مستخدم")
        }
        if (clean.any { it.isWhitespace() }) {
            return UsernameValidationResult.Invalid("اسم المستخدم لا يمكن أن يحتوي على مسافات")
        }
        if (clean.length < MIN_LENGTH) {
            return UsernameValidationResult.Invalid("يجب أن يكون اسم المستخدم 3 أحرف على الأقل")
        }
        if (clean.length > MAX_LENGTH) {
            return UsernameValidationResult.Invalid("يجب أن لا يتجاوز اسم المستخدم 30 حرفاً")
        }
        if (!ALLOWED_CHARS_REGEX.matches(clean)) {
            return UsernameValidationResult.Invalid("يُسمح فقط بالأحرف الإنجليزية والأرقام والشرطة السفلية (_)")
        }
        if (!HAS_LETTER_REGEX.matches(clean)) {
            return UsernameValidationResult.Invalid("يجب أن يحتوي اسم المستخدم على حرف إنجليزي واحد على الأقل")
        }
        val normalized = clean.lowercase()
        if (isReserved(normalized)) {
            return UsernameValidationResult.Invalid("اسم المستخدم محجوز للنظام، اختر معرّفاً آخر")
        }
        return UsernameValidationResult.Valid(
            username = clean,
            normalizedUsername = normalized,
        )
    }

    fun looksLikeUsernameQuery(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.startsWith("@")) {
            val clean = trimmed.removePrefix("@").trim()
            return clean.length in 1..MAX_LENGTH && ALLOWED_CHARS_REGEX.matches(clean)
        }
        return trimmed.length in 2..MAX_LENGTH &&
            ALLOWED_CHARS_REGEX.matches(trimmed) &&
            HAS_LETTER_REGEX.matches(trimmed)
    }

    fun looksLikePrefixSearchable(raw: String): Boolean {
        val clean = normalizeKey(raw)
        return clean.length in 2..MAX_LENGTH && ALLOWED_CHARS_REGEX.matches(clean)
    }

    fun directChatId(uid1: String, uid2: String): String {
        val sorted = listOf(uid1.trim(), uid2.trim()).filter { it.isNotEmpty() }.distinct().sorted()
        return if (sorted.size <= 1) "${sorted.firstOrNull().orEmpty()}_self" else sorted.joinToString("_")
    }
}

object EmailPolicy {
    const val MAX_LENGTH = 254
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.\\-%]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")

    fun normalize(raw: String): String = raw.trim().lowercase().take(MAX_LENGTH)

    fun validate(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "يرجى إدخال البريد الإلكتروني"
        if (trimmed.length > MAX_LENGTH) return "البريد الإلكتروني طويل جداً"
        if (!EMAIL_REGEX.matches(trimmed)) return "صيغة البريد الإلكتروني غير صحيحة"
        return null
    }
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
    LOCATION,
    SYSTEM;

    companion object {
        fun fromRaw(raw: String?): MessageType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class PresenceStatus(
    val labelAr: String,
    val badgeEmoji: String,
    val showsOnlineDot: Boolean,
) {
    AVAILABLE("متاح", "🟢", true),
    BUSY("مشغول", "🔴", true),
    STUDYING("أدرس", "📚", true),
    WORKING("أعمل", "💻", true),
    AWAY("بالخارج", "🌙", false),
    INVISIBLE("مخفي", "👻", false);

    companion object {
        fun fromRaw(raw: String?): PresenceStatus = when (raw) {
            "ONLINE" -> AVAILABLE
            "OFFLINE", "RECENTLY" -> AWAY
            else -> entries.firstOrNull { it.name == raw } ?: AVAILABLE
        }
    }
}

enum class GroupActivityType(val labelAr: String, val badgeEmoji: String) {
    EVENT("فعالية", "📅"),
    ANNOUNCEMENT("إعلان", "📢"),
    TASK("مهمة", "✅");

    companion object {
        fun fromRaw(raw: String?): GroupActivityType =
            entries.firstOrNull { it.name == raw } ?: EVENT
    }
}

enum class ProfileThemePreset(
    val labelAr: String,
    val startColorLong: Long,
    val endColorLong: Long,
) {
    DEFAULT("افتراضي أنيق", 0xFF283B70, 0xFF4C6EF5),
    EMERALD_GOLD("زمردي ذهبي", 0xFF047857, 0xFFF59E0B),
    OCEAN_MIST("ضباب المحيط", 0xFF0284C7, 0xFF38BDF8),
    ROSE_QUARTZ("كوارتز وردي", 0xFFBE185D, 0xFFFB7185),
    MIDNIGHT_AURORA("شفق منتصف الليل", 0xFF4338CA, 0xFF0EA5E9);

    companion object {
        fun fromRaw(raw: String?): ProfileThemePreset =
            entries.firstOrNull { it.name == raw } ?: DEFAULT
    }
}

enum class ProfileBadgePreset(
    val labelAr: String,
    val startColorLong: Long,
    val endColorLong: Long,
) {
    NONE("بدون شارة", 0xFF64748B, 0xFF94A3B8),
    VERIFIED_CHECK("موثّق", 0xFF2AABEE, 0xFF0088CC),
    PREMIUM_STAR("نجمة بريميوم", 0xFF8B5CF6, 0xFFEC4899),
    CROWN_GOLD("تاج ملكي", 0xFFFDE047, 0xFFD97706),
    DIAMOND_GEM("جوهرة", 0xFF38BDF8, 0xFF2563EB),
    FLAME_STREAK("شعلة", 0xFFFB923C, 0xFFEF4444),
    HEART_PULSE("قلب", 0xFFF472B6, 0xFFE11D48),
    BOLT_FLASH("برق", 0xFFFACC15, 0xFFEA580C),
    CRESCENT_NIGHT("هلال", 0xFF6366F1, 0xFF14B8A6),
    ROCKET_PRO("صاروخ", 0xFF0EA5E9, 0xFF7C3AED),
    SHIELD_TRUST("درع الأمان", 0xFF34D399, 0xFF047857),
    COFFEE_CHILL("قهوة", 0xFFD97706, 0xFF78350F);

    companion object {
        fun fromRaw(raw: String?): ProfileBadgePreset =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class AvatarFramePreset(
    val labelAr: String,
    val startColorLong: Long,
    val endColorLong: Long,
) {
    CLASSIC("كلاسيكي", 0xFFFFFFFF, 0xFFE2E8F0),
    EMERALD_HALO("هالة زمردية", 0xFF10B981, 0xFF2DD4BF),
    ROYAL_GOLD("ذهبي ملكي", 0xFFF59E0B, 0xFFFDE047),
    TELEGRAM_BLUE("أزرق سماوي", 0xFF2AABEE, 0xFF38BDF8),
    AURORA_PRISM("أورورا قزحي", 0xFF8B5CF6, 0xFFEC4899),
    ROSE_VELVET("مخملي وردي", 0xFFF43F5E, 0xFFFB7185);

    companion object {
        fun fromRaw(raw: String?): AvatarFramePreset =
            entries.firstOrNull { it.name == raw } ?: CLASSIC
    }
}

enum class RsvpResponse(val labelAr: String) {
    GOING("سأحضر"),
    MAYBE("ربما"),
    DECLINED("أعتذر");

    companion object {
        fun fromRaw(raw: String?): RsvpResponse? =
            entries.firstOrNull { it.name == raw }
    }
}

enum class StatusType {
    TEXT,
    IMAGE,
    VIDEO;

    companion object {
        fun fromRaw(raw: String?): StatusType =
            entries.firstOrNull { it.name == raw } ?: IMAGE
    }
}

enum class StatusBackgroundPreset(
    val id: String,
    val labelAr: String,
    val startHex: Long,
    val endHex: Long,
) {
    EMERALD("EMERALD", "زمردي", 0xFF047857, 0xFF0F766E),
    ROYAL_BLUE("ROYAL_BLUE", "أزرق ملكي", 0xFF1D4ED8, 0xFF0369A1),
    AMETHYST("AMETHYST", "بنفسجي", 0xFF6D28D9, 0xFF9333EA),
    SUNSET("SUNSET", "غروب دافئ", 0xFFC2410C, 0xFFBE185D),
    OBSIDIAN("OBSIDIAN", "داكن فاخر", 0xFF1E293B, 0xFF0F172A);

    companion object {
        fun fromId(raw: String?): StatusBackgroundPreset =
            entries.firstOrNull { it.id == raw } ?: EMERALD
    }
}

enum class StoryPrivacy(val labelAr: String, val descriptionAr: String) {
    EVERYONE("الجميع", "يمكن لأي مستخدم في وصال مشاهدة القصة"),
    CONTACTS("جهات الاتصال", "تظهر القصة للمستخدمين في قائمة جهات اتصالك فقط"),
    EXCLUDE("الكل باستثناء…", "إخفاء القصة عن أشخاص محددين"),
    CUSTOM("مخصص", "تحديد من يمكنه مشاهدة القصة فقط");

    companion object {
        fun fromRaw(raw: String?): StoryPrivacy =
            entries.firstOrNull { it.name == raw } ?: CONTACTS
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

enum class CallStatus(val labelAr: String) {
    INITIATING("جارٍ بدء المكالمة…"),
    RINGING("يرن الآن…"),
    ACCEPTED("تم الرد…"),
    CONNECTING("جارٍ الاتصال…"),
    ACTIVE("متصل"),
    REJECTED("مكالمة مرفوضة"),
    DECLINED("مكالمة مرفوضة"),
    MISSED("مكالمة فائتة"),
    CANCELLED("مكالمة ملغاة"),
    ENDED("انتهت المكالمة"),
    FAILED("فشل الاتصال");

    fun isTerminal(): Boolean =
        this == REJECTED ||
            this == DECLINED ||
            this == MISSED ||
            this == CANCELLED ||
            this == ENDED ||
            this == FAILED

    fun isOngoing(): Boolean = !isTerminal()

    fun isMissedOrRejected(): Boolean =
        this == MISSED ||
            this == REJECTED ||
            this == DECLINED ||
            this == CANCELLED ||
            this == FAILED

    fun canTransitionTo(next: CallStatus): Boolean {
        if (isTerminal()) return false
        if (this == next) return true
        return when (this) {
            INITIATING -> next == RINGING ||
                next == CANCELLED ||
                next == FAILED ||
                next == ENDED
            RINGING -> next == ACCEPTED ||
                next == CONNECTING ||
                next == ACTIVE ||
                next == REJECTED ||
                next == DECLINED ||
                next == MISSED ||
                next == CANCELLED ||
                next == ENDED ||
                next == FAILED
            ACCEPTED -> next == CONNECTING ||
                next == ACTIVE ||
                next == ENDED ||
                next == FAILED ||
                next == CANCELLED
            CONNECTING -> next == ACTIVE ||
                next == ENDED ||
                next == FAILED
            ACTIVE -> next == ENDED || next == FAILED
            else -> false
        }
    }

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

@Immutable
@Keep
@IgnoreExtraProperties
data class PrivateUser(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val username: String? = null,
    val normalizedUsername: String? = null,
    val email: String? = null,
    val about: String = "",
    val photoUrl: String? = null,
    val photoBase64: String? = null,
    val pinnedChatIds: List<String> = emptyList(),
    val archivedChatIds: List<String> = emptyList(),
    val mutedChatIds: List<String> = emptyList(),
    val blockedUserIds: List<String> = emptyList(),
    val savedContactIds: List<String> = emptyList(),
    val recentDiscoveredIds: List<String> = emptyList(),
    val mutedStoryAuthorIds: List<String> = emptyList(),
    val customFolders: List<String> = emptyList(),
    val lastSeenPrivacy: String = "EVERYONE",
    val profilePhotoPrivacy: String = "EVERYONE",
    val storyPrivacyDefault: String = "CONTACTS",
    val storyExcludedIds: List<String> = emptyList(),
    val readReceiptsEnabled: Boolean = true,
    val wallpaperPreset: String = "AURORA_LAVENDER",
    val fcmToken: String? = null,
    val onlineStatus: String = "ONLINE",
    val presenceStatus: String = "AVAILABLE",
    val customStatusText: String = "",
    val profileTheme: String = "DEFAULT",
    val profileBadge: String = "NONE",
    val avatarFrame: String = "CLASSIC",
    val profileCoverBase64: String? = null,
    val profileLinks: List<String> = emptyList(),
    @ServerTimestamp val lastSeen: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun hasClaimedUsername(): Boolean =
        !username.isNullOrBlank() && !normalizedUsername.isNullOrBlank()

    fun decodedFolders(): List<CustomFolder> = customFolders.mapNotNull { CustomFolder.decode(it) }
    fun resolvedLastSeenPrivacy(): VisibilityLevel = VisibilityLevel.fromRaw(lastSeenPrivacy)
    fun resolvedPhotoPrivacy(): VisibilityLevel = VisibilityLevel.fromRaw(profilePhotoPrivacy)
    fun resolvedStoryPrivacy(): StoryPrivacy = StoryPrivacy.fromRaw(storyPrivacyDefault)
    fun resolvedPresenceStatus(): PresenceStatus = PresenceStatus.fromRaw(presenceStatus)
    fun resolvedProfileBadge(): ProfileBadgePreset = ProfileBadgePreset.fromRaw(profileBadge)
    fun resolvedAvatarFrame(): AvatarFramePreset = AvatarFramePreset.fromRaw(avatarFrame)
}

data class CachedAuthSession(
    val uid: String = "",
    val displayName: String = "",
    val username: String = "",
    val normalizedUsername: String = "",
    val about: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val profileBadge: String = "NONE",
    val avatarFrame: String = "CLASSIC",
    val profileTheme: String = "DEFAULT",
    val hasClaimedUsername: Boolean = false,
    val providerId: String = "google.com",
    val lastSignedInAtMillis: Long = 0L,
    val lastProfileSyncAtMillis: Long = 0L,
) {
    fun toPrivateUserFallback(): PrivateUser = PrivateUser(
        id = uid,
        uid = uid,
        displayName = displayName.ifBlank { "مستخدم وصال" },
        username = username.takeIf { it.isNotBlank() },
        normalizedUsername = normalizedUsername.takeIf { it.isNotBlank() },
        email = email.takeIf { it.isNotBlank() },
        photoUrl = photoUrl.takeIf { it.isNotBlank() },
        about = about.ifBlank { "متاح على وصال" },
        profileBadge = profileBadge.ifBlank { "NONE" },
        avatarFrame = avatarFrame.ifBlank { "CLASSIC" },
        profileTheme = profileTheme.ifBlank { "DEFAULT" },
    )
}

data class LastBackupMeta(
    val lastBackupMillis: Long = 0L,
    val backupType: String = "MANUAL",
    val chatCount: Long = 0L,
    val messageCount: Long = 0L,
)

data class BackupAppearancePrefs(
    val wallpaperPreset: String = "OBSIDIAN_EMERALD",
    val accentPalette: String = "SOFT_DARK_GLASS",
    val bubbleStyle: String = "GLASS_PILL",
    val fontScale: Float = 1f,
    val notificationTone: String = "SYSTEM_DEFAULT",
)

sealed interface BackupProgressState {
    data object Idle : BackupProgressState
    data class BackingUp(val stepLabel: String, val current: Int = 0, val total: Int = 0) : BackupProgressState
    data class Restoring(val stepLabel: String, val current: Int = 0, val total: Int = 0) : BackupProgressState
    data class Completed(val summary: String) : BackupProgressState
    data class Error(val message: String) : BackupProgressState
}

data class RestoreMergeSummary(
    val mergedChats: Int = 0,
    val restoredOwnMessages: Int = 0,
    val archivedPeerMessages: Int = 0,
    val mergedContacts: Int = 0,
    val mergedFolders: Int = 0,
)

@Keep
@IgnoreExtraProperties
data class BackupRecord(
    @DocumentId val id: String = "",
    val accountEmail: String? = null,
    val displayName: String = "",
    val backupType: String = "MANUAL",
    val chatCount: Long = 0L,
    val messageCount: Long = 0L,
    val contactCount: Long = 0L,
    val storyCount: Long = 0L,
    val folderCount: Long = 0L,
    val chunkCount: Long = 0L,
    val wallpaperPreset: String = "AURORA_LAVENDER",
    val profileBadge: String = "NONE",
    val avatarFrame: String = "CLASSIC",
    val profileTheme: String = "DEFAULT",
    val snapshotSummary: String = "",
    val status: String = "COMPLETED",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BackupChunkRecord(
    @DocumentId val id: String = "",
    val chunkIndex: Long = 0L,
    val itemCount: Long = 0L,
    val payloadJson: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RestoredArchiveMessage(
    @DocumentId val id: String = "",
    val originalMessageId: String = "",
    val chatId: String = "",
    val chatTitle: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val type: String = "TEXT",
    val text: String = "",
    val mediaUrl: String? = null,
    val fileName: String? = null,
    val sentAtMillis: Long = 0L,
    val backupId: String = "",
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

@Immutable
@Keep
@IgnoreExtraProperties
data class DirectoryUser(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val searchName: String = "",
    val username: String? = null,
    val normalizedUsername: String? = null,
    val searchUsername: String? = null,
    val about: String = "",
    val avatarColorIndex: Long = 0L,
    val photoUrl: String? = null,
    val photoBase64: String? = null,
    val online: Boolean = false,
    val presenceStatus: String = "AVAILABLE",
    val customStatusText: String = "",
    val profileTheme: String = "DEFAULT",
    val profileBadge: String = "NONE",
    val avatarFrame: String = "CLASSIC",
    val profileCoverBase64: String? = null,
    val profileLinks: List<String> = emptyList(),
    val discoverable: Boolean = true,
    val showOnlineStatus: Boolean = true,
    val showPhoto: Boolean = true,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun visiblePhotoBase64(): String? = if (showPhoto) photoBase64?.takeIf { it.isNotBlank() } else null
    fun visiblePhotoUrl(): String? = if (showPhoto) photoUrl?.takeIf { it.isNotBlank() } else null
    fun formattedUsername(): String? = username?.takeIf { it.isNotBlank() }?.let { "@$it" }
    fun resolvedPresenceStatus(): PresenceStatus = PresenceStatus.fromRaw(presenceStatus)
    fun visiblePresenceStatus(): PresenceStatus? =
        if (!showOnlineStatus) null else resolvedPresenceStatus().takeIf { it != PresenceStatus.INVISIBLE }
    fun visibleCustomStatusText(): String =
        if (!showOnlineStatus || resolvedPresenceStatus() == PresenceStatus.INVISIBLE) "" else customStatusText.trim()
    fun resolvedProfileBadge(): ProfileBadgePreset = ProfileBadgePreset.fromRaw(profileBadge)
    fun resolvedAvatarFrame(): AvatarFramePreset = AvatarFramePreset.fromRaw(avatarFrame)
}

enum class ContactRequestStatus(val labelAr: String) {
    PENDING("قيد الانتظار"),
    ACCEPTED("مقبول"),
    REJECTED("مرفوض"),
    CANCELLED("ملغى");

    companion object {
        fun fromRaw(raw: String?): ContactRequestStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class ContactRequest(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val fromName: String = "",
    val fromUsername: String? = null,
    val toUid: String = "",
    val toName: String = "",
    val toUsername: String? = null,
    val participantIds: List<String> = emptyList(),
    val status: String = ContactRequestStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun resolvedStatus(): ContactRequestStatus = ContactRequestStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class ContactRecord(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val username: String? = null,
    val normalizedUsername: String? = null,
    val requestId: String? = null,
    @ServerTimestamp val addedAt: Timestamp? = null,
) {
    fun formattedUsername(): String? = username?.takeIf { it.isNotBlank() }?.let { "@$it" }
}

enum class ChatNotifMode(val labelAr: String) {
    ALL("كل الرسائل"),
    MENTIONS("الإشارات فقط"),
    MUTED("مكتوم");

    companion object {
        fun fromRaw(raw: String?): ChatNotifMode =
            entries.firstOrNull { it.name == raw } ?: ALL
    }
}

enum class ChatSortOrder(val labelAr: String) {
    RECENT("الأحدث نشاطاً"),
    UNREAD_FIRST("غير المقروءة أولاً"),
    PINNED_FIRST("المثبتة أولاً"),
    NAME_AZ("الاسم أبجدياً");
}

data class MessageReminder(
    val id: String,
    val chatId: String,
    val chatTitle: String,
    val messageId: String,
    val previewText: String,
    val remindAtMillis: Long,
)

data class InChatSearchFilter(
    val query: String = "",
    val senderUid: String? = null,
    val mediaType: MessageType? = null,
    val importantOnly: Boolean = false,
    val daysWindow: Int? = null,
) {
    val isActive: Boolean
        get() = query.isNotBlank() || senderUid != null || mediaType != null || importantOnly || daysWindow != null
}

enum class NotificationTonePreset(
    val labelAr: String,
    val descriptionAr: String,
    val toneDurationMs: Int,
) {
    SYSTEM_DEFAULT("الافتراضي", "نغمة النظام الافتراضية", 110),
    CRYSTAL_CHIME("رنين الكريستال", "نغمة واضحة ومشرقة", 120),
    SOFT_PULSE("نبضة هادئة", "إيقاع ناعم مريح للعين والأذن", 80),
    AURORA_DROP("قطرة الشفق", "نغمة مائية لطيفة", 140),
    SILENT("صامت", "كتم جميع نغمات التنبيه داخل التطبيق", 0);

    companion object {
        fun fromRaw(raw: String?): NotificationTonePreset =
            entries.firstOrNull { it.name == raw } ?: SYSTEM_DEFAULT
    }
}

@Immutable
data class MessageTranslationUiState(
    val targetLang: String = "العربية",
    val translatedText: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
)

@Immutable
data class VoiceTranscriptUiState(
    val transcript: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
)

sealed interface ScheduleValidationResult {
    data object Valid : ScheduleValidationResult
    data class Invalid(val message: String) : ScheduleValidationResult
}

object ScheduleTimeValidator {
    fun validateFutureTime(
        targetMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        minLeadMillis: Long = 60_000L,
    ): ScheduleValidationResult {
        return if (targetMillis < nowMillis + minLeadMillis) {
            ScheduleValidationResult.Invalid("اختر وقتاً في المستقبل (بعد دقيقة واحدة على الأقل)")
        } else {
            ScheduleValidationResult.Valid
        }
    }
}

@Keep
@IgnoreExtraProperties
data class ScheduledMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val chatTitle: String = "",
    val text: String = "",
    val type: String = "TEXT",
    val scheduledForMillis: Long = 0L,
    val status: String = "PENDING",
    val replyToId: String? = null,
    val replyPreview: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

enum class OutboxStatus(val labelAr: String) {
    QUEUED("في انتظار الشبكة"),
    SENDING("جارٍ الإرسال…"),
    FAILED("تعذر الإرسال"),
    SENT("تم الإرسال");

    companion object {
        fun fromRaw(raw: String?): OutboxStatus =
            entries.firstOrNull { it.name == raw } ?: QUEUED
    }
}

@Immutable
@Keep
@IgnoreExtraProperties
data class OutboxMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val chatTitle: String = "",
    val type: String = "TEXT",
    val text: String = "",
    val mediaBase64: String? = null,
    val mediaUrl: String? = null,
    val storagePath: String? = null,
    val localFilePath: String? = null,
    val thumbnailBase64: String? = null,
    val thumbnailUrl: String? = null,
    val thumbnailStoragePath: String? = null,
    val localThumbnailPath: String? = null,
    val width: Long? = null,
    val height: Long? = null,
    val fileName: String? = null,
    val mimeType: String? = null,
    val fileSizeBytes: Long? = null,
    val durationMs: Long? = null,
    val waveform: List<Long>? = null,
    val replyToId: String? = null,
    val replyPreview: String? = null,
    val forwardedFrom: String? = null,
    val pollQuestion: String? = null,
    val pollOptions: List<String>? = null,
    val pollAnonymous: Boolean? = null,
    val pollMultiChoice: Boolean? = null,
    val important: Boolean = false,
    val ephemeral: Boolean = false,
    val locationLat: Double? = null,
    val locationLng: Double? = null,
    val locationLabel: String? = null,
    val expiresAtMillis: Long? = null,
    val status: String = OutboxStatus.QUEUED.name,
    val retryCount: Long = 0L,
    val maxRetries: Long = DEFAULT_MAX_RETRIES,
    val lastError: String = "",
    val nextRetryAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun resolvedType(): MessageType = MessageType.fromRaw(type)

    fun resolvedStatus(): OutboxStatus = OutboxStatus.fromRaw(status)

    fun hasRemainingRetries(): Boolean = retryCount < maxRetries

    fun isReadyForAttempt(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val state = resolvedStatus()
        if (state == OutboxStatus.FAILED || state == OutboxStatus.SENT) return false
        return hasRemainingRetries() && nextRetryAtMillis <= nowMillis
    }

    fun previewText(): String = when (resolvedType()) {
        MessageType.TEXT -> text.ifBlank { "رسالة نصية" }
        MessageType.IMAGE -> if (text.isNotBlank()) "📷 $text" else "📷 صورة"
        MessageType.VIDEO -> if (text.isNotBlank()) "🎬 $text" else "🎬 فيديو"
        MessageType.AUDIO -> "🎤 رسالة صوتية"
        MessageType.FILE -> "📎 ${fileName ?: "ملف"}"
        MessageType.POLL -> "📊 ${pollQuestion ?: text.ifBlank { "استطلاع" }}"
        MessageType.LOCATION -> "📍 ${locationLabel ?: "موقع مشارَك"}"
        MessageType.SYSTEM -> text
    }

    fun toPendingChatMessage(
        senderId: String,
        senderName: String,
        participantIds: List<String> = emptyList(),
    ): Message = Message(
        id = id,
        messageId = id,
        chatId = chatId,
        senderId = senderId,
        senderName = senderName,
        participantIds = participantIds,
        type = type,
        text = text,
        mediaBase64 = mediaBase64,
        mediaUrl = mediaUrl,
        storagePath = storagePath,
        uploadStatus = resolvedStatus().name,
        deliveryStatus = if (resolvedStatus() == OutboxStatus.FAILED) "FAILED" else "SENDING",
        thumbnailBase64 = thumbnailBase64,
        thumbnailUrl = thumbnailUrl,
        thumbnailStoragePath = thumbnailStoragePath,
        width = width,
        height = height,
        fileName = fileName,
        mimeType = mimeType,
        fileSizeBytes = fileSizeBytes,
        durationMs = durationMs,
        waveform = waveform,
        replyToId = replyToId,
        replyPreview = replyPreview,
        forwardedFrom = forwardedFrom,
        pollQuestion = pollQuestion,
        pollOptions = pollOptions ?: emptyList(),
        pollAnonymous = pollAnonymous ?: false,
        pollMultiChoice = pollMultiChoice ?: false,
        important = important,
        ephemeral = ephemeral,
        locationLat = locationLat,
        locationLng = locationLng,
        locationLabel = locationLabel,
        expiresAt = expiresAtMillis?.takeIf { it > 0L }?.let { Timestamp(Date(it)) },
        deliveredTo = listOf(senderId).filter { it.isNotBlank() },
        readBy = listOf(senderId).filter { it.isNotBlank() },
        createdAt = createdAt ?: Timestamp.now(),
        pendingSync = true,
        localFilePath = localFilePath,
        localThumbnailPath = localThumbnailPath,
        sendFailedError = lastError.takeIf { it.isNotBlank() && resolvedStatus() == OutboxStatus.FAILED },
    )

    companion object {
        const val DEFAULT_MAX_RETRIES = 6L
        private const val BASE_BACKOFF_MS = 10_000L
        private const val MAX_BACKOFF_MS = 15L * 60_000L

        fun computeBackoffDelayMillis(retryAttemptIndex: Int): Long {
            val clamped = retryAttemptIndex.coerceIn(0, 10)
            val multiplier = 1L shl clamped
            return (BASE_BACKOFF_MS * multiplier).coerceAtMost(MAX_BACKOFF_MS)
        }
    }
}

@Immutable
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
    val disappearAfterSeconds: Long = 0L,
    val themePreset: String? = null,
    val typingUsers: Map<String, Timestamp> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @get:Exclude val pendingSync: Boolean = false,
) {
    fun resolvedType(): ChatType = ChatType.fromRaw(type)

    fun resolvedLastMessageType(): MessageType = MessageType.fromRaw(lastMessageType)

    fun resolvedThemePreset(): String? = themePreset?.takeIf { it.isNotBlank() }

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
        ttlMillis: Long = TYPING_TTL_MS,
    ): List<String> {
        return typingUsers.entries
            .filter { (uid, ts) ->
                uid != currentUserId && (nowMillis - ts.toDate().time) in -TYPING_FUTURE_SKEW_MS..ttlMillis
            }
            .sortedByDescending { it.value.toDate().time }
            .map { (uid, _) ->
                directoryMap[uid]?.displayName?.takeIf { it.isNotBlank() }
                    ?: participantNames[uid]?.takeIf { it.isNotBlank() }
                    ?: "مستخدم"
            }
    }

    fun nextTypingExpiryDelayMillis(
        currentUserId: String,
        nowMillis: Long = System.currentTimeMillis(),
        ttlMillis: Long = TYPING_TTL_MS,
    ): Long? {
        return typingUsers.entries
            .filter { (uid, ts) ->
                uid != currentUserId && (nowMillis - ts.toDate().time) in -TYPING_FUTURE_SKEW_MS..ttlMillis
            }
            .minOfOrNull { (_, ts) ->
                (ts.toDate().time + ttlMillis - nowMillis + 50L).coerceAtLeast(100L)
            }
    }

    companion object {
        const val TYPING_TTL_MS: Long = 7_500L
        const val TYPING_FUTURE_SKEW_MS: Long = 10_000L

        fun formatTypingSummary(typingNames: List<String>, isGroup: Boolean): String {
            if (typingNames.isEmpty()) return ""
            if (!isGroup) return "يكتب الآن…"
            return when (typingNames.size) {
                1 -> "${typingNames[0]} يكتب…"
                2 -> "${typingNames[0]} و${typingNames[1]} يكتبان…"
                else -> "${typingNames[0]} و${typingNames.size - 1} آخرين يكتبون…"
            }
        }
    }
}

@Immutable
@Keep
@IgnoreExtraProperties
data class Message(
    @DocumentId val id: String = "",
    val messageId: String? = null,
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val participantIds: List<String> = emptyList(),
    val type: String = "TEXT",
    val text: String = "",
    val mediaBase64: String? = null,
    val mediaUrl: String? = null,
    val storagePath: String? = null,
    val uploadStatus: String? = null,
    val deliveryStatus: String? = null,
    val thumbnailBase64: String? = null,
    val thumbnailUrl: String? = null,
    val thumbnailStoragePath: String? = null,
    val width: Long? = null,
    val height: Long? = null,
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
    val important: Boolean = false,
    val ephemeral: Boolean = false,
    val revealedBy: List<String> = emptyList(),
    val locationLat: Double? = null,
    val locationLng: Double? = null,
    val locationLabel: String? = null,
    val editHistory: List<String> = emptyList(),
    val expiresAt: Timestamp? = null,
    val edited: Boolean = false,
    val editedAt: Timestamp? = null,
    val deliveredTo: List<String> = emptyList(),
    val readBy: List<String> = emptyList(),
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @get:Exclude val pendingSync: Boolean = false,
    @get:Exclude val localFilePath: String? = null,
    @get:Exclude val localThumbnailPath: String? = null,
    @get:Exclude val sendFailedError: String? = null,
) {
    fun resolvedType(): MessageType = MessageType.fromRaw(type)

    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean =
        expiresAt != null && expiresAt.toDate().time <= nowMillis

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

    fun effectiveMessageId(): String = messageId?.takeIf { it.isNotBlank() } ?: id

    fun resolvedAspectRatio(defaultRatio: Float = 4f / 3f): Float {
        val w = width ?: return defaultRatio
        val h = height ?: return defaultRatio
        if (w <= 0L || h <= 0L) return defaultRatio
        return (w.toFloat() / h.toFloat()).coerceIn(0.68f, 1.85f)
    }

    fun hasRenderableMedia(): Boolean =
        !mediaUrl.isNullOrBlank() ||
            !thumbnailUrl.isNullOrBlank() ||
            !mediaBase64.isNullOrBlank() ||
            !thumbnailBase64.isNullOrBlank() ||
            !localFilePath.isNullOrBlank() ||
            !localThumbnailPath.isNullOrBlank()

    fun resolvedDeliveryStatus(currentUserId: String): String {
        if (!sendFailedError.isNullOrBlank() || deliveryStatus == "FAILED") return "FAILED"
        if (pendingSync || deliveryStatus == "SENDING" || deliveryStatus == "PENDING") return "PENDING"
        val peers = participantIds.filter { it != senderId && it != currentUserId }
        if (peers.isNotEmpty() && peers.any { it in readBy }) return "READ"
        if (peers.isNotEmpty() && peers.any { it in deliveredTo }) return "DELIVERED"
        return deliveryStatus?.takeIf { it.isNotBlank() } ?: "SENT"
    }
}

@Immutable
@Keep
@IgnoreExtraProperties
data class StatusItem(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorColorIndex: Long = 0L,
    val type: String = "IMAGE",
    val caption: String? = null,
    val backgroundPreset: String? = null,
    val mediaBase64: String? = null,
    val mediaUrl: String? = null,
    val storagePath: String? = null,
    val thumbnailBase64: String? = null,
    val thumbnailUrl: String? = null,
    val privacyMode: String = "CONTACTS",
    val audienceUids: List<String> = emptyList(),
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
        if (viewerUid in excludedViewerIds) return false
        return when (resolvedPrivacy()) {
            StoryPrivacy.EVERYONE -> authorId in contactIds || viewerUid in audienceUids
            StoryPrivacy.CONTACTS -> authorId in contactIds || viewerUid in audienceUids
            StoryPrivacy.EXCLUDE -> if (audienceUids.isNotEmpty()) {
                viewerUid in audienceUids
            } else {
                authorId in contactIds
            }
            StoryPrivacy.CUSTOM -> viewerUid in allowedViewerIds || viewerUid in audienceUids
        }
    }
}

@Immutable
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
    val activeParticipantIds: List<String> = emptyList(),
    val groupCall: Boolean = false,
    val chatId: String? = null,
    val chatTitle: String = "",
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

    companion object {
        fun pairKey(uidA: String, uidB: String): String =
            listOf(uidA.trim(), uidB.trim()).sorted().joinToString("_")
    }
}

@Keep
@IgnoreExtraProperties
data class CallPeerSignal(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val calleeId: String = "",
    val participantIds: List<String> = emptyList(),
    val offerSdp: String? = null,
    val answerSdp: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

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

@Keep
@IgnoreExtraProperties
data class GroupActivity(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val participantIds: List<String> = emptyList(),
    val type: String = "EVENT",
    val title: String = "",
    val description: String = "",
    val scheduledAtMillis: Long = 0L,
    val rsvps: Map<String, String> = emptyMap(),
    val completedBy: List<String> = emptyList(),
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun resolvedType(): GroupActivityType = GroupActivityType.fromRaw(type)
    fun rsvpFor(uid: String): RsvpResponse? = RsvpResponse.fromRaw(rsvps[uid])
    fun goingCount(): Int = rsvps.values.count { it == RsvpResponse.GOING.name }
    fun maybeCount(): Int = rsvps.values.count { it == RsvpResponse.MAYBE.name }
}


